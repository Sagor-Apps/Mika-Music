package dev.sagor.mika

import com.example.R
import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Rational
import android.view.KeyEvent
import android.view.SurfaceView
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.media.MediaScanner
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.model.AlbumSortField
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.model.ArtistSortField
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.BottomNavMode
import dev.sagor.mika.model.BottomNavStyle
import dev.sagor.mika.model.CollectionType
import dev.sagor.mika.model.FolderSortField
import dev.sagor.mika.model.GenreSortField
import dev.sagor.mika.model.LyricsData
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.NavBarPosition
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.model.PipContentMode
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.PlayerBackgroundMode
import dev.sagor.mika.model.PlaylistSortField
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.model.isVideoTrack
import dev.sagor.mika.model.toLibrarySong
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.model.AppBackgroundWallpaper
import dev.sagor.mika.ui.components.AppWallpaperBackground
import dev.sagor.mika.ui.components.AddToPlaylistSheet
import dev.sagor.mika.ui.components.AdvancedDialog
import dev.sagor.mika.ui.components.BottomNavCustomizationSheet
import dev.sagor.mika.ui.components.ClearSongDataDialog
import dev.sagor.mika.ui.components.DESKTOP_RIGHT_PANE_WEIGHT
import dev.sagor.mika.ui.components.DesktopNowPlayingPane
import dev.sagor.mika.ui.components.FloatingMiniPlayer
import dev.sagor.mika.ui.components.FloatingNotificationMiniPlayerOverlay
import dev.sagor.mika.ui.components.FolderTransferDialog
import dev.sagor.mika.ui.components.FullscreenArtworkViewer
import dev.sagor.mika.ui.components.LyricsEditorDialog
import androidx.compose.ui.input.nestedscroll.nestedScroll
import dev.sagor.mika.ui.components.MikaAutoHideHeaderContainer
import dev.sagor.mika.ui.components.MikaDesktopNavigationRail
import dev.sagor.mika.ui.components.MikaGlobalHeader
import dev.sagor.mika.ui.components.MikaSelectionAction
import dev.sagor.mika.ui.components.MikaSelectionBottomBar
import dev.sagor.mika.ui.components.MiniPlayer
import dev.sagor.mika.ui.components.MikaVolumeBoostMath
import dev.sagor.mika.ui.components.MikaVolumeOverlay
import dev.sagor.mika.ui.components.rememberMikaAutoHideHeaderState
import dev.sagor.mika.ui.components.isDesktopModeActive
import dev.sagor.mika.ui.components.resolveEffectiveWidthSizeClass
import dev.sagor.mika.ui.components.PlayerBackgroundDialog
import dev.sagor.mika.ui.components.RateAndMoodDialog
import dev.sagor.mika.ui.components.RenameTrackDialog
import dev.sagor.mika.ui.components.SetAsSoundDialog
import dev.sagor.mika.ui.components.SongActionDialog
import dev.sagor.mika.ui.components.SongColorPaletteDialog
import dev.sagor.mika.ui.components.SongInfoDialog
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaSortDropdownMenu
import dev.sagor.mika.ui.components.SongSortDropdownMenu
import dev.sagor.mika.ui.components.TagEditorSheet
import dev.sagor.mika.ui.components.VideoFolderTransferDialog
import dev.sagor.mika.ui.navigation.MikaRoute
import dev.sagor.mika.ui.screens.AboutScreen
import dev.sagor.mika.ui.screens.AlbumDetailScreen
import dev.sagor.mika.ui.screens.ArtistDetailScreen
import dev.sagor.mika.ui.screens.BackupScreen
import dev.sagor.mika.ui.screens.CollectionScreen
import dev.sagor.mika.ui.screens.DesktopExpandedPlayerScreen
import dev.sagor.mika.ui.screens.LibraryCategoryMode
import dev.sagor.mika.ui.screens.LibraryCategoryScreen
import dev.sagor.mika.ui.screens.FoldersScreen
import dev.sagor.mika.ui.screens.FullPlayerScreen
import dev.sagor.mika.ui.screens.FullVideoPlayerScreen
import dev.sagor.mika.ui.screens.GenreDetailScreen
import dev.sagor.mika.ui.screens.GenresScreen
import dev.sagor.mika.ui.screens.HiddenSongsScreen
import dev.sagor.mika.ui.screens.HomeScreen
import dev.sagor.mika.ui.screens.LyricsScreen
import dev.sagor.mika.ui.screens.MainLibraryScreen
import dev.sagor.mika.ui.screens.MikaNavigationDrawerContent
import dev.sagor.mika.ui.screens.MiniPlayerSettingsScreen
import dev.sagor.mika.ui.screens.PlayerSettingsScreen
import dev.sagor.mika.ui.screens.PlaylistDetailScreen
import dev.sagor.mika.ui.screens.PlaylistsScreen
import dev.sagor.mika.ui.screens.QueueSheet
import dev.sagor.mika.ui.screens.SearchScreen
import dev.sagor.mika.ui.screens.settings.SettingsScreen
import dev.sagor.mika.ui.screens.SleepTimerSheet
import dev.sagor.mika.ui.screens.SmartPlaylistBuilderDialog
import dev.sagor.mika.ui.screens.SmartPlaylistDetailScreen
import dev.sagor.mika.ui.screens.ProfileDashboardScreen
import dev.sagor.mika.ui.screens.SoundControlScreen
import dev.sagor.mika.ui.screens.StatisticsScreen
import dev.sagor.mika.ui.screens.TrashScreen
import dev.sagor.mika.ui.screens.VideoInfoDialog
import dev.sagor.mika.ui.screens.VideosScreen
import dev.sagor.mika.ui.screens.WidgetSettingsScreen
import dev.sagor.mika.playback.MikaPlaybackService
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.ui.theme.LocalMikaOnListArtworkGesture
import dev.sagor.mika.ui.theme.MikaMotion
import dev.sagor.mika.ui.theme.MikaTheme
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.ui.viewmodel.MikaViewModel
import dev.sagor.mika.ui.viewmodel.SongActionSubDialog
import dev.sagor.mika.ui.viewmodel.SongActionViewModel
import dev.sagor.mika.cache.CacheStorage
import dev.sagor.mika.util.AppIconManager
import dev.sagor.mika.util.MikaLogManager
import dev.sagor.mika.util.MikaStartupProfiler
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class ActiveSortSheet {
    SONGS,
    PLAYLISTS,
    ALBUMS,
    ARTISTS,
    GENRES
}

internal enum class PipActionKind {
    PREVIOUS,
    PLAY_PAUSE,
    NEXT
}

internal fun clampPipAspectRatio(aspectRatio: Float): Float {
    val valid = if (aspectRatio.isFinite() && aspectRatio > 0f) aspectRatio else (16f / 9f)
    return valid.coerceIn(0.42f, 2.39f)
}

internal fun computePipRational(aspectRatio: Float): Rational {
    val clamped = clampPipAspectRatio(aspectRatio)
    return Rational((clamped * 1000f).roundToInt().coerceIn(420, 2390), 1000)
}

internal fun selectPipActionKinds(hasVideo: Boolean, maxActions: Int): List<PipActionKind> {
    if (!hasVideo || maxActions <= 0) return emptyList()
    return when {
        maxActions >= 3 -> listOf(PipActionKind.PREVIOUS, PipActionKind.PLAY_PAUSE, PipActionKind.NEXT)
        maxActions == 2 -> listOf(PipActionKind.PLAY_PAUSE, PipActionKind.NEXT)
        else -> listOf(PipActionKind.PLAY_PAUSE)
    }
}

internal fun selectMediaPipActionKinds(hasContent: Boolean, maxActions: Int): List<PipActionKind> {
    return selectPipActionKinds(hasVideo = hasContent, maxActions = maxActions)
}

internal fun resolveUnifiedMiniSource(
    preferredSource: ActiveMiniMediaSource,
    hasAudioOrShared: Boolean,
    isAudioPlaying: Boolean,
    hasLocalVideo: Boolean,
    isLocalVideoPlaying: Boolean
): ActiveMiniMediaSource {
    fun isAvailable(source: ActiveMiniMediaSource): Boolean = when (source) {
        ActiveMiniMediaSource.NONE -> false
        ActiveMiniMediaSource.AUDIO_OR_SHARED -> hasAudioOrShared
        ActiveMiniMediaSource.LOCAL_VIDEO -> hasLocalVideo
    }

    fun isPlaying(source: ActiveMiniMediaSource): Boolean = when (source) {
        ActiveMiniMediaSource.NONE -> false
        ActiveMiniMediaSource.AUDIO_OR_SHARED -> isAudioPlaying
        ActiveMiniMediaSource.LOCAL_VIDEO -> isLocalVideoPlaying
    }

    if (!hasAudioOrShared && !hasLocalVideo) {
        return ActiveMiniMediaSource.NONE
    }

    val playingSources = buildList {
        if (hasLocalVideo && isLocalVideoPlaying) add(ActiveMiniMediaSource.LOCAL_VIDEO)
        if (hasAudioOrShared && isAudioPlaying) add(ActiveMiniMediaSource.AUDIO_OR_SHARED)
    }
    if (playingSources.isNotEmpty()) {
        if (preferredSource in playingSources) return preferredSource
        return playingSources.first()
    }

    if (isAvailable(preferredSource) && isPlaying(preferredSource)) return preferredSource
    if (isAvailable(preferredSource)) return preferredSource

    return when {
        hasLocalVideo -> ActiveMiniMediaSource.LOCAL_VIDEO
        hasAudioOrShared -> ActiveMiniMediaSource.AUDIO_OR_SHARED
        else -> ActiveMiniMediaSource.NONE
    }
}

internal fun VideoItem.toUnifiedMiniSong(): Song {
    val rawHash = ((id.hashCode().toLong() shl 16) xor contentUri.hashCode().toLong())
    val hashKey = rawHash and 0x0FFF_FFFF_FFFFL
    val libraryId = -(0x4000_0000_0000L + hashKey)
    val resolvedFolder = folderName.ifBlank { "Videos" }
    return Song(
        id = libraryId,
        title = title,
        artist = resolvedFolder,
        album = "Videos",
        albumId = -900L,
        artistId = -900L,
        durationMs = durationMs,
        contentUri = contentUri,
        filePath = "",
        folderPath = "/Videos/$resolvedFolder",
        folderName = resolvedFolder,
        mimeType = mimeType.ifBlank { "video/mp4" },
        sizeBytes = sizeBytes,
        dateAddedSec = dateAddedSec,
        dateModifiedSec = dateAddedSec,
        isFavorite = isFavorite,
        mood = mood,
        rating = rating,
        trackKey = contentUri
    )
}

private enum class ActivePipTarget {
    NONE,
    DEDICATED_VIDEO,
    SHARED_LIBRARY_VIDEO,
    AUDIO_LYRICS,
    AUDIO_ARTWORK
}

private data class PipParamsSnapshot(
    val hasVideo: Boolean,
    val isPlaying: Boolean,
    val aspectRatio: Float,
    val sourceRect: Rect?,
    val enablePipOnMinimize: Boolean = true,
    val hasAudioPip: Boolean = false
)

class MainActivity : ComponentActivity() {

    companion object {
        private const val ACTION_PIP_PREV = "dev.sagor.mika.PIP_PREV"
        private const val ACTION_PIP_PLAY_PAUSE = "dev.sagor.mika.PIP_PLAY_PAUSE"
        private const val ACTION_PIP_NEXT = "dev.sagor.mika.PIP_NEXT"
        private const val REQ_PIP_PREV = 4101
        private const val REQ_PIP_PLAY_PAUSE = 4102
        private const val REQ_PIP_NEXT = 4103
    }

    private val viewModel: MikaViewModel by viewModels()
    private val lastInteractionElapsedMs = mutableLongStateOf(SystemClock.elapsedRealtime())
    private var notificationTapEvent by mutableStateOf<Pair<NotificationTapAction, Long>?>(null)
    private var notificationSheetEvent by mutableStateOf<Pair<NotificationSheetCommand, Long>?>(null)
    private var isInPipState by mutableStateOf(false)
    private var wasFullScreenBeforePip: Boolean? = null
    private var isPipReceiverRegistered = false

    private val fullScreenVideoBounds = MutableStateFlow<Rect?>(null)
    private val volumeOverlayVisible = MutableStateFlow(false)
    private val volumeOverlayPct = MutableStateFlow(100)
    private var volumeOverlayHideJob: kotlinx.coroutines.Job? = null

    private fun readCurrentCombinedVolumePct(): Int {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
        val curVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: maxVol
        val sc = viewModel.activeSoundControl.value
        return MikaVolumeBoostMath.computeVolumePct(
            systemVol = curVol,
            maxSystemVol = maxVol,
            loudnessEnabled = sc.loudnessEnhancerEnabled,
            preAmpDb = sc.preAmpDb
        )
    }

    private fun applyCombinedVolumePct(targetPct: Int) {
        val clamped = targetPct.coerceIn(0, 200)
        volumeOverlayPct.value = clamped
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager != null) {
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val targetSysVol = MikaVolumeBoostMath.volumePctToSystemVolume(clamped, maxVol)
            runCatching {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetSysVol, 0)
            }
        }
        val boostDb = MikaVolumeBoostMath.volumePctToBoostPreAmpDb(clamped)
        val shouldBoost = clamped > 100 && boostDb > 0.05f
        val curSc = viewModel.activeSoundControl.value
        if (curSc.loudnessEnhancerEnabled != shouldBoost ||
            kotlin.math.abs(curSc.preAmpDb - boostDb) > 0.05f
        ) {
            viewModel.setSoundControl(
                curSc.copy(
                    loudnessEnhancerEnabled = shouldBoost,
                    preAmpDb = boostDb
                )
            )
        }
        showVolumeOverlayTemporarily()
    }

    private fun showVolumeOverlayTemporarily() {
        volumeOverlayVisible.value = true
        volumeOverlayHideJob?.cancel()
        volumeOverlayHideJob = lifecycleScope.launch {
            kotlinx.coroutines.delay(2400L)
            volumeOverlayVisible.value = false
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                val basePct = if (volumeOverlayVisible.value) {
                    volumeOverlayPct.value
                } else {
                    readCurrentCombinedVolumePct()
                }
                val step = if (code == KeyEvent.KEYCODE_VOLUME_UP) 5 else -5
                applyCombinedVolumePct(basePct + step)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun resolveActivePipTarget(
        vs: VideoPlaybackUiState = viewModel.videoState.value,
        ps: PlaybackUiState = viewModel.playbackState.value,
        enabledPipModes: Set<PipContentMode> = viewModel.settings.value.enabledPipModes,
        hasLyrics: Boolean = !viewModel.currentLyrics.value?.lines.isNullOrEmpty()
    ): ActivePipTarget = when {
        vs.currentVideo != null -> ActivePipTarget.DEDICATED_VIDEO
        ps.currentSong?.isVideoTrack() == true && !vs.isFullScreenOpen -> ActivePipTarget.SHARED_LIBRARY_VIDEO
        ps.currentSong != null -> when {
            PipContentMode.LYRICS in enabledPipModes &&
                (hasLyrics || PipContentMode.ARTWORK !in enabledPipModes) -> ActivePipTarget.AUDIO_LYRICS
            PipContentMode.ARTWORK in enabledPipModes -> ActivePipTarget.AUDIO_ARTWORK
            else -> ActivePipTarget.NONE
        }
        else -> ActivePipTarget.NONE
    }

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (resolveActivePipTarget()) {
                ActivePipTarget.DEDICATED_VIDEO -> when (intent?.action) {
                    ACTION_PIP_PREV -> viewModel.skipSharedQueueFromFullVideo(-1)
                    ACTION_PIP_PLAY_PAUSE -> viewModel.videoPlaybackController.togglePlayPause()
                    ACTION_PIP_NEXT -> viewModel.skipSharedQueueFromFullVideo(1)
                }
                ActivePipTarget.SHARED_LIBRARY_VIDEO,
                ActivePipTarget.AUDIO_LYRICS,
                ActivePipTarget.AUDIO_ARTWORK -> when (intent?.action) {
                    ACTION_PIP_PREV -> viewModel.playbackController.skipPrevious()
                    ACTION_PIP_PLAY_PAUSE -> viewModel.playbackController.togglePlayPause()
                    ACTION_PIP_NEXT -> viewModel.playbackController.skipNext()
                }
                ActivePipTarget.NONE -> Unit
            }
        }
    }

    private fun markActivityInteraction() {
        lastInteractionElapsedMs.longValue = SystemClock.elapsedRealtime()
        (application as? MikaApplication)?.markUserInteraction()
    }

    private fun handleNotificationTapIntent(intent: Intent?) {
        MikaPlaybackService.parseNotificationTapAction(intent)?.let { action ->
            notificationTapEvent = action to SystemClock.elapsedRealtimeNanos()
        }
        when (intent?.getStringExtra(MikaPlaybackService.EXTRA_NOTIFICATION_SHEET_ACTION)) {
            "SLEEP_TIMER" -> {
                notificationSheetEvent = NotificationSheetCommand.OPEN_SLEEP_TIMER to SystemClock.elapsedRealtimeNanos()
            }
            "ADD_TO_PLAYLIST" -> {
                notificationSheetEvent = NotificationSheetCommand.OPEN_ADD_TO_PLAYLIST to SystemClock.elapsedRealtimeNanos()
            }
        }
    }

    private fun performAutoKillShutdown() {
        stopService(Intent(this, MikaPlaybackService::class.java))
        finishAndRemoveTask()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        MikaStartupProfiler.markActivityOnCreateStart()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        markActivityInteraction()
        handleNotificationTapIntent(intent)
        handleIncomingMediaIntent(intent)
        val decorView = window?.decorView
        if (decorView != null) {
            val observer = decorView.viewTreeObserver
            if (observer.isAlive) {
                observer.addOnDrawListener(object : ViewTreeObserver.OnDrawListener {
                    private var fired = false
                    override fun onDraw() {
                        if (fired) return
                        fired = true
                        viewModel.onFirstFrameRendered()
                        decorView.post {
                            if (decorView.viewTreeObserver.isAlive) {
                                decorView.viewTreeObserver.removeOnDrawListener(this)
                            }
                        }
                    }
                })
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                (application as? MikaApplication)?.idleAutoKillEvents?.collect {
                    performAutoKillShutdown()
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    combine(
                        viewModel.videoState
                            .map { Triple(it.currentVideo?.id, it.isPlaying, it.isFullScreenOpen) }
                            .distinctUntilChanged(),
                        viewModel.playbackState
                            .map { Triple(it.currentSong != null, it.currentSong?.isVideoTrack() == true, it.isPlaying) }
                            .distinctUntilChanged(),
                        combine(viewModel.videoAspectRatio, viewModel.playbackVideoAspectRatio) { vRatio, pRatio ->
                            vRatio to pRatio
                        },
                        combine(
                            fullScreenVideoBounds,
                            viewModel.currentLyrics.map { !it?.lines.isNullOrEmpty() }.distinctUntilChanged()
                        ) { bounds, hasLyrics -> bounds to hasLyrics },
                        viewModel.settings
                            .map { it.enablePipOnMinimize to it.enabledPipModes }
                            .distinctUntilChanged()
                    ) { (videoId, videoPlaying, isFullScreen), (hasAudioSong, hasSharedVideo, sharedPlaying), (vRatio, pRatio), (fullBounds, hasLyrics), (enablePipOnMinimize, enabledPipModes) ->
                        val hasDedicated = videoId != null
                        val hasAnyVideo = hasDedicated || (hasSharedVideo && !isFullScreen)
                        val allowAudioPip = !hasAnyVideo && hasAudioSong &&
                            (PipContentMode.LYRICS in enabledPipModes || PipContentMode.ARTWORK in enabledPipModes)
                        val isAnyPlaying = if (hasDedicated) videoPlaying else sharedPlaying
                        val ratio = when {
                            hasDedicated -> vRatio
                            hasAnyVideo -> pRatio
                            else -> 1f
                        }
                        val allowVideoMinimize = enablePipOnMinimize || PipContentMode.VIDEO in enabledPipModes
                        val autoEnterPip = when {
                            hasAnyVideo -> allowVideoMinimize
                            allowAudioPip -> true
                            else -> false
                        }
                        PipParamsSnapshot(
                            hasVideo = hasAnyVideo,
                            isPlaying = isAnyPlaying,
                            aspectRatio = ratio,
                            sourceRect = when {
                                !hasAnyVideo -> null
                                hasDedicated && isFullScreen -> fullBounds
                                else -> null
                            },
                            enablePipOnMinimize = autoEnterPip,
                            hasAudioPip = allowAudioPip
                        )
                    }.distinctUntilChanged().collect { snapshot ->
                        updatePictureInPictureParams(snapshot)
                    }
                }
            }
        }

        @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            MikaAppRoot(
                viewModel = viewModel,
                lastInteractionElapsedMs = lastInteractionElapsedMs.longValue,
                notificationTapEvent = notificationTapEvent,
                notificationSheetEvent = notificationSheetEvent,
                isInPipMode = isInPipState,
                windowWidthSizeClass = windowSizeClass.widthSizeClass,
                onEnterPip = ::enterVideoPipMode,
                onFullScreenVideoBoundsChanged = { fullScreenVideoBounds.value = it },
                onTouchActivity = ::markActivityInteraction,
                onAutoCloseInactiveApp = ::performAutoKillShutdown,
                volumeOverlayVisibleFlow = volumeOverlayVisible,
                volumeOverlayPctFlow = volumeOverlayPct,
                onSetCombinedVolumePct = ::applyCombinedVolumePct,
                onVolumeOverlayInteract = ::showVolumeOverlayTemporarily
            )
        }
        MikaStartupProfiler.markActivityOnCreateEnd()
    }

    private fun registerPipActionReceiver() {
        if (isPipReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_PREV)
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_NEXT)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                pipActionReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isPipReceiverRegistered = true
        }.onFailure { throwable ->
            MikaLogManager.log("PiP", "Failed to register PiP BroadcastReceiver", throwable)
        }
    }

    private fun unregisterPipActionReceiver() {
        if (!isPipReceiverRegistered) return
        runCatching {
            unregisterReceiver(pipActionReceiver)
        }.onFailure { throwable ->
            MikaLogManager.log("PiP", "Failed to unregister PiP BroadcastReceiver", throwable)
        }
        isPipReceiverRegistered = false
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildPipRemoteAction(kind: PipActionKind, isPlaying: Boolean): RemoteAction {
        val actionName: String
        val reqCode: Int
        val iconRes: Int
        val title: String
        when (kind) {
            PipActionKind.PREVIOUS -> {
                actionName = ACTION_PIP_PREV
                reqCode = REQ_PIP_PREV
                iconRes = R.drawable.ic_pip_prev
                title = getString(R.string.pip_action_previous)
            }
            PipActionKind.PLAY_PAUSE -> {
                actionName = ACTION_PIP_PLAY_PAUSE
                reqCode = REQ_PIP_PLAY_PAUSE
                iconRes = if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play
                title = getString(if (isPlaying) R.string.pip_action_pause else R.string.pip_action_play)
            }
            PipActionKind.NEXT -> {
                actionName = ACTION_PIP_NEXT
                reqCode = REQ_PIP_NEXT
                iconRes = R.drawable.ic_pip_next
                title = getString(R.string.pip_action_next)
            }
        }
        val intent = Intent(actionName).setPackage(packageName)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val icon = Icon.createWithResource(this, iconRes)
        return RemoteAction(icon, title, title, pendingIntent)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildVideoPipParams(snapshot: PipParamsSnapshot): PictureInPictureParams {
        val rational = computePipRational(snapshot.aspectRatio)
        val builder = PictureInPictureParams.Builder().setAspectRatio(rational)
        snapshot.sourceRect?.let { rect ->
            if (!rect.isEmpty && rect.width() > 0 && rect.height() > 0) {
                builder.setSourceRectHint(rect)
            }
        }
        val maxActions = runCatching { maxNumPictureInPictureActions }.getOrDefault(3)
        val hasAnyPip = snapshot.hasVideo || snapshot.hasAudioPip
        val actions = selectMediaPipActionKinds(hasAnyPip, maxActions)
            .map { buildPipRemoteAction(it, snapshot.isPlaying) }
        builder.setActions(actions)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(hasAnyPip && snapshot.isPlaying && snapshot.enablePipOnMinimize)
            builder.setSeamlessResizeEnabled(false)
        }
        return builder.build()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun updatePictureInPictureParams(snapshot: PipParamsSnapshot) {
        runCatching {
            setPictureInPictureParams(buildVideoPipParams(snapshot))
        }.onFailure { throwable ->
            MikaLogManager.log("PiP", "Failed to update PiP params", throwable)
        }
    }

    private fun currentPipSourceRect(vs: VideoPlaybackUiState): Rect? = when {
        vs.currentVideo != null && vs.isFullScreenOpen -> fullScreenVideoBounds.value
        else -> null
    }

    private fun enterVideoPipMode() {
        val vs = viewModel.videoState.value
        val ps = viewModel.playbackState.value
        val target = resolveActivePipTarget(vs, ps)
        if (target == ActivePipTarget.NONE) return
        val isVideoTarget = target == ActivePipTarget.DEDICATED_VIDEO || target == ActivePipTarget.SHARED_LIBRARY_VIDEO
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            !packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            MikaLogManager.log("PiP", "Picture-in-Picture not supported on this device")
            when (target) {
                ActivePipTarget.DEDICATED_VIDEO -> viewModel.videoPlaybackController.pause()
                ActivePipTarget.SHARED_LIBRARY_VIDEO -> viewModel.playbackController.pausePlayback()
                ActivePipTarget.AUDIO_LYRICS, ActivePipTarget.AUDIO_ARTWORK, ActivePipTarget.NONE -> Unit
            }
            return
        }
        if (isInPictureInPictureMode || isInPipState) return

        wasFullScreenBeforePip = if (target == ActivePipTarget.DEDICATED_VIDEO) vs.isFullScreenOpen else null
        val snapshot = PipParamsSnapshot(
            hasVideo = isVideoTarget,
            isPlaying = if (target == ActivePipTarget.DEDICATED_VIDEO) vs.isPlaying else ps.isPlaying,
            aspectRatio = when (target) {
                ActivePipTarget.DEDICATED_VIDEO -> viewModel.videoAspectRatio.value
                ActivePipTarget.SHARED_LIBRARY_VIDEO -> viewModel.playbackVideoAspectRatio.value
                ActivePipTarget.AUDIO_LYRICS, ActivePipTarget.AUDIO_ARTWORK, ActivePipTarget.NONE -> 1f
            },
            sourceRect = if (target == ActivePipTarget.DEDICATED_VIDEO) currentPipSourceRect(vs) else null,
            hasAudioPip = !isVideoTarget
        )
        val entered = runCatching {
            enterPictureInPictureMode(buildVideoPipParams(snapshot))
        }.onFailure { throwable ->
            MikaLogManager.log("PiP", "enterPictureInPictureMode failed", throwable)
        }.getOrDefault(false)

        if (!entered) {
            MikaLogManager.log("PiP", "enterPictureInPictureMode returned false")
            when (target) {
                ActivePipTarget.DEDICATED_VIDEO -> viewModel.videoPlaybackController.pause()
                ActivePipTarget.SHARED_LIBRARY_VIDEO -> viewModel.playbackController.pausePlayback()
                ActivePipTarget.AUDIO_LYRICS, ActivePipTarget.AUDIO_ARTWORK, ActivePipTarget.NONE -> Unit
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val vs = viewModel.videoState.value
        val ps = viewModel.playbackState.value
        val curSettings = viewModel.settings.value
        val target = resolveActivePipTarget(vs, ps, curSettings.enabledPipModes)
        val targetPlaying = when (target) {
            ActivePipTarget.DEDICATED_VIDEO -> vs.isPlaying
            ActivePipTarget.SHARED_LIBRARY_VIDEO,
            ActivePipTarget.AUDIO_LYRICS,
            ActivePipTarget.AUDIO_ARTWORK -> ps.isPlaying
            ActivePipTarget.NONE -> false
        }
        val isAutoEnterAllowed = when (target) {
            ActivePipTarget.DEDICATED_VIDEO,
            ActivePipTarget.SHARED_LIBRARY_VIDEO -> curSettings.enablePipOnMinimize || PipContentMode.VIDEO in curSettings.enabledPipModes
            ActivePipTarget.AUDIO_LYRICS,
            ActivePipTarget.AUDIO_ARTWORK -> true
            ActivePipTarget.NONE -> false
        }
        if (!isInPictureInPictureMode &&
            !isInPipState &&
            target != ActivePipTarget.NONE &&
            targetPlaying &&
            isAutoEnterAllowed
        ) {
            enterVideoPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.videoPlaybackController.clearCurrentSurface("onPictureInPictureModeChanged($isInPictureInPictureMode)")
        viewModel.playbackController.clearVideoSurface("onPictureInPictureModeChanged($isInPictureInPictureMode)")
        isInPipState = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            if (wasFullScreenBeforePip == null && viewModel.videoState.value.currentVideo != null) {
                wasFullScreenBeforePip = viewModel.videoState.value.isFullScreenOpen
            }
        } else {
            val closedFromPip = !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            if (closedFromPip) {
                when (resolveActivePipTarget()) {
                    ActivePipTarget.DEDICATED_VIDEO -> {
                        MikaLogManager.log("PiP", "PiP dismissed by user; pausing video")
                        viewModel.videoPlaybackController.pause()
                    }
                    ActivePipTarget.SHARED_LIBRARY_VIDEO -> {
                        MikaLogManager.log("PiP", "PiP dismissed by user; pausing video")
                        viewModel.playbackController.pausePlayback()
                    }
                    ActivePipTarget.AUDIO_LYRICS, ActivePipTarget.AUDIO_ARTWORK, ActivePipTarget.NONE -> Unit
                }
            }
            wasFullScreenBeforePip?.let { restoreFullScreen ->
                if (viewModel.videoState.value.currentVideo != null) {
                    viewModel.videoPlaybackController.setFullScreen(restoreFullScreen)
                }
            }
            wasFullScreenBeforePip = null
        }
        viewModel.videoPlaybackController.logAttachedSurfaceCount("afterOnPipChanged($isInPictureInPictureMode)")
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        viewModel.videoPlaybackController.logAttachedSurfaceCount("onConfigurationChanged(orientation=${newConfig.orientation})")
    }

    override fun onStart() {
        super.onStart()
        markActivityInteraction()
        registerPipActionReceiver()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        markActivityInteraction()
    }

    override fun onResume() {
        super.onResume()
        markActivityInteraction()
        viewModel.syncMediaPermissionsOnResume(
            audioGranted = MediaScanner.hasAudioPermission(this),
            videoGranted = MediaScanner.hasVideoPermission(this)
        )
        if (dev.sagor.mika.util.AppStorageManager.hasAllFilesAccess()) {
            dev.sagor.mika.util.AppStorageManager.ensureDefaultSubfolders()
        }
        viewModel.videoPlaybackController.logAttachedSurfaceCount("onResume")
    }

    override fun onPause() {
        if (!isInPictureInPictureMode && !isInPipState) {
            viewModel.videoPlaybackController.clearCurrentSurface("onPause")
            viewModel.playbackController.clearVideoSurface("onPause")
        } else {
            viewModel.videoPlaybackController.logAttachedSurfaceCount("onPause(inPip)")
        }
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        unregisterPipActionReceiver()
        viewModel.playbackController.flushPlaybackStateForBackground()
        viewModel.videoPlaybackController.flushPlaybackProgress()
        val shouldPauseVideo = !isChangingConfigurations &&
            !isInPictureInPictureMode &&
            viewModel.videoState.value.isPlaying
        if (shouldPauseVideo) {
            MikaLogManager.log("PiP", "Activity stopped outside PiP; pausing video")
            viewModel.videoPlaybackController.pause()
        }
        if (!isInPictureInPictureMode) {
            viewModel.videoPlaybackController.clearCurrentSurface("onStop")
            viewModel.playbackController.clearVideoSurface("onStop")
        }
    }

    override fun onDestroy() {
        unregisterPipActionReceiver()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        markActivityInteraction()
        handleNotificationTapIntent(intent)
        handleIncomingMediaIntent(intent)
    }

    private fun handleIncomingMediaIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                val mime = intent.type ?: contentResolver.getType(uri)
                if (mime?.startsWith("video/") == true) {
                    viewModel.playExternalVideoUri(uri)
                } else {
                    viewModel.importAudioUri(uri)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MikaAppRoot(
    viewModel: MikaViewModel,
    lastInteractionElapsedMs: Long = SystemClock.elapsedRealtime(),
    notificationTapEvent: Pair<NotificationTapAction, Long>? = null,
    notificationSheetEvent: Pair<NotificationSheetCommand, Long>? = null,
    isInPipMode: Boolean = false,
    windowWidthSizeClass: WindowWidthSizeClass? = null,
    onEnterPip: (() -> Unit)? = null,
    onFullScreenVideoBoundsChanged: (Rect?) -> Unit = {},
    onTouchActivity: () -> Unit = {},
    onAutoCloseInactiveApp: () -> Unit = {},
    volumeOverlayVisibleFlow: StateFlow<Boolean> = remember { MutableStateFlow(false) },
    volumeOverlayPctFlow: StateFlow<Int> = remember { MutableStateFlow(100) },
    onSetCombinedVolumePct: (Int) -> Unit = {},
    onVolumeOverlayInteract: () -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    val appInstance = context.applicationContext as? MikaApplication
    val activeMiniSourceFlow = remember(appInstance) {
        appInstance?.activeMiniMediaSource ?: MutableStateFlow(ActiveMiniMediaSource.NONE)
    }
    val preferredMiniSource by activeMiniSourceFlow.collectAsStateWithLifecycle()
    val songActionViewModel: SongActionViewModel = viewModel()
    val songActionState by songActionViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        withFrameNanos { }
        MikaStartupProfiler.markFirstComposeRendered()
        viewModel.onFirstFrameRendered()
    }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val lastPlayedAlbumId by viewModel.lastPlayedAlbumId.collectAsStateWithLifecycle()
    val lastPlayedArtistId by viewModel.lastPlayedArtistId.collectAsStateWithLifecycle()
    val lastPlayedGenreName by viewModel.lastPlayedGenreName.collectAsStateWithLifecycle()
    val lastPlayedPlaylistKey by viewModel.lastPlayedPlaylistKey.collectAsStateWithLifecycle()
    val activeSoundControl by viewModel.activeSoundControl.collectAsStateWithLifecycle()
    val artworkColors by viewModel.currentArtworkColors.collectAsStateWithLifecycle()
    val brightArtworkColors by viewModel.currentBrightArtworkColors.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val liveStreamMetadata by viewModel.playbackController.liveStreamMetadata.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val sleepTimerState by viewModel.sleepTimerState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()
    val hasVideoPermission by viewModel.hasVideoPermission.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val allSongs by viewModel.sortedSongs.collectAsStateWithLifecycle()
    val librarySongs by viewModel.librarySongs.collectAsStateWithLifecycle()
    val rawSongs by viewModel.rawSongs.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    val mostPlayed by viewModel.mostPlayed.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val lyricsSongs by viewModel.lyricsSongs.collectAsStateWithLifecycle()
    val favoriteSongIds by viewModel.favoriteSongIds.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val sortedPlaylists by viewModel.sortedPlaylists.collectAsStateWithLifecycle()
    val smartPlaylists by viewModel.smartPlaylists.collectAsStateWithLifecycle()
    val unifiedPlaylists by viewModel.unifiedPlaylists.collectAsStateWithLifecycle()
    val allPlaylistNamesLowercase by viewModel.allPlaylistNamesLowercase.collectAsStateWithLifecycle()
    val smartScopeOptions by viewModel.smartScopeOptions.collectAsStateWithLifecycle()
    val recentPlaylists by viewModel.recentlyPlayedPlaylists.collectAsStateWithLifecycle()
    val trashedSongs by viewModel.trashedSongs.collectAsStateWithLifecycle()
    val hiddenSongs by viewModel.hiddenSongs.collectAsStateWithLifecycle()
    val hiddenVideos by viewModel.hiddenVideos.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    val genreSortField by viewModel.genreSortField.collectAsStateWithLifecycle()
    val genreSortDirection by viewModel.genreSortDirection.collectAsStateWithLifecycle()
    val allFolders by viewModel.allFolders.collectAsStateWithLifecycle()
    val folderBrowserState by viewModel.folderBrowserState.collectAsStateWithLifecycle()
    val folderSortField by viewModel.folderSortField.collectAsStateWithLifecycle()
    val folderSortDirection by viewModel.folderSortDirection.collectAsStateWithLifecycle()
    val selectedSongIds by viewModel.selectedSongIds.collectAsStateWithLifecycle()
    val currentLyrics by viewModel.currentLyrics.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val transferProgress by viewModel.transferProgress.collectAsStateWithLifecycle()
    val videoState by viewModel.videoState.collectAsStateWithLifecycle()
    val videoAspectRatio by viewModel.videoAspectRatio.collectAsStateWithLifecycle()
    val hasMeasuredVideoAspectRatio by viewModel.hasMeasuredVideoAspectRatio.collectAsStateWithLifecycle()
    val videoPlaybackError by viewModel.videoPlaybackError.collectAsStateWithLifecycle()
    val videoAudioTracks by viewModel.videoAudioTracks.collectAsStateWithLifecycle()
    val videoSubtitleTracks by viewModel.videoSubtitleTracks.collectAsStateWithLifecycle()
    val videoResumedBanner by viewModel.videoResumedBanner.collectAsStateWithLifecycle()
    val playbackVideoAspectRatio by viewModel.playbackVideoAspectRatio.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val isLoadingVideos by viewModel.isLoadingVideos.collectAsStateWithLifecycle()
    val videoSortField by viewModel.videoSortField.collectAsStateWithLifecycle()
    val videoSortDirection by viewModel.videoSortDirection.collectAsStateWithLifecycle()
    val pendingSystemTrashRequest by viewModel.pendingSystemTrashRequest.collectAsStateWithLifecycle()
    val pendingTagWriteRequest by viewModel.pendingTagWriteRequest.collectAsStateWithLifecycle()
    val legacyCustomCoversCount by viewModel.legacyCustomCoversCount.collectAsStateWithLifecycle()
    val legacyCustomCoversFailed by viewModel.legacyCustomCoversFailed.collectAsStateWithLifecycle()
    val pendingSystemVideoTrashRequest by viewModel.pendingSystemVideoTrashRequest.collectAsStateWithLifecycle()
    val pendingSystemVideoDeleteRequest by viewModel.pendingSystemVideoDeleteRequest.collectAsStateWithLifecycle()
    val pendingSystemTransferDeleteRequest by viewModel.pendingSystemTransferDeleteRequest.collectAsStateWithLifecycle()
    val pendingSystemWriteRequest by viewModel.pendingSystemWriteRequest.collectAsStateWithLifecycle()
    val trashedVideos by viewModel.trashedVideos.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }
    LaunchedEffect(playbackState.errorMessage) {
        playbackState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.playbackController.clearError()
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.undoSnackbarEvents.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                event.onUndo()
            }
        }
    }

    // Automatically close the app after configured idle minutes of inactivity when playback is stopped
    var lastPlaybackActiveElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(playbackState.isPlaying, videoState.isPlaying, settings.autoKillIdleMinutes) {
        lastPlaybackActiveElapsedMs = SystemClock.elapsedRealtime()
        val idleMinutes = settings.autoKillIdleMinutes
        if (playbackState.isPlaying || videoState.isPlaying) {
            onTouchActivity()
        } else if (idleMinutes > 0) {
            val idleTimeoutMs = idleMinutes.toLong() * 60_000L
            val pollIntervalMs = minOf(30_000L, idleTimeoutMs).coerceAtLeast(1_000L)
            while (true) {
                delay(pollIntervalMs)
                val latestActivityMs = maxOf(lastInteractionElapsedMs, lastPlaybackActiveElapsedMs)
                if (SystemClock.elapsedRealtime() - latestActivityMs >= idleTimeoutMs &&
                    !playbackState.isPlaying &&
                    !videoState.isPlaying
                ) {
                    onAutoCloseInactiveApp()
                    break
                }
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val audioGranted = grants[MediaScanner.requiredAudioPermission()] == true ||
            MediaScanner.hasAudioPermission(context)
        val videoGranted = grants[MediaScanner.requiredVideoPermission()] == true ||
            MediaScanner.hasVideoPermission(context)
        viewModel.onPermissionChanged(audioGranted)
        viewModel.onVideoPermissionChanged(videoGranted)
    }

    val requestAudioPermissions = {
        val perms = buildList {
            addAll(MediaScanner.requiredMediaPermissions())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.distinct().toTypedArray()
        audioPermissionLauncher.launch(perms)
    }

    LaunchedEffect(Unit) {
        if (!hasAudioPermission || !hasVideoPermission) {
            requestAudioPermissions()
        }
    }

    val importAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importAudioUri(it) }
    }

    val importLyricsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importLyricsUri(it) }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        uri?.let { viewModel.exportBackupToUri(it) }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.inspectBackupUri(it) }
    }

    val pickVideosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onVideosPicked(uris)
        }
    }

    val pickVideoFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        treeUri?.let { viewModel.onVideoFolderPicked(it) }
    }

    val backupLocationTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        treeUri?.let { viewModel.setDefaultBackupLocation(it) }
    }

    val pickCustomBgImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val savedUri = withContext(Dispatchers.IO) {
                    runCatching {
                        val bgDir = CacheStorage.backgroundsDir(context)
                        bgDir.listFiles()
                            ?.filter { it.name.startsWith("player_bg_custom_") }
                            ?.forEach { it.delete() }
                        context.filesDir.listFiles()
                            ?.filter { it.name.startsWith("player_bg_custom_") }
                            ?.forEach { it.delete() }
                        val destFile = File(bgDir, "player_bg_custom_${System.currentTimeMillis()}.jpg")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            destFile.outputStream().use { output -> input.copyTo(output) }
                        }
                        Uri.fromFile(destFile).toString()
                    }.getOrNull()
                }
                if (savedUri != null) {
                    viewModel.setPlayerBackground(mode = PlayerBackgroundMode.CUSTOM, customUri = savedUri)
                }
            }
        }
    }

    var pendingOsDeleteSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    val permanentDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingOsDeleteSongs.isNotEmpty()) {
            viewModel.finalizePermanentDelete(pendingOsDeleteSongs, deletedBySystemPrompt = true)
        }
        pendingOsDeleteSongs = emptyList()
    }

    val triggerPermanentDelete: (List<Song>) -> Unit = { targets ->
        if (targets.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val mediaUris = targets.filter { it.id > 0L }.map { Uri.parse(it.contentUri) }
                if (mediaUris.isNotEmpty()) {
                    pendingOsDeleteSongs = targets
                    runCatching {
                        val pi = MediaStore.createDeleteRequest(context.contentResolver, mediaUris)
                        permanentDeleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                    }.onFailure {
                        pendingOsDeleteSongs = emptyList()
                        viewModel.finalizePermanentDelete(targets, deletedBySystemPrompt = false)
                    }
                } else {
                    viewModel.finalizePermanentDelete(targets, deletedBySystemPrompt = false)
                }
            } else {
                viewModel.finalizePermanentDelete(targets, deletedBySystemPrompt = false)
            }
        }
    }

    val systemTrashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.completeSystemTrashRequest(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(pendingSystemTrashRequest) {
        val req = pendingSystemTrashRequest ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val mediaUris = req.songs
                .filter { it.id > 0L && it.contentUri.startsWith("content://media/") }
                .map { Uri.parse(it.contentUri) }
            if (mediaUris.isNotEmpty()) {
                runCatching {
                    val pi = MediaStore.createTrashRequest(context.contentResolver, mediaUris, req.isTrash)
                    systemTrashLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                }.onFailure {
                    viewModel.completeSystemTrashRequest(false)
                }
            } else {
                viewModel.completeSystemTrashRequest(true)
            }
        } else {
            viewModel.completeSystemTrashRequest(true)
        }
    }

    val tagWritePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.completePendingTagWriteRequest(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(pendingTagWriteRequest) {
        val req = pendingTagWriteRequest ?: return@LaunchedEffect
        val mediaUris = req.uris.filter { it.scheme == "content" }
        if (mediaUris.isEmpty()) {
            viewModel.completePendingTagWriteRequest(false)
            return@LaunchedEffect
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val pi = MediaStore.createWriteRequest(context.contentResolver, mediaUris)
                tagWritePermissionLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            }.onFailure {
                viewModel.completePendingTagWriteRequest(false)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && req.recoverable != null) {
            runCatching {
                tagWritePermissionLauncher.launch(
                    IntentSenderRequest.Builder(req.recoverable.userAction.actionIntent.intentSender).build()
                )
            }.onFailure {
                viewModel.completePendingTagWriteRequest(false)
            }
        } else {
            viewModel.completePendingTagWriteRequest(false)
        }
    }

    val systemVideoDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.completeSystemVideoDeleteRequest(accepted = result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(pendingSystemVideoDeleteRequest) {
        val req = pendingSystemVideoDeleteRequest ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (req.mediaStoreUris.isNotEmpty()) {
                runCatching {
                    val pi = MediaStore.createDeleteRequest(context.contentResolver, req.mediaStoreUris)
                    systemVideoDeleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                }.onFailure {
                    viewModel.completeSystemVideoDeleteRequest(accepted = false, forceLocalFallback = true)
                }
            } else {
                viewModel.completeSystemVideoDeleteRequest(accepted = false, forceLocalFallback = true)
            }
        } else {
            viewModel.completeSystemVideoDeleteRequest(accepted = false, forceLocalFallback = true)
        }
    }

    val systemVideoTrashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.completeSystemVideoTrashRequest(accepted = result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(pendingSystemVideoTrashRequest) {
        val req = pendingSystemVideoTrashRequest ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val mediaUris = req.mediaStoreUris
            if (mediaUris.isNotEmpty()) {
                runCatching {
                    val pi = MediaStore.createTrashRequest(context.contentResolver, mediaUris, req.isTrash)
                    systemVideoTrashLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                }.onFailure {
                    viewModel.completeSystemVideoTrashRequest(accepted = false, fallbackLocalOnFailure = true)
                }
            } else {
                viewModel.completeSystemVideoTrashRequest(accepted = true)
            }
        } else {
            viewModel.completeSystemVideoTrashRequest(accepted = true)
        }
    }

    val systemWriteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.completePendingFileRename(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(pendingSystemWriteRequest) {
        val req = pendingSystemWriteRequest ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(req.mediaUri))
                systemWriteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            }.onFailure {
                viewModel.completePendingFileRename(false)
            }
        } else {
            viewModel.completePendingFileRename(false)
        }
    }

    val systemTransferDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val req = pendingSystemTransferDeleteRequest
        val isBatched = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && (req?.mediaStoreUris?.isNotEmpty() == true)
        viewModel.completeSystemTransferDeleteRequest(
            accepted = result.resultCode == Activity.RESULT_OK,
            isBatched = isBatched
        )
    }

    LaunchedEffect(pendingSystemTransferDeleteRequest) {
        val req = pendingSystemTransferDeleteRequest ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && req.mediaStoreUris.isNotEmpty()) {
            runCatching {
                val pi = MediaStore.createDeleteRequest(context.contentResolver, req.mediaStoreUris)
                systemTransferDeleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            }.onFailure {
                viewModel.completeSystemTransferDeleteRequest(accepted = false, isBatched = true)
            }
        } else if (req.recoverableItems.isNotEmpty()) {
            val currentItem = req.recoverableItems.getOrNull(req.currentIndex)
            if (currentItem != null) {
                runCatching {
                    systemTransferDeleteLauncher.launch(IntentSenderRequest.Builder(currentItem.intentSender).build())
                }.onFailure {
                    viewModel.completeSystemTransferDeleteRequest(accepted = false, isBatched = false)
                }
            } else {
                viewModel.completeSystemTransferDeleteRequest(accepted = false, isBatched = false)
            }
        } else if (req.recoverableSenders.isNotEmpty()) {
            runCatching {
                systemTransferDeleteLauncher.launch(IntentSenderRequest.Builder(req.recoverableSenders.first()).build())
            }.onFailure {
                viewModel.completeSystemTransferDeleteRequest(accepted = false, isBatched = true)
            }
        } else {
            viewModel.completeSystemTransferDeleteRequest(accepted = false, isBatched = true)
        }
    }

    // 1:1 Interactive Finger-Follow Player Expansion State (0f = MiniPlayer, 1f = FullPlayer)
    val playerExpansion = remember { Animatable(0f) }
    val playerSpringSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }
    fun openFullPlayer() {
        coroutineScope.launch { playerExpansion.animateTo(1f, playerSpringSpec) }
    }
    fun minimizeFullPlayer() {
        coroutineScope.launch { playerExpansion.animateTo(0f, playerSpringSpec) }
    }

    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showPlayerBackgroundDialog by remember { mutableStateOf(false) }
    var showBottomNavCustomizer by remember { mutableStateOf(false) }
    var externalTabRetapTrigger by remember { mutableIntStateOf(0) }
    var homeScrollToTopTrigger by remember { mutableIntStateOf(0) }
    var foldersScrollToTopTrigger by remember { mutableIntStateOf(0) }
    var playlistsScrollToTopTrigger by remember { mutableIntStateOf(0) }
    var videosScrollToTopTrigger by remember { mutableIntStateOf(0) }
    var showSoundControlFromPlayer by rememberSaveable { mutableStateOf(false) }
    var activeSortSheet by remember { mutableStateOf<ActiveSortSheet?>(null) }
    var infoSong by remember { mutableStateOf<Song?>(null) }
    var rateMoodSong by remember { mutableStateOf<Song?>(null) }
    var rateMoodVideo by remember { mutableStateOf<VideoItem?>(null) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }
    var tagEditorSongs by remember { mutableStateOf<List<Song>?>(null) }
    var tagEditorVideos by remember { mutableStateOf<List<VideoItem>?>(null) }
    var renameTargetSong by remember { mutableStateOf<Song?>(null) }
    var playlistSongIdsToAdd by remember { mutableStateOf<List<Long>?>(null) }
    var folderTransferSongs by remember { mutableStateOf<List<Song>?>(null) }
    var folderTransferVideos by remember { mutableStateOf<List<VideoItem>?>(null) }
    var folderTransferInitialMove by remember { mutableStateOf(false) }
    var customTransferTreeUri by remember { mutableStateOf<String?>(null) }
    var customTransferTreeLabel by remember { mutableStateOf<String?>(null) }
    var returnToFullPlayerAfterVideoExit by remember { mutableStateOf(false) }
    var showFloatingOverlayMiniPlayer by remember { mutableStateOf(false) }
    var listArtworkViewerSong by remember { mutableStateOf<Song?>(null) }
    var isVideoSelectionActive by remember { mutableStateOf(false) }
    var showCreateSmartPlaylist by remember { mutableStateOf(false) }
    var editingSmartPlaylist by remember { mutableStateOf<SmartPlaylist?>(null) }
    var cachedExitVideoState by remember { mutableStateOf<VideoPlaybackUiState?>(null) }

    val isFullVideoActive = !isInPipMode && videoState.currentVideo != null && videoState.isFullScreenOpen
    LaunchedEffect(isFullVideoActive, videoState) {
        if (isFullVideoActive) {
            cachedExitVideoState = videoState
        } else if (cachedExitVideoState != null) {
            delay(250L)
            cachedExitVideoState = null
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.openFullPlayerRequests.collect {
            showFloatingOverlayMiniPlayer = false
            if (isFullVideoActive || cachedExitVideoState != null) {
                playerExpansion.snapTo(1f)
            } else {
                openFullPlayer()
            }
        }
    }

    LaunchedEffect(playbackState.currentSong) {
        if (playbackState.currentSong == null) {
            showFloatingOverlayMiniPlayer = false
        }
    }

    LaunchedEffect(notificationTapEvent) {
        val tapEvent = notificationTapEvent ?: return@LaunchedEffect
        when (tapEvent.first) {
            NotificationTapAction.OPEN_APP -> {
                showFloatingOverlayMiniPlayer = false
            }
            NotificationTapAction.OPEN_MINIPLAYER -> {
                if (playbackState.currentSong != null) {
                    showFloatingOverlayMiniPlayer = false
                    showQueueSheet = false
                    openFullPlayer()
                }
            }
            NotificationTapAction.OPEN_QUEUE -> {
                playerExpansion.snapTo(0f)
                showFloatingOverlayMiniPlayer = false
                showQueueSheet = true
            }
        }
    }

    LaunchedEffect(notificationSheetEvent) {
        val cmd = notificationSheetEvent?.first ?: return@LaunchedEffect
        when (cmd) {
            NotificationSheetCommand.OPEN_SLEEP_TIMER -> {
                showFloatingOverlayMiniPlayer = false
                showSleepTimerSheet = true
            }
            NotificationSheetCommand.OPEN_ADD_TO_PLAYLIST -> {
                val songId = playbackState.currentSong?.id
                if (songId != null && songId > 0L) {
                    showFloatingOverlayMiniPlayer = false
                    playlistSongIdsToAdd = listOf(songId)
                }
            }
        }
    }

    LaunchedEffect(appInstance) {
        appInstance?.notificationSheetCommands?.collect { cmd ->
            when (cmd) {
                NotificationSheetCommand.OPEN_SLEEP_TIMER -> {
                    showFloatingOverlayMiniPlayer = false
                    showSleepTimerSheet = true
                }
                NotificationSheetCommand.OPEN_ADD_TO_PLAYLIST -> {
                    val songId = playbackState.currentSong?.id
                    if (songId != null && songId > 0L) {
                        showFloatingOverlayMiniPlayer = false
                        playlistSongIdsToAdd = listOf(songId)
                    }
                }
            }
        }
    }

    LaunchedEffect(appInstance) {
        appInstance?.serviceFeedbackMessages?.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(videoState.currentVideo) {
        if (videoState.currentVideo == null) {
            returnToFullPlayerAfterVideoExit = false
        }
    }

    val pickTransferFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val rootDoc = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, treeUri)
            if (rootDoc == null || !rootDoc.canWrite()) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Selected folder is read-only. Please choose a writable folder.")
                }
                return@rememberLauncherForActivityResult
            }
            customTransferTreeUri = treeUri.toString()
            val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: ""
            customTransferTreeLabel = if (docId.startsWith("primary:")) {
                "/storage/emulated/0/" + docId.removePrefix("primary:").trim('/')
            } else {
                treeUri.lastPathSegment?.replace(':', '/') ?: "Selected Folder"
            }
        }
    }

    val navController = rememberNavController()

    val openWriteSettingsForRingtone: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val intent = Intent(
                    android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                )
                context.startActivity(intent)
            }
        }
        coroutineScope.launch {
            snackbarHostState.showSnackbar("Allow Modify System Settings to set ringtones")
        }
    }

    val executeTrackOrQueueSwipe: (Song, TrackSwipeAction, Boolean, Int) -> Unit = { song, action, isQueueContext, queueIndex ->
        val matchedVideo = if (song.isVideoTrack()) {
            videos.firstOrNull { it.contentUri == song.contentUri }
                ?: hiddenVideos.firstOrNull { it.contentUri == song.contentUri }
        } else null
        when (action) {
            TrackSwipeAction.NONE -> Unit
            TrackSwipeAction.PLAY_NEXT -> viewModel.playNext(song)
            TrackSwipeAction.ADD_TO_QUEUE -> viewModel.addToQueue(listOf(song))
            TrackSwipeAction.ADD_TO_PLAYLIST -> {
                if (matchedVideo != null) {
                    val ids = viewModel.playlistSongIdsForVideos(listOf(matchedVideo))
                    if (ids.isNotEmpty()) playlistSongIdsToAdd = ids
                } else {
                    playlistSongIdsToAdd = listOf(song.id)
                }
            }
            TrackSwipeAction.FAVORITE -> {
                if (matchedVideo != null) viewModel.toggleVideoFavorite(matchedVideo)
                else viewModel.toggleFavorite(song.id)
            }
            TrackSwipeAction.SHARE -> {
                if (matchedVideo != null) viewModel.shareVideos(context, listOf(matchedVideo))
                else viewModel.shareSong(context, song)
            }
            TrackSwipeAction.TRASH -> {
                if (isQueueContext && queueIndex >= 0) {
                    viewModel.playbackController.removeFromQueue(queueIndex)
                } else if (matchedVideo != null) {
                    viewModel.requestMoveVideosToTrash(listOf(matchedVideo))
                } else {
                    viewModel.moveSongToTrash(song)
                }
            }
            TrackSwipeAction.SONG_INFO -> infoSong = song
            TrackSwipeAction.EDIT_TAGS -> {
                if (matchedVideo != null) tagEditorVideos = listOf(matchedVideo)
                else tagEditorSongs = listOf(song)
            }
            TrackSwipeAction.SET_AS_RINGTONE -> {
                viewModel.setAsRingtone(song = song, onNeedWritePermission = openWriteSettingsForRingtone)
            }
            TrackSwipeAction.HIDE -> {
                if (isQueueContext && queueIndex >= 0) {
                    viewModel.playbackController.removeFromQueue(queueIndex)
                }
                if (matchedVideo != null) {
                    val isHidden = hiddenVideos.any { it.contentUri == matchedVideo.contentUri }
                    if (isHidden) viewModel.unhideVideos(setOf(matchedVideo.contentUri))
                    else viewModel.hideVideos(listOf(matchedVideo))
                } else {
                    viewModel.hideSongs(listOf(song.id))
                }
            }
            TrackSwipeAction.GO_TO_ALBUM -> {
                showQueueSheet = false
                minimizeFullPlayer()
                val matchAlbum = albums.firstOrNull {
                    it.id == song.albumId || it.name.equals(song.album, ignoreCase = true)
                }
                navController.navigate(MikaRoute.AlbumDetail(matchAlbum?.id ?: song.albumId)) {
                    launchSingleTop = true
                }
            }
            TrackSwipeAction.GO_TO_ARTIST -> {
                showQueueSheet = false
                minimizeFullPlayer()
                val matchArtist = artists.firstOrNull {
                    it.id == song.artistId || it.name.equals(song.artist, ignoreCase = true)
                }
                navController.navigate(MikaRoute.ArtistDetail(matchArtist?.id ?: song.artistId)) {
                    launchSingleTop = true
                }
            }
            TrackSwipeAction.RATE_MOOD -> {
                if (matchedVideo != null) rateMoodVideo = matchedVideo
                else rateMoodSong = song
            }
            TrackSwipeAction.COPY_OR_MOVE -> {
                if (matchedVideo != null) {
                    viewModel.refreshVideoFolders()
                    folderTransferInitialMove = false
                    folderTransferVideos = listOf(matchedVideo)
                } else {
                    viewModel.refreshDeviceFolders()
                    folderTransferInitialMove = false
                    folderTransferSongs = listOf(song)
                }
            }
            TrackSwipeAction.SLEEP_TIMER -> showSleepTimerSheet = true
            TrackSwipeAction.SPEED_PITCH -> {
                navController.navigate(MikaRoute.SoundControl) { launchSingleTop = true }
            }
        }
    }

    val executeSwipeAction: (Song, TrackSwipeAction) -> Unit = { song, action ->
        executeTrackOrQueueSwipe(song, action, false, -1)
    }

    val openSongActionWindow: (Song) -> Unit = { target ->
        val liveSong = rawSongs.firstOrNull { it.id == target.id } ?: target
        songActionViewModel.openForSong(liveSong) { s -> viewModel.getSongDominantColorArgb(s) }
    }

    val openVideoActionWindow: (VideoItem) -> Unit = { video ->
        val liveVideo = videos.firstOrNull { it.contentUri == video.contentUri }
            ?: hiddenVideos.firstOrNull { it.contentUri == video.contentUri }
            ?: video
        songActionViewModel.openForSong(liveVideo.toLibrarySong()) { s -> viewModel.getSongDominantColorArgb(s) }
    }

    val openFullLyricsForSong: (Song) -> Unit = { song ->
        if (playbackState.currentSong?.id != song.id) {
            viewModel.playSong(song, allSongs)
        }
        coroutineScope.launch { playerExpansion.snapTo(0f) }
        navController.navigate(MikaRoute.Lyrics)
    }

    val playCollection: (CollectionType) -> Unit = { type ->
        if (type == CollectionType.HISTORY) {
            coroutineScope.launch {
                val tracks = viewModel.playHistorySongs.value.ifEmpty { recentlyPlayed }
                if (tracks.isNotEmpty()) {
                    viewModel.playAll(tracks, false)
                } else {
                    snackbarHostState.showSnackbar("No tracks in ${type.title} yet")
                }
            }
        } else {
            val tracks = when (type) {
                CollectionType.FAVORITES -> favorites
                CollectionType.LYRICS -> lyricsSongs
                CollectionType.RECENTLY_PLAYED -> recentlyPlayed
                CollectionType.MOST_PLAYED -> mostPlayed
                CollectionType.RECENTLY_ADDED -> recentlyAdded
                CollectionType.HISTORY -> emptyList()
            }
            if (tracks.isNotEmpty()) {
                viewModel.playAll(tracks, false)
            } else {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("No tracks in ${type.title} yet")
                }
            }
        }
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val isOnHomeRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Home>() == true
    val isOnFoldersRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Folders>() == true
    val isOnPlaylistsRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Playlists>() == true
    val isOnVideosRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Videos>() == true
    val isOnLyricsRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Lyrics>() == true
    val isOnSoundControlRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.SoundControl>() == true
    val isOnWidgetSettingsRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.WidgetSettings>() == true
    val isOnPlayerStyleRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.MiniPlayerSettings>() == true ||
        navBackStackEntry?.destination?.hasRoute<MikaRoute.PlayerSettings>() == true
    val isOnBackupRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Backup>() == true
    val isOnSettingsRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Settings>() == true
    val isOnLibraryRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Library>() == true ||
        navBackStackEntry?.destination == null
    val isOnAlbumsRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Albums>() == true
    val isOnArtistsRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Artists>() == true
    val isOnGenresRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Genres>() == true
    val isOnStatisticsRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Statistics>() == true
    val isOnAboutRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.About>() == true
    val isOnHiddenRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Hidden>() == true
    val isOnTrashRoute = navBackStackEntry?.destination?.hasRoute<MikaRoute.Trash>() == true
    val isOnAnySettingsSubRoute = isOnSettingsRoute ||
        isOnPlayerStyleRoute ||
        isOnWidgetSettingsRoute ||
        isOnBackupRoute ||
        isOnStatisticsRoute ||
        isOnAboutRoute ||
        isOnHiddenRoute ||
        isOnTrashRoute
    val showBottomNav = !isInPipMode &&
        (isOnHomeRoute || isOnFoldersRoute || isOnLibraryRoute || isOnAlbumsRoute || isOnArtistsRoute || isOnGenresRoute || isOnPlaylistsRoute || isOnVideosRoute || isOnAnySettingsSubRoute) &&
        selectedSongIds.isEmpty() &&
        !isVideoSelectionActive

    val isPlayerMostlyExpanded by remember { derivedStateOf { playerExpansion.value > 0.5f } }
    val isPlayerExpandedForBack by remember { derivedStateOf { playerExpansion.value > 0.05f } }
    val isPlayerCollapsed by remember { derivedStateOf { playerExpansion.value < 0.05f } }
    val showMiniPlayer by remember { derivedStateOf { playerExpansion.value < 0.99f } }
    val showFullPlayer by remember { derivedStateOf { playerExpansion.value > 0.004f } }

    LaunchedEffect(videoState.isFullScreenOpen) {
        if (videoState.isFullScreenOpen && playerExpansion.value > 0f) {
            delay(240L)
            if (videoState.isFullScreenOpen) {
                playerExpansion.snapTo(0f)
            }
        }
    }

    LaunchedEffect(isPlayerCollapsed, playbackState.currentSong) {
        if (isPlayerCollapsed || playbackState.currentSong == null) {
            showSoundControlFromPlayer = false
        }
    }

    val hasBlockingModalSheet = showQueueSheet ||
        showSleepTimerSheet ||
        showPlayerBackgroundDialog ||
        showBottomNavCustomizer ||
        activeSortSheet != null ||
        songActionState.isAnyDialogVisible ||
        infoSong != null ||
        rateMoodSong != null ||
        rateMoodVideo != null ||
        infoVideo != null ||
        tagEditorSongs != null ||
        tagEditorVideos != null ||
        renameTargetSong != null ||
        playlistSongIdsToAdd != null ||
        folderTransferSongs != null ||
        folderTransferVideos != null ||
        listArtworkViewerSong != null ||
        showCreateSmartPlaylist ||
        editingSmartPlaylist != null

    BackHandler(enabled = drawerState.isOpen) {
        coroutineScope.launch { drawerState.close() }
    }

    val songPlayerAccentOverride = playbackState.currentSong?.customAccentArgb
        ?.takeIf { it != 0L }
        ?.let { Color(it.toInt()) }

    MikaTheme(
        settings = settings,
        artworkAccentPair = artworkColors,
        autoAccentPair = brightArtworkColors,
        songPlayerAccentOverride = songPlayerAccentOverride
    ) {
        val onListArtworkGesture: (Song, ArtworkGestureAction, Int) -> Unit = { song, action, swipeDirection ->
            when (action) {
                ArtworkGestureAction.NONE -> Unit
                ArtworkGestureAction.PLAY_PAUSE -> {
                    if (playbackState.currentSong?.id == song.id) {
                        viewModel.playbackController.togglePlayPause()
                    } else {
                        viewModel.playSong(song, allSongs)
                    }
                }
                ArtworkGestureAction.OPEN_LYRICS -> openFullLyricsForSong(song)
                ArtworkGestureAction.ARTWORK_OPEN -> listArtworkViewerSong = song
                ArtworkGestureAction.NEXT_TRACK -> viewModel.playbackController.skipNext()
                ArtworkGestureAction.PREVIOUS_TRACK -> viewModel.playbackController.skipPrevious()
                ArtworkGestureAction.OPEN_QUEUE -> showQueueSheet = true
                ArtworkGestureAction.SLEEP_TIMER -> showSleepTimerSheet = true
                ArtworkGestureAction.SPEED_PITCH -> {
                    if (!isOnSoundControlRoute) {
                        navController.navigate(MikaRoute.SoundControl) { launchSingleTop = true }
                    }
                }
                ArtworkGestureAction.COPY_OR_MOVE -> {
                    viewModel.refreshDeviceFolders()
                    folderTransferInitialMove = false
                    folderTransferSongs = listOf(song)
                }
                ArtworkGestureAction.INFO -> infoSong = song
                ArtworkGestureAction.EQUALIZER -> {
                    if (!isOnSoundControlRoute) {
                        navController.navigate(MikaRoute.SoundControl) { launchSingleTop = true }
                    }
                }
                ArtworkGestureAction.FAVORITE -> viewModel.toggleFavorite(song.id)
                ArtworkGestureAction.SHARE -> viewModel.shareSong(context, song)
                ArtworkGestureAction.SWITCH_TRACK -> {
                    if (swipeDirection < 0) {
                        viewModel.playbackController.skipNext()
                    } else {
                        viewModel.playbackController.skipPrevious()
                    }
                }
            }
        }
        CompositionLocalProvider(
            LocalMikaOnListArtworkGesture provides onListArtworkGesture
        ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            onTouchActivity()
                        }
                    }
                }
        ) {
            val maxHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val effectiveWidthSizeClass = resolveEffectiveWidthSizeClass(windowWidthSizeClass, maxWidth)
            val isDesktopMode = isDesktopModeActive(effectiveWidthSizeClass, isInPipMode)
            val showCompactBottomNav = showBottomNav && !isDesktopMode
            val showTopNavBar = showCompactBottomNav && settings.navBarPosition == NavBarPosition.TOP
            val showBottomNavBarDock = showCompactBottomNav && settings.navBarPosition == NavBarPosition.BOTTOM
            val showDesktopRail = isDesktopMode &&
                !isOnLyricsRoute &&
                !isOnSoundControlRoute

            LaunchedEffect(isDesktopMode) {
                if (isDesktopMode) {
                    showFloatingOverlayMiniPlayer = false
                }
            }

            val showSongSelectionDock = !isInPipMode &&
                selectedSongIds.isNotEmpty() &&
                !isOnLyricsRoute &&
                !isOnSoundControlRoute &&
                !isOnWidgetSettingsRoute &&
                !isOnPlayerStyleRoute &&
                !isOnBackupRoute
            val hasAudioOrShared = playbackState.currentSong != null
            val hasLocalVideo = videoState.currentVideo != null && !videoState.isFullScreenOpen
            val resolvedMiniSource = resolveUnifiedMiniSource(
                preferredSource = preferredMiniSource,
                hasAudioOrShared = hasAudioOrShared,
                isAudioPlaying = playbackState.isPlaying,
                hasLocalVideo = hasLocalVideo,
                isLocalVideoPlaying = videoState.isPlaying
            )
            LaunchedEffect(resolvedMiniSource) {
                if (resolvedMiniSource != preferredMiniSource) {
                    appInstance?.setActiveMiniMediaSource(resolvedMiniSource)
                }
            }

            val showUnifiedMini = !isDesktopMode &&
                !settings.floatingMiniPlayerEnabled &&
                !isInPipMode &&
                selectedSongIds.isEmpty() &&
                !isVideoSelectionActive &&
                !isOnLyricsRoute &&
                showMiniPlayer &&
                resolvedMiniSource != ActiveMiniMediaSource.NONE

            val showFloatingPillMini = !isDesktopMode &&
                settings.floatingMiniPlayerEnabled &&
                !isInPipMode &&
                selectedSongIds.isEmpty() &&
                !isVideoSelectionActive &&
                !isOnLyricsRoute &&
                showMiniPlayer &&
                resolvedMiniSource != ActiveMiniMediaSource.NONE &&
                !showFullPlayer &&
                !isFullVideoActive

            var measuredBottomDockHeightPx by remember { mutableIntStateOf(0) }
            var measuredTopNavHeightPx by remember { mutableIntStateOf(0) }
            val fallbackMiniHeight = if (settings.miniPlayerConfig.enableMicroMiniPlayer) {
                78.dp
            } else {
                settings.miniPlayerConfig.heightDp.dp.coerceIn(56.dp, 120.dp) + 18.dp
            }
            val fallbackNavHeight = if (showBottomNavBarDock) 82.dp else 0.dp
            val fallbackBottomInset = (if (showUnifiedMini && !showSongSelectionDock) fallbackMiniHeight else 0.dp) +
                (if (!showSongSelectionDock) fallbackNavHeight else 0.dp)
            val measuredBottomInsetDp = with(density) { measuredBottomDockHeightPx.toDp() }
            val miniPlayerBottomInset = when {
                showSongSelectionDock -> 0.dp
                !showUnifiedMini && !showBottomNavBarDock -> 0.dp
                measuredBottomDockHeightPx > 0 -> maxOf(measuredBottomInsetDp, fallbackBottomInset - 20.dp)
                else -> fallbackBottomInset
            }
            val topNavInsetDp = if (showTopNavBar) {
                if (measuredTopNavHeightPx > 0) with(density) { measuredTopNavHeightPx.toDp() } else 64.dp
            } else 0.dp

            val onNavigateBottomDest: (BottomNavDest) -> Unit = { dest ->
                when (dest) {
                    BottomNavDest.HOME -> {
                        if (!isOnHomeRoute) {
                            navController.navigate(MikaRoute.Home) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        } else {
                            homeScrollToTopTrigger++
                        }
                    }
                    BottomNavDest.FOLDERS -> {
                        if (!isOnFoldersRoute) {
                            navController.navigate(MikaRoute.Folders) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        } else {
                            foldersScrollToTopTrigger++
                        }
                    }
                    BottomNavDest.LIBRARY -> {
                        if (!isOnLibraryRoute) {
                            navController.navigate(MikaRoute.Library) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        } else {
                            externalTabRetapTrigger++
                        }
                    }
                    BottomNavDest.PLAYLISTS -> {
                        if (!isOnPlaylistsRoute) {
                            navController.navigate(MikaRoute.Playlists) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        } else {
                            playlistsScrollToTopTrigger++
                        }
                    }
                    BottomNavDest.VIDEOS -> {
                        if (!isOnVideosRoute) {
                            navController.navigate(MikaRoute.Videos) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        } else {
                            videosScrollToTopTrigger++
                        }
                    }
                    BottomNavDest.ALBUMS -> {
                        if (!isOnAlbumsRoute) {
                            navController.navigate(MikaRoute.Albums) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    }
                    BottomNavDest.ARTISTS -> {
                        if (!isOnArtistsRoute) {
                            navController.navigate(MikaRoute.Artists) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    }
                    BottomNavDest.GENRES -> {
                        if (!isOnGenresRoute) {
                            navController.navigate(MikaRoute.Genres) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    }
                    BottomNavDest.QUEUES -> {
                        showQueueSheet = true
                    }
                    BottomNavDest.FAVOURITES -> {
                        navController.navigate(MikaRoute.Collection(CollectionType.FAVORITES.name)) {
                            launchSingleTop = true
                        }
                    }
                    BottomNavDest.HISTORY -> {
                        navController.navigate(MikaRoute.Collection(CollectionType.RECENTLY_PLAYED.name)) {
                            launchSingleTop = true
                        }
                    }
                    BottomNavDest.MOST_PLAYED -> {
                        navController.navigate(MikaRoute.Collection(CollectionType.MOST_PLAYED.name)) {
                            launchSingleTop = true
                        }
                    }
                    BottomNavDest.MOODS -> {
                        navController.navigate(MikaRoute.LibraryCategory(LibraryCategoryMode.MOODS.name)) {
                            launchSingleTop = true
                        }
                    }
                    BottomNavDest.RATING -> {
                        navController.navigate(MikaRoute.LibraryCategory(LibraryCategoryMode.RATING.name)) {
                            launchSingleTop = true
                        }
                    }
                    BottomNavDest.STATISTICS -> {
                        navController.navigate(MikaRoute.Statistics) {
                            launchSingleTop = true
                        }
                    }
                }
            }

            val onSelectBottomLibraryTab: (MainTab) -> Unit = { tab ->
                if (isOnLibraryRoute && selectedTab == tab) {
                    externalTabRetapTrigger++
                } else {
                    viewModel.selectTab(tab)
                    if (!isOnLibraryRoute) {
                        navController.navigate(MikaRoute.Library) {
                            popUpTo(navController.graph.startDestinationId) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
            }

            var dragInProgress by remember { mutableStateOf(false) }
            var dragStartExpansion by remember { mutableFloatStateOf(0f) }
            var dragAccumulatedY by remember { mutableFloatStateOf(0f) }
            val onDragExpansionDelta: (Float) -> Unit = { dyPx ->
                if (!dragInProgress) {
                    dragInProgress = true
                    dragStartExpansion = playerExpansion.value
                    dragAccumulatedY = 0f
                }
                dragAccumulatedY += dyPx
                val next = (playerExpansion.value - (dyPx / maxHeightPx.coerceAtLeast(1f))).coerceIn(0f, 1f)
                coroutineScope.launch { playerExpansion.snapTo(next) }
            }
            val onDragExpansionEnd: (Float) -> Unit = { velocityY ->
                val startedCollapsed = dragStartExpansion < 0.5f
                val totalDy = dragAccumulatedY
                dragInProgress = false
                dragAccumulatedY = 0f
                val safeHeight = maxHeightPx.coerceAtLeast(1f)
                val normalizedVelocity = (-velocityY / safeHeight).coerceIn(-6f, 6f)
                val target = if (startedCollapsed) {
                    if (velocityY < -180f || totalDy < -52f || playerExpansion.value >= 0.12f) 1f else 0f
                } else {
                    if (velocityY > 180f || totalDy > 52f || playerExpansion.value <= 0.88f) 0f else 1f
                }
                coroutineScope.launch {
                    playerExpansion.animateTo(
                        targetValue = target,
                        initialVelocity = normalizedVelocity,
                        animationSpec = playerSpringSpec
                    )
                }
            }

            val actionDialogBlurModifier = if (
                songActionState.isAnyDialogVisible && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            ) {
                Modifier.blur(12.dp)
            } else {
                Modifier
            }

            ModalNavigationDrawer(
                drawerState = drawerState,
                modifier = actionDialogBlurModifier,
                gesturesEnabled = !isInPipMode &&
                    settings.swipeToOpenDrawer &&
                    selectedSongIds.isEmpty() &&
                    isPlayerCollapsed &&
                    !videoState.isFullScreenOpen &&
                    !hasBlockingModalSheet,
                drawerContent = {
                    val isDrawerShowing = drawerState.isOpen || drawerState.targetValue == DrawerValue.Open
                    val drawerPlayHistorySongs by if (isDrawerShowing) {
                        viewModel.playHistorySongs.collectAsStateWithLifecycle()
                    } else {
                        remember { mutableStateOf(emptyList()) }
                    }
                    val tabs = if (settings.enabledTabs.isEmpty()) MainTab.entries else settings.enabledTabs
                    val moodCount = remember(allSongs) { allSongs.count { it.mood.isNotBlank() } }
                    val ratingCount = remember(allSongs) { allSongs.count { it.rating > 0 } }
                    val dest = navBackStackEntry?.destination
                    val activeDrawerKey: String? = when {
                        isOnHomeRoute -> "home"
                        isOnFoldersRoute -> "folders"
                        isOnVideosRoute -> "videos"
                        dest?.hasRoute<MikaRoute.Radio>() == true -> "radio"
                        isOnLibraryRoute -> when (selectedTab) {
                            MainTab.SONGS -> "tracks"
                            MainTab.ALBUMS -> "albums"
                            MainTab.ARTISTS -> "artists"
                            MainTab.GENRES -> "genres"
                        }
                        isOnAlbumsRoute -> "albums"
                        isOnArtistsRoute -> "artists"
                        isOnGenresRoute -> "genres"
                        isOnPlaylistsRoute -> "playlists"
                        dest?.hasRoute<MikaRoute.Collection>() == true -> {
                            val typeArg = navBackStackEntry?.arguments?.getString("type")
                            typeArg?.let { "collection_$it" }
                        }
                        dest?.hasRoute<MikaRoute.LibraryCategory>() == true -> {
                            val modeArg = navBackStackEntry?.arguments?.getString("mode")
                            modeArg?.let { "category_$it" }
                        }
                        isOnHiddenRoute -> "hidden"
                        isOnStatisticsRoute -> "stats"
                        dest?.hasRoute<MikaRoute.MiniPlayerSettings>() == true -> "mini_player"
                        dest?.hasRoute<MikaRoute.PlayerSettings>() == true -> "player"
                        isOnTrashRoute -> "trash"
                        isOnBackupRoute -> "backup"
                        isOnSettingsRoute -> "settings"
                        isOnAboutRoute -> "about"
                        else -> null
                    }
                    MikaNavigationDrawerContent(
                        tabs = tabs,
                        selectedTab = selectedTab,
                        isDrawerOpen = isDrawerShowing,
                        settings = settings,
                        allSongsCount = allSongs.size,
                        playlistsCount = sortedPlaylists.size,
                        foldersCount = allFolders.size,
                        albumsCount = albums.size,
                        artistsCount = artists.size,
                        genresCount = genres.size,
                        favoritesCount = favorites.size,
                        lyricsCount = lyricsSongs.size,
                        mostPlayedCount = mostPlayed.size,
                        recentlyPlayedCount = recentlyPlayed.size,
                        historyCount = drawerPlayHistorySongs.size,
                        recentlyAddedCount = recentlyAdded.size,
                        trashedCount = trashedSongs.size + trashedVideos.size,
                        videosCount = videos.size,
                        moodCount = moodCount,
                        ratingCount = ratingCount,
                        sleepTimerState = sleepTimerState,
                        onSelectTab = { tab ->
                            if (!isOnLibraryRoute) {
                                navController.navigate(MikaRoute.Library) {
                                    popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                            viewModel.selectTab(tab)
                        },
                        onOpenAlbums = {
                            navController.navigate(MikaRoute.Albums) { launchSingleTop = true }
                        },
                        onOpenArtists = {
                            navController.navigate(MikaRoute.Artists) { launchSingleTop = true }
                        },
                        onOpenHome = {
                            navController.navigate(MikaRoute.Home) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        onOpenFolders = {
                            navController.navigate(MikaRoute.Folders) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        onCloseDrawer = { coroutineScope.launch { drawerState.close() } },
                        onOpenAbout = { navController.navigate(MikaRoute.About) },
                        onOpenVideos = {
                            navController.navigate(MikaRoute.Videos) {
                                launchSingleTop = true
                            }
                        },
                        onOpenRadio = {
                            navController.navigate(MikaRoute.Radio) {
                                launchSingleTop = true
                            }
                        },
                        onOpenGenres = { navController.navigate(MikaRoute.Genres) { launchSingleTop = true } },
                        onOpenCollection = { type -> navController.navigate(MikaRoute.Collection(type.name)) },
                        onOpenStatistics = { navController.navigate(MikaRoute.Statistics) },
                        onOpenEqualizer = {
                            if (!isOnSoundControlRoute) {
                                navController.navigate(MikaRoute.SoundControl) { launchSingleTop = true }
                            }
                        },
                        onOpenTrash = {
                            viewModel.refreshTrash()
                            navController.navigate(MikaRoute.Trash)
                        },
                        onOpenBackup = { navController.navigate(MikaRoute.Backup) },
                        onOpenSettings = {
                            navController.navigate(MikaRoute.Settings()) {
                                launchSingleTop = true
                            }
                        },
                        onOpenSleepTimer = { showSleepTimerSheet = true },
                        onSetThemeMode = viewModel::setThemeMode,
                        hiddenCount = hiddenSongs.size + hiddenVideos.size,
                        onOpenHidden = { navController.navigate(MikaRoute.Hidden) },
                        onOpenMiniPlayerSettings = { navController.navigate(MikaRoute.MiniPlayerSettings) },
                        onOpenPlayerSettings = { navController.navigate(MikaRoute.PlayerSettings) },
                        onOpenPlaylists = {
                            navController.navigate(MikaRoute.Playlists) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        isPlaylistsSelected = isOnPlaylistsRoute,
                        onOpenQueues = { showQueueSheet = true },
                        onOpenLibraryCategory = { mode ->
                            navController.navigate(MikaRoute.LibraryCategory(mode.name))
                        },
                        onOpenProfile = {
                            navController.navigate(MikaRoute.Profile) { launchSingleTop = true }
                        },
                        activeDrawerKey = activeDrawerKey
                    )
                }
            ) {
                Scaffold { _ ->
                    val onBulkEditSelectedTags = {
                        val selected = (allSongs + librarySongs + hiddenSongs).distinctBy { it.id }.filter { it.id in selectedSongIds }
                        if (selected.isNotEmpty()) {
                            tagEditorSongs = selected
                        }
                    }
                    val onBulkAddSelectedToPlaylist = {
                        playlistSongIdsToAdd = selectedSongIds.toList()
                        viewModel.clearSelection()
                    }
                    val onBulkCopyOrMoveSelected = {
                        val selected = (allSongs + librarySongs + hiddenSongs).distinctBy { it.id }.filter { it.id in selectedSongIds }
                        if (selected.isNotEmpty()) {
                            viewModel.refreshDeviceFolders()
                            folderTransferInitialMove = false
                            folderTransferSongs = selected
                        }
                    }
                    val onBulkShareSelected = {
                        val selected = (allSongs + librarySongs + hiddenSongs).distinctBy { it.id }.filter { it.id in selectedSongIds }
                        if (selected.isNotEmpty()) {
                            viewModel.shareSongs(context, selected)
                        }
                    }
                    val onBulkHideSelected = {
                        viewModel.hideSongs(selectedSongIds.toList())
                    }
                    val onBulkMoreActionsSelected = {
                        val selected = (allSongs + librarySongs + hiddenSongs + rawSongs)
                            .distinctBy { it.id }
                            .filter { it.id in selectedSongIds }
                        if (selected.isNotEmpty()) {
                            songActionViewModel.openForSongs(selected)
                        }
                    }

                    val rightPaneFraction by animateFloatAsState(
                        targetValue = if (isDesktopMode) DESKTOP_RIGHT_PANE_WEIGHT else 0f,
                        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
                        label = "desktop_right_pane_weight"
                    )
                    val leftPaneWeight = (1f - rightPaneFraction).coerceAtLeast(0.55f)

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (
                            settings.appBackgroundWallpaper != AppBackgroundWallpaper.NONE &&
                            settings.appBackgroundApplyTarget != dev.sagor.mika.model.BackgroundApplyTarget.PLAYER_ONLY
                        ) {
                            AppWallpaperBackground(
                                wallpaper = settings.appBackgroundWallpaper,
                                blurEnabled = settings.appBackgroundBlurEnabled,
                                blurIntensity = settings.appBackgroundBlurIntensity,
                                animated = settings.appBackgroundAnimated,
                                animationSpeed = settings.appBackgroundAnimationSpeed,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    Row(modifier = Modifier.fillMaxSize()) {
                        AnimatedVisibility(
                            visible = showDesktopRail,
                            enter = expandHorizontally(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(200)),
                            exit = shrinkHorizontally(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(160))
                        ) {
                            MikaDesktopNavigationRail(
                                settings = settings,
                                widthSizeClass = effectiveWidthSizeClass,
                                selectedTab = selectedTab,
                                isOnHomeRoute = isOnHomeRoute,
                                isOnFoldersRoute = isOnFoldersRoute,
                                isOnLibraryRoute = isOnLibraryRoute,
                                isOnPlaylistsRoute = isOnPlaylistsRoute,
                                isOnVideosRoute = isOnVideosRoute,
                                isOnAlbumsRoute = isOnAlbumsRoute,
                                isOnArtistsRoute = isOnArtistsRoute,
                                isOnGenresRoute = isOnGenresRoute,
                                onSelectDest = onNavigateBottomDest,
                                onSelectLibraryTab = onSelectBottomLibraryTab,
                                onOpenCustomizer = { showBottomNavCustomizer = true }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(leftPaneWeight)
                                .fillMaxHeight()
                                .testTag(if (isDesktopMode) "desktop_content_pane" else "compact_content_pane")
                        ) {
                            CompositionLocalProvider(
                                LocalMikaMiniPlayerBottomInset provides miniPlayerBottomInset
                            ) {
                            NavHost(
                                navController = navController,
                                startDestination = MikaRoute.Home,
                                enterTransition = { MikaMotion.navEnterTransition(this, settings.bottomNavOrder) },
                                exitTransition = { MikaMotion.navExitTransition(this, settings.bottomNavOrder) },
                                popEnterTransition = { MikaMotion.navPopEnterTransition(this, settings.bottomNavOrder) },
                                popExitTransition = { MikaMotion.navPopExitTransition(this, settings.bottomNavOrder) },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (showTopNavBar) {
                                            Modifier
                                                .padding(top = topNavInsetDp)
                                                .consumeWindowInsets(WindowInsets.statusBars)
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                            composable<MikaRoute.Home> {
                                val homePlayHistory by viewModel.playHistory.collectAsStateWithLifecycle()
                                HomeScreen(
                                    allSongs = allSongs,
                                    recentlyPlayed = recentlyPlayed,
                                    recentlyAdded = recentlyAdded,
                                    mostPlayed = mostPlayed,
                                    favorites = favorites,
                                    recentPlaylists = recentPlaylists,
                                    playlistsCount = sortedPlaylists.size,
                                    trashedCount = trashedSongs.size + trashedVideos.size,
                                    currentSong = playbackState.currentSong,
                                    isPlayingAudio = playbackState.isPlaying,
                                    currentVideo = videoState.currentVideo,
                                    isPlayingVideo = videoState.isPlaying,
                                    hasAudioPermission = hasAudioPermission,
                                    bottomNavVisible = showCompactBottomNav,
                                    onRequestPermission = requestAudioPermissions,
                                    onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                    onOpenSearch = { navController.navigate(MikaRoute.Search) },
                                    onOpenQueue = { showQueueSheet = true },
                                    onOpenSettings = {
                                        navController.navigate(MikaRoute.Settings()) { launchSingleTop = true }
                                    },
                                    onPlaySong = { song, list -> viewModel.playSong(song, list) },
                                    onToggleAudioPlayPause = viewModel.playbackController::togglePlayPause,
                                    onOpenFullAudioPlayer = { openFullPlayer() },
                                    onShuffleAll = { viewModel.playAll(allSongs, true) },
                                    onPlayFavorites = { viewModel.playAll(favorites, false) },
                                    onNavigateToLibrarySongs = {
                                        viewModel.selectTab(MainTab.SONGS)
                                        navController.navigate(MikaRoute.Library) { launchSingleTop = true }
                                    },
                                    onNavigateToLibraryPlaylists = {
                                        navController.navigate(MikaRoute.Playlists) { launchSingleTop = true }
                                    },
                                    onNavigateToLibraryFolders = {
                                        navController.navigate(MikaRoute.Folders) {
                                            popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenPlaylist = { id -> navController.navigate(MikaRoute.PlaylistDetail(id)) },
                                    onImportAudio = { importAudioLauncher.launch(arrayOf("audio/*")) },
                                    onOpenStatistics = { navController.navigate(MikaRoute.Statistics) },
                                    onOpenEqualizer = {
                                        if (!isOnSoundControlRoute) {
                                            navController.navigate(MikaRoute.SoundControl) { launchSingleTop = true }
                                        }
                                    },
                                    onOpenCollection = { type -> navController.navigate(MikaRoute.Collection(type.name)) },
                                    videos = videos,
                                    onPlayVideo = viewModel::playVideo,
                                    onToggleVideoPlayPause = viewModel.videoPlaybackController::togglePlayPause,
                                    onExpandVideoPlayer = { viewModel.videoPlaybackController.setFullScreen(true) },
                                    onOpenVideos = {
                                        navController.navigate(MikaRoute.Videos) { launchSingleTop = true }
                                    },
                                    onToggleVideoFavorite = viewModel::toggleVideoFavorite,
                                    onRateAndMoodVideo = { rateMoodVideo = it },
                                    onCopyVideo = { video ->
                                        viewModel.refreshVideoFolders()
                                        folderTransferInitialMove = false
                                        folderTransferVideos = listOf(video)
                                    },
                                    onMoveVideo = { video ->
                                        viewModel.refreshVideoFolders()
                                        folderTransferInitialMove = true
                                        folderTransferVideos = listOf(video)
                                    },
                                    onHideVideo = { video -> viewModel.hideVideos(listOf(video)) },
                                    onShareVideo = { video -> viewModel.shareVideos(context, listOf(video)) },
                                    onDeleteVideo = { video -> viewModel.requestMoveVideosToTrash(listOf(video)) },
                                    playHistory = homePlayHistory,
                                    onRateAndMood = { rateMoodSong = it },
                                    albums = albums,
                                    artists = artists,
                                    onOpenAlbum = { id -> navController.navigate(MikaRoute.AlbumDetail(id)) },
                                    onOpenArtist = { id -> navController.navigate(MikaRoute.ArtistDetail(id)) },
                                    onOpenAlbumsTab = {
                                        navController.navigate(MikaRoute.Albums) { launchSingleTop = true }
                                    },
                                    onOpenArtistsTab = {
                                        navController.navigate(MikaRoute.Artists) { launchSingleTop = true }
                                    },
                                    isDrawerOpen = drawerState.isOpen,
                                    selectedSongIds = selectedSongIds,
                                    onToggleSongSelection = viewModel::toggleSongSelection,
                                    onSelectAllVisible = viewModel::selectAllVisible,
                                    onInvertSelection = viewModel::invertSelection,
                                    onClearSelection = viewModel::clearSelection,
                                    onBulkFavorite = { viewModel.bulkFavorite(true) },
                                    onBulkEditTags = onBulkEditSelectedTags,
                                    onBulkAddToQueue = viewModel::bulkAddToQueue,
                                    onBulkAddToPlaylist = onBulkAddSelectedToPlaylist,
                                    onBulkHide = onBulkHideSelected,
                                    onBulkMoveToTrash = viewModel::bulkMoveToTrash,
                                    onBulkCopyOrMove = onBulkCopyOrMoveSelected,
                                    onBulkShare = onBulkShareSelected,
                                    scrollToTopTrigger = homeScrollToTopTrigger,
                                    settings = settings
                                )
                            }

                            composable<MikaRoute.Folders> {
                                FoldersScreen(
                                    browserState = folderBrowserState,
                                    allFolders = allFolders,
                                    currentSongId = playbackState.currentSong?.id,
                                    isPlaying = playbackState.isPlaying,
                                    showLyricsBadges = settings.showLyricsBadges,
                                    sortField = folderSortField,
                                    sortDirection = folderSortDirection,
                                    folderSortField = settings.folderListSortField,
                                    folderSortDirection = settings.folderListSortDirection,
                                    onNavigateFolder = viewModel::navigateToFolder,
                                    onNavigateUp = viewModel::navigateFolderUp,
                                    onUpdateFolderSort = viewModel::updateFolderSort,
                                    onUpdateFolderListSort = viewModel::setFolderListSort,
                                    onPlaySong = { song, list -> viewModel.playSong(song, list) },
                                    onPlayFolder = { songs -> viewModel.playAll(songs, false) },
                                    onPlayFolderByPath = { path ->
                                        val folderSongs = allSongs.filter {
                                            it.folderPath == path || it.folderPath.startsWith("$path/")
                                        }
                                        if (folderSongs.isNotEmpty()) {
                                            viewModel.playAll(folderSongs, false)
                                        }
                                    },
                                    onSongMoreClick = { openSongActionWindow(it) },
                                    onLyricsBadgeLongClick = openFullLyricsForSong,
                                    onShuffleFolder = { songs -> viewModel.playAll(songs, true) },
                                    enableFoldersHierarchy = settings.enableFoldersHierarchy,
                                    skipSingleSubfolder = settings.skipSingleSubfolder,
                                    onUpdateHierarchyOptions = viewModel::setFoldersHierarchy,
                                    videos = videos,
                                    onPlayVideo = viewModel::playVideo,
                                    onToggleVideoFavorite = viewModel::toggleVideoFavorite,
                                    onRateAndMoodVideo = { rateMoodVideo = it },
                                    onCopyVideos = { list ->
                                        viewModel.refreshVideoFolders()
                                        folderTransferInitialMove = false
                                        folderTransferVideos = list
                                    },
                                    onMoveVideos = { list ->
                                        viewModel.refreshVideoFolders()
                                        folderTransferInitialMove = true
                                        folderTransferVideos = list
                                    },
                                    onHideVideos = viewModel::hideVideos,
                                    onShareVideos = { list -> viewModel.shareVideos(context, list) },
                                    onDeleteVideos = viewModel::requestMoveVideosToTrash,
                                    onVideoMoreClick = openVideoActionWindow,
                                    onExcludeFolder = viewModel::toggleExcludedFolder,
                                    pinnedFolders = settings.pinnedFolders,
                                    onTogglePinFolder = viewModel::togglePinnedFolder,
                                    onRefreshLibrary = viewModel::rescanLibrary,
                                    bottomNavVisible = showCompactBottomNav,
                                    onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                    onOpenSearch = { navController.navigate(MikaRoute.Search) },
                                    onOpenStatistics = { navController.navigate(MikaRoute.Statistics) },
                                    showStatisticsFeature = settings.showStatisticsFeature,
                                    onOpenSort = {},
                                    onOpenSettings = {
                                        navController.navigate(MikaRoute.Settings()) { launchSingleTop = true }
                                    },
                                    scrollToTopTrigger = foldersScrollToTopTrigger,
                                    showLikeButton = settings.showLikeButtonInList,
                                    swipeLeftAction = settings.swipeLeftAction,
                                    swipeRightAction = settings.swipeRightAction,
                                    onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                                    onExecuteSwipeAction = executeSwipeAction,
                                    onRateAndMood = { rateMoodSong = it },
                                    isDrawerOpen = drawerState.isOpen,
                                    selectedSongIds = selectedSongIds,
                                    onToggleSongSelection = viewModel::toggleSongSelection,
                                    onSelectAllVisible = viewModel::selectAllVisible,
                                    onInvertSelection = viewModel::invertSelection,
                                    onClearSelection = viewModel::clearSelection,
                                    onBulkFavorite = { viewModel.bulkFavorite(true) },
                                    onBulkEditTags = onBulkEditSelectedTags,
                                    onBulkAddToQueue = viewModel::bulkAddToQueue,
                                    onBulkAddToPlaylist = onBulkAddSelectedToPlaylist,
                                    onBulkHide = onBulkHideSelected,
                                    onBulkMoveToTrash = viewModel::bulkMoveToTrash,
                                    onBulkCopyOrMove = onBulkCopyOrMoveSelected
                                )
                            }

                            composable<MikaRoute.Library> {
                                val libraryPlayHistorySongs by viewModel.playHistorySongs.collectAsStateWithLifecycle()
                                MainLibraryScreen(
                                    selectedTab = selectedTab,
                                    visibleTabs = settings.enabledTabs,
                                    isDrawerOpen = drawerState.isOpen,
                                    settings = settings,
                                    hasAudioPermission = hasAudioPermission,
                                    isScanning = isScanning,
                                    allSongs = allSongs,
                                    librarySongs = librarySongs,
                                    recentlyPlayed = recentlyPlayed,
                                    recentlyAdded = recentlyAdded,
                                    mostPlayed = mostPlayed,
                                    favorites = favorites,
                                    lyricsSongs = lyricsSongs,
                                    playlists = sortedPlaylists,
                                    recentPlaylists = recentPlaylists,
                                    trashedCount = trashedSongs.size,
                                    albums = albums,
                                    artists = artists,
                                    genres = genres,
                                    genreSortField = genreSortField,
                                    genreSortDirection = genreSortDirection,
                                    allFolders = allFolders,
                                    folderBrowserState = folderBrowserState,
                                    folderSortField = folderSortField,
                                    folderSortDirection = folderSortDirection,
                                    playbackState = playbackState,
                                    selectedSongIds = selectedSongIds,
                                    lastPlayedAlbumId = lastPlayedAlbumId,
                                    onResumeAlbum = { album ->
                                        viewModel.recordLastPlayedAlbum(album.id)
                                        val albumSongs = allSongs.filter { it.albumId == album.id }
                                        if (albumSongs.isNotEmpty()) {
                                            viewModel.resumeCollectionPlayback(albumSongs)
                                        } else {
                                            navController.navigate(MikaRoute.AlbumDetail(album.id))
                                        }
                                    },
                                    lastPlayedArtistId = lastPlayedArtistId,
                                    onResumeArtist = { artist ->
                                        viewModel.recordLastPlayedArtist(artist.id)
                                        val artistSongs = allSongs.filter { it.artistId == artist.id }
                                        if (artistSongs.isNotEmpty()) {
                                            viewModel.resumeCollectionPlayback(artistSongs)
                                        } else {
                                            navController.navigate(MikaRoute.ArtistDetail(artist.id))
                                        }
                                    },
                                    lastPlayedGenreName = lastPlayedGenreName,
                                    onResumeGenre = { genre ->
                                        viewModel.recordLastPlayedGenre(genre.name)
                                        val genreSongs = allSongs.filter { it.genre.equals(genre.name, ignoreCase = true) }
                                        if (genreSongs.isNotEmpty()) {
                                            viewModel.resumeCollectionPlayback(genreSongs)
                                        } else {
                                            navController.navigate(MikaRoute.GenreDetail(genre.name))
                                        }
                                    },
                                    onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                    onSelectTab = viewModel::selectTab,
                                    onRequestPermission = requestAudioPermissions,
                                    onImportAudio = { importAudioLauncher.launch(arrayOf("audio/*")) },
                                    onOpenSearch = { navController.navigate(MikaRoute.Search) },
                                    onOpenSort = { activeSortSheet = ActiveSortSheet.SONGS },
                                    onOpenPlaylistSort = {},
                                    onOpenFolderListSort = {},
                                    onOpenAlbumSort = { activeSortSheet = ActiveSortSheet.ALBUMS },
                                    onOpenArtistSort = { activeSortSheet = ActiveSortSheet.ARTISTS },
                                    onOpenGenreSort = { activeSortSheet = ActiveSortSheet.GENRES },
                                    onOpenSettings = {
                                        navController.navigate(MikaRoute.Settings()) { launchSingleTop = true }
                                    },
                                    onOpenStatistics = { navController.navigate(MikaRoute.Statistics) },
                                    onOpenTrash = { navController.navigate(MikaRoute.Trash) },
                                    onOpenGenres = { navController.navigate(MikaRoute.Genres) },
                                    onOpenGenre = { genreName ->
                                        navController.navigate(MikaRoute.GenreDetail(genreName))
                                    },
                                    onOpenCollection = { type ->
                                        navController.navigate(MikaRoute.Collection(type.name))
                                    },
                                    onOpenAbout = { navController.navigate(MikaRoute.About) },
                                    onPlaySong = { song, list -> viewModel.playSong(song, list) },
                                    onPlayFolderByPath = { path ->
                                        val folderSongs = allSongs.filter {
                                            it.folderPath == path || it.folderPath.startsWith("$path/")
                                        }
                                        if (folderSongs.isNotEmpty()) {
                                            viewModel.playAll(folderSongs, false)
                                        }
                                    },
                                    onPlayAll = { list, shuffle -> viewModel.playAll(list, shuffle) },
                                    onPlayCollection = playCollection,
                                    onOpenFullLyricsForSong = openFullLyricsForSong,
                                    onToggleSongSelection = viewModel::toggleSongSelection,
                                    onSelectAllVisible = {
                                        viewModel.selectAllVisible(if (selectedTab == MainTab.SONGS) librarySongs else allSongs)
                                    },
                                    onInvertSelection = {
                                        viewModel.invertSelection(if (selectedTab == MainTab.SONGS) librarySongs else allSongs)
                                    },
                                    onClearSelection = viewModel::clearSelection,
                                    onBulkAddToQueue = viewModel::bulkAddToQueue,
                                    onBulkAddToPlaylist = {
                                        playlistSongIdsToAdd = selectedSongIds.toList()
                                        viewModel.clearSelection()
                                    },
                                    onBulkFavorite = { viewModel.bulkFavorite(true) },
                                    onBulkEditTags = onBulkEditSelectedTags,
                                    onBulkCopyOrMove = onBulkCopyOrMoveSelected,
                                    onBulkMoveToTrash = viewModel::bulkMoveToTrash,
                                    onSongMoreClick = { openSongActionWindow(it) },
                                    onCreatePlaylist = { viewModel.createPlaylist(it) },
                                    onCreateRandomPlaylist = { name -> viewModel.createPlaylist(name, allSongs.shuffled().take(30).map { it.id }) },
                                    onRenamePlaylist = viewModel::renamePlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onOpenPlaylist = { id ->
                                        navController.navigate(MikaRoute.PlaylistDetail(id))
                                    },
                                    onOpenAlbum = { id ->
                                        navController.navigate(MikaRoute.AlbumDetail(id))
                                    },
                                    onOpenArtist = { id ->
                                        navController.navigate(MikaRoute.ArtistDetail(id))
                                    },
                                    onNavigateFolder = viewModel::navigateToFolder,
                                    onNavigateFolderUp = viewModel::navigateFolderUp,
                                    onUpdateFolderSort = viewModel::updateFolderSort,
                                    onRescanLibrary = viewModel::rescanLibrary,
                                    onUpdateFolderHierarchyOptions = viewModel::setFoldersHierarchy,
                                    videos = videos,
                                    onPlayVideo = viewModel::playVideo,
                                    onOpenVideos = {
                                        navController.navigate(MikaRoute.Videos) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenMiniPlayerSettings = {
                                        navController.navigate(MikaRoute.MiniPlayerSettings)
                                    },
                                    onOpenPlayerSettings = {
                                        navController.navigate(MikaRoute.PlayerSettings)
                                    },
                                    onBulkHide = {
                                        viewModel.hideSongs(selectedSongIds.toList())
                                    },
                                    onAddAudioFolder = viewModel::addIncludedFolderTreeUri,
                                    onAddVideoFolder = viewModel::onVideoFolderPicked,
                                    onToggleTabEnabled = viewModel::toggleTabEnabled,
                                    onMoveTab = viewModel::moveEnabledTab,
                                    onSetDefaultTab = viewModel::setDefaultTab,
                                    playHistorySongs = libraryPlayHistorySongs,
                                    onReorderEnabledTabs = viewModel::reorderEnabledTabs,
                                    onSetTabActions = viewModel::setTabActions,
                                    onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                                    onExecuteSwipeAction = executeSwipeAction,
                                    onRateAndMood = { rateMoodSong = it },
                                    onBulkShare = onBulkShareSelected,
                                    onUpdateSongSelection = viewModel::setSelectedSongIds,
                                    smartPlaylists = smartPlaylists,
                                    onCreateSmartPlaylist = {
                                        editingSmartPlaylist = null
                                        showCreateSmartPlaylist = true
                                    },
                                    onEditSmartPlaylist = { spl ->
                                        showCreateSmartPlaylist = false
                                        editingSmartPlaylist = spl
                                    },
                                    onDeleteSmartPlaylist = viewModel::deleteSmartPlaylist,
                                    onDuplicateSmartPlaylist = viewModel::duplicateSmartPlaylist,
                                    onOpenSmartPlaylist = { id ->
                                        navController.navigate(MikaRoute.SmartPlaylistDetail(id))
                                    },
                                    onPlaySmartPlaylist = { item ->
                                        viewModel.playSmartPlaylist(item, shuffle = false)
                                    },
                                    onFabPlayNext = {
                                        val songsForFab = librarySongs.ifEmpty { allSongs }
                                        if (songsForFab.isNotEmpty()) {
                                            viewModel.playNextSongs(songsForFab.take(100))
                                        }
                                    },
                                    onFabPlayLast = {
                                        val songsForFab = librarySongs.ifEmpty { allSongs }
                                        if (songsForFab.isNotEmpty()) {
                                            viewModel.playLastSongs(songsForFab.take(100))
                                        }
                                    },
                                    externalTabRetapTrigger = externalTabRetapTrigger,
                                    sortMenuContent = {
                                        SongSortDropdownMenu(
                                            expanded = !isInPipMode && activeSortSheet == ActiveSortSheet.SONGS,
                                            onDismissRequest = { activeSortSheet = null },
                                            currentField = settings.sortField,
                                            currentDirection = settings.sortDirection,
                                            onSelect = viewModel::setSort
                                        )
                                        MikaSortDropdownMenu(
                                            expanded = !isInPipMode && activeSortSheet == ActiveSortSheet.ALBUMS,
                                            onDismissRequest = { activeSortSheet = null },
                                            fields = AlbumSortField.entries,
                                            currentField = settings.albumSortField,
                                            currentDirection = settings.albumSortDirection,
                                            labelProvider = { it.label },
                                            iconProvider = { field ->
                                                when (field) {
                                                    AlbumSortField.NAME -> MikaIcons.Disc
                                                    AlbumSortField.ARTIST -> MikaIcons.User
                                                    AlbumSortField.TRACK_COUNT -> MikaIcons.MusicNote
                                                    AlbumSortField.YEAR -> MikaIcons.Calendar
                                                    AlbumSortField.DURATION -> MikaIcons.Clock
                                                }
                                            },
                                            onSelect = viewModel::setAlbumSort
                                        )
                                        MikaSortDropdownMenu(
                                            expanded = !isInPipMode && activeSortSheet == ActiveSortSheet.ARTISTS,
                                            onDismissRequest = { activeSortSheet = null },
                                            fields = ArtistSortField.entries,
                                            currentField = settings.artistSortField,
                                            currentDirection = settings.artistSortDirection,
                                            labelProvider = { it.label },
                                            iconProvider = { field ->
                                                when (field) {
                                                    ArtistSortField.NAME -> MikaIcons.User
                                                    ArtistSortField.TRACK_COUNT -> MikaIcons.MusicNote
                                                    ArtistSortField.ALBUM_COUNT -> MikaIcons.Disc
                                                    ArtistSortField.MOST_PLAYED -> MikaIcons.StatusUp
                                                    ArtistSortField.DURATION -> MikaIcons.Clock
                                                }
                                            },
                                            onSelect = viewModel::setArtistSort
                                        )
                                        MikaSortDropdownMenu(
                                            expanded = !isInPipMode && activeSortSheet == ActiveSortSheet.GENRES,
                                            onDismissRequest = { activeSortSheet = null },
                                            fields = GenreSortField.entries,
                                            currentField = genreSortField,
                                            currentDirection = genreSortDirection,
                                            labelProvider = { it.label },
                                            iconProvider = { field ->
                                                when (field) {
                                                    GenreSortField.NAME -> MikaIcons.Category
                                                    GenreSortField.TRACK_COUNT -> MikaIcons.MusicNote
                                                    GenreSortField.DURATION -> MikaIcons.Clock
                                                    GenreSortField.MOST_PLAYED -> MikaIcons.StatusUp
                                                    GenreSortField.AVERAGE_DURATION -> MikaIcons.SliderHorizontal
                                                }
                                            },
                                            onSelect = viewModel::setGenreSort
                                        )
                                    }
                                )
                            }

                        composable<MikaRoute.Search> {
                            val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
                            val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
                            val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
                            SearchScreen(
                                query = searchQuery,
                                results = searchResults,
                                history = searchHistory,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                showLyricsBadges = settings.showLyricsBadges,
                                onQueryChange = viewModel::updateSearchQuery,
                                onCommitQuery = viewModel::commitSearchQuery,
                                onRemoveHistoryItem = viewModel::removeSearchHistoryItem,
                                onClearHistory = viewModel::clearSearchHistory,
                                onBack = { navController.popBackStack() },
                                onPlaySong = { song, list -> viewModel.playSong(song, list) },
                                onShuffleSongs = { list -> viewModel.playAll(list, true) },
                                onAddAllToQueue = { list -> viewModel.addToQueue(list) },
                                onSongMoreClick = { openSongActionWindow(it) },
                                onOpenAlbum = { id -> navController.navigate(MikaRoute.AlbumDetail(id)) },
                                onOpenArtist = { id -> navController.navigate(MikaRoute.ArtistDetail(id)) },
                                onOpenPlaylist = { id -> navController.navigate(MikaRoute.PlaylistDetail(id)) },
                                onOpenSmartPlaylist = { id -> navController.navigate(MikaRoute.SmartPlaylistDetail(id)) },
                                onOpenFolder = { path ->
                                    viewModel.navigateToFolder(path)
                                    navController.navigate(MikaRoute.Folders) {
                                        popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                },
                                onOpenGenre = { genreName ->
                                    navController.navigate(MikaRoute.GenreDetail(genreName))
                                },
                                onPlayVideo = viewModel::playVideo,
                                onToggleVideoFavorite = viewModel::toggleVideoFavorite,
                                onRateAndMoodVideo = { rateMoodVideo = it },
                                onCopyVideo = { video ->
                                    viewModel.refreshVideoFolders()
                                    folderTransferInitialMove = false
                                    folderTransferVideos = listOf(video)
                                },
                                onMoveVideo = { video ->
                                    viewModel.refreshVideoFolders()
                                    folderTransferInitialMove = true
                                    folderTransferVideos = listOf(video)
                                },
                                onHideVideo = { video -> viewModel.hideVideos(listOf(video)) },
                                onShareVideo = { video -> viewModel.shareVideos(context, listOf(video)) },
                                onDeleteVideo = { video -> viewModel.requestMoveVideosToTrash(listOf(video)) },
                                onVideoMoreClick = openVideoActionWindow,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                                onExecuteSwipeAction = executeSwipeAction,
                                onRateAndMood = { rateMoodSong = it },
                                selectedSongIds = selectedSongIds,
                                onToggleSongSelection = viewModel::toggleSongSelection,
                                onSelectAllVisible = viewModel::selectAllVisible,
                                onInvertSelection = viewModel::invertSelection,
                                onClearSelection = viewModel::clearSelection,
                                onBulkFavorite = { viewModel.bulkFavorite(true) },
                                onBulkEditTags = onBulkEditSelectedTags,
                                onBulkAddToQueue = viewModel::bulkAddToQueue,
                                onBulkAddToPlaylist = onBulkAddSelectedToPlaylist,
                                onBulkHide = onBulkHideSelected,
                                onBulkMoveToTrash = viewModel::bulkMoveToTrash,
                                onBulkCopyOrMove = onBulkCopyOrMoveSelected,
                                onBrowseSongs = {
                                    viewModel.selectTab(MainTab.SONGS)
                                    navController.navigate(MikaRoute.Library) { launchSingleTop = true }
                                },
                                onBrowseAlbums = {
                                    navController.navigate(MikaRoute.Albums) { launchSingleTop = true }
                                },
                                onBrowseArtists = {
                                    navController.navigate(MikaRoute.Artists) { launchSingleTop = true }
                                },
                                onBrowseGenres = { navController.navigate(MikaRoute.Genres) },
                                onBrowseFolders = {
                                    navController.navigate(MikaRoute.Folders) {
                                        popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                },
                                onBrowsePlaylists = {
                                    navController.navigate(MikaRoute.Playlists) {
                                        popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                },
                                onBrowseComposers = {
                                    navController.navigate(MikaRoute.LibraryCategory(LibraryCategoryMode.COMPOSERS.name))
                                },
                                onBrowseYears = {
                                    navController.navigate(MikaRoute.LibraryCategory(LibraryCategoryMode.YEARS.name))
                                }
                            )
                        }

                        composable<MikaRoute.Settings> { backStackEntry ->
                            val settingsRoute = backStackEntry.toRoute<MikaRoute.Settings>()
                            val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
                            val cacheBreakdown by viewModel.cacheBreakdown.collectAsStateWithLifecycle()
                            val isCacheLoading by viewModel.isCacheLoading.collectAsStateWithLifecycle()
                            val availableFolders by viewModel.availableDeviceFolders.collectAsStateWithLifecycle()
                            val duplicateGroups by viewModel.duplicateGroups.collectAsStateWithLifecycle()
                            val isScanningDuplicates by viewModel.isScanningDuplicates.collectAsStateWithLifecycle()
                            SettingsScreen(
                                settings = settings,
                                cacheSizeBytes = cacheSizeBytes,
                                cacheBreakdown = cacheBreakdown,
                                isCacheLoading = isCacheLoading,
                                onRefreshCacheBreakdown = viewModel::refreshCacheBreakdown,
                                isScanning = isScanning,
                                songCount = rawSongs.size,
                                trashedCount = trashedSongs.size,
                                hiddenCount = hiddenSongs.size + hiddenVideos.size,
                                availableFolders = availableFolders,
                                duplicateGroups = duplicateGroups,
                                isScanningDuplicates = isScanningDuplicates,
                                isDrawerOpen = drawerState.isOpen,
                                initialCategoryName = settingsRoute.category,
                                initialHighlightKey = settingsRoute.highlightKey,
                                onOpenCategory = { categoryName, highlightKey ->
                                    navController.navigate(
                                        MikaRoute.Settings(category = categoryName, highlightKey = highlightKey)
                                    )
                                },
                                onBack = { navController.popBackStack() },
                                onOpenHiddenSongs = { navController.navigate(MikaRoute.Hidden) },
                                onSetAutoPurgeTrash30Days = viewModel::setAutoPurgeTrash30Days,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetAccentColor = viewModel::setAccentColor,
                                onSetCustomAccentColor = viewModel::setCustomAccentColor,
                                onSetAutoColoring = viewModel::setAutoColoring,
                                onSetApplyColorOnApp = { enabled ->
                                    viewModel.setColorTargets(onApp = enabled, onPlayer = null)
                                },
                                onSetApplyColorOnPlayer = { enabled ->
                                    viewModel.setColorTargets(onApp = null, onPlayer = enabled)
                                },
                                onSetFontScale = viewModel::setFontScale,
                                onSetCornerRadiusDp = viewModel::setCornerRadiusDp,
                                onSetGradientStyle = viewModel::setGradientStyle,
                                onSetGradientTargets = viewModel::setGradientTargets,
                                onToggleTabEnabled = viewModel::toggleTabEnabled,
                                onMoveTab = viewModel::moveEnabledTab,
                                onReorderEnabledTabs = viewModel::reorderEnabledTabs,
                                onSetDefaultTab = viewModel::setDefaultTab,
                                onSetTabActions = viewModel::setTabActions,
                                onRefreshFolders = viewModel::refreshDeviceFolders,
                                onToggleExcludedFolder = viewModel::toggleExcludedFolder,
                                onClearExcludedFolders = viewModel::clearExcludedFolders,
                                onSetMinDurationSec = viewModel::setMinDurationSec,
                                onSetMinFileSizeKb = viewModel::setMinFileSizeKb,
                                onRescanLibrary = viewModel::rescanLibrary,
                                onSetShowLyricsBadges = viewModel::setShowLyricsBadges,
                                onSetObeyNoMedia = viewModel::setObeyNoMedia,
                                onSetAutoScanOnStartup = viewModel::setAutoScanOnStartup,
                                onUpdateExtensionBlacklist = viewModel::updateExtensionBlacklist,
                                onSetExtensionBlacklistEnabled = viewModel::setExtensionBlacklistEnabled,
                                onSetGroupArtworkByAlbum = viewModel::setGroupArtworkByAlbum,
                                onScanDuplicates = viewModel::scanDuplicates,
                                onDeleteDuplicateSong = viewModel::deleteDuplicateSong,
                                onSetGapless = viewModel::setGaplessPlayback,
                                onSetCrossfade = viewModel::setCrossfade,
                                onSetSkipInterval = viewModel::setSkipInterval,
                                onSetRememberLastPosition = viewModel::setRememberLastPosition,
                                onSetAllowSimultaneousPlayback = viewModel::setAllowSimultaneousPlayback,
                                onSetShowBottomNavBar = viewModel::setShowBottomNavBar,
                                onSetBottomNavMode = viewModel::setBottomNavMode,
                                onSetHideTopLibraryTabs = viewModel::setHideTopLibraryTabs,
                                onSetBottomNavStyle = viewModel::setBottomNavStyle,
                                onSetNavBarPosition = viewModel::setNavBarPosition,
                                onSetShowActualArtworkInLists = viewModel::setShowActualArtworkInLists,
                                onClearArtworkCache = viewModel::clearArtworkCache,
                                onClearVideoThumbCache = viewModel::clearVideoThumbCache,
                                onClearWaveformCache = viewModel::clearWaveformCache,
                                onClearLyricsCache = viewModel::clearLyricsCache,
                                onClearMetadataCache = viewModel::clearMetadataCache,
                                onClearCoilDiskCache = viewModel::clearCoilDiskCache,
                                onClearAllAppCaches = viewModel::clearAllAppCaches,
                                onClearPlaybackHistory = viewModel::clearPlaybackHistory,
                                onClearSearchHistory = viewModel::clearSearchHistory,
                                onOpenStatistics = { navController.navigate(MikaRoute.Statistics) },
                                onOpenTrash = { navController.navigate(MikaRoute.Trash) },
                                onOpenBackup = { navController.navigate(MikaRoute.Backup) },
                                onOpenAbout = { navController.navigate(MikaRoute.About) },
                                onOpenWidgetSettings = { navController.navigate(MikaRoute.WidgetSettings) },
                                onOpenPlayerBackground = { showPlayerBackgroundDialog = true },
                                onOpenMiniPlayerSettings = { navController.navigate(MikaRoute.MiniPlayerSettings) },
                                onOpenPlayerSettings = { navController.navigate(MikaRoute.PlayerSettings) },
                                onSetPickColorsFromWallpaper = viewModel::setPickColorsFromWallpaper,
                                onSetForceMiniPlayerTrackColors = viewModel::setForceMiniPlayerTrackColors,
                                onSetUsePitchBlack = viewModel::setUsePitchBlack,
                                onSetCustomDarkAccentColor = viewModel::setCustomDarkAccentColor,
                                onSetSkipSilence = viewModel::setSkipSilence,
                                onSetCrossfadeEnabled = viewModel::setCrossfadeEnabled,
                                onSetCrossfadeDurationMs = viewModel::setCrossfadeDurationMs,
                                onSetCrossfadeTriggerLastSec = viewModel::setCrossfadeTriggerLastSec,
                                onSetCrossfadeStyle = viewModel::setCrossfadeStyle,
                                onSetPlayPauseFadeEnabled = viewModel::setPlayPauseFadeEnabled,
                                onSetPlayFadeDurationMs = viewModel::setPlayFadeDurationMs,
                                onSetPauseFadeDurationMs = viewModel::setPauseFadeDurationMs,
                                onSetJumpToFirstAfterQueue = viewModel::setJumpToFirstAfterQueue,
                                onSetPreviousButtonReplays = viewModel::setPreviousButtonReplays,
                                onSetRestorePositionMinDurationMin = viewModel::setRestorePositionMinDurationMin,
                                onSetVisualEffects = viewModel::setVisualEffects,
                                onSetArtworkGestures = viewModel::setArtworkGestures,
                                onResetArtworkGestures = viewModel::resetArtworkGestures,
                                onSetPlayerArtworkGestures = viewModel::setPlayerArtworkGestures,
                                onResetPlayerArtworkGestures = viewModel::resetPlayerArtworkGestures,
                                onSetListArtworkGestures = viewModel::setListArtworkGestures,
                                onResetListArtworkGestures = viewModel::resetListArtworkGestures,
                                onMoveBottomNavDest = viewModel::moveBottomNavDest,
                                onReorderBottomNavDest = viewModel::reorderBottomNavDest,
                                onToggleBottomNavDestHidden = viewModel::toggleBottomNavDestHidden,
                                onSetAutoScan = viewModel::setAutoScan,
                                onSetAppIconScale = viewModel::setAppIconScale,
                                onSetAppIconPreset = viewModel::setAppIconPreset,
                                onSetPlaybackIconStyle = viewModel::setPlaybackIconStyle,
                                onSetShowActualArtworkRatio = viewModel::setShowActualArtworkRatio,
                                onSetShowLikeButtonInList = viewModel::setShowLikeButtonInList,
                                onSetTrackSwipeEnabled = viewModel::setTrackSwipeEnabled,
                                onSetTrackSwipeActions = viewModel::setTrackSwipeActions,
                                onSetSwipeToOpenDrawer = viewModel::setSwipeToOpenDrawer,
                                onSetPlayingTrackHighlightStyle = viewModel::setPlayingTrackHighlightStyle,
                                onSetSongTileStyle = viewModel::setSongTileStyle,
                                onSetGeneralFont = viewModel::setGeneralFont,
                                onSetHeadingFont = viewModel::setHeadingFont,
                                onToggleStatsSectionHidden = viewModel::toggleStatsSectionHidden,
                                onMoveStatsSection = viewModel::moveStatsSection,
                                onReorderStatsSections = viewModel::reorderStatsSections,
                                onResetStatsSectionLayout = viewModel::resetStatsSectionLayout,
                                onSetShowHomeGreeting = viewModel::setShowHomeGreeting,
                                onToggleHomeSectionHidden = viewModel::toggleHomeSectionHidden,
                                onMoveHomeSection = viewModel::moveHomeSection,
                                onReorderHomeSections = viewModel::reorderHomeSections,
                                onResetHomeSectionLayout = viewModel::resetHomeSectionLayout,
                                onSetFoldersHierarchy = viewModel::setFoldersHierarchy,
                                onSetShowStatisticsFeature = viewModel::setShowStatisticsFeature,
                                onSetPartyModeEnabled = viewModel::setPartyModeEnabled,
                                onSetPartyModeEdgeColorsSwitching = viewModel::setPartyModeEdgeColorsSwitching,
                                onSetPartyModePulseEnabled = viewModel::setPartyModePulseEnabled,
                                onSetPartyModeColorPreset = viewModel::setPartyModeColorPreset,
                                onSetPartyModeThicknessDp = viewModel::setPartyModeThicknessDp,
                                onSetPartyModeRotationEnabled = viewModel::setPartyModeRotationEnabled,
                                onSetPartyModeRotationSpeed = viewModel::setPartyModeRotationSpeed,
                                onSetFloatingMiniPlayerEnabled = viewModel::setFloatingMiniPlayerEnabled,
                                onSetResumeUiEnabled = viewModel::setResumeUiEnabled,
                                onSetIncludeVideosInLibrary = viewModel::setIncludeVideosInLibrary,
                                onSetQueueSwipeEnabled = viewModel::setQueueSwipeEnabled,
                                onSetQueueSwipeActions = viewModel::setQueueSwipeActions,
                                onSetHideStatusBar = viewModel::setHideStatusBar,
                                onResetAppearanceSettings = viewModel::resetAppearanceSettings,
                                onResetAllSettings = viewModel::resetAllSettings,
                                onClearAllAppData = viewModel::clearAllAppData,
                                videoCount = videos.size,
                                onRescanVideos = viewModel::refreshVideos,
                                onSetVideoGridView = viewModel::setVideoGridView,
                                onSetRememberVideoPosition = viewModel::setRememberVideoPosition,
                                onSetAutoRotateVideo = viewModel::setAutoRotateVideo,
                                onSetDefaultVideoSpeed = viewModel::setDefaultVideoSpeed,
                                onSetVideoSeekStepSec = viewModel::setVideoSeekStepSec,
                                onSetAutoPlayOnNextPrevious = viewModel::setAutoPlayOnNextPrevious,
                                onSetAutoPlayNextVideo = viewModel::setAutoPlayNextVideo,
                                onSetVideoDoubleTapToSeek = viewModel::setVideoDoubleTapToSeek,
                                onSetVideoLongPress2xSpeed = viewModel::setVideoLongPress2xSpeed,
                                onSetVideoDoubleTapToPause = viewModel::setVideoDoubleTapToPause,
                                onSetVideoHorizontalSwipeSeek = viewModel::setVideoHorizontalSwipeSeek,
                                onSetVideoRightSwipeVolume = viewModel::setVideoRightSwipeVolume,
                                onSetVideoLeftSwipeBrightness = viewModel::setVideoLeftSwipeBrightness,
                                onSetEnablePipOnMinimize = viewModel::setEnablePipOnMinimize,
                                onSetVideoOrientationMode = viewModel::setVideoOrientationMode,
                                onSetKillPlayerOnDismiss = viewModel::setKillPlayerOnDismiss,
                                onSetOnNotificationTap = viewModel::setOnNotificationTap,
                                onSetDismissibleMiniplayer = viewModel::setDismissibleMiniplayer,
                                onSetAutoKillIdleMinutes = viewModel::setAutoKillIdleMinutes,
                                onSetNotificationStyle = viewModel::setNotificationStyle,
                                onSetNotificationLockScreenControls = viewModel::setNotificationLockScreenControls,
                                onSetNotificationShowArtwork = viewModel::setNotificationShowArtwork,
                                onSetNotificationButtons = viewModel::setNotificationButtons,
                                onSetNotificationCustomButtons = viewModel::setNotificationCustomButtons,
                                onSetLibraryFabAction = viewModel::setLibraryFabAction,
                                onTogglePipContentMode = viewModel::togglePipContentMode,
                                onSetSubpageHeaderStyles = viewModel::setSubpageHeaderStyles,
                                onSetForceSquaredTrackThumbnail = viewModel::setForceSquaredTrackThumbnail,
                                onSetTrackThumbnailSizeDp = viewModel::setTrackThumbnailSizeDp,
                                onSetTrackTileHeightDp = viewModel::setTrackTileHeightDp,
                                onSetEnableArtworkCache = viewModel::setEnableArtworkCache,
                                onSetUniqueArtworkHash = viewModel::setUniqueArtworkHash,
                                onSetLyricsConfig = viewModel::setLyricsCustomizationConfig,
                                onSetAppBackgroundWallpaper = viewModel::setAppBackgroundWallpaper,
                                onSetAppBackgroundApplyTarget = viewModel::setAppBackgroundApplyTarget,
                                onSetAppBackgroundBlurEnabled = viewModel::setAppBackgroundBlurEnabled,
                                onSetAppBackgroundBlurIntensity = viewModel::setAppBackgroundBlurIntensity,
                                onSetAppBackgroundAnimated = viewModel::setAppBackgroundAnimated,
                                onSetAppBackgroundAnimationSpeed = viewModel::setAppBackgroundAnimationSpeed,
                                onOpenBackgrounds = {
                                    navController.navigate(MikaRoute.Backgrounds) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable<MikaRoute.Statistics> {
                            val libraryStats by viewModel.libraryStats.collectAsStateWithLifecycle()
                            val playHistory by viewModel.playHistory.collectAsStateWithLifecycle()
                            val listeningAnalytics by viewModel.listeningAnalytics.collectAsStateWithLifecycle()
                            StatisticsScreen(
                                stats = libraryStats,
                                rawSongs = rawSongs,
                                albums = albums,
                                playHistory = playHistory,
                                videos = videos,
                                settings = settings,
                                analytics = listeningAnalytics,
                                onBack = { navController.popBackStack() },
                                onPlaySong = { song, list -> viewModel.playSong(song, list) },
                                onPlayTopMix = {
                                    val mix = libraryStats.topPlayedSongs.ifEmpty { allSongs.take(15) }
                                    if (mix.isNotEmpty()) {
                                        viewModel.playAll(mix, false)
                                    }
                                },
                                onOpenGenres = { navController.navigate(MikaRoute.Genres) },
                                onOpenGenre = { genreName ->
                                    navController.navigate(MikaRoute.GenreDetail(genreName))
                                },
                                onOpenBackup = { navController.navigate(MikaRoute.Backup) },
                                onOpenTrash = { navController.navigate(MikaRoute.Trash) },
                                onToggleSectionHidden = viewModel::toggleStatsSectionHidden,
                                onMoveSection = viewModel::moveStatsSection,
                                onReorderSections = viewModel::reorderStatsSections,
                                onResetSectionLayout = viewModel::resetStatsSectionLayout
                            )
                        }

                        composable<MikaRoute.Trash> {
                            val isRefreshingTrash by viewModel.isRefreshingTrash.collectAsStateWithLifecycle()
                            TrashScreen(
                                trashedSongs = trashedSongs,
                                trashedVideos = trashedVideos,
                                currentSongId = playbackState.currentSong?.id,
                                isPlayingAudio = playbackState.isPlaying,
                                currentVideoUri = videoState.currentVideo?.contentUri,
                                isPlayingVideo = videoState.isPlaying,
                                isRefreshing = isRefreshingTrash,
                                autoPurge30Days = settings.autoPurgeTrash30Days,
                                onRefreshTrash = viewModel::refreshTrash,
                                onBack = { navController.popBackStack() },
                                onPlayTrashedSong = viewModel::playFromTrashAudio,
                                onPlayTrashedVideo = viewModel::playFromTrashVideo,
                                onRestoreSong = { song -> viewModel.restoreSongsFromTrash(listOf(song.id)) },
                                onRestoreSongs = { songs -> viewModel.restoreSongsFromTrash(songs.map { it.id }) },
                                onRestoreAll = viewModel::restoreAllFromTrash,
                                onPermanentDeleteSongs = triggerPermanentDelete,
                                onRestoreVideo = { video -> viewModel.requestRestoreVideosFromTrash(listOf(video)) },
                                onRestoreVideos = viewModel::requestRestoreVideosFromTrash,
                                onRestoreAllVideos = viewModel::restoreAllVideosFromTrash,
                                onPermanentDeleteVideos = viewModel::requestPermanentDeleteVideos
                            )
                        }

                        composable<MikaRoute.Hidden> {
                            HiddenSongsScreen(
                                hiddenSongs = hiddenSongs,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                onBack = { navController.popBackStack() },
                                onPlaySong = viewModel::playFromHiddenAudio,
                                onUnhideSong = { songId -> viewModel.unhideSongs(listOf(songId)) },
                                onUnhideAll = {
                                    viewModel.unhideSongs(hiddenSongs.map { it.id })
                                    viewModel.unhideVideos(hiddenVideos.mapTo(HashSet()) { it.contentUri })
                                },
                                hiddenVideos = hiddenVideos,
                                currentVideoUri = videoState.currentVideo?.contentUri,
                                isPlayingVideo = videoState.isPlaying,
                                onPlayHiddenVideo = viewModel::playFromHiddenVideo,
                                onUnhideSongs = viewModel::unhideSongs,
                                onUnhideVideos = viewModel::unhideVideos,
                                onMoveHiddenSongsToTrash = viewModel::requestMoveToTrash,
                                onMoveHiddenVideosToTrash = viewModel::requestMoveVideosToTrash,
                                onToggleVideoFavorite = viewModel::toggleVideoFavorite,
                                onRateAndMoodVideo = { rateMoodVideo = it },
                                onCopyVideos = { list ->
                                    viewModel.refreshVideoFolders()
                                    folderTransferInitialMove = false
                                    folderTransferVideos = list
                                },
                                onMoveVideos = { list ->
                                    viewModel.refreshVideoFolders()
                                    folderTransferInitialMove = true
                                    folderTransferVideos = list
                                },
                                onCopySongs = { list ->
                                    viewModel.refreshDeviceFolders()
                                    folderTransferInitialMove = false
                                    folderTransferSongs = list
                                },
                                onMoveSongs = { list ->
                                    viewModel.refreshDeviceFolders()
                                    folderTransferInitialMove = true
                                    folderTransferSongs = list
                                },
                                onShareVideos = { list -> viewModel.shareVideos(context, list) },
                                onShowSongInfo = { infoSong = it },
                                onVideoMoreClick = openVideoActionWindow,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onExecuteSwipeAction = executeSwipeAction
                            )
                        }

                        composable<MikaRoute.About> {
                            val libraryStats by viewModel.libraryStats.collectAsStateWithLifecycle()
                            AboutScreen(
                                stats = libraryStats,
                                appIconPreset = settings.appIconPreset,
                                settings = settings,
                                onBack = { navController.popBackStack() },
                                onOpenBackup = { navController.navigate(MikaRoute.Backup) },
                                onOpenSettings = {
                                    if (!navController.popBackStack<MikaRoute.Settings>(inclusive = false)) {
                                        navController.navigate(MikaRoute.Settings()) {
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onOpenProfile = {
                                    navController.navigate(MikaRoute.Profile) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable<MikaRoute.Backup> {
                            val libraryStats by viewModel.libraryStats.collectAsStateWithLifecycle()
                            val localBackups by viewModel.localBackups.collectAsStateWithLifecycle()
                            val pendingBackupPreview by viewModel.pendingBackupPreview.collectAsStateWithLifecycle()
                            val isBackupBusy by viewModel.isBackupBusy.collectAsStateWithLifecycle()
                            BackupScreen(
                                settings = settings,
                                stats = libraryStats,
                                localBackups = localBackups,
                                pendingBackupPreview = pendingBackupPreview,
                                isBusy = isBackupBusy,
                                onBack = { navController.popBackStack() },
                                onCreateLocalBackup = viewModel::createLocalBackup,
                                onExportBackup = {
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                    exportBackupLauncher.launch("mika_backup_$stamp.zip")
                                },
                                onImportBackup = {
                                    importBackupLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                                },
                                onInspectLocalBackup = viewModel::inspectLocalBackup,
                                onDeleteLocalBackup = viewModel::deleteLocalBackup,
                                onConfirmRestore = viewModel::confirmPendingRestore,
                                onDismissRestore = viewModel::dismissPendingRestore,
                                onSetAutoBackupIntervalDays = viewModel::setAutoBackupIntervalDays,
                                onPickDefaultBackupLocation = { backupLocationTreeLauncher.launch(null) },
                                onResetDefaultBackupLocation = { viewModel.setDefaultBackupLocation(null) }
                            )
                        }

                        composable<MikaRoute.WidgetSettings> {
                            WidgetSettingsScreen(
                                initialConfig = settings.widgetConfig,
                                currentSong = playbackState.currentSong,
                                isPlaying = playbackState.isPlaying,
                                artworkAccentPair = artworkColors,
                                onSave = { config ->
                                    viewModel.saveWidgetConfig(config)
                                },
                                onReset = viewModel::resetWidgetConfig,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<MikaRoute.MiniPlayerSettings> {
                            MiniPlayerSettingsScreen(
                                settings = settings,
                                currentSong = playbackState.currentSong,
                                isPlaying = playbackState.isPlaying,
                                artworkAccentPair = artworkColors,
                                onBack = { navController.popBackStack() },
                                onUpdateMiniPlayerConfig = viewModel::saveMiniPlayerConfig,
                                onResetMiniPlayerConfig = viewModel::resetMiniPlayerConfig,
                                onSetFloatingMiniPlayerEnabled = viewModel::setFloatingMiniPlayerEnabled
                            )
                        }

                        composable<MikaRoute.PlayerSettings> {
                            PlayerSettingsScreen(
                                settings = settings,
                                currentSong = playbackState.currentSong,
                                artworkAccentPair = artworkColors,
                                onBack = { navController.popBackStack() },
                                onUpdateFullPlayerConfig = viewModel::saveFullPlayerConfig,
                                onResetFullPlayerConfig = viewModel::resetFullPlayerConfig,
                                onOpenPlayerBackground = { showPlayerBackgroundDialog = true },
                                onOpenWidgetSettings = { navController.navigate(MikaRoute.WidgetSettings) },
                                onOpenMiniPlayerSettings = { navController.navigate(MikaRoute.MiniPlayerSettings) },
                                onSetVisualEffects = viewModel::setVisualEffects,
                                onSetHideStatusBar = viewModel::setHideStatusBar,
                                onSetSeekBarStyle = viewModel::setSeekBarStyle,
                                onSetPartyModeEnabled = viewModel::setPartyModeEnabled,
                                onSetPartyModeEdgeColorsSwitching = viewModel::setPartyModeEdgeColorsSwitching,
                                onSetPartyModePulseEnabled = viewModel::setPartyModePulseEnabled,
                                onSetPartyModeColorPreset = viewModel::setPartyModeColorPreset,
                                onSetPartyModeThicknessDp = viewModel::setPartyModeThicknessDp,
                                onSetPartyModeRotationEnabled = viewModel::setPartyModeRotationEnabled,
                                onSetPartyModeRotationSpeed = viewModel::setPartyModeRotationSpeed
                            )
                        }

                        composable<MikaRoute.Albums> {
                            val albumsHeaderState = rememberMikaAutoHideHeaderState()
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .nestedScroll(albumsHeaderState.nestedScrollConnection)
                            ) {
                                MikaAutoHideHeaderContainer(state = albumsHeaderState) {
                                    MikaGlobalHeader(
                                        onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                        onOpenSearch = { navController.navigate(MikaRoute.Search) },
                                        onOpenSettings = {
                                            navController.navigate(MikaRoute.Settings()) { launchSingleTop = true }
                                        }
                                    )
                                }
                                dev.sagor.mika.ui.screens.AlbumsScreen(
                                    albums = albums,
                                    onAlbumClick = { id -> navController.navigate(MikaRoute.AlbumDetail(id)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        composable<MikaRoute.Artists> {
                            val artistsHeaderState = rememberMikaAutoHideHeaderState()
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .nestedScroll(artistsHeaderState.nestedScrollConnection)
                            ) {
                                MikaAutoHideHeaderContainer(state = artistsHeaderState) {
                                    MikaGlobalHeader(
                                        onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                        onOpenSearch = { navController.navigate(MikaRoute.Search) },
                                        onOpenSettings = {
                                            navController.navigate(MikaRoute.Settings()) { launchSingleTop = true }
                                        }
                                    )
                                }
                                dev.sagor.mika.ui.screens.ArtistsScreen(
                                    artists = artists,
                                    onArtistClick = { id -> navController.navigate(MikaRoute.ArtistDetail(id)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        composable<MikaRoute.Genres> {
                            GenresScreen(
                                genres = genres,
                                sortField = genreSortField,
                                sortDirection = genreSortDirection,
                                onUpdateSort = viewModel::setGenreSort,
                                onBack = { navController.popBackStack() },
                                onGenreClick = { genreName ->
                                    navController.navigate(MikaRoute.GenreDetail(genreName))
                                }
                            )
                        }

                        composable<MikaRoute.GenreDetail> { backStackEntry ->
                            val route = backStackEntry.toRoute<MikaRoute.GenreDetail>()
                            val genreSongs = remember(allSongs, route.genreName) {
                                allSongs.filter { s ->
                                    val resolvedGenre = s.genre.trim().ifBlank { "Other / Untagged" }
                                    resolvedGenre.equals(route.genreName, ignoreCase = true)
                                }
                            }
                            GenreDetailScreen(
                                genreName = route.genreName,
                                songs = genreSongs,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                showLyricsBadges = settings.showLyricsBadges,
                                onBack = { navController.popBackStack() },
                                onPlayAll = { list, shuffle -> viewModel.playAll(list, shuffle) },
                                onPlaySong = { song, list -> viewModel.playSong(song, list) },
                                onSongMoreClick = { openSongActionWindow(it) },
                                onLyricsBadgeLongClick = openFullLyricsForSong,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                                onExecuteSwipeAction = executeSwipeAction,
                                onRateAndMood = { rateMoodSong = it },
                                selectedSongIds = selectedSongIds,
                                onToggleSongSelection = viewModel::toggleSongSelection,
                                onSelectAllVisible = viewModel::selectAllVisible,
                                onInvertSelection = viewModel::invertSelection,
                                onClearSelection = viewModel::clearSelection,
                                onBulkFavorite = { viewModel.bulkFavorite(true) },
                                onBulkEditTags = onBulkEditSelectedTags,
                                onBulkAddToQueue = viewModel::bulkAddToQueue,
                                onBulkAddToPlaylist = onBulkAddSelectedToPlaylist,
                                onBulkHide = onBulkHideSelected,
                                onBulkMoveToTrash = viewModel::bulkMoveToTrash,
                                onBulkCopyOrMove = onBulkCopyOrMoveSelected
                            )
                        }

                        composable<MikaRoute.Collection> { backStackEntry ->
                            val route = backStackEntry.toRoute<MikaRoute.Collection>()
                            val collectionType = CollectionType.entries.firstOrNull {
                                it.name == route.collectionType
                            } ?: CollectionType.FAVORITES
                            val collectionSongs = when (collectionType) {
                                CollectionType.FAVORITES -> favorites
                                CollectionType.LYRICS -> lyricsSongs
                                CollectionType.RECENTLY_PLAYED -> recentlyPlayed
                                CollectionType.MOST_PLAYED -> mostPlayed
                                CollectionType.RECENTLY_ADDED -> recentlyAdded
                                CollectionType.HISTORY -> {
                                    val colHistorySongs by viewModel.playHistorySongs.collectAsStateWithLifecycle()
                                    colHistorySongs
                                }
                            }
                            CollectionScreen(
                                collectionType = collectionType,
                                songs = collectionSongs,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                showLyricsBadges = settings.showLyricsBadges,
                                onBack = { navController.popBackStack() },
                                onPlayAll = { list, shuffle -> viewModel.playAll(list, shuffle) },
                                onPlaySong = { song, list -> viewModel.playSong(song, list) },
                                onSongMoreClick = { openSongActionWindow(it) },
                                onLyricsBadgeLongClick = openFullLyricsForSong,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                                onExecuteSwipeAction = executeSwipeAction,
                                onRateAndMood = { rateMoodSong = it },
                                selectedSongIds = selectedSongIds,
                                onToggleSongSelection = viewModel::toggleSongSelection,
                                onSelectAllVisible = viewModel::selectAllVisible,
                                onInvertSelection = viewModel::invertSelection,
                                onClearSelection = viewModel::clearSelection,
                                onBulkFavorite = { viewModel.bulkFavorite(true) },
                                onBulkEditTags = onBulkEditSelectedTags,
                                onBulkAddToQueue = viewModel::bulkAddToQueue,
                                onBulkAddToPlaylist = onBulkAddSelectedToPlaylist,
                                onBulkHide = onBulkHideSelected,
                                onBulkMoveToTrash = viewModel::bulkMoveToTrash,
                                onBulkCopyOrMove = onBulkCopyOrMoveSelected
                            )
                        }

                        composable<MikaRoute.LibraryCategory> { backStackEntry ->
                            val route = backStackEntry.toRoute<MikaRoute.LibraryCategory>()
                            val mode = LibraryCategoryMode.entries.firstOrNull {
                                it.name == route.mode
                            } ?: LibraryCategoryMode.MOODS
                            var composerMap by remember(mode) { mutableStateOf<Map<Long, String>>(emptyMap()) }
                            LaunchedEffect(mode, allSongs.size) {
                                if (mode == LibraryCategoryMode.COMPOSERS) {
                                    composerMap = viewModel.loadSongComposersMap()
                                }
                            }
                            LibraryCategoryScreen(
                                mode = mode,
                                allSongs = allSongs,
                                songComposersById = composerMap,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                showLyricsBadges = settings.showLyricsBadges,
                                onBack = { navController.popBackStack() },
                                onPlayAll = { list, shuffle -> viewModel.playAll(list, shuffle) },
                                onPlaySong = { song, list -> viewModel.playSong(song, list) },
                                onSongMoreClick = { openSongActionWindow(it) },
                                onLyricsBadgeLongClick = openFullLyricsForSong,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                                onExecuteSwipeAction = executeSwipeAction,
                                onRateAndMood = { rateMoodSong = it }
                            )
                        }

                        composable<MikaRoute.Lyrics> {
                            LyricsScreen(
                                playbackState = playbackState,
                                lyrics = currentLyrics,
                                progressFlow = viewModel.playbackProgress,
                                artworkAccentPair = artworkColors,
                                onBack = { navController.popBackStack() },
                                onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                                onSkipNext = viewModel.playbackController::skipNext,
                                onSkipPrevious = viewModel.playbackController::skipPrevious,
                                onSeekTo = viewModel.playbackController::seekTo,
                                onImportLyrics = { importLyricsLauncher.launch(arrayOf("*/*")) },
                                onSaveCustomLyrics = viewModel::saveCustomLyricsForCurrentSong,
                                onClearCustomLyrics = viewModel::clearCustomLyricsForCurrentSong,
                                onOpenPlayer = {
                                    navController.popBackStack()
                                    openFullPlayer()
                                },
                                lyricsViewConfig = settings.lyricsConfig.expandedView
                            )
                        }

                        composable<MikaRoute.PlaylistDetail> { backStackEntry ->
                            val route = backStackEntry.toRoute<MikaRoute.PlaylistDetail>()
                            val playlist = playlists.firstOrNull { it.id == route.playlistId }
                            PlaylistDetailScreen(
                                playlist = playlist,
                                allSongs = allSongs,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                onBack = { navController.popBackStack() },
                                onPlayAll = { songs, shuffle ->
                                    viewModel.playAll(songs, shuffle, playlistId = route.playlistId)
                                },
                                onPlaySong = { song, list ->
                                    viewModel.playSong(song, list, playlistId = route.playlistId)
                                },
                                onAddSongs = { ids -> viewModel.addSongsToPlaylist(route.playlistId, ids) },
                                onRemoveSong = { songId ->
                                    viewModel.removeSongFromPlaylist(route.playlistId, songId)
                                },
                                onReorderSongs = { ordered ->
                                    viewModel.reorderPlaylistSongs(route.playlistId, ordered)
                                },
                                onRenamePlaylist = { newName ->
                                    viewModel.renamePlaylist(route.playlistId, newName)
                                },
                                selectedSongIds = selectedSongIds,
                                onToggleSongSelection = viewModel::toggleSongSelection,
                                onSelectAllVisible = viewModel::selectAllVisible,
                                onInvertSelection = viewModel::invertSelection,
                                onClearSelection = viewModel::clearSelection,
                                onBulkFavorite = { viewModel.bulkFavorite(true) },
                                onBulkEditTags = onBulkEditSelectedTags,
                                onBulkAddToQueue = viewModel::bulkAddToQueue,
                                onBulkAddToPlaylist = onBulkAddSelectedToPlaylist,
                                onBulkHide = onBulkHideSelected,
                                onBulkMoveToTrash = viewModel::bulkMoveToTrash,
                                onBulkCopyOrMove = onBulkCopyOrMoveSelected,
                                onSongMoreClick = { openSongActionWindow(it) },
                                existingNamesLowercase = allPlaylistNamesLowercase
                            )
                        }

                        composable<MikaRoute.SmartPlaylistDetail> { backStackEntry ->
                            val route = backStackEntry.toRoute<MikaRoute.SmartPlaylistDetail>()
                            val smartPlaylistItem = smartPlaylists.firstOrNull {
                                it.smartPlaylist.id == route.smartPlaylistId
                            }
                            SmartPlaylistDetailScreen(
                                smartPlaylistWithSongs = smartPlaylistItem,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                onBack = { navController.popBackStack() },
                                onPlayAll = { item, shuffle ->
                                    viewModel.playSmartPlaylist(item, shuffle = shuffle)
                                },
                                onPlaySong = { item, index ->
                                    viewModel.playSmartPlaylist(item, shuffle = false, startIndex = index)
                                },
                                onEditRules = { spl ->
                                    showCreateSmartPlaylist = false
                                    editingSmartPlaylist = spl
                                },
                                onDuplicate = { spl ->
                                    viewModel.duplicateSmartPlaylist(spl)
                                },
                                onDelete = { id ->
                                    viewModel.deleteSmartPlaylist(id)
                                },
                                selectedSongIds = selectedSongIds,
                                onToggleSongSelection = viewModel::toggleSongSelection,
                                onSelectAllVisible = viewModel::selectAllVisible,
                                onInvertSelection = viewModel::invertSelection,
                                onClearSelection = viewModel::clearSelection,
                                onBulkFavorite = { viewModel.bulkFavorite(true) },
                                onBulkEditTags = onBulkEditSelectedTags,
                                onBulkAddToQueue = viewModel::bulkAddToQueue,
                                onBulkAddToPlaylist = onBulkAddSelectedToPlaylist,
                                onBulkCopyOrMove = onBulkCopyOrMoveSelected,
                                onBulkHide = onBulkHideSelected,
                                onBulkMoveToTrash = viewModel::bulkMoveToTrash,
                                onSongMoreClick = { openSongActionWindow(it) },
                                onRefresh = viewModel::refreshSmartPlaylist
                            )
                        }

                        composable<MikaRoute.AlbumDetail> { backStackEntry ->
                            val route = backStackEntry.toRoute<MikaRoute.AlbumDetail>()
                            val album = remember(albums, route.albumId) {
                                albums.firstOrNull { it.id == route.albumId }
                            }
                            val albumSongs = remember(rawSongs, album, route.albumId) {
                                val normName = album?.name?.trim()?.ifBlank { "Unknown Album" }?.lowercase()
                                rawSongs
                                    .filter {
                                        if (normName != null) {
                                            it.album.trim().ifBlank { "Unknown Album" }.lowercase() == normName
                                        } else {
                                            it.albumId == route.albumId
                                        }
                                    }
                                    .sortedBy { it.trackNumber }
                            }
                            AlbumDetailScreen(
                                album = album,
                                albumSongs = albumSongs,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                showLyricsBadges = settings.showLyricsBadges,
                                onBack = { navController.popBackStack() },
                                onPlayAll = { list, shuffle -> viewModel.playAll(list, shuffle) },
                                onPlaySong = { song, list -> viewModel.playSong(song, list) },
                                onSongMoreClick = { openSongActionWindow(it) },
                                onLyricsBadgeLongClick = openFullLyricsForSong,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                                onExecuteSwipeAction = executeSwipeAction,
                                onRateAndMood = { rateMoodSong = it },
                                selectedSongIds = selectedSongIds,
                                onToggleSongSelection = viewModel::toggleSongSelection,
                                onSelectAllVisible = viewModel::selectAllVisible,
                                onInvertSelection = viewModel::invertSelection,
                                onClearSelection = viewModel::clearSelection,
                                onBulkFavorite = { viewModel.bulkFavorite(true) },
                                onBulkEditTags = onBulkEditSelectedTags,
                                onBulkAddToQueue = viewModel::bulkAddToQueue,
                                onBulkAddToPlaylist = onBulkAddSelectedToPlaylist,
                                onBulkHide = onBulkHideSelected,
                                onBulkMoveToTrash = viewModel::bulkMoveToTrash,
                                onBulkCopyOrMove = onBulkCopyOrMoveSelected
                            )
                        }

                        composable<MikaRoute.ArtistDetail> { backStackEntry ->
                            val route = backStackEntry.toRoute<MikaRoute.ArtistDetail>()
                            val artist = remember(artists, route.artistId) {
                                artists.firstOrNull { it.id == route.artistId }
                            }
                            val artistSongs = remember(rawSongs, artist, route.artistId) {
                                val normName = artist?.name?.trim()?.ifBlank { "Unknown Artist" }?.lowercase()
                                rawSongs.filter {
                                    if (normName != null) {
                                        it.artist.trim().ifBlank { "Unknown Artist" }.lowercase() == normName
                                    } else {
                                        it.artistId == route.artistId
                                    }
                                }
                            }
                            val artistAlbums = remember(albums, artistSongs) {
                                val albumNames = artistSongs.mapTo(HashSet(artistSongs.size)) {
                                    it.album.trim().ifBlank { "Unknown Album" }.lowercase()
                                }
                                albums.filter {
                                    it.name.trim().ifBlank { "Unknown Album" }.lowercase() in albumNames
                                }
                            }
                            ArtistDetailScreen(
                                artist = artist,
                                artistAlbums = artistAlbums,
                                artistSongs = artistSongs,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                showLyricsBadges = settings.showLyricsBadges,
                                onBack = { navController.popBackStack() },
                                onAlbumClick = { id -> navController.navigate(MikaRoute.AlbumDetail(id)) },
                                onPlayAll = { list, shuffle -> viewModel.playAll(list, shuffle) },
                                onPlaySong = { song, list -> viewModel.playSong(song, list) },
                                onSongMoreClick = { openSongActionWindow(it) },
                                onLyricsBadgeLongClick = openFullLyricsForSong,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                                onExecuteSwipeAction = executeSwipeAction,
                                onRateAndMood = { rateMoodSong = it },
                                selectedSongIds = selectedSongIds,
                                onToggleSongSelection = viewModel::toggleSongSelection,
                                onSelectAllVisible = viewModel::selectAllVisible,
                                onInvertSelection = viewModel::invertSelection,
                                onClearSelection = viewModel::clearSelection,
                                onBulkFavorite = { viewModel.bulkFavorite(true) },
                                onBulkEditTags = onBulkEditSelectedTags,
                                onBulkAddToQueue = viewModel::bulkAddToQueue,
                                onBulkAddToPlaylist = onBulkAddSelectedToPlaylist,
                                onBulkHide = onBulkHideSelected,
                                onBulkMoveToTrash = viewModel::bulkMoveToTrash,
                                onBulkCopyOrMove = onBulkCopyOrMoveSelected
                            )
                        }
                        composable<MikaRoute.Videos> {
                            VideosScreen(
                                videos = videos,
                                currentVideoId = videoState.currentVideo?.id,
                                isPlaying = videoState.isPlaying,
                                isLoading = isLoadingVideos,
                                sortField = videoSortField,
                                sortDirection = videoSortDirection,
                                bottomNavVisible = showCompactBottomNav,
                                onPlayVideo = viewModel::playVideo,
                                onRemoveVideo = { video -> viewModel.requestMoveVideosToTrash(listOf(video)) },
                                onSetSort = viewModel::setVideoSort,
                                onRefresh = { viewModel.refreshVideos(deepScan = false) },
                                onDeepScan = viewModel::deepScanVideos,
                                onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                onOpenSettings = {
                                    navController.navigate(MikaRoute.Settings()) { launchSingleTop = true }
                                },
                                onOpenSearch = {
                                    navController.navigate(MikaRoute.Search) { launchSingleTop = true }
                                },
                                onPickVideos = {
                                    pickVideosLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onPickVideoFolder = {
                                    pickVideoFolderLauncher.launch(VideoScanner.suggestedVideosInitialTreeUri())
                                },
                                isGridView = settings.videoGridView,
                                onToggleGridView = viewModel::setVideoGridView,
                                persistedViewMode = settings.videoViewMode,
                                onSelectViewMode = viewModel::setVideoViewMode,
                                onCopyVideos = { list ->
                                    viewModel.refreshVideoFolders()
                                    folderTransferInitialMove = false
                                    folderTransferVideos = list
                                },
                                onMoveVideos = { list ->
                                    viewModel.refreshVideoFolders()
                                    folderTransferInitialMove = true
                                    folderTransferVideos = list
                                },
                                onDeleteVideos = viewModel::requestMoveVideosToTrash,
                                onHideVideos = viewModel::hideVideos,
                                onShareVideos = { list -> viewModel.shareVideos(context, list) },
                                onToggleVideoFavorite = viewModel::toggleVideoFavorite,
                                onBulkFavoriteVideos = viewModel::bulkSetVideosFavorite,
                                onRateAndMoodVideo = { rateMoodVideo = it },
                                onEditVideoTags = { list -> if (list.isNotEmpty()) tagEditorVideos = list },
                                scrollToTopTrigger = videosScrollToTopTrigger,
                                onSelectionModeChange = { active -> isVideoSelectionActive = active },
                                hasStoragePermission = hasVideoPermission || videos.isNotEmpty() || settings.videoFolderUris.isNotEmpty(),
                                onRequestStoragePermission = {
                                    if (!hasVideoPermission) {
                                        requestAudioPermissions()
                                    } else {
                                        pickVideoFolderLauncher.launch(VideoScanner.suggestedVideosInitialTreeUri())
                                    }
                                },
                                onAddVideosToPlaylist = { list ->
                                    val ids = viewModel.playlistSongIdsForVideos(list)
                                    if (ids.isNotEmpty()) {
                                        playlistSongIdsToAdd = ids
                                    }
                                },
                                onExcludeFolder = viewModel::toggleExcludedFolder,
                                onVideoMoreClick = openVideoActionWindow
                            )
                        }
                        composable<MikaRoute.Radio> {
                            val radioVm: dev.sagor.mika.ui.viewmodel.RadioViewModel = viewModel()
                            val bottomInsetDp = LocalMikaMiniPlayerBottomInset.current.value.toInt().coerceAtLeast(24) + 24
                            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                dev.sagor.mika.ui.screens.RadioScreen(
                                    viewModel = radioVm,
                                    currentStationUuid = playbackState.currentSong?.takeIf { it.isLiveStream }?.radioStationUuid,
                                    currentStreamUrl = playbackState.currentSong?.takeIf { it.isLiveStream }?.contentUri,
                                    isPlaying = playbackState.isPlaying,
                                    isBuffering = playbackState.isBuffering,
                                    liveStreamMetadata = liveStreamMetadata,
                                    bottomClearanceDp = bottomInsetDp,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                        composable<MikaRoute.Playlists> {
                            val playlistsHeaderState = rememberMikaAutoHideHeaderState()
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .nestedScroll(playlistsHeaderState.nestedScrollConnection)
                            ) {
                                MikaAutoHideHeaderContainer(state = playlistsHeaderState) {
                                    MikaGlobalHeader(
                                        onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                        onOpenSearch = { navController.navigate(MikaRoute.Search) },
                                        onOpenSettings = {
                                            navController.navigate(MikaRoute.Settings()) {
                                                launchSingleTop = true
                                            }
                                        },
                                        drawerButtonTestTag = "playlists_route_drawer_button",
                                        searchButtonTestTag = "playlists_route_search_button",
                                        settingsButtonTestTag = "playlists_route_settings_button",
                                        searchDescription = "Search music"
                                    )
                                }
                                PlaylistsScreen(
                                    playlists = sortedPlaylists,
                                    favoritesCount = favorites.size,
                                    lyricsCount = lyricsSongs.size,
                                    mostPlayedCount = mostPlayed.size,
                                    recentlyPlayedCount = recentlyPlayed.size,
                                    onCreatePlaylist = { viewModel.createPlaylist(it) },
                                    onCreateRandomPlaylist = { name -> viewModel.createPlaylist(name, allSongs.shuffled().take(30).map { it.id }) },
                                    onRenamePlaylist = viewModel::renamePlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onOpenPlaylist = { id -> navController.navigate(MikaRoute.PlaylistDetail(id)) },
                                    onOpenCollection = { type -> navController.navigate(MikaRoute.Collection(type.name)) },
                                    onPlayCollection = playCollection,
                                    smartPlaylists = smartPlaylists,
                                    onCreateSmartPlaylist = {
                                        editingSmartPlaylist = null
                                        showCreateSmartPlaylist = true
                                    },
                                    onEditSmartPlaylist = { spl ->
                                        showCreateSmartPlaylist = false
                                        editingSmartPlaylist = spl
                                    },
                                    onDeleteSmartPlaylist = viewModel::deleteSmartPlaylist,
                                    onDuplicateSmartPlaylist = viewModel::duplicateSmartPlaylist,
                                    onOpenSmartPlaylist = { id -> navController.navigate(MikaRoute.SmartPlaylistDetail(id)) },
                                    onPlaySmartPlaylist = { item -> viewModel.playSmartPlaylist(item, shuffle = false) },
                                    onPlayPlaylist = { pl ->
                                        if (pl.songs.isNotEmpty()) {
                                            viewModel.playAll(pl.songs, false, playlistId = pl.id)
                                        }
                                    },
                                    scrollToTopTrigger = playlistsScrollToTopTrigger,
                                    unifiedEntries = unifiedPlaylists,
                                    existingNamesLowercase = allPlaylistNamesLowercase,
                                    currentSortField = settings.playlistSortField,
                                    currentSortDirection = settings.playlistSortDirection,
                                    onSelectSort = viewModel::setPlaylistSort,
                                    pinnedPlaylistKeys = settings.pinnedPlaylistKeys,
                                    onTogglePinPlaylist = viewModel::togglePinPlaylist,
                                    resumeUiEnabled = settings.resumeUiEnabled,
                                    lastPlayedPlaylistKey = lastPlayedPlaylistKey,
                                    onResumePlaylist = { entry ->
                                        when (entry) {
                                            is dev.sagor.mika.ui.viewmodel.UnifiedPlaylistEntry.Normal -> {
                                                viewModel.recordLastPlayedPlaylistKey("normal_${entry.playlist.id}")
                                                if (entry.playlist.songs.isNotEmpty()) {
                                                    viewModel.resumeCollectionPlayback(entry.playlist.songs, playlistId = entry.playlist.id)
                                                } else {
                                                    navController.navigate(MikaRoute.PlaylistDetail(entry.playlist.id))
                                                }
                                            }
                                            is dev.sagor.mika.ui.viewmodel.UnifiedPlaylistEntry.Smart -> {
                                                viewModel.recordLastPlayedPlaylistKey("smart_${entry.item.smartPlaylist.id}")
                                                if (entry.item.songs.isNotEmpty()) {
                                                    viewModel.resumeCollectionPlayback(entry.item.songs)
                                                } else {
                                                    navController.navigate(MikaRoute.SmartPlaylistDetail(entry.item.smartPlaylist.id))
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                )
                            }
                        }

                        composable<MikaRoute.SoundControl>(
                            enterTransition = {
                                slideInVertically(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                                    initialOffsetY = { it / 4 }
                                ) + fadeIn(animationSpec = tween(240))
                            },
                            exitTransition = {
                                slideOutVertically(
                                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                                    targetOffsetY = { it / 5 }
                                ) + fadeOut(animationSpec = tween(200))
                            },
                            popEnterTransition = {
                                slideInVertically(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                                    initialOffsetY = { it / 4 }
                                ) + fadeIn(animationSpec = tween(240))
                            },
                            popExitTransition = {
                                slideOutVertically(
                                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                                    targetOffsetY = { it / 3 }
                                ) + fadeOut(animationSpec = tween(220))
                            }
                        ) {
                            SoundControlScreen(
                                currentSpeed = playbackState.playbackSpeed,
                                skipSilence = settings.skipSilence,
                                soundControl = activeSoundControl,
                                equalizerState = equalizerState,
                                onUpdateSoundControl = viewModel::setSoundControl,
                                onToggleSkipSilence = viewModel::setSkipSilence,
                                onEqToggle = viewModel::setEqEnabled,
                                onEqSelectPreset = viewModel::applyEqPreset,
                                onEqBandChange = viewModel::updateEqBand,
                                onEqBassBoostChange = viewModel::updateBassBoost,
                                onEqVirtualizerChange = viewModel::updateVirtualizer,
                                onEqReset = viewModel::resetEqualizer,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<MikaRoute.Profile> {
                            val libraryStats by viewModel.libraryStats.collectAsStateWithLifecycle()
                            val listeningAnalytics by viewModel.listeningAnalytics.collectAsStateWithLifecycle()
                            ProfileDashboardScreen(
                                settings = settings,
                                stats = libraryStats,
                                analytics = listeningAnalytics,
                                videosCount = videos.size,
                                onBack = { navController.popBackStack() },
                                onUpdateProfile = viewModel::updateUserProfile,
                                onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                onOpenStatistics = { navController.navigate(MikaRoute.Statistics) { launchSingleTop = true } },
                                onOpenPlaylists = { navController.navigate(MikaRoute.Playlists) { launchSingleTop = true } },
                                onOpenFavorites = { navController.navigate(MikaRoute.Collection(CollectionType.FAVORITES.name)) { launchSingleTop = true } },
                                onOpenHidden = { navController.navigate(MikaRoute.Hidden) { launchSingleTop = true } },
                                onOpenTrash = {
                                    viewModel.refreshTrash()
                                    navController.navigate(MikaRoute.Trash) { launchSingleTop = true }
                                },
                                onOpenSettings = { navController.navigate(MikaRoute.Settings()) { launchSingleTop = true } }
                            )
                        }

                        composable<MikaRoute.Backgrounds> {
                            dev.sagor.mika.ui.screens.BackgroundsScreen(
                                settings = settings,
                                onBack = { navController.popBackStack() },
                                onSelectWallpaper = viewModel::setAppBackgroundWallpaper,
                                onSetApplyTarget = viewModel::setAppBackgroundApplyTarget,
                                onSetBlurEnabled = viewModel::setAppBackgroundBlurEnabled,
                                onSetBlurIntensity = viewModel::setAppBackgroundBlurIntensity,
                                onSetAnimated = viewModel::setAppBackgroundAnimated,
                                onSetAnimationSpeed = viewModel::setAppBackgroundAnimationSpeed
                            )
                        }

                    }
                            }

                    // Bottom dock: Unified Mini-Player (Audio, Local Video) / Selection Bar / Bottom Navigation Bar
                    if (showUnifiedMini || showBottomNavBarDock || showSongSelectionDock) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .onSizeChanged { sz ->
                                    if (!showSongSelectionDock && sz.height > 0 && sz.height != measuredBottomDockHeightPx) {
                                        measuredBottomDockHeightPx = sz.height
                                    }
                                }
                                .graphicsLayer {
                                    val t = (playerExpansion.value * 1.45f).coerceIn(0f, 1f)
                                    translationY = t * size.height * 0.92f
                                    alpha = 1f - (t * 1.15f).coerceIn(0f, 1f)
                                }
                        ) {
                            if (showSongSelectionDock) {
                                MikaSelectionBottomBar(
                                    visible = true,
                                    actions = listOf(
                                        MikaSelectionAction(
                                            id = "more",
                                            label = "More",
                                            icon = MikaIcons.MoreVert,
                                            onClick = onBulkMoreActionsSelected
                                        ),
                                        MikaSelectionAction(
                                            id = "favorite",
                                            label = "Favorite",
                                            icon = MikaIcons.HeartBold,
                                            onClick = { viewModel.bulkFavorite(true) }
                                        ),
                                        MikaSelectionAction(
                                            id = "queue",
                                            label = "Queue",
                                            icon = MikaIcons.Queue,
                                            onClick = viewModel::bulkAddToQueue
                                        ),
                                        MikaSelectionAction(
                                            id = "playlist",
                                            label = "Playlist",
                                            icon = MikaIcons.PlaylistAdd,
                                            onClick = onBulkAddSelectedToPlaylist
                                        ),
                                        MikaSelectionAction(
                                            id = "tags",
                                            label = "Tags",
                                            icon = MikaIcons.TagEdit,
                                            onClick = onBulkEditSelectedTags
                                        ),
                                        MikaSelectionAction(
                                            id = "transfer",
                                            label = "Copy/Move",
                                            icon = MikaIcons.FolderMove,
                                            onClick = onBulkCopyOrMoveSelected
                                        ),
                                        MikaSelectionAction(
                                            id = "share",
                                            label = "Share",
                                            icon = MikaIcons.Share,
                                            onClick = onBulkShareSelected
                                        ),
                                        MikaSelectionAction(
                                            id = "hide",
                                            label = "Hide",
                                            icon = MikaIcons.EyeSlash,
                                            onClick = onBulkHideSelected
                                        ),
                                        MikaSelectionAction(
                                            id = "trash",
                                            label = "Delete",
                                            icon = MikaIcons.Trash,
                                            isDestructive = true,
                                            onClick = viewModel::bulkMoveToTrash
                                        )
                                    )
                                )
                            } else if (showUnifiedMini) {
                                when (resolvedMiniSource) {
                                    ActiveMiniMediaSource.AUDIO_OR_SHARED -> {
                                        MiniPlayer(
                                            playbackState = playbackState,
                                            progressFlow = viewModel.playbackProgress,
                                            artworkAccentPair = artworkColors,
                                            applyNavigationBarsPadding = !showBottomNavBarDock,
                                            forceTrackColors = settings.forceMiniPlayerTrackColors,
                                            dismissibleMiniplayer = settings.dismissibleMiniplayer,
                                            onDismissMiniplayer = {
                                                showFloatingOverlayMiniPlayer = false
                                                viewModel.dismissMiniPlayer()
                                            },
                                            onOpenFullPlayer = { openFullPlayer() },
                                            onDragExpansionDelta = onDragExpansionDelta,
                                            onDragExpansionEnd = onDragExpansionEnd,
                                            onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                                            onSkipNext = viewModel.playbackController::skipNext,
                                            onSkipPrevious = viewModel.playbackController::skipPrevious,
                                            onSeekTo = viewModel.playbackController::seekTo,
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            miniPlayerConfig = settings.miniPlayerConfig,
                                            playbackIconStyle = settings.playbackIconStyle,
                                            liveStreamMetadata = liveStreamMetadata
                                        )
                                    }
                                    ActiveMiniMediaSource.LOCAL_VIDEO -> {
                                        val activeVideo = videoState.currentVideo
                                        if (activeVideo != null) {
                                            val liveVideo = remember(activeVideo, videos, hiddenVideos) {
                                                videos.firstOrNull { it.contentUri == activeVideo.contentUri }
                                                    ?: hiddenVideos.firstOrNull { it.contentUri == activeVideo.contentUri }
                                                    ?: activeVideo
                                            }
                                            val videoMiniProgressFlow = remember {
                                                MutableStateFlow(PlaybackProgressState())
                                            }
                                            LaunchedEffect(videoState.currentVideo?.contentUri) {
                                                viewModel.videoPositionState.collect { vp ->
                                                    videoMiniProgressFlow.value = PlaybackProgressState(
                                                        positionMs = vp.positionMs,
                                                        durationMs = vp.durationMs
                                                    )
                                                }
                                            }
                                            MiniPlayer(
                                                playbackState = PlaybackUiState(
                                                    currentSong = liveVideo.toUnifiedMiniSong(),
                                                    queue = videoState.queue.map { it.toUnifiedMiniSong() },
                                                    currentIndex = videoState.currentIndex.coerceAtLeast(0),
                                                    isPlaying = videoState.isPlaying
                                                ),
                                                progressFlow = videoMiniProgressFlow,
                                                artworkAccentPair = artworkColors,
                                                applyNavigationBarsPadding = !showBottomNavBarDock,
                                                forceTrackColors = settings.forceMiniPlayerTrackColors,
                                                dismissibleMiniplayer = settings.dismissibleMiniplayer,
                                                isFavoriteOverride = liveVideo.isFavorite,
                                                onDismissMiniplayer = {
                                                    viewModel.dismissLocalVideoMiniPlayer()
                                                },
                                                onOpenFullPlayer = {
                                                    viewModel.videoPlaybackController.setFullScreen(true)
                                                },
                                                onDragExpansionDelta = {},
                                                onDragExpansionEnd = { vy ->
                                                    if (vy < -280f) {
                                                        viewModel.videoPlaybackController.setFullScreen(true)
                                                    }
                                                },
                                                onTogglePlayPause = viewModel.videoPlaybackController::togglePlayPause,
                                                onSkipNext = { viewModel.skipSharedQueueFromFullVideo(1) },
                                                onSkipPrevious = { viewModel.skipSharedQueueFromFullVideo(-1) },
                                                onSeekTo = viewModel.videoPlaybackController::seekTo,
                                                onToggleFavorite = { viewModel.toggleVideoFavorite(liveVideo) },
                                                miniPlayerConfig = settings.miniPlayerConfig,
                                                playbackIconStyle = settings.playbackIconStyle
                                            )
                                        }
                                    }
                                    ActiveMiniMediaSource.NONE -> Unit
                                }
                            }

                            if (showBottomNavBarDock) {
                                val visibleBottomDests = remember(settings.bottomNavOrder, settings.hiddenBottomNavItems) {
                                    (settings.bottomNavOrder + BottomNavDest.entries)
                                        .distinct()
                                        .filter { it !in settings.hiddenBottomNavItems }
                                        .take(dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS)
                                        .ifEmpty { listOf(BottomNavDest.HOME) }
                                }
                                val navStyle = settings.bottomNavStyle
                                val dockShape = when (navStyle) {
                                    BottomNavStyle.CAPSULE_DOCK -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                                    BottomNavStyle.FLOATING_PILL -> RoundedCornerShape(28.dp)
                                    BottomNavStyle.CLASSIC_BAR,
                                    BottomNavStyle.MINIMAL_LINE -> RoundedCornerShape(0.dp)
                                }
                                val surfaceContainerColor = when (navStyle) {
                                    BottomNavStyle.CAPSULE_DOCK -> MaterialTheme.colorScheme.surfaceContainerLow
                                    BottomNavStyle.FLOATING_PILL -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f)
                                    BottomNavStyle.CLASSIC_BAR -> MaterialTheme.colorScheme.surfaceContainer
                                    BottomNavStyle.MINIMAL_LINE -> MaterialTheme.colorScheme.surface
                                }
                                val outerPaddingModifier = when (navStyle) {
                                    BottomNavStyle.FLOATING_PILL -> Modifier
                                        .navigationBarsPadding()
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                    else -> Modifier
                                }
                                val innerInsetModifier = when (navStyle) {
                                    BottomNavStyle.FLOATING_PILL -> Modifier
                                    else -> Modifier.navigationBarsPadding()
                                }
                                Surface(
                                    shape = dockShape,
                                    color = surfaceContainerColor,
                                    tonalElevation = if (navStyle == BottomNavStyle.MINIMAL_LINE) 0.dp else 3.dp,
                                    shadowElevation = when (navStyle) {
                                        BottomNavStyle.FLOATING_PILL -> 14.dp
                                        BottomNavStyle.CAPSULE_DOCK -> 10.dp
                                        BottomNavStyle.CLASSIC_BAR -> 4.dp
                                        BottomNavStyle.MINIMAL_LINE -> 0.dp
                                    },
                                    border = when (navStyle) {
                                        BottomNavStyle.MINIMAL_LINE -> null
                                        BottomNavStyle.FLOATING_PILL -> BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                        )
                                        else -> BorderStroke(
                                            0.85.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(outerPaddingModifier)
                                        .testTag("optional_bottom_nav_bar")
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        if (navStyle == BottomNavStyle.MINIMAL_LINE) {
                                            HorizontalDivider(
                                                thickness = 0.8.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                            )
                                        }
                                        val accentColor = MaterialTheme.colorScheme.primary
                                        val barHeight = if (navStyle == BottomNavStyle.MINIMAL_LINE) 56.dp else 62.dp
                                        val itemShape = RoundedCornerShape(14.dp)
                                        val pillColor = when (navStyle) {
                                            BottomNavStyle.CAPSULE_DOCK,
                                            BottomNavStyle.FLOATING_PILL -> accentColor.copy(alpha = 0.16f)
                                            BottomNavStyle.CLASSIC_BAR -> accentColor.copy(alpha = 0.12f)
                                            BottomNavStyle.MINIMAL_LINE -> Color.Transparent
                                        }
                                        val selectedDestIdx = visibleBottomDests.indexOfFirst { dest ->
                                            when (dest) {
                                                BottomNavDest.HOME -> isOnHomeRoute
                                                BottomNavDest.FOLDERS -> isOnFoldersRoute
                                                BottomNavDest.LIBRARY -> isOnLibraryRoute
                                                BottomNavDest.PLAYLISTS -> isOnPlaylistsRoute
                                                BottomNavDest.VIDEOS -> isOnVideosRoute
                                                BottomNavDest.ALBUMS -> isOnAlbumsRoute
                                                BottomNavDest.ARTISTS -> isOnArtistsRoute
                                                BottomNavDest.GENRES -> isOnGenresRoute
                                                BottomNavDest.QUEUES -> showQueueSheet
                                                BottomNavDest.FAVOURITES,
                                                BottomNavDest.HISTORY,
                                                BottomNavDest.MOST_PLAYED,
                                                BottomNavDest.MOODS,
                                                BottomNavDest.RATING,
                                                BottomNavDest.STATISTICS -> false
                                            }
                                        }
                                        BoxWithConstraints(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(innerInsetModifier)
                                                .height(barHeight)
                                                .padding(horizontal = 8.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            val destCount = visibleBottomDests.size.coerceAtLeast(1)
                                            val slotWidth = maxWidth / destCount
                                            val indicatorOffsetX by animateDpAsState(
                                                targetValue = if (selectedDestIdx >= 0) slotWidth * selectedDestIdx else 0.dp,
                                                animationSpec = MikaMotion.TabIndicatorSpring,
                                                label = "bottom_dest_pill_offset"
                                            )
                                            val indicatorAlpha by animateFloatAsState(
                                                targetValue = if (selectedDestIdx >= 0 && navStyle != BottomNavStyle.MINIMAL_LINE) 1f else 0f,
                                                animationSpec = tween(200),
                                                label = "bottom_dest_pill_alpha"
                                            )
                                            val lineOffsetX by animateDpAsState(
                                                targetValue = if (selectedDestIdx >= 0) slotWidth * selectedDestIdx else 0.dp,
                                                animationSpec = MikaMotion.TabIndicatorSpring,
                                                label = "bottom_dest_line_offset"
                                            )
                                            if (navStyle != BottomNavStyle.MINIMAL_LINE) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(slotWidth)
                                                        .height(50.dp)
                                                        .graphicsLayer {
                                                            translationX = indicatorOffsetX.toPx()
                                                            alpha = indicatorAlpha
                                                        }
                                                        .padding(horizontal = 2.dp)
                                                        .clip(itemShape)
                                                        .background(pillColor)
                                                )
                                            } else if (selectedDestIdx >= 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .width(slotWidth)
                                                        .padding(top = 4.dp)
                                                        .graphicsLayer {
                                                            translationX = lineOffsetX.toPx()
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(24.dp)
                                                            .height(2.5.dp)
                                                            .clip(CircleShape)
                                                            .background(accentColor)
                                                    )
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceEvenly,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                visibleBottomDests.forEachIndexed { idx, dest ->
                                                    val isSelected = idx == selectedDestIdx
                                                    val itemInteraction = remember { MutableInteractionSource() }
                                                    val isPressed by itemInteraction.collectIsPressedAsState()
                                                    val iconVector = when (dest) {
                                                        BottomNavDest.HOME -> if (isSelected) MikaIcons.HomeBold else MikaIcons.HomeLinear
                                                        BottomNavDest.FOLDERS -> if (isSelected) MikaIcons.FolderBold else MikaIcons.Folder
                                                        BottomNavDest.LIBRARY -> if (isSelected) MikaIcons.MusicNoteBold else MikaIcons.MusicNote
                                                        BottomNavDest.PLAYLISTS -> if (isSelected) MikaIcons.PlaylistBold else MikaIcons.Playlist
                                                        BottomNavDest.VIDEOS -> if (isSelected) MikaIcons.VideoBold else MikaIcons.VideoLinear
                                                        BottomNavDest.ALBUMS -> MikaIcons.Disc
                                                        BottomNavDest.ARTISTS -> MikaIcons.User
                                                        BottomNavDest.GENRES -> MikaIcons.Category
                                                        BottomNavDest.QUEUES -> MikaIcons.Queue
                                                        BottomNavDest.FAVOURITES -> if (isSelected) MikaIcons.HeartBold else MikaIcons.HeartLinear
                                                        BottomNavDest.HISTORY -> MikaIcons.Clock
                                                        BottomNavDest.MOST_PLAYED -> MikaIcons.TrendUp
                                                        BottomNavDest.MOODS -> MikaIcons.Mood
                                                        BottomNavDest.RATING -> if (isSelected) MikaIcons.StarFilled else MikaIcons.Star
                                                        BottomNavDest.STATISTICS -> MikaIcons.Chart
                                                    }
                                                    val itemTint by animateColorAsState(
                                                        targetValue = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                                                        label = "bottom_dest_tint_${dest.name}"
                                                    )
                                                    val iconScale by animateFloatAsState(
                                                        targetValue = when {
                                                            isPressed -> 0.88f
                                                            isSelected -> 1.10f
                                                            else -> 1.0f
                                                        },
                                                        animationSpec = spring(
                                                            dampingRatio = 0.65f,
                                                            stiffness = Spring.StiffnessMedium
                                                        ),
                                                        label = "bottom_dest_scale_${dest.name}"
                                                    )
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(50.dp)
                                                            .clip(itemShape)
                                                            .combinedClickable(
                                                                interactionSource = itemInteraction,
                                                                indication = null,
                                                                onClick = { onNavigateBottomDest(dest) },
                                                                onLongClick = { showBottomNavCustomizer = true }
                                                            )
                                                            .testTag("bottom_nav_${dest.name.lowercase()}")
                                                    ) {
                                                        if (navStyle == BottomNavStyle.MINIMAL_LINE) {
                                                            Spacer(Modifier.height(4.dp))
                                                        }
                                                        Icon(
                                                            imageVector = iconVector,
                                                            contentDescription = dest.label,
                                                            tint = itemTint,
                                                            modifier = Modifier
                                                                .size(mikaScaledIcon(24.dp))
                                                                .graphicsLayer {
                                                                    scaleX = iconScale
                                                                    scaleY = iconScale
                                                                }
                                                        )
                                                        AnimatedVisibility(
                                                            visible = isSelected,
                                                            enter = fadeIn(tween(180, delayMillis = 25)) +
                                                                expandVertically(
                                                                    animationSpec = spring(
                                                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                                                        stiffness = Spring.StiffnessMediumLow
                                                                    )
                                                                ),
                                                            exit = fadeOut(tween(120)) +
                                                                shrinkVertically(
                                                                    animationSpec = spring(
                                                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                                                        stiffness = Spring.StiffnessMedium
                                                                    )
                                                                )
                                                        ) {
                                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                                Spacer(Modifier.height(2.dp))
                                                                Text(
                                                                    text = dest.label,
                                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                                        fontSize = 11.sp,
                                                                        fontWeight = FontWeight.Bold
                                                                    ),
                                                                    color = itemTint,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Top Navigation Bar when Position == TOP
                    if (showTopNavBar) {
                        val visibleTopDests = remember(settings.bottomNavOrder, settings.hiddenBottomNavItems) {
                            (settings.bottomNavOrder + BottomNavDest.entries)
                                .distinct()
                                .filter { it !in settings.hiddenBottomNavItems }
                                .take(dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS)
                                .ifEmpty { listOf(BottomNavDest.HOME) }
                        }
                        val navStyle = settings.bottomNavStyle
                        val topDockShape = when (navStyle) {
                            BottomNavStyle.CAPSULE_DOCK -> RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                            BottomNavStyle.FLOATING_PILL -> RoundedCornerShape(28.dp)
                            BottomNavStyle.CLASSIC_BAR,
                            BottomNavStyle.MINIMAL_LINE -> RoundedCornerShape(0.dp)
                        }
                        val surfaceContainerColor = when (navStyle) {
                            BottomNavStyle.CAPSULE_DOCK -> MaterialTheme.colorScheme.surfaceContainerLow
                            BottomNavStyle.FLOATING_PILL -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f)
                            BottomNavStyle.CLASSIC_BAR -> MaterialTheme.colorScheme.surfaceContainer
                            BottomNavStyle.MINIMAL_LINE -> MaterialTheme.colorScheme.surface
                        }
                        val outerPaddingModifier = when (navStyle) {
                            BottomNavStyle.FLOATING_PILL -> Modifier
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                            else -> Modifier
                        }
                        val innerInsetModifier = when (navStyle) {
                            BottomNavStyle.FLOATING_PILL -> Modifier
                            else -> Modifier.statusBarsPadding()
                        }
                        Surface(
                            shape = topDockShape,
                            color = surfaceContainerColor,
                            tonalElevation = if (navStyle == BottomNavStyle.MINIMAL_LINE) 0.dp else 3.dp,
                            shadowElevation = when (navStyle) {
                                BottomNavStyle.FLOATING_PILL -> 10.dp
                                BottomNavStyle.CAPSULE_DOCK -> 6.dp
                                BottomNavStyle.CLASSIC_BAR -> 3.dp
                                BottomNavStyle.MINIMAL_LINE -> 0.dp
                            },
                            border = when (navStyle) {
                                BottomNavStyle.MINIMAL_LINE -> null
                                BottomNavStyle.FLOATING_PILL -> BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                )
                                else -> BorderStroke(
                                    0.85.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .onSizeChanged { sz ->
                                    if (sz.height > 0 && sz.height != measuredTopNavHeightPx) {
                                        measuredTopNavHeightPx = sz.height
                                    }
                                }
                                .then(outerPaddingModifier)
                                .testTag("optional_top_nav_bar")
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                val accentColor = MaterialTheme.colorScheme.primary
                                val barHeight = if (navStyle == BottomNavStyle.MINIMAL_LINE) 56.dp else 62.dp
                                val itemShape = RoundedCornerShape(14.dp)
                                val pillColor = when (navStyle) {
                                    BottomNavStyle.CAPSULE_DOCK,
                                    BottomNavStyle.FLOATING_PILL -> accentColor.copy(alpha = 0.16f)
                                    BottomNavStyle.CLASSIC_BAR -> accentColor.copy(alpha = 0.12f)
                                    BottomNavStyle.MINIMAL_LINE -> Color.Transparent
                                }
                                val selectedDestIdx = visibleTopDests.indexOfFirst { dest ->
                                    when (dest) {
                                        BottomNavDest.HOME -> isOnHomeRoute
                                        BottomNavDest.FOLDERS -> isOnFoldersRoute
                                        BottomNavDest.LIBRARY -> isOnLibraryRoute
                                        BottomNavDest.PLAYLISTS -> isOnPlaylistsRoute
                                        BottomNavDest.VIDEOS -> isOnVideosRoute
                                        BottomNavDest.ALBUMS -> isOnAlbumsRoute
                                        BottomNavDest.ARTISTS -> isOnArtistsRoute
                                        BottomNavDest.GENRES -> isOnGenresRoute
                                        BottomNavDest.QUEUES -> showQueueSheet
                                        BottomNavDest.FAVOURITES,
                                        BottomNavDest.HISTORY,
                                        BottomNavDest.MOST_PLAYED,
                                        BottomNavDest.MOODS,
                                        BottomNavDest.RATING,
                                        BottomNavDest.STATISTICS -> false
                                    }
                                }
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(innerInsetModifier)
                                        .height(barHeight)
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    val destCount = visibleTopDests.size.coerceAtLeast(1)
                                    val slotWidth = maxWidth / destCount
                                    val indicatorOffsetX by animateDpAsState(
                                        targetValue = if (selectedDestIdx >= 0) slotWidth * selectedDestIdx else 0.dp,
                                        animationSpec = MikaMotion.TabIndicatorSpring,
                                        label = "top_dest_pill_offset"
                                    )
                                    val indicatorAlpha by animateFloatAsState(
                                        targetValue = if (selectedDestIdx >= 0 && navStyle != BottomNavStyle.MINIMAL_LINE) 1f else 0f,
                                        animationSpec = tween(200),
                                        label = "top_dest_pill_alpha"
                                    )
                                    val lineOffsetX by animateDpAsState(
                                        targetValue = if (selectedDestIdx >= 0) slotWidth * selectedDestIdx else 0.dp,
                                        animationSpec = MikaMotion.TabIndicatorSpring,
                                        label = "top_dest_line_offset"
                                    )
                                    if (navStyle != BottomNavStyle.MINIMAL_LINE) {
                                        Box(
                                            modifier = Modifier
                                                .width(slotWidth)
                                                .height(50.dp)
                                                .graphicsLayer {
                                                    translationX = indicatorOffsetX.toPx()
                                                    alpha = indicatorAlpha
                                                }
                                                .padding(horizontal = 2.dp)
                                                .clip(itemShape)
                                                .background(pillColor)
                                        )
                                    } else if (selectedDestIdx >= 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .width(slotWidth)
                                                .padding(bottom = 4.dp)
                                                .graphicsLayer {
                                                    translationX = lineOffsetX.toPx()
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(24.dp)
                                                    .height(2.5.dp)
                                                    .clip(CircleShape)
                                                    .background(accentColor)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        visibleTopDests.forEachIndexed { idx, dest ->
                                            val isSelected = idx == selectedDestIdx
                                            val itemInteraction = remember { MutableInteractionSource() }
                                            val isPressed by itemInteraction.collectIsPressedAsState()
                                            val iconVector = when (dest) {
                                                BottomNavDest.HOME -> if (isSelected) MikaIcons.HomeBold else MikaIcons.HomeLinear
                                                BottomNavDest.FOLDERS -> if (isSelected) MikaIcons.FolderBold else MikaIcons.Folder
                                                BottomNavDest.LIBRARY -> if (isSelected) MikaIcons.MusicNoteBold else MikaIcons.MusicNote
                                                BottomNavDest.PLAYLISTS -> if (isSelected) MikaIcons.PlaylistBold else MikaIcons.Playlist
                                                BottomNavDest.VIDEOS -> if (isSelected) MikaIcons.VideoBold else MikaIcons.VideoLinear
                                                BottomNavDest.ALBUMS -> MikaIcons.Disc
                                                BottomNavDest.ARTISTS -> MikaIcons.User
                                                BottomNavDest.GENRES -> MikaIcons.Category
                                                BottomNavDest.QUEUES -> MikaIcons.Queue
                                                BottomNavDest.FAVOURITES -> if (isSelected) MikaIcons.HeartBold else MikaIcons.HeartLinear
                                                BottomNavDest.HISTORY -> MikaIcons.Clock
                                                BottomNavDest.MOST_PLAYED -> MikaIcons.TrendUp
                                                BottomNavDest.MOODS -> MikaIcons.Mood
                                                BottomNavDest.RATING -> if (isSelected) MikaIcons.StarFilled else MikaIcons.Star
                                                BottomNavDest.STATISTICS -> MikaIcons.Chart
                                            }
                                            val itemTint by animateColorAsState(
                                                targetValue = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                                label = "top_dest_tint_${dest.name}"
                                            )
                                            val iconScale by animateFloatAsState(
                                                targetValue = when {
                                                    isPressed -> 0.88f
                                                    isSelected -> 1.10f
                                                    else -> 1.0f
                                                },
                                                animationSpec = spring(
                                                    dampingRatio = 0.65f,
                                                    stiffness = Spring.StiffnessMedium
                                                ),
                                                label = "top_dest_scale_${dest.name}"
                                            )
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(50.dp)
                                                    .clip(itemShape)
                                                    .combinedClickable(
                                                        interactionSource = itemInteraction,
                                                        indication = null,
                                                        onClick = { onNavigateBottomDest(dest) },
                                                        onLongClick = { showBottomNavCustomizer = true }
                                                    )
                                                    .testTag("bottom_nav_${dest.name.lowercase()}")
                                            ) {
                                                Icon(
                                                    imageVector = iconVector,
                                                    contentDescription = dest.label,
                                                    tint = itemTint,
                                                    modifier = Modifier
                                                        .size(mikaScaledIcon(24.dp))
                                                        .graphicsLayer {
                                                            scaleX = iconScale
                                                            scaleY = iconScale
                                                        }
                                                )
                                                AnimatedVisibility(visible = isSelected) {
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Spacer(Modifier.height(2.dp))
                                                        Text(
                                                            text = dest.label,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold
                                                            ),
                                                            color = itemTint,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (navStyle == BottomNavStyle.MINIMAL_LINE) {
                                    HorizontalDivider(
                                        thickness = 0.8.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                    )
                                }
                            }
                        }
                    }

                    val isAnyVideoUiVisible = videoState.currentVideo != null &&
                        (videoState.isFullScreenOpen || isInPipMode)
                    LaunchedEffect(isAnyVideoUiVisible, isInPipMode) {
                        viewModel.videoPlaybackController.setUiVisibilityState(
                            visible = isAnyVideoUiVisible,
                            inPipMode = isInPipMode
                        )
                    }
                        } // End center/left content pane Box

                        if (rightPaneFraction > 0.001f) {
                            val currentFavorite = playbackState.currentSong?.let { song ->
                                song.id in favoriteSongIds || song.isFavorite
                            } == true
                            val desktopTrackWaveform by viewModel.trackWaveform.collectAsStateWithLifecycle()
                            DesktopNowPlayingPane(
                                playbackState = playbackState,
                                isFavorite = currentFavorite,
                                isEqualizerEnabled = equalizerState.enabled,
                                progressFlow = viewModel.playbackProgress,
                                lyrics = currentLyrics,
                                artworkAccentPair = artworkColors,
                                sleepTimerState = sleepTimerState,
                                skipIntervalSec = settings.skipIntervalSec,
                                trackWaveform = desktopTrackWaveform,
                                liveWaveformHistoryFlow = viewModel.liveWaveformHistory,
                                settings = settings,
                                hasLibrarySongs = allSongs.isNotEmpty(),
                                attachVideoSurface = !showFullPlayer && !isFullVideoActive && !isInPipMode,
                                onShuffleAll = { viewModel.playAll(allSongs, true) },
                                onExpandToFullScreen = { openFullPlayer() },
                                onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                                onSkipNext = viewModel.playbackController::skipNext,
                                onSkipPrevious = viewModel.playbackController::skipPrevious,
                                onSeekTo = viewModel.playbackController::seekTo,
                                onSeekRelative = viewModel.playbackController::seekRelative,
                                onSeekRelativeHoldTick = { delta ->
                                    viewModel.playbackController.seekRelative(delta, persistToDisk = false)
                                },
                                onFlushSeekPosition = viewModel.playbackController::flushSeekPosition,
                                onCyclePlayMode = viewModel.playbackController::cyclePlayMode,
                                onSetRepeatStopOnLastTrack = viewModel.playbackController::setRepeatStopOnLastTrack,
                                onSetRepeatCurrentTrack = viewModel.playbackController::setRepeatCurrentTrack,
                                onSetRepeatForMoreTimes = viewModel.playbackController::setRepeatForMoreTimes,
                                onSetRepeatAllQueue = viewModel.playbackController::setRepeatAllQueue,
                                onBeginHoldFastForward = viewModel.playbackController::beginHoldFastForward,
                                onEndHoldFastForward = viewModel.playbackController::endHoldFastForward,
                                onBeginHoldRewind = viewModel.playbackController::beginHoldRewind,
                                onStepHoldRewind = viewModel.playbackController::stepHoldRewind,
                                onEndHoldRewind = viewModel.playbackController::endHoldRewind,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onRateAndMood = { rateMoodSong = it },
                                onSaveArtwork = viewModel::saveArtworkToMikaFolder,
                                onInspectArtworkDetails = viewModel::inspectArtworkDetails,
                                onOpenSpeedPitch = {
                                    if (!isOnSoundControlRoute) {
                                        navController.navigate(MikaRoute.SoundControl) { launchSingleTop = true }
                                    }
                                },
                                onResetSpeedPitch = {
                                    viewModel.setSoundControl(
                                        settings.soundControl.copy(pitchSemitones = 0f, linkPitchToSpeed = false),
                                        speedOverride = 1.0f
                                    )
                                },
                                onOpenEqualizer = {
                                    if (!isOnSoundControlRoute) {
                                        navController.navigate(MikaRoute.SoundControl) { launchSingleTop = true }
                                    }
                                },
                                onOpenPlayerEditing = {
                                    navController.navigate(MikaRoute.PlayerSettings) { launchSingleTop = true }
                                },
                                onResetEqualizer = viewModel::resetEqualizer,
                                onOpenQueue = { showQueueSheet = true },
                                onOpenSleepTimer = { showSleepTimerSheet = true },
                                onCancelSleepTimer = viewModel.playbackController::cancelSleepTimer,
                                onOpenFullLyrics = {
                                    if (!isOnLyricsRoute) {
                                        navController.navigate(MikaRoute.Lyrics) { launchSingleTop = true }
                                    }
                                },
                                onImportLyrics = { importLyricsLauncher.launch(arrayOf("*/*")) },
                                onEditTags = { tagEditorSongs = listOf(it) },
                                onShowSongInfo = { infoSong = it },
                                onMoreClick = { openSongActionWindow(it) },
                                onOpenPlayerBackground = { showPlayerBackgroundDialog = true },
                                onShareSong = { viewModel.shareSong(context, it) },
                                onOpenSoundControl = {
                                    if (!isOnSoundControlRoute) {
                                        navController.navigate(MikaRoute.SoundControl) { launchSingleTop = true }
                                    }
                                },
                                onResetSoundControl = viewModel::resetSoundControl,
                                onUpdateFullPlayerConfig = viewModel::saveFullPlayerConfig,
                                playbackVideoAspectRatio = playbackVideoAspectRatio,
                                onAttachVideoSurface = viewModel.playbackController::attachVideoSurfaceView,
                                onDetachVideoSurface = viewModel.playbackController::detachVideoSurfaceView,
                                onExpandVideoPlayer = { s ->
                                    returnToFullPlayerAfterVideoExit = true
                                    viewModel.expandLibraryVideoToFullVideo(s)
                                },
                                onCopyOrMoveTrack = { s ->
                                    viewModel.refreshDeviceFolders()
                                    folderTransferInitialMove = false
                                    folderTransferSongs = listOf(s)
                                },
                                modifier = Modifier
                                    .weight(rightPaneFraction)
                                    .fillMaxHeight()
                            )
                        }
                    } // End adaptive Row
                    } // End wallpaper Box
                }
            }

            // Optional Floating Mini Player (pill with 3s auto-dock artwork peek)
            if (showFloatingPillMini) {
                val floatingPlaybackState = when (resolvedMiniSource) {
                    ActiveMiniMediaSource.LOCAL_VIDEO -> videoState.currentVideo?.let { vid ->
                        PlaybackUiState(
                            currentSong = vid.toUnifiedMiniSong(),
                            queue = videoState.queue.map { it.toUnifiedMiniSong() },
                            currentIndex = videoState.currentIndex.coerceAtLeast(0),
                            isPlaying = videoState.isPlaying
                        )
                    } ?: playbackState
                    else -> playbackState
                }
                FloatingMiniPlayer(
                    playbackState = floatingPlaybackState,
                    artworkAccentPair = artworkColors,
                    onOpenFullPlayer = {
                        if (resolvedMiniSource == ActiveMiniMediaSource.LOCAL_VIDEO) {
                            viewModel.videoPlaybackController.setFullScreen(true)
                        } else {
                            openFullPlayer()
                        }
                    },
                    onTogglePlayPause = {
                        if (resolvedMiniSource == ActiveMiniMediaSource.LOCAL_VIDEO) {
                            viewModel.videoPlaybackController.togglePlayPause()
                        } else {
                            viewModel.playbackController.togglePlayPause()
                        }
                    },
                    onSkipNext = {
                        if (resolvedMiniSource == ActiveMiniMediaSource.LOCAL_VIDEO) {
                            viewModel.skipSharedQueueFromFullVideo(1)
                        } else {
                            viewModel.playbackController.skipNext()
                        }
                    },
                    onSkipPrevious = {
                        if (resolvedMiniSource == ActiveMiniMediaSource.LOCAL_VIDEO) {
                            viewModel.skipSharedQueueFromFullVideo(-1)
                        } else {
                            viewModel.playbackController.skipPrevious()
                        }
                    }
                )
            }

            // Full-Screen Player Overlay with continuous 1:1 finger-drag expansion/minimize morph
            if (!isInPipMode && !isFullVideoActive && playbackState.currentSong != null && showFullPlayer) {
                val currentFavorite = playbackState.currentSong?.let { song ->
                    song.id in favoriteSongIds || song.isFavorite
                } == true
                val fullPlayerTrackWaveform by viewModel.trackWaveform.collectAsStateWithLifecycle()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = (playerExpansion.value.coerceIn(0f, 1f) * 0.55f).coerceIn(0f, 0.55f)
                        }
                        .background(Color.Black)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(actionDialogBlurModifier)
                        .graphicsLayer {
                            val exp = playerExpansion.value.coerceIn(0f, 1f)
                            val cornerPx = ((1f - exp) * 28.dp.toPx()).coerceAtLeast(0f)
                            translationY = (1f - exp) * maxHeightPx
                            val scale = 0.95f + 0.05f * exp
                            scaleX = scale
                            scaleY = scale
                            alpha = (exp * 3.5f).coerceIn(0f, 1f)
                            shape = RoundedCornerShape(
                                topStart = cornerPx.toDp(),
                                topEnd = cornerPx.toDp()
                            )
                            clip = exp < 0.999f
                        }
                ) {
                    BackHandler(
                        enabled = !drawerState.isOpen &&
                            isPlayerExpandedForBack &&
                            !showSoundControlFromPlayer &&
                            !hasBlockingModalSheet &&
                            playbackState.currentSong != null &&
                            !videoState.isFullScreenOpen
                    ) {
                        minimizeFullPlayer()
                    }
                    if (isDesktopMode) {
                        DesktopExpandedPlayerScreen(
                            playbackState = playbackState,
                            isFavorite = currentFavorite,
                            isEqualizerEnabled = equalizerState.enabled,
                            progressFlow = viewModel.playbackProgress,
                            lyrics = currentLyrics,
                            artworkAccentPair = artworkColors,
                            sleepTimerState = sleepTimerState,
                            trackWaveform = fullPlayerTrackWaveform,
                            settings = settings,
                            onMinimize = { minimizeFullPlayer() },
                            onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                            onSkipNext = viewModel.playbackController::skipNext,
                            onSkipPrevious = viewModel.playbackController::skipPrevious,
                            onSeekTo = viewModel.playbackController::seekTo,
                            onCyclePlayMode = { viewModel.playbackController.cyclePlayMode() },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onOpenSoundControl = { showSoundControlFromPlayer = true },
                            onOpenSleepTimer = { showSleepTimerSheet = true },
                            onOpenPlayerSettings = {
                                minimizeFullPlayer()
                                navController.navigate(MikaRoute.PlayerSettings) { launchSingleTop = true }
                            },
                            onOpenPlayerBackground = { showPlayerBackgroundDialog = true },
                            onImportLyrics = { importLyricsLauncher.launch(arrayOf("*/*")) },
                            onSkipToQueueIndex = { idx -> viewModel.playbackController.skipToQueueIndex(idx) },
                            onMoveQueueItem = viewModel.playbackController::moveQueueItem,
                            onRemoveFromQueue = viewModel.playbackController::removeFromQueue,
                            onMoreClick = { openSongActionWindow(it) }
                        )
                    } else {
                        FullPlayerScreen(
                            playbackState = playbackState,
                            isFavorite = currentFavorite,
                            isEqualizerEnabled = equalizerState.enabled,
                            progressFlow = viewModel.playbackProgress,
                            lyrics = currentLyrics,
                            artworkAccentPair = artworkColors,
                            sleepTimerState = sleepTimerState,
                            skipIntervalSec = settings.skipIntervalSec,
                            trackWaveform = fullPlayerTrackWaveform,
                            liveWaveformHistoryFlow = viewModel.liveWaveformHistory,
                            onMinimize = { minimizeFullPlayer() },
                            onDragExpansionDelta = onDragExpansionDelta,
                            onDragExpansionEnd = onDragExpansionEnd,
                            onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                            onSkipNext = viewModel.playbackController::skipNext,
                            onSkipPrevious = viewModel.playbackController::skipPrevious,
                            onSeekTo = viewModel.playbackController::seekTo,
                            onSeekRelative = viewModel.playbackController::seekRelative,
                            onSeekRelativeHoldTick = { delta ->
                                viewModel.playbackController.seekRelative(delta, persistToDisk = false)
                            },
                            onFlushSeekPosition = viewModel.playbackController::flushSeekPosition,
                            onCyclePlayMode = viewModel.playbackController::cyclePlayMode,
                            onSetRepeatStopOnLastTrack = viewModel.playbackController::setRepeatStopOnLastTrack,
                            onSetRepeatCurrentTrack = viewModel.playbackController::setRepeatCurrentTrack,
                            onSetRepeatForMoreTimes = viewModel.playbackController::setRepeatForMoreTimes,
                            onSetRepeatAllQueue = viewModel.playbackController::setRepeatAllQueue,
                            onBeginHoldFastForward = viewModel.playbackController::beginHoldFastForward,
                            onEndHoldFastForward = viewModel.playbackController::endHoldFastForward,
                            onBeginHoldRewind = viewModel.playbackController::beginHoldRewind,
                            onStepHoldRewind = viewModel.playbackController::stepHoldRewind,
                            onEndHoldRewind = viewModel.playbackController::endHoldRewind,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onRateAndMood = { rateMoodSong = it },
                            onSaveArtwork = viewModel::saveArtworkToMikaFolder,
                            onInspectArtworkDetails = viewModel::inspectArtworkDetails,
                            onOpenSpeedPitch = { showSoundControlFromPlayer = true },
                            onResetSpeedPitch = {
                                viewModel.setSoundControl(
                                    settings.soundControl.copy(pitchSemitones = 0f, linkPitchToSpeed = false),
                                    speedOverride = 1.0f
                                )
                            },
                            onOpenEqualizer = { showSoundControlFromPlayer = true },
                            onOpenPlayerEditing = {
                                minimizeFullPlayer()
                                navController.navigate(MikaRoute.PlayerSettings) { launchSingleTop = true }
                            },
                            onResetEqualizer = viewModel::resetEqualizer,
                            onOpenQueue = { showQueueSheet = true },
                            onOpenSleepTimer = { showSleepTimerSheet = true },
                            onCancelSleepTimer = viewModel.playbackController::cancelSleepTimer,
                            onOpenFullLyrics = {
                                minimizeFullPlayer()
                                navController.navigate(MikaRoute.Lyrics)
                            },
                            onImportLyrics = { importLyricsLauncher.launch(arrayOf("*/*")) },
                            onEditTags = { tagEditorSongs = listOf(it) },
                            onShowSongInfo = { infoSong = it },
                            onMoreClick = { openSongActionWindow(it) },
                            settings = settings,
                            onOpenPlayerBackground = { showPlayerBackgroundDialog = true },
                            onShareSong = { viewModel.shareSong(context, it) },
                            onOpenSoundControl = {
                                showSoundControlFromPlayer = true
                            },
                            onResetSoundControl = viewModel::resetSoundControl,
                            onUpdateFullPlayerConfig = viewModel::saveFullPlayerConfig,
                            playbackVideoAspectRatio = playbackVideoAspectRatio,
                            onAttachVideoSurface = viewModel.playbackController::attachVideoSurfaceView,
                            onDetachVideoSurface = viewModel.playbackController::detachVideoSurfaceView,
                            onExpandVideoPlayer = { s ->
                                returnToFullPlayerAfterVideoExit = true
                                viewModel.expandLibraryVideoToFullVideo(s)
                            },
                            onCopyOrMoveTrack = { s ->
                                viewModel.refreshDeviceFolders()
                                folderTransferInitialMove = false
                                folderTransferSongs = listOf(s)
                            },
                            liveStreamMetadata = liveStreamMetadata
                        )
                    }

                    AnimatedVisibility(
                        visible = showSoundControlFromPlayer,
                        enter = slideInVertically(
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                            initialOffsetY = { it / 4 }
                        ) + fadeIn(animationSpec = tween(240)),
                        exit = slideOutVertically(
                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                            targetOffsetY = { it / 4 }
                        ) + fadeOut(animationSpec = tween(200)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        BackHandler { showSoundControlFromPlayer = false }
                        CompositionLocalProvider(LocalMikaMiniPlayerBottomInset provides 0.dp) {
                            SoundControlScreen(
                                currentSpeed = playbackState.playbackSpeed,
                                skipSilence = settings.skipSilence,
                                soundControl = activeSoundControl,
                                equalizerState = equalizerState,
                                onUpdateSoundControl = viewModel::setSoundControl,
                                onToggleSkipSilence = viewModel::setSkipSilence,
                                onEqToggle = viewModel::setEqEnabled,
                                onEqSelectPreset = viewModel::applyEqPreset,
                                onEqBandChange = viewModel::updateEqBand,
                                onEqBassBoostChange = viewModel::updateBassBoost,
                                onEqVirtualizerChange = viewModel::updateVirtualizer,
                                onEqReset = viewModel::resetEqualizer,
                                onBack = { showSoundControlFromPlayer = false }
                            )
                        }
                    }
                }
            }

            // Full-Screen Video Player Overlay (smooth fade+scale over audio/library screen; zero delay in System PiP)
            if (isInPipMode) {
                val activeSong = playbackState.currentSong
                val useLyricsPip = activeSong != null &&
                    PipContentMode.LYRICS in settings.enabledPipModes &&
                    (!currentLyrics?.lines.isNullOrEmpty() || PipContentMode.ARTWORK !in settings.enabledPipModes)
                val useArtworkPip = activeSong != null && PipContentMode.ARTWORK in settings.enabledPipModes
                if (videoState.currentVideo != null) {
                    SystemPipVideoSurface(
                        isPlaying = videoState.isPlaying,
                        videoAspectRatio = videoAspectRatio,
                        onAttachSurface = viewModel.videoPlaybackController::attachSurfaceView,
                        onDetachSurface = viewModel.videoPlaybackController::detachSurfaceView,
                        modifier = Modifier.zIndex(20f)
                    )
                } else if (activeSong?.isVideoTrack() == true) {
                    SystemPipVideoSurface(
                        isPlaying = playbackState.isPlaying,
                        videoAspectRatio = playbackVideoAspectRatio,
                        onAttachSurface = viewModel.playbackController::attachVideoSurfaceView,
                        onDetachSurface = viewModel.playbackController::detachVideoSurfaceView,
                        modifier = Modifier.zIndex(20f)
                    )
                } else if (activeSong != null && useLyricsPip) {
                    SystemPipAudioLyricsOverlay(
                        song = activeSong,
                        lyrics = currentLyrics,
                        progressFlow = viewModel.playbackProgress,
                        isPlaying = playbackState.isPlaying,
                        artworkColors = artworkColors,
                        modifier = Modifier.zIndex(20f)
                    )
                } else if (activeSong != null && useArtworkPip) {
                    SystemPipAudioArtworkOverlay(
                        song = activeSong,
                        progressFlow = viewModel.playbackProgress,
                        isPlaying = playbackState.isPlaying,
                        artworkColors = artworkColors,
                        modifier = Modifier.zIndex(20f)
                    )
                }
            } else {
                AnimatedVisibility(
                    visible = isFullVideoActive,
                    enter = fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.96f, animationSpec = tween(240, easing = FastOutSlowInEasing)),
                    exit = fadeOut(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                        scaleOut(targetScale = 0.96f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                    modifier = Modifier.zIndex(20f)
                ) {
                    val renderState = if (isFullVideoActive) videoState else cachedExitVideoState
                    val activeVideo = renderState?.currentVideo
                    if (renderState != null && activeVideo != null) {
                        val liveActiveVideo = videos.firstOrNull { it.contentUri == activeVideo.contentUri }
                            ?: hiddenVideos.firstOrNull { it.contentUri == activeVideo.contentUri }
                            ?: activeVideo
                        FullVideoPlayerScreen(
                            videoState = if (liveActiveVideo != activeVideo) {
                                renderState.copy(currentVideo = liveActiveVideo)
                            } else {
                                renderState
                            },
                            videoAspectRatio = videoAspectRatio,
                            onMinimize = {
                                val shouldReturnToAudio = returnToFullPlayerAfterVideoExit
                                returnToFullPlayerAfterVideoExit = false
                                if (shouldReturnToAudio && playbackState.queue.isNotEmpty()) {
                                    coroutineScope.launch { playerExpansion.snapTo(1f) }
                                }
                                viewModel.returnFromFullVideoToMusicPlayer(reopenFullPlayer = shouldReturnToAudio)
                            },
                            onAttachSurface = { sv ->
                                if (isFullVideoActive && !isInPipMode) {
                                    viewModel.videoPlaybackController.attachSurfaceView(sv)
                                }
                            },
                            onDetachSurface = viewModel.videoPlaybackController::detachSurfaceView,
                            onAttachTextureView = { tv ->
                                if (isFullVideoActive && !isInPipMode) {
                                    viewModel.videoPlaybackController.attachTextureView(tv)
                                }
                            },
                            onDetachTextureView = viewModel.videoPlaybackController::detachTextureView,
                            systemHideStatusBar = settings.hideStatusBar,
                            onTogglePlayPause = viewModel.videoPlaybackController::togglePlayPause,
                            onSeekTo = viewModel.videoPlaybackController::seekTo,
                            onSeekRelative = viewModel.videoPlaybackController::seekRelative,
                            onSkipNext = { viewModel.skipSharedQueueFromFullVideo(1) },
                            onSkipPrevious = { viewModel.skipSharedQueueFromFullVideo(-1) },
                            onSetSpeed = viewModel::setSharedPlaybackSpeed,
                            onSetTemporarySpeed = { speed ->
                                viewModel.videoPlaybackController.setPlaybackSpeed(speed, isTemporary = true)
                            },
                            onReleaseTemporarySpeed = viewModel.videoPlaybackController::releaseTemporarySpeed,
                            onCycleResizeMode = viewModel.videoPlaybackController::cycleResizeMode,
                            onToggleLock = viewModel.videoPlaybackController::toggleControlsLocked,
                            onToggleMute = viewModel.videoPlaybackController::toggleMute,
                            onCycleRepeatMode = viewModel.videoPlaybackController::cycleRepeatMode,
                            isInPipMode = false,
                            onEnterPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) onEnterPip else null,
                            onVideoSurfaceBoundsChanged = onFullScreenVideoBoundsChanged,
                            positionStateFlow = viewModel.videoPositionState,
                            hasMeasuredVideoAspectRatio = hasMeasuredVideoAspectRatio,
                            playbackError = videoPlaybackError,
                            audioTracks = videoAudioTracks,
                            subtitleTracks = videoSubtitleTracks,
                            subtitleCuesFlow = viewModel.videoSubtitleCues,
                            resumedBanner = videoResumedBanner,
                            onSelectAudioTrack = viewModel.videoPlaybackController::selectAudioTrack,
                            onSelectSubtitleTrack = viewModel.videoPlaybackController::selectSubtitleTrack,
                            onLoadExternalSubtitle = viewModel.videoPlaybackController::loadExternalSubtitle,
                            onClearError = viewModel.videoPlaybackController::clearPlaybackError,
                            onCloseFromError = {
                                returnToFullPlayerAfterVideoExit = false
                                viewModel.videoPlaybackController.stopAndDismiss()
                                if (playbackState.currentSong != null) {
                                    openFullPlayer()
                                }
                            },
                            onConsumeResumedBanner = viewModel.videoPlaybackController::consumeResumedBanner,
                            autoRotateEnabled = settings.autoRotateVideo,
                            orientationMode = settings.videoOrientationMode,
                            seekStepSec = settings.videoSeekStepSec,
                            doubleTapToSeekEnabled = settings.videoDoubleTapToSeek,
                            longPress2xSpeedEnabled = settings.videoLongPress2xSpeed,
                            doubleTapToPauseEnabled = settings.videoDoubleTapToPause,
                            horizontalSwipeSeekEnabled = settings.videoHorizontalSwipeSeek,
                            rightSwipeVolumeEnabled = settings.videoRightSwipeVolume,
                            leftSwipeBrightnessEnabled = settings.videoLeftSwipeBrightness,
                            sharedQueue = playbackState.queue,
                            sharedQueueIndex = playbackState.currentIndex,
                            onSelectSharedQueueIndex = viewModel::selectSharedQueueIndexFromFullVideo,
                            onSelectVideoQueueIndex = viewModel.videoPlaybackController::skipToIndex,
                            onResetSoundControl = viewModel::resetSoundControl,
                            soundControlContent = { onClose ->
                                CompositionLocalProvider(LocalMikaMiniPlayerBottomInset provides 0.dp) {
                                    SoundControlScreen(
                                        currentSpeed = playbackState.playbackSpeed,
                                        skipSilence = settings.skipSilence,
                                        soundControl = activeSoundControl,
                                        equalizerState = equalizerState,
                                        onUpdateSoundControl = viewModel::setSoundControl,
                                        onToggleSkipSilence = viewModel::setSkipSilence,
                                        onEqToggle = viewModel::setEqEnabled,
                                        onEqSelectPreset = viewModel::applyEqPreset,
                                        onEqBandChange = viewModel::updateEqBand,
                                        onEqBassBoostChange = viewModel::updateBassBoost,
                                        onEqVirtualizerChange = viewModel::updateVirtualizer,
                                        onEqReset = viewModel::resetEqualizer,
                                        onBack = onClose
                                    )
                                }
                            },
                            onToggleFavorite = { viewModel.toggleVideoFavorite(liveActiveVideo) },
                            onOpenRateAndMood = { rateMoodVideo = liveActiveVideo },
                            onShowVideoInfo = { infoVideo = liveActiveVideo },
                            onCopyVideo = {
                                viewModel.refreshVideoFolders()
                                folderTransferInitialMove = false
                                folderTransferVideos = listOf(liveActiveVideo)
                            },
                            onMoveVideo = {
                                viewModel.refreshVideoFolders()
                                folderTransferInitialMove = true
                                folderTransferVideos = listOf(liveActiveVideo)
                            },
                            onShareVideo = { viewModel.shareVideo(context, liveActiveVideo) },
                            onDeleteVideo = { viewModel.requestMoveVideosToTrash(listOf(liveActiveVideo)) },
                            volumeBoostEnabled = activeSoundControl.loudnessEnhancerEnabled,
                            volumeBoostDb = activeSoundControl.preAmpDb,
                            onSetVolumeBoostDb = { db ->
                                val clamped = db.coerceIn(0f, 15f)
                                val enabled = clamped > 0.05f
                                if (activeSoundControl.loudnessEnhancerEnabled != enabled ||
                                    kotlin.math.abs(activeSoundControl.preAmpDb - clamped) >= 0.05f
                                ) {
                                    viewModel.setSoundControl(
                                        activeSoundControl.copy(
                                            loudnessEnhancerEnabled = enabled,
                                            preAmpDb = clamped
                                        )
                                    )
                                }
                            },
                            onLogSurfaceCount = { ev ->
                                viewModel.videoPlaybackController.logAttachedSurfaceCount(ev)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            if (!isInPipMode) {
            // Shared Dialogs & Sheets (sort pickers are anchored as MikaSortDropdownMenu in each screen header)

            val liveActionTargets = remember(songActionState.targetSongs, rawSongs, videos, hiddenVideos) {
                songActionState.targetSongs.map { target ->
                    if (target.isVideoTrack()) {
                        (videos.firstOrNull { it.contentUri == target.contentUri }
                            ?: hiddenVideos.firstOrNull { it.contentUri == target.contentUri })
                            ?.toLibrarySong() ?: target
                    } else {
                        rawSongs.firstOrNull { it.id == target.id } ?: target
                    }
                }
            }
            val livePrimaryActionSong = liveActionTargets.firstOrNull()
            val primaryActionVideo = remember(livePrimaryActionSong, videos, hiddenVideos) {
                livePrimaryActionSong?.takeIf { it.isVideoTrack() }?.let { vs ->
                    videos.firstOrNull { it.contentUri == vs.contentUri }
                        ?: hiddenVideos.firstOrNull { it.contentUri == vs.contentUri }
                }
            }

            if (songActionState.isMainDialogOpen && liveActionTargets.isNotEmpty()) {
                val primarySong = liveActionTargets.first()
                val isPrimaryFavorite = if (primaryActionVideo != null) {
                    primaryActionVideo.isFavorite
                } else {
                    primarySong.id in favoriteSongIds || primarySong.isFavorite
                }
                SongActionDialog(
                    songs = liveActionTargets,
                    isFavorite = isPrimaryFavorite,
                    inDialogFeedback = songActionState.inDialogFeedback,
                    onClearFeedback = { songActionViewModel.clearInDialogFeedback() },
                    onDismiss = { songActionViewModel.dismissMainDialog() },
                    onOpenSongInfo = {
                        if (primaryActionVideo != null) infoVideo = primaryActionVideo else infoSong = primarySong
                    },
                    onGoToAlbum = {
                        songActionViewModel.dismissMainDialog()
                        showQueueSheet = false
                        minimizeFullPlayer()
                        val matchAlbum = albums.firstOrNull {
                            it.id == primarySong.albumId || it.name.equals(primarySong.album, ignoreCase = true)
                        }
                        navController.navigate(MikaRoute.AlbumDetail(matchAlbum?.id ?: primarySong.albumId)) {
                            launchSingleTop = true
                        }
                    },
                    onAddAlbumToQueue = {
                        val addedCount = viewModel.addAlbumToQueueAfterCurrent(primarySong)
                        songActionViewModel.showInDialogFeedback("$addedCount songs added to queue")
                    },
                    onGoToArtist = {
                        songActionViewModel.dismissMainDialog()
                        showQueueSheet = false
                        minimizeFullPlayer()
                        val matchArtist = artists.firstOrNull {
                            it.id == primarySong.artistId || it.name.equals(primarySong.artist, ignoreCase = true)
                        }
                        navController.navigate(MikaRoute.ArtistDetail(matchArtist?.id ?: primarySong.artistId)) {
                            launchSingleTop = true
                        }
                    },
                    onAddArtistToQueue = {
                        val addedCount = viewModel.addArtistToQueueAfterCurrent(primarySong)
                        songActionViewModel.showInDialogFeedback("$addedCount songs added to queue")
                    },
                    onGoToFolder = {
                        songActionViewModel.dismissMainDialog()
                        showQueueSheet = false
                        minimizeFullPlayer()
                        viewModel.navigateToFolder(primarySong.folderPath.ifBlank { null })
                        navController.navigate(MikaRoute.Folders) {
                            popUpTo(navController.graph.startDestinationId) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onAddFolderToQueue = {
                        val addedCount = viewModel.addFolderToQueueAfterCurrent(primarySong)
                        songActionViewModel.showInDialogFeedback("$addedCount songs added to queue")
                    },
                    onEditTags = {
                        if (primaryActionVideo != null) {
                            tagEditorVideos = listOf(primaryActionVideo)
                        } else {
                            tagEditorSongs = listOf(primarySong)
                        }
                    },
                    onOpenLyricsEditor = {
                        songActionViewModel.openLyricsEditor { s -> viewModel.loadEditableLyricsText(s) }
                    },
                    onOpenAdvanced = {
                        songActionViewModel.openAdvanced { s -> viewModel.getSongDominantColorArgb(s) }
                    },
                    onAddToPlaylist = {
                        if (primaryActionVideo != null) {
                            val ids = viewModel.playlistSongIdsForVideos(listOf(primaryActionVideo))
                            if (ids.isNotEmpty()) playlistSongIdsToAdd = ids
                        } else {
                            val ids = liveActionTargets.map { it.id }
                            if (liveActionTargets.size > 1) {
                                viewModel.clearSelection()
                            }
                            playlistSongIdsToAdd = ids
                        }
                    },
                    onPlayNow = {
                        if (primaryActionVideo != null) {
                            viewModel.playVideo(primaryActionVideo)
                        } else {
                            viewModel.playSong(primarySong, allSongs)
                        }
                    },
                    onToggleFavorite = {
                        if (primaryActionVideo != null) {
                            viewModel.toggleVideoFavorite(primaryActionVideo)
                        } else {
                            viewModel.toggleFavorite(primarySong.id)
                        }
                    },
                    onSoftDelete = {
                        if (primaryActionVideo != null) {
                            viewModel.requestMoveVideosToTrash(listOf(primaryActionVideo))
                        } else {
                            viewModel.softMoveSongsToTrash(liveActionTargets)
                            if (liveActionTargets.size > 1) {
                                viewModel.clearSelection()
                            }
                        }
                    },
                    onOpenMoodAndRating = {
                        if (primaryActionVideo != null) {
                            rateMoodVideo = primaryActionVideo
                        } else {
                            rateMoodSong = primarySong
                        }
                    },
                    onPlayNext = {
                        viewModel.playNextSongs(liveActionTargets)
                        if (liveActionTargets.size > 1) {
                            viewModel.clearSelection()
                        }
                    },
                    onPlayLast = {
                        viewModel.playLastSongs(liveActionTargets)
                        if (liveActionTargets.size > 1) {
                            viewModel.clearSelection()
                        }
                    },
                    onHideSongs = {
                        if (primaryActionVideo != null) {
                            val isHidden = hiddenVideos.any { it.contentUri == primaryActionVideo.contentUri }
                            if (isHidden) {
                                viewModel.unhideVideos(setOf(primaryActionVideo.contentUri))
                            } else {
                                viewModel.hideVideos(listOf(primaryActionVideo))
                            }
                        } else {
                            viewModel.hideSongs(liveActionTargets.map { it.id })
                            if (liveActionTargets.size > 1) {
                                viewModel.clearSelection()
                            }
                        }
                    },
                    onShareSongs = {
                        if (primaryActionVideo != null) {
                            viewModel.shareVideos(context, listOf(primaryActionVideo))
                        } else {
                            viewModel.shareSongs(context, liveActionTargets)
                            if (liveActionTargets.size > 1) {
                                viewModel.clearSelection()
                            }
                        }
                    }
                )
            }

            if (songActionState.isAdvancedDialogOpen && livePrimaryActionSong != null) {
                val advSong = livePrimaryActionSong
                val advVideo = primaryActionVideo
                AdvancedDialog(
                    song = advSong,
                    dominantColorArgb = songActionState.dominantColorArgb,
                    isReindexingArtwork = songActionState.isReindexingArtwork,
                    isReindexingMetadata = songActionState.isReindexingMetadata,
                    onDismiss = { songActionViewModel.dismissAdvanced() },
                    onOpenClearDialog = { songActionViewModel.openClearDataDialog() },
                    onOpenMoveDialog = {
                        songActionViewModel.dismissAdvanced()
                        if (advVideo != null) {
                            viewModel.refreshVideoFolders()
                            folderTransferInitialMove = true
                            folderTransferVideos = listOf(advVideo)
                        } else {
                            viewModel.refreshDeviceFolders()
                            folderTransferInitialMove = true
                            folderTransferSongs = listOf(advSong)
                        }
                    },
                    onOpenRenameDialog = {
                        songActionViewModel.openRenameDialog { s -> viewModel.getExistingFileNamesInFolder(s) }
                    },
                    onHideSong = {
                        if (advVideo != null) {
                            val isHidden = hiddenVideos.any { it.contentUri == advVideo.contentUri }
                            if (isHidden) viewModel.unhideVideos(setOf(advVideo.contentUri))
                            else viewModel.hideVideos(listOf(advVideo))
                        } else {
                            viewModel.hideSongs(listOf(advSong.id))
                        }
                    },
                    onSoftDelete = {
                        if (advVideo != null) viewModel.requestMoveVideosToTrash(listOf(advVideo))
                        else viewModel.softMoveSongsToTrash(listOf(advSong))
                    },
                    onShare = {
                        if (advVideo != null) viewModel.shareVideos(context, listOf(advVideo))
                        else viewModel.shareSong(context, advSong)
                    },
                    onOpenSetAsDialog = { songActionViewModel.openSubDialog(SongActionSubDialog.SET_AS_SOUND) },
                    onReindexArtwork = {
                        songActionViewModel.setReindexingArtwork(true)
                        viewModel.reindexSong(advSong, reindexArtwork = true, reindexMetadata = false) { updated ->
                            songActionViewModel.syncUpdatedSong(updated)
                            songActionViewModel.setReindexingArtwork(false)
                        }
                    },
                    onReindexMetadata = {
                        songActionViewModel.setReindexingMetadata(true)
                        viewModel.reindexSong(advSong, reindexArtwork = false, reindexMetadata = true) { updated ->
                            songActionViewModel.syncUpdatedSong(updated)
                            songActionViewModel.setReindexingMetadata(false)
                        }
                    },
                    onOpenColorPalette = {
                        songActionViewModel.openColorPalette { s -> viewModel.extractSongPaletteSwatches(s) }
                    }
                )
            }

            if (livePrimaryActionSong != null) {
                val subSong = livePrimaryActionSong
                when (songActionState.activeSubDialog) {
                    SongActionSubDialog.CLEAR_DATA -> {
                        ClearSongDataDialog(
                            song = subSong,
                            clearArtworkCache = songActionState.clearArtworkCache,
                            clearPlayHistory = songActionState.clearPlayHistory,
                            clearListenCount = songActionState.clearListenCount,
                            clearTagsCache = songActionState.clearTagsCache,
                            onToggleArtworkCache = songActionViewModel::setClearArtworkCache,
                            onTogglePlayHistory = songActionViewModel::setClearPlayHistory,
                            onToggleListenCount = songActionViewModel::setClearListenCount,
                            onToggleTagsCache = songActionViewModel::setClearTagsCache,
                            onConfirmClear = {
                                songActionViewModel.dismissSubDialog()
                                viewModel.clearSongData(
                                    song = subSong,
                                    clearArtworkCache = songActionState.clearArtworkCache,
                                    clearPlayHistory = songActionState.clearPlayHistory,
                                    clearListenCount = songActionState.clearListenCount,
                                    clearTagsCache = songActionState.clearTagsCache,
                                    onUpdated = { songActionViewModel.syncUpdatedSong(it) }
                                )
                            },
                            onDismiss = { songActionViewModel.dismissSubDialog() }
                        )
                    }

                    SongActionSubDialog.SET_AS_SOUND -> {
                        SetAsSoundDialog(
                            song = subSong,
                            onSelectType = { ringtoneType ->
                                songActionViewModel.dismissSubDialog()
                                viewModel.setAsRingtone(
                                    song = subSong,
                                    ringtoneType = ringtoneType,
                                    onNeedWritePermission = openWriteSettingsForRingtone
                                )
                            },
                            onDismiss = { songActionViewModel.dismissSubDialog() }
                        )
                    }

                    SongActionSubDialog.COLOR_PALETTE -> {
                        SongColorPaletteDialog(
                            song = subSong,
                            swatches = songActionState.paletteSwatches,
                            isLoading = songActionState.isPaletteLoading,
                            onSelectAccentArgb = { argb ->
                                viewModel.setSongCustomAccentArgb(subSong, argb) { updated ->
                                    songActionViewModel.syncUpdatedSong(updated)
                                }
                            },
                            onDismiss = { songActionViewModel.dismissSubDialog() }
                        )
                    }

                    SongActionSubDialog.RENAME_FILE -> {
                        RenameTrackDialog(
                            song = subSong,
                            existingFileNamesInFolder = songActionState.existingFileNamesInFolder,
                            onConfirmRename = { newBaseName ->
                                viewModel.renameSongFile(subSong, newBaseName)
                            },
                            onDismiss = { songActionViewModel.dismissSubDialog() }
                        )
                    }

                    SongActionSubDialog.LYRICS_EDITOR -> {
                        val isPlayingTarget = playbackState.currentSong?.id == subSong.id
                        val editorProgress by viewModel.playbackProgress.collectAsStateWithLifecycle()
                        LyricsEditorDialog(
                            song = subSong,
                            initialText = songActionState.lyricsDraftText,
                            isLoading = songActionState.isLyricsLoading,
                            currentPositionMs = if (isPlayingTarget) editorProgress.positionMs else 0L,
                            isPlaying = if (isPlayingTarget) playbackState.isPlaying else false,
                            onTogglePlayPause = if (isPlayingTarget) viewModel.playbackController::togglePlayPause else null,
                            onSeekTo = if (isPlayingTarget) { pos -> viewModel.playbackController.seekTo(pos) } else null,
                            onSave = { rawLyrics ->
                                viewModel.saveCustomLyricsForSong(subSong, rawLyrics)
                            },
                            onDismiss = { songActionViewModel.dismissSubDialog() }
                        )
                    }

                    else -> Unit
                }
            }

            infoSong?.let { song ->
                SongInfoDialog(
                    song = song,
                    onDismiss = { infoSong = null }
                )
            }

            rateMoodSong?.let { target ->
                val liveSong = rawSongs.firstOrNull { it.id == target.id } ?: target
                val isFav = liveSong.id in favoriteSongIds || liveSong.isFavorite
                RateAndMoodDialog(
                    titleLabel = "${liveSong.title} · ${liveSong.artist}",
                    initialRating = liveSong.rating,
                    initialMood = liveSong.mood,
                    isFavorite = isFav,
                    onToggleFavorite = { viewModel.toggleFavorite(liveSong.id) },
                    onSave = { rating, mood ->
                        viewModel.setSongRating(liveSong.id, rating)
                        viewModel.setSongMood(liveSong.id, mood)
                    },
                    onDismiss = { rateMoodSong = null }
                )
            }

            rateMoodVideo?.let { target ->
                val liveVideo = videos.firstOrNull { it.contentUri == target.contentUri }
                    ?: hiddenVideos.firstOrNull { it.contentUri == target.contentUri }
                    ?: target
                RateAndMoodDialog(
                    titleLabel = "${liveVideo.title} · ${liveVideo.folderName.ifBlank { "Video" }}",
                    initialRating = liveVideo.rating,
                    initialMood = liveVideo.mood,
                    isFavorite = liveVideo.isFavorite,
                    onToggleFavorite = { viewModel.toggleVideoFavorite(liveVideo) },
                    onSave = { rating, mood ->
                        viewModel.setVideoRating(liveVideo, rating)
                        viewModel.setVideoMood(liveVideo, mood)
                    },
                    onDismiss = { rateMoodVideo = null }
                )
            }

            infoVideo?.let { target ->
                val liveVideo = videos.firstOrNull { it.contentUri == target.contentUri }
                    ?: hiddenVideos.firstOrNull { it.contentUri == target.contentUri }
                    ?: target
                VideoInfoDialog(
                    video = liveVideo,
                    onDismiss = { infoVideo = null }
                )
            }

            tagEditorSongs?.let { targets ->
                var pendingExtraTags by remember(targets) {
                    mutableStateOf<dev.sagor.mika.media.AudioTagWriter.ExtendedTagMetadata?>(null)
                }
                TagEditorSheet(
                    songs = targets,
                    onExtraTagsSave = { pendingExtraTags = it },
                    onSave = { title, artist, album, genre, year, trackNumber, artworkUri, clearArtwork ->
                        viewModel.updateSongTagsAndArtwork(
                            songIds = targets.map { it.id },
                            title = title,
                            artist = artist,
                            album = album,
                            genre = genre,
                            year = year,
                            trackNumber = trackNumber,
                            artworkUri = artworkUri,
                            clearArtwork = clearArtwork,
                            extraTags = pendingExtraTags
                        )
                    },
                    onRenameFile = if (targets.size == 1) {
                        { renameTargetSong = targets.first() }
                    } else null,
                    onSaveWithExtras = { title, artist, album, genre, year, trackNumber, artworkUri, clearArtwork, preserveDateModified, mood, rating ->
                        viewModel.updateSongTagsAndArtwork(
                            songIds = targets.map { it.id },
                            title = title,
                            artist = artist,
                            album = album,
                            genre = genre,
                            year = year,
                            trackNumber = trackNumber,
                            artworkUri = artworkUri,
                            clearArtwork = clearArtwork,
                            preserveDateModified = preserveDateModified,
                            mood = mood,
                            rating = rating,
                            extraTags = pendingExtraTags
                        )
                    },
                    onDismiss = { tagEditorSongs = null }
                )
            }

            tagEditorVideos?.let { targets ->
                val loadedVideoSongs by produceState<List<Song>?>(
                    initialValue = null,
                    targets
                ) {
                    value = withContext(Dispatchers.IO) {
                        targets.map { video ->
                            val base = video.toLibrarySong()
                            var filePath = base.filePath
                            var title = base.title
                            var artist = ""
                            var album = ""
                            var genre = ""
                            var year = 0
                            var trackNumber = 0
                            val uri = runCatching { Uri.parse(video.contentUri) }.getOrNull()
                            if (uri != null && uri.scheme == "content") {
                                runCatching {
                                    context.contentResolver.query(
                                        uri,
                                        arrayOf(MediaStore.Video.Media.DATA),
                                        null,
                                        null,
                                        null
                                    )?.use { cursor ->
                                        if (cursor.moveToFirst()) {
                                            val data = cursor.getString(0)
                                            if (!data.isNullOrBlank()) filePath = data
                                        }
                                    }
                                }
                            } else if (uri?.scheme == "file" && !uri.path.isNullOrBlank()) {
                                filePath = uri.path.orEmpty()
                            }
                            runCatching {
                                val retriever = MediaMetadataRetriever()
                                try {
                                    if (uri != null && uri.scheme == "content") {
                                        retriever.setDataSource(context, uri)
                                    } else if (filePath.isNotBlank()) {
                                        retriever.setDataSource(filePath)
                                    }
                                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                                        ?.trim()?.takeIf { it.isNotEmpty() }?.let { title = it }
                                    artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                                        ?.trim().orEmpty()
                                    album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                                        ?.trim().orEmpty()
                                    genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                                        ?.trim().orEmpty()
                                    val rawYear = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                                        ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
                                    year = rawYear?.let { Regex("\\b(19|20)\\d{2}\\b").find(it)?.value?.toIntOrNull() } ?: 0
                                    val rawTrack = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                                    trackNumber = rawTrack?.substringBefore("/")?.trim()?.toIntOrNull() ?: 0
                                } finally {
                                    runCatching { retriever.release() }
                                }
                            }
                            base.copy(
                                title = title,
                                artist = artist,
                                album = album,
                                genre = genre,
                                year = year,
                                trackNumber = trackNumber,
                                filePath = filePath
                            )
                        }
                    }
                }
                val thumbModel: Any? = targets.firstOrNull()?.let { first ->
                    val thumbFile = first.thumbnailPath?.takeIf { it.isNotBlank() }?.let(::File)
                    if (thumbFile != null && thumbFile.exists()) thumbFile else first.contentUri
                }
                loadedVideoSongs?.let { songsForVideos ->
                    var pendingVideoExtraTags by remember(targets) {
                        mutableStateOf<dev.sagor.mika.media.AudioTagWriter.ExtendedTagMetadata?>(null)
                    }
                    TagEditorSheet(
                        songs = songsForVideos,
                        isVideoMode = true,
                        videoThumbnailModel = thumbModel,
                        onExtraTagsSave = { pendingVideoExtraTags = it },
                        onSave = { title, artist, album, genre, year, trackNumber, artworkUri, clearArtwork ->
                            viewModel.updateVideoTagsAndArtwork(
                                videoUris = targets.map { it.contentUri },
                                title = title,
                                artist = artist,
                                album = album,
                                genre = genre,
                                year = year,
                                trackNumber = trackNumber,
                                artworkUri = artworkUri,
                                clearArtwork = clearArtwork,
                                extraTags = pendingVideoExtraTags
                            )
                        },
                        onSaveWithExtras = { title, artist, album, genre, year, trackNumber, artworkUri, clearArtwork, preserveDateModified, mood, rating ->
                            viewModel.updateVideoTagsAndArtwork(
                                videoUris = targets.map { it.contentUri },
                                title = title,
                                artist = artist,
                                album = album,
                                genre = genre,
                                year = year,
                                trackNumber = trackNumber,
                                artworkUri = artworkUri,
                                clearArtwork = clearArtwork,
                                preserveDateModified = preserveDateModified,
                                mood = mood,
                                rating = rating,
                                extraTags = pendingVideoExtraTags
                            )
                        },
                        onDismiss = { tagEditorVideos = null }
                    )
                }
            }

            if (legacyCustomCoversCount > 0) {
                AlertDialog(
                    onDismissRequest = { viewModel.dismissLegacyCustomCoversPrompt() },
                    title = { Text("Write legacy custom covers into song tags?") },
                    text = {
                        Text(
                            "Found $legacyCustomCoversCount legacy custom cover file(s). " +
                                "Mika Player now stores covers directly inside audio file tags. " +
                                "Do you want to write them into supported song tags now?"
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { viewModel.migrateLegacyCustomCovers() }) {
                            Text("Migrate")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { viewModel.dismissLegacyCustomCoversPrompt() }) {
                            Text("Later")
                        }
                    }
                )
            }

            if (legacyCustomCoversFailed.isNotEmpty()) {
                AlertDialog(
                    onDismissRequest = { viewModel.dismissLegacyCustomCoversFailed(deleteFiles = false) },
                    title = { Text("Some legacy covers could not be migrated") },
                    text = {
                        Text(
                            "${legacyCustomCoversFailed.size} legacy custom cover file(s) could not be written " +
                                "into their audio files (unsupported format, missing file, or permission denied). " +
                                "Would you like to keep them or delete them?"
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { viewModel.dismissLegacyCustomCoversFailed(deleteFiles = false) }) {
                            Text("Keep Files")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { viewModel.dismissLegacyCustomCoversFailed(deleteFiles = true) }) {
                            Text("Delete")
                        }
                    }
                )
            }

            renameTargetSong?.let { song ->
                val liveSong = rawSongs.firstOrNull { it.id == song.id } ?: song
                RenameTrackDialog(
                    song = liveSong,
                    onConfirmRename = { newBaseName ->
                        viewModel.renameSongFile(liveSong, newBaseName)
                    },
                    onDismiss = { renameTargetSong = null }
                )
            }

            playlistSongIdsToAdd?.let { ids ->
                AddToPlaylistSheet(
                    playlists = playlists,
                    songIdsToAdd = ids,
                    onSelectPlaylist = { plId -> viewModel.addSongsToPlaylist(plId, ids) },
                    onCreateNewPlaylist = { name -> viewModel.createPlaylist(name, ids) },
                    onDismiss = { playlistSongIdsToAdd = null },
                    existingNamesLowercase = allPlaylistNamesLowercase
                )
            }

            if (showCreateSmartPlaylist || editingSmartPlaylist != null) {
                SmartPlaylistBuilderDialog(
                    initialPlaylist = editingSmartPlaylist,
                    observeLiveCount = viewModel::observeSmartPlaylistLiveCount,
                    onSave = { saved ->
                        viewModel.saveSmartPlaylist(saved)
                        showCreateSmartPlaylist = false
                        editingSmartPlaylist = null
                    },
                    onDismiss = {
                        showCreateSmartPlaylist = false
                        editingSmartPlaylist = null
                    },
                    observePreview = viewModel::observeSmartPlaylistPreview,
                    existingPlaylists = smartPlaylists.map { it.smartPlaylist },
                    existingNamesLowercase = allPlaylistNamesLowercase,
                    scopeOptions = smartScopeOptions
                )
            }

            folderTransferSongs?.let { targets ->
                val availableFolders by viewModel.availableDeviceFolders.collectAsStateWithLifecycle()
                FolderTransferDialog(
                    songs = targets,
                    availableFolders = availableFolders,
                    initialMoveMode = folderTransferInitialMove,
                    customTreeUri = customTransferTreeUri,
                    customTreeLabel = customTransferTreeLabel,
                    onPickCustomFolder = { pickTransferFolderLauncher.launch(null) },
                    onConfirmTransfer = { target, move, subfolder, conflictPolicy ->
                        viewModel.copyOrMoveSongsToFolder(
                            songs = targets,
                            target = target,
                            move = move,
                            subfolderName = subfolder,
                            conflictPolicy = conflictPolicy
                        )
                    },
                    onDismiss = { folderTransferSongs = null }
                )
            }

            folderTransferVideos?.let { targets ->
                val availableVideoFolders by viewModel.availableVideoFolders.collectAsStateWithLifecycle()
                VideoFolderTransferDialog(
                    videos = targets,
                    availableFolders = availableVideoFolders,
                    initialMoveMode = folderTransferInitialMove,
                    customTreeUri = customTransferTreeUri,
                    customTreeLabel = customTransferTreeLabel,
                    onPickCustomFolder = { pickTransferFolderLauncher.launch(null) },
                    onConfirmTransfer = { target, move, subfolder, conflictPolicy ->
                        viewModel.copyOrMoveVideosToFolder(
                            videos = targets,
                            target = target,
                            move = move,
                            subfolderName = subfolder,
                            conflictPolicy = conflictPolicy
                        )
                    },
                    onDismiss = { folderTransferVideos = null }
                )
            }

            transferProgress?.let { progress ->
                AlertDialog(
                    onDismissRequest = {},
                    modifier = Modifier.testTag("transfer_progress_dialog"),
                    title = {
                        Text(
                            text = if (progress.moving) "Moving Files…" else "Copying Files…",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val totalSafe = progress.total.coerceAtLeast(1)
                            val doneSafe = progress.completed.coerceIn(0, totalSafe)
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { doneSafe.toFloat() / totalSafe.toFloat() },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "${doneSafe} of ${totalSafe} · ${progress.currentName.ifBlank { "Finishing…" }}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    confirmButton = {}
                )
            }

            // PartyModeEdgeOverlay is now scoped strictly inside FullPlayerScreen.

            AnimatedVisibility(
                visible = showFloatingOverlayMiniPlayer && playbackState.currentSong != null && !isInPipMode,
                enter = slideInVertically { it / 3 } + fadeIn(),
                exit = slideOutVertically { it / 3 } + fadeOut(),
                modifier = Modifier.zIndex(23f)
            ) {
                BackHandler { showFloatingOverlayMiniPlayer = false }
                val overlayFav = playbackState.currentSong?.let { s ->
                    s.id in favoriteSongIds || s.isFavorite
                } == true
                FloatingNotificationMiniPlayerOverlay(
                    playbackState = playbackState,
                    progressFlow = viewModel.playbackProgress,
                    isFavorite = overlayFav,
                    dismissibleMiniplayer = settings.dismissibleMiniplayer,
                    playbackIconStyle = settings.playbackIconStyle,
                    artworkAccentPair = artworkColors,
                    onCloseOverlay = { showFloatingOverlayMiniPlayer = false },
                    onDismissMiniplayer = {
                        showFloatingOverlayMiniPlayer = false
                        viewModel.dismissMiniPlayer()
                    },
                    onExpandFullPlayer = {
                        showFloatingOverlayMiniPlayer = false
                        openFullPlayer()
                    },
                    onOpenQueue = {
                        showFloatingOverlayMiniPlayer = false
                        showQueueSheet = true
                    },
                    onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                    onSkipPrevious = viewModel.playbackController::skipPrevious,
                    onSkipNext = viewModel.playbackController::skipNext,
                    onToggleFavorite = viewModel::toggleFavorite
                )
            }

            AnimatedVisibility(
                visible = showQueueSheet,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.zIndex(25f)
            ) {
                val queuePlayHistory by viewModel.playHistory.collectAsStateWithLifecycle()
                QueueSheet(
                    playbackState = playbackState,
                    onSelectIndex = viewModel.playbackController::skipToQueueIndex,
                    onRemoveIndex = viewModel.playbackController::removeFromQueue,
                    onMoveItem = viewModel.playbackController::moveQueueItem,
                    onClearQueue = viewModel.playbackController::clearQueue,
                    onDismiss = { showQueueSheet = false },
                    allSongs = allSongs,
                    onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onToggleShuffle = viewModel.playbackController::toggleShuffle,
                    onAddSongsToQueue = { songs -> viewModel.addToQueue(songs) },
                    playHistory = queuePlayHistory,
                    onClearDuplicates = viewModel.playbackController::clearQueueDuplicates,
                    onClearPrevious = viewModel.playbackController::clearQueuePrevious,
                    onClearNext = viewModel.playbackController::clearQueueNext,
                    onOpenEqualizer = {
                        showQueueSheet = false
                        if (!isOnSoundControlRoute) {
                            navController.navigate(MikaRoute.SoundControl) { launchSingleTop = true }
                        }
                    },
                    queueSwipeEnabled = settings.queueSwipeEnabled,
                    queueSwipeLeftAction = settings.queueSwipeLeftAction,
                    queueSwipeRightAction = settings.queueSwipeRightAction,
                    onExecuteQueueSwipeAction = { song, index, action ->
                        executeTrackOrQueueSwipe(song, action, true, index)
                    },
                    onSaveQueueAsPlaylist = { name ->
                        viewModel.saveQueueAsPlaylist(name, playbackState.queue)
                    }
                )
            }

            listArtworkViewerSong?.let { targetSong ->
                FullscreenArtworkViewer(
                    song = targetSong,
                    cornerRadiusDp = settings.cornerRadiusDp,
                    onSaveArtwork = viewModel::saveArtworkToMikaFolder,
                    onInspectArtworkDetails = viewModel::inspectArtworkDetails,
                    onDismiss = { listArtworkViewerSong = null }
                )
            }

            if (showSleepTimerSheet) {
                SleepTimerSheet(
                    sleepTimerState = sleepTimerState,
                    onStartTimer = viewModel.playbackController::startSleepTimer,
                    onExtendTimer = viewModel.playbackController::extendSleepTimer,
                    onSetEndOfTrack = viewModel.playbackController::setSleepAtEndOfTrack,
                    onToggleFadeOut = viewModel.playbackController::setSleepTimerFadeOut,
                    onCancelTimer = viewModel.playbackController::cancelSleepTimer,
                    onStartAfterTracks = viewModel.playbackController::setSleepAfterTracks,
                    onDismiss = { showSleepTimerSheet = false }
                )
            }

            if (showPlayerBackgroundDialog) {
                PlayerBackgroundDialog(
                    settings = settings,
                    onSelectMode = { mode -> viewModel.setPlayerBackground(mode = mode) },
                    onPickCustomImage = {
                        pickCustomBgImageLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onToggleVignette = { viewModel.setPlayerBackground(vignette = it) },
                    onToggleAnimated = { viewModel.setPlayerBackground(animated = it) },
                    onToggleColorWhenExpanded = { viewModel.setPlayerBackground(colorWhenExpanded = it) },
                    onChangeBlurDp = { viewModel.setPlayerBackground(blurDp = it) },
                    onChangeDimAlpha = { viewModel.setPlayerBackground(dimAlpha = it) },
                    onChangeIntensity = { viewModel.setPlayerBackground(intensity = it) },
                    previewSong = playbackState.currentSong,
                    artworkAccentPair = artworkColors,
                    onDismiss = { showPlayerBackgroundDialog = false }
                )
            }

            if (showBottomNavCustomizer) {
                BottomNavCustomizationSheet(
                    settings = settings,
                    onToggleShowBar = viewModel::setShowBottomNavBar,
                    onMoveDest = viewModel::moveBottomNavDest,
                    onReorderDests = viewModel::reorderBottomNavDest,
                    onToggleDestHidden = viewModel::toggleBottomNavDestHidden,
                    onDismiss = { showBottomNavCustomizer = false },
                    onSetBottomNavMode = viewModel::setBottomNavMode,
                    onSetHideTopLibraryTabs = viewModel::setHideTopLibraryTabs
                )
            }

            // Top-aligned, swipe-dismissible notification banner (never covers MiniPlayer)
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 8.dp, start = 14.dp, end = 14.dp)
                    .zIndex(30f)
                    .testTag("top_notification_host")
            ) { data ->
                MikaTopNotificationBanner(data = data)
            }

            // Custom in-app volume overlay (0..100% system volume + 101..200% boost)
            val volOverlayVisible by volumeOverlayVisibleFlow.collectAsStateWithLifecycle()
            val volOverlayPct by volumeOverlayPctFlow.collectAsStateWithLifecycle()
            MikaVolumeOverlay(
                visible = volOverlayVisible,
                volumePct = volOverlayPct,
                onVolumePctChange = onSetCombinedVolumePct,
                onInteract = onVolumeOverlayInteract,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
                    .zIndex(40f)
            )
            }
        }
        }
    }
}

@Composable
private fun SystemPipVideoSurface(
    isPlaying: Boolean,
    videoAspectRatio: Float,
    onAttachSurface: (SurfaceView) -> Unit,
    onDetachSurface: (SurfaceView) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val safeRatio = videoAspectRatio
            .takeIf { it.isFinite() && it > 0.05f }
            ?.coerceIn(0.25f, 4.0f)
            ?: (16f / 9f)
        val containerRatio = maxW / maxH
        val (targetW, targetH) = if (containerRatio > safeRatio) {
            (maxH * safeRatio) to maxH
        } else {
            maxW to (maxW / safeRatio)
        }
        val wDp = with(density) { targetW.toDp() }
        val hDp = with(density) { targetH.toDp() }

        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    keepScreenOn = isPlaying
                    onAttachSurface(this)
                }
            },
            update = { sv ->
                sv.keepScreenOn = isPlaying
                onAttachSurface(sv)
            },
            onRelease = { sv ->
                sv.keepScreenOn = false
                onDetachSurface(sv)
            },
            modifier = Modifier.size(width = wDp, height = hDp)
        )
    }
}

@Composable
private fun SystemPipAudioArtworkOverlay(
    song: Song,
    progressFlow: StateFlow<PlaybackProgressState>,
    isPlaying: Boolean,
    artworkColors: Pair<Color, Color>?,
    modifier: Modifier = Modifier
) {
    val progressState by progressFlow.collectAsStateWithLifecycle()
    val progress = if (progressState.durationMs > 0L) {
        (progressState.positionMs.toFloat() / progressState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val primary = artworkColors?.first ?: MaterialTheme.colorScheme.primary
    val secondary = artworkColors?.second ?: MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        primary.copy(alpha = 0.85f),
                        Color(0xFF10131C),
                        secondary.copy(alpha = 0.72f)
                    )
                )
            )
            .testTag("pip_audio_artwork_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                TrackArtwork(
                    song = song,
                    isCurrentTrack = true,
                    isPlaying = isPlaying,
                    cornerRadius = 14.dp,
                    bitmapSizePx = 360,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.76f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.24f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                )
            }
        }
    }
}

@Composable
private fun SystemPipAudioLyricsOverlay(
    song: Song,
    lyrics: LyricsData?,
    progressFlow: StateFlow<PlaybackProgressState>,
    isPlaying: Boolean,
    artworkColors: Pair<Color, Color>?,
    modifier: Modifier = Modifier
) {
    val progressState by progressFlow.collectAsStateWithLifecycle()
    val positionMs = progressState.positionMs
    val progress = if (progressState.durationMs > 0L) {
        (positionMs.toFloat() / progressState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val primary = artworkColors?.first ?: MaterialTheme.colorScheme.primary
    val secondary = artworkColors?.second ?: MaterialTheme.colorScheme.tertiary

    val lines = lyrics?.lines.orEmpty()
    val activeIdx = remember(lines, positionMs, lyrics?.isSynced) {
        if (lines.isEmpty()) -1
        else if (lyrics?.isSynced == true) {
            lines.indexOfLast { it.timestampMs <= positionMs + 150L }.coerceAtLeast(0)
        } else {
            val fraction = progress.coerceIn(0f, 0.999f)
            (fraction * lines.size).toInt().coerceIn(0, lines.lastIndex)
        }
    }
    val currentLineText = lines.getOrNull(activeIdx)?.text?.takeIf { it.isNotBlank() }
    val nextLineText = lines.getOrNull(activeIdx + 1)?.text?.takeIf { it.isNotBlank() }
    val prevLineText = if (activeIdx > 0) lines.getOrNull(activeIdx - 1)?.text?.takeIf { it.isNotBlank() } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        primary.copy(alpha = 0.9f),
                        Color(0xFF0E121B),
                        secondary.copy(alpha = 0.78f)
                    )
                )
            )
            .padding(10.dp)
            .testTag("pip_audio_lyrics_overlay")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TrackArtwork(
                    song = song,
                    isCurrentTrack = true,
                    isPlaying = isPlaying,
                    cornerRadius = 8.dp,
                    bitmapSizePx = 120,
                    modifier = Modifier.size(30.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (currentLineText != null) {
                    if (prevLineText != null) {
                        Text(
                            text = prevLineText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.45f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        text = currentLineText,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 18.sp
                        ),
                        color = Color.White,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    if (nextLineText != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = nextLineText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.56f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Text(
                        text = "No lyrics for this track",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.65f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.22f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun MikaTopNotificationBanner(data: SnackbarData) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dismissThresholdPx = with(density) { 42.dp.toPx() }

    key(data) {
        val verticalOffset = remember { Animatable(0f) }
        val horizontalDismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                if (value != SwipeToDismissBoxValue.Settled) {
                    data.dismiss()
                    true
                } else {
                    false
                }
            }
        )

        SwipeToDismissBox(
            state = horizontalDismissState,
            enableDismissFromStartToEnd = true,
            enableDismissFromEndToStart = true,
            backgroundContent = {},
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = verticalOffset.value
                    val fadeProgress = ((-verticalOffset.value) / (dismissThresholdPx * 2f)).coerceIn(0f, 0.65f)
                    alpha = 1f - fadeProgress
                }
                .pointerInput(data) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, dragAmount ->
                            val next = (verticalOffset.value + dragAmount).coerceAtMost(0f)
                            scope.launch { verticalOffset.snapTo(next) }
                        },
                        onDragEnd = {
                            if (verticalOffset.value < -dismissThresholdPx) {
                                data.dismiss()
                            } else {
                                scope.launch {
                                    verticalOffset.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch { verticalOffset.animateTo(0f) }
                        }
                    )
                }
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 12.dp,
                tonalElevation = 6.dp,
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("top_notification_banner")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = data.visuals.message,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        data.visuals.actionLabel?.let { label ->
                            TextButton(onClick = { data.performAction() }) {
                                Text(label, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                    )
                }
            }
        }
    }
}

