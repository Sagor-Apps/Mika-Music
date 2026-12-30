package dev.sagor.mika.data.repository

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import coil.imageLoader
import dev.sagor.mika.cache.CacheStorage
import dev.sagor.mika.cache.MikaPersistentCache
import dev.sagor.mika.cache.PerTrackArtworkCache
import dev.sagor.mika.cache.TrackCacheExtractionManager
import dev.sagor.mika.data.db.MikaDao
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.data.db.PlaylistEntity
import dev.sagor.mika.data.db.PlaylistSongCrossRef
import dev.sagor.mika.data.db.SearchHistoryEntity
import dev.sagor.mika.data.db.SmartPlaylistEntity
import dev.sagor.mika.data.db.SmartPlaylistQueryBuilder
import dev.sagor.mika.data.db.SongEntity
import dev.sagor.mika.data.db.SongStatsEntity
import dev.sagor.mika.data.db.SongTextFtsEntity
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
import dev.sagor.mika.model.CacheBreakdown
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.LyricsData
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartPlaylistPreview
import dev.sagor.mika.model.SmartPlaylistWithSongs
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.computeTrackKey
import dev.sagor.mika.model.toLibrarySong
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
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
                    a.lastPlayedAt != b.lastPlayedAt ||
                    a.customAccentArgb != b.customAccentArgb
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
        overridesByIdFlow,
        dao.observeAllVideos()
    ) { playlists, refs, songs, overrides, videos ->
        val songMap = HashMap<Long, Song>(songs.size + videos.size)
        videos.forEach { videoEntity ->
            val mapped = videoEntity.toDomain().toLibrarySong()
            songMap[mapped.id] = mapped
        }
        songs.forEach { entity ->
            songMap[entity.id] = applyOverride(entity, overrides[entity.id])
        }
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
                songs = orderedSongs,
                updatedAt = if (pl.updatedAt > 0L) pl.updatedAt else pl.createdAt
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

    val smartPlaylistsFlow: Flow<List<SmartPlaylist>> = dao.observeSmartPlaylists()
        .map { entities -> entities.map { it.toDomain() } }

    @OptIn(ExperimentalCoroutinesApi::class)
    val smartPlaylistsWithSongsFlow: Flow<List<SmartPlaylistWithSongs>> =
        smartPlaylistsFlow.flatMapLatest { smartList ->
            if (smartList.isEmpty()) {
                flowOf(emptyList())
            } else {
                val itemFlows = smartList.map { sp ->
                    observeSmartPlaylistSongs(sp).map { matchedSongs ->
                        SmartPlaylistWithSongs(
                            smartPlaylist = sp,
                            songs = matchedSongs,
                            matchingCount = matchedSongs.size
                        )
                    }
                }
                combine(itemFlows) { arr -> arr.toList() }
            }
        }

    fun observeSmartPlaylistSongs(playlist: SmartPlaylist): Flow<List<Song>> {
        if (!playlist.isAutoUpdate) {
            return allSongsFlow.map { songs ->
                if (playlist.cachedSongIds.isEmpty()) {
                    emptyList()
                } else {
                    val byId = songs.associateBy { it.id }
                    playlist.cachedSongIds.mapNotNull { byId[it] }
                }
            }
        }
        if (playlist.hasActiveRegexRule()) {
            return combine(
                dao.observeAllSongs(),
                overridesByIdFlow,
                playHistoryFlow,
                dao.observeAllPlaylistSongRefs()
            ) { entities, overrides, history, refs ->
                val songs = entities.map { applyOverride(it, overrides[it.id]) }
                val statsById = dao.getAllSongStatsOnce().associateBy { it.songId }
                val playlistCountById = refs.groupBy { it.songId }.mapValues { (_, list) ->
                    list.map { it.playlistId }.distinct().size
                }
                val historyById = history.groupBy({ it.songId }, { it.playedAt })
                SmartPlaylistQueryBuilder.evaluateSongs(
                    allSongs = songs,
                    playlist = playlist,
                    evalContext = SmartPlaylistQueryBuilder.EvaluationContext(
                        statsBySongId = statsById,
                        playlistCountBySongId = playlistCountById,
                        playHistoryBySongId = historyById
                    )
                )
            }
        }
        val query = SmartPlaylistQueryBuilder.buildSongsQuery(playlist)
        return combine(
            dao.observeSongsByRawQuery(query),
            overridesByIdFlow
        ) { entities, overrides ->
            val mapped = entities.map { applyOverride(it, overrides[it.id]) }
            if (SmartPlaylistQueryBuilder.needsKotlinPostProcessing(playlist)) {
                val statsById = dao.getAllSongStatsOnce().associateBy { it.songId }
                SmartPlaylistQueryBuilder.applyLimitsAndShuffle(
                    sortedMatchedSongs = mapped,
                    playlist = playlist,
                    evalContext = SmartPlaylistQueryBuilder.EvaluationContext(statsBySongId = statsById)
                )
            } else {
                mapped
            }
        }
    }

    fun observeSmartPlaylistPreview(playlist: SmartPlaylist): Flow<SmartPlaylistPreview> =
        observeSmartPlaylistSongs(playlist).map { songs ->
            SmartPlaylistPreview(
                matchingCount = songs.size,
                totalDurationMs = songs.sumOf { it.durationMs.coerceAtLeast(0L) },
                previewSongs = songs
            )
        }

    fun observeSmartPlaylistMatchCount(playlist: SmartPlaylist): Flow<Int> {
        if (!playlist.isAutoUpdate ||
            playlist.hasActiveRegexRule() ||
            SmartPlaylistQueryBuilder.needsKotlinPostProcessing(playlist)
        ) {
            return observeSmartPlaylistSongs(playlist).map { it.size }
        }
        val query = SmartPlaylistQueryBuilder.buildCountQuery(playlist)
        return dao.observeCountByRawQuery(query)
    }

    private suspend fun evaluateSmartPlaylistSongsOnce(playlist: SmartPlaylist): List<Song> {
        val overrides = dao.observeAllTagOverrides().first().associateBy { it.songId }
        val statsById = dao.getAllSongStatsOnce().associateBy { it.songId }
        return if (playlist.hasActiveRegexRule()) {
            val songs = dao.observeAllSongs().first().map { applyOverride(it, overrides[it.id]) }
            val refs = dao.getAllPlaylistSongRefsOnce()
            val history = dao.getAllPlayHistoryOnce()
            val playlistCountById = refs.groupBy { it.songId }.mapValues { (_, list) ->
                list.map { it.playlistId }.distinct().size
            }
            val historyById = history.groupBy({ it.songId }, { it.playedAt })
            SmartPlaylistQueryBuilder.evaluateSongs(
                allSongs = songs,
                playlist = playlist,
                evalContext = SmartPlaylistQueryBuilder.EvaluationContext(
                    statsBySongId = statsById,
                    playlistCountBySongId = playlistCountById,
                    playHistoryBySongId = historyById
                )
            )
        } else {
            val mapped = dao.getSongsByRawQueryOnce(SmartPlaylistQueryBuilder.buildSongsQuery(playlist))
                .map { applyOverride(it, overrides[it.id]) }
            if (SmartPlaylistQueryBuilder.needsKotlinPostProcessing(playlist)) {
                SmartPlaylistQueryBuilder.applyLimitsAndShuffle(
                    sortedMatchedSongs = mapped,
                    playlist = playlist,
                    evalContext = SmartPlaylistQueryBuilder.EvaluationContext(statsBySongId = statsById)
                )
            } else {
                mapped
            }
        }
    }

    suspend fun getSmartPlaylistById(id: String): SmartPlaylist? =
        dao.getSmartPlaylistById(id)?.toDomain()

    suspend fun saveSmartPlaylist(playlist: SmartPlaylist) {
        val now = System.currentTimeMillis()
        val base = playlist.copy(
            name = playlist.name.trim().ifBlank { "Smart Playlist" },
            updatedAt = now
        )
        val cleaned = if (!base.isAutoUpdate && base.cachedSongIds.isEmpty()) {
            val frozenIds = evaluateSmartPlaylistSongsOnce(base.copy(isAutoUpdate = true)).map { it.id }
            base.copy(cachedSongIds = frozenIds)
        } else {
            base
        }
        dao.upsertSmartPlaylist(SmartPlaylistEntity.fromDomain(cleaned))
    }

    suspend fun refreshSmartPlaylist(id: String): Int {
        val current = dao.getSmartPlaylistById(id)?.toDomain() ?: return 0
        val matched = evaluateSmartPlaylistSongsOnce(current.copy(isAutoUpdate = true))
        val updated = current.copy(
            cachedSongIds = matched.map { it.id },
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertSmartPlaylist(SmartPlaylistEntity.fromDomain(updated))
        return matched.size
    }

    suspend fun deleteSmartPlaylist(id: String) {
        dao.deleteSmartPlaylist(id)
    }

    suspend fun markSmartPlaylistPlayed(id: String) {
        dao.markSmartPlaylistPlayed(id, System.currentTimeMillis())
    }

    suspend fun normalizeDuplicatePlaylistNamesIfNeeded() {
        if (settingsDataStore.hasNormalizedDuplicatePlaylists()) return
        val seenKeys = HashSet<String>()
        val normalPlaylists = dao.getPlaylistsOnce().sortedBy { it.createdAt }
        for (pl in normalPlaylists) {
            val trimmed = pl.name.trim().ifBlank { "Playlist" }
            val key = trimmed.lowercase(Locale.ROOT)
            if (!seenKeys.add(key) || pl.name != trimmed) {
                val unique = generateUniquePlaylistName(trimmed, seenKeys)
                seenKeys.add(unique.lowercase(Locale.ROOT))
                dao.renamePlaylist(pl.id, unique, pl.updatedAt.takeIf { it > 0L } ?: pl.createdAt)
            }
        }
        val smartPlaylists = dao.getSmartPlaylistsOnce().sortedBy { it.createdAt }
        for (spl in smartPlaylists) {
            val trimmed = spl.name.trim().ifBlank { "Smart Playlist" }
            val key = trimmed.lowercase(Locale.ROOT)
            if (!seenKeys.add(key) || spl.name != trimmed) {
                val unique = generateUniquePlaylistName(trimmed, seenKeys)
                seenKeys.add(unique.lowercase(Locale.ROOT))
                dao.upsertSmartPlaylist(spl.copy(name = unique))
            }
        }
        settingsDataStore.markDuplicatePlaylistsNormalized()
    }

    private fun generateUniquePlaylistName(base: String, takenLowercaseNames: Set<String>): String {
        if (base.lowercase(Locale.ROOT) !in takenLowercaseNames) return base
        var suffix = 2
        while (true) {
            val candidate = "$base ($suffix)"
            if (candidate.lowercase(Locale.ROOT) !in takenLowercaseNames) return candidate
            suffix++
        }
    }

    val searchHistoryFlow: Flow<List<String>> = dao.observeSearchHistory().map { entries ->
        entries.map { it.query }
    }

    val settingsFlow: Flow<AppSettings> = settingsDataStore.settingsFlow
    val equalizerFlow: Flow<EqualizerState> = settingsDataStore.equalizerFlow

    val allVideosFlow: Flow<List<VideoItem>> = dao.observeAllVideos()
        .map { list ->
            list.map { entity ->
                val domain = entity.toDomain()
                val resolvedPath = VideoScanner.resolveFolderPath(
                    context = context,
                    contentUri = domain.contentUri,
                    folderName = domain.folderName
                )
                if (resolvedPath != domain.folderPath) {
                    domain.copy(folderPath = resolvedPath)
                } else {
                    domain
                }
            }
        }

    val isVideoSyncing: StateFlow<Boolean> = VideoLibrarySync.isSyncing

    suspend fun getVideoCount(): Int = dao.getVideoCount()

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
                thumbnailPath = video.thumbnailPath,
                isFavorite = video.isFavorite,
                rating = video.rating,
                mood = video.mood
            )
        )
    }

    suspend fun setVideoFavorite(contentUri: String, isFavorite: Boolean) {
        if (contentUri.isBlank()) return
        dao.setVideoFavorite(contentUri, isFavorite)
    }

    suspend fun setVideosFavoriteBulk(contentUris: List<String>, isFavorite: Boolean) {
        if (contentUris.isEmpty()) return
        contentUris.chunked(500).forEach { dao.setVideosFavoriteBulk(it, isFavorite) }
    }

    suspend fun setVideoMood(contentUri: String, mood: String) {
        if (contentUri.isBlank()) return
        dao.setVideoMood(contentUri, mood)
    }

    suspend fun setVideoRating(contentUri: String, rating: Int) {
        if (contentUri.isBlank()) return
        dao.setVideoRating(contentUri, rating.coerceIn(0, 5))
    }

    suspend fun deleteVideosByUris(uris: Collection<String>) {
        if (uris.isEmpty()) return
        uris.toList().chunked(500).forEach { chunk ->
            dao.deleteVideosByUris(chunk)
        }
    }

    suspend fun scanLibrary(): Int {
        val settings = settingsFlow.first()
        ArtworkManager.groupByAlbumEnabled = settings.groupArtworkByAlbum && !settings.showActualArtworkInLists
        ArtworkManager.artworkCacheEnabled = settings.enableArtworkCache
        ArtworkManager.uniqueArtworkHashEnabled = settings.uniqueArtworkHash
        val hasPerm = MediaScanner.hasAudioPermission(context)
        if (!hasPerm && settings.includedFolderUris.isEmpty()) return 0

        val filterConfig = MediaScanner.AudioFilterConfig(
            excludedFolders = settings.excludedFolders,
            includedFolderUris = settings.includedFolderUris,
            minDurationMs = maxOf(1000L, settings.minDurationSec * 1000L),
            minSizeBytes = settings.minFileSizeKb * 1024L,
            obeyNoMedia = settings.obeyNoMedia,
            extensionBlacklist = if (settings.extensionBlacklistEnabled) settings.extensionBlacklist else emptySet()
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
                    if (rec.mimeType.startsWith("video/", ignoreCase = true)) {
                        VideoScanner.invalidateThumbnail(context, rec.contentUri)
                    }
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
                ArtworkManager.invalidateArtworkCaches(context, deletedIds)
            }
            changedOrNew.forEach { entity ->
                val old = existingById[entity.id]
                if (old != null && (old.dateModifiedSec != entity.dateModifiedSec || old.sizeBytes != entity.sizeBytes)) {
                    if (old.mimeType.startsWith("video/", ignoreCase = true) ||
                        entity.mimeType.startsWith("video/", ignoreCase = true)
                    ) {
                        VideoScanner.invalidateThumbnail(context, old.contentUri)
                    }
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
            if (deletedIds.isNotEmpty()) {
                deletedIds.chunked(500).forEach { chunk ->
                    dao.deleteSongStatsByIds(chunk)
                    dao.deleteSongTextFtsByIds(chunk)
                }
            }
            if (changedOrNew.isNotEmpty()) {
                syncDerivedSongStats(changedOrNew)
            }
        }
        ensureMissingSongStatsBackfilled()
        if (changedOrNew.isNotEmpty() || dao.countTracksNeedingExtraction() > 0) {
            TrackCacheExtractionManager.enqueueBackgroundSync(context)
        }
        return scanned.size
    }

    suspend fun ensureMissingSongStatsBackfilled() = withContext(Dispatchers.IO) {
        val allSongs = dao.getAllSongsOnce()
        if (allSongs.isEmpty()) return@withContext
        val existingStatsById = dao.getAllSongStatsOnce().associateBy { it.songId }
        val missingOrBlankFileName = allSongs.filter { song ->
            val st = existingStatsById[song.id]
            st == null || st.fileName.isBlank()
        }
        if (missingOrBlankFileName.isNotEmpty()) {
            syncDerivedSongStats(missingOrBlankFileName, existingStatsById)
        }
    }

    private suspend fun syncDerivedSongStats(
        songs: List<SongEntity>,
        preloadedExisting: Map<Long, SongStatsEntity>? = null
    ) {
        if (songs.isEmpty()) return
        val existingMap = preloadedExisting ?: dao.getAllSongStatsOnce().associateBy { it.songId }
        val statsToUpsert = ArrayList<SongStatsEntity>(songs.size)
        val ftsToUpsert = ArrayList<SongTextFtsEntity>(songs.size)

        for (s in songs) {
            val existing = existingMap[s.id]
            val resolvedFileName = s.filePath.substringAfterLast('/').substringAfterLast('\\')
                .ifBlank { resolveSongFileName(s.toDomain()) }
            val ext = resolvedFileName.substringAfterLast('.', "")
                .takeIf { it.isNotEmpty() && resolvedFileName.contains('.') }
                ?.lowercase()
                ?: extensionFromMimeType(s.mimeType)
            val baseNameNoExt = if (ext.isNotEmpty() && resolvedFileName.endsWith(".$ext", ignoreCase = true)) {
                resolvedFileName.dropLast(ext.length + 1)
            } else {
                resolvedFileName
            }
            val derivedFormat = existing?.format?.ifBlank { null }
                ?: if (ext.isNotEmpty()) ext.uppercase() else s.mimeType.substringAfter('/').uppercase()
            val lossless = (existing?.isLossless == true) ||
                ext in setOf("flac", "alac", "wav", "aiff", "ape", "dsd", "dsf") ||
                s.mimeType.contains("flac", ignoreCase = true) ||
                s.mimeType.contains("alac", ignoreCase = true) ||
                s.mimeType.contains("wav", ignoreCase = true)
            val playedPct = if (s.durationMs > 0L && s.lastPlaybackPositionMs > 0L) {
                ((s.lastPlaybackPositionMs * 100.0) / s.durationMs).coerceIn(0.0, 100.0)
            } else {
                existing?.playedPercentage ?: 0.0
            }
            val moodsText = s.mood.ifBlank { existing?.moodsText.orEmpty() }
            val lyricsText = existing?.lyricsText.orEmpty()

            val next = if (existing != null) {
                existing.copy(
                    totalListens = maxOf(existing.totalListens, s.playCount),
                    firstPlayedAt = when {
                        existing.firstPlayedAt > 0L -> existing.firstPlayedAt
                        s.lastPlayedAt > 0L -> s.lastPlayedAt
                        else -> 0L
                    },
                    lastPlayedAt = maxOf(existing.lastPlayedAt, s.lastPlayedAt),
                    favouritedAt = when {
                        !s.isFavorite -> 0L
                        existing.favouritedAt > 0L -> existing.favouritedAt
                        else -> s.dateAddedSec * 1000L
                    },
                    playedPercentage = maxOf(existing.playedPercentage, playedPct),
                    format = derivedFormat,
                    fileName = resolvedFileName,
                    fileNameNoExt = baseNameNoExt,
                    fileExtension = ext,
                    isLossless = lossless,
                    moodsText = moodsText
                )
            } else {
                SongStatsEntity(
                    songId = s.id,
                    totalListens = s.playCount,
                    firstPlayedAt = s.lastPlayedAt,
                    lastPlayedAt = s.lastPlayedAt,
                    favouritedAt = if (s.isFavorite) (s.dateAddedSec * 1000L) else 0L,
                    playedPercentage = playedPct,
                    format = derivedFormat,
                    fileName = resolvedFileName,
                    fileNameNoExt = baseNameNoExt,
                    fileExtension = ext,
                    isLossless = lossless,
                    lyricsText = lyricsText,
                    moodsText = moodsText
                )
            }
            statsToUpsert.add(next)
            ftsToUpsert.add(
                SongTextFtsEntity(
                    rowId = s.id,
                    lyricsText = next.lyricsText,
                    moodsText = next.moodsText
                )
            )
        }

        statsToUpsert.chunked(500).forEach { dao.upsertSongStatsList(it) }
        ftsToUpsert.chunked(500).forEach { dao.upsertSongTextFtsList(it) }
    }

    suspend fun getDeviceAudioFolders(): List<MediaScanner.DeviceFolderSummary> {
        return MediaScanner.listDeviceAudioFolders(context)
    }

    suspend fun importAudioUri(uri: Uri): Song? {
        val entity = MediaScanner.importAudioUri(context, uri) ?: return null
        dao.upsertSongs(listOf(entity))
        syncDerivedSongStats(listOf(entity))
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

    data class TagUpdateBatchOutcome(
        val updatedSongs: List<Song> = emptyList(),
        val succeededCount: Int = 0,
        val unsupportedCount: Int = 0,
        val failedCount: Int = 0,
        val permissionNeededUris: List<Uri> = emptyList(),
        val firstRecoverable: android.app.RecoverableSecurityException? = null,
        val primaryErrorMessage: String? = null
    )

    suspend fun updateSongTagsWithOutcome(
        songIds: List<Long>,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        genre: String? = null,
        year: Int? = null,
        trackNumber: Int? = null,
        artworkUri: Uri? = null,
        clearArtwork: Boolean = false,
        preserveDateModified: Boolean = false,
        extraTags: AudioTagWriter.ExtendedTagMetadata? = null
    ): TagUpdateBatchOutcome = withContext(Dispatchers.IO) {
        if (songIds.isEmpty()) return@withContext TagUpdateBatchOutcome()
        val nowMs = System.currentTimeMillis()
        val nowSec = nowMs / 1000L
        val existingEntities = dao.getSongsByIds(songIds)
        val entitiesById = existingEntities.associateBy { it.id }
        val existingOverrides = dao.getTagOverridesByIds(songIds).associateBy { it.songId }

        val preparedArtworkJpeg: ByteArray? = if (artworkUri != null && !clearArtwork) {
            runCatching {
                context.contentResolver.openInputStream(artworkUri)?.use { it.readBytes() }
            }.getOrNull()?.let { AudioTagWriter.prepareArtworkJpegForTag(it) }
        } else {
            null
        }
        if (artworkUri != null && !clearArtwork && preparedArtworkJpeg == null) {
            return@withContext TagUpdateBatchOutcome(
                failedCount = songIds.size,
                primaryErrorMessage = AudioTagWriter.MSG_WRITE_FAILED
            )
        }

        val updatedOverrides = mutableListOf<TrackTagOverrideEntity>()
        val succeededIds = mutableListOf<Long>()
        val permissionNeededUris = mutableListOf<Uri>()
        var firstRecoverable: android.app.RecoverableSecurityException? = null
        var unsupportedCount = 0
        var failedCount = 0
        var firstError: String? = null
        val isSingle = songIds.size == 1

        for (id in songIds) {
            val prev = existingOverrides[id]
            val entity = entitiesById[id] ?: continue
            val isVideo = entity.mimeType.startsWith("video/", ignoreCase = true)

            val resolvedTitle = if (isSingle && !title.isNullOrBlank()) title.trim() else prev?.title
            val resolvedArtist = artist?.trim()?.takeIf { it.isNotEmpty() } ?: prev?.artist
            val resolvedAlbum = album?.trim()?.takeIf { it.isNotEmpty() } ?: prev?.album
            val resolvedGenre = when {
                genre == null -> prev?.genre
                isSingle -> genre.trim()
                genre.isNotBlank() -> genre.trim()
                else -> prev?.genre
            }
            val resolvedYear = when {
                year == null -> prev?.year
                isSingle -> year
                year > 0 -> year
                else -> prev?.year
            }
            val resolvedTrack = when {
                !isSingle -> prev?.trackNumber
                trackNumber == null -> prev?.trackNumber
                else -> trackNumber
            }

            val finalTitle = resolvedTitle?.takeIf { it.isNotBlank() } ?: entity.title
            val finalArtist = resolvedArtist?.takeIf { it.isNotBlank() } ?: entity.artist
            val finalAlbum = resolvedAlbum?.takeIf { it.isNotBlank() } ?: entity.album
            val finalGenre = resolvedGenre ?: entity.genre
            val finalYear = resolvedYear ?: entity.year
            val finalTrack = resolvedTrack ?: entity.trackNumber

            val tagRequest = AudioTagWriter.TagWriteRequest(
                title = if (isSingle && !title.isNullOrBlank()) finalTitle else null,
                artist = when {
                    artist == null -> null
                    isSingle -> artist.trim()
                    artist.isNotBlank() -> artist.trim()
                    else -> null
                },
                album = when {
                    album == null -> null
                    isSingle -> album.trim()
                    album.isNotBlank() -> album.trim()
                    else -> null
                },
                genre = when {
                    genre == null -> null
                    isSingle -> genre.trim()
                    genre.isNotBlank() -> genre.trim()
                    else -> null
                },
                year = when {
                    year == null -> null
                    isSingle -> year
                    year > 0 -> year
                    else -> null
                },
                trackNumber = when {
                    !isSingle || trackNumber == null -> null
                    else -> trackNumber
                },
                artworkJpegBytes = preparedArtworkJpeg,
                removeArtwork = clearArtwork,
                albumArtist = extraTags?.albumArtist?.trim(),
                composer = extraTags?.composer?.trim(),
                discNumber = extraTags?.discNumber?.takeIf { isSingle || it > 0 },
                comment = extraTags?.comment?.trim(),
                bpm = extraTags?.bpm?.takeIf { isSingle || it > 0 },
                publisher = extraTags?.publisher?.trim(),
                copyright = extraTags?.copyright?.trim()
            )

            val writeResult = AudioTagWriter.writeTags(
                context = context,
                filePath = entity.filePath,
                contentUri = entity.contentUri,
                mimeType = entity.mimeType,
                request = tagRequest,
                preserveDateModified = preserveDateModified,
                safeInPlaceOnlyForVideo = false
            )

            when (writeResult) {
                is AudioTagWriter.WriteResult.Success -> {
                    succeededIds += id
                    val finalModified = if (preserveDateModified) {
                        entity.dateModifiedSec
                    } else {
                        maxOf(entity.dateModifiedSec + 1L, nowSec)
                    }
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
                    extraTags?.albumArtist?.let { aa ->
                        dao.updateSongAlbumArtist(id, aa.trim())
                    }
                    val resolvedTrackKey = entity.trackKey.ifBlank {
                        computeTrackKey(entity.filePath, entity.contentUri, entity.id)
                    }
                    if (isVideo) {
                        VideoScanner.invalidateThumbnail(context, entity.contentUri)
                    }
                    PerTrackArtworkCache.deleteTrackArtwork(context, resolvedTrackKey)
                    if (clearArtwork) {
                        dao.markTrackExtractionState(
                            songId = id,
                            trackKey = resolvedTrackKey,
                            hasArtwork = false,
                            artworkExtracted = true,
                            extractedAt = nowMs
                        )
                    } else if (preparedArtworkJpeg != null && preparedArtworkJpeg.isNotEmpty()) {
                        if (!isVideo && ArtworkManager.artworkCacheEnabled) {
                            PerTrackArtworkCache.decodeSampledBitmap(
                                preparedArtworkJpeg,
                                PerTrackArtworkCache.THUMB_MAX_DIM_PX
                            )?.let { bmp ->
                                PerTrackArtworkCache.writeBitmapForTrack(
                                    context = context,
                                    trackKey = resolvedTrackKey,
                                    sourceBitmap = bmp,
                                    contentBytes = preparedArtworkJpeg
                                )
                                if (!bmp.isRecycled) bmp.recycle()
                            }
                        }
                        dao.markTrackExtractionState(
                            songId = id,
                            trackKey = resolvedTrackKey,
                            hasArtwork = true,
                            artworkExtracted = true,
                            extractedAt = nowMs
                        )
                    }
                    if (entity.filePath.isNotBlank()) {
                        runCatching {
                            MediaScannerConnection.scanFile(context, arrayOf(entity.filePath), null, null)
                        }
                    }
                    updatedOverrides += TrackTagOverrideEntity(
                        songId = id,
                        title = resolvedTitle,
                        artist = resolvedArtist,
                        album = resolvedAlbum,
                        genre = resolvedGenre,
                        year = resolvedYear,
                        trackNumber = resolvedTrack,
                        customArtworkPath = null,
                        artworkCleared = clearArtwork || (prev?.artworkCleared == true && preparedArtworkJpeg == null),
                        updatedAtMs = nowMs
                    )
                }
                is AudioTagWriter.WriteResult.UnsupportedFormat -> {
                    unsupportedCount++
                    if (firstError == null) firstError = writeResult.message
                }
                is AudioTagWriter.WriteResult.NeedsWritePermission -> {
                    permissionNeededUris += writeResult.uri
                    if (firstRecoverable == null) firstRecoverable = writeResult.recoverable
                    if (firstError == null) firstError = writeResult.message
                }
                is AudioTagWriter.WriteResult.Failure -> {
                    failedCount++
                    if (firstError == null) firstError = writeResult.message
                }
            }
        }

        if (updatedOverrides.isNotEmpty()) {
            dao.upsertTagOverrides(updatedOverrides)
        }
        if (succeededIds.isNotEmpty()) {
            ArtworkManager.invalidateArtworkCaches(
                context = context,
                songIds = succeededIds,
                albumIds = succeededIds.mapNotNull { entitiesById[it]?.albumId }
            )
        }
        val overrideById = updatedOverrides.associateBy { it.songId }
        val updatedSongs = if (succeededIds.isNotEmpty()) {
            dao.getSongsByIds(succeededIds).map { applyOverride(it, overrideById[it.id]) }
        } else {
            emptyList()
        }

        TagUpdateBatchOutcome(
            updatedSongs = updatedSongs,
            succeededCount = succeededIds.size,
            unsupportedCount = unsupportedCount,
            failedCount = failedCount,
            permissionNeededUris = permissionNeededUris,
            firstRecoverable = firstRecoverable,
            primaryErrorMessage = firstError
        )
    }

    data class VideoTagUpdateBatchOutcome(
        val updatedVideos: List<VideoItem> = emptyList(),
        val succeededCount: Int = 0,
        val unsupportedCount: Int = 0,
        val failedCount: Int = 0,
        val permissionNeededUris: List<Uri> = emptyList(),
        val firstRecoverable: android.app.RecoverableSecurityException? = null,
        val primaryErrorMessage: String? = null
    )

    suspend fun updateVideoTagsWithOutcome(
        videoUris: List<String>,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        genre: String? = null,
        year: Int? = null,
        trackNumber: Int? = null,
        artworkUri: Uri? = null,
        clearArtwork: Boolean = false,
        preserveDateModified: Boolean = false,
        extraTags: AudioTagWriter.ExtendedTagMetadata? = null
    ): VideoTagUpdateBatchOutcome = withContext(Dispatchers.IO) {
        if (videoUris.isEmpty()) return@withContext VideoTagUpdateBatchOutcome()
        val nowSec = System.currentTimeMillis() / 1000L
        val existingEntities = dao.getVideosByUris(videoUris)
        val entitiesByUri = existingEntities.associateBy { it.contentUri }

        val preparedArtworkJpeg: ByteArray? = if (artworkUri != null && !clearArtwork) {
            runCatching {
                context.contentResolver.openInputStream(artworkUri)?.use { it.readBytes() }
            }.getOrNull()?.let { AudioTagWriter.prepareArtworkJpegForTag(it) }
        } else {
            null
        }
        if (artworkUri != null && !clearArtwork && preparedArtworkJpeg == null) {
            return@withContext VideoTagUpdateBatchOutcome(
                failedCount = videoUris.size,
                primaryErrorMessage = AudioTagWriter.MSG_WRITE_FAILED
            )
        }

        val succeededUris = mutableListOf<String>()
        val permissionNeededUris = mutableListOf<Uri>()
        var firstRecoverable: android.app.RecoverableSecurityException? = null
        var unsupportedCount = 0
        var failedCount = 0
        var firstError: String? = null
        val isSingle = videoUris.size == 1

        for (uriStr in videoUris) {
            val entity = entitiesByUri[uriStr] ?: continue
            val resolvedFilePath = resolveVideoFilePath(uriStr)
            val resolvedMime = entity.mimeType.ifBlank { "video/mp4" }

            val tagRequest = AudioTagWriter.TagWriteRequest(
                title = if (isSingle && !title.isNullOrBlank()) title.trim() else null,
                artist = when {
                    artist == null -> null
                    isSingle -> artist.trim()
                    artist.isNotBlank() -> artist.trim()
                    else -> null
                },
                album = when {
                    album == null -> null
                    isSingle -> album.trim()
                    album.isNotBlank() -> album.trim()
                    else -> null
                },
                genre = when {
                    genre == null -> null
                    isSingle -> genre.trim()
                    genre.isNotBlank() -> genre.trim()
                    else -> null
                },
                year = when {
                    year == null -> null
                    isSingle -> year
                    year > 0 -> year
                    else -> null
                },
                trackNumber = when {
                    !isSingle || trackNumber == null -> null
                    else -> trackNumber
                },
                artworkJpegBytes = preparedArtworkJpeg,
                removeArtwork = clearArtwork,
                albumArtist = extraTags?.albumArtist?.trim(),
                composer = extraTags?.composer?.trim(),
                discNumber = extraTags?.discNumber?.takeIf { isSingle || it > 0 },
                comment = extraTags?.comment?.trim(),
                bpm = extraTags?.bpm?.takeIf { isSingle || it > 0 },
                publisher = extraTags?.publisher?.trim(),
                copyright = extraTags?.copyright?.trim()
            )

            val writeResult = AudioTagWriter.writeTags(
                context = context,
                filePath = resolvedFilePath,
                contentUri = uriStr,
                mimeType = resolvedMime,
                request = tagRequest,
                preserveDateModified = preserveDateModified,
                safeInPlaceOnlyForVideo = false
            )

            when (writeResult) {
                is AudioTagWriter.WriteResult.Success -> {
                    succeededUris += uriStr
                    val finalTitle = if (isSingle && !title.isNullOrBlank()) title.trim() else entity.title
                    val finalModified = if (preserveDateModified) entity.dateModifiedSec else maxOf(entity.dateModifiedSec + 1L, nowSec)
                    dao.updateVideoTitle(
                        contentUri = uriStr,
                        title = finalTitle,
                        dateModifiedSec = finalModified
                    )
                    VideoScanner.invalidateThumbnail(context, uriStr)
                    if (resolvedFilePath.isNotBlank()) {
                        runCatching {
                            MediaScannerConnection.scanFile(
                                context,
                                arrayOf(resolvedFilePath),
                                arrayOf(resolvedMime),
                                null
                            )
                        }
                    }
                }
                is AudioTagWriter.WriteResult.UnsupportedFormat -> {
                    unsupportedCount++
                    if (firstError == null) firstError = writeResult.message
                }
                is AudioTagWriter.WriteResult.NeedsWritePermission -> {
                    permissionNeededUris += writeResult.uri
                    if (firstRecoverable == null) firstRecoverable = writeResult.recoverable
                    if (firstError == null) firstError = writeResult.message
                }
                is AudioTagWriter.WriteResult.Failure -> {
                    failedCount++
                    if (firstError == null) firstError = writeResult.message
                }
            }
        }

        val updatedVideos = if (succeededUris.isNotEmpty()) {
            dao.getVideosByUris(succeededUris).map { it.toDomain() }
        } else {
            emptyList()
        }

        VideoTagUpdateBatchOutcome(
            updatedVideos = updatedVideos,
            succeededCount = succeededUris.size,
            unsupportedCount = unsupportedCount,
            failedCount = failedCount,
            permissionNeededUris = permissionNeededUris,
            firstRecoverable = firstRecoverable,
            primaryErrorMessage = firstError
        )
    }

    private fun resolveVideoFilePath(contentUriStr: String): String {
        val uri = runCatching { Uri.parse(contentUriStr) }.getOrNull() ?: return ""
        if (uri.scheme.equals("file", ignoreCase = true)) {
            return uri.path.orEmpty()
        }
        if (uri.scheme.equals("content", ignoreCase = true)) {
            runCatching {
                @Suppress("DEPRECATION")
                val projection = arrayOf(android.provider.MediaStore.Video.Media.DATA)
                context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        @Suppress("DEPRECATION")
                        val idx = c.getColumnIndex(android.provider.MediaStore.Video.Media.DATA)
                        if (idx >= 0) {
                            val path = c.getString(idx)
                            if (!path.isNullOrBlank()) return path
                        }
                    }
                }
            }
        }
        return ""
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
        clearArtwork: Boolean = false,
        preserveDateModified: Boolean = false
    ): List<Song> = updateSongTagsWithOutcome(
        songIds = songIds,
        title = title,
        artist = artist,
        album = album,
        genre = genre,
        year = year,
        trackNumber = trackNumber,
        artworkUri = artworkUri,
        clearArtwork = clearArtwork,
        preserveDateModified = preserveDateModified
    ).updatedSongs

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
                        dao.updateStatsFileInfo(
                            songId = song.id,
                            fileName = newFullName,
                            fileNameNoExt = sanitizedBase,
                            fileExtension = ext.lowercase()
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

    enum class TransferConflictPolicy {
        RENAME,
        SKIP,
        REPLACE
    }

    data class TransferProgress(
        val completed: Int,
        val total: Int,
        val currentName: String,
        val moving: Boolean
    )

    sealed interface FolderTransferTarget {
        data class MediaFolder(val folderPath: String, val displayName: String) : FolderTransferTarget
        data class SafTree(val treeUri: String, val displayName: String) : FolderTransferTarget
    }

    data class RecoverableDeleteItem(
        val uri: Uri,
        val intentSender: IntentSender
    )

    sealed interface TransferResult {
        data class Transferred(
            val succeeded: Int,
            val skipped: Int = 0,
            val failed: Int,
            val moved: Boolean,
            val destinationLabel: String,
            val updatedSongs: List<Song>,
            val migratedSongPairs: List<Pair<Long, Song>> = emptyList(),
            val pendingSystemDeleteUris: List<Uri> = emptyList(),
            val pendingRecoverableSenders: List<IntentSender> = emptyList(),
            val pendingRecoverableItems: List<RecoverableDeleteItem> = emptyList()
        ) : TransferResult

        data class Failure(val message: String) : TransferResult
    }

    private sealed interface SingleTransferOutcome {
        data class Success(
            val oldSongId: Long,
            val resultSong: Song,
            val pendingDeleteUri: Uri? = null,
            val recoverableSender: IntentSender? = null
        ) : SingleTransferOutcome

        data object Skipped : SingleTransferOutcome
        data object Failed : SingleTransferOutcome
    }

    private data class SourceDeleteOutcome(
        val deleted: Boolean,
        val pendingDeleteUri: Uri? = null,
        val recoverableSender: IntentSender? = null
    )

    suspend fun copyOrMoveSongsToFolder(
        songs: List<Song>,
        target: FolderTransferTarget,
        move: Boolean,
        subfolderName: String? = null,
        conflictPolicy: TransferConflictPolicy = TransferConflictPolicy.RENAME,
        onProgress: ((TransferProgress) -> Unit)? = null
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
        val migratedPairs = mutableListOf<Pair<Long, Song>>()
        val pendingDeleteUris = LinkedHashSet<Uri>()
        val pendingSenders = mutableListOf<IntentSender>()
        val pendingRecoverableItems = mutableListOf<RecoverableDeleteItem>()
        var succeeded = 0
        var skipped = 0
        var failed = 0

        songs.forEachIndexed { index, song ->
            onProgress?.invoke(
                TransferProgress(
                    completed = index,
                    total = songs.size,
                    currentName = song.title.ifBlank { resolveSongFileName(song) },
                    moving = move
                )
            )
            val rawName = resolveSongFileName(song)
            val ext = rawName.substringAfterLast('.', "").takeIf { it.isNotEmpty() && rawName.contains('.') }
                ?: extensionFromMimeType(song.mimeType)
            val baseName = if (rawName.contains('.')) rawName.substringBeforeLast('.') else rawName
            val sanitizedBase = baseName
                .trim()
                .replace(Regex("[/\\\\:*?\"<>|\\u0000-\\u001F]"), "_")
                .ifBlank { "track_${song.id}" }

            val mime = song.mimeType.ifBlank { "audio/mpeg" }
            val outcome: SingleTransferOutcome = when (target) {
                is FolderTransferTarget.MediaFolder -> transferToMediaFolder(
                    song = song,
                    baseFolderPath = target.folderPath,
                    subfolder = cleanSubfolder,
                    sanitizedBase = sanitizedBase,
                    ext = ext,
                    mime = mime,
                    move = move,
                    nowSec = nowSec,
                    conflictPolicy = conflictPolicy
                )
                is FolderTransferTarget.SafTree -> transferToSafTree(
                    song = song,
                    treeUriStr = target.treeUri,
                    subfolder = cleanSubfolder,
                    sanitizedBase = sanitizedBase,
                    ext = ext,
                    mime = mime,
                    move = move,
                    nowSec = nowSec,
                    conflictPolicy = conflictPolicy
                )
            }

            when (outcome) {
                is SingleTransferOutcome.Success -> {
                    succeeded++
                    updatedSongs.add(outcome.resultSong)
                    migratedPairs.add(outcome.oldSongId to outcome.resultSong)
                    outcome.pendingDeleteUri?.let { pendingDeleteUris.add(it) }
                    outcome.recoverableSender?.let { sender ->
                        pendingSenders.add(sender)
                        outcome.pendingDeleteUri?.let { uri ->
                            pendingRecoverableItems.add(RecoverableDeleteItem(uri, sender))
                        }
                    }
                }
                SingleTransferOutcome.Skipped -> skipped++
                SingleTransferOutcome.Failed -> failed++
            }
        }
        onProgress?.invoke(
            TransferProgress(
                completed = songs.size,
                total = songs.size,
                currentName = "",
                moving = move
            )
        )

        if (succeeded == 0 && skipped == 0) {
            TransferResult.Failure(
                if (move) "Unable to move selected files to $destLabel"
                else "Unable to copy selected files to $destLabel"
            )
        } else {
            TransferResult.Transferred(
                succeeded = succeeded,
                skipped = skipped,
                failed = failed,
                moved = move,
                destinationLabel = destLabel,
                updatedSongs = updatedSongs,
                migratedSongPairs = migratedPairs,
                pendingSystemDeleteUris = pendingDeleteUris.toList(),
                pendingRecoverableSenders = pendingSenders,
                pendingRecoverableItems = pendingRecoverableItems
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

    private fun resolveExpectedSongSizeBytes(song: Song): Long {
        if (song.filePath.isNotBlank()) {
            val f = File(song.filePath)
            if (f.exists() && f.length() > 0L) return f.length()
        }
        if (song.contentUri.isNotBlank()) {
            runCatching {
                context.contentResolver.openAssetFileDescriptor(Uri.parse(song.contentUri), "r")?.use { afd ->
                    if (afd.length > 0L) return afd.length
                }
            }
        }
        return song.sizeBytes.coerceAtLeast(0L)
    }

    private fun isVerifiedByteCopy(bytesCopied: Long, expectedBytes: Long): Boolean {
        if (bytesCopied <= 0L) return false
        return expectedBytes <= 0L || bytesCopied == expectedBytes
    }

    private suspend fun suspendScanFile(path: String, mime: String): Uri? =
        withTimeoutOrNull(3500L) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(path),
                        arrayOf(mime)
                    ) { _, uri ->
                        if (cont.isActive) cont.resume(uri)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }

    private fun resolveMediaAudioIdAndPath(
        filePath: String?,
        fallbackUri: Uri?
    ): Triple<Long, String, String>? {
        val resolver = context.contentResolver
        if (!filePath.isNullOrBlank()) {
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
            @Suppress("DEPRECATION")
            val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DATA)
            @Suppress("DEPRECATION")
            val sel = "${MediaStore.Audio.Media.DATA} = ?"
            runCatching {
                resolver.query(collection, projection, sel, arrayOf(filePath), null)?.use { c ->
                    if (c.moveToFirst()) {
                        val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID))
                        val data = c.getString(c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)) ?: filePath
                        val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
                        return Triple(id, data, contentUri)
                    }
                }
            }
        }
        if (fallbackUri != null && fallbackUri.authority == MediaStore.AUTHORITY) {
            @Suppress("DEPRECATION")
            val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DATA)
            runCatching {
                resolver.query(fallbackUri, projection, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID))
                        val data = c.getString(c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)) ?: filePath.orEmpty()
                        return Triple(id, data, fallbackUri.toString())
                    }
                }
            }
            val parsedId = runCatching { ContentUris.parseId(fallbackUri) }.getOrDefault(-1L)
            if (parsedId > 0L) {
                return Triple(parsedId, filePath.orEmpty(), fallbackUri.toString())
            }
        }
        return null
    }

    private fun deleteSourceFileAfterMove(song: Song): SourceDeleteOutcome {
        var deleted = false
        var recoveredSender: IntentSender? = null
        var pendingUri: Uri? = null

        if (song.filePath.isNotBlank()) {
            val f = File(song.filePath)
            if (f.exists()) {
                deleted = runCatching { f.delete() }.getOrDefault(false)
                if (deleted) {
                    runCatching {
                        MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), null, null)
                    }
                }
            } else {
                deleted = true
            }
        }
        if (!deleted && song.contentUri.isNotBlank()) {
            val uri = Uri.parse(song.contentUri)
            if (song.id < 0L && uri.authority != MediaStore.AUTHORITY) {
                deleted = runCatching {
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                }.getOrDefault(false)
            } else {
                try {
                    deleted = context.contentResolver.delete(uri, null, null) > 0
                } catch (sec: SecurityException) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                        recoveredSender = sec.userAction.actionIntent.intentSender
                    }
                    if (uri.authority == MediaStore.AUTHORITY) {
                        pendingUri = uri
                    }
                } catch (_: Throwable) {
                    if (uri.authority == MediaStore.AUTHORITY) {
                        pendingUri = uri
                    }
                }
                if (!deleted && pendingUri == null && uri.authority == MediaStore.AUTHORITY) {
                    pendingUri = uri
                }
            }
        }
        return SourceDeleteOutcome(
            deleted = deleted,
            pendingDeleteUri = if (!deleted) pendingUri else null,
            recoverableSender = if (!deleted) recoveredSender else null
        )
    }

    private fun resolveExistingMediaStoreRow(relativePath: String, displayName: String, isVideo: Boolean): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val collection = if (isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        }
        val sel = "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
        return runCatching {
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID),
                sel,
                arrayOf(relativePath, displayName),
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                    val base = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    ContentUris.withAppendedId(base, id)
                } else null
            }
        }.getOrNull()
    }

    private fun resolvePrimaryTreeRealDir(treeUri: Uri, subfolder: String?): String? {
        return runCatching {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            if (treeDocId.startsWith("primary:", ignoreCase = true)) {
                val rel = treeDocId.substringAfter(':').trim('/')
                @Suppress("DEPRECATION")
                val extRoot = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
                val baseDir = if (rel.isEmpty()) extRoot else "$extRoot/$rel"
                if (subfolder != null) "$baseDir/$subfolder" else baseDir
            } else null
        }.getOrNull()
    }

    private suspend fun applyMovedSongMigration(
        oldSong: Song,
        newId: Long,
        newFilePath: String,
        newContentUri: String,
        newFolderPath: String,
        newFolderName: String,
        nowSec: Long,
        existingOverride: TrackTagOverrideEntity?
    ): Song {
        val targetId = if (newId != 0L) newId else oldSong.id
        val newModSec = maxOf(oldSong.dateModifiedSec + 1L, nowSec)
        val oldEntity = if (oldSong.id != 0L) dao.getSongById(oldSong.id) else null
        val baseEntity = oldEntity ?: SongEntity(
            id = targetId,
            title = oldSong.title,
            artist = oldSong.artist,
            album = oldSong.album,
            albumId = oldSong.albumId,
            artistId = oldSong.artistId,
            durationMs = oldSong.durationMs,
            contentUri = oldSong.contentUri,
            filePath = oldSong.filePath,
            folderPath = oldSong.folderPath,
            folderName = oldSong.folderName,
            mimeType = oldSong.mimeType,
            sizeBytes = oldSong.sizeBytes,
            dateAddedSec = oldSong.dateAddedSec,
            dateModifiedSec = oldSong.dateModifiedSec,
            trackNumber = oldSong.trackNumber,
            year = oldSong.year,
            genre = oldSong.genre,
            playCount = oldSong.playCount,
            lastPlayedAt = oldSong.lastPlayedAt,
            isFavorite = oldSong.isFavorite,
            hasLyrics = oldSong.hasLyrics,
            isTrashed = oldSong.isTrashed,
            trashedAt = oldSong.trashedAt,
            isHidden = oldSong.isHidden,
            mood = oldSong.mood,
            rating = oldSong.rating,
            lastPlaybackPositionMs = oldSong.lastPlaybackPositionMs,
            trackKey = oldSong.trackKey,
            albumArtist = oldSong.albumArtist,
            bitrate = oldSong.bitrate,
            hasArtwork = oldSong.hasArtwork,
            artworkExtracted = oldSong.artworkExtracted,
            extractedAt = oldSong.extractedAt
        )
        val entityToSave = baseEntity.copy(
            id = targetId,
            filePath = newFilePath,
            contentUri = newContentUri,
            folderPath = newFolderPath,
            folderName = newFolderName,
            dateModifiedSec = newModSec,
            trackKey = dev.sagor.mika.model.computeTrackKey(
                filePath = newFilePath,
                contentUri = newContentUri,
                id = targetId
            )
        )
        dao.migrateMovedSong(oldSong.id, entityToSave)
        val fresh = dao.getSongById(targetId)
        return applyOverride(fresh ?: entityToSave, existingOverride)
    }

    private suspend fun transferToMediaFolder(
        song: Song,
        baseFolderPath: String,
        subfolder: String?,
        sanitizedBase: String,
        ext: String,
        mime: String,
        move: Boolean,
        nowSec: Long,
        conflictPolicy: TransferConflictPolicy
    ): SingleTransferOutcome {
        val targetDir = if (subfolder != null) File(baseFolderPath, subfolder) else File(baseFolderPath)
        val normalizedTargetDir = targetDir.absolutePath.trimEnd('/')
        val sourceParent = (if (song.filePath.isNotBlank()) File(song.filePath).parent else song.folderPath)
            .orEmpty()
            .trimEnd('/')
        val sameFolder = sourceParent.isNotEmpty() && sourceParent.equals(normalizedTargetDir, ignoreCase = true)
        if (sameFolder && move) {
            return SingleTransferOutcome.Skipped
        }

        val expectedSizeBytes = resolveExpectedSongSizeBytes(song)
        val existingOverride = if (move && song.id != 0L) dao.getTagOverridesByIds(listOf(song.id)).firstOrNull() else null
        val requestedName = if (ext.isNotEmpty()) "$sanitizedBase.$ext" else sanitizedBase
        val requestedFile = File(targetDir, requestedName)
        val isSameExactFile = song.filePath.isNotBlank() &&
            File(song.filePath).absolutePath.equals(requestedFile.absolutePath, ignoreCase = true)

        if (isSameExactFile && conflictPolicy != TransferConflictPolicy.RENAME) {
            return SingleTransferOutcome.Skipped
        }

        // 1. Direct filesystem transfer when writable
        if (runCatching { if (!targetDir.exists()) targetDir.mkdirs(); targetDir.exists() && targetDir.canWrite() }.getOrDefault(false)) {
            val destFile = when (conflictPolicy) {
                TransferConflictPolicy.RENAME -> resolveUniqueFile(targetDir, sanitizedBase, ext)
                TransferConflictPolicy.SKIP -> {
                    if (requestedFile.exists()) return SingleTransferOutcome.Skipped
                    requestedFile
                }
                TransferConflictPolicy.REPLACE -> {
                    if (requestedFile.exists() && !isSameExactFile) {
                        runCatching { requestedFile.delete() }
                    }
                    requestedFile
                }
            }
            var copiedBytes = -1L
            val streamOk = runCatching {
                openSongInputStream(song)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        copiedBytes = input.copyTo(output, 32 * 1024)
                    }
                    true
                } ?: false
            }.getOrDefault(false)
            val copiedOk = streamOk &&
                destFile.exists() &&
                isVerifiedByteCopy(copiedBytes, expectedSizeBytes) &&
                destFile.length() == copiedBytes

            if (copiedOk) {
                val scannedUri = suspendScanFile(destFile.absolutePath, mime)
                val resolvedMedia = resolveMediaAudioIdAndPath(destFile.absolutePath, scannedUri)
                val deleteOutcome = if (move) deleteSourceFileAfterMove(song) else SourceDeleteOutcome(true)
                val newId = resolvedMedia?.first ?: song.id
                val finalUri = resolvedMedia?.third ?: scannedUri?.toString() ?: Uri.fromFile(destFile).toString()
                val finalPath = resolvedMedia?.second?.ifBlank { destFile.absolutePath } ?: destFile.absolutePath
                val finalFolderName = targetDir.name.ifBlank { song.folderName }

                val resultSong = if (move) {
                    applyMovedSongMigration(
                        oldSong = song,
                        newId = newId,
                        newFilePath = finalPath,
                        newContentUri = finalUri,
                        newFolderPath = targetDir.absolutePath,
                        newFolderName = finalFolderName,
                        nowSec = nowSec,
                        existingOverride = existingOverride
                    )
                } else {
                    song.copy(
                        id = if (resolvedMedia != null) resolvedMedia.first else song.id,
                        filePath = finalPath,
                        contentUri = finalUri,
                        folderPath = targetDir.absolutePath,
                        folderName = finalFolderName,
                        dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                    )
                }
                return SingleTransferOutcome.Success(
                    oldSongId = song.id,
                    resultSong = resultSong,
                    pendingDeleteUri = deleteOutcome.pendingDeleteUri,
                    recoverableSender = deleteOutcome.recoverableSender
                )
            } else {
                runCatching { destFile.delete() }
            }
        }

        // 2. Scoped Storage MediaStore RELATIVE_PATH transfer (Android 10+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            val extRoot = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
            val rawRel = targetDir.absolutePath.removePrefix(extRoot).trim('/')
            val isVideo = mime.startsWith("video/", ignoreCase = true)
            val fallbackRel = if (isVideo) "${Environment.DIRECTORY_MOVIES}/Mika" else "${Environment.DIRECTORY_MUSIC}/Mika"
            val allowedRoots = if (isVideo) {
                setOf("movies", "dcim", "pictures", "download", "downloads")
            } else {
                setOf("music", "download", "downloads", "alarms", "audiobooks", "notifications", "podcasts", "ringtones", "recordings")
            }
            val topSeg = rawRel.substringBefore('/').lowercase()
            val relativePath = (if (rawRel.isNotBlank() && !rawRel.startsWith("/") && topSeg in allowedRoots) rawRel else fallbackRel).trimEnd('/') + "/"
            val resolver = context.contentResolver

            val existingMediaUri = resolveExistingMediaStoreRow(relativePath, requestedName, isVideo)
            if (existingMediaUri != null) {
                when (conflictPolicy) {
                    TransferConflictPolicy.SKIP -> return SingleTransferOutcome.Skipped
                    TransferConflictPolicy.REPLACE -> {
                        if (existingMediaUri.toString() == song.contentUri) {
                            return SingleTransferOutcome.Skipped
                        }
                        runCatching { resolver.delete(existingMediaUri, null, null) }
                    }
                    TransferConflictPolicy.RENAME -> Unit
                }
            }

            var uniqueDisplayName = requestedName
            if (conflictPolicy == TransferConflictPolicy.RENAME) {
                var counter = 1
                while (resolveExistingMediaStoreRow(relativePath, uniqueDisplayName, isVideo) != null && counter < 200) {
                    uniqueDisplayName = if (ext.isNotEmpty()) "$sanitizedBase ($counter).$ext" else "$sanitizedBase ($counter)"
                    counter++
                }
            }

            val collectionUri = if (isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val safeMime = mime.takeIf { it.startsWith("audio/", ignoreCase = true) || it.startsWith("video/", ignoreCase = true) }
                ?: android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase())
                ?: if (isVideo) "video/mp4" else "audio/mpeg"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueDisplayName)
                put(MediaStore.MediaColumns.MIME_TYPE, safeMime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val insertedUri = runCatching { resolver.insert(collectionUri, values) }.getOrNull()
                ?: if (relativePath != "$fallbackRel/") {
                    values.put(MediaStore.MediaColumns.RELATIVE_PATH, "$fallbackRel/")
                    runCatching { resolver.insert(collectionUri, values) }.getOrNull()
                } else {
                    null
                }
                ?: run {
                    values.put(MediaStore.MediaColumns.MIME_TYPE, if (isVideo) "video/mp4" else "audio/mpeg")
                    values.put(MediaStore.MediaColumns.RELATIVE_PATH, "$fallbackRel/")
                    runCatching { resolver.insert(collectionUri, values) }.getOrNull()
                }
            if (insertedUri != null) {
                var copiedBytes = -1L
                val writtenOk = runCatching {
                    val input = openSongInputStream(song) ?: return@runCatching false
                    input.use { inp ->
                        resolver.openOutputStream(insertedUri)?.use { out ->
                            copiedBytes = inp.copyTo(out, bufferSize = 32 * 1024)
                        } ?: return@runCatching false
                    }
                    isVerifiedByteCopy(copiedBytes, expectedSizeBytes)
                }.getOrDefault(false)

                if (writtenOk) {
                    val publishValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    runCatching { resolver.update(insertedUri, publishValues, null, null) }
                    val expectedDestPath = targetDir.absolutePath + "/" + uniqueDisplayName
                    val resolvedMedia = resolveMediaAudioIdAndPath(null, insertedUri)
                    val deleteOutcome = if (move) deleteSourceFileAfterMove(song) else SourceDeleteOutcome(true)
                    val newId = resolvedMedia?.first ?: song.id
                    val finalPath = resolvedMedia?.second?.ifBlank { expectedDestPath } ?: expectedDestPath
                    val finalUri = resolvedMedia?.third ?: insertedUri.toString()
                    val finalFolderName = targetDir.name.ifBlank { song.folderName }

                    val resultSong = if (move) {
                        applyMovedSongMigration(
                            oldSong = song,
                            newId = newId,
                            newFilePath = finalPath,
                            newContentUri = finalUri,
                            newFolderPath = targetDir.absolutePath,
                            newFolderName = finalFolderName,
                            nowSec = nowSec,
                            existingOverride = existingOverride
                        )
                    } else {
                        song.copy(
                            id = if (resolvedMedia != null) resolvedMedia.first else song.id,
                            filePath = finalPath,
                            contentUri = finalUri,
                            folderPath = targetDir.absolutePath,
                            folderName = finalFolderName,
                            dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
                        )
                    }
                    return SingleTransferOutcome.Success(
                        oldSongId = song.id,
                        resultSong = resultSong,
                        pendingDeleteUri = deleteOutcome.pendingDeleteUri,
                        recoverableSender = deleteOutcome.recoverableSender
                    )
                } else {
                    runCatching { resolver.delete(insertedUri, null, null) }
                }
            }
        }

        return SingleTransferOutcome.Failed
    }

    private suspend fun transferToSafTree(
        song: Song,
        treeUriStr: String,
        subfolder: String?,
        sanitizedBase: String,
        ext: String,
        mime: String,
        move: Boolean,
        nowSec: Long,
        conflictPolicy: TransferConflictPolicy
    ): SingleTransferOutcome {
        val treeUri = runCatching { Uri.parse(treeUriStr) }.getOrNull() ?: return SingleTransferOutcome.Failed
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return SingleTransferOutcome.Failed
        if (!rootDoc.canWrite()) return SingleTransferOutcome.Failed
        val destDirDoc = if (subfolder != null) {
            rootDoc.findFile(subfolder)?.takeIf { it.isDirectory } ?: rootDoc.createDirectory(subfolder)
        } else {
            rootDoc
        } ?: return SingleTransferOutcome.Failed
        if (!destDirDoc.canWrite()) return SingleTransferOutcome.Failed

        val expectedSizeBytes = resolveExpectedSongSizeBytes(song)
        val requestedName = if (ext.isNotEmpty()) "$sanitizedBase.$ext" else sanitizedBase
        val existingDoc = destDirDoc.findFile(requestedName)

        if (existingDoc != null && existingDoc.uri.toString() == song.contentUri) {
            if (move || conflictPolicy != TransferConflictPolicy.RENAME) {
                return SingleTransferOutcome.Skipped
            }
        }

        val candidateName = when (conflictPolicy) {
            TransferConflictPolicy.SKIP -> {
                if (existingDoc != null) return SingleTransferOutcome.Skipped
                requestedName
            }
            TransferConflictPolicy.REPLACE -> {
                if (existingDoc != null) {
                    runCatching { existingDoc.delete() }
                }
                requestedName
            }
            TransferConflictPolicy.RENAME -> {
                var nextName = requestedName
                var counter = 1
                while (destDirDoc.findFile(nextName) != null && counter < 999) {
                    nextName = if (ext.isNotEmpty()) "$sanitizedBase ($counter).$ext" else "$sanitizedBase ($counter)"
                    counter++
                }
                nextName
            }
        }

        val destDoc = destDirDoc.createFile(mime, candidateName) ?: return SingleTransferOutcome.Failed
        var copiedBytes = -1L
        val writtenOk = runCatching {
            val input = openSongInputStream(song) ?: return@runCatching false
            input.use { inp ->
                context.contentResolver.openOutputStream(destDoc.uri)?.use { out ->
                    copiedBytes = inp.copyTo(out, bufferSize = 32 * 1024)
                } ?: return@runCatching false
            }
            isVerifiedByteCopy(copiedBytes, expectedSizeBytes)
        }.getOrDefault(false)

        if (!writtenOk) {
            runCatching { destDoc.delete() }
            return SingleTransferOutcome.Failed
        }

        val existingOverride = if (move && song.id != 0L) dao.getTagOverridesByIds(listOf(song.id)).firstOrNull() else null
        val folderName = destDirDoc.name ?: rootDoc.name ?: song.folderName
        val virtualFolderPath = "/Added Folders/$folderName"
        val realDirPath = resolvePrimaryTreeRealDir(treeUri, subfolder)
        val resolvedNewFilePath = if (realDirPath != null) "$realDirPath/$candidateName" else ""
        val deleteOutcome = if (move) deleteSourceFileAfterMove(song) else SourceDeleteOutcome(true)

        val scannedUri = if (resolvedNewFilePath.isNotBlank()) suspendScanFile(resolvedNewFilePath, mime) else null
        val resolvedMedia = if (resolvedNewFilePath.isNotBlank()) {
            resolveMediaAudioIdAndPath(resolvedNewFilePath, scannedUri)
        } else null
        val safStableId = -kotlin.math.abs(destDoc.uri.toString().hashCode().toLong()).coerceAtLeast(100L)
        val finalId = resolvedMedia?.first ?: safStableId
        val finalUri = resolvedMedia?.third ?: destDoc.uri.toString()
        val finalFolderPath = realDirPath ?: virtualFolderPath

        val resultSong = if (move) {
            applyMovedSongMigration(
                oldSong = song,
                newId = finalId,
                newFilePath = resolvedNewFilePath,
                newContentUri = finalUri,
                newFolderPath = finalFolderPath,
                newFolderName = folderName,
                nowSec = nowSec,
                existingOverride = existingOverride
            )
        } else {
            song.copy(
                id = finalId,
                filePath = resolvedNewFilePath,
                contentUri = finalUri,
                folderPath = finalFolderPath,
                folderName = folderName,
                dateModifiedSec = maxOf(song.dateModifiedSec + 1L, nowSec)
            )
        }
        return SingleTransferOutcome.Success(
            oldSongId = song.id,
            resultSong = resultSong,
            pendingDeleteUri = deleteOutcome.pendingDeleteUri,
            recoverableSender = deleteOutcome.recoverableSender
        )
    }

    suspend fun setFavorite(songId: Long, isFavorite: Boolean) {
        dao.setFavorite(songId, isFavorite)
        dao.updateStatsOnFavorite(songId, if (isFavorite) System.currentTimeMillis() else 0L)
    }

    suspend fun toggleFavorite(songId: Long) {
        val song = dao.getSongById(songId) ?: return
        val next = !song.isFavorite
        dao.setFavorite(songId, next)
        dao.updateStatsOnFavorite(songId, if (next) System.currentTimeMillis() else 0L)
    }

    suspend fun setFavoritesBulk(songIds: List<Long>, isFavorite: Boolean) {
        if (songIds.isNotEmpty()) {
            dao.setFavoritesBulk(songIds, isFavorite)
            val ts = if (isFavorite) System.currentTimeMillis() else 0L
            songIds.chunked(500).forEach { dao.updateStatsOnFavoriteBulk(it, ts) }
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
        val trimmed = mood.trim()
        dao.setSongMood(songId, trimmed)
        dao.updateStatsMood(songId, trimmed)
        val existingLyrics = dao.getSongStatsById(songId)?.lyricsText.orEmpty()
        dao.upsertSongTextFtsRow(songId = songId, lyricsText = existingLyrics, moodsText = trimmed)
    }

    suspend fun setSongRating(songId: Long, rating: Int) {
        dao.setSongRating(songId, rating.coerceIn(0, 5))
    }

    suspend fun setSongMoodBulk(songIds: List<Long>, mood: String) {
        if (songIds.isNotEmpty()) {
            val trimmed = mood.trim()
            dao.setSongMoodBulk(songIds, trimmed)
            songIds.chunked(500).forEach { dao.updateStatsMoodBulk(it, trimmed) }
            val ftsEntries = songIds.map { id ->
                val lyrics = dao.getSongStatsById(id)?.lyricsText.orEmpty()
                SongTextFtsEntity(rowId = id, lyricsText = lyrics, moodsText = trimmed)
            }
            ftsEntries.chunked(500).forEach { dao.upsertSongTextFtsList(it) }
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
        dao.updateStatsOnPlay(songId, now)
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
            dao.touchPlaylistUpdatedAt(playlistId)
        }
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        dao.removeSongFromPlaylist(playlistId, songId)
        dao.touchPlaylistUpdatedAt(playlistId)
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
        val hasNow = lyrics != null && lyrics.lines.isNotEmpty()
        if (hasNow != song.hasLyrics) {
            dao.setHasLyrics(song.id, hasNow)
        }
        val lyricsText = lyrics?.lines?.joinToString("\n") { it.text }?.trim().orEmpty()
        if (lyricsText.isNotBlank()) {
            dao.updateStatsLyrics(song.id, lyricsText)
            dao.upsertSongTextFtsRow(songId = song.id, lyricsText = lyricsText, moodsText = song.mood)
        }
        return lyrics
    }

    suspend fun saveCustomLyrics(songId: Long, rawText: String): LyricsData? {
        val saved = LyricsParser.saveCustomLyrics(context, songId, rawText)
        dao.setHasLyrics(songId, saved != null)
        val lyricsText = saved?.lines?.joinToString("\n") { it.text }?.trim().orEmpty()
        dao.updateStatsLyrics(songId, lyricsText)
        val moodText = dao.getSongById(songId)?.mood.orEmpty()
        dao.upsertSongTextFtsRow(songId = songId, lyricsText = lyricsText, moodsText = moodText)
        return saved
    }

    suspend fun clearCustomLyrics(song: Song): LyricsData? {
        LyricsParser.deleteCustomLyrics(context, song.id)
        val fallback = LyricsParser.loadLyrics(context, song)
        dao.setHasLyrics(song.id, fallback != null)
        val lyricsText = fallback?.lines?.joinToString("\n") { it.text }?.trim().orEmpty()
        dao.updateStatsLyrics(song.id, lyricsText)
        dao.upsertSongTextFtsRow(songId = song.id, lyricsText = lyricsText, moodsText = song.mood)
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
        val songsById = dao.getSongsByIds(ids)
            .filter { !it.isTrashed && !it.isHidden }
            .associateBy { it.id }
        val overrides = dao.getTagOverridesByIds(ids).associateBy { it.songId }
        return ids.mapNotNull { id ->
            songsById[id]?.let { applyOverride(it, overrides[id]) }
        }
    }

    val repeatModeFlow: Flow<RepeatMode>
        get() = settingsDataStore.repeatModeFlow

    suspend fun getPlaybackSnapshot(): PersistedPlaybackSnapshot =
        settingsDataStore.getPlaybackSnapshot()

    suspend fun updateRepeatMode(repeatMode: RepeatMode) {
        settingsDataStore.updateRepeatMode(repeatMode)
    }

    suspend fun savePlaybackSnapshot(
        songId: Long,
        positionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode
    ) {
        settingsDataStore.savePlaybackState(songId, positionMs, shuffle, repeatMode)
    }

    suspend fun saveSongPlaybackPosition(songId: Long, positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        dao.updatePlaybackPosition(songId, clamped)
        val song = dao.getSongById(songId)
        if (song != null && song.durationMs > 0L) {
            val pct = ((clamped * 100.0) / song.durationMs).coerceIn(0.0, 100.0)
            dao.updateStatsPlayedPercentage(songId, pct)
        }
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

    suspend fun clearVideoThumbCache(): Long = withContext(Dispatchers.IO) {
        VideoScanner.clearCache(context)
    }

    suspend fun clearWaveformCache(): Long = withContext(Dispatchers.IO) {
        WaveformExtractor.clearCache(context)
    }

    suspend fun clearLyricsCache(): Long = withContext(Dispatchers.IO) {
        MikaPersistentCache.clearCategory(context, MikaPersistentCache.CacheCategory.LYRICS)
    }

    suspend fun clearMetadataCache(): Long = withContext(Dispatchers.IO) {
        MikaPersistentCache.clearCategory(context, MikaPersistentCache.CacheCategory.METADATA)
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    suspend fun clearCoilDiskCache(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        val coilDiskCache = runCatching { context.applicationContext.imageLoader.diskCache }.getOrNull()
        if (coilDiskCache != null) {
            val diskSizeBefore = runCatching { coilDiskCache.size }.getOrDefault(0L)
            runCatching { coilDiskCache.clear() }
            freed += diskSizeBefore
        }
        freed += MikaPersistentCache.clearCategory(context, MikaPersistentCache.CacheCategory.COIL_DISK)
        val legacyCoil = File(context.cacheDir, "coil_image_cache")
        if (legacyCoil.exists()) {
            freed += legacyCoil.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            legacyCoil.deleteRecursively()
        }
        freed
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    suspend fun clearAllAppCaches(): Long {
        var freed = ArtworkManager.clearCache(context)
        dao.resetArtworkExtractionFlags()
        freed += WaveformExtractor.clearCache(context)
        freed += VideoScanner.clearCache(context)
        freed += MikaPersistentCache.clearAll(context)
        freed += clearCoilDiskCache()
        listOf("coil_image_cache", "track_artwork_cache", "waveform_cache", "video_thumbs").forEach { name ->
            val legacyDir = File(context.cacheDir, name)
            if (legacyDir.exists()) {
                freed += legacyDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                legacyDir.deleteRecursively()
            }
        }
        return freed
    }

    suspend fun getTotalCacheSizeBytes(): Long {
        return getCacheBreakdown().totalBytes
    }

    suspend fun getCacheBreakdown(): CacheBreakdown = withContext(Dispatchers.IO) {
        val artworkBytes = PerTrackArtworkCache.getCacheSizeBytes(context) +
            MikaPersistentCache.calculateCategorySizeBytes(context, MikaPersistentCache.CacheCategory.ARTWORK)
        val videoThumbBytes = MikaPersistentCache.calculateCategorySizeBytes(
            context,
            MikaPersistentCache.CacheCategory.VIDEO_THUMBS
        )
        val waveformBytes = MikaPersistentCache.calculateCategorySizeBytes(
            context,
            MikaPersistentCache.CacheCategory.WAVEFORMS
        )
        val lyricsBytes = MikaPersistentCache.calculateCategorySizeBytes(
            context,
            MikaPersistentCache.CacheCategory.LYRICS
        )
        val metadataBytes = MikaPersistentCache.calculateCategorySizeBytes(
            context,
            MikaPersistentCache.CacheCategory.METADATA
        )
        val coilDiskBytes = MikaPersistentCache.calculateCategorySizeBytes(
            context,
            MikaPersistentCache.CacheCategory.COIL_DISK
        )
        CacheBreakdown(
            artworkBytes = artworkBytes,
            videoThumbBytes = videoThumbBytes,
            waveformBytes = waveformBytes,
            lyricsBytes = lyricsBytes,
            metadataBytes = metadataBytes,
            coilDiskBytes = coilDiskBytes
        )
    }

    suspend fun clearPlaybackHistory() {
        dao.clearPlayHistory()
        dao.clearAllSongPlayStats()
    }

    suspend fun resetAllSettings() {
        settingsDataStore.resetAllSettings()
    }

    suspend fun resetAppearanceSettings() {
        settingsDataStore.resetAppearanceSettings()
    }

    suspend fun clearAllAppData() {
        dao.clearAllUserData()
        dao.clearAllVideos()
        settingsDataStore.resetAllSettings()
        clearAllAppCaches()
        File(CacheStorage.baseDir(context), "custom_artwork").deleteRecursively()
        CacheStorage.customLyricsDir(context).deleteRecursively()
        CacheStorage.backgroundsDir(context).deleteRecursively()
        CacheStorage.trashDir(context).deleteRecursively()
        File(context.filesDir, "mika_trash").deleteRecursively()
        CacheStorage.logsDir(context).deleteRecursively()
        CacheStorage.tempDir(context).deleteRecursively()
        File(context.filesDir, "custom_artwork").deleteRecursively()
        File(context.filesDir, "lyrics").deleteRecursively()
        File(context.filesDir, "custom_lyrics").deleteRecursively()
    }

    suspend fun moveSongsToTrash(songIds: List<Long>) {
        if (songIds.isEmpty()) return
        dao.moveSongsToTrash(songIds, System.currentTimeMillis())
    }

    suspend fun moveAudioFilesToStorageTrash(songs: List<Song>) = withContext(Dispatchers.IO) {
        if (songs.isEmpty()) return@withContext
        val trashDir = CacheStorage.trashDir(context)
        CacheStorage.migrateLegacyTrashDir(File(context.filesDir, "mika_trash"), trashDir)
        val manifestFile = File(trashDir, "manifest.properties")
        val props = java.util.Properties().apply {
            if (manifestFile.exists()) {
                runCatching { manifestFile.inputStream().use { load(it) } }
            }
        }
        val pathsToRescan = mutableListOf<String>()
        songs.forEach { song ->
            val rawPath = song.filePath.takeIf { it.isNotBlank() }
                ?: runCatching {
                    val u = Uri.parse(song.contentUri)
                    if (u.scheme.equals("file", ignoreCase = true)) u.path else null
                }.getOrNull()
            val src = rawPath?.let { File(it) }
            if (src != null && src.exists() && src.isFile) {
                val dest = File(trashDir, "${song.id}_${src.name}")
                val moved = runCatching {
                    if (src.renameTo(dest)) {
                        true
                    } else {
                        src.inputStream().use { input ->
                            dest.outputStream().use { output -> input.copyTo(output) }
                        }
                        if (dest.exists() && dest.length() == src.length()) {
                            src.delete()
                        } else {
                            dest.delete()
                            false
                        }
                    }
                }.getOrDefault(false)
                if (moved) {
                    props.setProperty(song.id.toString(), "${dest.absolutePath}|${src.absolutePath}")
                    pathsToRescan.add(src.absolutePath)
                }
            } else {
                // Fall back to removing the MediaStore entry when direct file access isn't available
                runCatching {
                    val uri = Uri.parse(song.contentUri)
                    if (uri.scheme.equals("content", ignoreCase = true)) {
                        context.contentResolver.delete(uri, null, null)
                    }
                }
            }
        }
        runCatching { manifestFile.outputStream().use { props.store(it, "Mika trashed audio") } }
        if (pathsToRescan.isNotEmpty()) {
            runCatching {
                android.media.MediaScannerConnection.scanFile(
                    context,
                    pathsToRescan.toTypedArray(),
                    null,
                    null
                )
            }
        }
    }

    suspend fun restoreAudioFilesFromStorageTrash(songIds: List<Long>) = withContext(Dispatchers.IO) {
        if (songIds.isEmpty()) return@withContext
        val trashDir = CacheStorage.trashDir(context)
        CacheStorage.migrateLegacyTrashDir(File(context.filesDir, "mika_trash"), trashDir)
        val manifestFile = File(trashDir, "manifest.properties")
        if (!manifestFile.exists()) return@withContext
        val props = java.util.Properties().apply {
            runCatching { manifestFile.inputStream().use { load(it) } }
        }
        val pathsToRescan = mutableListOf<String>()
        var changed = false
        songIds.forEach { id ->
            val key = id.toString()
            val entry = props.getProperty(key) ?: return@forEach
            val sep = entry.indexOf('|')
            if (sep <= 0) return@forEach
            val trashedPath = entry.substring(0, sep)
            val originalPath = entry.substring(sep + 1)
            val src = File(trashedPath)
            val dest = File(originalPath)
            if (src.exists()) {
                dest.parentFile?.mkdirs()
                val restored = runCatching {
                    if (src.renameTo(dest)) {
                        true
                    } else {
                        src.inputStream().use { input ->
                            dest.outputStream().use { output -> input.copyTo(output) }
                        }
                        if (dest.exists() && dest.length() == src.length()) {
                            src.delete()
                        } else {
                            false
                        }
                    }
                }.getOrDefault(false)
                if (restored) {
                    pathsToRescan.add(dest.absolutePath)
                }
            }
            props.remove(key)
            changed = true
        }
        if (changed) {
            runCatching { manifestFile.outputStream().use { props.store(it, "Mika trashed audio") } }
        }
        if (pathsToRescan.isNotEmpty()) {
            runCatching {
                android.media.MediaScannerConnection.scanFile(
                    context,
                    pathsToRescan.toTypedArray(),
                    null,
                    null
                )
            }
        }
    }

    suspend fun restoreSongsFromTrash(songIds: List<Long>) {
        if (songIds.isEmpty()) return
        restoreAudioFilesFromStorageTrash(songIds)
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
        ArtworkManager.invalidateArtworkCaches(context, songs.map { it.id })
        songs.forEach { song ->
            if (song.mimeType.startsWith("video/", ignoreCase = true)) {
                VideoScanner.invalidateThumbnail(context, song.contentUri)
            }
            PerTrackArtworkCache.deleteTrackArtwork(
                context = context,
                trackKey = song.trackKey,
                filePath = song.filePath,
                contentUri = song.contentUri,
                songId = song.id
            )
        }
    }

    suspend fun loadRawLyricsText(song: Song): String = LyricsParser.loadRawLyricsText(context, song)

    suspend fun getExistingFileNamesInFolder(song: Song): Set<String> = withContext(Dispatchers.IO) {
        val currentName = resolveSongFileName(song).lowercase()
        val names = HashSet<String>()
        if (song.filePath.isNotBlank()) {
            val parent = File(song.filePath).parentFile
            if (parent != null && parent.isDirectory) {
                parent.list()?.forEach { childName ->
                    if (!childName.equals(currentName, ignoreCase = true)) {
                        names.add(childName.lowercase())
                    }
                }
            }
        }
        dao.getAllSongsOnce()
            .filter { it.id != song.id && it.folderPath == song.folderPath }
            .forEach { sibling ->
                val siblingName = resolveSongFileName(sibling.toDomain())
                if (!siblingName.equals(currentName, ignoreCase = true)) {
                    names.add(siblingName.lowercase())
                }
            }
        names
    }

    suspend fun clearSongData(
        songId: Long,
        clearArtworkCache: Boolean,
        clearPlayHistory: Boolean,
        clearListenCount: Boolean,
        clearTagsCache: Boolean
    ): Song? = withContext(Dispatchers.IO) {
        val entity = dao.getSongById(songId) ?: return@withContext null
        val domain = entity.toDomain()

        if (clearArtworkCache) {
            PerTrackArtworkCache.deleteTrackArtwork(
                context = context,
                trackKey = domain.resolvedTrackKey(),
                filePath = domain.filePath,
                contentUri = domain.contentUri,
                songId = songId
            )
            ArtworkManager.invalidateArtworkCaches(
                context = context,
                songIds = listOf(songId),
                albumIds = if (domain.albumId > 0L) listOf(domain.albumId) else emptyList()
            )
            dao.resetArtworkExtractionFlagsForSong(songId)
        }

        if (clearPlayHistory) {
            dao.deletePlayHistoryForSong(songId)
            dao.clearSongLastPlayedAt(songId)
            dao.clearSongStatsHistory(songId)
        }

        if (clearListenCount) {
            dao.clearSongPlayCount(songId)
            dao.clearSongStatsListenCount(songId)
        }

        if (clearTagsCache) {
            dao.deleteTagOverrides(listOf(songId))
            MikaPersistentCache.invalidatePrefix(
                context,
                MikaPersistentCache.CacheCategory.METADATA,
                "art_color_${songId}_"
            )
            MikaPersistentCache.invalidatePrefix(
                context,
                MikaPersistentCache.CacheCategory.LYRICS,
                "lyr_v2_${songId}_"
            )
        }

        val updated = dao.getSongById(songId) ?: return@withContext null
        val override = dao.getTagOverridesByIds(listOf(songId)).firstOrNull()
        applyOverride(updated, override)
    }

    suspend fun reindexSong(
        songId: Long,
        reindexArtwork: Boolean,
        reindexMetadata: Boolean
    ): Song? = withContext(Dispatchers.IO) {
        val entity = dao.getSongById(songId) ?: return@withContext null
        val base = entity.toDomain()

        if (reindexArtwork) {
            PerTrackArtworkCache.deleteTrackArtwork(
                context = context,
                trackKey = base.resolvedTrackKey(),
                filePath = base.filePath,
                contentUri = base.contentUri,
                songId = songId
            )
            ArtworkManager.invalidateArtworkCaches(
                context = context,
                songIds = listOf(songId),
                albumIds = if (base.albumId > 0L) listOf(base.albumId) else emptyList()
            )
            dao.resetArtworkExtractionFlagsForSong(songId)
            val freshBitmap = ArtworkManager.getOrExtractBitmap(
                context = context,
                song = base,
                maxDimension = PerTrackArtworkCache.FULL_MAX_DIM_PX,
                groupByAlbum = false
            )
            if (freshBitmap != null) {
                PerTrackArtworkCache.writeBitmapForTrack(context, base.resolvedTrackKey(), freshBitmap)
            }
            dao.markTrackExtractionState(
                songId = songId,
                trackKey = base.resolvedTrackKey(),
                hasArtwork = freshBitmap != null,
                artworkExtracted = true,
                extractedAt = System.currentTimeMillis()
            )
        }

        if (reindexMetadata) {
            dao.deleteTagOverrides(listOf(songId))
            val retriever = android.media.MediaMetadataRetriever()
            runCatching {
                val file = base.filePath.takeIf { it.isNotBlank() }?.let(::File)
                if (file != null && file.exists() && file.canRead()) {
                    retriever.setDataSource(file.absolutePath)
                } else {
                    retriever.setDataSource(context, Uri.parse(base.contentUri))
                }
                val fallbackNameTitle = resolveSongFileName(base).substringBeforeLast('.').ifBlank { base.title }
                val newTitle = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.trim()?.takeIf { it.isNotBlank() } ?: fallbackNameTitle
                val newArtist = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.trim()?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                val newAlbum = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.trim()?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Album"
                val newGenre = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_GENRE)
                    ?.trim().orEmpty()
                val newYear = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_YEAR)
                    ?.trim()?.take(4)?.toIntOrNull() ?: entity.year
                val newTrackNum = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                    ?.substringBefore('/')?.trim()?.toIntOrNull() ?: entity.trackNumber
                val newAlbumArtist = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                    ?.trim().orEmpty()
                val newBitrate = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toIntOrNull()?.let { if (it > 1000) it / 1000 else it } ?: entity.bitrate
                val newDurationMs = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: entity.durationMs
                val hasLyricsNow = LyricsParser.hasSidecarLrc(base.filePath) ||
                    (LyricsParser.loadLyrics(context, base.copy(dateModifiedSec = System.currentTimeMillis() / 1000L)) != null)

                dao.updateReindexedSongMetadata(
                    songId = songId,
                    title = newTitle,
                    artist = newArtist,
                    album = newAlbum,
                    genre = newGenre,
                    year = newYear,
                    trackNumber = newTrackNum,
                    albumArtist = newAlbumArtist,
                    bitrate = newBitrate,
                    durationMs = newDurationMs,
                    hasLyrics = hasLyricsNow
                )
            }.also {
                runCatching { retriever.release() }
            }
        }

        val freshEntity = dao.getSongById(songId) ?: return@withContext null
        val freshOverride = dao.getTagOverridesByIds(listOf(songId)).firstOrNull()
        applyOverride(freshEntity, freshOverride)
    }

    suspend fun setSongCustomAccentArgb(songId: Long, argb: Long): Song? = withContext(Dispatchers.IO) {
        dao.setSongCustomAccentArgb(songId, argb)
        val freshEntity = dao.getSongById(songId) ?: return@withContext null
        val override = dao.getTagOverridesByIds(listOf(songId)).firstOrNull()
        applyOverride(freshEntity, override)
    }

    suspend fun purgeExpiredTrashIfEnabled(): Int = withContext(Dispatchers.IO) {
        val currentSettings = settingsDataStore.settingsFlow.first()
        if (!currentSettings.autoPurgeTrash30Days) return@withContext 0
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        val cutoffMs = System.currentTimeMillis() - thirtyDaysMs
        val expired = dao.getExpiredTrashedSongs(cutoffMs).map { it.toDomain() }
        if (expired.isEmpty()) return@withContext 0
        permanentlyDeleteSongs(expired, attemptDeviceFileDelete = true)
        expired.size
    }

    suspend fun loadSongComposersMap(): Map<Long, String> = withContext(Dispatchers.IO) {
        dao.getAllSongStatsOnce()
            .asSequence()
            .filter { it.composer.isNotBlank() }
            .associate { it.songId to it.composer.trim() }
    }
}
