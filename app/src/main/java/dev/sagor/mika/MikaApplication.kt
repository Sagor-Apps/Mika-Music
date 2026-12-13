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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MikaApplication : Application(), ImageLoaderFactory {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var allowSimultaneousPlayback: Boolean = false

    val lastUserInteractionElapsedMs = MutableStateFlow(SystemClock.elapsedRealtime())
    val idleAutoKillEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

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

    lateinit var youTubeModule: dev.sagor.mika.youtube.data.YouTubeModule
        private set

    override fun onCreate() {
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
        videoPlaybackController = VideoPlaybackController(this, repository)
        youTubeModule = dev.sagor.mika.youtube.data.YouTubeModule(this)
        dev.sagor.mika.util.MikaLogManager.log("App", "Mika Player initialized")

        appScope.launch {
            settingsDataStore.settingsFlow
                .map { it.allowSimultaneousPlayback }
                .distinctUntilChanged()
                .collect { allowSimultaneousPlayback = it }
        }

        playbackController.onBeforeAudioPlay = {
            if (!allowSimultaneousPlayback) {
                videoPlaybackController.pause()
            }
        }
        videoPlaybackController.onBeforeVideoPlay = {
            if (!allowSimultaneousPlayback) {
                playbackController.pausePlayback()
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ArtworkManager.buildImageLoader(this)
    }
}
