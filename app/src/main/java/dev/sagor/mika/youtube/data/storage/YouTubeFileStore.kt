package dev.sagor.mika.youtube.data.storage

import dev.sagor.mika.youtube.data.cache.YouTubeCacheConstants
import dev.sagor.mika.youtube.model.CachedChannelDetail
import dev.sagor.mika.youtube.model.CachedFeedBundle
import dev.sagor.mika.youtube.model.CachedSearchBundle
import dev.sagor.mika.youtube.model.HistoryEntry
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeLibrarySnapshot
import dev.sagor.mika.youtube.model.YouTubeSearchFilter
import dev.sagor.mika.youtube.model.YouTubeStorageBreakdown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

@Serializable
data class CacheIndexEntry(
    val key: String,
    val relativePath: String,
    val group: CacheGroup,
    val sizeBytes: Long,
    val lastAccessedMs: Long,
    val createdAtMs: Long,
    val schemaVersion: Int = YouTubeCacheConstants.CURRENT_SCHEMA_VERSION
)

@Serializable
enum class CacheGroup {
    IMAGE,
    METADATA
}

@Serializable
data class CacheIndexDocument(
    val entries: Map<String, CacheIndexEntry> = emptyMap(),
    val schemaVersion: Int = YouTubeCacheConstants.CURRENT_SCHEMA_VERSION
)

@Serializable
data class WatchHistoryDocument(
    val entries: List<HistoryEntry> = emptyList(),
    val schemaVersion: Int = YouTubeCacheConstants.CURRENT_SCHEMA_VERSION
)

@Serializable
data class SearchHistoryDocument(
    val queries: List<String> = emptyList(),
    val schemaVersion: Int = YouTubeCacheConstants.CURRENT_SCHEMA_VERSION
)

@Serializable
data class PlaylistsIndexDocument(
    val playlists: List<Playlist> = emptyList(),
    val cachedAt: Long = 0L,
    val schemaVersion: Int = YouTubeCacheConstants.CURRENT_SCHEMA_VERSION
)

/**
 * Thread-safe, atomic JSON and image file store under `CacheStorage.baseDir(context)/youtube/`.
 * Performs all I/O on [Dispatchers.IO], recovers cleanly from corrupt JSON, checks schemaVersion,
 * enforces per-group mutexes, supports debounced history writes + explicit flush, and runs LRU
 * eviction without ever deleting `history/`.
 */
class YouTubeFileStore(
    val paths: YouTubeStoragePaths,
    private val ioScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val imagesMutex = Mutex()
    private val videosMutex = Mutex()
    private val channelsMutex = Mutex()
    private val playlistsMutex = Mutex()
    private val feedsMutex = Mutex()
    private val searchMutex = Mutex()
    private val watchHistoryMutex = Mutex()
    private val searchHistoryMutex = Mutex()
    private val libraryMutex = Mutex()
    private val indexMutex = Mutex()

    @Volatile
    private var pendingWatchHistory: List<HistoryEntry>? = null
    private var watchDebounceJob: Job? = null

    // --- Videos ---
    suspend fun readVideo(videoId: String): Video? = withContext(Dispatchers.IO) {
        videosMutex.withLock {
            val file = videoFile(videoId)
            readJsonSafely(file, Video.serializer()) { it.schemaVersion }?.also {
                touchIndexEntry(metaKey("video", videoId), file, CacheGroup.METADATA)
            }
        }
    }

    suspend fun writeVideo(video: Video) = withContext(Dispatchers.IO) {
        videosMutex.withLock {
            val file = videoFile(video.id)
            writeJsonAtomically(file, video, Video.serializer())
            recordIndexEntry(metaKey("video", video.id), file, CacheGroup.METADATA)
        }
    }

    suspend fun readAllCachedVideos(): List<Video> = withContext(Dispatchers.IO) {
        videosMutex.withLock {
            paths.videosDir().listFiles().orEmpty()
                .filter { it.isFile && it.extension == "json" }
                .mapNotNull { file -> readJsonSafely(file, Video.serializer()) { it.schemaVersion } }
        }
    }

    suspend fun deleteVideoFile(videoId: String) = withContext(Dispatchers.IO) {
        videosMutex.withLock {
            val file = videoFile(videoId)
            if (file.exists()) file.delete()
            removeIndexEntry(metaKey("video", videoId))
        }
    }

    // --- Feeds ---
    suspend fun readFeed(category: String): CachedFeedBundle? = withContext(Dispatchers.IO) {
        feedsMutex.withLock {
            val file = feedFile(category)
            readJsonSafely(file, CachedFeedBundle.serializer()) { it.schemaVersion }?.also {
                touchIndexEntry(metaKey("feed", category), file, CacheGroup.METADATA)
            }
        }
    }

    suspend fun writeFeed(bundle: CachedFeedBundle) = withContext(Dispatchers.IO) {
        feedsMutex.withLock {
            val file = feedFile(bundle.category)
            writeJsonAtomically(file, bundle, CachedFeedBundle.serializer())
            recordIndexEntry(metaKey("feed", bundle.category), file, CacheGroup.METADATA)
        }
    }

    suspend fun readAllCachedFeeds(): List<CachedFeedBundle> = withContext(Dispatchers.IO) {
        feedsMutex.withLock {
            paths.feedsDir().listFiles().orEmpty()
                .filter { it.isFile && it.extension == "json" }
                .mapNotNull { readJsonSafely(it, CachedFeedBundle.serializer()) { b -> b.schemaVersion } }
        }
    }

    suspend fun deleteFeedFile(category: String) = withContext(Dispatchers.IO) {
        feedsMutex.withLock {
            val file = feedFile(category)
            if (file.exists()) file.delete()
            removeIndexEntry(metaKey("feed", category))
        }
    }

    // --- Channels ---
    suspend fun readChannelDetail(channelId: String): CachedChannelDetail? = withContext(Dispatchers.IO) {
        channelsMutex.withLock {
            val file = channelFile(channelId)
            readJsonSafely(file, CachedChannelDetail.serializer()) { it.schemaVersion }?.also {
                touchIndexEntry(metaKey("channel", channelId), file, CacheGroup.METADATA)
            }
        }
    }

    suspend fun writeChannelDetail(detail: CachedChannelDetail) = withContext(Dispatchers.IO) {
        channelsMutex.withLock {
            val file = channelFile(detail.channel.id)
            writeJsonAtomically(file, detail, CachedChannelDetail.serializer())
            recordIndexEntry(metaKey("channel", detail.channel.id), file, CacheGroup.METADATA)
        }
    }

    suspend fun readAllCachedChannels(): List<CachedChannelDetail> = withContext(Dispatchers.IO) {
        channelsMutex.withLock {
            paths.channelsDir().listFiles().orEmpty()
                .filter { it.isFile && it.extension == "json" }
                .mapNotNull { readJsonSafely(it, CachedChannelDetail.serializer()) { d -> d.schemaVersion } }
        }
    }

    suspend fun deleteChannelFile(channelId: String) = withContext(Dispatchers.IO) {
        channelsMutex.withLock {
            val file = channelFile(channelId)
            if (file.exists()) file.delete()
            removeIndexEntry(metaKey("channel", channelId))
        }
    }

    // --- Playlists ---
    suspend fun readUserPlaylists(): PlaylistsIndexDocument? = withContext(Dispatchers.IO) {
        playlistsMutex.withLock {
            val file = File(paths.playlistsDir(), "_user_playlists.json")
            readJsonSafely(file, PlaylistsIndexDocument.serializer()) { it.schemaVersion }?.also {
                touchIndexEntry(metaKey("playlist_list", "user"), file, CacheGroup.METADATA)
            }
        }
    }

    suspend fun writeUserPlaylists(playlists: List<Playlist>, cachedAt: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            playlistsMutex.withLock {
                val file = File(paths.playlistsDir(), "_user_playlists.json")
                val doc = PlaylistsIndexDocument(playlists = playlists, cachedAt = cachedAt)
                writeJsonAtomically(file, doc, PlaylistsIndexDocument.serializer())
                recordIndexEntry(metaKey("playlist_list", "user"), file, CacheGroup.METADATA)
                playlists.forEach { pl ->
                    val plFile = playlistFile(pl.id)
                    writeJsonAtomically(plFile, pl, Playlist.serializer())
                    recordIndexEntry(metaKey("playlist", pl.id), plFile, CacheGroup.METADATA)
                }
            }
        }

    suspend fun readPlaylist(playlistId: String): Playlist? = withContext(Dispatchers.IO) {
        playlistsMutex.withLock {
            val file = playlistFile(playlistId)
            readJsonSafely(file, Playlist.serializer()) { it.schemaVersion }?.also {
                touchIndexEntry(metaKey("playlist", playlistId), file, CacheGroup.METADATA)
            }
        }
    }

    suspend fun writePlaylist(playlist: Playlist) = withContext(Dispatchers.IO) {
        playlistsMutex.withLock {
            val file = playlistFile(playlist.id)
            writeJsonAtomically(file, playlist, Playlist.serializer())
            recordIndexEntry(metaKey("playlist", playlist.id), file, CacheGroup.METADATA)
        }
    }

    suspend fun deletePlaylistFile(playlistId: String) = withContext(Dispatchers.IO) {
        playlistsMutex.withLock {
            val file = playlistFile(playlistId)
            if (file.exists()) file.delete()
            removeIndexEntry(metaKey("playlist", playlistId))
        }
    }

    suspend fun readAllCachedPlaylists(): List<Playlist> = withContext(Dispatchers.IO) {
        playlistsMutex.withLock {
            paths.playlistsDir().listFiles().orEmpty()
                .filter { it.isFile && it.extension == "json" && it.name != "_user_playlists.json" }
                .mapNotNull { readJsonSafely(it, Playlist.serializer()) { p -> p.schemaVersion } }
        }
    }

    // --- Search Results ---
    suspend fun readSearchBundle(query: String, filter: YouTubeSearchFilter): CachedSearchBundle? =
        withContext(Dispatchers.IO) {
            searchMutex.withLock {
                val file = searchFile(query, filter)
                readJsonSafely(file, CachedSearchBundle.serializer()) { it.schemaVersion }?.also {
                    touchIndexEntry(metaKey("search", "${filter.name}_$query"), file, CacheGroup.METADATA)
                }
            }
        }

    suspend fun writeSearchBundle(bundle: CachedSearchBundle) = withContext(Dispatchers.IO) {
        searchMutex.withLock {
            val file = searchFile(bundle.query, bundle.filter)
            writeJsonAtomically(file, bundle, CachedSearchBundle.serializer())
            recordIndexEntry(metaKey("search", "${bundle.filter.name}_${bundle.query}"), file, CacheGroup.METADATA)
        }
    }

    // --- History (never auto-evicted) ---
    suspend fun readWatchHistory(): List<HistoryEntry> = withContext(Dispatchers.IO) {
        watchHistoryMutex.withLock {
            val pending = pendingWatchHistory
            if (pending != null) return@withLock pending
            val file = paths.watchHistoryFile()
            readJsonSafely(file, WatchHistoryDocument.serializer()) { it.schemaVersion }?.entries ?: emptyList()
        }
    }

    suspend fun writeWatchHistoryImmediate(entries: List<HistoryEntry>) = withContext(Dispatchers.IO) {
        watchDebounceJob?.cancel()
        pendingWatchHistory = null
        watchHistoryMutex.withLock {
            val trimmed = entries.take(YouTubeCacheConstants.MAX_WATCH_HISTORY_ENTRIES)
            writeJsonAtomically(
                paths.watchHistoryFile(),
                WatchHistoryDocument(entries = trimmed),
                WatchHistoryDocument.serializer()
            )
        }
    }

    fun scheduleWatchHistoryWrite(entries: List<HistoryEntry>) {
        val trimmed = entries.take(YouTubeCacheConstants.MAX_WATCH_HISTORY_ENTRIES)
        pendingWatchHistory = trimmed
        watchDebounceJob?.cancel()
        watchDebounceJob = ioScope.launch {
            delay(YouTubeCacheConstants.WATCH_WRITE_DEBOUNCE_MS)
            flushPendingWrites()
        }
    }

    suspend fun flushPendingWrites() = withContext(Dispatchers.IO) {
        val snapshot = pendingWatchHistory ?: return@withContext
        watchHistoryMutex.withLock {
            val current = pendingWatchHistory ?: return@withLock
            writeJsonAtomically(
                paths.watchHistoryFile(),
                WatchHistoryDocument(entries = current),
                WatchHistoryDocument.serializer()
            )
            if (pendingWatchHistory === current || pendingWatchHistory == snapshot) {
                pendingWatchHistory = null
            }
        }
    }

    suspend fun readSearchHistory(): List<String> = withContext(Dispatchers.IO) {
        searchHistoryMutex.withLock {
            val file = paths.searchHistoryFile()
            readJsonSafely(file, SearchHistoryDocument.serializer()) { it.schemaVersion }?.queries ?: emptyList()
        }
    }

    suspend fun writeSearchHistory(queries: List<String>) = withContext(Dispatchers.IO) {
        searchHistoryMutex.withLock {
            val trimmed = queries.take(YouTubeCacheConstants.MAX_SEARCH_HISTORY_ENTRIES)
            writeJsonAtomically(
                paths.searchHistoryFile(),
                SearchHistoryDocument(queries = trimmed),
                SearchHistoryDocument.serializer()
            )
        }
    }

    suspend fun readLibrarySnapshot(): YouTubeLibrarySnapshot = withContext(Dispatchers.IO) {
        libraryMutex.withLock {
            val file = paths.libraryFile()
            readJsonSafely(file, YouTubeLibrarySnapshot.serializer()) { it.schemaVersion }
                ?: YouTubeLibrarySnapshot()
        }
    }

    suspend fun writeLibrarySnapshot(snapshot: YouTubeLibrarySnapshot) = withContext(Dispatchers.IO) {
        libraryMutex.withLock {
            writeJsonAtomically(paths.libraryFile(), snapshot, YouTubeLibrarySnapshot.serializer())
        }
    }

    // --- Images (tracked in youtube/images/) ---
    suspend fun getCachedImageFileIfPresent(url: String): File? = withContext(Dispatchers.IO) {
        imagesMutex.withLock {
            val file = imageFile(url)
            if (file.exists() && file.length() > 0L) {
                touchIndexEntry(imageKey(url), file, CacheGroup.IMAGE)
                file
            } else {
                null
            }
        }
    }

    suspend fun writeImageBytes(url: String, bytes: ByteArray): File = withContext(Dispatchers.IO) {
        imagesMutex.withLock {
            val file = imageFile(url)
            writeBytesAtomically(file, bytes)
            recordIndexEntry(imageKey(url), file, CacheGroup.IMAGE)
            file
        }
    }

    fun imageFile(url: String): File = File(paths.imagesDir(), "${sha256(url)}.png")

    // --- Storage Breakdown, LRU Eviction & Maintenance ---
    suspend fun computeStorageBreakdown(): YouTubeStorageBreakdown = withContext(Dispatchers.IO) {
        val imagesBytes = directorySize(paths.imagesDir()) + directorySize(paths.imagesCoilDir())
        val metadataBytes = directorySize(paths.dataDir()) + sizeOfFile(paths.cacheIndexFile())
        val historyBytes = directorySize(paths.historyDir())
        YouTubeStorageBreakdown(
            imagesBytes = imagesBytes,
            metadataBytes = metadataBytes,
            historyBytes = historyBytes,
            rootPath = paths.youtubeRootDir().absolutePath,
            isUsingExternalStorage = paths.isUsingExternalStorage()
        )
    }

    suspend fun enforceCacheLimit(maxCacheBytes: Long) = withContext(Dispatchers.IO) {
        if (maxCacheBytes <= 0L) return@withContext
        val currentSize = directorySize(paths.imagesDir()) +
            directorySize(paths.imagesCoilDir()) +
            directorySize(paths.dataDir())
        if (currentSize <= maxCacheBytes) return@withContext

        val targetBytes = (maxCacheBytes * YouTubeCacheConstants.LRU_EVICTION_TARGET_RATIO).toLong()
        indexMutex.withLock {
            val doc = readCacheIndexInternal()
            val sorted = doc.entries.values.sortedBy { it.lastAccessedMs }
            val updated = doc.entries.toMutableMap()
            var runningSize = currentSize
            val root = paths.youtubeRootDir()

            for (entry in sorted) {
                if (runningSize <= targetBytes) break
                val targetFile = File(root, entry.relativePath)
                val deletedBytes = if (targetFile.exists()) targetFile.length().also { targetFile.delete() } else 0L
                updated.remove(entry.key)
                runningSize = (runningSize - deletedBytes).coerceAtLeast(0L)
            }
            writeJsonAtomically(
                paths.cacheIndexFile(),
                CacheIndexDocument(entries = updated),
                CacheIndexDocument.serializer()
            )
        }
    }

    suspend fun runAutoClear(maxAgeMs: Long?, nowMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            if (maxAgeMs == null || maxAgeMs <= 0L) return@withContext
            val cutoff = nowMs - maxAgeMs
            indexMutex.withLock {
                val doc = readCacheIndexInternal()
                if (doc.entries.isEmpty()) return@withLock
                val updated = doc.entries.toMutableMap()
                val root = paths.youtubeRootDir()
                var changed = false
                doc.entries.values.forEach { entry ->
                    if (entry.lastAccessedMs < cutoff) {
                        val file = File(root, entry.relativePath)
                        if (file.exists()) file.delete()
                        updated.remove(entry.key)
                        changed = true
                    }
                }
                if (changed) {
                    writeJsonAtomically(
                        paths.cacheIndexFile(),
                        CacheIndexDocument(entries = updated),
                        CacheIndexDocument.serializer()
                    )
                }
            }
        }

    suspend fun clearImages() = withContext(Dispatchers.IO) {
        imagesMutex.withLock {
            paths.imagesDir().listFiles().orEmpty().forEach { it.deleteRecursively() }
            paths.imagesCoilDir().listFiles().orEmpty().forEach { it.deleteRecursively() }
        }
        removeIndexEntriesByGroup(CacheGroup.IMAGE)
    }

    suspend fun clearMetadataCache() = withContext(Dispatchers.IO) {
        videosMutex.withLock {
            feedsMutex.withLock {
                channelsMutex.withLock {
                    playlistsMutex.withLock {
                        searchMutex.withLock {
                            paths.dataDir().listFiles().orEmpty().forEach { it.deleteRecursively() }
                            paths.videosDir()
                            paths.channelsDir()
                            paths.playlistsDir()
                            paths.feedsDir()
                            paths.searchDir()
                        }
                    }
                }
            }
        }
        removeIndexEntriesByGroup(CacheGroup.METADATA)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        watchDebounceJob?.cancel()
        pendingWatchHistory = null
        watchHistoryMutex.withLock {
            searchHistoryMutex.withLock {
                if (paths.watchHistoryFile().exists()) paths.watchHistoryFile().delete()
                if (paths.searchHistoryFile().exists()) paths.searchHistoryFile().delete()
            }
        }
    }

    suspend fun clearEverything() = withContext(Dispatchers.IO) {
        watchDebounceJob?.cancel()
        pendingWatchHistory = null
        imagesMutex.withLock {
            watchHistoryMutex.withLock {
                libraryMutex.withLock {
                    indexMutex.withLock {
                        paths.youtubeRootDir().listFiles().orEmpty().forEach { child ->
                            if (child.name != "meta") {
                                child.deleteRecursively()
                            } else {
                                child.listFiles().orEmpty().forEach { metaFile ->
                                    if (metaFile.name != "youtube_settings.preferences_pb") {
                                        metaFile.deleteRecursively()
                                    }
                                }
                            }
                        }
                        paths.imagesDir()
                        paths.imagesCoilDir()
                        paths.videosDir()
                        paths.channelsDir()
                        paths.playlistsDir()
                        paths.feedsDir()
                        paths.searchDir()
                        paths.historyDir()
                    }
                }
            }
        }
    }

    // --- Internals ---
    private fun videoFile(videoId: String): File = File(paths.videosDir(), "${sha256(videoId)}.json")
    private fun feedFile(category: String): File = File(paths.feedsDir(), "${sha256(category.lowercase())}.json")
    private fun channelFile(channelId: String): File = File(paths.channelsDir(), "${sha256(channelId)}.json")
    private fun playlistFile(playlistId: String): File = File(paths.playlistsDir(), "${sha256(playlistId)}.json")
    private fun searchFile(query: String, filter: YouTubeSearchFilter): File =
        File(paths.searchDir(), "${sha256("${filter.name}:${query.trim().lowercase()}")}.json")

    private fun metaKey(prefix: String, id: String): String = "$prefix:${sha256(id)}"
    private fun imageKey(url: String): String = "img:${sha256(url)}"

    private suspend fun recordIndexEntry(key: String, file: File, group: CacheGroup) {
        if (!file.exists()) return
        val root = paths.youtubeRootDir().absolutePath
        val rel = file.absolutePath.removePrefix(root).trimStart(File.separatorChar)
        val now = System.currentTimeMillis()
        indexMutex.withLock {
            val doc = readCacheIndexInternal()
            val updated = doc.entries.toMutableMap()
            val existing = updated[key]
            updated[key] = CacheIndexEntry(
                key = key,
                relativePath = rel,
                group = group,
                sizeBytes = file.length(),
                lastAccessedMs = now,
                createdAtMs = existing?.createdAtMs ?: now
            )
            writeJsonAtomically(
                paths.cacheIndexFile(),
                CacheIndexDocument(entries = updated),
                CacheIndexDocument.serializer()
            )
        }
    }

    private suspend fun touchIndexEntry(key: String, file: File, group: CacheGroup) {
        if (!file.exists()) return
        val now = System.currentTimeMillis()
        indexMutex.withLock {
            val doc = readCacheIndexInternal()
            val existing = doc.entries[key]
            if (existing == null || now - existing.lastAccessedMs > 15_000L) {
                val root = paths.youtubeRootDir().absolutePath
                val rel = file.absolutePath.removePrefix(root).trimStart(File.separatorChar)
                val updated = doc.entries.toMutableMap()
                updated[key] = CacheIndexEntry(
                    key = key,
                    relativePath = rel,
                    group = group,
                    sizeBytes = file.length(),
                    lastAccessedMs = now,
                    createdAtMs = existing?.createdAtMs ?: now
                )
                writeJsonAtomically(
                    paths.cacheIndexFile(),
                    CacheIndexDocument(entries = updated),
                    CacheIndexDocument.serializer()
                )
            }
        }
    }

    private suspend fun removeIndexEntry(key: String) {
        indexMutex.withLock {
            val doc = readCacheIndexInternal()
            if (key in doc.entries) {
                val updated = doc.entries.toMutableMap().apply { remove(key) }
                writeJsonAtomically(
                    paths.cacheIndexFile(),
                    CacheIndexDocument(entries = updated),
                    CacheIndexDocument.serializer()
                )
            }
        }
    }

    private suspend fun removeIndexEntriesByGroup(group: CacheGroup) {
        indexMutex.withLock {
            val doc = readCacheIndexInternal()
            val updated = doc.entries.filterValues { it.group != group }
            writeJsonAtomically(
                paths.cacheIndexFile(),
                CacheIndexDocument(entries = updated),
                CacheIndexDocument.serializer()
            )
        }
    }

    private fun readCacheIndexInternal(): CacheIndexDocument {
        return readJsonSafely(paths.cacheIndexFile(), CacheIndexDocument.serializer()) { it.schemaVersion }
            ?: CacheIndexDocument()
    }

    private fun <T> readJsonSafely(
        file: File,
        serializer: KSerializer<T>,
        schemaVersionExtractor: (T) -> Int
    ): T? {
        if (!file.exists() || !file.isFile) return null
        return try {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) {
                file.delete()
                return null
            }
            val parsed = json.decodeFromString(serializer, raw)
            if (schemaVersionExtractor(parsed) != YouTubeCacheConstants.CURRENT_SCHEMA_VERSION) {
                file.delete()
                null
            } else {
                parsed
            }
        } catch (_: Throwable) {
            runCatching { file.delete() }
            null
        }
    }

    private fun <T> writeJsonAtomically(file: File, value: T, serializer: KSerializer<T>) {
        val text = json.encodeToString(serializer, value)
        writeBytesAtomically(file, text.toByteArray(Charsets.UTF_8))
    }

    private fun writeBytesAtomically(file: File, bytes: ByteArray) {
        val parent = file.parentFile ?: paths.youtubeRootDir()
        if (!parent.exists()) parent.mkdirs()
        val tempFile = File.createTempFile("${file.name}.", ".tmp", parent)
        try {
            FileOutputStream(tempFile).use { fos ->
                fos.write(bytes)
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            if (file.exists() && !file.delete()) {
                tempFile.copyTo(file, overwrite = true)
                return
            }
            if (!tempFile.renameTo(file)) {
                tempFile.copyTo(file, overwrite = true)
            }
        } finally {
            if (tempFile.exists()) {
                runCatching { tempFile.delete() }
            }
        }
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown()
            .filter { it.isFile && !it.name.endsWith(".tmp") }
            .sumOf { it.length() }
    }

    private fun sizeOfFile(file: File): Long = if (file.exists() && file.isFile) file.length() else 0L

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            digest.forEach { b ->
                val hex = (b.toInt() and 0xFF).toString(16)
                if (hex.length == 1) append('0')
                append(hex)
            }
        }
    }
}
