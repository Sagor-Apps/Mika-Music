package dev.sagor.mika.ui.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Rect
import android.media.AudioManager
import android.net.Uri
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.text.Cue
import com.example.R
import dev.sagor.mika.model.ResumedVideoBanner
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.model.VideoPositionState
import dev.sagor.mika.model.VideoResizeMode
import dev.sagor.mika.model.VideoTrackOption
import dev.sagor.mika.ui.components.MikaIconTooltip
import dev.sagor.mika.ui.components.MikaSleekSlider
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale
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

@OptIn(ExperimentalMaterial3Api::class)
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
    positionStateFlow: StateFlow<VideoPositionState> = remember(videoState.currentVideo?.durationMs) {
        MutableStateFlow(VideoPositionState(durationMs = videoState.currentVideo?.durationMs ?: 0L))
    },
    hasMeasuredVideoAspectRatio: Boolean = false,
    playbackError: String? = null,
    audioTracks: List<VideoTrackOption> = emptyList(),
    subtitleTracks: List<VideoTrackOption> = emptyList(),
    subtitleCuesFlow: StateFlow<List<Cue>> = remember { MutableStateFlow(emptyList()) },
    resumedBanner: ResumedVideoBanner? = null,
    onSelectAudioTrack: (VideoTrackOption) -> Unit = {},
    onSelectSubtitleTrack: (VideoTrackOption?) -> Unit = {},
    onLoadExternalSubtitle: (Uri) -> Unit = {},
    onClearError: () -> Unit = {},
    onCloseFromError: () -> Unit = onMinimize,
    onConsumeResumedBanner: () -> Unit = {},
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
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var dragDownOffsetPx by remember { mutableFloatStateOf(0f) }
    var userZoomScale by remember { mutableFloatStateOf(1f) }
    var manualLandscapeOverride by remember(video.contentUri) { mutableStateOf<Boolean?>(null) }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onLoadExternalSubtitle(uri)
        }
    }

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

    val autoLandscape = hasMeasuredVideoAspectRatio && videoAspectRatio > 1.02f
    val isLandscapeActive = manualLandscapeOverride ?: autoLandscape

    LaunchedEffect(
        videoState.isFullScreenOpen,
        isInPipMode,
        hasMeasuredVideoAspectRatio,
        videoAspectRatio,
        manualLandscapeOverride
    ) {
        if (activity == null) return@LaunchedEffect
        val targetOrientation = when {
            !videoState.isFullScreenOpen || isInPipMode -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            manualLandscapeOverride == true -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            manualLandscapeOverride == false -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            hasMeasuredVideoAspectRatio && videoAspectRatio > 1.02f -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        if (activity.requestedOrientation != targetOrientation) {
            activity.requestedOrientation = targetOrientation
        }
    }

    val latestPositionFlow by rememberUpdatedState(positionStateFlow)
    val latestFallbackDurationMs by rememberUpdatedState(video.durationMs)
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

    LaunchedEffect(resumedBanner?.eventId) {
        if (resumedBanner != null) {
            delay(2800L)
            onConsumeResumedBanner()
        }
    }

    BackHandler(enabled = !isInPipMode) {
        when {
            showAudioSheet -> showAudioSheet = false
            showSubtitleSheet -> showSubtitleSheet = false
            videoState.isControlsLocked -> {
                onToggleLock()
                controlsVisible = true
            }
            else -> exitVideoPlayer()
        }
    }

    LaunchedEffect(
        controlsVisible,
        videoState.isPlaying,
        videoState.isControlsLocked,
        showSpeedMenu,
        showAudioSheet,
        showSubtitleSheet,
        is2xFastForwardActive,
        playbackError,
        interactionTick
    ) {
        if (controlsVisible &&
            videoState.isPlaying &&
            !showSpeedMenu &&
            !showAudioSheet &&
            !showSubtitleSheet &&
            !is2xFastForwardActive &&
            playbackError == null
        ) {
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
            .testTag("full_video_player_screen")
    ) {
        // Video Surface sized accurately according to resizeMode + 2-finger pinch zoom & video gestures
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .pointerInput(videoState.isControlsLocked, isInPipMode, playbackError != null) {
                    if (isInPipMode || playbackError != null) return@pointerInput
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
                                    if (!moved && !ch.isConsumed) controlsVisible = !controlsVisible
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
                        val snapshotPos = latestPositionFlow.value
                        val gestureStartPosMs = snapshotPos.positionMs.coerceAtLeast(0L)
                        val gestureDurationMs = snapshotPos.durationMs
                            .coerceAtLeast(latestFallbackDurationMs)
                            .coerceAtLeast(1L)
                        var previewTargetMs = gestureStartPosMs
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
                                    } else if (!cancelledForGesture && mode == 0 && !change.isConsumed) {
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
                                        val spanMs = minOf(90_000L, gestureDurationMs.coerceAtLeast(15_000L))
                                        val deltaMs = ((totalX / w) * spanMs).roundToInt().toLong()
                                        previewTargetMs = (gestureStartPosMs + deltaMs).coerceIn(0L, gestureDurationMs)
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

        // Compose-rendered Subtitle Cue overlay (leaf collector; hidden in PiP)
        if (!isInPipMode && playbackError == null) {
            VideoFullSubtitleOverlay(
                subtitleCuesFlow = subtitleCuesFlow,
                bottomPaddingDp = if (controlsVisible && !videoState.isControlsLocked) 168.dp else 28.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }

        // Resumed-from transient pill
        AnimatedVisibility(
            visible = !isInPipMode && resumedBanner != null && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 68.dp)
        ) {
            resumedBanner?.let { banner ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier.testTag("video_resumed_pill")
                ) {
                    Text(
                        text = stringResource(
                            R.string.video_resumed_from,
                            Formatters.formatDuration(banner.positionMs)
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Gesture HUD Overlays (Brightness / Volume / Seek / Action / 2x Speed)
        AnimatedVisibility(
            visible = !isInPipMode && playbackError == null && (hudMode == VideoHudMode.BRIGHTNESS || hudMode == VideoHudMode.VOLUME),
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
            visible = !isInPipMode && playbackError == null && (hudMode == VideoHudMode.SEEK || hudMode == VideoHudMode.ACTION || hudMode == VideoHudMode.SPEED_2X),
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

        // Centered Error Overlay
        if (!isInPipMode && playbackError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.84f))
                    .padding(24.dp)
                    .testTag("video_error_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF1A1B20),
                    tonalElevation = 6.dp,
                    modifier = Modifier.widthIn(max = 380.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.WarningCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = stringResource(R.string.video_error_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = playbackError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.82f),
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        val hasNextItem = videoState.queue.size > 1 &&
                            videoState.currentIndex in 0 until videoState.queue.lastIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                        ) {
                            if (hasNextItem) {
                                Button(
                                    onClick = {
                                        onClearError()
                                        onSkipNext()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("video_error_next_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.video_error_next),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    restoreWindowBrightness()
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                    onClearError()
                                    onCloseFromError()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("video_error_close_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.video_error_close),
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Locked Screen Floating Unlock Button
        AnimatedVisibility(
            visible = !isInPipMode && playbackError == null && videoState.isControlsLocked && controlsVisible,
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
            visible = !isInPipMode && playbackError == null && !videoState.isControlsLocked && controlsVisible,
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

                    Spacer(Modifier.width(4.dp))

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
                            manualLandscapeOverride = !isLandscapeActive
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_rotate_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.RotateScreen,
                            contentDescription = "Rotate orientation",
                            tint = if (isLandscapeActive) accent else Color.White,
                            modifier = Modifier.size(20.dp)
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

                // Bottom Seekbar, Time & Track/Aspect Action Bar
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
                    VideoFullBottomSeekbar(
                        positionStateFlow = positionStateFlow,
                        fallbackDurationMs = video.durationMs,
                        accent = accent,
                        onInteraction = { interactionTick++ },
                        onSeekTo = onSeekTo,
                        trailingActions = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MikaTooltipIconButton(
                            description = stringResource(R.string.video_audio_tracks_title),
                            onClick = {
                                interactionTick++
                                showAudioSheet = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_audio_tracks_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Headphone,
                                contentDescription = stringResource(R.string.video_audio_tracks_title),
                                tint = if (audioTracks.size > 1) accent else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        MikaTooltipIconButton(
                            description = stringResource(R.string.video_subtitle_tracks_title),
                            onClick = {
                                interactionTick++
                                showSubtitleSheet = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_subtitles_button")
                        ) {
                            val subActive = subtitleTracks.any { it.isSelected }
                            Icon(
                                imageVector = MikaIcons.Subtitles,
                                contentDescription = stringResource(R.string.video_subtitle_tracks_title),
                                tint = if (subActive) accent else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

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
                    }
                }
            }
        }

        // Audio Track Modal Bottom Sheet
        if (showAudioSheet && !isInPipMode) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showAudioSheet = false },
                sheetState = sheetState,
                modifier = Modifier.testTag("video_audio_tracks_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.Headphone,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.video_audio_tracks_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    HorizontalDivider()
                    if (audioTracks.isEmpty()) {
                        Text(
                            text = stringResource(R.string.video_no_audio_tracks),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(audioTracks, key = { "${it.groupIndex}_${it.trackIndex}" }) { track ->
                                TrackOptionRow(
                                    label = track.label,
                                    selected = track.isSelected,
                                    accent = accent,
                                    onClick = {
                                        onSelectAudioTrack(track)
                                        showAudioSheet = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Subtitle Track Modal Bottom Sheet
        if (showSubtitleSheet && !isInPipMode) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val anySubSelected = subtitleTracks.any { it.isSelected }
            ModalBottomSheet(
                onDismissRequest = { showSubtitleSheet = false },
                sheetState = sheetState,
                modifier = Modifier.testTag("video_subtitle_tracks_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.Subtitles,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.video_subtitle_tracks_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    HorizontalDivider()
                    TrackOptionRow(
                        label = stringResource(R.string.video_subtitle_off),
                        selected = !anySubSelected,
                        accent = accent,
                        onClick = {
                            onSelectSubtitleTrack(null)
                            showSubtitleSheet = false
                        },
                        modifier = Modifier.testTag("video_subtitle_off_option")
                    )
                    if (subtitleTracks.isEmpty()) {
                        Text(
                            text = stringResource(R.string.video_no_subtitle_tracks),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.height((subtitleTracks.size * 52).coerceAtMost(240).dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(subtitleTracks, key = { "${it.groupIndex}_${it.trackIndex}" }) { track ->
                                TrackOptionRow(
                                    label = track.label,
                                    selected = track.isSelected,
                                    accent = accent,
                                    onClick = {
                                        onSelectSubtitleTrack(track)
                                        showSubtitleSheet = false
                                    }
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showSubtitleSheet = false
                                subtitlePickerLauncher.launch(arrayOf("*/*"))
                            }
                            .padding(horizontal = 12.dp, vertical = 14.dp)
                            .testTag("video_load_subtitle_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.FolderAdd,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.video_load_subtitle_file),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoFullBottomSeekbar(
    positionStateFlow: StateFlow<VideoPositionState>,
    fallbackDurationMs: Long,
    accent: Color,
    onInteraction: () -> Unit,
    onSeekTo: (Long) -> Unit,
    trailingActions: @Composable () -> Unit
) {
    val posState by positionStateFlow.collectAsStateWithLifecycle()
    val total = posState.durationMs.coerceAtLeast(fallbackDurationMs).coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var draftFraction by remember { mutableFloatStateOf(0f) }
    val sliderVal = if (isDragging) {
        draftFraction
    } else {
        (posState.positionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    MikaSleekSlider(
        value = sliderVal,
        onValueChange = {
            onInteraction()
            isDragging = true
            draftFraction = it
        },
        onValueChangeFinished = {
            onInteraction()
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
        val shownPos = if (isDragging) (draftFraction * total).toLong() else posState.positionMs
        Text(
            text = "${Formatters.formatDuration(shownPos)} / ${Formatters.formatDuration(total)}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
        trailingActions()
    }
}

@Composable
private fun VideoFullSubtitleOverlay(
    subtitleCuesFlow: StateFlow<List<Cue>>,
    bottomPaddingDp: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val cues by subtitleCuesFlow.collectAsStateWithLifecycle()
    val text = cues.mapNotNull { it.text?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
        .joinToString("\n")
    if (text.isEmpty()) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = bottomPaddingDp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.Black.copy(alpha = 0.56f)
        ) {
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                val baseStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = text,
                    style = baseStyle.copy(
                        color = Color.Black,
                        drawStyle = Stroke(width = 5f, join = StrokeJoin.Round)
                    ),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = text,
                    style = baseStyle.copy(color = Color.White),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("video_subtitle_cue")
                )
            }
        }
    }
}

@Composable
private fun TrackOptionRow(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = MikaIcons.Check,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
