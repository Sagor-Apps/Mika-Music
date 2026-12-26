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
import dev.sagor.mika.cache.CacheStorage
import dev.sagor.mika.cache.MikaPersistentCache
import dev.sagor.mika.cache.MikaPersistentCache.CacheCategory
import dev.sagor.mika.cache.PerTrackArtworkCache
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.computeTrackKey
import dev.sagor.mika.model.isVideoTrack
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
    var uniqueArtworkHashEnabled: Boolean = true

    fun cacheDir(context: Context): File =
        MikaPersistentCache.categoryDir(context, CacheCategory.ARTWORK)

    fun getCachedFileForAlbum(context: Context, albumId: Long): File {
        return MikaPersistentCache.getDirectFile(context, CacheCategory.ARTWORK, "album_${albumId}.jpg")
    }

    fun buildSongArtworkRequest(
        context: Context,
        song: Song,
        targetDim: Int,
        groupByAlbum: Boolean = false,
        crossfade: Boolean = false
    ): coil.request.ImageRequest {
        val safeDim = targetDim.coerceIn(64, PerTrackArtworkCache.FULL_MAX_DIM_PX)
        val isVideo = song.isVideoTrack()
        val data: Any = if (isVideo) {
            VideoScanner.getValidCachedThumbnailFile(context, song.contentUri)
                ?: song.toArtworkRequest(groupByAlbum = false)
        } else {
            song.toArtworkRequest(groupByAlbum = groupByAlbum)
        }
        return coil.request.ImageRequest.Builder(context)
            .data(data)
            .allowHardware(false)
            .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
            .diskCachePolicy(coil.request.CachePolicy.DISABLED)
            .size(coil.size.Size(safeDim, safeDim))
            .crossfade(crossfade)
            .build()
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

            val preferThumb = maxDimension <= PerTrackArtworkCache.THUMB_BUCKET_THRESHOLD_PX
            val cachedWebp = if (preferThumb && (!groupByAlbum || req.albumId <= 0L)) {
                PerTrackArtworkCache.thumbArtworkFileIfExists(context, trackKey)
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
        val preferThumb = maxDimension <= PerTrackArtworkCache.THUMB_BUCKET_THRESHOLD_PX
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

            val cachedWebp = if (preferThumb && (!groupByAlbum || req.albumId <= 0L)) {
                PerTrackArtworkCache.thumbArtworkFileIfExists(context, trackKey)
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

        var extractedEmbeddedBytes: ByteArray? = null
        val embeddedBytes = if (groupByAlbum) null else extractEmbeddedPictureBytes(context, req.contentUri, req.filePath)
        val extractedBitmap: Bitmap? = if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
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
        } else if (groupByAlbum && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && req.contentUri.isNotBlank()) {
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
        } else if (!preferThumb && artworkCacheEnabled) {
            // Last resort for large requests only when source audio fails to decode
            PerTrackArtworkCache.thumbArtworkFileIfExists(context, trackKey)?.let { thumbFile ->
                decodeFileSampled(thumbFile.absolutePath, maxDimension)?.let(::asSoftwareBitmap)
            }
        } else {
            null
        }

        if (extractedBitmap == null) {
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
                        val fullBmp = PerTrackArtworkCache.ensureSoftwareScaled(
                            persistCopy,
                            PerTrackArtworkCache.FULL_MAX_DIM_PX
                        ) ?: return@runCatching
                        try {
                            albumFile.parentFile?.mkdirs()
                            FileOutputStream(albumFile).use { out ->
                                fullBmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
                            }
                        } finally {
                            if (fullBmp !== persistCopy && !fullBmp.isRecycled) fullBmp.recycle()
                            if (!persistCopy.isRecycled) persistCopy.recycle()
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

            // v2 cache key forces re-extraction with the continuous hue-cluster engine
            val diskKey = "art_color_v2_$cacheKey"
            MikaPersistentCache.withKeyLock(CacheCategory.METADATA, diskKey) {
                val memDeep = paletteCache.get(cacheKey)
                val memBright = brightPaletteCache.get(cacheKey)
                if (memDeep != null && memBright != null) {
                    return@withKeyLock ArtworkColorBundle(memDeep, memBright)
                }

                val persistedBytes = MikaPersistentCache.getBytes(context, CacheCategory.METADATA, diskKey)
                if (persistedBytes != null && persistedBytes.size == 8) {
                    val (seedPrimary, seedSecondary) = DataInputStream(ByteArrayInputStream(persistedBytes)).use {
                        it.readInt() to it.readInt()
                    }
                    val soft = deriveSoftPairFromSeeds(seedPrimary, seedSecondary).also { paletteCache.put(cacheKey, it) }
                    val bright = deriveBrightPairFromSeeds(seedPrimary, seedSecondary).also { brightPaletteCache.put(cacheKey, it) }
                    return@withKeyLock ArtworkColorBundle(soft, bright)
                }

                val bitmap = getOrExtractBitmap(context, song, 192) ?: return@withKeyLock null
                val (seedPrimary, seedSecondary) = extractAccurateSeedPairArgb(bitmap) ?: return@withKeyLock null

                val seedBytes = ByteArrayOutputStream(8).also { baos ->
                    DataOutputStream(baos).use {
                        it.writeInt(seedPrimary)
                        it.writeInt(seedSecondary)
                    }
                }.toByteArray()
                MikaPersistentCache.putBytes(context, CacheCategory.METADATA, diskKey, seedBytes)

                val softResult = deriveSoftPairFromSeeds(seedPrimary, seedSecondary).also {
                    paletteCache.put(cacheKey, it)
                }
                val brightResult = deriveBrightPairFromSeeds(seedPrimary, seedSecondary).also {
                    brightPaletteCache.put(cacheKey, it)
                }
                ArtworkColorBundle(softResult, brightResult)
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

    /**
     * Derives lighter, softer harmonic shades from each track's true extracted seeds
     * instead of muddy/dark crushed values, preserving per-track hue fidelity app-wide.
     */
    private fun deriveSoftPairFromSeeds(primarySeed: Int, secondarySeed: Int): Pair<Color, Color> {
        val hsv1 = FloatArray(3)
        val hsv2 = FloatArray(3)
        android.graphics.Color.colorToHSV(primarySeed, hsv1)
        android.graphics.Color.colorToHSV(secondarySeed, hsv2)

        val isMono1 = hsv1[1] < 0.08f
        val isMono2 = hsv2[1] < 0.08f

        val sat1 = if (isMono1) (hsv1[1] * 1.15f).coerceIn(0.05f, 0.14f) else hsv1[1].coerceIn(0.28f, 0.64f)
        val val1 = if (isMono1) hsv1[2].coerceIn(0.46f, 0.64f) else hsv1[2].coerceIn(0.52f, 0.72f)

        val sat2 = if (isMono2) (hsv2[1] * 1.10f).coerceIn(0.05f, 0.14f) else hsv2[1].coerceIn(0.24f, 0.56f)
        val val2 = if (isMono2) hsv2[2].coerceIn(0.40f, 0.58f) else hsv2[2].coerceIn(0.44f, 0.64f)

        val softPrimary = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv1[0], sat1, val1)))
        val softSecondary = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv2[0], sat2, val2)))
        return softPrimary to softSecondary
    }

    private fun deriveBrightPairFromSeeds(primarySeed: Int, secondarySeed: Int): Pair<Color, Color> {
        val hsv1 = FloatArray(3)
        val hsv2 = FloatArray(3)
        android.graphics.Color.colorToHSV(primarySeed, hsv1)
        android.graphics.Color.colorToHSV(secondarySeed, hsv2)

        val isMono1 = hsv1[1] < 0.08f
        val isMono2 = hsv2[1] < 0.08f

        val sat1 = if (isMono1) (hsv1[1] * 1.2f).coerceIn(0.06f, 0.16f) else hsv1[1].coerceIn(0.34f, 0.78f)
        val val1 = hsv1[2].coerceIn(0.62f, 0.90f)

        val sat2 = if (isMono2) (hsv2[1] * 1.15f).coerceIn(0.06f, 0.16f) else hsv2[1].coerceIn(0.28f, 0.68f)
        val val2 = hsv2[2].coerceIn(0.58f, 0.92f)

        val primaryColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv1[0], sat1, val1)))
        val secondaryColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv2[0], sat2, val2)))
        return primaryColor to secondaryColor
    }

    /**
     * High-resolution continuous color extraction using a 72-bin circularly smoothed hue
     * histogram (5° precision) and weighted circular mean inside each winning cluster.
     * Avoids the coarse quantization that collapses distinct covers into 10–15 repeated colors.
     */
    private fun extractAccurateSeedPairArgb(bitmap: Bitmap): Pair<Int, Int>? = runCatching {
        val safeBitmap = asSoftwareBitmap(bitmap) ?: return@runCatching null
        val targetDim = 64
        val scaled = if (safeBitmap.width > targetDim || safeBitmap.height > targetDim) {
            val scale = targetDim.toFloat() / maxOf(safeBitmap.width, safeBitmap.height).toFloat()
            val tw = (safeBitmap.width * scale).toInt().coerceAtLeast(1)
            val th = (safeBitmap.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(safeBitmap, tw, th, true)
        } else {
            safeBitmap
        }
        val shouldRecycleScaled = scaled !== safeBitmap
        try {
            val w = scaled.width
            val h = scaled.height
            if (w <= 0 || h <= 0 || scaled.isRecycled) return@runCatching null

            val totalPixels = w * h
            val pixels = IntArray(totalPixels)
            scaled.getPixels(pixels, 0, w, 0, 0, w, h)

            val bins = 72 // 5-degree hue resolution
            val binWeight = FloatArray(bins)
            val hsv = FloatArray(3)

            var neutralCount = 0
            var neutralR = 0.0
            var neutralG = 0.0
            var neutralB = 0.0
            var chromaticWeightSum = 0.0

            val cx = (w - 1) * 0.5f
            val cy = (h - 1) * 0.5f
            val maxDist = kotlin.math.sqrt(cx * cx + cy * cy).coerceAtLeast(1f)

            for (y in 0 until h) {
                val rowOff = y * w
                val dy = y - cy
                for (x in 0 until w) {
                    val px = pixels[rowOff + x]
                    val a = px ushr 24
                    if (a < 128) continue

                    val r = (px shr 16) and 0xFF
                    val g = (px shr 8) and 0xFF
                    val b = px and 0xFF

                    android.graphics.Color.colorToHSV(px, hsv)
                    val hue = hsv[0]
                    val sat = hsv[1]
                    val value = hsv[2]

                    // Skip pure black / near-white blown-out pixels
                    if (value < 0.09f || (value > 0.96f && sat < 0.12f)) continue

                    // Subtle center weighting favors album artwork subjects over plain borders
                    val dx = x - cx
                    val distRatio = kotlin.math.sqrt(dx * dx + dy * dy) / maxDist
                    val centerWeight = 1.18f - 0.36f * distRatio

                    if (sat < 0.10f) {
                        neutralCount++
                        neutralR += r
                        neutralG += g
                        neutralB += b
                        continue
                    }

                    // Continuous perceptual weight: rewards visible mid-to-vivid tones without clipping
                    val satWeight = sat * (0.65f + 0.55f * (1f - abs(sat - 0.68f)))
                    val valWeight = (1f - abs(value - 0.56f) * 1.15f).coerceIn(0.24f, 1.0f)
                    val wPx = satWeight * valWeight * centerWeight

                    val bin = ((hue / 5f).toInt()).coerceIn(0, bins - 1)
                    binWeight[bin] += wPx
                    chromaticWeightSum += wPx
                }
            }

            // Purely monochrome artwork: return its exact neutral shade + subtle cool/warm twin
            if (chromaticWeightSum < 4.0) {
                if (neutralCount > 0) {
                    val avgR = (neutralR / neutralCount).toInt().coerceIn(0, 255)
                    val avgG = (neutralG / neutralCount).toInt().coerceIn(0, 255)
                    val avgB = (neutralB / neutralCount).toInt().coerceIn(0, 255)
                    val primary = android.graphics.Color.rgb(avgR, avgG, avgB)
                    val nhsv = FloatArray(3)
                    android.graphics.Color.colorToHSV(primary, nhsv)
                    val secondary = android.graphics.Color.HSVToColor(
                        floatArrayOf(
                            (nhsv[0] + 18f) % 360f,
                            (nhsv[1] + 0.04f).coerceAtMost(0.16f),
                            (nhsv[2] * 0.88f).coerceIn(0.32f, 0.72f)
                        )
                    )
                    return@runCatching primary to secondary
                }
                return@runCatching null
            }

            // Circularly smooth histogram so narrow hue peaks merge naturally
            val smoothed = FloatArray(bins)
            val kernel = floatArrayOf(0.12f, 0.22f, 0.32f, 0.22f, 0.12f)
            for (i in 0 until bins) {
                var acc = 0f
                for (k in -2..2) {
                    val idx = (i + k + bins) % bins
                    acc += binWeight[idx] * kernel[k + 2]
                }
                smoothed[i] = acc
            }

            // Find primary peak bin
            var primaryBin = 0
            var primaryPeak = -1f
            for (i in 0 until bins) {
                if (smoothed[i] > primaryPeak) {
                    primaryPeak = smoothed[i]
                    primaryBin = i
                }
            }

            fun circularHueDiffDeg(a: Float, b: Float): Float {
                val d = abs(a - b)
                return if (d > 180f) 360f - d else d
            }

            fun computeClusterColor(centerBin: Int, halfWidthDeg: Float): Int {
                val centerHue = centerBin * 5f + 2.5f
                var sumWeight = 0.0
                var sumSin = 0.0
                var sumCos = 0.0
                var sumSat = 0.0
                var sumVal = 0.0

                for (i in 0 until totalPixels) {
                    val px = pixels[i]
                    if ((px ushr 24) < 128) continue
                    android.graphics.Color.colorToHSV(px, hsv)
                    val s = hsv[1]
                    val v = hsv[2]
                    if (s < 0.10f || v < 0.09f || (v > 0.96f && s < 0.12f)) continue
                    val dHue = circularHueDiffDeg(hsv[0], centerHue)
                    if (dHue <= halfWidthDeg) {
                        val falloff = 1.0 - (dHue / (halfWidthDeg + 4f)).toDouble()
                        val wt = falloff * s.toDouble() * (0.45 + 0.55 * (1.0 - abs(v - 0.56f)))
                        val rad = Math.toRadians(hsv[0].toDouble())
                        sumSin += kotlin.math.sin(rad) * wt
                        sumCos += kotlin.math.cos(rad) * wt
                        sumSat += s * wt
                        sumVal += v * wt
                        sumWeight += wt
                    }
                }
                if (sumWeight <= 0.0001) {
                    return android.graphics.Color.HSVToColor(floatArrayOf(centerHue, 0.50f, 0.62f))
                }
                var meanHue = Math.toDegrees(kotlin.math.atan2(sumSin, sumCos)).toFloat()
                if (meanHue < 0f) meanHue += 360f
                val meanSat = (sumSat / sumWeight).toFloat().coerceIn(0.10f, 0.95f)
                val meanVal = (sumVal / sumWeight).toFloat().coerceIn(0.18f, 0.95f)
                return android.graphics.Color.HSVToColor(floatArrayOf(meanHue, meanSat, meanVal))
            }

            val primarySeed = computeClusterColor(primaryBin, 18f)
            val primaryHue = FloatArray(3).also { android.graphics.Color.colorToHSV(primarySeed, it) }[0]

            // Find a distinct secondary peak cluster >= 35° away if prominent enough
            var secondaryBin = -1
            var secondaryPeak = primaryPeak * 0.14f
            for (i in 0 until bins) {
                val candHue = i * 5f + 2.5f
                if (circularHueDiffDeg(candHue, primaryHue) >= 35f && smoothed[i] > secondaryPeak) {
                    secondaryPeak = smoothed[i]
                    secondaryBin = i
                }
            }

            val secondarySeed = if (secondaryBin >= 0) {
                computeClusterColor(secondaryBin, 18f)
            } else {
                val pHsv = FloatArray(3).also { android.graphics.Color.colorToHSV(primarySeed, it) }
                val shift = if (pHsv[0] in 30f..200f) 22f else -22f
                android.graphics.Color.HSVToColor(
                    floatArrayOf(
                        (pHsv[0] + shift + 360f) % 360f,
                        (pHsv[1] * 0.88f).coerceIn(0.14f, 0.78f),
                        (pHsv[2] * 0.96f).coerceIn(0.42f, 0.86f)
                    )
                )
            }
            primarySeed to secondarySeed
        } finally {
            if (shouldRecycleScaled && !scaled.isRecycled) scaled.recycle()
        }
    }.getOrNull()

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
                var width = 0
                var height = 0
                var sizeBytes = 0L
                var format = "JPEG"
                val sourceLabel: String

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
                    sizeBytes = PerTrackArtworkCache.thumbArtworkFileIfExists(context, song.resolvedTrackKey())
                        ?.length() ?: 0L
                    format = "Generated"
                    sourceLabel = "Mika Procedural Signature"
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
                val rawBytes: ByteArray = extractEmbeddedPictureBytes(context, song.contentUri, song.filePath)
                    ?: run {
                        val bmp = getOrExtractBitmap(context, song, 1024)
                            ?: SongFallbackArtworkGenerator.generate(song.toArtworkRequest(), 720)
                        val baos = java.io.ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, 95, baos)
                        baos.toByteArray()
                    }

                val outDir = CacheStorage.exportedArtworksDir(context)
                val outFile = File(outDir, fileName)
                FileOutputStream(outFile).use { it.write(rawBytes) }
                outFile.absolutePath
            }
        }
}

class TrackArtworkKeyer : Keyer<TrackArtworkRequest> {
    override fun key(data: TrackArtworkRequest, options: Options): String {
        val targetBucket = when (val w = options.size.width) {
            is Dimension.Pixels -> if (w.px <= PerTrackArtworkCache.THUMB_BUCKET_THRESHOLD_PX) "sm" else "lg"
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
            val targetDim = px.coerceIn(64, PerTrackArtworkCache.FULL_MAX_DIM_PX)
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
