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
