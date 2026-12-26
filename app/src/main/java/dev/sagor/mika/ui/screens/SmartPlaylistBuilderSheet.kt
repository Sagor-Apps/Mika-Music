package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import dev.sagor.mika.ui.components.MikaSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import dev.sagor.mika.model.LimitSelectionMode
import dev.sagor.mika.model.MatchType
import dev.sagor.mika.model.Rule
import dev.sagor.mika.model.RuleGroup
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartPlaylistPreview
import dev.sagor.mika.model.SmartSortOption
import dev.sagor.mika.model.formatSmartRuleSummary
import dev.sagor.mika.model.newSmartId
import dev.sagor.mika.model.smartPlaylistTemplates
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.MikaReorderableColumn
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.mikaGlassBorderBrush
import dev.sagor.mika.ui.components.mikaGlassFillBrush
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.viewmodel.SmartPlaylistScopeOptions
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

private val smartIconChoices = listOf(
    "magic" to "Magic",
    "clock" to "Clock",
    "chart" to "Chart",
    "sparkle" to "Star",
    "disc" to "Disc",
    "heart" to "Heart",
    "music" to "Music",
    "shuffle" to "Shuffle"
)

private val smartAccentChoices = listOf(
    0L to "Theme",
    0xFF2563EB to "Cobalt",
    0xFF7C3AED to "Violet",
    0xFFDB2777 to "Rose",
    0xFF059669 to "Emerald",
    0xFFD97706 to "Amber",
    0xFF0891B2 to "Cyan"
)

@Composable
fun SmartPlaylistBuilderDialog(
    initialPlaylist: SmartPlaylist?,
    observeLiveCount: (StateFlow<SmartPlaylist>) -> Flow<Int>,
    onSave: (SmartPlaylist) -> Unit,
    onDismiss: () -> Unit,
    observePreview: ((StateFlow<SmartPlaylist>) -> Flow<SmartPlaylistPreview>)? = null,
    existingPlaylists: List<SmartPlaylist> = emptyList(),
    existingNamesLowercase: Set<String> = emptySet(),
    scopeOptions: SmartPlaylistScopeOptions = SmartPlaylistScopeOptions()
) {
    val baseline = remember(initialPlaylist) {
        initialPlaylist ?: defaultNewSmartPlaylist()
    }
    val draftFlow = remember(initialPlaylist) {
        MutableStateFlow(baseline)
    }
    val draft by draftFlow.collectAsStateWithLifecycle()
    val preview by remember(draftFlow, observePreview, observeLiveCount) {
        observePreview?.invoke(draftFlow) ?: observeLiveCount(draftFlow).map { SmartPlaylistPreview(matchingCount = it) }
    }.collectAsStateWithLifecycle(initialValue = SmartPlaylistPreview())

    val undoStack = remember(initialPlaylist) { mutableStateListOf<SmartPlaylist>() }
    val redoStack = remember(initialPlaylist) { mutableStateListOf<SmartPlaylist>() }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var showDuplicateRuleDialog by remember { mutableStateOf(false) }

    val updateDraftWithHistory: (SmartPlaylist) -> Unit = { next ->
        if (next != draftFlow.value) {
            undoStack.add(draftFlow.value)
            if (undoStack.size > 30) undoStack.removeAt(0)
            redoStack.clear()
            draftFlow.value = next
        }
    }

    val trimmedName = draft.name.trim()
    val originalLower = initialPlaylist?.name?.trim()?.lowercase()
    val isDuplicateName = trimmedName.isNotEmpty() &&
        trimmedName.lowercase() in existingNamesLowercase &&
        trimmedName.lowercase() != originalLower
    val canSave = trimmedName.isNotEmpty() && !isDuplicateName

    val performFinalSave = {
        val now = System.currentTimeMillis()
        val cleaned = draft.copy(
            name = trimmedName.ifBlank { "Smart Playlist" },
            updatedAt = now
        )
        onSave(cleaned)
    }

    val requestSave: () -> Unit = {
        val hasRuleOrScope = draft.totalRuleCount() > 0 ||
            draft.includeFolders.isNotEmpty() ||
            draft.excludeFolders.isNotEmpty() ||
            draft.includeAlbums.isNotEmpty() ||
            draft.includeArtists.isNotEmpty()
        val hasSameRules = hasRuleOrScope && existingPlaylists.any { other ->
            other.id != draft.id && other.hasSameRulesAs(draft)
        }
        if (hasSameRules) {
            showDuplicateRuleDialog = true
        } else {
            performFinalSave()
        }
    }

    val requestClose: () -> Unit = {
        if (draft != baseline) {
            showUnsavedDialog = true
        } else {
            onDismiss()
        }
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = {
                Text(
                    text = "Save changes?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text("If you leave without saving, your changes will be lost.")
            },
            confirmButton = {
                TextButton(
                    enabled = canSave,
                    onClick = {
                        showUnsavedDialog = false
                        requestSave()
                    }
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            showUnsavedDialog = false
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Discard", fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { showUnsavedDialog = false }) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }
                }
            }
        )
    }

    if (showDuplicateRuleDialog) {
        AlertDialog(
            onDismissRequest = { showDuplicateRuleDialog = false },
            title = {
                Text(
                    text = "Duplicate Rules",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text("A smart playlist with the same rules already exists. Create it anyway?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDuplicateRuleDialog = false
                        performFinalSave()
                    },
                    modifier = Modifier.testTag("smart_duplicate_confirm")
                ) {
                    Text("Create Anyway", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDuplicateRuleDialog = false },
                    modifier = Modifier.testTag("smart_duplicate_cancel")
                ) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    Dialog(
        onDismissRequest = requestClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = requestClose)
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                SmartPlaylistBuilderContent(
                    draft = draft,
                    isEditingExisting = initialPlaylist != null,
                    liveCount = preview.matchingCount,
                    onUpdateDraft = updateDraftWithHistory,
                    onSave = requestSave,
                    onCancel = requestClose,
                    preview = preview,
                    existingNamesLowercase = existingNamesLowercase,
                    excludeOriginalName = initialPlaylist?.name,
                    scopeOptions = scopeOptions,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    onUndo = {
                        if (undoStack.isNotEmpty()) {
                            val prev = undoStack.removeAt(undoStack.lastIndex)
                            redoStack.add(draftFlow.value)
                            draftFlow.value = prev
                        }
                    },
                    onRedo = {
                        if (redoStack.isNotEmpty()) {
                            val next = redoStack.removeAt(redoStack.lastIndex)
                            undoStack.add(draftFlow.value)
                            draftFlow.value = next
                        }
                    }
                )
            }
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
    modifier: Modifier = Modifier,
    preview: SmartPlaylistPreview = SmartPlaylistPreview(matchingCount = liveCount),
    existingNamesLowercase: Set<String> = emptySet(),
    excludeOriginalName: String? = null,
    scopeOptions: SmartPlaylistScopeOptions = SmartPlaylistScopeOptions(),
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {}
) {
    var rulesExpanded by remember { mutableStateOf(true) }
    var advancedExpanded by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSecondarySortMenu by remember { mutableStateOf(false) }
    var showLimitSheet by remember { mutableStateOf(false) }
    var showPreviewSheet by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var scopePickerMode by remember { mutableStateOf<ScopePickerMode?>(null) }
    var ruleEditorTarget by remember { mutableStateOf<RuleEditorTarget?>(null) }
    var nameTouched by remember { mutableStateOf(isEditingExisting || draft.name.isNotBlank()) }

    val accent = if (draft.accentArgb != 0L) Color(draft.accentArgb) else MaterialTheme.colorScheme.primary
    val trimmedName = draft.name.trim()
    val excludeLower = excludeOriginalName?.trim()?.lowercase()
    val isDuplicateName = trimmedName.isNotEmpty() &&
        trimmedName.lowercase() in existingNamesLowercase &&
        trimmedName.lowercase() != excludeLower
    val isNameEmptyError = nameTouched && trimmedName.isEmpty()
    val isSaveEnabled = trimmedName.isNotEmpty() && !isDuplicateName

    ruleEditorTarget?.let { target ->
        SmartPlaylistRuleEditorSheet(
            initialRule = target.existingRule,
            onSave = { savedRule ->
                val nextGroups = updateGroupInTree(draft.groups, target.groupId) { group ->
                    val updatedRules = if (target.existingRule == null) {
                        group.rules + savedRule
                    } else {
                        group.rules.map { r -> if (r.id == savedRule.id) savedRule else r }
                    }
                    group.copy(rules = updatedRules)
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
            currentMaxDurationMinutes = draft.maxDurationMinutes,
            currentMode = draft.limitSelectionMode,
            onConfirm = { newLimit, newMaxDur, newMode ->
                onUpdateDraft(
                    draft.copy(
                        limit = newLimit,
                        maxDurationMinutes = newMaxDur,
                        limitSelectionMode = newMode
                    )
                )
                showLimitSheet = false
            },
            onDismiss = { showLimitSheet = false }
        )
    }

    if (showPreviewSheet) {
        SmartPreviewTracksSheet(
            preview = preview,
            onDismiss = { showPreviewSheet = false }
        )
    }

    if (showTemplatesSheet) {
        SmartTemplatesPickerSheet(
            onSelectTemplate = { tpl ->
                val built = tpl.build()
                onUpdateDraft(
                    draft.copy(
                        name = if (draft.name.isBlank()) built.name else draft.name,
                        groupMatchType = built.groupMatchType,
                        groups = built.groups,
                        limit = built.limit,
                        sortBy = built.sortBy,
                        iconKey = built.iconKey
                    )
                )
                if (draft.name.isBlank()) nameTouched = true
                showTemplatesSheet = false
            },
            onDismiss = { showTemplatesSheet = false }
        )
    }

    scopePickerMode?.let { mode ->
        ScopeMultiPickerSheet(
            mode = mode,
            scopeOptions = scopeOptions,
            draft = draft,
            onConfirm = { updated ->
                onUpdateDraft(updated)
                scopePickerMode = null
            },
            onDismiss = { scopePickerMode = null }
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, mikaGlassBorderBrush(accentTint = accent)),
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_playlist_builder_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(mikaGlassFillBrush(tintColor = accent, tintStrength = 0.06f))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row 1: Icon + Title + Undo/Redo + Collapse
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                            imageVector = smartPlaylistIconVector(draft.iconKey),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = if (isEditingExisting) "Edit Smart Playlist" else stringResource(R.string.smart_playlist_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (canUndo || canRedo) {
                        IconButton(
                            onClick = onUndo,
                            enabled = canUndo,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("smart_undo_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Restore,
                                contentDescription = "Undo",
                                tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onRedo,
                            enabled = canRedo,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("smart_redo_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Forward,
                                contentDescription = "Redo",
                                tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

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

                // Header Row 2: Horizontal live count/duration + Sort dropdown pill (never wraps vertically)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Rules & Settings",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )

                    // Sort By icon button using shared MikaDropdownMenu
                    Box {
                        androidx.compose.material3.IconButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("smart_sort_button")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = MikaIcons.Sort,
                                        contentDescription = "${stringResource(R.string.smart_playlist_sort_by)}: ${draft.sortBy.shortName}",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                        MikaDropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SmartSortOption.entries.forEach { option ->
                                val isSelected = option == draft.sortBy
                                MikaDropdownMenuItem(
                                    text = { Text(option.displayName) },
                                    selected = isSelected,
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = MikaIcons.Check,
                                                contentDescription = "Selected",
                                                tint = accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        onUpdateDraft(
                                            draft.copy(
                                                sortBy = option,
                                                sortAscending = option.defaultAscending
                                            )
                                        )
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Playlist Name field at TOP + Template shortcut chip
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = {
                        nameTouched = true
                        onUpdateDraft(draft.copy(name = it))
                    },
                    label = { Text(stringResource(R.string.smart_playlist_name_label)) },
                    placeholder = { Text("Enter smart playlist name...") },
                    singleLine = true,
                    isError = isDuplicateName || isNameEmptyError,
                    supportingText = when {
                        isDuplicateName -> {
                            {
                                Text(
                                    text = "A playlist with this name already exists",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.testTag("smart_name_error")
                                )
                            }
                        }
                        isNameEmptyError -> {
                            {
                                Text(
                                    text = "Name cannot be empty",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.testTag("smart_name_empty_error")
                                )
                            }
                        }
                        else -> null
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_playlist_name_input")
                )

                // Live Preview & Templates quick row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showPreviewSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("smart_live_preview_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Eye,
                                contentDescription = "Preview tracks",
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (preview.totalDurationMs > 0L) {
                                    "Preview $liveCount tracks · ${Formatters.formatDuration(preview.totalDurationMs)}"
                                } else {
                                    "Preview $liveCount tracks"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("smart_builder_live_count")
                            )
                            Icon(
                                imageVector = MikaIcons.ArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = { showTemplatesSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_templates_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.MagicPen,
                                contentDescription = "Templates",
                                tint = accent,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Templates",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = rulesExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Compact Top-level All / Any segmented toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Match groups",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            listOf(
                                MatchType.ALL to "All",
                                MatchType.ANY to "Any"
                            ).forEach { (type, label) ->
                                val selected = draft.groupMatchType == type
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (selected) accent else Color.Transparent)
                                        .clickable {
                                            onUpdateDraft(draft.copy(groupMatchType = type))
                                        }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                        .testTag(
                                            if (type == MatchType.ALL) "smart_group_match_all"
                                            else "smart_group_match_any"
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Groups list
                    if (draft.groups.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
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
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                RuleGroupCard(
                                    groupTagSuffix = "$groupIndex",
                                    displayIndex = groupIndex,
                                    totalSiblings = draft.groups.size,
                                    depth = 0,
                                    group = group,
                                    accent = accent,
                                    onToggleGroupMatch = { targetGroupId ->
                                        onUpdateDraft(
                                            draft.copy(
                                                groups = updateGroupInTree(draft.groups, targetGroupId) { g ->
                                                    val next = if (g.matchType == MatchType.ALL) MatchType.ANY else MatchType.ALL
                                                    g.copy(matchType = next)
                                                }
                                            )
                                        )
                                    },
                                    onAddRule = { targetGroupId ->
                                        ruleEditorTarget = RuleEditorTarget(groupId = targetGroupId, existingRule = null)
                                    },
                                    onEditRule = { targetGroupId, rule ->
                                        ruleEditorTarget = RuleEditorTarget(groupId = targetGroupId, existingRule = rule)
                                    },
                                    onDuplicateRule = { targetGroupId, rule ->
                                        onUpdateDraft(
                                            draft.copy(
                                                groups = updateGroupInTree(draft.groups, targetGroupId) { g ->
                                                    val copy = rule.copy(id = newSmartId())
                                                    g.copy(rules = g.rules + copy)
                                                }
                                            )
                                        )
                                    },
                                    onDeleteRule = { targetGroupId, ruleId ->
                                        onUpdateDraft(
                                            draft.copy(
                                                groups = updateGroupInTree(draft.groups, targetGroupId) { g ->
                                                    g.copy(rules = g.rules.filterNot { it.id == ruleId })
                                                }
                                            )
                                        )
                                    },
                                    onReorderRules = { targetGroupId, reordered ->
                                        onUpdateDraft(
                                            draft.copy(
                                                groups = updateGroupInTree(draft.groups, targetGroupId) { g ->
                                                    g.copy(rules = reordered)
                                                }
                                            )
                                        )
                                    },
                                    onAddNestedGroup = { parentGroupId ->
                                        val nested = RuleGroup(id = newSmartId(), matchType = MatchType.ANY)
                                        onUpdateDraft(
                                            draft.copy(
                                                groups = updateGroupInTree(draft.groups, parentGroupId) { g ->
                                                    g.copy(childGroups = g.childGroups + nested)
                                                }
                                            )
                                        )
                                    },
                                    onDeleteGroup = { targetGroupId ->
                                        onUpdateDraft(
                                            draft.copy(groups = removeGroupInTree(draft.groups, targetGroupId))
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

                    // Add Top-Level Group CTA button
                    Surface(
                        onClick = {
                            val newGroup = RuleGroup(
                                id = newSmartId(),
                                matchType = MatchType.ALL,
                                rules = emptyList()
                            )
                            onUpdateDraft(draft.copy(groups = draft.groups + newGroup))
                        },
                        shape = RoundedCornerShape(12.dp),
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

                    // Limit & Duration Cap row card
                    Surface(
                        onClick = { showLimitSheet = true },
                        shape = RoundedCornerShape(12.dp),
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
                                val limitParts = buildList {
                                    draft.limit?.let { add("$it Tracks") }
                                    draft.maxDurationMinutes?.let { add("Max ${it}m") }
                                }
                                val summaryText = if (limitParts.isEmpty()) {
                                    stringResource(R.string.smart_playlist_limit_none)
                                } else {
                                    "${limitParts.joinToString(" · ")} (${draft.limitSelectionMode.label})"
                                }
                                Text(
                                    text = summaryText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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

                    // Multi-level Sort, Scope, Auto-Update & Appearance expandable section
                    Surface(
                        onClick = { advancedExpanded = !advancedExpanded },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("smart_advanced_options_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Advanced,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sorting, Scope & Customization",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = buildString {
                                        append(draft.sortBy.shortName)
                                        append(if (draft.effectivePrimaryAscending()) " ↑" else " ↓")
                                        draft.secondarySortBy?.let { append(" → ${it.shortName}") }
                                        if (!draft.isAutoUpdate) append(" · Manual")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (advancedExpanded) MikaIcons.ArrowUp else MikaIcons.ArrowDown,
                                contentDescription = if (advancedExpanded) "Collapse options" else "Expand options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = advancedExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Sorting card
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Sorting & Order",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Primary: ${draft.sortBy.displayName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        FilterChip(
                                            selected = draft.effectivePrimaryAscending(),
                                            onClick = {
                                                onUpdateDraft(draft.copy(sortAscending = !draft.effectivePrimaryAscending()))
                                            },
                                            label = {
                                                Text(if (draft.effectivePrimaryAscending()) "Asc ↑" else "Desc ↓")
                                            },
                                            modifier = Modifier.testTag("smart_primary_sort_dir")
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            Surface(
                                                onClick = { showSecondarySortMenu = true },
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("smart_secondary_sort_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = MikaIcons.Sort,
                                                        contentDescription = null,
                                                        tint = accent,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Then by: ${draft.secondarySortBy?.shortName ?: "None"}",
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Icon(
                                                        imageVector = MikaIcons.ArrowDown,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            MikaDropdownMenu(
                                                expanded = showSecondarySortMenu,
                                                onDismissRequest = { showSecondarySortMenu = false }
                                            ) {
                                                MikaDropdownMenuItem(
                                                    text = { Text("None") },
                                                    selected = draft.secondarySortBy == null,
                                                    trailingIcon = if (draft.secondarySortBy == null) {
                                                        {
                                                            Icon(
                                                                imageVector = MikaIcons.Check,
                                                                contentDescription = "Selected",
                                                                tint = accent,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    } else null,
                                                    onClick = {
                                                        onUpdateDraft(draft.copy(secondarySortBy = null))
                                                        showSecondarySortMenu = false
                                                    }
                                                )
                                                SmartSortOption.entries.filter { it != SmartSortOption.RANDOM }.forEach { opt ->
                                                    val isSecSelected = draft.secondarySortBy == opt
                                                    MikaDropdownMenuItem(
                                                        text = { Text(opt.displayName) },
                                                        selected = isSecSelected,
                                                        trailingIcon = if (isSecSelected) {
                                                            {
                                                                Icon(
                                                                    imageVector = MikaIcons.Check,
                                                                    contentDescription = "Selected",
                                                                    tint = accent,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            }
                                                        } else null,
                                                        onClick = {
                                                            onUpdateDraft(
                                                                draft.copy(
                                                                    secondarySortBy = opt,
                                                                    secondarySortAscending = opt.defaultAscending
                                                                )
                                                            )
                                                            showSecondarySortMenu = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        if (draft.secondarySortBy != null) {
                                            FilterChip(
                                                selected = draft.effectiveSecondaryAscending(),
                                                onClick = {
                                                    onUpdateDraft(
                                                        draft.copy(secondarySortAscending = !draft.effectiveSecondaryAscending())
                                                    )
                                                },
                                                label = {
                                                    Text(if (draft.effectiveSecondaryAscending()) "Asc ↑" else "Desc ↓")
                                                },
                                                modifier = Modifier.testTag("smart_secondary_sort_dir")
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Shuffle matched results", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                            Text("Randomize playback order after filtering", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        MikaSwitch(
                                            checked = draft.shuffleResult,
                                            onCheckedChange = { onUpdateDraft(draft.copy(shuffleResult = it)) },
                                            modifier = Modifier.testTag("smart_shuffle_result_switch")
                                        )
                                    }
                                }
                            }

                            // Source Scope card
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Source Scope Filters",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = draft.includeFolders.isNotEmpty(),
                                            onClick = { scopePickerMode = ScopePickerMode.INCLUDE_FOLDERS },
                                            label = {
                                                Text(
                                                    if (draft.includeFolders.isEmpty()) "+ Include Folders"
                                                    else "Include Folders (${draft.includeFolders.size})"
                                                )
                                            },
                                            modifier = Modifier.testTag("scope_include_folders_btn")
                                        )
                                        FilterChip(
                                            selected = draft.excludeFolders.isNotEmpty(),
                                            onClick = { scopePickerMode = ScopePickerMode.EXCLUDE_FOLDERS },
                                            label = {
                                                Text(
                                                    if (draft.excludeFolders.isEmpty()) "Exclude Folders"
                                                    else "Exclude Folders (${draft.excludeFolders.size})"
                                                )
                                            },
                                            modifier = Modifier.testTag("scope_exclude_folders_btn")
                                        )
                                        FilterChip(
                                            selected = draft.includeAlbums.isNotEmpty(),
                                            onClick = { scopePickerMode = ScopePickerMode.INCLUDE_ALBUMS },
                                            label = {
                                                Text(
                                                    if (draft.includeAlbums.isEmpty()) "+ Albums"
                                                    else "Albums (${draft.includeAlbums.size})"
                                                )
                                            },
                                            modifier = Modifier.testTag("scope_include_albums_btn")
                                        )
                                        FilterChip(
                                            selected = draft.includeArtists.isNotEmpty(),
                                            onClick = { scopePickerMode = ScopePickerMode.INCLUDE_ARTISTS },
                                            label = {
                                                Text(
                                                    if (draft.includeArtists.isEmpty()) "+ Artists"
                                                    else "Artists (${draft.includeArtists.size})"
                                                )
                                            },
                                            modifier = Modifier.testTag("scope_include_artists_btn")
                                        )
                                    }
                                }
                            }

                            // Auto-update, Description, Icon & Accent customization
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Auto-update dynamically",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                            Text(
                                                text = if (draft.isAutoUpdate) "Live syncs with library changes" else "Frozen snapshot until manually refreshed",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        MikaSwitch(
                                            checked = draft.isAutoUpdate,
                                            onCheckedChange = { onUpdateDraft(draft.copy(isAutoUpdate = it)) },
                                            modifier = Modifier.testTag("smart_auto_update_switch")
                                        )
                                    }

                                    OutlinedTextField(
                                        value = draft.description,
                                        onValueChange = { onUpdateDraft(draft.copy(description = it)) },
                                        label = { Text("Description (optional)") },
                                        maxLines = 2,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("smart_description_input")
                                    )

                                    Text(
                                        text = "Badge Icon",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        smartIconChoices.forEach { (key, label) ->
                                            val selected = draft.iconKey == key
                                            Surface(
                                                onClick = { onUpdateDraft(draft.copy(iconKey = key)) },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (selected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                                ),
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("smart_icon_$key")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = smartPlaylistIconVector(key),
                                                        contentDescription = label,
                                                        tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = "Accent Color",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        smartAccentChoices.forEach { (argb, label) ->
                                            val selected = draft.accentArgb == argb
                                            val swatchColor = if (argb == 0L) MaterialTheme.colorScheme.primary else Color(argb)
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .clickable { onUpdateDraft(draft.copy(accentArgb = argb)) }
                                                    .testTag("smart_accent_${label.lowercase()}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(swatchColor)
                                                        .border(
                                                            width = if (selected) 2.5.dp else 1.dp,
                                                            color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.45f),
                                                            shape = CircleShape
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (selected) {
                                                        Icon(
                                                            imageVector = MikaIcons.Check,
                                                            contentDescription = "$label selected",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Cancel / Save buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onCancel,
                    shape = RoundedCornerShape(12.dp),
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
                    onClick = {
                        nameTouched = true
                        if (isSaveEnabled) onSave()
                    },
                    enabled = isSaveEnabled,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("smart_builder_save")
                ) {
                    Text(
                        text = stringResource(R.string.smart_playlist_save),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleGroupCard(
    groupTagSuffix: String,
    displayIndex: Int,
    totalSiblings: Int,
    depth: Int,
    group: RuleGroup,
    accent: Color,
    onToggleGroupMatch: (String) -> Unit,
    onAddRule: (String) -> Unit,
    onEditRule: (String, Rule) -> Unit,
    onDuplicateRule: (String, Rule) -> Unit,
    onDeleteRule: (String, String) -> Unit,
    onReorderRules: (String, List<Rule>) -> Unit,
    onAddNestedGroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onMoveGroup: (Int) -> Unit
) {
    var groupExpanded by remember { mutableStateOf(true) }

    val depthColor = when {
        depth == 0 -> MaterialTheme.colorScheme.surfaceContainer
        depth == 1 -> accent.copy(alpha = 0.08f)
        else -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f)
    }
    val depthAccentBar = when {
        depth == 0 -> Color.Transparent
        depth == 1 -> accent.copy(alpha = 0.85f)
        else -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f)
    }
    val depthBorder = when {
        depth == 0 -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        depth == 1 -> BorderStroke(1.dp, accent.copy(alpha = 0.42f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = depthColor,
        border = depthBorder,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_group_card_$groupTagSuffix")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    if (depth > 0) {
                        drawRect(
                            color = depthAccentBar,
                            topLeft = Offset.Zero,
                            size = Size(3.dp.toPx(), size.height)
                        )
                    }
                }
                .padding(start = if (depth > 0) 13.dp else 10.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Group Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (depth == 0) "${displayIndex + 1}" else "G${displayIndex + 1}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(2.dp)
                        .testTag("group_match_toggle_$groupTagSuffix"),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(MatchType.ALL to "All", MatchType.ANY to "Any").forEach { (type, label) ->
                        val active = group.matchType == type
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) accent else Color.Transparent)
                                .clickable {
                                    if (!active) onToggleGroupMatch(group.id)
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (active) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                if (depth == 0 && totalSiblings > 1) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            IconButton(
                                onClick = { if (displayIndex > 0) onMoveGroup(-1) },
                                enabled = displayIndex > 0,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.ArrowUp,
                                    contentDescription = "Reorder group up",
                                    tint = if (displayIndex > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { if (displayIndex < totalSiblings - 1) onMoveGroup(1) },
                                enabled = displayIndex < totalSiblings - 1,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.ArrowDown,
                                    contentDescription = "Reorder group down",
                                    tint = if (displayIndex < totalSiblings - 1) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                val collapseRotation by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (groupExpanded) 180f else 0f,
                    label = "group_collapse_rotation"
                )
                IconButton(
                    onClick = { groupExpanded = !groupExpanded },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.ArrowDown,
                        contentDescription = if (groupExpanded) "Collapse group" else "Expand group",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = collapseRotation }
                    )
                }

                IconButton(
                    onClick = { onDeleteGroup(group.id) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_group_$groupTagSuffix")
                ) {
                    Icon(
                        imageVector = MikaIcons.Trash,
                        contentDescription = "Delete group",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = groupExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (group.rules.isNotEmpty()) {
                        MikaReorderableColumn(
                            items = group.rules,
                            keySelector = { it.id },
                            accent = accent,
                            spacing = 8.dp,
                            allowLongPressDrag = true,
                            onReorder = { ordered -> onReorderRules(group.id, ordered) },
                            rowContainerColor = { rule, isDragging ->
                                when {
                                    isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    rule.hasIncompleteValue() -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
                                    !rule.isEnabled -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            },
                            rowBorder = { rule, isDragging ->
                                when {
                                    rule.hasIncompleteValue() -> BorderStroke(1.2.dp, MaterialTheme.colorScheme.error)
                                    isDragging -> BorderStroke(1.5.dp, accent)
                                    else -> BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                            },
                            rowModifier = { _, ruleIndex ->
                                Modifier.testTag("smart_rule_item_${groupTagSuffix}_${ruleIndex}")
                            }
                        ) { rule, ruleIndex, _, handleModifier ->
                            val isInvalid = rule.hasIncompleteValue()
                            val cardBgColor = when {
                                isInvalid -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.24f)
                                !rule.isEnabled -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    if (value == SwipeToDismissBoxValue.EndToStart) {
                                        onDeleteRule(group.id, rule.id)
                                        true
                                    } else false
                                }
                            )
                            SwipeToDismissBox(
                                state = dismissState,
                                enableDismissFromStartToEnd = false,
                                backgroundContent = {
                                    val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart ||
                                        dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                if (isSwiping) MaterialTheme.colorScheme.errorContainer
                                                else Color.Transparent
                                            )
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        if (isSwiping) {
                                            Icon(
                                                imageVector = MikaIcons.Trash,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(cardBgColor)
                                        .clickable { onEditRule(group.id, rule) }
                                        .padding(top = 8.dp, bottom = 2.dp, start = 4.dp, end = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(end = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        // Dedicated left drag-handle slot (always 48dp touch target)
                                        if (group.rules.size > 1) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .then(handleModifier),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = MikaIcons.DragHandle,
                                                    contentDescription = "Drag to reorder rule",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else {
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isInvalid) MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                                                    else accent.copy(alpha = 0.13f)
                                                )
                                        ) {
                                            Icon(
                                                imageVector = fieldTypeIcon(rule.field.type),
                                                contentDescription = null,
                                                tint = when {
                                                    isInvalid -> MaterialTheme.colorScheme.error
                                                    rule.isEnabled -> accent
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = rule.field.displayName,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = if (isInvalid) MaterialTheme.colorScheme.error
                                                    else if (rule.isEnabled) MaterialTheme.colorScheme.onSurface
                                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (rule.isNegated) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                                    ) {
                                                        Text(
                                                            text = "NOT",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                            color = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                                if (!rule.isEnabled) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                                                    ) {
                                                        Text(
                                                            text = "OFF",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = if (isInvalid) "Incomplete value · ${formatSmartRuleSummary(rule)}"
                                                else formatSmartRuleSummary(rule),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isInvalid) MaterialTheme.colorScheme.error
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    // Separated bottom-right action strip (Edit, Duplicate, Delete)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isInvalid) {
                                            Text(
                                                text = "Tap to fix",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onEditRule(group.id, rule) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("edit_rule_${groupTagSuffix}_${ruleIndex}")
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.Edit,
                                                contentDescription = "Edit rule",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDuplicateRule(group.id, rule) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("duplicate_rule_${groupTagSuffix}_${ruleIndex}")
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.Copy,
                                                contentDescription = "Duplicate rule",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteRule(group.id, rule.id) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("delete_rule_${groupTagSuffix}_${ruleIndex}")
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.Trash,
                                                contentDescription = "Remove rule",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Nested childGroups (up to depth 3) with progressive visual indent
                    if (group.childGroups.isNotEmpty()) {
                        val nestIndent = when (depth) {
                            0 -> 12.dp
                            else -> 14.dp
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = nestIndent),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            group.childGroups.forEachIndexed { childIdx, childGroup ->
                                RuleGroupCard(
                                    groupTagSuffix = "${groupTagSuffix}_${childIdx}",
                                    displayIndex = childIdx,
                                    totalSiblings = group.childGroups.size,
                                    depth = depth + 1,
                                    group = childGroup,
                                    accent = accent,
                                    onToggleGroupMatch = onToggleGroupMatch,
                                    onAddRule = onAddRule,
                                    onEditRule = onEditRule,
                                    onDuplicateRule = onDuplicateRule,
                                    onDeleteRule = onDeleteRule,
                                    onReorderRules = onReorderRules,
                                    onAddNestedGroup = onAddNestedGroup,
                                    onDeleteGroup = onDeleteGroup,
                                    onMoveGroup = {}
                                )
                            }
                        }
                    }

                    // Bottom row inside group: Dashed "Add Rule" + optional "+ Nested Group"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val dashColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAddRule(group.id) }
                                .testTag("add_rule_btn_$groupTagSuffix")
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
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.MagicPen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.smart_playlist_add_rule),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (depth < 2) {
                            OutlinedButton(
                                onClick = { onAddNestedGroup(group.id) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("add_nested_group_btn_$groupTagSuffix")
                            ) {
                                Icon(MikaIcons.Hierarchy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Subgroup", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LimitConfigSheet(
    currentLimit: Int?,
    currentMaxDurationMinutes: Int?,
    currentMode: LimitSelectionMode,
    onConfirm: (Int?, Int?, LimitSelectionMode) -> Unit,
    onDismiss: () -> Unit
) {
    var hasLimit by remember(currentLimit) { mutableStateOf(currentLimit != null && currentLimit > 0) }
    var limitText by remember(currentLimit) { mutableStateOf((currentLimit ?: 25).toString()) }
    var hasDurationLimit by remember(currentMaxDurationMinutes) {
        mutableStateOf(currentMaxDurationMinutes != null && currentMaxDurationMinutes > 0)
    }
    var durationText by remember(currentMaxDurationMinutes) {
        mutableStateOf((currentMaxDurationMinutes ?: 60).toString())
    }
    var selectionMode by remember(currentMode) { mutableStateOf(currentMode) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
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
                        text = if (hasLimit) "Keep up to specified track count" else stringResource(R.string.smart_playlist_limit_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MikaSwitch(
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Limit total duration (minutes)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = if (hasDurationLimit) "Cap playlist length in minutes" else "No duration limit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MikaSwitch(
                    checked = hasDurationLimit,
                    onCheckedChange = { hasDurationLimit = it },
                    modifier = Modifier.testTag("smart_duration_limit_toggle")
                )
            }

            if (hasDurationLimit) {
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { raw -> durationText = raw.filter { it.isDigit() } },
                    label = { Text("Max duration (min)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_duration_limit_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(15, 30, 60, 120).forEach { mins ->
                        FilterChip(
                            selected = durationText == mins.toString(),
                            onClick = { durationText = mins.toString() },
                            label = { Text("${mins}m") }
                        )
                    }
                }
            }

            if (hasLimit || hasDurationLimit) {
                Text(
                    text = "Selection Mode",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LimitSelectionMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectionMode == mode,
                            onClick = { selectionMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("limit_mode_${mode.name.lowercase()}")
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
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.smart_playlist_cancel), fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        val finalLimit = if (hasLimit) (limitText.toIntOrNull() ?: 25).coerceAtLeast(1) else null
                        val finalDuration = if (hasDurationLimit) (durationText.toIntOrNull() ?: 60).coerceAtLeast(1) else null
                        onConfirm(finalLimit, finalDuration, selectionMode)
                    },
                    shape = RoundedCornerShape(12.dp),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartPreviewTracksSheet(
    preview: SmartPlaylistPreview,
    onDismiss: () -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Live Match Preview (${preview.matchingCount} tracks)",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            if (preview.totalDurationMs > 0L) {
                Text(
                    text = "Total duration: ${Formatters.formatDuration(preview.totalDurationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (preview.previewSongs.isEmpty()) {
                Text(
                    text = stringResource(R.string.smart_playlist_empty_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(preview.previewSongs, key = { it.id }) { song ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TrackArtwork(
                                song = song,
                                cornerRadius = 8.dp,
                                modifier = Modifier.size(44.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${song.artist} · ${Formatters.formatDuration(song.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartTemplatesPickerSheet(
    onSelectTemplate: (dev.sagor.mika.model.SmartPlaylistTemplate) -> Unit,
    onDismiss: () -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Smart Playlist Templates",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(smartPlaylistTemplates, key = { it.id }) { tpl ->
                    Surface(
                        onClick = { onSelectTemplate(tpl) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_template_${tpl.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tpl.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = tpl.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class ScopePickerMode(val title: String) {
    INCLUDE_FOLDERS("Include Folders"),
    EXCLUDE_FOLDERS("Exclude Folders"),
    INCLUDE_ALBUMS("Include Albums"),
    INCLUDE_ARTISTS("Include Artists")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScopeMultiPickerSheet(
    mode: ScopePickerMode,
    scopeOptions: SmartPlaylistScopeOptions,
    draft: SmartPlaylist,
    onConfirm: (SmartPlaylist) -> Unit,
    onDismiss: () -> Unit
) {
    val allEntries: List<Pair<String, String>> = remember(mode, scopeOptions) {
        when (mode) {
            ScopePickerMode.INCLUDE_FOLDERS, ScopePickerMode.EXCLUDE_FOLDERS -> scopeOptions.folders
            ScopePickerMode.INCLUDE_ALBUMS -> scopeOptions.albums.map { it to it }
            ScopePickerMode.INCLUDE_ARTISTS -> scopeOptions.artists.map { it to it }
        }
    }
    val initialSelected = remember(mode, draft) {
        when (mode) {
            ScopePickerMode.INCLUDE_FOLDERS -> draft.includeFolders.toSet()
            ScopePickerMode.EXCLUDE_FOLDERS -> draft.excludeFolders.toSet()
            ScopePickerMode.INCLUDE_ALBUMS -> draft.includeAlbums.toSet()
            ScopePickerMode.INCLUDE_ARTISTS -> draft.includeArtists.toSet()
        }
    }
    var selectedValues by remember(mode, draft) { mutableStateOf(initialSelected) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(allEntries, search) {
        if (search.isBlank()) allEntries
        else allEntries.filter { (key, label) ->
            label.contains(search, ignoreCase = true) || key.contains(search, ignoreCase = true)
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${mode.title} (${selectedValues.size})",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                if (selectedValues.isNotEmpty()) {
                    TextButton(onClick = { selectedValues = emptySet() }) {
                        Text("Clear")
                    }
                }
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Filter...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filtered, key = { it.first }) { (key, label) ->
                    val checked = key in selectedValues
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedValues = if (checked) selectedValues - key else selectedValues + key
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                            if (label != key) {
                                Text(key, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.smart_playlist_cancel), fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        val list = selectedValues.toList()
                        val updated = when (mode) {
                            ScopePickerMode.INCLUDE_FOLDERS -> draft.copy(includeFolders = list)
                            ScopePickerMode.EXCLUDE_FOLDERS -> draft.copy(excludeFolders = list)
                            ScopePickerMode.INCLUDE_ALBUMS -> draft.copy(includeAlbums = list)
                            ScopePickerMode.INCLUDE_ARTISTS -> draft.copy(includeArtists = list)
                        }
                        onConfirm(updated)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.smart_playlist_rule_apply), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun updateGroupInTree(
    groups: List<RuleGroup>,
    targetId: String,
    transform: (RuleGroup) -> RuleGroup
): List<RuleGroup> = groups.map { group ->
    val updatedSelf = if (group.id == targetId) transform(group) else group
    if (updatedSelf.childGroups.isEmpty()) updatedSelf
    else updatedSelf.copy(childGroups = updateGroupInTree(updatedSelf.childGroups, targetId, transform))
}

private fun removeGroupInTree(
    groups: List<RuleGroup>,
    targetId: String
): List<RuleGroup> = groups
    .filterNot { it.id == targetId }
    .map { group ->
        if (group.childGroups.isEmpty()) group
        else group.copy(childGroups = removeGroupInTree(group.childGroups, targetId))
    }

private data class RuleEditorTarget(
    val groupId: String,
    val existingRule: Rule?
)

// NOTE: intentionally starts completely empty (no name, no groups/rules pre-filled).
// A brand-new Smart Playlist should be a blank slate; only editing an EXISTING
// Smart Playlist (see initialPlaylist above) should ever show pre-filled rules.
fun defaultNewSmartPlaylist(): SmartPlaylist = SmartPlaylist(
    id = newSmartId(),
    name = "",
    groupMatchType = MatchType.ALL,
    groups = emptyList(),
    limit = null,
    sortBy = SmartSortOption.DATE_ADDED_DESC
)
