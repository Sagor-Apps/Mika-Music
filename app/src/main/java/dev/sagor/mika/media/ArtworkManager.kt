package dev.sagor.mika.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.drawable.toDrawable
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.decode.DataSource
import coil.disk.DiskCache
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.memory.MemoryCache
import coil.request.Options
import coil.size.Dimension
import dev.sagor.mika.cache.MikaPersistentCache
import dev.sagor.mika.cache.MikaPersistentCache.CacheCategory
import dev.sagor.mika.cache.PerTrackArtworkCache
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.computeTrackKey
import dev.sagor.mika.util.MikaLogManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore

import android.graphics.Matrix
import coil.imageLoader

data class TrackArtworkRequest(
    val songId: Long,
    val contentUri: String,
    val filePath: String,
    val dateModifiedSec: Long,
    val title: String,
    val artist: String,
    val albumId: Long = -1L,
    val tagRevision: Long = 0L,
    val mimeType: String = "",
    val trackKey: String = "",
    val groupByAlbum: Boolean = false
) {
    fun resolvedKey(): String =
        trackKey.ifBlank { computeTrackKey(filePath = filePath, contentUri = contentUri, id = songId) }

    fun isVideoRequest(): Boolean =
        mimeType.startsWith("video/", ignoreCase = true) || songId < 0L
}

fun Song.toArtworkRequest(groupByAlbum: Boolean = false): TrackArtworkRequest = TrackArtworkRequest(
    songId = id,
    contentUri = contentUri,
    filePath = filePath,
    dateModifiedSec = dateModifiedSec,
    title = title,
    artist = artist,
    albumId = albumId,
    tagRevision = tagRevision,
    mimeType = mimeType,
    trackKey = resolvedTrackKey(),
    groupByAlbum = groupByAlbum
)

data class ArtworkDetails(
    val width: Int,
    val height: Int,
    val format: String,
    val sizeBytes: Long,
    val sourceLabel: String,
    val dominantHex: String,
    val secondaryHex: String
)

object ArtworkManager {

    private const val CACHE_DIR_NAME = "track_artwork_cache"
    private const val CUSTOM_ART_DIR_NAME = "custom_artwork"
    private val extractionSemaphore = Semaphore(4)
    private val trackMutexes = ConcurrentHashMap<Long, Mutex>()
    private val paletteCache = LruCache<String, Pair<Color, Color>>(48)
    private val brightPaletteCache = LruCache<String, Pair<Color, Color>>(48)
    private val cacheWriteExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        MikaLogManager.log("Artwork", "Unhandled artwork cache write failure", throwable)
    }
    private val cacheWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + cacheWriteExceptionHandler)

    @Volatile
    var groupByAlbumEnabled: Boolean = false

    @Volatile
    var artworkCacheEnabled: Boolean = true

    @Volatile
    var uniqueArtworkHashEnabled: Boolean = false

    fun cacheDir(context: Context): File =
        MikaPersistentCache.categoryDir(context, CacheCategory.ARTWORK)

    fun customArtworkDir(context: Context): File {
        val dir = File(context.filesDir, CUSTOM_ART_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getCustomArtworkFile(context: Context, songId: Long): File {
        return File(customArtworkDir(context), "cover_${songId}.jpg")
    }

    fun getCachedFileForTrack(context: Context, songId: Long, dateModifiedSec: Long): File {
        return MikaPersistentCache.getDirectFile(context, CacheCategory.ARTWORK, "track_${songId}_${dateModifiedSec}.jpg")
    }

    fun getCachedFileForAlbum(context: Context, albumId: Long): File {
        return MikaPersistentCache.getDirectFile(context, CacheCategory.ARTWORK, "album_${albumId}.jpg")
    }

    fun buildImageLoader(context: Context): ImageLoader {
        val appContext = context.applicationContext
        return ImageLoader.Builder(appContext)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.22)
                    .strongReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(MikaPersistentCache.categoryDir(appContext, CacheCategory.COIL_DISK))
                    .maxSizeBytes(MikaPersistentCache.getCategoryMaxSizeBytes(CacheCategory.COIL_DISK))
                    .build()
            }
            .components {
                add(TrackArtworkKeyer())
                add(TrackArtworkFetcher.Factory(appContext))
            }
            .allowRgb565(true)
            .allowHardware(false)
            .respectCacheHeaders(false)
            .build()
    }

    suspend fun getOrExtractBitmap(
        context: Context,
        song: Song,
        maxDimension: Int = 600,
        groupByAlbum: Boolean = groupByAlbumEnabled
    ): Bitmap? = withContext(Dispatchers.IO) {
        getOrExtractBitmapLocked(context, song.toArtworkRequest(groupByAlbum), maxDimension, groupByAlbum)
    }

    suspend fun loadOriginalArtworkBitmap(
        context: Context,
        song: Song,
        maxSafeDimension: Int = 1024
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cappedMaxDim = maxSafeDimension.coerceIn(256, 1024)
        val raw = runCatching {
            val customFile = getCustomArtworkFile(context, song.id)
            if (customFile.exists() && customFile.length() > 0L) {
                decodeFileSampled(customFile.absolutePath, cappedMaxDim, preferRgb565 = false)
                    ?.let { return@runCatching it }
            }
            val embedded = extractEmbeddedPictureBytes(context, song.contentUri, song.filePath)
            if (embedded != null && embedded.isNotEmpty()) {
                decodeSampledBitmap(embedded, cappedMaxDim, preferRgb565 = false)
                    ?.let { return@runCatching it }
            }
            getOrExtractBitmapLocked(context, song.toArtworkRequest(), maxDimension = cappedMaxDim.coerceAtMost(840))
        }.getOrNull() ?: runCatching {
            SongFallbackArtworkGenerator.generate(song.toArtworkRequest(), 640)
        }.getOrNull()
        raw?.let(::asSoftwareBitmap)?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
    }

    suspend fun loadOriginalEmbeddedOrFallbackBitmap(
        context: Context,
        song: Song,
        maxSafeDimension: Int = 400
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cappedDim = maxSafeDimension.coerceIn(128, 720)
        runCatching {
            val embedded = extractEmbeddedPictureBytes(context, song.contentUri, song.filePath)
            if (embedded != null && embedded.isNotEmpty()) {
                decodeSampledBitmap(embedded, cappedDim)?.let { return@withContext it }
            }
            SongFallbackArtworkGenerator.generate(song.toArtworkRequest(), cappedDim.coerceIn(200, 512))
        }.getOrNull()
    }

    suspend fun getOrExtractBitmapLocked(
        context: Context,
        req: TrackArtworkRequest,
        maxDimension: Int = 600,
        groupByAlbum: Boolean = groupByAlbumEnabled
    ): Bitmap? {
        if (req.isVideoRequest()) {
            val customFile = getCustomArtworkFile(context, req.songId)
            if (customFile.exists() && customFile.length() > 0L) {
                decodeFileSampled(customFile.absolutePath, maxDimension, preferRgb565 = false)
                    ?.let(::asSoftwareBitmap)
                    ?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
                    ?.let { return it }
            }
            return VideoScanner.getOrLoadVideoThumbnailBitmap(
                context = context,
                contentUri = req.contentUri,
                filePath = req.filePath,
                maxDim = maxDimension
            )?.let(::asSoftwareBitmap)
        }

        val trackKey = req.resolvedKey()
        if (artworkCacheEnabled) {
            if (!req.isVideoRequest() && groupByAlbum && req.albumId > 0L) {
                val albumCacheFile = getCachedFileForAlbum(context, req.albumId)
                if (albumCacheFile.exists() && albumCacheFile.length() > 0L) {
                    decodeFileSampled(albumCacheFile.absolutePath, maxDimension)
                        ?.let(::asSoftwareBitmap)
                        ?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
                        ?.let { return it }
                }
            }

            val preferThumb = maxDimension <= 260
            val cachedWebp = if (!groupByAlbum || req.albumId <= 0L) {
                if (preferThumb) {
                    PerTrackArtworkCache.thumbArtworkFileIfExists(context, trackKey)
                        ?: PerTrackArtworkCache.fullArtworkFileIfExists(context, trackKey)
                } else {
                    PerTrackArtworkCache.fullArtworkFileIfExists(context, trackKey)
                        ?: PerTrackArtworkCache.thumbArtworkFileIfExists(context, trackKey)
                }
            } else {
                null
            }
            if (cachedWebp != null) {
                decodeFileSampled(cachedWebp.absolutePath, maxDimension)
                    ?.let(::asSoftwareBitmap)
                    ?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
                    ?.let { return it }
            }
        }

        if (trackMutexes.size > 512) {
            trackMutexes.keys.take(128).forEach { id ->
                val m = trackMutexes[id]
                if (m != null && !m.isLocked) trackMutexes.remove(id, m)
            }
        }
        val mutexKey = if (groupByAlbum && req.albumId > 0L) -req.albumId else req.songId
        val mutex = trackMutexes.getOrPut(mutexKey) { Mutex() }
        return mutex.withLock {
            extractionSemaphore.withPermit {
                getOrExtractBitmapInternal(context, req, maxDimension, groupByAlbum)
            }
        }
    }

    private fun getOrExtractBitmapInternal(
        context: Context,
        req: TrackArtworkRequest,
        maxDimension: Int,
        groupByAlbum: Boolean = groupByAlbumEnabled
    ): Bitmap? {
        if (req.isVideoRequest()) {
            return VideoScanner.getOrLoadVideoThumbnailBitmap(
                context = context,
                contentUri = req.contentUri,
                filePath = req.filePath,
                maxDim = maxDimension
            )?.let(::asSoftwareBitmap)
        }

        val trackKey = req.resolvedKey()
        if (artworkCacheEnabled) {
            if (groupByAlbum && req.albumId > 0L) {
                val albumCacheFile = getCachedFileForAlbum(context, req.albumId)
                if (albumCacheFile.exists() && albumCacheFile.length() > 0L) {
                    decodeFileSampled(albumCacheFile.absolutePath, maxDimension)
                        ?.let(::asSoftwareBitmap)
                        ?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
                        ?.let { return it }
                }
            }

            val preferThumb = maxDimension <= 260
            val cachedWebp = if (!groupByAlbum || req.albumId <= 0L) {
                if (preferThumb) {
                    PerTrackArtworkCache.thumbArtworkFileIfExists(context, trackKey)
                        ?: PerTrackArtworkCache.fullArtworkFileIfExists(context, trackKey)
                } else {
                    PerTrackArtworkCache.fullArtworkFileIfExists(context, trackKey)
                        ?: PerTrackArtworkCache.thumbArtworkFileIfExists(context, trackKey)
                }
            } else {
                null
            }
            if (cachedWebp != null) {
                decodeFileSampled(cachedWebp.absolutePath, maxDimension)
                    ?.let(::asSoftwareBitmap)
                    ?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
                    ?.let { return it }
            }
        }

        val customFile = getCustomArtworkFile(context, req.songId)
        var extractedEmbeddedBytes: ByteArray? = null
        val extractedBitmap: Bitmap? = if (customFile.exists() && customFile.length() > 0L) {
            if (uniqueArtworkHashEnabled) {
                extractedEmbeddedBytes = runCatching { customFile.readBytes() }.getOrNull()
            }
            decodeFileSampled(customFile.absolutePath, PerTrackArtworkCache.FULL_MAX_DIM_PX, preferRgb565 = false)
        } else {
            val embeddedBytes = if (groupByAlbum) null else extractEmbeddedPictureBytes(context, req.contentUri, req.filePath)
            if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
                extractedEmbeddedBytes = embeddedBytes
                decodeSampledBitmap(embeddedBytes, PerTrackArtworkCache.FULL_MAX_DIM_PX, preferRgb565 = false)
            } else if (groupByAlbum && req.albumId > 0L) {
                val albumArtUri = android.content.ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    req.albumId
                )
                runCatching {
                    context.contentResolver.openInputStream(albumArtUri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }.getOrNull() ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching {
                        context.contentResolver.loadThumbnail(
                            albumArtUri,
                            android.util.Size(
                                PerTrackArtworkCache.FULL_MAX_DIM_PX,
                                PerTrackArtworkCache.FULL_MAX_DIM_PX
                            ),
                            null
                        )
                    }.getOrNull()
                } else {
                    null
                } ?: extractEmbeddedPictureBytes(context, req.contentUri, req.filePath)?.let { fallbackBytes ->
                    decodeSampledBitmap(fallbackBytes, PerTrackArtworkCache.FULL_MAX_DIM_PX, preferRgb565 = false)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && req.contentUri.isNotBlank()) {
                runCatching {
                    context.contentResolver.loadThumbnail(
                        Uri.parse(req.contentUri),
                        android.util.Size(
                            PerTrackArtworkCache.FULL_MAX_DIM_PX,
                            PerTrackArtworkCache.FULL_MAX_DIM_PX
                        ),
                        null
                    )
                }.getOrNull()
            } else {
                null
            }
        }

        if (extractedBitmap == null) {
            // Never save fallback/placeholder bitmaps to disk
            return null
        }

        val safeFull = asSoftwareBitmap(extractedBitmap) ?: return null
        val persistCopy = runCatching { safeFull.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
        val returnedBitmap = if (maxDimension < maxOf(safeFull.width, safeFull.height) && !safeFull.isRecycled) {
            val ratio = maxDimension.toFloat() / maxOf(safeFull.width, safeFull.height).toFloat()
            val tw = (safeFull.width * ratio).toInt().coerceAtLeast(1)
            val th = (safeFull.height * ratio).toInt().coerceAtLeast(1)
            val scaled = runCatching { Bitmap.createScaledBitmap(safeFull, tw, th, true) }.getOrNull()
            scaled ?: safeFull
        } else {
            safeFull
        }

        if (artworkCacheEnabled && persistCopy != null) {
            val bytesForHash = extractedEmbeddedBytes
            cacheWriteScope.launch {
                if (groupByAlbum && req.albumId > 0L) {
                    val albumFile = getCachedFileForAlbum(context, req.albumId)
                    runCatching {
                        albumFile.parentFile?.mkdirs()
                        FileOutputStream(albumFile).use { out ->
                            persistCopy.compress(Bitmap.CompressFormat.JPEG, 90, out)
                        }
                    }
                } else {
                    PerTrackArtworkCache.writeBitmapForTrack(
                        context = context,
                        trackKey = trackKey,
                        sourceBitmap = persistCopy,
                        contentBytes = bytesForHash
                    )
                }
            }
        }

        return returnedBitmap
    }

    fun extractEmbeddedPictureBytes(
        context: Context,
        contentUri: String,
        filePath: String
    ): ByteArray? {
        return EmbeddedMediaArtworkExtractor.extractEmbeddedArtworkBytes(
            context = context,
            contentUri = contentUri,
            filePath = filePath
        )
    }

    private fun decodeFileSampled(path: String, maxDim: Int, preferRgb565: Boolean = true): Bitmap? {
        val safeMaxDim = maxDim.coerceIn(64, 1536)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(path, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > safeMaxDim ||
            bounds.outHeight / sampleSize > safeMaxDim
        ) {
            sampleSize *= 2
        }
        val primaryConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        return try {
            BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = primaryConfig
                }
            )
        } catch (_: OutOfMemoryError) {
            try {
                BitmapFactory.decodeFile(
                    path,
                    BitmapFactory.Options().apply {
                        inSampleSize = (sampleSize * 2).coerceAtLeast(2)
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                )
            } catch (_: Throwable) {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDim: Int, preferRgb565: Boolean = true): Bitmap? {
        if (bytes.isEmpty()) return null
        val safeMaxDim = maxDim.coerceIn(64, 1536)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > safeMaxDim ||
            bounds.outHeight / sampleSize > safeMaxDim
        ) {
            sampleSize *= 2
        }
        val primaryConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        return try {
            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = primaryConfig
                }
            )
        } catch (_: OutOfMemoryError) {
            try {
                BitmapFactory.decodeByteArray(
                    bytes,
                    0,
                    bytes.size,
                    BitmapFactory.Options().apply {
                        inSampleSize = (sampleSize * 2).coerceAtLeast(2)
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                )
            } catch (_: Throwable) {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun asSoftwareBitmap(bitmap: Bitmap): Bitmap? {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            return runCatching { bitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
        }
        return bitmap
    }

    data class ArtworkColorBundle(
        val deepPair: Pair<Color, Color>,
        val brightPair: Pair<Color, Color>
    )

    suspend fun extractArtworkColorBundle(context: Context, song: Song): ArtworkColorBundle? =
        withContext(Dispatchers.Default) {
            val cacheKey = "${song.id}_${song.dateModifiedSec}_${song.tagRevision}"
            val cachedDeep = paletteCache.get(cacheKey)
            val cachedBright = brightPaletteCache.get(cacheKey)
            if (cachedDeep != null && cachedBright != null) {
                return@withContext ArtworkColorBundle(cachedDeep, cachedBright)
            }

            MikaPersistentCache.withKeyLock(CacheCategory.METADATA, "art_color_$cacheKey") {
                val memDeep = paletteCache.get(cacheKey)
                val memBright = brightPaletteCache.get(cacheKey)
                if (memDeep != null && memBright != null) {
                    return@withKeyLock ArtworkColorBundle(memDeep, memBright)
                }

                val persistedBytes = MikaPersistentCache.getBytes(context, CacheCategory.METADATA, "art_color_$cacheKey")
                if (persistedBytes != null && persistedBytes.size == 4) {
                    val seedArgb = DataInputStream(ByteArrayInputStream(persistedBytes)).use { it.readInt() }
                    val deep = deriveDeepPairFromSeed(seedArgb).also { paletteCache.put(cacheKey, it) }
                    val bright = deriveBrightPairFromSeed(seedArgb).also { brightPaletteCache.put(cacheKey, it) }
                    return@withKeyLock ArtworkColorBundle(deep, bright)
                }

                val bitmap = getOrExtractBitmap(context, song, 128) ?: return@withKeyLock null
                val seedArgb = extractBestChromaticSeedArgb(bitmap) ?: return@withKeyLock null

                val seedBytes = ByteArrayOutputStream(4).also { baos ->
                    DataOutputStream(baos).use { it.writeInt(seedArgb) }
                }.toByteArray()
                MikaPersistentCache.putBytes(context, CacheCategory.METADATA, "art_color_$cacheKey", seedBytes)

                val deepResult = deriveDeepPairFromSeed(seedArgb).also {
                    paletteCache.put(cacheKey, it)
                }
                val brightResult = deriveBrightPairFromSeed(seedArgb).also {
                    brightPaletteCache.put(cacheKey, it)
                }
                ArtworkColorBundle(deepResult, brightResult)
            }
        }

    data class SongPaletteSwatch(
        val label: String,
        val argb: Int
    )

    suspend fun extractSongPaletteSwatches(context: Context, song: Song): List<SongPaletteSwatch> =
        withContext(Dispatchers.IO) {
            val bitmap = runCatching {
                loadOriginalArtworkBitmap(context, song, maxSafeDimension = 256)
                    ?: getOrExtractBitmap(context, song, 256)
                    ?: SongFallbackArtworkGenerator.generate(song.toArtworkRequest(), 256)
            }.getOrNull() ?: return@withContext emptyList()

            val safeBitmap = asSoftwareBitmap(bitmap) ?: return@withContext emptyList()
            val palette = runCatching {
                Palette.from(safeBitmap)
                    .maximumColorCount(24)
                    .clearFilters()
                    .generate()
            }.getOrNull() ?: return@withContext emptyList()

            val candidates = listOfNotNull(
                palette.dominantSwatch?.let { SongPaletteSwatch("Dominant", it.rgb) },
                palette.vibrantSwatch?.let { SongPaletteSwatch("Vibrant", it.rgb) },
                palette.lightVibrantSwatch?.let { SongPaletteSwatch("Light Vibrant", it.rgb) },
                palette.darkVibrantSwatch?.let { SongPaletteSwatch("Dark Vibrant", it.rgb) },
                palette.mutedSwatch?.let { SongPaletteSwatch("Muted", it.rgb) },
                palette.lightMutedSwatch?.let { SongPaletteSwatch("Light Muted", it.rgb) },
                palette.darkMutedSwatch?.let { SongPaletteSwatch("Dark Muted", it.rgb) }
            )
            val seen = HashSet<Int>()
            val result = ArrayList<SongPaletteSwatch>(10)
            for (item in candidates) {
                if (seen.add(item.argb)) result.add(item)
            }
            palette.swatches
                .sortedByDescending { it.population }
                .forEachIndexed { idx, swatch ->
                    if (result.size >= 10) return@forEachIndexed
                    if (seen.add(swatch.rgb)) {
                        result.add(SongPaletteSwatch("Tone ${idx + 1}", swatch.rgb))
                    }
                }
            result
        }

    suspend fun getSongDominantColorArgb(context: Context, song: Song): Int? =
        withContext(Dispatchers.Default) {
            if (song.customAccentArgb != 0L) return@withContext song.customAccentArgb.toInt()
            val bundle = extractArtworkColorBundle(context, song)
            if (bundle != null) {
                val c = bundle.brightPair.first
                return@withContext android.graphics.Color.argb(
                    255,
                    (c.red * 255f).toInt().coerceIn(0, 255),
                    (c.green * 255f).toInt().coerceIn(0, 255),
                    (c.blue * 255f).toInt().coerceIn(0, 255)
                )
            }
            extractSongPaletteSwatches(context, song).firstOrNull()?.argb
        }

    suspend fun extractArtworkColors(context: Context, song: Song): Pair<Color, Color>? =
        extractArtworkColorBundle(context, song)?.deepPair

    suspend fun extractBrightArtworkColors(context: Context, song: Song): Pair<Color, Color>? =
        extractArtworkColorBundle(context, song)?.brightPair

    private fun deriveDeepPairFromSeed(seedArgb: Int): Pair<Color, Color> {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(seedArgb, hsv)
        val hue = hsv[0]
        val sat = hsv[1].coerceIn(0.20f, 0.64f)
        val deepShade = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, (sat * 0.80f).coerceIn(0.18f, 0.56f), 0.14f)))
        val richShade = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, (sat * 0.90f).coerceIn(0.22f, 0.64f), 0.27f)))
        return deepShade to richShade
    }

    private fun deriveBrightPairFromSeed(seedArgb: Int): Pair<Color, Color> {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(seedArgb, hsv)
        val hue = hsv[0]
        val primarySat = hsv[1].coerceIn(0.26f, 0.68f)
        val primaryVal = hsv[2].coerceIn(0.46f, 0.84f)
        val primaryColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, primarySat, primaryVal)))
        val secondaryColor = Color(
            android.graphics.Color.HSVToColor(
                floatArrayOf(
                    hue,
                    (primarySat * 0.62f).coerceIn(0.18f, 0.48f),
                    (primaryVal * 1.10f).coerceIn(0.56f, 0.92f)
                )
            )
        )
        return primaryColor to secondaryColor
    }

    private fun extractBestChromaticSeedArgb(bitmap: Bitmap): Int? = runCatching {
        val safeBitmap = asSoftwareBitmap(bitmap) ?: return@runCatching null
        val palette = Palette.from(safeBitmap)
            .maximumColorCount(24)
            .clearFilters()
            .generate()

        val hsv = FloatArray(3)
        var bestSwatchArgb: Int? = null
        var bestScore = Float.NEGATIVE_INFINITY

        for (swatch in palette.swatches) {
            android.graphics.Color.colorToHSV(swatch.rgb, hsv)
            val s = hsv[1]
            val v = hsv[2]
            if (v < 0.12f || (v > 0.95f && s < 0.12f)) continue
            val chromaFactor = if (s < 0.14f) s * 0.35f else (0.35f + s * 1.25f)
            val luminanceSweetSpot = 1f - abs(v - 0.56f).coerceIn(0f, 0.56f)
            val popScore = kotlin.math.sqrt(swatch.population.toFloat().coerceAtLeast(1f))
            val score = popScore * chromaFactor * (0.55f + 0.65f * luminanceSweetSpot)
            if (score > bestScore) {
                bestScore = score
                bestSwatchArgb = swatch.rgb
            }
        }
        if (bestSwatchArgb != null) {
            return@runCatching bestSwatchArgb
        }

        val w = safeBitmap.width
        val h = safeBitmap.height
        if (w <= 0 || h <= 0 || safeBitmap.isRecycled) {
            return@runCatching palette.vibrantSwatch?.rgb ?: palette.dominantSwatch?.rgb ?: palette.mutedSwatch?.rgb
        }
        val pixels = IntArray(w * h)
        safeBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val stepX = (w / 12).coerceAtLeast(1)
        val stepY = (h / 12).coerceAtLeast(1)
        var fallbackArgb: Int? = null
        var fallbackScore = -1f
        var y = stepY / 2
        while (y < h) {
            val rowOffset = y * w
            var x = stepX / 2
            while (x < w) {
                val px = pixels[rowOffset + x]
                if ((px ushr 24) >= 128) {
                    android.graphics.Color.colorToHSV(px, hsv)
                    val s = hsv[1]
                    val v = hsv[2]
                    if (v >= 0.15f) {
                        val score = s * (1f - abs(v - 0.58f))
                        if (score > fallbackScore) {
                            fallbackScore = score
                            fallbackArgb = px
                        }
                    }
                }
                x += stepX
            }
            y += stepY
        }
        fallbackArgb
            ?: palette.vibrantSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: palette.mutedSwatch?.rgb
    }.getOrNull()

    suspend fun saveCustomArtworkFromUri(
        context: Context,
        songIds: List<Long>,
        uri: Uri
    ): Map<Long, String> = withContext(Dispatchers.IO) {
        if (songIds.isEmpty()) return@withContext emptyMap()
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext emptyMap()
        val decoded = decodeSampledBitmapWithExif(bytes, 720) ?: return@withContext emptyMap()
        val outMap = HashMap<Long, String>(songIds.size)
        try {
            for (songId in songIds) {
                val dest = getCustomArtworkFile(context, songId)
                val tmp = File(customArtworkDir(context), "cover_${songId}.tmp")
                val saved = runCatching {
                    FileOutputStream(tmp).use { out ->
                        decoded.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    }
                    if (!tmp.renameTo(dest)) {
                        tmp.copyTo(dest, overwrite = true)
                        tmp.delete()
                    }
                    true
                }.getOrDefault(false)
                if (saved) {
                    outMap[songId] = dest.absolutePath
                    MikaPersistentCache.invalidatePrefix(context, CacheCategory.ARTWORK, "track_${songId}_")
                }
            }
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
        evictTargetedArtworkCaches(context, songIds)
        outMap
    }

    suspend fun clearCustomArtworkForSongs(context: Context, songIds: List<Long>) = withContext(Dispatchers.IO) {
        for (songId in songIds) {
            val file = getCustomArtworkFile(context, songId)
            if (file.exists()) file.delete()
            MikaPersistentCache.invalidatePrefix(context, CacheCategory.ARTWORK, "track_${songId}_")
        }
        evictTargetedArtworkCaches(context, songIds)
    }

    suspend fun invalidateArtworkCaches(
        context: Context,
        songIds: List<Long>,
        albumIds: List<Long> = emptyList()
    ) = withContext(Dispatchers.IO) {
        for (songId in songIds) {
            MikaPersistentCache.invalidatePrefix(context, CacheCategory.ARTWORK, "track_${songId}_")
        }
        for (albumId in albumIds.distinct().filter { it > 0L }) {
            MikaPersistentCache.invalidateKey(context, CacheCategory.ARTWORK, "album_${albumId}.jpg")
        }
        evictTargetedArtworkCaches(context, songIds)
    }

    private fun evictTargetedArtworkCaches(context: Context, songIds: List<Long>) {
        if (songIds.isEmpty()) return
        val idPrefixes = songIds.map { "${it}_" }
        val memKeys = paletteCache.snapshot().keys
        for (k in memKeys) {
            if (idPrefixes.any { k.startsWith(it) }) {
                paletteCache.remove(k)
                brightPaletteCache.remove(k)
            }
        }
        val coilPrefixes = songIds.map { "mika_track_${it}_" }
        runCatching {
            val mem = context.imageLoader.memoryCache
            if (mem != null) {
                mem.keys.filter { key -> coilPrefixes.any { key.key.startsWith(it) } }
                    .forEach { mem.remove(it) }
            }
        }
    }

    private fun decodeSampledBitmapWithExif(bytes: ByteArray, maxDim: Int): Bitmap? {
        val raw = decodeSampledBitmap(bytes, maxDim) ?: return null
        val orientation = parseJpegExifOrientation(bytes)
        if (orientation <= 1) return raw
        val matrix = Matrix()
        when (orientation) {
            2 -> matrix.setScale(-1f, 1f)
            3 -> matrix.setRotate(180f)
            4 -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            5 -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            6 -> matrix.setRotate(90f)
            7 -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            8 -> matrix.setRotate(-90f)
            else -> return raw
        }
        return runCatching {
            val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            if (rotated !== raw) raw.recycle()
            rotated
        }.getOrDefault(raw)
    }

    private fun parseJpegExifOrientation(data: ByteArray): Int {
        if (data.size < 12 || (data[0].toInt() and 0xFF) != 0xFF || (data[1].toInt() and 0xFF) != 0xD8) {
            return 1
        }
        var offset = 2
        while (offset + 4 < data.size) {
            val marker = data[offset].toInt() and 0xFF
            if (marker != 0xFF) break
            val type = data[offset + 1].toInt() and 0xFF
            offset += 2
            if (type == 0xD9 || type == 0xDA) break
            if (offset + 2 > data.size) break
            val segmentLen = ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
            if (segmentLen < 2 || offset + segmentLen > data.size) break
            if (type == 0xE1 && segmentLen >= 16) {
                val appStart = offset + 2
                if (data[appStart] == 'E'.code.toByte() &&
                    data[appStart + 1] == 'x'.code.toByte() &&
                    data[appStart + 2] == 'i'.code.toByte() &&
                    data[appStart + 3] == 'f'.code.toByte()
                ) {
                    val tiffStart = appStart + 6
                    if (tiffStart + 8 <= data.size) {
                        val littleEndian = data[tiffStart] == 'I'.code.toByte() && data[tiffStart + 1] == 'I'.code.toByte()
                        val bigEndian = data[tiffStart] == 'M'.code.toByte() && data[tiffStart + 1] == 'M'.code.toByte()
                        if (littleEndian || bigEndian) {
                            fun readShort(pos: Int): Int {
                                val b0 = data[pos].toInt() and 0xFF
                                val b1 = data[pos + 1].toInt() and 0xFF
                                return if (littleEndian) (b1 shl 8) or b0 else (b0 shl 8) or b1
                            }
                            fun readInt(pos: Int): Int {
                                val b0 = data[pos].toInt() and 0xFF
                                val b1 = data[pos + 1].toInt() and 0xFF
                                val b2 = data[pos + 2].toInt() and 0xFF
                                val b3 = data[pos + 3].toInt() and 0xFF
                                return if (littleEndian) (b3 shl 24) or (b2 shl 16) or (b1 shl 8) or b0
                                else (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
                            }
                            val firstIfdOffset = readInt(tiffStart + 4)
                            val ifdPos = tiffStart + firstIfdOffset
                            if (ifdPos >= tiffStart && ifdPos + 2 <= data.size) {
                                val entries = readShort(ifdPos)
                                for (i in 0 until entries) {
                                    val entryPos = ifdPos + 2 + i * 12
                                    if (entryPos + 12 > data.size) break
                                    val tag = readShort(entryPos)
                                    if (tag == 0x0112) {
                                        return readShort(entryPos + 8)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            offset += segmentLen
        }
        return 1
    }

    fun clearCache(context: Context): Long {
        paletteCache.evictAll()
        brightPaletteCache.evictAll()
        var freed = PerTrackArtworkCache.getCacheSizeBytes(context)
        PerTrackArtworkCache.clearAll(context)
        freed += MikaPersistentCache.clearCategory(context, CacheCategory.ARTWORK)
        val legacyDir = File(context.cacheDir, CACHE_DIR_NAME)
        if (legacyDir.exists()) {
            legacyDir.listFiles()?.forEach {
                freed += it.length()
                it.delete()
            }
        }
        return freed
    }

    fun getCacheSizeBytes(context: Context): Long {
        return PerTrackArtworkCache.getCacheSizeBytes(context) +
            MikaPersistentCache.calculateCategorySizeBytes(context, CacheCategory.ARTWORK)
    }

    suspend fun inspectArtworkDetails(context: Context, song: Song): ArtworkDetails =
        withContext(Dispatchers.IO) {
            runCatching {
                val customFile = getCustomArtworkFile(context, song.id)
                var width = 0
                var height = 0
                var sizeBytes = 0L
                var format = "JPEG"
                val sourceLabel: String

                if (customFile.exists() && customFile.length() > 0L) {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    runCatching { BitmapFactory.decodeFile(customFile.absolutePath, opts) }
                    width = opts.outWidth.coerceAtLeast(0)
                    height = opts.outHeight.coerceAtLeast(0)
                    sizeBytes = customFile.length()
                    sourceLabel = "Custom User Cover"
                } else {
                    val embedded = extractEmbeddedPictureBytes(context, song.contentUri, song.filePath)
                    if (embedded != null && embedded.isNotEmpty()) {
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        runCatching { BitmapFactory.decodeByteArray(embedded, 0, embedded.size, opts) }
                        width = opts.outWidth.coerceAtLeast(0)
                        height = opts.outHeight.coerceAtLeast(0)
                        sizeBytes = embedded.size.toLong()
                        format = opts.outMimeType?.substringAfterLast('/')?.uppercase() ?: "JPEG"
                        sourceLabel = "Embedded Track Tag"
                    } else {
                        width = 512
                        height = 512
                        sizeBytes = getCachedFileForTrack(context, song.id, song.dateModifiedSec)
                            .takeIf { it.exists() }?.length() ?: 0L
                        format = "Generated"
                        sourceLabel = "Mika Procedural Signature"
                    }
                }

                val colors = runCatching { extractBrightArtworkColors(context, song) }.getOrNull()
                val domHex = colors?.first?.let { colorToHex(it) } ?: "#3B82F6"
                val secHex = colors?.second?.let { colorToHex(it) } ?: "#06B6D4"
                ArtworkDetails(
                    width = width,
                    height = height,
                    format = format,
                    sizeBytes = sizeBytes,
                    sourceLabel = sourceLabel,
                    dominantHex = domHex,
                    secondaryHex = secHex
                )
            }.getOrElse {
                ArtworkDetails(
                    width = 512,
                    height = 512,
                    format = "JPEG",
                    sizeBytes = 0L,
                    sourceLabel = "Track Cover",
                    dominantHex = "#3B82F6",
                    secondaryHex = "#06B6D4"
                )
            }
        }

    private fun colorToHex(color: Color): String {
        val r = (color.red * 255f).toInt().coerceIn(0, 255)
        val g = (color.green * 255f).toInt().coerceIn(0, 255)
        val b = (color.blue * 255f).toInt().coerceIn(0, 255)
        return String.format(Locale.US, "#%02X%02X%02X", r, g, b)
    }

    suspend fun saveArtworkToMikaFolder(context: Context, song: Song): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeTitle = song.title.replace(Regex("[^a-zA-Z0-9._-]+"), "_")
                    .trim('_').ifBlank { "track_${song.id}" }
                val fileName = "${safeTitle}_${song.id}.jpg"
                val customFile = getCustomArtworkFile(context, song.id)
                val rawBytes: ByteArray = when {
                    customFile.exists() && customFile.length() > 0L -> customFile.readBytes()
                    else -> extractEmbeddedPictureBytes(context, song.contentUri, song.filePath)
                        ?: run {
                            val bmp = getOrExtractBitmap(context, song, 1024)
                                ?: SongFallbackArtworkGenerator.generate(song.toArtworkRequest(), 720)
                            val baos = java.io.ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.JPEG, 95, baos)
                            baos.toByteArray()
                        }
                }

                // Try primary external root /Mika/Artworks first
                val extRoot = runCatching {
                    @Suppress("DEPRECATION")
                    Environment.getExternalStorageDirectory()
                }.getOrNull()
                if (extRoot != null) {
                    val mikaArtDir = File(File(extRoot, "Mika"), "Artworks")
                    if (mikaArtDir.exists() || mikaArtDir.mkdirs()) {
                        if (mikaArtDir.canWrite()) {
                            val outFile = File(mikaArtDir, fileName)
                            FileOutputStream(outFile).use { it.write(rawBytes) }
                            return@runCatching "Internal Storage/Mika/Artworks/$fileName"
                        }
                    }
                }

                // Scoped storage MediaStore Pictures/Mika/Artworks on API 29+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/Mika/Artworks"
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        resolver.openOutputStream(uri)?.use { it.write(rawBytes) }
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                        return@runCatching "Pictures/Mika/Artworks/$fileName"
                    }
                }

                // App-private fallback
                val fallbackDir = File(File(context.getExternalFilesDir(null) ?: context.filesDir, "Mika"), "Artworks")
                if (!fallbackDir.exists()) fallbackDir.mkdirs()
                val fallbackFile = File(fallbackDir, fileName)
                FileOutputStream(fallbackFile).use { it.write(rawBytes) }
                fallbackFile.absolutePath
            }
        }
}

class TrackArtworkKeyer : Keyer<TrackArtworkRequest> {
    override fun key(data: TrackArtworkRequest, options: Options): String {
        val targetBucket = when (val w = options.size.width) {
            is Dimension.Pixels -> if (w.px <= 220) "sm" else "lg"
            else -> "lg"
        }
        val groupSegment = if (data.groupByAlbum && data.albumId > 0L) "grp_${data.albumId}" else "trk"
        return "mika_track_${data.resolvedKey()}_${data.dateModifiedSec}_${data.tagRevision}_${groupSegment}_$targetBucket"
    }
}

class TrackArtworkFetcher(
    private val context: Context,
    private val request: TrackArtworkRequest,
    private val targetMaxDim: Int
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val bitmap = withContext(Dispatchers.IO) {
            ArtworkManager.getOrExtractBitmapLocked(
                context = context,
                req = request,
                maxDimension = targetMaxDim,
                groupByAlbum = request.groupByAlbum
            )
        } ?: return null

        return DrawableResult(
            drawable = bitmap.toDrawable(context.resources),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    class Factory(private val context: Context) : Fetcher.Factory<TrackArtworkRequest> {
        override fun create(
            data: TrackArtworkRequest,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher {
            val px = (options.size.width as? Dimension.Pixels)?.px ?: 600
            val targetDim = if (px <= 220) 200 else 720
            return TrackArtworkFetcher(context, data, targetDim)
        }
    }
}

object SongFallbackArtworkGenerator {

    private val palettePairs = listOf(
        0xFF0F294A.toInt() to 0xFF1E88FF.toInt(),
        0xFF0A2E36.toInt() to 0xFF06B6D4.toInt(),
        0xFF1E1B4B.toInt() to 0xFF6366F1.toInt(),
        0xFF2E1065.toInt() to 0xFFA855F7.toInt(),
        0xFF4C0519.toInt() to 0xFFF43F5E.toInt(),
        0xFF064E3B.toInt() to 0xFF10B981.toInt(),
        0xFF451A03.toInt() to 0xFFF59E0B.toInt(),
        0xFF134E4A.toInt() to 0xFF2DD4BF.toInt(),
        0xFF3B0764.toInt() to 0xFFEC4899.toInt(),
        0xFF172554.toInt() to 0xFF38BDF8.toInt(),
        0xFF31102F.toInt() to 0xFFE11D48.toInt(),
        0xFF111827.toInt() to 0xFF3B82F6.toInt()
    )

    data class VisualSignature(
        val paletteIndex: Int,
        val darkColor: Int,
        val brightColor: Int,
        val angleMode: Int,
        val initials: String
    )

    fun deriveVisualSignature(req: TrackArtworkRequest): VisualSignature {
        val seed = (req.songId * 31L) xor req.title.hashCode().toLong() xor req.filePath.hashCode().toLong()
        val idx = abs(seed % palettePairs.size).toInt()
        val (darkColor, brightColor) = palettePairs[idx]
        val angleMode = abs((seed shr 4) % 4).toInt()
        val initials = req.title
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifEmpty { "M" }
        return VisualSignature(idx, darkColor, brightColor, angleMode, initials)
    }

    fun generate(req: TrackArtworkRequest, size: Int = 512): Bitmap {
        val seed = (req.songId * 31L) xor req.title.hashCode().toLong() xor req.filePath.hashCode().toLong()
        val sig = deriveVisualSignature(req)
        val darkColor = sig.darkColor
        val brightColor = sig.brightColor

        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = size.toFloat()
        val h = size.toFloat()

        val (x0, y0, x1, y1) = when (sig.angleMode) {
            0 -> listOf(0f, 0f, w, h)
            1 -> listOf(w, 0f, 0f, h)
            2 -> listOf(0f, h * 0.5f, w, h * 0.5f)
            else -> listOf(w * 0.5f, 0f, w * 0.5f, h)
        }

        // Smooth ambient deep gradient backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x0, y0, x1, y1, darkColor, brightColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Subtle atmospheric corner vignette glow
        val glowCx = w * (0.30f + (abs(seed % 40) / 100f))
        val glowCy = h * (0.28f + (abs((seed shr 6) % 40) / 100f))
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                glowCx, glowCy, w * 0.72f,
                intArrayOf(0x42FFFFFF, 0x00FFFFFF),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(glowCx, glowCy, w * 0.72f, orbPaint)

        // Center minimalist vinyl disc + soft frosted translucent core
        val center = w / 2f
        val discOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x26000000
        }
        canvas.drawCircle(center, center, w * 0.30f, discOuterPaint)

        val discStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x44FFFFFF
            strokeWidth = w * 0.010f
        }
        canvas.drawCircle(center, center, w * 0.30f, discStrokePaint)

        // Inner thin vinyl groove
        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x24FFFFFF
            strokeWidth = w * 0.006f
        }
        canvas.drawCircle(center, center, w * 0.22f, groovePaint)

        // Frosted centerpiece emblem with harmonic 5-bar pulse
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x2EFFFFFF
        }
        canvas.drawCircle(center, center, w * 0.145f, labelPaint)

        val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xEBFFFFFF.toInt()
            strokeCap = Paint.Cap.ROUND
            strokeWidth = w * 0.022f
        }
        val heights = floatArrayOf(0.036f, 0.068f, 0.095f, 0.068f, 0.036f)
        val spacing = w * 0.036f
        val baseStartX = center - spacing * 2f
        for (i in heights.indices) {
            val bx = baseStartX + i * spacing
            val halfBar = w * heights[i]
            canvas.drawLine(bx, center - halfBar, bx, center + halfBar, eqPaint)
        }

        return bitmap
    }
}
