package dev.sagor.mika.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import dev.sagor.mika.ui.components.MikaSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import dev.sagor.mika.model.DateRelativeUnit
import dev.sagor.mika.model.Rule
import dev.sagor.mika.model.RuleField
import dev.sagor.mika.model.RuleFieldType
import dev.sagor.mika.model.RuleOperator
import dev.sagor.mika.model.RuleValue
import dev.sagor.mika.model.coerceRuleValueFor
import dev.sagor.mika.model.defaultOperatorForField
import dev.sagor.mika.model.defaultValueFor
import dev.sagor.mika.model.formatSmartRuleSummary
import dev.sagor.mika.model.newSmartId
import dev.sagor.mika.model.operatorsForField
import dev.sagor.mika.ui.icons.MikaIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmartPlaylistRuleEditorSheet(
    initialRule: Rule?,
    onSave: (Rule) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedField by remember(initialRule) {
        mutableStateOf(initialRule?.field ?: RuleField.TITLE)
    }
    var selectedOperator by remember(initialRule) {
        mutableStateOf(initialRule?.operator ?: defaultOperatorForField(selectedField))
    }
    var ruleValue by remember(initialRule) {
        mutableStateOf(initialRule?.value ?: defaultValueFor(selectedField, selectedOperator))
    }
    var isNegated by remember(initialRule) {
        mutableStateOf(initialRule?.isNegated ?: false)
    }
    var isEnabled by remember(initialRule) {
        mutableStateOf(initialRule?.isEnabled ?: true)
    }

    var isFieldPickerStep by remember(initialRule) { mutableStateOf(initialRule == null) }
    var selectedCategory by remember { mutableStateOf<RuleFieldType?>(null) }
    var fieldSearchQuery by remember { mutableStateOf("") }

    var datePickerTarget by remember { mutableStateOf<DatePickerTarget?>(null) }

    // Synchronize numeric text inputs with ruleValue
    var numPrimaryText by remember(initialRule, selectedField, selectedOperator) {
        val nv = ruleValue as? RuleValue.NumberValue
        mutableStateOf(nv?.number?.let(::trimDoubleForInput) ?: "1")
    }
    var numSecondaryText by remember(initialRule, selectedField, selectedOperator) {
        val nv = ruleValue as? RuleValue.NumberValue
        mutableStateOf(nv?.secondaryNumber?.let(::trimDoubleForInput) ?: "5")
    }
    var relAmountText by remember(initialRule, selectedField, selectedOperator) {
        val rv = ruleValue as? RuleValue.RelativeDateValue
        mutableStateOf(rv?.amount?.toString() ?: "10")
    }

    datePickerTarget?.let { target ->
        val initialMillis = when (target) {
            DatePickerTarget.SINGLE_DATE -> (ruleValue as? RuleValue.DateValue)?.epochMs
            DatePickerTarget.RANGE_START -> (ruleValue as? RuleValue.DateRangeValue)?.startEpochMs
            DatePickerTarget.RANGE_END -> (ruleValue as? RuleValue.DateRangeValue)?.endEpochMs
            DatePickerTarget.LISTEN_RANGE_START -> (ruleValue as? RuleValue.NumberValue)?.startDateEpochMs
            DatePickerTarget.LISTEN_RANGE_END -> (ruleValue as? RuleValue.NumberValue)?.endDateEpochMs
        } ?: System.currentTimeMillis()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { datePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = pickerState.selectedDateMillis ?: initialMillis
                        ruleValue = when (target) {
                            DatePickerTarget.SINGLE_DATE -> RuleValue.DateValue(picked)
                            DatePickerTarget.RANGE_START -> {
                                val cur = (ruleValue as? RuleValue.DateRangeValue) ?: RuleValue.DateRangeValue()
                                cur.copy(startEpochMs = picked)
                            }
                            DatePickerTarget.RANGE_END -> {
                                val cur = (ruleValue as? RuleValue.DateRangeValue) ?: RuleValue.DateRangeValue()
                                cur.copy(endEpochMs = picked)
                            }
                            DatePickerTarget.LISTEN_RANGE_START -> {
                                val cur = (ruleValue as? RuleValue.NumberValue) ?: RuleValue.NumberValue()
                                cur.copy(startDateEpochMs = picked)
                            }
                            DatePickerTarget.LISTEN_RANGE_END -> {
                                val cur = (ruleValue as? RuleValue.NumberValue) ?: RuleValue.NumberValue()
                                cur.copy(endDateEpochMs = picked)
                            }
                        }
                        datePickerTarget = null
                    }
                ) {
                    Text(stringResource(R.string.smart_playlist_rule_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerTarget = null }) {
                    Text(stringResource(R.string.smart_playlist_cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp)
        ) {
            if (isFieldPickerStep) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .padding(top = 40.dp, bottom = 24.dp)
                        .testTag("smart_rule_field_picker_page"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.ArrowLeft,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Choose Rule Field",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Step 1 of 2 · Pick a field to configure",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedTextField(
                        value = fieldSearchQuery,
                        onValueChange = { fieldSearchQuery = it },
                        placeholder = { Text("Search ${RuleField.entries.size} fields...") },
                        leadingIcon = { Icon(MikaIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rule_field_search_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All (${RuleField.entries.size})") }
                        )
                        RuleFieldType.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                    val groupedFields = remember(selectedCategory, fieldSearchQuery) {
                        val q = fieldSearchQuery.trim()
                        RuleField.entries
                            .filter { field ->
                                val catOk = selectedCategory == null || field.type == selectedCategory
                                val searchOk = q.isEmpty() ||
                                    field.displayName.contains(q, ignoreCase = true) ||
                                    field.type.label.contains(q, ignoreCase = true)
                                catOk && searchOk
                            }
                            .groupBy { it.type }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 28.dp)
                    ) {
                        groupedFields.forEach { (category, fields) ->
                            item(key = "cat_header_${category.name}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp, bottom = 4.dp, start = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = fieldTypeIcon(category),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${category.label} (${fields.size})",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            items(fields, key = { it.name }) { field ->
                                val isSelected = field == selectedField
                                Surface(
                                    onClick = {
                                        selectedField = field
                                        val validOps = operatorsForField(field)
                                        val nextOp = if (selectedOperator in validOps) selectedOperator else defaultOperatorForField(field)
                                        selectedOperator = nextOp
                                        val nextVal = defaultValueFor(field, nextOp)
                                        ruleValue = nextVal
                                        (nextVal as? RuleValue.NumberValue)?.let {
                                            numPrimaryText = trimDoubleForInput(it.number)
                                            numSecondaryText = trimDoubleForInput(it.secondaryNumber)
                                        }
                                        (nextVal as? RuleValue.RelativeDateValue)?.let {
                                            relAmountText = it.amount.toString()
                                        }
                                        isFieldPickerStep = false
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("rule_field_option_${field.name}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = field.displayName,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (field.unitHint.isNotBlank()) {
                                                Text(
                                                    text = field.unitHint,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = MikaIcons.ArrowRight,
                                            contentDescription = "Select ${field.displayName}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_rule_editor_sheet")
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp)
                        .padding(top = 40.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { isFieldPickerStep = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.ArrowLeft,
                                contentDescription = "Back to fields",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    if (initialRule == null) R.string.smart_playlist_rule_editor_add_title
                                    else R.string.smart_playlist_rule_editor_edit_title
                                ),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (initialRule == null) "Step 2 of 2 · Configure ${selectedField.displayName}" else selectedField.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

            // Live Rule Summary Preview Pill
            val previewRule = Rule(
                id = initialRule?.id ?: "preview",
                field = selectedField,
                operator = selectedOperator,
                value = when (selectedField.type) {
                    RuleFieldType.NUMBER -> {
                        val nv = (ruleValue as? RuleValue.NumberValue) ?: RuleValue.NumberValue()
                        nv.copy(
                            number = numPrimaryText.toDoubleOrNull() ?: nv.number,
                            secondaryNumber = numSecondaryText.toDoubleOrNull() ?: nv.secondaryNumber
                        )
                    }
                    RuleFieldType.DATE -> if (selectedOperator == RuleOperator.WITHIN_LAST) {
                        val rv = (ruleValue as? RuleValue.RelativeDateValue) ?: RuleValue.RelativeDateValue()
                        rv.copy(amount = (relAmountText.toIntOrNull() ?: rv.amount).coerceAtLeast(1))
                    } else ruleValue
                    else -> ruleValue
                },
                isNegated = isNegated,
                isEnabled = isEnabled
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isEnabled) 0.45f else 0.2f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.MagicPen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = formatSmartRuleSummary(previewRule),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Field selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Field",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    onClick = { isFieldPickerStep = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("rule_field_selector_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = fieldTypeIcon(selectedField.type),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedField.displayName,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = selectedField.type.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = MikaIcons.ArrowDown,
                            contentDescription = "Choose field",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Operator selector
            val availableOperators = remember(selectedField) { operatorsForField(selectedField) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Condition",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableOperators.forEach { op ->
                        FilterChip(
                            selected = op == selectedOperator,
                            onClick = {
                                selectedOperator = op
                                val nextVal = coerceRuleValueFor(selectedField, op, ruleValue)
                                ruleValue = nextVal
                                (nextVal as? RuleValue.RelativeDateValue)?.let {
                                    relAmountText = it.amount.toString()
                                }
                            },
                            label = { Text(op.displayName, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("rule_operator_${op.name}")
                        )
                    }
                }
            }

            // Dynamic Value Input
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Value",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (selectedField.type) {
                    RuleFieldType.DATE -> when (selectedOperator) {
                        RuleOperator.WITHIN_LAST -> {
                            val rel = (ruleValue as? RuleValue.RelativeDateValue)
                                ?: RuleValue.RelativeDateValue()
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = relAmountText,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }
                                        relAmountText = digits
                                        val amt = digits.toIntOrNull() ?: 0
                                        ruleValue = rel.copy(amount = amt)
                                    },
                                    label = { Text("Amount") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("rule_relative_amount_input")
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DateRelativeUnit.entries.forEach { unit ->
                                        FilterChip(
                                            selected = rel.unit == unit,
                                            onClick = { ruleValue = rel.copy(unit = unit) },
                                            label = { Text(unit.displayName) },
                                            modifier = Modifier.testTag("rule_relative_unit_${unit.name}")
                                        )
                                    }
                                }
                            }
                        }

                        RuleOperator.BEFORE, RuleOperator.AFTER -> {
                            val dv = (ruleValue as? RuleValue.DateValue) ?: RuleValue.DateValue()
                            DateSelectorButton(
                                label = if (selectedOperator == RuleOperator.BEFORE) "Before Date" else "After Date",
                                epochMs = dv.epochMs,
                                onClick = { datePickerTarget = DatePickerTarget.SINGLE_DATE },
                                testTag = "rule_single_date_button"
                            )
                        }

                        RuleOperator.DATE_BETWEEN -> {
                            val dr = (ruleValue as? RuleValue.DateRangeValue) ?: RuleValue.DateRangeValue()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DateSelectorButton(
                                    label = "From",
                                    epochMs = dr.startEpochMs,
                                    onClick = { datePickerTarget = DatePickerTarget.RANGE_START },
                                    modifier = Modifier.weight(1f),
                                    testTag = "rule_date_range_start"
                                )
                                DateSelectorButton(
                                    label = "To",
                                    epochMs = dr.endEpochMs,
                                    onClick = { datePickerTarget = DatePickerTarget.RANGE_END },
                                    modifier = Modifier.weight(1f),
                                    testTag = "rule_date_range_end"
                                )
                            }
                        }

                        RuleOperator.MISSING, RuleOperator.PRESENT -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (selectedOperator == RuleOperator.MISSING) {
                                        "Matches tracks where ${selectedField.displayName} has not occurred."
                                    } else {
                                        "Matches tracks where ${selectedField.displayName} is recorded."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        else -> Unit
                    }

                    RuleFieldType.NUMBER -> {
                        val nv = (ruleValue as? RuleValue.NumberValue) ?: RuleValue.NumberValue()
                        val unitLabel = if (selectedField.unitHint.isNotBlank()) " (${selectedField.unitHint})" else ""
                        if (selectedOperator == RuleOperator.NUM_BETWEEN) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = numPrimaryText,
                                    onValueChange = { raw ->
                                        numPrimaryText = raw
                                        val parsed = raw.toDoubleOrNull()
                                        if (parsed != null) {
                                            ruleValue = nv.copy(number = parsed)
                                        }
                                    },
                                    label = { Text("Min$unitLabel") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("rule_number_min_input")
                                )
                                OutlinedTextField(
                                    value = numSecondaryText,
                                    onValueChange = { raw ->
                                        numSecondaryText = raw
                                        val parsed = raw.toDoubleOrNull()
                                        if (parsed != null) {
                                            ruleValue = nv.copy(secondaryNumber = parsed)
                                        }
                                    },
                                    label = { Text("Max$unitLabel") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("rule_number_max_input")
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = numPrimaryText,
                                onValueChange = { raw ->
                                    numPrimaryText = raw
                                    val parsed = raw.toDoubleOrNull()
                                    if (parsed != null) {
                                        ruleValue = nv.copy(number = parsed)
                                    }
                                },
                                label = { Text("Value$unitLabel") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("rule_number_input")
                            )
                        }

                        // Shared slim slider for quick numeric dialing
                        val sliderRange: ClosedFloatingPointRange<Float>? = if (selectedOperator != RuleOperator.NUM_BETWEEN) {
                            when (selectedField) {
                                RuleField.RATING -> 0f..5f
                                RuleField.PLAYED_PERCENTAGE -> 0f..100f
                                RuleField.DURATION -> 0f..900f
                                RuleField.SIZE -> 0f..200f
                                RuleField.BITRATE -> 64f..1411f
                                RuleField.TOTAL_LISTENS,
                                RuleField.TOTAL_LISTENS_BETWEEN_DATES,
                                RuleField.LISTENS_PER_MONTH -> 0f..100f
                                else -> null
                            }
                        } else null
                        if (sliderRange != null) {
                            CompactSlimSlider(
                                value = nv.number.toFloat().coerceIn(sliderRange.start, sliderRange.endInclusive),
                                onValueChange = { raw ->
                                    val snapped = if (selectedField == RuleField.RATING) {
                                        (Math.round(raw * 2f) / 2.0)
                                    } else {
                                        Math.round(raw).toDouble()
                                    }
                                    numPrimaryText = trimDoubleForInput(snapped)
                                    ruleValue = nv.copy(number = snapped)
                                },
                                valueRange = sliderRange,
                                accentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("rule_number_slider")
                            )
                        }

                        // Quick presets for Rating / Bitrate / Played %
                        val presets = when (selectedField) {
                            RuleField.RATING -> listOf(1.0, 2.0, 3.0, 4.0, 5.0)
                            RuleField.BITRATE -> listOf(128.0, 192.0, 320.0, 1411.0)
                            RuleField.PLAYED_PERCENTAGE -> listOf(25.0, 50.0, 75.0, 100.0)
                            else -> emptyList()
                        }
                        if (presets.isNotEmpty() && selectedOperator != RuleOperator.NUM_BETWEEN) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                presets.forEach { preset ->
                                    val label = trimDoubleForInput(preset)
                                    FilterChip(
                                        selected = nv.number == preset,
                                        onClick = {
                                            numPrimaryText = label
                                            ruleValue = nv.copy(number = preset)
                                        },
                                        label = {
                                            Text(
                                                if (selectedField.unitHint.isNotBlank() && selectedField != RuleField.RATING) {
                                                    "$label ${selectedField.unitHint}"
                                                } else label
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        if (selectedField == RuleField.TOTAL_LISTENS_BETWEEN_DATES) {
                            val now = System.currentTimeMillis()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DateSelectorButton(
                                    label = "Period Start",
                                    epochMs = nv.startDateEpochMs ?: (now - 30L * 86_400_000L),
                                    onClick = { datePickerTarget = DatePickerTarget.LISTEN_RANGE_START },
                                    modifier = Modifier.weight(1f),
                                    testTag = "rule_listens_start_date"
                                )
                                DateSelectorButton(
                                    label = "Period End",
                                    epochMs = nv.endDateEpochMs ?: now,
                                    onClick = { datePickerTarget = DatePickerTarget.LISTEN_RANGE_END },
                                    modifier = Modifier.weight(1f),
                                    testTag = "rule_listens_end_date"
                                )
                            }
                        }
                    }

                    RuleFieldType.CONDITION -> {
                        val bv = (ruleValue as? RuleValue.BooleanValue) ?: RuleValue.BooleanValue(true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(true to "True", false to "False").forEach { (flag, label) ->
                                val selected = bv.flag == flag
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainer
                                        )
                                        .clickable { ruleValue = RuleValue.BooleanValue(flag) }
                                        .testTag(if (flag) "rule_boolean_true" else "rule_boolean_false"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    RuleFieldType.TEXT -> {
                        val tv = (ruleValue as? RuleValue.TextValue) ?: RuleValue.TextValue("")
                        val regexError = remember(selectedOperator, tv.text) {
                            if (selectedOperator == RuleOperator.REGEX && tv.text.trim().isNotEmpty()) {
                                runCatching { Regex(tv.text.trim()) }.exceptionOrNull()?.localizedMessage
                                    ?: "Invalid regular expression"
                            } else null
                        }
                        val hasRegexSyntaxError = selectedOperator == RuleOperator.REGEX &&
                            tv.text.trim().isNotEmpty() &&
                            runCatching { Regex(tv.text.trim()) }.isFailure
                        OutlinedTextField(
                            value = tv.text,
                            onValueChange = { ruleValue = RuleValue.TextValue(it) },
                            label = { Text(selectedField.displayName) },
                            placeholder = {
                                Text(
                                    if (selectedOperator == RuleOperator.REGEX) "e.g. ^(Remix|Live).*"
                                    else "Enter text..."
                                )
                            },
                            singleLine = true,
                            isError = hasRegexSyntaxError,
                            supportingText = when {
                                hasRegexSyntaxError -> {
                                    {
                                        Text(
                                            text = "Invalid regex: ${regexError ?: "Syntax error"}",
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.testTag("rule_regex_error")
                                        )
                                    }
                                }
                                selectedOperator == RuleOperator.REGEX -> {
                                    {
                                        Text(
                                            text = "Case-insensitive regex pattern",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                else -> null
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rule_text_input")
                        )
                    }
                }
            }

            // Compact side-by-side flags: NOT & Enabled
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, if (isNegated) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exclude (NOT)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1
                            )
                            Text(
                                text = if (isNegated) "Inverted" else "Normal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MikaSwitch(
                            checked = isNegated,
                            onCheckedChange = { isNegated = it },
                            modifier = Modifier.testTag("rule_negated_switch")
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, if (isEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enabled",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1
                            )
                            Text(
                                text = if (isEnabled) "Active" else "Paused",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MikaSwitch(
                            checked = isEnabled,
                            onCheckedChange = { isEnabled = it },
                            modifier = Modifier.testTag("rule_enabled_switch")
                        )
                    }
                }
            }

            val isRegexInvalidForSave = selectedField.type == RuleFieldType.TEXT &&
                selectedOperator == RuleOperator.REGEX &&
                ((ruleValue as? RuleValue.TextValue)?.text?.trim().orEmpty().isNotEmpty()) &&
                runCatching { Regex((ruleValue as RuleValue.TextValue).text.trim()) }.isFailure

            // Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("rule_editor_cancel")
                ) {
                    Text(stringResource(R.string.smart_playlist_cancel), fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        val finalizedValue = when (selectedField.type) {
                            RuleFieldType.NUMBER -> {
                                val nv = (ruleValue as? RuleValue.NumberValue) ?: RuleValue.NumberValue()
                                nv.copy(
                                    number = numPrimaryText.toDoubleOrNull() ?: nv.number,
                                    secondaryNumber = numSecondaryText.toDoubleOrNull() ?: nv.secondaryNumber
                                )
                            }
                            RuleFieldType.DATE -> if (selectedOperator == RuleOperator.WITHIN_LAST) {
                                val rv = (ruleValue as? RuleValue.RelativeDateValue) ?: RuleValue.RelativeDateValue()
                                rv.copy(amount = (relAmountText.toIntOrNull() ?: rv.amount).coerceAtLeast(1))
                            } else ruleValue
                            else -> ruleValue
                        }
                        onSave(
                            Rule(
                                id = initialRule?.id ?: newSmartId(),
                                field = selectedField,
                                operator = selectedOperator,
                                value = finalizedValue,
                                isNegated = isNegated,
                                isEnabled = isEnabled
                            )
                        )
                    },
                    enabled = !isRegexInvalidForSave,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("rule_editor_save")
                ) {
                    Text(stringResource(R.string.smart_playlist_rule_apply), fontWeight = FontWeight.Bold)
                }
            }
            }
        }
    }
    }
}

private enum class DatePickerTarget {
    SINGLE_DATE,
    RANGE_START,
    RANGE_END,
    LISTEN_RANGE_START,
    LISTEN_RANGE_END
}

@Composable
private fun DateSelectorButton(
    label: String,
    epochMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    val formatted = remember(epochMs) {
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(epochMs))
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .heightIn(min = 52.dp)
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = MikaIcons.Calendar,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

internal fun fieldTypeIcon(type: RuleFieldType) = when (type) {
    RuleFieldType.DATE -> MikaIcons.Calendar
    RuleFieldType.NUMBER -> MikaIcons.Chart
    RuleFieldType.CONDITION -> MikaIcons.TickCircle
    RuleFieldType.TEXT -> MikaIcons.DocumentText
}

private fun trimDoubleForInput(v: Double): String {
    val l = v.toLong()
    return if (v == l.toDouble()) l.toString() else v.toString()
}
