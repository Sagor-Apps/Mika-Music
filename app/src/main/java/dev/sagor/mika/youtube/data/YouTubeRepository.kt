package dev.sagor.mika.youtube.data

import dev.sagor.mika.youtube.model.Account
import dev.sagor.mika.youtube.model.AutoClearOption
import dev.sagor.mika.youtube.model.CacheLimitOption
import dev.sagor.mika.youtube.model.Channel
import dev.sagor.mika.youtube.model.ChannelDetailData
import dev.sagor.mika.youtube.model.HistoryEntry
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import dev.sagor.mika.youtube.model.SearchResultsBundle
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.WatchDetailData
import dev.sagor.mika.youtube.model.YouTubeLibrarySnapshot
import dev.sagor.mika.youtube.model.YouTubeSearchFilter
import dev.sagor.mika.youtube.model.YouTubeSettingsState
import dev.sagor.mika.youtube.model.YouTubeStorageBreakdown
import dev.sagor.mika.youtube.model.YouTubeUiState
import dev.sagor.mika.youtube.model.YouTubeVideoQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface YouTubeRepository {
    val isOnline: StateFlow<Boolean>
    val isWifiConnected: StateFlow<Boolean>
    val settings: StateFlow<YouTubeSettingsState>

    // Home & Feeds
    fun observeHomeFeed(category: String, forceRefresh: Boolean = false): Flow<YouTubeUiState<List<Video>>>

    // Watch
    fun observeWatchDetail(videoId: String): Flow<YouTubeUiState<WatchDetailData>>
    suspend fun recordWatch(video: Video, resumePositionMs: Long = 0L)
    fun updateResumePosition(videoId: String, resumePositionMs: Long)
    suspend fun flushPendingWrites()

    // Channels
    fun observeSubscribedChannels(forceRefresh: Boolean = false): Flow<List<Channel>>
    fun observeChannelDetail(channelId: String, forceRefresh: Boolean = false): Flow<YouTubeUiState<ChannelDetailData>>
    suspend fun toggleSubscribe(channelId: String): Boolean

    // Playlists
    fun observeUserPlaylists(forceRefresh: Boolean = false): Flow<List<Playlist>>
    fun observePlaylistDetail(playlistId: String, forceRefresh: Boolean = false): Flow<YouTubeUiState<Playlist>>
    suspend fun createPlaylist(title: String, description: String = "", privacy: PlaylistPrivacy = PlaylistPrivacy.PRIVATE): Playlist
    suspend fun renamePlaylist(playlistId: String, newTitle: String)
    suspend fun updatePlaylistDescription(playlistId: String, description: String)
    suspend fun updatePlaylistPrivacy(playlistId: String, privacy: PlaylistPrivacy)
    suspend fun deletePlaylist(playlistId: String): Playlist?
    suspend fun restoreDeletedPlaylist(playlist: Playlist)
    suspend fun duplicatePlaylist(playlistId: String): Playlist?
    suspend fun mergePlaylists(sourcePlaylistId: String, targetPlaylistId: String)
    suspend fun addVideoToPlaylist(playlistId: String, video: Video)
    suspend fun removeItemsFromPlaylist(playlistId: String, itemIds: Set<String>)
    suspend fun restorePlaylistSnapshot(playlist: Playlist)
    suspend fun moveItemsToPlaylist(itemIds: Set<String>, fromPlaylistId: String, toPlaylistId: String)
    suspend fun copyItemsToPlaylist(itemIds: Set<String>, fromPlaylistId: String, toPlaylistId: String)
    suspend fun reorderPlaylistItems(playlistId: String, orderedItemIds: List<String>)

    // Library
    fun observeLibrary(): Flow<YouTubeLibrarySnapshot>
    fun observeHistory(): Flow<List<HistoryEntry>>
    suspend fun toggleLike(video: Video): Boolean
    suspend fun toggleWatchLater(video: Video): Boolean
    suspend fun removeHistoryEntry(videoId: String)
    suspend fun restoreHistoryEntry(entry: HistoryEntry)
    suspend fun clearWatchHistory()

    // Search
    fun observeSearchHistory(): Flow<List<String>>
    suspend fun getSearchSuggestions(query: String): List<String>
    fun search(query: String, filter: YouTubeSearchFilter): Flow<YouTubeUiState<SearchResultsBundle>>
    suspend fun commitSearchQuery(query: String)
    suspend fun removeSearchHistoryItem(query: String)
    suspend fun clearSearchHistory()

    // Account
    suspend fun signInWithGoogleAccount(account: Account? = null): Account
    suspend fun signOut(): Account

    // Settings & Cache Storage
    suspend fun updateDefaultQuality(quality: YouTubeVideoQuality)
    suspend fun updateAutoplayNext(enabled: Boolean)
    suspend fun updatePipEnabled(enabled: Boolean)
    suspend fun updateAdFreeEnabled(enabled: Boolean)
    suspend fun updateSponsorBlockEnabled(enabled: Boolean)
    suspend fun updateBackgroundAudioEnabled(enabled: Boolean)
    suspend fun updatePauseWatchHistory(paused: Boolean)
    suspend fun updatePauseSearchHistory(paused: Boolean)
    suspend fun updateMaxCacheSize(option: CacheLimitOption)
    suspend fun updateAutoClearOption(option: AutoClearOption)
    suspend fun updateCacheImagesOnlyOnWifi(onlyWifi: Boolean)
    suspend fun updateSimulateOffline(simulate: Boolean)
    suspend fun updateSimulateSlowOrError(simulate: Boolean)
    suspend fun getStorageBreakdown(): YouTubeStorageBreakdown
    suspend fun clearImagesCache()
    suspend fun clearMetadataCache()
    suspend fun clearAllHistory()
    suspend fun clearEverything()

    // Internal/remote fetch primitives used by CachedYouTubeRepository decorator
    suspend fun fetchFeedRemote(category: String): List<Video>
    suspend fun fetchWatchRemote(videoId: String): WatchDetailData?
    suspend fun fetchSubscribedChannelsRemote(): List<Channel>
    suspend fun fetchChannelDetailRemote(channelId: String): ChannelDetailData?
    suspend fun fetchUserPlaylistsRemote(): List<Playlist>
    suspend fun fetchPlaylistDetailRemote(playlistId: String): Playlist?
    suspend fun fetchSearchRemote(query: String, filter: YouTubeSearchFilter): SearchResultsBundle
}
