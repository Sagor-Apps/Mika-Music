package dev.sagor.mika.ui.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Rect
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.SurfaceView
import android.view.TextureView
import android.view.WindowManager
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.text.Cue
import com.example.R
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.ResumedVideoBanner
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VideoOrientationMode
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.model.VideoPositionState
import dev.sagor.mika.model.VideoResizeMode
import dev.sagor.mika.model.VideoTrackOption
import dev.sagor.mika.model.isVideoTrack
import dev.sagor.mika.ui.components.MikaDropdownDivider
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.MikaSleekSlider
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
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

internal const val VIDEO_2X_INDICATOR_HIDE_DELAY_MS = 2_000L

internal data class ZoomPanResult(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float
)

/**
 * Computes centroid-anchored zoom + multi-directional pan transform for a centered surface
 * using [TransformOrigin.Center], clamping pan within zoomed bounds.
 */
internal fun computeCentroidZoomPan(
    currentScale: Float,
    currentOffsetX: Float,
    currentOffsetY: Float,
    zoomDelta: Float,
    panDeltaX: Float,
    panDeltaY: Float,
    centroidX: Float,
    centroidY: Float,
    containerWidth: Float,
    containerHeight: Float,
    contentWidth: Float = containerWidth,
    contentHeight: Float = containerHeight,
    minScale: Float = 1f,
    maxScale: Float = 4f
): ZoomPanResult {
    val safeCurrentScale = currentScale.coerceIn(minScale, maxScale)
    val safeZoom = if (zoomDelta.isFinite() && zoomDelta > 0f) zoomDelta else 1f
    val newScale = (safeCurrentScale * safeZoom).coerceIn(minScale, maxScale)
    if (newScale <= minScale + 0.01f) {
        return ZoomPanResult(scale = minScale, offsetX = 0f, offsetY = 0f)
    }
    val safeContainerW = containerWidth.coerceAtLeast(1f)
    val safeContainerH = containerHeight.coerceAtLeast(1f)
    val relX = centroidX - safeContainerW * 0.5f
    val relY = centroidY - safeContainerH * 0.5f
    val scaleRatio = newScale / safeCurrentScale
    val rawOffsetX = relX + panDeltaX - (relX - currentOffsetX) * scaleRatio
    val rawOffsetY = relY + panDeltaY - (relY - currentOffsetY) * scaleRatio
    val maxPanX = maxOf(
        safeContainerW * (newScale - 1f) * 0.5f,
        (contentWidth * newScale - safeContainerW) * 0.5f
    ).coerceAtLeast(0f)
    val maxPanY = maxOf(
        safeContainerH * (newScale - 1f) * 0.5f,
        (contentHeight * newScale - safeContainerH) * 0.5f
    ).coerceAtLeast(0f)
    return ZoomPanResult(
        scale = newScale,
        offsetX = rawOffsetX.coerceIn(-maxPanX, maxPanX),
        offsetY = rawOffsetY.coerceIn(-maxPanY, maxPanY)
    )
}

internal data class ZoomMiniMapViewport(
    val leftFrac: Float,
    val topFrac: Float,
    val widthFrac: Float,
    val heightFrac: Float
)

internal fun computeZoomMiniMapViewportNormalized(
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    containerWidth: Float,
    containerHeight: Float,
    contentWidth: Float = containerWidth,
    contentHeight: Float = containerHeight
): ZoomMiniMapViewport {
    val safeScale = scale.coerceAtLeast(1f)
    val safeContentW = contentWidth.coerceAtLeast(1f) * safeScale
    val safeContentH = contentHeight.coerceAtLeast(1f) * safeScale
    val safeContainerW = containerWidth.coerceAtLeast(1f)
    val safeContainerH = containerHeight.coerceAtLeast(1f)
    val visWFrac = (safeContainerW / safeContentW).coerceIn(0.08f, 1f)
    val visHFrac = (safeContainerH / safeContentH).coerceIn(0.08f, 1f)
    val maxLeft = (1f - visWFrac).coerceAtLeast(0f)
    val maxTop = (1f - visHFrac).coerceAtLeast(0f)
    val leftFrac = (0.5f - visWFrac * 0.5f - offsetX / safeContentW).coerceIn(0f, maxLeft)
    val topFrac = (0.5f - visHFrac * 0.5f - offsetY / safeContentH).coerceIn(0f, maxTop)
    return ZoomMiniMapViewport(
        leftFrac = leftFrac,
        topFrac = topFrac,
        widthFrac = visWFrac,
        heightFrac = visHFrac
    )
}

internal fun resolveTargetVideoOrientation(
    isFullScreenOpen: Boolean,
    isInPipMode: Boolean,
    manualLandscapeOverride: Boolean?,
    orientationMode: VideoOrientationMode,
    autoRotateEnabled: Boolean,
    hasMeasuredVideoAspectRatio: Boolean,
    videoAspectRatio: Float
): Int {
    return when {
        !isFullScreenOpen || isInPipMode -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        manualLandscapeOverride == true -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        manualLandscapeOverride == false -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        else -> when (orientationMode) {
            VideoOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            VideoOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            VideoOrientationMode.SYSTEM -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            VideoOrientationMode.VIDEO -> when {
                !autoRotateEnabled -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                hasMeasuredVideoAspectRatio && videoAspectRatio > 1.02f -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                hasMeasuredVideoAspectRatio && videoAspectRatio < 0.98f -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }
}

internal fun resolveCurrentScreenBrightness(
    context: Context,
    activity: Activity?,
    fallback: Float = 0.5f
): Float {
    val windowBrightness = activity?.window?.attributes?.screenBrightness
    if (windowBrightness != null && windowBrightness in 0.01f..1f) {
        return windowBrightness
    }
    val cr = context.contentResolver
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val sysFloat = runCatching {
            Settings.System.getFloat(cr, "screen_brightness_float", -1f)
        }.getOrDefault(-1f)
        if (sysFloat in 0.0f..1f) {
            return sysFloat.coerceIn(0.01f, 1f)
        }
    }
    val sysInt = runCatching {
        Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, -1)
    }.getOrDefault(-1)
    if (sysInt >= 0) {
        val sysRes = runCatching { android.content.res.Resources.getSystem() }.getOrNull()
        val resMin = sysRes?.let { res ->
            val id = res.getIdentifier("config_screenBrightnessSettingMinimum", "integer", "android")
            if (id != 0) runCatching { res.getInteger(id) }.getOrNull() else null
        } ?: 0
        val resMax = sysRes?.let { res ->
            val id = res.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
            if (id != 0) runCatching { res.getInteger(id) }.getOrNull() else null
        } ?: 0
        val normalized = when {
            resMax > resMin && sysInt <= resMax -> {
                ((sysInt - resMin).toFloat() / (resMax - resMin).toFloat())
            }
            sysInt <= 255 -> sysInt / 255f
            sysInt <= 1023 -> sysInt / 1023f
            sysInt <= 2047 -> sysInt / 2047f
            sysInt <= 4095 -> sysInt / 4095f
            else -> sysInt / 10000f
        }
        return normalized.coerceIn(0.01f, 1f)
    }
    return fallback.coerceIn(0.01f, 1f)
}

internal fun computeBrightnessFromDrag(
    startBrightness: Float,
    pointerDeltaY: Float,
    surfaceHeightPx: Float
): Float {
    val safeStart = startBrightness.coerceIn(0.01f, 1f)
    val safeH = surfaceHeightPx.coerceAtLeast(1f)
    return (safeStart - pointerDeltaY / (safeH * 0.65f)).coerceIn(0.01f, 1f)
}

internal fun computeVolumeFromDrag(
    startVolumeFloat: Float,
    pointerDeltaY: Float,
    surfaceHeightPx: Float,
    maxVolume: Int,
    allowBoost: Boolean
): Float {
    val safeMax = maxVolume.coerceAtLeast(1)
    val maxDraft = if (allowBoost) safeMax * 1.5f else safeMax.toFloat()
    val safeStart = startVolumeFloat.coerceIn(0f, maxDraft)
    val safeH = surfaceHeightPx.coerceAtLeast(1f)
    return (safeStart - (pointerDeltaY / (safeH * 0.65f)) * safeMax).coerceIn(0f, maxDraft)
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
    onCycleRepeatMode: (() -> Unit)? = null,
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
    autoRotateEnabled: Boolean = true,
    orientationMode: VideoOrientationMode = VideoOrientationMode.VIDEO,
    seekStepSec: Int = 10,
    doubleTapToSeekEnabled: Boolean = true,
    longPress2xSpeedEnabled: Boolean = true,
    doubleTapToPauseEnabled: Boolean = true,
    horizontalSwipeSeekEnabled: Boolean = true,
    rightSwipeVolumeEnabled: Boolean = true,
    leftSwipeBrightnessEnabled: Boolean = true,
    sharedQueue: List<Song> = emptyList(),
    sharedQueueIndex: Int = -1,
    onSelectSharedQueueIndex: (Int) -> Unit = {},
    onSelectVideoQueueIndex: (Int) -> Unit = {},
    onSetTemporarySpeed: ((Float) -> Unit)? = null,
    onReleaseTemporarySpeed: (() -> Unit)? = null,
    soundControlContent: (@Composable (onClose: () -> Unit) -> Unit)? = null,
    onResetSoundControl: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onOpenRateAndMood: (() -> Unit)? = null,
    onShowVideoInfo: (() -> Unit)? = null,
    onCopyVideo: (() -> Unit)? = null,
    onMoveVideo: (() -> Unit)? = null,
    onShareVideo: (() -> Unit)? = null,
    onDeleteVideo: (() -> Unit)? = null,
    volumeBoostEnabled: Boolean = false,
    volumeBoostDb: Float = 0f,
    onSetVolumeBoostDb: ((Float) -> Unit)? = null,
    onLogSurfaceCount: ((String) -> Unit)? = null,
    onAttachTextureView: ((TextureView) -> Unit)? = null,
    onDetachTextureView: ((TextureView) -> Unit)? = null,
    systemHideStatusBar: Boolean = false,
    modifier: Modifier = Modifier
) {
    val video = videoState.currentVideo ?: return
    val accent = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val haptic = LocalHapticFeedback.current
    val gestureScope = rememberCoroutineScope()

    var controlsVisible by remember { mutableStateOf(true) }
    val interactionEvents = remember {
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }
    fun bumpInteraction() {
        interactionEvents.tryEmit(Unit)
    }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSoundControlOverlay by remember { mutableStateOf(false) }
    var showQueuePanel by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var isGestureActive by remember { mutableStateOf(false) }
    var isSeekbarDragging by remember { mutableStateOf(false) }
    val rememberedLastTapTimeMs = remember { mutableLongStateOf(0L) }
    val rememberedLastTapX = remember { mutableFloatStateOf(0f) }
    val rememberedLastTapY = remember { mutableFloatStateOf(0f) }
    val rememberedSingleTapJob = remember { mutableStateOf<Job?>(null) }
    var attachedSurfaceView by remember { mutableStateOf<SurfaceView?>(null) }
    var attachedTextureView by remember { mutableStateOf<TextureView?>(null) }
    val canAttachSurface = videoState.isFullScreenOpen && !isInPipMode

    var userZoomScale by remember { mutableFloatStateOf(1f) }
    var userPanOffsetX by remember { mutableFloatStateOf(0f) }
    var userPanOffsetY by remember { mutableFloatStateOf(0f) }
    var showZoomMiniMap by remember { mutableStateOf(false) }
    var zoomMiniMapToken by remember { mutableIntStateOf(0) }
    var manualLandscapeOverride by remember { mutableStateOf<Boolean?>(null) }
    var hasTriggeredExit by remember { mutableStateOf(false) }
    var lastContainerW by remember { mutableFloatStateOf(1f) }
    var lastContainerH by remember { mutableFloatStateOf(1f) }
    var lastContentW by remember { mutableFloatStateOf(1f) }
    var lastContentH by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(videoState.isFullScreenOpen) {
        if (videoState.isFullScreenOpen) {
            hasTriggeredExit = false
        }
    }

    LaunchedEffect(video.contentUri) {
        userZoomScale = 1f
        userPanOffsetX = 0f
        userPanOffsetY = 0f
        showZoomMiniMap = false
    }

    LaunchedEffect(zoomMiniMapToken, userZoomScale) {
        if (userZoomScale <= 1.02f) {
            showZoomMiniMap = false
        } else if (zoomMiniMapToken > 0) {
            showZoomMiniMap = true
            delay(1400L)
            showZoomMiniMap = false
        }
    }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onLoadExternalSubtitle(uri)
        }
    }

    // Interactive gesture HUD state (latched per-overlay so fading out never flickers/moves)
    var hudMode by remember { mutableStateOf(VideoHudMode.NONE) }
    var hudClearToken by remember { mutableIntStateOf(0) }
    var brightnessHudFraction by remember { mutableFloatStateOf(0.5f) }
    var brightnessHudLabel by remember { mutableStateOf("50%") }
    var volumeHudFraction by remember { mutableFloatStateOf(0.5f) }
    var volumeHudLabel by remember { mutableStateOf("50%") }
    var speedHudLabel by remember { mutableStateOf("2.0x Speed") }
    var centerHudLabel by remember { mutableStateOf("") }
    var is2xFastForwardActive by remember { mutableStateOf(false) }
    var speedBefore2x by remember { mutableFloatStateOf(1.0f) }

    val initialWindowBrightness = remember(activity) {
        activity?.window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
    var hasAdjustedPlayerBrightness by remember { mutableStateOf(false) }
    var lastDragEndVolumeFloat by remember { mutableFloatStateOf(-1f) }
    var lastDragEndSysVol by remember { mutableIntStateOf(-1) }
    var playerBrightness by remember {
        mutableFloatStateOf(
            resolveCurrentScreenBrightness(
                context = context,
                activity = activity,
                fallback = 0.5f
            )
        )
    }

    fun restoreWindowBrightness() {
        hasAdjustedPlayerBrightness = false
        activity?.window?.let { win ->
            val lp = win.attributes
            if (lp.screenBrightness != initialWindowBrightness) {
                lp.screenBrightness = initialWindowBrightness
                win.attributes = lp
            }
        }
    }

    fun exitVideoPlayer() {
        if (hasTriggeredExit) return
        hasTriggeredExit = true
        restoreWindowBrightness()
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onMinimize()
    }

    DisposableEffect(view, isInPipMode, systemHideStatusBar) {
        val window = activity?.window
        if (window != null && !isInPipMode) {
            val lp = window.attributes
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (lp.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS) {
                    lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    window.attributes = lp
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                if (lp.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES) {
                    lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    window.attributes = lp
                }
            }
            if (view.isAttachedToWindow) {
                runCatching {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
        onDispose {
            if (window != null && view.isAttachedToWindow) {
                runCatching {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.show(WindowInsetsCompat.Type.navigationBars())
                    if (!systemHideStatusBar) {
                        controller.show(WindowInsetsCompat.Type.statusBars())
                    }
                }
            }
        }
    }

    val isConfigLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val currentRequestedLandscape = when (activity?.requestedOrientation) {
        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
        ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
        ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE -> true
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,
        ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT,
        ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT -> false
        else -> isConfigLandscape
    }
    val autoLandscape = when (orientationMode) {
        VideoOrientationMode.VIDEO -> when {
            !autoRotateEnabled -> currentRequestedLandscape
            hasMeasuredVideoAspectRatio -> videoAspectRatio > 1.02f
            else -> currentRequestedLandscape
        }
        VideoOrientationMode.LANDSCAPE -> true
        VideoOrientationMode.PORTRAIT -> false
        VideoOrientationMode.SYSTEM -> isConfigLandscape
    }
    val isLandscapeActive = manualLandscapeOverride ?: autoLandscape

    LaunchedEffect(
        videoState.isFullScreenOpen,
        isInPipMode,
        autoRotateEnabled,
        orientationMode,
        hasMeasuredVideoAspectRatio,
        videoAspectRatio,
        manualLandscapeOverride
    ) {
        if (activity == null) return@LaunchedEffect
        if (!videoState.isFullScreenOpen || isInPipMode) {
            if (activity.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            return@LaunchedEffect
        }
        // Do not alter or reset orientation while next video's size is unmeasured (width/height = 0)
        if (manualLandscapeOverride == null &&
            orientationMode == VideoOrientationMode.VIDEO &&
            !hasMeasuredVideoAspectRatio
        ) {
            return@LaunchedEffect
        }
        val targetOrientation = resolveTargetVideoOrientation(
            isFullScreenOpen = videoState.isFullScreenOpen,
            isInPipMode = isInPipMode,
            manualLandscapeOverride = manualLandscapeOverride,
            orientationMode = orientationMode,
            autoRotateEnabled = autoRotateEnabled,
            hasMeasuredVideoAspectRatio = hasMeasuredVideoAspectRatio,
            videoAspectRatio = videoAspectRatio
        )
        if (activity.requestedOrientation != targetOrientation) {
            activity.requestedOrientation = targetOrientation
        }
    }

    val safeSeekStepSec = seekStepSec.coerceIn(3, 60)
    val latestPositionFlow by rememberUpdatedState(positionStateFlow)
    val latestFallbackDurationMs by rememberUpdatedState(video.durationMs)
    val latestSpeed by rememberUpdatedState(videoState.playbackSpeed)
    val latestIsPlaying by rememberUpdatedState(videoState.isPlaying)
    val latestIsLocked by rememberUpdatedState(videoState.isControlsLocked)
    val latestSeekStepSec by rememberUpdatedState(safeSeekStepSec)
    val latestDoubleTapToSeek by rememberUpdatedState(doubleTapToSeekEnabled)
    val latestLongPress2xSpeed by rememberUpdatedState(longPress2xSpeedEnabled)
    val latestDoubleTapToPause by rememberUpdatedState(doubleTapToPauseEnabled)
    val latestHorizontalSwipeSeek by rememberUpdatedState(horizontalSwipeSeekEnabled)
    val latestRightSwipeVolume by rememberUpdatedState(rightSwipeVolumeEnabled)
    val latestLeftSwipeBrightness by rememberUpdatedState(leftSwipeBrightnessEnabled)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)
    val latestOnSeekRelative by rememberUpdatedState(onSeekRelative)
    val latestOnTogglePlayPause by rememberUpdatedState(onTogglePlayPause)
    val latestOnSetSpeed by rememberUpdatedState(onSetSpeed)
    val latestOnSetTemporarySpeed by rememberUpdatedState(onSetTemporarySpeed)
    val latestOnReleaseTemporarySpeed by rememberUpdatedState(onReleaseTemporarySpeed)
    val latestVolumeBoostEnabled by rememberUpdatedState(volumeBoostEnabled)
    val latestVolumeBoostDb by rememberUpdatedState(volumeBoostDb)
    val latestOnSetVolumeBoostDb by rememberUpdatedState(onSetVolumeBoostDb)
    val latestCanAttachSurface by rememberUpdatedState(canAttachSurface)
    val latestOnAttachSurface by rememberUpdatedState(onAttachSurface)
    val latestOnDetachSurface by rememberUpdatedState(onDetachSurface)
    val latestOnAttachTextureView by rememberUpdatedState(onAttachTextureView)
    val latestOnDetachTextureView by rememberUpdatedState(onDetachTextureView)
    val latestOnLogSurfaceCount by rememberUpdatedState(onLogSurfaceCount)

    fun clearTransientGestureAndHud() {
        rememberedSingleTapJob.value?.cancel()
        rememberedSingleTapJob.value = null
        isGestureActive = false
        if (is2xFastForwardActive) {
            is2xFastForwardActive = false
            latestOnReleaseTemporarySpeed?.invoke() ?: latestOnSetSpeed(speedBefore2x)
        }
        if (hudMode == VideoHudMode.BRIGHTNESS ||
            hudMode == VideoHudMode.VOLUME ||
            hudMode == VideoHudMode.SEEK ||
            hudMode == VideoHudMode.SPEED_2X
        ) {
            hudMode = VideoHudMode.NONE
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            clearTransientGestureAndHud()
            attachedSurfaceView?.let { sv ->
                sv.keepScreenOn = false
                latestOnDetachSurface(sv)
            }
            attachedSurfaceView = null
            attachedTextureView?.let { tv ->
                tv.keepScreenOn = false
                latestOnDetachTextureView?.invoke(tv)
            }
            attachedTextureView = null
            onVideoSurfaceBoundsChanged(null)
            restoreWindowBrightness()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            latestOnLogSurfaceCount?.invoke("FullVideoPlayer:onDispose")
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    clearTransientGestureAndHud()
                    attachedSurfaceView?.let { sv ->
                        sv.keepScreenOn = false
                        latestOnDetachSurface(sv)
                    }
                    attachedTextureView?.let { tv ->
                        tv.keepScreenOn = false
                        latestOnDetachTextureView?.invoke(tv)
                    }
                    latestOnLogSurfaceCount?.invoke("FullVideoPlayer:${event.name}")
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (latestCanAttachSurface) {
                        attachedSurfaceView?.let { sv ->
                            latestOnAttachSurface(sv)
                        }
                        attachedTextureView?.let { tv ->
                            latestOnAttachTextureView?.invoke(tv)
                        }
                    }
                    latestOnLogSurfaceCount?.invoke("FullVideoPlayer:ON_RESUME")
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(configuration.orientation) {
        clearTransientGestureAndHud()
        latestOnLogSurfaceCount?.invoke("FullVideoPlayer:orientation_${configuration.orientation}")
    }

    LaunchedEffect(canAttachSurface, attachedSurfaceView, attachedTextureView) {
        val sv = attachedSurfaceView
        val tv = attachedTextureView
        if (!canAttachSurface) {
            clearTransientGestureAndHud()
            if (sv != null) {
                sv.keepScreenOn = false
                latestOnDetachSurface(sv)
            }
            if (tv != null) {
                tv.keepScreenOn = false
                latestOnDetachTextureView?.invoke(tv)
            }
            if (!videoState.isFullScreenOpen) {
                restoreWindowBrightness()
            }
            latestOnLogSurfaceCount?.invoke("FullVideoPlayer:canAttach=false")
        } else {
            if (sv != null) latestOnAttachSurface(sv)
            if (tv != null) latestOnAttachTextureView?.invoke(tv)
            if (sv != null || tv != null) {
                latestOnLogSurfaceCount?.invoke("FullVideoPlayer:canAttach=true")
            }
        }
    }

    LaunchedEffect(videoState.isControlsLocked, isInPipMode, playbackError, showSoundControlOverlay) {
        if (videoState.isControlsLocked || isInPipMode || playbackError != null || showSoundControlOverlay) {
            clearTransientGestureAndHud()
        } else {
            rememberedSingleTapJob.value?.cancel()
            rememberedSingleTapJob.value = null
        }
    }

    LaunchedEffect(hudMode, hudClearToken) {
        when (hudMode) {
            VideoHudMode.SPEED_2X -> {
                delay(VIDEO_2X_INDICATOR_HIDE_DELAY_MS)
                if (hudMode == VideoHudMode.SPEED_2X) {
                    hudMode = VideoHudMode.NONE
                }
            }
            VideoHudMode.NONE -> Unit
            else -> {
                if (hudClearToken > 0) {
                    delay(800L)
                    if (hudMode != VideoHudMode.SPEED_2X) {
                        hudMode = VideoHudMode.NONE
                    }
                }
            }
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
            showMoreMenu -> showMoreMenu = false
            showSpeedDialog -> showSpeedDialog = false
            showSoundControlOverlay -> showSoundControlOverlay = false
            showQueuePanel -> showQueuePanel = false
            showAudioSheet -> showAudioSheet = false
            showSubtitleSheet -> showSubtitleSheet = false
            videoState.isControlsLocked -> {
                onToggleLock()
                controlsVisible = true
            }
            else -> exitVideoPlayer()
        }
    }

    val shouldAutoHideControls = controlsVisible &&
        videoState.isPlaying &&
        !showMoreMenu &&
        !showSpeedDialog &&
        !showSoundControlOverlay &&
        !showQueuePanel &&
        !showAudioSheet &&
        !showSubtitleSheet &&
        !is2xFastForwardActive &&
        !isGestureActive &&
        !isSeekbarDragging &&
        playbackError == null

    LaunchedEffect(shouldAutoHideControls) {
        if (!shouldAutoHideControls) return@LaunchedEffect
        coroutineScope {
            var hideJob: Job = launch {
                delay(3500L)
                controlsVisible = false
            }
            interactionEvents.collect {
                hideJob.cancel()
                hideJob = launch {
                    delay(3500L)
                    controlsVisible = false
                }
            }
        }
    }

    fun showTransientHud(mode: VideoHudMode, label: String, fraction: Float = 0.5f) {
        when (mode) {
            VideoHudMode.BRIGHTNESS -> {
                brightnessHudFraction = fraction
                brightnessHudLabel = label
            }
            VideoHudMode.VOLUME -> {
                volumeHudFraction = fraction
                volumeHudLabel = label
            }
            VideoHudMode.SPEED_2X -> {
                speedHudLabel = label
            }
            VideoHudMode.SEEK, VideoHudMode.ACTION -> {
                centerHudLabel = label
            }
            VideoHudMode.NONE -> Unit
        }
        hudMode = mode
        hudClearToken++
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("full_video_player_screen")
    ) {
        // Video Surface sized accurately according to resizeMode + centroid pinch-zoom & pan gestures
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds(),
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

            val latestContentW by rememberUpdatedState(targetW)
            val latestContentH by rememberUpdatedState(targetH)
            LaunchedEffect(maxW, maxH, targetW, targetH) {
                lastContainerW = maxW
                lastContainerH = maxH
                lastContentW = targetW
                lastContentH = targetH
            }
            val wDp = with(density) { targetW.toDp() }
            val hDp = with(density) { targetH.toDp() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("video_gesture_surface")
                    .pointerInput(videoState.isControlsLocked, isInPipMode, playbackError != null) {
                        if (isInPipMode || playbackError != null) return@pointerInput
                        val doubleTapSlopPx = with(density) { 64.dp.toPx() }
                        val touchSlopPx = viewConfiguration.touchSlop.coerceAtLeast(14f)

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            bumpInteraction()
                            isGestureActive = true
                            rememberedSingleTapJob.value?.cancel()
                            rememberedSingleTapJob.value = null

                            if (latestIsLocked) {
                                try {
                                    var moved = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) {
                                            if (!moved && !ch.isConsumed) {
                                                controlsVisible = !controlsVisible
                                            }
                                            break
                                        }
                                        if (hypot(ch.position.x - down.position.x, ch.position.y - down.position.y) > touchSlopPx) {
                                            moved = true
                                        }
                                    }
                                } finally {
                                    isGestureActive = false
                                }
                                return@awaitEachGesture
                            }

                            // 0 = undecided, 1 = seek, 2 = brightness, 3 = volume, 4 = multi-touch (2+ finger) zoom+pan
                            var mode = 0
                            var activePointerId: PointerId = down.id
                            var anchorX = down.position.x
                            var modeStartY = down.position.y
                            var totalX = 0f
                            var totalY = 0f
                            var lastPointerCount = 1
                            var cancelledForGesture = false
                            var longPressActivated = false
                            var gestureCommitted = false
                            val snapshotPos = latestPositionFlow.value
                            var gestureStartPosMs = snapshotPos.positionMs.coerceAtLeast(0L)
                            val gestureDurationMs = snapshotPos.durationMs
                                .coerceAtLeast(latestFallbackDurationMs)
                                .coerceAtLeast(1L)
                            var previewTargetMs = gestureStartPosMs
                            val maxVolume = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
                            var dragStartVolumeFloat = 0f
                            var dragStartBrightness = playerBrightness
                            var lastCommittedSysVol = lastDragEndSysVol
                            var lastCommittedBoostDb = latestVolumeBoostDb
                            var pendingBoostDb: Float? = null

                            fun release2xSpeed() {
                                if (longPressActivated) {
                                    longPressActivated = false
                                    is2xFastForwardActive = false
                                    val releaseTemp = latestOnReleaseTemporarySpeed
                                    if (releaseTemp != null) {
                                        releaseTemp()
                                    } else {
                                        latestOnSetSpeed(speedBefore2x)
                                    }
                                    if (hudMode == VideoHudMode.SPEED_2X) {
                                        hudMode = VideoHudMode.NONE
                                    }
                                }
                            }

                            val longPressJob = gestureScope.launch {
                                if (!latestLongPress2xSpeed) return@launch
                                delay(420L)
                                if (latestLongPress2xSpeed && mode == 0 && !cancelledForGesture) {
                                    longPressActivated = true
                                    speedBefore2x = latestSpeed
                                    is2xFastForwardActive = true
                                    (latestOnSetTemporarySpeed ?: latestOnSetSpeed)(2.0f)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    speedHudLabel = "2.0x Speed"
                                    hudMode = VideoHudMode.SPEED_2X
                                    hudClearToken++
                                }
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressedChanges = event.changes.filter { it.pressed }

                                    if (pressedChanges.isEmpty()) {
                                        longPressJob.cancel()
                                        val isCancelled = event.changes.all { it.isConsumed && it.previousPressed && !it.pressed }
                                        if (longPressActivated) {
                                            release2xSpeed()
                                        } else if (isCancelled) {
                                            if (hudMode == VideoHudMode.BRIGHTNESS ||
                                                hudMode == VideoHudMode.VOLUME ||
                                                hudMode == VideoHudMode.SEEK
                                            ) {
                                                hudMode = VideoHudMode.NONE
                                            }
                                        } else if (mode == 1) {
                                            latestOnSeekTo(previewTargetMs)
                                            hudClearToken++
                                        } else if (mode == 2 || mode == 3) {
                                            hudClearToken++
                                        } else if (!cancelledForGesture && mode == 0) {
                                            val upChange = event.changes.firstOrNull { it.id == activePointerId }
                                                ?: event.changes.firstOrNull()
                                            if (upChange != null && !upChange.isConsumed) {
                                                if (!latestDoubleTapToSeek && !latestDoubleTapToPause) {
                                                    rememberedSingleTapJob.value?.cancel()
                                                    rememberedSingleTapJob.value = null
                                                    rememberedLastTapTimeMs.longValue = 0L
                                                    controlsVisible = !controlsVisible
                                                } else {
                                                    val now = upChange.uptimeMillis
                                                    val dist = hypot(
                                                        upChange.position.x - rememberedLastTapX.floatValue,
                                                        upChange.position.y - rememberedLastTapY.floatValue
                                                    )
                                                    if (now - rememberedLastTapTimeMs.longValue <= 270L && dist <= doubleTapSlopPx) {
                                                        rememberedSingleTapJob.value?.cancel()
                                                        rememberedSingleTapJob.value = null
                                                        rememberedLastTapTimeMs.longValue = 0L
                                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                                        val stepSec = latestSeekStepSec
                                                        when {
                                                            latestDoubleTapToSeek && upChange.position.x < w * 0.35f -> {
                                                                latestOnSeekRelative(-stepSec * 1000L)
                                                                showTransientHud(VideoHudMode.ACTION, "-${stepSec}s")
                                                            }
                                                            latestDoubleTapToSeek && upChange.position.x > w * 0.65f -> {
                                                                latestOnSeekRelative(stepSec * 1000L)
                                                                showTransientHud(VideoHudMode.ACTION, "+${stepSec}s")
                                                            }
                                                            latestDoubleTapToPause && (!latestDoubleTapToSeek || upChange.position.x in (w * 0.35f)..(w * 0.65f)) -> {
                                                                val willPlay = !latestIsPlaying
                                                                latestOnTogglePlayPause()
                                                                showTransientHud(
                                                                    VideoHudMode.ACTION,
                                                                    if (willPlay) "Play" else "Pause"
                                                                )
                                                            }
                                                            else -> {
                                                                controlsVisible = !controlsVisible
                                                            }
                                                        }
                                                    } else {
                                                        rememberedLastTapTimeMs.longValue = now
                                                        rememberedLastTapX.floatValue = upChange.position.x
                                                        rememberedLastTapY.floatValue = upChange.position.y
                                                        rememberedSingleTapJob.value?.cancel()
                                                        rememberedSingleTapJob.value = gestureScope.launch {
                                                            delay(260L)
                                                            controlsVisible = !controlsVisible
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        gestureCommitted = true
                                        break
                                    }

                                    // Handle transition >= 2 fingers (Pinch Zoom + Pan)
                                    if (pressedChanges.size >= 2) {
                                        if (lastPointerCount < 2 || mode != 4) {
                                            if (mode == 2 || mode == 3 || mode == 1) {
                                                if (mode == 1) latestOnSeekTo(previewTargetMs)
                                                hudMode = VideoHudMode.NONE
                                            }
                                            mode = 4
                                            cancelledForGesture = true
                                            longPressJob.cancel()
                                            rememberedSingleTapJob.value?.cancel()
                                            rememberedSingleTapJob.value = null
                                            release2xSpeed()
                                        }
                                        lastPointerCount = pressedChanges.size
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val centroid = event.calculateCentroid(useCurrent = true)
                                        if ((abs(zoomChange - 1f) > 0.002f || panChange != Offset.Zero) &&
                                            centroid != Offset.Unspecified
                                        ) {
                                            val transformed = computeCentroidZoomPan(
                                                currentScale = userZoomScale,
                                                currentOffsetX = userPanOffsetX,
                                                currentOffsetY = userPanOffsetY,
                                                zoomDelta = zoomChange,
                                                panDeltaX = panChange.x,
                                                panDeltaY = panChange.y,
                                                centroidX = centroid.x,
                                                centroidY = centroid.y,
                                                containerWidth = size.width.toFloat(),
                                                containerHeight = size.height.toFloat(),
                                                contentWidth = latestContentW,
                                                contentHeight = latestContentH
                                            )
                                            userZoomScale = transformed.scale
                                            userPanOffsetX = transformed.offsetX
                                            userPanOffsetY = transformed.offsetY
                                            if (transformed.scale > 1.02f) {
                                                showZoomMiniMap = true
                                                zoomMiniMapToken++
                                            } else {
                                                showZoomMiniMap = false
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                        continue
                                    }

                                    // Exactly 1 finger currently pressed
                                    val soloChange = pressedChanges.first()
                                    if (lastPointerCount >= 2) {
                                        // Clean transition from 2+ fingers back to 1 finger: ignore residual motion
                                        lastPointerCount = 1
                                        activePointerId = soloChange.id
                                        anchorX = soloChange.position.x
                                        totalX = 0f
                                        totalY = 0f
                                        cancelledForGesture = true
                                        mode = -1
                                        gestureStartPosMs = latestPositionFlow.value.positionMs.coerceAtLeast(0L)
                                        previewTargetMs = gestureStartPosMs
                                        soloChange.consume()
                                        continue
                                    }
                                    lastPointerCount = 1

                                    val change = event.changes.firstOrNull { it.id == activePointerId && it.pressed }
                                        ?: soloChange.also {
                                            activePointerId = it.id
                                            anchorX = it.position.x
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
                                            rememberedSingleTapJob.value?.cancel()
                                            rememberedSingleTapJob.value = null
                                            cancelledForGesture = true
                                            // 1-finger gestures always stay active even while video is zoomed;
                                            // panning zoomed video requires 2 fingers.
                                            mode = when {
                                                abs(totalX) > abs(totalY) * 1.15f -> if (latestHorizontalSwipeSeek) 1 else -1
                                                anchorX < size.width / 2f -> if (latestLeftSwipeBrightness) 2 else -1
                                                else -> if (latestRightSwipeVolume) 3 else -1
                                            }
                                            if (mode == 2 || mode == 3) {
                                                controlsVisible = false
                                                modeStartY = change.position.y
                                                if (mode == 2) {
                                                    dragStartBrightness = if (hasAdjustedPlayerBrightness) {
                                                        playerBrightness.coerceIn(0.01f, 1f)
                                                    } else {
                                                        resolveCurrentScreenBrightness(
                                                            context = context,
                                                            activity = activity,
                                                            fallback = playerBrightness
                                                        )
                                                    }
                                                } else {
                                                    val curSysVolInt = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 5
                                                    val curSysVol = curSysVolInt.toFloat()
                                                    val curBoost = if (latestVolumeBoostEnabled && latestVolumeBoostDb > 0.05f && curSysVolInt >= maxVolume) {
                                                        (latestVolumeBoostDb / 15f).coerceIn(0f, 1f) * 0.5f * maxVolume
                                                    } else {
                                                        0f
                                                    }
                                                    dragStartVolumeFloat = if (
                                                        lastDragEndVolumeFloat >= 0f &&
                                                        lastDragEndSysVol == curSysVolInt &&
                                                        curSysVolInt < maxVolume
                                                    ) {
                                                        lastDragEndVolumeFloat.coerceIn(0f, maxVolume.toFloat())
                                                    } else {
                                                        curSysVol + curBoost
                                                    }
                                                    lastCommittedSysVol = curSysVolInt
                                                    lastCommittedBoostDb = if (curBoost > 0f) latestVolumeBoostDb else 0f
                                                }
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
                                            centerHudLabel = "$sign${abs(deltaMs) / 1000}s  •  ${Formatters.formatDuration(previewTargetMs)}"
                                            hudMode = VideoHudMode.SEEK
                                            hudClearToken++
                                        }
                                        2 -> {
                                            change.consume()
                                            val nextBrightness = computeBrightnessFromDrag(
                                                startBrightness = dragStartBrightness,
                                                pointerDeltaY = change.position.y - modeStartY,
                                                surfaceHeightPx = size.height.toFloat()
                                            )
                                            hasAdjustedPlayerBrightness = true
                                            playerBrightness = nextBrightness
                                            activity?.window?.let { win ->
                                                val lp = win.attributes
                                                if (abs(lp.screenBrightness - nextBrightness) > 0.002f) {
                                                    lp.screenBrightness = nextBrightness
                                                    win.attributes = lp
                                                }
                                            }
                                            brightnessHudFraction = nextBrightness
                                            brightnessHudLabel = "${(nextBrightness * 100).roundToInt()}%"
                                            hudMode = VideoHudMode.BRIGHTNESS
                                            hudClearToken++
                                        }
                                        3 -> {
                                            change.consume()
                                            val boostSetter = latestOnSetVolumeBoostDb
                                            val nextVolFloat = computeVolumeFromDrag(
                                                startVolumeFloat = dragStartVolumeFloat,
                                                pointerDeltaY = change.position.y - modeStartY,
                                                surfaceHeightPx = size.height.toFloat(),
                                                maxVolume = maxVolume,
                                                allowBoost = boostSetter != null
                                            )
                                            val targetVol = nextVolFloat.roundToInt().coerceIn(0, maxVolume)
                                            if (targetVol != lastCommittedSysVol) {
                                                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                                lastCommittedSysVol = targetVol
                                            }
                                            lastDragEndVolumeFloat = nextVolFloat
                                            lastDragEndSysVol = targetVol
                                            val pct = if (nextVolFloat > maxVolume.toFloat() && boostSetter != null) {
                                                val extraFrac = ((nextVolFloat - maxVolume) / (maxVolume * 0.5f)).coerceIn(0f, 1f)
                                                val boostDb = (extraFrac * 15f).coerceIn(0f, 15f)
                                                pendingBoostDb = boostDb
                                                if (abs(boostDb - lastCommittedBoostDb) >= 0.35f) {
                                                    lastCommittedBoostDb = boostDb
                                                    boostSetter(boostDb)
                                                }
                                                (1f + extraFrac * 0.5f).coerceIn(1f, 1.5f)
                                            } else {
                                                if (boostSetter != null && (lastCommittedBoostDb > 0.05f || latestVolumeBoostDb > 0.05f)) {
                                                    pendingBoostDb = 0f
                                                    if (lastCommittedBoostDb > 0.05f) {
                                                        lastCommittedBoostDb = 0f
                                                        boostSetter(0f)
                                                    }
                                                }
                                                (nextVolFloat / maxVolume.toFloat()).coerceIn(0f, 1f)
                                            }
                                            volumeHudFraction = pct
                                            volumeHudLabel = "${(pct * 100).roundToInt()}%"
                                            hudMode = VideoHudMode.VOLUME
                                            hudClearToken++
                                        }
                                    }
                                }
                            } finally {
                                val finalBoost = pendingBoostDb
                                if (finalBoost != null && abs(finalBoost - lastCommittedBoostDb) >= 0.05f) {
                                    latestOnSetVolumeBoostDb?.invoke(finalBoost)
                                }
                                longPressJob.cancel()
                                release2xSpeed()
                                if (!gestureCommitted &&
                                    (hudMode == VideoHudMode.BRIGHTNESS ||
                                        hudMode == VideoHudMode.VOLUME ||
                                        hudMode == VideoHudMode.SEEK)
                                ) {
                                    hudMode = VideoHudMode.NONE
                                }
                                isGestureActive = false
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val useTextureView = onAttachTextureView != null && onDetachTextureView != null
                if (useTextureView) {
                        AndroidView(
                            factory = { ctx ->
                                TextureView(ctx).apply {
                                    isOpaque = true
                                    keepScreenOn = videoState.isPlaying && canAttachSurface
                                    attachedTextureView = this
                                    onLogSurfaceCount?.invoke("AndroidView:TextureView:factory")
                                }
                            },
                            update = { tv ->
                                val desiredKeepOn = videoState.isPlaying && canAttachSurface
                                if (tv.keepScreenOn != desiredKeepOn) {
                                    tv.keepScreenOn = desiredKeepOn
                                }
                                if (attachedTextureView !== tv) {
                                    attachedTextureView = tv
                                }
                            },
                            onRelease = { tv ->
                                tv.keepScreenOn = false
                                if (attachedTextureView === tv) {
                                    attachedTextureView = null
                                }
                                onDetachTextureView?.invoke(tv)
                                onLogSurfaceCount?.invoke("AndroidView:TextureView:onRelease")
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
                                .graphicsLayer {
                                    if (isInPipMode) {
                                        scaleX = 1f
                                        scaleY = 1f
                                        translationX = 0f
                                        translationY = 0f
                                    } else {
                                        transformOrigin = TransformOrigin.Center
                                        scaleX = userZoomScale
                                        scaleY = userZoomScale
                                        translationX = userPanOffsetX
                                        translationY = userPanOffsetY
                                    }
                                }
                        )
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                SurfaceView(ctx).apply {
                                    keepScreenOn = videoState.isPlaying && canAttachSurface
                                    attachedSurfaceView = this
                                    onLogSurfaceCount?.invoke("AndroidView:factory")
                                }
                            },
                            update = { sv ->
                                val desiredKeepOn = videoState.isPlaying && canAttachSurface
                                if (sv.keepScreenOn != desiredKeepOn) {
                                    sv.keepScreenOn = desiredKeepOn
                                }
                                if (attachedSurfaceView !== sv) {
                                    attachedSurfaceView = sv
                                }
                            },
                            onRelease = { sv ->
                                sv.keepScreenOn = false
                                if (attachedSurfaceView === sv) {
                                    attachedSurfaceView = null
                                }
                                onDetachSurface(sv)
                                onLogSurfaceCount?.invoke("AndroidView:onRelease")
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
                                .graphicsLayer {
                                    if (isInPipMode) {
                                        scaleX = 1f
                                        scaleY = 1f
                                        translationX = 0f
                                        translationY = 0f
                                    } else {
                                        transformOrigin = TransformOrigin.Center
                                        scaleX = userZoomScale
                                        scaleY = userZoomScale
                                        translationX = userPanOffsetX
                                        translationY = userPanOffsetY
                                    }
                                }
                        )
                }
            }
        }

        // Compose-rendered Subtitle Cue overlay (leaf collector; hidden in PiP)
        if (!isInPipMode && playbackError == null) {
            VideoFullSubtitleOverlay(
                subtitleCuesFlow = subtitleCuesFlow,
                bottomPaddingDp = if (controlsVisible && !videoState.isControlsLocked) 178.dp else 32.dp,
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

        // Gesture HUD Overlays (4 independent latched overlays so fadeOut never flickers or shifts position)
        // 1. Brightness HUD (Right edge)
        AnimatedVisibility(
            visible = !isInPipMode && playbackError == null && hudMode == VideoHudMode.BRIGHTNESS,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(220)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 24.dp)
                .testTag("video_brightness_hud")
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Sun,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .height(116.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(brightnessHudFraction.coerceIn(0f, 1f))
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                    Text(
                        text = brightnessHudLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }

        // 2. Volume HUD (Left edge)
        val isVolumeHudWarning = volumeHudFraction > 1.005f ||
            (volumeBoostEnabled && volumeBoostDb > 0.05f && volumeHudFraction >= 0.995f)
        val volumeHudTint = when {
            volumeHudFraction > 1.25f -> Color(0xFFEF4444)
            isVolumeHudWarning -> Color(0xFFF59E0B)
            else -> accent
        }
        val volumeDisplayFraction = if (volumeHudFraction > 1f) {
            (volumeHudFraction / 1.5f).coerceIn(0f, 1f)
        } else {
            volumeHudFraction.coerceIn(0f, 1f)
        }
        AnimatedVisibility(
            visible = !isInPipMode && playbackError == null && hudMode == VideoHudMode.VOLUME,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(220)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 24.dp)
                .testTag("video_volume_hud")
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isVolumeHudWarning) volumeHudTint.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.14f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (volumeHudFraction <= 0.005f) MikaIcons.VolumeMute else MikaIcons.VolumeHigh,
                        contentDescription = null,
                        tint = if (isVolumeHudWarning) volumeHudTint else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .height(116.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(volumeDisplayFraction)
                                .clip(CircleShape)
                                .background(volumeHudTint)
                        )
                    }
                    Text(
                        text = volumeHudLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isVolumeHudWarning) volumeHudTint else Color.White
                    )
                }
            }
        }

        // 3. Long-Press 2x Speed Pill (Top Center)
        AnimatedVisibility(
            visible = !isInPipMode && playbackError == null && hudMode == VideoHudMode.SPEED_2X,
            enter = fadeIn(animationSpec = tween(140)),
            exit = fadeOut(animationSpec = tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.76f),
                modifier = Modifier.testTag("video_speed_2x_indicator")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Speedometer,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = speedHudLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }

        // 4. Seek / Double-Tap Action Pill (Center)
        AnimatedVisibility(
            visible = !isInPipMode && playbackError == null && (hudMode == VideoHudMode.SEEK || hudMode == VideoHudMode.ACTION),
            enter = fadeIn(animationSpec = tween(140)),
            exit = fadeOut(animationSpec = tween(180)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.76f),
                modifier = Modifier.testTag("video_hud_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = centerHudLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }

        // 5. Auto-fading Corner Zoom Mini-Map HUD (visible during/shortly after 2-finger zoom & pan)
        val miniMapTopPadding by animateDpAsState(
            targetValue = if (controlsVisible && !videoState.isControlsLocked) 74.dp else 18.dp,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            label = "zoomMiniMapTop"
        )
        AnimatedVisibility(
            visible = !isInPipMode && playbackError == null && userZoomScale > 1.02f && showZoomMiniMap,
            enter = fadeIn(animationSpec = tween(180)) + scaleIn(initialScale = 0.9f, animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(240)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = miniMapTopPadding, end = 18.dp)
                .testTag("video_zoom_minimap_hud")
        ) {
            VideoZoomMiniMapHud(
                zoomScale = userZoomScale,
                offsetX = userPanOffsetX,
                offsetY = userPanOffsetY,
                containerWidth = lastContainerW,
                containerHeight = lastContainerH,
                contentWidth = lastContentW,
                contentHeight = lastContentH,
                videoAspectRatio = videoAspectRatio,
                accent = accent
            )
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
                    shape = RoundedCornerShape(12.dp),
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
                        val hasNextItem = (sharedQueue.size > 1 && sharedQueueIndex in 0 until sharedQueue.lastIndex) ||
                            (videoState.queue.size > 1 && videoState.currentIndex in 0 until videoState.queue.lastIndex)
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
                    bumpInteraction()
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
                    Icon(
                        imageVector = MikaIcons.Unlock,
                        contentDescription = "Unlock screen",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Unlock",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Unlocked Controls Overlay
        AnimatedVisibility(
            visible = !isInPipMode && playbackError == null && !videoState.isControlsLocked && controlsVisible,
            enter = fadeIn(animationSpec = tween(200)),
            exit = fadeOut(animationSpec = tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top gradient scrim (extends edge-to-edge behind status bar & cutout)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(148.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Top Bar: Minimize + Title on left, Queue and More (⋮) on right (insets padded on controls only)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .displayCutoutPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VideoOverlayCircleButton(
                        icon = MikaIcons.ArrowDown,
                        contentDescription = "Minimize video",
                        active = false,
                        accent = accent,
                        size = 38.dp,
                        iconSize = 18.dp,
                        onClick = { exitVideoPlayer() },
                        modifier = Modifier.testTag("video_minimize_button")
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 10.dp, end = 8.dp)
                    ) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.basicMarquee()
                        )
                        if (video.width > 0 && video.height > 0) {
                            Text(
                                text = "${video.width}×${video.height}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.74f)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Right action 1: Queue button (opens side panel showing shared queue)
                        VideoOverlayCircleButton(
                            icon = MikaIcons.Queue,
                            contentDescription = "Playing Queue",
                            active = showQueuePanel,
                            accent = accent,
                            size = 38.dp,
                            iconSize = 18.dp,
                            onClick = {
                                bumpInteraction()
                                showQueuePanel = !showQueuePanel
                            },
                            modifier = Modifier.testTag("video_queue_button")
                        )

                        // Right action 2: More (⋮) overflow menu
                        Box {
                            VideoOverlayCircleButton(
                                icon = MikaIcons.MoreVert,
                                contentDescription = "More options",
                                active = showMoreMenu,
                                accent = accent,
                                size = 38.dp,
                                iconSize = 18.dp,
                                onClick = {
                                    bumpInteraction()
                                    showMoreMenu = true
                                },
                                modifier = Modifier.testTag("video_more_button")
                            )

                        MikaDropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            modifier = Modifier.testTag("video_more_menu")
                        ) {
                            MikaDropdownMenuItem(
                                selected = videoState.playbackSpeed != 1f,
                                text = {
                                    Text(
                                        String.format(
                                            Locale.US,
                                            "Speed (%.2gx)",
                                            videoState.playbackSpeed
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(MikaIcons.Speedometer, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    bumpInteraction()
                                    showSpeedDialog = true
                                },
                                modifier = Modifier.testTag("video_more_speed")
                            )
                            MikaDropdownMenuItem(
                                text = { Text(stringResource(R.string.video_audio_tracks_title)) },
                                leadingIcon = {
                                    Icon(MikaIcons.Headphone, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    bumpInteraction()
                                    showAudioSheet = true
                                },
                                modifier = Modifier.testTag("video_audio_tracks_button")
                            )
                            MikaDropdownMenuItem(
                                text = { Text(stringResource(R.string.video_subtitle_tracks_title)) },
                                leadingIcon = {
                                    Icon(MikaIcons.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    bumpInteraction()
                                    showSubtitleSheet = true
                                },
                                modifier = Modifier.testTag("video_subtitles_button")
                            )
                            MikaDropdownMenuItem(
                                text = { Text("Aspect Ratio (${videoState.resizeMode.label})") },
                                leadingIcon = {
                                    Icon(MikaIcons.AspectRatio, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    bumpInteraction()
                                    userZoomScale = 1f
                                    userPanOffsetX = 0f
                                    userPanOffsetY = 0f
                                    onCycleResizeMode()
                                },
                                modifier = Modifier.testTag("video_more_resize")
                            )
                            MikaDropdownMenuItem(
                                text = { Text("Rotate Screen") },
                                leadingIcon = {
                                    Icon(MikaIcons.RotateScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    bumpInteraction()
                                    manualLandscapeOverride = !isLandscapeActive
                                },
                                modifier = Modifier.testTag("video_rotate_button")
                            )
                            MikaDropdownMenuItem(
                                text = { Text("Lock Controls") },
                                leadingIcon = {
                                    Icon(MikaIcons.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    bumpInteraction()
                                    onToggleLock()
                                },
                                modifier = Modifier.testTag("video_more_lock")
                            )
                            val handleRepeatCycle = onCycleRepeatMode ?: onToggleLoop
                            val repeatLabel = when (videoState.repeatMode) {
                                RepeatMode.OFF -> "Repeat: Off"
                                RepeatMode.ALL -> "Repeat: All"
                                RepeatMode.ONE -> "Repeat: One"
                            }
                            MikaDropdownMenuItem(
                                selected = videoState.repeatMode != RepeatMode.OFF,
                                text = { Text(repeatLabel) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (videoState.repeatMode == RepeatMode.ONE) {
                                            MikaIcons.RepeatOne
                                        } else {
                                            MikaIcons.Repeat
                                        },
                                        contentDescription = null,
                                        tint = if (videoState.repeatMode != RepeatMode.OFF) {
                                            accent
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    bumpInteraction()
                                    handleRepeatCycle()
                                },
                                modifier = Modifier.testTag("video_more_loop")
                            )
                            MikaDropdownMenuItem(
                                selected = videoState.isMuted,
                                text = { Text(if (videoState.isMuted) "Unmute Audio" else "Mute Audio") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (videoState.isMuted) MikaIcons.VolumeMute else MikaIcons.VolumeHigh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    bumpInteraction()
                                    onToggleMute()
                                },
                                modifier = Modifier.testTag("video_more_mute")
                            )
                            if (soundControlContent != null) {
                                MikaDropdownMenuItem(
                                    text = { Text(stringResource(R.string.video_sound_control_desc)) },
                                    leadingIcon = {
                                        Icon(MikaIcons.SoundControl, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        bumpInteraction()
                                        showSoundControlOverlay = true
                                    },
                                    modifier = Modifier.testTag("video_more_sound_control")
                                )
                            }
                            if (onEnterPip != null) {
                                MikaDropdownMenuItem(
                                    text = { Text(stringResource(R.string.video_pip_desc)) },
                                    leadingIcon = {
                                        Icon(MikaIcons.PictureInPicture, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        bumpInteraction()
                                        onEnterPip()
                                    },
                                    modifier = Modifier.testTag("video_pip_button")
                                )
                            }
                            if (onToggleFavorite != null || onOpenRateAndMood != null ||
                                onShowVideoInfo != null || onCopyVideo != null ||
                                onMoveVideo != null || onShareVideo != null || onDeleteVideo != null
                            ) {
                                MikaDropdownDivider()
                            }
                            if (onToggleFavorite != null) {
                                MikaDropdownMenuItem(
                                    selected = video.isFavorite,
                                    text = { Text(if (video.isFavorite) "Remove Favorite" else "Add to Favorites") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (video.isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                                            contentDescription = null,
                                            tint = if (video.isFavorite) accent else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        bumpInteraction()
                                        onToggleFavorite()
                                    },
                                    modifier = Modifier.testTag("video_more_favorite")
                                )
                            }
                            if (onOpenRateAndMood != null) {
                                MikaDropdownMenuItem(
                                    text = { Text("Mood & Rating") },
                                    leadingIcon = {
                                        Icon(MikaIcons.Mood, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        bumpInteraction()
                                        onOpenRateAndMood()
                                    },
                                    modifier = Modifier.testTag("video_more_rate_mood")
                                )
                            }
                            if (onShowVideoInfo != null) {
                                MikaDropdownMenuItem(
                                    text = { Text("Video Info") },
                                    leadingIcon = {
                                        Icon(MikaIcons.InfoCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        bumpInteraction()
                                        onShowVideoInfo()
                                    },
                                    modifier = Modifier.testTag("video_more_info")
                                )
                            }
                            if (onCopyVideo != null) {
                                MikaDropdownMenuItem(
                                    text = { Text("Copy") },
                                    leadingIcon = {
                                        Icon(MikaIcons.Copy, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        bumpInteraction()
                                        onCopyVideo()
                                    },
                                    modifier = Modifier.testTag("video_more_copy")
                                )
                            }
                            if (onMoveVideo != null) {
                                MikaDropdownMenuItem(
                                    text = { Text("Move") },
                                    leadingIcon = {
                                        Icon(MikaIcons.FolderMove, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        bumpInteraction()
                                        onMoveVideo()
                                    },
                                    modifier = Modifier.testTag("video_more_move")
                                )
                            }
                            if (onShareVideo != null) {
                                MikaDropdownMenuItem(
                                    text = { Text("Share") },
                                    leadingIcon = {
                                        Icon(MikaIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        bumpInteraction()
                                        onShareVideo()
                                    },
                                    modifier = Modifier.testTag("video_more_share")
                                )
                            }
                            if (onDeleteVideo != null) {
                                MikaDropdownMenuItem(
                                    destructive = true,
                                    text = { Text("Delete", fontWeight = FontWeight.Bold) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = MikaIcons.Trash,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        bumpInteraction()
                                        onDeleteVideo()
                                    },
                                    modifier = Modifier.testTag("video_more_delete")
                                )
                            }
                        }
                    }
                }
                }

                // Center Playback Transport Controls (Previous, Play/Pause, Next)
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .displayCutoutPadding()
                        .testTag("video_transport_row"),
                    horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VideoOverlayCircleButton(
                        icon = MikaIcons.PrevLinear,
                        contentDescription = "Previous",
                        active = false,
                        accent = accent,
                        size = 48.dp,
                        iconSize = 32.dp,
                        onClick = {
                            bumpInteraction()
                            onSkipPrevious()
                        },
                        modifier = Modifier.testTag("video_full_prev")
                    )

                    val playPauseInteraction = remember { MutableInteractionSource() }
                    val isPlayPausePressed by playPauseInteraction.collectIsPressedAsState()
                    val playPauseScale by animateFloatAsState(
                        targetValue = if (isPlayPausePressed) 0.90f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                        label = "playPauseScale"
                    )
                    Surface(
                        onClick = {
                            bumpInteraction()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTogglePlayPause()
                        },
                        interactionSource = playPauseInteraction,
                        shape = CircleShape,
                        color = accent,
                        modifier = Modifier
                            .size(72.dp)
                            .graphicsLayer {
                                scaleX = playPauseScale
                                scaleY = playPauseScale
                            }
                            .testTag("video_full_play_pause")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AnimatedContent(
                                targetState = videoState.isPlaying,
                                transitionSpec = {
                                    (fadeIn(tween(140)) + scaleIn(initialScale = 0.8f, animationSpec = tween(140))) togetherWith
                                        (fadeOut(tween(110)) + scaleOut(targetScale = 0.8f, animationSpec = tween(110)))
                                },
                                label = "videoPlayPauseIcon"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) MikaIcons.PauseLinear else MikaIcons.PlayLinear,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }

                    VideoOverlayCircleButton(
                        icon = MikaIcons.NextLinear,
                        contentDescription = "Next",
                        active = false,
                        accent = accent,
                        size = 48.dp,
                        iconSize = 32.dp,
                        onClick = {
                            bumpInteraction()
                            onSkipNext()
                        },
                        modifier = Modifier.testTag("video_full_next")
                    )
                }

                // Bottom Dock: Quick Actions (Rotate, Sound Control, Loop) above Seekbar with flanking time buttons
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                        .navigationBarsPadding()
                        .displayCutoutPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 18.dp)
                        .testTag("video_bottom_controls_dock"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (userZoomScale > 1.05f) {
                            Surface(
                                onClick = {
                                    bumpInteraction()
                                    userZoomScale = 1f
                                    userPanOffsetX = 0f
                                    userPanOffsetY = 0f
                                },
                                shape = RoundedCornerShape(50),
                                color = accent.copy(alpha = 0.85f),
                                modifier = Modifier.testTag("video_zoom_reset_pill")
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.1fx • Reset", userZoomScale),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }

                        Row(
                            modifier = Modifier.testTag("video_dock_quick_actions"),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VideoDockQuickActionButton(
                                icon = MikaIcons.RotateScreen,
                                contentDescription = "Rotate",
                                active = false,
                                accent = accent,
                                onClick = {
                                    bumpInteraction()
                                    manualLandscapeOverride = !isLandscapeActive
                                },
                                modifier = Modifier.testTag("video_dock_rotate_button")
                            )
                            VideoDockQuickActionButton(
                                icon = MikaIcons.SoundControl,
                                contentDescription = "Speed & Sound (double-tap to reset)",
                                active = showSoundControlOverlay,
                                accent = accent,
                                onClick = {
                                    bumpInteraction()
                                    if (soundControlContent != null) {
                                        showSoundControlOverlay = true
                                    } else {
                                        showSpeedDialog = true
                                    }
                                },
                                onDoubleClick = onResetSoundControl?.let { reset ->
                                    {
                                        bumpInteraction()
                                        reset()
                                    }
                                },
                                modifier = Modifier.testTag("video_dock_sound_control_button")
                            )
                            val handleRepeatCycle = onCycleRepeatMode ?: onToggleLoop
                            VideoDockQuickActionButton(
                                icon = if (videoState.repeatMode == RepeatMode.ONE) {
                                    MikaIcons.RepeatOne
                                } else {
                                    MikaIcons.Repeat
                                },
                                contentDescription = when (videoState.repeatMode) {
                                    RepeatMode.OFF -> "Repeat off"
                                    RepeatMode.ALL -> "Repeat all"
                                    RepeatMode.ONE -> "Repeat one"
                                },
                                active = videoState.repeatMode != RepeatMode.OFF,
                                accent = accent,
                                onClick = {
                                    bumpInteraction()
                                    handleRepeatCycle()
                                },
                                modifier = Modifier.testTag("video_dock_loop_button")
                            )
                        }
                    }

                    VideoFullBottomSeekbar(
                        videoKey = video.contentUri,
                        positionStateFlow = positionStateFlow,
                        fallbackDurationMs = video.durationMs,
                        accent = accent,
                        onInteraction = { bumpInteraction() },
                        onDraggingChange = { isSeekbarDragging = it },
                        onSeekTo = onSeekTo
                    )
                }
            }
        }

        // Right-side Shared Queue Panel
        AnimatedVisibility(
            visible = !isInPipMode && playbackError == null && showQueuePanel,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable { showQueuePanel = false }
            )
        }

        AnimatedVisibility(
            visible = !isInPipMode && playbackError == null && showQueuePanel,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .widthIn(min = 250.dp, max = 310.dp)
        ) {
            VideoQueueSidePanel(
                sharedQueue = sharedQueue,
                sharedQueueIndex = sharedQueueIndex,
                videoState = videoState,
                accent = accent,
                onSelectSharedIndex = { idx ->
                    bumpInteraction()
                    onSelectSharedQueueIndex(idx)
                },
                onSelectVideoIndex = { idx ->
                    bumpInteraction()
                    onSelectVideoQueueIndex(idx)
                },
                onClose = { showQueuePanel = false }
            )
        }

        // Shared Sound Control Overlay directly inside FullVideoPlayerScreen
        AnimatedVisibility(
            visible = !isInPipMode && playbackError == null && showSoundControlOverlay && soundControlContent != null,
            enter = slideInVertically(
                animationSpec = tween(260, easing = FastOutSlowInEasing),
                initialOffsetY = { it / 4 }
            ) + fadeIn(animationSpec = tween(220)),
            exit = slideOutVertically(
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                targetOffsetY = { it / 4 }
            ) + fadeOut(animationSpec = tween(180)),
            modifier = Modifier
                .fillMaxSize()
                .testTag("video_sound_control_overlay")
        ) {
            soundControlContent?.invoke {
                showSoundControlOverlay = false
                bumpInteraction()
            }
        }

        // Playback Speed Dialog (dark themed to match shared Mika popups)
        if (showSpeedDialog && !isInPipMode) {
            val mikaColors = LocalMikaColors.current
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showSpeedDialog = false }
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = mikaColors.actionDialogSurface,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 320.dp)
                        .testTag("video_speed_dialog")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Speedometer,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "Playback Speed",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${videoState.playbackSpeed}x",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.7f, 2.0f).forEach { spd ->
                                val selected = abs(videoState.playbackSpeed - spd) < 0.02f
                                val rowBg = if (selected) accent.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.04f)
                                val rowBorder = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.55f)) else BorderStroke(0.5.dp, Color.White.copy(alpha = 0.07f))
                                Surface(
                                    onClick = {
                                        showSpeedDialog = false
                                        bumpInteraction()
                                        onSetSpeed(spd)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = rowBg,
                                    border = rowBorder,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("video_speed_option_${spd.toString().replace('.', '_')}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = if (spd == 1.0f) "1.0x (Normal)" else "${spd}x",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                            ),
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.86f),
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = MikaIcons.Check,
                                                contentDescription = "Selected",
                                                tint = accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                onClick = { showSpeedDialog = false },
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Close",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White
                                    )
                                }
                            }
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
private fun VideoQueueSidePanel(
    sharedQueue: List<Song>,
    sharedQueueIndex: Int,
    videoState: VideoPlaybackUiState,
    accent: Color,
    onSelectSharedIndex: (Int) -> Unit,
    onSelectVideoIndex: (Int) -> Unit,
    onClose: () -> Unit
) {
    val useShared = sharedQueue.isNotEmpty()
    val itemCount = if (useShared) sharedQueue.size else videoState.queue.size

    Surface(
        shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp),
        color = Color(0xFF14161D).copy(alpha = 0.94f),
        tonalElevation = 8.dp,
        modifier = Modifier
            .fillMaxSize()
            .testTag("video_queue_side_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Queue,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Playing Queue ($itemCount)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
                MikaTooltipIconButton(
                    description = "Close queue",
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("video_queue_close_button")
                ) {
                    Icon(
                        imageVector = MikaIcons.Close,
                        contentDescription = "Close queue",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Spacer(Modifier.height(6.dp))

            if (itemCount == 0) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Queue is empty",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (useShared) {
                        itemsIndexed(
                            sharedQueue,
                            key = { idx, item -> "sq_${idx}_${item.id}_${item.contentUri}" }
                        ) { idx, song ->
                            val isCurrent = idx == sharedQueueIndex ||
                                (sharedQueueIndex < 0 && song.contentUri == videoState.currentVideo?.contentUri)
                            QueueSidePanelRow(
                                title = song.title,
                                subtitle = "${song.artist} · ${Formatters.formatDuration(song.durationMs)}",
                                isVideo = song.isVideoTrack(),
                                isCurrent = isCurrent,
                                accent = accent,
                                onClick = { onSelectSharedIndex(idx) },
                                modifier = Modifier.testTag("video_queue_item_$idx")
                            )
                        }
                    } else {
                        itemsIndexed(
                            videoState.queue,
                            key = { idx, item -> "vq_${idx}_${item.id}_${item.contentUri}" }
                        ) { idx, v ->
                            val isCurrent = idx == videoState.currentIndex ||
                                (videoState.currentIndex < 0 && v.contentUri == videoState.currentVideo?.contentUri)
                            QueueSidePanelRow(
                                title = v.title,
                                subtitle = "${v.folderName.ifBlank { "Video" }} · ${Formatters.formatDuration(v.durationMs)}",
                                isVideo = true,
                                isCurrent = isCurrent,
                                accent = accent,
                                onClick = { onSelectVideoIndex(idx) },
                                modifier = Modifier.testTag("video_queue_item_$idx")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueSidePanelRow(
    title: String,
    subtitle: String,
    isVideo: Boolean,
    isCurrent: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isCurrent) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isVideo) MikaIcons.VideoLinear else MikaIcons.MusicNote,
            contentDescription = null,
            tint = if (isCurrent) accent else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isCurrent) accent else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun VideoOverlayCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    accent: Color,
    size: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onDoubleClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "videoOverlayButtonScale"
    )
    val touchTarget = maxOf(size, 48.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(touchTarget)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .then(
                if (onDoubleClick != null) {
                    Modifier.combinedClickable(
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick()
                        },
                        onDoubleClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDoubleClick()
                        }
                    )
                } else {
                    Modifier.clickable(
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick()
                        }
                    )
                }
            )
    ) {
        Surface(
            shape = CircleShape,
            color = when {
                !enabled -> Color.Black.copy(alpha = 0.25f)
                active -> accent.copy(alpha = 0.25f)
                else -> Color.Black.copy(alpha = 0.45f)
            },
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    !enabled -> Color.White.copy(alpha = 0.10f)
                    active -> accent.copy(alpha = 0.85f)
                    else -> Color.White.copy(alpha = 0.15f)
                }
            ),
            modifier = Modifier.size(size)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = when {
                        !enabled -> Color.White.copy(alpha = 0.35f)
                        active -> accent
                        else -> Color.White
                    },
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

@Composable
private fun VideoDockQuickActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onDoubleClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    VideoOverlayCircleButton(
        icon = icon,
        contentDescription = contentDescription,
        active = active,
        accent = accent,
        size = 38.dp,
        iconSize = 18.dp,
        onClick = onClick,
        onDoubleClick = onDoubleClick,
        enabled = enabled,
        modifier = modifier
    )
}

@Composable
private fun VideoZoomMiniMapHud(
    zoomScale: Float,
    offsetX: Float,
    offsetY: Float,
    containerWidth: Float,
    containerHeight: Float,
    contentWidth: Float,
    contentHeight: Float,
    videoAspectRatio: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val safeRatio = videoAspectRatio.coerceIn(0.45f, 2.4f)
    val mapHeightDp = 50.dp
    val mapWidthDp = (50f * safeRatio).coerceIn(40f, 92f).dp
    val viewport = computeZoomMiniMapViewportNormalized(
        scale = zoomScale,
        offsetX = offsetX,
        offsetY = offsetY,
        containerWidth = containerWidth,
        containerHeight = containerHeight,
        contentWidth = contentWidth,
        contentHeight = contentHeight
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .width(mapWidthDp)
                    .height(mapHeightDp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                val frameW = size.width
                val frameH = size.height
                drawRect(
                    color = Color.White.copy(alpha = 0.35f),
                    topLeft = Offset.Zero,
                    size = Size(frameW, frameH),
                    style = Stroke(width = 1.dp.toPx())
                )
                val vLeft = viewport.leftFrac * frameW
                val vTop = viewport.topFrac * frameH
                val vW = (viewport.widthFrac * frameW).coerceAtLeast(6.dp.toPx())
                val vH = (viewport.heightFrac * frameH).coerceAtLeast(6.dp.toPx())
                drawRect(
                    color = accent.copy(alpha = 0.30f),
                    topLeft = Offset(vLeft, vTop),
                    size = Size(vW, vH)
                )
                drawRect(
                    color = accent,
                    topLeft = Offset(vLeft, vTop),
                    size = Size(vW, vH),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            Text(
                text = String.format(Locale.US, "%.1fx", zoomScale),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
    }
}

@Composable
private fun VideoFullBottomSeekbar(
    videoKey: String,
    positionStateFlow: StateFlow<VideoPositionState>,
    fallbackDurationMs: Long,
    accent: Color,
    onInteraction: () -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val posState by positionStateFlow.collectAsStateWithLifecycle()
    val total = posState.durationMs.coerceAtLeast(fallbackDurationMs).coerceAtLeast(1L)
    var isDragging by remember(videoKey) { mutableStateOf(false) }
    var isSettlingSeek by remember(videoKey) { mutableStateOf(false) }
    var settleTargetMs by remember(videoKey) { mutableLongStateOf(-1L) }
    var settleToken by remember(videoKey) { mutableIntStateOf(0) }
    var draftFraction by remember(videoKey) { mutableFloatStateOf(0f) }
    var showRemainingTime by remember { mutableStateOf(false) }

    val latestOnDraggingChange by rememberUpdatedState(onDraggingChange)
    DisposableEffect(videoKey) {
        onDispose {
            isDragging = false
            isSettlingSeek = false
            settleTargetMs = -1L
            latestOnDraggingChange(false)
        }
    }

    LaunchedEffect(isSettlingSeek, settleToken, posState.positionMs) {
        if (isSettlingSeek && settleTargetMs >= 0L && abs(posState.positionMs - settleTargetMs) <= 1_200L) {
            isSettlingSeek = false
            settleTargetMs = -1L
        }
    }
    LaunchedEffect(isSettlingSeek, settleToken) {
        if (isSettlingSeek) {
            delay(650L)
            isSettlingSeek = false
            settleTargetMs = -1L
        }
    }

    val holdDraft = isDragging || isSettlingSeek
    val sliderVal = if (holdDraft) {
        draftFraction
    } else {
        (posState.positionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
    val shownPos = if (holdDraft) (draftFraction * total).toLong() else posState.positionMs
    val rightTimeLabel = if (showRemainingTime) {
        "-${Formatters.formatDuration((total - shownPos).coerceAtLeast(0L))}"
    } else {
        Formatters.formatDuration(total)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("video_seekbar_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = { onInteraction() },
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.14f),
            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier
                .heightIn(min = 34.dp)
                .minimumInteractiveComponentSize()
                .testTag("video_time_elapsed")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = Formatters.formatDuration(shownPos),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }

        MikaSleekSlider(
            value = sliderVal,
            onValueChange = {
                onInteraction()
                if (!isDragging) {
                    isDragging = true
                    latestOnDraggingChange(true)
                }
                isSettlingSeek = false
                draftFraction = it.coerceIn(0f, 1f)
            },
            onValueChangeFinished = {
                onInteraction()
                val targetMs = (draftFraction.coerceIn(0f, 1f) * total).toLong().coerceIn(0L, total)
                settleTargetMs = targetMs
                isSettlingSeek = true
                settleToken++
                isDragging = false
                latestOnDraggingChange(false)
                onSeekTo(targetMs)
            },
            accentColor = accent,
            secondaryColor = accent.copy(alpha = 0.7f),
            inactiveTrackColor = Color.White.copy(alpha = 0.28f),
            thumbCenterColor = Color.White,
            trackHeight = 4.dp,
            thumbRadius = if (isDragging) 7.dp else 6.dp,
            touchHeight = 40.dp,
            modifier = Modifier
                .weight(1f)
                .testTag("video_full_seekbar")
        )

        Surface(
            onClick = {
                onInteraction()
                showRemainingTime = !showRemainingTime
            },
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.14f),
            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier
                .heightIn(min = 34.dp)
                .minimumInteractiveComponentSize()
                .testTag("video_time_total")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = rightTimeLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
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
