package dev.sagor.mika.cache

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import dev.sagor.mika.data.db.MikaDao
import dev.sagor.mika.data.db.TrackExtractionResult
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.computeTrackKey
import dev.sagor.mika.model.isVideoTrack
import java.io.File
import java.io.FileOutputStream

object PerTrackArtworkCache {
    const val CURRENT_CACHE_VERSION = 1
    const val FULL_MAX_DIM_PX = 720
    const val THUMB_MAX_DIM_PX = 200
    private const val WEBP_QUALITY = 85

    private const val DIR_FULL = "artwork_full"
    private const val DIR_THUMB = "artwork_thumb"
    private const val FILE_VERSION = "cache_version.txt"

    private val versionLock = Any()

    fun fullDir(context: Context): File = File(CacheStorage.baseDir(context), DIR_FULL)

    fun thumbDir(context: Context): File = File(CacheStorage.baseDir(context), DIR_THUMB)

    fun versionFile(context: Context): File = File(CacheStorage.baseDir(context), FILE_VERSION)

    fun fullArtworkFile(context: Context, trackKey: String): File =
        File(fullDir(context), "${sanitizeKey(trackKey)}.webp")

    fun thumbArtworkFile(context: Context, trackKey: String): File =
        File(thumbDir(context), "${sanitizeKey(trackKey)}.webp")

    fun fullArtworkFileIfExists(context: Context, trackKey: String): File? {
        if (trackKey.isBlank()) return null
        val f = fullArtworkFile(context, trackKey)
        return if (f.isFile && f.length() > 0L) f else null
    }

    fun thumbArtworkFileIfExists(context: Context, trackKey: String): File? {
        if (trackKey.isBlank()) return null
        val f = thumbArtworkFile(context, trackKey)
        return if (f.isFile && f.length() > 0L) f else null
    }

    suspend fun ensureCacheVersionReady(context: Context, dao: MikaDao? = null) {
        val resetNeeded = synchronized(versionLock) {
            val vFile = versionFile(context)
            val existingVersion = if (vFile.isFile) {
                runCatching { vFile.readText().trim().toIntOrNull() }.getOrNull()
            } else {
                null
            }
            if (existingVersion != CURRENT_CACHE_VERSION) {
                fullDir(context).deleteRecursively()
                thumbDir(context).deleteRecursively()
                fullDir(context).mkdirs()
                thumbDir(context).mkdirs()
                writeAtomicText(vFile, CURRENT_CACHE_VERSION.toString())
                true
            } else {
                fullDir(context).mkdirs()
                thumbDir(context).mkdirs()
                false
            }
        }
        if (resetNeeded && dao != null) {
            runCatching { dao.resetArtworkExtractionFlags() }
        }
    }

    fun ensureCacheVersionSync(context: Context): Boolean {
        return synchronized(versionLock) {
            val vFile = versionFile(context)
            val existingVersion = if (vFile.isFile) {
                runCatching { vFile.readText().trim().toIntOrNull() }.getOrNull()
            } else {
                null
            }
            if (existingVersion != CURRENT_CACHE_VERSION) {
                fullDir(context).deleteRecursively()
                thumbDir(context).deleteRecursively()
                fullDir(context).mkdirs()
                thumbDir(context).mkdirs()
                writeAtomicText(vFile, CURRENT_CACHE_VERSION.toString())
                true
            } else {
                fullDir(context).mkdirs()
                thumbDir(context).mkdirs()
                false
            }
        }
    }

    fun deleteTrackArtwork(context: Context, trackKey: String) {
        if (trackKey.isBlank()) return
        runCatching { fullArtworkFile(context, trackKey).delete() }
        runCatching { thumbArtworkFile(context, trackKey).delete() }
    }

    fun deleteTrackArtwork(
        context: Context,
        trackKey: String,
        filePath: String,
        contentUri: String,
        songId: Long
    ) {
        val resolved = trackKey.ifBlank { computeTrackKey(filePath, contentUri, songId) }
        deleteTrackArtwork(context, resolved)
    }

    fun getCacheSizeBytes(context: Context): Long {
        var total = 0L
        fullDir(context).listFiles()?.forEach { file ->
            if (file.isFile) total += file.length()
        }
        thumbDir(context).listFiles()?.forEach { file ->
            if (file.isFile) total += file.length()
        }
        return total
    }

    fun clearAll(context: Context) {
        synchronized(versionLock) {
            fullDir(context).deleteRecursively()
            thumbDir(context).deleteRecursively()
            fullDir(context).mkdirs()
            thumbDir(context).mkdirs()
            writeAtomicText(versionFile(context), CURRENT_CACHE_VERSION.toString())
        }
    }

    fun writeCustomArtworkForTrack(
        context: Context,
        trackKey: String,
        imageBytes: ByteArray
    ): Boolean {
        if (trackKey.isBlank() || imageBytes.isEmpty()) return false
        ensureCacheVersionSync(context)
        val fullBmp = decodeSampledBitmap(imageBytes, FULL_MAX_DIM_PX) ?: return false
        return persistFullAndThumb(context, trackKey, fullBmp)
    }

    fun writeBitmapForTrack(
        context: Context,
        trackKey: String,
        sourceBitmap: Bitmap
    ): Boolean {
        if (trackKey.isBlank() || sourceBitmap.isRecycled) return false
        ensureCacheVersionSync(context)
        val fullBmp = ensureSoftwareScaled(sourceBitmap, FULL_MAX_DIM_PX) ?: return false
        return persistFullAndThumb(
            context = context,
            trackKey = trackKey,
            fullBitmap = fullBmp,
            recycleFull = fullBmp !== sourceBitmap
        )
    }

    fun extractTrackAndPersist(
        context: Context,
        song: Song,
        isArtworkCleared: Boolean = false
    ): TrackExtractionResult {
        ensureCacheVersionSync(context)
        val trackKey = song.resolvedTrackKey()
        val now = System.currentTimeMillis()

        if (isArtworkCleared) {
            deleteTrackArtwork(context, trackKey)
            return TrackExtractionResult(
                songId = song.id,
                trackKey = trackKey,
                albumArtist = song.albumArtist,
                bitrate = song.bitrate,
                genre = song.genre,
                year = song.year,
                trackNumber = song.trackNumber,
                hasArtwork = false,
                artworkExtracted = true,
                extractedAt = now
            )
        }

        var albumArtist = song.albumArtist
        var bitrate = song.bitrate
        var genre = song.genre
        var year = song.year
        var trackNumber = song.trackNumber
        var candidateBitmap: Bitmap? = null

        // Priority 1: User-assigned custom artwork per track
        val customArtFile = File(File(context.filesDir, "custom_artwork"), "cover_${song.id}.jpg")
        if (customArtFile.isFile && customArtFile.length() > 0L) {
            candidateBitmap = decodeSampledBitmapFromFile(customArtFile, FULL_MAX_DIM_PX)
        }

        // Priority 2: Embedded metadata & artwork/frame via single MediaMetadataRetriever pass
        val retriever = MediaMetadataRetriever()
        val opened = try {
            val file = song.filePath.takeIf { it.isNotBlank() }?.let(::File)
            if (file != null && file.isFile && file.canRead()) {
                retriever.setDataSource(file.absolutePath)
                true
            } else if (song.contentUri.isNotBlank()) {
                retriever.setDataSource(context, Uri.parse(song.contentUri))
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }

        if (opened) {
            try {
                if (albumArtist.isBlank()) {
                    albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                        ?.trim()
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        .orEmpty()
                }
                if (bitrate <= 0) {
                    bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                        ?.trim()
                        ?.toIntOrNull()
                        ?: 0
                }
                if (genre.isBlank()) {
                    genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                        ?.trim()
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" && it != "null" }
                        .orEmpty()
                }
                if (year <= 0) {
                    val rawYear = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.trim().orEmpty()
                    year = Regex("""\d{4}""").find(rawYear)?.value?.toIntOrNull() ?: 0
                }
                if (trackNumber <= 0) {
                    trackNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                        ?.substringBefore('/')
                        ?.trim()
                        ?.toIntOrNull()
                        ?: 0
                }

                if (candidateBitmap == null) {
                    if (song.isVideoTrack()) {
                        val targetUs = if (song.durationMs > 2_000L) {
                            (song.durationMs * 1000L) / 5L
                        } else {
                            0L
                        }
                        val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                            runCatching {
                                retriever.getScaledFrameAtTime(
                                    targetUs,
                                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                                    FULL_MAX_DIM_PX,
                                    FULL_MAX_DIM_PX
                                )
                            }.getOrNull() ?: runCatching {
                                retriever.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            }.getOrNull()
                        } else {
                            runCatching {
                                retriever.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            }.getOrNull()
                        }
                        if (frame != null) {
                            candidateBitmap = ensureSoftwareScaled(frame, FULL_MAX_DIM_PX)
                            if (candidateBitmap !== frame && !frame.isRecycled) {
                                frame.recycle()
                            }
                        }
                    } else {
                        val embeddedBytes = runCatching { retriever.embeddedPicture }.getOrNull()
                        if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
                            candidateBitmap = decodeSampledBitmap(embeddedBytes, FULL_MAX_DIM_PX)
                        }
                    }
                }
            } catch (_: Throwable) {
                // Keep gracefully extracted partial fields
            } finally {
                runCatching { retriever.release() }
            }
        } else {
            runCatching { retriever.release() }
        }

        // Priority 3: API 29+ per-item ContentResolver.loadThumbnail (strictly per-URI, no album lookup)
        if (candidateBitmap == null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            song.contentUri.isNotBlank()
        ) {
            val loaded = runCatching {
                context.contentResolver.loadThumbnail(
                    Uri.parse(song.contentUri),
                    Size(FULL_MAX_DIM_PX, FULL_MAX_DIM_PX),
                    null
                )
            }.getOrNull()
            if (loaded != null) {
                candidateBitmap = ensureSoftwareScaled(loaded, FULL_MAX_DIM_PX)
                if (candidateBitmap !== loaded && !loaded.isRecycled) {
                    loaded.recycle()
                }
            }
        }

        // Priority 4: Persist strictly per-track WebPs, or record hasArtwork = false with NO placeholder file
        val saved = if (candidateBitmap != null) {
            persistFullAndThumb(context, trackKey, candidateBitmap)
        } else {
            deleteTrackArtwork(context, trackKey)
            false
        }

        return TrackExtractionResult(
            songId = song.id,
            trackKey = trackKey,
            albumArtist = albumArtist,
            bitrate = bitrate,
            genre = genre,
            year = year,
            trackNumber = trackNumber,
            hasArtwork = saved,
            artworkExtracted = true,
            extractedAt = now
        )
    }

    fun decodeSampledBitmap(bytes: ByteArray, maxDimPx: Int): Bitmap? {
        if (bytes.isEmpty()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            val sampleSize = computeInSampleSize(srcW, srcH, maxDimPx)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return null
            val scaled = ensureSoftwareScaled(decoded, maxDimPx)
            if (scaled !== decoded && !decoded.isRecycled) {
                decoded.recycle()
            }
            scaled
        }.getOrNull()
    }

    fun decodeSampledBitmapFromFile(file: File, maxDimPx: Int): Bitmap? {
        if (!file.isFile || file.length() <= 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            val sampleSize = computeInSampleSize(srcW, srcH, maxDimPx)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                ?: return null
            val scaled = ensureSoftwareScaled(decoded, maxDimPx)
            if (scaled !== decoded && !decoded.isRecycled) {
                decoded.recycle()
            }
            scaled
        }.getOrNull()
    }

    private fun persistFullAndThumb(
        context: Context,
        trackKey: String,
        fullBitmap: Bitmap,
        recycleFull: Boolean = true
    ): Boolean {
        val fullDest = fullArtworkFile(context, trackKey)
        val thumbDest = thumbArtworkFile(context, trackKey)
        var thumbBitmap: Bitmap? = null
        return try {
            val wroteFull = writeWebpAtomic(fullDest, fullBitmap)
            thumbBitmap = ensureSoftwareScaled(fullBitmap, THUMB_MAX_DIM_PX)
            val wroteThumb = if (thumbBitmap != null) {
                writeWebpAtomic(thumbDest, thumbBitmap)
            } else {
                false
            }
            wroteFull && wroteThumb
        } catch (_: Throwable) {
            deleteTrackArtwork(context, trackKey)
            false
        } finally {
            if (thumbBitmap != null && thumbBitmap !== fullBitmap && !thumbBitmap.isRecycled) {
                thumbBitmap.recycle()
            }
            if (recycleFull && !fullBitmap.isRecycled) {
                fullBitmap.recycle()
            }
        }
    }

    private fun ensureSoftwareScaled(source: Bitmap, maxDimPx: Int): Bitmap? {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return null
        val sw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        } else {
            source
        }
        val maxSide = maxOf(sw.width, sw.height)
        if (maxSide <= maxDimPx) return sw
        val ratio = maxDimPx.toFloat() / maxSide.toFloat()
        val targetW = (sw.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (sw.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(sw, targetW, targetH, true)
        if (sw !== source && scaled !== sw && !sw.isRecycled) {
            sw.recycle()
        }
        return scaled
    }

    private fun writeWebpAtomic(dest: File, bitmap: Bitmap): Boolean {
        val parent = dest.parentFile ?: return false
        if (!parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${dest.name}.tmp")
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        var ok = false
        try {
            FileOutputStream(tmp).use { out ->
                ok = bitmap.compress(format, WEBP_QUALITY, out)
                out.flush()
                runCatching { out.fd.sync() }
            }
            if (!ok || !tmp.isFile || tmp.length() <= 0L) {
                tmp.delete()
                return false
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            return dest.isFile && dest.length() > 0L
        } catch (_: Throwable) {
            tmp.delete()
            return false
        }
    }

    private fun writeAtomicText(dest: File, content: String) {
        val parent = dest.parentFile ?: return
        if (!parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${dest.name}.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
                runCatching { out.fd.sync() }
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
        } catch (_: Throwable) {
            tmp.delete()
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDimPx: Int): Int {
        var sample = 1
        var longest = maxOf(width, height)
        while ((longest / 2) >= maxDimPx) {
            sample *= 2
            longest /= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun sanitizeKey(key: String): String =
        key.replace(Regex("""[^a-zA-Z0-9_-]"""), "_")
}
