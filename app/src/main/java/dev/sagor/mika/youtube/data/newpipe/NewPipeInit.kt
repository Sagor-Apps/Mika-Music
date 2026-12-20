package dev.sagor.mika.youtube.data.newpipe

import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.PoTokenProvider
import org.schabi.newpipe.extractor.services.youtube.extractors.YoutubeStreamExtractor
import java.util.Locale

/**
 * Process-wide one-time initializer for NewPipeExtractor.
 * Holds the shared YouTube [StreamingService] reference.
 */
object NewPipeInit {
    private val lock = Any()

    @Volatile
    private var initialized = false

    fun ensureInitialized(httpClient: OkHttpClient = NewPipeDownloader.defaultOkHttpClient()) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            val locale = Locale.getDefault()
            val localization = Localization.fromLocale(locale)
            val country = ContentCountry(locale.country.ifBlank { "US" })
            NewPipe.init(NewPipeDownloader(httpClient), localization, country)
            initialized = true
        }
    }

    /**
     * Registers (or clears) the active [PoTokenProvider] on [YoutubeStreamExtractor].
     */
    fun setPoTokenProvider(provider: PoTokenProvider?) {
        synchronized(lock) {
            YoutubeStreamExtractor.setPoTokenProvider(provider)
        }
    }

    /**
     * Replaces the active [Downloader] cleanly for JVM/Robolectric tests without network access.
     */
    fun initWithDownloader(
        downloader: Downloader,
        localization: Localization = Localization.DEFAULT,
        country: ContentCountry = ContentCountry.DEFAULT
    ) {
        synchronized(lock) {
            NewPipe.init(downloader, localization, country)
            initialized = true
        }
    }

    val youTubeService: StreamingService
        get() {
            if (!initialized) ensureInitialized()
            return ServiceList.YouTube
        }
}
