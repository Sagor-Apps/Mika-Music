package dev.sagor.mika.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import dev.sagor.mika.model.DateRelativeUnit
import dev.sagor.mika.model.MatchType
import dev.sagor.mika.model.Rule
import dev.sagor.mika.model.RuleField
import dev.sagor.mika.model.RuleGroup
import dev.sagor.mika.model.RuleOperator
import dev.sagor.mika.model.RuleValue
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartSortOption
import dev.sagor.mika.model.formatSmartRuleSummary
import dev.sagor.mika.model.newSmartId
import dev.sagor.mika.ui.components.mikaGlassBorderBrush
import dev.sagor.mika.ui.components.mikaGlassFillBrush
import dev.sagor.mika.ui.icons.MikaIcons
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@Composable
fun SmartPlaylistBuilderDialog(
    initialPlaylist: SmartPlaylist?,
    observeLiveCount: (StateFlow<SmartPlaylist>) -> Flow<Int>,
    onSave: (SmartPlaylist) -> Unit,
    onDismiss: () -> Unit
) {
    val draftFlow = remember(initialPlaylist) {
        MutableStateFlow(initialPlaylist ?: defaultNewSmartPlaylist())
    }
    val draft by draftFlow.collectAsStateWithLifecycle()
    val liveCount by observeLiveCount(draftFlow).collectAsStateWithLifecycle(initialValue = 0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            SmartPlaylistBuilderContent(
                draft = draft,
                isEditingExisting = initialPlaylist != null,
                liveCount = liveCount,
                onUpdateDraft = { draftFlow.value = it },
                onSave = {
                    val cleaned = draft.copy(
                        name = draft.name.trim().ifBlank { "Smart Playlist" }
                    )
                    onSave(cleaned)
                },
                onCancel = onDismiss
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmartPlaylistBuilderContent(
    draft: SmartPlaylist,
    isEditingExisting: Boolean,
    liveCount: Int,
    onUpdateDraft: (SmartPlaylist) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var rulesExpanded by remember { mutableStateOf(true) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showLimitSheet by remember { mutableStateOf(false) }
    var ruleEditorTarget by remember { mutableStateOf<RuleEditorTarget?>(null) }

    ruleEditorTarget?.let { target ->
        SmartPlaylistRuleEditorSheet(
            initialRule = target.existingRule,
            onSave = { savedRule ->
                val nextGroups = draft.groups.map { group ->
                    if (group.id != target.groupId) {
                        group
                    } else {
                        val updatedRules = if (target.existingRule == null) {
                            group.rules + savedRule
                        } else {
                            group.rules.map { r -> if (r.id == savedRule.id) savedRule else r }
                        }
                        group.copy(rules = updatedRules)
                    }
                }
                onUpdateDraft(draft.copy(groups = nextGroups))
                ruleEditorTarget = null
            },
            onDismiss = { ruleEditorTarget = null }
        )
    }

    if (showLimitSheet) {
        LimitConfigSheet(
            currentLimit = draft.limit,
            onConfirm = { newLimit ->
                onUpdateDraft(draft.copy(limit = newLimit))
                showLimitSheet = false
            },
            onDismiss = { showLimitSheet = false }
        )
    }

    val accent = MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, mikaGlassBorderBrush(accentTint = accent)),
        tonalElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_playlist_builder_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(mikaGlassFillBrush(tintColor = accent, tintStrength = 0.08f))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = MikaIcons.MagicPen,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.smart_playlist_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.smart_playlist_tracks_count_fmt, liveCount),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("smart_builder_live_count")
                    )
                }

                // Sort By pill
                Box {
                    Surface(
                        onClick = { showSortMenu = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_sort_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Sort,
                                contentDescription = stringResource(R.string.smart_playlist_sort_by),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = draft.sortBy.shortName,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        SmartSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.displayName) },
                                trailingIcon = {
                                    if (option == draft.sortBy) {
                                        Icon(
                                            imageVector = MikaIcons.Check,
                                            contentDescription = "Selected",
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    onUpdateDraft(draft.copy(sortBy = option))
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }

                // Collapse/Expand button
                IconButton(
                    onClick = { rulesExpanded = !rulesExpanded },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("smart_collapse_button")
                ) {
                    Icon(
                        imageVector = if (rulesExpanded) MikaIcons.ArrowUp else MikaIcons.ArrowDown,
                        contentDescription = if (rulesExpanded) "Collapse rules" else "Expand rules",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = rulesExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Top-level All / Any segmented control
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            MatchType.ALL to stringResource(R.string.smart_playlist_match_all),
                            MatchType.ANY to stringResource(R.string.smart_playlist_match_any)
                        ).forEach { (type, label) ->
                            val selected = draft.groupMatchType == type
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (selected) accent.copy(alpha = 0.28f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        onUpdateDraft(draft.copy(groupMatchType = type))
                                    }
                                    .testTag(
                                        if (type == MatchType.ALL) "smart_group_match_all"
                                        else "smart_group_match_any"
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Groups list
                    if (draft.groups.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.smart_playlist_no_rules_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        draft.groups.forEachIndexed { groupIndex, group ->
                            AnimatedVisibility(
                                visible = true,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    RuleGroupCard(
                                        groupIndex = groupIndex,
                                        totalGroups = draft.groups.size,
                                        group = group,
                                        accent = accent,
                                        onToggleGroupMatch = {
                                            val nextType = if (group.matchType == MatchType.ALL) MatchType.ANY else MatchType.ALL
                                            onUpdateDraft(
                                                draft.copy(
                                                    groups = draft.groups.map { g ->
                                                        if (g.id == group.id) g.copy(matchType = nextType) else g
                                                    }
                                                )
                                            )
                                        },
                                        onAddRule = {
                                            ruleEditorTarget = RuleEditorTarget(groupId = group.id, existingRule = null)
                                        },
                                        onEditRule = { rule ->
                                            ruleEditorTarget = RuleEditorTarget(groupId = group.id, existingRule = rule)
                                        },
                                        onDeleteRule = { ruleId ->
                                            onUpdateDraft(
                                                draft.copy(
                                                    groups = draft.groups.map { g ->
                                                        if (g.id == group.id) {
                                                            g.copy(rules = g.rules.filterNot { it.id == ruleId })
                                                        } else g
                                                    }
                                                )
                                            )
                                        },
                                        onDeleteGroup = {
                                            onUpdateDraft(
                                                draft.copy(groups = draft.groups.filterNot { it.id == group.id })
                                            )
                                        },
                                        onMoveGroup = { delta ->
                                            val targetIdx = groupIndex + delta
                                            if (targetIdx in draft.groups.indices) {
                                                val mutable = draft.groups.toMutableList()
                                                val moved = mutable.removeAt(groupIndex)
                                                mutable.add(targetIdx, moved)
                                                onUpdateDraft(draft.copy(groups = mutable))
                                            }
                                        }
                                    )

                                    if (groupIndex < draft.groups.lastIndex) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = draft.groupMatchType.connectorLabel,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Add Group CTA button
                    Surface(
                        onClick = {
                            val newGroup = RuleGroup(
                                id = newSmartId(),
                                matchType = MatchType.ALL,
                                rules = emptyList()
                            )
                            onUpdateDraft(draft.copy(groups = draft.groups + newGroup))
                            ruleEditorTarget = RuleEditorTarget(groupId = newGroup.id, existingRule = null)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("add_group_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = MikaIcons.PlaylistAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.smart_playlist_add_group),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Limit row card
                    Surface(
                        onClick = { showLimitSheet = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("smart_limit_row")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Star,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.smart_playlist_limit),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = draft.limit?.let {
                                        stringResource(R.string.smart_playlist_tracks_count_fmt, it)
                                    } ?: stringResource(R.string.smart_playlist_limit_none),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = MikaIcons.ArrowRight,
                                contentDescription = "Configure limit",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Outlined Name field
            OutlinedTextField(
                value = draft.name,
                onValueChange = { onUpdateDraft(draft.copy(name = it)) },
                label = { Text(stringResource(R.string.smart_playlist_name_label)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_playlist_name_input")
            )

            // Bottom Cancel / Save buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onCancel,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("smart_builder_cancel")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.smart_playlist_cancel),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = onSave,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.copy(alpha = 0.24f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("smart_builder_save")
                ) {
                    Text(
                        text = stringResource(
                            if (isEditingExisting) R.string.smart_playlist_save
                            else R.string.smart_playlist_save
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleGroupCard(
    groupIndex: Int,
    totalGroups: Int,
    group: RuleGroup,
    accent: Color,
    onToggleGroupMatch: () -> Unit,
    onAddRule: () -> Unit,
    onEditRule: (Rule) -> Unit,
    onDeleteRule: (String) -> Unit,
    onDeleteGroup: () -> Unit,
    onMoveGroup: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_group_card_$groupIndex")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left column: group number badge + reorder arrows if > 1 group
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${groupIndex + 1}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (totalGroups > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (groupIndex > 0) {
                            IconButton(
                                onClick = { onMoveGroup(-1) },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.ArrowUp,
                                    contentDescription = "Move group up",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        if (groupIndex < totalGroups - 1) {
                            IconButton(
                                onClick = { onMoveGroup(1) },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.ArrowDown,
                                    contentDescription = "Move group down",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Middle column: Rules + nested All/Any switch + Dashed Add Rule button
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Nested group All/Any pill header when group has rules
                if (group.rules.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Match in group:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            onClick = onToggleGroupMatch,
                            shape = RoundedCornerShape(50),
                            color = accent.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("group_match_toggle_$groupIndex")
                        ) {
                            Text(
                                text = if (group.matchType == MatchType.ALL) {
                                    stringResource(R.string.smart_playlist_match_all)
                                } else {
                                    stringResource(R.string.smart_playlist_match_any_cap)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                group.rules.forEachIndexed { ruleIndex, rule ->
                    Surface(
                        onClick = { onEditRule(rule) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_rule_item_${groupIndex}_${ruleIndex}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = fieldTypeIcon(rule.field.type),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.field.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatSmartRuleSummary(rule),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            // Circle-dots edit icon button (like Namida)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .border(1.2.dp, accent.copy(alpha = 0.6f), CircleShape)
                                    .clickable { onEditRule(rule) }
                                    .testTag("edit_rule_${groupIndex}_${ruleIndex}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Edit,
                                    contentDescription = "Edit rule",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            if (group.rules.size > 1) {
                                IconButton(
                                    onClick = { onDeleteRule(rule.id) },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("delete_rule_${groupIndex}_${ruleIndex}")
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.Remove,
                                        contentDescription = "Remove rule",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (ruleIndex < group.rules.lastIndex) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                onClick = onToggleGroupMatch,
                                shape = RoundedCornerShape(50),
                                color = Color.Transparent
                            ) {
                                Text(
                                    text = group.matchType.connectorLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Dashed / Outline "Add Rule" button inside group
                val dashColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onAddRule)
                        .testTag("add_rule_btn_$groupIndex")
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRoundRect(
                            color = dashColor,
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                            style = Stroke(
                                width = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                            )
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.MagicPen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.smart_playlist_add_rule),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Right side: Trash icon to delete group
            IconButton(
                onClick = onDeleteGroup,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("delete_group_$groupIndex")
            ) {
                Icon(
                    imageVector = MikaIcons.Trash,
                    contentDescription = "Delete group",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LimitConfigSheet(
    currentLimit: Int?,
    onConfirm: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var hasLimit by remember(currentLimit) { mutableStateOf(currentLimit != null && currentLimit > 0) }
    var limitText by remember(currentLimit) { mutableStateOf((currentLimit ?: 25).toString()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.smart_playlist_limit),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Limit maximum tracks",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = if (hasLimit) "Keep only top matching tracks" else stringResource(R.string.smart_playlist_limit_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = hasLimit,
                    onCheckedChange = { hasLimit = it },
                    modifier = Modifier.testTag("smart_limit_toggle")
                )
            }

            if (hasLimit) {
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { raw -> limitText = raw.filter { it.isDigit() } },
                    label = { Text("Max tracks") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_limit_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10, 25, 50, 100, 250).forEach { preset ->
                        FilterChip(
                            selected = limitText == preset.toString(),
                            onClick = { limitText = preset.toString() },
                            label = { Text("$preset") }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.smart_playlist_cancel), fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        val finalLimit = if (hasLimit) {
                            (limitText.toIntOrNull() ?: 25).coerceAtLeast(1)
                        } else null
                        onConfirm(finalLimit)
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("smart_limit_save")
                ) {
                    Text(stringResource(R.string.smart_playlist_rule_apply), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private data class RuleEditorTarget(
    val groupId: String,
    val existingRule: Rule?
)

fun defaultNewSmartPlaylist(): SmartPlaylist = SmartPlaylist(
    id = newSmartId(),
    name = "Recent Unlistened",
    groupMatchType = MatchType.ALL,
    groups = listOf(
        RuleGroup(
            id = newSmartId(),
            matchType = MatchType.ALL,
            rules = listOf(
                Rule(
                    id = newSmartId(),
                    field = RuleField.ANY_LISTEN,
                    operator = RuleOperator.MISSING,
                    value = RuleValue.EmptyDatePresenceValue
                )
            )
        ),
        RuleGroup(
            id = newSmartId(),
            matchType = MatchType.ALL,
            rules = listOf(
                Rule(
                    id = newSmartId(),
                    field = RuleField.DATE_ADDED,
                    operator = RuleOperator.WITHIN_LAST,
                    value = RuleValue.RelativeDateValue(amount = 10, unit = DateRelativeUnit.DAYS)
                )
            )
        )
    ),
    limit = null,
    sortBy = SmartSortOption.DATE_ADDED_DESC
)
