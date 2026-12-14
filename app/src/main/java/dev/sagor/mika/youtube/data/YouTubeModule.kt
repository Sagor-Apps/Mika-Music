package dev.sagor.mika.youtube.data

import android.content.Context
import coil.ImageLoader
import com.example.BuildConfig
import dev.sagor.mika.youtube.data.cache.CachedYouTubeRepository
import dev.sagor.mika.youtube.data.cache.ConnectivityObserver
import dev.sagor.mika.youtube.data.cache.YouTubeImageLoaderFactory
import dev.sagor.mika.youtube.data.remote.RealYouTubeRepository
import dev.sagor.mika.youtube.data.remote.YouTubeApiClient
import dev.sagor.mika.youtube.data.storage.YouTubeFileStore
import dev.sagor.mika.youtube.data.storage.YouTubeSettingsStore
import dev.sagor.mika.youtube.data.storage.YouTubeStoragePaths

import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.youtube.model.Video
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

data class ActiveYouTubeSession(
    val video: Video,
    val queue: List<Video> = listOf(video),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isLiked: Boolean = false
)

class YouTubeSessionController(
    private val repository: YouTubeRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    private val _session = MutableStateFlow<ActiveYouTubeSession?>(null)
    val session: StateFlow<ActiveYouTubeSession?> = _session.asStateFlow()

    private val _progress = MutableStateFlow(PlaybackProgressState())
    val progress: StateFlow<PlaybackProgressState> = _progress.asStateFlow()

    var onBeforeYouTubePlay: (() -> Unit)? = null

    companion object {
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
            isLiked = effectiveLiked
        )
        _progress.value = PlaybackProgressState(positionMs = effectivePos, durationMs = totalMs)
        if (effectivePlaying) startTicker() else stopTicker()
    }

    fun updateLike(videoId: String, isLiked: Boolean) {
        val cur = _session.value ?: return
        if (cur.video.id == videoId) {
            _session.value = cur.copy(isLiked = isLiked)
        }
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
            startTicker()
        } else {
            stopTicker()
            repository.updateResumePosition(cur.video.id, restartPos)
        }
    }

    fun pause() {
        val cur = _session.value ?: return
        if (!cur.isPlaying) return
        stopTicker()
        _session.value = cur.copy(isPlaying = false)
        repository.updateResumePosition(cur.video.id, cur.positionMs)
    }

    fun seekTo(positionMs: Long) {
        val cur = _session.value ?: return
        val clamped = if (cur.durationMs > 0L) positionMs.coerceIn(0L, cur.durationMs) else positionMs.coerceAtLeast(0L)
        _session.value = cur.copy(positionMs = clamped)
        _progress.value = PlaybackProgressState(positionMs = clamped, durationMs = cur.durationMs)
        repository.updateResumePosition(cur.video.id, clamped)
    }

    fun skipNext() {
        val cur = _session.value ?: return
        val nextIdx = cur.currentIndex + 1
        if (nextIdx in cur.queue.indices) {
            val nextVideo = cur.queue[nextIdx]
            val dur = parseDurationMs(nextVideo.durationText)
            if (cur.isPlaying) onBeforeYouTubePlay?.invoke()
            _session.value = cur.copy(
                video = nextVideo,
                currentIndex = nextIdx,
                positionMs = 0L,
                durationMs = dur
            )
            _progress.value = PlaybackProgressState(positionMs = 0L, durationMs = dur)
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
        if (cur.isPlaying) onBeforeYouTubePlay?.invoke()
        _session.value = cur.copy(
            video = prevVideo,
            currentIndex = prevIdx,
            positionMs = 0L,
            durationMs = dur
        )
        _progress.value = PlaybackProgressState(positionMs = 0L, durationMs = dur)
    }

    fun dismiss() {
        stopTicker()
        _session.value?.let { cur ->
            repository.updateResumePosition(cur.video.id, cur.positionMs)
        }
        _session.value = null
        _progress.value = PlaybackProgressState()
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            var persistAccumulatorMs = 0L
            while (isActive) {
                delay(500L)
                val cur = _session.value ?: break
                if (!cur.isPlaying) break
                val rawNext = cur.positionMs + 500L
                val nextPos = if (cur.durationMs > 0L) rawNext.coerceAtMost(cur.durationMs) else rawNext
                val reachedEnd = cur.durationMs > 0L && nextPos >= cur.durationMs
                _session.value = cur.copy(
                    positionMs = nextPos,
                    isPlaying = !reachedEnd
                )
                _progress.value = PlaybackProgressState(positionMs = nextPos, durationMs = cur.durationMs)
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
 * Data source selection:
 * - When the build contains a YouTube API key (`YOUTUBE_API_KEY` secret), [RealYouTubeRepository] serves
 *   real public YouTube data (feed, search, videos, channels, playlists). Parts that need a Google login
 *   (subscriptions, "my" playlists, library) still use the built-in sample data.
 * - Without a key (for example a local debug build) everything uses [FakeYouTubeRepository].
 * Neither [CachedYouTubeRepository] nor any ViewModel/UI file needs to know which one is active.
 */
class YouTubeModule(context: Context) {
    private val appContext = context.applicationContext

    val storagePaths = YouTubeStoragePaths(appContext)
    val settingsStore = YouTubeSettingsStore(storagePaths)
    val fileStore = YouTubeFileStore(storagePaths)
    val connectivityObserver = ConnectivityObserver(appContext, settingsStore)

    private val fakeSource: YouTubeRepository = FakeYouTubeRepository(settingsStore)

    // SWAP POINT: real YouTube Data API when a key is available, sample data otherwise.
    private val remoteSource: YouTubeRepository =
        if (BuildConfig.YOUTUBE_API_KEY.isBlank()) {
            fakeSource
        } else {
            RealYouTubeRepository(
                api = YouTubeApiClient(BuildConfig.YOUTUBE_API_KEY),
                fallback = fakeSource
            )
        }

    val repository: YouTubeRepository = CachedYouTubeRepository(
        source = remoteSource,
        fileStore = fileStore,
        settingsStore = settingsStore,
        connectivityObserver = connectivityObserver
    )

    val sessionController = YouTubeSessionController(repository)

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
