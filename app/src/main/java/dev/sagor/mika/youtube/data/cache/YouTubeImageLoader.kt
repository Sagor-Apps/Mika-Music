package dev.sagor.mika.youtube.data.cache

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import androidx.core.graphics.drawable.toDrawable
import coil.ImageLoader
import coil.decode.DataSource
import coil.disk.DiskCache
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.intercept.Interceptor
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.Options
import dev.sagor.mika.youtube.data.storage.YouTubeFileStore
import dev.sagor.mika.youtube.data.storage.YouTubeSettingsStore
import dev.sagor.mika.youtube.data.storage.YouTubeStoragePaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.abs

/**
 * Builds an isolated Coil [ImageLoader] storing its DiskCache inside
 * `CacheStorage.baseDir(context)/youtube/images_coil/` — separate from both
 * `YouTubeFileStore`'s `youtube/images/` directory and local audio artwork cache.
 */
object YouTubeImageLoaderFactory {

    fun build(
        context: Context,
        paths: YouTubeStoragePaths,
        fileStore: YouTubeFileStore,
        settingsStore: YouTubeSettingsStore,
        connectivityObserver: ConnectivityObserver
    ): ImageLoader {
        val appContext = context.applicationContext
        return ImageLoader.Builder(appContext)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(paths.imagesCoilDir())
                    .maxSizeBytes(settingsStore.state.value.maxCacheSize.bytes)
                    .build()
            }
            .components {
                add(FakeYouTubeArtFetcher.Factory(appContext, fileStore, settingsStore, connectivityObserver))
                // Real thumbnails: when offline (or "cache images only on Wi-Fi" is on and Wi-Fi is not
                // connected) never touch the network, only serve what is already in the disk cache.
                add(
                    Interceptor { chain ->
                        val networkAllowed = connectivityObserver.isOnline.value &&
                            !(settingsStore.state.value.cacheImagesOnlyOnWifi &&
                                !connectivityObserver.isWifiConnected.value)
                        if (networkAllowed) {
                            chain.proceed(chain.request)
                        } else {
                            chain.proceed(
                                chain.request.newBuilder()
                                    .networkCachePolicy(CachePolicy.DISABLED)
                                    .build()
                            )
                        }
                    }
                )
            }
            .crossfade(true)
            .build()
    }
}

private class FakeYouTubeArtFetcher(
    private val context: Context,
    private val url: String,
    private val fileStore: YouTubeFileStore,
    private val settingsStore: YouTubeSettingsStore,
    private val connectivityObserver: ConnectivityObserver
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val cachedFile = fileStore.getCachedImageFileIfPresent(url)
        if (cachedFile != null) {
            val bitmap = android.graphics.BitmapFactory.decodeFile(cachedFile.absolutePath)
            if (bitmap != null) {
                return@withContext DrawableResult(
                    drawable = bitmap.toDrawable(context.resources),
                    isSampled = false,
                    dataSource = DataSource.DISK
                )
            }
        }

        val isOnline = connectivityObserver.isOnline.value
        val wifiOnly = settingsStore.state.value.cacheImagesOnlyOnWifi
        val isWifi = connectivityObserver.isWifiConnected.value
        if (!isOnline || (wifiOnly && !isWifi)) {
            // Never return null here: Coil would fall through to HttpUriFetcher and hit the network.
            throw IOException("YouTube image unavailable offline: $url")
        }

        val bitmap = renderArtworkBitmap(url)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
        val bytes = out.toByteArray()
        fileStore.writeImageBytes(url, bytes)
        fileStore.enforceCacheLimit(settingsStore.state.value.maxCacheSize.bytes)

        DrawableResult(
            drawable = bitmap.toDrawable(context.resources),
            isSampled = false,
            dataSource = DataSource.MEMORY
        )
    }

    private fun renderArtworkBitmap(key: String): Bitmap {
        val isBanner = key.contains("/banner/")
        val isAvatar = key.contains("/avatar/")
        val w = when {
            isBanner -> 640
            isAvatar -> 192
            else -> 480
        }
        val h = when {
            isBanner -> 220
            isAvatar -> 192
            else -> 270
        }

        val hash = abs(key.hashCode())
        val palettes = listOf(
            intArrayOf(0xFF0F172A.toInt(), 0xFF1D4ED8.toInt(), 0xFF38BDF8.toInt()),
            intArrayOf(0xFF1F122B.toInt(), 0xFF7E22CE.toInt(), 0xFFF472B6.toInt()),
            intArrayOf(0xFF052E16.toInt(), 0xFF0F766E.toInt(), 0xFF34D399.toInt()),
            intArrayOf(0xFF271300.toInt(), 0xFFC2410C.toInt(), 0xFFFB923C.toInt()),
            intArrayOf(0xFF172554.toInt(), 0xFF4338CA.toInt(), 0xFF818CF8.toInt()),
            intArrayOf(0xFF2B0A18.toInt(), 0xFFBE123C.toInt(), 0xFFFB7185.toInt())
        )
        val colors = palettes[hash % palettes.size]

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                w.toFloat(),
                h.toFloat(),
                colors[0],
                colors[1],
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val cx = w * (0.25f + (hash % 5) * 0.12f)
            val cy = h * (0.25f + ((hash / 7) % 5) * 0.12f)
            shader = RadialGradient(
                cx,
                cy,
                w * 0.65f,
                intArrayOf(colors[2], 0x00FFFFFF),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            alpha = 185
        }
        canvas.drawCircle(w * 0.65f, h * 0.4f, w * 0.5f, glowPaint)

        val accentShape = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x26FFFFFF
            style = Paint.Style.FILL
        }
        canvas.drawCircle(w * 0.22f, h * 0.78f, h * 0.34f, accentShape)
        canvas.drawCircle(w * 0.85f, h * 0.18f, h * 0.22f, accentShape)
        return bmp
    }

    class Factory(
        private val context: Context,
        private val fileStore: YouTubeFileStore,
        private val settingsStore: YouTubeSettingsStore,
        private val connectivityObserver: ConnectivityObserver
    ) : Fetcher.Factory<Uri> {
        // Coil maps every String to android.net.Uri before choosing a fetcher,
        // so this factory must be registered for Uri (not String) to ever match.
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.host != FAKE_HOST) return null
            return FakeYouTubeArtFetcher(context, data.toString(), fileStore, settingsStore, connectivityObserver)
        }
    }

    private companion object {
        const val FAKE_HOST = "fake.mika.yt"
    }
}
