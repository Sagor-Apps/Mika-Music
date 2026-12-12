package dev.sagor.mika.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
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
    val hasLyrics: Boolean = false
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
        clearAllTagOverrides()
        resetAllSongStates()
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

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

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
                extractedAt = maxOf(oldEntity.extractedAt, newSong.extractedAt)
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
        deleteSongsByIds(listOf(oldSongId))
    }

    // Per-Track Persistent Cache & Extraction
    @Query("SELECT * FROM songs WHERE artworkExtracted = 0 AND isTrashed = 0 ORDER BY dateAddedSec DESC LIMIT :limit")
    suspend fun getTracksNeedingExtraction(limit: Int = 50): List<SongEntity>

    @Query("SELECT COUNT(*) FROM songs WHERE artworkExtracted = 0 AND isTrashed = 0")
    suspend fun countTracksNeedingExtraction(): Int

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
            "extractedAt = :extractedAt " +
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
        hasLyrics: Boolean = false
    )

    @Transaction
    suspend fun applyExtractionBatch(updates: List<TrackExtractionResult>) {
        for (u in updates) {
            updateTrackExtractionMetadata(
                songId = u.songId,
                trackKey = u.trackKey,
                albumArtist = u.albumArtist,
                bitrate = u.bitrate,
                genre = u.genre,
                year = u.year,
                trackNumber = u.trackNumber,
                hasArtwork = u.hasArtwork,
                artworkExtracted = u.artworkExtracted,
                extractedAt = u.extractedAt,
                hasLyrics = u.hasLyrics
            )
        }
    }

    @Query("UPDATE songs SET hasArtwork = 0, artworkExtracted = 0, extractedAt = 0")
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

    @Query("SELECT * FROM videos WHERE contentUri = :contentUri LIMIT 1")
    suspend fun getVideoByUri(contentUri: String): VideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideos(videos: List<VideoEntity>)

    @Query("DELETE FROM videos WHERE contentUri IN (:contentUris)")
    suspend fun deleteVideosByUris(contentUris: List<String>)

    @Query("DELETE FROM videos")
    suspend fun clearAllVideos()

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
}


