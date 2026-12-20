package dev.sagor.mika.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import dev.sagor.mika.model.LimitSelectionMode
import dev.sagor.mika.model.MatchType
import dev.sagor.mika.model.RuleGroup
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartSortOption
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.computeTrackKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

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
    val extractedAt: Long = 0L,
    val artworkFailCount: Int = 0,
    val customAccentArgb: Long = 0L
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
        extractedAt = extractedAt,
        customAccentArgb = customAccentArgb
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0L,
    val updatedAt: Long = createdAt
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
        mood = mood,
        lastPositionMs = lastPositionMs
    )
}

private val smartPlaylistJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Serializable
private data class SmartPlaylistExtraConfigDto(
    val sortAscending: Boolean? = null,
    val secondarySortBy: String? = null,
    val secondarySortAscending: Boolean? = null,
    val shuffleResult: Boolean = false,
    val maxDurationMinutes: Int? = null,
    val limitSelectionMode: String = LimitSelectionMode.TOP_BY_SORT.name,
    val isAutoUpdate: Boolean = true,
    val cachedSongIds: List<Long> = emptyList(),
    val includeFolders: List<String> = emptyList(),
    val excludeFolders: List<String> = emptyList(),
    val includeAlbums: List<String> = emptyList(),
    val includeArtists: List<String> = emptyList(),
    val iconKey: String = "magic",
    val accentArgb: Long = 0L,
    val description: String = ""
)

@Entity(
    tableName = "smart_playlists",
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["lastPlayedAt"])
    ]
)
data class SmartPlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val groupMatchType: String = MatchType.ALL.name,
    val groupsJson: String = "[]",
    val trackLimit: Int? = null,
    val sortBy: String = SmartSortOption.DATE_ADDED_DESC.name,
    val createdAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0L,
    val updatedAt: Long = createdAt,
    val extraConfigJson: String = "{}"
) {
    fun toDomain(): SmartPlaylist {
        val parsedMatchType = runCatching { MatchType.valueOf(groupMatchType) }.getOrDefault(MatchType.ALL)
        val parsedSortBy = runCatching { SmartSortOption.valueOf(sortBy) }.getOrDefault(SmartSortOption.DATE_ADDED_DESC)
        val parsedGroups = runCatching {
            smartPlaylistJson.decodeFromString<List<RuleGroup>>(groupsJson)
        }.getOrDefault(emptyList())
        val extra = runCatching {
            smartPlaylistJson.decodeFromString<SmartPlaylistExtraConfigDto>(extraConfigJson)
        }.getOrDefault(SmartPlaylistExtraConfigDto())
        val parsedSecondarySort = extra.secondarySortBy?.let {
            runCatching { SmartSortOption.valueOf(it) }.getOrNull()
        }
        val parsedLimitMode = runCatching { LimitSelectionMode.valueOf(extra.limitSelectionMode) }
            .getOrDefault(LimitSelectionMode.TOP_BY_SORT)
        return SmartPlaylist(
            id = id,
            name = name,
            groupMatchType = parsedMatchType,
            groups = parsedGroups,
            limit = trackLimit,
            sortBy = parsedSortBy,
            createdAt = createdAt,
            lastPlayedAt = lastPlayedAt,
            updatedAt = if (updatedAt > 0L) updatedAt else createdAt,
            sortAscending = extra.sortAscending,
            secondarySortBy = parsedSecondarySort,
            secondarySortAscending = extra.secondarySortAscending,
            shuffleResult = extra.shuffleResult,
            maxDurationMinutes = extra.maxDurationMinutes,
            limitSelectionMode = parsedLimitMode,
            isAutoUpdate = extra.isAutoUpdate,
            cachedSongIds = extra.cachedSongIds,
            includeFolders = extra.includeFolders,
            excludeFolders = extra.excludeFolders,
            includeAlbums = extra.includeAlbums,
            includeArtists = extra.includeArtists,
            iconKey = extra.iconKey.ifBlank { "magic" },
            accentArgb = extra.accentArgb,
            description = extra.description
        )
    }

    companion object {
        fun fromDomain(domain: SmartPlaylist): SmartPlaylistEntity {
            val encodedGroups = smartPlaylistJson.encodeToString(domain.groups)
            val extra = SmartPlaylistExtraConfigDto(
                sortAscending = domain.sortAscending,
                secondarySortBy = domain.secondarySortBy?.name,
                secondarySortAscending = domain.secondarySortAscending,
                shuffleResult = domain.shuffleResult,
                maxDurationMinutes = domain.maxDurationMinutes,
                limitSelectionMode = domain.limitSelectionMode.name,
                isAutoUpdate = domain.isAutoUpdate,
                cachedSongIds = domain.cachedSongIds,
                includeFolders = domain.includeFolders,
                excludeFolders = domain.excludeFolders,
                includeAlbums = domain.includeAlbums,
                includeArtists = domain.includeArtists,
                iconKey = domain.iconKey,
                accentArgb = domain.accentArgb,
                description = domain.description
            )
            return SmartPlaylistEntity(
                id = domain.id,
                name = domain.name,
                groupMatchType = domain.groupMatchType.name,
                groupsJson = encodedGroups,
                trackLimit = domain.limit,
                sortBy = domain.sortBy.name,
                createdAt = domain.createdAt,
                lastPlayedAt = domain.lastPlayedAt,
                updatedAt = domain.updatedAt,
                extraConfigJson = smartPlaylistJson.encodeToString(extra)
            )
        }
    }
}

@Entity(
    tableName = "song_stats",
    indices = [
        Index(value = ["totalListens"]),
        Index(value = ["firstPlayedAt"]),
        Index(value = ["lastPlayedAt"]),
        Index(value = ["favouritedAt"]),
        Index(value = ["playedPercentage"]),
        Index(value = ["sampleRate"]),
        Index(value = ["bitDepth"]),
        Index(value = ["composer"]),
        Index(value = ["format"]),
        Index(value = ["fileName"]),
        Index(value = ["fileExtension"]),
        Index(value = ["isLossless"]),
        Index(value = ["isSingle"]),
        Index(value = ["isExplicit"])
    ]
)
data class SongStatsEntity(
    @PrimaryKey val songId: Long,
    val totalListens: Int = 0,
    val firstPlayedAt: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val favouritedAt: Long = 0L,
    val playedPercentage: Double = 0.0,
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
    val fileName: String = "",
    val fileNameNoExt: String = "",
    val fileExtension: String = "",
    val isLossless: Boolean = false,
    val isSingle: Boolean = false,
    val isExplicit: Boolean = false,
    val lyricsText: String = "",
    val moodsText: String = ""
)

@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "song_text_fts")
data class SongTextFtsEntity(
    @PrimaryKey
    @ColumnInfo(name = "rowid")
    val rowId: Long = 0L,
    val lyricsText: String = "",
    val moodsText: String = ""
)
