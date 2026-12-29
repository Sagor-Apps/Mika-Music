package dev.sagor.mika.playback

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.TsExtractor
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import dev.sagor.mika.MainActivity
import dev.sagor.mika.MikaApplication
import dev.sagor.mika.NotificationSheetCommand
import com.example.R
import dev.sagor.mika.model.CrossfadeStyle
import dev.sagor.mika.model.DEFAULT_AUTO_KILL_IDLE_MINUTES
import dev.sagor.mika.model.KillPlayerOnDismissMode
import dev.sagor.mika.model.NotificationActionButton
import dev.sagor.mika.model.NotificationStyle
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.model.clampAutoKillIdleMinutes
import dev.sagor.mika.model.defaultNotificationCustomButtons
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dev.sagor.mika.util.Formatters
import dev.sagor.mika.util.MikaLogManager
import dev.sagor.mika.widget.MikaMusicWidgetProvider
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

class MikaPlaybackService : MediaSessionService() {

    companion object {
        const val ACTION_DISMISS_PLAYER = "dev.sagor.mika.ACTION_DISMISS_PLAYER"
        const val ACTION_TOGGLE_FAVORITE = "dev.sagor.mika.ACTION_TOGGLE_FAVORITE"
        const val ACTION_STOP_AFTER_TRACK = "dev.sagor.mika.ACTION_STOP_AFTER_TRACK"
        const val ACTION_TOGGLE_SHUFFLE = "dev.sagor.mika.ACTION_TOGGLE_SHUFFLE"
        const val ACTION_CYCLE_REPEAT = "dev.sagor.mika.ACTION_CYCLE_REPEAT"
        const val ACTION_SEEK_BACKWARD = "dev.sagor.mika.ACTION_SEEK_BACKWARD"
        const val ACTION_SEEK_FORWARD = "dev.sagor.mika.ACTION_SEEK_FORWARD"
        const val ACTION_PREV_CHAPTER = "dev.sagor.mika.ACTION_PREV_CHAPTER"
        const val ACTION_NEXT_CHAPTER = "dev.sagor.mika.ACTION_NEXT_CHAPTER"
        const val ACTION_OPEN_SLEEP_TIMER = "dev.sagor.mika.ACTION_OPEN_SLEEP_TIMER"
        const val ACTION_ADD_TO_PLAYLIST = "dev.sagor.mika.ACTION_ADD_TO_PLAYLIST"
        const val ACTION_ADD_BOOKMARK = "dev.sagor.mika.ACTION_ADD_BOOKMARK"
        const val EXTRA_NOTIFICATION_TAP_ACTION = "dev.sagor.mika.EXTRA_NOTIFICATION_TAP_ACTION"
        const val EXTRA_NOTIFICATION_SHEET_ACTION = "dev.sagor.mika.EXTRA_NOTIFICATION_SHEET_ACTION"
        const val ACTION_NOTIFICATION_OPEN_APP = "dev.sagor.mika.ACTION_NOTIF_OPEN_APP"
        const val ACTION_NOTIFICATION_OPEN_MINIPLAYER = "dev.sagor.mika.ACTION_NOTIF_OPEN_MINIPLAYER"
        const val ACTION_NOTIFICATION_OPEN_QUEUE = "dev.sagor.mika.ACTION_NOTIF_OPEN_QUEUE"
        private const val REQ_CODE_NOTIF_OPEN_APP = 1001
        private const val REQ_CODE_NOTIF_OPEN_MINIPLAYER = 1002
        private const val REQ_CODE_NOTIF_OPEN_QUEUE = 1003

        internal fun shouldKillServiceOnTaskRemoved(
            mode: KillPlayerOnDismissMode,
            isPlaying: Boolean,
            hasMedia: Boolean
        ): Boolean {
            return when (mode) {
                KillPlayerOnDismissMode.ALWAYS -> true
                KillPlayerOnDismissMode.IF_NOT_PLAYING -> !isPlaying
                KillPlayerOnDismissMode.NEVER -> false
            }
        }

        internal fun computeIdleRemainingMs(
            autoKillMinutes: Int,
            isAudioPlaying: Boolean,
            isVideoPlaying: Boolean,
            lastActivityElapsedMs: Long,
            nowElapsedMs: Long
        ): Long? {
            val safeMinutes = clampAutoKillIdleMinutes(autoKillMinutes)
            if (safeMinutes <= 0 || isAudioPlaying || isVideoPlaying) return null
            val timeoutMs = safeMinutes.toLong() * 60_000L
            val elapsed = (nowElapsedMs - lastActivityElapsedMs).coerceAtLeast(0L)
            return (timeoutMs - elapsed).coerceAtLeast(0L)
        }

        internal fun buildNotificationTapIntent(
            context: Context,
            tapAction: NotificationTapAction
        ): Intent {
            val intentAction = when (tapAction) {
                NotificationTapAction.OPEN_APP -> ACTION_NOTIFICATION_OPEN_APP
                NotificationTapAction.OPEN_MINIPLAYER -> ACTION_NOTIFICATION_OPEN_MINIPLAYER
                NotificationTapAction.OPEN_QUEUE -> ACTION_NOTIFICATION_OPEN_QUEUE
            }
            return Intent(context, MainActivity::class.java).apply {
                action = intentAction
                putExtra(EXTRA_NOTIFICATION_TAP_ACTION, tapAction.name)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }

        internal fun parseNotificationTapAction(intent: Intent?): NotificationTapAction? {
            if (intent == null) return null
            val fromExtra = intent.getStringExtra(EXTRA_NOTIFICATION_TAP_ACTION)
                ?.let { runCatching { NotificationTapAction.valueOf(it) }.getOrNull() }
            if (fromExtra != null) return fromExtra
            return when (intent.action) {
                ACTION_NOTIFICATION_OPEN_APP -> NotificationTapAction.OPEN_APP
                ACTION_NOTIFICATION_OPEN_MINIPLAYER -> NotificationTapAction.OPEN_MINIPLAYER
                ACTION_NOTIFICATION_OPEN_QUEUE -> NotificationTapAction.OPEN_QUEUE
                else -> null
            }
        }
    }

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val serviceExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        MikaLogManager.log("PlaybackService", "Unhandled service coroutine error", throwable)
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main + serviceExceptionHandler)
    private var crossfadeJob: Job? = null
    private var tailWatcherJob: Job? = null
    private var idleWatcherJob: Job? = null
    @Volatile
    private var crossfadeEnabled: Boolean = false
    @Volatile
    private var crossfadeDurationMs: Int = 500
    @Volatile
    private var crossfadeTriggerLastSec: Int = 5
    @Volatile
    private var crossfadeStyle: CrossfadeStyle = CrossfadeStyle.DEFAULT
    @Volatile
    private var jumpToFirstAfterQueue: Boolean = true
    @Volatile
    private var autoPlayOnNextPrevious: Boolean = true
    @Volatile
    private var previousButtonReplays: Boolean = false
    @Volatile
    private var skipIntervalSec: Int = 10
    @Volatile
    private var killPlayerOnDismiss: KillPlayerOnDismissMode = KillPlayerOnDismissMode.IF_NOT_PLAYING
    @Volatile
    private var autoKillIdleMinutes: Int = DEFAULT_AUTO_KILL_IDLE_MINUTES
    @Volatile
    private var basePlayerVolume: Float = 1f
    @Volatile
    private var notificationStyle: NotificationStyle = NotificationStyle.MEDIA_DEFAULT
    @Volatile
    private var showNotificationControlsOnLockScreen: Boolean = true
    @Volatile
    private var showNotificationArtwork: Boolean = true
    @Volatile
    private var notificationShowPrevious: Boolean = true
    @Volatile
    private var notificationShowPlayPause: Boolean = true
    @Volatile
    private var notificationShowNext: Boolean = true
    @Volatile
    private var notificationShowFavorite: Boolean = true
    @Volatile
    private var notificationShowClose: Boolean = true
    @Volatile
    private var notificationCustomButtons: List<NotificationActionButton> = defaultNotificationCustomButtons
    @Volatile
    private var stopAfterCurrentTrack: Boolean = false
    @Volatile
    private var isShuttingDown: Boolean = false
    private var lastHandleAudioFocus: Boolean? = null
    private var lastNotificationTapAction: NotificationTapAction? = null
    private var lastPlaybackActiveElapsedMs: Long = SystemClock.elapsedRealtime()
    private var currentFavoriteIds: Set<Long> = emptySet()
    private var lastActiveSongId: Long = -1L
    private var lastActivePositionMs: Long = 0L
    private var lastActiveDurationMs: Long = 0L

    private fun captureServicePlayerSnapshot(targetPlayer: Player = player) {
        if (targetPlayer.mediaItemCount <= 0 || targetPlayer.playbackState == Player.STATE_IDLE) return
        val id = targetPlayer.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val pos = targetPlayer.currentPosition.coerceAtLeast(0L)
        val dur = targetPlayer.duration.coerceAtLeast(0L)
        lastActiveSongId = id
        lastActivePositionMs = pos
        if (dur > 0L) lastActiveDurationMs = dur
    }

    private fun persistFromServicePlayer(app: MikaApplication, markCompleted: Boolean = false) {
        val hasActiveMedia = player.mediaItemCount > 0 && player.playbackState != Player.STATE_IDLE
        val songId = if (hasActiveMedia) {
            player.currentMediaItem?.mediaId?.toLongOrNull() ?: lastActiveSongId
        } else {
            lastActiveSongId
        }
        if (songId <= 0L) return
        val livePos = if (hasActiveMedia) player.currentPosition.coerceAtLeast(0L) else 0L
        val effectivePos = when {
            markCompleted -> 0L
            !hasActiveMedia && songId == lastActiveSongId && lastActivePositionMs > 0L -> lastActivePositionMs
            else -> livePos
        }
        val liveDur = if (hasActiveMedia) player.duration.coerceAtLeast(0L) else 0L
        val effectiveDur = if (liveDur > 0L) liveDur else if (songId == lastActiveSongId) lastActiveDurationMs else 0L
        if (!markCompleted && effectivePos > 0L) {
            lastActiveSongId = songId
            lastActivePositionMs = effectivePos
            if (effectiveDur > 0L) lastActiveDurationMs = effectiveDur
        }
        app.playbackController.persistStateFromService(
            songId = songId,
            positionMs = effectivePos,
            durationMs = effectiveDur,
            shuffleEnabled = player.shuffleModeEnabled,
            repeatModeInt = player.repeatMode,
            markCompleted = markCompleted
        )
    }

    private fun buildCustomLayout(mediaItem: MediaItem?): List<CommandButton> {
        val activeActions = notificationCustomButtons.ifEmpty { emptyList() }
        val filteredActions = when (notificationStyle) {
            NotificationStyle.MINIMAL -> activeActions.filter { it == NotificationActionButton.STOP }
            NotificationStyle.COMPACT -> activeActions.take(2)
            NotificationStyle.MEDIA_DEFAULT -> activeActions
        }
        val songId = mediaItem?.mediaId?.toLongOrNull()
        val isFav = songId != null && songId in currentFavoriteIds
        val shuffleEnabled = ::player.isInitialized && player.shuffleModeEnabled
        val repeatMode = if (::player.isInitialized) player.repeatMode else Player.REPEAT_MODE_OFF

        return filteredActions.mapNotNull { action ->
            when (action) {
                NotificationActionButton.FAVORITE -> {
                    if (!notificationShowFavorite && activeActions == defaultNotificationCustomButtons) {
                        null
                    } else {
                        CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                            .setDisplayName(if (isFav) "Unlike" else "Like")
                            .setIconResId(if (isFav) R.drawable.ic_notif_heart_filled else R.drawable.ic_notif_heart_outline)
                            .setSessionCommand(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
                            .build()
                    }
                }
                NotificationActionButton.STOP -> {
                    if (!notificationShowClose && activeActions == defaultNotificationCustomButtons) {
                        null
                    } else {
                        CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                            .setDisplayName("Stop")
                            .setIconResId(R.drawable.ic_notif_close)
                            .setSessionCommand(SessionCommand(ACTION_DISMISS_PLAYER, Bundle.EMPTY))
                            .build()
                    }
                }
                NotificationActionButton.STOP_AFTER_THIS_TRACK -> {
                    CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                        .setDisplayName(if (stopAfterCurrentTrack) "Cancel stop after track" else "Stop after track")
                        .setIconResId(R.drawable.ic_notif_stop_after)
                        .setSessionCommand(SessionCommand(ACTION_STOP_AFTER_TRACK, Bundle.EMPTY))
                        .build()
                }
                NotificationActionButton.SHUFFLE -> {
                    CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                        .setDisplayName(if (shuffleEnabled) "Shuffle on" else "Shuffle")
                        .setIconResId(R.drawable.ic_notif_shuffle)
                        .setSessionCommand(SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY))
                        .build()
                }
                NotificationActionButton.REPEAT_MODE -> {
                    val (label, icon) = when (repeatMode) {
                        Player.REPEAT_MODE_ONE -> "Repeat one" to R.drawable.ic_notif_repeat_one
                        Player.REPEAT_MODE_ALL -> "Repeat all" to R.drawable.ic_notif_repeat
                        else -> "Repeat off" to R.drawable.ic_notif_repeat
                    }
                    CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                        .setDisplayName(label)
                        .setIconResId(icon)
                        .setSessionCommand(SessionCommand(ACTION_CYCLE_REPEAT, Bundle.EMPTY))
                        .build()
                }
                NotificationActionButton.SEEK_BACKWARD -> {
                    CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                        .setDisplayName("Seek backward")
                        .setIconResId(R.drawable.ic_notif_seek_back)
                        .setSessionCommand(SessionCommand(ACTION_SEEK_BACKWARD, Bundle.EMPTY))
                        .build()
                }
                NotificationActionButton.SEEK_FORWARD -> {
                    CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                        .setDisplayName("Seek forward")
                        .setIconResId(R.drawable.ic_notif_seek_fwd)
                        .setSessionCommand(SessionCommand(ACTION_SEEK_FORWARD, Bundle.EMPTY))
                        .build()
                }
                NotificationActionButton.PREVIOUS_CHAPTER -> {
                    CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                        .setDisplayName("Previous chapter")
                        .setIconResId(R.drawable.ic_notif_prev_chapter)
                        .setSessionCommand(SessionCommand(ACTION_PREV_CHAPTER, Bundle.EMPTY))
                        .build()
                }
                NotificationActionButton.NEXT_CHAPTER -> {
                    CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                        .setDisplayName("Next chapter")
                        .setIconResId(R.drawable.ic_notif_next_chapter)
                        .setSessionCommand(SessionCommand(ACTION_NEXT_CHAPTER, Bundle.EMPTY))
                        .build()
                }
                NotificationActionButton.SLEEP_TIMER -> {
                    CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                        .setDisplayName("Sleep timer")
                        .setIconResId(R.drawable.ic_notif_sleep_timer)
                        .setSessionCommand(SessionCommand(ACTION_OPEN_SLEEP_TIMER, Bundle.EMPTY))
                        .build()
                }
                NotificationActionButton.ADD_TO_PLAYLIST -> {
                    CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                        .setDisplayName("Add to Playlist")
                        .setIconResId(R.drawable.ic_notif_add_playlist)
                        .setSessionCommand(SessionCommand(ACTION_ADD_TO_PLAYLIST, Bundle.EMPTY))
                        .build()
                }
                NotificationActionButton.ADD_BOOKMARK -> {
                    CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                        .setDisplayName("Add bookmark")
                        .setIconResId(R.drawable.ic_notif_bookmark)
                        .setSessionCommand(SessionCommand(ACTION_ADD_BOOKMARK, Bundle.EMPTY))
                        .build()
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val app = application as MikaApplication
        val delegateProvider = object : DefaultMediaNotificationProvider(this) {
            override fun getMediaButtons(
                session: MediaSession,
                playerCommands: Player.Commands,
                mediaButtonPreferences: ImmutableList<CommandButton>,
                showPauseButton: Boolean
            ): ImmutableList<CommandButton> {
                val base = super.getMediaButtons(session, playerCommands, mediaButtonPreferences, showPauseButton)
                return when (notificationStyle) {
                    NotificationStyle.MINIMAL -> {
                        val essential = base.filter { btn ->
                            btn.playerCommand == Player.COMMAND_PLAY_PAUSE ||
                                btn.sessionCommand?.customAction == ACTION_DISMISS_PLAYER
                        }
                        ImmutableList.copyOf(essential.ifEmpty { base.take(1) })
                    }
                    NotificationStyle.COMPACT -> {
                        val compact = base.filter { btn ->
                            btn.playerCommand == Player.COMMAND_PLAY_PAUSE ||
                                btn.playerCommand == Player.COMMAND_SEEK_TO_PREVIOUS ||
                                btn.playerCommand == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ||
                                btn.playerCommand == Player.COMMAND_SEEK_TO_NEXT ||
                                btn.playerCommand == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM ||
                                btn.sessionCommand != null
                        }
                        ImmutableList.copyOf(compact)
                    }
                    NotificationStyle.MEDIA_DEFAULT -> base
                }
            }
        }
        val notificationProvider = object : MediaNotification.Provider by delegateProvider {
            override fun createNotification(
                mediaSession: MediaSession,
                mediaButtonPreferences: ImmutableList<CommandButton>,
                actionFactory: MediaNotification.ActionFactory,
                onNotificationChangedCallback: MediaNotification.Provider.Callback
            ): MediaNotification {
                val base = delegateProvider.createNotification(
                    mediaSession,
                    mediaButtonPreferences,
                    actionFactory,
                    onNotificationChangedCallback
                )
                val targetVisibility = if (showNotificationControlsOnLockScreen) {
                    NotificationCompat.VISIBILITY_PUBLIC
                } else {
                    NotificationCompat.VISIBILITY_SECRET
                }
                val builder = Notification.Builder.recoverBuilder(this@MikaPlaybackService, base.notification)
                    .setVisibility(targetVisibility)
                if (!showNotificationArtwork) {
                    builder.setLargeIcon(null as Icon?)
                }
                return MediaNotification(base.notificationId, builder.build())
            }
        }
        setMediaNotificationProvider(notificationProvider)

        val dspProcessor = MikaDspAudioProcessor()
        val spectrumProcessor = AudioSpectrumProcessor()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(dspProcessor, spectrumProcessor))
                    .build()
            }
        }
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(20_000, 60_000, 1_000, 3_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("MikaPlayer/1.0 (Android)")
            .setConnectTimeoutMs(8_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(
                mapOf(
                    "Icy-MetaData" to "1"
                )
            )
        val dataSourceFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)
        val loadErrorHandlingPolicy = object : androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy(4) {
            override fun getRetryDelayMsFor(
                loadErrorInfo: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
            ): Long {
                val exception = loadErrorInfo.exception
                if (exception is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) {
                    val code = exception.responseCode
                    if (code == 401 || code == 403 || code == 404 || code == 410) {
                        return C.TIME_UNSET
                    }
                }
                val shift = (loadErrorInfo.errorCount - 1).coerceIn(0, 2)
                return (1_000L shl shift).coerceAtMost(4_000L)
            }
        }
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
            .setTsExtractorTimestampSearchBytes(1500 * TsExtractor.TS_PACKET_SIZE)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            .setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)

        player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                app.audioEffectsController.attachToAudioSession(audioSessionId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    captureServicePlayerSnapshot(player)
                }
                if (playbackState == Player.STATE_ENDED &&
                    player.repeatMode == Player.REPEAT_MODE_OFF &&
                    player.mediaItemCount > 0
                ) {
                    persistFromServicePlayer(app, markCompleted = true)
                    if (jumpToFirstAfterQueue) {
                        player.seekTo(0, 0L)
                        player.pause()
                        val firstId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: -1L
                        if (firstId > 0L) {
                            lastActiveSongId = firstId
                            lastActivePositionMs = 0L
                            lastActiveDurationMs = player.duration.coerceAtLeast(0L)
                            app.playbackController.persistStateFromService(
                                songId = firstId,
                                positionMs = 0L,
                                durationMs = lastActiveDurationMs,
                                shuffleEnabled = player.shuffleModeEnabled,
                                repeatModeInt = player.repeatMode,
                                markCompleted = false
                            )
                        }
                    }
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    captureServicePlayerSnapshot(player)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                mediaSession?.setCustomLayout(buildCustomLayout(mediaItem))
                val controller = app.playbackController
                controller.updateLiveStreamMetadata(null)
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                    controller.sleepTimerState.value.stopAtEndOfTrack
                ) {
                    player.pause()
                    controller.cancelSleepTimer()
                    return
                }

                val songId = mediaItem?.mediaId?.toLongOrNull()
                if (songId != null && songId > 0L) {
                    lastActiveSongId = songId
                    lastActivePositionMs = player.currentPosition.coerceAtLeast(0L)
                    lastActiveDurationMs = player.duration.coerceAtLeast(0L)
                    serviceScope.launch(Dispatchers.IO) {
                        app.repository.recordSongPlayed(songId)
                    }
                }

                if (crossfadeEnabled && crossfadeDurationMs > 0 && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    performFadeIn(crossfadeDurationMs, crossfadeStyle)
                } else {
                    crossfadeJob?.cancel()
                    player.volume = basePlayerVolume * app.playbackController.sleepFadeMultiplier
                }
            }

            override fun onMetadata(metadata: androidx.media3.common.Metadata) {
                for (i in 0 until metadata.length()) {
                    val entry = metadata.get(i)
                    if (entry is androidx.media3.extractor.metadata.icy.IcyInfo) {
                        val title = entry.title?.trim()
                        if (!title.isNullOrEmpty()) {
                            app.playbackController.updateLiveStreamMetadata(title)
                            break
                        }
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                lastPlaybackActiveElapsedMs = SystemClock.elapsedRealtime()
                if (isPlaying) {
                    app.markUserInteraction()
                    if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId != 0) {
                        app.audioEffectsController.attachToAudioSession(player.audioSessionId)
                    }
                    captureServicePlayerSnapshot(player)
                    ensureTailWatcherRunning()
                } else {
                    tailWatcherJob?.cancel()
                    tailWatcherJob = null
                    AudioSpectrumAnalyzer.reset()
                    captureServicePlayerSnapshot(player)
                    persistFromServicePlayer(app)
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                mediaSession?.let { session ->
                    session.setCustomLayout(buildCustomLayout(player.currentMediaItem))
                    onUpdateNotification(session, player.playWhenReady)
                }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                mediaSession?.let { session ->
                    session.setCustomLayout(buildCustomLayout(player.currentMediaItem))
                    onUpdateNotification(session, player.playWhenReady)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val item = player.currentMediaItem
                val uri = item?.localConfiguration?.uri ?: item?.requestMetadata?.mediaUri
                MikaLogManager.log(
                    "PlaybackService",
                    "ExoPlayer error: ${error.errorCodeName} | mediaId=${item?.mediaId} | uri=$uri | ${error.message}",
                    error
                )
            }
        })

        // Observe settings reactively for gapless, skipSilence, crossfade, queue end, audio focus, background playback & Sound Control DSP
        serviceScope.launch {
            var lastSoundControl: dev.sagor.mika.model.SoundControlSettings? = null
            var lastSkipSilence: Boolean? = null
            var lastGaplessPlayback: Boolean? = null
            app.repository.settingsFlow.collect { settings ->
                crossfadeEnabled = settings.crossfadeEnabled
                crossfadeDurationMs = settings.crossfadeDurationMs
                crossfadeTriggerLastSec = settings.crossfadeTriggerLastSec
                crossfadeStyle = settings.crossfadeStyle
                jumpToFirstAfterQueue = settings.jumpToFirstAfterQueue
                autoPlayOnNextPrevious = settings.autoPlayOnNextPrevious
                previousButtonReplays = settings.previousButtonReplays
                skipIntervalSec = settings.skipIntervalSec.coerceIn(3, 60)
                killPlayerOnDismiss = settings.killPlayerOnDismiss
                autoKillIdleMinutes = clampAutoKillIdleMinutes(settings.autoKillIdleMinutes)

                if (lastNotificationTapAction != settings.onNotificationTap) {
                    lastNotificationTapAction = settings.onNotificationTap
                    mediaSession?.setSessionActivity(buildNotificationTapPendingIntent(settings.onNotificationTap))
                }

                val notifChanged = notificationStyle != settings.notificationStyle ||
                    showNotificationControlsOnLockScreen != settings.showNotificationControlsOnLockScreen ||
                    showNotificationArtwork != settings.showNotificationArtwork ||
                    notificationShowPrevious != settings.notificationShowPrevious ||
                    notificationShowPlayPause != settings.notificationShowPlayPause ||
                    notificationShowNext != settings.notificationShowNext ||
                    notificationShowFavorite != settings.notificationShowFavorite ||
                    notificationShowClose != settings.notificationShowClose ||
                    notificationCustomButtons != settings.notificationCustomButtons

                notificationStyle = settings.notificationStyle
                showNotificationControlsOnLockScreen = settings.showNotificationControlsOnLockScreen
                showNotificationArtwork = settings.showNotificationArtwork
                notificationShowPrevious = settings.notificationShowPrevious
                notificationShowPlayPause = settings.notificationShowPlayPause
                notificationShowNext = settings.notificationShowNext
                notificationShowFavorite = settings.notificationShowFavorite
                notificationShowClose = settings.notificationShowClose
                notificationCustomButtons = settings.notificationCustomButtons

                if (notifChanged) {
                    mediaSession?.let { session ->
                        session.setCustomLayout(buildCustomLayout(player.currentMediaItem))
                        onUpdateNotification(session, player.playWhenReady)
                    }
                }

                val nextVolume = (settings.soundControl.playerVolumePct / 100f).coerceIn(0f, 1f)
                basePlayerVolume = nextVolume
                if (lastSoundControl != settings.soundControl) {
                    lastSoundControl = settings.soundControl
                    dspProcessor.updateSettings(settings.soundControl)
                    app.audioEffectsController.updateSoundControl(settings.soundControl)
                    val targetVol = (nextVolume * app.playbackController.sleepFadeMultiplier).coerceIn(0f, 1f)
                    if (crossfadeJob?.isActive != true && player.volume != targetVol) {
                        player.volume = targetVol
                    }
                }
                if (lastSkipSilence != settings.skipSilence) {
                    lastSkipSilence = settings.skipSilence
                    if (player.skipSilenceEnabled != settings.skipSilence) {
                        player.skipSilenceEnabled = settings.skipSilence
                    }
                }
                if (lastGaplessPlayback != settings.gaplessPlayback) {
                    lastGaplessPlayback = settings.gaplessPlayback
                    val pauseAtEnd = !settings.gaplessPlayback
                    if (player.pauseAtEndOfMediaItems != pauseAtEnd) {
                        player.pauseAtEndOfMediaItems = pauseAtEnd
                    }
                }
                val handleAudioFocus = !settings.allowSimultaneousPlayback
                if (lastHandleAudioFocus != handleAudioFocus) {
                    lastHandleAudioFocus = handleAudioFocus
                    player.setAudioAttributes(audioAttributes, handleAudioFocus)
                }
                if (player.isPlaying) {
                    ensureTailWatcherRunning()
                }
            }
        }

        // Observe favorite song IDs so media notification heart stays in sync
        serviceScope.launch {
            app.repository.favoritesFlow
                .map { songs -> songs.map { it.id }.toSet() }
                .collect { favIds ->
                    currentFavoriteIds = favIds
                    mediaSession?.setCustomLayout(buildCustomLayout(player.currentMediaItem))
                }
        }

        // Observe equalizer persistence into hardware controller
        serviceScope.launch {
            app.repository.equalizerFlow.collect { eqState ->
                app.audioEffectsController.updateState(eqState)
            }
        }

        // Observe stop-after-track sleep timer state to refresh notification indicator
        serviceScope.launch {
            app.playbackController.sleepTimerState
                .map { it.stopAtEndOfTrack }
                .distinctUntilChanged()
                .collect { stopAtEnd ->
                    stopAfterCurrentTrack = stopAtEnd
                    mediaSession?.let { session ->
                        session.setCustomLayout(buildCustomLayout(player.currentMediaItem))
                        onUpdateNotification(session, player.playWhenReady)
                    }
                }
        }

        val initialTapAction = NotificationTapAction.OPEN_MINIPLAYER
        lastNotificationTapAction = initialTapAction
        val pendingIntent = buildNotificationTapPendingIntent(initialTapAction)

        val sessionPlayer = object : ForwardingPlayer(player) {
            override fun getAvailableCommands(): Player.Commands {
                val builder = super.getAvailableCommands().buildUpon()
                if (!notificationShowPrevious) {
                    builder.remove(Player.COMMAND_SEEK_TO_PREVIOUS)
                    builder.remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                }
                if (!notificationShowPlayPause) {
                    builder.remove(Player.COMMAND_PLAY_PAUSE)
                }
                if (!notificationShowNext) {
                    builder.remove(Player.COMMAND_SEEK_TO_NEXT)
                    builder.remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                }
                return builder.build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> notificationShowPrevious && super.isCommandAvailable(command)
                    Player.COMMAND_PLAY_PAUSE -> notificationShowPlayPause && super.isCommandAvailable(command)
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> notificationShowNext && super.isCommandAvailable(command)
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun seekToNext() {
                handleExternalNext(useMediaItemApi = false)
            }

            override fun seekToNextMediaItem() {
                handleExternalNext(useMediaItemApi = true)
            }

            override fun seekToPrevious() {
                handleExternalPrevious(useMediaItemApi = false)
            }

            override fun seekToPreviousMediaItem() {
                handleExternalPrevious(useMediaItemApi = true)
            }

            private fun handleExternalNext(useMediaItemApi: Boolean) {
                val shouldAutoPlay = autoPlayOnNextPrevious
                if (super.hasNextMediaItem()) {
                    if (useMediaItemApi) super.seekToNextMediaItem() else super.seekToNext()
                } else if (jumpToFirstAfterQueue && super.getMediaItemCount() > 0) {
                    super.seekTo(0, 0L)
                } else {
                    if (useMediaItemApi) super.seekToNextMediaItem() else super.seekToNext()
                }
                if (shouldAutoPlay) {
                    if (!super.isPlaying()) {
                        app.playbackController.onBeforeAudioPlay?.invoke()
                        super.play()
                    }
                } else {
                    super.pause()
                }
            }

            private fun handleExternalPrevious(useMediaItemApi: Boolean) {
                val shouldAutoPlay = autoPlayOnNextPrevious
                val replayThresholdMs = skipIntervalSec * 1000L
                if (previousButtonReplays && super.getCurrentPosition() > replayThresholdMs) {
                    super.seekTo(0L)
                } else if (super.hasPreviousMediaItem()) {
                    if (useMediaItemApi) super.seekToPreviousMediaItem() else super.seekToPrevious()
                } else {
                    super.seekTo(0L)
                }
                if (shouldAutoPlay) {
                    if (!super.isPlaying()) {
                        app.playbackController.onBeforeAudioPlay?.invoke()
                        super.play()
                    }
                } else {
                    super.pause()
                }
            }
        }

        val allCustomSessionCommands = listOf(
            SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY),
            SessionCommand(ACTION_DISMISS_PLAYER, Bundle.EMPTY),
            SessionCommand(ACTION_STOP_AFTER_TRACK, Bundle.EMPTY),
            SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY),
            SessionCommand(ACTION_CYCLE_REPEAT, Bundle.EMPTY),
            SessionCommand(ACTION_SEEK_BACKWARD, Bundle.EMPTY),
            SessionCommand(ACTION_SEEK_FORWARD, Bundle.EMPTY),
            SessionCommand(ACTION_PREV_CHAPTER, Bundle.EMPTY),
            SessionCommand(ACTION_NEXT_CHAPTER, Bundle.EMPTY),
            SessionCommand(ACTION_OPEN_SLEEP_TIMER, Bundle.EMPTY),
            SessionCommand(ACTION_ADD_TO_PLAYLIST, Bundle.EMPTY),
            SessionCommand(ACTION_ADD_BOOKMARK, Bundle.EMPTY)
        )

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(pendingIntent)
            .setCustomLayout(buildCustomLayout(player.currentMediaItem))
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    val commandsBuilder = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                        .buildUpon()
                    allCustomSessionCommands.forEach { commandsBuilder.add(it) }
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(commandsBuilder.build())
                        .build()
                }

                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>
                ): ListenableFuture<MutableList<MediaItem>> {
                    val resolved = mediaItems.mapTo(ArrayList(mediaItems.size)) { item ->
                        resolvePlayableMediaItem(item)
                    }
                    return Futures.immediateFuture(resolved)
                }

                override fun onSetMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                    startIndex: Int,
                    startPositionMs: Long
                ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                    val resolved = mediaItems.mapTo(ArrayList(mediaItems.size)) { item ->
                        resolvePlayableMediaItem(item)
                    }
                    val safeIndex = if (startIndex in resolved.indices) startIndex else 0
                    val targetItem = resolved.getOrNull(safeIndex)
                    val targetUri = targetItem?.localConfiguration?.uri ?: targetItem?.requestMetadata?.mediaUri
                    val isLiveTarget = targetItem?.liveConfiguration != MediaItem.LiveConfiguration.UNSET ||
                        targetUri?.scheme.equals("http", ignoreCase = true) ||
                        targetUri?.scheme.equals("https", ignoreCase = true)
                    val effectiveStartPos = if (isLiveTarget) C.TIME_UNSET else startPositionMs
                    return Futures.immediateFuture(
                        MediaSession.MediaItemsWithStartPosition(resolved, safeIndex, effectiveStartPos)
                    )
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        ACTION_TOGGLE_FAVORITE -> {
                            val currentItem = player.currentMediaItem
                            val songId = currentItem?.mediaId?.toLongOrNull()
                            val currentSong = app.playbackController.playbackState.value.currentSong
                            if (currentSong?.isLiveStream == true && currentSong.radioStationUuid.isNotBlank()) {
                                val station = dev.sagor.mika.model.RadioStation(
                                    stationUuid = currentSong.radioStationUuid.trim(),
                                    name = currentSong.title,
                                    streamUrl = currentSong.contentUri.trim(),
                                    country = currentSong.artist,
                                    tags = currentSong.genre,
                                    faviconUrl = currentSong.streamLogoUrl,
                                    bitrate = currentSong.bitrate
                                )
                                serviceScope.launch(Dispatchers.IO) {
                                    val nowFav = app.radioRepository.toggleFavorite(station)
                                    app.serviceFeedbackMessages.tryEmit(
                                        if (nowFav) "Added to favorite stations" else "Removed from favorite stations"
                                    )
                                }
                            } else if (songId != null && songId > 0L) {
                                val nextFav = songId !in currentFavoriteIds
                                currentFavoriteIds = if (nextFav) {
                                    currentFavoriteIds + songId
                                } else {
                                    currentFavoriteIds - songId
                                }
                                mediaSession?.setCustomLayout(buildCustomLayout(currentItem))
                                app.playbackController.updateSongFavoriteInQueue(songId, nextFav)
                                serviceScope.launch(Dispatchers.IO) {
                                    app.repository.setFavorite(songId, nextFav)
                                }
                            }
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_DISMISS_PLAYER -> {
                            shutdownPlaybackService(app, clearMedia = false)
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_STOP_AFTER_TRACK -> {
                            val nextStopAfter = !app.playbackController.sleepTimerState.value.stopAtEndOfTrack
                            if (nextStopAfter) {
                                app.playbackController.setSleepAtEndOfTrack()
                                app.serviceFeedbackMessages.tryEmit("Will stop playback after current track")
                            } else {
                                app.playbackController.cancelSleepTimer()
                                app.serviceFeedbackMessages.tryEmit("Stop after track cancelled")
                            }
                            stopAfterCurrentTrack = nextStopAfter
                            mediaSession?.setCustomLayout(buildCustomLayout(player.currentMediaItem))
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_TOGGLE_SHUFFLE -> {
                            player.shuffleModeEnabled = !player.shuffleModeEnabled
                            persistFromServicePlayer(app)
                            mediaSession?.setCustomLayout(buildCustomLayout(player.currentMediaItem))
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_CYCLE_REPEAT -> {
                            app.playbackController.cycleRepeatMode()
                            mediaSession?.setCustomLayout(buildCustomLayout(player.currentMediaItem))
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_SEEK_BACKWARD -> {
                            val dur = player.duration.coerceAtLeast(0L)
                            val target = (player.currentPosition - skipIntervalSec * 1000L).coerceAtLeast(0L)
                            player.seekTo(target)
                            captureServicePlayerSnapshot(player)
                            persistFromServicePlayer(app)
                            if (dur > 0L) Unit
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_SEEK_FORWARD -> {
                            val dur = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                            val target = (player.currentPosition + skipIntervalSec * 1000L).coerceAtMost(dur)
                            player.seekTo(target)
                            captureServicePlayerSnapshot(player)
                            persistFromServicePlayer(app)
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_PREV_CHAPTER, ACTION_NEXT_CHAPTER -> {
                            val isNext = customCommand.customAction == ACTION_NEXT_CHAPTER
                            val songId = player.currentMediaItem?.mediaId?.toLongOrNull()
                            val currentPos = player.currentPosition.coerceAtLeast(0L)
                            val dur = player.duration.coerceAtLeast(0L)
                            serviceScope.launch {
                                val chapterTimestamps = resolveChaptersForSong(app, songId, dur)
                                if (isNext) {
                                    val nextChapter = chapterTimestamps.firstOrNull { it > currentPos + 500L }
                                    if (nextChapter != null) {
                                        player.seekTo(nextChapter)
                                    } else if (player.hasNextMediaItem()) {
                                        player.seekToNextMediaItem()
                                    } else if (dur > 0L) {
                                        player.seekTo(dur)
                                    }
                                } else {
                                    val prevChapter = chapterTimestamps.lastOrNull { it < currentPos - 1500L }
                                    val target = prevChapter ?: chapterTimestamps.firstOrNull() ?: 0L
                                    player.seekTo(target)
                                }
                                captureServicePlayerSnapshot(player)
                                persistFromServicePlayer(app)
                            }
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_OPEN_SLEEP_TIMER -> {
                            app.notificationSheetCommands.tryEmit(NotificationSheetCommand.OPEN_SLEEP_TIMER)
                            launchActivityForSheet("SLEEP_TIMER")
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_ADD_TO_PLAYLIST -> {
                            app.notificationSheetCommands.tryEmit(NotificationSheetCommand.OPEN_ADD_TO_PLAYLIST)
                            launchActivityForSheet("ADD_TO_PLAYLIST")
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_ADD_BOOKMARK -> {
                            val item = player.currentMediaItem
                            val songId = item?.mediaId?.toLongOrNull() ?: lastActiveSongId
                            val posMs = player.currentPosition.coerceAtLeast(0L)
                            if (songId > 0L) {
                                val title = item?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() } ?: "Current track"
                                serviceScope.launch(Dispatchers.IO) {
                                    app.settingsDataStore.addAudioBookmark(songId, title, posMs)
                                    app.serviceFeedbackMessages.tryEmit(
                                        "Bookmark added at ${Formatters.formatDuration(posMs)}"
                                    )
                                }
                            }
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }
                    }
                    return super.onCustomCommand(session, controller, customCommand, args)
                }
            })
            .build()

        startIdleWatcher(app)
    }

    private fun resolvePlayableMediaItem(item: MediaItem): MediaItem {
        val localUri = item.localConfiguration?.uri
        val requestUri = item.requestMetadata.mediaUri
        val rawUri = localUri ?: requestUri ?: return item
        val uriStr = rawUri.toString().trim()
        val uri = if (uriStr != rawUri.toString()) android.net.Uri.parse(uriStr) else rawUri
        val isHttpStream = uri.scheme.equals("http", ignoreCase = true) ||
            uri.scheme.equals("https", ignoreCase = true)
        val cleanPath = uriStr.substringBefore('?').substringBefore('#').lowercase()
        val isHls = isHttpStream && cleanPath.endsWith(".m3u8")
        if (localUri != null && uriStr == localUri.toString() &&
            (!isHttpStream || (item.liveConfiguration != MediaItem.LiveConfiguration.UNSET &&
                (!isHls || item.localConfiguration?.mimeType == androidx.media3.common.MimeTypes.APPLICATION_M3U8)))
        ) {
            return item
        }
        val builder = item.buildUpon()
            .setUri(uri)
        if (isHttpStream) {
            builder.setLiveConfiguration(MediaItem.LiveConfiguration.Builder().build())
        }
        if (isHls) {
            builder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
        } else {
            item.localConfiguration?.mimeType?.takeIf { it.isNotBlank() && !isHttpStream }?.let {
                builder.setMimeType(it)
            }
        }
        return builder.build()
    }

    private suspend fun resolveChaptersForSong(
        app: MikaApplication,
        songId: Long?,
        durationMs: Long
    ): List<Long> {
        val synced = if (songId != null && songId > 0L) {
            withContext(Dispatchers.IO) {
                val song = app.repository.getSongById(songId)
                val lyrics = song?.let { app.repository.loadLyrics(it) }
                if (lyrics?.isSynced == true && lyrics.lines.size >= 2) {
                    lyrics.lines.map { it.timestampMs.coerceAtLeast(0L) }.distinct().sorted()
                } else {
                    emptyList()
                }
            }
        } else {
            emptyList()
        }
        if (synced.size >= 2) return synced
        if (durationMs <= 0L) return listOf(0L)
        return listOf(0L, durationMs / 4L, durationMs / 2L, (durationMs * 3L) / 4L)
            .filter { it in 0L until durationMs }
            .distinct()
    }

    private fun launchActivityForSheet(sheetAction: String) {
        runCatching {
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra(EXTRA_NOTIFICATION_SHEET_ACTION, sheetAction)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
        }
    }

    private fun buildNotificationTapPendingIntent(tapAction: NotificationTapAction): PendingIntent {
        val intent = buildNotificationTapIntent(this, tapAction)
        val requestCode = when (tapAction) {
            NotificationTapAction.OPEN_APP -> REQ_CODE_NOTIF_OPEN_APP
            NotificationTapAction.OPEN_MINIPLAYER -> REQ_CODE_NOTIF_OPEN_MINIPLAYER
            NotificationTapAction.OPEN_QUEUE -> REQ_CODE_NOTIF_OPEN_QUEUE
        }
        return PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        if (isShuttingDown) return
        super.onUpdateNotification(session, startInForegroundRequired)
    }

    private fun shutdownPlaybackService(app: MikaApplication, clearMedia: Boolean) {
        isShuttingDown = true
        AudioSpectrumAnalyzer.reset()
        idleWatcherJob?.cancel()
        idleWatcherJob = null
        tailWatcherJob?.cancel()
        tailWatcherJob = null
        crossfadeJob?.cancel()
        crossfadeJob = null
        if (::player.isInitialized) {
            persistFromServicePlayer(app)
            player.playWhenReady = false
            player.pause()
            player.stop()
            if (clearMedia) {
                player.clearMediaItems()
            }
        }
        app.playbackController.updateLiveStreamMetadata(null)
        MikaMusicWidgetProvider.requestWidgetUpdate(applicationContext)
        androidx.core.app.NotificationManagerCompat.from(this).cancelAll()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startIdleWatcher(app: MikaApplication) {
        idleWatcherJob?.cancel()
        idleWatcherJob = serviceScope.launch {
            var lastVideoPlaying = app.videoPlaybackController.state.value.isPlaying
            combine(
                app.repository.settingsFlow.map { clampAutoKillIdleMinutes(it.autoKillIdleMinutes) }.distinctUntilChanged(),
                app.videoPlaybackController.state.map { it.isPlaying }.distinctUntilChanged(),
                app.lastUserInteractionElapsedMs
            ) { minutes, videoPlaying, lastTouchMs ->
                Triple(minutes, videoPlaying, lastTouchMs)
            }.collect { (minutes, videoPlaying, lastTouchMs) ->
                if (videoPlaying != lastVideoPlaying) {
                    lastVideoPlaying = videoPlaying
                    lastPlaybackActiveElapsedMs = SystemClock.elapsedRealtime()
                }
                while (isActive) {
                    val now = SystemClock.elapsedRealtime()
                    val latestActivity = maxOf(lastTouchMs, lastPlaybackActiveElapsedMs)
                    val remaining = computeIdleRemainingMs(
                        autoKillMinutes = minutes,
                        isAudioPlaying = ::player.isInitialized && player.isPlaying,
                        isVideoPlaying = videoPlaying || app.videoPlaybackController.state.value.isPlaying,
                        lastActivityElapsedMs = latestActivity,
                        nowElapsedMs = now
                    ) ?: break

                    if (remaining <= 0L) {
                        MikaLogManager.log("PlaybackService", "Auto-kill idle timeout reached ($minutes min)")
                        app.requestIdleAutoKillApp()
                        shutdownPlaybackService(app, clearMedia = false)
                        break
                    }
                    delay(minOf(remaining, 15_000L).coerceAtLeast(1_000L))
                }
            }
        }
    }

    private fun ensureTailWatcherRunning() {
        val app = application as? MikaApplication
        if (!crossfadeEnabled) {
            tailWatcherJob?.cancel()
            tailWatcherJob = null
            if (crossfadeJob?.isActive != true) {
                player.volume = basePlayerVolume * (app?.playbackController?.sleepFadeMultiplier ?: 1f)
            }
            return
        }
        if (tailWatcherJob?.isActive == true) return
        tailWatcherJob = serviceScope.launch {
            while (isActive && crossfadeEnabled) {
                val dur = player.duration
                val pos = player.currentPosition
                val triggerWindowMs = crossfadeTriggerLastSec * 1000L
                val remaining = dur - pos
                val hasNext = player.hasNextMediaItem()
                if (dur > triggerWindowMs + 1000L && remaining in 1L..triggerWindowMs && hasNext && crossfadeJob?.isActive != true) {
                    val fractionOut = (remaining.toFloat() / triggerWindowMs.toFloat()).coerceIn(0f, 1f)
                    val sleepMul = app?.playbackController?.sleepFadeMultiplier ?: 1f
                    player.volume = (curveValue(fractionOut, crossfadeStyle).coerceIn(0.08f, 1f) * basePlayerVolume * sleepMul)
                }
                delay(120L)
            }
        }
    }

    private fun curveValue(t: Float, style: CrossfadeStyle): Float {
        val clamped = t.coerceIn(0f, 1f)
        return when (style) {
            CrossfadeStyle.LINEAR -> clamped
            CrossfadeStyle.EQUAL_POWER -> sin(clamped * (PI.toFloat() / 2f))
            CrossfadeStyle.SMOOTH -> clamped * clamped * (3f - 2f * clamped)
            CrossfadeStyle.DEFAULT -> clamped.pow(0.75f)
        }
    }

    private fun performFadeIn(durationMs: Int, style: CrossfadeStyle) {
        val app = application as? MikaApplication
        crossfadeJob?.cancel()
        crossfadeJob = serviceScope.launch {
            val steps = 20
            val stepDelay = (durationMs.toLong() / steps).coerceAtLeast(15L)
            for (i in 1..steps) {
                val t = i.toFloat() / steps
                val sleepMul = app?.playbackController?.sleepFadeMultiplier ?: 1f
                player.volume = (curveValue(t, style).coerceIn(0.05f, 1f) * basePlayerVolume * sleepMul)
                delay(stepDelay)
            }
            val sleepMul = app?.playbackController?.sleepFadeMultiplier ?: 1f
            player.volume = basePlayerVolume * sleepMul
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val app = application as? MikaApplication
        val isPlayingNow = ::player.isInitialized && (
            player.isPlaying ||
                (player.playbackState == Player.STATE_BUFFERING && player.playWhenReady)
            )
        val hasMedia = ::player.isInitialized && player.mediaItemCount > 0
        if (shouldKillServiceOnTaskRemoved(killPlayerOnDismiss, isPlaying = isPlayingNow, hasMedia = hasMedia)) {
            if (app != null) {
                shutdownPlaybackService(app, clearMedia = true)
            } else {
                isShuttingDown = true
                androidx.core.app.NotificationManagerCompat.from(this).cancelAll()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        } else if (app != null && ::player.isInitialized) {
            persistFromServicePlayer(app)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        val app = application as? MikaApplication
        AudioSpectrumAnalyzer.reset()
        if (app != null && ::player.isInitialized) {
            persistFromServicePlayer(app)
            app.audioEffectsController.releaseEffectsForSession(player.audioSessionId)
        } else {
            app?.audioEffectsController?.releaseEffects()
        }
        idleWatcherJob?.cancel()
        tailWatcherJob?.cancel()
        crossfadeJob?.cancel()
        serviceScope.cancel()
        mediaSession?.release()
        mediaSession = null
        if (::player.isInitialized) {
            player.release()
        }
        super.onDestroy()
    }
}
