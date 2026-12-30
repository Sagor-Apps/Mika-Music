package dev.sagor.mika.ui.screens

import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.palette.graphics.Palette
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import dev.sagor.mika.cache.PerTrackArtworkCache
import dev.sagor.mika.ui.components.lyricsSoftEdge
import dev.sagor.mika.media.ArtworkDetails
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.media.toArtworkRequest
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.model.FullPlayerConfig
import dev.sagor.mika.model.LyricsData
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.SeekBarStyle
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VisualizerStyle
import dev.sagor.mika.model.isVideoTrack
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.ui.components.FullscreenArtworkViewer
import dev.sagor.mika.ui.components.MikaDropdownDivider
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.MikaFavoriteHeartIcon
import dev.sagor.mika.ui.components.MikaIconTooltip
import dev.sagor.mika.ui.components.MikaSeekBar
import dev.sagor.mika.ui.components.MikaSleekSlider
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.PlayerBackgroundLayer
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.rememberParallaxOffset
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.icons.RadioBrokenIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.ui.theme.rememberIsAppForeground
import dev.sagor.mika.util.Formatters
import android.widget.Toast
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.PlayMode
import dev.sagor.mika.model.resolvedPlayMode
import dev.sagor.mika.playback.PlaybackController
import dev.sagor.mika.ui.components.holdToRepeat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

internal const val DURATION_HOLD_INTERVAL_MS = 160L
internal const val DURATION_HOLD_BASE_SEEK_MS = 1200L
internal const val DURATION_HOLD_ACCEL_STEP_MS = 200L
internal const val DURATION_HOLD_MAX_SEEK_MS = 2000L
internal const val DURATION_HOLD_ACCEL_EVERY_TICKS = 6

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FullPlayerScreen(
    playbackState: PlaybackUiState,
    isFavorite: Boolean,
    isEqualizerEnabled: Boolean = false,
    progressFlow: StateFlow<PlaybackProgressState>,
    lyrics: LyricsData?,
    artworkAccentPair: Pair<Color, Color>?,
    sleepTimerState: SleepTimerState,
    skipIntervalSec: Int,
    trackWaveform: FloatArray = FloatArray(0),
    liveWaveformHistoryFlow: StateFlow<FloatArray> = AudioSpectrumAnalyzer.waveformHistoryFlow,
    onMinimize: () -> Unit,
    onDragExpansionDelta: (Float) -> Unit,
    onDragExpansionEnd: (Float) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onSeekRelativeHoldTick: (Long) -> Unit = onSeekRelative,
    onFlushSeekPosition: () -> Unit = {},
    onToggleShuffle: () -> Unit = {},
    onCycleRepeat: () -> Unit = {},
    onCyclePlayMode: (() -> PlayMode)? = null,
    onSetRepeatStopOnLastTrack: () -> Unit = {},
    onSetRepeatCurrentTrack: () -> Unit = {},
    onSetRepeatForMoreTimes: (Int) -> Unit = {},
    onSetRepeatAllQueue: (Boolean) -> Unit = {},
    onBeginHoldFastForward: () -> Unit = {},
    onEndHoldFastForward: () -> Unit = {},
    onBeginHoldRewind: () -> Unit = {},
    onStepHoldRewind: (Long) -> Unit = {},
    onEndHoldRewind: () -> Unit = {},
    onToggleFavorite: (Long) -> Unit,
    onRateAndMood: (Song) -> Unit = {},
    onSaveArtwork: (Song) -> Unit = {},
    onInspectArtworkDetails: suspend (Song) -> ArtworkDetails? = { null },
    onOpenSpeedPitch: () -> Unit,
    onResetSpeedPitch: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    onResetEqualizer: () -> Unit = {},
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onCancelSleepTimer: () -> Unit = {},
    onOpenFullLyrics: () -> Unit,
    onImportLyrics: () -> Unit,
    onEditTags: (Song) -> Unit,
    onShowSongInfo: (Song) -> Unit,
    onMoreClick: (Song) -> Unit,
    settings: AppSettings = AppSettings(),
    onOpenPlayerBackground: () -> Unit = {},
    onOpenPlayerEditing: () -> Unit = {},
    onShareSong: (Song) -> Unit = {},
    onOpenSoundControl: () -> Unit = onOpenSpeedPitch,
    onResetSoundControl: (() -> Unit)? = null,
    onUpdateFullPlayerConfig: (FullPlayerConfig) -> Unit = {},
    playbackVideoAspectRatio: Float = 16f / 9f,
    onAttachVideoSurface: (SurfaceView) -> Unit = {},
    onDetachVideoSurface: (SurfaceView) -> Unit = {},
    onExpandVideoPlayer: (Song) -> Unit = {},
    onCopyOrMoveTrack: (Song) -> Unit = {},
    isDesktopPane: Boolean = false,
    onExpandToFullScreen: (() -> Unit)? = null,
    attachVideoSurfaceWhenDesktopPane: Boolean = true,
    liveStreamMetadata: String? = null,
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong ?: return

    val fpConfig = settings.fullPlayerConfig
    val mikaColors = LocalMikaColors.current
    val accent = mikaColors.playerAccent
    val secondaryAccent = mikaColors.playerAccentSecondary
    val transportIcons = remember(settings.playbackIconStyle) {
        MikaIcons.transportIcons(settings.playbackIconStyle)
    }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showLyricsMode by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showArtworkPreviewDialog by remember { mutableStateOf(false) }
    var showVisualizerMenu by remember { mutableStateOf(false) }
    var showRepeatPopup by remember { mutableStateOf(false) }
    var activePlayModeToast by remember { mutableStateOf<Toast?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            activePlayModeToast?.cancel()
            activePlayModeToast = null
        }
    }
    var repeatMoreCount by remember(playbackState.remainingTrackRepeats) {
        mutableIntStateOf(maxOf(1, playbackState.remainingTrackRepeats))
    }
    var swipeTransitionDirection by remember { mutableIntStateOf(0) }
    val sliderDragFractionState = remember(song.id) { mutableStateOf<Float?>(null) }
    val isAppForeground = rememberIsAppForeground()

    BackHandler(enabled = showLyricsMode && !isDesktopPane) {
        showLyricsMode = false
    }

    val latestDragDelta by rememberUpdatedState(onDragExpansionDelta)
    val latestDragEnd by rememberUpdatedState(onDragExpansionEnd)
    val latestOpenQueue by rememberUpdatedState(onOpenQueue)
    val latestSkipNext by rememberUpdatedState(onSkipNext)
    val latestSkipPrevious by rememberUpdatedState(onSkipPrevious)
    val latestShowLyricsMode by rememberUpdatedState(showLyricsMode)

    fun executeArtworkGesture(
        action: ArtworkGestureAction,
        targetSong: Song,
        swipeDirection: Int = 1
    ) {
        when (action) {
            ArtworkGestureAction.NONE -> Unit
            ArtworkGestureAction.PLAY_PAUSE -> onTogglePlayPause()
            ArtworkGestureAction.OPEN_LYRICS -> showLyricsMode = !showLyricsMode
            ArtworkGestureAction.ARTWORK_OPEN -> showArtworkPreviewDialog = true
            ArtworkGestureAction.NEXT_TRACK -> {
                swipeTransitionDirection = -1
                onSkipNext()
            }
            ArtworkGestureAction.PREVIOUS_TRACK -> {
                swipeTransitionDirection = 1
                onSkipPrevious()
            }
            ArtworkGestureAction.OPEN_QUEUE -> onOpenQueue()
            ArtworkGestureAction.SLEEP_TIMER -> onOpenSleepTimer()
            ArtworkGestureAction.SPEED_PITCH -> onOpenSoundControl()
            ArtworkGestureAction.COPY_OR_MOVE -> onCopyOrMoveTrack(targetSong)
            ArtworkGestureAction.INFO -> onShowSongInfo(targetSong)
            ArtworkGestureAction.EQUALIZER -> onOpenSoundControl()
            ArtworkGestureAction.FAVORITE -> onToggleFavorite(targetSong.id)
            ArtworkGestureAction.SHARE -> onShareSong(targetSong)
            ArtworkGestureAction.SWITCH_TRACK -> {
                swipeTransitionDirection = if (swipeDirection < 0) -1 else 1
                if (swipeDirection < 0) onSkipNext() else onSkipPrevious()
            }
        }
    }

    val isCustomSpeedOrPitch = abs(playbackState.playbackSpeed - 1f) > 0.01f ||
        abs(playbackState.playbackPitch - 1f) > 0.01f ||
        abs(settings.soundControl.pitchSemitones) > 0.01f ||
        settings.soundControl.loudnessEnhancerEnabled

    val playButtonScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.0f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "play_btn_scale"
    )

    val baseDark = if (mikaColors.isDark) Color(0xFF090B10) else MaterialTheme.colorScheme.background
    val targetDynamicStart = artworkAccentPair?.first ?: mikaColors.gradientStart
    val targetDynamicEnd = artworkAccentPair?.second ?: mikaColors.gradientEnd
    val dynamicStart by animateColorAsState(
        targetValue = targetDynamicStart,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "full_player_grad_start"
    )
    val dynamicEnd by animateColorAsState(
        targetValue = targetDynamicEnd,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "full_player_grad_end"
    )
    val dynamicMid = remember(dynamicStart, dynamicEnd) { lerp(dynamicStart, dynamicEnd, 0.52f) }
    val bgBrush = remember(mikaColors.applyGradientToFullPlayer, mikaColors.isDark, baseDark, dynamicStart, dynamicMid, dynamicEnd) {
        if (mikaColors.applyGradientToFullPlayer) {
            if (mikaColors.isDark) {
                Brush.verticalGradient(
                    0.00f to lerp(baseDark, dynamicStart, 0.52f),
                    0.34f to lerp(baseDark, dynamicMid, 0.36f),
                    0.68f to lerp(baseDark, dynamicEnd, 0.18f),
                    1.00f to lerp(baseDark, dynamicEnd, 0.06f)
                )
            } else {
                Brush.verticalGradient(
                    0.00f to lerp(baseDark, dynamicStart, 0.34f),
                    0.36f to lerp(baseDark, dynamicMid, 0.20f),
                    0.72f to lerp(baseDark, dynamicEnd, 0.09f),
                    1.00f to baseDark
                )
            }
        } else {
            Brush.verticalGradient(listOf(baseDark, baseDark))
        }
    }

    val fgPrimary = if (mikaColors.isDark) Color.White else MaterialTheme.colorScheme.onBackground
    val fgSecondary = if (mikaColors.isDark) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant

    if (showArtworkPreviewDialog) {
        FullscreenArtworkViewer(
            song = song,
            cornerRadiusDp = settings.cornerRadiusDp,
            onSaveArtwork = onSaveArtwork,
            onInspectArtworkDetails = onInspectArtworkDetails,
            onDismiss = { showArtworkPreviewDialog = false }
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (!isDesktopPane) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var totalX = 0f
                            var totalY = 0f
                            var lockedVertical = false
                            var lockedHorizontal = false
                            var upwardTriggered = false
                            val velocityTracker = VelocityTracker()
                            velocityTracker.addPosition(down.uptimeMillis, down.position)
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (lockedVertical) {
                                        val rawVy = velocityTracker.calculateVelocity().y
                                        if (totalY < -85f && rawVy < -260f && !upwardTriggered) {
                                            latestOpenQueue()
                                        }
                                        latestDragEnd(rawVy)
                                    }
                                    break
                                }
                                if (change.isConsumed && !lockedVertical) {
                                    break
                                }
                                val delta = change.positionChange()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                totalX += delta.x
                                totalY += delta.y
                                val slop = if (latestShowLyricsMode) viewConfiguration.touchSlop.coerceAtLeast(18f) else 7f
                                if (!lockedVertical && !lockedHorizontal) {
                                    if (abs(totalY) > slop && abs(totalY) >= abs(totalX) * 0.9f) {
                                        lockedVertical = true
                                    } else if (abs(totalX) > 22f && abs(totalX) > abs(totalY)) {
                                        lockedHorizontal = true
                                    }
                                }
                                if (lockedVertical) {
                                    change.consume()
                                    if (totalY > 0f || delta.y > 0f) {
                                        latestDragDelta(delta.y)
                                    } else if (totalY < -140f && !upwardTriggered) {
                                        upwardTriggered = true
                                        latestOpenQueue()
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
            .testTag(if (isDesktopPane) "desktop_now_playing_player" else "full_player_screen")
    ) {
        val paneMaxWidth = maxWidth
        val paneMaxHeight = maxHeight
        val widthScale = if (isDesktopPane) (paneMaxWidth / 390.dp).coerceIn(0.56f, 1.0f) else 1f
        val heightScale = if (isDesktopPane) (paneMaxHeight / 740.dp).coerceIn(0.48f, 1.0f) else 1f
        val paneScale = if (isDesktopPane) minOf(widthScale, heightScale) else 1f
        val compactVertical = isDesktopPane && paneMaxHeight < 440.dp
        val desktopMinRowHeight = if (compactVertical) 38.dp else 48.dp
        val horizontalPad = if (isDesktopPane) (22.dp * widthScale).coerceIn(8.dp, 20.dp) else 22.dp
        val quickActionPad = if (isDesktopPane) (26.dp * widthScale).coerceIn(4.dp, 22.dp) else 26.dp

        PlayerBackgroundLayer(
            song = song,
            settings = settings,
            artworkAccentPair = dynamicStart to dynamicEnd,
            baseBackgroundBrush = bgBrush,
            isExpanded = true,
            modifier = Modifier.fillMaxSize()
        )
        if (mikaColors.applyGradientToFullPlayer && settings.playerBackgroundMode != dev.sagor.mika.model.PlayerBackgroundMode.NONE) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val center = Offset(size.width * 0.5f, size.height * 0.26f)
                        val radius = (size.maxDimension * 0.68f).coerceAtLeast(1f)
                        val washBrush = Brush.radialGradient(
                            0.0f to dynamicStart.copy(alpha = if (mikaColors.isDark) 0.20f else 0.13f),
                            0.52f to dynamicMid.copy(alpha = if (mikaColors.isDark) 0.08f else 0.05f),
                            1.0f to Color.Transparent,
                            center = center,
                            radius = radius
                        )
                        onDrawBehind {
                            drawRect(brush = washBrush)
                        }
                    }
            )
        }

        if (fpConfig.immersiveArtworkBackdrop) {
            TrackArtwork(
                song = song,
                cornerRadius = 0.dp,
                bitmapSizePx = 720,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.28f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.55f),
                                Color.Black.copy(alpha = 0.82f)
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isDesktopPane) {
                        Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Top + WindowInsetsSides.End
                            )
                        )
                    } else {
                        Modifier
                            .statusBarsPadding()
                            .widthIn(max = 580.dp)
                    }
                )
                .align(Alignment.Center)
                .padding(top = 4.dp, bottom = 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar (SS1: Down chevron | Index/Total + Artist | Circular ••• menu pill)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isDesktopPane) {
                    MikaTooltipIconButton(
                        description = "Expand player",
                        onClick = { onExpandToFullScreen?.invoke() },
                        modifier = Modifier
                            .size(if (compactVertical) 40.dp else 48.dp)
                            .testTag("desktop_player_expand")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Fullscreen,
                            contentDescription = "Expand player",
                            tint = fgPrimary,
                            modifier = Modifier.size((24.dp * paneScale).coerceIn(18.dp, 24.dp))
                        )
                    }
                } else {
                    MikaTooltipIconButton(
                        description = "Minimize player",
                        onClick = onMinimize,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("full_player_minimize")
                    ) {
                        Icon(
                            imageVector = MikaIcons.ArrowDown,
                            contentDescription = "Minimize player",
                            tint = fgPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                val queueCount = playbackState.queue.size.coerceAtLeast(1)
                val queueIndex = (playbackState.currentIndex + 1).coerceIn(1, queueCount)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (compactVertical) {
                        val compactTopText = buildString {
                            if (fpConfig.showQueuePosition) append("$queueIndex/$queueCount")
                            if (fpConfig.showArtistInTopBar) {
                                if (isNotEmpty()) append(" • ")
                                append(song.artist.ifBlank { "Unknown Artist" })
                            }
                        }
                        if (compactTopText.isNotEmpty()) {
                            Text(
                                text = compactTopText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (12f * paneScale).coerceIn(10f, 12f).sp,
                                    lineHeight = 14.sp
                                ),
                                color = fgPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("full_player_queue_position")
                            )
                        }
                    } else {
                        if (fpConfig.showQueuePosition) {
                            Text(
                                text = "$queueIndex/$queueCount",
                                style = if (isDesktopPane) {
                                    MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = (12f * paneScale).coerceIn(10f, 12f).sp,
                                        lineHeight = (14f * paneScale).coerceIn(12f, 15f).sp
                                    )
                                } else {
                                    MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                color = fgSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("full_player_queue_position")
                            )
                        }
                        if (fpConfig.showArtistInTopBar) {
                            Text(
                                text = song.artist.ifBlank { "Unknown Artist" },
                                style = if (isDesktopPane) {
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = (16f * paneScale).coerceIn(12f, 16f).sp,
                                        lineHeight = (19f * paneScale).coerceIn(14f, 20f).sp
                                    )
                                } else {
                                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                },
                                color = fgPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (sleepTimerState.isActive) {
                        val label = when {
                            sleepTimerState.stopAtEndOfTrack -> "Sleep: End of track"
                            sleepTimerState.remainingTracks > 0 ->
                                "Sleep: ${sleepTimerState.remainingTracks} ${if (sleepTimerState.remainingTracks == 1) "song" else "songs"}"
                            else -> "Sleep: ${Formatters.formatDuration(sleepTimerState.remainingMs)}"
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Right circular translucent pill with three horizontal dots (SS1)
                Box {
                    MikaIconTooltip(description = "Player menu") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(if (compactVertical) 40.dp else 48.dp)
                        ) {
                            Surface(
                                onClick = { showOverflowMenu = true },
                                shape = CircleShape,
                                color = fgPrimary.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .size(
                                        if (isDesktopPane) (44.dp * paneScale).coerceIn(34.dp, 44.dp) else 48.dp
                                    )
                                    .testTag("full_player_more_menu")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = MikaIcons.MoreVert,
                                        contentDescription = "Player menu",
                                        tint = if (sleepTimerState.isActive) accent else fgPrimary,
                                        modifier = Modifier
                                            .size(if (isDesktopPane) (22.dp * paneScale).coerceIn(16.dp, 22.dp) else 22.dp)
                                            .graphicsLayer { rotationZ = 90f }
                                    )
                                }
                            }
                        }
                    }

                    MikaDropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        MikaDropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    MikaIcons.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            text = { Text("Player Background", fontWeight = FontWeight.Bold) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenPlayerBackground()
                            },
                            modifier = Modifier.testTag("menu_player_background")
                        )

                        MikaDropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    MikaIcons.StyleTune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            text = { Text("Player Settings", fontWeight = FontWeight.Bold) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenPlayerEditing()
                            },
                            modifier = Modifier.testTag("menu_player_editing")
                        )

                        MikaDropdownMenuItem(
                            selected = sleepTimerState.isActive,
                            leadingIcon = {
                                Icon(
                                    MikaIcons.SleepTimer,
                                    contentDescription = null,
                                    tint = if (sleepTimerState.isActive) accent else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            text = {
                                Column {
                                    Text(
                                        text = "Sleep Timer",
                                        fontWeight = FontWeight.Bold,
                                        color = if (sleepTimerState.isActive) accent else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (sleepTimerState.isActive) {
                                        Text(
                                            text = when {
                                                sleepTimerState.stopAtEndOfTrack -> "End of track"
                                                sleepTimerState.remainingTracks > 0 ->
                                                    "${sleepTimerState.remainingTracks} ${if (sleepTimerState.remainingTracks == 1) "song" else "songs"} left"
                                                else -> Formatters.formatDuration(sleepTimerState.remainingMs)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent
                                        )
                                    }
                                }
                            },
                            onClick = {
                                showOverflowMenu = false
                                onOpenSleepTimer()
                            },
                            modifier = Modifier.testTag("menu_sleep_timer")
                        )

                        MikaDropdownMenuItem(
                            selected = isFavorite,
                            leadingIcon = {
                                Icon(
                                    if (isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                                    contentDescription = null,
                                    tint = if (isFavorite) accent else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                onToggleFavorite(song.id)
                            },
                            modifier = Modifier.testTag("menu_toggle_favorite")
                        )

                        MikaDropdownMenuItem(
                            leadingIcon = {
                                Icon(MikaIcons.Lyrics, contentDescription = null, modifier = Modifier.size(20.dp))
                            },
                            text = { Text("Full Lyrics Page", fontWeight = FontWeight.Bold) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenFullLyrics()
                            },
                            modifier = Modifier.testTag("menu_full_lyrics")
                        )

                        MikaDropdownDivider()

                        MikaDropdownMenuItem(
                            leadingIcon = {
                                Icon(MikaIcons.TagEdit, contentDescription = null, modifier = Modifier.size(20.dp))
                            },
                            text = { Text("Edit Tags & Cover", fontWeight = FontWeight.Bold) },
                            onClick = {
                                showOverflowMenu = false
                                onEditTags(song)
                            },
                            modifier = Modifier.testTag("menu_edit_tags")
                        )

                        MikaDropdownMenuItem(
                            leadingIcon = {
                                Icon(MikaIcons.Mood, contentDescription = null, modifier = Modifier.size(20.dp))
                            },
                            text = { Text("Mood & Rating", fontWeight = FontWeight.Bold) },
                            onClick = {
                                showOverflowMenu = false
                                onRateAndMood(song)
                            },
                            modifier = Modifier.testTag("menu_rate_mood")
                        )

                        MikaDropdownMenuItem(
                            leadingIcon = {
                                Icon(MikaIcons.InfoCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                            },
                            text = { Text("Song Actions & Info", fontWeight = FontWeight.Bold) },
                            onClick = {
                                showOverflowMenu = false
                                onMoreClick(song)
                            }
                        )
                    }
                }
            }

            // Centerpiece: Large Individual Artwork (5 Styles) OR Synchronized Lyrics View
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad),
                contentAlignment = Alignment.Center
            ) {
                val artworkScale = fpConfig.artworkScale.coerceIn(0.60f, 1.25f)
                val maxSquareSize = minOf(maxWidth, maxHeight) * 0.86f * artworkScale
                val artworkBorderWidth = fpConfig.artworkBorderDp.coerceIn(0, 14).dp
                val artCorner = (fpConfig.artworkCornerDp.coerceIn(0, 48) * if (isDesktopPane) paneScale else 1f)
                    .coerceAtLeast(0f).dp
                val glowElevation = if (isDesktopPane) (28.dp * paneScale).coerceIn(10.dp, 28.dp) else 28.dp
                val fallbackShadow = if (isDesktopPane) (8.dp * paneScale).coerceIn(4.dp, 8.dp) else 8.dp
                val parallaxOffsetState = rememberParallaxOffset(settings.enableParallaxEffect)

                val animatedGlowColor by rememberAnimatedArtworkGlowColor(
                    song = song,
                    fallbackAccent = accent
                )
                val isDarkTheme = mikaColors.isDark
                val glowShadowOpacity = if (isDarkTheme) 0.56f else 0.28f
                val borderColor = lerp(accent, fgPrimary, 0.35f)
                val artworkBorderBrush = remember(isDarkTheme) {
                    Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = if (isDarkTheme) 0.35f else 0.40f),
                        0.50f to Color.White.copy(alpha = if (isDarkTheme) 0.11f else 0.12f),
                        1.0f to if (isDarkTheme) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.04f)
                    )
                }

                val vinylRotationState: State<Float>? = if (fpConfig.vinylTurntableArtwork && !song.isVideoTrack() && playbackState.isPlaying && isAppForeground) {
                    val inf = rememberInfiniteTransition(label = "vinyl_turntable_spin")
                    inf.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 10000, easing = LinearEasing),
                            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
                        ),
                        label = "vinyl_angle"
                    )
                } else null

                if (showLyricsMode) {
                    LyricsPanelContainer(
                        lyrics = lyrics,
                        progressFlow = progressFlow,
                        accentColor = accent,
                        fgPrimary = fgPrimary,
                        fgSecondary = fgSecondary,
                        onSeekTo = onSeekTo,
                        onImportLyrics = onImportLyrics,
                        onOpenFullLyrics = onOpenFullLyrics,
                        onCloseLyrics = { showLyricsMode = false },
                        lyricsViewConfig = settings.lyricsConfig.normalView,
                        modifier = Modifier
                            .size(maxSquareSize)
                            .aspectRatio(1f)
                    )
                } else {
                    var horizontalDrag by remember { mutableFloatStateOf(0f) }
                    LaunchedEffect(song.id) { horizontalDrag = 0f }
                    val animatedDragX by animateFloatAsState(
                        targetValue = horizontalDrag,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "full_player_artwork_drag"
                    )
                    val dragRotationDeg = (animatedDragX / 42f).coerceIn(-6f, 6f)
                    val dragScale = (1f - (abs(animatedDragX) / 960f)).coerceIn(0.86f, 1f)
                    val dragAlpha = (1f - (abs(animatedDragX) / 560f)).coerceIn(0.65f, 1f)
                    val containerMaxWidth = maxWidth
                    val containerMaxHeight = maxHeight

                    val isVinylMode = fpConfig.vinylTurntableArtwork && !song.isVideoTrack()
                    val videoRatioForGlow = playbackVideoAspectRatio.coerceIn(0.45f, 2.4f)
                    val videoAvailW = containerMaxWidth * 0.92f * artworkScale
                    val videoAvailH = containerMaxHeight * 0.92f * artworkScale
                    val (videoGlowW, videoGlowH) = if (videoAvailW / videoRatioForGlow <= videoAvailH) {
                        videoAvailW.coerceAtLeast(1.dp) to (videoAvailW / videoRatioForGlow).coerceAtLeast(1.dp)
                    } else {
                        (videoAvailH * videoRatioForGlow).coerceAtLeast(1.dp) to videoAvailH.coerceAtLeast(1.dp)
                    }
                    val videoGlowCorner = (minOf(videoGlowW, videoGlowH) * 0.10f).coerceAtLeast(6.dp)
                    var actualRatioGlowSize by remember(song.id) {
                        mutableStateOf<Triple<Dp, Dp, Dp>?>(null)
                    }
                    val glowWidth: Dp
                    val glowHeight: Dp
                    val glowCornerRadius: Dp
                    when {
                        song.isVideoTrack() -> {
                            glowWidth = videoGlowW
                            glowHeight = videoGlowH
                            glowCornerRadius = videoGlowCorner
                        }
                        isVinylMode -> {
                            glowWidth = maxSquareSize
                            glowHeight = maxSquareSize
                            glowCornerRadius = maxSquareSize / 2
                        }
                        settings.showActualArtworkRatio && actualRatioGlowSize != null -> {
                            val measured = actualRatioGlowSize!!
                            glowWidth = measured.first
                            glowHeight = measured.second
                            glowCornerRadius = measured.third
                        }
                        else -> {
                            glowWidth = maxSquareSize
                            glowHeight = maxSquareSize
                            glowCornerRadius = artCorner
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        ArtworkGlowAndBackdrop(
                            glowColor = animatedGlowColor,
                            isDark = isDarkTheme,
                            enableReactivePulse = settings.enableGlowEffect,
                            isPlaying = playbackState.isPlaying && isAppForeground,
                            glowWidth = glowWidth,
                            glowHeight = glowHeight,
                            glowCornerRadius = glowCornerRadius,
                            isCircle = isVinylMode
                        )

                        val queueSize = playbackState.queue.size
                        val curIdx = playbackState.currentIndex
                        val prevSongForSwipe = if (queueSize > 1 && curIdx in 0 until queueSize) {
                            playbackState.queue.getOrNull(if (curIdx > 0) curIdx - 1 else queueSize - 1)
                        } else null
                        val nextSongForSwipe = if (queueSize > 1 && curIdx in 0 until queueSize) {
                            playbackState.queue.getOrNull(if (curIdx < queueSize - 1) curIdx + 1 else 0)
                        } else null
                        val peekSong = when {
                            animatedDragX < -4f -> nextSongForSwipe
                            animatedDragX > 4f -> prevSongForSwipe
                            else -> null
                        }
                        if (peekSong != null && peekSong.id != song.id && settings.playerArtworkSwipeAction != ArtworkGestureAction.NONE) {
                            val dragFrac = (abs(animatedDragX) / 220f).coerceIn(0f, 1f)
                            val peekDirection = if (animatedDragX < 0f) 1f else -1f
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(maxSquareSize)
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        val fullShift = size.width * 0.92f
                                        translationX = peekDirection * fullShift * (1f - dragFrac * 0.92f)
                                        val s = 0.84f + 0.16f * dragFrac
                                        scaleX = s
                                        scaleY = s
                                        alpha = (dragFrac * 1.15f).coerceIn(0f, 0.96f)
                                    }
                                    .clip(RoundedCornerShape(artCorner))
                            ) {
                                TrackArtwork(
                                    song = peekSong,
                                    cornerRadius = artCorner,
                                    crossfade = false,
                                    bitmapSizePx = 512,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = song,
                            contentKey = { it.id },
                            transitionSpec = {
                                val dir = if (swipeTransitionDirection > 0) 1 else -1
                                val enterAnim = slideInHorizontally(
                                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                                    initialOffsetX = { fullWidth ->
                                        if (dir < 0) (fullWidth * 0.78f).toInt() else -(fullWidth * 0.78f).toInt()
                                    }
                                ) + fadeIn(animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)) +
                                    scaleIn(
                                        initialScale = 0.76f,
                                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                                    )
                                val exitAnim = slideOutHorizontally(
                                    animationSpec = tween(durationMillis = 290, easing = FastOutSlowInEasing),
                                    targetOffsetX = { fullWidth ->
                                        if (dir < 0) -(fullWidth * 0.78f).toInt() else (fullWidth * 0.78f).toInt()
                                    }
                                ) + fadeOut(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
                                    scaleOut(
                                        targetScale = 0.74f,
                                        animationSpec = tween(durationMillis = 290, easing = FastOutSlowInEasing)
                                    )
                                (enterAnim togetherWith exitAnim) using SizeTransform(clip = false)
                            },
                            label = "full_player_artwork"
                        ) { activeSong ->
                            if (fpConfig.vinylTurntableArtwork && !activeSong.isVideoTrack()) {
                                // Vinyl Turntable Artwork
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(maxSquareSize)
                                        .aspectRatio(1f)
                                        .graphicsLayer {
                                            val parallaxOffset = parallaxOffsetState.value
                                            translationX = parallaxOffset.x + animatedDragX
                                            translationY = parallaxOffset.y
                                            scaleX = dragScale
                                            scaleY = dragScale
                                            rotationZ = dragRotationDeg
                                            alpha = dragAlpha
                                        }
                                        .pointerInput(activeSong.id, settings.playerArtworkSwipeAction) {
                                            if (settings.playerArtworkSwipeAction != ArtworkGestureAction.NONE) {
                                                detectHorizontalDragGestures(
                                                    onDragEnd = {
                                                        if (abs(horizontalDrag) > 84f) {
                                                            executeArtworkGesture(
                                                                settings.playerArtworkSwipeAction,
                                                                activeSong,
                                                                swipeDirection = if (horizontalDrag < 0f) -1 else 1
                                                            )
                                                        }
                                                        horizontalDrag = 0f
                                                    },
                                                    onDragCancel = { horizontalDrag = 0f },
                                                    onHorizontalDrag = { _, dragAmount ->
                                                        horizontalDrag = (horizontalDrag + dragAmount).coerceIn(-220f, 220f)
                                                    }
                                                )
                                            }
                                        }
                                        .pointerInput(
                                            activeSong.id,
                                            settings.playerArtworkTapAction,
                                            settings.playerArtworkDoubleTapAction,
                                            settings.playerArtworkLongPressAction
                                        ) {
                                            detectTapGestures(
                                                onDoubleTap = if (settings.playerArtworkDoubleTapAction != ArtworkGestureAction.NONE) {
                                                    { executeArtworkGesture(settings.playerArtworkDoubleTapAction, activeSong) }
                                                } else null,
                                                onTap = { executeArtworkGesture(settings.playerArtworkTapAction, activeSong) },
                                                onLongPress = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    executeArtworkGesture(settings.playerArtworkLongPressAction, activeSong)
                                                }
                                            )
                                        }
                                        .testTag("full_player_artwork")
                                ) {
                                    // Outer Vinyl Record Disc with grooves
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { rotationZ = vinylRotationState?.value ?: 0f }
                                    ) {
                                        val r = size.minDimension / 2f
                                        drawCircle(color = Color(0xFF14161D), radius = r)
                                        for (ring in 1..6) {
                                            val ringRadius = r * (0.58f + ring * 0.06f)
                                            drawCircle(
                                                color = Color.White.copy(alpha = 0.07f),
                                                radius = ringRadius,
                                                style = Stroke(width = 1.dp.toPx())
                                            )
                                        }
                                        drawCircle(
                                            color = borderColor.copy(alpha = 0.7f),
                                            radius = r - 2.dp.toPx(),
                                            style = Stroke(width = 3.dp.toPx())
                                        )
                                    }
                                    // Inner Label Art
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(maxSquareSize * 0.56f)
                                            .clip(CircleShape)
                                            .border(3.dp, accent.copy(alpha = 0.8f), CircleShape)
                                            .graphicsLayer { rotationZ = vinylRotationState?.value ?: 0f }
                                    ) {
                                        TrackArtwork(
                                            song = activeSong,
                                            cornerRadius = 200.dp,
                                            crossfade = true,
                                            bitmapSizePx = 512,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(if (isDesktopPane) (20.dp * paneScale).coerceIn(10.dp, 20.dp) else 20.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF0A0C10))
                                                .border(2.dp, fgPrimary.copy(alpha = 0.75f), CircleShape)
                                        )
                                    }
                                }
                            } else if (activeSong.isVideoTrack()) {
                                val safeRatio = playbackVideoAspectRatio.coerceIn(0.45f, 2.4f)
                                val availW = containerMaxWidth * 0.92f * artworkScale
                                val availH = containerMaxHeight * 0.92f * artworkScale
                                val (fitW, fitH) = if (availW / safeRatio <= availH) {
                                    availW.coerceAtLeast(1.dp) to (availW / safeRatio).coerceAtLeast(1.dp)
                                } else {
                                    (availH * safeRatio).coerceAtLeast(1.dp) to availH.coerceAtLeast(1.dp)
                                }
                                val videoCorner = (minOf(fitW, fitH) * 0.10f).coerceAtLeast(6.dp)
                                val videoShape = RoundedCornerShape(videoCorner)

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = fitW, height = fitH)
                                        .graphicsLayer {
                                            val parallaxOffset = parallaxOffsetState.value
                                            translationX = parallaxOffset.x + animatedDragX
                                            translationY = parallaxOffset.y
                                            scaleX = dragScale
                                            scaleY = dragScale
                                            rotationZ = dragRotationDeg
                                            alpha = dragAlpha
                                        }
                                        .then(
                                            artworkGlowShadowModifier(
                                                shape = videoShape,
                                                glowElevation = glowElevation,
                                                fallbackShadow = fallbackShadow,
                                                glowColor = animatedGlowColor,
                                                glowAlpha = glowShadowOpacity
                                            )
                                        )
                                        .clip(videoShape)
                                        .then(
                                            if (artworkBorderWidth > 0.dp) {
                                                Modifier.border(artworkBorderWidth, artworkBorderBrush, videoShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .pointerInput(activeSong.id, settings.playerArtworkSwipeAction) {
                                            if (settings.playerArtworkSwipeAction != ArtworkGestureAction.NONE) {
                                                detectHorizontalDragGestures(
                                                    onDragEnd = {
                                                        if (abs(horizontalDrag) > 84f) {
                                                            executeArtworkGesture(
                                                                settings.playerArtworkSwipeAction,
                                                                activeSong,
                                                                swipeDirection = if (horizontalDrag < 0f) -1 else 1
                                                            )
                                                        }
                                                        horizontalDrag = 0f
                                                    },
                                                    onDragCancel = { horizontalDrag = 0f },
                                                    onHorizontalDrag = { _, dragAmount ->
                                                        horizontalDrag = (horizontalDrag + dragAmount).coerceIn(-220f, 220f)
                                                    }
                                                )
                                            }
                                        }
                                        .pointerInput(
                                            activeSong.id,
                                            settings.playerArtworkTapAction,
                                            settings.playerArtworkLongPressAction
                                        ) {
                                            detectTapGestures(
                                                onDoubleTap = { onExpandVideoPlayer(activeSong) },
                                                onTap = { executeArtworkGesture(settings.playerArtworkTapAction, activeSong) },
                                                onLongPress = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    executeArtworkGesture(settings.playerArtworkLongPressAction, activeSong)
                                                }
                                            )
                                        }
                                        .testTag("full_player_video_surface")
                                ) {
                                    if (!isDesktopPane || attachVideoSurfaceWhenDesktopPane) {
                                        androidx.compose.runtime.key(activeSong.id, isDesktopPane) {
                                            AndroidView(
                                                factory = { ctx ->
                                                    SurfaceView(ctx).apply {
                                                        holder.setKeepScreenOn(true)
                                                        onAttachVideoSurface(this)
                                                    }
                                                },
                                                update = { sv ->
                                                    sv.holder.setKeepScreenOn(true)
                                                },
                                                onRelease = { sv ->
                                                    sv.holder.setKeepScreenOn(false)
                                                    onDetachVideoSurface(sv)
                                                },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    } else {
                                        TrackArtwork(
                                            song = activeSong,
                                            cornerRadius = videoCorner,
                                            crossfade = false,
                                            bitmapSizePx = 640,
                                            preserveAspectRatio = true,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(if (isDesktopPane) 4.dp else 6.dp)
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable { onExpandVideoPlayer(activeSong) }
                                            .semantics { contentDescription = "Open video player" }
                                            .testTag("full_player_expand_video_btn")
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.56f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                            modifier = Modifier.size(if (isDesktopPane) 30.dp else 34.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = MikaIcons.Fullscreen,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(if (isDesktopPane) 16.dp else 18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                val useActualRatio = settings.showActualArtworkRatio
                                if (useActualRatio) {
                                    val context = LocalContext.current
                                    val safeArtScale = artworkScale.coerceIn(0.4f, 1.8f)
                                    val trackKey = remember(
                                        activeSong.id,
                                        activeSong.filePath,
                                        activeSong.contentUri,
                                        activeSong.trackKey
                                    ) { activeSong.resolvedTrackKey() }
                                    val imageRequest = remember(
                                        activeSong.id,
                                        trackKey,
                                        activeSong.dateModifiedSec,
                                        activeSong.tagRevision,
                                        activeSong.artworkExtracted,
                                        activeSong.hasArtwork
                                    ) {
                                        ArtworkManager.buildSongArtworkRequest(
                                            context = context,
                                            song = activeSong,
                                            targetDim = PerTrackArtworkCache.FULL_MAX_DIM_PX,
                                            groupByAlbum = false,
                                            crossfade = true
                                        )
                                    }
                                    val painter = rememberAsyncImagePainter(model = imageRequest)
                                    val isPainterReady = painter.state is AsyncImagePainter.State.Success
                                    val intrinsic = painter.intrinsicSize
                                    val ratio = if (isPainterReady &&
                                        intrinsic.width.isFinite() &&
                                        intrinsic.height.isFinite() &&
                                        intrinsic.width > 1f &&
                                        intrinsic.height > 1f
                                    ) {
                                        (intrinsic.width / intrinsic.height).coerceIn(0.4f, 2.5f)
                                    } else {
                                        1f
                                    }
                                    val availW = (containerMaxWidth * 0.90f * safeArtScale).coerceAtLeast(1.dp)
                                    val availH = (containerMaxHeight * 0.90f * safeArtScale).coerceAtLeast(1.dp)
                                    val (fitW, fitH) = if (availW / ratio <= availH) {
                                        availW.coerceAtLeast(1.dp) to (availW / ratio).coerceAtLeast(1.dp)
                                    } else {
                                        (availH * ratio).coerceAtLeast(1.dp) to availH.coerceAtLeast(1.dp)
                                    }
                                    val maxAllowedCorner = (minOf(fitW, fitH) * 0.45f).coerceAtLeast(0.dp)
                                    val adaptiveCorner = fpConfig.artworkCornerDp.coerceIn(0, 48).dp.coerceAtMost(maxAllowedCorner)
                                    val fittedShape = RoundedCornerShape(adaptiveCorner)
                                    LaunchedEffect(activeSong.id, song.id, fitW, fitH, adaptiveCorner) {
                                        if (activeSong.id == song.id) {
                                            actualRatioGlowSize = Triple(fitW, fitH, adaptiveCorner)
                                        }
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(width = fitW, height = fitH)
                                            .graphicsLayer {
                                                val parallaxOffset = parallaxOffsetState.value
                                                translationX = parallaxOffset.x + animatedDragX
                                                translationY = parallaxOffset.y
                                                scaleX = dragScale
                                                scaleY = dragScale
                                                rotationZ = dragRotationDeg
                                                alpha = dragAlpha
                                            }
                                            .then(
                                                artworkGlowShadowModifier(
                                                    shape = fittedShape,
                                                    glowElevation = glowElevation,
                                                    fallbackShadow = fallbackShadow,
                                                    glowColor = animatedGlowColor,
                                                    glowAlpha = glowShadowOpacity
                                                )
                                            )
                                            .clip(fittedShape)
                                            .then(
                                                if (artworkBorderWidth > 0.dp) {
                                                    Modifier.border(artworkBorderWidth, artworkBorderBrush, fittedShape)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .pointerInput(activeSong.id, settings.playerArtworkSwipeAction) {
                                                if (settings.playerArtworkSwipeAction != ArtworkGestureAction.NONE) {
                                                    detectHorizontalDragGestures(
                                                        onDragEnd = {
                                                            if (abs(horizontalDrag) > 84f) {
                                                                executeArtworkGesture(
                                                                    settings.playerArtworkSwipeAction,
                                                                    activeSong,
                                                                    swipeDirection = if (horizontalDrag < 0f) -1 else 1
                                                                )
                                                            }
                                                            horizontalDrag = 0f
                                                        },
                                                        onDragCancel = { horizontalDrag = 0f },
                                                        onHorizontalDrag = { _, dragAmount ->
                                                            horizontalDrag = (horizontalDrag + dragAmount).coerceIn(-220f, 220f)
                                                        }
                                                    )
                                                }
                                            }
                                            .pointerInput(
                                                activeSong.id,
                                                settings.playerArtworkTapAction,
                                                settings.playerArtworkDoubleTapAction,
                                                settings.playerArtworkLongPressAction
                                            ) {
                                                detectTapGestures(
                                                    onDoubleTap = if (settings.playerArtworkDoubleTapAction != ArtworkGestureAction.NONE) {
                                                        { executeArtworkGesture(settings.playerArtworkDoubleTapAction, activeSong) }
                                                    } else null,
                                                    onTap = {
                                                        executeArtworkGesture(settings.playerArtworkTapAction, activeSong)
                                                    },
                                                    onLongPress = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        executeArtworkGesture(settings.playerArtworkLongPressAction, activeSong)
                                                    }
                                                )
                                            }
                                            .testTag("full_player_artwork")
                                    ) {
                                        if (!isPainterReady) {
                                            TrackArtwork(
                                                song = activeSong,
                                                cornerRadius = adaptiveCorner,
                                                crossfade = false,
                                                bitmapSizePx = 640,
                                                preserveAspectRatio = true,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Image(
                                            painter = painter,
                                            contentDescription = "${activeSong.title} artwork",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(maxSquareSize)
                                            .aspectRatio(1f)
                                            .graphicsLayer {
                                                val parallaxOffset = parallaxOffsetState.value
                                                translationX = parallaxOffset.x + animatedDragX
                                                translationY = parallaxOffset.y
                                                scaleX = dragScale
                                                scaleY = dragScale
                                                rotationZ = dragRotationDeg
                                                alpha = dragAlpha
                                            }
                                            .then(
                                                artworkGlowShadowModifier(
                                                    shape = RoundedCornerShape(artCorner),
                                                    glowElevation = glowElevation,
                                                    fallbackShadow = fallbackShadow,
                                                    glowColor = animatedGlowColor,
                                                    glowAlpha = glowShadowOpacity
                                                )
                                            )
                                            .clip(RoundedCornerShape(artCorner))
                                            .then(
                                                if (artworkBorderWidth > 0.dp) {
                                                    Modifier.border(artworkBorderWidth, artworkBorderBrush, RoundedCornerShape(artCorner))
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .pointerInput(activeSong.id, settings.playerArtworkSwipeAction) {
                                                if (settings.playerArtworkSwipeAction != ArtworkGestureAction.NONE) {
                                                    detectHorizontalDragGestures(
                                                        onDragEnd = {
                                                            if (abs(horizontalDrag) > 84f) {
                                                                executeArtworkGesture(
                                                                    settings.playerArtworkSwipeAction,
                                                                    activeSong,
                                                                    swipeDirection = if (horizontalDrag < 0f) -1 else 1
                                                                )
                                                            }
                                                            horizontalDrag = 0f
                                                        },
                                                        onDragCancel = { horizontalDrag = 0f },
                                                        onHorizontalDrag = { _, dragAmount ->
                                                            horizontalDrag = (horizontalDrag + dragAmount).coerceIn(-220f, 220f)
                                                        }
                                                    )
                                                }
                                            }
                                            .pointerInput(
                                                activeSong.id,
                                                settings.playerArtworkTapAction,
                                                settings.playerArtworkDoubleTapAction,
                                                settings.playerArtworkLongPressAction
                                            ) {
                                                detectTapGestures(
                                                    onDoubleTap = if (settings.playerArtworkDoubleTapAction != ArtworkGestureAction.NONE) {
                                                        { executeArtworkGesture(settings.playerArtworkDoubleTapAction, activeSong) }
                                                    } else null,
                                                    onTap = {
                                                        executeArtworkGesture(settings.playerArtworkTapAction, activeSong)
                                                    },
                                                    onLongPress = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        executeArtworkGesture(settings.playerArtworkLongPressAction, activeSong)
                                                    }
                                                )
                                            }
                                            .testTag("full_player_artwork")
                                    ) {
                                        TrackArtwork(
                                            song = activeSong,
                                            cornerRadius = artCorner,
                                            crossfade = true,
                                            bitmapSizePx = 640,
                                            preserveAspectRatio = false,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (isDesktopPane) (10.dp * heightScale).coerceIn(4.dp, 10.dp) else 10.dp))

            // Title & Artist Metadata Row
            val alignCenter = fpConfig.centerMetadata
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad),
                horizontalAlignment = if (alignCenter) Alignment.CenterHorizontally else Alignment.Start
            ) {
                Text(
                    text = song.title,
                    style = if (isDesktopPane) {
                        MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = (22f * paneScale).coerceIn(14f, 22f).sp,
                            lineHeight = (27f * paneScale).coerceIn(18f, 27f).sp
                        )
                    } else {
                        MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    },
                    color = fgPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (alignCenter) TextAlign.Center else TextAlign.Start
                )
                Spacer(Modifier.height(if (isDesktopPane) 2.dp else 3.dp))
                Text(
                    text = if (song.isLiveStream) {
                        liveStreamMetadata?.takeIf { it.isNotBlank() }
                            ?: Formatters.formatArtistAndAlbum(song.artist, song.album)
                    } else {
                        Formatters.formatArtistAndAlbum(song.artist, song.album)
                    },
                    style = if (isDesktopPane) {
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = (14f * paneScale).coerceIn(11f, 14f).sp,
                            lineHeight = (18f * paneScale).coerceIn(13f, 18f).sp
                        )
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = fgSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (alignCenter) TextAlign.Center else TextAlign.Start
                )
            }

            if (fpConfig.showQuickActionsRow) {
                Spacer(Modifier.height(if (compactVertical) 2.dp else if (isDesktopPane) (16.dp * heightScale).coerceIn(4.dp, 14.dp) else 16.dp))

                // 5-Icon Quick Action Row: Mood & Rate > Sleep Timer > Play Mode > Speed controller > Like button
                val hasMarks = song.rating > 0 || song.mood.isNotBlank()
                val quickIconSize = mikaScaledIcon(
                    if (isDesktopPane) (24.dp * paneScale).coerceIn(17.dp, 24.dp) else 24.dp
                )
                val quickHeartSize = mikaScaledIcon(
                    if (isDesktopPane) (26.dp * paneScale).coerceIn(18.dp, 26.dp) else 26.dp
                )
                val quickActionItemModifier: (String) -> Modifier = { tag ->
                    if (isDesktopPane) {
                        Modifier
                            .weight(1f)
                            .heightIn(min = desktopMinRowHeight)
                            .testTag(tag)
                    } else {
                        Modifier
                            .size(48.dp)
                            .testTag(tag)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = quickActionPad)
                        .testTag("full_player_quick_actions"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MikaTooltipIconButton(
                        description = "Mood and rate",
                        onClick = { onRateAndMood(song) },
                        modifier = quickActionItemModifier("full_player_quick_mood")
                    ) {
                        Icon(
                            imageVector = if (song.rating > 0) MikaIcons.StarFilled else MikaIcons.Mood,
                            contentDescription = "Mood and rate",
                            tint = if (hasMarks) accent else fgSecondary,
                            modifier = Modifier.size(quickIconSize)
                        )
                    }

                    MikaTooltipIconButton(
                        description = if (sleepTimerState.isActive) "Sleep timer (Active)" else "Sleep timer",
                        onClick = onOpenSleepTimer,
                        modifier = quickActionItemModifier("full_player_quick_sleep_timer")
                    ) {
                        Icon(
                            imageVector = MikaIcons.SleepTimer,
                            contentDescription = if (sleepTimerState.isActive) "Sleep timer active" else "Sleep timer",
                            tint = if (sleepTimerState.isActive) accent else fgSecondary,
                            modifier = Modifier.size(quickIconSize)
                        )
                    }

                    if (fpConfig.showShuffleRepeat) {
                        val currentPlayMode = playbackState.resolvedPlayMode()
                        val playModeDesc = if (playbackState.remainingTrackRepeats > 0) {
                            "Play mode: Repeat ${playbackState.remainingTrackRepeats} more"
                        } else {
                            "Play mode: ${currentPlayMode.label}"
                        }
                        val playModeTint = if (currentPlayMode == PlayMode.STOP_ON_LAST_TRACK && playbackState.remainingTrackRepeats == 0) {
                            fgSecondary
                        } else {
                            accent
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = if (isDesktopPane) Modifier.weight(1f) else Modifier
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .then(
                                        if (isDesktopPane) {
                                            Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = desktopMinRowHeight)
                                        } else {
                                            Modifier.size(48.dp)
                                        }
                                    )
                                    .clip(CircleShape)
                                    .semantics { contentDescription = playModeDesc }
                                    .combinedClickable(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val nextMode = if (onCyclePlayMode != null) {
                                                onCyclePlayMode()
                                            } else {
                                                val candidate = currentPlayMode.next()
                                                when (candidate) {
                                                    PlayMode.STOP_ON_LAST_TRACK -> onSetRepeatStopOnLastTrack()
                                                    PlayMode.REPEAT_ALL_QUEUE -> onSetRepeatAllQueue(false)
                                                    PlayMode.REPEAT_ALL_SHUFFLE -> onSetRepeatAllQueue(true)
                                                    PlayMode.REPEAT_CURRENT_TRACK -> onSetRepeatCurrentTrack()
                                                }
                                                candidate
                                            }
                                            activePlayModeToast?.cancel()
                                            activePlayModeToast = Toast.makeText(
                                                context,
                                                nextMode.label,
                                                Toast.LENGTH_SHORT
                                            ).apply { show() }
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            repeatMoreCount = maxOf(1, playbackState.remainingTrackRepeats)
                                            showRepeatPopup = true
                                        }
                                    )
                                    .testTag("full_player_play_mode")
                            ) {
                                when {
                                    playbackState.remainingTrackRepeats > 0 || currentPlayMode == PlayMode.REPEAT_CURRENT_TRACK -> {
                                        Icon(
                                            imageVector = MikaIcons.RepeatOne,
                                            contentDescription = playModeDesc,
                                            tint = playModeTint,
                                            modifier = Modifier.size(quickIconSize)
                                        )
                                    }
                                    currentPlayMode == PlayMode.REPEAT_ALL_SHUFFLE -> {
                                        Icon(
                                            imageVector = MikaIcons.Shuffle,
                                            contentDescription = playModeDesc,
                                            tint = playModeTint,
                                            modifier = Modifier.size(quickIconSize)
                                        )
                                    }
                                    currentPlayMode == PlayMode.REPEAT_ALL_QUEUE -> {
                                        Icon(
                                            imageVector = MikaIcons.Repeat,
                                            contentDescription = playModeDesc,
                                            tint = playModeTint,
                                            modifier = Modifier.size(quickIconSize)
                                        )
                                    }
                                    else -> {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = MikaIcons.Repeat,
                                                contentDescription = playModeDesc,
                                                tint = playModeTint,
                                                modifier = Modifier.size(quickIconSize)
                                            )
                                            Icon(
                                                imageVector = MikaIcons.Remove,
                                                contentDescription = null,
                                                tint = playModeTint,
                                                modifier = Modifier
                                                    .size(if (isDesktopPane) (10.dp * paneScale).coerceIn(7.dp, 10.dp) else 10.dp)
                                                    .align(Alignment.Center)
                                            )
                                        }
                                    }
                                }
                                if (playbackState.remainingTrackRepeats > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = accent,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 4.dp, end = 4.dp)
                                    ) {
                                        Text(
                                            text = "${playbackState.remainingTrackRepeats}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                        )
                                    }
                                }
                            }

                            MikaDropdownMenu(
                                expanded = showRepeatPopup,
                                onDismissRequest = { showRepeatPopup = false },
                                minWidth = 232.dp,
                                maxWidth = 268.dp,
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = PaddingValues(6.dp),
                                modifier = Modifier.testTag("repeat_popup_menu")
                            ) {
                                val itemTextColor = MaterialTheme.colorScheme.onSurface
                                val itemSubColor = MaterialTheme.colorScheme.onSurfaceVariant
                                val isStopLastActive = playbackState.repeatMode == RepeatMode.OFF &&
                                    !playbackState.shuffleEnabled &&
                                    playbackState.remainingTrackRepeats == 0
                                val isCurrentTrackActive = playbackState.repeatMode == RepeatMode.ONE &&
                                    playbackState.remainingTrackRepeats == 0
                                val isMoreTimesActive = playbackState.remainingTrackRepeats > 0
                                val isAllQueueActive = playbackState.repeatMode == RepeatMode.ALL &&
                                    !playbackState.shuffleEnabled &&
                                    playbackState.remainingTrackRepeats == 0
                                val isAllShuffleActive = playbackState.shuffleEnabled &&
                                    playbackState.repeatMode != RepeatMode.ONE &&
                                    playbackState.remainingTrackRepeats == 0

                                @Composable
                                fun RepeatCheck(selected: Boolean): (@Composable () -> Unit)? = if (selected) {
                                    {
                                        Icon(
                                            imageVector = MikaIcons.Check,
                                            contentDescription = "Selected",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null

                                MikaDropdownMenuItem(
                                    selected = isStopLastActive,
                                    leadingIcon = {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(18.dp)) {
                                            Icon(
                                                imageVector = MikaIcons.Repeat,
                                                contentDescription = null,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Icon(
                                                imageVector = MikaIcons.Remove,
                                                contentDescription = null,
                                                modifier = Modifier.size(7.dp)
                                            )
                                        }
                                    },
                                    text = {
                                        Text(
                                            text = "Stop on Last Track",
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    trailingIcon = RepeatCheck(isStopLastActive),
                                    onClick = {
                                        showRepeatPopup = false
                                        onSetRepeatStopOnLastTrack()
                                    },
                                    modifier = Modifier.testTag("repeat_option_stop_last")
                                )

                                MikaDropdownMenuItem(
                                    selected = isCurrentTrackActive,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = MikaIcons.RepeatOne,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = "Repeat Current Track",
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    trailingIcon = RepeatCheck(isCurrentTrackActive),
                                    onClick = {
                                        showRepeatPopup = false
                                        onSetRepeatCurrentTrack()
                                    },
                                    modifier = Modifier.testTag("repeat_option_current_track")
                                )

                                MikaDropdownDivider()

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isMoreTimesActive) accent.copy(alpha = 0.12f)
                                            else Color.Transparent
                                        )
                                        .padding(bottom = 2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    showRepeatPopup = false
                                                    onSetRepeatForMoreTimes(repeatMoreCount)
                                                }
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                                .testTag("repeat_option_more_times"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.Repeat,
                                                contentDescription = null,
                                                tint = if (isMoreTimesActive) accent else itemSubColor,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Text(
                                                text = "Repeat ${repeatMoreCount}×",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isMoreTimesActive) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (isMoreTimesActive) accent else itemTextColor,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        repeatMoreCount = (repeatMoreCount - 1).coerceAtLeast(1)
                                                    }
                                                    .testTag("repeat_more_decrement")
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = MikaIcons.Remove,
                                                            contentDescription = "Decrease repeat count",
                                                            tint = itemTextColor,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        repeatMoreCount = (repeatMoreCount + 1).coerceAtMost(99)
                                                    }
                                                    .testTag("repeat_more_increment")
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = MikaIcons.Add,
                                                            contentDescription = "Increase repeat count",
                                                            tint = itemTextColor,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                MikaDropdownDivider()

                                MikaDropdownMenuItem(
                                    selected = isAllQueueActive,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = MikaIcons.Repeat,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = "Repeat All Queue",
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    trailingIcon = RepeatCheck(isAllQueueActive),
                                    onClick = {
                                        showRepeatPopup = false
                                        onSetRepeatAllQueue(false)
                                    },
                                    modifier = Modifier.testTag("repeat_option_all_queue")
                                )

                                MikaDropdownMenuItem(
                                    selected = isAllShuffleActive,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = MikaIcons.Shuffle,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = "Repeat All (Shuffle)",
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    trailingIcon = RepeatCheck(isAllShuffleActive),
                                    onClick = {
                                        showRepeatPopup = false
                                        onSetRepeatAllQueue(true)
                                    },
                                    modifier = Modifier.testTag("repeat_option_all_shuffle")
                                )
                            }
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = quickActionItemModifier("full_player_quick_sound_control")
                    ) {
                        MikaIconTooltip(description = "Sound control (double-tap to reset)") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .combinedClickable(
                                        onClick = onOpenSoundControl,
                                        onDoubleClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            (onResetSoundControl ?: onResetEqualizer).invoke()
                                        }
                                    )
                            ) {
                                Icon(
                                    imageVector = MikaIcons.SoundControl,
                                    contentDescription = "Sound control",
                                    tint = if (isCustomSpeedOrPitch || isEqualizerEnabled) accent else fgSecondary,
                                    modifier = Modifier.size(quickIconSize)
                                )
                            }
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = if (isDesktopPane) Modifier.weight(1f) else Modifier
                    ) {
                        MikaIconTooltip(
                            description = if (isFavorite) {
                                "Remove favorite (hold for Mood & Rating)"
                            } else {
                                "Add favorite (hold for Mood & Rating)"
                            }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .then(
                                        if (isDesktopPane) {
                                            Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = desktopMinRowHeight)
                                        } else {
                                            Modifier.size(48.dp)
                                        }
                                    )
                                    .clip(CircleShape)
                                    .semantics {
                                        contentDescription = if (isFavorite) "Remove favorite" else "Add favorite"
                                    }
                                    .combinedClickable(
                                        onClick = { onToggleFavorite(song.id) },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onRateAndMood(song)
                                        }
                                    )
                                    .testTag("full_player_favorite")
                            ) {
                                MikaFavoriteHeartIcon(
                                    isFavorite = isFavorite,
                                    activeColor = accent,
                                    inactiveColor = fgSecondary,
                                    contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                                    modifier = Modifier.size(quickHeartSize)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(
                Modifier.height(
                    if (compactVertical) {
                        2.dp
                    } else if (isDesktopPane) {
                        (20.dp * heightScale).coerceIn(4.dp, 18.dp)
                    } else if (fpConfig.showQuickActionsRow) {
                        22.dp
                    } else {
                        20.dp
                    }
                )
            )

            val effectiveSeekBarStyle = when {
                settings.showActualWaveformSeekbar -> SeekBarStyle.REAL_WAVEFORM
                else -> settings.seekBarStyle
            }
            val compactSkipChips = isDesktopPane && paneMaxWidth < 290.dp
            if (song.isLiveStream) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compactVertical) 24.dp else 40.dp)
                        .padding(horizontal = if (isDesktopPane) (12.dp * widthScale).coerceIn(6.dp, 12.dp) else 16.dp)
                        .testTag("full_player_live_indicator"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = RadioBrokenIcons.Signal,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (playbackState.isPlaying) accent.copy(alpha = 0.72f)
                                else fgSecondary.copy(alpha = 0.30f)
                            )
                    )
                    Text(
                        text = if (playbackState.isPlaying) "Streaming" else "Paused",
                        style = MaterialTheme.typography.labelSmall,
                        color = fgSecondary
                    )
                }
            } else {
                // Thicker Rounded Seekbar / Waveform (slightly wider than surrounding rows)
                FullPlayerProgressSection(
                    trackKey = song.id,
                    progressFlow = progressFlow,
                    sliderDragFractionState = sliderDragFractionState,
                    seekBarStyle = effectiveSeekBarStyle,
                    isPlaying = playbackState.isPlaying,
                    trackWaveform = trackWaveform,
                    liveWaveformHistoryFlow = liveWaveformHistoryFlow,
                    waveformBarCount = if (isDesktopPane) (fpConfig.waveformBarCount * widthScale).toInt().coerceAtLeast(18) else fpConfig.waveformBarCount,
                    accentColor = accent,
                    secondaryColor = secondaryAccent,
                    fgPrimary = fgPrimary,
                    fgSecondary = fgSecondary,
                    onSeekTo = onSeekTo,
                    trackHeight = if (isDesktopPane) (8.dp * paneScale).coerceIn(5.dp, 8.dp) else 8.dp,
                    thumbRadius = if (isDesktopPane) (10.dp * paneScale).coerceIn(7.dp, 10.dp) else 10.dp,
                    touchHeight = if (compactVertical) 24.dp else if (isDesktopPane) 30.dp else 40.dp,
                    showCompactTimestamps = !compactVertical && (compactSkipChips || !fpConfig.showSkipChips),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isDesktopPane) (8.dp * widthScale).coerceIn(4.dp, 8.dp) else 8.dp)
                )
            }

            Spacer(Modifier.height(if (compactVertical) 2.dp else if (isDesktopPane) (20.dp * heightScale).coerceIn(4.dp, 18.dp) else 24.dp))

            // Primary Playback Controls Row (Duration Backward, Previous, Play/Pause, Next, Duration Forward)
            val ctrlScale = fpConfig.controlsScale.coerceIn(0.80f, 1.25f) * (if (isDesktopPane) paneScale else 1f)
            val showDurationChips = fpConfig.showSkipChips
            val prevNextSize = if (isDesktopPane) {
                (if (showDurationChips) 48f else 56f).let { (it * ctrlScale).coerceIn(36f, 64f).dp }
            } else if (showDurationChips) {
                (48f * ctrlScale).coerceIn(40f, 62f).dp
            } else {
                (56f * ctrlScale).coerceIn(46f, 70f).dp
            }
            val prevNextIconSize = if (showDurationChips) {
                mikaScaledIcon((30f * ctrlScale).coerceIn(if (isDesktopPane) 20f else 22f, 40f).dp)
            } else {
                mikaScaledIcon((36f * ctrlScale).coerceIn(if (isDesktopPane) 22f else 26f, 46f).dp)
            }
            val playButtonSize = if (isDesktopPane) {
                (if (showDurationChips) 64f else 72f).let { (it * ctrlScale).coerceIn(44f, 84f).dp }
            } else if (showDurationChips) {
                (64f * ctrlScale).coerceIn(50f, 84f).dp
            } else {
                (72f * ctrlScale).coerceIn(56f, 94f).dp
            }
            val playIconSize = if (showDurationChips) {
                mikaScaledIcon((34f * ctrlScale).coerceIn(if (isDesktopPane) 22f else 26f, 46f).dp)
            } else {
                mikaScaledIcon((38f * ctrlScale).coerceIn(if (isDesktopPane) 24f else 28f, 50f).dp)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad)
                    .testTag("full_player_transport_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (showDurationChips) {
                    Arrangement.spacedBy(2.dp)
                } else {
                    Arrangement.spacedBy((18f * ctrlScale).coerceIn(if (isDesktopPane) 8f else 12f, 26f).dp, Alignment.CenterHorizontally)
                }
            ) {
                if (showDurationChips) {
                    DurationSkipChip(
                        isForward = false,
                        skipIntervalSec = skipIntervalSec,
                        progressFlow = progressFlow,
                        sliderDragFractionState = sliderDragFractionState,
                        fgPrimary = fgPrimary,
                        fgSecondary = fgSecondary,
                        onSeekRelative = onSeekRelative,
                        onSeekRelativeHoldTick = onSeekRelativeHoldTick,
                        onFlushSeekPosition = onFlushSeekPosition,
                        compactIconOnly = compactSkipChips,
                        minTouchHeight = desktopMinRowHeight,
                        modifier = Modifier.weight(1f)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(prevNextSize)
                        .clip(CircleShape)
                        .semantics { contentDescription = "Previous track" }
                        .holdToRepeat(
                            repeatIntervalMs = PlaybackController.HOLD_REWIND_INTERVAL_MS,
                            onTap = {
                                swipeTransitionDirection = 1
                                onSkipPrevious()
                            },
                            onHoldStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBeginHoldRewind()
                            },
                            onRepeat = {
                                onStepHoldRewind(PlaybackController.HOLD_REWIND_STEP_MS)
                            },
                            onHoldEnd = onEndHoldRewind
                        )
                        .testTag("full_player_prev")
                ) {
                    Icon(
                        imageVector = transportIcons.previous,
                        contentDescription = null,
                        tint = fgPrimary,
                        modifier = Modifier.size(prevNextIconSize)
                    )
                }

                MikaIconTooltip(description = if (playbackState.isPlaying) "Pause" else "Play") {
                    val haloSize = playButtonSize + if (isDesktopPane) 28.dp else 36.dp
                    val haloAlpha by animateFloatAsState(
                        targetValue = if (playbackState.isPlaying) 0.56f else 0.30f,
                        animationSpec = tween(durationMillis = 360),
                        label = "play_halo_alpha"
                    )
                    val waveMorph by animateFloatAsState(
                        targetValue = if (playbackState.isPlaying) 1f else 0f,
                        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                        label = "play_halo_wave_morph"
                    )
                    val waveRotation = if (playbackState.isPlaying || waveMorph > 0.01f) {
                        val infiniteTransition = rememberInfiniteTransition(label = "play_halo_spin")
                        val angle by infiniteTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 360f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 12000, easing = LinearEasing)
                            ),
                            label = "play_halo_rotation"
                        )
                        angle
                    } else {
                        0f
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(haloSize)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .scale(playButtonScale)
                                .graphicsLayer { rotationZ = waveRotation }
                        ) {
                            val outerR = size.minDimension / 2f
                            val lobes = 10
                            val waveAmp = outerR * 0.085f * waveMorph
                            val baseR = outerR - waveAmp
                            val path = Path()
                            val steps = 120
                            for (i in 0..steps) {
                                val theta = (i.toDouble() / steps.toDouble()) * (2.0 * kotlin.math.PI)
                                val r = baseR + waveAmp * kotlin.math.cos(lobes * theta).toFloat()
                                val x = center.x + r * kotlin.math.cos(theta).toFloat()
                                val y = center.y + r * kotlin.math.sin(theta).toFloat()
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            path.close()
                            drawPath(
                                path = path,
                                brush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0.0f to accent.copy(alpha = haloAlpha),
                                        0.52f to accent.copy(alpha = haloAlpha * 0.68f),
                                        0.84f to accent.copy(alpha = haloAlpha * 0.28f),
                                        1.0f to Color.Transparent
                                    ),
                                    center = center,
                                    radius = outerR
                                )
                            )
                            if (waveMorph > 0.02f) {
                                val ringR = (playButtonSize.toPx() / 2f) + (outerR - playButtonSize.toPx() / 2f) * 0.42f
                                val ringAmp = (outerR * 0.06f) * waveMorph
                                val ringPath = Path()
                                for (i in 0..steps) {
                                    val theta = (i.toDouble() / steps.toDouble()) * (2.0 * kotlin.math.PI)
                                    val r = ringR + ringAmp * kotlin.math.cos(lobes * theta).toFloat()
                                    val x = center.x + r * kotlin.math.cos(theta).toFloat()
                                    val y = center.y + r * kotlin.math.sin(theta).toFloat()
                                    if (i == 0) ringPath.moveTo(x, y) else ringPath.lineTo(x, y)
                                }
                                ringPath.close()
                                drawPath(
                                    path = ringPath,
                                    color = accent.copy(alpha = 0.55f * waveMorph),
                                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
                        Surface(
                            onClick = onTogglePlayPause,
                            shape = CircleShape,
                            color = accent,
                            shadowElevation = if (isDesktopPane) 6.dp else 12.dp,
                            modifier = Modifier
                                .size(playButtonSize)
                                .scale(playButtonScale)
                                .testTag("full_player_play_pause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) transportIcons.pause else transportIcons.play,
                                    contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(playIconSize)
                                )
                            }
                        }
                        if (playbackState.isBuffering && song.isLiveStream) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = fgPrimary,
                                trackColor = fgPrimary.copy(alpha = 0.18f),
                                strokeWidth = 3.dp,
                                modifier = Modifier
                                    .size(playButtonSize + 10.dp)
                                    .testTag("full_player_radio_buffering_ring")
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(prevNextSize)
                        .clip(CircleShape)
                        .semantics { contentDescription = "Next track" }
                        .holdToRepeat(
                            repeatIntervalMs = 200L,
                            onTap = {
                                swipeTransitionDirection = -1
                                onSkipNext()
                            },
                            onHoldStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBeginHoldFastForward()
                            },
                            onRepeat = {},
                            onHoldEnd = onEndHoldFastForward
                        )
                        .testTag("full_player_next")
                ) {
                    Icon(
                        imageVector = transportIcons.next,
                        contentDescription = null,
                        tint = fgPrimary,
                        modifier = Modifier.size(prevNextIconSize)
                    )
                }

                if (showDurationChips) {
                    DurationSkipChip(
                        isForward = true,
                        skipIntervalSec = skipIntervalSec,
                        progressFlow = progressFlow,
                        sliderDragFractionState = sliderDragFractionState,
                        fgPrimary = fgPrimary,
                        fgSecondary = fgSecondary,
                        onSeekRelative = onSeekRelative,
                        onSeekRelativeHoldTick = onSeekRelativeHoldTick,
                        onFlushSeekPosition = onFlushSeekPosition,
                        compactIconOnly = compactSkipChips,
                        minTouchHeight = desktopMinRowHeight,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Bottom Utility Bar with frosted rounded dock
            if (fpConfig.showBottomUtilityBar) {
                Spacer(Modifier.height(if (compactVertical) 10.dp else if (isDesktopPane) (26.dp * heightScale).coerceIn(10.dp, 26.dp) else 34.dp))

                val utilityBtnWidth = if (isDesktopPane) (48.dp * paneScale).coerceIn(36.dp, 48.dp) else 48.dp
                val utilityIconSize = mikaScaledIcon(
                    if (isDesktopPane) (23.dp * paneScale).coerceIn(17.dp, 23.dp) else 23.dp
                )
                val pillHeight = if (isDesktopPane) (42.dp * paneScale).coerceIn(30.dp, 40.dp) else 44.dp
                // Full-width dock flush with the screen edges, only top corners softly rounded (phone + desktop pane).
                val dockShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
                val dockBottomInset = if (isDesktopPane) {
                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                } else {
                    Modifier.navigationBarsPadding()
                }
                val dockColor = if (mikaColors.isDark) {
                    Color.White.copy(alpha = 0.08f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.80f)
                }
                val dockBorderColor = if (mikaColors.isDark) {
                    Color.White.copy(alpha = 0.12f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                }

                Surface(
                    shape = dockShape,
                    color = dockColor,
                    border = BorderStroke(1.dp, dockBorderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("full_player_bottom_utility_dock")
                ) {
                    Row(
                        modifier = Modifier
                            .then(dockBottomInset)
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isDesktopPane) (12.dp * widthScale).coerceIn(8.dp, 14.dp) else 20.dp,
                                vertical = if (compactVertical) 3.dp else if (isDesktopPane) 9.dp else 14.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isDesktopPane) (6.dp * widthScale).coerceIn(2.dp, 8.dp) else 6.dp)
                    ) {
                        MikaTooltipIconButton(
                            description = "Playing queue",
                            onClick = onOpenQueue,
                            modifier = Modifier
                                .widthIn(min = utilityBtnWidth)
                                .heightIn(min = desktopMinRowHeight)
                                .testTag("full_player_queue")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Queue,
                                contentDescription = "Playing queue",
                                tint = fgPrimary.copy(alpha = 0.84f),
                                modifier = Modifier.size(utilityIconSize)
                            )
                        }

                        if (fpConfig.showVisualizerPill) {
                            Box(
                                modifier = Modifier.weight(1f)
                            ) {
                                FullPlayerVisualizerPill(
                                    songId = song.id,
                                    isPlaying = playbackState.isPlaying && isAppForeground,
                                    playbackSpeed = playbackState.playbackSpeed,
                                    visualizerStyle = fpConfig.visualizerStyle,
                                    showSimpleLyrics = fpConfig.showSimpleLyricsInVisualizer &&
                                        lyrics != null && lyrics.lines.isNotEmpty(),
                                    lyrics = lyrics,
                                    progressFlow = progressFlow,
                                    showLyricsMode = showLyricsMode,
                                    accentColor = accent,
                                    secondaryColor = secondaryAccent,
                                    fgPrimary = fgPrimary,
                                    fgSecondary = fgSecondary,
                                    pillHeight = pillHeight,
                                    onClick = {
                                        showLyricsMode = !showLyricsMode
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showVisualizerMenu = true
                                    },
                                    simpleLineConfig = settings.lyricsConfig.simpleLine,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                MikaDropdownMenu(
                                    expanded = showVisualizerMenu,
                                    onDismissRequest = { showVisualizerMenu = false }
                                ) {
                                    VisualizerStyle.entries.forEach { vStyle ->
                                        val isSelectedStyle = fpConfig.visualizerStyle == vStyle && !fpConfig.showSimpleLyricsInVisualizer
                                        MikaDropdownMenuItem(
                                            selected = isSelectedStyle,
                                            text = { Text(text = vStyle.label) },
                                            trailingIcon = if (isSelectedStyle) {
                                                { Icon(MikaIcons.Check, null, tint = accent, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            onClick = {
                                                showVisualizerMenu = false
                                                onUpdateFullPlayerConfig(
                                                    fpConfig.copy(
                                                        visualizerStyle = vStyle,
                                                        showSimpleLyricsInVisualizer = false,
                                                        showVisualizerPill = true
                                                    )
                                                )
                                            }
                                        )
                                    }
                                    MikaDropdownDivider()
                                    MikaDropdownMenuItem(
                                        selected = fpConfig.showSimpleLyricsInVisualizer,
                                        text = {
                                            Text(
                                                text = if (fpConfig.showSimpleLyricsInVisualizer) "Switch to Audio Visualizer" else "Simple Line Lyrics View",
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        onClick = {
                                            showVisualizerMenu = false
                                            onUpdateFullPlayerConfig(
                                                fpConfig.copy(showSimpleLyricsInVisualizer = !fpConfig.showSimpleLyricsInVisualizer)
                                            )
                                        }
                                    )
                                    MikaDropdownMenuItem(
                                        text = { Text("Hide Visualizer") },
                                        onClick = {
                                            showVisualizerMenu = false
                                            onUpdateFullPlayerConfig(fpConfig.copy(showVisualizerPill = false))
                                        }
                                    )
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }

                        MikaIconTooltip(description = "Sound control (double-tap to reset)") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .widthIn(min = maxOf(utilityBtnWidth, 48.dp))
                                    .heightIn(min = maxOf(desktopMinRowHeight, 48.dp))
                                    .clip(CircleShape)
                                    .combinedClickable(
                                        onClick = onOpenSoundControl,
                                        onDoubleClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            (onResetSoundControl ?: onResetEqualizer).invoke()
                                        }
                                    )
                                    .testTag("full_player_sound_control")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.SoundControl,
                                    contentDescription = "Sound control",
                                    tint = if (isCustomSpeedOrPitch || isEqualizerEnabled) accent else fgPrimary.copy(alpha = 0.88f),
                                    modifier = Modifier.size(utilityIconSize)
                                )
                            }
                        }
                    }
                }
            } else {
                Spacer(
                    Modifier
                        .then(
                            if (isDesktopPane) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                            else Modifier.navigationBarsPadding()
                        )
                        .height(if (isDesktopPane) (16.dp * heightScale).coerceIn(6.dp, 20.dp) else 28.dp)
                )
            }
        }
        if (!isDesktopPane) {
            dev.sagor.mika.ui.components.PartyModeEdgeOverlay(
                enabled = settings.partyModeEnabled,
                edgeColorsSwitching = settings.partyModeEdgeColorsSwitching,
                isPlaying = playbackState.isPlaying,
                colorPreset = settings.partyModeColorPreset,
                pulseEnabled = settings.partyModePulseEnabled,
                thicknessDp = settings.partyModeThicknessDp,
                rotationEnabled = settings.partyModeRotationEnabled,
                rotationSpeed = settings.partyModeRotationSpeed,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun FullPlayerProgressSection(
    trackKey: Long,
    progressFlow: StateFlow<PlaybackProgressState>,
    sliderDragFractionState: androidx.compose.runtime.MutableState<Float?>,
    seekBarStyle: SeekBarStyle,
    isPlaying: Boolean,
    trackWaveform: FloatArray,
    liveWaveformHistoryFlow: StateFlow<FloatArray>,
    waveformBarCount: Int,
    accentColor: Color,
    secondaryColor: Color,
    fgPrimary: Color,
    fgSecondary: Color,
    onSeekTo: (Long) -> Unit,
    trackHeight: Dp = 8.dp,
    thumbRadius: Dp = 10.dp,
    touchHeight: Dp = 40.dp,
    showCompactTimestamps: Boolean = false,
    modifier: Modifier = Modifier
) {
    val progressState by progressFlow.collectAsStateWithLifecycle()
    val totalMs = progressState.durationMs.coerceAtLeast(1L)
    val dragFraction = sliderDragFractionState.value
    val currentFraction = dragFraction
        ?: (progressState.positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

    Column(modifier = modifier) {
        FullPlayerSeekBarBridge(
            currentFraction = currentFraction,
            onValueChange = {
                sliderDragFractionState.value = it
            },
            onValueChangeFinished = {
                val draft = sliderDragFractionState.value ?: currentFraction
                onSeekTo((draft * totalMs).toLong())
                sliderDragFractionState.value = null
            },
            seekBarStyle = seekBarStyle,
            isPlaying = isPlaying,
            trackKey = trackKey,
            trackWaveform = trackWaveform,
            liveWaveformHistoryFlow = liveWaveformHistoryFlow,
            waveformBarCount = waveformBarCount,
            accentColor = accentColor,
            secondaryColor = secondaryColor,
            fgPrimary = fgPrimary,
            trackHeight = trackHeight,
            thumbRadius = thumbRadius,
            touchHeight = touchHeight,
            modifier = Modifier.fillMaxWidth()
        )
        if (showCompactTimestamps) {
            val shownPosMs = if (dragFraction != null) {
                (dragFraction * progressState.durationMs.coerceAtLeast(0L)).toLong()
            } else {
                progressState.positionMs.coerceAtLeast(0L)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = Formatters.formatDuration(shownPosMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = fgPrimary,
                    maxLines = 1
                )
                Text(
                    text = Formatters.formatDuration(progressState.durationMs.coerceAtLeast(0L)),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = fgSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DurationSkipChip(
    isForward: Boolean,
    skipIntervalSec: Int,
    progressFlow: StateFlow<PlaybackProgressState>,
    sliderDragFractionState: State<Float?>,
    fgPrimary: Color,
    fgSecondary: Color,
    onSeekRelative: (Long) -> Unit,
    onSeekRelativeHoldTick: (Long) -> Unit = onSeekRelative,
    onFlushSeekPosition: () -> Unit = {},
    compactIconOnly: Boolean = false,
    minTouchHeight: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val progressState by progressFlow.collectAsStateWithLifecycle()
    val totalMs = progressState.durationMs.coerceAtLeast(0L)
    val dragFrac = sliderDragFractionState.value
    val displayedPosMs = if (dragFrac != null && totalMs > 0L) {
        (dragFrac * totalMs).toLong()
    } else {
        progressState.positionMs.coerceAtLeast(0L)
    }
    val labelText = Formatters.formatDuration(if (isForward) totalMs else displayedPosMs)
    val safeSkipSec = skipIntervalSec.coerceIn(3, 120)
    val desc = if (isForward) {
        "Skip forward $safeSkipSec seconds"
    } else {
        "Skip backward $safeSkipSec seconds"
    }
    val tag = if (isForward) "full_player_skip_forward" else "full_player_skip_back"

    Box(
        contentAlignment = if (isForward) Alignment.CenterEnd else Alignment.CenterStart,
        modifier = modifier
            .heightIn(min = minTouchHeight)
            .clip(RoundedCornerShape(50))
            .semantics { contentDescription = desc }
            .holdToRepeat(
                boundedRipple = true,
                repeatIntervalMs = DURATION_HOLD_INTERVAL_MS,
                onTap = {
                    onSeekRelative(if (isForward) safeSkipSec * 1000L else -safeSkipSec * 1000L)
                },
                onHoldStart = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onRepeat = { tick ->
                    val accelSteps = tick / DURATION_HOLD_ACCEL_EVERY_TICKS
                    val stepMs = (DURATION_HOLD_BASE_SEEK_MS + accelSteps * DURATION_HOLD_ACCEL_STEP_MS)
                        .coerceAtMost(DURATION_HOLD_MAX_SEEK_MS)
                    onSeekRelativeHoldTick(if (isForward) stepMs else -stepMs)
                },
                onHoldEnd = onFlushSeekPosition
            )
            .testTag(tag)
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = fgPrimary.copy(alpha = 0.08f)
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = if (compactIconOnly) 7.dp else 8.dp,
                    vertical = if (compactIconOnly) 5.dp else 6.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isForward) {
                    Icon(
                        imageVector = MikaIcons.Replay,
                        contentDescription = null,
                        tint = fgSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (!compactIconOnly) {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isForward) fgSecondary else fgPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (isForward) {
                    Icon(
                        imageVector = MikaIcons.Forward,
                        contentDescription = null,
                        tint = fgSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FullPlayerSeekBarBridge(
    currentFraction: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    seekBarStyle: SeekBarStyle,
    isPlaying: Boolean,
    trackKey: Long,
    trackWaveform: FloatArray,
    liveWaveformHistoryFlow: StateFlow<FloatArray>,
    waveformBarCount: Int,
    accentColor: Color,
    secondaryColor: Color,
    fgPrimary: Color,
    trackHeight: Dp = 8.dp,
    thumbRadius: Dp = 10.dp,
    touchHeight: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val liveWaveformHistory = remember { FloatArray(0) }
    val beatEnergy = if (isPlaying && seekBarStyle == SeekBarStyle.WAVY_PULSE) {
        AudioSpectrumAnalyzer.beatEnergyFlow.collectAsStateWithLifecycle().value
    } else {
        0f
    }
    MikaSeekBar(
        value = currentFraction,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        seekBarStyle = seekBarStyle,
        isPlaying = isPlaying,
        trackKey = trackKey,
        beatEnergy = beatEnergy,
        trackWaveform = trackWaveform,
        liveWaveformHistory = liveWaveformHistory,
        waveformBarCount = waveformBarCount,
        accentColor = accentColor,
        secondaryColor = secondaryColor,
        inactiveTrackColor = fgPrimary.copy(alpha = 0.20f),
        thumbCenterColor = fgPrimary,
        trackHeight = trackHeight,
        thumbRadius = thumbRadius,
        touchHeight = touchHeight,
        modifier = modifier
            .fillMaxWidth()
            .testTag("full_player_slider")
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FullPlayerVisualizerPill(
    songId: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    visualizerStyle: VisualizerStyle,
    showSimpleLyrics: Boolean,
    lyrics: LyricsData?,
    progressFlow: StateFlow<PlaybackProgressState>,
    showLyricsMode: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    fgPrimary: Color,
    fgSecondary: Color,
    pillHeight: Dp = 44.dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    simpleLineConfig: dev.sagor.mika.model.LyricsViewStyleConfig = dev.sagor.mika.model.LyricsViewStyleConfig(
        baseStyle = dev.sagor.mika.model.LyricsBaseStyle.DEFAULT,
        enabledEffects = dev.sagor.mika.model.defaultLyricsEffectsFor(dev.sagor.mika.model.LyricsBaseStyle.DEFAULT, isSimpleLine = true)
    ),
    modifier: Modifier = Modifier
) {
    val isDark = LocalMikaColors.current.isDark
    val pillColor = when {
        showLyricsMode || showSimpleLyrics -> accentColor.copy(alpha = if (isDark) 0.22f else 0.16f)
        isDark -> Color.White.copy(alpha = 0.09f)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
    }
    val pillBorder = when {
        showLyricsMode || showSimpleLyrics -> accentColor.copy(alpha = 0.60f)
        isDark -> Color.White.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = pillColor,
        border = BorderStroke(width = 1.dp, color = pillBorder),
        modifier = modifier
            .height(pillHeight)
            .clip(RoundedCornerShape(50))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("full_player_visualizer_pill")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            if (showSimpleLyrics) {
                FullPlayerSimpleLyricLine(
                    lyrics = lyrics,
                    progressFlow = progressFlow,
                    fgPrimary = fgPrimary,
                    accentColor = accentColor,
                    styleConfig = simpleLineConfig
                )
            } else {
                FullPlayerVisualizerCanvas(
                    songId = songId,
                    isPlaying = isPlaying,
                    playbackSpeed = playbackSpeed,
                    visualizerStyle = visualizerStyle,
                    accentColor = accentColor,
                    secondaryColor = secondaryColor,
                    fgSecondary = fgSecondary
                )
            }
        }
    }
}

@Composable
private fun FullPlayerSimpleLyricLine(
    lyrics: LyricsData?,
    progressFlow: StateFlow<PlaybackProgressState>,
    fgPrimary: Color,
    accentColor: Color = fgPrimary,
    styleConfig: dev.sagor.mika.model.LyricsViewStyleConfig = dev.sagor.mika.model.LyricsViewStyleConfig(
        baseStyle = dev.sagor.mika.model.LyricsBaseStyle.DEFAULT,
        enabledEffects = dev.sagor.mika.model.defaultLyricsEffectsFor(dev.sagor.mika.model.LyricsBaseStyle.DEFAULT, isSimpleLine = true)
    )
) {
    val progressState by progressFlow.collectAsStateWithLifecycle()
    val isStatic = styleConfig.baseStyle == dev.sagor.mika.model.LyricsBaseStyle.OFF
    val intensity = styleConfig.intensityFactor()
    val useReveal = styleConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.LINE_REVEAL)
    val useAccentTint = styleConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.ACCENT_TINT)
    val useGlow = styleConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.GLOW)
    val useWordBump = styleConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.WORD_BUMP)
    val useShimmer = styleConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.SHIMMER)
    val useSoftEdge = styleConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.SOFT_EDGE)
    val useFullLineSweep = styleConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.FULL_LINE_SWEEP)
    val activeColor = if (useAccentTint) accentColor else fgPrimary

    val activeIdx = remember(lyrics, progressState.positionMs) {
        if (lyrics == null || lyrics.lines.isEmpty() || !lyrics.isSynced) -1
        else lyrics.lines.indexOfLast { it.timestampMs <= progressState.positionMs }.coerceAtLeast(0)
    }
    val activeLineKey = when {
        lyrics == null || lyrics.lines.isEmpty() -> "empty"
        !lyrics.isSynced -> "plain"
        else -> "synced_$activeIdx"
    }
    AnimatedContent(
        targetState = activeLineKey,
        transitionSpec = {
            if (isStatic || !useReveal) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                fadeIn(tween(220)) togetherWith fadeOut(tween(160))
            }
        },
        label = "simple_line_lyric"
    ) { key ->
        val edgeMod = if (useSoftEdge) {
            Modifier.fillMaxWidth().lyricsSoftEdge(true)
        } else {
            Modifier.fillMaxWidth()
        }
        when {
            key == "empty" || lyrics == null || lyrics.lines.isEmpty() -> {
                Text(
                    text = "No synced lyrics · Hold for styles",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = fgPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = edgeMod
                )
            }
            key == "plain" -> {
                Text(
                    text = lyrics.lines.first().text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = fgPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = edgeMod
                )
            }
            else -> {
                val idx = key.removePrefix("synced_").toIntOrNull()?.coerceIn(0, lyrics.lines.lastIndex) ?: 0
                val line = lyrics.lines[idx]
                val nextTs = lyrics.lines.getOrNull(idx + 1)?.timestampMs
                if (isStatic) {
                    Text(
                        text = line.text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = activeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = edgeMod
                    )
                } else {
                    dev.sagor.mika.ui.components.KaraokeLyricsText(
                        line = line,
                        nextLineTimestampMs = nextTs,
                        positionMs = progressState.positionMs,
                        activeColor = activeColor,
                        upcomingColor = fgPrimary.copy(alpha = 0.56f),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        enableGlow = useGlow,
                        enableWordBump = useWordBump,
                        enableShimmer = useShimmer,
                        enableFullLineSweep = useFullLineSweep,
                        intensity = intensity,
                        modifier = edgeMod
                    )
                }
            }
        }
    }
}

@Composable
private fun FullPlayerVisualizerCanvas(
    songId: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    visualizerStyle: VisualizerStyle,
    accentColor: Color,
    secondaryColor: Color,
    fgSecondary: Color
) {
    val spectrumState = if (isPlaying) {
        AudioSpectrumAnalyzer.bandsFlow.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(FloatArray(AudioSpectrumAnalyzer.BAND_COUNT)) }
    }
    val latestSpeed by rememberUpdatedState(playbackSpeed)

    val barSeeds = remember(songId) {
        val count = AudioSpectrumAnalyzer.BAND_COUNT
        FloatArray(count) { i ->
            val hash = ((songId * 31L) + (i * 17L)) xor (i.toLong() shl 3)
            0.28f + (abs(hash % 55) / 100f)
        }
    }

    val renderedBands = remember { FloatArray(AudioSpectrumAnalyzer.BAND_COUNT) { 0.18f } }
    val frameTickState = remember { mutableIntStateOf(0) }
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, songId) {
        var lastNanos = 0L
        while (isActive) {
            var maxIdleDelta = 0f
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos

                val raw = spectrumState.value
                val hasReal = isPlaying && raw.any { it > 0.015f }
                if (isPlaying) {
                    phase += dt * 12.5f * latestSpeed.coerceIn(0.4f, 2.2f)
                }

                val count = AudioSpectrumAnalyzer.BAND_COUNT
                for (i in 0 until count) {
                    val target = when {
                        !isPlaying -> 0.15f + barSeeds[i] * 0.14f
                        hasReal -> {
                            val mirroredIdx = if (i < count / 2) {
                                (count / 2 - 1 - i) * 2
                            } else {
                                (i - count / 2) * 2 + 1
                            }.coerceIn(0, count - 1)
                            val realVal = raw[i] * 0.68f + raw[mirroredIdx] * 0.32f
                            (0.14f + realVal * 0.86f).coerceIn(0.14f, 1.0f)
                        }
                        else -> {
                            // Keep visualizer completely still during silent portions of playback.
                            0.10f
                        }
                    }

                    val cur = renderedBands[i]
                    val rate = if (target > cur) 60f else 32f
                    val alpha = 1f - exp(-rate * dt)
                    val nextVal = cur + (target - cur) * alpha
                    renderedBands[i] = nextVal
                    if (!isPlaying) {
                        val d = abs(target - nextVal)
                        if (d > maxIdleDelta) maxIdleDelta = d
                    }
                }
                frameTickState.intValue++
            }
            if (!isPlaying && maxIdleDelta < 0.002f) {
                break
            }
        }
    }

    val wavePath = remember { Path() }
    val activeWaveBrush = remember(accentColor, secondaryColor) {
        Brush.horizontalGradient(listOf(accentColor, secondaryColor))
    }
    val pausedWaveBrush = remember(fgSecondary) {
        val col = fgSecondary.copy(alpha = 0.5f)
        Brush.horizontalGradient(listOf(col, col))
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
    ) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas

        @Suppress("UNUSED_EXPRESSION")
        frameTickState.intValue

        val barCount = AudioSpectrumAnalyzer.BAND_COUNT
        when (visualizerStyle) {
            VisualizerStyle.BARS -> {
                val slotWidth = size.width / barCount
                val barWidth = (slotWidth * 0.56f).coerceIn(2.dp.toPx(), 4.dp.toPx())
                val minBarH = 3.5.dp.toPx().coerceAtMost(size.height)
                val centerY = size.height / 2f
                for (i in 0 until barCount) {
                    val centerBias = 1f - abs((i - (barCount - 1) / 2f) / (barCount / 2f)) * 0.22f
                    val amp = renderedBands[i]
                    val barHeight = (size.height * amp * centerBias).coerceIn(minBarH, size.height)
                    val x = i * slotWidth + (slotWidth - barWidth) / 2f
                    val y = centerY - barHeight / 2f
                    val t = i.toFloat() / (barCount - 1).coerceAtLeast(1)
                    val col = if (isPlaying) lerp(accentColor, secondaryColor, t) else fgSecondary.copy(alpha = 0.45f)
                    drawRoundRect(
                        color = col,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
            VisualizerStyle.WAVEFORM -> {
                wavePath.reset()
                val step = size.width / (barCount - 1).coerceAtLeast(1)
                val midY = size.height / 2f
                for (i in 0 until barCount) {
                    val x = i * step
                    val sign = if (i % 2 == 0) 1f else -1f
                    val y = midY + sign * renderedBands[i] * (size.height * 0.44f)
                    if (i == 0) wavePath.moveTo(x, y)
                    else {
                        val prevX = (i - 1) * step
                        val prevSign = if ((i - 1) % 2 == 0) 1f else -1f
                        val prevY = midY + prevSign * renderedBands[i - 1] * (size.height * 0.44f)
                        val cx = (prevX + x) / 2f
                        wavePath.cubicTo(cx, prevY, cx, y, x, y)
                    }
                }
                drawPath(
                    path = wavePath,
                    brush = if (isPlaying) activeWaveBrush else pausedWaveBrush,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            VisualizerStyle.CIRCULAR -> {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val baseR = size.height * 0.25f
                for (i in 0 until 20) {
                    val angle = (i.toFloat() / 20f) * 2f * PI.toFloat()
                    val amp = renderedBands[i % barCount]
                    val len = baseR + amp * (size.height * 0.26f)
                    val p1 = Offset(cx + cos(angle) * baseR, cy + sin(angle) * baseR)
                    val p2 = Offset(cx + cos(angle) * len, cy + sin(angle) * len)
                    drawLine(
                        color = if (isPlaying) lerp(accentColor, secondaryColor, i / 20f) else fgSecondary.copy(alpha = 0.45f),
                        start = p1,
                        end = p2,
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            VisualizerStyle.MIRROR_PEAKS -> {
                val half = barCount / 2
                val slotW = size.width / barCount
                val bw = (slotW * 0.5f).coerceIn(2.dp.toPx(), 4.dp.toPx())
                val minPeakH = 3.dp.toPx().coerceAtMost(size.height)
                for (i in 0 until barCount) {
                    val mirIdx = abs(i - half)
                    val amp = renderedBands[mirIdx.coerceIn(0, barCount - 1)]
                    val h = (size.height * amp).coerceIn(minPeakH, size.height)
                    val x = i * slotW + (slotW - bw) / 2f
                    drawRoundRect(
                        color = if (isPlaying) lerp(accentColor, secondaryColor, mirIdx.toFloat() / half.coerceAtLeast(1)) else fgSecondary.copy(alpha = 0.45f),
                        topLeft = Offset(x, size.height - h),
                        size = Size(bw, h),
                        cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                    )
                }
            }
            VisualizerStyle.DOT_MATRIX -> {
                val cols = 16
                val slotW = size.width / cols
                for (c in 0 until cols) {
                    val amp = renderedBands[(c * 2) % barCount]
                    val dots = (1 + (amp * 3f).toInt()).coerceIn(1, 4)
                    val x = c * slotW + slotW / 2f
                    for (d in 0 until dots) {
                        val y = size.height - (d + 0.6f) * (size.height / 4.2f)
                        drawCircle(
                            color = if (isPlaying) lerp(accentColor, secondaryColor, d / 3f) else fgSecondary.copy(alpha = 0.45f),
                            radius = 2.1.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsPanelContainer(
    lyrics: LyricsData?,
    progressFlow: StateFlow<PlaybackProgressState>,
    accentColor: Color,
    fgPrimary: Color,
    fgSecondary: Color,
    onSeekTo: (Long) -> Unit,
    onImportLyrics: () -> Unit,
    onOpenFullLyrics: () -> Unit,
    onCloseLyrics: () -> Unit,
    lyricsViewConfig: dev.sagor.mika.model.LyricsViewStyleConfig = dev.sagor.mika.model.LyricsViewStyleConfig(),
    modifier: Modifier = Modifier
) {
    val progressState by progressFlow.collectAsStateWithLifecycle()
    LyricsPanel(
        lyrics = lyrics,
        currentPositionMs = progressState.positionMs,
        accentColor = accentColor,
        fgPrimary = fgPrimary,
        fgSecondary = fgSecondary,
        onSeekTo = onSeekTo,
        onImportLyrics = onImportLyrics,
        onOpenFullLyrics = onOpenFullLyrics,
        onCloseLyrics = onCloseLyrics,
        lyricsViewConfig = lyricsViewConfig,
        modifier = modifier
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LyricsPanel(
    lyrics: LyricsData?,
    currentPositionMs: Long,
    accentColor: Color,
    fgPrimary: Color,
    fgSecondary: Color,
    onSeekTo: (Long) -> Unit,
    onImportLyrics: () -> Unit,
    onOpenFullLyrics: () -> Unit,
    onCloseLyrics: () -> Unit,
    lyricsViewConfig: dev.sagor.mika.model.LyricsViewStyleConfig = dev.sagor.mika.model.LyricsViewStyleConfig(),
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    var autoScrollEnabled by remember { mutableStateOf(true) }
    val clipboardManager = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current

    val activeIndex = remember(lyrics, currentPositionMs) {
        if (lyrics == null || !lyrics.isSynced) -1
        else lyrics.lines.indexOfLast { it.timestampMs <= currentPositionMs }
    }
    val useSeekGlide = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.SEEK_GLIDE)

    LaunchedEffect(activeIndex, autoScrollEnabled, useSeekGlide) {
        if (autoScrollEnabled && activeIndex >= 0) {
            val targetIdx = (activeIndex - 2).coerceAtLeast(0)
            if (useSeekGlide) {
                listState.animateScrollToItem(targetIdx)
            } else {
                listState.scrollToItem(targetIdx)
            }
        }
    }

    val isDark = LocalMikaColors.current.isDark
    val panelBg = if (isDark) {
        Color(0xFF0B0E14).copy(alpha = 0.74f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    }
    val panelBorder = if (isDark) {
        Color.White.copy(alpha = 0.18f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    }
    val panelPrimary = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
    val panelSecondary = if (isDark) Color.White.copy(alpha = 0.76f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenFullLyrics()
                }
            )
            .testTag("full_player_lyrics_panel"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, panelBorder),
        color = panelBg
    ) {
        if (lyrics == null || lyrics.lines.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = MikaIcons.Lyrics,
                    contentDescription = null,
                    tint = panelSecondary,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "No embedded or .lrc lyrics found",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = panelPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Import an .lrc file or open Lyrics Studio to edit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = panelSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onImportLyrics) {
                        Icon(MikaIcons.BackupUpload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import .lrc", style = MaterialTheme.typography.labelLarge)
                    }
                    TextButton(onClick = onOpenFullLyrics) {
                        Text("Lyrics Studio", color = accentColor, fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(onClick = onCloseLyrics) {
                    Text("Show Artwork", color = panelPrimary)
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                val intensity = lyricsViewConfig.intensityFactor()
                val isStatic = lyricsViewConfig.baseStyle == dev.sagor.mika.model.LyricsBaseStyle.OFF
                val useLineReveal = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.LINE_REVEAL)
                val useAccentTint = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.ACCENT_TINT)
                val useGlow = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.GLOW)
                val useWordBump = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.WORD_BUMP)
                val useShimmer = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.SHIMMER)
                val useSoftEdge = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.SOFT_EDGE)
                val useFullLineSweep = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.FULL_LINE_SWEEP)
                val useFocalScale = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.FOCAL_SCALE)
                val useDepthBlur = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.DEPTH_BLUR)
                val useSpringPop = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.SPRING_POP)
                val useInterludeDots = lyricsViewConfig.isEffectActive(dev.sagor.mika.model.LyricsAnimationEffect.INTERLUDE_DOTS)
                val activeColor = if (useAccentTint) {
                    if (isDark) lerp(accentColor, Color.White, 0.24f) else accentColor
                } else {
                    panelPrimary
                }

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(lyrics.lines, key = { idx, line -> "${idx}_${line.timestampMs}" }) { idx, line ->
                        val isActive = lyrics.isSynced && idx == activeIndex
                        val distance = if (lyrics.isSynced && activeIndex >= 0) abs(idx - activeIndex) else 0
                        val targetScale = when {
                            !lyrics.isSynced || !useFocalScale -> 1f
                            isActive -> 1f + 0.05f * intensity
                            else -> (1f - distance.coerceAtMost(3) * 0.025f).coerceAtLeast(0.90f)
                        }
                        val animatedScale by animateFloatAsState(
                            targetValue = targetScale,
                            animationSpec = if (useSpringPop && !isStatic) {
                                spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
                            } else {
                                tween(if (isStatic) 0 else 180)
                            },
                            label = "normal_lyrics_scale"
                        )
                        val blurDp = if (useDepthBlur && lyrics.isSynced && !isActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            (distance.coerceAtMost(4) * 0.8f * intensity).dp
                        } else 0.dp
                        val lineBg = if (isActive && useAccentTint) {
                            accentColor.copy(alpha = if (isDark) 0.18f else 0.13f)
                        } else {
                            Color.Transparent
                        }
                        val itemModifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = animatedScale
                                scaleY = animatedScale
                                alpha = if (useLineReveal && !isActive && lyrics.isSynced) {
                                    (0.92f - distance.coerceAtMost(4) * 0.08f).coerceAtLeast(0.45f)
                                } else 1f
                            }
                            .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
                            .clip(RoundedCornerShape(10.dp))
                            .background(lineBg)
                            .combinedClickable(
                                onClick = {
                                    if (lyrics.isSynced) {
                                        autoScrollEnabled = true
                                        onSeekTo(line.timestampMs)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onOpenFullLyrics()
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .then(if (isActive && useSoftEdge) Modifier.lyricsSoftEdge(true) else Modifier)

                        if (isActive && line.text.trim().isEmpty() && useInterludeDots) {
                            Box(modifier = itemModifier, contentAlignment = Alignment.Center) {
                                dev.sagor.mika.ui.components.LyricsInterludeDots(color = activeColor)
                            }
                        } else if (isActive && !isStatic) {
                            val nextTs = lyrics.lines.getOrNull(idx + 1)?.timestampMs
                            dev.sagor.mika.ui.components.KaraokeLyricsText(
                                line = line,
                                nextLineTimestampMs = nextTs,
                                positionMs = currentPositionMs,
                                activeColor = activeColor,
                                upcomingColor = panelSecondary,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.Center,
                                enableGlow = useGlow,
                                enableWordBump = useWordBump,
                                enableShimmer = useShimmer,
                                enableFullLineSweep = useFullLineSweep,
                                intensity = intensity,
                                modifier = itemModifier
                            )
                        } else {
                            Text(
                                text = line.text,
                                style = if (isActive) {
                                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                },
                                color = when {
                                    isActive -> activeColor
                                    !lyrics.isSynced -> panelPrimary.copy(alpha = 0.92f)
                                    else -> panelSecondary
                                },
                                textAlign = TextAlign.Center,
                                modifier = itemModifier
                            )
                        }
                        if (isActive && useInterludeDots && lyrics.isSynced) {
                            val nextTs = lyrics.lines.getOrNull(idx + 1)?.timestampMs
                            if (nextTs != null && nextTs - currentPositionMs > 4_000L && currentPositionMs - line.timestampMs > 2_500L) {
                                Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                                    dev.sagor.mika.ui.components.LyricsInterludeDots(color = activeColor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val nowPlayingArtworkGlowCache = LruCache<String, Color>(64)

private fun artworkGlowShadowModifier(
    shape: androidx.compose.ui.graphics.Shape,
    glowElevation: Dp,
    fallbackShadow: Dp,
    glowColor: Color,
    glowAlpha: Float
): Modifier {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val shadowTint = glowColor.copy(alpha = glowAlpha.coerceIn(0f, 1f))
        Modifier.shadow(
            elevation = glowElevation,
            shape = shape,
            clip = false,
            ambientColor = shadowTint,
            spotColor = shadowTint
        )
    } else {
        Modifier.shadow(
            elevation = fallbackShadow,
            shape = shape,
            clip = false
        )
    }
}

@Composable
private fun rememberAnimatedArtworkGlowColor(
    song: Song,
    fallbackAccent: Color
): State<Color> {
    val context = LocalContext.current
    val cacheKey = remember(
        song.id,
        song.dateModifiedSec,
        song.tagRevision,
        song.hasArtwork,
        song.artworkExtracted
    ) {
        "${song.id}_${song.dateModifiedSec}_${song.tagRevision}_${song.hasArtwork}_${song.artworkExtracted}"
    }
    val extractedColorState = produceState<Color?>(
        initialValue = nowPlayingArtworkGlowCache.get(cacheKey),
        key1 = cacheKey
    ) {
        val cached = nowPlayingArtworkGlowCache.get(cacheKey)
        if (cached != null) {
            value = cached
            return@produceState
        }
        if (song.artworkExtracted && !song.hasArtwork) {
            value = null
            return@produceState
        }
        val resolved = withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = ArtworkManager.getOrExtractBitmap(context, song, 128)
                    ?: return@runCatching null
                if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
                    return@runCatching null
                }
                val safeBitmap = if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    bitmap.config == Bitmap.Config.HARDWARE
                ) {
                    bitmap.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    bitmap
                } ?: return@runCatching null

                withContext(Dispatchers.Default) {
                    val dominantArgb = ArtworkManager.getSongDominantColorArgb(context, song)
                    if (dominantArgb != null) {
                        Color(dominantArgb or (0xFF shl 24)).also { color ->
                            nowPlayingArtworkGlowCache.put(cacheKey, color)
                        }
                    } else {
                        val palette = Palette.from(safeBitmap)
                            .maximumColorCount(24)
                            .generate()
                        val swatchRgb = palette.vibrantSwatch?.rgb ?: palette.dominantSwatch?.rgb
                        swatchRgb?.let { rgb ->
                            Color(rgb or (0xFF shl 24)).also { color ->
                                nowPlayingArtworkGlowCache.put(cacheKey, color)
                            }
                        }
                    }
                }
            }.getOrNull()
        }
        value = resolved
    }
    val targetGlowColor = extractedColorState.value ?: fallbackAccent
    return animateColorAsState(
        targetValue = targetGlowColor,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "now_playing_artwork_glow_color"
    )
}

@Composable
private fun ArtworkGlowAndBackdrop(
    glowColor: Color,
    isDark: Boolean,
    enableReactivePulse: Boolean,
    isPlaying: Boolean,
    glowWidth: Dp,
    glowHeight: Dp,
    glowCornerRadius: Dp,
    isCircle: Boolean
) {
    val beatEnergyState = if (enableReactivePulse && isPlaying) {
        AudioSpectrumAnalyzer.beatEnergyFlow.collectAsStateWithLifecycle()
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val pulseFactorState = animateFloatAsState(
        targetValue = if (enableReactivePulse && isPlaying) beatEnergyState.value else 0f,
        animationSpec = tween(durationMillis = 140),
        label = "artwork_glow_pulse"
    )
    val animatedGlowW by animateDpAsState(
        targetValue = glowWidth.coerceAtLeast(1.dp),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "artwork_glow_width"
    )
    val animatedGlowH by animateDpAsState(
        targetValue = glowHeight.coerceAtLeast(1.dp),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "artwork_glow_height"
    )
    val animatedGlowCorner by animateDpAsState(
        targetValue = glowCornerRadius.coerceAtLeast(4.dp),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "artwork_glow_corner"
    )
    val glowOpacity = if (isDark) 0.56f else 0.30f
    val ambientBgOpacity = if (isDark) 0.24f else 0.12f

    val pulseScaleModifier = Modifier.graphicsLayer {
        val pulse = pulseFactorState.value
        val s = 1f + pulse * 0.04f
        scaleX = s
        scaleY = s
    }

    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        // Real continuous Gaussian blur strictly following the artwork's exact shape and aspect ratio (zero banding)
        val glowShape = if (isCircle) CircleShape else RoundedCornerShape(animatedGlowCorner)
        val haloBlurDp = (minOf(animatedGlowW, animatedGlowH) * 0.16f).coerceIn(28.dp, 54.dp)
        val ambientBlurDp = (minOf(animatedGlowW, animatedGlowH) * 0.30f).coerceIn(52.dp, 88.dp)
        val haloPadDp = (minOf(animatedGlowW, animatedGlowH) * 0.06f).coerceIn(8.dp, 20.dp)
        val ambientPadDp = (minOf(animatedGlowW, animatedGlowH) * 0.16f).coerceIn(22.dp, 46.dp)

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .then(pulseScaleModifier)
                .testTag("full_player_artwork_glow")
        ) {
            Box(
                modifier = Modifier
                    .size(
                        width = (animatedGlowW + ambientPadDp * 2).coerceAtLeast(1.dp),
                        height = (animatedGlowH + ambientPadDp * 2).coerceAtLeast(1.dp)
                    )
                    .blur(ambientBlurDp, BlurredEdgeTreatment.Unbounded)
                    .background(glowColor.copy(alpha = ambientBgOpacity), glowShape)
            )
            Box(
                modifier = Modifier
                    .size(
                        width = (animatedGlowW + haloPadDp * 2).coerceAtLeast(1.dp),
                        height = (animatedGlowH + haloPadDp * 2).coerceAtLeast(1.dp)
                    )
                    .blur(haloBlurDp, BlurredEdgeTreatment.Unbounded)
                    .background(glowColor.copy(alpha = glowOpacity), glowShape)
            )
        }
    } else {
        // Pre-API 31 smooth BlurMaskFilter fallback matching artwork shape with continuous gradient falloff
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .then(pulseScaleModifier)
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val wPx = animatedGlowW.toPx().coerceAtLeast(1f)
                    val hPx = animatedGlowH.toPx().coerceAtLeast(1f)
                    val baseCornerPx = if (isCircle) minOf(wPx, hPx) / 2f else animatedGlowCorner.toPx().coerceAtLeast(4f)
                    val outerBlurPx = (minOf(wPx, hPx) * 0.28f).coerceIn(32.dp.toPx(), 78.dp.toPx())
                    val innerBlurPx = (minOf(wPx, hPx) * 0.14f).coerceIn(18.dp.toPx(), 42.dp.toPx())
                    val ambientPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = glowColor.copy(alpha = ambientBgOpacity).toArgb()
                        maskFilter = android.graphics.BlurMaskFilter(outerBlurPx, android.graphics.BlurMaskFilter.Blur.NORMAL)
                    }
                    val haloPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = glowColor.copy(alpha = glowOpacity).toArgb()
                        maskFilter = android.graphics.BlurMaskFilter(innerBlurPx, android.graphics.BlurMaskFilter.Blur.NORMAL)
                    }
                    val ambientPad = (minOf(wPx, hPx) * 0.10f).coerceAtLeast(6.dp.toPx())
                    val haloPad = (minOf(wPx, hPx) * 0.04f).coerceAtLeast(2.dp.toPx())
                    val ambientRect = android.graphics.RectF(
                        center.x - wPx / 2f - ambientPad,
                        center.y - hPx / 2f - ambientPad,
                        center.x + wPx / 2f + ambientPad,
                        center.y + hPx / 2f + ambientPad
                    )
                    val haloRect = android.graphics.RectF(
                        center.x - wPx / 2f - haloPad,
                        center.y - hPx / 2f - haloPad,
                        center.x + wPx / 2f + haloPad,
                        center.y + hPx / 2f + haloPad
                    )
                    onDrawBehind {
                        drawIntoCanvas { canvas ->
                            val nc = canvas.nativeCanvas
                            if (isCircle) {
                                val r = minOf(wPx, hPx) / 2f
                                nc.drawCircle(center.x, center.y, r + ambientPad, ambientPaint)
                                nc.drawCircle(center.x, center.y, r + haloPad, haloPaint)
                            } else {
                                nc.drawRoundRect(ambientRect, baseCornerPx + ambientPad * 0.5f, baseCornerPx + ambientPad * 0.5f, ambientPaint)
                                nc.drawRoundRect(haloRect, baseCornerPx + haloPad * 0.5f, baseCornerPx + haloPad * 0.5f, haloPaint)
                            }
                        }
                    }
                }
                .testTag("full_player_artwork_glow")
        )
    }
}
