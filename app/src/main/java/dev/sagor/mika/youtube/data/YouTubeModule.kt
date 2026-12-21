package dev.sagor.mika.youtube.data

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import coil.ImageLoader
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.youtube.data.auth.EncryptedCookieJar
import dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin
import dev.sagor.mika.youtube.data.auth.InnerTubeAuthClient
import dev.sagor.mika.youtube.data.cache.CachedYouTubeRepository
import dev.sagor.mika.youtube.data.cache.ConnectivityObserver
import dev.sagor.mika.youtube.data.cache.YouTubeImageLoaderFactory
import dev.sagor.mika.youtube.data.newpipe.BotGuardPoTokenProvider
import dev.sagor.mika.youtube.data.newpipe.NewPipeDownloader
import dev.sagor.mika.youtube.data.newpipe.NewPipeInit
import dev.sagor.mika.youtube.data.newpipe.NewPipeStreamResolver
import dev.sagor.mika.youtube.data.newpipe.NewPipeYouTubeRepository
import dev.sagor.mika.youtube.data.newpipe.ResolvedStream
import java.security.MessageDigest
import dev.sagor.mika.youtube.data.storage.YouTubeFileStore
import dev.sagor.mika.youtube.data.storage.YouTubeSettingsStore
import dev.sagor.mika.youtube.data.storage.YouTubeStoragePaths
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeVideoQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class YouTubeChapter(
    val title: String,
    val startMs: Long,
    val timestampLabel: String
)

data class ActiveYouTubeSession(
    val video: Video,
    val queue: List<Video> = listOf(video),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isLiked: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val selectedQuality: YouTubeVideoQuality = YouTubeVideoQuality.AUTO,
    val isLooping: Boolean = false,
    val autoplayNext: Boolean = true,
    val sleepTimerMinutes: Int? = null,
    val sleepTimerRemainingSec: Int = 0
)

class YouTubeSessionController(
    private val repository: YouTubeRepository,
    private val appContext: Context? = null,
    private val streamResolver: NewPipeStreamResolver? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var resolveJob: Job? = null

    private val _session = MutableStateFlow<ActiveYouTubeSession?>(null)
    val session: StateFlow<ActiveYouTubeSession?> = _session.asStateFlow()

    private val _progress = MutableStateFlow(PlaybackProgressState())
    val progress: StateFlow<PlaybackProgressState> = _progress.asStateFlow()

    private val _resolvedStream = MutableStateFlow<ResolvedStream?>(null)
    val resolvedStream: StateFlow<ResolvedStream?> = _resolvedStream.asStateFlow()

    private val _isResolvingStream = MutableStateFlow(false)
    val isResolvingStream: StateFlow<Boolean> = _isResolvingStream.asStateFlow()

    private val _streamError = MutableStateFlow<String?>(null)
    val streamError: StateFlow<String?> = _streamError.asStateFlow()

    private val _playerFlow = MutableStateFlow<ExoPlayer?>(null)
    val playerFlow: StateFlow<ExoPlayer?> = _playerFlow.asStateFlow()

    var onBeforeYouTubePlay: (() -> Unit)? = null

    private var activeVideoIdForPlayer: String? = null
    private var activeQualityForPlayer: YouTubeVideoQuality? = null
    private var fallbackAttemptStage: Int = 0

    companion object {
        private const val PLAYBACK_LOG_TAG = "YouTubePlayback"
        private val CHAPTER_LINE_REGEX = Regex("""(?:^|\n)\s*(\d{1,2}:\d{2}(?::\d{2})?)\s*[-–:|]?\s*(.+)""")
        private val YOUTUBE_HTTP_HEADERS = mapOf(
            "Origin" to "https://www.youtube.com",
            "Referer" to "https://www.youtube.com/",
            "Accept" to "*/*"
        )

        fun parseDurationMs(durationText: String): Long {
            val clean = durationText.trim()
            if (clean.isEmpty() || clean.equals("LIVE", ignoreCase = true)) return 0L
            val parts = clean.split(":").mapNotNull { it.trim().toLongOrNull() }
            return when (parts.size) {
                2 -> (parts[0] * 60L + parts[1]) * 1000L
                3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
                else -> 0L
            }
        }

        fun parseChapters(description: String, totalDurationMs: Long): List<YouTubeChapter> {
            val parsed = CHAPTER_LINE_REGEX.findAll(description).mapNotNull { match ->
                val ts = match.groupValues[1].trim()
                val title = match.groupValues[2].trim()
                val ms = parseDurationMs(ts)
                if (title.isNotBlank() && (totalDurationMs <= 0L || ms < totalDurationMs)) {
                    YouTubeChapter(title = title, startMs = ms, timestampLabel = ts)
                } else null
            }.distinctBy { it.startMs }.sortedBy { it.startMs }.toList()
            return parsed
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildHttpDataSourceFactory(includeYouTubeOriginHeaders: Boolean = false): DefaultHttpDataSource.Factory =
        DefaultHttpDataSource.Factory()
            .setUserAgent(NewPipeDownloader.DEFAULT_USER_AGENT)
            .apply {
                if (includeYouTubeOriginHeaders) {
                    setDefaultRequestProperties(YOUTUBE_HTTP_HEADERS)
                } else {
                    setDefaultRequestProperties(mapOf("Accept" to "*/*"))
                }
            }
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)

    @OptIn(UnstableApi::class)
    private fun tryPlayFallbackStream(player: ExoPlayer): Boolean {
        val resolved = _resolvedStream.value ?: return false
        val resumePos = _session.value?.positionMs ?: 0L
        val nextStage = fallbackAttemptStage + 1

        // Stage 1: alternate progressive URL (clean headers)
        if (nextStage == 1 && !resolved.fallbackProgressiveUrl.isNullOrBlank() && resolved.fallbackProgressiveUrl != resolved.videoUrl) {
            fallbackAttemptStage = 1
            Log.w(PLAYBACK_LOG_TAG, "Fallback stage 1: trying alternate progressive stream for ${resolved.videoId}")
            val updated = resolved.copy(videoUrl = resolved.fallbackProgressiveUrl, audioUrl = null, isProgressive = true, isAudioOnly = false)
            _resolvedStream.value = updated
            _streamError.value = null
            val source = ProgressiveMediaSource.Factory(buildHttpDataSourceFactory(includeYouTubeOriginHeaders = false))
                .createMediaSource(MediaItem.fromUri(resolved.fallbackProgressiveUrl))
            prepareSource(player, source, resumePos)
            return true
        }

        // Stage 2: retry primary URL with Origin/Referer headers
        if (nextStage <= 2 && !resolved.videoUrl.isNullOrBlank()) {
            fallbackAttemptStage = 2
            Log.w(PLAYBACK_LOG_TAG, "Fallback stage 2: retrying with YouTube Origin/Referer headers for ${resolved.videoId}")
            val ds = buildHttpDataSourceFactory(includeYouTubeOriginHeaders = true)
            val source = if (!resolved.isProgressive && !resolved.audioUrl.isNullOrBlank()) {
                MergingMediaSource(
                    ProgressiveMediaSource.Factory(ds).createMediaSource(MediaItem.fromUri(resolved.videoUrl)),
                    ProgressiveMediaSource.Factory(ds).createMediaSource(MediaItem.fromUri(resolved.audioUrl))
                )
            } else {
                ProgressiveMediaSource.Factory(ds).createMediaSource(MediaItem.fromUri(resolved.videoUrl))
            }
            _streamError.value = null
            prepareSource(player, source, resumePos)
            return true
        }

        // Stage 3: DASH manifest if provided
        if (nextStage <= 3 && !resolved.dashManifestUrl.isNullOrBlank()) {
            fallbackAttemptStage = 3
            Log.w(PLAYBACK_LOG_TAG, "Fallback stage 3: trying DashMediaSource for ${resolved.videoId}")
            _streamError.value = null
            val source = DashMediaSource.Factory(buildHttpDataSourceFactory(includeYouTubeOriginHeaders = false))
                .createMediaSource(MediaItem.fromUri(resolved.dashManifestUrl))
            prepareSource(player, source, resumePos)
            return true
        }

        // Stage 4: audio-only fallback
        val audioUrl = resolved.fallbackAudioUrl ?: resolved.audioUrl
        if (nextStage <= 4 && !audioUrl.isNullOrBlank() && !(resolved.isAudioOnly && fallbackAttemptStage >= 4)) {
            fallbackAttemptStage = 4
            Log.w(PLAYBACK_LOG_TAG, "Fallback stage 4: falling back to audio-only stream for ${resolved.videoId}")
            val updated = resolved.copy(
                videoUrl = null,
                audioUrl = audioUrl,
                isProgressive = false,
                isAudioOnly = true,
                resolutionLabel = "Audio"
            )
            _resolvedStream.value = updated
            _streamError.value = null
            val source = ProgressiveMediaSource.Factory(buildHttpDataSourceFactory(includeYouTubeOriginHeaders = false))
                .createMediaSource(MediaItem.fromUri(audioUrl))
            prepareSource(player, source, resumePos)
            return true
        }

        return false
    }

    @OptIn(UnstableApi::class)
    private fun prepareSource(
        player: ExoPlayer,
        source: androidx.media3.exoplayer.source.MediaSource,
        resumePos: Long
    ) {
        player.setMediaSource(source)
        if (resumePos > 0L) player.seekTo(resumePos)
        player.setPlaybackSpeed(_session.value?.playbackSpeed ?: 1.0f)
        player.repeatMode = if (_session.value?.isLooping == true) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.prepare()
        player.playWhenReady = _session.value?.isPlaying == true
    }

    private fun ensurePlayer(): ExoPlayer? {
        val ctx = appContext ?: return null
        _playerFlow.value?.let { return it }
        return runCatching {
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build()
            ExoPlayer.Builder(ctx)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .build()
                .also { player ->
                    player.addListener(object : Player.Listener {
                        override fun onPlayerError(error: PlaybackException) {
                            Log.e(
                                PLAYBACK_LOG_TAG,
                                "ExoPlayer error code=${error.errorCodeName} msg=${error.message} cause=${error.cause?.javaClass?.simpleName}: ${error.cause?.message}",
                                error
                            )
                            if (tryPlayFallbackStream(player)) {
                                return
                            }
                            _streamError.value = error.localizedMessage
                                ?: "Playback failed. Tap Retry to reload the stream."
                            _session.value = _session.value?.copy(isPlaying = false)
                            stopTicker()
                        }

                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            val cur = _session.value ?: return
                            if (isPlaying && !cur.isPlaying) {
                                _session.value = cur.copy(isPlaying = true)
                                startTicker()
                            } else if (!isPlaying && cur.isPlaying && player.playbackState == Player.STATE_READY && !player.playWhenReady) {
                                _session.value = cur.copy(isPlaying = false)
                                stopTicker()
                            }
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            val cur = _session.value ?: return
                            if (playbackState == Player.STATE_READY) {
                                _streamError.value = null
                                val playerDur = player.duration.takeIf { it > 0L } ?: cur.durationMs
                                _session.value = cur.copy(durationMs = playerDur)
                                _progress.value = PlaybackProgressState(
                                    positionMs = player.currentPosition.coerceAtLeast(0L),
                                    durationMs = playerDur
                                )
                            } else if (playbackState == Player.STATE_ENDED) {
                                if (cur.isLooping) {
                                    player.seekTo(0L)
                                    player.playWhenReady = true
                                } else if (cur.autoplayNext && cur.currentIndex + 1 in cur.queue.indices) {
                                    skipNext()
                                } else {
                                    _session.value = cur.copy(isPlaying = false, positionMs = cur.durationMs)
                                    stopTicker()
                                }
                            }
                        }
                    })
                    _playerFlow.value = player
                }
        }.getOrNull()
    }

    fun activateVideo(
        video: Video,
        relatedVideos: List<Video> = emptyList(),
        resumePositionMs: Long = 0L,
        isLiked: Boolean = false,
        autoPlay: Boolean = false
    ) {
        val current = _session.value
        val fullQueue = (listOf(video) + relatedVideos.filter { it.id != video.id })
        val totalMs = parseDurationMs(video.durationText).coerceAtLeast(resumePositionMs)
        val isSameVideo = current?.video?.id == video.id
        val effectivePos = if (isSameVideo) current!!.positionMs else resumePositionMs.coerceAtLeast(0L)
        val effectivePlaying = if (isSameVideo) (current!!.isPlaying || autoPlay) else autoPlay
        val effectiveLiked = if (isSameVideo) current!!.isLiked else isLiked
        val settingsSnapshot = repository.settings.value
        val quality = current?.selectedQuality ?: settingsSnapshot.defaultQuality

        if (!isSameVideo) {
            _streamError.value = null
            _resolvedStream.value = null
            activeVideoIdForPlayer = null
            fallbackAttemptStage = 0
            _playerFlow.value?.pause()
        }

        if (effectivePlaying) {
            onBeforeYouTubePlay?.invoke()
        }

        _session.value = ActiveYouTubeSession(
            video = video,
            queue = fullQueue,
            currentIndex = 0,
            isPlaying = effectivePlaying,
            positionMs = effectivePos,
            durationMs = totalMs,
            isLiked = effectiveLiked,
            playbackSpeed = current?.playbackSpeed ?: 1.0f,
            selectedQuality = quality,
            isLooping = current?.isLooping ?: false,
            autoplayNext = current?.autoplayNext ?: settingsSnapshot.autoplayNext,
            sleepTimerMinutes = current?.sleepTimerMinutes,
            sleepTimerRemainingSec = current?.sleepTimerRemainingSec ?: 0
        )
        _progress.value = PlaybackProgressState(positionMs = effectivePos, durationMs = totalMs)
        if (effectivePlaying) {
            startStreamAndPlay(video.id, quality, effectivePos)
            startTicker()
        } else {
            stopTicker()
        }
    }

    @OptIn(UnstableApi::class)
    private fun startStreamAndPlay(
        videoId: String,
        quality: YouTubeVideoQuality,
        startPositionMs: Long
    ) {
        val resolver = streamResolver ?: return
        val existingPlayer = _playerFlow.value
        if (existingPlayer != null &&
            activeVideoIdForPlayer == videoId &&
            activeQualityForPlayer == quality &&
            _resolvedStream.value?.isPlayable == true &&
            _streamError.value == null
        ) {
            existingPlayer.setPlaybackSpeed(_session.value?.playbackSpeed ?: 1.0f)
            existingPlayer.repeatMode = if (_session.value?.isLooping == true) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            existingPlayer.playWhenReady = true
            return
        }

        resolveJob?.cancel()
        fallbackAttemptStage = 0
        _isResolvingStream.value = true
        _streamError.value = null
        resolveJob = scope.launch {
            try {
                val resolved = resolver.resolvePlayableStream(
                    videoId = videoId,
                    preferredQuality = quality,
                    audioOnly = false
                )
                if (_session.value?.video?.id != videoId) return@launch
                _resolvedStream.value = resolved
                _isResolvingStream.value = false

                val player = ensurePlayer()
                if (player != null) {
                    val dataSourceFactory = buildHttpDataSourceFactory()

                    val mediaSource = when {
                        !resolved.isProgressive && !resolved.videoUrl.isNullOrBlank() && !resolved.audioUrl.isNullOrBlank() -> {
                            val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                                .createMediaSource(MediaItem.fromUri(resolved.videoUrl))
                            val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                                .createMediaSource(MediaItem.fromUri(resolved.audioUrl))
                            MergingMediaSource(videoSource, audioSource)
                        }
                        !resolved.videoUrl.isNullOrBlank() -> {
                            ProgressiveMediaSource.Factory(dataSourceFactory)
                                .createMediaSource(MediaItem.fromUri(resolved.videoUrl))
                        }
                        !resolved.audioUrl.isNullOrBlank() -> {
                            ProgressiveMediaSource.Factory(dataSourceFactory)
                                .createMediaSource(MediaItem.fromUri(resolved.audioUrl))
                        }
                        else -> throw java.io.IOException("No playable stream URL returned.")
                    }

                    activeVideoIdForPlayer = videoId
                    activeQualityForPlayer = quality
                    player.setMediaSource(mediaSource)
                    if (startPositionMs > 0L) player.seekTo(startPositionMs)
                    player.setPlaybackSpeed(_session.value?.playbackSpeed ?: 1.0f)
                    player.repeatMode = if (_session.value?.isLooping == true) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                    player.prepare()
                    player.playWhenReady = _session.value?.isPlaying == true
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e(PLAYBACK_LOG_TAG, "Stream resolution failed for $videoId: ${t.javaClass.simpleName}: ${t.message}", t)
                if (_session.value?.video?.id != videoId) return@launch
                _isResolvingStream.value = false
                _streamError.value = t.message?.takeIf { it.isNotBlank() }
                    ?: "Could not start playback. Tap Retry."
                _session.value = _session.value?.copy(isPlaying = false)
                stopTicker()
            }
        }
    }

    fun updateLike(videoId: String, isLiked: Boolean) {
        val cur = _session.value ?: return
        if (cur.video.id == videoId) {
            _session.value = cur.copy(isLiked = isLiked)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        val cur = _session.value ?: return
        _session.value = cur.copy(playbackSpeed = clamped)
        _playerFlow.value?.setPlaybackSpeed(clamped)
    }

    fun setSelectedQuality(quality: YouTubeVideoQuality) {
        val cur = _session.value ?: return
        if (cur.selectedQuality == quality) return
        _session.value = cur.copy(selectedQuality = quality)
        if (cur.isPlaying && streamResolver != null) {
            activeQualityForPlayer = null
            startStreamAndPlay(cur.video.id, quality, cur.positionMs)
        }
    }

    fun toggleLooping() {
        val cur = _session.value ?: return
        val next = !cur.isLooping
        _session.value = cur.copy(isLooping = next)
        _playerFlow.value?.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    fun setAutoplayNext(enabled: Boolean) {
        val cur = _session.value ?: return
        _session.value = cur.copy(autoplayNext = enabled)
    }

    fun setSleepTimer(minutes: Int?) {
        val cur = _session.value ?: return
        _session.value = cur.copy(
            sleepTimerMinutes = minutes,
            sleepTimerRemainingSec = (minutes ?: 0) * 60
        )
    }

    fun togglePlayPause() {
        val cur = _session.value ?: return
        val nextPlaying = !cur.isPlaying
        if (nextPlaying) {
            onBeforeYouTubePlay?.invoke()
        }
        val restartPos = if (nextPlaying && cur.durationMs > 0L && cur.positionMs >= cur.durationMs) 0L else cur.positionMs
        _session.value = cur.copy(isPlaying = nextPlaying, positionMs = restartPos)
        _progress.value = PlaybackProgressState(positionMs = restartPos, durationMs = cur.durationMs)
        if (nextPlaying) {
            startStreamAndPlay(cur.video.id, cur.selectedQuality, restartPos)
            startTicker()
        } else {
            _playerFlow.value?.pause()
            stopTicker()
            repository.updateResumePosition(cur.video.id, restartPos)
        }
    }

    fun pause() {
        val cur = _session.value ?: return
        if (!cur.isPlaying) return
        _playerFlow.value?.pause()
        stopTicker()
        _session.value = cur.copy(isPlaying = false)
        repository.updateResumePosition(cur.video.id, cur.positionMs)
    }

    fun seekTo(positionMs: Long) {
        val cur = _session.value ?: return
        val clamped = if (cur.durationMs > 0L) positionMs.coerceIn(0L, cur.durationMs) else positionMs.coerceAtLeast(0L)
        _session.value = cur.copy(positionMs = clamped)
        _progress.value = PlaybackProgressState(positionMs = clamped, durationMs = cur.durationMs)
        _playerFlow.value?.seekTo(clamped)
        repository.updateResumePosition(cur.video.id, clamped)
    }

    fun skipNext() {
        val cur = _session.value ?: return
        val nextIdx = cur.currentIndex + 1
        if (nextIdx in cur.queue.indices) {
            val nextVideo = cur.queue[nextIdx]
            val dur = parseDurationMs(nextVideo.durationText)
            _streamError.value = null
            _resolvedStream.value = null
            activeVideoIdForPlayer = null
            if (cur.isPlaying) onBeforeYouTubePlay?.invoke()
            _session.value = cur.copy(
                video = nextVideo,
                currentIndex = nextIdx,
                positionMs = 0L,
                durationMs = dur
            )
            _progress.value = PlaybackProgressState(positionMs = 0L, durationMs = dur)
            if (cur.isPlaying) {
                startStreamAndPlay(nextVideo.id, cur.selectedQuality, 0L)
            }
            scope.launch { repository.recordWatch(nextVideo, 0L) }
        }
    }

    fun skipPrevious() {
        val cur = _session.value ?: return
        if (cur.positionMs > 3_000L || cur.currentIndex <= 0) {
            seekTo(0L)
            return
        }
        val prevIdx = cur.currentIndex - 1
        val prevVideo = cur.queue[prevIdx]
        val dur = parseDurationMs(prevVideo.durationText)
        _streamError.value = null
        _resolvedStream.value = null
        activeVideoIdForPlayer = null
        if (cur.isPlaying) onBeforeYouTubePlay?.invoke()
        _session.value = cur.copy(
            video = prevVideo,
            currentIndex = prevIdx,
            positionMs = 0L,
            durationMs = dur
        )
        _progress.value = PlaybackProgressState(positionMs = 0L, durationMs = dur)
        if (cur.isPlaying) {
            startStreamAndPlay(prevVideo.id, cur.selectedQuality, 0L)
        }
    }

    fun retryPlayback() {
        val cur = _session.value ?: return
        _streamError.value = null
        activeVideoIdForPlayer = null
        _session.value = cur.copy(isPlaying = true)
        onBeforeYouTubePlay?.invoke()
        startStreamAndPlay(cur.video.id, cur.selectedQuality, cur.positionMs)
        startTicker()
    }

    fun dismiss() {
        resolveJob?.cancel()
        stopTicker()
        _playerFlow.value?.pause()
        _playerFlow.value?.stop()
        _session.value?.let { cur ->
            repository.updateResumePosition(cur.video.id, cur.positionMs)
        }
        _session.value = null
        _resolvedStream.value = null
        _streamError.value = null
        _isResolvingStream.value = false
        activeVideoIdForPlayer = null
        _progress.value = PlaybackProgressState()
    }

    fun release() {
        dismiss()
        _playerFlow.value?.release()
        _playerFlow.value = null
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            var persistAccumulatorMs = 0L
            var sleepTickFlip = false
            while (isActive) {
                delay(500L)
                val cur = _session.value ?: break
                if (!cur.isPlaying) break

                val player = _playerFlow.value
                val usingRealPlayer = player != null && activeVideoIdForPlayer == cur.video.id && _resolvedStream.value != null
                val nextPos = if (usingRealPlayer) {
                    player!!.currentPosition.coerceAtLeast(0L)
                } else if (streamResolver != null && _isResolvingStream.value) {
                    cur.positionMs
                } else {
                    val stepMs = (500L * cur.playbackSpeed).toLong().coerceAtLeast(100L)
                    val rawNext = cur.positionMs + stepMs
                    if (cur.durationMs > 0L) rawNext.coerceAtMost(cur.durationMs) else rawNext
                }
                val durMs = if (usingRealPlayer && player!!.duration > 0L) player.duration else cur.durationMs
                val reachedEnd = !usingRealPlayer && durMs > 0L && nextPos >= durMs

                var nextSleepSec = cur.sleepTimerRemainingSec
                var nextSleepMins = cur.sleepTimerMinutes
                var sleepTriggeredPause = false
                if (nextSleepMins != null) {
                    sleepTickFlip = !sleepTickFlip
                    if (sleepTickFlip) {
                        nextSleepSec = (nextSleepSec - 1).coerceAtLeast(0)
                        if (nextSleepSec == 0) {
                            nextSleepMins = null
                            sleepTriggeredPause = true
                        }
                    }
                }

                if (sleepTriggeredPause) {
                    player?.pause()
                    _session.value = cur.copy(
                        positionMs = nextPos,
                        durationMs = durMs,
                        isPlaying = false,
                        sleepTimerMinutes = null,
                        sleepTimerRemainingSec = 0
                    )
                    _progress.value = PlaybackProgressState(positionMs = nextPos, durationMs = durMs)
                    repository.updateResumePosition(cur.video.id, nextPos)
                    break
                }

                if (reachedEnd && cur.isLooping) {
                    _session.value = cur.copy(
                        positionMs = 0L,
                        isPlaying = true,
                        sleepTimerMinutes = nextSleepMins,
                        sleepTimerRemainingSec = nextSleepSec
                    )
                    _progress.value = PlaybackProgressState(positionMs = 0L, durationMs = durMs)
                    repository.updateResumePosition(cur.video.id, 0L)
                    continue
                }

                if (reachedEnd && cur.autoplayNext && cur.currentIndex + 1 in cur.queue.indices) {
                    repository.updateResumePosition(cur.video.id, nextPos)
                    skipNext()
                    continue
                }

                _session.value = cur.copy(
                    positionMs = nextPos,
                    durationMs = durMs,
                    isPlaying = !reachedEnd,
                    sleepTimerMinutes = nextSleepMins,
                    sleepTimerRemainingSec = nextSleepSec
                )
                _progress.value = PlaybackProgressState(positionMs = nextPos, durationMs = durMs)
                persistAccumulatorMs += 500L
                if (reachedEnd || persistAccumulatorMs >= 3000L) {
                    persistAccumulatorMs = 0L
                    repository.updateResumePosition(cur.video.id, nextPos)
                }
                if (reachedEnd) break
            }
            tickerJob = null
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }
}

/**
 * Single wiring entry point for the YouTube feature.
 *
 * Uses **NewPipeExtractor** ([NewPipeYouTubeRepository] + [NewPipeStreamResolver]) for anonymous
 * public YouTube metadata, search, channels, playlists, and playable audio/video streams, with
 * an optional separate WebView cookie-session auth layer ([GoogleSessionWebViewLogin] +
 * [InnerTubeAuthClient]) for signed-in YouTube account features.
 */
class YouTubeModule(context: Context) {
    private val appContext = context.applicationContext

    val storagePaths = YouTubeStoragePaths(appContext)
    val settingsStore = YouTubeSettingsStore(storagePaths)
    val fileStore = YouTubeFileStore(storagePaths)
    val connectivityObserver = ConnectivityObserver(appContext, settingsStore)

    private val httpClient = NewPipeDownloader.defaultOkHttpClient()
    val cookieJar = EncryptedCookieJar(appContext)
    val sessionLogin = GoogleSessionWebViewLogin(cookieJar)
    private val innerTubeAuth = InnerTubeAuthClient(httpClient, cookieJar)

    val poTokenProvider = BotGuardPoTokenProvider(
        context = appContext,
        httpClient = httpClient,
        sessionIdentifierProvider = {
            if (sessionLogin.hasActiveSession()) {
                val sapisid = cookieJar.getSapisid()
                if (!sapisid.isNullOrBlank()) {
                    // Derive a non-reversible session-binding ID without exposing raw cookies.
                    val digest = MessageDigest.getInstance("SHA-256")
                        .digest(sapisid.toByteArray(Charsets.UTF_8))
                    digest.joinToString("") { "%02x".format(it) }.take(32)
                } else null
            } else null
        }
    )

    init {
        NewPipeInit.ensureInitialized(httpClient)
        NewPipeInit.setPoTokenProvider(poTokenProvider)
    }

    val streamResolver = NewPipeStreamResolver(
        poTokenInvalidator = { reason -> poTokenProvider.invalidate(reason) },
        lastPoTokenFailure = { poTokenProvider.lastFailure }
    )

    private val remoteSource: YouTubeRepository = NewPipeYouTubeRepository(
        sessionLogin = sessionLogin,
        authClient = innerTubeAuth
    )

    val repository: YouTubeRepository = CachedYouTubeRepository(
        source = remoteSource,
        fileStore = fileStore,
        settingsStore = settingsStore,
        connectivityObserver = connectivityObserver
    )

    val sessionController = YouTubeSessionController(
        repository = repository,
        appContext = appContext,
        streamResolver = streamResolver
    )

    val imageLoader: ImageLoader by lazy {
        YouTubeImageLoaderFactory.build(
            context = appContext,
            paths = storagePaths,
            fileStore = fileStore,
            settingsStore = settingsStore,
            connectivityObserver = connectivityObserver
        )
    }
}
