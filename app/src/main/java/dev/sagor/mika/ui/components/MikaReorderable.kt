package dev.sagor.mika.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.mikaScaledIcon
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Unified, responsive drag-and-drop reorder state shared across all reorderable lists
 * in Mika Player (bounded Columns and scrollable LazyColumns).
 */
@Stable
class MikaReorderableState<T>(
    initialItems: List<T>,
    private val keySelector: (T) -> Any,
    private val haptic: HapticFeedback,
    private val spacingPx: Float,
    private val lazyListState: LazyListState? = null,
    private val maxMovableIndex: () -> Int = { Int.MAX_VALUE },
    private val onCommitOrder: (ordered: List<T>, startIndex: Int, endIndex: Int) -> Unit
) {
    val items: SnapshotStateList<T> = mutableStateListOf<T>().apply { addAll(initialItems) }
    val itemHeights = mutableStateMapOf<Any, Int>()

    var draggingKey by mutableStateOf<Any?>(null)
        private set
    var dragStartIndex by mutableIntStateOf(-1)
        private set
    var dragCurrentIndex by mutableIntStateOf(-1)
        private set
    var dragOffsetY by mutableFloatStateOf(0f)
        private set

    var fallbackItemHeightPx by mutableFloatStateOf(148f)

    private var pendingCommitKeys: List<Any>? = null
    private var pendingCommitDeadlineMs by mutableLongStateOf(0L)
    private var latestCommitCallback: (List<T>, Int, Int) -> Unit = onCommitOrder
    private var latestMaxMovableIndex: () -> Int = maxMovableIndex

    fun updateCallbacks(
        onCommit: (ordered: List<T>, startIndex: Int, endIndex: Int) -> Unit,
        maxIdxProvider: () -> Int
    ) {
        latestCommitCallback = onCommit
        latestMaxMovableIndex = maxIdxProvider
    }

    suspend fun syncWithExternal(externalItems: List<T>) {
        if (draggingKey != null) return
        val externalKeys = externalItems.map(keySelector)
        val pending = pendingCommitKeys
        if (pending != null) {
            if (externalKeys == pending) {
                pendingCommitKeys = null
                if (items.toList() != externalItems) {
                    items.clear()
                    items.addAll(externalItems)
                }
                return
            }
            val remainingMs = pendingCommitDeadlineMs - SystemClock.elapsedRealtime()
            if (remainingMs > 0L) {
                delay(remainingMs)
                if (draggingKey == null && pendingCommitKeys != null) {
                    pendingCommitKeys = null
                    if (items.map(keySelector) != externalKeys || items.toList() != externalItems) {
                        items.clear()
                        items.addAll(externalItems)
                    }
                }
                return
            } else {
                pendingCommitKeys = null
            }
        }
        if (items.map(keySelector) != externalKeys || items.toList() != externalItems) {
            items.clear()
            items.addAll(externalItems)
        }
    }

    fun startDrag(itemKey: Any): Boolean {
        val idx = items.indexOfFirst { keySelector(it) == itemKey }
        if (idx < 0) return false
        val maxIdx = latestMaxMovableIndex().coerceAtMost(items.lastIndex)
        if (idx > maxIdx) return false
        draggingKey = itemKey
        dragStartIndex = idx
        dragCurrentIndex = idx
        dragOffsetY = 0f
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        return true
    }

    fun updateDrag(deltaY: Float) {
        val activeKey = draggingKey ?: return
        val list = lazyListState
        dragOffsetY += deltaY

        val maxAllowedIdx = latestMaxMovableIndex().coerceIn(0, items.lastIndex.coerceAtLeast(0))
        if (list != null) {
            val visible = list.layoutInfo.visibleItemsInfo
            val activeInfo = visible.firstOrNull { it.key == activeKey }
            if (activeInfo != null) {
                var virtualOffset = activeInfo.offset.toFloat()
                while (true) {
                    val cur = items.indexOfFirst { keySelector(it) == activeKey }
                    if (cur !in 0 until maxAllowedIdx) break
                    val nextKey = keySelector(items[cur + 1])
                    val nextLayout = visible.firstOrNull { it.key == nextKey } ?: break
                    val center = virtualOffset + dragOffsetY + activeInfo.size / 2f
                    if (center > nextLayout.offset + nextLayout.size / 2f) {
                        val deltaOffset = (nextLayout.offset - virtualOffset).coerceAtLeast(1f)
                        val moved = items.removeAt(cur)
                        items.add(cur + 1, moved)
                        dragCurrentIndex = cur + 1
                        dragOffsetY -= deltaOffset
                        virtualOffset += deltaOffset
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else break
                }
                while (true) {
                    val cur = items.indexOfFirst { keySelector(it) == activeKey }
                    if (cur <= 0) break
                    val prevKey = keySelector(items[cur - 1])
                    val prevLayout = visible.firstOrNull { it.key == prevKey } ?: break
                    val center = virtualOffset + dragOffsetY + activeInfo.size / 2f
                    if (center < prevLayout.offset + prevLayout.size / 2f) {
                        val deltaOffset = (virtualOffset - prevLayout.offset).coerceAtLeast(1f)
                        val moved = items.removeAt(cur)
                        items.add(cur - 1, moved)
                        dragCurrentIndex = cur - 1
                        dragOffsetY += deltaOffset
                        virtualOffset -= deltaOffset
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else break
                }
                return
            }
        }

        // Measured-height fallback (used by Column lists and off-viewport LazyColumn safety)
        val cur = items.indexOfFirst { keySelector(it) == activeKey }
        if (cur < 0) return
        val activeH = (itemHeights[activeKey]?.toFloat() ?: fallbackItemHeightPx).coerceAtLeast(48f)
        swapByHeightFallback(activeKey, activeH, maxAllowedIdx)
    }

    private fun swapByHeightFallback(activeKey: Any, activeH: Float, maxAllowedIdx: Int) {
        var cur = items.indexOfFirst { keySelector(it) == activeKey }
        if (cur < 0) return
        while (cur < maxAllowedIdx) {
            val nextItem = items[cur + 1]
            val nextSpan = (itemHeights[keySelector(nextItem)]?.toFloat() ?: activeH) + spacingPx
            if (dragOffsetY > nextSpan * 0.52f) {
                val activeItem = items.removeAt(cur)
                items.add(cur + 1, activeItem)
                dragCurrentIndex = cur + 1
                dragOffsetY -= nextSpan
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                cur++
            } else {
                break
            }
        }
        while (cur > 0) {
            val prevItem = items[cur - 1]
            val prevSpan = (itemHeights[keySelector(prevItem)]?.toFloat() ?: activeH) + spacingPx
            if (dragOffsetY < -prevSpan * 0.52f) {
                val activeItem = items.removeAt(cur)
                items.add(cur - 1, activeItem)
                dragCurrentIndex = cur - 1
                dragOffsetY += prevSpan
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                cur--
            } else {
                break
            }
        }
    }

    fun applyScrollCompensation(scrolledPx: Float) {
        if (draggingKey == null || abs(scrolledPx) <= 0.5f) return
        updateDrag(scrolledPx)
    }

    fun finishDrag() {
        val activeKey = draggingKey ?: return
        val start = dragStartIndex
        val end = items.indexOfFirst { keySelector(it) == activeKey }.takeIf { it >= 0 } ?: dragCurrentIndex
        val snapshot = items.toList()
        draggingKey = null
        dragStartIndex = -1
        dragCurrentIndex = -1
        dragOffsetY = 0f
        if (start >= 0 && end >= 0 && start != end) {
            pendingCommitKeys = snapshot.map(keySelector)
            pendingCommitDeadlineMs = SystemClock.elapsedRealtime() + 900L
            latestCommitCallback(snapshot, start, end)
        }
    }

    fun isDraggingKey(itemKey: Any): Boolean = draggingKey == itemKey
}

@Composable
fun <T> rememberMikaReorderableState(
    items: List<T>,
    keySelector: (T) -> Any,
    spacing: Dp = 6.dp,
    lazyListState: LazyListState? = null,
    maxMovableIndex: () -> Int = { Int.MAX_VALUE },
    onCommitOrder: (ordered: List<T>, startIndex: Int, endIndex: Int) -> Unit
): MikaReorderableState<T> {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val spacingPx = with(density) { spacing.toPx() }
    val state = remember(lazyListState) {
        MikaReorderableState(
            initialItems = items,
            keySelector = keySelector,
            haptic = haptic,
            spacingPx = spacingPx,
            lazyListState = lazyListState,
            maxMovableIndex = maxMovableIndex,
            onCommitOrder = onCommitOrder
        )
    }
    state.updateCallbacks(onCommitOrder, maxMovableIndex)

    LaunchedEffect(items, state.draggingKey) {
        state.syncWithExternal(items)
    }

    if (lazyListState != null) {
        LaunchedEffect(state.draggingKey) {
            val activeKey = state.draggingKey ?: return@LaunchedEffect
            val edgeThresholdPx = with(density) { 48.dp.toPx() }
            val maxScrollPerFramePx = with(density) { 10.dp.toPx() }
            while (state.draggingKey == activeKey) {
                val layoutInfo = lazyListState.layoutInfo
                val activeInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeKey }
                if (activeInfo != null) {
                    val viewportStart = layoutInfo.viewportStartOffset.toFloat()
                    val viewportEnd = layoutInfo.viewportEndOffset.toFloat()
                    val visualTop = activeInfo.offset + state.dragOffsetY
                    val visualBottom = visualTop + activeInfo.size
                    val delta = when {
                        visualBottom > viewportEnd - edgeThresholdPx -> {
                            val ratio = ((visualBottom - (viewportEnd - edgeThresholdPx)) / edgeThresholdPx)
                                .coerceIn(0f, 1.5f)
                            maxScrollPerFramePx * ratio
                        }
                        visualTop < viewportStart + edgeThresholdPx -> {
                            val ratio = (((viewportStart + edgeThresholdPx) - visualTop) / edgeThresholdPx)
                                .coerceIn(0f, 1.5f)
                            -maxScrollPerFramePx * ratio
                        }
                        else -> 0f
                    }
                    if (abs(delta) > 0.5f) {
                        val consumed = lazyListState.scrollBy(delta)
                        if (abs(consumed) > 0.5f) {
                            state.applyScrollCompensation(consumed)
                        }
                    }
                }
                delay(16L)
            }
        }
    }

    return state
}

/**
 * Immediate pointer drag-handle modifier using root coordinates so swapping items inside
 * scrollable/column containers never causes jitter or drift.
 */
fun <T> Modifier.mikaReorderHandleDrag(
    state: MikaReorderableState<T>,
    itemKey: Any,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this
    val latestState by rememberUpdatedState(state)
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    onGloballyPositioned { handleCoords = it }
        .pointerInput(itemKey) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!latestState.startDrag(itemKey)) return@awaitEachGesture
                down.consume()
                var lastRootY = handleCoords?.localToRoot(down.position)?.y ?: down.position.y
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                        if (!change.pressed) break
                        val curRootY = handleCoords?.localToRoot(change.position)?.y ?: change.position.y
                        val dy = curRootY - lastRootY
                        lastRootY = curRootY
                        change.consume()
                        latestState.updateDrag(dy)
                    }
                } finally {
                    latestState.finishDrag()
                }
            }
        }
}

/**
 * Long-press drag-anywhere modifier for compact or non-scrollable reorderable rows.
 */
fun <T> Modifier.mikaReorderLongPressDrag(
    state: MikaReorderableState<T>,
    itemKey: Any,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this
    val latestState by rememberUpdatedState(state)
    pointerInput(itemKey) {
        detectDragGesturesAfterLongPress(
            onDragStart = { latestState.startDrag(itemKey) },
            onDrag = { change, dragAmount ->
                change.consume()
                latestState.updateDrag(dragAmount.y)
            },
            onDragEnd = { latestState.finishDrag() },
            onDragCancel = { latestState.finishDrag() }
        )
    }
}

/**
 * Standardised drag handle icon box meeting 48.dp minimum interactive touch target.
 */
@Composable
fun <T> MikaReorderHandle(
    state: MikaReorderableState<T>,
    itemKey: Any,
    contentDescription: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val isDragging = state.isDraggingKey(itemKey)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .mikaReorderHandleDrag(state = state, itemKey = itemKey, enabled = enabled)
    ) {
        Icon(
            imageVector = MikaIcons.DragHandle,
            contentDescription = contentDescription,
            tint = if (isDragging) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(mikaScaledIcon(iconSize))
        )
    }
}

/**
 * Shared bounded Column container for inline reorderable lists (settings sections, dialogs).
 * Renders each item with smooth scale, elevation, border highlight, and immediate handle drag
 * plus optional long-press drag on the whole row.
 */
@Composable
fun <T> MikaReorderableColumn(
    items: List<T>,
    keySelector: (T) -> Any,
    accent: Color = MaterialTheme.colorScheme.primary,
    spacing: Dp = 6.dp,
    allowLongPressDrag: Boolean = true,
    maxMovableIndex: () -> Int = { Int.MAX_VALUE },
    rowShape: Shape = RoundedCornerShape(12.dp),
    onReorder: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    rowContainerColor: @Composable (item: T, isDragging: Boolean) -> Color = { _, isDragging ->
        if (isDragging) MaterialTheme.colorScheme.surfaceContainerHighest
        else MaterialTheme.colorScheme.surfaceContainerLow
    },
    rowBorder: @Composable (item: T, isDragging: Boolean) -> BorderStroke? = { _, isDragging ->
        BorderStroke(
            width = if (isDragging) 1.5.dp else 1.dp,
            color = if (isDragging) accent.copy(alpha = 0.85f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    },
    rowModifier: (item: T, index: Int) -> Modifier = { _, _ -> Modifier },
    itemContent: @Composable (
        item: T,
        index: Int,
        isDragging: Boolean,
        handleModifier: Modifier
    ) -> Unit
) {
    val state = rememberMikaReorderableState(
        items = items,
        keySelector = keySelector,
        spacing = spacing,
        maxMovableIndex = maxMovableIndex,
        onCommitOrder = { ordered, _, _ -> onReorder(ordered) }
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        state.items.forEachIndexed { idx, item ->
            val itemKey = keySelector(item)
            key(itemKey) {
                val isDragging = state.isDraggingKey(itemKey)
                val animatedScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.025f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "mika_reorder_scale"
                )
                val animatedElevation by animateDpAsState(
                    targetValue = if (isDragging) 10.dp else 0.dp,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "mika_reorder_elev"
                )
                Surface(
                    shape = rowShape,
                    color = rowContainerColor(item, isDragging),
                    border = rowBorder(item, isDragging),
                    shadowElevation = animatedElevation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 10f else 0f)
                        .onSizeChanged { size ->
                            if (size.height > 0) {
                                state.itemHeights[itemKey] = size.height
                                state.fallbackItemHeightPx = size.height.toFloat()
                            }
                        }
                        .graphicsLayer {
                            translationY = if (isDragging) state.dragOffsetY else 0f
                            scaleX = animatedScale
                            scaleY = animatedScale
                        }
                        .mikaReorderLongPressDrag(
                            state = state,
                            itemKey = itemKey,
                            enabled = allowLongPressDrag
                        )
                        .then(rowModifier(item, idx))
                ) {
                    itemContent(
                        item,
                        idx,
                        isDragging,
                        Modifier.mikaReorderHandleDrag(state = state, itemKey = itemKey)
                    )
                }
            }
        }
    }
}
