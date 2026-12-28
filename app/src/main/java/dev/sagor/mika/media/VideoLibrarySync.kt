package dev.sagor.mika.media

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dev.sagor.mika.data.db.MikaDao
import dev.sagor.mika.data.db.VideoEntity
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.VideoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

/**
 * Coordinates incremental, Room-backed video library discovery without cancelling in-flight
 * scans or performing deep recursive storage walks during default/startup syncs.
 */
object VideoLibrarySync {

    internal interface SyncSourceProvider {
        suspend fun loadTrashedUris(context: Context): Set<String>
        suspend fun queryMediaStoreRecords(context: Context): List<VideoScanner.MediaStoreVideoRecord>
        suspend fun queryMediaStoreFileRecords(
            context: Context,
            alreadyCollectedUris: Set<String>
        ): List<VideoScanner.MediaStoreVideoRecord>
        fun getVideoTreeUris(context: Context, settings: AppSettings, deepScan: Boolean): Set<String>
        suspend fun collectSafCandidates(
            context: Context,
            treeUris: Set<String>,
            obeyNoMedia: Boolean,
            excludedFolderNames: Set<String>,
            blacklist: Set<String>
        ): List<VideoScanner.SafCandidateRecord>
        suspend fun probeSafCandidate(
            context: Context,
            candidate: VideoScanner.SafCandidateRecord
        ): VideoItem
        fun getPickedUris(context: Context): Set<String>
        fun inspectPickedHeader(context: Context, uri: Uri): VideoScanner.PickedUriHeader
        suspend fun probePickedUri(
            context: Context,
            uri: Uri,
            fallbackTitle: String?,
            fallbackSize: Long,
            fallbackDateSec: Long
        ): VideoItem?
        fun removePersistedVideoUri(context: Context, uriStr: String)
        suspend fun findPublicVideoFiles(
            context: Context,
            obeyNoMedia: Boolean,
            excludedFolders: Set<String>,
            blacklist: Set<String>
        ): List<File>
        suspend fun probeFileVideo(context: Context, file: File): VideoItem?
    }

    internal val defaultSourceProvider: SyncSourceProvider = object : SyncSourceProvider {
        override suspend fun loadTrashedUris(context: Context): Set<String> =
            VideoScanner.loadTrashedVideoUris(context)

        override suspend fun queryMediaStoreRecords(context: Context): List<VideoScanner.MediaStoreVideoRecord> =
            VideoScanner.queryMediaStoreVideoRecords(context)

        override suspend fun queryMediaStoreFileRecords(
            context: Context,
            alreadyCollectedUris: Set<String>
        ): List<VideoScanner.MediaStoreVideoRecord> =
            VideoScanner.queryMediaStoreFileVideoRecords(context, alreadyCollectedUris)

        override fun getVideoTreeUris(
            context: Context,
            settings: AppSettings,
            deepScan: Boolean
        ): Set<String> {
            val trees = LinkedHashSet<String>()
            trees.addAll(VideoScanner.getPersistedVideoFolderTreeUris(context))
            trees.addAll(settings.videoFolderUris)
            trees.addAll(settings.includedFolderUris)
            runCatching {
                context.contentResolver.persistedUriPermissions
                    .filter { it.isReadPermission && DocumentsContract.isTreeUri(it.uri) }
                    .forEach { trees.add(it.uri.toString()) }
            }
            return trees
        }

        override suspend fun collectSafCandidates(
            context: Context,
            treeUris: Set<String>,
            obeyNoMedia: Boolean,
            excludedFolderNames: Set<String>,
            blacklist: Set<String>
        ): List<VideoScanner.SafCandidateRecord> = VideoScanner.collectSafTreeCandidates(
            context = context,
            treeUris = treeUris,
            obeyNoMedia = obeyNoMedia,
            excludedFolderNames = excludedFolderNames,
            blacklist = blacklist
        )

        override suspend fun probeSafCandidate(
            context: Context,
            candidate: VideoScanner.SafCandidateRecord
        ): VideoItem = VideoScanner.probeSafCandidate(context, candidate)

        override fun getPickedUris(context: Context): Set<String> =
            VideoScanner.getPersistedPickedVideoUris(context)

        override fun inspectPickedHeader(context: Context, uri: Uri): VideoScanner.PickedUriHeader =
            VideoScanner.inspectPickedUriHeader(context, uri)

        override suspend fun probePickedUri(
            context: Context,
            uri: Uri,
            fallbackTitle: String?,
            fallbackSize: Long,
            fallbackDateSec: Long
        ): VideoItem? = VideoScanner.inspectVideoUri(
            context = context,
            uri = uri,
            folderName = "Selected Videos",
            fallbackTitle = fallbackTitle,
            fallbackSize = fallbackSize,
            fallbackDateSec = fallbackDateSec
        )

        override fun removePersistedVideoUri(context: Context, uriStr: String) {
            VideoScanner.removePersistedVideoUri(context, uriStr)
        }

        override suspend fun findPublicVideoFiles(
            context: Context,
            obeyNoMedia: Boolean,
            excludedFolders: Set<String>,
            blacklist: Set<String>
        ): List<File> = VideoScanner.findPublicVideoFiles(
            context = context,
            obeyNoMedia = obeyNoMedia,
            excludedFolders = excludedFolders,
            blacklist = blacklist
        )

        override suspend fun probeFileVideo(context: Context, file: File): VideoItem? =
            VideoScanner.probeFileVideo(context, file)
    }

    private val syncMutex = Mutex()
    private val stateLock = Any()
    private var isSyncRunning = false
    private var pendingDirty = false
    private var pendingDeepScan = false

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    suspend fun sync(
        context: Context,
        dao: MikaDao,
        settingsProvider: () -> AppSettings,
        deepScan: Boolean = false
    ) {
        syncInternal(
            context = context,
            dao = dao,
            settingsProvider = settingsProvider,
            deepScan = deepScan,
            sourceProvider = defaultSourceProvider
        )
    }

    internal suspend fun syncInternal(
        context: Context,
        dao: MikaDao,
        settingsProvider: () -> AppSettings,
        deepScan: Boolean,
        sourceProvider: SyncSourceProvider
    ) {
        var runDeep = deepScan
        synchronized(stateLock) {
            if (isSyncRunning) {
                pendingDirty = true
                if (deepScan) pendingDeepScan = true
                return
            }
            isSyncRunning = true
            _isSyncing.value = true
        }

        var finishedCleanly = false
        try {
            syncMutex.withLock {
                while (true) {
                    coroutineContext.ensureActive()
                    runSinglePass(
                        context = context,
                        dao = dao,
                        settings = settingsProvider(),
                        deepScan = runDeep,
                        sourceProvider = sourceProvider
                    )
                    val nextDeep: Boolean? = synchronized(stateLock) {
                        if (pendingDirty) {
                            val next = pendingDeepScan
                            pendingDirty = false
                            pendingDeepScan = false
                            next
                        } else {
                            isSyncRunning = false
                            _isSyncing.value = false
                            null
                        }
                    }
                    if (nextDeep == null) {
                        finishedCleanly = true
                        break
                    }
                    runDeep = nextDeep
                }
            }
        } finally {
            if (!finishedCleanly) {
                synchronized(stateLock) {
                    isSyncRunning = false
                    pendingDirty = false
                    pendingDeepScan = false
                    _isSyncing.value = false
                }
            }
        }
    }

    private suspend fun runSinglePass(
        context: Context,
        dao: MikaDao,
        settings: AppSettings,
        deepScan: Boolean,
        sourceProvider: SyncSourceProvider
    ) = withContext(Dispatchers.IO) {
        coroutineContext.ensureActive()

        val existing = dao.getAllVideosOnce()
        val existingByUri = existing.associateBy { it.contentUri }
        val trashedUris = sourceProvider.loadTrashedUris(context)

        val normalizedBlacklist = if (settings.extensionBlacklistEnabled) {
            settings.extensionBlacklist
                .map { it.trim().trimStart('.').lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
        } else {
            emptySet()
        }
        val excludedFolders = settings.excludedFolders
        val excludedFolderNames = excludedFolders
            .map { it.trimEnd('/').substringAfterLast('/').lowercase() }
            .filter { it.isNotBlank() }
            .toSet()

        val collected = LinkedHashMap<String, VideoEntity>()
        val dedupBySig = HashMap<String, VideoEntity>()

        fun isTrashedPathOrName(nameOrTitle: String, path: String = "", relPath: String = ""): Boolean {
            val clean = nameOrTitle.trim()
            if (clean.startsWith(".trashed", ignoreCase = true) || clean.startsWith(".trash", ignoreCase = true)) {
                return true
            }
            val p = path.replace('\\', '/').lowercase()
            if (p.contains("/.trashed") || p.contains("/.trash") || p.contains("/trash/")) return true
            val r = relPath.replace('\\', '/').lowercase()
            if (r.contains(".trashed") || r.contains(".trash") || r.contains("/trash/")) return true
            return false
        }

        fun passesFilters(
            title: String,
            contentUri: String,
            folderName: String,
            filePath: String = "",
            relativePath: String = ""
        ): Boolean {
            if (contentUri in trashedUris) return false
            if (isTrashedPathOrName(title, path = filePath, relPath = relativePath.ifEmpty { folderName })) return false
            val titleExt = title.substringAfterLast('.', "").lowercase()
            val uriExt = contentUri.substringAfterLast('.', "").substringBefore('?').lowercase()
            val pathExt = filePath.substringAfterLast('.', "").lowercase()
            if ((titleExt.isNotEmpty() && titleExt in normalizedBlacklist) ||
                (uriExt.isNotEmpty() && uriExt in normalizedBlacklist) ||
                (pathExt.isNotEmpty() && pathExt in normalizedBlacklist)
            ) {
                return false
            }
            if (folderName.lowercase() in excludedFolderNames ||
                folderName.equals("Trash", ignoreCase = true) ||
                folderName.equals(".Trash", ignoreCase = true)
            ) {
                return false
            }
            if (filePath.isNotBlank()) {
                val parentPath = File(filePath).parentFile?.absolutePath
                if (parentPath != null && excludedFolders.any { ex ->
                        parentPath == ex || parentPath.startsWith("$ex/")
                    }
                ) {
                    return false
                }
                if (settings.obeyNoMedia && hasNoMediaInParents(File(filePath))) {
                    return false
                }
            }
            return true
        }

        fun mergeResume(candidate: VideoEntity, donor: VideoEntity?): VideoEntity {
            if (donor == null) return candidate
            return candidate.copy(
                lastPositionMs = if (candidate.lastPositionMs > 0L) candidate.lastPositionMs else donor.lastPositionMs,
                lastPlayedAt = maxOf(candidate.lastPlayedAt, donor.lastPlayedAt),
                isFavorite = candidate.isFavorite || donor.isFavorite,
                rating = maxOf(candidate.rating, donor.rating),
                mood = candidate.mood.ifBlank { donor.mood }
            )
        }

        fun registerEntity(candidate: VideoEntity) {
            val withExistingResume = mergeResume(candidate, existingByUri[candidate.contentUri])
            val sig = VideoScanner.buildDedupSignature(
                withExistingResume.title,
                withExistingResume.sizeBytes,
                withExistingResume.durationMs
            )
            if (sig != null) {
                val prior = dedupBySig[sig]
                if (prior != null && prior.contentUri != withExistingResume.contentUri) {
                    if (prior.durationMs >= withExistingResume.durationMs && prior.height >= withExistingResume.height) {
                        return
                    }
                    collected.remove(prior.contentUri)
                }
                dedupBySig[sig] = withExistingResume
            }
            val already = collected[withExistingResume.contentUri]
            if (already != null) {
                if (already.durationMs == 0L && withExistingResume.durationMs > 0L) {
                    collected[withExistingResume.contentUri] = mergeResume(withExistingResume, already)
                }
                return
            }
            collected[withExistingResume.contentUri] = withExistingResume
        }

        // Source 1: Incremental MediaStore diff (fast cursor query; zero MediaMetadataRetriever)
        val msVideoRecords = sourceProvider.queryMediaStoreRecords(context)
        val msSeenUris = msVideoRecords.mapTo(HashSet()) { it.item.contentUri }
        val msFileRecords = sourceProvider.queryMediaStoreFileRecords(context, msSeenUris)

        for (rec in msVideoRecords + msFileRecords) {
            coroutineContext.ensureActive()
            val item = rec.item
            if (!passesFilters(
                    title = item.title,
                    contentUri = item.contentUri,
                    folderName = item.folderName,
                    filePath = rec.filePath,
                    relativePath = rec.relativePath
                )
            ) {
                continue
            }
            val prev = existingByUri[item.contentUri]
            val thumbPath = item.thumbnailPath ?: VideoScanner.getValidCachedThumbnailFile(context, item.contentUri)?.absolutePath
            val entity = if (prev != null &&
                prev.dateModifiedSec == rec.dateModifiedSec &&
                prev.sizeBytes == item.sizeBytes &&
                prev.title == item.title &&
                prev.durationMs == item.durationMs &&
                prev.width == item.width &&
                prev.height == item.height &&
                prev.folderName == item.folderName &&
                prev.thumbnailPath == thumbPath
            ) {
                prev
            } else {
                VideoEntity(
                    id = item.id,
                    contentUri = item.contentUri,
                    title = item.title,
                    durationMs = item.durationMs,
                    width = item.width,
                    height = item.height,
                    sizeBytes = item.sizeBytes,
                    mimeType = item.mimeType,
                    folderName = item.folderName,
                    dateAddedSec = item.dateAddedSec,
                    dateModifiedSec = rec.dateModifiedSec,
                    thumbnailPath = thumbPath,
                    lastPositionMs = prev?.lastPositionMs ?: 0L,
                    lastPlayedAt = prev?.lastPlayedAt ?: 0L,
                    isFavorite = prev?.isFavorite ?: false,
                    rating = prev?.rating ?: 0,
                    mood = prev?.mood ?: ""
                )
            }
            VideoScanner.recordVideoFolderPath(
                uriStr = entity.contentUri,
                rawPath = rec.filePath,
                relativePath = rec.relativePath,
                fallbackFolderName = entity.folderName
            )
            registerEntity(entity)
        }

        // Source 2: Explicit video SAF trees (plus all audio/persisted SAF trees on deepScan only)
        val safTrees = sourceProvider.getVideoTreeUris(context, settings, deepScan)
        if (safTrees.isNotEmpty()) {
            coroutineContext.ensureActive()
            val candidates = sourceProvider.collectSafCandidates(
                context = context,
                treeUris = safTrees,
                obeyNoMedia = settings.obeyNoMedia,
                excludedFolderNames = excludedFolderNames,
                blacklist = normalizedBlacklist
            ).filter { candidate ->
                val uriStr = candidate.uri.toString()
                !collected.containsKey(uriStr) &&
                    passesFilters(candidate.displayName.substringBeforeLast('.'), uriStr, candidate.folderName)
            }

            if (candidates.isNotEmpty()) {
                val resolvedSaf = coroutineScope {
                    candidates.map { candidate ->
                        async(Dispatchers.IO) {
                            coroutineContext.ensureActive()
                            val uriStr = candidate.uri.toString()
                            val prev = existingByUri[uriStr]
                            val cachedThumb = VideoScanner.getValidCachedThumbnailFile(context, uriStr)?.absolutePath
                            val thumbPath = cachedThumb
                            if (prev != null &&
                                prev.sizeBytes == candidate.sizeBytes &&
                                prev.dateModifiedSec == candidate.lastModSec &&
                                prev.folderName == candidate.folderName &&
                                prev.durationMs > 0L
                            ) {
                                if (prev.thumbnailPath == thumbPath) prev else prev.copy(thumbnailPath = thumbPath)
                            } else {
                                val probed = sourceProvider.probeSafCandidate(context, candidate)
                                VideoEntity(
                                    id = probed.id,
                                    contentUri = probed.contentUri,
                                    title = probed.title,
                                    durationMs = probed.durationMs,
                                    width = probed.width,
                                    height = probed.height,
                                    sizeBytes = probed.sizeBytes,
                                    mimeType = probed.mimeType,
                                    folderName = probed.folderName,
                                    dateAddedSec = probed.dateAddedSec,
                                    dateModifiedSec = candidate.lastModSec,
                                    thumbnailPath = probed.thumbnailPath ?: thumbPath,
                                    lastPositionMs = prev?.lastPositionMs ?: 0L,
                                    lastPlayedAt = prev?.lastPlayedAt ?: 0L,
                                    isFavorite = prev?.isFavorite ?: false,
                                    rating = prev?.rating ?: 0,
                                    mood = prev?.mood ?: ""
                                )
                            }
                        }
                    }.awaitAll()
                }
                resolvedSaf.forEach { entity ->
                    if (passesFilters(entity.title, entity.contentUri, entity.folderName)) {
                        VideoScanner.recordVideoFolderPath(
                            uriStr = entity.contentUri,
                            fallbackFolderName = entity.folderName
                        )
                        registerEntity(entity)
                    }
                }
            }
        }

        // Source 3: Persisted individually picked video URIs
        val pickedUris = sourceProvider.getPickedUris(context)
        if (pickedUris.isNotEmpty()) {
            val resolvedPicked = coroutineScope {
                pickedUris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
                    .filter { !collected.containsKey(it.toString()) && it.toString() !in trashedUris }
                    .map { uri ->
                        async(Dispatchers.IO) {
                            coroutineContext.ensureActive()
                            val uriStr = uri.toString()
                            val header = sourceProvider.inspectPickedHeader(context, uri)
                            if (!header.accessible) {
                                sourceProvider.removePersistedVideoUri(context, uriStr)
                                return@async null
                            }
                            val prev = existingByUri[uriStr]
                            val sizeMatches = prev != null &&
                                (header.sizeBytes <= 0L || prev.sizeBytes == header.sizeBytes)
                            val modMatches = prev != null &&
                                (header.lastModifiedSec == 0L || prev.dateModifiedSec == header.lastModifiedSec)
                            val cachedThumb = VideoScanner.getValidCachedThumbnailFile(context, uriStr)?.absolutePath
                            val thumbPath = cachedThumb
                            if (prev != null && sizeMatches && modMatches && prev.durationMs > 0L) {
                                if (prev.thumbnailPath == thumbPath) prev else prev.copy(thumbnailPath = thumbPath)
                            } else {
                                val fallbackDateSec = header.lastModifiedSec.takeIf { it > 0L }
                                    ?: prev?.dateAddedSec
                                    ?: (System.currentTimeMillis() / 1000L)
                                val probed = sourceProvider.probePickedUri(
                                    context = context,
                                    uri = uri,
                                    fallbackTitle = header.displayName.substringBeforeLast('.').takeIf { it.isNotBlank() },
                                    fallbackSize = header.sizeBytes,
                                    fallbackDateSec = fallbackDateSec
                                ) ?: return@async null
                                VideoEntity(
                                    id = probed.id,
                                    contentUri = probed.contentUri,
                                    title = probed.title,
                                    durationMs = probed.durationMs,
                                    width = probed.width,
                                    height = probed.height,
                                    sizeBytes = probed.sizeBytes,
                                    mimeType = probed.mimeType,
                                    folderName = probed.folderName,
                                    dateAddedSec = probed.dateAddedSec,
                                    dateModifiedSec = header.lastModifiedSec.takeIf { it > 0L } ?: probed.dateAddedSec,
                                    thumbnailPath = probed.thumbnailPath ?: thumbPath,
                                    lastPositionMs = prev?.lastPositionMs ?: 0L,
                                    lastPlayedAt = prev?.lastPlayedAt ?: 0L,
                                    isFavorite = prev?.isFavorite ?: false,
                                    rating = prev?.rating ?: 0,
                                    mood = prev?.mood ?: ""
                                )
                            }
                        }
                    }
                    .awaitAll()
                    .filterNotNull()
            }
            resolvedPicked.forEach { entity ->
                if (passesFilters(entity.title, entity.contentUri, entity.folderName)) {
                    registerEntity(entity)
                }
            }
        }

        // Source 4: Local file:// videos — default sync only re-verifies previously known file:// entries;
        // full directory tree walk runs ONLY when deepScan == true.
        if (deepScan) {
            coroutineContext.ensureActive()
            val files = sourceProvider.findPublicVideoFiles(
                context = context,
                obeyNoMedia = settings.obeyNoMedia,
                excludedFolders = excludedFolders,
                blacklist = normalizedBlacklist
            )
            val resolvedFiles = coroutineScope {
                files.map { file ->
                    async(Dispatchers.IO) {
                        coroutineContext.ensureActive()
                        val uriStr = Uri.fromFile(file).toString()
                        val size = file.length()
                        val modSec = (file.lastModified() / 1000L).coerceAtLeast(0L)
                        val prev = existingByUri[uriStr]
                        val cachedThumb = VideoScanner.getValidCachedThumbnailFile(context, uriStr)?.absolutePath
                        val thumbPath = cachedThumb
                        if (prev != null && prev.sizeBytes == size && prev.dateModifiedSec == modSec && prev.durationMs > 0L) {
                            if (prev.thumbnailPath == thumbPath) prev else prev.copy(thumbnailPath = thumbPath)
                        } else {
                            val probed = sourceProvider.probeFileVideo(context, file) ?: return@async null
                            VideoEntity(
                                id = probed.id,
                                contentUri = probed.contentUri,
                                title = probed.title,
                                durationMs = probed.durationMs,
                                width = probed.width,
                                height = probed.height,
                                sizeBytes = probed.sizeBytes,
                                mimeType = probed.mimeType,
                                folderName = probed.folderName,
                                dateAddedSec = probed.dateAddedSec,
                                dateModifiedSec = modSec,
                                thumbnailPath = probed.thumbnailPath ?: thumbPath,
                                lastPositionMs = prev?.lastPositionMs ?: 0L,
                                lastPlayedAt = prev?.lastPlayedAt ?: 0L,
                                isFavorite = prev?.isFavorite ?: false,
                                rating = prev?.rating ?: 0,
                                mood = prev?.mood ?: ""
                            )
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            resolvedFiles.forEach { entity ->
                val path = runCatching { Uri.parse(entity.contentUri).path }.getOrNull().orEmpty()
                if (passesFilters(entity.title, entity.contentUri, entity.folderName, filePath = path)) {
                    registerEntity(entity)
                }
            }
        } else {
            val existingFileEntities = existing.filter {
                it.contentUri.startsWith("file:", ignoreCase = true) && !collected.containsKey(it.contentUri)
            }
            for (prev in existingFileEntities) {
                coroutineContext.ensureActive()
                val file = runCatching { Uri.parse(prev.contentUri).path?.let(::File) }.getOrNull() ?: continue
                if (!file.exists() || !file.isFile || !file.canRead() || file.length() <= 0L) continue
                if (!passesFilters(prev.title, prev.contentUri, prev.folderName, filePath = file.absolutePath)) continue
                val size = file.length()
                val modSec = (file.lastModified() / 1000L).coerceAtLeast(0L)
                val cachedThumb = VideoScanner.getValidCachedThumbnailFile(context, prev.contentUri)?.absolutePath
                val thumbPath = cachedThumb
                val entity = if (prev.sizeBytes == size && prev.dateModifiedSec == modSec && prev.durationMs > 0L) {
                    if (prev.thumbnailPath == thumbPath) prev else prev.copy(thumbnailPath = thumbPath)
                } else {
                    val probed = sourceProvider.probeFileVideo(context, file) ?: continue
                    VideoEntity(
                        id = probed.id,
                        contentUri = probed.contentUri,
                        title = probed.title,
                        durationMs = probed.durationMs,
                        width = probed.width,
                        height = probed.height,
                        sizeBytes = probed.sizeBytes,
                        mimeType = probed.mimeType,
                        folderName = probed.folderName,
                        dateAddedSec = probed.dateAddedSec,
                        dateModifiedSec = modSec,
                        thumbnailPath = probed.thumbnailPath ?: thumbPath,
                        lastPositionMs = prev.lastPositionMs,
                        lastPlayedAt = prev.lastPlayedAt,
                        isFavorite = prev.isFavorite,
                        rating = prev.rating,
                        mood = prev.mood
                    )
                }
                registerEntity(entity)
            }
        }

        coroutineContext.ensureActive()
        VideoScanner.flushFolderPathCache(context)
        val deletedUris = existing.map { it.contentUri }.filter { it !in collected }
        val changedOrNew = collected.values.filter { existingByUri[it.contentUri] != it }
        if (deletedUris.isNotEmpty() || changedOrNew.isNotEmpty()) {
            dao.syncVideos(deletedUris = deletedUris, upsertedVideos = changedOrNew)
        }
    }

    private fun hasNoMediaInParents(file: File): Boolean {
        var dir = file.parentFile
        var depth = 0
        while (dir != null && depth < 4) {
            if (File(dir, ".nomedia").exists()) return true
            dir = dir.parentFile
            depth++
        }
        return false
    }

    internal suspend fun rethrowIfCancellation(block: suspend () -> Unit) {
        try {
            block()
        } catch (ce: CancellationException) {
            throw ce
        }
    }
}
