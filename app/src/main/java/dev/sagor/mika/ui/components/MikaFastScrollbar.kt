package dev.sagor.mika.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun MikaVerticalFastScroller(
    listState: LazyListState,
    totalItems: Int,
    modifier: Modifier = Modifier,
    sectionLabelProvider: ((Int) -> String?)? = null,
    content: @Composable () -> Unit
) {
    // Remember measured item heights so variable-height cards (Settings, Search, Home)
    // never cause the scrollbar thumb to jump between top and bottom while scrolling.
    val observedSizes = remember(listState) { HashMap<Int, Int>() }

    val canScroll by remember(listState) {
        derivedStateOf { listState.canScrollForward || listState.canScrollBackward }
    }
    val isScrollInProgress by remember(listState) {
        derivedStateOf { listState.isScrollInProgress }
    }
    val actualTotalItems by remember(listState, totalItems) {
        derivedStateOf {
            val layoutCount = listState.layoutInfo.totalItemsCount
            if (layoutCount > 0) layoutCount else totalItems
        }
    }
    val maxFirstIndex by remember(listState, totalItems) {
        derivedStateOf {
            val count = listState.layoutInfo.totalItemsCount.takeIf { it > 0 } ?: totalItems
            val visibleCount = listState.layoutInfo.visibleItemsInfo.size
            (count - visibleCount).coerceAtLeast(1)
        }
    }
    val fraction by remember(listState) {
        derivedStateOf {
            if (!listState.canScrollBackward && listState.canScrollForward) return@derivedStateOf 0f
            if (!listState.canScrollForward && listState.canScrollBackward) return@derivedStateOf 1f

            val layoutInfo = listState.layoutInfo
            val count = layoutInfo.totalItemsCount
            val visible = layoutInfo.visibleItemsInfo
            if (count <= 0 || visible.isEmpty()) return@derivedStateOf 0f

            for (info in visible) {
                observedSizes[info.index] = info.size.coerceAtLeast(1)
            }
            val spacing = layoutInfo.mainAxisItemSpacing.coerceAtLeast(0)
            val avgMeasuredSize = if (observedSizes.isNotEmpty()) {
                observedSizes.values.average().toFloat().coerceAtLeast(1f)
            } else {
                visible.map { it.size }.average().toFloat().coerceAtLeast(1f)
            }

            // Sum exact heights for observed items, fall back to average for unseen items
            var totalContentPx = 0f
            for (i in 0 until count) {
                totalContentPx += (observedSizes[i]?.toFloat() ?: avgMeasuredSize)
            }
            totalContentPx += (count - 1).coerceAtLeast(0) * spacing +
                layoutInfo.beforeContentPadding + layoutInfo.afterContentPadding

            val viewportPx = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
                .toFloat()
                .coerceAtLeast(1f)
            val maxScrollPx = (totalContentPx - viewportPx).coerceAtLeast(1f)

            val first = visible.first()
            var scrolledPx = layoutInfo.beforeContentPadding.toFloat()
            for (i in 0 until first.index) {
                scrolledPx += (observedSizes[i]?.toFloat() ?: avgMeasuredSize) + spacing
            }
            scrolledPx += (-first.offset + layoutInfo.viewportStartOffset).coerceAtLeast(0)
            (scrolledPx / maxScrollPx).coerceIn(0f, 1f)
        }
    }
    val scope = rememberCoroutineScope()

    FastScrollerContainer(
        canScroll = canScroll && actualTotalItems > 0,
        isScrollInProgress = isScrollInProgress,
        scrollFractionProvider = { fraction },
        totalItems = actualTotalItems,
        sectionLabelProvider = sectionLabelProvider,
        onScrubFraction = { scrubFraction ->
            val layoutInfo = listState.layoutInfo
            val count = layoutInfo.totalItemsCount.takeIf { it > 0 } ?: actualTotalItems
            if (count <= 0) return@FastScrollerContainer
            val spacing = layoutInfo.mainAxisItemSpacing.coerceAtLeast(0)
            val avgSize = if (observedSizes.isNotEmpty()) {
                observedSizes.values.average().toFloat().coerceAtLeast(1f)
            } else {
                layoutInfo.visibleItemsInfo.map { it.size }.average().toFloat().takeIf { !it.isNaN() } ?: 100f
            }
            var totalContentPx = 0f
            for (i in 0 until count) {
                totalContentPx += (observedSizes[i]?.toFloat() ?: avgSize)
            }
            totalContentPx += (count - 1).coerceAtLeast(0) * spacing
            val viewportPx = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
                .toFloat()
                .coerceAtLeast(1f)
            val maxScrollPx = (totalContentPx - viewportPx).coerceAtLeast(0f)
            val targetPx = scrubFraction.coerceIn(0f, 1f) * maxScrollPx

            var acc = 0f
            var targetIdx = 0
            var targetOffset = 0
            for (i in 0 until count) {
                val itemH = (observedSizes[i]?.toFloat() ?: avgSize) + spacing
                if (acc + itemH > targetPx || i == count - 1) {
                    targetIdx = i
                    targetOffset = (targetPx - acc).roundToInt().coerceAtLeast(0)
                    break
                }
                acc += itemH
            }
            val safeIdx = targetIdx.coerceIn(0, (count - 1).coerceAtLeast(0))
            scope.launch {
                if (count <= 4) {
                    listState.scrollToItem(safeIdx, targetOffset)
                } else {
                    listState.scrollToItem(safeIdx.coerceIn(0, maxFirstIndex.coerceAtLeast(safeIdx)), targetOffset)
                }
            }
        },
        modifier = modifier,
        content = content
    )
}

@Composable
fun MikaVerticalGridFastScroller(
    gridState: LazyGridState,
    totalItems: Int,
    columns: Int,
    modifier: Modifier = Modifier,
    sectionLabelProvider: ((Int) -> String?)? = null,
    content: @Composable () -> Unit
) {
    val safeColumns = columns.coerceAtLeast(1)
    val observedRowHeights = remember(gridState) { HashMap<Int, Int>() }

    val canScroll by remember(gridState) {
        derivedStateOf { gridState.canScrollForward || gridState.canScrollBackward }
    }
    val isScrollInProgress by remember(gridState) {
        derivedStateOf { gridState.isScrollInProgress }
    }
    val actualTotalItems by remember(gridState, totalItems) {
        derivedStateOf {
            val layoutCount = gridState.layoutInfo.totalItemsCount
            if (layoutCount > 0) layoutCount else totalItems
        }
    }
    val maxFirstIndex by remember(gridState, totalItems, safeColumns) {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val count = layoutInfo.totalItemsCount.takeIf { it > 0 } ?: totalItems
            val visibleCount = layoutInfo.visibleItemsInfo.size
            val totalRows = ceil(count.toFloat() / safeColumns).toInt().coerceAtLeast(1)
            val visibleRows = ceil(visibleCount.toFloat() / safeColumns).toInt().coerceAtLeast(1)
            val maxFirstRow = (totalRows - visibleRows).coerceAtLeast(1)
            (maxFirstRow * safeColumns).coerceIn(0, (count - 1).coerceAtLeast(0))
        }
    }
    val fraction by remember(gridState, safeColumns) {
        derivedStateOf {
            if (!gridState.canScrollBackward && gridState.canScrollForward) return@derivedStateOf 0f
            if (!gridState.canScrollForward && gridState.canScrollBackward) return@derivedStateOf 1f

            val layoutInfo = gridState.layoutInfo
            val count = layoutInfo.totalItemsCount
            val visible = layoutInfo.visibleItemsInfo
            if (count <= 0 || visible.isEmpty()) return@derivedStateOf 0f

            for (info in visible) {
                val r = info.index / safeColumns
                val h = info.size.height.coerceAtLeast(1)
                val cur = observedRowHeights[r]
                if (cur == null || h > cur) observedRowHeights[r] = h
            }
            val totalRows = ceil(count.toFloat() / safeColumns).toInt().coerceAtLeast(1)
            val avgRowH = if (observedRowHeights.isNotEmpty()) {
                observedRowHeights.values.average().toFloat().coerceAtLeast(1f)
            } else {
                visible.map { it.size.height }.average().toFloat().coerceAtLeast(1f)
            }
            val spacing = layoutInfo.mainAxisItemSpacing.coerceAtLeast(0)
            var totalContentPx = 0f
            for (r in 0 until totalRows) {
                totalContentPx += (observedRowHeights[r]?.toFloat() ?: avgRowH)
            }
            totalContentPx += (totalRows - 1).coerceAtLeast(0) * spacing +
                layoutInfo.beforeContentPadding + layoutInfo.afterContentPadding
            val viewportPx = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
                .toFloat()
                .coerceAtLeast(1f)
            val maxScrollPx = (totalContentPx - viewportPx).coerceAtLeast(1f)

            val first = visible.first()
            val firstRow = first.index / safeColumns
            var scrolledPx = layoutInfo.beforeContentPadding.toFloat()
            for (r in 0 until firstRow) {
                scrolledPx += (observedRowHeights[r]?.toFloat() ?: avgRowH) + spacing
            }
            scrolledPx += (-first.offset.y + layoutInfo.viewportStartOffset).coerceAtLeast(0)
            (scrolledPx / maxScrollPx).coerceIn(0f, 1f)
        }
    }
    val scope = rememberCoroutineScope()

    FastScrollerContainer(
        canScroll = canScroll && actualTotalItems > 0,
        isScrollInProgress = isScrollInProgress,
        scrollFractionProvider = { fraction },
        totalItems = actualTotalItems,
        sectionLabelProvider = sectionLabelProvider,
        onScrubFraction = { scrubFraction ->
            val targetIdx = (scrubFraction * maxFirstIndex).roundToInt()
                .coerceIn(0, (actualTotalItems - 1).coerceAtLeast(0))
            scope.launch { gridState.scrollToItem(targetIdx) }
        },
        modifier = modifier,
        content = content
    )
}

@Composable
private fun FastScrollerContainer(
    canScroll: Boolean,
    isScrollInProgress: Boolean,
    scrollFractionProvider: () -> Float,
    totalItems: Int,
    sectionLabelProvider: ((Int) -> String?)?,
    onScrubFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var hoveredIndex by remember { mutableIntStateOf(0) }
    var recentlyScrolled by remember { mutableStateOf(false) }

    LaunchedEffect(canScroll) {
        if (!canScroll) {
            isDragging = false
            recentlyScrolled = false
        }
    }

    LaunchedEffect(isScrollInProgress, isDragging) {
        if (isScrollInProgress || isDragging) {
            recentlyScrolled = true
        } else {
            delay(1100)
            recentlyScrolled = false
        }
    }

    val barAlpha by animateFloatAsState(
        targetValue = if (canScroll && (recentlyScrolled || isDragging)) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "fast_scrollbar_alpha"
    )
    val thumbScaleX by animateFloatAsState(
        targetValue = if (isDragging) 1.33f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "fast_scrollbar_scale_x"
    )
    val thumbScaleY by animateFloatAsState(
        targetValue = if (isDragging) 1.18f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "fast_scrollbar_scale_y"
    )
    // Tuck only a tiny sliver of the thumb off the right screen edge when not actively scrubbing
    val edgeTuckFraction by animateFloatAsState(
        targetValue = if (isDragging) 0f else 0.08f,
        animationSpec = tween(durationMillis = 140),
        label = "fast_scrollbar_edge_tuck"
    )

    val activePopupLabel = if (isDragging) {
        sectionLabelProvider?.invoke(hoveredIndex)?.takeIf { it.isNotBlank() }
    } else null

    Box(modifier = modifier.fillMaxSize()) {
        content()

        if (canScroll && totalItems > 0) {
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(top = 6.dp, bottom = 6.dp)
            ) {
                val density = LocalDensity.current
                val thumbHeightDp = 44.dp
                val thumbWidthDp = 6.dp
                val thumbTouchWidthDp = 28.dp
                val thumbTouchPaddingDp = 10.dp
                val maxHeightPx = with(density) { maxHeight.toPx() }
                val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
                val thumbWidthPx = with(density) { thumbWidthDp.toPx() }
                val trackRangePx = (maxHeightPx - thumbHeightPx).coerceAtLeast(1f)
                val badgeXOffsetPx = -with(density) { 46.dp.roundToPx() }
                val computeThumbY: () -> Int = {
                    val activeFraction = if (isDragging) dragFraction else scrollFractionProvider()
                    (activeFraction.coerceIn(0f, 1f) * trackRangePx).roundToInt()
                }
                val isInteractive = recentlyScrolled || isDragging

                AnimatedVisibility(
                    visible = isDragging && activePopupLabel != null,
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(150)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(badgeXOffsetPx, computeThumbY()) }
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = activePopupLabel.orEmpty(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                // Visual rail only (non-blocking — never intercepts touches from right-edge row buttons)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(10.dp)
                        .graphicsLayer { alpha = if (isDragging) 1f else barAlpha }
                        .testTag("fast_scrollbar_track")
                ) {
                    if (isDragging) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .width(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f))
                        )
                    }
                }

                val latestCanScroll by androidx.compose.runtime.rememberUpdatedState(canScroll)
                val latestIsInteractive by androidx.compose.runtime.rememberUpdatedState(isInteractive)
                val latestTotalItems by androidx.compose.runtime.rememberUpdatedState(totalItems)
                val latestTrackRangePx by androidx.compose.runtime.rememberUpdatedState(trackRangePx)
                val latestScrollFractionProvider by androidx.compose.runtime.rememberUpdatedState(scrollFractionProvider)
                val latestOnScrubFraction by androidx.compose.runtime.rememberUpdatedState(onScrubFraction)

                if (isInteractive) {
                    Box(
                        contentAlignment = Alignment.CenterEnd,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset {
                                val touchPadPx = with(density) { thumbTouchPaddingDp.roundToPx() }
                                IntOffset(0, (computeThumbY() - touchPadPx).coerceAtLeast(0))
                            }
                            .width(thumbTouchWidthDp)
                            .height(thumbHeightDp + thumbTouchPaddingDp * 2)
                            .graphicsLayer { alpha = if (isDragging) 1f else barAlpha }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    if (!latestCanScroll || !latestIsInteractive) return@awaitEachGesture
                                    val activeId = down.id
                                    var engaged = false
                                    var startThumbY = 0f
                                    var accumulatedY = 0f

                                    fun engageScrub() {
                                        if (engaged) return
                                        engaged = true
                                        isDragging = true
                                        val curFraction = latestScrollFractionProvider().coerceIn(0f, 1f)
                                        startThumbY = curFraction * latestTrackRangePx
                                        accumulatedY = 0f
                                        dragFraction = curFraction
                                        val maxIdx = (latestTotalItems - 1).coerceAtLeast(0)
                                        hoveredIndex = (curFraction * maxIdx).roundToInt().coerceIn(0, maxIdx)
                                    }

                                    try {
                                        var overSlop = false
                                        val touchSlop = viewConfiguration.touchSlop
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == activeId }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            if (!change.pressed) {
                                                break
                                            }
                                            val dy = change.position.y - change.previousPosition.y
                                            if (!overSlop && kotlin.math.abs(change.position.y - down.position.y) > touchSlop) {
                                                overSlop = true
                                                engageScrub()
                                            }
                                            if (engaged && dy != 0f) {
                                                change.consume()
                                                accumulatedY += dy
                                                val range = latestTrackRangePx.coerceAtLeast(1f)
                                                val newFraction = ((startThumbY + accumulatedY) / range).coerceIn(0f, 1f)
                                                dragFraction = newFraction
                                                val maxIdx = (latestTotalItems - 1).coerceAtLeast(0)
                                                hoveredIndex = (newFraction * maxIdx).roundToInt().coerceIn(0, maxIdx)
                                                latestOnScrubFraction(newFraction)
                                            }
                                        }
                                    } finally {
                                        isDragging = false
                                    }
                                }
                            }
                            .testTag("fast_scrollbar_thumb")
                    ) {
                        Box(
                            modifier = Modifier
                                .width(thumbWidthDp)
                                .height(thumbHeightDp)
                                .graphicsLayer {
                                    translationX = thumbWidthPx * edgeTuckFraction
                                    scaleX = thumbScaleX
                                    scaleY = thumbScaleY
                                }
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isDragging) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                )
                        )
                    }
                }
            }
        }
    }
}
