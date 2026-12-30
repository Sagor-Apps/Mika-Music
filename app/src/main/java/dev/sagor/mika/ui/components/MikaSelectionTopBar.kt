package dev.sagor.mika.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.ui.icons.MikaIcons
import kotlinx.coroutines.launch
import kotlin.math.abs

data class MikaSelectionAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val isDestructive: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

/**
 * Unified multi-selection contextual top bar used across Library, Home, Folders, Search,
 * Album, Artist, Genre, Playlist, Collection, Videos, Trash, and Hidden screens.
 */
@Composable
fun MikaSelectionTopBar(
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onSelectAllVisible: () -> Unit,
    onInvertSelection: (() -> Unit)? = null,
    onBulkFavorite: (() -> Unit)? = null,
    onBulkEditTags: (() -> Unit)? = null,
    onBulkAddToQueue: (() -> Unit)? = null,
    onBulkAddToPlaylist: (() -> Unit)? = null,
    onBulkCopyOrMove: (() -> Unit)? = null,
    onBulkHide: (() -> Unit)? = null,
    onBulkMoveToTrash: (() -> Unit)? = null,
    onBulkShare: (() -> Unit)? = null,
    onBulkMoreActions: (() -> Unit)? = null,
    totalVisibleCount: Int? = null,
    dragSelectActive: Boolean = false,
    onToggleDragSelect: (() -> Unit)? = null,
    showQuickActionsInTopBar: Boolean = false,
    applyStatusBarsPadding: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("mika_selection_top_bar")
    ) {
        val rowMod = if (applyStatusBarsPadding) {
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp)
        }
        Row(
            modifier = rowMod,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MikaTooltipIconButton(
                description = "Cancel selection",
                onClick = onClearSelection,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("selection_clear_button")
            ) {
                Icon(MikaIcons.Close, contentDescription = "Cancel selection", modifier = Modifier.size(22.dp))
            }
            Text(
                text = if (totalVisibleCount != null && totalVisibleCount > 0) {
                    "$selectedCount / $totalVisibleCount"
                } else {
                    "$selectedCount selected"
                },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 6.dp)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onToggleDragSelect != null) {
                    Surface(
                        onClick = onToggleDragSelect,
                        shape = RoundedCornerShape(50),
                        color = if (dragSelectActive) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (dragSelectActive) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("selection_drag_toggle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.DragHandle,
                                contentDescription = "Toggle drag select",
                                tint = if (dragSelectActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Drag",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (dragSelectActive) accent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                MikaTooltipIconButton(
                    description = "Select all",
                    onClick = onSelectAllVisible,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("selection_select_all_button")
                ) {
                    Icon(MikaIcons.SelectAll, contentDescription = "Select all", modifier = Modifier.size(22.dp))
                }
                if (onInvertSelection != null) {
                    MikaTooltipIconButton(
                        description = "Invert selection",
                        onClick = onInvertSelection,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("selection_invert_button")
                    ) {
                        Icon(MikaIcons.InvertSelection, contentDescription = "Invert selection", modifier = Modifier.size(22.dp))
                    }
                }
                if (showQuickActionsInTopBar) {
                    onBulkFavorite?.let { action ->
                        MikaTooltipIconButton(
                            description = "Favorite selected",
                            onClick = action,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(MikaIcons.HeartBold, contentDescription = "Favorite selected", modifier = Modifier.size(22.dp))
                        }
                    }
                    onBulkEditTags?.let { action ->
                        MikaTooltipIconButton(
                            description = "Edit tags",
                            onClick = action,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("bulk_edit_tags_button")
                        ) {
                            Icon(MikaIcons.TagEdit, contentDescription = "Edit tags for selected", modifier = Modifier.size(22.dp))
                        }
                    }
                    onBulkAddToQueue?.let { action ->
                        MikaTooltipIconButton(
                            description = "Add to queue",
                            onClick = action,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(MikaIcons.Queue, contentDescription = "Add selected to queue", modifier = Modifier.size(22.dp))
                        }
                    }
                    onBulkAddToPlaylist?.let { action ->
                        MikaTooltipIconButton(
                            description = "Add to playlist",
                            onClick = action,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(MikaIcons.PlaylistAdd, contentDescription = "Add selected to playlist", modifier = Modifier.size(22.dp))
                        }
                    }
                    onBulkCopyOrMove?.let { action ->
                        MikaTooltipIconButton(
                            description = "Copy or move to folder",
                            onClick = action,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("bulk_copy_move_button")
                        ) {
                            Icon(MikaIcons.FolderAdd, contentDescription = "Copy or move selected to folder", modifier = Modifier.size(22.dp))
                        }
                    }
                    onBulkShare?.let { action ->
                        MikaTooltipIconButton(
                            description = "Share selected",
                            onClick = action,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("bulk_share_button")
                        ) {
                            Icon(MikaIcons.Share, contentDescription = "Share selected", modifier = Modifier.size(22.dp))
                        }
                    }
                    onBulkHide?.let { action ->
                        MikaTooltipIconButton(
                            description = "Hide selected",
                            onClick = action,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("bulk_hide_button")
                        ) {
                            Icon(MikaIcons.EyeSlash, contentDescription = "Hide selected", modifier = Modifier.size(22.dp))
                        }
                    }
                    onBulkMoveToTrash?.let { action ->
                        MikaTooltipIconButton(
                            description = "Delete",
                            onClick = action,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                MikaIcons.Trash,
                                contentDescription = "Delete selected",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
                onBulkMoreActions?.let { action ->
                    MikaTooltipIconButton(
                        description = "More batch actions",
                        onClick = action,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bulk_more_actions_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.MoreVert,
                            contentDescription = "More batch actions",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Ergonomic floating bottom action dock shown whenever multi-select marking is active.
 */
@Composable
fun MikaSelectionBottomBar(
    visible: Boolean,
    actions: List<MikaSelectionAction>,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val danger = MaterialTheme.colorScheme.error
    AnimatedVisibility(
        visible = visible && actions.isNotEmpty(),
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(0.8.dp, accent.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mika_selection_bottom_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                actions.forEach { action ->
                    val tint = when {
                        !action.enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        action.isDestructive -> danger
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (action.isDestructive) {
                            danger.copy(alpha = 0.10f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 60.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = action.enabled, onClick = action.onClick)
                            .testTag("selection_bottom_${action.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.label,
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = tint,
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

/**
 * Enables smooth vertical drag-select sweeping across [LazyListState] items:
 * - Always active when dragging vertically on the leading 56dp selection gutter while in selection mode
 * - Active anywhere horizontally across the list when [dragSelectModeEnabled] is true
 */
@Composable
fun <K> Modifier.mikaDragSelectVertical(
    listState: LazyListState,
    orderedKeys: List<K>,
    selectedKeys: Set<K>,
    isSelectionMode: Boolean,
    dragSelectModeEnabled: Boolean,
    itemIndexOffset: Int = 0,
    onSelectionChange: (Set<K>) -> Unit
): Modifier {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val gutterWidthPx = with(density) { 56.dp.toPx() }
    val autoScrollBandPx = with(density) { 52.dp.toPx() }
    val latestOrderedKeys by rememberUpdatedState(orderedKeys)
    val latestSelectedKeys by rememberUpdatedState(selectedKeys)
    val latestOnSelectionChange by rememberUpdatedState(onSelectionChange)

    if (!isSelectionMode || orderedKeys.isEmpty()) return this

    return this.pointerInput(isSelectionMode, dragSelectModeEnabled, itemIndexOffset) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val inGutter = down.position.x <= gutterWidthPx
            if (!dragSelectModeEnabled && !inGutter) return@awaitEachGesture

            val touchSlop = viewConfiguration.touchSlop.coerceAtLeast(8f)
            var dragStarted = dragSelectModeEnabled
            var dragSelectAdds = true
            var lastKeyIndex = -1
            val currentSelection = latestSelectedKeys.toMutableSet()

            fun findKeyIndexAtY(y: Float): Int? {
                val visible = listState.layoutInfo.visibleItemsInfo
                val hit = visible.firstOrNull { info ->
                    val top = info.offset.toFloat()
                    val bottom = (info.offset + info.size).toFloat()
                    y in top..bottom
                } ?: return null
                val keyIdx = hit.index - itemIndexOffset
                return keyIdx.takeIf { it in latestOrderedKeys.indices }
            }

            fun applyRange(fromIdx: Int, toIdx: Int) {
                val start = minOf(fromIdx, toIdx).coerceIn(0, latestOrderedKeys.lastIndex)
                val end = maxOf(fromIdx, toIdx).coerceIn(0, latestOrderedKeys.lastIndex)
                for (i in start..end) {
                    val key = latestOrderedKeys[i]
                    if (dragSelectAdds) currentSelection.add(key) else currentSelection.remove(key)
                }
                latestOnSelectionChange(currentSelection.toSet())
            }

            if (dragStarted) {
                findKeyIndexAtY(down.position.y)?.let { startIdx ->
                    dragSelectAdds = latestOrderedKeys[startIdx] !in latestSelectedKeys
                    lastKeyIndex = startIdx
                    applyRange(startIdx, startIdx)
                }
            }

            var totalDx = 0f
            var totalDy = 0f
            while (true) {
                val event = awaitPointerEvent()
                val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!ch.pressed) break

                val delta = ch.positionChange()
                totalDx += delta.x
                totalDy += delta.y

                if (!dragStarted) {
                    if (abs(totalDy) > touchSlop && abs(totalDy) >= abs(totalDx)) {
                        dragStarted = true
                        findKeyIndexAtY(down.position.y)?.let { startIdx ->
                            dragSelectAdds = latestOrderedKeys[startIdx] !in latestSelectedKeys
                            lastKeyIndex = startIdx
                            applyRange(startIdx, startIdx)
                        }
                    } else if (abs(totalDx) > touchSlop * 1.5f) {
                        return@awaitEachGesture
                    }
                }

                if (dragStarted) {
                    ch.consume()
                    val y = ch.position.y.coerceIn(0f, size.height.toFloat())
                    val keyIdx = findKeyIndexAtY(y)
                    if (keyIdx != null) {
                        val anchor = if (lastKeyIndex >= 0) lastKeyIndex else keyIdx
                        applyRange(anchor, keyIdx)
                        lastKeyIndex = keyIdx
                    }
                    val viewHeight = size.height.toFloat()
                    if (y < autoScrollBandPx) {
                        scope.launch { listState.scrollBy(-18f) }
                    } else if (y > viewHeight - autoScrollBandPx) {
                        scope.launch { listState.scrollBy(18f) }
                    }
                }
            }
        }
    }
}
