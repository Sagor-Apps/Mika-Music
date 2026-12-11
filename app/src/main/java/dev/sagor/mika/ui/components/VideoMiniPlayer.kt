package dev.sagor.mika.ui.components

import android.graphics.Rect
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.model.VideoPositionState
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

internal const val MINI_PIP_MIN_SCALE = 0.7f
internal const val MINI_PIP_MAX_SCALE = 1.8f
internal const val MINI_PIP_SCALE_SMALL = 0.75f
internal const val MINI_PIP_SCALE_MEDIUM = 1.0f
internal const val MINI_PIP_SCALE_LARGE = 1.3f

enum class MiniPipCorner {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

internal data class MiniPipWindowSizeDp(
    val widthDp: Dp,
    val heightDp: Dp
)

internal fun computeMiniVideoSizeDp(
    aspectRatio: Float,
    scaleFactor: Float,
    containerWidthDp: Float,
    containerHeightDp: Float
): MiniPipWindowSizeDp {
    val safeRatio = if (aspectRatio.isFinite() && aspectRatio > 0.05f) {
        aspectRatio.coerceIn(0.2f, 5.0f)
    } else {
        16f / 9f
    }
    val clampedScale = scaleFactor.coerceIn(MINI_PIP_MIN_SCALE, MINI_PIP_MAX_SCALE)
    val baseLongSideDp = 200f
    val desiredW = if (safeRatio >= 1f) {
        baseLongSideDp * clampedScale
    } else {
        (baseLongSideDp * clampedScale) * safeRatio
    }
    val desiredH = desiredW / safeRatio

    val maxAllowedW = (containerWidthDp * 0.70f).coerceAtLeast(110f)
    val portraitHeightCap = if (clampedScale > MINI_PIP_SCALE_LARGE) {
        260f * (clampedScale / MINI_PIP_SCALE_LARGE).coerceAtMost(1.38f)
    } else {
        260f
    }
    val maxAllowedH = minOf(
        (containerHeightDp * 0.65f).coerceAtLeast(120f),
        if (safeRatio < 1f) portraitHeightCap else (containerHeightDp * 0.58f).coerceAtLeast(120f)
    )

    val fitFactor = minOf(1f, maxAllowedW / desiredW, maxAllowedH / desiredH)
    return MiniPipWindowSizeDp(
        widthDp = (desiredW * fitFactor).dp,
        heightDp = (desiredH * fitFactor).dp
    )
}

internal fun nextDoubleTapPipScale(currentScale: Float): Float = when {
    currentScale < 0.88f -> MINI_PIP_SCALE_MEDIUM
    currentScale < 1.15f -> MINI_PIP_SCALE_LARGE
    else -> MINI_PIP_SCALE_SMALL
}

internal fun computeNearestCorner(
    currentX: Float,
    currentY: Float,
    velocityX: Float,
    velocityY: Float,
    minX: Float,
    maxX: Float,
    topY: Float,
    bottomY: Float
): MiniPipCorner {
    val projectedX = currentX + velocityX * 0.14f
    val projectedY = currentY + velocityY * 0.14f
    val isLeft = projectedX <= (minX + maxX) * 0.5f
    val isTop = projectedY <= (topY + bottomY) * 0.5f
    return when {
        isTop && isLeft -> MiniPipCorner.TOP_LEFT
        isTop && !isLeft -> MiniPipCorner.TOP_RIGHT
        !isTop && isLeft -> MiniPipCorner.BOTTOM_LEFT
        else -> MiniPipCorner.BOTTOM_RIGHT
    }
}

internal fun cornerTargetOffsets(
    corner: MiniPipCorner,
    minX: Float,
    maxX: Float,
    topY: Float,
    bottomY: Float
): Pair<Float, Float> = when (corner) {
    MiniPipCorner.TOP_LEFT -> minX to topY
    MiniPipCorner.TOP_RIGHT -> maxX to topY
    MiniPipCorner.BOTTOM_LEFT -> minX to bottomY
    MiniPipCorner.BOTTOM_RIGHT -> maxX to bottomY
}

/**
 * Floating, draggable, pinch-resizable Picture-in-Picture mini video player window.
 */
@Composable
fun FloatingVideoPipOverlay(
    videoState: VideoPlaybackUiState,
    videoAspectRatio: Float,
    bottomNavVisible: Boolean,
    onAttachTextureView: (TextureView) -> Unit,
    onDetachTextureView: (TextureView) -> Unit,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit = {},
    onSkipPrevious: () -> Unit = {},
    onSeekTo: (Long) -> Unit = {},
    onDismiss: () -> Unit,
    positionStateFlow: StateFlow<VideoPositionState> = remember(videoState.currentVideo?.durationMs) {
        MutableStateFlow(VideoPositionState(durationMs = videoState.currentVideo?.durationMs ?: 0L))
    },
    scaleFactor: Float? = null,
    onScaleFactorChange: ((Float) -> Unit)? = null,
    corner: MiniPipCorner? = null,
    onCornerChange: ((MiniPipCorner) -> Unit)? = null,
    onVideoSurfaceBoundsChanged: (Rect?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val video = videoState.currentVideo ?: return
    val accent = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var internalScale by remember { mutableFloatStateOf(scaleFactor ?: MINI_PIP_SCALE_MEDIUM) }
    val activeScale = (scaleFactor ?: internalScale).coerceIn(MINI_PIP_MIN_SCALE, MINI_PIP_MAX_SCALE)
    val updateScale: (Float) -> Unit = { next ->
        val clamped = next.coerceIn(MINI_PIP_MIN_SCALE, MINI_PIP_MAX_SCALE)
        internalScale = clamped
        onScaleFactorChange?.invoke(clamped)
    }

    var internalCorner by remember { mutableStateOf(corner ?: MiniPipCorner.BOTTOM_RIGHT) }
    val activeCorner = corner ?: internalCorner
    val updateCorner: (MiniPipCorner) -> Unit = { next ->
        internalCorner = next
        onCornerChange?.invoke(next)
    }

    var showControls by remember(video.id) { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }

    LaunchedEffect(showControls, videoState.isPlaying, isScrubbing, interactionTick) {
        if (showControls && videoState.isPlaying && !isScrubbing) {
            delay(2800L)
            showControls = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onVideoSurfaceBoundsChanged(null)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val windowSize = computeMiniVideoSizeDp(
            aspectRatio = videoAspectRatio,
            scaleFactor = activeScale,
            containerWidthDp = maxWidth.value,
            containerHeightDp = maxHeight.value
        )
        val pipWidthDp = windowSize.widthDp
        val pipHeightDp = windowSize.heightDp

        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val pipWidthPx = with(density) { pipWidthDp.toPx() }
        val pipHeightPx = with(density) { pipHeightDp.toPx() }
        val edgeMarginPx = with(density) { 14.dp.toPx() }
        val bottomReservePx = with(density) { (if (bottomNavVisible) 142.dp else 78.dp).toPx() }

        val minX = edgeMarginPx
        val maxX = (containerWidthPx - pipWidthPx - edgeMarginPx).coerceAtLeast(minX)
        val topY = edgeMarginPx
        val maxFreeY = (containerHeightPx - pipHeightPx - edgeMarginPx).coerceAtLeast(topY)
        val bottomY = (containerHeightPx - pipHeightPx - bottomReservePx).coerceIn(topY, maxFreeY)

        val initialPos = cornerTargetOffsets(activeCorner, minX, maxX, topY, bottomY)
        val offsetX = remember { Animatable(initialPos.first) }
        val offsetY = remember { Animatable(initialPos.second) }
        var isGestureDragging by remember { mutableStateOf(false) }

        LaunchedEffect(activeCorner, minX, maxX, topY, bottomY) {
            if (!isGestureDragging) {
                val (targetX, targetY) = cornerTargetOffsets(activeCorner, minX, maxX, topY, bottomY)
                offsetX.snapTo(targetX.coerceIn(minX, maxX))
                offsetY.snapTo(targetY.coerceIn(topY, bottomY))
            }
        }

        val latestScale by rememberUpdatedState(activeScale)
        val latestMinX by rememberUpdatedState(minX)
        val latestMaxX by rememberUpdatedState(maxX)
        val latestTopY by rememberUpdatedState(topY)
        val latestBottomY by rememberUpdatedState(bottomY)
        val latestShowControls by rememberUpdatedState(showControls)
        val doubleTapSlopPx = with(density) { 48.dp.toPx() }
        val isCompactWidth = pipWidthDp < 152.dp

        val shape = RoundedCornerShape(16.dp)
        Surface(
            shape = shape,
            shadowElevation = 20.dp,
            tonalElevation = 8.dp,
            color = Color.Black,
            border = BorderStroke(
                width = 1.4.dp,
                color = if (videoState.isPlaying) accent.copy(alpha = 0.58f) else Color.White.copy(alpha = 0.24f)
            ),
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
                .width(pipWidthDp)
                .height(pipHeightDp)
                .clip(shape)
                .pointerInput(Unit) {
                    var lastTapTime = 0L
                    var lastTapX = 0f
                    var lastTapY = 0f
                    var singleTapJob: Job? = null
                    val touchSlop = (viewConfiguration.touchSlop * 1.25f).coerceAtLeast(12f)

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.isConsumed) return@awaitEachGesture

                        var totalDx = 0f
                        var totalDy = 0f
                        var dragging = false
                        var pinching = false
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }

                                if (pressedCount >= 2) {
                                    pinching = true
                                    dragging = false
                                    isGestureDragging = false
                                    singleTapJob?.cancel()
                                    val zoom = event.calculateZoom()
                                    if (abs(zoom - 1f) > 0.004f) {
                                        updateScale(latestScale * zoom)
                                        event.changes.forEach { it.consume() }
                                    }
                                    continue
                                }

                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break

                                if (!change.pressed) {
                                    if (dragging) {
                                        isGestureDragging = false
                                        val velocity = velocityTracker.calculateVelocity()
                                        val nextCorner = computeNearestCorner(
                                            currentX = offsetX.value,
                                            currentY = offsetY.value,
                                            velocityX = velocity.x,
                                            velocityY = velocity.y,
                                            minX = latestMinX,
                                            maxX = latestMaxX,
                                            topY = latestTopY,
                                            bottomY = latestBottomY
                                        )
                                        updateCorner(nextCorner)
                                        val (tx, ty) = cornerTargetOffsets(
                                            nextCorner,
                                            latestMinX,
                                            latestMaxX,
                                            latestTopY,
                                            latestBottomY
                                        )
                                        scope.launch {
                                            offsetX.animateTo(
                                                targetValue = tx,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                ),
                                                initialVelocity = velocity.x
                                            )
                                        }
                                        scope.launch {
                                            offsetY.animateTo(
                                                targetValue = ty,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                ),
                                                initialVelocity = velocity.y
                                            )
                                        }
                                    } else if (!pinching && !change.isConsumed) {
                                        val now = change.uptimeMillis
                                        val dist = hypot(change.position.x - lastTapX, change.position.y - lastTapY)
                                        if (now - lastTapTime <= 260L && dist <= doubleTapSlopPx) {
                                            singleTapJob?.cancel()
                                            lastTapTime = 0L
                                            updateScale(nextDoubleTapPipScale(latestScale))
                                            interactionTick++
                                        } else {
                                            lastTapTime = now
                                            lastTapX = change.position.x
                                            lastTapY = change.position.y
                                            singleTapJob?.cancel()
                                            singleTapJob = scope.launch {
                                                delay(240L)
                                                showControls = !latestShowControls
                                                interactionTick++
                                            }
                                        }
                                    }
                                    break
                                }

                                if (change.isConsumed) {
                                    if (!dragging) return@awaitEachGesture
                                }

                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y

                                if (!pinching && !dragging && hypot(totalDx, totalDy) > touchSlop) {
                                    dragging = true
                                    isGestureDragging = true
                                    singleTapJob?.cancel()
                                }

                                if (dragging) {
                                    change.consume()
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val nextX = (offsetX.value + delta.x).coerceIn(latestMinX, latestMaxX)
                                    val nextY = (offsetY.value + delta.y).coerceIn(latestTopY, latestBottomY)
                                    scope.launch {
                                        offsetX.snapTo(nextX)
                                        offsetY.snapTo(nextY)
                                    }
                                }
                            }
                        } finally {
                            isGestureDragging = false
                        }
                    }
                }
                .testTag("video_pip_window")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            keepScreenOn = videoState.isPlaying
                            onAttachTextureView(this)
                        }
                    },
                    update = { tv ->
                        tv.keepScreenOn = videoState.isPlaying
                        onAttachTextureView(tv)
                    },
                    onRelease = { tv ->
                        tv.keepScreenOn = false
                        onDetachTextureView(tv)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            val bounds = coords.boundsInWindow()
                            if (bounds.width > 1f && bounds.height > 1f) {
                                onVideoSurfaceBoundsChanged(
                                    Rect(
                                        bounds.left.roundToInt(),
                                        bounds.top.roundToInt(),
                                        bounds.right.roundToInt(),
                                        bounds.bottom.roundToInt()
                                    )
                                )
                            }
                        }
                )

                val controlsVisible = showControls || !videoState.isPlaying || isScrubbing

                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.60f),
                                        Color.Black.copy(alpha = 0.24f),
                                        Color.Black.copy(alpha = 0.72f)
                                    )
                                )
                            )
                            .padding(horizontal = if (isCompactWidth) 5.dp else 7.dp, vertical = 5.dp)
                    ) {
                        // Top bar: Expand + Close
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniPipIconChip(
                                description = "Expand video",
                                onClick = {
                                    interactionTick++
                                    onExpand()
                                },
                                buttonSize = if (isCompactWidth) 28.dp else 32.dp,
                                modifier = Modifier.testTag("video_pip_expand")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Fullscreen,
                                    contentDescription = "Expand video",
                                    tint = Color.White,
                                    modifier = Modifier.size(if (isCompactWidth) 14.dp else 16.dp)
                                )
                            }

                            MiniPipIconChip(
                                description = "Close video",
                                onClick = { onDismiss() },
                                buttonSize = if (isCompactWidth) 28.dp else 32.dp,
                                modifier = Modifier.testTag("video_pip_close")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Close,
                                    contentDescription = "Close video",
                                    tint = Color.White,
                                    modifier = Modifier.size(if (isCompactWidth) 14.dp else 16.dp)
                                )
                            }
                        }

                        // Center transport: Previous + Play/Pause + Next
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 6.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniPipIconChip(
                                description = "Previous video",
                                onClick = {
                                    interactionTick++
                                    onSkipPrevious()
                                },
                                buttonSize = if (isCompactWidth) 28.dp else 32.dp,
                                modifier = Modifier.testTag("video_pip_prev")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.PrevLinear,
                                    contentDescription = "Previous video",
                                    tint = Color.White,
                                    modifier = Modifier.size(if (isCompactWidth) 14.dp else 16.dp)
                                )
                            }

                            MikaIconTooltip(description = if (videoState.isPlaying) "Pause" else "Play") {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(if (isCompactWidth) 34.dp else 40.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.92f))
                                        .clickable {
                                            interactionTick++
                                            onTogglePlayPause()
                                        }
                                        .testTag("video_pip_play_pause")
                                ) {
                                    Icon(
                                        imageVector = if (videoState.isPlaying) MikaIcons.PauseLinear else MikaIcons.PlayLinear,
                                        contentDescription = if (videoState.isPlaying) "Pause" else "Play",
                                        tint = Color.White,
                                        modifier = Modifier.size(if (isCompactWidth) 18.dp else 21.dp)
                                    )
                                }
                            }

                            MiniPipIconChip(
                                description = "Next video",
                                onClick = {
                                    interactionTick++
                                    onSkipNext()
                                },
                                buttonSize = if (isCompactWidth) 28.dp else 32.dp,
                                modifier = Modifier.testTag("video_pip_next")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.NextLinear,
                                    contentDescription = "Next video",
                                    tint = Color.White,
                                    modifier = Modifier.size(if (isCompactWidth) 14.dp else 16.dp)
                                )
                            }
                        }

                        // Bottom bar: elapsed / total time + thin draggable seek bar (isolated leaf collector)
                        MiniPipBottomSeekControls(
                            positionStateFlow = positionStateFlow,
                            fallbackDurationMs = video.durationMs,
                            accent = accent,
                            isCompactWidth = isCompactWidth,
                            onInteraction = { interactionTick++ },
                            onScrubbingChange = { isScrubbing = it },
                            onSeekTo = onSeekTo,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        )
                    }
                }

                // Passive slim progress edge when controls are auto-hidden (isolated leaf collector)
                if (!controlsVisible) {
                    MiniPipEdgeProgressIndicator(
                        positionStateFlow = positionStateFlow,
                        fallbackDurationMs = video.durationMs,
                        accent = accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPipBottomSeekControls(
    positionStateFlow: StateFlow<VideoPositionState>,
    fallbackDurationMs: Long,
    accent: Color,
    isCompactWidth: Boolean,
    onInteraction: () -> Unit,
    onScrubbingChange: (Boolean) -> Unit,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val posState by positionStateFlow.collectAsStateWithLifecycle()
    val effectiveDuration = posState.durationMs.coerceAtLeast(fallbackDurationMs).coerceAtLeast(1L)
    var isScrubbingLocal by remember { mutableStateOf(false) }
    var scrubFractionLocal by remember { mutableFloatStateOf(0f) }

    val progress = if (isScrubbingLocal) {
        scrubFractionLocal.coerceIn(0f, 1f)
    } else {
        (posState.positionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
    }
    val shownPosMs = if (isScrubbingLocal) {
        (scrubFractionLocal * effectiveDuration).toLong()
    } else {
        posState.positionMs.coerceAtLeast(0L)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = "${Formatters.formatDuration(shownPosMs)} / ${Formatters.formatDuration(effectiveDuration)}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (isCompactWidth) 9.sp else 10.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = Color.White.copy(alpha = 0.94f),
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .testTag("video_pip_time")
        )

        MikaSleekSlider(
            value = progress,
            onValueChange = { next ->
                onInteraction()
                if (!isScrubbingLocal) {
                    isScrubbingLocal = true
                    onScrubbingChange(true)
                }
                scrubFractionLocal = next
            },
            onValueChangeFinished = {
                onInteraction()
                onSeekTo((scrubFractionLocal * effectiveDuration).toLong())
                isScrubbingLocal = false
                onScrubbingChange(false)
            },
            accentColor = accent,
            secondaryColor = accent.copy(alpha = 0.78f),
            inactiveTrackColor = Color.White.copy(alpha = 0.30f),
            thumbCenterColor = Color.White,
            trackHeight = 3.dp,
            thumbRadius = 4.5.dp,
            touchHeight = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("video_pip_seekbar")
        )
    }
}

@Composable
private fun MiniPipEdgeProgressIndicator(
    positionStateFlow: StateFlow<VideoPositionState>,
    fallbackDurationMs: Long,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val posState by positionStateFlow.collectAsStateWithLifecycle()
    val effectiveDuration = posState.durationMs.coerceAtLeast(fallbackDurationMs).coerceAtLeast(1L)
    val progress = (posState.positionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
    LinearProgressIndicator(
        progress = { progress },
        modifier = modifier,
        color = accent,
        trackColor = Color.White.copy(alpha = 0.25f)
    )
}

@Composable
private fun MiniPipIconChip(
    description: String,
    onClick: () -> Unit,
    buttonSize: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    MikaIconTooltip(description = description) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(buttonSize)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.52f))
                .clickable(onClick = onClick)
        ) {
            content()
        }
    }
}
