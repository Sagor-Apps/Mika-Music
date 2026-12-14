package dev.sagor.mika.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.ui.icons.MikaIcons

/**
 * Shared drag-and-drop reorderable list for Statistics sections.
 * Supports immediate drag via the drag handle icon or long-press drag anywhere on the row,
 * smooth animated displacement, haptic feedback on pickup/swap/drop, and visibility toggling.
 */
@Composable
fun StatsSectionReorderList(
    orderedSections: List<StatsSectionId>,
    hiddenSections: Set<StatsSectionId>,
    accent: Color,
    useCheckboxVisibilityToggle: Boolean,
    rowTestTagPrefix: String? = null,
    onToggleSectionHidden: (StatsSectionId) -> Unit,
    onReorderSections: (List<StatsSectionId>) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val spacingPx = with(density) { 6.dp.toPx() }
    val itemHeights = remember { mutableStateMapOf<StatsSectionId, Int>() }

    var draftOrder by remember { mutableStateOf(orderedSections) }
    var draggedItem by remember { mutableStateOf<StatsSectionId?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(orderedSections) {
        if (draggedItem == null) {
            draftOrder = orderedSections
        }
    }

    val currentOnReorder by rememberUpdatedState(onReorderSections)
    val visibleCount = remember(draftOrder, hiddenSections) {
        draftOrder.count { it !in hiddenSections }
    }

    fun startDrag(item: StatsSectionId) {
        draggedItem = item
        dragOffsetY = 0f
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun updateDrag(deltaY: Float) {
        val active = draggedItem ?: return
        val currentIdx = draftOrder.indexOf(active)
        if (currentIdx < 0) return

        dragOffsetY += deltaY
        val activeH = (itemHeights[active] ?: 140).toFloat()

        var updatedIdx = currentIdx
        while (updatedIdx < draftOrder.lastIndex) {
            val nextItem = draftOrder[updatedIdx + 1]
            val nextSpan = (itemHeights[nextItem]?.toFloat() ?: activeH) + spacingPx
            if (dragOffsetY > nextSpan * 0.52f) {
                val mutable = draftOrder.toMutableList()
                mutable[updatedIdx] = nextItem
                mutable[updatedIdx + 1] = active
                draftOrder = mutable
                dragOffsetY -= nextSpan
                updatedIdx++
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else {
                break
            }
        }
        while (updatedIdx > 0) {
            val prevItem = draftOrder[updatedIdx - 1]
            val prevSpan = (itemHeights[prevItem]?.toFloat() ?: activeH) + spacingPx
            if (dragOffsetY < -prevSpan * 0.52f) {
                val mutable = draftOrder.toMutableList()
                mutable[updatedIdx] = prevItem
                mutable[updatedIdx - 1] = active
                draftOrder = mutable
                dragOffsetY += prevSpan
                updatedIdx--
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else {
                break
            }
        }
    }

    fun finishDrag() {
        val committed = draftOrder
        draggedItem = null
        dragOffsetY = 0f
        currentOnReorder(committed)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        draftOrder.forEach { sectionId ->
            key(sectionId) {
                val isDragging = draggedItem == sectionId
                val isVisible = sectionId !in hiddenSections
                val isLastVisible = isVisible && visibleCount <= 1

                val animatedScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.025f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "stats_drag_scale"
                )
                val animatedElevation by animateDpAsState(
                    targetValue = if (isDragging) 10.dp else 0.dp,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "stats_drag_elev"
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                        !isVisible -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        width = if (isDragging) 1.5.dp else 1.dp,
                        color = if (isDragging) {
                            accent.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isVisible) 0.5f else 0.25f)
                        }
                    ),
                    shadowElevation = animatedElevation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .zIndex(if (isDragging) 10f else 0f)
                        .onSizeChanged { size -> itemHeights[sectionId] = size.height }
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = animatedScale
                            scaleY = animatedScale
                        }
                        .pointerInput(sectionId) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { startDrag(sectionId) },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    updateDrag(dragAmount.y)
                                },
                                onDragEnd = { finishDrag() },
                                onDragCancel = { finishDrag() }
                            )
                        }
                        .then(
                            if (rowTestTagPrefix != null) {
                                Modifier.testTag("${rowTestTagPrefix}${sectionId.name.lowercase()}")
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isLastVisible) { onToggleSectionHidden(sectionId) }
                            .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .pointerInput(sectionId) {
                                    detectDragGestures(
                                        onDragStart = { startDrag(sectionId) },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            updateDrag(dragAmount.y)
                                        },
                                        onDragEnd = { finishDrag() },
                                        onDragCancel = { finishDrag() }
                                    )
                                }
                                .testTag("stats_drag_handle_${sectionId.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.DragHandle,
                                contentDescription = "Drag to reorder ${sectionId.label}",
                                tint = if (isDragging) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Text(
                            text = sectionId.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isVisible) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        if (useCheckboxVisibilityToggle) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Checkbox(
                                    checked = isVisible,
                                    enabled = !isLastVisible,
                                    onCheckedChange = { if (!isLastVisible) onToggleSectionHidden(sectionId) }
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { if (!isLastVisible) onToggleSectionHidden(sectionId) },
                                enabled = !isLastVisible,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isVisible) MikaIcons.Eye else MikaIcons.EyeSlash,
                                    contentDescription = if (isVisible) "Hide ${sectionId.label}" else "Show ${sectionId.label}",
                                    tint = if (isVisible) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
