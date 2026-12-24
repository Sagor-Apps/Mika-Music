package dev.sagor.mika.model

import androidx.compose.runtime.Immutable
import java.security.MessageDigest

enum class MainTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres")
}

enum class SortField(val label: String) {
    TITLE("Song name"),
    ARTIST("Artist"),
    ALBUM("Album"),
    GENRE("Genre"),
    DURATION("Duration"),
    YEAR("Release year"),
    TRACK_NUMBER("Track #"),
    FILE_SIZE("File size"),
    DATE_ADDED("Date added"),
    DATE_MODIFIED("Date modified"),
    RATING("Rating"),
    RECENTLY_PLAYED("Recently played"),
    MOST_PLAYED("Most played")
}

enum class SortDirection(val label: String) {
    ASCENDING("Ascending"),
    DESCENDING("Descending")
}

enum class PlaylistSortField(val label: String) {
    NAME("Name"),
    TRACK_COUNT("Track count"),
    DURATION("Total duration"),
    CREATED_AT("Date created"),
    UPDATED_AT("Recently modified"),
    LAST_PLAYED("Recently played"),
    AVG_DURATION("Avg length")
}

enum class FolderSortField(val label: String) {
    NAME("Folder name"),
    TRACK_COUNT("Track count"),
    SUBFOLDER_COUNT("Subfolders"),
    SIZE("Total size"),
    DURATION("Duration")
}

enum class AlbumSortField(val label: String) {
    NAME("Album name"),
    ARTIST("Artist"),
    TRACK_COUNT("Track count"),
    YEAR("Release year"),
    DURATION("Duration")
}

enum class ArtistSortField(val label: String) {
    NAME("Artist name"),
    TRACK_COUNT("Song count"),
    ALBUM_COUNT("Album count"),
    MOST_PLAYED("Most played"),
    DURATION("Duration")
}

enum class GenreSortField(val label: String) {
    NAME("Genre"),
    TRACK_COUNT("Track count"),
    DURATION("Duration"),
    MOST_PLAYED("Most played"),
    AVERAGE_DURATION("Avg length")
}

enum class CollectionType(val title: String, val subtitle: String) {
    FAVORITES("Favorite Songs", "Tracks you've liked"),
    LYRICS("Lyrics Tracks", "Songs with synced or embedded lyrics"),
    RECENTLY_PLAYED("Recently Played", "Your recent listening history"),
    MOST_PLAYED("Most Played", "Your top repeats"),
    RECENTLY_ADDED("Recently Added", "Newest tracks in your library"),
    HISTORY("Play History", "Your full chronological listening log")
}

@Immutable
data class Song(
    val id: Long,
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
    val tagRevision: Long = 0L,
    val trackKey: String = "",
    val albumArtist: String = "",
    val bitrate: Int = 0,
    val hasArtwork: Boolean = false,
    val artworkExtracted: Boolean = false,
    val extractedAt: Long = 0L,
    val customAccentArgb: Long = 0L,
    val isLiveStream: Boolean = false,
    val streamLogoUrl: String = "",
    val radioStationUuid: String = ""
) {
    fun resolvedTrackKey(): String =
        trackKey.ifBlank { computeTrackKey(filePath = filePath, contentUri = contentUri, id = id) }
}

fun computeTrackKey(filePath: String, contentUri: String, id: Long): String {
    val raw = filePath.ifBlank { contentUri }.ifBlank { "id_$id" }
    val digest = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray(Charsets.UTF_8))
    val sb = StringBuilder(digest.size * 2)
    for (b in digest) {
        val i = b.toInt() and 0xFF
        if (i < 16) sb.append('0')
        sb.append(Integer.toHexString(i))
    }
    return sb.toString()
}

object MoodPresets {
    val entries = listOf(
        "Chill",
        "Energetic",
        "Happy",
        "Focus",
        "Sad",
        "Late Night",
        "Workout",
        "Hype"
    )
}

@Immutable
data class Album(
    val id: Long,
    val name: String,
    val artist: String,
    val trackCount: Int,
    val year: Int,
    val representativeSong: Song?
)

@Immutable
data class Artist(
    val id: Long,
    val name: String,
    val songCount: Int,
    val albumCount: Int,
    val representativeSong: Song?
)

@Immutable
data class GenreItem(
    val name: String,
    val songCount: Int,
    val totalDurationMs: Long,
    val representativeSong: Song?
)

@Immutable
data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val lastPlayedAt: Long,
    val songs: List<Song> = emptyList(),
    val updatedAt: Long = createdAt
) {
    val songCount: Int get() = songs.size
    private var cachedTotalDurationMs: Long = -1L
    val totalDurationMs: Long
        get() {
            val cached = cachedTotalDurationMs
            if (cached >= 0L) return cached
            var sum = 0L
            for (i in songs.indices) {
                sum += songs[i].durationMs
            }
            cachedTotalDurationMs = sum
            return sum
        }
}

@Immutable
data class FolderItem(
    val name: String,
    val path: String,
    val songCount: Int,
    val subfolderCount: Int,
    val representativeSong: Song?,
    val totalDurationMs: Long = 0L,
    val totalSizeBytes: Long = 0L,
    val videoCount: Int = 0,
    val representativeVideo: VideoItem? = null
) {
    val totalCount: Int get() = songCount + videoCount
}

/**
 * Normalizes a filesystem folder path so audio and video entries from the same physical folder
 * collapse to one canonical key (leading slash, forward slashes, no duplicate/trailing slashes).
 */
fun normalizeFolderPath(rawPath: String): String {
    val trimmed = rawPath.trim().replace('\\', '/')
    if (trimmed.isEmpty()) return ""
    val collapsed = trimmed.replace(Regex("/+"), "/")
    val withoutTrailing = if (collapsed.length > 1) collapsed.trimEnd('/') else collapsed
    val withLeadingSlash = if (withoutTrailing.startsWith("/")) withoutTrailing else "/$withoutTrailing"
    return when {
        withLeadingSlash.equals("/sdcard", ignoreCase = true) ||
            withLeadingSlash.equals("/storage/self/primary", ignoreCase = true) -> "/storage/emulated/0"
        withLeadingSlash.startsWith("/sdcard/", ignoreCase = true) ->
            "/storage/emulated/0" + withLeadingSlash.substring("/sdcard".length)
        withLeadingSlash.startsWith("/storage/self/primary/", ignoreCase = true) ->
            "/storage/emulated/0" + withLeadingSlash.substring("/storage/self/primary".length)
        else -> withLeadingSlash
    }
}

/**
 * Case-insensitive canonical key for matching physical folders across scanners on Android storage.
 */
fun folderPathCanonicalKey(rawPath: String): String =
    normalizeFolderPath(rawPath).lowercase(java.util.Locale.ROOT)

/**
 * Resolves a video's normalized physical folder path. Falls back to matching a unique audio folder
 * with the same folder name when a video entry has no explicit folderPath, and otherwise places it
 * under `/Videos/<folderName>`.
 */
fun resolveUnifiedVideoFolderPath(
    video: VideoItem,
    uniqueAudioPathByLowerName: Map<String, String> = emptyMap()
): String {
    val explicit = normalizeFolderPath(video.folderPath)
    if (explicit.isNotEmpty()) return explicit
    val fallbackName = video.folderName.trim().ifBlank { "Videos" }
    val matchedAudioPath = uniqueAudioPathByLowerName[fallbackName.lowercase(java.util.Locale.ROOT)]
    return matchedAudioPath ?: normalizeFolderPath("/Videos/$fallbackName")
}

@Immutable
data class LyricWord(
    val timestampMs: Long,
    val text: String,
    val endTimestampMs: Long = 0L
)

@Immutable
data class LyricLine(
    val timestampMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList()
)

@Immutable
data class LyricsData(
    val isSynced: Boolean,
    val lines: List<LyricLine>,
    val sourceLabel: String = ""
)

@Immutable
data class FormatStat(
    val format: String,
    val trackCount: Int,
    val sizeBytes: Long
)

@Immutable
data class ArtistStat(
    val artist: String,
    val trackCount: Int,
    val playCount: Int
)

@Immutable
data class LibraryStats(
    val totalSongs: Int = 0,
    val totalDurationMs: Long = 0L,
    val totalSizeBytes: Long = 0L,
    val favoritesCount: Int = 0,
    val playlistsCount: Int = 0,
    val albumsCount: Int = 0,
    val artistsCount: Int = 0,
    val foldersCount: Int = 0,
    val lyricsCount: Int = 0,
    val trashedCount: Int = 0,
    val hiddenCount: Int = 0,
    val totalPlayEvents: Int = 0,
    val songsPlayedCount: Int = 0,
    val averageDurationMs: Long = 0L,
    val genresCount: Int = 0,
    val totalPlayCountSum: Int = 0,
    val estimatedListeningMs: Long = 0L,
    val topPlayedSongs: List<Song> = emptyList(),
    val topArtists: List<ArtistStat> = emptyList(),
    val formatBreakdown: List<FormatStat> = emptyList(),
    val topGenres: List<GenreItem> = emptyList()
)

fun Song.isVideoTrack(): Boolean = mimeType.startsWith("video/", ignoreCase = true)

@Immutable
data class DailyListeningStat(
    val dayLabel: String,
    val playCount: Int,
    val minutesPlayed: Long
)

@Immutable
data class AnalyticsLeaderRow(
    val title: String,
    val subtitle: String,
    val playCount: Int,
    val durationMs: Long,
    val representativeSong: Song? = null
)

@Immutable
data class ListeningAnalyticsData(
    val totalEventsLast7Days: Int = 0,
    val activeDaysLast7: Int = 0,
    val currentStreakDays: Int = 0,
    val avgDailyMinutes: Long = 0L,
    val discoveryCoveragePct: Int = 0,
    val unplayedTrackCount: Int = 0,
    val repeatLoyaltyRatio: Float = 0f,
    val ratedTracksCount: Int = 0,
    val moodTaggedCount: Int = 0,
    val dailyActivity: List<DailyListeningStat> = emptyList(),
    val topArtistsTable: List<AnalyticsLeaderRow> = emptyList(),
    val topAlbumsTable: List<AnalyticsLeaderRow> = emptyList(),
    val topGenresTable: List<AnalyticsLeaderRow> = emptyList(),
    val topTracksTable: List<AnalyticsLeaderRow> = emptyList()
)

