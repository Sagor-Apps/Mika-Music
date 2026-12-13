package dev.sagor.mika.youtube.data

import android.content.Context
import coil.ImageLoader
import dev.sagor.mika.youtube.data.cache.CachedYouTubeRepository
import dev.sagor.mika.youtube.data.cache.ConnectivityObserver
import dev.sagor.mika.youtube.data.cache.YouTubeImageLoaderFactory
import dev.sagor.mika.youtube.data.storage.YouTubeFileStore
import dev.sagor.mika.youtube.data.storage.YouTubeSettingsStore
import dev.sagor.mika.youtube.data.storage.YouTubeStoragePaths

/**
 * Single wiring entry point for the YouTube feature.
 *
 * Future Real YouTube Data API swap guide:
 * Replace [remoteSource] below (`FakeYouTubeRepository(settingsStore)`) with `RealYouTubeRepository(...)`
 * implementing [YouTubeRepository]. Neither [CachedYouTubeRepository] nor any ViewModel/UI file needs edits.
 */
class YouTubeModule(context: Context) {
    private val appContext = context.applicationContext

    val storagePaths = YouTubeStoragePaths(appContext)
    val settingsStore = YouTubeSettingsStore(storagePaths)
    val fileStore = YouTubeFileStore(storagePaths)
    val connectivityObserver = ConnectivityObserver(appContext, settingsStore)

    // SWAP POINT FOR REAL YOUTUBE DATA API LATER:
    // Change FakeYouTubeRepository(settingsStore) -> RealYouTubeRepository(...)
    private val remoteSource: YouTubeRepository = FakeYouTubeRepository(settingsStore)

    val repository: YouTubeRepository = CachedYouTubeRepository(
        source = remoteSource,
        fileStore = fileStore,
        settingsStore = settingsStore,
        connectivityObserver = connectivityObserver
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
