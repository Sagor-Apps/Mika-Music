package dev.sagor.mika.youtube.data.newpipe

import android.util.Log
import dev.sagor.mika.youtube.data.LocalYouTubeLibraryStore
import dev.sagor.mika.youtube.data.YouTubeRepository
import dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin
import dev.sagor.mika.youtube.data.auth.InnerTubeAuthClient
import dev.sagor.mika.youtube.model.Account
import dev.sagor.mika.youtube.model.AutoClearOption
import dev.sagor.mika.youtube.model.CacheLimitOption
import dev.sagor.mika.youtube.model.Channel
import dev.sagor.mika.youtube.model.ChannelDetailData
import dev.sagor.mika.youtube.model.HistoryEntry
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistItem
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

/**
 * Production [YouTubeRepository] powered by **NewPipeExtractor** (public metadata, search,
 * channels, playlists, watch detail, suggestions) and [InnerTubeAuthClient] (authenticated
 * home feed, subscriptions, playlists, likes when the user has signed in via WebView).
 *
 * When signed out, account mutations gracefully stay local inside [dev.sagor.mika.youtube.data.cache.CachedYouTubeRepository].
 * Stream URLs are resolved strictly on demand by [NewPipeStreamResolver] and never persisted here.
 */
class NewPipeYouTubeRepository(
    private val sessionLogin: GoogleSessionWebViewLogin? = null,
    private val authClient: InnerTubeAuthClient? = null,
    private val serviceProvider: () -> StreamingService = { NewPipeInit.youTubeService }
) : YouTubeRepository {

    private val _isOnline = MutableStateFlow(true)
    override val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isWifiConnected = MutableStateFlow(true)
    override val isWifiConnected: StateFlow<Boolean> = _isWifiConnected.asStateFlow()

    private val _settings = MutableStateFlow(YouTubeSettingsState())
    override val settings: StateFlow<YouTubeSettingsState> = _settings.asStateFlow()

    private val hasActiveSession: Boolean
        get() {
            val loginActive = sessionLogin?.hasActiveSession() == true
            val clientActive = authClient?.isAuthenticated() == true
            return loginActive && clientActive
        }

    suspend fun fetchSignedInAccount(): Account? {
        val active = hasActiveSession
        Log.d(
            AUTH_LOG_TAG,
            "NewPipeYouTubeRepository.fetchSignedInAccount hasActiveSession=$active " +
                "(sessionLoginPresent=${sessionLogin != null}, authClientPresent=${authClient != null})"
        )
        if (!active) return null
        return runCatching { authClient?.fetchAccountInfo() }
            .onFailure { t ->
                Log.w(AUTH_LOG_TAG, "fetchSignedInAccount failed: ${t.javaClass.simpleName}: ${t.message}")
            }
            .getOrNull()
    }

    // --- Remote Fetch Primitives (called by CachedYouTubeRepository) ---

    override suspend fun fetchFeedRemote(category: String): List<Video> = withContext(Dispatchers.IO) {
        val normalized = category.trim()
        val isHomeDefault = normalized.isEmpty() ||
            normalized.equals("All", ignoreCase = true) ||
            normalized.equals("For You", ignoreCase = true)

        if (isHomeDefault && hasActiveSession) {
            val personalized = runCatching { authClient?.fetchHomeFeed() }.getOrNull()
            if (!personalized.isNullOrEmpty()) return@withContext personalized
        }

        val service = serviceProvider()
        val now = System.currentTimeMillis()
        if (isHomeDefault || normalized.equals("Trending", ignoreCase = true)) {
            val kioskVideos = runCatching {
                val kioskList = service.kioskList
                val handler = kioskList.defaultKioskExtractor.linkHandler
                val kioskInfo = KioskInfo.getInfo(service, handler.url)
                kioskInfo.relatedItems.orEmpty()
                    .filterIsInstance<StreamInfoItem>()
                    .map { mapStreamItem(it, normalized.ifBlank { "Trending" }, now) }
            }.getOrNull()
            if (!kioskVideos.isNullOrEmpty()) return@withContext kioskVideos
        }

        val query = if (isHomeDefault) "music official video" else normalized
        val qh = service.searchQHFactory.fromQuery(query, listOf("videos"), "")
        val search = SearchInfo.getInfo(service, qh)
        search.relatedItems.orEmpty()
            .filterIsInstance<StreamInfoItem>()
            .map { mapStreamItem(it, normalized.ifBlank { "All" }, now) }
    }

    override suspend fun fetchWatchRemote(videoId: String): WatchDetailData? = withContext(Dispatchers.IO) {
        val service = serviceProvider()
        val url = "https://www.youtube.com/watch?v=$videoId"
        val info = StreamInfo.getInfo(service, url)
        val now = System.currentTimeMillis()
        val channelId = LocalYouTubeLibraryStore.extractYouTubeId(info.uploaderUrl, info.uploaderName.orEmpty())
        val isLive = info.streamType == StreamType.LIVE_STREAM ||
            info.streamType == StreamType.AUDIO_LIVE_STREAM
        val durationSec = info.duration.coerceAtLeast(0L).toInt()
        val video = Video(
            id = info.id.ifBlank { videoId },
            title = info.name.orEmpty(),
            channelId = channelId,
            channelName = info.uploaderName.orEmpty().ifBlank { "YouTube" },
            channelAvatarUrl = bestImageUrl(info.uploaderAvatars),
            thumbnailUrl = bestImageUrl(info.thumbnails),
            durationText = if (isLive) "LIVE" else LocalYouTubeLibraryStore.formatDuration(durationSec),
            durationSec = durationSec,
            viewCountText = LocalYouTubeLibraryStore.formatViewCount(info.viewCount),
            timeAgoText = info.textualUploadDate.orEmpty(),
            description = info.description?.content.orEmpty(),
            category = info.category.orEmpty().ifBlank { "YouTube" },
            isLive = isLive,
            cachedAt = now
        )

        val channel = Channel(
            id = channelId,
            name = video.channelName,
            handle = "",
            avatarUrl = video.channelAvatarUrl,
            bannerUrl = "",
            subscriberCountText = LocalYouTubeLibraryStore.formatSubscriberCount(info.uploaderSubscriberCount),
            videoCountText = "",
            isSubscribed = false,
            hasNewVideo = false,
            cachedAt = now
        )

        val related = info.relatedItems.orEmpty()
            .filterIsInstance<StreamInfoItem>()
            .map { mapStreamItem(it, video.category, now) }

        WatchDetailData(
            video = video,
            channel = channel,
            relatedVideos = related,
            isLiked = false,
            isInWatchLater = false,
            resumePositionMs = 0L,
            isFromCache = false,
            isStale = false
        )
    }

    override suspend fun fetchSubscribedChannelsRemote(): List<Channel> = withContext(Dispatchers.IO) {
        if (!hasActiveSession) {
            Log.d(AUTH_LOG_TAG, "fetchSubscribedChannelsRemote skipped: no active session")
            return@withContext emptyList()
        }
        runCatching { authClient?.fetchSubscribedChannels().orEmpty() }
            .onSuccess { Log.d(AUTH_LOG_TAG, "fetchSubscribedChannelsRemote count=${it.size}") }
            .onFailure { Log.w(AUTH_LOG_TAG, "fetchSubscribedChannelsRemote failed: ${it.javaClass.simpleName}: ${it.message}") }
            .getOrDefault(emptyList())
    }

    override suspend fun fetchChannelDetailRemote(channelId: String): ChannelDetailData? =
        withContext(Dispatchers.IO) {
            val service = serviceProvider()
            val url = toChannelUrl(channelId)
            val info = ChannelInfo.getInfo(service, url)
            val now = System.currentTimeMillis()
            val resolvedId = info.id.ifBlank { channelId }
            val channelName = info.name.orEmpty()

            val videos = mutableListOf<Video>()
            val playlists = mutableListOf<Playlist>()

            // Prioritize videos / shorts / live / playlists tabs first
            val sortedTabs = info.tabs.orEmpty().sortedBy { tab ->
                val filter = tab.contentFilters.firstOrNull().orEmpty().lowercase()
                when {
                    filter.contains("video") -> 0
                    filter.contains("playlist") -> 1
                    filter.contains("short") -> 2
                    filter.contains("live") -> 3
                    else -> 4
                }
            }

            sortedTabs.forEach { tab ->
                val filter = tab.contentFilters.firstOrNull().orEmpty().lowercase()
                runCatching {
                    val tabInfo = ChannelTabInfo.getInfo(service, tab)
                    tabInfo.relatedItems.orEmpty().forEach { item ->
                        when (item) {
                            is StreamInfoItem -> if (videos.size < 50) {
                                videos.add(mapStreamItem(item, channelName.ifBlank { "Channel" }, now))
                            }
                            is PlaylistInfoItem -> if (playlists.size < 30) {
                                playlists.add(mapPlaylistItem(item, now))
                            }
                        }
                    }
                }.onFailure { t ->
                    Log.w(CHANNEL_LOG_TAG, "ChannelTabInfo failed for $resolvedId tab=$filter: ${t.javaClass.simpleName}: ${t.message}")
                }
            }

            // Fallback 1: Official YouTube uploads playlist (UC... -> UU...)
            if (videos.isEmpty() && resolvedId.startsWith("UC") && resolvedId.length > 2) {
                val uploadsId = "UU" + resolvedId.removePrefix("UC")
                runCatching {
                    val uploadsInfo = PlaylistInfo.getInfo(service, "https://www.youtube.com/playlist?list=$uploadsId")
                    uploadsInfo.relatedItems.orEmpty()
                        .filterIsInstance<StreamInfoItem>()
                        .take(50)
                        .forEach { stream ->
                            videos.add(mapStreamItem(stream, channelName.ifBlank { "Channel" }, now))
                        }
                    Log.d(CHANNEL_LOG_TAG, "Uploads playlist fallback ($uploadsId) loaded ${videos.size} videos")
                }.onFailure { t ->
                    Log.w(CHANNEL_LOG_TAG, "Uploads playlist fallback ($uploadsId) failed: ${t.javaClass.simpleName}: ${t.message}")
                }
            }

            // Fallback 2: Search videos matching the channel name/handle
            if (videos.isEmpty() && channelName.isNotBlank()) {
                runCatching {
                    val qh = service.searchQHFactory.fromQuery(channelName, listOf("videos"), "")
                    val searchInfo = SearchInfo.getInfo(service, qh)
                    val allStreams = searchInfo.relatedItems.orEmpty().filterIsInstance<StreamInfoItem>()
                    val exactMatches = allStreams.filter { item ->
                        val upId = LocalYouTubeLibraryStore.extractYouTubeId(item.uploaderUrl)
                        upId.equals(resolvedId, ignoreCase = true) ||
                            item.uploaderName.equals(channelName, ignoreCase = true)
                    }
                    val chosen = exactMatches.ifEmpty { allStreams.take(15) }
                    chosen.take(30).forEach { stream ->
                        videos.add(mapStreamItem(stream, channelName, now))
                    }
                    Log.d(CHANNEL_LOG_TAG, "Search fallback for '$channelName' loaded ${videos.size} videos (exact=${exactMatches.size})")
                }.onFailure { t ->
                    Log.w(CHANNEL_LOG_TAG, "Search fallback for '$channelName' failed: ${t.javaClass.simpleName}: ${t.message}")
                }
            }

            val dedupedVideos = videos.distinctBy { it.id }
            val dedupedPlaylists = playlists.distinctBy { it.id }
            val videoCountLabel = when {
                dedupedVideos.isNotEmpty() -> "${dedupedVideos.size} videos"
                else -> ""
            }

            val channel = Channel(
                id = resolvedId,
                name = channelName,
                handle = if (channelId.startsWith("@")) channelId else "",
                avatarUrl = bestImageUrl(info.avatars),
                bannerUrl = bestImageUrl(info.banners),
                subscriberCountText = LocalYouTubeLibraryStore.formatSubscriberCount(info.subscriberCount),
                videoCountText = videoCountLabel,
                isSubscribed = false,
                hasNewVideo = false,
                description = info.description.orEmpty(),
                cachedAt = now
            )

            ChannelDetailData(
                channel = channel,
                videos = dedupedVideos,
                playlists = dedupedPlaylists,
                isFromCache = false,
                isStale = false
            )
        }

    override suspend fun fetchUserPlaylistsRemote(): List<Playlist> = withContext(Dispatchers.IO) {
        if (!hasActiveSession) {
            Log.d(AUTH_LOG_TAG, "fetchUserPlaylistsRemote skipped: no active session")
            return@withContext emptyList()
        }
        runCatching { authClient?.fetchUserPlaylists().orEmpty() }
            .onSuccess { Log.d(AUTH_LOG_TAG, "fetchUserPlaylistsRemote count=${it.size}") }
            .onFailure { Log.w(AUTH_LOG_TAG, "fetchUserPlaylistsRemote failed: ${it.javaClass.simpleName}: ${it.message}") }
            .getOrDefault(emptyList())
    }

    override suspend fun fetchPlaylistDetailRemote(playlistId: String): Playlist? =
        withContext(Dispatchers.IO) {
            if (playlistId.isBlank()) return@withContext null
            var emptyAuthFallback: Playlist? = null
            if (hasActiveSession && (playlistId == "WL" || playlistId == "LL" || playlistId.startsWith("PL"))) {
                val authPl = runCatching { authClient?.fetchPlaylistDetail(playlistId) }.getOrNull()
                if (authPl != null && authPl.items.isNotEmpty()) return@withContext authPl
                emptyAuthFallback = authPl
            }

            val service = serviceProvider()
            val url = "https://www.youtube.com/playlist?list=$playlistId"
            val info = runCatching { PlaylistInfo.getInfo(service, url) }
                .onFailure { t ->
                    Log.w(CHANNEL_LOG_TAG, "PlaylistInfo.getInfo failed for $playlistId: ${t.javaClass.simpleName}: ${t.message}")
                    if (emptyAuthFallback != null) return@withContext emptyAuthFallback
                }
                .getOrThrow()
            val now = System.currentTimeMillis()
            val items = info.relatedItems.orEmpty()
                .filterIsInstance<StreamInfoItem>()
                .mapIndexed { idx, stream ->
                    PlaylistItem(
                        id = "yt_it_${playlistId}_${LocalYouTubeLibraryStore.extractYouTubeId(stream.url, "$idx")}",
                        video = mapStreamItem(stream, "Playlist", now),
                        position = idx,
                        addedAt = now
                    )
                }
            val totalSec = items.sumOf { it.video.durationSec }
            Playlist(
                id = info.id.ifBlank { playlistId },
                title = info.name.orEmpty(),
                description = info.description?.content.orEmpty(),
                coverUrl = bestImageUrl(info.thumbnails).ifBlank {
                    items.firstOrNull()?.video?.thumbnailUrl.orEmpty()
                },
                videoCount = if (info.streamCount > 0) info.streamCount.toInt() else items.size,
                totalDurationText = LocalYouTubeLibraryStore.formatTotalDuration(totalSec),
                privacy = PlaylistPrivacy.PUBLIC,
                isUserOwned = false,
                channelId = LocalYouTubeLibraryStore.extractYouTubeId(info.uploaderUrl),
                channelName = info.uploaderName.orEmpty(),
                createdAt = now,
                updatedAt = now,
                items = items,
                cachedAt = now
            )
        }

    override suspend fun fetchSearchRemote(
        query: String,
        filter: YouTubeSearchFilter
    ): SearchResultsBundle = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            return@withContext SearchResultsBundle(query = "", filter = filter)
        }
        val service = serviceProvider()
        val contentFilters = when (filter) {
            YouTubeSearchFilter.ALL -> listOf("all")
            YouTubeSearchFilter.VIDEOS -> listOf("videos")
            YouTubeSearchFilter.CHANNELS -> listOf("channels")
            YouTubeSearchFilter.PLAYLISTS -> listOf("playlists")
        }
        val qh = service.searchQHFactory.fromQuery(clean, contentFilters, "")
        val info = SearchInfo.getInfo(service, qh)
        val now = System.currentTimeMillis()
        val videos = mutableListOf<Video>()
        val channels = mutableListOf<Channel>()
        val playlists = mutableListOf<Playlist>()

        info.relatedItems.orEmpty().forEach { item: InfoItem ->
            when (item) {
                is StreamInfoItem -> if (filter == YouTubeSearchFilter.ALL || filter == YouTubeSearchFilter.VIDEOS) {
                    videos.add(mapStreamItem(item, "Search", now))
                }
                is ChannelInfoItem -> if (filter == YouTubeSearchFilter.ALL || filter == YouTubeSearchFilter.CHANNELS) {
                    channels.add(mapChannelItem(item, now))
                }
                is PlaylistInfoItem -> if (filter == YouTubeSearchFilter.ALL || filter == YouTubeSearchFilter.PLAYLISTS) {
                    playlists.add(mapPlaylistItem(item, now))
                }
            }
        }

        SearchResultsBundle(
            query = clean,
            filter = filter,
            videos = videos,
            channels = channels,
            playlists = playlists,
            isFromCache = false,
            isStale = false
        )
    }

    override suspend fun getSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        runCatching {
            serviceProvider().suggestionExtractor.suggestionList(clean)
        }.getOrDefault(emptyList())
    }

    // --- Direct Flow pass-throughs (CachedYouTubeRepository owns disk caching) ---

    override fun observeHomeFeed(category: String, forceRefresh: Boolean): Flow<YouTubeUiState<List<Video>>> =
        flow {
            emit(YouTubeUiState.Loading)
            runCatching { fetchFeedRemote(category) }
                .onSuccess { emit(YouTubeUiState.Success(it)) }
                .onFailure { emit(YouTubeUiState.Error(it.message ?: "Failed to load feed")) }
        }

    override fun observeWatchDetail(videoId: String): Flow<YouTubeUiState<WatchDetailData>> =
        flow {
            emit(YouTubeUiState.Loading)
            runCatching { fetchWatchRemote(videoId) }
                .onSuccess { detail ->
                    if (detail != null) emit(YouTubeUiState.Success(detail))
                    else emit(YouTubeUiState.Empty("Video unavailable"))
                }
                .onFailure { emit(YouTubeUiState.Error(it.message ?: "Failed to load video")) }
        }

    override fun observeSubscribedChannels(forceRefresh: Boolean): Flow<List<Channel>> =
        flow { emit(fetchSubscribedChannelsRemote()) }

    override fun observeChannelDetail(channelId: String, forceRefresh: Boolean): Flow<YouTubeUiState<ChannelDetailData>> =
        flow {
            emit(YouTubeUiState.Loading)
            runCatching { fetchChannelDetailRemote(channelId) }
                .onSuccess { detail ->
                    if (detail != null) emit(YouTubeUiState.Success(detail))
                    else emit(YouTubeUiState.Empty("Channel not found"))
                }
                .onFailure { emit(YouTubeUiState.Error(it.message ?: "Failed to load channel")) }
        }

    override fun observeUserPlaylists(forceRefresh: Boolean): Flow<List<Playlist>> =
        flow { emit(fetchUserPlaylistsRemote()) }

    override fun observePlaylistDetail(playlistId: String, forceRefresh: Boolean): Flow<YouTubeUiState<Playlist>> =
        flow {
            emit(YouTubeUiState.Loading)
            runCatching { fetchPlaylistDetailRemote(playlistId) }
                .onSuccess { pl ->
                    if (pl != null) emit(YouTubeUiState.Success(pl))
                    else emit(YouTubeUiState.Empty("Playlist not found"))
                }
                .onFailure { emit(YouTubeUiState.Error(it.message ?: "Failed to load playlist")) }
        }

    override fun search(query: String, filter: YouTubeSearchFilter): Flow<YouTubeUiState<SearchResultsBundle>> =
        flow {
            emit(YouTubeUiState.Loading)
            runCatching { fetchSearchRemote(query, filter) }
                .onSuccess { emit(YouTubeUiState.Success(it)) }
                .onFailure { emit(YouTubeUiState.Error(it.message ?: "Search failed")) }
        }

    // --- Account & Authenticated Mutations (InnerTube when signed in, no-op/local fallback when signed out) ---

    override suspend fun toggleSubscribe(channelId: String): Boolean {
        if (!hasActiveSession) return true
        return runCatching {
            authClient?.setSubscribed(channelId, subscribe = true) == true
        }.getOrDefault(true)
    }

    suspend fun setSubscribedRemote(channelId: String, subscribe: Boolean): Boolean {
        if (!hasActiveSession) return false
        return runCatching {
            authClient?.setSubscribed(channelId, subscribe) == true
        }.getOrDefault(false)
    }

    override suspend fun createPlaylist(
        title: String,
        description: String,
        privacy: PlaylistPrivacy
    ): Playlist {
        val local = LocalYouTubeLibraryStore.createLocalPlaylist(title, description, privacy)
        if (!hasActiveSession) return local
        val remoteId = runCatching {
            authClient?.createPlaylist(title, description, privacy)
        }.getOrNull()
        return if (!remoteId.isNullOrBlank()) local.copy(id = remoteId) else local
    }

    override suspend fun renamePlaylist(playlistId: String, newTitle: String) {
        if (!hasActiveSession) return
        runCatching { authClient?.renamePlaylist(playlistId, newTitle) }
    }

    override suspend fun updatePlaylistDescription(playlistId: String, description: String) {
        if (!hasActiveSession) return
        runCatching { authClient?.updatePlaylistDescription(playlistId, description) }
    }

    override suspend fun updatePlaylistPrivacy(playlistId: String, privacy: PlaylistPrivacy) {
        if (!hasActiveSession) return
        runCatching { authClient?.updatePlaylistPrivacy(playlistId, privacy) }
    }

    override suspend fun deletePlaylist(playlistId: String): Playlist? {
        if (hasActiveSession) {
            runCatching { authClient?.deletePlaylist(playlistId) }
        }
        return null
    }

    override suspend fun restoreDeletedPlaylist(playlist: Playlist) = Unit
    override suspend fun duplicatePlaylist(playlistId: String): Playlist? = null
    override suspend fun mergePlaylists(sourcePlaylistId: String, targetPlaylistId: String) = Unit

    override suspend fun addVideoToPlaylist(playlistId: String, video: Video) {
        if (!hasActiveSession) return
        runCatching { authClient?.addVideoToPlaylist(playlistId, video.id) }
    }

    override suspend fun removeItemsFromPlaylist(playlistId: String, itemIds: Set<String>) {
        if (!hasActiveSession) return
        itemIds.forEach { videoOrItemId ->
            runCatching { authClient?.removeVideoFromPlaylist(playlistId, videoOrItemId) }
        }
    }

    override suspend fun restorePlaylistSnapshot(playlist: Playlist) = Unit
    override suspend fun moveItemsToPlaylist(itemIds: Set<String>, fromPlaylistId: String, toPlaylistId: String) = Unit
    override suspend fun copyItemsToPlaylist(itemIds: Set<String>, fromPlaylistId: String, toPlaylistId: String) = Unit
    override suspend fun reorderPlaylistItems(playlistId: String, orderedItemIds: List<String>) = Unit

    override suspend fun toggleLike(video: Video): Boolean {
        if (!hasActiveSession) return true
        return runCatching { authClient?.setVideoLiked(video.id, like = true) == true }.getOrDefault(true)
    }

    suspend fun setVideoLikedRemote(videoId: String, like: Boolean): Boolean {
        if (!hasActiveSession) return false
        return runCatching { authClient?.setVideoLiked(videoId, like) == true }.getOrDefault(false)
    }

    override suspend fun toggleWatchLater(video: Video): Boolean {
        if (!hasActiveSession) return true
        return runCatching { authClient?.setWatchLater(video.id, add = true) == true }.getOrDefault(true)
    }

    suspend fun setWatchLaterRemote(videoId: String, add: Boolean): Boolean {
        if (!hasActiveSession) return false
        return runCatching { authClient?.setWatchLater(videoId, add) == true }.getOrDefault(false)
    }

    override suspend fun signInWithFakeGoogle(): Account {
        // Real Google login runs via GoogleSessionWebViewLoginDialog and EncryptedCookieJar.
        return fetchSignedInAccount() ?: Account.SignedOut
    }

    override suspend fun signOut(): Account {
        sessionLogin?.signOut(clearWebViewCookies = true)
        return Account.SignedOut
    }

    // --- Unused decorator pass-throughs (implemented by CachedYouTubeRepository) ---
    override suspend fun recordWatch(video: Video, resumePositionMs: Long) = Unit
    override fun updateResumePosition(videoId: String, resumePositionMs: Long) = Unit
    override suspend fun flushPendingWrites() = Unit
    override fun observeLibrary(): Flow<YouTubeLibrarySnapshot> = flow { emit(YouTubeLibrarySnapshot()) }
    override fun observeHistory(): Flow<List<HistoryEntry>> = flow { emit(emptyList()) }
    override suspend fun removeHistoryEntry(videoId: String) = Unit
    override suspend fun restoreHistoryEntry(entry: HistoryEntry) = Unit
    override suspend fun clearWatchHistory() = Unit
    override fun observeSearchHistory(): Flow<List<String>> = flow { emit(emptyList()) }
    override suspend fun commitSearchQuery(query: String) = Unit
    override suspend fun removeSearchHistoryItem(query: String) = Unit
    override suspend fun clearSearchHistory() = Unit
    override suspend fun updateDefaultQuality(quality: YouTubeVideoQuality) = Unit
    override suspend fun updateAutoplayNext(enabled: Boolean) = Unit
    override suspend fun updatePipEnabled(enabled: Boolean) = Unit
    override suspend fun updatePauseWatchHistory(paused: Boolean) = Unit
    override suspend fun updatePauseSearchHistory(paused: Boolean) = Unit
    override suspend fun updateMaxCacheSize(option: CacheLimitOption) = Unit
    override suspend fun updateAutoClearOption(option: AutoClearOption) = Unit
    override suspend fun updateCacheImagesOnlyOnWifi(onlyWifi: Boolean) = Unit
    override suspend fun updateSimulateOffline(simulate: Boolean) = Unit
    override suspend fun updateSimulateSlowOrError(simulate: Boolean) = Unit
    override suspend fun getStorageBreakdown(): YouTubeStorageBreakdown = YouTubeStorageBreakdown()
    override suspend fun clearImagesCache() = Unit
    override suspend fun clearMetadataCache() = Unit
    override suspend fun clearAllHistory() = Unit
    override suspend fun clearEverything() = Unit

    // --- Mapping helpers ---

    private fun mapStreamItem(item: StreamInfoItem, category: String, now: Long): Video {
        val videoId = LocalYouTubeLibraryStore.extractYouTubeId(item.url)
        val isLive = item.streamType == StreamType.LIVE_STREAM ||
            item.streamType == StreamType.AUDIO_LIVE_STREAM
        val durationSec = item.duration.coerceAtLeast(0L).toInt()
        return Video(
            id = videoId,
            title = item.name.orEmpty(),
            channelId = LocalYouTubeLibraryStore.extractYouTubeId(item.uploaderUrl),
            channelName = item.uploaderName.orEmpty().ifBlank { "YouTube" },
            channelAvatarUrl = bestImageUrl(item.uploaderAvatars),
            thumbnailUrl = bestImageUrl(item.thumbnails),
            durationText = if (isLive) "LIVE" else LocalYouTubeLibraryStore.formatDuration(durationSec),
            durationSec = durationSec,
            viewCountText = LocalYouTubeLibraryStore.formatViewCount(item.viewCount),
            timeAgoText = item.textualUploadDate.orEmpty(),
            description = item.shortDescription.orEmpty(),
            category = category,
            isLive = isLive,
            cachedAt = now
        )
    }

    private fun mapChannelItem(item: ChannelInfoItem, now: Long): Channel {
        val id = LocalYouTubeLibraryStore.extractYouTubeId(item.url)
        return Channel(
            id = id,
            name = item.name.orEmpty(),
            handle = if (id.startsWith("@")) id else "",
            avatarUrl = bestImageUrl(item.thumbnails),
            bannerUrl = "",
            subscriberCountText = LocalYouTubeLibraryStore.formatSubscriberCount(item.subscriberCount),
            videoCountText = if (item.streamCount > 0) "${item.streamCount} videos" else "",
            isSubscribed = false,
            hasNewVideo = false,
            description = item.description.orEmpty(),
            cachedAt = now
        )
    }

    private fun mapPlaylistItem(item: PlaylistInfoItem, now: Long): Playlist {
        val id = LocalYouTubeLibraryStore.extractYouTubeId(item.url)
        return Playlist(
            id = id,
            title = item.name.orEmpty(),
            description = "",
            coverUrl = bestImageUrl(item.thumbnails),
            videoCount = item.streamCount.coerceAtLeast(0L).toInt(),
            totalDurationText = "",
            privacy = PlaylistPrivacy.PUBLIC,
            isUserOwned = false,
            channelId = LocalYouTubeLibraryStore.extractYouTubeId(item.uploaderUrl),
            channelName = item.uploaderName.orEmpty(),
            createdAt = now,
            updatedAt = now,
            items = emptyList(),
            cachedAt = now
        )
    }

    private fun bestImageUrl(images: List<Image>?): String {
        if (images.isNullOrEmpty()) return ""
        return images.maxByOrNull { it.width * it.height }?.url
            ?: images.lastOrNull()?.url
            .orEmpty()
    }

    private fun toChannelUrl(channelId: String): String {
        val clean = channelId.trim()
        return when {
            clean.startsWith("http://") || clean.startsWith("https://") -> clean
            clean.startsWith("@") -> "https://www.youtube.com/$clean"
            clean.startsWith("UC") -> "https://www.youtube.com/channel/$clean"
            clean.startsWith("c/") || clean.startsWith("user/") -> "https://www.youtube.com/$clean"
            else -> "https://www.youtube.com/channel/$clean"
        }
    }

    companion object {
        private const val AUTH_LOG_TAG = "YouTubeAuth"
        private const val CHANNEL_LOG_TAG = "YouTubeChannel"
    }
}
