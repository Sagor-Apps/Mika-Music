package dev.sagor.mika.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.SeekBarStyle
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Shared lightweight, zero-lag slim slider used throughout Mika Player.
 *
 * Visual style: thin inactive track, thin softly glowing active track in [accentColor],
 * and a small circular white thumb (with subtle contrast ring in light mode).
 *
 * Responsiveness: decouples thumb rendering from async backing stores (such as DataStore)
 * by holding local [isDragging] / [dragValue] + a short post-release settle guard, using a
 * single pointer pipeline that cooperates cleanly with vertical scrolling containers.
 */
@Composable
fun MikaSlimSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = accentColor,
    inactiveTrackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
    thumbColor: Color = Color.White,
    trackHeight: Dp = 3.dp,
    thumbRadius: Dp = 6.dp,
    touchHeight: Dp = 34.dp,
    throttleMs: Long = 32L
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val clampedExternal = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    var isDragging by remember { mutableStateOf(false) }
    var isSettling by remember { mutableStateOf(false) }
    var settleNonce by remember { mutableIntStateOf(0) }
    var dragValue by remember { mutableFloatStateOf(clampedExternal) }
    var externalAtGestureStart by remember { mutableFloatStateOf(clampedExternal) }
    var lastEmitMs by remember { mutableLongStateOf(0L) }
    var lastEmittedValue by remember { mutableFloatStateOf(clampedExternal) }

    LaunchedEffect(clampedExternal) {
        if (!isDragging) {
            if (!isSettling || abs(clampedExternal - externalAtGestureStart) > span * 0.001f) {
                isSettling = false
                dragValue = clampedExternal
            }
        }
    }
    LaunchedEffect(settleNonce) {
        if (isSettling) {
            delay(200L)
            isSettling = false
            dragValue = clampedExternal
        }
    }

    val displayedValue = if (isDragging || isSettling) {
        dragValue.coerceIn(valueRange.start, valueRange.endInclusive)
    } else {
        clampedExternal
    }
    val fraction = ((displayedValue - valueRange.start) / span).coerceIn(0f, 1f)

    val animatedThumbRadius by animateDpAsState(
        targetValue = if (isDragging) thumbRadius + 1.6.dp else thumbRadius,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "slim_slider_thumb_r"
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "slim_slider_halo"
    )

    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val latestRange by rememberUpdatedState(valueRange)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestThrottleMs by rememberUpdatedState(throttleMs)
    val latestExternal by rememberUpdatedState(clampedExternal)

    val density = LocalDensity.current
    val horizontalPadPx = with(density) { (thumbRadius + 4.dp).toPx() }
    val activeBrush = remember(accentColor, secondaryColor) {
        if (accentColor == secondaryColor) null
        else Brush.horizontalGradient(listOf(accentColor, secondaryColor))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(touchHeight)
            .alpha(if (enabled) 1f else 0.45f)
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = displayedValue,
                    range = valueRange
                )
                setProgress { targetValue ->
                    if (!enabled) return@setProgress false
                    val clamped = targetValue.coerceIn(valueRange.start, valueRange.endInclusive)
                    dragValue = clamped
                    onValueChange(clamped)
                    onValueChangeFinished?.invoke()
                    true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(horizontalPadPx) {
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!latestEnabled) return@awaitEachGesture
                        val startX = down.position.x
                        val startY = down.position.y
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val usablePx = (widthPx - horizontalPadPx * 2f).coerceAtLeast(1f)

                        fun xToValue(x: Float): Float {
                            val r = latestRange
                            val f = ((x - horizontalPadPx) / usablePx).coerceIn(0f, 1f)
                            return r.start + f * (r.endInclusive - r.start)
                        }

                        var dragLocked = false
                        externalAtGestureStart = latestExternal
                        val pointerId = down.id

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId }
                                ?: event.changes.firstOrNull()
                                ?: break

                            if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                val wasConsumedByOther = !dragLocked && change.isConsumed
                                if (!wasConsumedByOther) {
                                    val endVal = xToValue(change.position.x)
                                    dragValue = endVal
                                    isDragging = false
                                    isSettling = true
                                    settleNonce++
                                    lastEmittedValue = endVal
                                    lastEmitMs = SystemClock.uptimeMillis()
                                    latestOnValueChange(endVal)
                                    latestOnFinished?.invoke()
                                } else {
                                    isDragging = false
                                }
                                break
                            }

                            if (!dragLocked) {
                                val dx = abs(change.position.x - startX)
                                val dy = abs(change.position.y - startY)
                                if (dy > slop && dy > dx * 1.15f) {
                                    // Yield cleanly to parent vertical scroll container.
                                    break
                                }
                                if (dx > slop * 0.35f) {
                                    dragLocked = true
                                    isDragging = true
                                    isSettling = false
                                    change.consume()
                                    val nextVal = xToValue(change.position.x)
                                    dragValue = nextVal
                                    lastEmittedValue = nextVal
                                    lastEmitMs = SystemClock.uptimeMillis()
                                    latestOnValueChange(nextVal)
                                }
                            } else if (change.positionChanged()) {
                                change.consume()
                                val nextVal = xToValue(change.position.x)
                                dragValue = nextVal
                                val now = SystemClock.uptimeMillis()
                                val rSpan = (latestRange.endInclusive - latestRange.start).coerceAtLeast(0.0001f)
                                val throttle = latestThrottleMs
                                if (throttle <= 0L || (now - lastEmitMs >= throttle && abs(nextVal - lastEmittedValue) >= rSpan * 0.0015f)) {
                                    lastEmitMs = now
                                    lastEmittedValue = nextVal
                                    latestOnValueChange(nextVal)
                                }
                            }
                        }
                    }
                }
        ) {
            val centerY = size.height / 2f
            val startX = horizontalPadPx
            val endX = (size.width - horizontalPadPx).coerceAtLeast(startX + 1f)
            val usableW = endX - startX
            val thumbX = startX + usableW * fraction
            val trackH = trackHeight.toPx()
            val rPx = animatedThumbRadius.toPx()

            // Inactive track
            drawLine(
                color = inactiveTrackColor,
                start = Offset(startX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )

            // Active track with soft layered glow
            if (thumbX - startX > 0.5f) {
                val glowScale = if (isDarkSurface) 1f else 0.62f
                drawLine(
                    color = accentColor.copy(alpha = (0.14f + 0.12f * haloAlpha) * glowScale),
                    start = Offset(startX, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = trackH * 3.4f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = accentColor.copy(alpha = (0.28f + 0.16f * haloAlpha) * glowScale),
                    start = Offset(startX, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = trackH * 1.85f,
                    cap = StrokeCap.Round
                )
                if (activeBrush != null) {
                    drawLine(
                        brush = activeBrush,
                        start = Offset(startX, centerY),
                        end = Offset(thumbX, centerY),
                        strokeWidth = trackH,
                        cap = StrokeCap.Round
                    )
                } else {
                    drawLine(
                        color = accentColor,
                        start = Offset(startX, centerY),
                        end = Offset(thumbX, centerY),
                        strokeWidth = trackH,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Drag press halo
            if (haloAlpha > 0.01f) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.22f * haloAlpha),
                    radius = rPx + 5.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }

            // Soft thumb shadow
            drawCircle(
                color = Color.Black.copy(alpha = if (isDarkSurface) 0.36f else 0.20f),
                radius = rPx + 1.dp.toPx(),
                center = Offset(thumbX, centerY + 1.dp.toPx())
            )

            // Small crisp circular white thumb
            drawCircle(
                color = thumbColor,
                radius = rPx,
                center = Offset(thumbX, centerY)
            )

            // Subtle accent rim (crisper in light mode so white thumb pops)
            drawCircle(
                color = accentColor.copy(alpha = if (isDarkSurface) 0.36f else 0.78f),
                radius = rPx,
                center = Offset(thumbX, centerY),
                style = Stroke(width = if (isDarkSurface) 1.dp.toPx() else 1.4.dp.toPx())
            )
        }
    }
}

/**
 * Custom polished Material 3 / Mika slim slider (delegates to [MikaSlimSlider]).
 */
@Composable
fun MikaSleekSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = accentColor,
    inactiveTrackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
    thumbCenterColor: Color = Color.White,
    trackHeight: Dp = 3.dp,
    thumbRadius: Dp = 6.dp,
    touchHeight: Dp = 36.dp
) {
    MikaSlimSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        valueRange = valueRange,
        onValueChangeFinished = onValueChangeFinished,
        accentColor = accentColor,
        secondaryColor = secondaryColor,
        inactiveTrackColor = inactiveTrackColor,
        thumbColor = thumbCenterColor,
        trackHeight = trackHeight,
        thumbRadius = thumbRadius,
        touchHeight = touchHeight
    )
}

/**
 * Multi-style interactive seek bar supporting 6 distinct visual designs:
 * 1. SLEEK_CAPSULE (default)
 * 2. WAVEFORM_BARS
 * 3. REAL_WAVEFORM (extracted track peaks; collapsed until new track extraction finishes)
 * 4. LIVE_FLOW_WAVEFORM (live FFT amplitude bars flowing right to left synced to playback)
 * 5. WAVY_PULSE (smooth harmonic wave synced with playback & beat energy)
 * 6. MINIMAL_GLOW
 */
@Composable
fun MikaSeekBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    seekBarStyle: SeekBarStyle = SeekBarStyle.SLEEK_CAPSULE,
    isPlaying: Boolean = false,
    trackKey: Long = 0L,
    beatEnergy: Float = 0f,
    trackWaveform: FloatArray = FloatArray(0),
    liveWaveformHistory: FloatArray = FloatArray(0),
    waveformBarCount: Int = 80,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = accentColor,
    inactiveTrackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
    thumbCenterColor: Color = Color.White,
    trackHeight: Dp = 4.dp,
    thumbRadius: Dp = 6.5.dp,
    touchHeight: Dp = 40.dp
) {
    val targetBarCount = waveformBarCount.coerceIn(40, 120)
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val clampedValue = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val fraction = ((clampedValue - valueRange.start) / span).coerceIn(0f, 1f)

    var isPressed by remember { mutableStateOf(false) }
    val animatedThumbRadius by animateDpAsState(
        targetValue = if (isPressed) thumbRadius + 2.dp else thumbRadius,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "seek_thumb_radius"
    )

    // Continuous frame-delta phase accumulator: preserves continuity on pause/resume
    val needWaveAnimation = isPlaying && (seekBarStyle == SeekBarStyle.WAVY_PULSE || seekBarStyle == SeekBarStyle.LIVE_FLOW_WAVEFORM)
    var effectivePhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(needWaveAnimation, seekBarStyle) {
        if (!needWaveAnimation) return@LaunchedEffect
        val speedFactor = if (seekBarStyle == SeekBarStyle.WAVY_PULSE) 1.45f else 3.8f
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    effectivePhase = (effectivePhase + dtSec * speedFactor) % (200f * PI.toFloat())
                }
                lastNanos = frameNanos
            }
        }
    }

    val targetBeatAmp = when {
        isPressed -> 1.05f
        isPlaying && seekBarStyle == SeekBarStyle.WAVY_PULSE -> 0.72f + beatEnergy.coerceIn(0f, 1f) * 0.28f
        isPlaying -> 0.88f + beatEnergy.coerceIn(0f, 1f) * 0.42f
        else -> 0.36f
    }
    val animatedAmplitude by animateFloatAsState(
        targetValue = targetBeatAmp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessVeryLow),
        label = "wavy_amp"
    )

    // Keyed by trackKey so switching tracks never carries stale reveal state from previous song
    val realWaveReady = seekBarStyle != SeekBarStyle.REAL_WAVEFORM || trackWaveform.size >= 8
    val realWaveReveal by key(trackKey, seekBarStyle) {
        animateFloatAsState(
            targetValue = if (realWaveReady) 1f else 0f,
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
            label = "real_wave_reveal"
        )
    }

    // Smooth per-bar interpolator for Live Flow Bar so bars glide fluidly without jitter
    val smoothedLiveBars = remember(trackKey, targetBarCount) { FloatArray(targetBarCount) { 0.16f } }
    val latestLiveHistory by rememberUpdatedState(liveWaveformHistory)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    LaunchedEffect(
        seekBarStyle,
        trackKey,
        isPlaying,
        targetBarCount,
        if (!isPlaying) liveWaveformHistory else null
    ) {
        if (seekBarStyle != SeekBarStyle.LIVE_FLOW_WAVEFORM) return@LaunchedEffect
        while (true) {
            var settledWhilePaused = false
            withFrameNanos {
                val src = latestLiveHistory
                val hasSamples = src.size >= 8 && src.any { it > 0.06f }
                var maxDiff = 0f
                for (i in 0 until targetBarCount) {
                    val target = when {
                        hasSamples -> {
                            val mappedIdx = ((i.toFloat() / targetBarCount.coerceAtLeast(1)) * src.size)
                                .toInt()
                                .coerceIn(0, src.lastIndex)
                            src[mappedIdx].coerceIn(0.08f, 1f)
                        }
                        latestIsPlaying -> {
                            val wave = sin(i * 0.40f - effectivePhase * 1.45f) * 0.28f +
                                sin(i * 0.82f - effectivePhase * 2.25f) * 0.16f
                            (0.42f + wave).coerceIn(0.12f, 0.92f)
                        }
                        else -> 0.14f
                    }
                    val cur = smoothedLiveBars[i]
                    val rate = if (target > cur) 0.34f else 0.22f
                    val next = cur + (target - cur) * rate
                    smoothedLiveBars[i] = next
                    val diff = abs(target - next)
                    if (diff > maxDiff) maxDiff = diff
                }
                if (!latestIsPlaying && maxDiff < 0.002f) {
                    if (!hasSamples) {
                        for (i in 0 until targetBarCount) smoothedLiveBars[i] = 0.14f
                    }
                    settledWhilePaused = true
                }
            }
            if (settledWhilePaused) break
        }
    }

    val wavePath = remember { Path() }
    val activeVerticalBrush = remember(accentColor, secondaryColor) {
        Brush.verticalGradient(listOf(secondaryColor, accentColor))
    }
    val inactiveVerticalBrush = remember(inactiveTrackColor) {
        Brush.verticalGradient(listOf(inactiveTrackColor, inactiveTrackColor))
    }
    val liveInactiveVerticalBrush = remember(accentColor, inactiveTrackColor) {
        Brush.verticalGradient(
            listOf(
                accentColor.copy(alpha = 0.28f),
                inactiveTrackColor.copy(alpha = 0.72f)
            )
        )
    }
    val wavyStrokeBrush = remember(accentColor, secondaryColor) {
        Brush.horizontalGradient(listOf(accentColor, secondaryColor))
    }

    val fallbackWaveform = remember {
        floatArrayOf(
            0.32f, 0.55f, 0.80f, 0.48f, 0.94f, 0.65f, 0.42f, 0.88f,
            0.70f, 0.38f, 0.62f, 0.95f, 0.76f, 0.45f, 0.84f, 0.56f,
            0.35f, 0.72f, 0.90f, 0.60f, 0.44f, 0.78f, 0.52f, 0.86f,
            0.66f, 0.40f, 0.74f, 0.92f, 0.54f, 0.36f, 0.68f, 0.48f,
            0.58f, 0.82f, 0.46f, 0.76f, 0.62f, 0.89f, 0.50f, 0.38f,
            0.71f, 0.85f, 0.43f, 0.64f, 0.78f, 0.51f, 0.67f, 0.40f
        )
    }

    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(touchHeight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = clampedValue,
                    range = valueRange
                )
            },
        contentAlignment = Alignment.Center
    ) {
        val horizontalPadPx = with(density) { (thumbRadius + 2.dp).toPx() }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(valueRange, horizontalPadPx) {
                    fun fractionFromX(x: Float): Float {
                        val usable = (size.width.toFloat() - horizontalPadPx * 2f).coerceAtLeast(1f)
                        return ((x - horizontalPadPx) / usable).coerceIn(0f, 1f)
                    }
                    detectTapGestures { offset ->
                        val f = fractionFromX(offset.x)
                        latestOnValueChange(valueRange.start + f * span)
                        latestOnFinished?.invoke()
                    }
                }
                .pointerInput(valueRange, horizontalPadPx) {
                    fun fractionFromX(x: Float): Float {
                        val usable = (size.width.toFloat() - horizontalPadPx * 2f).coerceAtLeast(1f)
                        return ((x - horizontalPadPx) / usable).coerceIn(0f, 1f)
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            isPressed = true
                            val f = fractionFromX(startOffset.x)
                            latestOnValueChange(valueRange.start + f * span)
                        },
                        onDragEnd = {
                            isPressed = false
                            latestOnFinished?.invoke()
                        },
                        onDragCancel = {
                            isPressed = false
                            latestOnFinished?.invoke()
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val f = fractionFromX(change.position.x)
                            latestOnValueChange(valueRange.start + f * span)
                        }
                    )
                }
        ) {
            val centerY = size.height / 2f
            val startX = horizontalPadPx
            val endX = (size.width - horizontalPadPx).coerceAtLeast(startX + 1f)
            val usableW = endX - startX
            val thumbX = startX + usableW * fraction
            val rPx = animatedThumbRadius.toPx()

            when (seekBarStyle) {
                SeekBarStyle.SLEEK_CAPSULE -> {
                    val trackH = trackHeight.toPx()
                    drawRoundRect(
                        color = inactiveTrackColor,
                        topLeft = Offset(startX, centerY - trackH / 2f),
                        size = Size(usableW, trackH),
                        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                    )
                    val activeW = (thumbX - startX).coerceAtLeast(0f)
                    if (activeW > 0.5f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(accentColor, secondaryColor),
                                startX = startX,
                                endX = endX
                            ),
                            topLeft = Offset(startX, centerY - trackH / 2f),
                            size = Size(activeW, trackH),
                            cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                        )
                    }
                    drawCircle(color = accentColor, radius = rPx, center = Offset(thumbX, centerY))
                    drawCircle(color = thumbCenterColor, radius = rPx * 0.54f, center = Offset(thumbX, centerY))
                }

                SeekBarStyle.WAVEFORM_BARS,
                SeekBarStyle.REAL_WAVEFORM -> {
                    val isReal = seekBarStyle == SeekBarStyle.REAL_WAVEFORM
                    if (isReal && realWaveReveal < 0.08f) {
                        // Collapsed slim minimal baseline while extracting new track waveform
                        val collapsedH = 3.dp.toPx()
                        drawRoundRect(
                            color = inactiveTrackColor,
                            topLeft = Offset(startX, centerY - collapsedH / 2f),
                            size = Size(usableW, collapsedH),
                            cornerRadius = CornerRadius(collapsedH / 2f, collapsedH / 2f)
                        )
                        val activeW = (thumbX - startX).coerceAtLeast(0f)
                        if (activeW > 0.5f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(accentColor, secondaryColor),
                                    startX = startX,
                                    endX = endX
                                ),
                                topLeft = Offset(startX, centerY - collapsedH / 2f),
                                size = Size(activeW, collapsedH),
                                cornerRadius = CornerRadius(collapsedH / 2f, collapsedH / 2f)
                            )
                        }
                        drawCircle(
                            color = accentColor,
                            radius = 4.6.dp.toPx(),
                            center = Offset(thumbX, centerY)
                        )
                        drawCircle(
                            color = thumbCenterColor,
                            radius = 2.6.dp.toPx(),
                            center = Offset(thumbX, centerY)
                        )
                    } else {
                        val sourceBars = if (isReal) {
                            if (trackWaveform.size >= 8) trackWaveform else FloatArray(targetBarCount) { 0.14f }
                        } else {
                            fallbackWaveform
                        }
                        val barCount = targetBarCount
                        val step = usableW / barCount.toFloat()
                        val barW = (step * 0.58f).coerceIn(1.1.dp.toPx(), 4.5.dp.toPx())
                        val maxBarH = (size.height * (if (isReal) 0.78f else 0.64f))
                            .coerceAtLeast(14.dp.toPx())
                        val reveal = if (isReal) realWaveReveal else 1f
                        val minBarH = 2.8.dp.toPx()

                        for (i in 0 until barCount) {
                            val srcIndex = ((i.toFloat() / barCount.coerceAtLeast(1)) * sourceBars.size)
                                .toInt()
                                .coerceIn(0, sourceBars.lastIndex)
                            val barCenterX = startX + (i + 0.5f) * step
                            val barFraction = (i + 0.5f) / barCount.toFloat()
                            val amplitude = sourceBars[srcIndex].coerceIn(0.12f, 1.0f)
                            val targetBarH = (maxBarH * amplitude).coerceAtLeast(minBarH)
                            val barH = minBarH + (targetBarH - minBarH) * reveal
                            val isPast = barFraction <= fraction
                            val nearThumb = abs(barFraction - fraction) < (1.5f / barCount)
                            val brush = if (isPast) activeVerticalBrush else inactiveVerticalBrush
                            val boost = if (nearThumb && isPressed) 1.16f else 1f
                            val finalH = (barH * boost).coerceAtMost(size.height * 0.90f)
                            drawRoundRect(
                                brush = brush,
                                topLeft = Offset(barCenterX - barW / 2f, centerY - finalH / 2f),
                                size = Size(barW, finalH),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                        }
                        val fullNeedleH = (size.height * 0.74f).coerceAtLeast(18.dp.toPx())
                        val needleH = (6.dp.toPx() + (fullNeedleH - 6.dp.toPx()) * reveal)
                        drawRoundRect(
                            color = accentColor,
                            topLeft = Offset(thumbX - 2.2.dp.toPx(), centerY - needleH / 2f),
                            size = Size(4.4.dp.toPx(), needleH),
                            cornerRadius = CornerRadius(2.2.dp.toPx(), 2.2.dp.toPx())
                        )
                        drawRoundRect(
                            color = thumbCenterColor,
                            topLeft = Offset(thumbX - 1.2.dp.toPx(), centerY - needleH * 0.40f),
                            size = Size(2.4.dp.toPx(), needleH * 0.80f),
                            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                        )
                    }
                }

                SeekBarStyle.LIVE_FLOW_WAVEFORM -> {
                    val liveCount = minOf(targetBarCount, smoothedLiveBars.size).coerceAtLeast(1)
                    val step = usableW / liveCount.toFloat()
                    val barW = (step * 0.62f).coerceIn(1.2.dp.toPx(), 4.5.dp.toPx())
                    val maxBarH = (size.height * 0.80f).coerceAtLeast(16.dp.toPx())

                    // Subtle progress baseline underneath live flowing bars
                    val railH = 2.dp.toPx()
                    drawRoundRect(
                        color = inactiveTrackColor.copy(alpha = 0.45f),
                        topLeft = Offset(startX, centerY - railH / 2f),
                        size = Size(usableW, railH),
                        cornerRadius = CornerRadius(railH / 2f, railH / 2f)
                    )

                    val activeBeatScale = if (isPlaying) 0.92f + beatEnergy.coerceIn(0f, 1f) * 0.20f else 1f
                    for (i in 0 until liveCount) {
                        val barCenterX = startX + (i + 0.5f) * step
                        val barFraction = (i + 0.5f) / liveCount.toFloat()
                        val rawAmp = (smoothedLiveBars[i] * activeBeatScale).coerceIn(0.10f, 1f)
                        val edgeTaper = sin(barFraction * PI.toFloat()).coerceIn(0.45f, 1f)
                        val barH = (maxBarH * rawAmp * edgeTaper).coerceAtLeast(3.2.dp.toPx())
                        val isPast = barFraction <= fraction
                        val barBrush = if (isPast) activeVerticalBrush else liveInactiveVerticalBrush
                        drawRoundRect(
                            brush = barBrush,
                            topLeft = Offset(barCenterX - barW / 2f, centerY - barH / 2f),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }

                    val needleH = (size.height * 0.74f).coerceAtLeast(20.dp.toPx())
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(thumbX - 2.2.dp.toPx(), centerY - needleH / 2f),
                        size = Size(4.4.dp.toPx(), needleH),
                        cornerRadius = CornerRadius(2.2.dp.toPx(), 2.2.dp.toPx())
                    )
                    drawRoundRect(
                        color = thumbCenterColor,
                        topLeft = Offset(thumbX - 1.2.dp.toPx(), centerY - needleH * 0.40f),
                        size = Size(2.4.dp.toPx(), needleH * 0.80f),
                        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                    )
                }

                SeekBarStyle.WAVY_PULSE -> {
                    val strokeW = (trackHeight * 0.92f).toPx().coerceAtLeast(2.8.dp.toPx())
                    if (thumbX < endX - 1f) {
                        drawLine(
                            color = inactiveTrackColor,
                            start = Offset(thumbX, centerY),
                            end = Offset(endX, centerY),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }
                    val activeW = (thumbX - startX).coerceAtLeast(0f)
                    if (activeW > 1f) {
                        val amp = 3.4.dp.toPx() * animatedAmplitude
                        val wavelength = 30.dp.toPx()
                        wavePath.reset()
                        val steps = (activeW / 2f).toInt().coerceIn(18, 180)
                        for (s in 0..steps) {
                            val t = s.toFloat() / steps.toFloat()
                            val px = startX + activeW * t
                            val edgeTaper = sin(t * PI).toFloat().coerceIn(0.10f, 1f)
                            val primaryWave = sin((px / wavelength) * 2f * PI.toFloat() - effectivePhase)
                            val harmonicWave = 0.14f * sin((px / (wavelength * 0.62f)) * 2f * PI.toFloat() - effectivePhase * 1.15f)
                            val py = centerY + (primaryWave + harmonicWave) * amp * edgeTaper
                            if (s == 0) wavePath.moveTo(px, py) else wavePath.lineTo(px, py)
                        }
                        if (isPlaying) {
                            drawPath(
                                path = wavePath,
                                color = accentColor.copy(alpha = 0.16f + beatEnergy * 0.10f),
                                style = Stroke(width = strokeW * 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        drawPath(
                            path = wavePath,
                            brush = wavyStrokeBrush,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    val pillH = if (isPressed) 19.dp.toPx() else 15.dp.toPx()
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(thumbX - 3.dp.toPx(), centerY - pillH / 2f),
                        size = Size(6.dp.toPx(), pillH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    drawRoundRect(
                        color = thumbCenterColor,
                        topLeft = Offset(thumbX - 1.4.dp.toPx(), centerY - pillH * 0.34f),
                        size = Size(2.8.dp.toPx(), pillH * 0.68f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }

                SeekBarStyle.MINIMAL_GLOW -> {
                    val beamH = 2.4.dp.toPx()
                    drawRoundRect(
                        color = inactiveTrackColor,
                        topLeft = Offset(startX, centerY - beamH / 2f),
                        size = Size(usableW, beamH),
                        cornerRadius = CornerRadius(beamH / 2f, beamH / 2f)
                    )
                    val activeW = (thumbX - startX).coerceAtLeast(0f)
                    if (activeW > 0.5f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(accentColor.copy(alpha = 0.25f), secondaryColor.copy(alpha = 0.36f)),
                                startX = startX,
                                endX = endX
                            ),
                            topLeft = Offset(startX, centerY - beamH * 1.9f),
                            size = Size(activeW, beamH * 3.8f),
                            cornerRadius = CornerRadius(beamH * 2f, beamH * 2f)
                        )
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(accentColor, secondaryColor),
                                startX = startX,
                                endX = endX
                            ),
                            topLeft = Offset(startX, centerY - beamH / 2f),
                            size = Size(activeW, beamH),
                            cornerRadius = CornerRadius(beamH / 2f, beamH / 2f)
                        )
                    }
                    drawCircle(color = thumbCenterColor, radius = rPx * 0.78f, center = Offset(thumbX, centerY))
                    drawCircle(
                        color = accentColor,
                        radius = rPx * 0.92f,
                        center = Offset(thumbX, centerY),
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }
            }
        }
    }
}
