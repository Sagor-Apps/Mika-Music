package dev.sagor.mika.playback

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.util.Log
import android.view.SurfaceView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.EqPreset
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.PlayMode
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SoundControlSettings
import dev.sagor.mika.model.isVideoTrack
import dev.sagor.mika.model.resolvedPlayMode
import dev.sagor.mika.util.MikaLogManager
import dev.sagor.mika.widget.MikaMusicWidgetProvider
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.pow

class PlaybackController(
    private val context: Context,
    private val repository: MusicRepository,
    private val audioEffectsController: AudioEffectsController
) {
    private enum class PendingWidgetAction {
        PLAY_PAUSE,
        NEXT,
        PREV
    }

    private val playbackExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        MikaLogManager.log("Playback", "Unhandled playback coroutine error", throwable)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main + playbackExceptionHandler)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private val _playbackProgress = MutableStateFlow(PlaybackProgressState())
    val playbackProgress: StateFlow<PlaybackProgressState> = _playbackProgress.asStateFlow()

    private val _sleepTimerState = MutableStateFlow(SleepTimerState())
    val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState.asStateFlow()

    private val _videoAspectRatio = MutableStateFlow(16f / 9f)
    val videoAspectRatio: StateFlow<Float> = _videoAspectRatio.asStateFlow()

    private val _liveStreamMetadata = MutableStateFlow<String?>(null)
    val liveStreamMetadata: StateFlow<String?> = _liveStreamMetadata.asStateFlow()

    data class RadioPlaybackFailure(
        val stationUuid: String,
        val stationName: String,
        val message: String,
        val timestampMs: Long = System.currentTimeMillis()
    )

    private val _liveStreamError = MutableStateFlow<RadioPlaybackFailure?>(null)
    val liveStreamError: StateFlow<RadioPlaybackFailure?> = _liveStreamError.asStateFlow()

    fun clearLiveStreamError() {
        _liveStreamError.value = null
    }

    fun updateLiveStreamMetadata(title: String?) {
        _liveStreamMetadata.value = title?.trim()?.takeIf { it.isNotEmpty() }
    }

    val equalizerState: StateFlow<EqualizerState> = audioEffectsController.state

    private var attachedVideoSurfaceView: SurfaceView? = null
    private var queueSongs: MutableList<Song> = mutableListOf()
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var playPauseFadeJob: Job? = null
    private var radioReconnectJob: Job? = null
    private var radioReconnectAttempts: Int = 0
    private var speedPitchPersistJob: Job? = null
    private var soundControlPersistJob: Job? = null
    private var hasRestoredSession = false
    private var pendingQueueRequest: PendingQueueRequest? = null
    private var pendingWidgetAction: PendingWidgetAction? = null
    private var seekHoldUntilElapsedMs: Long = 0L
    private var pendingSeekSongId: Long? = null
    private var pendingSeekTargetMs: Long = 0L
    private var pendingSeekDeadlineElapsedMs: Long = 0L
    private var isApplyingQueue: Boolean = false
    @Volatile
    private var isIsolatedQueueMode: Boolean = false
    private var pendingTargetSongId: Long? = null
    private var pendingTargetDeadlineElapsedMs: Long = 0L
    private var pendingMoveExpectedIndex: Int = -1
    private var pendingMoveDeadlineElapsedMs: Long = 0L
    private var suppressZeroSaveUntilElapsedMs: Long = 0L
    private var activeTrackedSong: Song? = null
    private var activeTrackedPosMs: Long = 0L
    private var lastAutoResumedMediaId: String? = null
    private val trackPositionCache = java.util.concurrent.ConcurrentHashMap<Long, Long>()
    private val lastDbPersistedPosCache = java.util.concurrent.ConcurrentHashMap<Long, Long>()
    @Volatile
    private var lastSnapshotSavedSongId: Long = -1L
    @Volatile
    private var lastSnapshotSavedPosMs: Long = -1L
    @Volatile
    private var lastSnapshotSavedShuffle: Boolean? = null
    @Volatile
    private var lastSnapshotSavedRepeat: RepeatMode? = null
    @Volatile
    private var cachedSettings: AppSettings = AppSettings()

    private var isHoldFastForwarding = false
    private var holdFastForwardPrevSpeed: Float = 1.0f
    private var holdFastForwardPrevPitch: Float = 1.0f
    private var holdFastForwardWasPlaying: Boolean = false
    private var holdFastForwardTickerJob: Job? = null

    private var isHoldRewinding = false
    private var holdRewindPrevVolume: Float = 1f
    private var holdRewindWasPlaying: Boolean = false
    private var holdRewindPositionMs: Long = 0L

    init {
        scope.launch {
            repository.settingsFlow.collect { cachedSettings = it }
        }
        scope.launch {
            repository.repeatModeFlow.collect { mode ->
                if (_playbackState.value.remainingTrackRepeats > 0 && mode == RepeatMode.ONE) {
                    return@collect
                }
                val player = mediaController
                val playerRepeat = player?.repeatMode?.toDomainRepeat()
                if (_playbackState.value.repeatMode != mode || (playerRepeat != null && playerRepeat != mode)) {
                    player?.let { p ->
                        val target = mode.toMedia3Repeat()
                        if (p.repeatMode != target) {
                            p.repeatMode = target
                        }
                    }
                    _playbackState.value = _playbackState.value.copy(
                        repeatMode = mode,
                        remainingTrackRepeats = 0
                    )
                    MikaMusicWidgetProvider.requestWidgetUpdate(context)
                }
            }
        }
    }

    private fun persistRepeatModeAsync(mode: RepeatMode) {
        scope.launch(Dispatchers.IO + NonCancellable) {
            repository.updateRepeatMode(mode)
        }
    }

    private fun Song.meetsPositionMemoryThreshold(
        settings: AppSettings = cachedSettings,
        durationOverrideMs: Long = 0L
    ): Boolean {
        val effectiveDuration = maxOf(durationMs, durationOverrideMs)
        val minMs = settings.restorePositionMinDurationMin.coerceAtLeast(0) * 60_000L
        return effectiveDuration > 0L && effectiveDuration >= minMs
    }

    private suspend fun getFreshSettings(): AppSettings {
        return withContext(Dispatchers.IO) {
            repository.settingsFlow.first()
        }.also { cachedSettings = it }
    }

    private suspend fun resolveSavedTrackPosition(song: Song, settings: AppSettings? = null): Long {
        if (song.isLiveStream) return 0L
        val activeSettings = settings ?: getFreshSettings()
        if (song.isVideoTrack()) {
            if (!activeSettings.rememberVideoPosition || song.durationMs <= 0L) return 0L
            val rawSaved = withContext(Dispatchers.IO) {
                repository.getVideoPlaybackPosition(song.contentUri)
            }
            return VideoPlaybackController.resolveEffectiveVideoResumePosition(
                savedPosMs = rawSaved,
                durationMs = song.durationMs,
                rememberLastPosition = true
            )
        }
        if (!song.meetsPositionMemoryThreshold(activeSettings)) return 0L
        val cached = trackPositionCache[song.id]
        val rawSaved = cached ?: withContext(Dispatchers.IO) {
            repository.getSongPlaybackPosition(song.id)
        }.also { dbVal ->
            trackPositionCache[song.id] = dbVal
        }
        return resolveEffectiveTrackPosition(
            savedPosMs = rawSaved,
            songDurationMs = song.durationMs,
            minDurationMin = activeSettings.restorePositionMinDurationMin
        )
    }

    private fun saveTrackPositionAsync(
        song: Song,
        posMs: Long,
        forceResetToZero: Boolean = false,
        durationOverrideMs: Long = 0L,
        persistToDbNow: Boolean = true
    ) {
        if (isIsolatedQueueMode || song.isLiveStream) return
        val effectiveDuration = maxOf(song.durationMs, durationOverrideMs)
        val currentSettings = cachedSettings
        if (song.isVideoTrack()) {
            if (!forceResetToZero && !currentSettings.rememberVideoPosition) return
            val toSave = if (forceResetToZero) {
                0L
            } else {
                VideoPlaybackController.computeVideoPositionToPersist(posMs, effectiveDuration) ?: return
            }
            if (!persistToDbNow && !forceResetToZero) return
            val playedAtMs = System.currentTimeMillis()
            scope.launch(Dispatchers.IO + NonCancellable) {
                repository.saveVideoPlaybackProgress(
                    contentUri = song.contentUri,
                    positionMs = toSave,
                    playedAtMs = playedAtMs
                )
            }
            return
        }
        if (!forceResetToZero && !song.meetsPositionMemoryThreshold(currentSettings, effectiveDuration)) {
            return
        }
        val toSave = if (forceResetToZero) {
            0L
        } else {
            computeTrackPositionToPersist(
                posMs = posMs,
                durationMs = effectiveDuration,
                minDurationMin = currentSettings.restorePositionMinDurationMin
            ) ?: return
        }
        if (!forceResetToZero &&
            pendingSeekSongId == song.id &&
            android.os.SystemClock.elapsedRealtime() < pendingSeekDeadlineElapsedMs &&
            pendingSeekTargetMs > 1500L &&
            toSave < 1500L
        ) {
            return
        }
        trackPositionCache[song.id] = toSave
        if (!persistToDbNow && !forceResetToZero) {
            return
        }
        val prevDb = lastDbPersistedPosCache[song.id]
        if (prevDb != null && kotlin.math.abs(prevDb - toSave) < 750L && !(toSave == 0L && prevDb != 0L)) {
            return
        }
        lastDbPersistedPosCache[song.id] = toSave
        scope.launch(Dispatchers.IO + NonCancellable) {
            repository.saveSongPlaybackPosition(song.id, toSave)
        }
    }

    private fun currentEffectivePositionMs(player: Player, targetSong: Song? = activeTrackedSong): Long {
        val rawPos = player.currentPosition.coerceAtLeast(0L)
        val songId = targetSong?.id
        val now = android.os.SystemClock.elapsedRealtime()
        if (songId != null && songId == activeTrackedSong?.id && now < seekHoldUntilElapsedMs) {
            return activeTrackedPosMs
        }
        if (songId != null &&
            pendingSeekSongId == songId &&
            now < pendingSeekDeadlineElapsedMs &&
            pendingSeekTargetMs > 1500L &&
            rawPos < 1000L
        ) {
            return pendingSeekTargetMs
        }
        if (rawPos == 0L &&
            player.playbackState == Player.STATE_BUFFERING &&
            activeTrackedPosMs > 1500L
        ) {
            return activeTrackedPosMs
        }
        return rawPos
    }

    private fun saveOutgoingActiveTrackPosition(
        forceResetToZero: Boolean = false,
        overridePosMs: Long? = null
    ) {
        val prevSong = activeTrackedSong ?: return
        val player = mediaController
        val currentId = player?.currentMediaItem?.mediaId?.toLongOrNull()
        val livePos = overridePosMs ?: if (player != null && currentId == prevSong.id) {
            currentEffectivePositionMs(player, prevSong)
        } else {
            activeTrackedPosMs
        }
        val liveDur = if (player != null && currentId == prevSong.id) {
            player.duration.coerceAtLeast(0L)
        } else {
            0L
        }
        saveTrackPositionAsync(
            song = prevSong,
            posMs = livePos,
            forceResetToZero = forceResetToZero,
            durationOverrideMs = liveDur
        )
    }

    fun syncRestoredSettingsAndEqualizer(restoredSettings: AppSettings, restoredEq: EqualizerState) {
        cachedSettings = restoredSettings
        audioEffectsController.updateState(restoredEq)
        val sc = restoredSettings.soundControl
        audioEffectsController.updateSoundControl(sc)
        val speed = restoredSettings.playbackSpeed.coerceIn(0.25f, 2.5f)
        val pitch = if (sc.linkPitchToSpeed) {
            speed.coerceIn(0.5f, 2.0f)
        } else {
            2f.pow(sc.pitchSemitones / 12f).coerceIn(0.5f, 2.0f)
        }
        mediaController?.playbackParameters = PlaybackParameters(speed, pitch)
        mediaController?.volume = computeScaledVolume(sc.playerVolumePct, 1f)
        _playbackState.value = _playbackState.value.copy(
            playbackSpeed = speed,
            playbackPitch = pitch
        )
    }

    @Volatile
    internal var sleepFadeMultiplier: Float = 1f

    private fun targetPlayerVolume(): Float =
        computeScaledVolume(cachedSettings.soundControl.playerVolumePct, sleepFadeMultiplier)

    companion object {
        const val HOLD_FAST_FORWARD_SPEED = 2.0f
        const val HOLD_REWIND_INTERVAL_MS = 100L
        const val HOLD_REWIND_STEP_MS = 200L

        internal fun computeScaledVolume(playerVolumePct: Float, fadeFraction: Float = 1f): Float {
            val base = (playerVolumePct / 100f).coerceIn(0f, 1f)
            return (base * fadeFraction.coerceIn(0f, 1f)).coerceIn(0f, 1f)
        }

        internal fun computeTrackPositionToPersist(
            posMs: Long,
            durationMs: Long,
            minDurationMin: Int
        ): Long? {
            val minMs = minDurationMin.coerceAtLeast(0) * 60_000L
            if (durationMs <= 0L || durationMs < minMs) return null
            if (posMs < 1500L) return 0L
            val nearEndThreshold = if (durationMs > 10_000L) {
                minOf((durationMs * 0.97f).toLong(), durationMs - 3000L)
            } else {
                (durationMs - 1000L).coerceAtLeast(1500L)
            }
            if (posMs >= nearEndThreshold) return 0L
            return posMs
        }

        internal fun resolveEffectiveTrackPosition(
            savedPosMs: Long,
            songDurationMs: Long,
            minDurationMin: Int
        ): Long {
            val minMs = minDurationMin.coerceAtLeast(0) * 60_000L
            if (songDurationMs <= 0L || songDurationMs < minMs) return 0L
            if (savedPosMs < 1500L) return 0L
            val nearEndThreshold = if (songDurationMs > 10_000L) {
                songDurationMs - 3000L
            } else {
                (songDurationMs - 1000L).coerceAtLeast(1500L)
            }
            if (savedPosMs >= nearEndThreshold) return 0L
            return savedPosMs
        }

        internal fun resolveStartupResumePosition(
            rememberLastPosition: Boolean,
            snapshotSongMatched: Boolean,
            snapshotPosMs: Long,
            perTrackSavedPosMs: Long,
            songDurationMs: Long
        ): Long {
            if (!rememberLastPosition) return 0L
            val clampedSnapshot = snapshotPosMs.coerceAtLeast(0L).let { pos ->
                if (songDurationMs > 500L) pos.coerceAtMost(songDurationMs - 500L) else pos
            }
            return when {
                snapshotSongMatched && clampedSnapshot > 0L -> clampedSnapshot
                perTrackSavedPosMs > 0L -> perTrackSavedPosMs
                else -> 0L
            }
        }

        internal fun computeMovedCurrentIndex(
            currentIndex: Int,
            fromIndex: Int,
            toIndex: Int
        ): Int {
            if (currentIndex < 0 || fromIndex == toIndex) return currentIndex
            return when {
                currentIndex == fromIndex -> toIndex
                fromIndex < toIndex && currentIndex in (fromIndex + 1)..toIndex -> currentIndex - 1
                toIndex < fromIndex && currentIndex in toIndex until fromIndex -> currentIndex + 1
                else -> currentIndex
            }
        }
    }

    var onBeforeAudioPlay: (() -> Unit)? = null

    fun flushPlaybackStateForBackground() {
        val player = mediaController ?: return
        val pos = currentEffectivePositionMs(player)
        saveOutgoingActiveTrackPosition(overridePosMs = pos)
        persistCurrentSnapshot(pos)
    }

    fun pausePlayback() {
        playPauseFadeJob?.cancel()
        radioReconnectJob?.cancel()
        radioReconnectAttempts = 0
        mediaController?.let { p ->
            val pos = currentEffectivePositionMs(p)
            saveOutgoingActiveTrackPosition(overridePosMs = pos)
            persistCurrentSnapshot(pos)
            p.volume = targetPlayerVolume()
            p.pause()
        }
    }

    fun stopPlaybackAndClear() {
        val player = mediaController ?: return
        playPauseFadeJob?.cancel()
        radioReconnectJob?.cancel()
        radioReconnectAttempts = 0
        val pos = currentEffectivePositionMs(player)
        saveOutgoingActiveTrackPosition(overridePosMs = pos)
        persistCurrentSnapshot(pos)
        suppressZeroSaveUntilElapsedMs = android.os.SystemClock.elapsedRealtime() + 1500L
        player.volume = targetPlayerVolume()
        AudioSpectrumAnalyzer.reset()
        stopPositionTicker()
        player.pause()
        player.seekTo(0L)
        _playbackState.value = _playbackState.value.copy(isPlaying = false)
        MikaMusicWidgetProvider.requestWidgetUpdate(context)
    }

    fun stopAndDismissFromMiniplayer() {
        playPauseFadeJob?.cancel()
        holdFastForwardTickerJob?.cancel()
        isHoldFastForwarding = false
        isHoldRewinding = false
        stopPositionTicker()
        AudioSpectrumAnalyzer.reset()
        val player = mediaController
        if (player != null) {
            val pos = currentEffectivePositionMs(player)
            saveOutgoingActiveTrackPosition(overridePosMs = pos)
            persistCurrentSnapshot(pos)
            suppressZeroSaveUntilElapsedMs = android.os.SystemClock.elapsedRealtime() + 1500L
            player.playWhenReady = false
            player.stop()
            player.clearMediaItems()
            runCatching {
                player.sendCustomCommand(
                    SessionCommand(MikaPlaybackService.ACTION_DISMISS_PLAYER, Bundle.EMPTY),
                    Bundle.EMPTY
                )
            }
            mediaController = null
            controllerFuture = null
            hasRestoredSession = false
            runCatching { player.release() }
        }
        isIsolatedQueueMode = false
        queueSongs.clear()
        activeTrackedSong = null
        activeTrackedPosMs = 0L
        _playbackState.value = PlaybackUiState()
        _playbackProgress.value = PlaybackProgressState()
        runCatching {
            context.stopService(Intent(context, MikaPlaybackService::class.java))
        }
        MikaMusicWidgetProvider.requestWidgetUpdate(context)
    }

    private data class PendingQueueRequest(
        val songs: List<Song>,
        val startIndex: Int,
        val shuffle: Boolean,
        val playlistId: Long?,
        val isolated: Boolean = false
    )

    private fun activeController(): MediaController? =
        mediaController?.takeIf { it.isConnected }

    fun connect() {
        val current = mediaController
        if (current != null && !current.isConnected) {
            mediaController = null
            controllerFuture = null
        }
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, MikaPlaybackService::class.java))
        val future = MediaController.Builder(context, token)
            .setApplicationLooper(Looper.getMainLooper())
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    if (mediaController === controller) {
                        stopPositionTicker()
                        AudioSpectrumAnalyzer.reset()
                        mediaController = null
                        controllerFuture = null
                        hasRestoredSession = false
                        _playbackState.value = _playbackState.value.copy(isPlaying = false)
                        MikaMusicWidgetProvider.requestWidgetUpdate(context)
                    }
                }
            })
            .buildAsync()
        controllerFuture = future
        future.addListener({
            val controller = runCatching { future.get() }.getOrNull()
            if (controller == null || !controller.isConnected) {
                controllerFuture = null
                return@addListener
            }
            mediaController = controller
            attachPlayerListener(controller)
            attachedVideoSurfaceView?.let { surface ->
                runCatching { controller.setVideoSurfaceView(surface) }
            }
            syncStateFromPlayer()

            val pending = pendingQueueRequest
            if (pending != null) {
                pendingQueueRequest = null
                pendingWidgetAction = null
                hasRestoredSession = true
                if (pending.isolated) {
                    playIsolatedQueue(
                        songs = pending.songs,
                        startSong = pending.songs.getOrNull(pending.startIndex),
                        shuffle = pending.shuffle
                    )
                } else {
                    playQueue(pending.songs, pending.startIndex, pending.shuffle, pending.playlistId)
                }
            } else {
                restoreSavedPlaybackIfEmpty()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun attachPlayerListener(player: Player) {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isHoldRewinding) return
                _playbackState.value = _playbackState.value.copy(isPlaying = isPlaying)
                if (isPlaying) {
                    radioReconnectJob?.cancel()
                    radioReconnectAttempts = 0
                    startPositionTicker()
                } else {
                    AudioSpectrumAnalyzer.reset()
                    stopPositionTicker()
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (!isApplyingQueue && now >= suppressZeroSaveUntilElapsedMs) {
                        syncProgressOnce(player)
                        val pos = currentEffectivePositionMs(player)
                        activeTrackedPosMs = pos
                        saveOutgoingActiveTrackPosition(overridePosMs = pos)
                        persistCurrentSnapshot(pos)
                    }
                }
                MikaMusicWidgetProvider.requestWidgetUpdate(context)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (isApplyingQueue) return
                val incomingMediaId = mediaItem?.mediaId?.toLongOrNull()
                val now = android.os.SystemClock.elapsedRealtime()
                val targetIdPending = pendingTargetSongId
                if (targetIdPending != null && now < pendingTargetDeadlineElapsedMs) {
                    if (incomingMediaId == targetIdPending) {
                        pendingTargetSongId = null
                        pendingTargetDeadlineElapsedMs = 0L
                    } else {
                        // Ignore transient null/index-0 emission emitted while Media3 applies startIndex
                        return
                    }
                }
                val previousSong = activeTrackedSong
                val previousPos = activeTrackedPosMs
                if (previousSong != null && previousSong.id.toString() != mediaItem?.mediaId) {
                    val completed = (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
                    saveTrackPositionAsync(previousSong, previousPos, forceResetToZero = completed)
                }
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                    val curRemaining = _playbackState.value.remainingTrackRepeats
                    if (curRemaining > 0) {
                        val nextRemaining = (curRemaining - 1).coerceAtLeast(0)
                        _playbackState.value = _playbackState.value.copy(remainingTrackRepeats = nextRemaining)
                        if (nextRemaining == 0) {
                            player.repeatMode = Player.REPEAT_MODE_OFF
                        }
                    }
                } else if (previousSong?.id != incomingMediaId && _playbackState.value.remainingTrackRepeats > 0) {
                    _playbackState.value = _playbackState.value.copy(remainingTrackRepeats = 0)
                }
                syncCurrentItemFromPlayer()
                prefetchAdjacentArtwork()
                val newSong = _playbackState.value.currentSong
                if (newSong == null || !newSong.isLiveStream || previousSong?.id != newSong.id) {
                    _liveStreamMetadata.value = null
                    radioReconnectJob?.cancel()
                    radioReconnectAttempts = 0
                }
                activeTrackedSong = newSong
                val isInitialAutoResume = (
                    newSong != null &&
                        lastAutoResumedMediaId != null &&
                        mediaItem?.mediaId == lastAutoResumedMediaId
                    )
                if (isInitialAutoResume) {
                    lastAutoResumedMediaId = null
                }
                if (!isInitialAutoResume) {
                    activeTrackedPosMs = currentEffectivePositionMs(player, newSong)
                }
                if (newSong != null && !isInitialAutoResume) {
                    val targetId = newSong.id
                    scope.launch {
                        val savedPos = resolveSavedTrackPosition(newSong)
                        val p = mediaController ?: return@launch
                        val (_, curSong) = resolvePlayerSong(p)
                        if (curSong?.id == targetId && savedPos > 0L && p.currentPosition < 2000L) {
                            val nowSeek = android.os.SystemClock.elapsedRealtime()
                            pendingSeekSongId = targetId
                            pendingSeekTargetMs = savedPos
                            pendingSeekDeadlineElapsedMs = nowSeek + 5000L
                            seekHoldUntilElapsedMs = nowSeek + 1200L
                            p.seekTo(savedPos)
                            activeTrackedPosMs = savedPos
                            _playbackProgress.value = _playbackProgress.value.copy(positionMs = savedPos)
                        }
                        persistCurrentSnapshot(if (savedPos > 0L) savedPos else currentEffectivePositionMs(p, curSong))
                    }
                } else if (!isInitialAutoResume) {
                    persistCurrentSnapshot(currentEffectivePositionMs(player, newSong))
                }
                ensureNotificationArtworkForCurrentSong()
                MikaMusicWidgetProvider.requestWidgetUpdate(context)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (isApplyingQueue) return
                if (playbackState == Player.STATE_READY) {
                    radioReconnectAttempts = 0
                    if (_playbackState.value.currentSong?.isLiveStream == true) {
                        _liveStreamError.value = null
                    }
                }
                syncStateFromPlayer()
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _playbackState.value = _playbackState.value.copy(shuffleEnabled = shuffleModeEnabled)
                MikaMusicWidgetProvider.requestWidgetUpdate(context)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                val domain = repeatMode.toDomainRepeat()
                _playbackState.value = _playbackState.value.copy(repeatMode = domain)
                if (_playbackState.value.remainingTrackRepeats == 0) {
                    persistRepeatModeAsync(domain)
                }
                MikaMusicWidgetProvider.requestWidgetUpdate(context)
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                if (isHoldFastForwarding) return
                _playbackState.value = _playbackState.value.copy(
                    playbackSpeed = playbackParameters.speed,
                    playbackPitch = playbackParameters.pitch
                )
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    if (ratio > 0.1f) {
                        _videoAspectRatio.value = ratio
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                MikaLogManager.log("Playback", "Audio playback error: ${error.errorCodeName}", error)
                val currentSong = _playbackState.value.currentSong
                if (currentSong?.isLiveStream == true) {
                    val controller = mediaController
                    if (controller == null || !controller.playWhenReady) {
                        MikaLogManager.log(
                            "Radio",
                            "Skipping live recovery for '${currentSong.title}' (paused or disconnected, error=${error.errorCodeName})"
                        )
                        radioReconnectJob?.cancel()
                        radioReconnectAttempts = 0
                        return
                    }
                    if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                        MikaLogManager.log(
                            "Radio",
                            "Recovering behind live window for '${currentSong.title}'"
                        )
                        radioReconnectJob?.cancel()
                        controller.seekToDefaultPosition()
                        controller.prepare()
                        controller.play()
                        return
                    }
                    val isRetryable = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                        error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                        error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ||
                        error.errorCode == PlaybackException.ERROR_CODE_TIMEOUT ||
                        (error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                            error.cause is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException &&
                            ((error.cause as androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException).responseCode >= 500 ||
                                (error.cause as androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException).responseCode == 429))
                    if (isRetryable && radioReconnectAttempts < 3) {
                        val attempt = radioReconnectAttempts++
                        val backoffMs = when (attempt) {
                            0 -> 1_200L
                            1 -> 2_500L
                            else -> 4_500L
                        }
                        val targetSongId = currentSong.id
                        MikaLogManager.log(
                            "Radio",
                            "Scheduling live reconnect attempt=${attempt + 1} in ${backoffMs}ms for '${currentSong.title}'"
                        )
                        radioReconnectJob?.cancel()
                        radioReconnectJob = scope.launch {
                            kotlinx.coroutines.delay(backoffMs)
                            val p = mediaController ?: return@launch
                            if (_playbackState.value.currentSong?.id != targetSongId || !p.playWhenReady) {
                                MikaLogManager.log(
                                    "Radio",
                                    "Cancelled live reconnect for '${currentSong.title}' (station changed or paused)"
                                )
                                return@launch
                            }
                            p.seekToDefaultPosition()
                            p.prepare()
                            p.play()
                        }
                        return
                    }
                }
                radioReconnectJob?.cancel()
                AudioSpectrumAnalyzer.reset()
                stopPositionTicker()
                val errorMsg = error.localizedMessage ?: "Unable to play this audio file"
                _playbackState.value = _playbackState.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = errorMsg
                )
                if (currentSong?.isLiveStream == true) {
                    val stationName = currentSong.title.ifBlank { "Live Radio" }
                    _liveStreamError.value = RadioPlaybackFailure(
                        stationUuid = currentSong.radioStationUuid.trim(),
                        stationName = stationName,
                        message = "Unable to play \"$stationName\". The stream may be offline or unavailable."
                    )
                }
                MikaMusicWidgetProvider.requestWidgetUpdate(context)
            }
        })
        if (player.isPlaying) {
            startPositionTicker()
        }
    }

    fun attachedVideoSurfaceCount(): Int = if (attachedVideoSurfaceView != null) 1 else 0

    fun logAttachedVideoSurfaceCount(event: String) {
        val sv = attachedVideoSurfaceView
        val desc = sv?.let { "SurfaceView@${System.identityHashCode(it)}" } ?: "none"
        val msg = "$event | attachedSurfaces=${attachedVideoSurfaceCount()} | surface=$desc"
        Log.d("VideoSurface", msg)
        MikaLogManager.log("VideoSurface", msg)
    }

    fun clearVideoSurface(reason: String) {
        val prev = attachedVideoSurfaceView
        if (prev != null) {
            mediaController?.let { controller ->
                runCatching { controller.clearVideoSurfaceView(prev) }
                runCatching { controller.clearVideoSurface() }
            }
            attachedVideoSurfaceView = null
        }
        logAttachedVideoSurfaceCount("shared:$reason")
    }

    fun attachVideoSurfaceView(surfaceView: SurfaceView) {
        if (attachedVideoSurfaceView === surfaceView) {
            return
        }
        val prev = attachedVideoSurfaceView
        if (prev != null) {
            mediaController?.let { controller ->
                runCatching { controller.clearVideoSurfaceView(prev) }
            }
            attachedVideoSurfaceView = null
        }
        attachedVideoSurfaceView = surfaceView
        mediaController?.let { controller ->
            runCatching { controller.setVideoSurfaceView(surfaceView) }
        }
        logAttachedVideoSurfaceCount("shared:attachVideoSurfaceView")
    }

    fun detachVideoSurfaceView(surfaceView: SurfaceView) {
        if (attachedVideoSurfaceView !== surfaceView) {
            return
        }
        mediaController?.let { controller ->
            runCatching { controller.clearVideoSurfaceView(surfaceView) }
            runCatching { controller.clearVideoSurface() }
        }
        attachedVideoSurfaceView = null
        logAttachedVideoSurfaceCount("shared:detachVideoSurfaceView")
    }

    private fun restoreSavedPlaybackIfEmpty() {
        if (hasRestoredSession) return
        hasRestoredSession = true
        scope.launch {
            val player = mediaController ?: return@launch
            if (player.mediaItemCount > 0) {
                syncStateFromPlayer()
                return@launch
            }
            val settings = repository.settingsFlow.first()
            val sc = settings.soundControl
            val effectivePitch = if (sc.linkPitchToSpeed) {
                settings.playbackSpeed.coerceIn(0.5f, 2.0f)
            } else {
                2f.pow(sc.pitchSemitones / 12f).coerceIn(0.5f, 2.0f)
            }
            player.playbackParameters = PlaybackParameters(
                settings.playbackSpeed.coerceIn(0.25f, 2.5f),
                effectivePitch
            )
            audioEffectsController.updateSoundControl(sc)
            val snapshot = repository.getPlaybackSnapshot()
            player.shuffleModeEnabled = snapshot.shuffleEnabled
            player.repeatMode = snapshot.repeatMode.toMedia3Repeat()

            val savedQueue = repository.loadSavedQueue()
            if (savedQueue.isNotEmpty()) {
                val matchedIndex = savedQueue.indexOfFirst { it.id == snapshot.lastSongId }
                val startIndex = if (matchedIndex >= 0) matchedIndex else 0
                val targetSong = savedQueue.getOrNull(startIndex)
                val perTrackSaved = if (settings.rememberLastPosition && targetSong != null) {
                    resolveSavedTrackPosition(targetSong, settings)
                } else {
                    0L
                }
                val startPos = resolveStartupResumePosition(
                    rememberLastPosition = settings.rememberLastPosition,
                    snapshotSongMatched = (matchedIndex >= 0),
                    snapshotPosMs = snapshot.lastPositionMs,
                    perTrackSavedPosMs = perTrackSaved,
                    songDurationMs = targetSong?.durationMs ?: 0L
                )
                setQueueInternal(savedQueue, startIndex, startPos, playWhenReady = false)
            }
            val queuedWidget = pendingWidgetAction
            pendingWidgetAction = null
            when (queuedWidget) {
                PendingWidgetAction.PLAY_PAUSE -> togglePlayPause()
                PendingWidgetAction.NEXT -> skipNext()
                PendingWidgetAction.PREV -> skipPrevious()
                null -> Unit
            }
        }
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            var tickCount = 0
            while (isActive) {
                val p = mediaController
                if (p != null && p.mediaItemCount > 0) {
                    syncProgressOnce(p)
                    tickCount++
                    // Update lightweight DataStore snapshot + in-memory cache every 3s without touching Room;
                    // flush Room checkpoint every 16s during continuous playback (and immediately on pause/stop/switch).
                    if (tickCount % 12 == 0) {
                        val pos = currentEffectivePositionMs(p)
                        val song = _playbackState.value.currentSong
                        val flushRoomDb = (tickCount % 64 == 0)
                        if (song != null) {
                            saveTrackPositionAsync(
                                song = song,
                                posMs = pos,
                                durationOverrideMs = p.duration.coerceAtLeast(0L),
                                persistToDbNow = flushRoomDb
                            )
                        }
                        persistCurrentSnapshot(pos)
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun syncProgressOnce(player: Player) {
        val rawDuration = player.duration.coerceAtLeast(0L)
        val curSong = _playbackState.value.currentSong
        val fallbackDuration = curSong?.durationMs ?: 0L
        val duration = if (rawDuration > 0L) rawDuration else fallbackDuration
        val rawPos = player.currentPosition.coerceAtLeast(0L)
        val now = android.os.SystemClock.elapsedRealtime()

        val pendingId = pendingSeekSongId
        if (pendingId != null && curSong?.id == pendingId && pendingSeekTargetMs > 1500L) {
            if (now < pendingSeekDeadlineElapsedMs) {
                if (player.playbackState == Player.STATE_READY && rawPos < 1000L) {
                    player.seekTo(pendingSeekTargetMs)
                    return
                }
                if (rawPos >= 1000L && abs(rawPos - pendingSeekTargetMs) <= 3000L) {
                    pendingSeekSongId = null
                    pendingSeekTargetMs = 0L
                    seekHoldUntilElapsedMs = 0L
                } else {
                    if (now < seekHoldUntilElapsedMs || rawPos < 1000L) {
                        activeTrackedSong = curSong
                        activeTrackedPosMs = pendingSeekTargetMs
                        val cur = _playbackProgress.value
                        if (cur.positionMs != pendingSeekTargetMs || cur.durationMs != duration) {
                            _playbackProgress.value = PlaybackProgressState(
                                positionMs = pendingSeekTargetMs,
                                durationMs = duration
                            )
                        }
                        return
                    }
                    pendingSeekSongId = null
                    pendingSeekTargetMs = 0L
                }
            } else {
                pendingSeekSongId = null
                pendingSeekTargetMs = 0L
            }
        } else if (now < seekHoldUntilElapsedMs) {
            return
        }

        val pos = if (rawPos == 0L && player.playbackState == Player.STATE_BUFFERING && activeTrackedPosMs > 1500L) {
            activeTrackedPosMs
        } else {
            rawPos
        }
        if (curSong != null) {
            activeTrackedSong = curSong
            activeTrackedPosMs = pos
        }
        val cur = _playbackProgress.value
        if (cur.positionMs != pos || cur.durationMs != duration) {
            _playbackProgress.value = PlaybackProgressState(positionMs = pos, durationMs = duration)
        }
    }

    fun playSong(song: Song, contextList: List<Song> = listOf(song), playlistId: Long? = null) {
        val list = if (contextList.isEmpty()) listOf(song) else contextList
        val startIndex = if (song.isLiveStream) {
            val targetUuid = song.radioStationUuid.trim()
            val targetUri = song.contentUri.trim()
            list.indexOfFirst {
                it.isLiveStream &&
                    ((targetUuid.isNotBlank() && it.radioStationUuid.trim() == targetUuid) ||
                        it.contentUri.trim() == targetUri)
            }.takeIf { it >= 0 } ?: list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        } else {
            list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        }
        isIsolatedQueueMode = false
        val player = activeController()
        if (player == null) {
            pendingQueueRequest = PendingQueueRequest(list, startIndex, shuffle = false, playlistId = playlistId, isolated = false)
            connect()
            return
        }
        saveOutgoingActiveTrackPosition()

        // Fast path: reuse persistent ExoPlayer playlist & skip rebuilding MediaItems / bitmap decoding
        val sameQueue = player.mediaItemCount == list.size &&
            queueSongs.size == list.size &&
            queueSongs.indices.all {
                val a = queueSongs[it]
                val b = list[it]
                a.id == b.id && a.contentUri == b.contentUri && a.radioStationUuid == b.radioStationUuid
            }
        if (sameQueue && startIndex in queueSongs.indices && !song.isLiveStream) {
            val startSong = queueSongs[startIndex]
            val cachedResumePos = if (startSong.isVideoTrack() || startSong.meetsPositionMemoryThreshold(cachedSettings)) {
                trackPositionCache[startSong.id] ?: 0L
            } else {
                0L
            }
            lastAutoResumedMediaId = startSong.id.toString()
            activeTrackedSong = startSong
            activeTrackedPosMs = cachedResumePos
            pendingTargetSongId = startSong.id
            pendingTargetDeadlineElapsedMs = android.os.SystemClock.elapsedRealtime() + 2500L
            _playbackState.value = _playbackState.value.copy(
                currentIndex = startIndex,
                currentSong = startSong,
                remainingTrackRepeats = 0,
                errorMessage = null,
                isIsolatedQueue = false
            )
            _playbackProgress.value = PlaybackProgressState(
                positionMs = cachedResumePos,
                durationMs = startSong.durationMs
            )
            player.volume = targetPlayerVolume()
            player.seekTo(startIndex, cachedResumePos)
            onBeforeAudioPlay?.invoke()
            player.play()
            prefetchAdjacentArtwork()
            persistCurrentSnapshot(cachedResumePos)
            scope.launch(Dispatchers.IO) {
                if (cachedResumePos == 0L && (startSong.isVideoTrack() || startSong.meetsPositionMemoryThreshold(cachedSettings))) {
                    val dbPos = resolveSavedTrackPosition(startSong, cachedSettings)
                    if (dbPos > 0L && _playbackState.value.currentSong?.id == startSong.id) {
                        withContext(Dispatchers.Main) {
                            activeController()?.seekTo(startIndex, dbPos)
                        }
                    }
                }
                if (playlistId != null) {
                    repository.markPlaylistPlayed(playlistId)
                }
            }
            return
        }

        // Start playback immediately without waiting for DB or artwork decode
        val startSong = list.getOrNull(startIndex)
        val cachedResumePos = if (startSong != null && (startSong.isVideoTrack() || startSong.meetsPositionMemoryThreshold(cachedSettings))) {
            trackPositionCache[startSong.id] ?: 0L
        } else {
            0L
        }
        scope.launch {
            setQueueInternal(list, startIndex, startPositionMs = cachedResumePos, playWhenReady = true, isolated = false)
            if (startSong != null && cachedResumePos == 0L && (startSong.isVideoTrack() || startSong.meetsPositionMemoryThreshold(cachedSettings))) {
                launch(Dispatchers.IO) {
                    val dbPos = resolveSavedTrackPosition(startSong, cachedSettings)
                    if (dbPos > 0L && _playbackState.value.currentSong?.id == startSong.id) {
                        withContext(Dispatchers.Main) {
                            activeController()?.seekTo(startIndex, dbPos)
                        }
                    }
                }
            }
            if (playlistId != null) {
                launch(Dispatchers.IO) { repository.markPlaylistPlayed(playlistId) }
            }
        }
    }

    fun playQueue(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false, playlistId: Long? = null) {
        if (songs.isEmpty()) return
        isIsolatedQueueMode = false
        val player = activeController()
        if (player == null) {
            pendingQueueRequest = PendingQueueRequest(songs, startIndex, shuffle, playlistId, isolated = false)
            connect()
            return
        }
        saveOutgoingActiveTrackPosition()
        scope.launch {
            player.shuffleModeEnabled = shuffle
            _playbackState.value = _playbackState.value.copy(shuffleEnabled = shuffle)
            val safeIndex = if (shuffle) songs.indices.random() else startIndex.coerceIn(0, songs.lastIndex)
            setQueueInternal(songs, safeIndex, startPositionMs = 0L, playWhenReady = true, isolated = false)
            if (playlistId != null) {
                launch(Dispatchers.IO) { repository.markPlaylistPlayed(playlistId) }
            }
        }
    }

    fun playIsolatedQueue(songs: List<Song>, startSong: Song? = null, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        isIsolatedQueueMode = true
        val startIndex = if (shuffle) {
            songs.indices.random()
        } else if (startSong != null) {
            songs.indexOfFirst {
                it.id == startSong.id && it.contentUri == startSong.contentUri
            }.takeIf { it >= 0 } ?: songs.indexOfFirst { it.id == startSong.id }.coerceAtLeast(0)
        } else {
            0
        }
        val player = activeController()
        if (player == null) {
            pendingQueueRequest = PendingQueueRequest(songs, startIndex, shuffle = shuffle, playlistId = null, isolated = true)
            connect()
            return
        }
        scope.launch {
            player.shuffleModeEnabled = shuffle
            _playbackState.value = _playbackState.value.copy(shuffleEnabled = shuffle)
            setQueueInternal(songs, startIndex, startPositionMs = 0L, playWhenReady = true, isolated = true)
        }
    }

    private suspend fun setQueueInternal(
        songs: List<Song>,
        startIndex: Int,
        startPositionMs: Long,
        playWhenReady: Boolean,
        isolated: Boolean = false
    ) {
        val player = activeController() ?: run {
            connect()
            return
        }
        isIsolatedQueueMode = isolated
        queueSongs = songs.toMutableList()
        val startSong = queueSongs.getOrNull(startIndex)
        lastAutoResumedMediaId = startSong?.id?.toString()
        activeTrackedSong = startSong
        activeTrackedPosMs = startPositionMs

        // Build MediaItems without blocking playback start on JPEG decoding or full directory listing
        val mediaItems = withContext(Dispatchers.Default) {
            songs.mapIndexed { idx, s ->
                s.toMediaItem(
                    artworkBytes = null,
                    cachedFileNames = if (idx == startIndex) null else emptySet()
                )
            }
        }

        if (startPositionMs > 0L && startSong != null) {
            val now = android.os.SystemClock.elapsedRealtime()
            pendingSeekSongId = startSong.id
            pendingSeekTargetMs = startPositionMs
            pendingSeekDeadlineElapsedMs = now + 6000L
            seekHoldUntilElapsedMs = now + 1500L
        } else {
            pendingSeekSongId = null
            pendingSeekTargetMs = 0L
            pendingSeekDeadlineElapsedMs = 0L
            seekHoldUntilElapsedMs = 0L
        }
        playPauseFadeJob?.cancel()
        pendingTargetSongId = startSong?.id
        pendingTargetDeadlineElapsedMs = android.os.SystemClock.elapsedRealtime() +
            if (startSong?.isLiveStream == true) 4_500L else 2_500L
        _playbackState.value = _playbackState.value.copy(
            queue = queueSongs.toList(),
            currentIndex = startIndex,
            currentSong = startSong,
            shuffleEnabled = player.shuffleModeEnabled,
            remainingTrackRepeats = 0,
            errorMessage = null,
            isIsolatedQueue = isolated
        )
        _playbackProgress.value = PlaybackProgressState(
            positionMs = startPositionMs,
            durationMs = startSong?.durationMs ?: 0L
        )
        isApplyingQueue = true
        try {
            if (startSong?.isLiveStream == true) {
                _liveStreamMetadata.value = null
                _liveStreamError.value = null
                radioReconnectJob?.cancel()
                radioReconnectAttempts = 0
                MikaLogManager.log(
                    "Radio",
                    "Switching live queue to '${startSong.title}' (index=$startIndex, count=${mediaItems.size}, uri=${startSong.contentUri}, play=$playWhenReady)"
                )
                player.setMediaItems(mediaItems, startIndex, androidx.media3.common.C.TIME_UNSET)
            } else {
                _liveStreamError.value = null
                player.setMediaItems(mediaItems, startIndex, startPositionMs)
            }
            player.volume = targetPlayerVolume()
            player.prepare()
            if (playWhenReady) {
                onBeforeAudioPlay?.invoke()
                player.play()
            }
        } finally {
            isApplyingQueue = false
        }
        // Re-sync unconditionally so any STATE_BUFFERING fired while isApplyingQueue was true is reflected.
        syncStateFromPlayer()
        val actualCurId = player.currentMediaItem?.mediaId?.toLongOrNull()
        if (actualCurId != null && actualCurId == startSong?.id) {
            pendingTargetSongId = null
            pendingTargetDeadlineElapsedMs = 0L
        }
        prefetchAdjacentArtwork()
        // Persist queue and snapshot cleanly: never overwrite local music queue with transient live radio items
        if (!isolated && startSong?.isLiveStream != true) {
            persistCurrentSnapshot(startPositionMs)
            val songIds = songs.map { it.id }
            scope.launch(Dispatchers.IO) {
                repository.savePlaybackQueue(songIds)
            }
        }
    }

    private fun prefetchAdjacentArtwork() {
        val player = mediaController ?: return
        val currentIdx = player.currentMediaItemIndex
        val adjacent = listOfNotNull(
            queueSongs.getOrNull(currentIdx - 1),
            queueSongs.getOrNull(currentIdx + 1)
        )
        if (adjacent.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val loader = ArtworkManager.buildImageLoader(context)
            adjacent.forEach { song ->
                if (!song.isVideoTrack() && !song.isLiveStream) {
                    runCatching {
                        val req = ArtworkManager.buildSongArtworkRequest(
                            context = context,
                            song = song,
                            targetDim = dev.sagor.mika.cache.PerTrackArtworkCache.FULL_MAX_DIM_PX,
                            groupByAlbum = false,
                            crossfade = false
                        )
                        loader.enqueue(req)
                    }
                }
            }
        }
    }

    private suspend fun extractJpegBytes(song: Song): ByteArray? {
        if (song.isLiveStream) return null
        val maxInlineIpcBytes = 240_000
        if (song.isVideoTrack()) {
            val cachedWebp = dev.sagor.mika.media.VideoScanner.getValidCachedThumbnailFile(context, song.contentUri)
            if (cachedWebp != null && cachedWebp.length() in 1L..maxInlineIpcBytes.toLong()) {
                val direct = runCatching { cachedWebp.readBytes() }.getOrNull()
                if (direct != null && direct.isNotEmpty()) return direct
            }
        }
        val bitmap = ArtworkManager.getOrExtractBitmap(
            context = context,
            song = song,
            maxDimension = if (song.isVideoTrack()) 256 else 512
        )?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
            ?: return null
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream)
        var bytes = stream.toByteArray()
        if (bytes.size > maxInlineIpcBytes) {
            stream.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 60, stream)
            bytes = stream.toByteArray()
        }
        return bytes.takeIf { it.isNotEmpty() && it.size <= maxInlineIpcBytes }
    }

    private fun ensureNotificationArtworkForCurrentSong() {
        val player = mediaController ?: return
        val idx = player.currentMediaItemIndex
        val song = queueSongs.getOrNull(idx) ?: return
        if (song.isLiveStream) return
        if (idx in 0 until player.mediaItemCount &&
            player.getMediaItemAt(idx).mediaMetadata.artworkData != null
        ) {
            return
        }
        scope.launch(Dispatchers.IO) {
            val bytes = extractJpegBytes(song) ?: return@launch
            withContext(Dispatchers.Main) {
                if (idx in 0 until player.mediaItemCount &&
                    player.getMediaItemAt(idx).mediaId == song.id.toString() &&
                    player.getMediaItemAt(idx).mediaMetadata.artworkData == null
                ) {
                    val currentItem = player.getMediaItemAt(idx)
                    val updatedMeta = currentItem.mediaMetadata.buildUpon()
                        .setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                        .build()
                    val updatedItem = currentItem.buildUpon()
                        .setMediaMetadata(updatedMeta)
                        .build()
                    player.replaceMediaItem(idx, updatedItem)
                }
            }
        }
    }

    fun playNext(song: Song) {
        playNextSongs(listOf(song))
    }

    fun playNextSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        val player = mediaController ?: return
        if (queueSongs.isEmpty() || player.mediaItemCount == 0) {
            playQueue(songs)
            return
        }
        scope.launch {
            val items = withContext(Dispatchers.IO) {
                val names = ArtworkManager.cacheDir(context).list()?.toHashSet().orEmpty()
                songs.map { it.toMediaItem(artworkBytes = null, cachedFileNames = names) }
            }
            val activePlayer = mediaController ?: return@launch
            val insertIdx = (activePlayer.currentMediaItemIndex + 1).coerceIn(0, queueSongs.size)
            queueSongs.addAll(insertIdx, songs)
            activePlayer.addMediaItems(insertIdx, items)
            syncQueueSnapshot()
        }
    }

    fun addToQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        val player = mediaController ?: return
        if (queueSongs.isEmpty() || player.mediaItemCount == 0) {
            playQueue(songs)
            return
        }
        scope.launch {
            val items = withContext(Dispatchers.IO) {
                val names = ArtworkManager.cacheDir(context).list()?.toHashSet().orEmpty()
                songs.map { it.toMediaItem(artworkBytes = null, cachedFileNames = names) }
            }
            val activePlayer = mediaController ?: return@launch
            queueSongs.addAll(songs)
            activePlayer.addMediaItems(items)
            syncQueueSnapshot()
        }
    }

    fun removeFromQueue(index: Int) {
        val player = mediaController ?: return
        if (index !in queueSongs.indices) return
        queueSongs.removeAt(index)
        player.removeMediaItem(index)
        syncQueueSnapshot()
    }

    fun removeSongsFromQueue(songIds: Set<Long>) {
        if (songIds.isEmpty()) return
        val player = mediaController
        val indicesToRemove = queueSongs.indices
            .filter { queueSongs[it].id in songIds }
            .sortedDescending()
        if (indicesToRemove.isEmpty()) return

        for (idx in indicesToRemove) {
            queueSongs.removeAt(idx)
            if (player != null && idx in 0 until player.mediaItemCount) {
                player.removeMediaItem(idx)
            }
        }
        if (queueSongs.isEmpty()) {
            AudioSpectrumAnalyzer.reset()
            stopPositionTicker()
            player?.stop()
            _playbackState.value = _playbackState.value.copy(
                queue = emptyList(),
                currentSong = null,
                currentIndex = -1,
                isPlaying = false,
                isIsolatedQueue = false
            )
            _playbackProgress.value = PlaybackProgressState()
            val wasIsolated = isIsolatedQueueMode
            isIsolatedQueueMode = false
            if (!wasIsolated) {
                val shuffle = player?.shuffleModeEnabled ?: _playbackState.value.shuffleEnabled
                val repeat = _playbackState.value.repeatMode
                scope.launch(Dispatchers.IO) {
                    repository.savePlaybackQueue(emptyList())
                    repository.savePlaybackSnapshot(-1L, 0L, shuffle, repeat)
                }
            }
        } else {
            syncQueueSnapshot()
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val player = mediaController ?: return
        if (fromIndex !in queueSongs.indices || toIndex !in queueSongs.indices || fromIndex == toIndex) return
        val previousCurrentIdx = _playbackState.value.currentIndex.takeIf { it in queueSongs.indices }
            ?: player.currentMediaItemIndex.takeIf { it in queueSongs.indices }
            ?: -1
        val item = queueSongs.removeAt(fromIndex)
        queueSongs.add(toIndex, item)
        val updatedCurrentIdx = computeMovedCurrentIndex(previousCurrentIdx, fromIndex, toIndex)
        val updatedCurrentSong = queueSongs.getOrNull(updatedCurrentIdx)
        pendingMoveExpectedIndex = updatedCurrentIdx
        pendingMoveDeadlineElapsedMs = android.os.SystemClock.elapsedRealtime() + 600L
        _playbackState.value = _playbackState.value.copy(
            queue = queueSongs.toList(),
            currentIndex = updatedCurrentIdx,
            currentSong = updatedCurrentSong ?: _playbackState.value.currentSong
        )
        player.moveMediaItem(fromIndex, toIndex)
        if (!isIsolatedQueueMode) {
            val ids = queueSongs.map { it.id }
            scope.launch(Dispatchers.IO) {
                repository.savePlaybackQueue(ids)
            }
        }
    }

    fun clearQueue() {
        val player = mediaController ?: return
        isIsolatedQueueMode = false
        AudioSpectrumAnalyzer.reset()
        stopPositionTicker()
        player.stop()
        player.clearMediaItems()
        queueSongs.clear()
        _playbackState.value = _playbackState.value.copy(
            queue = emptyList(),
            currentSong = null,
            currentIndex = -1,
            isPlaying = false,
            isIsolatedQueue = false
        )
        _playbackProgress.value = PlaybackProgressState()
        val shuffle = player.shuffleModeEnabled
        val repeat = _playbackState.value.repeatMode
        scope.launch(Dispatchers.IO) {
            repository.savePlaybackQueue(emptyList())
            repository.savePlaybackSnapshot(-1L, 0L, shuffle, repeat)
        }
    }

    fun clearQueueDuplicates(): Int {
        val player = mediaController
        val currentIdx = _playbackState.value.currentIndex.takeIf { it in queueSongs.indices }
            ?: player?.currentMediaItemIndex?.takeIf { it in queueSongs.indices }
            ?: -1
        val keptSongIds = HashSet<Long>()
        if (currentIdx in queueSongs.indices) {
            keptSongIds.add(queueSongs[currentIdx].id)
        }
        val toRemove = mutableListOf<Int>()
        queueSongs.forEachIndexed { idx, song ->
            if (idx == currentIdx) return@forEachIndexed
            if (!keptSongIds.add(song.id)) {
                toRemove.add(idx)
            }
        }
        if (toRemove.isEmpty()) return 0
        for (idx in toRemove.sortedDescending()) {
            queueSongs.removeAt(idx)
            if (player != null && idx in 0 until player.mediaItemCount) {
                player.removeMediaItem(idx)
            }
        }
        syncQueueSnapshot()
        return toRemove.size
    }

    fun clearQueuePrevious(): Int {
        val player = mediaController
        val currentIdx = _playbackState.value.currentIndex.takeIf { it in queueSongs.indices }
            ?: player?.currentMediaItemIndex?.takeIf { it in queueSongs.indices }
            ?: -1
        if (currentIdx <= 0) return 0
        for (idx in (currentIdx - 1) downTo 0) {
            queueSongs.removeAt(idx)
            if (player != null && idx in 0 until player.mediaItemCount) {
                player.removeMediaItem(idx)
            }
        }
        syncQueueSnapshot()
        return currentIdx
    }

    fun clearQueueNext(): Int {
        val player = mediaController
        val currentIdx = _playbackState.value.currentIndex.takeIf { it in queueSongs.indices }
            ?: player?.currentMediaItemIndex?.takeIf { it in queueSongs.indices }
            ?: -1
        if (currentIdx !in queueSongs.indices || currentIdx >= queueSongs.lastIndex) return 0
        val count = queueSongs.size - 1 - currentIdx
        for (idx in queueSongs.lastIndex downTo (currentIdx + 1)) {
            queueSongs.removeAt(idx)
            if (player != null && idx in 0 until player.mediaItemCount) {
                player.removeMediaItem(idx)
            }
        }
        syncQueueSnapshot()
        return count
    }

    fun skipToQueueIndex(index: Int, autoPlay: Boolean = true) {
        val player = mediaController ?: return
        if (index !in queueSongs.indices) return
        saveOutgoingActiveTrackPosition()
        val targetSong = queueSongs[index]
        scope.launch {
            val startPos = resolveSavedTrackPosition(targetSong)
            lastAutoResumedMediaId = targetSong.id.toString()
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            val now = android.os.SystemClock.elapsedRealtime()
            if (startPos > 0L) {
                pendingSeekSongId = targetSong.id
                pendingSeekTargetMs = startPos
                pendingSeekDeadlineElapsedMs = now + 5000L
                seekHoldUntilElapsedMs = now + 1200L
            } else {
                pendingSeekSongId = null
                pendingSeekTargetMs = 0L
                seekHoldUntilElapsedMs = now + 450L
            }
            pendingTargetSongId = targetSong.id
            pendingTargetDeadlineElapsedMs = now + 2000L
            activeTrackedSong = targetSong
            activeTrackedPosMs = startPos
            _playbackState.value = _playbackState.value.copy(
                currentIndex = index,
                currentSong = targetSong,
                remainingTrackRepeats = 0
            )
            _playbackProgress.value = _playbackProgress.value.copy(
                positionMs = startPos,
                durationMs = targetSong.durationMs
            )
            if (targetSong.isLiveStream) {
                _liveStreamMetadata.value = null
                radioReconnectJob?.cancel()
                radioReconnectAttempts = 0
                playPauseFadeJob?.cancel()
                MikaLogManager.log(
                    "Radio",
                    "Skipping to live station '${targetSong.title}' (index=$index, autoPlay=$autoPlay)"
                )
                player.volume = targetPlayerVolume()
                player.seekTo(index, 0L)
                player.prepare()
                if (autoPlay) {
                    onBeforeAudioPlay?.invoke()
                    player.play()
                } else {
                    player.pause()
                }
            } else {
                player.seekTo(index, startPos)
                if (autoPlay) {
                    if (!player.isPlaying) {
                        onBeforeAudioPlay?.invoke()
                        player.play()
                    }
                } else if (player.isPlaying) {
                    player.pause()
                }
            }
            persistCurrentSnapshot(startPos)
        }
    }

    fun setCurrentQueueIndexPaused(index: Int, positionMs: Long = 0L) {
        val player = mediaController ?: return
        if (index !in queueSongs.indices) return
        val targetSong = queueSongs[index]
        val clampedPos = positionMs.coerceAtLeast(0L)
        if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        }
        player.pause()
        player.seekTo(index, clampedPos)
        lastAutoResumedMediaId = targetSong.id.toString()
        activeTrackedSong = targetSong
        activeTrackedPosMs = clampedPos
        _playbackState.value = _playbackState.value.copy(
            currentIndex = index,
            currentSong = targetSong,
            isPlaying = false,
            remainingTrackRepeats = 0
        )
        _playbackProgress.value = _playbackProgress.value.copy(
            positionMs = clampedPos,
            durationMs = targetSong.durationMs
        )
    }

    fun syncActiveVideoFromFullScreen(videoUri: String?, positionMs: Long, resumePlaying: Boolean) {
        val player = mediaController ?: return
        if (queueSongs.isEmpty()) return
        val targetIndex = if (!videoUri.isNullOrBlank()) {
            queueSongs.indexOfFirst { it.contentUri == videoUri }
                .takeIf { it >= 0 } ?: _playbackState.value.currentIndex
        } else {
            _playbackState.value.currentIndex
        }
        if (targetIndex !in queueSongs.indices) return
        val targetSong = queueSongs[targetIndex]
        val clampedPos = positionMs.coerceAtLeast(0L)
        if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        }
        val now = android.os.SystemClock.elapsedRealtime()
        if (clampedPos > 0L) {
            pendingSeekSongId = targetSong.id
            pendingSeekTargetMs = clampedPos
            pendingSeekDeadlineElapsedMs = now + 4000L
            seekHoldUntilElapsedMs = now + 900L
        }
        activeTrackedSong = targetSong
        activeTrackedPosMs = clampedPos
        _playbackState.value = _playbackState.value.copy(
            currentIndex = targetIndex,
            currentSong = targetSong,
            isPlaying = resumePlaying,
            remainingTrackRepeats = 0
        )
        _playbackProgress.value = _playbackProgress.value.copy(
            positionMs = clampedPos,
            durationMs = targetSong.durationMs
        )
        player.seekTo(targetIndex, clampedPos)
        if (resumePlaying) {
            onBeforeAudioPlay?.invoke()
            player.play()
        } else {
            player.pause()
        }
        persistCurrentSnapshot(clampedPos)
    }

    fun togglePlayPause() {
        val player = activeController() ?: run {
            pendingWidgetAction = PendingWidgetAction.PLAY_PAUSE
            connect()
            return
        }
        if (player.mediaItemCount == 0 && queueSongs.isNotEmpty()) {
            playQueue(queueSongs)
            return
        }
        val st = cachedSettings
        val currentSong = _playbackState.value.currentSong
        val isLiveStream = currentSong?.isLiveStream == true
        val shouldPause = player.isPlaying || (
            isLiveStream &&
                player.playWhenReady &&
                player.playbackState != Player.STATE_IDLE &&
                player.playbackState != Player.STATE_ENDED &&
                _playbackState.value.errorMessage == null
            )
        if (isLiveStream) {
            MikaLogManager.log(
                "Radio",
                "togglePlayPause for '${currentSong?.title}' (shouldPause=$shouldPause, isPlaying=${player.isPlaying}, playWhenReady=${player.playWhenReady}, state=${player.playbackState})"
            )
        }
        if (shouldPause) {
            playPauseFadeJob?.cancel()
            radioReconnectJob?.cancel()
            radioReconnectAttempts = 0
            if (!isLiveStream && st.playPauseFadeEnabled && st.pauseFadeDurationMs > 50 && player.isPlaying) {
                val durationMs = st.pauseFadeDurationMs.toLong()
                playPauseFadeJob = scope.launch {
                    val steps = 12
                    val stepDelay = (durationMs / steps).coerceAtLeast(10L)
                    for (i in steps downTo 1) {
                        player.volume = computeScaledVolume(
                            cachedSettings.soundControl.playerVolumePct,
                            (i.toFloat() / steps).coerceIn(0.05f, 1f)
                        )
                        delay(stepDelay)
                    }
                    player.pause()
                    player.volume = targetPlayerVolume()
                }
            } else {
                player.volume = targetPlayerVolume()
                player.pause()
            }
        } else {
            onBeforeAudioPlay?.invoke()
            if (isLiveStream) {
                radioReconnectJob?.cancel()
                radioReconnectAttempts = 0
                val hadError = _playbackState.value.errorMessage != null
                _playbackState.value = _playbackState.value.copy(errorMessage = null)
                if (player.playbackState == Player.STATE_IDLE ||
                    player.playbackState == Player.STATE_ENDED ||
                    hadError
                ) {
                    player.seekToDefaultPosition()
                    player.prepare()
                }
                playPauseFadeJob?.cancel()
                player.volume = targetPlayerVolume()
                player.play()
            } else {
                if (player.playbackState == Player.STATE_IDLE) {
                    player.prepare()
                } else if (player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(0, 0L)
                }
                playPauseFadeJob?.cancel()
                if (st.playPauseFadeEnabled && st.playFadeDurationMs > 50) {
                    val durationMs = st.playFadeDurationMs.toLong()
                    player.volume = computeScaledVolume(cachedSettings.soundControl.playerVolumePct, 0.05f)
                    player.play()
                    playPauseFadeJob = scope.launch {
                        val steps = 12
                        val stepDelay = (durationMs / steps).coerceAtLeast(10L)
                        for (i in 1..steps) {
                            player.volume = computeScaledVolume(
                                cachedSettings.soundControl.playerVolumePct,
                                (i.toFloat() / steps).coerceIn(0.05f, 1f)
                            )
                            delay(stepDelay)
                        }
                        player.volume = targetPlayerVolume()
                    }
                } else {
                    player.volume = targetPlayerVolume()
                    player.play()
                }
            }
        }
    }

    fun skipNext() {
        val player = activeController() ?: run {
            pendingWidgetAction = PendingWidgetAction.NEXT
            connect()
            return
        }
        val shouldAutoPlay = cachedSettings.autoPlayOnNextPrevious
        val curPos = currentEffectivePositionMs(player)
        activeTrackedPosMs = curPos
        saveOutgoingActiveTrackPosition(overridePosMs = curPos)
        if (player.hasNextMediaItem()) {
            val nextIdx = player.nextMediaItemIndex
            val targetSong = queueSongs.getOrNull(nextIdx)
            if (targetSong != null) {
                val now = android.os.SystemClock.elapsedRealtime()
                pendingTargetSongId = targetSong.id
                pendingTargetDeadlineElapsedMs = now + 2000L
                activeTrackedSong = targetSong
                activeTrackedPosMs = 0L
                _playbackState.value = _playbackState.value.copy(
                    currentIndex = nextIdx,
                    currentSong = targetSong,
                    remainingTrackRepeats = 0
                )
                _playbackProgress.value = _playbackProgress.value.copy(
                    positionMs = 0L,
                    durationMs = targetSong.durationMs
                )
            }
            player.seekToNextMediaItem()
            if (shouldAutoPlay && !player.isPlaying) {
                onBeforeAudioPlay?.invoke()
                player.play()
            } else if (!shouldAutoPlay) {
                player.pause()
            }
        } else if (cachedSettings.jumpToFirstAfterQueue && queueSongs.isNotEmpty()) {
            val targetSong = queueSongs.first()
            val now = android.os.SystemClock.elapsedRealtime()
            pendingTargetSongId = targetSong.id
            pendingTargetDeadlineElapsedMs = now + 2000L
            activeTrackedSong = targetSong
            activeTrackedPosMs = 0L
            _playbackState.value = _playbackState.value.copy(
                currentIndex = 0,
                currentSong = targetSong,
                remainingTrackRepeats = 0
            )
            _playbackProgress.value = _playbackProgress.value.copy(
                positionMs = 0L,
                durationMs = targetSong.durationMs
            )
            player.seekTo(0, 0L)
            if (shouldAutoPlay && !player.isPlaying) {
                onBeforeAudioPlay?.invoke()
                player.play()
            } else if (!shouldAutoPlay) {
                player.pause()
            }
        }
    }

    fun skipPrevious() {
        val player = activeController() ?: run {
            pendingWidgetAction = PendingWidgetAction.PREV
            connect()
            return
        }
        val shouldAutoPlay = cachedSettings.autoPlayOnNextPrevious
        val curPos = currentEffectivePositionMs(player)
        val replayThresholdMs = if (cachedSettings.previousButtonReplays) {
            cachedSettings.skipIntervalSec * 1000L
        } else {
            Long.MAX_VALUE
        }
        if (cachedSettings.previousButtonReplays && curPos > replayThresholdMs) {
            seekTo(0L)
            if (shouldAutoPlay && !player.isPlaying) {
                onBeforeAudioPlay?.invoke()
                player.play()
            } else if (!shouldAutoPlay) {
                player.pause()
            }
        } else if (player.hasPreviousMediaItem()) {
            activeTrackedPosMs = curPos
            saveOutgoingActiveTrackPosition(overridePosMs = curPos)
            val prevIdx = player.previousMediaItemIndex
            val targetSong = queueSongs.getOrNull(prevIdx)
            if (targetSong != null) {
                val now = android.os.SystemClock.elapsedRealtime()
                pendingTargetSongId = targetSong.id
                pendingTargetDeadlineElapsedMs = now + 2000L
                activeTrackedSong = targetSong
                activeTrackedPosMs = 0L
                _playbackState.value = _playbackState.value.copy(
                    currentIndex = prevIdx,
                    currentSong = targetSong,
                    remainingTrackRepeats = 0
                )
                _playbackProgress.value = _playbackProgress.value.copy(
                    positionMs = 0L,
                    durationMs = targetSong.durationMs
                )
            }
            player.seekToPreviousMediaItem()
            if (shouldAutoPlay && !player.isPlaying) {
                onBeforeAudioPlay?.invoke()
                player.play()
            } else if (!shouldAutoPlay) {
                player.pause()
            }
        } else {
            seekTo(0L)
            if (shouldAutoPlay && !player.isPlaying) {
                onBeforeAudioPlay?.invoke()
                player.play()
            } else if (!shouldAutoPlay) {
                player.pause()
            }
        }
    }

    fun seekTo(positionMs: Long, persistToDisk: Boolean = true) {
        if (_playbackState.value.currentSong?.isLiveStream == true) return
        val player = mediaController ?: return
        val maxDur = player.duration.takeIf { it > 0L }
            ?: (_playbackState.value.currentSong?.durationMs ?: Long.MAX_VALUE)
        val safePos = positionMs.coerceIn(0L, maxDur.coerceAtLeast(0L))
        pendingSeekSongId = null
        pendingSeekTargetMs = 0L
        seekHoldUntilElapsedMs = android.os.SystemClock.elapsedRealtime() + 450L
        player.seekTo(safePos)
        activeTrackedPosMs = safePos
        _playbackProgress.value = _playbackProgress.value.copy(positionMs = safePos)
        if (persistToDisk) {
            val dur = player.duration.coerceAtLeast(0L)
            _playbackState.value.currentSong?.let {
                saveTrackPositionAsync(it, safePos, forceResetToZero = (safePos == 0L), durationOverrideMs = dur)
            }
            persistCurrentSnapshot(safePos)
        }
    }

    fun seekRelative(deltaMs: Long, persistToDisk: Boolean = true) {
        if (_playbackState.value.currentSong?.isLiveStream == true) return
        val player = mediaController ?: return
        val maxDur = player.duration.takeIf { it > 0L }
            ?: (_playbackState.value.currentSong?.durationMs ?: 0L)
        val basePos = currentEffectivePositionMs(player)
        val target = (basePos + deltaMs).coerceIn(0L, maxDur.coerceAtLeast(0L))
        seekTo(target, persistToDisk = persistToDisk)
    }

    fun flushSeekPosition() {
        val player = mediaController ?: return
        val pos = currentEffectivePositionMs(player)
        val dur = player.duration.coerceAtLeast(0L)
        _playbackState.value.currentSong?.let {
            saveTrackPositionAsync(it, pos, forceResetToZero = (pos == 0L), durationOverrideMs = dur)
        }
        persistCurrentSnapshot(pos)
    }

    fun toggleShuffle() {
        val player = mediaController ?: return
        val nextShuffle = !player.shuffleModeEnabled
        player.shuffleModeEnabled = nextShuffle
        _playbackState.value = _playbackState.value.copy(shuffleEnabled = nextShuffle)
        persistCurrentSnapshot()
    }

    fun cycleRepeatMode() {
        val next = when (_playbackState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        setRepeatMode(next)
    }

    fun cyclePlayMode(): PlayMode {
        val next = _playbackState.value.resolvedPlayMode().next()
        when (next) {
            PlayMode.STOP_ON_LAST_TRACK -> setRepeatStopOnLastTrack()
            PlayMode.REPEAT_ALL_QUEUE -> setRepeatAllQueue(shuffle = false)
            PlayMode.REPEAT_ALL_SHUFFLE -> setRepeatAllQueue(shuffle = true)
            PlayMode.REPEAT_CURRENT_TRACK -> setRepeatCurrentTrack()
        }
        return next
    }

    fun setRepeatMode(mode: RepeatMode) {
        val player = mediaController
        _playbackState.value = _playbackState.value.copy(
            repeatMode = mode,
            remainingTrackRepeats = 0
        )
        persistRepeatModeAsync(mode)
        if (player != null) {
            player.repeatMode = mode.toMedia3Repeat()
            persistCurrentSnapshot()
        }
        MikaMusicWidgetProvider.requestWidgetUpdate(context)
    }

    fun setRepeatStopOnLastTrack() {
        val player = mediaController
        _playbackState.value = _playbackState.value.copy(
            repeatMode = RepeatMode.OFF,
            shuffleEnabled = false,
            remainingTrackRepeats = 0
        )
        persistRepeatModeAsync(RepeatMode.OFF)
        if (player != null) {
            player.repeatMode = Player.REPEAT_MODE_OFF
            player.shuffleModeEnabled = false
            persistCurrentSnapshot()
        }
        MikaMusicWidgetProvider.requestWidgetUpdate(context)
    }

    fun setRepeatCurrentTrack() {
        val player = mediaController
        _playbackState.value = _playbackState.value.copy(
            repeatMode = RepeatMode.ONE,
            shuffleEnabled = false,
            remainingTrackRepeats = 0
        )
        persistRepeatModeAsync(RepeatMode.ONE)
        if (player != null) {
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.shuffleModeEnabled = false
            persistCurrentSnapshot()
        }
        MikaMusicWidgetProvider.requestWidgetUpdate(context)
    }

    fun setRepeatForMoreTimes(count: Int) {
        val safeCount = count.coerceIn(1, 99)
        val player = mediaController
        _playbackState.value = _playbackState.value.copy(
            repeatMode = RepeatMode.ONE,
            remainingTrackRepeats = safeCount
        )
        if (player != null) {
            player.repeatMode = Player.REPEAT_MODE_ONE
            persistCurrentSnapshot()
        }
        MikaMusicWidgetProvider.requestWidgetUpdate(context)
    }

    fun setRepeatAllQueue(shuffle: Boolean) {
        val player = mediaController
        _playbackState.value = _playbackState.value.copy(
            repeatMode = RepeatMode.ALL,
            shuffleEnabled = shuffle,
            remainingTrackRepeats = 0
        )
        persistRepeatModeAsync(RepeatMode.ALL)
        if (player != null) {
            player.repeatMode = Player.REPEAT_MODE_ALL
            player.shuffleModeEnabled = shuffle
            persistCurrentSnapshot()
        }
        MikaMusicWidgetProvider.requestWidgetUpdate(context)
    }

    fun beginHoldFastForward() {
        if (isHoldFastForwarding) return
        if (isHoldRewinding) endHoldRewind()
        val player = mediaController ?: return
        playPauseFadeJob?.cancel()
        isHoldFastForwarding = true
        holdFastForwardPrevSpeed = _playbackState.value.playbackSpeed.takeIf { it > 0f }
            ?: player.playbackParameters.speed
        holdFastForwardPrevPitch = _playbackState.value.playbackPitch.takeIf { it > 0f }
            ?: player.playbackParameters.pitch
        holdFastForwardWasPlaying = player.isPlaying
        player.playbackParameters = PlaybackParameters(
            HOLD_FAST_FORWARD_SPEED,
            holdFastForwardPrevPitch.coerceIn(0.5f, 2.0f)
        )
        player.volume = targetPlayerVolume()
        if (!holdFastForwardWasPlaying) {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0, 0L)
            }
            onBeforeAudioPlay?.invoke()
            player.play()
        }
        holdFastForwardTickerJob?.cancel()
        holdFastForwardTickerJob = scope.launch {
            while (isActive && isHoldFastForwarding) {
                mediaController?.let { syncProgressOnce(it) }
                delay(100L)
            }
        }
    }

    fun endHoldFastForward() {
        if (!isHoldFastForwarding) return
        isHoldFastForwarding = false
        holdFastForwardTickerJob?.cancel()
        holdFastForwardTickerJob = null
        val player = mediaController ?: return
        val restoredSpeed = holdFastForwardPrevSpeed.coerceIn(0.25f, 2.5f)
        val restoredPitch = holdFastForwardPrevPitch.coerceIn(0.5f, 2.0f)
        player.playbackParameters = PlaybackParameters(restoredSpeed, restoredPitch)
        if (!holdFastForwardWasPlaying && player.isPlaying) {
            player.pause()
        }
        _playbackState.value = _playbackState.value.copy(
            playbackSpeed = restoredSpeed,
            playbackPitch = restoredPitch,
            isPlaying = player.isPlaying
        )
        syncProgressOnce(player)
        persistCurrentSnapshot()
    }

    fun beginHoldRewind() {
        if (isHoldRewinding) return
        if (isHoldFastForwarding) endHoldFastForward()
        val player = mediaController ?: return
        playPauseFadeJob?.cancel()
        isHoldRewinding = true
        holdRewindPrevVolume = targetPlayerVolume()
        holdRewindWasPlaying = player.isPlaying
        holdRewindPositionMs = currentEffectivePositionMs(player)
        player.volume = 0f
        if (player.isPlaying) {
            player.pause()
        }
    }

    fun stepHoldRewind(stepMs: Long = HOLD_REWIND_STEP_MS) {
        if (!isHoldRewinding) return
        val player = mediaController ?: return
        val nextPos = (holdRewindPositionMs - stepMs.coerceAtLeast(1L)).coerceAtLeast(0L)
        holdRewindPositionMs = nextPos
        seekHoldUntilElapsedMs = android.os.SystemClock.elapsedRealtime() + 450L
        player.seekTo(nextPos)
        activeTrackedPosMs = nextPos
        _playbackProgress.value = _playbackProgress.value.copy(positionMs = nextPos)
    }

    fun endHoldRewind() {
        if (!isHoldRewinding) return
        isHoldRewinding = false
        val player = mediaController ?: return
        player.volume = holdRewindPrevVolume
        val finalPos = holdRewindPositionMs.coerceAtLeast(0L)
        activeTrackedPosMs = finalPos
        if (holdRewindWasPlaying) {
            onBeforeAudioPlay?.invoke()
            player.play()
        } else {
            player.pause()
        }
        val dur = player.duration.coerceAtLeast(0L)
        _playbackState.value.currentSong?.let {
            saveTrackPositionAsync(it, finalPos, forceResetToZero = (finalPos == 0L), durationOverrideMs = dur)
        }
        _playbackProgress.value = _playbackProgress.value.copy(positionMs = finalPos)
        _playbackState.value = _playbackState.value.copy(isPlaying = player.isPlaying)
        persistCurrentSnapshot(finalPos)
    }

    fun resetPlaybackSpeedAndPitch() {
        val safeSpeed = 1.0f
        val safePitch = 1.0f
        mediaController?.playbackParameters = PlaybackParameters(safeSpeed, safePitch)
        _playbackState.value = _playbackState.value.copy(
            playbackSpeed = safeSpeed,
            playbackPitch = safePitch
        )
        speedPitchPersistJob?.cancel()
        speedPitchPersistJob = scope.launch(Dispatchers.IO) {
            repository.settingsDataStore.updatePlaybackSpeedAndPitch(safeSpeed, safePitch)
        }
    }

    fun setPlaybackSpeedAndPitch(speed: Float, pitch: Float) {
        val safeSpeed = speed.coerceIn(0.25f, 2.5f)
        val safePitch = pitch.coerceIn(0.5f, 2.0f)
        val nextParams = PlaybackParameters(safeSpeed, safePitch)
        mediaController?.let { controller ->
            if (controller.playbackParameters != nextParams) {
                controller.playbackParameters = nextParams
            }
        }
        _playbackState.value = _playbackState.value.copy(
            playbackSpeed = safeSpeed,
            playbackPitch = safePitch
        )
        speedPitchPersistJob?.cancel()
        speedPitchPersistJob = scope.launch(Dispatchers.IO) {
            delay(180L)
            repository.settingsDataStore.updatePlaybackSpeedAndPitch(safeSpeed, safePitch)
        }
    }

    fun setSoundControl(soundControl: SoundControlSettings, speedOverride: Float? = null) {
        val currentSpeed = (speedOverride ?: _playbackState.value.playbackSpeed).coerceIn(0.25f, 2.5f)
        val pitchFactor = if (soundControl.linkPitchToSpeed) {
            currentSpeed.coerceIn(0.5f, 2.0f)
        } else {
            2f.pow(soundControl.pitchSemitones / 12f).coerceIn(0.5f, 2.0f)
        }
        val nextParams = PlaybackParameters(currentSpeed, pitchFactor)
        val nextVolume = computeScaledVolume(soundControl.playerVolumePct, sleepFadeMultiplier)
        mediaController?.let { controller ->
            if (controller.playbackParameters != nextParams) {
                controller.playbackParameters = nextParams
            }
            if (controller.volume != nextVolume) {
                controller.volume = nextVolume
            }
        }
        audioEffectsController.updateSoundControl(soundControl)
        _playbackState.value = _playbackState.value.copy(
            playbackSpeed = currentSpeed,
            playbackPitch = pitchFactor
        )
        soundControlPersistJob?.cancel()
        soundControlPersistJob = scope.launch(Dispatchers.IO) {
            delay(180L)
            repository.settingsDataStore.updateSoundControl(soundControl)
            if (speedOverride != null) {
                repository.settingsDataStore.updatePlaybackSpeedAndPitch(currentSpeed, pitchFactor)
            }
        }
    }

    fun updateSongFavoriteInQueue(songId: Long, isFavorite: Boolean) {
        var changed = false
        for (i in queueSongs.indices) {
            if (queueSongs[i].id == songId && queueSongs[i].isFavorite != isFavorite) {
                queueSongs[i] = queueSongs[i].copy(isFavorite = isFavorite)
                changed = true
            }
        }
        val cur = _playbackState.value.currentSong
        val updatedCur = if (cur?.id == songId) cur.copy(isFavorite = isFavorite) else cur
        if (changed || updatedCur != cur) {
            _playbackState.value = _playbackState.value.copy(
                queue = if (changed) queueSongs.toList() else _playbackState.value.queue,
                currentSong = updatedCur
            )
        }
    }

    fun updateSongsFavoriteInQueue(songIds: Set<Long>, isFavorite: Boolean) {
        if (songIds.isEmpty()) return
        var changed = false
        for (i in queueSongs.indices) {
            if (queueSongs[i].id in songIds && queueSongs[i].isFavorite != isFavorite) {
                queueSongs[i] = queueSongs[i].copy(isFavorite = isFavorite)
                changed = true
            }
        }
        val cur = _playbackState.value.currentSong
        val updatedCur = if (cur != null && cur.id in songIds) cur.copy(isFavorite = isFavorite) else cur
        if (changed || updatedCur != cur) {
            _playbackState.value = _playbackState.value.copy(
                queue = if (changed) queueSongs.toList() else _playbackState.value.queue,
                currentSong = updatedCur
            )
        }
    }

    fun updateSongsMoodRatingInQueue(songIds: Set<Long>, mood: String? = null, rating: Int? = null) {
        if (songIds.isEmpty()) return
        var changed = false
        for (i in queueSongs.indices) {
            if (queueSongs[i].id in songIds) {
                queueSongs[i] = queueSongs[i].copy(
                    mood = mood ?: queueSongs[i].mood,
                    rating = rating ?: queueSongs[i].rating
                )
                changed = true
            }
        }
        val cur = _playbackState.value.currentSong
        val updatedCur = if (cur != null && cur.id in songIds) {
            cur.copy(
                mood = mood ?: cur.mood,
                rating = rating ?: cur.rating
            )
        } else cur
        if (changed || updatedCur != cur) {
            _playbackState.value = _playbackState.value.copy(
                queue = if (changed) queueSongs.toList() else _playbackState.value.queue,
                currentSong = updatedCur
            )
        }
    }

    fun updateVideoMetadataByUri(
        contentUri: String,
        isFavorite: Boolean? = null,
        rating: Int? = null,
        mood: String? = null
    ) {
        if (contentUri.isBlank()) return
        var changed = false
        for (i in queueSongs.indices) {
            val s = queueSongs[i]
            if (s.contentUri == contentUri) {
                queueSongs[i] = s.copy(
                    isFavorite = isFavorite ?: s.isFavorite,
                    rating = rating ?: s.rating,
                    mood = mood ?: s.mood
                )
                changed = true
            }
        }
        val cur = _playbackState.value.currentSong
        val updatedCur = if (cur?.contentUri == contentUri) {
            cur.copy(
                isFavorite = isFavorite ?: cur.isFavorite,
                rating = rating ?: cur.rating,
                mood = mood ?: cur.mood
            )
        } else cur
        if (changed || updatedCur != cur) {
            _playbackState.value = _playbackState.value.copy(
                queue = if (changed) queueSongs.toList() else _playbackState.value.queue,
                currentSong = updatedCur
            )
        }
    }

    fun refreshUpdatedSongs(updatedSongs: List<Song>) {
        if (updatedSongs.isEmpty()) return
        val byId = updatedSongs.associateBy { it.id }
        var changed = false
        for (i in queueSongs.indices) {
            val updated = byId[queueSongs[i].id]
            if (updated != null) {
                queueSongs[i] = updated
                changed = true
            }
        }
        val cur = _playbackState.value.currentSong
        val updatedCur = cur?.let { byId[it.id] ?: it }
        if (changed || updatedCur != cur) {
            _playbackState.value = _playbackState.value.copy(
                queue = if (changed) queueSongs.toList() else _playbackState.value.queue,
                currentSong = updatedCur
            )
        }
        val player = activeController() ?: return
        scope.launch {
            for (idx in 0 until player.mediaItemCount) {
                val songId = player.getMediaItemAt(idx).mediaId.toLongOrNull() ?: continue
                val updated = byId[songId] ?: continue
                val artworkBytes = withContext(Dispatchers.IO) {
                    extractJpegBytes(updated)
                }
                if (idx < player.mediaItemCount && player.getMediaItemAt(idx).mediaId == songId.toString()) {
                    player.replaceMediaItem(idx, updated.toMediaItem(artworkBytes))
                }
            }
        }
    }

    fun replaceMovedSongs(migratedPairs: List<Pair<Long, Song>>) {
        if (migratedPairs.isEmpty()) return
        val byOldId = migratedPairs.toMap()
        var changed = false
        for (i in queueSongs.indices) {
            val replacement = byOldId[queueSongs[i].id]
            if (replacement != null) {
                if (replacement.id != queueSongs[i].id) {
                    trackPositionCache.remove(queueSongs[i].id)?.let { pos ->
                        trackPositionCache.putIfAbsent(replacement.id, pos)
                    }
                }
                queueSongs[i] = replacement
                changed = true
            }
        }
        val cur = _playbackState.value.currentSong
        val updatedCur = cur?.let { byOldId[it.id] ?: it }
        if (activeTrackedSong != null) {
            byOldId[activeTrackedSong!!.id]?.let { activeTrackedSong = it }
        }
        if (changed || updatedCur != cur) {
            _playbackState.value = _playbackState.value.copy(
                queue = if (changed) queueSongs.toList() else _playbackState.value.queue,
                currentSong = updatedCur
            )
        }
        val player = activeController()
        scope.launch {
            if (player != null) {
                for (idx in 0 until player.mediaItemCount) {
                    val songId = player.getMediaItemAt(idx).mediaId.toLongOrNull() ?: continue
                    val replacement = byOldId[songId] ?: continue
                    val artworkBytes = withContext(Dispatchers.IO) {
                        extractJpegBytes(replacement)
                    }
                    if (idx < player.mediaItemCount && player.getMediaItemAt(idx).mediaId == songId.toString()) {
                        val isCurrent = idx == player.currentMediaItemIndex
                        val prevPos = if (isCurrent) player.currentPosition.coerceAtLeast(0L) else 0L
                        val wasPlaying = if (isCurrent) player.isPlaying else false
                        player.replaceMediaItem(idx, replacement.toMediaItem(artworkBytes))
                        if (isCurrent && prevPos > 0L) {
                            player.seekTo(idx, prevPos)
                            if (wasPlaying && !player.isPlaying) {
                                player.play()
                            }
                        }
                    }
                }
            }
            if (!isIsolatedQueueMode && changed) {
                withContext(Dispatchers.IO) {
                    repository.savePlaybackQueue(queueSongs.map { it.id })
                }
            }
        }
    }

    fun clearError() {
        _playbackState.value = _playbackState.value.copy(errorMessage = null)
    }

    fun setEqEnabled(enabled: Boolean) {
        val updated = audioEffectsController.state.value.copy(enabled = enabled)
        audioEffectsController.updateState(updated)
        scope.launch { repository.settingsDataStore.saveEqualizerState(updated) }
    }

    fun applyEqPreset(preset: EqPreset) {
        val cur = audioEffectsController.state.value
        val levels = audioEffectsController.presetLevelsFor(
            preset,
            cur.bandFrequenciesHz.size,
            cur.minBandLevelMb,
            cur.maxBandLevelMb
        )
        val updated = cur.copy(enabled = true, preset = preset, bandLevelsMb = levels)
        audioEffectsController.updateState(updated)
        scope.launch { repository.settingsDataStore.saveEqualizerState(updated) }
    }

    fun updateEqBand(index: Int, levelMb: Int) {
        val cur = audioEffectsController.state.value
        val mutable = cur.bandLevelsMb.toMutableList()
        if (index in mutable.indices) {
            mutable[index] = levelMb.coerceIn(cur.minBandLevelMb, cur.maxBandLevelMb)
        }
        val updated = cur.copy(enabled = true, preset = EqPreset.CUSTOM, bandLevelsMb = mutable)
        audioEffectsController.updateState(updated)
        scope.launch { repository.settingsDataStore.saveEqualizerState(updated) }
    }

    fun updateBassBoost(strength: Int) {
        val cur = audioEffectsController.state.value
        val updated = cur.copy(enabled = true, bassBoostStrength = strength.coerceIn(0, 1000))
        audioEffectsController.updateState(updated)
        scope.launch { repository.settingsDataStore.saveEqualizerState(updated) }
    }

    fun updateVirtualizer(strength: Int) {
        val cur = audioEffectsController.state.value
        val updated = cur.copy(enabled = true, virtualizerStrength = strength.coerceIn(0, 1000))
        audioEffectsController.updateState(updated)
        scope.launch { repository.settingsDataStore.saveEqualizerState(updated) }
    }

    fun resetEqualizer() {
        val cur = audioEffectsController.state.value
        val zeroed = List(cur.bandLevelsMb.size) { 0 }
        val updated = cur.copy(
            preset = EqPreset.FLAT,
            bandLevelsMb = zeroed,
            bassBoostStrength = 0,
            virtualizerStrength = 0
        )
        audioEffectsController.updateState(updated)
        scope.launch { repository.settingsDataStore.saveEqualizerState(updated) }
    }

    fun startSleepTimer(minutes: Int, fadeOutEnabled: Boolean = _sleepTimerState.value.fadeOutEnabled) {
        val totalMs = minutes.coerceAtLeast(1) * 60_000L
        startSleepTimerMs(totalMs, totalMs, fadeOutEnabled)
    }

    fun extendSleepTimer(extraMinutes: Int = 5) {
        val cur = _sleepTimerState.value
        if (!cur.isActive || cur.stopAtEndOfTrack) return
        if (cur.remainingTracks > 0) {
            val next = cur.remainingTracks + 1
            _sleepTimerState.value = cur.copy(
                remainingTracks = next,
                totalConfiguredTracks = maxOf(cur.totalConfiguredTracks + 1, next)
            )
            return
        }
        val newRemaining = (cur.remainingMs + extraMinutes * 60_000L).coerceAtLeast(60_000L)
        val newTotal = maxOf(cur.totalConfiguredMs + extraMinutes * 60_000L, newRemaining)
        sleepFadeMultiplier = 1f
        mediaController?.volume = targetPlayerVolume()
        startSleepTimerMs(newRemaining, newTotal, cur.fadeOutEnabled)
    }

    fun setSleepTimerFadeOut(enabled: Boolean) {
        _sleepTimerState.value = _sleepTimerState.value.copy(fadeOutEnabled = enabled)
        if (!enabled) {
            sleepFadeMultiplier = 1f
            mediaController?.volume = targetPlayerVolume()
        }
    }

    private fun startSleepTimerMs(remainingStartMs: Long, totalMs: Long, fadeOutEnabled: Boolean) {
        sleepTimerJob?.cancel()
        sleepFadeMultiplier = 1f
        mediaController?.volume = targetPlayerVolume()
        _sleepTimerState.value = SleepTimerState(
            isActive = true,
            remainingMs = remainingStartMs,
            stopAtEndOfTrack = false,
            totalConfiguredMs = totalMs,
            fadeOutEnabled = fadeOutEnabled,
            remainingTracks = 0,
            totalConfiguredTracks = 0
        )
        val deadlineElapsedMs = android.os.SystemClock.elapsedRealtime() + remainingStartMs
        sleepTimerJob = scope.launch {
            val fadeWindowMs = 10_000L
            var lastEmittedSec = (remainingStartMs + 999L) / 1000L
            while (isActive) {
                val now = android.os.SystemClock.elapsedRealtime()
                val safeRemaining = (deadlineElapsedMs - now).coerceAtLeast(0L)
                val sec = (safeRemaining + 999L) / 1000L
                if (sec != lastEmittedSec) {
                    lastEmittedSec = sec
                    _sleepTimerState.value = _sleepTimerState.value.copy(remainingMs = safeRemaining)
                }
                if (_sleepTimerState.value.fadeOutEnabled && safeRemaining <= fadeWindowMs) {
                    val linear = (safeRemaining.toFloat() / fadeWindowMs.toFloat()).coerceIn(0f, 1f)
                    val smoothFactor = linear * linear
                    sleepFadeMultiplier = smoothFactor
                    mediaController?.volume = targetPlayerVolume()
                } else if (sleepFadeMultiplier != 1f) {
                    sleepFadeMultiplier = 1f
                    mediaController?.volume = targetPlayerVolume()
                }
                if (safeRemaining <= 0L) break
                delay(if (safeRemaining <= fadeWindowMs + 1500L) 100L else 250L)
            }
            if (isActive) {
                val controller = mediaController
                if (_sleepTimerState.value.fadeOutEnabled) {
                    sleepFadeMultiplier = 0f
                    controller?.volume = 0f
                }
                controller?.pause()
                delay(120L)
                sleepFadeMultiplier = 1f
                controller?.volume = targetPlayerVolume()
                _sleepTimerState.value = SleepTimerState(fadeOutEnabled = _sleepTimerState.value.fadeOutEnabled)
            }
        }
    }

    fun setSleepAtEndOfTrack() {
        sleepTimerJob?.cancel()
        sleepFadeMultiplier = 1f
        mediaController?.volume = targetPlayerVolume()
        _sleepTimerState.value = SleepTimerState(
            isActive = true,
            remainingMs = 0L,
            stopAtEndOfTrack = true,
            totalConfiguredMs = 0L,
            fadeOutEnabled = _sleepTimerState.value.fadeOutEnabled,
            remainingTracks = 0,
            totalConfiguredTracks = 0
        )
    }

    fun setSleepAfterTracks(count: Int, fadeOutEnabled: Boolean = _sleepTimerState.value.fadeOutEnabled) {
        val safeCount = count.coerceIn(1, 99)
        sleepTimerJob?.cancel()
        sleepFadeMultiplier = 1f
        mediaController?.volume = targetPlayerVolume()
        _sleepTimerState.value = SleepTimerState(
            isActive = true,
            remainingMs = 0L,
            stopAtEndOfTrack = false,
            totalConfiguredMs = 0L,
            fadeOutEnabled = fadeOutEnabled,
            remainingTracks = safeCount,
            totalConfiguredTracks = safeCount
        )
    }

    internal fun consumeTrackSleepTimerOnAutoTransition(): Boolean {
        val cur = _sleepTimerState.value
        if (!cur.isActive) return false
        if (cur.stopAtEndOfTrack) {
            cancelSleepTimer()
            return true
        }
        if (cur.remainingTracks > 0) {
            val next = cur.remainingTracks - 1
            if (next <= 0) {
                cancelSleepTimer()
                return true
            }
            _sleepTimerState.value = cur.copy(remainingTracks = next)
        }
        return false
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepFadeMultiplier = 1f
        mediaController?.volume = targetPlayerVolume()
        _sleepTimerState.value = SleepTimerState(fadeOutEnabled = _sleepTimerState.value.fadeOutEnabled)
    }

    fun persistCurrentSnapshot(positionOverrideMs: Long? = null) {
        if (isIsolatedQueueMode) return
        val p = mediaController ?: return
        val song = _playbackState.value.currentSong ?: queueSongs.getOrNull(p.currentMediaItemIndex) ?: return
        if (song.isLiveStream) return
        val pos = (positionOverrideMs ?: currentEffectivePositionMs(p, song)).coerceAtLeast(0L)
        val shuffle = p.shuffleModeEnabled
        val repeat = p.repeatMode.toDomainRepeat()
        if (lastSnapshotSavedSongId == song.id &&
            kotlin.math.abs(lastSnapshotSavedPosMs - pos) < 500L &&
            lastSnapshotSavedShuffle == shuffle &&
            lastSnapshotSavedRepeat == repeat
        ) {
            return
        }
        lastSnapshotSavedSongId = song.id
        lastSnapshotSavedPosMs = pos
        lastSnapshotSavedShuffle = shuffle
        lastSnapshotSavedRepeat = repeat
        scope.launch(Dispatchers.IO + NonCancellable) {
            repository.savePlaybackSnapshot(song.id, pos, shuffle, repeat)
        }
    }

    internal fun persistStateFromService(
        songId: Long,
        positionMs: Long,
        durationMs: Long,
        shuffleEnabled: Boolean,
        repeatModeInt: Int,
        markCompleted: Boolean = false
    ) {
        if (isIsolatedQueueMode || songId <= 0L) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (isApplyingQueue || now < suppressZeroSaveUntilElapsedMs) return
        val rawPos = positionMs.coerceAtLeast(0L)
        val effectivePos = if (
            !markCompleted &&
            pendingSeekSongId == songId &&
            now < pendingSeekDeadlineElapsedMs &&
            pendingSeekTargetMs > 1500L &&
            rawPos < 1000L
        ) {
            pendingSeekTargetMs
        } else if (markCompleted) {
            0L
        } else {
            rawPos
        }
        val queueSong = queueSongs.firstOrNull { it.id == songId } ?: activeTrackedSong?.takeIf { it.id == songId }
        val effectiveDur = maxOf(durationMs.coerceAtLeast(0L), queueSong?.durationMs ?: 0L)
        val repeat = repeatModeInt.toDomainRepeat()
        val latestSettings = cachedSettings
        val trackPos = if (markCompleted) {
            0L
        } else {
            computeTrackPositionToPersist(
                posMs = effectivePos,
                durationMs = effectiveDur,
                minDurationMin = latestSettings.restorePositionMinDurationMin
            )
        }
        lastSnapshotSavedSongId = songId
        lastSnapshotSavedPosMs = effectivePos
        scope.launch(Dispatchers.IO + NonCancellable) {
            repository.savePlaybackSnapshot(songId, effectivePos, shuffleEnabled, repeat)
            if (trackPos != null) {
                trackPositionCache[songId] = trackPos
                val prevDb = lastDbPersistedPosCache[songId]
                if (prevDb == null || kotlin.math.abs(prevDb - trackPos) >= 750L || (trackPos == 0L && prevDb != 0L)) {
                    lastDbPersistedPosCache[songId] = trackPos
                    repository.saveSongPlaybackPosition(songId, trackPos)
                }
            }
        }
    }

    private fun resolvePlayerSong(player: Player): Pair<Int, Song?> {
        val currentItem = player.currentMediaItem
        val mediaId = currentItem?.mediaId?.toLongOrNull()
        val mediaUri = currentItem?.localConfiguration?.uri?.toString()
            ?: currentItem?.requestMetadata?.mediaUri?.toString()
        val idx = player.currentMediaItemIndex
        if (mediaId != null) {
            val byIdx = queueSongs.getOrNull(idx)
            if (byIdx?.id == mediaId) return idx to byIdx
            val foundIdx = queueSongs.indexOfFirst { it.id == mediaId }
            if (foundIdx >= 0) return foundIdx to queueSongs[foundIdx]
        }
        if (!mediaUri.isNullOrBlank()) {
            val foundByUri = queueSongs.indexOfFirst { it.contentUri == mediaUri }
            if (foundByUri >= 0) return foundByUri to queueSongs[foundByUri]
        }
        if (idx == 0 && activeTrackedSong?.isLiveStream == true && currentItem == null) {
            val activeIdx = queueSongs.indexOfFirst { it.id == activeTrackedSong?.id }
            if (activeIdx >= 0) return activeIdx to queueSongs[activeIdx]
        }
        return idx to queueSongs.getOrNull(idx)
    }

    private fun syncQueueSnapshot() {
        val player = mediaController ?: return
        val (idx, song) = resolvePlayerSong(player)
        _playbackState.value = _playbackState.value.copy(
            queue = queueSongs.toList(),
            currentIndex = idx,
            currentSong = song
        )
        if (!isIsolatedQueueMode) {
            val ids = queueSongs.map { it.id }
            scope.launch(Dispatchers.IO) {
                repository.savePlaybackQueue(ids)
            }
        }
    }

    private fun syncCurrentItemFromPlayer() {
        val player = mediaController ?: return
        if (isApplyingQueue) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now < pendingMoveDeadlineElapsedMs && pendingMoveExpectedIndex in queueSongs.indices) {
            val movedSong = queueSongs[pendingMoveExpectedIndex]
            if (player.currentMediaItem?.mediaId?.toLongOrNull() == movedSong.id ||
                player.currentMediaItem == null
            ) {
                _playbackState.value = _playbackState.value.copy(
                    currentIndex = pendingMoveExpectedIndex,
                    currentSong = movedSong
                )
                syncProgressOnce(player)
                return
            }
        }
        val (idx, song) = resolvePlayerSong(player)
        val targetPending = pendingTargetSongId
        if (targetPending != null &&
            now < pendingTargetDeadlineElapsedMs &&
            song?.id != targetPending
        ) {
            return
        }
        _playbackState.value = _playbackState.value.copy(
            currentIndex = idx,
            currentSong = song
        )
        syncProgressOnce(player)
    }

    private fun syncStateFromPlayer() {
        val player = mediaController ?: return
        if (isApplyingQueue) return
        val now = android.os.SystemClock.elapsedRealtime()
        val useMovedIndex = now < pendingMoveDeadlineElapsedMs &&
            pendingMoveExpectedIndex in queueSongs.indices &&
            (player.currentMediaItem?.mediaId?.toLongOrNull() == queueSongs[pendingMoveExpectedIndex].id ||
                player.currentMediaItem == null)
        val (resolvedIdx, resolvedSong) = if (useMovedIndex) {
            pendingMoveExpectedIndex to queueSongs[pendingMoveExpectedIndex]
        } else {
            resolvePlayerSong(player)
        }
        val targetPending = pendingTargetSongId
        val keepPendingSong = targetPending != null &&
            now < pendingTargetDeadlineElapsedMs &&
            resolvedSong?.id != targetPending
        _playbackState.value = _playbackState.value.copy(
            currentIndex = if (keepPendingSong) _playbackState.value.currentIndex else resolvedIdx,
            currentSong = if (keepPendingSong) _playbackState.value.currentSong else (resolvedSong ?: _playbackState.value.currentSong),
            isPlaying = player.isPlaying,
            isBuffering = player.playbackState == Player.STATE_BUFFERING && player.playWhenReady,
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode.toDomainRepeat(),
            playbackSpeed = player.playbackParameters.speed,
            playbackPitch = player.playbackParameters.pitch
        )
        syncProgressOnce(player)
    }

    private fun Song.toMediaItem(
        artworkBytes: ByteArray?,
        cachedFileNames: Set<String>? = null
    ): MediaItem {
        if (isLiveStream) {
            val cleanUrl = contentUri.trim()
            val streamUri = Uri.parse(cleanUrl)
            val cleanPath = cleanUrl.substringBefore('?').substringBefore('#').lowercase()
            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist.ifBlank { "Live Radio" })
                .setAlbumTitle(album.ifBlank { "LIVE" })
                .setIsPlayable(true)
            if (streamLogoUrl.isNotBlank()) {
                runCatching { metadataBuilder.setArtworkUri(Uri.parse(streamLogoUrl.trim())) }
            }
            val itemBuilder = MediaItem.Builder()
                .setMediaId(id.toString())
                .setUri(streamUri)
                .setRequestMetadata(
                    MediaItem.RequestMetadata.Builder()
                        .setMediaUri(streamUri)
                        .build()
                )
                .setLiveConfiguration(MediaItem.LiveConfiguration.Builder().build())
                .setMediaMetadata(metadataBuilder.build())
            if (cleanPath.endsWith(".m3u8")) {
                itemBuilder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
            }
            return itemBuilder.build()
        }
        val trackKey = resolvedTrackKey()
        val cachedFile = if (isVideoTrack()) {
            dev.sagor.mika.media.VideoScanner.getValidCachedThumbnailFile(context, contentUri)
        } else {
            dev.sagor.mika.cache.PerTrackArtworkCache.thumbArtworkFile(context, trackKey)
        }
        val hasCachedFile = if (cachedFileNames != null && !isVideoTrack()) {
            cachedFile != null && cachedFile.name in cachedFileNames
        } else {
            cachedFile?.exists() == true
        }
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
        if (artworkBytes != null && artworkBytes.isNotEmpty()) {
            metadataBuilder.setArtworkData(artworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        } else if (hasCachedFile && cachedFile != null) {
            metadataBuilder.setArtworkUri(Uri.fromFile(cachedFile))
        }
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.parse(contentUri))
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private fun Int.toDomainRepeat(): RepeatMode = when (this) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }

    private fun RepeatMode.toMedia3Repeat(): Int = when (this) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }
}
