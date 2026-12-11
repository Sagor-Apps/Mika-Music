package dev.sagor.mika.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.computeTrackKey

@Entity(
    tableName = "songs",
    indices = [
        Index(value = ["contentUri"], unique = true),
        Index(value = ["albumId"]),
        Index(value = ["artistId"]),
        Index(value = ["folderPath"]),
        Index(value = ["title"]),
        Index(value = ["artist"]),
        Index(value = ["album"]),
        Index(value = ["trackKey"]),
        Index(value = ["artworkExtracted"]),
        Index(value = ["isTrashed"]),
        Index(value = ["isHidden"]),
        Index(value = ["isFavorite"]),
        Index(value = ["lastPlayedAt"]),
        Index(value = ["playCount"]),
        Index(value = ["dateAddedSec"]),
        Index(value = ["isTrashed", "isHidden", "dateAddedSec"]),
        Index(value = ["isTrashed", "isHidden", "lastPlayedAt"]),
        Index(value = ["isTrashed", "isHidden", "playCount", "lastPlayedAt"]),
        Index(value = ["isTrashed", "isHidden", "isFavorite"])
    ]
)
data class SongEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val artistId: Long,
    val durationMs: Long,
    val contentUri: String,
    val filePath: String,
    val folderPath: String,
    val folderName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val trackNumber: Int = 0,
    val year: Int = 0,
    val genre: String = "",
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val isFavorite: Boolean = false,
    val hasLyrics: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long = 0L,
    val isHidden: Boolean = false,
    val mood: String = "",
    val rating: Int = 0,
    val lastPlaybackPositionMs: Long = 0L,
    val trackKey: String = "",
    val albumArtist: String = "",
    val bitrate: Int = 0,
    val hasArtwork: Boolean = false,
    val artworkExtracted: Boolean = false,
    val extractedAt: Long = 0L
) {
    fun toDomain(): Song = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        artistId = artistId,
        durationMs = durationMs,
        contentUri = contentUri,
        filePath = filePath,
        folderPath = folderPath,
        folderName = folderName,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        dateAddedSec = dateAddedSec,
        dateModifiedSec = dateModifiedSec,
        trackNumber = trackNumber,
        year = year,
        genre = genre,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
        isFavorite = isFavorite,
        hasLyrics = hasLyrics,
        isTrashed = isTrashed,
        trashedAt = trashedAt,
        isHidden = isHidden,
        mood = mood,
        rating = rating,
        lastPlaybackPositionMs = lastPlaybackPositionMs,
        trackKey = trackKey.ifBlank { computeTrackKey(filePath = filePath, contentUri = contentUri, id = id) },
        albumArtist = albumArtist,
        bitrate = bitrate,
        hasArtwork = hasArtwork,
        artworkExtracted = artworkExtracted,
        extractedAt = extractedAt
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0L
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    indices = [Index("playlistId"), Index("songId")]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: Long,
    val sortOrder: Int
)

data class PlaylistWithOrderedSongs(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = PlaylistSongCrossRef::class,
            parentColumn = "playlistId",
            entityColumn = "songId"
        )
    )
    val songs: List<SongEntity>
)

@Entity(
    tableName = "play_history",
    indices = [Index(value = ["playedAt"])]
)
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val songId: Long,
    val playedAt: Long
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long
)

@Entity(tableName = "saved_queue")
data class SavedQueueEntity(
    @PrimaryKey val positionIndex: Int,
    val songId: Long
)

@Entity(tableName = "track_tag_overrides")
data class TrackTagOverrideEntity(
    @PrimaryKey val songId: Long,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val year: Int? = null,
    val trackNumber: Int? = null,
    val customArtworkPath: String? = null,
    val artworkCleared: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["contentUri"], unique = true),
        Index(value = ["folderName"]),
        Index(value = ["dateAddedSec"]),
        Index(value = ["lastPlayedAt"])
    ]
)
data class VideoEntity(
    @PrimaryKey val id: String,
    val contentUri: String,
    val title: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val mimeType: String,
    val folderName: String,
    val dateAddedSec: Long,
    val dateModifiedSec: Long = 0L,
    val thumbnailPath: String? = null,
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val isFavorite: Boolean = false,
    val rating: Int = 0,
    val mood: String = ""
) {
    fun toDomain(): dev.sagor.mika.model.VideoItem = dev.sagor.mika.model.VideoItem(
        id = id,
        contentUri = contentUri,
        title = title,
        durationMs = durationMs,
        width = width,
        height = height,
        sizeBytes = sizeBytes,
        mimeType = mimeType,
        folderName = folderName,
        dateAddedSec = dateAddedSec,
        thumbnailPath = thumbnailPath,
        isFavorite = isFavorite,
        rating = rating,
        mood = mood
    )
}


