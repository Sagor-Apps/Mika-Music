package dev.sagor.mika.youtube.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class PlaylistPrivacy(val label: String) {
    PUBLIC("Public"),
    UNLISTED("Unlisted"),
    PRIVATE("Private")
}

@Serializable
enum class YouTubeTab(val label: String) {
    HOME("Home"),
    CHANNELS("Channels"),
    PLAYLISTS("Playlists"),
    LIBRARY("Library")
}

@Serializable
enum class YouTubeSearchFilter(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    CHANNELS("Channels"),
    PLAYLISTS("Playlists")
}

@Serializable
enum class ChannelTab(val label: String) {
    VIDEOS("Videos"),
    PLAYLISTS("Playlists"),
    ABOUT("About")
}

@Serializable
enum class PlaylistSortOrder(val label: String) {
    MANUAL("Manual"),
    DATE_ADDED("Date added"),
    TITLE("Title"),
    DURATION("Duration")
}

@Serializable
enum class PlaylistsTabSortOrder(val label: String) {
    RECENTLY_ADDED("Recently added"),
    A_TO_Z("A to Z"),
    MOST_VIDEOS("Most videos")
}

@Serializable
enum class YouTubeVideoQuality(val label: String) {
    AUTO("Auto"),
    Q1080P("1080p"),
    Q720P("720p"),
    Q480P("480p"),
    Q360P("360p")
}

@Serializable
enum class CacheLimitOption(val label: String, val bytes: Long) {
    MB_100("100 MB", 100L * 1024L * 1024L),
    MB_250("250 MB", 250L * 1024L * 1024L),
    MB_500("500 MB", 500L * 1024L * 1024L),
    GB_1("1 GB", 1024L * 1024L * 1024L)
}

@Serializable
enum class AutoClearOption(val label: String, val maxAgeMs: Long?) {
    NEVER("Never", null),
    DAYS_7("7 days", 7L * 24L * 60L * 60L * 1000L),
    DAYS_30("30 days", 30L * 24L * 60L * 60L * 1000L),
    DAYS_90("90 days", 90L * 24L * 60L * 60L * 1000L)
}

@Serializable
@Immutable
data class Video(
    val id: String,
    val title: String,
    val channelId: String,
    val channelName: String,
    val channelAvatarUrl: String,
    val thumbnailUrl: String,
    val durationText: String,
    val durationSec: Int = 0,
    val viewCountText: String,
    val timeAgoText: String,
    val description: String,
    val category: String = "Music",
    val isLive: Boolean = false,
    val cachedAt: Long = 0L,
    val schemaVersion: Int = 1
)

@Serializable
@Immutable
data class Channel(
    val id: String,
    val name: String,
    val handle: String,
    val avatarUrl: String,
    val bannerUrl: String,
    val subscriberCountText: String,
    val videoCountText: String,
    val isSubscribed: Boolean,
    val hasNewVideo: Boolean,
    val description: String = "",
    val joinedText: String = "",
    val totalViewsText: String = "",
    val cachedAt: Long = 0L,
    val schemaVersion: Int = 1
)

@Serializable
@Immutable
data class PlaylistItem(
    val id: String,
    val video: Video,
    val position: Int,
    val addedAt: Long
)

@Serializable
@Immutable
data class Playlist(
    val id: String,
    val title: String,
    val description: String,
    val coverUrl: String,
    val videoCount: Int,
    val totalDurationText: String,
    val privacy: PlaylistPrivacy,
    val isUserOwned: Boolean = true,
    val channelId: String = "",
    val channelName: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val items: List<PlaylistItem> = emptyList(),
    val cachedAt: Long = 0L,
    val schemaVersion: Int = 1
)

@Serializable
@Immutable
data class Account(
    val isSignedIn: Boolean,
    val name: String,
    val email: String,
    val avatarUrl: String
) {
    companion object {
        val SignedOut = Account(
            isSignedIn = false,
            name = "Guest",
            email = "",
            avatarUrl = ""
        )
    }
}

@Serializable
@Immutable
data class HistoryEntry(
    val video: Video,
    val watchedAt: Long,
    val resumePositionMs: Long
)

@Serializable
@Immutable
data class YouTubeLibrarySnapshot(
    val history: List<HistoryEntry> = emptyList(),
    val likedVideos: List<Video> = emptyList(),
    val watchLaterVideos: List<Video> = emptyList(),
    val subscribedChannelIds: Set<String> = emptySet(),
    val account: Account = Account.SignedOut,
    val schemaVersion: Int = 1
)

@Serializable
@Immutable
data class CachedFeedBundle(
    val category: String,
    val videos: List<Video>,
    val cachedAt: Long,
    val schemaVersion: Int = 1
)

@Serializable
@Immutable
data class CachedSearchBundle(
    val query: String,
    val filter: YouTubeSearchFilter,
    val videos: List<Video> = emptyList(),
    val channels: List<Channel> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val cachedAt: Long = 0L,
    val schemaVersion: Int = 1
)

@Serializable
@Immutable
data class CachedChannelDetail(
    val channel: Channel,
    val videos: List<Video> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val cachedAt: Long = 0L,
    val schemaVersion: Int = 1
)

@Serializable
@Immutable
data class SearchResultsBundle(
    val query: String,
    val filter: YouTubeSearchFilter,
    val videos: List<Video> = emptyList(),
    val channels: List<Channel> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val isFromCache: Boolean = false,
    val isStale: Boolean = false
) {
    val isEmpty: Boolean
        get() = videos.isEmpty() && channels.isEmpty() && playlists.isEmpty()
}

@Immutable
data class WatchDetailData(
    val video: Video,
    val channel: Channel?,
    val relatedVideos: List<Video>,
    val isLiked: Boolean,
    val isInWatchLater: Boolean,
    val resumePositionMs: Long,
    val isFromCache: Boolean = false,
    val isStale: Boolean = false
)

@Immutable
data class ChannelDetailData(
    val channel: Channel,
    val videos: List<Video>,
    val playlists: List<Playlist>,
    val isFromCache: Boolean = false,
    val isStale: Boolean = false
)

@Immutable
data class YouTubeSettingsState(
    val defaultQuality: YouTubeVideoQuality = YouTubeVideoQuality.AUTO,
    val autoplayNext: Boolean = true,
    val pipEnabled: Boolean = true,
    val adFreeEnabled: Boolean = true,
    val sponsorBlockEnabled: Boolean = true,
    val backgroundAudioEnabled: Boolean = true,
    val pauseWatchHistory: Boolean = false,
    val pauseSearchHistory: Boolean = false,
    val maxCacheSize: CacheLimitOption = CacheLimitOption.MB_250,
    val autoClearOption: AutoClearOption = AutoClearOption.DAYS_30,
    val cacheImagesOnlyOnWifi: Boolean = false,
    val simulateOffline: Boolean = false,
    val simulateSlowOrError: Boolean = false
)

@Immutable
data class YouTubeStorageBreakdown(
    val imagesBytes: Long = 0L,
    val metadataBytes: Long = 0L,
    val historyBytes: Long = 0L,
    val rootPath: String = "",
    val isUsingExternalStorage: Boolean = true
) {
    val totalBytes: Long
        get() = imagesBytes + metadataBytes + historyBytes
}

sealed interface YouTubeUiState<out T> {
    data object Loading : YouTubeUiState<Nothing>
    data class Success<T>(
        val data: T,
        val isFromCache: Boolean = false,
        val isStale: Boolean = false
    ) : YouTubeUiState<T>
    data class Empty(val message: String) : YouTubeUiState<Nothing>
    data class Error(val message: String) : YouTubeUiState<Nothing>
    data class OfflineNoCache(val message: String) : YouTubeUiState<Nothing>
}
