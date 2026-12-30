package dev.sagor.mika.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

data class PlaylistSongOrderRow(
    val playlistId: Long,
    val songId: Long,
    val sortOrder: Int
)

data class TrackKeyRecord(
    val id: Long,
    val trackKey: String,
    val filePath: String,
    val contentUri: String
)

enum class ArtworkExtractionStatus {
    HAS_ART,
    NO_ART,
    FAILED
}

data class TrackExtractionResult(
    val songId: Long,
    val trackKey: String,
    val albumArtist: String,
    val bitrate: Int,
    val genre: String,
    val year: Int,
    val trackNumber: Int,
    val hasArtwork: Boolean,
    val artworkExtracted: Boolean,
    val extractedAt: Long,
    val hasLyrics: Boolean = false,
    val sampleRate: Int = 0,
    val bitDepth: Int = 0,
    val trackTotal: Int = 0,
    val discNumber: Int = 0,
    val discTotal: Int = 0,
    val composer: String = "",
    val style: String = "",
    val comment: String = "",
    val language: String = "",
    val format: String = "",
    val isLossless: Boolean = false,
    val isSingle: Boolean = false,
    val isExplicit: Boolean = false,
    val lyricsText: String = "",
    val extractionStatus: ArtworkExtractionStatus = when {
        hasArtwork -> ArtworkExtractionStatus.HAS_ART
        artworkExtracted -> ArtworkExtractionStatus.NO_ART
        else -> ArtworkExtractionStatus.FAILED
    }
)

data class RestoredSongStateRecord(
    val songId: Long,
    val playCount: Int,
    val lastPlayedAt: Long,
    val isFavorite: Boolean,
    val hasLyrics: Boolean,
    val isHidden: Boolean,
    val mood: String,
    val rating: Int
)

data class RestoredPlaylistRecord(
    val name: String,
    val createdAt: Long,
    val lastPlayedAt: Long,
    val songIds: List<Long>
)

@Dao
interface MikaDao {

    @Query("SELECT * FROM songs WHERE isTrashed = 0 AND isHidden = 0")
    fun observeAllSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isTrashed = 0 AND isHidden = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeHiddenSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isTrashed = 1 ORDER BY trashedAt DESC")
    fun observeTrashedSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs")
    suspend fun getAllSongsOnce(): List<SongEntity>

    @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
    suspend fun getSongById(songId: Long): SongEntity?

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    suspend fun getSongsByIds(ids: List<Long>): List<SongEntity>

    @Query("SELECT * FROM songs WHERE isTrashed = 0 AND isHidden = 0 AND isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isTrashed = 0 AND isHidden = 0 AND lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int = 25): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isTrashed = 0 AND isHidden = 0 ORDER BY dateAddedSec DESC LIMIT :limit")
    fun observeRecentlyAdded(limit: Int = 25): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isTrashed = 0 AND isHidden = 0 AND playCount > 0 ORDER BY playCount DESC, lastPlayedAt DESC LIMIT :limit")
    fun observeMostPlayed(limit: Int = 25): Flow<List<SongEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongs(songs: List<SongEntity>)

    @Query("DELETE FROM songs WHERE id IN (:ids)")
    suspend fun deleteSongsByIds(ids: List<Long>)

    @Query("UPDATE songs SET isTrashed = 1, trashedAt = :trashedAt WHERE id IN (:ids)")
    suspend fun moveSongsToTrash(ids: List<Long>, trashedAt: Long)

    @Query("UPDATE songs SET isTrashed = 0, trashedAt = 0 WHERE id IN (:ids)")
    suspend fun restoreSongsFromTrash(ids: List<Long>)

    @Query("DELETE FROM playlist_songs WHERE songId IN (:ids)")
    suspend fun removeSongsFromAllPlaylists(ids: List<Long>)

    @Query("DELETE FROM saved_queue WHERE songId IN (:ids)")
    suspend fun removeSongsFromSavedQueue(ids: List<Long>)

    @Query("DELETE FROM play_history WHERE songId IN (:ids)")
    suspend fun removeSongsFromPlayHistory(ids: List<Long>)

    @Transaction
    suspend fun deleteSongsPermanently(ids: List<Long>) {
        ids.chunked(500).forEach { chunk ->
            removeSongsFromAllPlaylists(chunk)
            removeSongsFromSavedQueue(chunk)
            removeSongsFromPlayHistory(chunk)
            deleteSongStatsByIds(chunk)
            deleteSongTextFtsByIds(chunk)
            deleteSongsByIds(chunk)
        }
    }

    @Transaction
    suspend fun syncLibrary(deletedIds: List<Long>, upsertedSongs: List<SongEntity>) {
        if (deletedIds.isNotEmpty()) {
            deletedIds.chunked(500).forEach { deleteSongsByIds(it) }
        }
        if (upsertedSongs.isNotEmpty()) {
            upsertedSongs.chunked(500).forEach { upsertSongs(it) }
        }
    }

    @Query("UPDATE songs SET isFavorite = :isFavorite WHERE id = :songId")
    suspend fun setFavorite(songId: Long, isFavorite: Boolean)

    @Query("UPDATE songs SET isFavorite = :isFavorite WHERE id IN (:songIds)")
    suspend fun setFavoritesBulk(songIds: List<Long>, isFavorite: Boolean)

    @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedAt = :timestamp WHERE id = :songId")
    suspend fun incrementPlayStats(songId: Long, timestamp: Long)

    @Query("UPDATE songs SET hasLyrics = :hasLyrics WHERE id = :songId")
    suspend fun setHasLyrics(songId: Long, hasLyrics: Boolean)

    @Query("UPDATE songs SET lastPlaybackPositionMs = :positionMs WHERE id = :songId")
    suspend fun updatePlaybackPosition(songId: Long, positionMs: Long)

    @Query("SELECT lastPlaybackPositionMs FROM songs WHERE id = :songId LIMIT 1")
    suspend fun getPlaybackPosition(songId: Long): Long?

    @Query("UPDATE songs SET playCount = 0, lastPlayedAt = 0")
    suspend fun clearAllSongPlayStats()

    // Play History
    @Insert
    suspend fun insertPlayHistory(entry: PlayHistoryEntity)

    @Query("SELECT COUNT(*) FROM play_history")
    fun observeTotalPlayHistoryCount(): Flow<Int>

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC")
    fun observeAllPlayHistory(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC")
    suspend fun getAllPlayHistoryOnce(): List<PlayHistoryEntity>

    @Insert
    suspend fun insertPlayHistoryList(entries: List<PlayHistoryEntity>)

    @Query("DELETE FROM play_history")
    suspend fun clearPlayHistory()

    @Query("UPDATE songs SET isHidden = :isHidden WHERE id = :songId")
    suspend fun setHidden(songId: Long, isHidden: Boolean)

    @Query("UPDATE songs SET isHidden = :isHidden WHERE id IN (:songIds)")
    suspend fun setHiddenBulk(songIds: List<Long>, isHidden: Boolean)

    @Query("UPDATE songs SET mood = :mood WHERE id = :songId")
    suspend fun setSongMood(songId: Long, mood: String)

    @Query("UPDATE songs SET rating = :rating WHERE id = :songId")
    suspend fun setSongRating(songId: Long, rating: Int)

    @Query("UPDATE songs SET mood = :mood WHERE id IN (:songIds)")
    suspend fun setSongMoodBulk(songIds: List<Long>, mood: String)

    @Query("UPDATE songs SET rating = :rating WHERE id IN (:songIds)")
    suspend fun setSongRatingBulk(songIds: List<Long>, rating: Int)

    @Query("UPDATE songs SET playCount = :playCount, lastPlayedAt = :lastPlayedAt, isFavorite = :isFavorite, hasLyrics = :hasLyrics, isHidden = :isHidden, mood = :mood, rating = :rating WHERE id = :songId")
    suspend fun restoreSongUserState(
        songId: Long,
        playCount: Int,
        lastPlayedAt: Long,
        isFavorite: Boolean,
        hasLyrics: Boolean,
        isHidden: Boolean = false,
        mood: String = "",
        rating: Int = 0
    )

    @Transaction
    suspend fun restoreUserDataTransaction(
        songStates: List<RestoredSongStateRecord>,
        lyricsSongIds: List<Long>,
        playlists: List<RestoredPlaylistRecord>,
        playHistory: List<PlayHistoryEntity>,
        searchHistory: List<SearchHistoryEntity>
    ): Int {
        for (state in songStates) {
            restoreSongUserState(
                songId = state.songId,
                playCount = state.playCount,
                lastPlayedAt = state.lastPlayedAt,
                isFavorite = state.isFavorite,
                hasLyrics = state.hasLyrics,
                isHidden = state.isHidden,
                mood = state.mood,
                rating = state.rating
            )
        }
        for (songId in lyricsSongIds.distinct()) {
            setHasLyrics(songId, true)
        }
        val existingPlaylistsByName = getPlaylistsOnce()
            .associateBy { it.name.trim().lowercase() }
            .toMutableMap()
        var restoredPlaylists = 0
        for (pl in playlists) {
            val trimmedName = pl.name.trim()
            if (trimmedName.isEmpty()) continue
            val key = trimmedName.lowercase()
            val existingPl = existingPlaylistsByName[key]
            val playlistId = existingPl?.id ?: insertPlaylist(
                PlaylistEntity(
                    name = trimmedName,
                    createdAt = if (pl.createdAt > 0L) pl.createdAt else System.currentTimeMillis(),
                    lastPlayedAt = pl.lastPlayedAt
                )
            ).also { insertedId ->
                existingPlaylistsByName[key] = PlaylistEntity(
                    id = insertedId,
                    name = trimmedName,
                    createdAt = if (pl.createdAt > 0L) pl.createdAt else System.currentTimeMillis(),
                    lastPlayedAt = pl.lastPlayedAt
                )
            }
            if (pl.songIds.isNotEmpty()) {
                val existingRefs = getPlaylistSongRefsOnce(playlistId).map { it.songId }.toSet()
                var order = getMaxSortOrder(playlistId) + 1
                val newRefs = pl.songIds.distinct()
                    .filter { it !in existingRefs }
                    .map { songId ->
                        PlaylistSongCrossRef(
                            playlistId = playlistId,
                            songId = songId,
                            sortOrder = order++
                        )
                    }
                if (newRefs.isNotEmpty()) {
                    insertPlaylistSongs(newRefs)
                }
            }
            restoredPlaylists++
        }
        if (playHistory.isNotEmpty()) {
            clearPlayHistory()
            insertPlayHistoryList(playHistory)
        }
        if (searchHistory.isNotEmpty()) {
            upsertSearchHistoryList(searchHistory)
        }
        return restoredPlaylists
    }

    @Query("UPDATE songs SET playCount = 0, lastPlayedAt = 0, isFavorite = 0, isHidden = 0, mood = '', rating = 0, lastPlaybackPositionMs = 0")
    suspend fun resetAllSongStates()

    @Query("DELETE FROM playlists")
    suspend fun clearAllPlaylists()

    @Query("DELETE FROM playlist_songs")
    suspend fun clearAllPlaylistRefs()

    @Query("DELETE FROM track_tag_overrides")
    suspend fun clearAllTagOverrides()

    @Transaction
    suspend fun clearAllUserData() {
        clearPlayHistory()
        clearSearchHistory()
        clearSavedQueue()
        clearAllPlaylistRefs()
        clearAllPlaylists()
        clearAllSmartPlaylists()
        clearAllTagOverrides()
        resetAllSongStates()
        resetSongStatsUserState()
    }

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY createdAt ASC")
    suspend fun getPlaylistsOnce(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_songs ORDER BY sortOrder ASC")
    suspend fun getAllPlaylistSongRefsOnce(): List<PlaylistSongCrossRef>

    @Query("SELECT * FROM playlists WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecentlyPlayedPlaylists(limit: Int = 10): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_songs ORDER BY sortOrder ASC")
    fun observeAllPlaylistSongRefs(): Flow<List<PlaylistSongCrossRef>>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE playlists SET updatedAt = :timestamp WHERE id = :playlistId")
    suspend fun touchPlaylistUpdatedAt(playlistId: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE playlists SET lastPlayedAt = :timestamp WHERE id = :playlistId")
    suspend fun markPlaylistPlayed(playlistId: Long, timestamp: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun clearPlaylistSongs(playlistId: Long)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun getMaxSortOrder(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistSongs(refs: List<PlaylistSongCrossRef>)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :playlistId ORDER BY sortOrder ASC")
    suspend fun getPlaylistSongRefsOnce(playlistId: Long): List<PlaylistSongCrossRef>

    @Transaction
    suspend fun replacePlaylistOrder(playlistId: Long, orderedSongIds: List<Long>) {
        clearPlaylistSongs(playlistId)
        val refs = orderedSongIds.mapIndexed { index, songId ->
            PlaylistSongCrossRef(playlistId = playlistId, songId = songId, sortOrder = index)
        }
        if (refs.isNotEmpty()) {
            insertPlaylistSongs(refs)
        }
        touchPlaylistUpdatedAt(playlistId)
    }

    // Search History
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 15")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC")
    suspend fun getSearchHistoryOnce(): List<SearchHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchHistory(entry: SearchHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchHistoryList(entries: List<SearchHistoryEntity>)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteSearchHistoryItem(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    // Saved Queue
    @Query("SELECT * FROM saved_queue ORDER BY positionIndex ASC")
    suspend fun getSavedQueue(): List<SavedQueueEntity>

    @Query("DELETE FROM saved_queue")
    suspend fun clearSavedQueue()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedQueue(entries: List<SavedQueueEntity>)

    @Transaction
    suspend fun saveQueue(songIds: List<Long>) {
        clearSavedQueue()
        val entries = songIds.mapIndexed { index, id ->
            SavedQueueEntity(positionIndex = index, songId = id)
        }
        if (entries.isNotEmpty()) {
            insertSavedQueue(entries)
        }
    }

    // Track Tag & Artwork Overrides
    @Query("SELECT * FROM track_tag_overrides")
    fun observeAllTagOverrides(): Flow<List<TrackTagOverrideEntity>>

    @Query("SELECT * FROM track_tag_overrides")
    suspend fun getAllTagOverridesOnce(): List<TrackTagOverrideEntity>

    @Query("SELECT * FROM track_tag_overrides WHERE songId IN (:songIds)")
    suspend fun getTagOverridesByIds(songIds: List<Long>): List<TrackTagOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTagOverrides(overrides: List<TrackTagOverrideEntity>)

    @Query("DELETE FROM track_tag_overrides WHERE songId IN (:songIds)")
    suspend fun deleteTagOverrides(songIds: List<Long>)

    @Query(
        "UPDATE songs SET title = :title, artist = :artist, album = :album, genre = :genre, " +
            "year = :year, trackNumber = :trackNumber, dateModifiedSec = :dateModifiedSec WHERE id = :songId"
    )
    suspend fun updateSongTags(
        songId: Long,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: Int,
        trackNumber: Int,
        dateModifiedSec: Long
    )

    @Query("UPDATE songs SET albumArtist = :albumArtist WHERE id = :songId")
    suspend fun updateSongAlbumArtist(songId: Long, albumArtist: String)

    @Query(
        "UPDATE songs SET filePath = :filePath, contentUri = :contentUri, " +
            "folderPath = :folderPath, folderName = :folderName, dateModifiedSec = :dateModifiedSec WHERE id = :songId"
    )
    suspend fun updateSongFileLocation(
        songId: Long,
        filePath: String,
        contentUri: String,
        folderPath: String,
        folderName: String,
        dateModifiedSec: Long
    )

    @Query("SELECT * FROM songs WHERE filePath = :filePath LIMIT 1")
    suspend fun findSongByPath(filePath: String): SongEntity?

    @Query("UPDATE OR IGNORE playlist_songs SET songId = :newSongId WHERE songId = :oldSongId")
    suspend fun updatePlaylistSongIds(oldSongId: Long, newSongId: Long)

    @Query("DELETE FROM playlist_songs WHERE songId = :oldSongId")
    suspend fun deletePlaylistRefsForSong(oldSongId: Long)

    @Query("UPDATE saved_queue SET songId = :newSongId WHERE songId = :oldSongId")
    suspend fun updateSavedQueueSongId(oldSongId: Long, newSongId: Long)

    @Query("UPDATE play_history SET songId = :newSongId WHERE songId = :oldSongId")
    suspend fun updatePlayHistorySongId(oldSongId: Long, newSongId: Long)

    @Query("UPDATE OR IGNORE track_tag_overrides SET songId = :newSongId WHERE songId = :oldSongId")
    suspend fun updateTagOverrideSongId(oldSongId: Long, newSongId: Long)

    @Query("DELETE FROM track_tag_overrides WHERE songId = :oldSongId")
    suspend fun deleteTagOverrideForSong(oldSongId: Long)

    @Transaction
    suspend fun migrateMovedSong(oldSongId: Long, newSong: SongEntity) {
        if (oldSongId == newSong.id) {
            upsertSongs(listOf(newSong))
            return
        }
        val oldEntity = getSongById(oldSongId)
        val merged = if (oldEntity != null) {
            newSong.copy(
                playCount = maxOf(oldEntity.playCount, newSong.playCount),
                lastPlayedAt = maxOf(oldEntity.lastPlayedAt, newSong.lastPlayedAt),
                isFavorite = oldEntity.isFavorite || newSong.isFavorite,
                hasLyrics = oldEntity.hasLyrics || newSong.hasLyrics,
                isHidden = oldEntity.isHidden,
                mood = newSong.mood.ifBlank { oldEntity.mood },
                rating = maxOf(oldEntity.rating, newSong.rating),
                lastPlaybackPositionMs = maxOf(oldEntity.lastPlaybackPositionMs, newSong.lastPlaybackPositionMs),
                trackKey = newSong.trackKey.ifBlank { oldEntity.trackKey },
                artworkExtracted = oldEntity.artworkExtracted || newSong.artworkExtracted,
                hasArtwork = oldEntity.hasArtwork || newSong.hasArtwork,
                extractedAt = maxOf(oldEntity.extractedAt, newSong.extractedAt),
                customAccentArgb = if (oldEntity.customAccentArgb != 0L) oldEntity.customAccentArgb else newSong.customAccentArgb
            )
        } else {
            newSong
        }
        upsertSongs(listOf(merged))
        updatePlaylistSongIds(oldSongId, merged.id)
        deletePlaylistRefsForSong(oldSongId)
        updateSavedQueueSongId(oldSongId, merged.id)
        updatePlayHistorySongId(oldSongId, merged.id)
        updateTagOverrideSongId(oldSongId, merged.id)
        deleteTagOverrideForSong(oldSongId)
        val oldStats = getSongStatsById(oldSongId)
        if (oldStats != null) {
            upsertSongStats(oldStats.copy(songId = merged.id))
            upsertSongTextFtsRow(
                songId = merged.id,
                lyricsText = oldStats.lyricsText,
                moodsText = oldStats.moodsText.ifBlank { merged.mood }
            )
            deleteSongStatsByIds(listOf(oldSongId))
            deleteSongTextFtsByIds(listOf(oldSongId))
        }
        deleteSongsByIds(listOf(oldSongId))
    }

    // Per-Track Persistent Cache & Extraction
    @Query("SELECT * FROM songs WHERE artworkExtracted = 0 AND artworkFailCount < 3 AND isTrashed = 0 ORDER BY dateAddedSec DESC LIMIT :limit")
    suspend fun getTracksNeedingExtraction(limit: Int = 50): List<SongEntity>

    @Query("SELECT COUNT(*) FROM songs WHERE artworkExtracted = 0 AND artworkFailCount < 3 AND isTrashed = 0")
    suspend fun countTracksNeedingExtraction(): Int

    @Query("SELECT trackKey FROM songs WHERE trackKey != ''")
    suspend fun getAllValidTrackKeys(): List<String>

    @Query("SELECT id, trackKey, filePath, contentUri FROM songs WHERE id IN (:ids)")
    suspend fun getTrackKeyRecordsByIds(ids: List<Long>): List<TrackKeyRecord>

    @Query(
        "UPDATE songs SET trackKey = :trackKey, " +
            "albumArtist = CASE WHEN :albumArtist != '' THEN :albumArtist ELSE albumArtist END, " +
            "bitrate = CASE WHEN :bitrate > 0 THEN :bitrate ELSE bitrate END, " +
            "genre = CASE WHEN genre = '' AND :genre != '' THEN :genre ELSE genre END, " +
            "year = CASE WHEN year = 0 AND :year > 0 THEN :year ELSE year END, " +
            "trackNumber = CASE WHEN trackNumber = 0 AND :trackNumber > 0 THEN :trackNumber ELSE trackNumber END, " +
            "hasArtwork = :hasArtwork, " +
            "hasLyrics = CASE WHEN :hasLyrics = 1 THEN 1 ELSE hasLyrics END, " +
            "artworkExtracted = :artworkExtracted, " +
            "extractedAt = :extractedAt, " +
            "artworkFailCount = CASE WHEN :incrementFailCount = 1 THEN artworkFailCount + 1 ELSE 0 END " +
            "WHERE id = :songId"
    )
    suspend fun updateTrackExtractionMetadata(
        songId: Long,
        trackKey: String,
        albumArtist: String,
        bitrate: Int,
        genre: String,
        year: Int,
        trackNumber: Int,
        hasArtwork: Boolean,
        artworkExtracted: Boolean,
        extractedAt: Long,
        hasLyrics: Boolean = false,
        incrementFailCount: Boolean = false
    )

    @Transaction
    suspend fun applyExtractionBatch(updates: List<TrackExtractionResult>) {
        for (u in updates) {
            val isFailed = u.extractionStatus == ArtworkExtractionStatus.FAILED
            val effectiveHasArtwork = u.extractionStatus == ArtworkExtractionStatus.HAS_ART
            val effectiveExtracted = !isFailed
            updateTrackExtractionMetadata(
                songId = u.songId,
                trackKey = u.trackKey,
                albumArtist = u.albumArtist,
                bitrate = u.bitrate,
                genre = u.genre,
                year = u.year,
                trackNumber = u.trackNumber,
                hasArtwork = effectiveHasArtwork,
                artworkExtracted = effectiveExtracted,
                extractedAt = u.extractedAt,
                hasLyrics = u.hasLyrics,
                incrementFailCount = isFailed
            )
            val existingStats = getSongStatsById(u.songId)
            if (existingStats != null) {
                val nextLyrics = u.lyricsText.ifBlank { existingStats.lyricsText }
                upsertSongStats(
                    existingStats.copy(
                        sampleRate = if (u.sampleRate > 0) u.sampleRate else existingStats.sampleRate,
                        bitDepth = if (u.bitDepth > 0) u.bitDepth else existingStats.bitDepth,
                        trackTotal = if (u.trackTotal > 0) u.trackTotal else existingStats.trackTotal,
                        discNumber = if (u.discNumber > 0) u.discNumber else existingStats.discNumber,
                        discTotal = if (u.discTotal > 0) u.discTotal else existingStats.discTotal,
                        composer = u.composer.ifBlank { existingStats.composer },
                        style = u.style.ifBlank { existingStats.style },
                        comment = u.comment.ifBlank { existingStats.comment },
                        language = u.language.ifBlank { existingStats.language },
                        format = u.format.ifBlank { existingStats.format },
                        isLossless = u.isLossless || existingStats.isLossless,
                        isSingle = u.isSingle || existingStats.isSingle || (u.trackTotal == 1),
                        isExplicit = u.isExplicit || existingStats.isExplicit,
                        lyricsText = nextLyrics
                    )
                )
                if (nextLyrics.isNotBlank() || existingStats.moodsText.isNotBlank()) {
                    upsertSongTextFtsRow(
                        songId = u.songId,
                        lyricsText = nextLyrics,
                        moodsText = existingStats.moodsText
                    )
                }
            } else {
                val song = getSongById(u.songId)
                val fileName = song?.filePath?.substringAfterLast('/')?.substringAfterLast('\\').orEmpty()
                val fileExt = fileName.substringAfterLast('.', "").lowercase()
                val fileNameNoExt = if (fileExt.isNotEmpty() && fileName.length > fileExt.length + 1) {
                    fileName.dropLast(fileExt.length + 1)
                } else {
                    fileName
                }
                val newStats = SongStatsEntity(
                    songId = u.songId,
                    totalListens = song?.playCount ?: 0,
                    firstPlayedAt = song?.lastPlayedAt ?: 0L,
                    lastPlayedAt = song?.lastPlayedAt ?: 0L,
                    favouritedAt = if (song?.isFavorite == true) (song.dateAddedSec * 1000L) else 0L,
                    playedPercentage = if (song != null && song.durationMs > 0 && song.lastPlaybackPositionMs > 0) {
                        ((song.lastPlaybackPositionMs * 100.0) / song.durationMs).coerceIn(0.0, 100.0)
                    } else 0.0,
                    sampleRate = u.sampleRate,
                    bitDepth = u.bitDepth,
                    trackTotal = u.trackTotal,
                    discNumber = u.discNumber,
                    discTotal = u.discTotal,
                    composer = u.composer,
                    style = u.style,
                    comment = u.comment,
                    language = u.language,
                    format = u.format,
                    fileName = fileName,
                    fileNameNoExt = fileNameNoExt,
                    fileExtension = fileExt,
                    isLossless = u.isLossless,
                    isSingle = u.isSingle || (u.trackTotal == 1),
                    isExplicit = u.isExplicit,
                    lyricsText = u.lyricsText,
                    moodsText = song?.mood.orEmpty()
                )
                upsertSongStats(newStats)
                upsertSongTextFtsRow(
                    songId = u.songId,
                    lyricsText = newStats.lyricsText,
                    moodsText = newStats.moodsText
                )
            }
        }
    }

    @Query("UPDATE songs SET hasArtwork = 0, artworkExtracted = 0, extractedAt = 0, artworkFailCount = 0")
    suspend fun resetArtworkExtractionFlags()

    @Query(
        "UPDATE songs SET trackKey = :trackKey, hasArtwork = :hasArtwork, " +
            "artworkExtracted = :artworkExtracted, extractedAt = :extractedAt WHERE id = :songId"
    )
    suspend fun markTrackExtractionState(
        songId: Long,
        trackKey: String,
        hasArtwork: Boolean,
        artworkExtracted: Boolean,
        extractedAt: Long
    )

    // Persisted Video Library
    @Query("SELECT * FROM videos ORDER BY dateAddedSec DESC")
    fun observeAllVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos")
    suspend fun getAllVideosOnce(): List<VideoEntity>

    @Query("SELECT COUNT(*) FROM videos")
    suspend fun getVideoCount(): Int

    @Query("SELECT * FROM videos WHERE contentUri = :contentUri LIMIT 1")
    suspend fun getVideoByUri(contentUri: String): VideoEntity?

    @Query("SELECT * FROM videos WHERE contentUri IN (:contentUris)")
    suspend fun getVideosByUris(contentUris: List<String>): List<VideoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideos(videos: List<VideoEntity>)

    @Query("DELETE FROM videos WHERE contentUri IN (:contentUris)")
    suspend fun deleteVideosByUris(contentUris: List<String>)

    @Query("DELETE FROM videos")
    suspend fun clearAllVideos()

    @Query("UPDATE videos SET title = :title, dateModifiedSec = :dateModifiedSec WHERE contentUri = :contentUri")
    suspend fun updateVideoTitle(contentUri: String, title: String, dateModifiedSec: Long)

    @Query("UPDATE videos SET lastPositionMs = :positionMs, lastPlayedAt = :playedAt WHERE contentUri = :contentUri")
    suspend fun updateVideoPlaybackProgress(contentUri: String, positionMs: Long, playedAt: Long)

    @Query("UPDATE videos SET isFavorite = :isFavorite WHERE contentUri = :contentUri")
    suspend fun setVideoFavorite(contentUri: String, isFavorite: Boolean)

    @Query("UPDATE videos SET isFavorite = :isFavorite WHERE contentUri IN (:contentUris)")
    suspend fun setVideosFavoriteBulk(contentUris: List<String>, isFavorite: Boolean)

    @Query("UPDATE videos SET mood = :mood WHERE contentUri = :contentUri")
    suspend fun setVideoMood(contentUri: String, mood: String)

    @Query("UPDATE videos SET rating = :rating WHERE contentUri = :contentUri")
    suspend fun setVideoRating(contentUri: String, rating: Int)

    @Transaction
    suspend fun upsertVideoPreservingResume(video: VideoEntity) {
        val existing = getVideoByUri(video.contentUri)
        val merged = if (existing != null) {
            video.copy(
                lastPositionMs = if (video.lastPositionMs > 0L) video.lastPositionMs else existing.lastPositionMs,
                lastPlayedAt = maxOf(video.lastPlayedAt, existing.lastPlayedAt),
                isFavorite = video.isFavorite || existing.isFavorite,
                rating = if (video.rating > 0) video.rating else existing.rating,
                mood = video.mood.ifBlank { existing.mood }
            )
        } else {
            video
        }
        upsertVideos(listOf(merged))
    }

    @Transaction
    suspend fun syncVideos(deletedUris: List<String>, upsertedVideos: List<VideoEntity>) {
        if (deletedUris.isNotEmpty()) {
            deletedUris.chunked(500).forEach { deleteVideosByUris(it) }
        }
        if (upsertedVideos.isNotEmpty()) {
            val existingByUri = getAllVideosOnce().associateBy { it.contentUri }
            val merged = upsertedVideos.map { item ->
                val existing = existingByUri[item.contentUri]
                if (existing != null) {
                    item.copy(
                        lastPositionMs = if (item.lastPositionMs > 0L) item.lastPositionMs else existing.lastPositionMs,
                        lastPlayedAt = maxOf(item.lastPlayedAt, existing.lastPlayedAt),
                        isFavorite = item.isFavorite || existing.isFavorite,
                        rating = if (item.rating > 0) item.rating else existing.rating,
                        mood = item.mood.ifBlank { existing.mood }
                    )
                } else {
                    item
                }
            }
            merged.chunked(500).forEach { upsertVideos(it) }
        }
    }

    @Transaction
    suspend fun migrateMovedVideos(uriPairs: List<Pair<String, String>>) {
        for ((oldUri, newUri) in uriPairs) {
            if (oldUri.isBlank() || newUri.isBlank() || oldUri == newUri) continue
            val oldRow = getVideoByUri(oldUri) ?: continue
            val newRow = getVideoByUri(newUri)
            if (newRow != null) {
                val merged = newRow.copy(
                    lastPositionMs = if (newRow.lastPositionMs > 0L) newRow.lastPositionMs else oldRow.lastPositionMs,
                    lastPlayedAt = maxOf(newRow.lastPlayedAt, oldRow.lastPlayedAt),
                    isFavorite = newRow.isFavorite || oldRow.isFavorite,
                    rating = maxOf(newRow.rating, oldRow.rating),
                    mood = newRow.mood.ifBlank { oldRow.mood }
                )
                upsertVideos(listOf(merged))
            } else {
                upsertVideos(
                    listOf(
                        oldRow.copy(
                            id = newUri,
                            contentUri = newUri
                        )
                    )
                )
            }
            deleteVideosByUris(listOf(oldUri))
        }
    }

    // Smart Playlists, Song Stats & FTS4
    @Query("SELECT * FROM smart_playlists ORDER BY createdAt DESC")
    fun observeSmartPlaylists(): Flow<List<SmartPlaylistEntity>>

    @Query("SELECT * FROM smart_playlists ORDER BY createdAt DESC")
    suspend fun getSmartPlaylistsOnce(): List<SmartPlaylistEntity>

    @Query("SELECT * FROM smart_playlists WHERE id = :id LIMIT 1")
    suspend fun getSmartPlaylistById(id: String): SmartPlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSmartPlaylist(playlist: SmartPlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSmartPlaylists(playlists: List<SmartPlaylistEntity>)

    @Query("DELETE FROM smart_playlists WHERE id = :id")
    suspend fun deleteSmartPlaylist(id: String)

    @Query("UPDATE smart_playlists SET lastPlayedAt = :timestamp WHERE id = :id")
    suspend fun markSmartPlaylistPlayed(id: String, timestamp: Long)

    @Query("DELETE FROM smart_playlists")
    suspend fun clearAllSmartPlaylists()

    @RawQuery(
        observedEntities = [
            SongEntity::class,
            SongStatsEntity::class,
            SongTextFtsEntity::class,
            PlayHistoryEntity::class,
            PlaylistSongCrossRef::class,
            TrackTagOverrideEntity::class
        ]
    )
    fun observeSongsByRawQuery(query: SupportSQLiteQuery): Flow<List<SongEntity>>

    @RawQuery(
        observedEntities = [
            SongEntity::class,
            SongStatsEntity::class,
            SongTextFtsEntity::class,
            PlayHistoryEntity::class,
            PlaylistSongCrossRef::class,
            TrackTagOverrideEntity::class
        ]
    )
    fun observeCountByRawQuery(query: SupportSQLiteQuery): Flow<Int>

    @RawQuery
    suspend fun getSongsByRawQueryOnce(query: SupportSQLiteQuery): List<SongEntity>

    @RawQuery
    suspend fun getCountByRawQueryOnce(query: SupportSQLiteQuery): Int

    @Query("SELECT * FROM song_stats WHERE songId = :songId LIMIT 1")
    suspend fun getSongStatsById(songId: Long): SongStatsEntity?

    @Query("SELECT * FROM song_stats")
    suspend fun getAllSongStatsOnce(): List<SongStatsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongStats(stats: SongStatsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongStatsList(stats: List<SongStatsEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSongStatsIgnoreList(stats: List<SongStatsEntity>)

    @Query("DELETE FROM song_stats WHERE songId IN (:ids)")
    suspend fun deleteSongStatsByIds(ids: List<Long>)

    @Query("DELETE FROM song_text_fts WHERE rowid IN (:ids)")
    suspend fun deleteSongTextFtsByIds(ids: List<Long>)

    @Query(
        "INSERT OR REPLACE INTO song_text_fts(rowid, lyricsText, moodsText) VALUES (:songId, :lyricsText, :moodsText)"
    )
    suspend fun upsertSongTextFtsRow(songId: Long, lyricsText: String, moodsText: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongTextFtsList(entries: List<SongTextFtsEntity>)

    @Query(
        "UPDATE song_stats SET " +
            "totalListens = totalListens + 1, " +
            "firstPlayedAt = CASE WHEN firstPlayedAt = 0 THEN :timestamp ELSE firstPlayedAt END, " +
            "lastPlayedAt = :timestamp " +
            "WHERE songId = :songId"
    )
    suspend fun updateStatsOnPlay(songId: Long, timestamp: Long)

    @Query("UPDATE song_stats SET favouritedAt = :favouritedAt WHERE songId = :songId")
    suspend fun updateStatsOnFavorite(songId: Long, favouritedAt: Long)

    @Query("UPDATE song_stats SET favouritedAt = :favouritedAt WHERE songId IN (:songIds)")
    suspend fun updateStatsOnFavoriteBulk(songIds: List<Long>, favouritedAt: Long)

    @Query("UPDATE song_stats SET playedPercentage = :playedPercentage WHERE songId = :songId")
    suspend fun updateStatsPlayedPercentage(songId: Long, playedPercentage: Double)

    @Query("UPDATE song_stats SET moodsText = :moodsText WHERE songId = :songId")
    suspend fun updateStatsMood(songId: Long, moodsText: String)

    @Query("UPDATE song_stats SET moodsText = :moodsText WHERE songId IN (:songIds)")
    suspend fun updateStatsMoodBulk(songIds: List<Long>, moodsText: String)

    @Query("UPDATE song_stats SET lyricsText = :lyricsText WHERE songId = :songId")
    suspend fun updateStatsLyrics(songId: Long, lyricsText: String)

    @Query(
        "UPDATE song_stats SET fileName = :fileName, fileNameNoExt = :fileNameNoExt, fileExtension = :fileExtension WHERE songId = :songId"
    )
    suspend fun updateStatsFileInfo(
        songId: Long,
        fileName: String,
        fileNameNoExt: String,
        fileExtension: String
    )

    @Query("UPDATE song_stats SET totalListens = 0, firstPlayedAt = 0, lastPlayedAt = 0, favouritedAt = 0, playedPercentage = 0.0, moodsText = ''")
    suspend fun resetSongStatsUserState()

    // Per-song Clear / Re-index / Color Palette / Auto-purge support
    @Query("DELETE FROM play_history WHERE songId = :songId")
    suspend fun deletePlayHistoryForSong(songId: Long)

    @Query("UPDATE songs SET lastPlayedAt = 0 WHERE id = :songId")
    suspend fun clearSongLastPlayedAt(songId: Long)

    @Query("UPDATE songs SET playCount = 0 WHERE id = :songId")
    suspend fun clearSongPlayCount(songId: Long)

    @Query("UPDATE song_stats SET firstPlayedAt = 0, lastPlayedAt = 0 WHERE songId = :songId")
    suspend fun clearSongStatsHistory(songId: Long)

    @Query("UPDATE song_stats SET totalListens = 0 WHERE songId = :songId")
    suspend fun clearSongStatsListenCount(songId: Long)

    @Query("UPDATE songs SET hasArtwork = 0, artworkExtracted = 0, extractedAt = 0, artworkFailCount = 0 WHERE id = :songId")
    suspend fun resetArtworkExtractionFlagsForSong(songId: Long)

    @Query("UPDATE songs SET customAccentArgb = :argb WHERE id = :songId")
    suspend fun setSongCustomAccentArgb(songId: Long, argb: Long)

    @Query("SELECT * FROM songs WHERE isTrashed = 1 AND trashedAt > 0 AND trashedAt <= :cutoffMs")
    suspend fun getExpiredTrashedSongs(cutoffMs: Long): List<SongEntity>

    @Query(
        "UPDATE songs SET title = :title, artist = :artist, album = :album, genre = :genre, " +
            "year = :year, trackNumber = :trackNumber, albumArtist = :albumArtist, " +
            "bitrate = :bitrate, durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END, " +
            "hasLyrics = CASE WHEN :hasLyrics = 1 THEN 1 ELSE hasLyrics END " +
            "WHERE id = :songId"
    )
    suspend fun updateReindexedSongMetadata(
        songId: Long,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: Int,
        trackNumber: Int,
        albumArtist: String,
        bitrate: Int,
        durationMs: Long,
        hasLyrics: Boolean
    )
}

