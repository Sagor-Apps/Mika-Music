package dev.sagor.mika

import android.app.Application
import android.os.SystemClock
import coil.ImageLoader
import coil.ImageLoaderFactory
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.playback.AudioEffectsController
import dev.sagor.mika.playback.PlaybackController
import dev.sagor.mika.playback.VideoPlaybackController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

enum class ActiveMiniMediaSource {
    NONE,
    AUDIO_OR_SHARED,
    LOCAL_VIDEO,
    YOUTUBE
}

enum class NotificationSheetCommand {
    OPEN_SLEEP_TIMER,
    OPEN_ADD_TO_PLAYLIST
}

class MikaApplication : Application(), ImageLoaderFactory {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var allowSimultaneousPlayback: Boolean = false

    val lastUserInteractionElapsedMs = MutableStateFlow(SystemClock.elapsedRealtime())
    val idleAutoKillEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val notificationSheetCommands = MutableSharedFlow<NotificationSheetCommand>(extraBufferCapacity = 4)
    val serviceFeedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    private val _activeMiniMediaSource = MutableStateFlow(ActiveMiniMediaSource.NONE)
    val activeMiniMediaSource = _activeMiniMediaSource.asStateFlow()

    fun setActiveMiniMediaSource(source: ActiveMiniMediaSource) {
        _activeMiniMediaSource.value = source
    }

    fun markUserInteraction() {
        lastUserInteractionElapsedMs.value = SystemClock.elapsedRealtime()
    }

    fun requestIdleAutoKillApp() {
        idleAutoKillEvents.tryEmit(Unit)
    }

    lateinit var database: MikaDatabase
        private set

    lateinit var settingsDataStore: SettingsDataStore
        private set

    lateinit var repository: MusicRepository
        private set

    lateinit var audioEffectsController: AudioEffectsController
        private set

    lateinit var playbackController: PlaybackController
        private set

    lateinit var videoPlaybackController: VideoPlaybackController
        private set

    private val _isYouTubeInitialized = MutableStateFlow(false)
    val isYouTubeInitialized = _isYouTubeInitialized.asStateFlow()

    @Volatile
    private var latestSoundControl = dev.sagor.mika.model.SoundControlSettings()

    val youTubeModule: dev.sagor.mika.youtube.data.YouTubeModule by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        dev.sagor.mika.util.MikaStartupProfiler.markYouTubeModuleInitialized()
        dev.sagor.mika.youtube.data.YouTubeModule(this, settingsDataStore).also { yt ->
            yt.sessionController.onBeforeYouTubePlay = {
                _activeMiniMediaSource.value = ActiveMiniMediaSource.YOUTUBE
                if (!allowSimultaneousPlayback) {
                    playbackController.pausePlayback()
                    videoPlaybackController.pause()
                }
            }
            yt.sessionController.onPlaybackSpeedChangedExternally = { speed ->
                val sc = latestSoundControl
                playbackController.setSoundControl(sc, speedOverride = speed)
                videoPlaybackController.applyUnifiedSoundAndSpeed(
                    soundControl = sc,
                    speedOverride = speed
                )
            }
            _isYouTubeInitialized.value = true
        }
    }

    override fun onCreate() {
        dev.sagor.mika.util.MikaStartupProfiler.markAppOnCreateStart()
        super.onCreate()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            dev.sagor.mika.util.MikaLogManager.persistCrashTrace(this, thread.name, throwable)
            previousHandler?.uncaughtException(thread, throwable)
        }
        database = MikaDatabase.getInstance(this)
        settingsDataStore = SettingsDataStore(this)
        repository = MusicRepository(this, database.mikaDao(), settingsDataStore)
        audioEffectsController = AudioEffectsController()
        playbackController = PlaybackController(this, repository, audioEffectsController)
        videoPlaybackController = VideoPlaybackController(this, repository, audioEffectsController)

        appScope.launch {
            settingsDataStore.settingsFlow.collect { s ->
                allowSimultaneousPlayback = s.allowSimultaneousPlayback
                latestSoundControl = s.soundControl
            }
        }

        playbackController.onBeforeAudioPlay = {
            _activeMiniMediaSource.value = ActiveMiniMediaSource.AUDIO_OR_SHARED
            if (!allowSimultaneousPlayback) {
                videoPlaybackController.pause()
                if (_isYouTubeInitialized.value) {
                    youTubeModule.sessionController.pause()
                }
            }
        }
        videoPlaybackController.onBeforeVideoPlay = {
            _activeMiniMediaSource.value = ActiveMiniMediaSource.LOCAL_VIDEO
            if (!allowSimultaneousPlayback) {
                playbackController.pausePlayback()
                if (_isYouTubeInitialized.value) {
                    youTubeModule.sessionController.pause()
                }
            }
        }
        dev.sagor.mika.util.MikaStartupProfiler.markAppOnCreateEnd()
    }

    override fun newImageLoader(): ImageLoader {
        return ArtworkManager.buildImageLoader(this)
    }
}
