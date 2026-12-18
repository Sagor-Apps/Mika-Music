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

data class YouTubeChapter(
    val title: String,
    val startMs: Long,
    val timestampLabel: String
)

data class YouTubeSponsorSegment(
    val title: String,
    val startMs: Long,
    val endMs: Long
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
    val selectedQuality: dev.sagor.mika.youtube.model.YouTubeVideoQuality = dev.sagor.mika.youtube.model.YouTubeVideoQuality.AUTO,
    val isLooping: Boolean = false,
    val autoplayNext: Boolean = true,
    val sleepTimerMinutes: Int? = null,
    val sleepTimerRemainingSec: Int = 0,
    val skippedSponsorEvent: String? = null
)

class YouTubeSessionController(
    private val repository: YouTubeRepository,
    private val settingsDataStore: dev.sagor.mika.data.prefs.SettingsDataStore? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    private val _session = MutableStateFlow<ActiveYouTubeSession?>(null)
    val session: StateFlow<ActiveYouTubeSession?> = _session.asStateFlow()

    private val _progress = MutableStateFlow(PlaybackProgressState())
    val progress: StateFlow<PlaybackProgressState> = _progress.asStateFlow()

    private val _sharedPlaybackSpeed = MutableStateFlow(1.0f)
    val sharedSpeedState: StateFlow<Float> = _sharedPlaybackSpeed.asStateFlow()

    @Volatile
    private var sharedPlaybackSpeed: Float = 1.0f

    var onBeforeYouTubePlay: (() -> Unit)? = null
    var onPlaybackSpeedChangedExternally: ((Float) -> Unit)? = null

    init {
        settingsDataStore?.let { store ->
            scope.launch {
                store.settingsFlow
                    .collect { settings ->
                        val synced = settings.playbackSpeed.coerceIn(0.25f, 2.5f)
                        applyExternalPlaybackSpeed(synced)
                    }
            }
        }
    }

    companion object {
        private val CHAPTER_LINE_REGEX = Regex("""(?:^|\n)\s*(\d{1,2}:\d{2}(?::\d{2})?)\s*[-–:|]?\s*(.+)""")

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

        private val SPONSOR_KEYWORDS = listOf("sponsor", "paid promotion", "ad read", "promo")

        fun parseSponsorSegments(description: String, totalDurationMs: Long): List<YouTubeSponsorSegment> {
            val chapters = parseChapters(description, totalDurationMs)
            if (chapters.isEmpty()) return emptyList()
            return chapters.mapIndexedNotNull { idx, chapter ->
                val lower = chapter.title.lowercase()
                if (SPONSOR_KEYWORDS.any { lower.contains(it) }) {
                    val nextStart = chapters.getOrNull(idx + 1)?.startMs
                        ?: (chapter.startMs + 45_000L).let { fallback ->
                            if (totalDurationMs > 0L) fallback.coerceAtMost(totalDurationMs) else fallback
                        }
                    if (nextStart > chapter.startMs) {
                        YouTubeSponsorSegment(
                            title = chapter.title,
                            startMs = chapter.startMs,
                            endMs = nextStart
                        )
                    } else null
                } else null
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
        val settingsSnapshot = repository.settings.value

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
            playbackSpeed = sharedPlaybackSpeed,
            selectedQuality = current?.selectedQuality ?: settingsSnapshot.defaultQuality,
            isLooping = current?.isLooping ?: false,
            autoplayNext = current?.autoplayNext ?: settingsSnapshot.autoplayNext,
            sleepTimerMinutes = current?.sleepTimerMinutes,
            sleepTimerRemainingSec = current?.sleepTimerRemainingSec ?: 0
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

    fun applyExternalPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 2.5f)
        sharedPlaybackSpeed = clamped
        _sharedPlaybackSpeed.value = clamped
        val cur = _session.value ?: return
        if (kotlin.math.abs(cur.playbackSpeed - clamped) >= 0.005f) {
            _session.value = cur.copy(playbackSpeed = clamped)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 2.5f)
        sharedPlaybackSpeed = clamped
        _sharedPlaybackSpeed.value = clamped
        _session.value?.let { cur ->
            _session.value = cur.copy(playbackSpeed = clamped)
        }
        onPlaybackSpeedChangedExternally?.invoke(clamped)
    }

    fun clearSkippedSponsorNotice() {
        val cur = _session.value ?: return
        if (cur.skippedSponsorEvent != null) {
            _session.value = cur.copy(skippedSponsorEvent = null)
        }
    }

    fun playQueueIndex(index: Int) {
        val cur = _session.value ?: return
        if (index !in cur.queue.indices) return
        val target = cur.queue[index]
        val dur = parseDurationMs(target.durationText)
        onBeforeYouTubePlay?.invoke()
        _session.value = cur.copy(
            video = target,
            currentIndex = index,
            isPlaying = true,
            positionMs = 0L,
            durationMs = dur,
            skippedSponsorEvent = null
        )
        _progress.value = PlaybackProgressState(positionMs = 0L, durationMs = dur)
        startTicker()
        scope.launch { repository.recordWatch(target, 0L) }
    }

    fun setSelectedQuality(quality: dev.sagor.mika.youtube.model.YouTubeVideoQuality) {
        val cur = _session.value ?: return
        _session.value = cur.copy(selectedQuality = quality)
    }

    fun toggleLooping() {
        val cur = _session.value ?: return
        _session.value = cur.copy(isLooping = !cur.isLooping)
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
            var sleepTickFlip = false
            while (isActive) {
                delay(500L)
                val cur = _session.value ?: break
                if (!cur.isPlaying) break
                val stepMs = (500L * cur.playbackSpeed).toLong().coerceAtLeast(100L)
                val rawNext = cur.positionMs + stepMs
                var nextPos = if (cur.durationMs > 0L) rawNext.coerceAtMost(cur.durationMs) else rawNext
                var sponsorNotice = cur.skippedSponsorEvent
                if (repository.settings.value.sponsorBlockEnabled) {
                    val sponsorSegments = parseSponsorSegments(cur.video.description, cur.durationMs)
                    val matched = sponsorSegments.firstOrNull { seg -> nextPos in seg.startMs until seg.endMs }
                    if (matched != null) {
                        nextPos = if (cur.durationMs > 0L) matched.endMs.coerceAtMost(cur.durationMs) else matched.endMs
                        sponsorNotice = "Skipped sponsored segment: ${matched.title}"
                    }
                }
                val reachedEnd = cur.durationMs > 0L && nextPos >= cur.durationMs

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
                    _session.value = cur.copy(
                        positionMs = nextPos,
                        isPlaying = false,
                        sleepTimerMinutes = null,
                        sleepTimerRemainingSec = 0
                    )
                    _progress.value = PlaybackProgressState(positionMs = nextPos, durationMs = cur.durationMs)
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
                    _progress.value = PlaybackProgressState(positionMs = 0L, durationMs = cur.durationMs)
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
                    isPlaying = !reachedEnd,
                    sleepTimerMinutes = nextSleepMins,
                    sleepTimerRemainingSec = nextSleepSec,
                    skippedSponsorEvent = sponsorNotice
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
class YouTubeModule(
    context: Context,
    private val settingsDataStore: dev.sagor.mika.data.prefs.SettingsDataStore? = null
) {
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

    val sessionController = YouTubeSessionController(repository, settingsDataStore)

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
