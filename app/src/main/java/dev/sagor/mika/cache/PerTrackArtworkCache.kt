package dev.sagor.mika.cache

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import dev.sagor.mika.data.db.ArtworkExtractionStatus
import dev.sagor.mika.data.db.MikaDao
import dev.sagor.mika.data.db.TrackExtractionResult
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.media.EmbeddedMediaArtworkExtractor
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.computeTrackKey
import dev.sagor.mika.model.isVideoTrack
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

object PerTrackArtworkCache {
    const val CURRENT_CACHE_VERSION = 5
    const val FULL_MAX_DIM_PX = 1024
    const val THUMB_MAX_DIM_PX = FULL_MAX_DIM_PX
    const val THUMB_BUCKET_THRESHOLD_PX = 400
    private const val WEBP_QUALITY = 88
    private const val GC_THROTTLE_MS = 5 * 60 * 1000L

    private const val DIR_LEGACY_FULL = "artwork_full"
    private const val DIR_LEGACY_THUMB = "artwork_thumb"
    private const val DIR_LEGACY_HASH_MAP = "artwork_hash_map"
    private const val DIR_LEGACY_MIKA_CACHE = "mika_cache"
    private const val DIR_ARTWORK = "artwork"
    private const val DIR_HASH_MAP = "artwork_map"
    private const val FILE_VERSION = "cache_version.txt"

    private val versionLock = Any()
    private val resolvedStorageKeyCache = ConcurrentHashMap<String, String>()
    private val lastGcMs = AtomicLong(0L)

    @Volatile
    private var checkedCacheVersion: Int = -1

    @Volatile
    private var checkedBasePath: String = ""

    fun thumbDir(context: Context): File = File(CacheStorage.baseDir(context), DIR_ARTWORK)

    fun artworkDir(context: Context): File = thumbDir(context)

    fun hashMapDir(context: Context): File = File(CacheStorage.baseDir(context), DIR_HASH_MAP)

    fun versionFile(context: Context): File = File(CacheStorage.baseDir(context), FILE_VERSION)

    private fun hashLinkFile(context: Context, trackKey: String): File =
        File(hashMapDir(context), "${sanitizeKey(trackKey)}.txt")

    fun computeShortContentHash(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(16)
        for (i in 0 until minOf(8, digest.size)) {
            val v = digest[i].toInt() and 0xFF
            if (v < 16) sb.append('0')
            sb.append(Integer.toHexString(v))
        }
        return sb.toString()
    }

    private fun resolveStorageKey(context: Context, trackKey: String): String {
        resolvedStorageKeyCache[trackKey]?.let { return it }
        val link = hashLinkFile(context, trackKey)
        val resolved = if (link.isFile && link.length() > 0L) {
            runCatching { link.readText().trim() }.getOrNull()?.takeIf { it.isNotBlank() } ?: trackKey
        } else {
            trackKey
        }
        if (resolvedStorageKeyCache.size > 4096) {
            resolvedStorageKeyCache.clear()
        }
        resolvedStorageKeyCache[trackKey] = resolved
        return resolved
    }

    fun thumbArtworkFile(context: Context, trackKey: String): File =
        File(thumbDir(context), "${sanitizeKey(trackKey)}.webp")

    fun thumbArtworkFileIfExists(context: Context, trackKey: String): File? {
        if (!ArtworkManager.artworkCacheEnabled || trackKey.isBlank()) return null
        val f = thumbArtworkFile(context, resolveStorageKey(context, trackKey))
        return if (f.isFile && f.length() > 0L) f else null
    }

    suspend fun ensureCacheVersionReady(context: Context, dao: MikaDao? = null) {
        val resetNeeded = ensureCacheVersionSync(context)
        if (resetNeeded && dao != null) {
            runCatching { dao.resetArtworkExtractionFlags() }
        }
    }

    fun ensureCacheVersionSync(context: Context): Boolean {
        val baseDir = CacheStorage.baseDir(context)
        val basePath = baseDir.absolutePath
        if (checkedCacheVersion == CURRENT_CACHE_VERSION && checkedBasePath == basePath) {
            val vFile = File(baseDir, FILE_VERSION)
            if (vFile.isFile) {
                val diskVersion = runCatching { vFile.readText().trim().toIntOrNull() }.getOrNull()
                if (diskVersion == CURRENT_CACHE_VERSION) {
                    return false
                }
            }
        }
        return synchronized(versionLock) {
            val vFile = File(baseDir, FILE_VERSION)
            val existingVersion = if (vFile.isFile) {
                runCatching { vFile.readText().trim().toIntOrNull() }.getOrNull()
            } else {
                null
            }
            val reset = if (existingVersion != CURRENT_CACHE_VERSION) {
                resolvedStorageKeyCache.clear()
                File(baseDir, DIR_LEGACY_FULL).deleteRecursively()
                File(baseDir, DIR_LEGACY_THUMB).deleteRecursively()
                File(baseDir, DIR_LEGACY_HASH_MAP).deleteRecursively()
                File(baseDir, DIR_LEGACY_MIKA_CACHE).deleteRecursively()
                artworkDir(context).deleteRecursively()
                hashMapDir(context).deleteRecursively()
                artworkDir(context).mkdirs()
                writeAtomicText(vFile, CURRENT_CACHE_VERSION.toString())
                true
            } else {
                // Always clean up legacy thumbnail/wrapper directories if any lingered
                listOf(DIR_LEGACY_FULL, DIR_LEGACY_THUMB, DIR_LEGACY_HASH_MAP, DIR_LEGACY_MIKA_CACHE).forEach { name ->
                    val legacy = File(baseDir, name)
                    if (legacy.exists()) legacy.deleteRecursively()
                }
                artworkDir(context).mkdirs()
                false
            }
            checkedCacheVersion = CURRENT_CACHE_VERSION
            checkedBasePath = basePath
            reset
        }
    }

    fun deleteTrackArtwork(context: Context, trackKey: String) {
        if (trackKey.isBlank()) return
        val sanitized = sanitizeKey(trackKey)
        val linkFile = File(hashMapDir(context), "$sanitized.txt")
        val linkedHashKey = if (linkFile.isFile) {
            runCatching { linkFile.readText().trim() }.getOrNull()?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        resolvedStorageKeyCache.remove(trackKey)
        runCatching { linkFile.delete() }
        runCatching { thumbArtworkFile(context, trackKey).delete() }

        if (linkedHashKey != null && linkedHashKey.startsWith("hash_")) {
            val stillReferenced = runCatching {
                hashMapDir(context).listFiles()?.any { f ->
                    f.isFile && f.name.endsWith(".txt") &&
                        runCatching { f.readText().trim() }.getOrNull() == linkedHashKey
                } ?: false
            }.getOrDefault(true)
            if (!stillReferenced) {
                runCatching { thumbArtworkFile(context, linkedHashKey).delete() }
            }
        }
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

    /**
     * Deletes orphaned thumb and hash-map entries whose trackKeys are no longer in Room.
     * Throttled to run at most once every 5 minutes unless [force] is true.
     */
    fun runGarbageCollection(
        context: Context,
        validTrackKeys: Set<String>,
        force: Boolean = false
    ): Int {
        if (validTrackKeys.isEmpty()) return 0
        val now = System.currentTimeMillis()
        if (!force) {
            val prev = lastGcMs.get()
            if (now - prev < GC_THROTTLE_MS) return 0
        }
        lastGcMs.set(now)

        val validSanitized = validTrackKeys.mapTo(HashSet(validTrackKeys.size)) { sanitizeKey(it) }
        val referencedHashes = HashSet<String>()
        var deleted = 0

        synchronized(versionLock) {
            val hDir = hashMapDir(context)
            hDir.listFiles()?.forEach { file ->
                if (!file.isFile || !file.name.endsWith(".txt")) return@forEach
                val baseName = file.name.removeSuffix(".txt")
                if (baseName !in validSanitized) {
                    if (file.delete()) deleted++
                } else {
                    val target = runCatching { file.readText().trim() }.getOrNull()
                    if (!target.isNullOrBlank()) {
                        referencedHashes.add(sanitizeKey(target))
                    }
                }
            }

            val tDir = thumbDir(context)
            tDir.listFiles()?.forEach { file ->
                if (!file.isFile) return@forEach
                if (file.name.endsWith(".tmp")) {
                    if (file.delete()) deleted++
                    return@forEach
                }
                if (!file.name.endsWith(".webp")) return@forEach
                val baseName = file.name.removeSuffix(".webp")
                val keep = if (baseName.startsWith("hash_")) {
                    baseName in referencedHashes
                } else {
                    baseName in validSanitized
                }
                if (!keep) {
                    if (file.delete()) deleted++
                }
            }
        }
        return deleted
    }

    fun getCacheSizeBytes(context: Context): Long {
        var total = 0L
        thumbDir(context).listFiles()?.forEach { file ->
            if (file.isFile) total += file.length()
        }
        hashMapDir(context).listFiles()?.forEach { file ->
            if (file.isFile) total += file.length()
        }
        return total
    }

    fun clearAll(context: Context) {
        synchronized(versionLock) {
            val baseDir = CacheStorage.baseDir(context)
            resolvedStorageKeyCache.clear()
            checkedCacheVersion = -1
            checkedBasePath = ""
            File(baseDir, DIR_LEGACY_FULL).deleteRecursively()
            File(baseDir, DIR_LEGACY_THUMB).deleteRecursively()
            File(baseDir, DIR_LEGACY_HASH_MAP).deleteRecursively()
            File(baseDir, DIR_LEGACY_MIKA_CACHE).deleteRecursively()
            artworkDir(context).deleteRecursively()
            hashMapDir(context).deleteRecursively()
            artworkDir(context).mkdirs()
            writeAtomicText(versionFile(context), CURRENT_CACHE_VERSION.toString())
            checkedCacheVersion = CURRENT_CACHE_VERSION
            checkedBasePath = baseDir.absolutePath
        }
    }

    fun writeBitmapForTrack(
        context: Context,
        trackKey: String,
        sourceBitmap: Bitmap,
        contentBytes: ByteArray? = null
    ): Boolean {
        if (!ArtworkManager.artworkCacheEnabled || trackKey.isBlank() || sourceBitmap.isRecycled) return false
        ensureCacheVersionSync(context)
        val thumbBmp = ensureSoftwareScaled(sourceBitmap, FULL_MAX_DIM_PX) ?: return false
        return persistWithOptionalHash(
            context = context,
            trackKey = trackKey,
            thumbBitmap = thumbBmp,
            contentBytes = contentBytes,
            recycleThumb = thumbBmp !== sourceBitmap
        )
    }

    private fun persistWithOptionalHash(
        context: Context,
        trackKey: String,
        thumbBitmap: Bitmap,
        contentBytes: ByteArray?,
        recycleThumb: Boolean
    ): Boolean {
        if (ArtworkManager.uniqueArtworkHashEnabled && contentBytes != null && contentBytes.isNotEmpty()) {
            val hashKey = runCatching { "hash_${computeShortContentHash(contentBytes)}" }.getOrNull()
            if (hashKey != null) {
                val existingThumb = thumbArtworkFile(context, hashKey)
                if (existingThumb.isFile && existingThumb.length() > 0L) {
                    runCatching {
                        writeAtomicText(hashLinkFile(context, trackKey), hashKey)
                        resolvedStorageKeyCache[trackKey] = hashKey
                    }
                    if (recycleThumb && !thumbBitmap.isRecycled) thumbBitmap.recycle()
                    return true
                }
                val wrote = persistThumbOnly(context, hashKey, thumbBitmap, recycleThumb)
                if (wrote) {
                    runCatching {
                        writeAtomicText(hashLinkFile(context, trackKey), hashKey)
                        resolvedStorageKeyCache[trackKey] = hashKey
                    }
                }
                return wrote
            }
        }
        resolvedStorageKeyCache.remove(trackKey)
        runCatching { hashLinkFile(context, trackKey).delete() }
        return persistThumbOnly(context, trackKey, thumbBitmap, recycleThumb)
    }

    fun extractTrackAndPersist(
        context: Context,
        song: Song,
        isArtworkCleared: Boolean = false
    ): TrackExtractionResult {
        ensureCacheVersionSync(context)
        val trackKey = song.resolvedTrackKey()
        val now = System.currentTimeMillis()

        val loadedLyrics = if (!song.isVideoTrack()) {
            runCatching { LyricsParser.loadLyricsSync(context, song) }.getOrNull()
        } else {
            null
        }
        val lyricsText = loadedLyrics?.lines
            ?.joinToString("\n") { it.text }
            ?.trim()
            .orEmpty()
        val effectiveHasLyrics = song.hasLyrics || lyricsText.isNotEmpty()
        val derivedFormat = deriveAudioFormat(song.mimeType, song.filePath)
        val derivedLossless = isLosslessAudio(song.mimeType, song.filePath, derivedFormat)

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
                extractedAt = now,
                hasLyrics = effectiveHasLyrics,
                format = derivedFormat,
                isLossless = derivedLossless,
                lyricsText = lyricsText,
                extractionStatus = ArtworkExtractionStatus.NO_ART
            )
        }

        var albumArtist = song.albumArtist
        var bitrate = song.bitrate
        var genre = song.genre
        var year = song.year
        var trackNumber = song.trackNumber
        var trackTotal = 0
        var discNumber = 0
        var discTotal = 0
        var sampleRate = 0
        var bitDepth = 0
        var composer = ""
        var resolvedFormat = derivedFormat
        var candidateBitmap: Bitmap? = null
        var candidateBytes: ByteArray? = null
        var hadExtractionFailure = false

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
                hadExtractionFailure = true
                false
            }
        } catch (_: Throwable) {
            hadExtractionFailure = true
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
                val rawTrackNum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)?.trim().orEmpty()
                if (trackNumber <= 0 && rawTrackNum.isNotEmpty()) {
                    trackNumber = rawTrackNum.substringBefore('/').trim().toIntOrNull() ?: 0
                }
                if (rawTrackNum.contains('/')) {
                    trackTotal = rawTrackNum.substringAfter('/').trim().toIntOrNull() ?: 0
                }
                if (trackTotal <= 0) {
                    trackTotal = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_NUM_TRACKS)
                        ?.trim()?.toIntOrNull() ?: 0
                }

                val rawDisc = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)?.trim().orEmpty()
                if (rawDisc.isNotEmpty()) {
                    discNumber = rawDisc.substringBefore('/').trim().toIntOrNull() ?: 0
                    if (rawDisc.contains('/')) {
                        discTotal = rawDisc.substringAfter('/').trim().toIntOrNull() ?: 0
                    }
                }

                composer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER)
                    ?.trim()
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    .orEmpty()

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    sampleRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                        ?.trim()?.toIntOrNull() ?: 0
                    bitDepth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                        ?.trim()?.toIntOrNull() ?: 0
                }

                val mimeMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
                if (resolvedFormat.isBlank() && mimeMeta.isNotBlank()) {
                    resolvedFormat = deriveAudioFormat(mimeMeta, song.filePath)
                }

                if (!song.isVideoTrack()) {
                    val retrieverBytes = runCatching { retriever.embeddedPicture }.getOrNull()
                        ?.takeIf { it.isNotEmpty() }
                    if (retrieverBytes != null) {
                        val decoded = decodeSampledBitmap(retrieverBytes, THUMB_MAX_DIM_PX)
                        if (decoded != null) {
                            candidateBytes = retrieverBytes
                            candidateBitmap = decoded
                        }
                    }
                }
            } catch (_: Throwable) {
                hadExtractionFailure = true
            } finally {
                runCatching { retriever.release() }
            }
        } else {
            runCatching { retriever.release() }
        }

        // Direct pure-Kotlin container parsing runs even when MediaMetadataRetriever failed
        // or returned non-decodable bytes (important for M4A covr, ID3v2 PIC/APIC, FLAC, Ogg/Opus, WAV/AIFF).
        if (candidateBitmap == null && !song.isVideoTrack()) {
            val containerBytes = runCatching {
                EmbeddedMediaArtworkExtractor.extractFromContainerOnly(
                    context = context,
                    contentUri = song.contentUri,
                    filePath = song.filePath
                )
            }.getOrElse {
                hadExtractionFailure = true
                null
            }
            if (containerBytes != null && containerBytes.isNotEmpty()) {
                val decoded = decodeSampledBitmap(containerBytes, THUMB_MAX_DIM_PX)
                if (decoded != null) {
                    candidateBytes = containerBytes
                    candidateBitmap = decoded
                } else {
                    hadExtractionFailure = true
                }
            }
        }

        // Fallback MediaExtractor pass for sampleRate if retriever didn't provide it
        if (!song.isVideoTrack() && sampleRate <= 0) {
            val extractor = android.media.MediaExtractor()
            try {
                val file = song.filePath.takeIf { it.isNotBlank() }?.let(::File)
                val setOk = if (file != null && file.isFile && file.canRead()) {
                    extractor.setDataSource(file.absolutePath)
                    true
                } else if (song.contentUri.isNotBlank()) {
                    extractor.setDataSource(context, Uri.parse(song.contentUri), null)
                    true
                } else false
                if (setOk && extractor.trackCount > 0) {
                    val format = extractor.getTrackFormat(0)
                    if (format.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = format.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (bitDepth <= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                        format.containsKey(android.media.MediaFormat.KEY_PCM_ENCODING)
                    ) {
                        bitDepth = when (format.getInteger(android.media.MediaFormat.KEY_PCM_ENCODING)) {
                            android.media.AudioFormat.ENCODING_PCM_8BIT -> 8
                            android.media.AudioFormat.ENCODING_PCM_16BIT -> 16
                            android.media.AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                            android.media.AudioFormat.ENCODING_PCM_32BIT -> 32
                            else -> 0
                        }
                    }
                }
            } catch (_: Throwable) {
                // Best effort
            } finally {
                runCatching { extractor.release() }
            }
        }

        if (song.isVideoTrack()) {
            deleteTrackArtwork(context, trackKey)
            val thumbFile = runCatching {
                dev.sagor.mika.media.VideoScanner.ensureVideoThumbnailCached(
                    context = context,
                    contentUri = song.contentUri,
                    filePath = song.filePath
                )
            }.getOrNull()
            val status = when {
                thumbFile != null -> ArtworkExtractionStatus.HAS_ART
                hadExtractionFailure -> ArtworkExtractionStatus.FAILED
                else -> ArtworkExtractionStatus.NO_ART
            }
            return TrackExtractionResult(
                songId = song.id,
                trackKey = trackKey,
                albumArtist = albumArtist,
                bitrate = bitrate,
                genre = genre,
                year = year,
                trackNumber = trackNumber,
                hasArtwork = status == ArtworkExtractionStatus.HAS_ART,
                artworkExtracted = status != ArtworkExtractionStatus.FAILED,
                extractedAt = now,
                sampleRate = sampleRate,
                bitDepth = bitDepth,
                format = resolvedFormat,
                extractionStatus = status
            )
        }

        // Optional MediaStore loadThumbnail ONLY when album grouping is explicitly enabled
        if (candidateBitmap == null &&
            ArtworkManager.groupByAlbumEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            song.contentUri.isNotBlank()
        ) {
            val loaded = runCatching {
                context.contentResolver.loadThumbnail(
                    Uri.parse(song.contentUri),
                    Size(THUMB_MAX_DIM_PX, THUMB_MAX_DIM_PX),
                    null
                )
            }.getOrNull()
            if (loaded != null) {
                candidateBitmap = ensureSoftwareScaled(loaded, THUMB_MAX_DIM_PX)
                if (candidateBitmap !== loaded && !loaded.isRecycled) {
                    loaded.recycle()
                }
            }
        }

        val status: ArtworkExtractionStatus
        if (candidateBitmap != null) {
            if (ArtworkManager.artworkCacheEnabled) {
                val persisted = persistWithOptionalHash(context, trackKey, candidateBitmap, candidateBytes, recycleThumb = true)
                status = if (persisted) ArtworkExtractionStatus.HAS_ART else ArtworkExtractionStatus.FAILED
            } else {
                if (!candidateBitmap.isRecycled) candidateBitmap.recycle()
                status = ArtworkExtractionStatus.HAS_ART
            }
        } else {
            if (!hadExtractionFailure) {
                deleteTrackArtwork(context, trackKey)
                status = ArtworkExtractionStatus.NO_ART
            } else {
                status = ArtworkExtractionStatus.FAILED
            }
        }

        val finalLossless = isLosslessAudio(song.mimeType, song.filePath, resolvedFormat)
        val explicitFlag = song.title.contains("(Explicit)", ignoreCase = true) ||
            song.title.contains("[Explicit]", ignoreCase = true)

        return TrackExtractionResult(
            songId = song.id,
            trackKey = trackKey,
            albumArtist = albumArtist,
            bitrate = bitrate,
            genre = genre,
            year = year,
            trackNumber = trackNumber,
            hasArtwork = status == ArtworkExtractionStatus.HAS_ART,
            artworkExtracted = status != ArtworkExtractionStatus.FAILED,
            extractedAt = now,
            hasLyrics = effectiveHasLyrics,
            sampleRate = sampleRate,
            bitDepth = bitDepth,
            trackTotal = trackTotal,
            discNumber = discNumber,
            discTotal = discTotal,
            composer = composer,
            format = resolvedFormat,
            isLossless = finalLossless,
            isSingle = trackTotal == 1,
            isExplicit = explicitFlag,
            lyricsText = lyricsText,
            extractionStatus = status
        )
    }

    private fun deriveAudioFormat(mimeType: String, filePath: String): String {
        val ext = filePath.substringAfterLast('.', "").trim().uppercase()
        if (ext.isNotEmpty() && ext.length <= 5 && !ext.contains('/')) return ext
        return when {
            mimeType.contains("flac", ignoreCase = true) -> "FLAC"
            mimeType.contains("alac", ignoreCase = true) -> "ALAC"
            mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) -> "M4A"
            mimeType.contains("aac", ignoreCase = true) -> "AAC"
            mimeType.contains("opus", ignoreCase = true) -> "OPUS"
            mimeType.contains("ogg", ignoreCase = true) -> "OGG"
            mimeType.contains("wav", ignoreCase = true) -> "WAV"
            mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) -> "MP3"
            else -> mimeType.substringAfter('/').uppercase()
        }
    }

    private fun isLosslessAudio(mimeType: String, filePath: String, format: String): Boolean {
        val probe = "$mimeType $filePath $format".lowercase()
        return probe.contains("flac") ||
            probe.contains("alac") ||
            probe.contains("wav") ||
            probe.contains("aiff") ||
            probe.contains("ape") ||
            probe.contains("dsf")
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

    private fun persistThumbOnly(
        context: Context,
        trackKey: String,
        thumbBitmap: Bitmap,
        recycleThumb: Boolean = true
    ): Boolean {
        val thumbDest = thumbArtworkFile(context, trackKey)
        var scaled: Bitmap? = null
        return try {
            scaled = ensureSoftwareScaled(thumbBitmap, FULL_MAX_DIM_PX)
            if (scaled != null) {
                writeWebpAtomic(thumbDest, scaled)
            } else {
                false
            }
        } catch (_: Throwable) {
            deleteTrackArtwork(context, trackKey)
            false
        } finally {
            if (scaled != null && scaled !== thumbBitmap && !scaled.isRecycled) {
                scaled.recycle()
            }
            if (recycleThumb && !thumbBitmap.isRecycled) {
                thumbBitmap.recycle()
            }
        }
    }

    internal fun ensureSoftwareScaled(source: Bitmap, maxDimPx: Int): Bitmap? {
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
