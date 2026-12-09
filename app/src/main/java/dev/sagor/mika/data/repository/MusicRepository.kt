package dev.sagor.mika.data.repository

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import coil.imageLoader
import dev.sagor.mika.cache.MikaPersistentCache
import dev.sagor.mika.cache.PerTrackArtworkCache
import dev.sagor.mika.cache.TrackCacheExtractionManager
import dev.sagor.mika.data.db.MikaDao
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.data.db.PlaylistEntity
import dev.sagor.mika.data.db.PlaylistSongCrossRef
import dev.sagor.mika.data.db.SearchHistoryEntity
import dev.sagor.mika.data.db.SongEntity
import dev.sagor.mika.data.db.TrackTagOverrideEntity
import dev.sagor.mika.data.db.VideoEntity
import dev.sagor.mika.data.prefs.PersistedPlaybackSnapshot
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.media.AudioTagWriter
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.media.MediaScanner
import dev.sagor.mika.media.VideoLibrarySync
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.media.WaveformExtractor
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.LyricsData
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.computeTrackKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MusicRepository(
    private val context: Context,
    private val dao: MikaDao,
    val settingsDataStore: SettingsDataStore
) {

    private val overridesByIdFlow: Flow<Map<Long, TrackTagOverrideEntity>> =
        dao.observeAllTagOverrides().map { list -> list.associateBy { it.songId } }

    private fun applyOverride(entity: SongEntity, override: TrackTagOverrideEntity?): Song {
        val base = entity.toDomain()
        if (override == null) return base
        val bumpedModified = maxOf(base.dateModifiedSec, override.updatedAtMs / 1000L)
        return base.copy(
            title = override.title?.takeIf { it.isNotBlank() } ?: base.title,
            artist = override.artist?.takeIf { it.isNotBlank() } ?: base.artist,
            album = override.album?.takeIf { it.isNotBlank() } ?: base.album,
            genre = override.genre ?: base.genre,
            year = override.year ?: base.year,
            trackNumber = override.trackNumber ?: base.trackNumber,
            dateModifiedSec = bumpedModified,
            tagRevision = override.updatedAtMs
        )
    }

    val allSongsFlow: Flow<List<Song>> = combine(
        dao.observeAllSongs(),
        overridesByIdFlow
    ) { list, overrides ->
        list.map { applyOverride(it, overrides[it.id]) }
    }

    val hiddenSongsFlow: Flow<List<Song>> = combine(
        dao.observeHiddenSongs(),
        overridesByIdFlow
    ) { list, overrides ->
        list.map { applyOverride(it, overrides[it.id]) }
    }

    val trashedSongsFlow: Flow<List<Song>> = combine(
        dao.observeTrashedSongs(),
        overridesByIdFlow
    ) { list, overrides ->
        list.map { applyOverride(it, overrides[it.id]) }
    }

    val totalPlayEventsFlow: Flow<Int> = dao.observeTotalPlayHistoryCount()

    val playHistoryFlow: Flow<List<PlayHistoryEntity>> = dao.observeAllPlayHistory()

    val favoritesFlow: Flow<List<Song>> = combine(
        dao.observeFavorites(),
        overridesByIdFlow
    ) { list, overrides ->
        list.map { applyOverride(it, overrides[it.id]) }
    }

    val recentlyPlayedFlow: Flow<List<Song>> = combine(
        dao.observeRecentlyPlayed(25),
        overridesByIdFlow
    ) { list, overrides ->
        list.map { applyOverride(it, overrides[it.id]) }
    }

    val recentlyAddedFlow: Flow<List<Song>> = combine(
        dao.observeRecentlyAdded(25),
        overridesByIdFlow
    ) { list, overrides ->
        list.map { applyOverride(it, overrides[it.id]) }
    }

    val mostPlayedFlow: Flow<List<Song>> = combine(
        dao.observeMostPlayed(25),
        overridesByIdFlow
    ) { list, overrides ->
        list.map { applyOverride(it, overrides[it.id]) }
    }

    private val structuralSongsForPlaylistsFlow: Flow<List<SongEntity>> =
        dao.observeAllSongs().distinctUntilChanged { old, new ->
            if (old.size != new.size) return@distinctUntilChanged false
            for (i in old.indices) {
                val a = old[i]
                val b = new[i]
                if (a.id != b.id ||
                    a.title != b.title ||
                    a.artist != b.artist ||
                    a.album != b.album ||
                    a.durationMs != b.durationMs ||
                    a.dateModifiedSec != b.dateModifiedSec ||
                    a.isFavorite != b.isFavorite ||
                    a.hasLyrics != b.hasLyrics ||
                    a.mood != b.mood ||
                    a.rating != b.rating ||
                    a.playCount != b.playCount ||
                    a.lastPlayedAt != b.lastPlayedAt
                ) {
                    return@distinctUntilChanged false
                }
            }
            true
        }

    val playlistsFlow: Flow<List<Playlist>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistSongRefs(),
        structuralSongsForPlaylistsFlow,
        overridesByIdFlow
    ) { playlists, refs, songs, overrides ->
        val songMap = songs.associateBy({ it.id }, { applyOverride(it, overrides[it.id]) })
        val refsByPlaylist = refs.groupBy { it.playlistId }
        playlists.map { pl ->
            val orderedSongs = refsByPlaylist[pl.id]
                .orEmpty()
                .sortedBy { it.sortOrder }
                .mapNotNull { songMap[it.songId] }
            Playlist(
                id = pl.id,
                name = pl.name,
                createdAt = pl.createdAt,
                lastPlayedAt = pl.lastPlayedAt,
                songs = orderedSongs
            )
        }
    }

    val recentlyPlayedPlaylistsFlow: Flow<List<Playlist>> = combine(
        dao.observeRecentlyPlayedPlaylists(10),
        playlistsFlow
    ) { recent, all ->
        val byId = all.associateBy { it.id }
        recent.mapNotNull { byId[it.id] }
    }

    val searchHistoryFlow: Flow<List<String>> = dao.observeSearchHistory().map { entries ->
        entries.map { it.query }
    }

    val settingsFlow: Flow<AppSettings> = settingsDataStore.settingsFlow
    val equalizerFlow: Flow<EqualizerState> = settingsDataStore.equalizerFlow

    val allVideosFlow: Flow<List<VideoItem>> = dao.observeAllVideos()
        .map { list -> list.map { it.toDomain() } }

    val isVideoSyncing: StateFlow<Boolean> = VideoLibrarySync.isSyncing

    suspend fun syncVideos(deepScan: Boolean = false) {
        val currentSettings = settingsFlow.first()
        VideoLibrarySync.sync(
            context = context,
            dao = dao,
            settingsProvider = { currentSettings },
            deepScan = deepScan
        )
    }

    suspend fun upsertVideo(
        video: VideoItem,
        dateModifiedSec: Long = System.currentTimeMillis() / 1000L
    ) {
        dao.upsertVideoPreservingResume(
            VideoEntity(
                id = video.id,
                contentUri = video.contentUri,
                title = video.title,
                durationMs = video.durationMs,
                width = video.width,
                height = video.height,
                sizeBytes = video.sizeBytes,
                mimeType = video.mimeType,
                folderName = video.folderName,
                dateAddedSec = video.dateAddedSec,
                dateModifiedSec = dateModifiedSec,
                thumbnailPath = video.thumbnailPath
            )
        )
    }

    suspend fun deleteVideosByUris(uris: Collection<String>) {
        if (uris.isEmpty()) return
        uris.toList().chunked(500).forEach { chunk ->
            dao.deleteVideosByUris(chunk)
        }
    }

    suspend fun scanLibrary(): Int {
        val settings = settingsFlow.first()
        ArtworkManager.groupByAlbumEnabled = settings.groupArtworkByAlbum
        val hasPerm = MediaScanner.hasAudioPermission(context)
        if (!hasPerm && settings.includedFolderUris.isEmpty()) return 0

        val filterConfig = MediaScanner.AudioFilterConfig(
            excludedFolders = settings.excludedFolders,
            includedFolderUris = settings.includedFolderUris,
            minDurationMs = maxOf(1000L, settings.minDurationSec * 1000L),
            minSizeBytes = settings.minFileSizeKb * 1024L,
            obeyNoMedia = settings.obeyNoMedia,
            extensionBlacklist = settings.extensionBlacklist
        )
        val existing = dao.getAllSongsOnce()
        val existingById = existing.associateBy { it.id }

        val mediaStoreScanned = if (hasPerm) {
            MediaScanner.scanDeviceAudio(context, existingById, filterConfig)
        } else {
            emptyList()
        }
        val mediaStoreKeys = mediaStoreScanned.mapTo(HashSet()) {
            "${it.title.lowercase()}|${it.sizeBytes}|${it.durationMs / 1000L}"
        }
        val safScanned = if (settings.includedFolderUris.isNotEmpty()) {
            MediaScanner.scanSafIncludedFolders(
                context = context,
                includedFolderUris = settings.includedFolderUris,
                existingById = existingById,
                filterConfig = filterConfig
            ).filter { s ->
                val key = "${s.title.lowercase()}|${s.sizeBytes}|${s.durationMs / 1000L}"
                key !in mediaStoreKeys
            }
        } else {
            emptyList()
        }

        val scanned = mediaStoreScanned + safScanned
        val scannedIds = scanned.map { it.id }.toSet()

        val osTrashedIds = MediaScanner.scanOsTrashedAudioIds(context)

        // Preserve trashed songs while still present in OS Trash; purge if permanently deleted externally
        val deletedIds = existing
            .filter { song ->
                val missingFromLibrary = (song.id > 0L && hasPerm && song.id !in scannedIds) ||
                    (song.id < 0L && song.folderPath.startsWith("/Added Folders") && song.id !in scannedIds)
                if (!song.isTrashed) {
                    missingFromLibrary
                } else {
                    song.id > 0L &&
                        hasPerm &&
                        osTrashedIds != null &&
                        song.id !in scannedIds &&
                        song.id !in osTrashedIds
                }
            }
            .map { it.id }

        val changedOrNew = scanned.filter { entity ->
            val old = existingById[entity.id]
            old == null || old != entity
        }

        if (deletedIds.isNotEmpty() || changedOrNew.isNotEmpty()) {
            deletedIds.forEach { delId ->
                existingById[delId]?.let { rec ->
                    PerTrackArtworkCache.deleteTrackArtwork(
                        context = context,
                        trackKey = rec.trackKey,
                        filePath = rec.filePath,
                        contentUri = rec.contentUri,
                        songId = rec.id
                    )
                }
            }
            if (deletedIds.isNotEmpty()) {
                ArtworkManager.clearCustomArtworkForSongs(context, deletedIds)
            }
            changedOrNew.forEach { entity ->
                val old = existingById[entity.id]
                if (old != null && (old.dateModifiedSec != entity.dateModifiedSec || old.sizeBytes != entity.sizeBytes)) {
                    PerTrackArtworkCache.deleteTrackArtwork(
                        context = context,
                        trackKey = old.trackKey,
                        filePath = old.filePath,
                        contentUri = old.contentUri,
                        songId = old.id
                    )
                }
            }
            dao.syncLibrary(deletedIds = deletedIds, upsertedSongs = changedOrNew)
        }
        if (changedOrNew.isNotEmpty() || dao.countTracksNeedingExtraction() > 0) {
            TrackCacheExtractionManager.enqueueBackgroundSync(context)
        }
        return scanned.size
    }

    suspend fun getDeviceAudioFolders(): List<MediaScanner.DeviceFolderSummary> {
        return MediaScanner.listDeviceAudioFolders(context)
    }

    suspend fun importAudioUri(uri: Uri): Song? {
        val entity = MediaScanner.importAudioUri(context, uri) ?: return null
        dao.upsertSongs(listOf(entity))
        val override = dao.getTagOverridesByIds(listOf(entity.id)).firstOrNull()
        return applyOverride(entity, override)
    }

    suspend fun getSongById(songId: Long): Song? {
        val entity = dao.getSongById(songId) ?: return null
        val override = dao.getTagOverridesByIds(listOf(songId)).firstOrNull()
        return applyOverride(entity, override)
    }

    sealed interface RenameTrackResult {
        data class Renamed(val song: Song) : RenameTrackResult
        data class NeedsWritePermission(
            val song: Song,
            val newBaseName: String,
            val mediaUri: Uri
        ) : RenameTrackResult
        data class Failure(val message: String) : RenameTrackResult
    }

    suspend fun updateSongTagsAndArtwork(
        songIds: List<Long>,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        genre: String? = null,
        year: Int? = null,
        trackNumber: Int? = null,
        artworkUri: Uri? = null,
        clearArtwork: Boolean = false
    ): List<Song> = withContext(Dispatchers.IO) {
        if (songIds.isEmpty()) return@withContext emptyList()
        val nowMs = System.currentTimeMillis()
        val nowSec = nowMs / 1000L
        val existingEntities = dao.getSongsByIds(songIds)
        val entitiesById = existingEntities.associateBy { it.id }
        val existingOverrides = dao.getTagOverridesByIds(songIds).associateBy { it.songId }

        val savedArtworkPaths = when {
            clearArtwork -> {
                ArtworkManager.clearCustomArtworkForSongs(context, songIds)
                emptyMap()
            }
            artworkUri != null -> ArtworkManager.saveCustomArtworkFromUri(context, songIds, artworkUri)
            else -> emptyMap()
        }

        ArtworkManager.invalidateArtworkCaches(
            context = context,
            songIds = songIds,
            albumIds = existingEntities.map { it.albumId }
        )

        val sharedArtBytes = savedArtworkPaths.values.firstOrNull()?.let { path ->
            runCatching { File(path).takeIf { it.exists() }?.readBytes() }.getOrNull()
        }

        val updatedOverrides = songIds.map { id ->
            val prev = existingOverrides[id]
            val entity = entitiesById[id]
            val isSingle = songIds.size == 1
            val newArtPath = when {
                clearArtwork -> null
                savedArtworkPaths.containsKey(id) -> savedArtworkPaths[id]
                else -> prev?.customArtworkPath
            }
            val resolvedTitle = if (isSingle && !title.isNullOrBlank()) title.trim() else prev?.title
            val resolvedArtist = artist?.trim()?.takeIf { it.isNotEmpty() } ?: prev?.artist
            val resolvedAlbum = album?.trim()?.takeIf { it.isNotEmpty() } ?: prev?.album
            val resolvedGenre = when {
                genre == null -> prev?.genre
                isSingle -> genre.trim() // allows "" to clear
                genre.isNotBlank() -> genre.trim()
                else -> prev?.genre
            }
            val resolvedYear = when {
                year == null -> prev?.year
                isSingle -> year // allows 0 to clear
                year > 0 -> year
                else -> prev?.year
            }
            val resolvedTrack = when {
                !isSingle -> prev?.trackNumber
                trackNumber == null -> prev?.trackNumber
                else -> trackNumber // allows 0 to clear
            }

            if (entity != null) {
                val finalTitle = resolvedTitle?.takeIf { it.isNotBlank() } ?: entity.title
                val finalArtist = resolvedArtist?.takeIf { it.isNotBlank() } ?: entity.artist
                val finalAlbum = resolvedAlbum?.takeIf { it.isNotBlank() } ?: entity.album
                val finalGenre = resolvedGenre ?: entity.genre
                val finalYear = resolvedYear ?: entity.year
                val finalTrack = resolvedTrack ?: entity.trackNumber
                val finalModified = maxOf(entity.dateModifiedSec + 1L, nowSec)

                dao.updateSongTags(
                    songId = id,
                    title = finalTitle,
                    artist = finalArtist,
                    album = finalAlbum,
                    genre = finalGenre,
                    year = finalYear,
                    trackNumber = finalTrack,
                    dateModifiedSec = finalModified
                )

                val resolvedTrackKey = entity.trackKey.ifBlank {
                    computeTrackKey(entity.filePath, entity.contentUri, entity.id)
                }
                if (clearArtwork) {
                    PerTrackArtworkCache.deleteTrackArtwork(context, resolvedTrackKey)
                    dao.markTrackExtractionState(
                        songId = id,
                        trackKey = resolvedTrackKey,
                        hasArtwork = false,
                        artworkExtracted = true,
                        extractedAt = nowMs
                    )
                } else if (savedArtworkPaths.containsKey(id) && sharedArtBytes != null && sharedArtBytes.isNotEmpty()) {
                    val wroteCustom = PerTrackArtworkCache.writeCustomArtworkForTrack(
                        context = context,
                        trackKey = resolvedTrackKey,
                        imageBytes = sharedArtBytes
                    )
                    dao.markTrackExtractionState(
                        songId = id,
                        trackKey = resolvedTrackKey,
                        hasArtwork = wroteCustom,
                        artworkExtracted = true,
                        extractedAt = nowMs
                    )
                }

                val tagRequest = AudioTagWriter.TagWriteRequest(
                    title = if (isSingle && !title.isNullOrBlank()) finalTitle else null,
                    artist = artist?.takeIf { it.isNotBlank() }?.let { finalArtist },
                    album = album?.takeIf { it.isNotBlank() }?.let { finalAlbum },
                    genre = resolvedGenre,
                    year = resolvedYear,
                    trackNumber = resolvedTrack,
                    artworkJpegBytes = if (savedArtworkPaths.containsKey(id)) sharedArtBytes else null,
                    removeArtwork = clearArtwork
                )
                AudioTagWriter.writeTagsBestEffort(
                    context = context,
                    filePath = entity.filePath,
                    contentUri = entity.contentUri,
                    mimeType = entity.mimeType,
                    request = tagRequest
                )
                if (entity.filePath.isNotBlank() && File(entity.filePath).exists()) {
                    runCatching {
                        MediaScannerConnection.scanFile(context, arrayOf(entity.filePath), null, null)
                    }
                }
            }

            TrackTagOverrideEntity(
                songId = id,
                title = resolvedTitle,
                artist = resolvedArtist,
                album = resolvedAlbum,
                genre = resolvedGenre,
                year = resolvedYear,
                trackNumber = resolvedTrack,
                customArtworkPath = newArtPath,
                artworkCleared = clearArtwork || (prev?.artworkCleared == true && artworkUri == null && newArtPath == null),
                updatedAtMs = nowMs
            )
        }
        dao.upsertTagOverrides(updatedOverrides)
        val overrideById = updatedOverrides.associateBy { it.songId }
        dao.getSongsByIds(songIds).map { applyOverride(it, overrideById[it.id]) }
    }

    suspend fun renameSongFile(song: Song, rawNewBaseName: String): RenameTrackResult =
        withContext(Dispatchers.IO) {
            val sanitizedBase = rawNewBaseName
                .trim()
                .replace(Regex("[/\\\\:*?\"<>|\\u0000-\\u001F]"), "_")
                .trim('.', ' ')
            if (sanitizedBase.isBlank()) {
                return@withContext RenameTrackResult.Failure("File name cannot be empty")
            }

            val currentDisplayName = resolveSongFileName(song)
            val ext = currentDisplayName.substringAfterLast('.', "").takeIf {
                it.isNotEmpty() && currentDisplayName.contains('.')
            } ?: extensionFromMimeType(song.mimeType)
            val newFullName = if (ext.isNotEmpty()) "$sanitizedBase.$ext" else sanitizedBase

            if (newFullName == currentDisplayName) {
                return@withContext RenameTrackResult.Renamed(song)
            }

            val nowSec = System.currentTimeMillis() / 1000L
            val existingOverride = dao.getTagOverridesByIds(listOf(song.id)).firstOrNull()

            // 1. Direct File rename when path exists and parent directory is writable
            if (song.filePath.isNotBlank()) {
                val oldFile = File(song.filePath)
                if (oldFile.exists()) {
                    val targetFile = File(oldFile.parentFile, newFullName)
                    if (targetFile.exists()) {
                        return@withContext RenameTrackResult.Failure("A file named \"$newFullName\" already exists")
                    }
                    if (oldFile.parentFile?.canWrite() == true && oldFile.renameTo(targetFile)) {
                        runCatching {
                            MediaScannerConnection.scanFile(
                                context,
                                arrayOf(oldFile.absolutePath, targetFile.absolutePath),
                                null,
                                null
                            )
                        }
                        val folderPath = targetFile.parentFile?.absolutePath ?: song.folderPath
                        val folderName = targetFile.parentFile?.name?.ifBlank { song.folderName } ?: song.folderName
                        dao.updateSongFileLocation(
                            songId = song.id,
                            filePath = targetFile.absolutePath,
                            contentUri = song.contentUri,
                            folderPath = folderPath,
                            folderName = folderName,
                            dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                        )
                        val fresh = dao.getSongById(song.id)
                        return@withContext RenameTrackResult.Renamed(
                            if (fresh != null) applyOverride(fresh, existingOverride) else song.copy(
                                filePath = targetFile.absolutePath,
                                folderPath = folderPath,
                                folderName = folderName,
                                dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                            )
                        )
                    }
                }
            }

            val parsedUri = runCatching { Uri.parse(song.contentUri) }.getOrNull()
                ?: return@withContext RenameTrackResult.Failure("Track file URI is unavailable")

            // 2. SAF Document URI rename
            if (song.id < 0L && parsedUri.scheme == "content" && parsedUri.authority != MediaStore.AUTHORITY) {
                val renamedUri = runCatching {
                    DocumentsContract.renameDocument(context.contentResolver, parsedUri, newFullName)
                }.getOrNull()
                if (renamedUri != null) {
                    val newUriStr = renamedUri.toString()
                    dao.updateSongFileLocation(
                        songId = song.id,
                        filePath = song.filePath,
                        contentUri = newUriStr,
                        folderPath = song.folderPath,
                        folderName = song.folderName,
                        dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                    )
                    val fresh = dao.getSongById(song.id)
                    return@withContext RenameTrackResult.Renamed(
                        if (fresh != null) applyOverride(fresh, existingOverride) else song.copy(
                            contentUri = newUriStr,
                            dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                        )
                    )
                }
                return@withContext RenameTrackResult.Failure("Unable to rename document in selected folder")
            }

            // 3. MediaStore DISPLAY_NAME rename (Android 10+ scoped storage)
            if (parsedUri.scheme == "content") {
                try {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, newFullName)
                    }
                    val updatedRows = context.contentResolver.update(parsedUri, values, null, null)
                    if (updatedRows > 0) {
                        val newPath = if (song.filePath.isNotBlank()) {
                            File(song.filePath).parentFile?.let { File(it, newFullName).absolutePath } ?: song.filePath
                        } else song.filePath
                        dao.updateSongFileLocation(
                            songId = song.id,
                            filePath = newPath,
                            contentUri = song.contentUri,
                            folderPath = song.folderPath,
                            folderName = song.folderName,
                            dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                        )
                        val fresh = dao.getSongById(song.id)
                        return@withContext RenameTrackResult.Renamed(
                            if (fresh != null) applyOverride(fresh, existingOverride) else song.copy(
                                filePath = newPath,
                                dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                            )
                        )
                    }
                    return@withContext RenameTrackResult.Failure("System declined file rename")
                } catch (e: SecurityException) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                        (e is RecoverableSecurityException || Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                    ) {
                        return@withContext RenameTrackResult.NeedsWritePermission(
                            song = song,
                            newBaseName = sanitizedBase,
                            mediaUri = parsedUri
                        )
                    }
                    return@withContext RenameTrackResult.Failure("Storage permission denied")
                } catch (t: Throwable) {
                    return@withContext RenameTrackResult.Failure(t.message ?: "Rename failed")
                }
            }

            RenameTrackResult.Failure("Unsupported track file location")
        }

    private fun resolveSongFileName(song: Song): String {
        if (song.filePath.isNotBlank()) {
            val name = File(song.filePath).name
            if (name.isNotBlank()) return name
        }
        if (song.contentUri.isNotBlank()) {
            val uriName = runCatching {
                context.contentResolver.query(
                    Uri.parse(song.contentUri),
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull()
            if (!uriName.isNullOrBlank()) return uriName
        }
        return song.title
    }

    private fun extensionFromMimeType(mimeType: String): String {
        return when {
            mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) -> "mp3"
            mimeType.contains("flac", ignoreCase = true) -> "flac"
            mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) ->
                if (mimeType.startsWith("video/", ignoreCase = true)) "mp4" else "m4a"
            mimeType.contains("aac", ignoreCase = true) -> "aac"
            mimeType.contains("ogg", ignoreCase = true) -> "ogg"
            mimeType.contains("opus", ignoreCase = true) -> "opus"
            mimeType.contains("wav", ignoreCase = true) -> "wav"
            mimeType.contains("matroska", ignoreCase = true) || mimeType.contains("mkv", ignoreCase = true) -> "mkv"
            mimeType.contains("webm", ignoreCase = true) -> "webm"
            mimeType.contains("quicktime", ignoreCase = true) -> "mov"
            mimeType.contains("3gpp", ignoreCase = true) -> "3gp"
            mimeType.contains("x-msvideo", ignoreCase = true) || mimeType.contains("avi", ignoreCase = true) -> "avi"
            else -> ""
        }
    }

    sealed interface FolderTransferTarget {
        data class MediaFolder(val folderPath: String, val displayName: String) : FolderTransferTarget
        data class SafTree(val treeUri: String, val displayName: String) : FolderTransferTarget
    }

    sealed interface TransferResult {
        data class Transferred(
            val succeeded: Int,
            val failed: Int,
            val moved: Boolean,
            val destinationLabel: String,
            val updatedSongs: List<Song>
        ) : TransferResult

        data class Failure(val message: String) : TransferResult
    }

    suspend fun copyOrMoveSongsToFolder(
        songs: List<Song>,
        target: FolderTransferTarget,
        move: Boolean,
        subfolderName: String? = null
    ): TransferResult = withContext(Dispatchers.IO) {
        if (songs.isEmpty()) return@withContext TransferResult.Failure("No tracks selected")

        val cleanSubfolder = subfolderName
            ?.trim()
            ?.replace(Regex("[/\\\\:*?\"<>|\\u0000-\\u001F]"), "_")
            ?.trim('.', ' ')
            ?.takeIf { it.isNotEmpty() }

        val destLabel = buildString {
            append(
                when (target) {
                    is FolderTransferTarget.MediaFolder -> target.displayName.ifBlank { File(target.folderPath).name }
                    is FolderTransferTarget.SafTree -> target.displayName
                }
            )
            if (cleanSubfolder != null) {
                append("/").append(cleanSubfolder)
            }
        }

        val nowSec = System.currentTimeMillis() / 1000L
        val updatedSongs = mutableListOf<Song>()
        var succeeded = 0
        var failed = 0

        for (song in songs) {
            val rawName = resolveSongFileName(song)
            val ext = rawName.substringAfterLast('.', "").takeIf { it.isNotEmpty() && rawName.contains('.') }
                ?: extensionFromMimeType(song.mimeType)
            val baseName = if (rawName.contains('.')) rawName.substringBeforeLast('.') else rawName
            val sanitizedBase = baseName
                .trim()
                .replace(Regex("[/\\\\:*?\"<>|\\u0000-\\u001F]"), "_")
                .ifBlank { "track_${song.id}" }

            val mime = song.mimeType.ifBlank { "audio/mpeg" }
            val resultSong: Song? = when (target) {
                is FolderTransferTarget.MediaFolder -> transferToMediaFolder(
                    song = song,
                    baseFolderPath = target.folderPath,
                    subfolder = cleanSubfolder,
                    sanitizedBase = sanitizedBase,
                    ext = ext,
                    mime = mime,
                    move = move,
                    nowSec = nowSec
                )
                is FolderTransferTarget.SafTree -> transferToSafTree(
                    song = song,
                    treeUriStr = target.treeUri,
                    subfolder = cleanSubfolder,
                    sanitizedBase = sanitizedBase,
                    ext = ext,
                    mime = mime,
                    move = move,
                    nowSec = nowSec
                )
            }

            if (resultSong != null) {
                succeeded++
                updatedSongs.add(resultSong)
            } else {
                failed++
            }
        }

        if (succeeded == 0) {
            TransferResult.Failure(
                if (move) "Unable to move selected files to $destLabel"
                else "Unable to copy selected files to $destLabel"
            )
        } else {
            TransferResult.Transferred(
                succeeded = succeeded,
                failed = failed,
                moved = move,
                destinationLabel = destLabel,
                updatedSongs = updatedSongs
            )
        }
    }

    private fun resolveUniqueFile(dir: File, base: String, ext: String): File {
        val candidateName = if (ext.isNotEmpty()) "$base.$ext" else base
        var candidate = File(dir, candidateName)
        var counter = 1
        while (candidate.exists() && counter < 999) {
            val nextName = if (ext.isNotEmpty()) "$base ($counter).$ext" else "$base ($counter)"
            candidate = File(dir, nextName)
            counter++
        }
        return candidate
    }

    private fun openSongInputStream(song: Song) = runCatching {
        if (song.filePath.isNotBlank()) {
            val f = File(song.filePath)
            if (f.exists() && f.canRead()) {
                return@runCatching f.inputStream()
            }
        }
        if (song.contentUri.isNotBlank()) {
            context.contentResolver.openInputStream(Uri.parse(song.contentUri))
        } else null
    }.getOrNull()

    private fun deleteSourceFileAfterMove(song: Song) {
        var deleted = false
        if (song.filePath.isNotBlank()) {
            val f = File(song.filePath)
            if (f.exists()) {
                deleted = runCatching { f.delete() }.getOrDefault(false)
                if (deleted) {
                    runCatching {
                        MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), null, null)
                    }
                }
            }
        }
        if (!deleted && song.contentUri.isNotBlank()) {
            runCatching {
                val uri = Uri.parse(song.contentUri)
                if (song.id < 0L && uri.authority != MediaStore.AUTHORITY) {
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                } else {
                    context.contentResolver.delete(uri, null, null)
                }
            }
        }
    }

    private suspend fun transferToMediaFolder(
        song: Song,
        baseFolderPath: String,
        subfolder: String?,
        sanitizedBase: String,
        ext: String,
        mime: String,
        move: Boolean,
        nowSec: Long
    ): Song? {
        val targetDir = if (subfolder != null) File(baseFolderPath, subfolder) else File(baseFolderPath)
        val existingOverride = if (move && song.id > 0L) dao.getTagOverridesByIds(listOf(song.id)).firstOrNull() else null

        // 1. Direct filesystem transfer when writable
        if (runCatching { if (!targetDir.exists()) targetDir.mkdirs(); targetDir.exists() && targetDir.canWrite() }.getOrDefault(false)) {
            val destFile = resolveUniqueFile(targetDir, sanitizedBase, ext)
            val copiedOk = runCatching {
                openSongInputStream(song)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, 32 * 1024)
                    }
                    true
                } ?: false
            }.getOrDefault(false) && destFile.exists() && destFile.length() > 0L

            if (copiedOk) {
                if (move) {
                    deleteSourceFileAfterMove(song)
                    if (song.id > 0L) {
                        dao.updateSongFileLocation(
                            songId = song.id,
                            filePath = destFile.absolutePath,
                            contentUri = Uri.fromFile(destFile).toString(),
                            folderPath = targetDir.absolutePath,
                            folderName = targetDir.name.ifBlank { song.folderName },
                            dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                        )
                    }
                }
                runCatching {
                    MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf(mime), null)
                }
                val fresh = if (move && song.id > 0L) dao.getSongById(song.id) else null
                return if (fresh != null) {
                    applyOverride(fresh, existingOverride)
                } else {
                    song.copy(
                        filePath = destFile.absolutePath,
                        contentUri = Uri.fromFile(destFile).toString(),
                        folderPath = targetDir.absolutePath,
                        folderName = targetDir.name.ifBlank { song.folderName },
                        dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                    )
                }
            } else {
                runCatching { destFile.delete() }
            }
        }

        // 2. Scoped Storage MediaStore RELATIVE_PATH transfer (Android 10+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val extRoot = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
            val rawRel = targetDir.absolutePath.removePrefix(extRoot).trim('/')
            val isVideo = mime.startsWith("video/", ignoreCase = true)
            val fallbackRel = if (isVideo) "${Environment.DIRECTORY_MOVIES}/Mika" else "${Environment.DIRECTORY_MUSIC}/Mika"
            val relativePath = (if (rawRel.isNotBlank() && !rawRel.startsWith("/")) rawRel else fallbackRel).trimEnd('/') + "/"
            val uniqueDisplayName = if (ext.isNotEmpty()) "$sanitizedBase.${ext}" else sanitizedBase
            val collectionUri = if (isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueDisplayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = runCatching { resolver.insert(collectionUri, values) }.getOrNull()
            if (insertedUri != null) {
                val writtenOk = runCatching {
                    val input = openSongInputStream(song) ?: return@runCatching false
                    input.use { inp ->
                        resolver.openOutputStream(insertedUri)?.use { out ->
                            inp.copyTo(out, bufferSize = 32 * 1024)
                        } ?: return@runCatching false
                    }
                    true
                }.getOrDefault(false)

                if (writtenOk) {
                    val publishValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    runCatching { resolver.update(insertedUri, publishValues, null, null) }
                    if (move) {
                        deleteSourceFileAfterMove(song)
                        if (song.id > 0L) {
                            dao.updateSongFileLocation(
                                songId = song.id,
                                filePath = targetDir.absolutePath + "/" + uniqueDisplayName,
                                contentUri = insertedUri.toString(),
                                folderPath = targetDir.absolutePath,
                                folderName = targetDir.name.ifBlank { song.folderName },
                                dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                            )
                        }
                    }
                    val fresh = if (move && song.id > 0L) dao.getSongById(song.id) else null
                    return if (fresh != null) {
                        applyOverride(fresh, existingOverride)
                    } else {
                        song.copy(
                            filePath = targetDir.absolutePath + "/" + uniqueDisplayName,
                            contentUri = insertedUri.toString(),
                            folderPath = targetDir.absolutePath,
                            folderName = targetDir.name.ifBlank { song.folderName },
                            dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                        )
                    }
                } else {
                    runCatching { resolver.delete(insertedUri, null, null) }
                }
            }
        }

        return null
    }

    private suspend fun transferToSafTree(
        song: Song,
        treeUriStr: String,
        subfolder: String?,
        sanitizedBase: String,
        ext: String,
        mime: String,
        move: Boolean,
        nowSec: Long
    ): Song? {
        val treeUri = runCatching { Uri.parse(treeUriStr) }.getOrNull() ?: return null
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        val destDirDoc = if (subfolder != null) {
            rootDoc.findFile(subfolder)?.takeIf { it.isDirectory } ?: rootDoc.createDirectory(subfolder)
        } else {
            rootDoc
        } ?: return null

        var candidateName = if (ext.isNotEmpty()) "$sanitizedBase.$ext" else sanitizedBase
        var counter = 1
        while (destDirDoc.findFile(candidateName) != null && counter < 999) {
            candidateName = if (ext.isNotEmpty()) "$sanitizedBase ($counter).$ext" else "$sanitizedBase ($counter)"
            counter++
        }

        val destDoc = destDirDoc.createFile(mime, candidateName) ?: return null
        val writtenOk = runCatching {
            val input = openSongInputStream(song) ?: return@runCatching false
            input.use { inp ->
                context.contentResolver.openOutputStream(destDoc.uri)?.use { out ->
                    inp.copyTo(out, bufferSize = 32 * 1024)
                } ?: return@runCatching false
            }
            true
        }.getOrDefault(false)

        if (!writtenOk) {
            runCatching { destDoc.delete() }
            return null
        }

        val existingOverride = if (move && song.id > 0L) dao.getTagOverridesByIds(listOf(song.id)).firstOrNull() else null
        val folderName = destDirDoc.name ?: rootDoc.name ?: song.folderName
        val virtualFolderPath = "/Added Folders/$folderName"
        if (move) {
            deleteSourceFileAfterMove(song)
            if (song.id > 0L) {
                dao.updateSongFileLocation(
                    songId = song.id,
                    filePath = song.filePath,
                    contentUri = destDoc.uri.toString(),
                    folderPath = virtualFolderPath,
                    folderName = folderName,
                    dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                )
            }
        }
        val fresh = if (move && song.id > 0L) dao.getSongById(song.id) else null
        return if (fresh != null) {
            applyOverride(fresh, existingOverride)
        } else {
            song.copy(
                contentUri = destDoc.uri.toString(),
                folderPath = virtualFolderPath,
                folderName = folderName,
                dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
            )
        }
    }

    suspend fun setFavorite(songId: Long, isFavorite: Boolean) {
        dao.setFavorite(songId, isFavorite)
    }

    suspend fun toggleFavorite(songId: Long) {
        val song = dao.getSongById(songId) ?: return
        dao.setFavorite(songId, !song.isFavorite)
    }

    suspend fun setFavoritesBulk(songIds: List<Long>, isFavorite: Boolean) {
        if (songIds.isNotEmpty()) {
            dao.setFavoritesBulk(songIds, isFavorite)
        }
    }

    suspend fun setHidden(songId: Long, isHidden: Boolean) {
        dao.setHidden(songId, isHidden)
    }

    suspend fun setHiddenBulk(songIds: List<Long>, isHidden: Boolean) {
        if (songIds.isNotEmpty()) {
            dao.setHiddenBulk(songIds, isHidden)
        }
    }

    suspend fun setSongMood(songId: Long, mood: String) {
        dao.setSongMood(songId, mood.trim())
    }

    suspend fun setSongRating(songId: Long, rating: Int) {
        dao.setSongRating(songId, rating.coerceIn(0, 5))
    }

    suspend fun setSongMoodBulk(songIds: List<Long>, mood: String) {
        if (songIds.isNotEmpty()) {
            dao.setSongMoodBulk(songIds, mood.trim())
        }
    }

    suspend fun setSongRatingBulk(songIds: List<Long>, rating: Int) {
        if (songIds.isNotEmpty()) {
            dao.setSongRatingBulk(songIds, rating.coerceIn(0, 5))
        }
    }

    data class DuplicateTrackGroup(
        val signature: String,
        val displayName: String,
        val songs: List<Song>,
        val reclaimableBytes: Long
    )

    suspend fun findDuplicateGroups(): List<DuplicateTrackGroup> {
        val overrides = dao.getAllTagOverridesOnce().associateBy { it.songId }
        val activeSongs = dao.getAllSongsOnce()
            .filter { !it.isTrashed }
            .map { applyOverride(it, overrides[it.id]) }

        return activeSongs
            .groupBy { song ->
                val durBucket = song.durationMs / 1000L
                if (song.sizeBytes > 0L) {
                    "sz_${song.sizeBytes}_$durBucket"
                } else {
                    "nm_${song.title.trim().lowercase()}_${song.artist.trim().lowercase()}_$durBucket"
                }
            }
            .filter { (_, group) -> group.size >= 2 }
            .map { (sig, group) ->
                val sorted = group.sortedWith(
                    compareByDescending<Song> { it.playCount }
                        .thenByDescending { it.isFavorite }
                        .thenBy { it.dateAddedSec }
                )
                val reclaimable = sorted.drop(1).sumOf { it.sizeBytes.coerceAtLeast(0L) }
                DuplicateTrackGroup(
                    signature = sig,
                    displayName = "${sorted.first().title} • ${sorted.first().artist}",
                    songs = sorted,
                    reclaimableBytes = reclaimable
                )
            }
            .sortedByDescending { it.reclaimableBytes }
    }

    suspend fun recordSongPlayed(songId: Long) {
        val now = System.currentTimeMillis()
        dao.incrementPlayStats(songId, now)
        dao.insertPlayHistory(PlayHistoryEntity(songId = songId, playedAt = now))
    }

    suspend fun createPlaylist(name: String, initialSongIds: List<Long> = emptyList()): Long {
        val trimmed = name.trim().ifBlank { "Untitled Playlist" }
        val playlistId = dao.insertPlaylist(PlaylistEntity(name = trimmed))
        if (initialSongIds.isNotEmpty()) {
            val refs = initialSongIds.mapIndexed { idx, songId ->
                PlaylistSongCrossRef(playlistId = playlistId, songId = songId, sortOrder = idx)
            }
            dao.insertPlaylistSongs(refs)
        }
        return playlistId
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun markPlaylistPlayed(playlistId: Long) {
        dao.markPlaylistPlayed(playlistId, System.currentTimeMillis())
    }

    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        if (songIds.isEmpty()) return
        val existingRefs = dao.getPlaylistSongRefsOnce(playlistId)
        val existingIds = existingRefs.map { it.songId }.toSet()
        var nextOrder = (existingRefs.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val toAdd = songIds.distinct().filter { it !in existingIds }.map { songId ->
            PlaylistSongCrossRef(playlistId = playlistId, songId = songId, sortOrder = nextOrder++)
        }
        if (toAdd.isNotEmpty()) {
            dao.insertPlaylistSongs(toAdd)
        }
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        dao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun reorderPlaylistSongs(playlistId: Long, orderedSongIds: List<Long>) {
        dao.replacePlaylistOrder(playlistId, orderedSongIds)
    }

    suspend fun saveSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            dao.upsertSearchHistory(SearchHistoryEntity(clean, System.currentTimeMillis()))
        }
    }

    suspend fun removeSearchQuery(query: String) {
        dao.deleteSearchHistoryItem(query)
    }

    suspend fun clearSearchHistory() {
        dao.clearSearchHistory()
    }

    suspend fun loadLyrics(song: Song): LyricsData? {
        val lyrics = LyricsParser.loadLyrics(context, song)
        if (lyrics != null && !song.hasLyrics) {
            dao.setHasLyrics(song.id, true)
        }
        return lyrics
    }

    suspend fun saveCustomLyrics(songId: Long, rawText: String): LyricsData? {
        val saved = LyricsParser.saveCustomLyrics(context, songId, rawText)
        dao.setHasLyrics(songId, saved != null)
        return saved
    }

    suspend fun clearCustomLyrics(song: Song): LyricsData? {
        LyricsParser.deleteCustomLyrics(context, song.id)
        val fallback = LyricsParser.loadLyrics(context, song)
        dao.setHasLyrics(song.id, fallback != null)
        return fallback
    }

    suspend fun createLocalBackup() =
        dev.sagor.mika.data.backup.BackupManager.createInternalBackup(context, dao, settingsDataStore)

    suspend fun exportBackupToUri(uri: Uri) =
        dev.sagor.mika.data.backup.BackupManager.exportToUri(context, uri, dao, settingsDataStore)

    suspend fun parseLocalBackupFile(file: File) =
        dev.sagor.mika.data.backup.BackupManager.parseFromFile(file)

    suspend fun parseBackupUri(uri: Uri) =
        dev.sagor.mika.data.backup.BackupManager.parseFromUri(context, uri)

    suspend fun listLocalBackups() =
        dev.sagor.mika.data.backup.BackupManager.listLocalBackups(context)

    suspend fun restoreBackupPayload(payload: dev.sagor.mika.data.backup.MikaBackupPayload) =
        dev.sagor.mika.data.backup.BackupManager.restorePayload(context, payload, dao, settingsDataStore)

    suspend fun runScheduledAutoBackupIfDue() =
        dev.sagor.mika.data.backup.BackupManager.runScheduledAutoBackupIfDue(context, dao, settingsDataStore)

    suspend fun savePlaybackQueue(songIds: List<Long>) {
        dao.saveQueue(songIds)
    }

    suspend fun loadSavedQueue(): List<Song> {
        val saved = dao.getSavedQueue()
        if (saved.isEmpty()) return emptyList()
        val ids = saved.map { it.songId }
        val songsById = dao.getSongsByIds(ids).associateBy { it.id }
        val overrides = dao.getTagOverridesByIds(ids).associateBy { it.songId }
        return ids.mapNotNull { id ->
            songsById[id]?.let { applyOverride(it, overrides[id]) }
        }
    }

    suspend fun getPlaybackSnapshot(): PersistedPlaybackSnapshot =
        settingsDataStore.getPlaybackSnapshot()

    suspend fun savePlaybackSnapshot(
        songId: Long,
        positionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode
    ) {
        settingsDataStore.savePlaybackState(songId, positionMs, shuffle, repeatMode)
    }

    suspend fun saveSongPlaybackPosition(songId: Long, positionMs: Long) {
        dao.updatePlaybackPosition(songId, positionMs.coerceAtLeast(0L))
    }

    suspend fun getSongPlaybackPosition(songId: Long): Long {
        return dao.getPlaybackPosition(songId) ?: 0L
    }

    suspend fun getVideoPlaybackPosition(contentUri: String): Long {
        return runCatching { dao.getVideoByUri(contentUri)?.lastPositionMs ?: 0L }.getOrDefault(0L)
    }

    suspend fun saveVideoPlaybackProgress(
        contentUri: String,
        positionMs: Long,
        playedAtMs: Long = System.currentTimeMillis()
    ) {
        if (contentUri.isBlank()) return
        runCatching {
            dao.updateVideoPlaybackProgress(
                contentUri = contentUri,
                positionMs = positionMs.coerceAtLeast(0L),
                playedAt = playedAtMs.coerceAtLeast(0L)
            )
        }
    }

    suspend fun clearArtworkCache(): Long {
        val freed = ArtworkManager.clearCache(context)
        dao.resetArtworkExtractionFlags()
        return freed
    }

    fun getArtworkCacheSizeBytes(): Long = ArtworkManager.getCacheSizeBytes(context)

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    suspend fun clearAllAppCaches(): Long {
        var freed = ArtworkManager.clearCache(context)
        dao.resetArtworkExtractionFlags()
        freed += WaveformExtractor.clearCache(context)
        freed += VideoScanner.clearCache(context)
        freed += MikaPersistentCache.clearAll(context)
        val coilDiskCache = runCatching { context.applicationContext.imageLoader.diskCache }.getOrNull()
        if (coilDiskCache != null) {
            val diskSizeBefore = runCatching { coilDiskCache.size }.getOrDefault(0L)
            runCatching { coilDiskCache.clear() }
            freed += diskSizeBefore
        }
        listOf("coil_image_cache", "track_artwork_cache", "waveform_cache", "video_thumbs").forEach { name ->
            val legacyDir = File(context.cacheDir, name)
            if (legacyDir.exists()) {
                freed += legacyDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                legacyDir.deleteRecursively()
            }
        }
        return freed
    }

    fun getTotalCacheSizeBytes(): Long {
        return MikaPersistentCache.calculateTotalSizeBytes(context) +
            PerTrackArtworkCache.getCacheSizeBytes(context)
    }

    suspend fun clearPlaybackHistory() {
        dao.clearPlayHistory()
        dao.clearAllSongPlayStats()
    }

    suspend fun resetAllSettings() {
        settingsDataStore.resetAllSettings()
    }

    suspend fun clearAllAppData() {
        dao.clearAllUserData()
        dao.clearAllVideos()
        settingsDataStore.resetAllSettings()
        clearAllAppCaches()
        File(context.filesDir, "custom_artwork").deleteRecursively()
        File(context.filesDir, "lyrics").deleteRecursively()
        File(context.filesDir, "custom_lyrics").deleteRecursively()
    }

    suspend fun moveSongsToTrash(songIds: List<Long>) {
        if (songIds.isEmpty()) return
        dao.moveSongsToTrash(songIds, System.currentTimeMillis())
    }

    suspend fun restoreSongsFromTrash(songIds: List<Long>) {
        if (songIds.isEmpty()) return
        dao.restoreSongsFromTrash(songIds)
    }

    suspend fun permanentlyDeleteSongs(songs: List<Song>, attemptDeviceFileDelete: Boolean = true) {
        if (songs.isEmpty()) return
        if (attemptDeviceFileDelete) {
            songs.forEach { song ->
                runCatching {
                    val uri = Uri.parse(song.contentUri)
                    val deletedViaResolver = context.contentResolver.delete(uri, null, null)
                    if (deletedViaResolver <= 0 && song.filePath.isNotBlank()) {
                        val file = File(song.filePath)
                        if (file.exists()) {
                            file.delete()
                        }
                    }
                }.onFailure {
                    if (song.filePath.isNotBlank()) {
                        runCatching {
                            val file = File(song.filePath)
                            if (file.exists()) file.delete()
                        }
                    }
                }
            }
        }
        dao.deleteSongsPermanently(songs.map { it.id })
        dao.deleteTagOverrides(songs.map { it.id })
        ArtworkManager.clearCustomArtworkForSongs(context, songs.map { it.id })
        songs.forEach { song ->
            PerTrackArtworkCache.deleteTrackArtwork(
                context = context,
                trackKey = song.trackKey,
                filePath = song.filePath,
                contentUri = song.contentUri,
                songId = song.id
            )
        }
    }
}
