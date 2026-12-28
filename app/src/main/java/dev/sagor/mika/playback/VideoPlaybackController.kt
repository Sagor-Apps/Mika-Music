package dev.sagor.mika.playback

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import android.util.Log
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.TsExtractor
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.model.ResumedVideoBanner
import dev.sagor.mika.model.SoundControlSettings
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.model.VideoPositionState
import dev.sagor.mika.model.VideoResizeMode
import dev.sagor.mika.model.VideoTrackOption
import dev.sagor.mika.util.MikaLogManager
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
import kotlinx.coroutines.flow.distinctUntilChanged
import dev.sagor.mika.model.RepeatMode
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

class VideoPlaybackController(
    private val context: Context,
    private val repository: MusicRepository? = null,
    private val audioEffectsController: AudioEffectsController? = null
) {
    private val videoExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        MikaLogManager.log("VideoPlayback", "Unhandled video coroutine error", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main + videoExceptionHandler)
    private var exoPlayer: ExoPlayer? = null
    private var attachedVideoOutput: View? = null
    private var positionTickerJob: Job? = null
    private var pendingPlayJob: Job? = null
    @Volatile
    private var playRequestToken: Long = 0L

    private val _state = MutableStateFlow(VideoPlaybackUiState())
    val state: StateFlow<VideoPlaybackUiState> = _state.asStateFlow()

    private val _positionState = MutableStateFlow(VideoPositionState())
    val positionState: StateFlow<VideoPositionState> = _positionState.asStateFlow()

    private val _videoAspectRatio = MutableStateFlow(16f / 9f)
    val videoAspectRatio: StateFlow<Float> = _videoAspectRatio.asStateFlow()

    private val _hasMeasuredVideoAspectRatio = MutableStateFlow(false)
    val hasMeasuredVideoAspectRatio: StateFlow<Boolean> = _hasMeasuredVideoAspectRatio.asStateFlow()

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    private val _audioTracks = MutableStateFlow<List<VideoTrackOption>>(emptyList())
    val audioTracks: StateFlow<List<VideoTrackOption>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<VideoTrackOption>>(emptyList())
    val subtitleTracks: StateFlow<List<VideoTrackOption>> = _subtitleTracks.asStateFlow()

    private val _subtitleCues = MutableStateFlow<List<Cue>>(emptyList())
    val subtitleCues: StateFlow<List<Cue>> = _subtitleCues.asStateFlow()

    private val _resumedBanner = MutableStateFlow<ResumedVideoBanner?>(null)
    val resumedBanner: StateFlow<ResumedVideoBanner?> = _resumedBanner.asStateFlow()

    @Volatile
    private var cachedRememberLastPosition: Boolean = true
    @Volatile
    private var cachedAllowSimultaneous: Boolean = false
    @Volatile
    private var cachedAutoPlayNextVideo: Boolean = true
    @Volatile
    private var cachedAutoPlayOnNextPrevious: Boolean = true
    @Volatile
    private var cachedSoundControl: SoundControlSettings = SoundControlSettings()
    @Volatile
    private var cachedSpeed: Float = 1.0f
    @Volatile
    private var cachedPitch: Float = 1.0f
    @Volatile
    private var cachedSkipSilence: Boolean = false
    @Volatile
    private var isTemporarySpeedActive: Boolean = false
    private val dspProcessor = MikaDspAudioProcessor()
    private var currentVideoAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var speedPersistJob: Job? = null
    private val videoAudioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
    }
    private var isUiVisible: Boolean = true
    private var isInSystemPip: Boolean = false
    private var consecutiveErrorCount: Int = 0

    private var activeTrackedUri: String? = null
    private var activeTrackedDurationMs: Long = 0L
    private var activeTrackedPosMs: Long = 0L
    private var lastDbPersistedUri: String? = null
    private var lastDbPersistedPosMs: Long = -1L
    private var lastDbPersistedElapsedMs: Long = 0L

    var onBeforeVideoPlay: (() -> Unit)? = null

    init {
        repository?.let { repo ->
            scope.launch {
                repo.settingsFlow
                    .map { it.rememberVideoPosition }
                    .distinctUntilChanged()
                    .collect { cachedRememberLastPosition = it }
            }
            scope.launch {
                repo.settingsFlow
                    .map { it.allowSimultaneousPlayback }
                    .distinctUntilChanged()
                    .collect { allowSimultaneous ->
                        cachedAllowSimultaneous = allowSimultaneous
                        exoPlayer?.setAudioAttributes(videoAudioAttributes, !allowSimultaneous)
                    }
            }
            scope.launch {
                repo.settingsFlow
                    .map { it.autoPlayNextVideo }
                    .distinctUntilChanged()
                    .collect { autoPlayNext ->
                        cachedAutoPlayNextVideo = autoPlayNext
                        exoPlayer?.pauseAtEndOfMediaItems =
                            (!autoPlayNext && _state.value.repeatMode == RepeatMode.OFF)
                    }
            }
            scope.launch {
                repo.repeatModeFlow
                    .distinctUntilChanged()
                    .collect { mode ->
                        applyRepeatMode(mode, persist = false)
                    }
            }
            scope.launch {
                repo.settingsFlow
                    .map { it.autoPlayOnNextPrevious }
                    .distinctUntilChanged()
                    .collect { cachedAutoPlayOnNextPrevious = it }
            }
            scope.launch {
                repo.settingsFlow
                    .map { Triple(it.soundControl, it.playbackSpeed, it.skipSilence) }
                    .distinctUntilChanged()
                    .collect { (soundControl, playbackSpeed, skipSilence) ->
                        applyUnifiedSoundAndSpeed(soundControl, playbackSpeed, skipSilence)
                    }
            }
            scope.launch {
                repo.equalizerFlow.collect { eqState ->
                    audioEffectsController?.updateState(eqState)
                }
            }
        }
    }

    private fun resolveEffectivePitch(soundControl: SoundControlSettings, speed: Float): Float {
        return if (soundControl.linkPitchToSpeed) {
            speed.coerceIn(0.5f, 2.0f)
        } else {
            2f.pow(soundControl.pitchSemitones / 12f).coerceIn(0.5f, 2.0f)
        }
    }

    fun applyUnifiedSoundAndSpeed(
        soundControl: SoundControlSettings,
        speedOverride: Float? = null,
        skipSilenceOverride: Boolean? = null
    ) {
        val safeSpeed = (speedOverride ?: cachedSpeed).coerceIn(0.25f, 2.5f)
        val effectivePitch = resolveEffectivePitch(soundControl, safeSpeed)
        cachedSoundControl = soundControl
        cachedSpeed = safeSpeed
        cachedPitch = effectivePitch
        dspProcessor.updateSettings(soundControl)
        audioEffectsController?.updateSoundControl(soundControl)

        if (skipSilenceOverride != null) {
            cachedSkipSilence = skipSilenceOverride
            exoPlayer?.let { p ->
                if (p.skipSilenceEnabled != skipSilenceOverride) {
                    p.skipSilenceEnabled = skipSilenceOverride
                }
            }
        }

        val targetVolume = if (_state.value.isMuted) {
            0f
        } else {
            (soundControl.playerVolumePct / 100f).coerceIn(0f, 1f)
        }
        exoPlayer?.let { player ->
            if (player.volume != targetVolume) {
                player.volume = targetVolume
            }
            if (!isTemporarySpeedActive) {
                val targetParams = PlaybackParameters(safeSpeed, effectivePitch)
                if (player.playbackParameters != targetParams) {
                    player.playbackParameters = targetParams
                }
            }
        }
        if (!isTemporarySpeedActive && _state.value.playbackSpeed != safeSpeed) {
            _state.value = _state.value.copy(playbackSpeed = safeSpeed)
        }
    }

    companion object {
        private const val RESUME_MIN_POS_MS = 5_000L
        private const val RESUME_COMPLETION_FRACTION = 0.95f
        private const val DB_PERSIST_THROTTLE_MS = 3_000L

        internal fun clampSeekTarget(currentPosMs: Long, deltaMs: Long, durationMs: Long): Long {
            val raw = currentPosMs + deltaMs
            return if (durationMs > 0L) raw.coerceIn(0L, durationMs) else raw.coerceAtLeast(0L)
        }

        internal fun computeVideoAspectRatio(
            width: Int,
            height: Int,
            pixelWidthHeightRatio: Float = 1f,
            unappliedRotationDegrees: Int = 0
        ): Float? {
            if (width <= 0 || height <= 0) return null
            val par = if (pixelWidthHeightRatio.isFinite() && pixelWidthHeightRatio > 0f) {
                pixelWidthHeightRatio
            } else {
                1f
            }
            val normalizedRotation = ((unappliedRotationDegrees % 360) + 360) % 360
            val raw = if (normalizedRotation == 90 || normalizedRotation == 270) {
                height.toFloat() / (width.toFloat() * par)
            } else {
                (width.toFloat() * par) / height.toFloat()
            }
            return if (raw.isFinite() && raw > 0.05f) raw.coerceIn(0.25f, 4.0f) else null
        }

        internal fun computeVideoPositionToPersist(
            posMs: Long,
            durationMs: Long
        ): Long? {
            if (posMs < 0L) return null
            if (posMs <= RESUME_MIN_POS_MS) return 0L
            if (durationMs > 0L) {
                val completionThreshold = minOf(
                    (durationMs * RESUME_COMPLETION_FRACTION).toLong(),
                    (durationMs - 3_000L).coerceAtLeast(RESUME_MIN_POS_MS + 1L)
                )
                if (posMs >= completionThreshold) return 0L
            }
            return posMs
        }

        internal fun resolveEffectiveVideoResumePosition(
            savedPosMs: Long,
            durationMs: Long,
            rememberLastPosition: Boolean
        ): Long {
            if (!rememberLastPosition) return 0L
            if (savedPosMs <= RESUME_MIN_POS_MS) return 0L
            if (durationMs > 0L) {
                val completionThreshold = minOf(
                    (durationMs * RESUME_COMPLETION_FRACTION).toLong(),
                    (durationMs - 3_000L).coerceAtLeast(RESUME_MIN_POS_MS + 1L)
                )
                if (savedPosMs >= completionThreshold) return 0L
                if (durationMs > 500L) return savedPosMs.coerceAtMost(durationMs - 500L)
            }
            return savedPosMs
        }

        internal fun inferSubtitleMimeType(fileNameOrUri: String, contentResolverMime: String? = null): String {
            val lower = fileNameOrUri.substringBefore('?').lowercase(Locale.US)
            return when {
                lower.endsWith(".srt") -> MimeTypes.APPLICATION_SUBRIP
                lower.endsWith(".vtt") -> MimeTypes.TEXT_VTT
                lower.endsWith(".ssa") || lower.endsWith(".ass") -> MimeTypes.TEXT_SSA
                lower.endsWith(".ttml") || lower.endsWith(".dfxp") || lower.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
                contentResolverMime == "text/vtt" -> MimeTypes.TEXT_VTT
                contentResolverMime == "application/x-subrip" -> MimeTypes.APPLICATION_SUBRIP
                contentResolverMime == "application/ttml+xml" -> MimeTypes.APPLICATION_TTML
                contentResolverMime == "text/x-ssa" || contentResolverMime == "text/x-ass" -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun ensurePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(dspProcessor))
                    .build()
            }
        }
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 500, 1_500)
            .setBackBuffer(10_000, /* retainBackBufferFromKeyframe = */ true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
            .setTsExtractorTimestampSearchBytes(1500 * TsExtractor.TS_PACKET_SIZE)
        val mediaSourceFactory = DefaultMediaSourceFactory(context, extractorsFactory)
        return ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(videoAudioAttributes, !cachedAllowSimultaneous)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build().also { player ->
                player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                player.videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                player.videoChangeFrameRateStrategy = C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS
                player.skipSilenceEnabled = cachedSkipSilence
                player.addListener(object : Player.Listener {
                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        currentVideoAudioSessionId = audioSessionId
                        if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                            audioEffectsController?.attachToAudioSession(audioSessionId)
                        }
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.value = _state.value.copy(isPlaying = isPlaying)
                        if (isPlaying) {
                            consecutiveErrorCount = 0
                            _playbackError.value = null
                            if (!cachedAllowSimultaneous) {
                                onBeforeVideoPlay?.invoke()
                            }
                            if (currentVideoAudioSessionId != C.AUDIO_SESSION_ID_UNSET && currentVideoAudioSessionId != 0) {
                                audioEffectsController?.attachToAudioSession(currentVideoAudioSessionId)
                            }
                            startTicker()
                        } else {
                            stopTicker()
                            syncProgress(player)
                            flushActiveVideoProgress(forceDb = true)
                        }
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        flushActiveVideoProgress(forceDb = true)
                        if (!cachedAutoPlayNextVideo &&
                            reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                            _state.value.repeatMode == RepeatMode.OFF
                        ) {
                            player.pause()
                        }
                        val idx = player.currentMediaItemIndex
                        val list = _state.value.queue
                        val current = list.getOrNull(idx)
                        _subtitleCues.value = emptyList()
                        _audioTracks.value = emptyList()
                        _subtitleTracks.value = emptyList()
                        _hasMeasuredVideoAspectRatio.value = false
                        if (current != null) {
                            activeTrackedUri = current.contentUri
                            activeTrackedDurationMs = current.durationMs.coerceAtLeast(
                                player.duration.coerceAtLeast(0L)
                            )
                            activeTrackedPosMs = player.currentPosition.coerceAtLeast(0L)
                            _state.value = _state.value.copy(
                                currentVideo = current,
                                currentIndex = idx
                            )
                            _positionState.value = VideoPositionState(
                                positionMs = activeTrackedPosMs,
                                durationMs = activeTrackedDurationMs
                            )
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            consecutiveErrorCount = 0
                            _playbackError.value = null
                        }
                        syncProgress(player)
                        if (playbackState == Player.STATE_ENDED) {
                            val total = _positionState.value.durationMs
                            flushActiveVideoProgress(forceDb = true, overridePosMs = total)
                        }
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        val measured = computeVideoAspectRatio(
                            width = videoSize.width,
                            height = videoSize.height,
                            pixelWidthHeightRatio = videoSize.pixelWidthHeightRatio,
                            unappliedRotationDegrees = videoSize.unappliedRotationDegrees
                        )
                        if (measured != null) {
                            _videoAspectRatio.value = measured
                            _hasMeasuredVideoAspectRatio.value = true
                        }
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        updateTrackLists(tracks)
                    }

                    override fun onCues(cueGroup: CueGroup) {
                        _subtitleCues.value = cueGroup.cues.toList()
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val curState = _state.value
                        val currentVideo = curState.currentVideo
                        MikaLogManager.log(
                            "VideoPlayback",
                            "Video playback error for ${currentVideo?.title ?: currentVideo?.contentUri ?: "unknown"} (${error.errorCodeName})",
                            error
                        )
                        stopTicker()
                        flushActiveVideoProgress(forceDb = true)

                        val detail = error.localizedMessage?.takeIf { it.isNotBlank() } ?: error.errorCodeName
                        val userMsg = if (currentVideo != null) {
                            "Cannot play \"${currentVideo.title}\": $detail"
                        } else {
                            "Playback failed: $detail"
                        }
                        _playbackError.value = userMsg
                        _state.value = curState.copy(isPlaying = false)

                        val queueSize = curState.queue.size.coerceAtLeast(1)
                        consecutiveErrorCount += 1
                        if (player.hasNextMediaItem() && consecutiveErrorCount < queueSize) {
                            player.seekToNextMediaItem()
                            player.prepare()
                            player.play()
                        }
                    }
                })
                when (val target = attachedVideoOutput) {
                    is SurfaceView -> player.setVideoSurfaceView(target)
                    is TextureView -> player.setVideoTextureView(target)
                }
                player.pauseAtEndOfMediaItems = (!cachedAutoPlayNextVideo && _state.value.repeatMode == RepeatMode.OFF)
                exoPlayer = player
            }
    }

    private fun updateTrackLists(tracks: Tracks) {
        val audio = ArrayList<VideoTrackOption>()
        val subs = ArrayList<VideoTrackOption>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val fmt = group.getTrackFormat(i)
                        val langName = fmt.language?.let { code ->
                            Locale.forLanguageTag(code).displayLanguage.takeIf { it.isNotBlank() } ?: code
                        }
                        val baseLabel = fmt.label?.takeIf { it.isNotBlank() }
                            ?: langName
                            ?: "Audio ${audio.size + 1}"
                        val channelTag = when (fmt.channelCount) {
                            1 -> "Mono"
                            2 -> "Stereo"
                            6 -> "5.1"
                            8 -> "7.1"
                            in 3..32 -> "${fmt.channelCount}ch"
                            else -> null
                        }
                        val fullLabel = listOfNotNull(baseLabel, channelTag).joinToString(" • ")
                        audio.add(
                            VideoTrackOption(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = fullLabel,
                                language = langName,
                                channelCount = fmt.channelCount.coerceAtLeast(0),
                                isSelected = group.isTrackSelected(i)
                            )
                        )
                    }
                }

                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val fmt = group.getTrackFormat(i)
                        val langName = fmt.language?.let { code ->
                            Locale.forLanguageTag(code).displayLanguage.takeIf { it.isNotBlank() } ?: code
                        }
                        val baseLabel = fmt.label?.takeIf { it.isNotBlank() }
                            ?: langName
                            ?: "Subtitle ${subs.size + 1}"
                        subs.add(
                            VideoTrackOption(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = baseLabel,
                                language = langName,
                                isSelected = group.isTrackSelected(i)
                            )
                        )
                    }
                }
            }
        }
        _audioTracks.value = audio
        _subtitleTracks.value = subs
    }

    fun selectAudioTrack(option: VideoTrackOption) {
        val player = exoPlayer ?: return
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        if (group.type != C.TRACK_TYPE_AUDIO) return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun selectSubtitleTrack(option: VideoTrackOption?) {
        val player = exoPlayer ?: return
        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            _subtitleCues.value = emptyList()
        } else {
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            if (group.type != C.TRACK_TYPE_TEXT) return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        player.trackSelectionParameters = builder.build()
    }

    fun loadExternalSubtitle(uri: Uri) {
        val player = exoPlayer ?: return
        val currentIdx = player.currentMediaItemIndex
        val currentItem = player.currentMediaItem ?: return
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val displayName = resolveSubtitleDisplayName(uri)
        val resolverMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        val mime = inferSubtitleMimeType(displayName ?: uri.toString(), resolverMime)
        val subConfig = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mime)
            .setLanguage("und")
            .setLabel(displayName ?: "External subtitle")
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()

        val existingSubs = currentItem.localConfiguration?.subtitleConfigurations.orEmpty()
        val updatedSubs = existingSubs.filterNot { it.uri == uri } + subConfig
        val updatedItem = currentItem.buildUpon()
            .setSubtitleConfigurations(updatedSubs)
            .build()

        val resumePos = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.isPlaying
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        player.replaceMediaItem(currentIdx, updatedItem)
        player.seekTo(currentIdx, resumePos)
        if (wasPlaying) {
            player.play()
        }
    }

    private fun resolveSubtitleDisplayName(uri: Uri): String? {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            return cursor.getString(idx)?.takeIf { it.isNotBlank() }
                        }
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    }

    fun attachedSurfaceCount(): Int = if (attachedVideoOutput != null) 1 else 0

    fun logAttachedSurfaceCount(event: String) {
        val out = attachedVideoOutput
        val desc = out?.let { "${it.javaClass.simpleName}@${System.identityHashCode(it)}" } ?: "none"
        val msg = "$event | attachedSurfaces=${attachedSurfaceCount()} | surface=$desc"
        Log.d("VideoSurface", msg)
        MikaLogManager.log("VideoSurface", msg)
    }

    private fun clearPreviousSurfaceLocked(player: ExoPlayer?) {
        val prev = attachedVideoOutput ?: return
        when (prev) {
            is SurfaceView -> player?.clearVideoSurfaceView(prev)
            is TextureView -> player?.clearVideoTextureView(prev)
        }
        player?.clearVideoSurface()
        attachedVideoOutput = null
    }

    fun clearCurrentSurface(reason: String) {
        if (attachedVideoOutput == null) return
        clearPreviousSurfaceLocked(exoPlayer)
        logAttachedSurfaceCount("clearCurrentSurface:$reason")
    }

    fun attachSurfaceView(surfaceView: SurfaceView) {
        if (attachedVideoOutput === surfaceView) return
        val player = exoPlayer
        clearPreviousSurfaceLocked(player)
        attachedVideoOutput = surfaceView
        player?.setVideoSurfaceView(surfaceView)
        logAttachedSurfaceCount("attachSurfaceView")
    }

    fun detachSurfaceView(surfaceView: SurfaceView) {
        if (attachedVideoOutput !== surfaceView) return
        exoPlayer?.clearVideoSurfaceView(surfaceView)
        exoPlayer?.clearVideoSurface()
        attachedVideoOutput = null
        logAttachedSurfaceCount("detachSurfaceView")
    }

    fun attachTextureView(textureView: TextureView) {
        if (attachedVideoOutput === textureView) return
        val player = exoPlayer
        clearPreviousSurfaceLocked(player)
        attachedVideoOutput = textureView
        player?.setVideoTextureView(textureView)
        logAttachedSurfaceCount("attachTextureView")
    }

    fun detachTextureView(textureView: TextureView) {
        if (attachedVideoOutput !== textureView) return
        exoPlayer?.clearVideoTextureView(textureView)
        exoPlayer?.clearVideoSurface()
        attachedVideoOutput = null
        logAttachedSurfaceCount("detachTextureView")
    }

    fun setUiVisibilityState(visible: Boolean, inPipMode: Boolean) {
        val prevIntervalIsPip = isInSystemPip
        isUiVisible = visible
        isInSystemPip = inPipMode
        val player = exoPlayer
        if (!visible || player == null || !player.isPlaying) {
            if (!visible) stopTicker()
            return
        }
        if (prevIntervalIsPip != inPipMode && positionTickerJob?.isActive == true) {
            stopTicker()
        }
        syncProgress(player)
        startTicker()
    }

    fun playVideo(
        video: VideoItem,
        queue: List<VideoItem> = listOf(video),
        openFullScreen: Boolean = true,
        startPositionMs: Long? = null,
        isolated: Boolean = false,
        autoPlay: Boolean = true
    ) {
        pendingPlayJob?.cancel()
        val requestToken = ++playRequestToken
        flushActiveVideoProgress(forceDb = true)
        _playbackError.value = null
        _resumedBanner.value = null
        consecutiveErrorCount = 0

        val list = if (queue.isEmpty()) listOf(video) else queue
        val startIndex = list.indexOfFirst { it.id == video.id || it.contentUri == video.contentUri }
            .coerceAtLeast(0)

        if (startPositionMs != null || repository == null || !cachedRememberLastPosition || isolated) {
            startPlaybackInternal(
                video = video,
                list = list,
                startIndex = startIndex,
                openFullScreen = openFullScreen,
                startPosMs = (startPositionMs ?: 0L).coerceAtLeast(0L),
                isolated = isolated,
                showResumeBanner = false,
                autoPlay = autoPlay
            )
            return
        }

        val repo = repository
        pendingPlayJob = scope.launch {
            val savedRaw = withContext(Dispatchers.IO) {
                repo.getVideoPlaybackPosition(video.contentUri)
            }
            if (requestToken != playRequestToken) return@launch
            val effectiveStart = resolveEffectiveVideoResumePosition(
                savedPosMs = savedRaw,
                durationMs = video.durationMs,
                rememberLastPosition = cachedRememberLastPosition
            )
            startPlaybackInternal(
                video = video,
                list = list,
                startIndex = startIndex,
                openFullScreen = openFullScreen,
                startPosMs = effectiveStart,
                isolated = isolated,
                showResumeBanner = effectiveStart > 0L,
                autoPlay = autoPlay
            )
        }
    }

    private fun startPlaybackInternal(
        video: VideoItem,
        list: List<VideoItem>,
        startIndex: Int,
        openFullScreen: Boolean,
        startPosMs: Long,
        isolated: Boolean,
        showResumeBanner: Boolean,
        autoPlay: Boolean
    ) {
        val player = ensurePlayer()
        val existingQueueUris = _state.value.queue.map { it.contentUri }
        val newQueueUris = list.map { it.contentUri }
        val canReuseQueue = existingQueueUris == newQueueUris &&
            player.mediaItemCount == list.size &&
            player.playbackState != Player.STATE_IDLE
        val safeStartPos = startPosMs.coerceAtLeast(0L)

        _hasMeasuredVideoAspectRatio.value = false
        _subtitleCues.value = emptyList()
        _audioTracks.value = emptyList()
        _subtitleTracks.value = emptyList()

        activeTrackedUri = video.contentUri
        activeTrackedDurationMs = video.durationMs.coerceAtLeast(0L)
        activeTrackedPosMs = safeStartPos

        _positionState.value = VideoPositionState(
            positionMs = safeStartPos,
            durationMs = video.durationMs.coerceAtLeast(0L)
        )
        _state.value = _state.value.copy(
            currentVideo = video,
            queue = list,
            currentIndex = startIndex,
            isFullScreenOpen = openFullScreen,
            isControlsLocked = false,
            isIsolatedQueue = isolated,
            isPlaying = autoPlay
        )
        if (showResumeBanner && safeStartPos > RESUME_MIN_POS_MS) {
            _resumedBanner.value = ResumedVideoBanner(
                videoUri = video.contentUri,
                positionMs = safeStartPos,
                eventId = System.nanoTime()
            )
        }

        val activeSpeed = if (isTemporarySpeedActive) _state.value.playbackSpeed else cachedSpeed
        val activePitch = resolveEffectivePitch(cachedSoundControl, activeSpeed)
        player.playbackParameters = PlaybackParameters(activeSpeed, activePitch)
        player.skipSilenceEnabled = cachedSkipSilence
        player.volume = if (_state.value.isMuted) 0f else (cachedSoundControl.playerVolumePct / 100f).coerceIn(0f, 1f)
        player.repeatMode = _state.value.repeatMode.toMedia3Repeat()
        player.pauseAtEndOfMediaItems = (!cachedAutoPlayNextVideo && _state.value.repeatMode == RepeatMode.OFF)
        if (canReuseQueue) {
            player.seekTo(startIndex, safeStartPos)
        } else {
            val mediaItems = list.map { MediaItem.fromUri(Uri.parse(it.contentUri)) }
            player.setMediaItems(mediaItems, startIndex, safeStartPos)
            player.prepare()
        }
        if (autoPlay) {
            onBeforeVideoPlay?.invoke()
            player.play()
        } else {
            player.pause()
        }
    }

    fun consumeResumedBanner() {
        _resumedBanner.value = null
    }

    fun clearPlaybackError() {
        _playbackError.value = null
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            _playbackError.value = null
            onBeforeVideoPlay?.invoke()
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            } else if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            player.play()
        }
    }

    fun pause() {
        flushActiveVideoProgress(forceDb = true)
        exoPlayer?.pause()
    }

    fun flushPlaybackProgress() {
        exoPlayer?.let { syncProgress(it) }
        flushActiveVideoProgress(forceDb = true)
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val rawDur = player.duration.coerceAtLeast(0L)
        val dur = if (rawDur > 0L) rawDur else _positionState.value.durationMs
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        player.seekTo(clamped)
        activeTrackedPosMs = clamped
        if (dur > 0L) activeTrackedDurationMs = dur
        _positionState.value = VideoPositionState(positionMs = clamped, durationMs = dur)
        if (player.isPlaying) {
            startTicker()
        }
        flushActiveVideoProgress(forceDb = true, overridePosMs = clamped)
    }

    fun seekRelative(deltaMs: Long) {
        val player = exoPlayer ?: return
        val duration = player.duration.coerceAtLeast(_positionState.value.durationMs).coerceAtLeast(0L)
        val target = clampSeekTarget(player.currentPosition, deltaMs, duration)
        seekTo(target)
    }

    fun skipNext() {
        val player = exoPlayer ?: return
        val list = _state.value.queue
        if (list.isEmpty()) return
        val curIdx = player.currentMediaItemIndex.takeIf { it in list.indices }
            ?: _state.value.currentIndex.coerceIn(0, list.lastIndex)
        val nextIdx = when {
            curIdx + 1 in list.indices -> curIdx + 1
            list.size > 1 && _state.value.repeatMode == RepeatMode.ALL -> 0
            else -> return
        }
        playRequestToken++
        val shouldAutoPlay = cachedAutoPlayOnNextPrevious
        flushActiveVideoProgress(forceDb = true)
        _playbackError.value = null
        consecutiveErrorCount = 0
        player.seekToDefaultPosition(nextIdx)
        if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
        }
        if (shouldAutoPlay) {
            onBeforeVideoPlay?.invoke()
            player.play()
        } else {
            player.pause()
        }
    }

    fun skipPrevious() {
        val player = exoPlayer ?: return
        val list = _state.value.queue
        val shouldAutoPlay = cachedAutoPlayOnNextPrevious
        val curIdx = if (list.isNotEmpty()) {
            player.currentMediaItemIndex.takeIf { it in list.indices }
                ?: _state.value.currentIndex.coerceIn(0, list.lastIndex)
        } else {
            -1
        }
        val prevIdx = when {
            player.currentPosition > 3000L || list.isEmpty() -> null
            curIdx - 1 in list.indices -> curIdx - 1
            list.size > 1 && _state.value.repeatMode == RepeatMode.ALL -> list.lastIndex
            else -> null
        }
        if (prevIdx == null) {
            seekTo(0L)
            if (shouldAutoPlay && !player.isPlaying) {
                onBeforeVideoPlay?.invoke()
                player.play()
            }
        } else {
            playRequestToken++
            flushActiveVideoProgress(forceDb = true)
            _playbackError.value = null
            consecutiveErrorCount = 0
            player.seekToDefaultPosition(prevIdx)
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            if (shouldAutoPlay) {
                onBeforeVideoPlay?.invoke()
                player.play()
            } else {
                player.pause()
            }
        }
    }

    fun setPlaybackSpeed(speed: Float, isTemporary: Boolean = false) {
        val safe = speed.coerceIn(0.25f, 2.5f)
        val effectivePitch = resolveEffectivePitch(cachedSoundControl, safe)
        if (isTemporary) {
            isTemporarySpeedActive = true
            exoPlayer?.playbackParameters = PlaybackParameters(safe, effectivePitch)
            _state.value = _state.value.copy(playbackSpeed = safe)
        } else {
            isTemporarySpeedActive = false
            cachedSpeed = safe
            cachedPitch = effectivePitch
            exoPlayer?.playbackParameters = PlaybackParameters(safe, effectivePitch)
            _state.value = _state.value.copy(playbackSpeed = safe)
            speedPersistJob?.cancel()
            repository?.let { repo ->
                speedPersistJob = scope.launch(Dispatchers.IO) {
                    repo.settingsDataStore.updatePlaybackSpeedAndPitch(safe, effectivePitch)
                }
            }
        }
    }

    fun releaseTemporarySpeed() {
        if (!isTemporarySpeedActive) return
        isTemporarySpeedActive = false
        val restoreSpeed = cachedSpeed.coerceIn(0.25f, 2.5f)
        val restorePitch = resolveEffectivePitch(cachedSoundControl, restoreSpeed)
        exoPlayer?.playbackParameters = PlaybackParameters(restoreSpeed, restorePitch)
        _state.value = _state.value.copy(playbackSpeed = restoreSpeed)
    }

    fun toggleMute() {
        val next = !_state.value.isMuted
        val activeVol = (cachedSoundControl.playerVolumePct / 100f).coerceIn(0f, 1f)
        exoPlayer?.volume = if (next) 0f else activeVol
        _state.value = _state.value.copy(isMuted = next)
    }

    private fun RepeatMode.toMedia3Repeat(): Int = when (this) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun applyRepeatMode(mode: RepeatMode, persist: Boolean) {
        val prev = _state.value.repeatMode
        exoPlayer?.let { player ->
            val targetRepeat = mode.toMedia3Repeat()
            if (player.repeatMode != targetRepeat) {
                player.repeatMode = targetRepeat
            }
            player.pauseAtEndOfMediaItems = (!cachedAutoPlayNextVideo && mode == RepeatMode.OFF)
        }
        if (prev != mode) {
            _state.value = _state.value.copy(repeatMode = mode)
        }
        if (persist && prev != mode) {
            repository?.let { repo ->
                scope.launch(Dispatchers.IO + NonCancellable) {
                    repo.updateRepeatMode(mode)
                }
            }
        }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        applyRepeatMode(next, persist = true)
    }

    fun setRepeatMode(mode: RepeatMode) {
        applyRepeatMode(mode, persist = true)
    }

    fun skipToIndex(index: Int) {
        val player = exoPlayer ?: return
        val list = _state.value.queue
        if (index in list.indices) {
            playRequestToken++
            flushActiveVideoProgress(forceDb = true)
            onBeforeVideoPlay?.invoke()
            _playbackError.value = null
            consecutiveErrorCount = 0
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            player.seekToDefaultPosition(index)
            player.play()
        }
    }

    fun cycleResizeMode() {
        val modes = VideoResizeMode.entries
        val next = modes[(_state.value.resizeMode.ordinal + 1) % modes.size]
        _state.value = _state.value.copy(resizeMode = next)
    }

    fun setFullScreen(open: Boolean) {
        _state.value = _state.value.copy(isFullScreenOpen = open)
    }

    fun toggleControlsLocked() {
        _state.value = _state.value.copy(isControlsLocked = !_state.value.isControlsLocked)
    }

    fun updateVideoMetadata(
        contentUri: String,
        isFavorite: Boolean? = null,
        rating: Int? = null,
        mood: String? = null
    ) {
        if (contentUri.isBlank()) return
        val cur = _state.value
        val updatedQueue = cur.queue.map { item ->
            if (item.contentUri == contentUri) {
                item.copy(
                    isFavorite = isFavorite ?: item.isFavorite,
                    rating = rating ?: item.rating,
                    mood = mood ?: item.mood
                )
            } else {
                item
            }
        }
        val updatedCur = cur.currentVideo?.let { v ->
            if (v.contentUri == contentUri) {
                v.copy(
                    isFavorite = isFavorite ?: v.isFavorite,
                    rating = rating ?: v.rating,
                    mood = mood ?: v.mood
                )
            } else {
                v
            }
        }
        if (updatedQueue != cur.queue || updatedCur != cur.currentVideo) {
            _state.value = cur.copy(
                currentVideo = updatedCur,
                queue = updatedQueue
            )
        }
    }

    fun stopAndDismiss() {
        pendingPlayJob?.cancel()
        playRequestToken++
        stopTicker()
        exoPlayer?.let { syncProgress(it) }
        flushActiveVideoProgress(forceDb = true)
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        clearCurrentSurface("stopAndDismiss")
        activeTrackedUri = null
        activeTrackedDurationMs = 0L
        activeTrackedPosMs = 0L
        _playbackError.value = null
        _resumedBanner.value = null
        _subtitleCues.value = emptyList()
        _audioTracks.value = emptyList()
        _subtitleTracks.value = emptyList()
        _hasMeasuredVideoAspectRatio.value = false
        _positionState.value = VideoPositionState()
        _state.value = VideoPlaybackUiState()
    }

    fun release() {
        pendingPlayJob?.cancel()
        speedPersistJob?.cancel()
        stopTicker()
        flushActiveVideoProgress(forceDb = true)
        audioEffectsController?.releaseEffectsForSession(currentVideoAudioSessionId)
        currentVideoAudioSessionId = C.AUDIO_SESSION_ID_UNSET
        clearPreviousSurfaceLocked(exoPlayer)
        exoPlayer?.release()
        exoPlayer = null
        logAttachedSurfaceCount("release")
    }

    private fun startTicker() {
        if (!isUiVisible) return
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive) {
                val player = exoPlayer
                if (player == null || !isUiVisible) break
                syncProgress(player)
                maybeThrottledDbPersist()
                delay(if (isInSystemPip) 500L else 50L)
            }
        }
    }

    private fun stopTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun syncProgress(player: Player) {
        val rawDur = player.duration.coerceAtLeast(0L)
        val fallbackDur = _state.value.currentVideo?.durationMs ?: 0L
        val dur = if (rawDur > 0L) rawDur else fallbackDur
        val pos = player.currentPosition.coerceAtLeast(0L)
        activeTrackedPosMs = pos
        if (dur > 0L) activeTrackedDurationMs = dur
        val curPosState = _positionState.value
        if (curPosState.positionMs != pos || curPosState.durationMs != dur) {
            _positionState.value = VideoPositionState(positionMs = pos, durationMs = dur)
        }
    }

    private fun maybeThrottledDbPersist() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastDbPersistedElapsedMs >= DB_PERSIST_THROTTLE_MS) {
            flushActiveVideoProgress(forceDb = false)
        }
    }

    private fun flushActiveVideoProgress(
        forceDb: Boolean,
        overridePosMs: Long? = null
    ) {
        val repo = repository ?: return
        if (_state.value.isIsolatedQueue) return
        val uri = activeTrackedUri ?: _state.value.currentVideo?.contentUri ?: return
        val rawPos = overridePosMs ?: exoPlayer?.let { player ->
            val currentUri = _state.value.currentVideo?.contentUri
            if (currentUri == uri) player.currentPosition.coerceAtLeast(0L) else activeTrackedPosMs
        } ?: activeTrackedPosMs
        val dur = activeTrackedDurationMs.coerceAtLeast(_state.value.currentVideo?.durationMs ?: 0L)
        val toPersist = computeVideoPositionToPersist(rawPos, dur) ?: return

        val nowElapsed = SystemClock.elapsedRealtime()
        if (!forceDb &&
            lastDbPersistedUri == uri &&
            abs(lastDbPersistedPosMs - toPersist) < 1_000L &&
            nowElapsed - lastDbPersistedElapsedMs < DB_PERSIST_THROTTLE_MS
        ) {
            return
        }
        lastDbPersistedUri = uri
        lastDbPersistedPosMs = toPersist
        lastDbPersistedElapsedMs = nowElapsed
        val playedAtMs = System.currentTimeMillis()
        scope.launch(Dispatchers.IO + NonCancellable) {
            repo.saveVideoPlaybackProgress(
                contentUri = uri,
                positionMs = toPersist,
                playedAtMs = playedAtMs
            )
        }
    }
}
