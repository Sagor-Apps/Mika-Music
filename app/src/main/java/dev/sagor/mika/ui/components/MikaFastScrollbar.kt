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
    val canScroll by remember(listState) {
        derivedStateOf { listState.canScrollForward || listState.canScrollBackward }
    }
    val isScrollInProgress by remember(listState) {
        derivedStateOf { listState.isScrollInProgress }
    }
    val maxFirstIndex by remember(listState, totalItems) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val count = layoutInfo.totalItemsCount.coerceAtLeast(totalItems)
            val visibleCount = layoutInfo.visibleItemsInfo.size
            (count - visibleCount).coerceAtLeast(1)
        }
    }
    val fraction by remember(listState, totalItems) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val count = layoutInfo.totalItemsCount.coerceAtLeast(totalItems)
            val visibleCount = layoutInfo.visibleItemsInfo.size
            val maxFirst = (count - visibleCount).coerceAtLeast(1)
            if (count <= visibleCount || count <= 1) 0f
            else {
                val subItemOffset = layoutInfo.visibleItemsInfo.firstOrNull()?.let { first ->
                    val h = first.size.coerceAtLeast(1)
                    (-first.offset).toFloat() / h.toFloat()
                } ?: 0f
                ((listState.firstVisibleItemIndex + subItemOffset) / maxFirst.toFloat()).coerceIn(0f, 1f)
            }
        }
    }
    val scope = rememberCoroutineScope()

    FastScrollerContainer(
        canScroll = canScroll && totalItems > 2,
        isScrollInProgress = isScrollInProgress,
        scrollFractionProvider = { fraction },
        totalItems = totalItems,
        sectionLabelProvider = sectionLabelProvider,
        onScrubFraction = { scrubFraction ->
            val targetIdx = (scrubFraction * maxFirstIndex).roundToInt()
                .coerceIn(0, maxFirstIndex)
            scope.launch { listState.scrollToItem(targetIdx) }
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
    val canScroll by remember(gridState) {
        derivedStateOf { gridState.canScrollForward || gridState.canScrollBackward }
    }
    val isScrollInProgress by remember(gridState) {
        derivedStateOf { gridState.isScrollInProgress }
    }
    val maxFirstIndex by remember(gridState, totalItems, safeColumns) {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val count = layoutInfo.totalItemsCount.coerceAtLeast(totalItems)
            val visibleCount = layoutInfo.visibleItemsInfo.size
            val totalRows = ceil(count.toFloat() / safeColumns).toInt().coerceAtLeast(1)
            val visibleRows = ceil(visibleCount.toFloat() / safeColumns).toInt().coerceAtLeast(1)
            val maxFirstRow = (totalRows - visibleRows).coerceAtLeast(1)
            (maxFirstRow * safeColumns).coerceIn(0, (count - 1).coerceAtLeast(0))
        }
    }
    val fraction by remember(gridState, totalItems, safeColumns) {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val count = layoutInfo.totalItemsCount.coerceAtLeast(totalItems)
            val visibleCount = layoutInfo.visibleItemsInfo.size
            val totalRows = ceil(count.toFloat() / safeColumns).toInt().coerceAtLeast(1)
            val visibleRows = ceil(visibleCount.toFloat() / safeColumns).toInt().coerceAtLeast(1)
            val maxFirstRow = (totalRows - visibleRows).coerceAtLeast(1)
            if (count <= visibleCount || count <= safeColumns) 0f
            else {
                val firstRow = gridState.firstVisibleItemIndex / safeColumns
                val subRowOffset = layoutInfo.visibleItemsInfo.firstOrNull()?.let { first ->
                    val h = first.size.height.coerceAtLeast(1)
                    (-first.offset.y).toFloat() / h.toFloat()
                } ?: 0f
                ((firstRow + subRowOffset) / maxFirstRow.toFloat()).coerceIn(0f, 1f)
            }
        }
    }
    val scope = rememberCoroutineScope()

    FastScrollerContainer(
        canScroll = canScroll && totalItems > safeColumns,
        isScrollInProgress = isScrollInProgress,
        scrollFractionProvider = { fraction },
        totalItems = totalItems,
        sectionLabelProvider = sectionLabelProvider,
        onScrubFraction = { scrubFraction ->
            val targetIdx = (scrubFraction * maxFirstIndex).roundToInt()
                .coerceIn(0, (totalItems - 1).coerceAtLeast(0))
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
                    .padding(top = 8.dp, bottom = 8.dp, end = 2.dp)
            ) {
                val density = LocalDensity.current
                val thumbHeightDp = 44.dp
                val thumbWidthDp = 6.dp
                val thumbTouchWidthDp = 30.dp
                val thumbTouchPaddingDp = 10.dp
                val maxHeightPx = with(density) { maxHeight.toPx() }
                val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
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
                        .width(12.dp)
                        .graphicsLayer { alpha = if (isDragging) 1f else barAlpha }
                        .testTag("fast_scrollbar_track")
                ) {
                    if (isDragging) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 3.dp)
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
                                        val elapsed = down.uptimeMillis
                                        val event = withTimeoutOrNull(if (engaged) 5_000L else 140L) {
                                            awaitPointerEvent()
                                        }
                                        if (event == null) {
                                            // Stationary hold reached long-press threshold: activate thumb cleanly
                                            engageScrub()
                                            @Suppress("UNUSED_VARIABLE")
                                            val _t = elapsed
                                            continue
                                        }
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
                            .padding(end = 2.dp)
                            .width(thumbWidthDp)
                            .height(thumbHeightDp)
                            .graphicsLayer {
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
