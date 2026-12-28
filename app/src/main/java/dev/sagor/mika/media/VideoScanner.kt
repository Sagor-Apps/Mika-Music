package dev.sagor.mika.media

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.documentfile.provider.DocumentFile
import dev.sagor.mika.cache.CacheStorage
import dev.sagor.mika.cache.MikaPersistentCache
import dev.sagor.mika.cache.MikaPersistentCache.CacheCategory
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.model.TrashedVideoRecord
import dev.sagor.mika.model.VideoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/**
 * Play-Policy-compliant automatic video discovery, persistent metadata cache,
 * and asynchronous LRU-cached thumbnail engine (zero READ_MEDIA_VIDEO permission).
 */
object VideoScanner {

    private const val PREFS_NAME = "mika_video_sources"
    private const val KEY_FILE_URIS = "picked_video_uris"
    private const val KEY_TREE_URIS = "picked_video_tree_uris"
    private const val KEY_META_CACHE_JSON = "video_meta_index_v1"
    private const val CACHE_META_KEY = "video_meta_index_v2"
    private const val CACHE_FOLDER_PATHS_KEY = "video_folder_paths_v1"
    private const val THUMB_DIR = "video_thumbs"
    private const val MAX_SAF_DEPTH = 7
    private const val MAX_DIR_DEPTH = 5

    val videoExtensions = setOf(
        "mp4", "mkv", "webm", "mov", "avi", "flv", "f4v", "3gp", "3g2", "3gpp",
        "ts", "m2ts", "mts", "m4v", "m2v", "wmv", "asf", "mpg", "mpeg", "ogv", "vob",
        "rmvb", "divx", "xvid", "mxf"
    )

    private val thumbMemoryCache = object : LruCache<String, ImageBitmap>(56) {}
    private val thumbSemaphore = Semaphore(3)
    private val probeSemaphore = Semaphore(4)
    private val folderPathCache = ConcurrentHashMap<String, String>()
    private val folderPathLoaded = AtomicBoolean(false)
    private val folderPathDirty = AtomicBoolean(false)

    private data class CachedVideoMeta(
        val title: String,
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val sizeBytes: Long,
        val mimeType: String,
        val folderName: String,
        val dateAddedSec: Long,
        val lastModifiedSec: Long
    )

    private fun thumbDir(context: Context): File =
        MikaPersistentCache.categoryDir(context, CacheCategory.VIDEO_THUMBS)

    private fun thumbFileName(uriStr: String): String {
        val hash = abs(uriStr.hashCode()).toString(16)
        return "vthumb_$hash.jpg"
    }

    internal fun expectedThumbFile(context: Context, uriStr: String): File {
        return MikaPersistentCache.getDirectFile(context, CacheCategory.VIDEO_THUMBS, thumbFileName(uriStr))
    }

    fun getValidCachedThumbnailFile(context: Context, uriStr: String): File? {
        if (uriStr.isBlank()) return null
        return MikaPersistentCache.getValidDirectFile(context, CacheCategory.VIDEO_THUMBS, thumbFileName(uriStr))
    }

    fun invalidateThumbnail(context: Context, uriStr: String) {
        if (uriStr.isBlank()) return
        thumbMemoryCache.remove(uriStr)
        runCatching {
            val file = expectedThumbFile(context, uriStr)
            if (file.exists()) file.delete()
        }
    }

    private fun decodeSampledBitmapBytes(bytes: ByteArray, maxDim: Int): Bitmap? {
        if (bytes.isEmpty()) return null
        val safeMaxDim = maxDim.coerceIn(64, 1080)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > safeMaxDim || bounds.outHeight / sampleSize > safeMaxDim) {
            sampleSize *= 2
        }
        return runCatching {
            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            )
        }.getOrNull()
    }

    internal data class MediaStoreVideoRecord(
        val item: VideoItem,
        val dateModifiedSec: Long,
        val filePath: String = "",
        val relativePath: String = ""
    )

    internal data class SafCandidateRecord(
        val uri: Uri,
        val folderName: String,
        val displayName: String,
        val sizeBytes: Long,
        val lastModSec: Long,
        val mimeType: String
    )

    fun suggestedVideosInitialTreeUri(): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents",
                    "primary:Movies"
                )
            }.getOrNull()
        } else {
            null
        }
    }

    fun persistPickedVideoUris(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_FILE_URIS, emptySet())?.toMutableSet() ?: mutableSetOf()
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            existing.add(uri.toString())
        }
        prefs.edit().putStringSet(KEY_FILE_URIS, existing).apply()
    }

    fun persistVideoFolderTreeUri(context: Context, treeUri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_TREE_URIS, emptySet())?.toMutableSet() ?: mutableSetOf()
        existing.add(treeUri.toString())
        prefs.edit().putStringSet(KEY_TREE_URIS, existing).apply()
    }

    fun removePersistedVideoUri(context: Context, uriString: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val files = prefs.getStringSet(KEY_FILE_URIS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (files.remove(uriString)) {
            prefs.edit().putStringSet(KEY_FILE_URIS, files).apply()
        }
        thumbMemoryCache.remove(uriString)
    }

    fun clearAllPersistedVideoSources(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_FILE_URIS)
            .remove(KEY_TREE_URIS)
            .remove(KEY_META_CACHE_JSON)
            .apply()
        MikaPersistentCache.invalidateKey(context, CacheCategory.METADATA, CACHE_META_KEY)
        MikaPersistentCache.invalidateKey(context, CacheCategory.METADATA, CACHE_FOLDER_PATHS_KEY)
        folderPathCache.clear()
        folderPathDirty.set(false)
        thumbMemoryCache.evictAll()
    }

    private const val TRASHED_VIDEOS_FILE = "mika_trashed_videos.json"
    private val trashFileLock = Any()

    fun loadTrashedVideos(context: Context): List<TrashedVideoRecord> = synchronized(trashFileLock) {
        val unifiedFile = CacheStorage.trashedVideosFile(context)
        val legacyFile = File(context.filesDir, TRASHED_VIDEOS_FILE)
        val file = when {
            unifiedFile.exists() -> unifiedFile
            legacyFile.exists() -> legacyFile
            else -> return emptyList()
        }
        return runCatching {
            val raw = file.readText(StandardCharsets.UTF_8)
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uri = obj.optString("uri", "").trim()
                    if (uri.isEmpty()) continue
                    add(
                        TrashedVideoRecord(
                            video = VideoItem(
                                id = obj.optString("id", uri),
                                contentUri = uri,
                                title = obj.optString("title", "Video"),
                                durationMs = obj.optLong("durationMs", 0L),
                                width = obj.optInt("width", 0),
                                height = obj.optInt("height", 0),
                                sizeBytes = obj.optLong("sizeBytes", 0L),
                                mimeType = obj.optString("mimeType", "video/*"),
                                folderName = obj.optString("folderName", "Videos"),
                                dateAddedSec = obj.optLong("dateAddedSec", 0L),
                                thumbnailPath = obj.optString("thumbnailPath", "").takeIf { it.isNotBlank() }
                            ),
                            trashedAtMs = obj.optLong("trashedAtMs", System.currentTimeMillis()),
                            trashedFilePath = obj.optString("trashedFilePath", "").takeIf { it.isNotBlank() },
                            originalFilePath = obj.optString("originalFilePath", "").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun loadTrashedVideoUris(context: Context): Set<String> =
        loadTrashedVideos(context).mapTo(HashSet()) { it.video.contentUri }

    private fun saveTrashedVideosLocked(context: Context, records: List<TrashedVideoRecord>) {
        runCatching {
            val file = CacheStorage.trashedVideosFile(context)
            val arr = JSONArray()
            records.forEach { rec ->
                arr.put(
                    JSONObject().apply {
                        put("id", rec.video.id)
                        put("uri", rec.video.contentUri)
                        put("title", rec.video.title)
                        put("durationMs", rec.video.durationMs)
                        put("width", rec.video.width)
                        put("height", rec.video.height)
                        put("sizeBytes", rec.video.sizeBytes)
                        put("mimeType", rec.video.mimeType)
                        put("folderName", rec.video.folderName)
                        put("dateAddedSec", rec.video.dateAddedSec)
                        put("thumbnailPath", rec.video.thumbnailPath.orEmpty())
                        put("trashedAtMs", rec.trashedAtMs)
                        put("trashedFilePath", rec.trashedFilePath.orEmpty())
                        put("originalFilePath", rec.originalFilePath.orEmpty())
                    }
                )
            }
            val tmp = File(CacheStorage.trashDir(context), "$TRASHED_VIDEOS_FILE.tmp")
            tmp.writeText(arr.toString(), StandardCharsets.UTF_8)
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            runCatching {
                val legacy = File(context.filesDir, TRASHED_VIDEOS_FILE)
                if (legacy.absolutePath != file.absolutePath && legacy.exists()) legacy.delete()
            }
        }
    }

    fun addTrashedVideos(context: Context, videos: List<VideoItem>) {
        addTrashedVideoRecords(
            context,
            videos.map { v ->
                val rawPath = runCatching {
                    val u = Uri.parse(v.contentUri)
                    if (u.scheme.equals("file", ignoreCase = true)) u.path else null
                }.getOrNull()
                TrashedVideoRecord(
                    video = v,
                    trashedAtMs = System.currentTimeMillis(),
                    originalFilePath = rawPath
                )
            }
        )
    }

    fun addTrashedVideoRecords(context: Context, records: List<TrashedVideoRecord>) {
        if (records.isEmpty()) return
        synchronized(trashFileLock) {
            val existing = loadTrashedVideos(context).associateByTo(LinkedHashMap()) { it.video.contentUri }
            records.forEach { rec ->
                existing[rec.video.contentUri] = rec
            }
            saveTrashedVideosLocked(context, existing.values.toList())
        }
    }

    fun removeTrashedVideos(context: Context, contentUris: Collection<String>) {
        if (contentUris.isEmpty()) return
        val uriSet = contentUris.toSet()
        synchronized(trashFileLock) {
            val remaining = loadTrashedVideos(context).filterNot { it.video.contentUri in uriSet }
            saveTrashedVideosLocked(context, remaining)
        }
    }

    fun clearTrashedVideos(context: Context) {
        synchronized(trashFileLock) {
            saveTrashedVideosLocked(context, emptyList())
        }
    }

    /**
     * Resolves any video representation (canonical MediaStore.Video.Media, MediaStore.Files,
     * file:// path, or primary SAF document URI) to a canonical MediaStore.Video.Media URI
     * suitable for MediaStore.createTrashRequest / MediaStore.createDeleteRequest on Android 11+.
     */
    fun resolveMediaStoreVideoUri(
        context: Context,
        video: VideoItem,
        includeTrashed: Boolean = true
    ): Uri? {
        val rawUri = runCatching { Uri.parse(video.contentUri) }.getOrNull() ?: return null
        val uriStr = rawUri.toString()
        if (uriStr.startsWith("content://media/") && uriStr.contains("/video/media/")) {
            return rawUri
        }

        val volumeNames: List<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { MediaStore.getExternalVolumeNames(context).toList() }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(MediaStore.VOLUME_EXTERNAL_PRIMARY, MediaStore.VOLUME_EXTERNAL)
        } else {
            listOf("external")
        }

        fun queryVideoMediaBySelection(selection: String, selectionArgs: Array<String>): Uri? {
            for (vol in volumeNames.distinct()) {
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(vol)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
                val found = runCatching {
                    val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && includeTrashed) {
                        val bundle = Bundle().apply {
                            putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                            putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
                            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
                        }
                        context.contentResolver.query(collection, arrayOf(MediaStore.Video.Media._ID), bundle, null)
                    } else {
                        context.contentResolver.query(collection, arrayOf(MediaStore.Video.Media._ID), selection, selectionArgs, null)
                    }
                    cursor?.use { c ->
                        if (c.moveToFirst()) {
                            val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.Video.Media._ID))
                            ContentUris.withAppendedId(collection, id)
                        } else null
                    }
                }.getOrNull()
                if (found != null) return found
            }
            return null
        }

        // Case 1: MediaStore.Files URI (content://media/<vol>/file/<id>)
        if (uriStr.startsWith("content://media/") && uriStr.contains("/file/")) {
            val id = runCatching { ContentUris.parseId(rawUri) }.getOrNull()
            if (id != null && id > 0L) {
                val volSegment = rawUri.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() } ?: "external"
                val candidateBase = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(volSegment)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
                val directCandidate = ContentUris.withAppendedId(candidateBase, id)
                val verified = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && includeTrashed) {
                        val b = Bundle().apply {
                            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
                        }
                        context.contentResolver.query(directCandidate, arrayOf(MediaStore.Video.Media._ID), b, null)
                    } else {
                        context.contentResolver.query(directCandidate, arrayOf(MediaStore.Video.Media._ID), null, null, null)
                    }?.use { it.moveToFirst() } ?: false
                }.getOrDefault(false)
                if (verified) return directCandidate

                // Lookup _DATA or DISPLAY_NAME via MediaStore.Files row
                val dataPath = runCatching {
                    context.contentResolver.query(
                        rawUri,
                        arrayOf(@Suppress("DEPRECATION") MediaStore.Files.FileColumns.DATA),
                        null,
                        null,
                        null
                    )?.use { c ->
                        if (c.moveToFirst()) {
                            val col = c.getColumnIndex(@Suppress("DEPRECATION") MediaStore.Files.FileColumns.DATA)
                            if (col >= 0) c.getString(col) else null
                        } else null
                    }
                }.getOrNull()
                if (!dataPath.isNullOrBlank()) {
                    @Suppress("DEPRECATION")
                    queryVideoMediaBySelection("${MediaStore.Video.Media.DATA} = ?", arrayOf(dataPath))?.let { return it }
                }
            }
        }

        // Case 2: file:// URI or externalstorage SAF document URI
        val filePath: String? = when {
            rawUri.scheme.equals("file", ignoreCase = true) -> rawUri.path
            DocumentsContract.isDocumentUri(context, rawUri) &&
                rawUri.authority == "com.android.externalstorage.documents" -> {
                val docId = runCatching { DocumentsContract.getDocumentId(rawUri) }.getOrNull()
                if (docId != null && docId.startsWith("primary:", ignoreCase = true)) {
                    val rel = docId.substringAfter(':')
                    @Suppress("DEPRECATION")
                    "${Environment.getExternalStorageDirectory().absolutePath}/$rel"
                } else null
            }
            else -> null
        }

        if (!filePath.isNullOrBlank()) {
            @Suppress("DEPRECATION")
            queryVideoMediaBySelection("${MediaStore.Video.Media.DATA} = ?", arrayOf(filePath))?.let { return it }

            val file = File(filePath)
            if (file.exists()) {
                val scannedUriRef = arrayOfNulls<Uri>(1)
                val latch = CountDownLatch(1)
                runCatching {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(file.absolutePath),
                        arrayOf(video.mimeType.ifBlank { "video/*" })
                    ) { _, uri ->
                        scannedUriRef[0] = uri
                        latch.countDown()
                    }
                    latch.await(1500L, TimeUnit.MILLISECONDS)
                }
                scannedUriRef[0]?.takeIf { it.toString().contains("/video/media/") }?.let { return it }
                @Suppress("DEPRECATION")
                queryVideoMediaBySelection("${MediaStore.Video.Media.DATA} = ?", arrayOf(file.absolutePath))?.let { return it }
            }
        }

        // Fallback: match by size + display name pattern if file path wasn't indexed cleanly
        if (video.sizeBytes > 0L && video.title.isNotBlank()) {
            val cleanBase = stripTrashedPrefix(video.title).substringBeforeLast('.')
            if (cleanBase.isNotBlank()) {
                queryVideoMediaBySelection(
                    "${MediaStore.Video.Media.SIZE} = ? AND ${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?",
                    arrayOf(video.sizeBytes.toString(), "%$cleanBase%")
                )?.let { return it }
            }
        }

        return null
    }

    private fun stripTrashedPrefix(name: String): String {
        val trimmed = name.trim()
        // OS Scoped Storage format: .trashed-1700000000-filename.mp4
        val regex = Regex("^\\.trashed?-\\d+-(.+)$", RegexOption.IGNORE_CASE)
        regex.matchEntire(trimmed)?.let { return it.groupValues[1] }
        return trimmed
            .removePrefix(".trashed-")
            .removePrefix(".trash-")
            .removePrefix(".trashed_")
            .removePrefix(".trash_")
            .removePrefix(".")
            .ifBlank { trimmed }
    }

    /**
     * Moves writable local file:// video to a sibling `.Trash` folder when MediaStore
     * Scoped Storage Trash is unavailable (Android 10- or unindexed storage).
     */
    fun moveLocalVideoToTrashFolder(context: Context, video: VideoItem): TrashedVideoRecord? {
        val rawUri = runCatching { Uri.parse(video.contentUri) }.getOrNull() ?: return null
        val filePath = if (rawUri.scheme.equals("file", ignoreCase = true)) rawUri.path else null
        val now = System.currentTimeMillis()
        if (filePath.isNullOrBlank()) {
            return TrashedVideoRecord(video = video, trashedAtMs = now)
        }
        val sourceFile = File(filePath)
        if (!sourceFile.exists() || !sourceFile.canRead()) {
            return TrashedVideoRecord(video = video, trashedAtMs = now, originalFilePath = filePath)
        }
        val parentDir = sourceFile.parentFile ?: return TrashedVideoRecord(video = video, trashedAtMs = now, originalFilePath = filePath)
        val trashDir = File(parentDir, ".Trash")
        runCatching {
            if (!trashDir.exists()) trashDir.mkdirs()
            val nomedia = File(trashDir, ".nomedia")
            if (!nomedia.exists()) nomedia.createNewFile()
        }
        if (trashDir.exists() && trashDir.canWrite()) {
            val destFile = File(trashDir, ".trashed-$now-${sourceFile.name}")
            val moved = runCatching {
                if (sourceFile.renameTo(destFile)) {
                    true
                } else {
                    sourceFile.copyTo(destFile, overwrite = true)
                    if (destFile.exists() && destFile.length() == sourceFile.length()) {
                        sourceFile.delete()
                        true
                    } else {
                        destFile.delete()
                        false
                    }
                }
            }.getOrDefault(false)
            if (moved) {
                runCatching {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(sourceFile.absolutePath, destFile.absolutePath),
                        null,
                        null
                    )
                }
                val updatedVideo = video.copy(contentUri = Uri.fromFile(destFile).toString())
                return TrashedVideoRecord(
                    video = updatedVideo,
                    trashedAtMs = now,
                    trashedFilePath = destFile.absolutePath,
                    originalFilePath = sourceFile.absolutePath
                )
            }
        }
        return TrashedVideoRecord(video = video, trashedAtMs = now, originalFilePath = filePath)
    }

    /**
     * Restores a locally trashed video (or externally `.trashed-*` / `.Trash/` file) back to a normal visible folder.
     */
    fun restoreLocalVideoFromTrash(context: Context, record: TrashedVideoRecord): Boolean {
        val candidates = listOfNotNull(
            record.trashedFilePath,
            runCatching {
                val u = Uri.parse(record.video.contentUri)
                if (u.scheme.equals("file", ignoreCase = true)) u.path else null
            }.getOrNull()
        ).distinct()
        for (path in candidates) {
            val trashedFile = File(path)
            if (!trashedFile.exists()) continue
            val cleanName = stripTrashedPrefix(trashedFile.name)
            val targetDest = record.originalFilePath?.let(::File) ?: run {
                val parent = trashedFile.parentFile
                val targetDir = if (parent != null && (parent.name.equals(".Trash", true) || parent.name.equals("Trash", true))) {
                    parent.parentFile ?: @Suppress("DEPRECATION") Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                } else {
                    parent ?: @Suppress("DEPRECATION") Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                }
                File(targetDir, cleanName)
            }
            targetDest.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val uniqueDest = if (!targetDest.exists()) {
                targetDest
            } else {
                val base = targetDest.nameWithoutExtension
                val ext = targetDest.extension
                var n = 1
                var pick: File
                do {
                    val fileName = if (ext.isNotEmpty()) "$base ($n).$ext" else "$base ($n)"
                    pick = File(targetDest.parentFile, fileName)
                    n++
                } while (pick.exists() && n < 200)
                pick
            }
            val restored = runCatching {
                if (trashedFile.renameTo(uniqueDest)) {
                    true
                } else {
                    trashedFile.copyTo(uniqueDest, overwrite = true)
                    if (uniqueDest.exists() && uniqueDest.length() > 0L) {
                        trashedFile.delete()
                        true
                    } else false
                }
            }.getOrDefault(false)
            if (restored) {
                runCatching {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(trashedFile.absolutePath, uniqueDest.absolutePath),
                        arrayOf(record.video.mimeType.ifBlank { "video/*" }),
                        null
                    )
                }
                return true
            }
        }
        return false
    }

    /**
     * Loads ALL trashed videos on the device:
     * 1) MediaStore.Video.Media with QUERY_ARG_MATCH_TRASHED = MATCH_ONLY (Android 11+ — catches deleted videos inside OR outside app)
     * 2) Readable storage `.Trash` / `Trash` / `.trashed*` video files
     * 3) App's persisted trashed records (`mika_trashed_videos.json`)
     */
    suspend fun loadAllDeviceTrashedVideos(context: Context): List<TrashedVideoRecord> = withContext(Dispatchers.IO) {
        val localRecords = loadTrashedVideos(context)
        val merged = LinkedHashMap<String, TrashedVideoRecord>()
        val seenMediaIds = HashSet<String>()
        val seenCanonicalPaths = HashSet<String>()
        val seenSignatures = HashSet<String>()

        fun canonicalMediaId(uriStr: String): String {
            if (!uriStr.startsWith("content://media/")) return ""
            val seg = uriStr.substringAfterLast('/').substringBefore('?')
            return if (seg.all { it.isDigit() } && seg.isNotEmpty()) seg else ""
        }

        fun canonicalPathKey(path: String?): String {
            if (path.isNullOrBlank()) return ""
            val norm = path.replace('\\', '/')
                .replace(Regex("/+"), "/")
                .replace(Regex("^/sdcard(/|$)", RegexOption.IGNORE_CASE), "/storage/emulated/0$1")
                .trimEnd('/')
            val parent = norm.substringBeforeLast('/', "")
            val fileName = norm.substringAfterLast('/')
            val cleanName = stripTrashedPrefix(fileName)
            val cleanParent = parent.replace(Regex("/\\.trash(?:ed)?$", RegexOption.IGNORE_CASE), "")
            return "$cleanParent/$cleanName".lowercase()
        }

        fun sigOf(v: VideoItem): String {
            val clean = stripTrashedPrefix(v.title).substringBeforeLast('.').lowercase().trim()
            return "$clean|${v.sizeBytes}"
        }

        // Keep app records first (they retain original folderName / originalFilePath)
        localRecords.forEach { rec ->
            // Prune app records that already vanished externally from both MediaStore and File
            val uri = runCatching { Uri.parse(rec.video.contentUri) }.getOrNull()
            val fileExists = rec.trashedFilePath?.let { File(it).exists() }
                ?: (uri?.scheme.equals("file", ignoreCase = true) && uri?.path?.let { File(it).exists() } == true)
            val isMediaUri = rec.video.contentUri.startsWith("content://media/")
            if (isMediaUri || uri?.scheme == "content" || fileExists) {
                val mId = canonicalMediaId(rec.video.contentUri)
                if (mId.isNotEmpty() && !seenMediaIds.add(mId)) return@forEach
                val cPath = canonicalPathKey(rec.trashedFilePath ?: rec.originalFilePath)
                if (cPath.isNotBlank() && !seenCanonicalPaths.add(cPath)) return@forEach
                merged[rec.video.contentUri] = rec
                if (rec.video.sizeBytes > 0L) {
                    seenSignatures.add(sigOf(rec.video))
                }
            }
        }

        // Source 1: OS MediaStore TRASHED videos (Android 11+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val volumes = runCatching { MediaStore.getExternalVolumeNames(context) }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: setOf(MediaStore.VOLUME_EXTERNAL)
            val queryArgs = Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
                putString(
                    android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                    "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
                )
            }
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.DATE_MODIFIED,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                @Suppress("DEPRECATION") MediaStore.Video.Media.DATA
            )
            for (vol in volumes) {
                val collection = MediaStore.Video.Media.getContentUri(vol)
                runCatching {
                    context.contentResolver.query(collection, projection, queryArgs, null)?.use { cursor ->
                        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                        val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                        val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                        val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                        val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                        val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                        val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                        val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                        val addedCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                        val modCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                        val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                        @Suppress("DEPRECATION")
                        val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)

                        while (cursor.moveToNext()) {
                            val id = cursor.getLong(idCol)
                            if (id > 0L && !seenMediaIds.add(id.toString())) continue
                            val uriStr = ContentUris.withAppendedId(collection, id).toString()
                            if (uriStr in merged) continue
                            val displayName = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                            val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) ?: "" else ""
                            val cleanTitle = stripTrashedPrefix(
                                rawTitle.ifBlank { displayName }
                            ).substringBeforeLast('.').ifBlank { "Trashed Video" }
                            val sz = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                            val dur = if (durCol >= 0) cursor.getLong(durCol) else 0L
                            val w = if (widthCol >= 0) cursor.getInt(widthCol) else 0
                            val h = if (heightCol >= 0) cursor.getInt(heightCol) else 0
                            val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "video/*" else "video/*"
                            val added = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                            val modMs = if (modCol >= 0) cursor.getLong(modCol) * 1000L else System.currentTimeMillis()
                            val dataPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                            val cPath = canonicalPathKey(dataPath)
                            if (cPath.isNotBlank() && cPath in seenCanonicalPaths) continue
                            val bucket = (if (bucketCol >= 0) cursor.getString(bucketCol) else null)
                                ?.takeIf { it.isNotBlank() && !it.startsWith(".") }
                                ?: "Device Trash"
                            val video = VideoItem(
                                id = uriStr,
                                contentUri = uriStr,
                                title = cleanTitle,
                                durationMs = dur,
                                width = w,
                                height = h,
                                sizeBytes = sz,
                                mimeType = mime,
                                folderName = bucket,
                                dateAddedSec = added,
                                thumbnailPath = getValidCachedThumbnailFile(context, uriStr)?.absolutePath
                            )
                            val sig = sigOf(video)
                            val dispSig = "${stripTrashedPrefix(displayName).substringBeforeLast('.').lowercase().trim()}|$sz"
                            if (sz > 0L && (sig in seenSignatures || (displayName.isNotBlank() && dispSig in seenSignatures))) continue
                            if (sz > 0L) {
                                seenSignatures.add(sig)
                                if (displayName.isNotBlank()) seenSignatures.add(dispSig)
                            }
                            if (cPath.isNotBlank()) seenCanonicalPaths.add(cPath)
                            merged[uriStr] = TrashedVideoRecord(
                                video = video,
                                trashedAtMs = modMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                                trashedFilePath = dataPath.takeIf { it.isNotBlank() }
                            )
                        }
                    }
                }
            }
        }

        // Source 2: Readable storage `.Trash`, `Trash`, `.trashed*` video files
        val trashedFileRoots = LinkedHashSet<File>()
        runCatching {
            @Suppress("DEPRECATION")
            val extRoot = Environment.getExternalStorageDirectory()
            if (extRoot != null) {
                trashedFileRoots.add(File(extRoot, ".Trash"))
                trashedFileRoots.add(File(extRoot, "Trash"))
                listOf("Movies", "DCIM", "Download", "Downloads", "Pictures", "Video", "Videos").forEach { sub ->
                    trashedFileRoots.add(File(File(extRoot, sub), ".Trash"))
                    trashedFileRoots.add(File(File(extRoot, sub), "Trash"))
                    trashedFileRoots.add(File(extRoot, sub))
                }
            }
        }
        val visited = HashSet<String>()
        val existingTrashedPaths = merged.values.mapNotNull { it.trashedFilePath }.toHashSet()
        fun scanTrashDir(dir: File, inTrashFolder: Boolean, depth: Int) {
            if (depth > 3 || !dir.exists() || !dir.isDirectory || !dir.canRead()) return
            val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!visited.add(canonical)) return
            val nowTrashDir = inTrashFolder || dir.name.equals(".Trash", true) || dir.name.equals("Trash", true)
            dir.listFiles()?.forEach { child ->
                if (child.isDirectory) {
                    if (nowTrashDir || child.name.equals(".Trash", true) || child.name.equals("Trash", true)) {
                        scanTrashDir(child, inTrashFolder = true, depth = depth + 1)
                    }
                } else if (child.isFile && child.canRead() && child.length() > 0L) {
                    val name = child.name
                    val isTrashedName = name.startsWith(".trashed", true) || name.startsWith(".trash", true)
                    if (!nowTrashDir && !isTrashedName) return@forEach
                    if (child.absolutePath in existingTrashedPaths) return@forEach
                    val cPath = canonicalPathKey(child.absolutePath)
                    if (cPath.isNotBlank() && cPath in seenCanonicalPaths) return@forEach
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext !in videoExtensions) return@forEach
                    val fileUriStr = Uri.fromFile(child).toString()
                    if (fileUriStr in merged) return@forEach
                    val cleanTitle = stripTrashedPrefix(name).substringBeforeLast('.').ifBlank { "Trashed Video" }
                    val video = VideoItem(
                        id = fileUriStr,
                        contentUri = fileUriStr,
                        title = cleanTitle,
                        durationMs = 0L,
                        width = 0,
                        height = 0,
                        sizeBytes = child.length(),
                        mimeType = "video/*",
                        folderName = dir.name.ifBlank { ".Trash" },
                        dateAddedSec = child.lastModified() / 1000L,
                        thumbnailPath = getValidCachedThumbnailFile(context, fileUriStr)?.absolutePath
                    )
                    val sig = sigOf(video)
                    if (child.length() > 0L && sig in seenSignatures) return@forEach
                    seenSignatures.add(sig)
                    if (cPath.isNotBlank()) seenCanonicalPaths.add(cPath)
                    merged[fileUriStr] = TrashedVideoRecord(
                        video = video,
                        trashedAtMs = child.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis(),
                        trashedFilePath = child.absolutePath
                    )
                }
            }
        }
        trashedFileRoots.forEach { root ->
            val startInTrash = root.name.equals(".Trash", true) || root.name.equals("Trash", true)
            scanTrashDir(root, inTrashFolder = startInTrash, depth = 0)
        }

        merged.values.sortedByDescending { it.trashedAtMs }
    }

    fun deleteVideoOnDevice(
        context: Context,
        video: VideoItem,
        deletedBySystemPrompt: Boolean = false,
        trashedFilePath: String? = null
    ): Boolean {
        var deleted = deletedBySystemPrompt
        if (!deletedBySystemPrompt) {
            val uri = runCatching { Uri.parse(video.contentUri) }.getOrNull()
            if (uri != null) {
                when (uri.scheme?.lowercase()) {
                    "content" -> {
                        val resolvedMediaUri = resolveMediaStoreVideoUri(context, video, includeTrashed = true) ?: uri
                        deleted = runCatching {
                            if (DocumentsContract.isDocumentUri(context, uri)) {
                                DocumentsContract.deleteDocument(context.contentResolver, uri)
                            } else {
                                context.contentResolver.delete(resolvedMediaUri, null, null) > 0
                            }
                        }.getOrDefault(false)
                    }
                    "file" -> {
                        val resolvedMedia = resolveMediaStoreVideoUri(context, video, includeTrashed = true)
                        val directDeleted = runCatching {
                            uri.path?.let { p ->
                                val f = File(p)
                                !f.exists() || f.delete()
                            } ?: false
                        }.getOrDefault(false)
                        val mediaDeleted = if (resolvedMedia != null) {
                            runCatching { context.contentResolver.delete(resolvedMedia, null, null) > 0 }.getOrDefault(false)
                        } else false
                        deleted = directDeleted || mediaDeleted
                    }
                }
            }
        }
        if (!trashedFilePath.isNullOrBlank()) {
            runCatching {
                val tf = File(trashedFilePath)
                if (tf.exists() && tf.delete()) {
                    deleted = true
                }
            }
        }
        removePersistedVideoUri(context, video.contentUri)
        removeTrashedVideos(context, listOf(video.contentUri))
        invalidateThumbnail(context, video.contentUri)
        return deleted
    }

    data class VideoTransferResult(
        val succeeded: Int,
        val skipped: Int = 0,
        val failed: Int,
        val moved: Boolean,
        val pendingDeleteUris: List<Uri> = emptyList(),
        val pendingRecoverableSenders: List<IntentSender> = emptyList(),
        val pendingRecoverableItems: List<MusicRepository.RecoverableDeleteItem> = emptyList(),
        val migratedUriPairs: List<Pair<String, String>> = emptyList()
    )

    private data class VideoDeleteOutcome(
        val deleted: Boolean,
        val pendingDeleteUri: Uri? = null,
        val recoverableSender: IntentSender? = null
    )

    suspend fun listDeviceVideoFolders(
        context: Context,
        knownVideos: List<VideoItem> = emptyList()
    ): List<MediaScanner.DeviceFolderSummary> = withContext(Dispatchers.IO) {
        val counts = LinkedHashMap<String, Int>()
        val names = LinkedHashMap<String, String>()

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = buildList {
            @Suppress("DEPRECATION")
            add(MediaStore.Video.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.MediaColumns.IS_TRASHED)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(collection, projection, null, null, null)?.use { cursor ->
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else -1
                val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
                } else -1
                @Suppress("DEPRECATION")
                val extRoot = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
                while (cursor.moveToNext()) {
                    if (trashedCol >= 0 && cursor.getInt(trashedCol) == 1) continue
                    val dataPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val relPath = if (relCol >= 0) cursor.getString(relCol) ?: "" else ""
                    val folderPath = when {
                        dataPath.isNotBlank() -> File(dataPath).parent ?: continue
                        relPath.isNotBlank() -> "$extRoot/${relPath.trim('/')}"
                        else -> continue
                    }
                    if (folderPath.contains("/.trash", ignoreCase = true) ||
                        folderPath.endsWith("/Trash", ignoreCase = true)
                    ) continue
                    counts[folderPath] = (counts[folderPath] ?: 0) + 1
                    names.putIfAbsent(
                        folderPath,
                        folderPath.trimEnd('/').substringAfterLast('/').ifBlank { "Internal Storage" }
                    )
                }
            }
        }

        // Include readable file:// video folders already discovered
        knownVideos.forEach { video ->
            val uri = runCatching { Uri.parse(video.contentUri) }.getOrNull()
            if (uri?.scheme.equals("file", ignoreCase = true) && !uri?.path.isNullOrBlank()) {
                val parent = File(uri!!.path!!).parent ?: return@forEach
                if (!counts.containsKey(parent)) {
                    counts[parent] = (counts[parent] ?: 0) + 1
                    names.putIfAbsent(parent, File(parent).name.ifBlank { video.folderName })
                }
            }
        }

        // Ensure standard Movies / Download destinations are always available
        runCatching {
            listOf(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            ).forEach { dir ->
                if (dir != null) {
                    val p = dir.absolutePath
                    if (!counts.containsKey(p)) {
                        counts[p] = 0
                        names.putIfAbsent(p, dir.name.ifBlank { p.substringAfterLast('/') })
                    }
                }
            }
        }

        counts.entries.map { (path, count) ->
            MediaScanner.DeviceFolderSummary(
                path = path,
                name = names[path] ?: path.substringAfterLast('/').ifBlank { "Videos" },
                trackCount = count
            )
        }.sortedWith(
            compareByDescending<MediaScanner.DeviceFolderSummary> { it.trackCount > 0 }
                .thenBy { it.name.lowercase() }
        )
    }

    private fun tryDeleteMovedVideoSource(context: Context, video: VideoItem): VideoDeleteOutcome {
        val resolver = context.contentResolver
        val uri = runCatching { Uri.parse(video.contentUri) }.getOrNull()
        var deleted = false
        var pendingUri: Uri? = null
        var recoverableSender: IntentSender? = null

        if (uri != null) {
            when (uri.scheme?.lowercase()) {
                "file" -> {
                    val filePath = uri.path
                    val fileDeleted = if (!filePath.isNullOrBlank()) {
                        val f = File(filePath)
                        if (!f.exists()) true else runCatching { f.delete() }.getOrDefault(false)
                    } else false
                    val resolvedMedia = resolveMediaStoreVideoUri(context, video, includeTrashed = true)
                    var mediaDeleted = false
                    if (resolvedMedia != null) {
                        try {
                            mediaDeleted = resolver.delete(resolvedMedia, null, null) > 0
                        } catch (sec: SecurityException) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                                recoverableSender = sec.userAction.actionIntent.intentSender
                            }
                            pendingUri = resolvedMedia
                        } catch (_: Throwable) {
                            pendingUri = resolvedMedia
                        }
                    }
                    if (!fileDeleted && !filePath.isNullOrBlank() && File(filePath).exists() && resolvedMedia != null && pendingUri == null) {
                        pendingUri = resolvedMedia
                    }
                    deleted = fileDeleted && (!File(filePath ?: "").exists())
                    if (deleted && !filePath.isNullOrBlank()) {
                        runCatching {
                            MediaScannerConnection.scanFile(context, arrayOf(filePath), null, null)
                        }
                    }
                    if (!deleted && mediaDeleted && filePath != null && !File(filePath).exists()) {
                        deleted = true
                    }
                }
                "content" -> {
                    if (DocumentsContract.isDocumentUri(context, uri)) {
                        deleted = runCatching {
                            DocumentsContract.deleteDocument(resolver, uri)
                        }.getOrDefault(false)
                    } else {
                        val targetMedia = resolveMediaStoreVideoUri(context, video, includeTrashed = true) ?: uri
                        try {
                            deleted = resolver.delete(targetMedia, null, null) > 0
                        } catch (sec: SecurityException) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                                recoverableSender = sec.userAction.actionIntent.intentSender
                            }
                            if (targetMedia.authority == MediaStore.AUTHORITY) {
                                pendingUri = targetMedia
                            }
                        } catch (_: Throwable) {
                            if (targetMedia.authority == MediaStore.AUTHORITY) {
                                pendingUri = targetMedia
                            }
                        }
                        if (!deleted && pendingUri == null && targetMedia.authority == MediaStore.AUTHORITY) {
                            pendingUri = targetMedia
                        }
                    }
                }
            }
        }

        if (deleted) {
            removePersistedVideoUri(context, video.contentUri)
            invalidateThumbnail(context, video.contentUri)
        }
        return VideoDeleteOutcome(
            deleted = deleted,
            pendingDeleteUri = if (!deleted) pendingUri else null,
            recoverableSender = if (!deleted) recoverableSender else null
        )
    }

    /**
     * Copies or moves selected videos into a device folder or granted SAF tree URI
     * with byte-size verification, conflict handling, same-folder guards, and OS delete fallback.
     */
    suspend fun copyOrMoveVideosToFolder(
        context: Context,
        videos: List<VideoItem>,
        targetFolderPath: String?,
        targetTreeUri: String?,
        move: Boolean,
        subfolderName: String? = null,
        conflictPolicy: MusicRepository.TransferConflictPolicy = MusicRepository.TransferConflictPolicy.RENAME,
        onProgress: ((MusicRepository.TransferProgress) -> Unit)? = null
    ): VideoTransferResult = withContext(Dispatchers.IO) {
        if (videos.isEmpty()) return@withContext VideoTransferResult(0, 0, 0, move)
        val cleanSub = subfolderName
            ?.trim()
            ?.replace(Regex("[/\\\\:*?\"<>|\\u0000-\\u001F]"), "_")
            ?.trim('.', ' ')
            ?.takeIf { it.isNotBlank() }

        var success = 0
        var skipped = 0
        var fail = 0
        val pendingDeleteUris = LinkedHashSet<Uri>()
        val pendingSenders = mutableListOf<IntentSender>()
        val pendingRecoverableItems = mutableListOf<MusicRepository.RecoverableDeleteItem>()
        val migratedPairs = mutableListOf<Pair<String, String>>()
        val resolver = context.contentResolver

        fun openVideoStream(video: VideoItem): InputStream? = runCatching {
            val uri = Uri.parse(video.contentUri)
            when (uri.scheme?.lowercase()) {
                "file" -> uri.path?.let { p -> File(p).takeIf { it.exists() }?.let(::FileInputStream) }
                "content" -> resolver.openInputStream(uri)
                else -> null
            }
        }.getOrNull()

        fun resolveExpectedVideoBytes(video: VideoItem): Long {
            val uri = runCatching { Uri.parse(video.contentUri) }.getOrNull()
            if (uri?.scheme.equals("file", ignoreCase = true) && !uri?.path.isNullOrBlank()) {
                val f = File(uri!!.path!!)
                if (f.exists() && f.length() > 0L) return f.length()
            } else if (uri != null) {
                runCatching {
                    resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length > 0L) return afd.length
                    }
                }
            }
            return video.sizeBytes.coerceAtLeast(0L)
        }

        fun isVerifiedByteCopy(copied: Long, expected: Long): Boolean {
            if (copied <= 0L) return false
            return expected <= 0L || copied == expected
        }

        fun resolveSourceVideoPath(video: VideoItem): String? {
            val uri = runCatching { Uri.parse(video.contentUri) }.getOrNull() ?: return null
            if (uri.scheme.equals("file", ignoreCase = true)) return uri.path
            if (uri.authority == MediaStore.AUTHORITY) {
                @Suppress("DEPRECATION")
                return runCatching {
                    resolver.query(uri, arrayOf(MediaStore.Video.Media.DATA), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
                    }
                }.getOrNull()
            }
            return null
        }

        fun resolveUniqueFile(dir: File, base: String, ext: String): File {
            val candidate = if (ext.isNotEmpty()) File(dir, "$base.$ext") else File(dir, base)
            if (!candidate.exists()) return candidate
            var i = 1
            while (i < 500) {
                val next = if (ext.isNotEmpty()) File(dir, "$base ($i).$ext") else File(dir, "$base ($i)")
                if (!next.exists()) return next
                i++
            }
            return candidate
        }

        fun resolveExistingMediaStoreVideo(relativePath: String, displayName: String): Uri? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
            val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val sel = "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
            return runCatching {
                resolver.query(collection, arrayOf(MediaStore.Video.Media._ID), sel, arrayOf(relativePath, displayName), null)?.use { c ->
                    if (c.moveToFirst()) {
                        val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.Video.Media._ID))
                        ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    } else null
                }
            }.getOrNull()
        }

        suspend fun suspendScanVideoFile(path: String, mime: String): Uri? =
            withTimeoutOrNull(3500L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf(mime)) { _, uri ->
                            if (cont.isActive) cont.resume(uri)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }

        fun resolveExt(video: VideoItem): String {
            val uriExt = video.contentUri.substringAfterLast('.', "").substringBefore('?').lowercase()
            if (uriExt in videoExtensions) return uriExt
            val mimeExt = video.mimeType.substringAfterLast('/', "").lowercase()
            if (mimeExt in videoExtensions) return mimeExt
            return "mp4"
        }

        videos.forEachIndexed { index, video ->
            onProgress?.invoke(
                MusicRepository.TransferProgress(
                    completed = index,
                    total = videos.size,
                    currentName = video.title,
                    moving = move
                )
            )
            val safeBase = video.title
                .replace(Regex("[/\\\\:*?\"<>|\\u0000-\\u001F]"), "_")
                .trim('.', ' ')
                .ifBlank { "video_${System.currentTimeMillis()}" }
            val ext = resolveExt(video)
            val requestedName = if (ext.isNotEmpty()) "$safeBase.$ext" else safeBase
            val mime = video.mimeType.takeIf { it.startsWith("video/") } ?: "video/mp4"
            val expectedBytes = resolveExpectedVideoBytes(video)
            var transferred = false
            var wasSkipped = false
            var newContentUri: String? = null

            if (!targetTreeUri.isNullOrBlank()) {
                val treeUri = runCatching { Uri.parse(targetTreeUri) }.getOrNull()
                val rootDoc = treeUri?.let { DocumentFile.fromTreeUri(context, it) }
                val destParent = if (rootDoc != null && rootDoc.canWrite() && cleanSub != null) {
                    rootDoc.findFile(cleanSub)?.takeIf { it.isDirectory } ?: rootDoc.createDirectory(cleanSub)
                } else {
                    rootDoc?.takeIf { it.canWrite() }
                }
                if (destParent != null && destParent.canWrite()) {
                    val existingDoc = destParent.findFile(requestedName)
                    val sameExactUri = existingDoc != null && existingDoc.uri.toString() == video.contentUri
                    if (sameExactUri && (move || conflictPolicy != MusicRepository.TransferConflictPolicy.RENAME)) {
                        wasSkipped = true
                    } else {
                        val targetName = when (conflictPolicy) {
                            MusicRepository.TransferConflictPolicy.SKIP -> {
                                if (existingDoc != null) {
                                    wasSkipped = true
                                    null
                                } else requestedName
                            }
                            MusicRepository.TransferConflictPolicy.REPLACE -> {
                                if (existingDoc != null && !sameExactUri) {
                                    runCatching { existingDoc.delete() }
                                }
                                requestedName
                            }
                            MusicRepository.TransferConflictPolicy.RENAME -> {
                                var nextName = requestedName
                                var c = 1
                                while (destParent.findFile(nextName) != null && c < 500) {
                                    nextName = if (ext.isNotEmpty()) "$safeBase ($c).$ext" else "$safeBase ($c)"
                                    c++
                                }
                                nextName
                            }
                        }

                        if (!wasSkipped && targetName != null) {
                            val destDoc = destParent.createFile(mime, targetName)
                            if (destDoc != null) {
                                var copiedBytes = -1L
                                val copiedOk = runCatching {
                                    openVideoStream(video)?.use { inp ->
                                        resolver.openOutputStream(destDoc.uri)?.use { out ->
                                            copiedBytes = inp.copyTo(out, 32 * 1024)
                                        } ?: return@runCatching false
                                    } ?: return@runCatching false
                                    isVerifiedByteCopy(copiedBytes, expectedBytes)
                                }.getOrDefault(false)
                                if (copiedOk) {
                                    newContentUri = destDoc.uri.toString()
                                    if (move) {
                                        val del = tryDeleteMovedVideoSource(context, video)
                                        del.pendingDeleteUri?.let { pendingDeleteUris.add(it) }
                                        del.recoverableSender?.let { sender ->
                                            pendingSenders.add(sender)
                                            del.pendingDeleteUri?.let { uri ->
                                                pendingRecoverableItems.add(MusicRepository.RecoverableDeleteItem(uri, sender))
                                            }
                                        }
                                    }
                                    transferred = true
                                } else {
                                    runCatching { destDoc.delete() }
                                }
                            }
                        }
                    }
                }
            } else if (!targetFolderPath.isNullOrBlank()) {
                val targetDir = if (cleanSub != null) File(targetFolderPath, cleanSub) else File(targetFolderPath)
                val sourcePath = resolveSourceVideoPath(video)
                val sourceParent = sourcePath?.let { File(it).parent?.trimEnd('/') }
                val targetDirNorm = targetDir.absolutePath.trimEnd('/')
                val sameFolder = sourceParent != null && sourceParent.equals(targetDirNorm, ignoreCase = true)
                val requestedFile = File(targetDir, requestedName)
                val sameExactFile = sourcePath != null &&
                    File(sourcePath).absolutePath.equals(requestedFile.absolutePath, ignoreCase = true)

                if (sameFolder && move) {
                    wasSkipped = true
                } else if (sameExactFile && conflictPolicy != MusicRepository.TransferConflictPolicy.RENAME) {
                    wasSkipped = true
                } else {
                    if (runCatching { if (!targetDir.exists()) targetDir.mkdirs(); targetDir.exists() && targetDir.canWrite() }.getOrDefault(false)) {
                        val destFile: File? = when (conflictPolicy) {
                            MusicRepository.TransferConflictPolicy.RENAME -> resolveUniqueFile(targetDir, safeBase, ext)
                            MusicRepository.TransferConflictPolicy.SKIP -> {
                                if (requestedFile.exists()) {
                                    wasSkipped = true
                                    null
                                } else requestedFile
                            }
                            MusicRepository.TransferConflictPolicy.REPLACE -> {
                                if (requestedFile.exists() && !sameExactFile) {
                                    runCatching { requestedFile.delete() }
                                }
                                requestedFile
                            }
                        }

                        if (!wasSkipped && destFile != null) {
                            var copiedBytes = -1L
                            val streamOk = runCatching {
                                openVideoStream(video)?.use { inp ->
                                    FileOutputStream(destFile).use { out ->
                                        copiedBytes = inp.copyTo(out, 32 * 1024)
                                    }
                                    true
                                } ?: false
                            }.getOrDefault(false)
                            val copiedOk = streamOk &&
                                destFile.exists() &&
                                isVerifiedByteCopy(copiedBytes, expectedBytes) &&
                                destFile.length() == copiedBytes
                            if (copiedOk) {
                                val scanned = suspendScanVideoFile(destFile.absolutePath, mime)
                                newContentUri = scanned?.toString() ?: Uri.fromFile(destFile).toString()
                                if (move) {
                                    val del = tryDeleteMovedVideoSource(context, video)
                                    del.pendingDeleteUri?.let { pendingDeleteUris.add(it) }
                                    del.recoverableSender?.let { sender ->
                                        pendingSenders.add(sender)
                                        del.pendingDeleteUri?.let { uri ->
                                            pendingRecoverableItems.add(MusicRepository.RecoverableDeleteItem(uri, sender))
                                        }
                                    }
                                }
                                transferred = true
                            } else {
                                runCatching { destFile.delete() }
                            }
                        }
                    }

                    if (!transferred && !wasSkipped && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        @Suppress("DEPRECATION")
                        val extRoot = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
                        val rawRel = targetDir.absolutePath.removePrefix(extRoot).trim('/')
                        val fallbackRel = "${Environment.DIRECTORY_MOVIES}/Mika"
                        val allowedRoots = setOf("movies", "dcim", "pictures", "download", "downloads")
                        val topSeg = rawRel.substringBefore('/').lowercase()
                        val relPath = (if (rawRel.isNotBlank() && !rawRel.startsWith("/") && topSeg in allowedRoots) rawRel else fallbackRel).trimEnd('/') + "/"
                        val existingMedia = resolveExistingMediaStoreVideo(relPath, requestedName)
                        var proceedMediaStore = true
                        var displayName = requestedName
                        if (existingMedia != null) {
                            when (conflictPolicy) {
                                MusicRepository.TransferConflictPolicy.SKIP -> {
                                    wasSkipped = true
                                    proceedMediaStore = false
                                }
                                MusicRepository.TransferConflictPolicy.REPLACE -> {
                                    if (existingMedia.toString() == video.contentUri) {
                                        wasSkipped = true
                                        proceedMediaStore = false
                                    } else {
                                        runCatching { resolver.delete(existingMedia, null, null) }
                                    }
                                }
                                MusicRepository.TransferConflictPolicy.RENAME -> {
                                    var c = 1
                                    while (resolveExistingMediaStoreVideo(relPath, displayName) != null && c < 200) {
                                        displayName = if (ext.isNotEmpty()) "$safeBase ($c).$ext" else "$safeBase ($c)"
                                        c++
                                    }
                                }
                            }
                        }

                        if (proceedMediaStore) {
                            val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                            val safeMime = mime.takeIf { it.startsWith("video/", ignoreCase = true) }
                                ?: android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase())
                                    ?.takeIf { it.startsWith("video/", ignoreCase = true) }
                                ?: "video/mp4"
                            val values = ContentValues().apply {
                                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                                put(MediaStore.MediaColumns.MIME_TYPE, safeMime)
                                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                                put(MediaStore.MediaColumns.IS_PENDING, 1)
                            }
                            val inserted = runCatching { resolver.insert(collection, values) }.getOrNull()
                                ?: if (relPath != "$fallbackRel/") {
                                    values.put(MediaStore.MediaColumns.RELATIVE_PATH, "$fallbackRel/")
                                    runCatching { resolver.insert(collection, values) }.getOrNull()
                                } else null
                                ?: run {
                                    values.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                                    values.put(MediaStore.MediaColumns.RELATIVE_PATH, "$fallbackRel/")
                                    runCatching { resolver.insert(collection, values) }.getOrNull()
                                }
                            if (inserted != null) {
                                var copiedBytes = -1L
                                val written = runCatching {
                                    openVideoStream(video)?.use { inp ->
                                        resolver.openOutputStream(inserted)?.use { out ->
                                            copiedBytes = inp.copyTo(out, 32 * 1024)
                                        } ?: return@runCatching false
                                    } ?: return@runCatching false
                                    isVerifiedByteCopy(copiedBytes, expectedBytes)
                                }.getOrDefault(false)
                                if (written) {
                                    runCatching {
                                        resolver.update(
                                            inserted,
                                            ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                                            null,
                                            null
                                        )
                                    }
                                    newContentUri = inserted.toString()
                                    if (move) {
                                        val del = tryDeleteMovedVideoSource(context, video)
                                        del.pendingDeleteUri?.let { pendingDeleteUris.add(it) }
                                        del.recoverableSender?.let { sender ->
                                            pendingSenders.add(sender)
                                            del.pendingDeleteUri?.let { uri ->
                                                pendingRecoverableItems.add(MusicRepository.RecoverableDeleteItem(uri, sender))
                                            }
                                        }
                                    }
                                    transferred = true
                                } else {
                                    runCatching { resolver.delete(inserted, null, null) }
                                }
                            }
                        }
                    }
                }
            }

            when {
                wasSkipped -> skipped++
                transferred -> {
                    success++
                    if (move && !newContentUri.isNullOrBlank()) {
                        migratedPairs.add(video.contentUri to newContentUri)
                    }
                }
                else -> fail++
            }
        }
        onProgress?.invoke(
            MusicRepository.TransferProgress(
                completed = videos.size,
                total = videos.size,
                currentName = "",
                moving = move
            )
        )
        VideoTransferResult(
            succeeded = success,
            skipped = skipped,
            failed = fail,
            moved = move,
            pendingDeleteUris = pendingDeleteUris.toList(),
            pendingRecoverableSenders = pendingSenders,
            pendingRecoverableItems = pendingRecoverableItems,
            migratedUriPairs = migratedPairs
        )
    }

    fun clearCache(context: Context): Long {
        thumbMemoryCache.evictAll()
        var freed = MikaPersistentCache.clearCategory(context, CacheCategory.VIDEO_THUMBS)
        val legacyDir = File(context.cacheDir, THUMB_DIR)
        if (legacyDir.exists()) {
            legacyDir.listFiles()?.forEach {
                freed += it.length()
                it.delete()
            }
        }
        return freed
    }

    fun getCacheSizeBytes(context: Context): Long {
        return MikaPersistentCache.calculateCategorySizeBytes(context, CacheCategory.VIDEO_THUMBS)
    }

    /**
     * Automatically discovers videos from:
     * 1) MediaStore.Video.Media + MediaStore.Files (across API versions where accessible, zero READ_MEDIA_VIDEO)
     * 2) All persisted SAF trees (video trees + audio included trees + ContentResolver persistedUriPermissions)
     * 3) Readable public & app-external video directories (Movies, DCIM, Download, Pictures, Video, etc.)
     * 4) Persisted individual picked document URIs
     *
     * Metadata is cached by URI+size+mtime so subsequent refreshes complete instantaneously,
     * and thumbnail decoding/extraction is deferred until cards actually scroll into view.
     */
    suspend fun loadAllVideos(
        context: Context,
        extraTreeUris: Set<String> = emptySet(),
        obeyNoMedia: Boolean = true,
        excludedFolders: Set<String> = emptySet(),
        extensionBlacklist: Set<String> = emptySet()
    ): List<VideoItem> = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val metaCache = loadMetaCache(context, prefs)
        val metaCacheDirty = AtomicBoolean(false)
        val collected = ConcurrentHashMap<String, VideoItem>()
        val dedupBySig = ConcurrentHashMap<String, VideoItem>()
        val normalizedBlacklist = extensionBlacklist
            .map { it.trim().trimStart('.').lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
        val excludedFolderNames = excludedFolders.map {
            it.trimEnd('/').substringAfterLast('/').lowercase()
        }.filter { it.isNotBlank() }.toSet()
        val trashedVideoUris = loadTrashedVideoUris(context)

        fun isTrashedVideo(nameOrTitle: String, path: String = "", relPath: String = ""): Boolean {
            val clean = nameOrTitle.trim()
            if (clean.startsWith(".trashed", ignoreCase = true) || clean.startsWith(".trash", ignoreCase = true)) return true
            val p = path.replace('\\', '/').lowercase()
            if (p.contains("/.trashed") || p.contains("/.trash") || p.contains("/trash/")) return true
            val r = relPath.replace('\\', '/').lowercase()
            if (r.contains(".trashed") || r.contains(".trash") || r.contains("/trash/")) return true
            return false
        }

        fun registerVideo(item: VideoItem) {
            if (item.contentUri in trashedVideoUris) return
            if (isTrashedVideo(item.title, relPath = item.folderName)) return
            val titleExt = item.title.substringAfterLast('.', "").lowercase()
            val uriExt = item.contentUri.substringAfterLast('.', "").substringBefore('?').lowercase()
            if ((titleExt.isNotEmpty() && titleExt in normalizedBlacklist) ||
                (uriExt.isNotEmpty() && uriExt in normalizedBlacklist)
            ) {
                return
            }
            if (item.folderName.lowercase() in excludedFolderNames ||
                item.folderName.equals("Trash", ignoreCase = true) ||
                item.folderName.equals(".Trash", ignoreCase = true)
            ) {
                return
            }
            val sig = buildDedupSignature(item.title, item.sizeBytes, item.durationMs)
            if (sig != null) {
                val existing = dedupBySig[sig]
                if (existing != null) {
                    if (existing.durationMs >= item.durationMs && existing.height >= item.height) {
                        return
                    }
                    collected.remove(existing.contentUri)
                }
                dedupBySig[sig] = item
            }
            collected[item.contentUri] = item
        }

        // Source A: MediaStore (instant cursor read)
        queryMediaStoreVideos(context).forEach(::registerVideo)
        queryMediaStoreFilesForVideos(context, collected.keys).forEach(::registerVideo)

        // Source B: All readable public / app storage directories
        val fileCandidates = scanReadablePublicVideoFiles(
            context = context,
            obeyNoMedia = obeyNoMedia,
            excludedFolders = excludedFolders,
            blacklist = normalizedBlacklist
        )
        if (fileCandidates.isNotEmpty()) {
            coroutineScope {
                fileCandidates.map { candidate ->
                    async(Dispatchers.IO) {
                        probeSemaphore.withPermit {
                            resolveFileCandidate(context, candidate, metaCache, metaCacheDirty)
                        }
                    }
                }.awaitAll().filterNotNull().forEach(::registerVideo)
            }
        }

        // Source C: All granted SAF trees (saved video trees + library included trees + OS persisted permissions)
        val allTreeUriStrings = LinkedHashSet<String>()
        allTreeUriStrings.addAll(prefs.getStringSet(KEY_TREE_URIS, emptySet()).orEmpty())
        allTreeUriStrings.addAll(extraTreeUris)
        runCatching {
            context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission && DocumentsContract.isTreeUri(it.uri) }
                .forEach { allTreeUriStrings.add(it.uri.toString()) }
        }

        val safCandidates = CollectionsSafCollector()
        for (treeStr in allTreeUriStrings) {
            val treeUri = runCatching { Uri.parse(treeStr) }.getOrNull() ?: continue
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
            val folderTitle = rootDocId.substringAfterLast(':').substringAfterLast('/')
                .ifBlank { "Videos" }
            walkTreeCandidates(
                context = context,
                treeUri = treeUri,
                parentDocId = rootDocId,
                folderName = folderTitle,
                visitedDocIds = HashSet(),
                out = safCandidates,
                depth = 0,
                obeyNoMedia = obeyNoMedia,
                excludedFolderNames = excludedFolderNames,
                blacklist = normalizedBlacklist
            )
        }

        if (safCandidates.items.isNotEmpty()) {
            coroutineScope {
                safCandidates.items.map { candidate ->
                    async(Dispatchers.IO) {
                        if (collected.containsKey(candidate.uri.toString())) return@async null
                        probeSemaphore.withPermit {
                            inspectCandidateFast(
                                context = context,
                                uri = candidate.uri,
                                folderName = candidate.folderName,
                                displayName = candidate.displayName,
                                sizeBytes = candidate.sizeBytes,
                                lastModSec = candidate.lastModSec,
                                mimeType = candidate.mimeType,
                                metaCache = metaCache,
                                metaCacheDirty = metaCacheDirty
                            )
                        }
                    }
                }.awaitAll().filterNotNull().forEach(::registerVideo)
            }
        }

        // Source D: Individually picked video URIs (fallback / Photo Picker)
        val savedFiles = prefs.getStringSet(KEY_FILE_URIS, emptySet()).orEmpty()
        if (savedFiles.isNotEmpty()) {
            coroutineScope {
                savedFiles.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
                    .filter { !collected.containsKey(it.toString()) }
                    .map { uri ->
                        async(Dispatchers.IO) {
                            probeSemaphore.withPermit {
                                inspectVideoUriWithCache(
                                    context,
                                    uri,
                                    folderName = "Selected Videos",
                                    metaCache = metaCache,
                                    metaCacheDirty = metaCacheDirty
                                )
                            }
                        }
                    }
                    .awaitAll()
                    .filterNotNull()
                    .forEach(::registerVideo)
            }
        }

        if (metaCacheDirty.get()) {
            saveMetaCache(context, metaCache)
        }
        collected.values.toList()
    }

    internal fun buildDedupSignature(title: String, sizeBytes: Long, durationMs: Long): String? {
        if (sizeBytes <= 0L) return null
        val normTitle = title.trim().lowercase()
        val durBucket = if (durationMs > 0L) (durationMs / 1000L) else -1L
        return "$normTitle|$sizeBytes|$durBucket"
    }

    internal fun getPersistedPickedVideoUris(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_FILE_URIS, emptySet())
            .orEmpty()
            .toSet()

    internal fun getPersistedVideoFolderTreeUris(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_TREE_URIS, emptySet())
            .orEmpty()
            .toSet()

    internal fun collectSafTreeCandidates(
        context: Context,
        treeUris: Set<String>,
        obeyNoMedia: Boolean,
        excludedFolderNames: Set<String>,
        blacklist: Set<String>
    ): List<SafCandidateRecord> {
        val collector = CollectionsSafCollector()
        for (treeStr in treeUris) {
            val treeUri = runCatching { Uri.parse(treeStr) }.getOrNull() ?: continue
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
            val folderTitle = rootDocId.substringAfterLast(':').substringAfterLast('/')
                .ifBlank { "Videos" }
            walkTreeCandidates(
                context = context,
                treeUri = treeUri,
                parentDocId = rootDocId,
                folderName = folderTitle,
                visitedDocIds = HashSet(),
                out = collector,
                depth = 0,
                obeyNoMedia = obeyNoMedia,
                excludedFolderNames = excludedFolderNames,
                blacklist = blacklist
            )
        }
        return collector.items.map {
            SafCandidateRecord(
                uri = it.uri,
                folderName = it.folderName,
                displayName = it.displayName,
                sizeBytes = it.sizeBytes,
                lastModSec = it.lastModSec,
                mimeType = it.mimeType
            )
        }
    }

    internal suspend fun probeSafCandidate(
        context: Context,
        candidate: SafCandidateRecord
    ): VideoItem = withContext(Dispatchers.IO) {
        coroutineContext.ensureActive()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val metaCache = loadMetaCache(context, prefs)
        val dirty = AtomicBoolean(false)
        val item = probeSemaphore.withPermit {
            coroutineContext.ensureActive()
            inspectCandidateFast(
                context = context,
                uri = candidate.uri,
                folderName = candidate.folderName,
                displayName = candidate.displayName,
                sizeBytes = candidate.sizeBytes,
                lastModSec = candidate.lastModSec,
                mimeType = candidate.mimeType,
                metaCache = metaCache,
                metaCacheDirty = dirty
            )
        }
        if (dirty.get()) saveMetaCache(context, metaCache)
        item
    }

    internal fun findPublicVideoFiles(
        context: Context,
        obeyNoMedia: Boolean,
        excludedFolders: Set<String>,
        blacklist: Set<String>
    ): List<File> = scanReadablePublicVideoFiles(
        context = context,
        obeyNoMedia = obeyNoMedia,
        excludedFolders = excludedFolders,
        blacklist = blacklist
    )

    internal suspend fun probeFileVideo(context: Context, file: File): VideoItem? = withContext(Dispatchers.IO) {
        coroutineContext.ensureActive()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val metaCache = loadMetaCache(context, prefs)
        val dirty = AtomicBoolean(false)
        val item = probeSemaphore.withPermit {
            coroutineContext.ensureActive()
            resolveFileCandidate(context, file, metaCache, dirty)
        }
        if (dirty.get()) saveMetaCache(context, metaCache)
        item
    }

    internal fun queryMediaStoreVideoRecords(context: Context): List<MediaStoreVideoRecord> {
        val result = ArrayList<MediaStoreVideoRecord>()
        val seenUris = HashSet<String>()
        val collections: List<Pair<Uri, Uri>> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val volumes = runCatching { MediaStore.getExternalVolumeNames(context) }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: setOf(MediaStore.VOLUME_EXTERNAL)
            volumes.map { vol ->
                val uri = MediaStore.Video.Media.getContentUri(vol)
                uri to uri
            }
        } else {
            listOf(MediaStore.Video.Media.EXTERNAL_CONTENT_URI to MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        }
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            @Suppress("DEPRECATION")
            add(MediaStore.Video.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.MediaColumns.IS_TRASHED)
            }
        }.toTypedArray()

        for ((collection, itemBaseUri) in collections) {
            runCatching {
                context.contentResolver.query(
                    collection,
                    projection,
                    null,
                    null,
                    "${MediaStore.Video.Media.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                    val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                    val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                    val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                    val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                    val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                    val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                    val addedCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                    val modCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                    val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                    @Suppress("DEPRECATION")
                    val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                    val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                    } else -1
                    val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
                    } else -1

                    while (cursor.moveToNext()) {
                        if (trashedCol >= 0 && cursor.getInt(trashedCol) == 1) continue
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                        val dataPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                        val relPath = if (relCol >= 0) cursor.getString(relCol) ?: "" else ""
                        if (displayName.startsWith(".trashed", ignoreCase = true) ||
                            displayName.startsWith(".trash", ignoreCase = true) ||
                            dataPath.replace('\\', '/').lowercase().let { it.contains("/.trashed") || it.contains("/.trash") || it.contains("/trash/") } ||
                            relPath.replace('\\', '/').lowercase().let { it.contains(".trashed") || it.contains(".trash") || it.contains("/trash/") }
                        ) continue

                        val id = cursor.getLong(idCol)
                        val uri = ContentUris.withAppendedId(itemBaseUri, id)
                        val uriStr = uri.toString()
                        if (!seenUris.add(uriStr)) continue
                        val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) ?: "" else ""
                        val title = rawTitle.ifBlank { displayName.substringBeforeLast('.') }.ifBlank { "Video" }
                        val dur = if (durCol >= 0) cursor.getLong(durCol) else 0L
                        val sz = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                        if (dur <= 0L && sz <= 0L) continue
                        val w = if (widthCol >= 0) cursor.getInt(widthCol) else 0
                        val h = if (heightCol >= 0) cursor.getInt(heightCol) else 0
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "video/*" else "video/*"
                        val added = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                        val mod = if (modCol >= 0) cursor.getLong(modCol) else added
                        val bucket: String = (if (bucketCol >= 0) cursor.getString(bucketCol) else null)
                            ?.takeIf { it.isNotBlank() }
                            ?: (if (dataPath.isNotBlank()) File(dataPath).parentFile?.name else null)?.takeIf { it.isNotBlank() }
                            ?: "Videos"
                        val cachedThumb = getValidCachedThumbnailFile(context, uriStr)

                        result.add(
                            MediaStoreVideoRecord(
                                item = VideoItem(
                                    id = uriStr,
                                    contentUri = uriStr,
                                    title = title,
                                    durationMs = dur,
                                    width = w,
                                    height = h,
                                    sizeBytes = sz,
                                    mimeType = mime,
                                    folderName = bucket,
                                    dateAddedSec = added,
                                    thumbnailPath = cachedThumb?.absolutePath,
                                    folderPath = resolveAbsoluteVideoFolderPath(
                                        dataPath = dataPath,
                                        relPath = relPath
                                    )
                                ),
                                dateModifiedSec = mod,
                                filePath = dataPath,
                                relativePath = relPath
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    internal fun queryMediaStoreFileVideoRecords(
        context: Context,
        alreadyCollectedUris: Set<String>
    ): List<MediaStoreVideoRecord> {
        val result = ArrayList<MediaStoreVideoRecord>()
        val seenUris = HashSet<String>(alreadyCollectedUris)
        val volumeNames: List<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { MediaStore.getExternalVolumeNames(context).toList() }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf("external")
        } else {
            listOf("external")
        }
        val projection = buildList {
            add(MediaStore.Files.FileColumns._ID)
            add(MediaStore.Files.FileColumns.TITLE)
            add(MediaStore.Files.FileColumns.DISPLAY_NAME)
            add(MediaStore.Files.FileColumns.SIZE)
            add(MediaStore.Files.FileColumns.MIME_TYPE)
            add(MediaStore.Files.FileColumns.DATE_ADDED)
            add(MediaStore.Files.FileColumns.DATE_MODIFIED)
            add(MediaStore.Files.FileColumns.MEDIA_TYPE)
            @Suppress("DEPRECATION")
            add(MediaStore.Files.FileColumns.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.DURATION)
                add(MediaStore.MediaColumns.WIDTH)
                add(MediaStore.MediaColumns.HEIGHT)
                add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.MediaColumns.IS_TRASHED)
            }
        }.toTypedArray()
        val extSelectionClauses = videoExtensions.joinToString(" OR ") { ext ->
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.$ext'"
        }
        val selection = "(" +
            "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO} OR " +
            "${MediaStore.Files.FileColumns.MIME_TYPE} LIKE 'video/%' OR " +
            extSelectionClauses +
            ")"

        for (vol in volumeNames) {
            val collection = MediaStore.Files.getContentUri(vol)
            val videoBase = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(vol)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            runCatching {
                context.contentResolver.query(
                    collection,
                    projection,
                    selection,
                    null,
                    "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val titleCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.TITLE)
                    val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val mimeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                    val addedCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_ADDED)
                    val modCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    val mediaTypeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)
                    @Suppress("DEPRECATION")
                    val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    val durCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.MediaColumns.DURATION) else -1
                    val widthCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH) else -1
                    val heightCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT) else -1
                    val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME) else -1
                    val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1
                    val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED) else -1

                    while (cursor.moveToNext()) {
                        if (trashedCol >= 0 && cursor.getInt(trashedCol) == 1) continue
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                        val dataPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                        val relPath = if (relCol >= 0) cursor.getString(relCol) ?: "" else ""
                        if (displayName.startsWith(".trashed", ignoreCase = true) ||
                            displayName.startsWith(".trash", ignoreCase = true) ||
                            dataPath.replace('\\', '/').lowercase().let { it.contains("/.trashed") || it.contains("/.trash") || it.contains("/trash/") } ||
                            relPath.replace('\\', '/').lowercase().let { it.contains(".trashed") || it.contains(".trash") || it.contains("/trash/") }
                        ) continue

                        val id = cursor.getLong(idCol)
                        val mediaType = if (mediaTypeCol >= 0) cursor.getInt(mediaTypeCol) else MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                        val baseUri = if (mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) videoBase else collection
                        val uri = ContentUris.withAppendedId(baseUri, id)
                        val uriStr = uri.toString()
                        if (!seenUris.add(uriStr)) continue

                        val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) ?: "" else ""
                        val title = rawTitle.ifBlank { displayName.substringBeforeLast('.') }.ifBlank { "Video" }
                        val sz = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                        val dur = if (durCol >= 0) cursor.getLong(durCol) else 0L
                        if (sz <= 0L && dur <= 0L) continue
                        val w = if (widthCol >= 0) cursor.getInt(widthCol) else 0
                        val h = if (heightCol >= 0) cursor.getInt(heightCol) else 0
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "video/*" else "video/*"
                        val added = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                        val mod = if (modCol >= 0) cursor.getLong(modCol) else added
                        val bucket: String = (if (bucketCol >= 0) cursor.getString(bucketCol) else null)
                            ?.takeIf { it.isNotBlank() }
                            ?: (if (dataPath.isNotBlank()) File(dataPath).parentFile?.name else null)?.takeIf { it.isNotBlank() }
                            ?: (if (relPath.isNotBlank()) relPath.trimEnd('/').substringAfterLast('/') else null)?.takeIf { it.isNotBlank() }
                            ?: "Videos"
                        val cachedThumb = getValidCachedThumbnailFile(context, uriStr)

                        result.add(
                            MediaStoreVideoRecord(
                                item = VideoItem(
                                    id = uriStr,
                                    contentUri = uriStr,
                                    title = title,
                                    durationMs = dur,
                                    width = w,
                                    height = h,
                                    sizeBytes = sz,
                                    mimeType = mime,
                                    folderName = bucket,
                                    dateAddedSec = added,
                                    thumbnailPath = cachedThumb?.absolutePath,
                                    folderPath = resolveAbsoluteVideoFolderPath(
                                        dataPath = dataPath,
                                        relPath = relPath
                                    )
                                ),
                                dateModifiedSec = mod,
                                filePath = dataPath,
                                relativePath = relPath
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    internal data class PickedUriHeader(
        val accessible: Boolean,
        val displayName: String,
        val sizeBytes: Long,
        val lastModifiedSec: Long
    )

    internal fun inspectPickedUriHeader(context: Context, uri: Uri): PickedUriHeader {
        return try {
            var name = ""
            var size = 0L
            var lastModSec = 0L
            val cols = arrayOf(
                OpenableColumns.DISPLAY_NAME,
                OpenableColumns.SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            val queried = context.contentResolver.query(uri, cols, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    val mIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    if (nIdx >= 0) name = c.getString(nIdx).orEmpty()
                    if (sIdx >= 0) size = c.getLong(sIdx)
                    if (mIdx >= 0) lastModSec = (c.getLong(mIdx) / 1000L).coerceAtLeast(0L)
                    true
                } else {
                    false
                }
            } ?: false
            if (!queried) {
                val pfdOk = runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                }.getOrDefault(false)
                PickedUriHeader(accessible = pfdOk, displayName = name, sizeBytes = size, lastModifiedSec = lastModSec)
            } else {
                PickedUriHeader(accessible = true, displayName = name, sizeBytes = size, lastModifiedSec = lastModSec)
            }
        } catch (_: SecurityException) {
            PickedUriHeader(accessible = false, displayName = "", sizeBytes = 0L, lastModifiedSec = 0L)
        } catch (_: java.io.FileNotFoundException) {
            PickedUriHeader(accessible = false, displayName = "", sizeBytes = 0L, lastModifiedSec = 0L)
        } catch (_: Throwable) {
            PickedUriHeader(accessible = false, displayName = "", sizeBytes = 0L, lastModifiedSec = 0L)
        }
    }

    private data class SafVideoCandidate(
        val uri: Uri,
        val folderName: String,
        val displayName: String,
        val sizeBytes: Long,
        val lastModSec: Long,
        val mimeType: String
    )

    private class CollectionsSafCollector {
        val items = ArrayList<SafVideoCandidate>()
        val seen = HashSet<String>()
    }

    private fun walkTreeCandidates(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        folderName: String,
        visitedDocIds: MutableSet<String>,
        out: CollectionsSafCollector,
        depth: Int,
        obeyNoMedia: Boolean = true,
        excludedFolderNames: Set<String> = emptySet(),
        blacklist: Set<String> = emptySet()
    ) {
        if (depth > MAX_SAF_DEPTH || !visitedDocIds.add(parentDocId)) return
        if (folderName.lowercase() in excludedFolderNames) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        val childDirs = ArrayList<Pair<String, String>>()
        val childVideos = ArrayList<SafVideoCandidate>()
        var hasNoMedia = false

        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idCol) ?: continue
                    val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                    if (name.equals(".nomedia", ignoreCase = true)) {
                        hasNoMedia = true
                        if (obeyNoMedia) return@use
                        continue
                    }
                    if (name.startsWith(".")) continue
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (name.equals("Android", ignoreCase = true) || name.equals("cache", ignoreCase = true)) {
                            continue
                        }
                        val subFolder = name.ifBlank { folderName }
                        childDirs.add(docId to subFolder)
                    } else {
                        val ext = name.substringAfterLast('.', "").lowercase()
                        if (ext.isNotEmpty() && ext in blacklist) continue
                        if (mime.startsWith("video/") || ext in videoExtensions) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            val uriStr = docUri.toString()
                            if (out.seen.add(uriStr)) {
                                val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                                val modSec = if (modCol >= 0) cursor.getLong(modCol) / 1000L else (System.currentTimeMillis() / 1000L)
                                childVideos.add(
                                    SafVideoCandidate(
                                        uri = docUri,
                                        folderName = folderName,
                                        displayName = name,
                                        sizeBytes = size,
                                        lastModSec = modSec,
                                        mimeType = mime.ifBlank { "video/*" }
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
        if (obeyNoMedia && hasNoMedia) return
        out.items.addAll(childVideos)
        for ((subDocId, subFolder) in childDirs) {
            walkTreeCandidates(
                context = context,
                treeUri = treeUri,
                parentDocId = subDocId,
                folderName = subFolder,
                visitedDocIds = visitedDocIds,
                out = out,
                depth = depth + 1,
                obeyNoMedia = obeyNoMedia,
                excludedFolderNames = excludedFolderNames,
                blacklist = blacklist
            )
        }
    }

    private fun queryMediaStoreVideos(context: Context): List<VideoItem> {
        val result = ArrayList<VideoItem>()
        val seenUris = HashSet<String>()
        val collections: List<Pair<Uri, Uri>> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val volumes = runCatching { MediaStore.getExternalVolumeNames(context) }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: setOf(MediaStore.VOLUME_EXTERNAL)
            volumes.map { vol ->
                val uri = MediaStore.Video.Media.getContentUri(vol)
                uri to uri
            }
        } else {
            listOf(MediaStore.Video.Media.EXTERNAL_CONTENT_URI to MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        }
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            @Suppress("DEPRECATION")
            add(MediaStore.Video.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.MediaColumns.IS_TRASHED)
            }
        }.toTypedArray()

        for ((collection, itemBaseUri) in collections) {
            runCatching {
                context.contentResolver.query(
                    collection,
                    projection,
                    null,
                    null,
                    "${MediaStore.Video.Media.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                    val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                    val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                    val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                    val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                    val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                    val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                    val addedCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                    val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                    @Suppress("DEPRECATION")
                    val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                    val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                    } else -1
                    val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
                    } else -1

                    while (cursor.moveToNext()) {
                        if (trashedCol >= 0 && cursor.getInt(trashedCol) == 1) continue
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                        val dataPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                        val relPath = if (relCol >= 0) cursor.getString(relCol) ?: "" else ""
                        if (displayName.startsWith(".trashed", ignoreCase = true) ||
                            displayName.startsWith(".trash", ignoreCase = true) ||
                            dataPath.replace('\\', '/').lowercase().let { it.contains("/.trashed") || it.contains("/.trash") || it.contains("/trash/") } ||
                            relPath.replace('\\', '/').lowercase().let { it.contains(".trashed") || it.contains(".trash") || it.contains("/trash/") }
                        ) continue

                        val id = cursor.getLong(idCol)
                        val uri = ContentUris.withAppendedId(itemBaseUri, id)
                        val uriStr = uri.toString()
                        if (!seenUris.add(uriStr)) continue
                        val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) ?: "" else ""
                        val title = rawTitle.ifBlank { displayName.substringBeforeLast('.') }.ifBlank { "Video" }
                        val dur = if (durCol >= 0) cursor.getLong(durCol) else 0L
                        val sz = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                        if (dur <= 0L && sz <= 0L) continue
                        val w = if (widthCol >= 0) cursor.getInt(widthCol) else 0
                        val h = if (heightCol >= 0) cursor.getInt(heightCol) else 0
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "video/*" else "video/*"
                        val added = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                        val bucket: String = (if (bucketCol >= 0) cursor.getString(bucketCol) else null)
                            ?.takeIf { it.isNotBlank() }
                            ?: (if (dataPath.isNotBlank()) File(dataPath).parentFile?.name else null)?.takeIf { it.isNotBlank() }
                            ?: "Videos"
                        val cachedThumb = getValidCachedThumbnailFile(context, uriStr)

                        result.add(
                            VideoItem(
                                id = uriStr,
                                contentUri = uriStr,
                                title = title,
                                durationMs = dur,
                                width = w,
                                height = h,
                                sizeBytes = sz,
                                mimeType = mime,
                                folderName = bucket,
                                dateAddedSec = added,
                                thumbnailPath = cachedThumb?.absolutePath,
                                folderPath = resolveAbsoluteVideoFolderPath(
                                    dataPath = dataPath,
                                    relPath = relPath
                                )
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    private fun queryMediaStoreFilesForVideos(
        context: Context,
        alreadyCollectedUris: Set<String>
    ): List<VideoItem> {
        val result = ArrayList<VideoItem>()
        val seenUris = HashSet<String>(alreadyCollectedUris)
        val volumeNames: List<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { MediaStore.getExternalVolumeNames(context).toList() }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf("external")
        } else {
            listOf("external")
        }
        val projection = buildList {
            add(MediaStore.Files.FileColumns._ID)
            add(MediaStore.Files.FileColumns.TITLE)
            add(MediaStore.Files.FileColumns.DISPLAY_NAME)
            add(MediaStore.Files.FileColumns.SIZE)
            add(MediaStore.Files.FileColumns.MIME_TYPE)
            add(MediaStore.Files.FileColumns.DATE_ADDED)
            add(MediaStore.Files.FileColumns.MEDIA_TYPE)
            @Suppress("DEPRECATION")
            add(MediaStore.Files.FileColumns.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.DURATION)
                add(MediaStore.MediaColumns.WIDTH)
                add(MediaStore.MediaColumns.HEIGHT)
                add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.MediaColumns.IS_TRASHED)
            }
        }.toTypedArray()
        val extSelectionClauses = videoExtensions.joinToString(" OR ") { ext ->
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.$ext'"
        }
        val selection = "(" +
            "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO} OR " +
            "${MediaStore.Files.FileColumns.MIME_TYPE} LIKE 'video/%' OR " +
            extSelectionClauses +
            ")"

        for (vol in volumeNames) {
            val collection = MediaStore.Files.getContentUri(vol)
            val videoBase = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(vol)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            runCatching {
                context.contentResolver.query(
                    collection,
                    projection,
                    selection,
                    null,
                    "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val titleCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.TITLE)
                    val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val mimeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                    val addedCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_ADDED)
                    val mediaTypeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)
                    @Suppress("DEPRECATION")
                    val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    val durCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.MediaColumns.DURATION) else -1
                    val widthCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH) else -1
                    val heightCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT) else -1
                    val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME) else -1
                    val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1
                    val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED) else -1

                    while (cursor.moveToNext()) {
                        if (trashedCol >= 0 && cursor.getInt(trashedCol) == 1) continue
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                        val dataPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                        val relPath = if (relCol >= 0) cursor.getString(relCol) ?: "" else ""
                        if (displayName.startsWith(".trashed", ignoreCase = true) ||
                            displayName.startsWith(".trash", ignoreCase = true) ||
                            dataPath.replace('\\', '/').lowercase().let { it.contains("/.trashed") || it.contains("/.trash") || it.contains("/trash/") } ||
                            relPath.replace('\\', '/').lowercase().let { it.contains(".trashed") || it.contains(".trash") || it.contains("/trash/") }
                        ) continue

                        val id = cursor.getLong(idCol)
                        val mediaType = if (mediaTypeCol >= 0) cursor.getInt(mediaTypeCol) else MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                        val baseUri = if (mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) videoBase else collection
                        val uri = ContentUris.withAppendedId(baseUri, id)
                        val uriStr = uri.toString()
                        if (!seenUris.add(uriStr)) continue

                        val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) ?: "" else ""
                        val title = rawTitle.ifBlank { displayName.substringBeforeLast('.') }.ifBlank { "Video" }
                        val sz = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                        val dur = if (durCol >= 0) cursor.getLong(durCol) else 0L
                        if (sz <= 0L && dur <= 0L) continue
                        val w = if (widthCol >= 0) cursor.getInt(widthCol) else 0
                        val h = if (heightCol >= 0) cursor.getInt(heightCol) else 0
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "video/*" else "video/*"
                        val added = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                        val bucket: String = (if (bucketCol >= 0) cursor.getString(bucketCol) else null)
                            ?.takeIf { it.isNotBlank() }
                            ?: (if (dataPath.isNotBlank()) File(dataPath).parentFile?.name else null)?.takeIf { it.isNotBlank() }
                            ?: (if (relPath.isNotBlank()) relPath.trimEnd('/').substringAfterLast('/') else null)?.takeIf { it.isNotBlank() }
                            ?: "Videos"
                        val cachedThumb = getValidCachedThumbnailFile(context, uriStr)

                        result.add(
                            VideoItem(
                                id = uriStr,
                                contentUri = uriStr,
                                title = title,
                                durationMs = dur,
                                width = w,
                                height = h,
                                sizeBytes = sz,
                                mimeType = mime,
                                folderName = bucket,
                                dateAddedSec = added,
                                thumbnailPath = cachedThumb?.absolutePath,
                                folderPath = resolveAbsoluteVideoFolderPath(
                                    dataPath = dataPath,
                                    relPath = relPath
                                )
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    private fun scanReadablePublicVideoFiles(
        context: Context,
        obeyNoMedia: Boolean = true,
        excludedFolders: Set<String> = emptySet(),
        blacklist: Set<String> = emptySet()
    ): List<File> {
        val candidateRoots = LinkedHashSet<File>()
        val commonFolders = listOf(
            "Movies", "DCIM", "Download", "Downloads",
            "Pictures", "Documents", "Video", "Videos", "Music",
            "Telegram", "WhatsApp", "Snaptube", "VidMate", "ScreenRecorder", "Recordings"
        )
        runCatching {
            @Suppress("DEPRECATION")
            val extRoot = Environment.getExternalStorageDirectory()
            if (extRoot != null) {
                commonFolders.forEach { candidateRoots.add(File(extRoot, it)) }
                candidateRoots.add(extRoot)
            }
        }
        runCatching {
            @Suppress("DEPRECATION")
            candidateRoots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES))
            @Suppress("DEPRECATION")
            candidateRoots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM))
            @Suppress("DEPRECATION")
            candidateRoots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS))
            @Suppress("DEPRECATION")
            candidateRoots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES))
            @Suppress("DEPRECATION")
            candidateRoots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
        }
        runCatching {
            context.getExternalFilesDirs(null).filterNotNull().forEach { appDir ->
                candidateRoots.add(appDir)
                val volRootPath = appDir.absolutePath.substringBefore("/Android/data", "")
                if (volRootPath.isNotBlank()) {
                    val volRoot = File(volRootPath)
                    commonFolders.forEach { candidateRoots.add(File(volRoot, it)) }
                    candidateRoots.add(volRoot)
                }
            }
            context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)?.let { candidateRoots.add(it) }
            @Suppress("DEPRECATION")
            context.externalMediaDirs.filterNotNull().forEach { candidateRoots.add(it) }
        }

        val found = ArrayList<File>()
        val seenCanonical = HashSet<String>()

        fun walkFileDir(dir: File, depth: Int) {
            if (depth > MAX_DIR_DEPTH + 1 || !dir.exists() || !dir.isDirectory || !dir.canRead()) return
            if (dir.absolutePath in excludedFolders) return
            if (obeyNoMedia && File(dir, ".nomedia").exists()) return
            val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!seenCanonical.add(canonical)) return
            val children = dir.listFiles() ?: return
            for (child in children) {
                val name = child.name
                if (name.startsWith(".")) continue
                if (child.isDirectory) {
                    if (name.equals("Android", ignoreCase = true) ||
                        name.equals("cache", ignoreCase = true) ||
                        name.equals("Trash", ignoreCase = true)
                    ) {
                        continue
                    }
                    walkFileDir(child, depth + 1)
                } else if (child.isFile && child.canRead() && child.length() > 0L) {
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext in videoExtensions && ext !in blacklist) {
                        found.add(child)
                    }
                }
            }
        }

        // Pre-filter non-existent/unreadable roots and deduplicate canonical paths before walking
        val uniqueReadableRoots = LinkedHashMap<String, File>()
        for (root in candidateRoots) {
            if (root.exists() && root.isDirectory && root.canRead()) {
                val canonical = runCatching { root.canonicalPath }.getOrDefault(root.absolutePath)
                uniqueReadableRoots.putIfAbsent(canonical, root)
            }
        }
        uniqueReadableRoots.values.forEach { walkFileDir(it, depth = 0) }
        return found
    }

    private fun resolveFileCandidate(
        context: Context,
        file: File,
        metaCache: MutableMap<String, CachedVideoMeta>,
        metaCacheDirty: AtomicBoolean
    ): VideoItem? {
        val fileUri = Uri.fromFile(file)
        val uriStr = fileUri.toString()
        val sizeBytes = file.length()
        val lastModSec = (file.lastModified() / 1000L).coerceAtLeast(0L)
        val folderName = file.parentFile?.name?.ifBlank { "Videos" } ?: "Videos"
        val fallbackTitle = file.nameWithoutExtension.ifBlank { file.name }
        val cachedThumb = getValidCachedThumbnailFile(context, uriStr)

        val cached = metaCache[uriStr]
        if (cached != null && cached.sizeBytes == sizeBytes && cached.lastModifiedSec == lastModSec) {
            return VideoItem(
                id = uriStr,
                contentUri = uriStr,
                title = cached.title.ifBlank { fallbackTitle },
                durationMs = cached.durationMs,
                width = cached.width,
                height = cached.height,
                sizeBytes = sizeBytes,
                mimeType = cached.mimeType,
                folderName = cached.folderName.ifBlank { folderName },
                dateAddedSec = cached.dateAddedSec,
                thumbnailPath = cachedThumb?.absolutePath,
                folderPath = file.parentFile?.absolutePath.orEmpty()
            )
        }

        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 0
        var height = 0
        var mime = "video/*"
        var metaTitle = fallbackTitle
        try {
            retriever.setDataSource(file.absolutePath)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?.takeIf { it.isNotBlank() }?.let { mime = it }
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }

        metaCache[uriStr] = CachedVideoMeta(
            title = metaTitle,
            durationMs = durationMs,
            width = width,
            height = height,
            sizeBytes = sizeBytes,
            mimeType = mime,
            folderName = folderName,
            dateAddedSec = lastModSec,
            lastModifiedSec = lastModSec
        )
        metaCacheDirty.set(true)

        return VideoItem(
            id = uriStr,
            contentUri = uriStr,
            title = metaTitle,
            durationMs = durationMs,
            width = width,
            height = height,
            sizeBytes = sizeBytes,
            mimeType = mime,
            folderName = folderName,
            dateAddedSec = lastModSec,
            thumbnailPath = cachedThumb?.absolutePath,
            folderPath = file.parentFile?.absolutePath.orEmpty()
        )
    }

    private fun inspectCandidateFast(
        context: Context,
        uri: Uri,
        folderName: String,
        displayName: String,
        sizeBytes: Long,
        lastModSec: Long,
        mimeType: String,
        metaCache: MutableMap<String, CachedVideoMeta>,
        metaCacheDirty: AtomicBoolean
    ): VideoItem {
        val uriStr = uri.toString()
        val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "Video" }
        val cachedThumb = getValidCachedThumbnailFile(context, uriStr)

        val cached = metaCache[uriStr]
        if (cached != null && (sizeBytes <= 0L || cached.sizeBytes == sizeBytes) && cached.lastModifiedSec == lastModSec) {
            return VideoItem(
                id = uriStr,
                contentUri = uriStr,
                title = cached.title.ifBlank { fallbackTitle },
                durationMs = cached.durationMs,
                width = cached.width,
                height = cached.height,
                sizeBytes = if (sizeBytes > 0L) sizeBytes else cached.sizeBytes,
                mimeType = cached.mimeType,
                folderName = folderName,
                dateAddedSec = lastModSec,
                thumbnailPath = cachedThumb?.absolutePath
            )
        }

        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 0
        var height = 0
        var mime = mimeType
        var metaTitle = fallbackTitle
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?.takeIf { it.isNotBlank() }?.let { mime = it }
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }

        metaCache[uriStr] = CachedVideoMeta(
            title = metaTitle,
            durationMs = durationMs,
            width = width,
            height = height,
            sizeBytes = sizeBytes,
            mimeType = mime,
            folderName = folderName,
            dateAddedSec = lastModSec,
            lastModifiedSec = lastModSec
        )
        metaCacheDirty.set(true)

        return VideoItem(
            id = uriStr,
            contentUri = uriStr,
            title = metaTitle,
            durationMs = durationMs,
            width = width,
            height = height,
            sizeBytes = sizeBytes,
            mimeType = mime,
            folderName = folderName,
            dateAddedSec = lastModSec,
            thumbnailPath = cachedThumb?.absolutePath
        )
    }

    suspend fun inspectVideoUri(
        context: Context,
        uri: Uri,
        folderName: String = "Selected Videos",
        fallbackTitle: String? = null,
        fallbackSize: Long = 0L,
        fallbackDateSec: Long = System.currentTimeMillis() / 1000L,
        fallbackMime: String = "video/*"
    ): VideoItem? = inspectVideoUriWithCache(
        context = context,
        uri = uri,
        folderName = folderName,
        fallbackTitle = fallbackTitle,
        fallbackSize = fallbackSize,
        fallbackDateSec = fallbackDateSec,
        fallbackMime = fallbackMime,
        metaCache = null
    )

    private suspend fun inspectVideoUriWithCache(
        context: Context,
        uri: Uri,
        folderName: String = "Selected Videos",
        fallbackTitle: String? = null,
        fallbackSize: Long = 0L,
        fallbackDateSec: Long = System.currentTimeMillis() / 1000L,
        fallbackMime: String = "video/*",
        metaCache: MutableMap<String, CachedVideoMeta>? = null,
        metaCacheDirty: AtomicBoolean? = null
    ): VideoItem? = withContext(Dispatchers.IO) {
        val uriStr = uri.toString()
        var resolvedName = fallbackTitle ?: ""
        var resolvedSize = fallbackSize

        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nIdx >= 0) {
                        val disp = c.getString(nIdx)
                        if (!disp.isNullOrBlank()) resolvedName = disp.substringBeforeLast('.')
                    }
                    if (sIdx >= 0 && resolvedSize <= 0L) {
                        resolvedSize = c.getLong(sIdx)
                    }
                }
            }
        }

        val cached = metaCache?.get(uriStr)
        val cachedThumb = getValidCachedThumbnailFile(context, uriStr)
        if (cached != null && (resolvedSize <= 0L || cached.sizeBytes == resolvedSize)) {
            return@withContext VideoItem(
                id = uriStr,
                contentUri = uriStr,
                title = resolvedName.ifBlank { cached.title }.ifBlank { "Video" },
                durationMs = cached.durationMs,
                width = cached.width,
                height = cached.height,
                sizeBytes = if (resolvedSize > 0L) resolvedSize else cached.sizeBytes,
                mimeType = cached.mimeType,
                folderName = folderName,
                dateAddedSec = fallbackDateSec,
                thumbnailPath = cachedThumb?.absolutePath
            )
        }

        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 0
        var height = 0
        var mime = fallbackMime
        var metaTitle = resolvedName

        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?.takeIf { it.isNotBlank() }?.let { mime = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() && metaTitle.isBlank() }?.let { metaTitle = it }
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }

        val finalTitle = metaTitle.ifBlank {
            uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Video"
        }

        metaCache?.let { cache ->
            cache[uriStr] = CachedVideoMeta(
                title = finalTitle,
                durationMs = durationMs,
                width = width,
                height = height,
                sizeBytes = resolvedSize,
                mimeType = mime,
                folderName = folderName,
                dateAddedSec = fallbackDateSec,
                lastModifiedSec = fallbackDateSec
            )
            metaCacheDirty?.set(true)
        }

        VideoItem(
            id = uriStr,
            contentUri = uriStr,
            title = finalTitle,
            durationMs = durationMs,
            width = width,
            height = height,
            sizeBytes = resolvedSize,
            mimeType = mime,
            folderName = folderName,
            dateAddedSec = fallbackDateSec,
            thumbnailPath = cachedThumb?.absolutePath
        )
    }

    /**
     * Fast in-memory LRU check for smooth scroll without flickering.
     */
    fun getCachedMemoryThumbnail(uriStr: String): ImageBitmap? = thumbMemoryCache.get(uriStr)

    fun extractPreferredVideoThumbnailBitmap(
        context: Context,
        contentUri: String,
        filePath: String = "",
        maxDim: Int = 480
    ): Bitmap? {
        val safeMaxDim = maxDim.coerceIn(64, 1080)
        val uri = contentUri.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val localPath = filePath.takeIf { it.isNotBlank() && File(it).isFile && File(it).canRead() }
            ?: uri?.takeIf { it.scheme.equals("file", ignoreCase = true) }?.path?.takeIf { File(it).isFile && File(it).canRead() }

        // 1) Prefer original embedded cover art / attachment (retriever + MP4 covr + MKV Attachments)
        val embeddedBytes = EmbeddedMediaArtworkExtractor.extractEmbeddedArtworkBytes(
            context = context,
            contentUri = contentUri,
            filePath = localPath.orEmpty()
        )
        if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
            decodeSampledBitmapBytes(embeddedBytes, safeMaxDim)?.let { return it }
        }

        // 2) Fallback ONLY when no embedded thumbnail exists: Android Q+ thumbnail or extracted video frame
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri != null && uri.scheme == "content") {
            val systemThumb = runCatching {
                context.contentResolver.loadThumbnail(uri, Size(safeMaxDim, safeMaxDim), null)
            }.getOrNull()
            if (systemThumb != null && !systemThumb.isRecycled && systemThumb.width > 0 && systemThumb.height > 0) {
                return systemThumb
            }
        }

        val retriever = MediaMetadataRetriever()
        try {
            var opened = false
            if (localPath != null && runCatching { retriever.setDataSource(localPath) }.isSuccess) {
                opened = true
            }
            if (!opened && uri != null && !uri.scheme.equals("file", ignoreCase = true)) {
                runCatching {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        if (runCatching { retriever.setDataSource(pfd.fileDescriptor) }.isSuccess) {
                            opened = true
                        }
                    }
                }
            }
            if (!opened && uri != null && runCatching { retriever.setDataSource(context, uri) }.isSuccess) {
                opened = true
            }
            if (opened) {
                val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    runCatching {
                        retriever.getScaledFrameAtTime(
                            1_000_000L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            safeMaxDim,
                            safeMaxDim
                        )
                    }.getOrNull()
                        ?: runCatching { retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) }.getOrNull()
                        ?: runCatching { retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) }.getOrNull()
                        ?: runCatching { retriever.frameAtTime }.getOrNull()
                } else {
                    runCatching { retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) }.getOrNull()
                        ?: runCatching { retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) }.getOrNull()
                        ?: runCatching { retriever.frameAtTime }.getOrNull()
                }
                if (frame != null) return frame
            }
        } catch (_: Throwable) {
            return null
        } finally {
            runCatching { retriever.release() }
        }
        return null
    }

    private fun scaleSoftwareThumbnail(raw: Bitmap, targetMaxDim: Int = 480): Bitmap? {
        if (raw.isRecycled || raw.width <= 0 || raw.height <= 0) return null
        val software = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && raw.config == Bitmap.Config.HARDWARE) {
            runCatching { raw.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return null
        } else {
            raw
        }
        val maxSide = maxOf(software.width, software.height)
        if (maxSide <= targetMaxDim) return software
        val scale = targetMaxDim.toFloat() / maxSide.toFloat()
        val w = (software.width * scale).toInt().coerceAtLeast(1)
        val h = (software.height * scale).toInt().coerceAtLeast(1)
        val scaled = runCatching { Bitmap.createScaledBitmap(software, w, h, true) }.getOrNull()
        if (scaled != null && scaled !== software && software !== raw && !software.isRecycled) {
            software.recycle()
        }
        return scaled ?: software
    }

    fun ensureVideoThumbnailCached(
        context: Context,
        contentUri: String,
        filePath: String = "",
        maxDim: Int = 480
    ): File? {
        if (contentUri.isBlank()) return null
        val tName = thumbFileName(contentUri)
        getValidCachedThumbnailFile(context, contentUri)?.let { return it }
        val extracted = extractPreferredVideoThumbnailBitmap(
            context = context,
            contentUri = contentUri,
            filePath = filePath,
            maxDim = maxDim
        ) ?: return null
        val prepared = scaleSoftwareThumbnail(extracted, maxDim.coerceIn(256, 1024)) ?: return null
        val written = MikaPersistentCache.writeDirectFileAtomic(context, CacheCategory.VIDEO_THUMBS, tName) { fos ->
            prepared.compress(Bitmap.CompressFormat.JPEG, 88, fos)
        }
        if (prepared !== extracted && !extracted.isRecycled) {
            extracted.recycle()
        }
        if (!prepared.isRecycled) {
            prepared.recycle()
        }
        return written
    }

    fun getOrLoadVideoThumbnailBitmap(
        context: Context,
        contentUri: String,
        filePath: String = "",
        maxDim: Int = 1024
    ): Bitmap? {
        val file = ensureVideoThumbnailCached(
            context = context,
            contentUri = contentUri,
            filePath = filePath,
            maxDim = maxOf(maxDim, 1024)
        ) ?: return null
        val safeMaxDim = maxDim.coerceIn(64, 1080)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(file.absolutePath, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > safeMaxDim || bounds.outHeight / sampleSize > safeMaxDim) {
            sampleSize *= 2
        }
        return runCatching {
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            )
        }.getOrNull()
    }

    /**
     * Lazy, bounded, LRU + disk cached video poster loader.
     * Prioritizes original embedded cover art/attachment first and falls back to a video frame only if none exists,
     * stored exclusively inside MikaPersistentCache (CacheCategory.VIDEO_THUMBS).
     */
    suspend fun getOrLoadThumbnail(context: Context, video: VideoItem): ImageBitmap? {
        thumbMemoryCache.get(video.contentUri)?.let { return it }

        return withContext(Dispatchers.IO) {
            thumbMemoryCache.get(video.contentUri)?.let { return@withContext it }

            MikaPersistentCache.withKeyLock(CacheCategory.VIDEO_THUMBS, video.contentUri) {
                thumbMemoryCache.get(video.contentUri)?.let { return@withKeyLock it }

                val tName = thumbFileName(video.contentUri)
                val diskFile = MikaPersistentCache.getValidDirectFile(context, CacheCategory.VIDEO_THUMBS, tName)

                if (diskFile != null) {
                    val decoded = runCatching {
                        BitmapFactory.decodeFile(diskFile.absolutePath)?.asImageBitmap()
                    }.getOrNull()
                    if (decoded != null) {
                        thumbMemoryCache.put(video.contentUri, decoded)
                        return@withKeyLock decoded
                    }
                }

                thumbSemaphore.withPermit {
                    coroutineContext.ensureActive()
                    thumbMemoryCache.get(video.contentUri)?.let { return@withPermit it }
                    val rawBmp = extractPreferredVideoThumbnailBitmap(
                        context = context,
                        contentUri = video.contentUri,
                        maxDim = 1024
                    ) ?: return@withPermit null

                    coroutineContext.ensureActive()
                    val scaled = scaleSoftwareThumbnail(rawBmp, 1024) ?: return@withPermit null

                    MikaPersistentCache.writeDirectFileAtomic(context, CacheCategory.VIDEO_THUMBS, tName) { fos ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                    }

                    val imageBitmap = scaled.asImageBitmap()
                    thumbMemoryCache.put(video.contentUri, imageBitmap)
                    if (scaled !== rawBmp && !rawBmp.isRecycled) rawBmp.recycle()
                    imageBitmap
                }
            }
        }
    }

    private fun loadMetaCache(
        context: Context,
        prefs: android.content.SharedPreferences
    ): ConcurrentHashMap<String, CachedVideoMeta> {
        val map = ConcurrentHashMap<String, CachedVideoMeta>()
        val cacheBytes = MikaPersistentCache.getBytesSync(context, CacheCategory.METADATA, CACHE_META_KEY)
        val raw = cacheBytes?.let { String(it, StandardCharsets.UTF_8) }
            ?: prefs.getString(KEY_META_CACHE_JSON, null)
            ?: return map
        runCatching {
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val uriStr = keys.next()
                val obj = root.optJSONObject(uriStr) ?: continue
                map[uriStr] = CachedVideoMeta(
                    title = obj.optString("t", ""),
                    durationMs = obj.optLong("d", 0L),
                    width = obj.optInt("w", 0),
                    height = obj.optInt("h", 0),
                    sizeBytes = obj.optLong("s", 0L),
                    mimeType = obj.optString("m", "video/*"),
                    folderName = obj.optString("f", "Videos"),
                    dateAddedSec = obj.optLong("a", 0L),
                    lastModifiedSec = obj.optLong("lm", 0L)
                )
            }
            // Migrate legacy SharedPreferences blob into filesDir persistent cache once
            if (cacheBytes == null && map.isNotEmpty()) {
                saveMetaCache(context, map)
                prefs.edit().remove(KEY_META_CACHE_JSON).apply()
            }
        }
        return map
    }

    private fun saveMetaCache(
        context: Context,
        cache: Map<String, CachedVideoMeta>
    ) {
        runCatching {
            val root = JSONObject()
            cache.entries.take(1500).forEach { (uriStr, meta) ->
                val obj = JSONObject().apply {
                    put("t", meta.title)
                    put("d", meta.durationMs)
                    put("w", meta.width)
                    put("h", meta.height)
                    put("s", meta.sizeBytes)
                    put("m", meta.mimeType)
                    put("f", meta.folderName)
                    put("a", meta.dateAddedSec)
                    put("lm", meta.lastModifiedSec)
                }
                root.put(uriStr, obj)
            }
            MikaPersistentCache.putBytesSync(
                context,
                CacheCategory.METADATA,
                CACHE_META_KEY,
                root.toString().toByteArray(StandardCharsets.UTF_8)
            )
        }
    }

    private fun ensureFolderPathCacheLoaded(context: Context) {
        if (folderPathLoaded.compareAndSet(false, true)) {
            val bytes = MikaPersistentCache.getBytesSync(context, CacheCategory.METADATA, CACHE_FOLDER_PATHS_KEY) ?: return
            runCatching {
                val root = JSONObject(String(bytes, StandardCharsets.UTF_8))
                val keys = root.keys()
                while (keys.hasNext()) {
                    val uri = keys.next()
                    val path = root.optString(uri, "").trim('/')
                    if (path.isNotBlank()) folderPathCache[uri] = path
                }
            }
        }
    }

    fun normalizeFolderHierarchyPath(
        rawPath: String = "",
        relativePath: String = "",
        contentUri: String = "",
        fallbackFolderName: String = ""
    ): String {
        val relClean = relativePath.replace('\\', '/').trim('/').takeIf { it.isNotBlank() }
        if (relClean != null) return relClean

        val fileClean = rawPath.replace('\\', '/').trim()
        if (fileClean.isNotBlank()) {
            val parent = fileClean.substringBeforeLast('/', "")
            val stripped = stripStorageRootPrefix(parent)
            if (stripped.isNotBlank()) return stripped
        }

        if (contentUri.isNotBlank()) {
            runCatching {
                val parsed = Uri.parse(contentUri)
                when (parsed.scheme?.lowercase()) {
                    "file" -> {
                        val p = parsed.path.orEmpty().replace('\\', '/')
                        val parent = p.substringBeforeLast('/', "")
                        val stripped = stripStorageRootPrefix(parent)
                        if (stripped.isNotBlank()) return stripped
                    }
                    "content" -> {
                        val docId = runCatching { DocumentsContract.getDocumentId(parsed) }.getOrNull()
                            ?: parsed.lastPathSegment
                        if (!docId.isNullOrBlank()) {
                            val afterColon = docId.substringAfter(':', docId).replace('\\', '/').trim('/')
                            val parent = afterColon.substringBeforeLast('/', "")
                            if (parent.isNotBlank() && !parent.equals("document", ignoreCase = true)) {
                                return parent
                            }
                        }
                    }
                }
            }
        }
        return fallbackFolderName.replace('\\', '/').trim('/').ifBlank { "Videos" }
    }

    private fun resolveAbsoluteVideoFolderPath(
        dataPath: String,
        relPath: String
    ): String {
        if (dataPath.isNotBlank()) {
            val parent = File(dataPath).parent
            if (!parent.isNullOrBlank()) return dev.sagor.mika.model.normalizeFolderPath(parent)
        }
        if (relPath.isNotBlank()) {
            @Suppress("DEPRECATION")
            val extRoot = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
            return dev.sagor.mika.model.normalizeFolderPath("$extRoot/${relPath.trim('/')}")
        }
        return ""
    }

    private fun stripStorageRootPrefix(path: String): String {
        val norm = path.replace('\\', '/').trim('/')
        if (norm.isBlank()) return ""
        val markers = listOf("storage/emulated/0/", "sdcard/", "storage/self/primary/")
        for (marker in markers) {
            val idx = norm.indexOf(marker, ignoreCase = true)
            if (idx >= 0) {
                val tail = norm.substring(idx + marker.length).trim('/')
                if (tail.isNotBlank()) return tail
            }
        }
        return norm
    }

    fun recordVideoFolderPath(
        uriStr: String,
        rawPath: String = "",
        relativePath: String = "",
        fallbackFolderName: String = ""
    ) {
        if (uriStr.isBlank()) return
        val normalized = normalizeFolderHierarchyPath(
            rawPath = rawPath,
            relativePath = relativePath,
            contentUri = uriStr,
            fallbackFolderName = fallbackFolderName
        )
        if (normalized.isNotBlank() && folderPathCache[uriStr] != normalized) {
            folderPathCache[uriStr] = normalized
            folderPathDirty.set(true)
        }
    }

    fun flushFolderPathCache(context: Context) {
        if (!folderPathDirty.compareAndSet(true, false)) return
        runCatching {
            val root = JSONObject()
            folderPathCache.entries.take(3000).forEach { (uri, path) ->
                root.put(uri, path)
            }
            MikaPersistentCache.putBytesSync(
                context,
                CacheCategory.METADATA,
                CACHE_FOLDER_PATHS_KEY,
                root.toString().toByteArray(StandardCharsets.UTF_8)
            )
        }
    }

    fun resolveFolderPath(
        context: Context,
        contentUri: String,
        folderName: String
    ): String {
        ensureFolderPathCacheLoaded(context)
        val cached = folderPathCache[contentUri]
        if (!cached.isNullOrBlank()) return cached
        return normalizeFolderHierarchyPath(
            contentUri = contentUri,
            fallbackFolderName = folderName
        )
    }
}
