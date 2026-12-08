package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Rect
import android.media.AudioManager
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.VideoPlaybackUiState
import com.example.model.VideoResizeMode
import com.example.ui.components.MikaIconTooltip
import com.example.ui.components.MikaSleekSlider
import com.example.ui.components.MikaTooltipIconButton
import com.example.ui.icons.MikaIcons
import com.example.util.Formatters
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class VideoHudMode {
    NONE,
    BRIGHTNESS,
    VOLUME,
    SEEK,
    ACTION,
    SPEED_2X
}

@Composable
fun FullVideoPlayerScreen(
    videoState: VideoPlaybackUiState,
    videoAspectRatio: Float,
    onMinimize: () -> Unit,
    onAttachSurface: (SurfaceView) -> Unit,
    onDetachSurface: (SurfaceView) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onCycleResizeMode: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleMute: () -> Unit = {},
    onToggleLoop: () -> Unit = {},
    isInPipMode: Boolean = false,
    onEnterPip: (() -> Unit)? = null,
    onVideoSurfaceBoundsChanged: (Rect?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val video = videoState.currentVideo ?: return
    val accent = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val haptic = LocalHapticFeedback.current
    val gestureScope = rememberCoroutineScope()

    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var dragDownOffsetPx by remember { mutableFloatStateOf(0f) }
    var userZoomScale by remember { mutableFloatStateOf(1f) }
    var isLandscapeForced by remember { mutableStateOf(false) }

    // Interactive gesture HUD state
    var hudMode by remember { mutableStateOf(VideoHudMode.NONE) }
    var hudFraction by remember { mutableFloatStateOf(0.5f) }
    var hudLabel by remember { mutableStateOf("") }
    var hudClearToken by remember { mutableIntStateOf(0) }
    var is2xFastForwardActive by remember { mutableStateOf(false) }
    var speedBefore2x by remember { mutableFloatStateOf(1.0f) }

    val initialWindowBrightness = remember(activity) {
        activity?.window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
    var playerBrightness by remember(video.contentUri) {
        mutableFloatStateOf(
            if (initialWindowBrightness in 0.01f..1f) initialWindowBrightness else 0.5f
        )
    }

    fun restoreWindowBrightness() {
        activity?.window?.let { win ->
            val lp = win.attributes
            if (lp.screenBrightness != initialWindowBrightness) {
                lp.screenBrightness = initialWindowBrightness
                win.attributes = lp
            }
        }
    }

    fun exitVideoPlayer() {
        restoreWindowBrightness()
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onMinimize()
    }

    val latestDurationMs by rememberUpdatedState(videoState.durationMs.coerceAtLeast(1L))
    val latestPositionMs by rememberUpdatedState(videoState.positionMs.coerceAtLeast(0L))
    val latestSpeed by rememberUpdatedState(videoState.playbackSpeed)
    val latestIsPlaying by rememberUpdatedState(videoState.isPlaying)
    val latestIsLocked by rememberUpdatedState(videoState.isControlsLocked)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)
    val latestOnSeekRelative by rememberUpdatedState(onSeekRelative)
    val latestOnTogglePlayPause by rememberUpdatedState(onTogglePlayPause)
    val latestOnSetSpeed by rememberUpdatedState(onSetSpeed)

    DisposableEffect(Unit) {
        onDispose {
            onVideoSurfaceBoundsChanged(null)
            restoreWindowBrightness()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(videoState.isFullScreenOpen) {
        if (!videoState.isFullScreenOpen) {
            restoreWindowBrightness()
        }
    }

    LaunchedEffect(hudClearToken) {
        if (hudClearToken > 0 && hudMode != VideoHudMode.SPEED_2X) {
            delay(850L)
            hudMode = VideoHudMode.NONE
        }
    }

    BackHandler(enabled = !isInPipMode) {
        if (videoState.isControlsLocked) {
            onToggleLock()
            controlsVisible = true
        } else {
            exitVideoPlayer()
        }
    }

    LaunchedEffect(controlsVisible, videoState.isPlaying, videoState.isControlsLocked, interactionTick) {
        if (controlsVisible && videoState.isPlaying && !showSpeedMenu && !is2xFastForwardActive) {
            delay(3200L)
            controlsVisible = false
        }
    }

    fun showTransientHud(mode: VideoHudMode, label: String, fraction: Float = hudFraction) {
        hudMode = mode
        hudLabel = label
        hudFraction = fraction
        hudClearToken++
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragDownOffsetPx.roundToInt()) }
            .background(Color.Black)
            .pointerInput(videoState.isControlsLocked, isInPipMode) {
                if (isInPipMode) return@pointerInput
                var lastTapTime = 0L
                var lastTapX = 0f
                var lastTapY = 0f
                var pendingSingleTapJob: Job? = null
                val doubleTapSlopPx = with(density) { 64.dp.toPx() }
                val touchSlopPx = viewConfiguration.touchSlop.coerceAtLeast(14f)

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    interactionTick++

                    if (latestIsLocked) {
                        var moved = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) {
                                if (!moved) controlsVisible = !controlsVisible
                                break
                            }
                            if (hypot(ch.position.x - down.position.x, ch.position.y - down.position.y) > touchSlopPx) {
                                moved = true
                            }
                        }
                        return@awaitEachGesture
                    }

                    // 0 = undecided, 1 = horizontal seek, 2 = vertical left brightness, 3 = vertical right volume, 4 = multi-touch/zoom
                    var mode = 0
                    var totalX = 0f
                    var totalY = 0f
                    var cancelledForGesture = false
                    var longPressActivated = false
                    var previewTargetMs = latestPositionMs
                    val initialVolumeFloat = audioManager?.let {
                        it.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                    } ?: 5f
                    val maxVolume = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
                    var volumeDraftFloat = initialVolumeFloat

                    var brightnessDraft = playerBrightness

                    val longPressJob = gestureScope.launch {
                        delay(420L)
                        if (mode == 0 && !cancelledForGesture) {
                            longPressActivated = true
                            speedBefore2x = latestSpeed
                            is2xFastForwardActive = true
                            latestOnSetSpeed(2.0f)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            hudMode = VideoHudMode.SPEED_2X
                            hudLabel = "2.0x Speed"
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val activePressed = event.changes.count { it.pressed }
                            if (activePressed >= 2) {
                                mode = 4
                                cancelledForGesture = true
                                longPressJob.cancel()
                                pendingSingleTapJob?.cancel()
                                if (longPressActivated) {
                                    longPressActivated = false
                                    is2xFastForwardActive = false
                                    latestOnSetSpeed(speedBefore2x)
                                    hudMode = VideoHudMode.NONE
                                }
                                break
                            }

                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                longPressJob.cancel()
                                if (longPressActivated) {
                                    longPressActivated = false
                                    is2xFastForwardActive = false
                                    latestOnSetSpeed(speedBefore2x)
                                    hudMode = VideoHudMode.NONE
                                } else if (mode == 1) {
                                    latestOnSeekTo(previewTargetMs)
                                    hudClearToken++
                                } else if (mode == 2 || mode == 3) {
                                    hudClearToken++
                                } else if (!cancelledForGesture && mode == 0) {
                                    val now = change.uptimeMillis
                                    val dist = hypot(change.position.x - lastTapX, change.position.y - lastTapY)
                                    if (now - lastTapTime <= 270L && dist <= doubleTapSlopPx) {
                                        pendingSingleTapJob?.cancel()
                                        lastTapTime = 0L
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        when {
                                            change.position.x < w * 0.35f -> {
                                                latestOnSeekRelative(-10_000L)
                                                showTransientHud(VideoHudMode.ACTION, "-10s")
                                            }
                                            change.position.x > w * 0.65f -> {
                                                latestOnSeekRelative(10_000L)
                                                showTransientHud(VideoHudMode.ACTION, "+10s")
                                            }
                                            else -> {
                                                val willPlay = !latestIsPlaying
                                                latestOnTogglePlayPause()
                                                showTransientHud(
                                                    VideoHudMode.ACTION,
                                                    if (willPlay) "Play" else "Pause"
                                                )
                                            }
                                        }
                                    } else {
                                        lastTapTime = now
                                        lastTapX = change.position.x
                                        lastTapY = change.position.y
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = gestureScope.launch {
                                            delay(260L)
                                            controlsVisible = !controlsVisible
                                        }
                                    }
                                }
                                break
                            }

                            val delta = change.positionChange()
                            totalX += delta.x
                            totalY += delta.y

                            if (longPressActivated) {
                                change.consume()
                                continue
                            }

                            if (mode == 0) {
                                val dist = hypot(totalX, totalY)
                                if (dist > touchSlopPx) {
                                    longPressJob.cancel()
                                    pendingSingleTapJob?.cancel()
                                    cancelledForGesture = true
                                    mode = if (abs(totalX) > abs(totalY) * 1.15f) {
                                        1
                                    } else if (down.position.x < size.width / 2f) {
                                        2
                                    } else {
                                        3
                                    }
                                }
                            }

                            when (mode) {
                                1 -> {
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val spanMs = minOf(90_000L, latestDurationMs.coerceAtLeast(15_000L))
                                    val deltaMs = ((totalX / w) * spanMs).roundToInt().toLong()
                                    previewTargetMs = (latestPositionMs + deltaMs).coerceIn(0L, latestDurationMs)
                                    val sign = if (deltaMs >= 0) "+" else "-"
                                    hudMode = VideoHudMode.SEEK
                                    hudLabel = "$sign${abs(deltaMs) / 1000}s  •  ${Formatters.formatDuration(previewTargetMs)}"
                                }
                                2 -> {
                                    change.consume()
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    brightnessDraft = (brightnessDraft - delta.y / (h * 0.65f)).coerceIn(0.01f, 1f)
                                    playerBrightness = brightnessDraft
                                    activity?.window?.let { win ->
                                        val lp = win.attributes
                                        lp.screenBrightness = brightnessDraft
                                        win.attributes = lp
                                    }
                                    hudMode = VideoHudMode.BRIGHTNESS
                                    hudFraction = brightnessDraft
                                    hudLabel = "${(brightnessDraft * 100).roundToInt()}%"
                                }
                                3 -> {
                                    change.consume()
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    volumeDraftFloat = (volumeDraftFloat - (delta.y / (h * 0.65f)) * maxVolume)
                                        .coerceIn(0f, maxVolume.toFloat())
                                    val targetVol = volumeDraftFloat.roundToInt().coerceIn(0, maxVolume)
                                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    val pct = (targetVol.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                                    hudMode = VideoHudMode.VOLUME
                                    hudFraction = pct
                                    hudLabel = "${(pct * 100).roundToInt()}%"
                                }
                            }
                        }
                    } finally {
                        longPressJob.cancel()
                        if (longPressActivated) {
                            is2xFastForwardActive = false
                            latestOnSetSpeed(speedBefore2x)
                            if (hudMode == VideoHudMode.SPEED_2X) {
                                hudMode = VideoHudMode.NONE
                            }
                        }
                    }
                }
            }
            .testTag("full_video_player_screen")
    ) {
        // Video Surface sized accurately according to resizeMode + 2-finger pinch zoom
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .pointerInput(videoState.isControlsLocked) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2 && !latestIsLocked) {
                                val zoomChange = event.calculateZoom()
                                if (abs(zoomChange - 1f) > 0.005f) {
                                    userZoomScale = (userZoomScale * zoomChange).coerceIn(1f, 3f)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val safeRatio = videoAspectRatio.coerceIn(0.25f, 4.0f)
            val containerRatio = maxW / maxH

            val effectiveResizeMode = if (isInPipMode) VideoResizeMode.FIT else videoState.resizeMode
            val (targetW, targetH) = when (effectiveResizeMode) {
                VideoResizeMode.FIT -> {
                    if (containerRatio > safeRatio) (maxH * safeRatio) to maxH
                    else maxW to (maxW / safeRatio)
                }
                VideoResizeMode.FILL -> {
                    if (containerRatio > safeRatio) maxW to (maxW / safeRatio)
                    else (maxH * safeRatio) to maxH
                }
                VideoResizeMode.ZOOM -> {
                    val baseW = if (containerRatio > safeRatio) maxW else (maxH * safeRatio)
                    val baseH = if (containerRatio > safeRatio) (maxW / safeRatio) else maxH
                    (baseW * 1.15f) to (baseH * 1.15f)
                }
                VideoResizeMode.STRETCH -> maxW to maxH
            }

            val wDp = with(density) { targetW.toDp() }
            val hDp = with(density) { targetH.toDp() }

            AndroidView(
                factory = { ctx ->
                    SurfaceView(ctx).apply {
                        keepScreenOn = videoState.isPlaying && !isInPipMode
                        onAttachSurface(this)
                    }
                },
                update = { sv ->
                    sv.keepScreenOn = videoState.isPlaying && !isInPipMode
                    onAttachSurface(sv)
                },
                onRelease = { sv ->
                    sv.keepScreenOn = false
                    onDetachSurface(sv)
                },
                modifier = Modifier
                    .size(width = wDp, height = hDp)
                    .onGloballyPositioned { coords ->
                        if (!isInPipMode) {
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
                    }
                    .graphicsLayer(
                        scaleX = if (isInPipMode) 1f else userZoomScale,
                        scaleY = if (isInPipMode) 1f else userZoomScale
                    )
            )
        }

        // Gesture HUD Overlays (Brightness / Volume / Seek / Action / 2x Speed)
        AnimatedVisibility(
            visible = !isInPipMode && (hudMode == VideoHudMode.BRIGHTNESS || hudMode == VideoHudMode.VOLUME),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (hudMode == VideoHudMode.BRIGHTNESS) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.72f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when {
                            hudMode == VideoHudMode.BRIGHTNESS -> MikaIcons.SystemTheme
                            hudFraction <= 0.01f -> MikaIcons.VolumeMute
                            else -> MikaIcons.VolumeHigh
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height(110.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(hudFraction.coerceIn(0f, 1f))
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                    Text(
                        text = hudLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !isInPipMode && (hudMode == VideoHudMode.SEEK || hudMode == VideoHudMode.ACTION || hudMode == VideoHudMode.SPEED_2X),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (hudMode == VideoHudMode.SPEED_2X) Alignment.TopCenter else Alignment.Center)
                .then(if (hudMode == VideoHudMode.SPEED_2X) Modifier.statusBarsPadding().padding(top = 64.dp) else Modifier)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.76f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hudMode == VideoHudMode.SPEED_2X) {
                        Icon(MikaIcons.Forward, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = hudLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }

        // Locked Screen Floating Unlock Button
        AnimatedVisibility(
            visible = !isInPipMode && videoState.isControlsLocked && controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
        ) {
            Surface(
                onClick = {
                    interactionTick++
                    onToggleLock()
                    controlsVisible = true
                },
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier.testTag("video_unlock_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(MikaIcons.Unlock, contentDescription = "Unlock screen", tint = Color.White, modifier = Modifier.size(20.dp))
                    Text("Unlock", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Unlocked Controls Overlay
        AnimatedVisibility(
            visible = !isInPipMode && !videoState.isControlsLocked && controlsVisible,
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
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.18f),
                                Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Bar (downward swipe minimizes the video player cleanly without interfering with body gestures)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .pointerInput(videoState.isControlsLocked) {
                            detectVerticalDragGestures(
                                onDragStart = { dragDownOffsetPx = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    if (!latestIsLocked) {
                                        dragDownOffsetPx = (dragDownOffsetPx + dragAmount).coerceAtLeast(0f)
                                    }
                                },
                                onDragEnd = {
                                    val threshold = with(density) { 36.dp.toPx() }
                                    if (!latestIsLocked && dragDownOffsetPx > threshold) {
                                        dragDownOffsetPx = 0f
                                        exitVideoPlayer()
                                    } else {
                                        dragDownOffsetPx = 0f
                                    }
                                },
                                onDragCancel = { dragDownOffsetPx = 0f }
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MikaTooltipIconButton(
                        description = "Minimize video",
                        onClick = { exitVideoPlayer() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_minimize_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.ArrowDown,
                            contentDescription = "Minimize video",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (video.width > 0 && video.height > 0) {
                            Text(
                                text = "${video.width}×${video.height}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.74f)
                            )
                        }
                    }

                    // Speed Selector
                    Box {
                        Surface(
                            onClick = {
                                interactionTick++
                                showSpeedMenu = true
                            },
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.2gx", videoState.playbackSpeed),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showSpeedMenu,
                            onDismissRequest = { showSpeedMenu = false }
                        ) {
                            listOf(1.0f, 1.25f, 1.5f, 1.7f, 2.0f).forEach { spd ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${spd}x",
                                            fontWeight = FontWeight.Bold,
                                            color = if (abs(videoState.playbackSpeed - spd) < 0.02f) {
                                                accent
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    },
                                    onClick = {
                                        showSpeedMenu = false
                                        interactionTick++
                                        onSetSpeed(spd)
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(6.dp))

                    if (onEnterPip != null) {
                        MikaTooltipIconButton(
                            description = "Picture in Picture",
                            onClick = {
                                interactionTick++
                                onEnterPip()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_pip_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.PictureInPicture,
                                contentDescription = "Picture in Picture",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    MikaTooltipIconButton(
                        description = "Rotate orientation",
                        onClick = {
                            interactionTick++
                            isLandscapeForced = !isLandscapeForced
                            activity?.requestedOrientation = if (isLandscapeForced) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.Refresh,
                            contentDescription = "Rotate orientation",
                            tint = if (isLandscapeForced) accent else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    MikaTooltipIconButton(
                        description = "Aspect mode (${videoState.resizeMode.label})",
                        onClick = {
                            interactionTick++
                            userZoomScale = 1f
                            onCycleResizeMode()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.AspectRatio,
                            contentDescription = "Aspect mode ${videoState.resizeMode.label}",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    MikaTooltipIconButton(
                        description = "Lock controls",
                        onClick = {
                            interactionTick++
                            onToggleLock()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.Lock,
                            contentDescription = "Lock controls",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Center Playback Controls
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MikaTooltipIconButton(
                        description = "Previous video",
                        onClick = {
                            interactionTick++
                            onSkipPrevious()
                        },
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(MikaIcons.PreviousBold, contentDescription = "Previous video", tint = Color.White, modifier = Modifier.size(30.dp))
                    }

                    MikaTooltipIconButton(
                        description = "Rewind 10s",
                        onClick = {
                            interactionTick++
                            onSeekRelative(-10_000L)
                        },
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(MikaIcons.Replay, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }

                    MikaIconTooltip(description = if (videoState.isPlaying) "Pause" else "Play") {
                        Surface(
                            onClick = {
                                interactionTick++
                                onTogglePlayPause()
                            },
                            shape = CircleShape,
                            color = accent,
                            modifier = Modifier
                                .size(68.dp)
                                .testTag("video_full_play_pause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (videoState.isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                                    contentDescription = if (videoState.isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }

                    MikaTooltipIconButton(
                        description = "Forward 10s",
                        onClick = {
                            interactionTick++
                            onSeekRelative(10_000L)
                        },
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(MikaIcons.Forward, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }

                    MikaTooltipIconButton(
                        description = "Next video",
                        onClick = {
                            interactionTick++
                            onSkipNext()
                        },
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(MikaIcons.NextBold, contentDescription = "Next video", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }

                // Bottom Seekbar & Duration
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val total = videoState.durationMs.coerceAtLeast(1L)
                    var isDragging by remember { mutableStateOf(false) }
                    var draftFraction by remember { mutableFloatStateOf(0f) }
                    val sliderVal = if (isDragging) {
                        draftFraction
                    } else {
                        (videoState.positionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    }

                    MikaSleekSlider(
                        value = sliderVal,
                        onValueChange = {
                            interactionTick++
                            isDragging = true
                            draftFraction = it
                        },
                        onValueChangeFinished = {
                            interactionTick++
                            onSeekTo((draftFraction * total).toLong())
                            isDragging = false
                        },
                        accentColor = accent,
                        secondaryColor = accent.copy(alpha = 0.7f),
                        inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                        thumbCenterColor = Color.White,
                        trackHeight = 6.dp,
                        thumbRadius = 9.dp,
                        touchHeight = 36.dp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val shownPos = if (isDragging) (draftFraction * total).toLong() else videoState.positionMs
                        Text(
                            text = "${Formatters.formatDuration(shownPos)} / ${Formatters.formatDuration(videoState.durationMs)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MikaTooltipIconButton(
                                description = if (videoState.isMuted) "Unmute audio" else "Mute audio",
                                onClick = {
                                    interactionTick++
                                    onToggleMute()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (videoState.isMuted) MikaIcons.VolumeMute else MikaIcons.VolumeHigh,
                                    contentDescription = if (videoState.isMuted) "Unmute" else "Mute",
                                    tint = if (videoState.isMuted) accent else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            MikaTooltipIconButton(
                                description = if (videoState.isLooping) "Loop video (On)" else "Loop video",
                                onClick = {
                                    interactionTick++
                                    onToggleLoop()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.RepeatOne,
                                    contentDescription = "Toggle loop",
                                    tint = if (videoState.isLooping) accent else Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (userZoomScale > 1.05f) {
                                Surface(
                                    onClick = {
                                        interactionTick++
                                        userZoomScale = 1f
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = accent.copy(alpha = 0.85f)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.1fx", userZoomScale),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    interactionTick++
                                    userZoomScale = 1f
                                    onCycleResizeMode()
                                },
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = videoState.resizeMode.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
