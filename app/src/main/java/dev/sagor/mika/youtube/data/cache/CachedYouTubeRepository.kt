package dev.sagor.mika.youtube.data.cache

import android.util.Log
import dev.sagor.mika.youtube.data.LocalYouTubeLibraryStore
import dev.sagor.mika.youtube.data.YouTubeRepository
import dev.sagor.mika.youtube.data.newpipe.NewPipeYouTubeRepository
import dev.sagor.mika.youtube.data.storage.YouTubeFileStore
import dev.sagor.mika.youtube.data.storage.YouTubeSettingsStore
import dev.sagor.mika.youtube.model.Account
import dev.sagor.mika.youtube.model.AutoClearOption
import dev.sagor.mika.youtube.model.CacheLimitOption
import dev.sagor.mika.youtube.model.CachedChannelDetail
import dev.sagor.mika.youtube.model.CachedFeedBundle
import dev.sagor.mika.youtube.model.CachedSearchBundle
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Decorator wrapping any [YouTubeRepository] (production [NewPipeYouTubeRepository] or test [FakeYouTubeRepository])
 * with disk-backed stale-while-revalidate caching, TTL expiry, offline fallback, LRU eviction,
 * debounced watch history, and an in-memory offline search index backed by cached JSONs.
 */
class CachedYouTubeRepository(
    private val source: YouTubeRepository,
    private val fileStore: YouTubeFileStore,
    private val settingsStore: YouTubeSettingsStore,
    private val connectivityObserver: ConnectivityObserver,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : YouTubeRepository {

    override val isOnline: StateFlow<Boolean> = connectivityObserver.isOnline
    override val isWifiConnected: StateFlow<Boolean> = connectivityObserver.isWifiConnected
    override val settings: StateFlow<YouTubeSettingsState> = settingsStore.state

    private val libraryFlow = MutableStateFlow(YouTubeLibrarySnapshot())
    private val historyFlow = MutableStateFlow<List<HistoryEntry>>(emptyList())
    private val searchHistoryFlow = MutableStateFlow<List<String>>(emptyList())
    private val playlistsFlow = MutableStateFlow<List<Playlist>>(emptyList())
    private val channelsFlow = MutableStateFlow<List<Channel>>(emptyList())

    private val playlistWriteMutex = Mutex()
    private val libraryWriteMutex = Mutex()

    // Lightweight in-memory offline search index kept synced with disk caches
    private val indexedVideos = ConcurrentHashMap<String, Video>()
    private val indexedChannels = ConcurrentHashMap<String, Channel>()
    private val indexedPlaylists = ConcurrentHashMap<String, Playlist>()

    @Volatile
    private var initialized = false
    private val initMutex = Mutex()

    init {
        scope.launch {
            ensureInitialized()
        }
    }

    suspend fun ensureInitialized() {
        if (initialized) return
        initMutex.withLock {
            if (initialized) return
            fileStore.runAutoClear(settingsStore.state.value.autoClearOption.maxAgeMs)
            val purgeFakeData = source.javaClass.simpleName != "FakeYouTubeRepository"
            var lib = fileStore.readLibrarySnapshot()
            var hist = fileStore.readWatchHistory()
            val shist = fileStore.readSearchHistory()
            val plDoc = fileStore.readUserPlaylists()
            var userPlaylists = plDoc?.playlists.orEmpty()
            var cachedVideos = fileStore.readAllCachedVideos()
            var cachedFeeds = fileStore.readAllCachedFeeds()
            var cachedChannels = fileStore.readAllCachedChannels()
            var cachedPlaylists = fileStore.readAllCachedPlaylists()

            if (purgeFakeData) {
                var removedCount = 0
                val cleanSubIds = lib.subscribedChannelIds.filterNot(::isLegacyFakeChannelId).toSet()
                val cleanLiked = lib.likedVideos.filterNot(::isLegacyFakeVideo)
                val cleanWatchLater = lib.watchLaterVideos.filterNot(::isLegacyFakeVideo)
                if (cleanSubIds.size != lib.subscribedChannelIds.size ||
                    cleanLiked.size != lib.likedVideos.size ||
                    cleanWatchLater.size != lib.watchLaterVideos.size
                ) {
                    removedCount += (lib.subscribedChannelIds.size - cleanSubIds.size) +
                        (lib.likedVideos.size - cleanLiked.size) +
                        (lib.watchLaterVideos.size - cleanWatchLater.size)
                    lib = lib.copy(
                        subscribedChannelIds = cleanSubIds,
                        likedVideos = cleanLiked,
                        watchLaterVideos = cleanWatchLater
                    )
                    fileStore.writeLibrarySnapshot(lib)
                }

                val cleanHist = hist.filterNot { isLegacyFakeVideo(it.video) }
                if (cleanHist.size != hist.size) {
                    removedCount += (hist.size - cleanHist.size)
                    hist = cleanHist
                    fileStore.writeWatchHistoryImmediate(hist)
                }

                val fakeUserPlaylists = userPlaylists.filter(::isLegacyFakePlaylist)
                if (fakeUserPlaylists.isNotEmpty()) {
                    removedCount += fakeUserPlaylists.size
                    fakeUserPlaylists.forEach { fileStore.deletePlaylistFile(it.id) }
                    userPlaylists = userPlaylists.filterNot(::isLegacyFakePlaylist)
                    fileStore.writeUserPlaylists(userPlaylists, System.currentTimeMillis())
                }

                val fakeCachedPlaylists = cachedPlaylists.filter(::isLegacyFakePlaylist)
                if (fakeCachedPlaylists.isNotEmpty()) {
                    removedCount += fakeCachedPlaylists.size
                    fakeCachedPlaylists.forEach { fileStore.deletePlaylistFile(it.id) }
                    cachedPlaylists = cachedPlaylists.filterNot(::isLegacyFakePlaylist)
                }

                val fakeChannels = cachedChannels.filter { isLegacyFakeChannel(it.channel) }
                if (fakeChannels.isNotEmpty()) {
                    removedCount += fakeChannels.size
                    fakeChannels.forEach { fileStore.deleteChannelFile(it.channel.id) }
                    cachedChannels = cachedChannels.filterNot { isLegacyFakeChannel(it.channel) }
                }

                val fakeVideos = cachedVideos.filter(::isLegacyFakeVideo)
                if (fakeVideos.isNotEmpty()) {
                    removedCount += fakeVideos.size
                    fakeVideos.forEach { fileStore.deleteVideoFile(it.id) }
                    cachedVideos = cachedVideos.filterNot(::isLegacyFakeVideo)
                }

                val fakeFeeds = cachedFeeds.filter { bundle ->
                    bundle.videos.any(::isLegacyFakeVideo)
                }
                if (fakeFeeds.isNotEmpty()) {
                    removedCount += fakeFeeds.size
                    fakeFeeds.forEach { fileStore.deleteFeedFile(it.category) }
                    cachedFeeds = cachedFeeds.filterNot { bundle -> bundle.videos.any(::isLegacyFakeVideo) }
                }

                if (removedCount > 0) {
                    Log.d(AUTH_LOG_TAG, "Purged $removedCount legacy fake sample item(s) from on-device cache")
                }
            }

            libraryFlow.value = lib
            historyFlow.value = hist
            searchHistoryFlow.value = shist
            if (plDoc != null) {
                playlistsFlow.value = userPlaylists
            }

            // Warm lightweight offline search index from persisted JSONs
            cachedVideos.forEach { indexedVideos[it.id] = it }
            cachedFeeds.forEach { bundle ->
                bundle.videos.forEach { indexedVideos[it.id] = it }
            }
            cachedChannels.forEach { detail ->
                indexedChannels[detail.channel.id] = detail.channel
                detail.videos.forEach { indexedVideos[it.id] = it }
                detail.playlists.forEach { indexedPlaylists[it.id] = it }
            }
            cachedPlaylists.forEach { indexedPlaylists[it.id] = it }
            hist.forEach { indexedVideos[it.video.id] = it.video }
            lib.likedVideos.forEach { indexedVideos[it.id] = it }
            lib.watchLaterVideos.forEach { indexedVideos[it.id] = it }

            channelsFlow.value = applySubscriptionOverrides(
                cachedChannels.map { it.channel }.filter {
                    it.id in lib.subscribedChannelIds || it.isSubscribed
                },
                lib
            )
            initialized = true
        }
    }

    // --- Home Feed ---
    override fun observeHomeFeed(category: String, forceRefresh: Boolean): Flow<YouTubeUiState<List<Video>>> =
        flow {
            ensureInitialized()
            val cached = fileStore.readFeed(category)
            val online = isOnline.value
            val now = System.currentTimeMillis()
            val isFresh = cached != null && (now - cached.cachedAt) < YouTubeCacheConstants.FEED_TTL_MS

            if (cached != null) {
                cached.videos.forEach { indexedVideos[it.id] = it }
                if (cached.videos.isEmpty()) {
                    emit(YouTubeUiState.Empty("No videos saved for $category"))
                } else {
                    emit(YouTubeUiState.Success(cached.videos, isFromCache = true, isStale = !isFresh))
                }
            } else {
                emit(YouTubeUiState.Loading)
            }

            if (!online) {
                if (cached == null) {
                    emit(YouTubeUiState.OfflineNoCache("You're offline and no saved feed is cached yet."))
                }
                return@flow
            }

            if (forceRefresh || !isFresh || cached == null) {
                try {
                    val fresh = source.fetchFeedRemote(category)
                    val stamped = fresh.map { it.copy(cachedAt = System.currentTimeMillis()) }
                    fileStore.writeFeed(CachedFeedBundle(category, stamped, System.currentTimeMillis()))
                    stamped.forEach {
                        indexedVideos[it.id] = it
                        fileStore.writeVideo(it)
                    }
                    enforceCacheBudget()
                    if (stamped.isEmpty()) {
                        emit(YouTubeUiState.Empty("No videos in $category"))
                    } else {
                        emit(YouTubeUiState.Success(stamped, isFromCache = false, isStale = false))
                    }
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    if (cached == null) {
                        emit(YouTubeUiState.Error(t.message ?: "Could not load YouTube feed."))
                    }
                }
            }
        }

    // --- Watch ---
    override fun observeWatchDetail(videoId: String): Flow<YouTubeUiState<WatchDetailData>> = flow {
        ensureInitialized()
        val cachedVideo = fileStore.readVideo(videoId) ?: indexedVideos[videoId]
        val cachedChannel = cachedVideo?.let { fileStore.readChannelDetail(it.channelId)?.channel }
        val lib = libraryFlow.value
        val existingHistory = historyFlow.value.firstOrNull { it.video.id == videoId }

        if (cachedVideo != null) {
            val isFresh = (System.currentTimeMillis() - cachedVideo.cachedAt) < YouTubeCacheConstants.VIDEO_TTL_MS
            val fallbackRelated = indexedVideos.values
                .filter { it.id != videoId }
                .sortedByDescending { it.category == cachedVideo.category }
                .take(6)
            emit(
                YouTubeUiState.Success(
                    data = WatchDetailData(
                        video = cachedVideo,
                        channel = applySubscriptionOverride(cachedChannel, lib),
                        relatedVideos = fallbackRelated,
                        isLiked = lib.likedVideos.any { it.id == videoId },
                        isInWatchLater = lib.watchLaterVideos.any { it.id == videoId },
                        resumePositionMs = existingHistory?.resumePositionMs ?: 0L,
                        isFromCache = true,
                        isStale = !isFresh
                    ),
                    isFromCache = true,
                    isStale = !isFresh
                )
            )
        } else {
            emit(YouTubeUiState.Loading)
        }

        if (!isOnline.value) {
            if (cachedVideo == null) {
                emit(YouTubeUiState.OfflineNoCache("You're offline and this video's details are not saved."))
            }
            return@flow
        }

        try {
            val remote = source.fetchWatchRemote(videoId)
            if (remote == null) {
                if (cachedVideo == null) emit(YouTubeUiState.Empty("Video is unavailable."))
                return@flow
            }
            val now = System.currentTimeMillis()
            val stampedVideo = remote.video.copy(cachedAt = now)
            fileStore.writeVideo(stampedVideo)
            indexedVideos[stampedVideo.id] = stampedVideo
            remote.relatedVideos.forEach { rel ->
                val s = rel.copy(cachedAt = now)
                indexedVideos[s.id] = s
                fileStore.writeVideo(s)
            }
            enforceCacheBudget()

            val currentLib = libraryFlow.value
            val currentHist = historyFlow.value.firstOrNull { it.video.id == videoId }
            emit(
                YouTubeUiState.Success(
                    data = remote.copy(
                        video = stampedVideo,
                        channel = applySubscriptionOverride(remote.channel, currentLib),
                        isLiked = currentLib.likedVideos.any { it.id == videoId },
                        isInWatchLater = currentLib.watchLaterVideos.any { it.id == videoId },
                        resumePositionMs = currentHist?.resumePositionMs ?: 0L,
                        isFromCache = false,
                        isStale = false
                    ),
                    isFromCache = false,
                    isStale = false
                )
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            if (cachedVideo == null) {
                emit(YouTubeUiState.Error(t.message ?: "Failed to load video."))
            }
        }
    }

    override suspend fun recordWatch(video: Video, resumePositionMs: Long) {
        ensureInitialized()
        if (settingsStore.state.value.pauseWatchHistory) return
        val now = System.currentTimeMillis()
        val stamped = video.copy(cachedAt = now)
        indexedVideos[stamped.id] = stamped
        val existingResume = historyFlow.value.firstOrNull { it.video.id == video.id }?.resumePositionMs ?: 0L
        val resolvedResume = if (resumePositionMs > 0L) resumePositionMs else existingResume
        val updated = listOf(HistoryEntry(stamped, now, resolvedResume)) +
            historyFlow.value.filterNot { it.video.id == video.id }
        historyFlow.value = updated.take(YouTubeCacheConstants.MAX_WATCH_HISTORY_ENTRIES)
        fileStore.writeWatchHistoryImmediate(historyFlow.value)
    }

    override fun updateResumePosition(videoId: String, resumePositionMs: Long) {
        if (settingsStore.state.value.pauseWatchHistory) return
        val current = historyFlow.value
        val target = current.firstOrNull { it.video.id == videoId } ?: return
        if (target.resumePositionMs == resumePositionMs) return
        val updated = current.map { entry ->
            if (entry.video.id == videoId) {
                entry.copy(resumePositionMs = resumePositionMs, watchedAt = System.currentTimeMillis())
            } else {
                entry
            }
        }
        historyFlow.value = updated
        fileStore.scheduleWatchHistoryWrite(updated)
    }

    override suspend fun flushPendingWrites() {
        fileStore.flushPendingWrites()
    }

    // --- Channels ---
    override fun observeSubscribedChannels(forceRefresh: Boolean): Flow<List<Channel>> = flow {
        ensureInitialized()
        if (forceRefresh && isOnline.value) {
            refreshSubscribedChannelsInternal()
        }
        val current = channelsFlow.value
        if (current.isEmpty() && isOnline.value && !forceRefresh) {
            refreshSubscribedChannelsInternal()
        }
        channelsFlow.asStateFlow().collect { emit(it) }
    }

    private suspend fun refreshSubscribedChannelsInternal() {
        runCatching { source.fetchSubscribedChannelsRemote() }
            .onSuccess { remote ->
                Log.d(AUTH_LOG_TAG, "refreshSubscribedChannelsInternal fetched=${remote.size}")
                val lib = libraryFlow.value
                val remoteIds = remote.map { it.id }.toSet()
                val merged = if (source is NewPipeYouTubeRepository) {
                    remote.map { it.copy(isSubscribed = true) }
                } else {
                    applySubscriptionOverrides(remote, lib)
                }
                if (source is NewPipeYouTubeRepository && remote.isNotEmpty()) {
                    val updatedLib = lib.copy(subscribedChannelIds = remoteIds)
                    if (updatedLib != lib) {
                        libraryFlow.value = updatedLib
                        fileStore.writeLibrarySnapshot(updatedLib)
                    }
                } else if (lib.subscribedChannelIds.isEmpty() && remote.isNotEmpty()) {
                    val updatedLib = lib.copy(subscribedChannelIds = remote.filter { it.isSubscribed }.map { it.id }.toSet())
                    if (updatedLib != lib) {
                        libraryFlow.value = updatedLib
                        fileStore.writeLibrarySnapshot(updatedLib)
                    }
                }
                if (merged.isNotEmpty() || channelsFlow.value.isEmpty() || source is NewPipeYouTubeRepository) {
                    channelsFlow.value = merged
                }
                remote.forEach { ch ->
                    indexedChannels[ch.id] = ch
                    if (fileStore.readChannelDetail(ch.id) == null) {
                        val detail = runCatching { source.fetchChannelDetailRemote(ch.id) }.getOrNull()
                        if (detail != null) {
                            fileStore.writeChannelDetail(
                                CachedChannelDetail(detail.channel, detail.videos, detail.playlists, System.currentTimeMillis())
                            )
                        }
                    }
                }
            }
            .onFailure { t ->
                Log.w(AUTH_LOG_TAG, "refreshSubscribedChannelsInternal failed: ${t.javaClass.simpleName}: ${t.message}")
            }
    }

    override fun observeChannelDetail(
        channelId: String,
        forceRefresh: Boolean
    ): Flow<YouTubeUiState<ChannelDetailData>> = flow {
        ensureInitialized()
        val cached = fileStore.readChannelDetail(channelId)
        val now = System.currentTimeMillis()
        val isFresh = cached != null && (now - cached.cachedAt) < YouTubeCacheConstants.CHANNEL_TTL_MS
        val lib = libraryFlow.value

        if (cached != null) {
            cached.videos.forEach { indexedVideos[it.id] = it }
            cached.playlists.forEach { indexedPlaylists[it.id] = it }
            val adjusted = ChannelDetailData(
                channel = applySubscriptionOverride(cached.channel, lib) ?: cached.channel,
                videos = cached.videos,
                playlists = cached.playlists,
                isFromCache = true,
                isStale = !isFresh
            )
            emit(YouTubeUiState.Success(adjusted, isFromCache = true, isStale = !isFresh))
        } else {
            emit(YouTubeUiState.Loading)
        }

        if (!isOnline.value) {
            if (cached == null) {
                emit(YouTubeUiState.OfflineNoCache("You're offline and this channel hasn't been saved yet."))
            }
            return@flow
        }

        val hasNoContent = cached != null && cached.videos.isEmpty() && cached.playlists.isEmpty()
        if (forceRefresh || !isFresh || cached == null || hasNoContent) {
            try {
                val remote = source.fetchChannelDetailRemote(channelId)
                if (remote == null) {
                    if (cached == null) emit(YouTubeUiState.Empty("Channel not found."))
                    return@flow
                }
                val ts = System.currentTimeMillis()
                val stampedChannel = remote.channel.copy(cachedAt = ts)
                val stampedVideos = remote.videos.map { it.copy(cachedAt = ts) }
                val stampedPlaylists = remote.playlists.map { it.copy(cachedAt = ts) }
                fileStore.writeChannelDetail(
                    CachedChannelDetail(stampedChannel, stampedVideos, stampedPlaylists, ts)
                )
                indexedChannels[stampedChannel.id] = stampedChannel
                stampedVideos.forEach {
                    indexedVideos[it.id] = it
                    fileStore.writeVideo(it)
                }
                stampedPlaylists.forEach { summaryPl ->
                    val existing = indexedPlaylists[summaryPl.id] ?: fileStore.readPlaylist(summaryPl.id)
                    if (existing != null && existing.items.isNotEmpty()) {
                        // Keep populated playlist detail cache intact instead of clobbering with empty summary.
                        indexedPlaylists[summaryPl.id] = existing
                    } else {
                        // Mark summary-only playlists as stale so opening them always fetches full videos.
                        val staleSummary = if (summaryPl.items.isEmpty()) summaryPl.copy(cachedAt = 0L) else summaryPl
                        indexedPlaylists[staleSummary.id] = staleSummary
                        fileStore.writePlaylist(staleSummary)
                    }
                }
                enforceCacheBudget()

                val latestLib = libraryFlow.value
                emit(
                    YouTubeUiState.Success(
                        data = ChannelDetailData(
                            channel = applySubscriptionOverride(stampedChannel, latestLib) ?: stampedChannel,
                            videos = stampedVideos,
                            playlists = stampedPlaylists,
                            isFromCache = false,
                            isStale = false
                        ),
                        isFromCache = false,
                        isStale = false
                    )
                )
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                if (cached == null) {
                    emit(YouTubeUiState.Error(t.message ?: "Could not load channel."))
                }
            }
        }
    }

    override suspend fun toggleSubscribe(channelId: String): Boolean {
        ensureInitialized()
        return libraryWriteMutex.withLock {
            val lib = libraryFlow.value
            val currentSet = if (lib.subscribedChannelIds.isEmpty()) {
                channelsFlow.value.filter { it.isSubscribed }.map { it.id }.toSet()
            } else {
                lib.subscribedChannelIds
            }
            val nowSubscribed = channelId !in currentSet
            val updatedSet = if (nowSubscribed) currentSet + channelId else currentSet - channelId
            val updatedLib = lib.copy(subscribedChannelIds = updatedSet)
            libraryFlow.value = updatedLib
            fileStore.writeLibrarySnapshot(updatedLib)

            val knownChannel = indexedChannels[channelId]
                ?: fileStore.readChannelDetail(channelId)?.channel
            if (knownChannel != null) {
                val updatedChannel = knownChannel.copy(isSubscribed = nowSubscribed)
                indexedChannels[channelId] = updatedChannel
            }
            val currentList = channelsFlow.value.toMutableList()
            val idx = currentList.indexOfFirst { it.id == channelId }
            if (nowSubscribed) {
                if (idx >= 0) {
                    currentList[idx] = currentList[idx].copy(isSubscribed = true)
                } else if (knownChannel != null) {
                    currentList.add(0, knownChannel.copy(isSubscribed = true))
                }
            } else {
                if (idx >= 0) currentList.removeAt(idx)
            }
            channelsFlow.value = currentList
            if (isOnline.value && source is NewPipeYouTubeRepository) {
                scope.launch { runCatching { source.setSubscribedRemote(channelId, nowSubscribed) } }
            }
            nowSubscribed
        }
    }

    // --- Playlists ---
    override fun observeUserPlaylists(forceRefresh: Boolean): Flow<List<Playlist>> {
        scope.launch {
            ensureInitialized()
            val doc = fileStore.readUserPlaylists()
            val now = System.currentTimeMillis()
            val isFresh = doc != null && (now - doc.cachedAt) < YouTubeCacheConstants.PLAYLIST_TTL_MS
            if (playlistsFlow.value.isEmpty() && doc != null) {
                playlistsFlow.value = doc.playlists
                doc.playlists.forEach { indexedPlaylists[it.id] = it }
            }
            if (isOnline.value && (forceRefresh || doc == null || !isFresh)) {
                refreshUserPlaylistsInternal(forceRefresh = forceRefresh)
            }
        }
        return playlistsFlow.asStateFlow()
    }

    private suspend fun refreshUserPlaylistsInternal(forceRefresh: Boolean) {
        runCatching { source.fetchUserPlaylistsRemote() }
            .onSuccess { remote ->
                Log.d(AUTH_LOG_TAG, "refreshUserPlaylistsInternal fetched=${remote.size} forceRefresh=$forceRefresh")
                playlistWriteMutex.withLock {
                    val existing = fileStore.readUserPlaylists()?.playlists.orEmpty()
                    val merged = when {
                        remote.isEmpty() && !forceRefresh -> existing
                        remote.isEmpty() && source is NewPipeYouTubeRepository -> {
                            existing.filter { it.id.startsWith("yt_pl_") }
                        }
                        existing.isEmpty() -> remote
                        forceRefresh -> {
                            val remoteIds = remote.map { it.id }.toSet()
                            val localOnly = existing.filter { it.id.startsWith("yt_pl_") && it.id !in remoteIds }
                            remote + localOnly
                        }
                        else -> existing
                    }
                    playlistsFlow.value = merged
                    merged.forEach { indexedPlaylists[it.id] = it }
                    if (merged.isNotEmpty() || existing.isNotEmpty()) {
                        fileStore.writeUserPlaylists(merged, System.currentTimeMillis())
                    }
                }
            }
            .onFailure { t ->
                Log.w(AUTH_LOG_TAG, "refreshUserPlaylistsInternal failed: ${t.javaClass.simpleName}: ${t.message}")
            }
    }

    override fun observePlaylistDetail(playlistId: String, forceRefresh: Boolean): Flow<YouTubeUiState<Playlist>> =
        flow {
            ensureInitialized()
            val fromMemory = playlistsFlow.value.firstOrNull { it.id == playlistId }
            val cached = fromMemory ?: fileStore.readPlaylist(playlistId)
            val now = System.currentTimeMillis()
            val isFresh = cached != null && (now - cached.cachedAt) < YouTubeCacheConstants.PLAYLIST_TTL_MS

            if (cached != null) {
                indexedPlaylists[cached.id] = cached
                cached.items.forEach { indexedVideos[it.video.id] = it.video }
                emit(YouTubeUiState.Success(cached, isFromCache = true, isStale = !isFresh))
            } else {
                emit(YouTubeUiState.Loading)
            }

            if (!isOnline.value) {
                if (cached == null) {
                    emit(YouTubeUiState.OfflineNoCache("You're offline and this playlist isn't cached yet."))
                }
                return@flow
            }

            val hasEmptyNonUserPlaylist = cached != null && !cached.isUserOwned && cached.items.isEmpty()
            if (cached == null || (!cached.isUserOwned && (forceRefresh || !isFresh || hasEmptyNonUserPlaylist))) {
                try {
                    val remote = source.fetchPlaylistDetailRemote(playlistId)
                    if (remote == null) {
                        if (cached == null) emit(YouTubeUiState.Empty("Playlist not found."))
                        return@flow
                    }
                    val stamped = remote.copy(cachedAt = System.currentTimeMillis())
                    fileStore.writePlaylist(stamped)
                    indexedPlaylists[stamped.id] = stamped
                    stamped.items.forEach { indexedVideos[it.video.id] = it.video }
                    emit(YouTubeUiState.Success(stamped, isFromCache = false, isStale = false))
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    if (cached == null) {
                        emit(YouTubeUiState.Error(t.message ?: "Failed to load playlist."))
                    }
                }
            }
        }

    override suspend fun createPlaylist(
        title: String,
        description: String,
        privacy: PlaylistPrivacy
    ): Playlist {
        ensureInitialized()
        val now = System.currentTimeMillis()
        val remoteId = if (isOnline.value && source is NewPipeYouTubeRepository) {
            runCatching { source.createPlaylist(title, description, privacy).id }.getOrNull()
        } else null
        val playlist = Playlist(
            id = remoteId?.takeIf { it.isNotBlank() } ?: "yt_pl_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifBlank { "Untitled Playlist" },
            description = description.trim(),
            coverUrl = "",
            videoCount = 0,
            totalDurationText = "0m",
            privacy = privacy,
            isUserOwned = true,
            createdAt = now,
            updatedAt = now,
            items = emptyList(),
            cachedAt = now
        )
        mutateUserPlaylists { list -> listOf(playlist) + list }
        return playlist
    }

    override suspend fun renamePlaylist(playlistId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        mutateUserPlaylist(playlistId) { it.copy(title = clean, updatedAt = System.currentTimeMillis()) }
        if (isOnline.value && source is NewPipeYouTubeRepository) {
            scope.launch { runCatching { source.renamePlaylist(playlistId, clean) } }
        }
    }

    override suspend fun updatePlaylistDescription(playlistId: String, description: String) {
        mutateUserPlaylist(playlistId) { it.copy(description = description.trim(), updatedAt = System.currentTimeMillis()) }
        if (isOnline.value && source is NewPipeYouTubeRepository) {
            scope.launch { runCatching { source.updatePlaylistDescription(playlistId, description.trim()) } }
        }
    }

    override suspend fun updatePlaylistPrivacy(playlistId: String, privacy: PlaylistPrivacy) {
        mutateUserPlaylist(playlistId) { it.copy(privacy = privacy, updatedAt = System.currentTimeMillis()) }
        if (isOnline.value && source is NewPipeYouTubeRepository) {
            scope.launch { runCatching { source.updatePlaylistPrivacy(playlistId, privacy) } }
        }
    }

    override suspend fun deletePlaylist(playlistId: String): Playlist? {
        ensureInitialized()
        var deleted: Playlist? = null
        mutateUserPlaylists { list ->
            deleted = list.firstOrNull { it.id == playlistId }
            list.filterNot { it.id == playlistId }
        }
        if (deleted != null) {
            indexedPlaylists.remove(playlistId)
            fileStore.deletePlaylistFile(playlistId)
            if (isOnline.value && source is NewPipeYouTubeRepository) {
                scope.launch { runCatching { source.deletePlaylist(playlistId) } }
            }
        }
        return deleted
    }

    override suspend fun restoreDeletedPlaylist(playlist: Playlist) {
        ensureInitialized()
        mutateUserPlaylists { list ->
            if (list.any { it.id == playlist.id }) list else listOf(playlist) + list
        }
    }

    override suspend fun duplicatePlaylist(playlistId: String): Playlist? {
        ensureInitialized()
        val sourcePl = playlistsFlow.value.firstOrNull { it.id == playlistId }
            ?: fileStore.readPlaylist(playlistId)
            ?: return null
        val now = System.currentTimeMillis()
        val copy = sourcePl.copy(
            id = "yt_pl_${UUID.randomUUID().toString().take(8)}",
            title = "${sourcePl.title} (Copy)",
            isUserOwned = true,
            createdAt = now,
            updatedAt = now,
            cachedAt = now,
            items = sourcePl.items.mapIndexed { idx, item ->
                item.copy(id = "item_${UUID.randomUUID().toString().take(8)}", position = idx)
            }
        )
        mutateUserPlaylists { list -> listOf(copy) + list }
        return copy
    }

    override suspend fun mergePlaylists(sourcePlaylistId: String, targetPlaylistId: String) {
        if (sourcePlaylistId == targetPlaylistId) return
        ensureInitialized()
        val src = playlistsFlow.value.firstOrNull { it.id == sourcePlaylistId }
            ?: fileStore.readPlaylist(sourcePlaylistId)
            ?: return
        mutateUserPlaylist(targetPlaylistId) { target ->
            val existingVideoIds = target.items.map { it.video.id }.toSet()
            val added = src.items
                .filter { it.video.id !in existingVideoIds }
                .map { item ->
                    PlaylistItem(
                        id = "item_${UUID.randomUUID().toString().take(8)}",
                        video = item.video,
                        position = 0,
                        addedAt = System.currentTimeMillis()
                    )
                }
            recomputePlaylistStats(target.copy(items = target.items + added))
        }
    }

    override suspend fun addVideoToPlaylist(playlistId: String, video: Video) {
        ensureInitialized()
        mutateUserPlaylist(playlistId) { target ->
            if (target.items.any { it.video.id == video.id }) {
                target
            } else {
                val newItem = PlaylistItem(
                    id = "item_${UUID.randomUUID().toString().take(8)}",
                    video = video,
                    position = target.items.size,
                    addedAt = System.currentTimeMillis()
                )
                recomputePlaylistStats(target.copy(items = target.items + newItem))
            }
        }
        if (isOnline.value && source is NewPipeYouTubeRepository) {
            scope.launch { runCatching { source.addVideoToPlaylist(playlistId, video) } }
        }
    }

    override suspend fun removeItemsFromPlaylist(playlistId: String, itemIds: Set<String>) {
        if (itemIds.isEmpty()) return
        val removedVideoIds = playlistsFlow.value.firstOrNull { it.id == playlistId }
            ?.items?.filter { it.id in itemIds }?.map { it.video.id }?.toSet().orEmpty()
        mutateUserPlaylist(playlistId) { target ->
            recomputePlaylistStats(target.copy(items = target.items.filterNot { it.id in itemIds }))
        }
        if (removedVideoIds.isNotEmpty() && isOnline.value && source is NewPipeYouTubeRepository) {
            scope.launch { runCatching { source.removeItemsFromPlaylist(playlistId, removedVideoIds) } }
        }
    }

    override suspend fun restorePlaylistSnapshot(playlist: Playlist) {
        ensureInitialized()
        mutateUserPlaylist(playlist.id) { recomputePlaylistStats(playlist) }
    }

    override suspend fun moveItemsToPlaylist(itemIds: Set<String>, fromPlaylistId: String, toPlaylistId: String) {
        if (itemIds.isEmpty() || fromPlaylistId == toPlaylistId) return
        copyItemsToPlaylist(itemIds, fromPlaylistId, toPlaylistId)
        removeItemsFromPlaylist(fromPlaylistId, itemIds)
    }

    override suspend fun copyItemsToPlaylist(itemIds: Set<String>, fromPlaylistId: String, toPlaylistId: String) {
        if (itemIds.isEmpty()) return
        ensureInitialized()
        val src = playlistsFlow.value.firstOrNull { it.id == fromPlaylistId }
            ?: fileStore.readPlaylist(fromPlaylistId)
            ?: return
        val selectedVideos = src.items.filter { it.id in itemIds }.map { it.video }
        mutateUserPlaylist(toPlaylistId) { target ->
            val existingIds = target.items.map { it.video.id }.toSet()
            val newItems = selectedVideos
                .filter { it.id !in existingIds }
                .map { vid ->
                    PlaylistItem(
                        id = "item_${UUID.randomUUID().toString().take(8)}",
                        video = vid,
                        position = 0,
                        addedAt = System.currentTimeMillis()
                    )
                }
            recomputePlaylistStats(target.copy(items = target.items + newItems))
        }
    }

    override suspend fun reorderPlaylistItems(playlistId: String, orderedItemIds: List<String>) {
        mutateUserPlaylist(playlistId) { target ->
            val map = target.items.associateBy { it.id }
            val reordered = orderedItemIds.mapNotNull { map[it] } +
                target.items.filterNot { it.id in orderedItemIds }
            recomputePlaylistStats(target.copy(items = reordered))
        }
    }

    // --- Library ---
    override fun observeLibrary(): Flow<YouTubeLibrarySnapshot> = libraryFlow.asStateFlow()

    override fun observeHistory(): Flow<List<HistoryEntry>> = historyFlow.asStateFlow()

    override suspend fun toggleLike(video: Video): Boolean {
        ensureInitialized()
        return libraryWriteMutex.withLock {
            val lib = libraryFlow.value
            val exists = lib.likedVideos.any { it.id == video.id }
            val updated = if (exists) {
                lib.copy(likedVideos = lib.likedVideos.filterNot { it.id == video.id })
            } else {
                lib.copy(likedVideos = listOf(video) + lib.likedVideos)
            }
            indexedVideos[video.id] = video
            libraryFlow.value = updated
            fileStore.writeLibrarySnapshot(updated)
            val nowLiked = !exists
            if (isOnline.value && source is NewPipeYouTubeRepository) {
                scope.launch { runCatching { source.setVideoLikedRemote(video.id, nowLiked) } }
            }
            nowLiked
        }
    }

    override suspend fun toggleWatchLater(video: Video): Boolean {
        ensureInitialized()
        return libraryWriteMutex.withLock {
            val lib = libraryFlow.value
            val exists = lib.watchLaterVideos.any { it.id == video.id }
            val updated = if (exists) {
                lib.copy(watchLaterVideos = lib.watchLaterVideos.filterNot { it.id == video.id })
            } else {
                lib.copy(watchLaterVideos = listOf(video) + lib.watchLaterVideos)
            }
            indexedVideos[video.id] = video
            libraryFlow.value = updated
            fileStore.writeLibrarySnapshot(updated)
            val nowSaved = !exists
            if (isOnline.value && source is NewPipeYouTubeRepository) {
                scope.launch { runCatching { source.setWatchLaterRemote(video.id, nowSaved) } }
            }
            nowSaved
        }
    }

    override suspend fun removeHistoryEntry(videoId: String) {
        ensureInitialized()
        val updated = historyFlow.value.filterNot { it.video.id == videoId }
        historyFlow.value = updated
        fileStore.writeWatchHistoryImmediate(updated)
    }

    override suspend fun restoreHistoryEntry(entry: HistoryEntry) {
        ensureInitialized()
        val updated = (listOf(entry) + historyFlow.value.filterNot { it.video.id == entry.video.id })
            .sortedByDescending { it.watchedAt }
        historyFlow.value = updated
        fileStore.writeWatchHistoryImmediate(updated)
    }

    override suspend fun clearWatchHistory() {
        ensureInitialized()
        historyFlow.value = emptyList()
        fileStore.writeWatchHistoryImmediate(emptyList())
    }

    // --- Search ---
    override fun observeSearchHistory(): Flow<List<String>> = searchHistoryFlow.asStateFlow()

    override suspend fun getSearchSuggestions(query: String): List<String> {
        ensureInitialized()
        val q = query.trim().lowercase()
        val historyMatches = if (q.isBlank()) {
            searchHistoryFlow.value
        } else {
            searchHistoryFlow.value.filter { it.lowercase().contains(q) }
        }
        val remoteOrLocal = if (isOnline.value) {
            runCatching { source.getSearchSuggestions(query) }.getOrDefault(emptyList())
        } else {
            (indexedVideos.values.map { it.title } + indexedChannels.values.map { it.name })
                .filter { q.isBlank() || it.lowercase().contains(q) }
        }
        return (historyMatches + remoteOrLocal).distinct().take(8)
    }

    override fun search(query: String, filter: YouTubeSearchFilter): Flow<YouTubeUiState<SearchResultsBundle>> =
        flow {
            ensureInitialized()
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                emit(YouTubeUiState.Empty("Type to search YouTube videos, channels, and playlists"))
                return@flow
            }
            val online = isOnline.value
            val cached = fileStore.readSearchBundle(trimmed, filter)
            val now = System.currentTimeMillis()
            val isFresh = cached != null && (now - cached.cachedAt) < YouTubeCacheConstants.SEARCH_TTL_MS

            if (cached != null) {
                val bundle = SearchResultsBundle(
                    query = trimmed,
                    filter = filter,
                    videos = cached.videos,
                    channels = cached.channels,
                    playlists = cached.playlists,
                    isFromCache = true,
                    isStale = !isFresh
                )
                if (!bundle.isEmpty) {
                    emit(YouTubeUiState.Success(bundle, isFromCache = true, isStale = !isFresh))
                }
            }

            if (!online) {
                val offlineIndexMatches = searchOfflineIndex(trimmed, filter)
                if (!offlineIndexMatches.isEmpty) {
                    emit(YouTubeUiState.Success(offlineIndexMatches, isFromCache = true, isStale = true))
                } else if (cached == null) {
                    emit(
                        YouTubeUiState.OfflineNoCache(
                            "You're offline. No saved results matched \"$trimmed\"."
                        )
                    )
                } else {
                    emit(YouTubeUiState.Empty("No saved results matched \"$trimmed\""))
                }
                return@flow
            }

            if (cached == null || !isFresh) {
                if (cached == null) emit(YouTubeUiState.Loading)
                try {
                    val remote = source.fetchSearchRemote(trimmed, filter)
                    val ts = System.currentTimeMillis()
                    fileStore.writeSearchBundle(
                        CachedSearchBundle(
                            query = trimmed,
                            filter = filter,
                            videos = remote.videos,
                            channels = remote.channels,
                            playlists = remote.playlists,
                            cachedAt = ts
                        )
                    )
                    remote.videos.forEach { indexedVideos[it.id] = it }
                    remote.channels.forEach { indexedChannels[it.id] = it }
                    remote.playlists.forEach { indexedPlaylists[it.id] = it }
                    enforceCacheBudget()
                    if (remote.isEmpty) {
                        emit(YouTubeUiState.Empty("No results found for \"$trimmed\""))
                    } else {
                        emit(YouTubeUiState.Success(remote, isFromCache = false, isStale = false))
                    }
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    val offlineFallback = searchOfflineIndex(trimmed, filter)
                    if (!offlineFallback.isEmpty) {
                        emit(YouTubeUiState.Success(offlineFallback, isFromCache = true, isStale = true))
                    } else if (cached == null) {
                        emit(YouTubeUiState.Error(t.message ?: "Search failed. Tap Retry."))
                    }
                }
            }
        }

    override suspend fun commitSearchQuery(query: String) {
        ensureInitialized()
        if (settingsStore.state.value.pauseSearchHistory) return
        val clean = query.trim()
        if (clean.isEmpty()) return
        val updated = (listOf(clean) + searchHistoryFlow.value.filterNot {
            it.equals(clean, ignoreCase = true)
        }).take(YouTubeCacheConstants.MAX_SEARCH_HISTORY_ENTRIES)
        searchHistoryFlow.value = updated
        fileStore.writeSearchHistory(updated)
    }

    override suspend fun removeSearchHistoryItem(query: String) {
        ensureInitialized()
        val updated = searchHistoryFlow.value.filterNot { it == query }
        searchHistoryFlow.value = updated
        fileStore.writeSearchHistory(updated)
    }

    override suspend fun clearSearchHistory() {
        ensureInitialized()
        searchHistoryFlow.value = emptyList()
        fileStore.writeSearchHistory(emptyList())
    }

    // --- Account (WebView Google session when backed by NewPipeYouTubeRepository) ---
    override suspend fun signInWithFakeGoogle(): Account {
        ensureInitialized()
        Log.d(AUTH_LOG_TAG, "CachedYouTubeRepository.signInWithFakeGoogle() invoked")
        val signedIn = runCatching { source.signInWithFakeGoogle() }
            .onFailure { t ->
                Log.w(AUTH_LOG_TAG, "source.signInWithFakeGoogle() threw ${t.javaClass.simpleName}: ${t.message}")
            }
            .getOrDefault(Account.SignedOut)
        Log.d(AUTH_LOG_TAG, "signInWithFakeGoogle() result isSignedIn=${signedIn.isSignedIn} hasName=${signedIn.name.isNotBlank()}")
        if (signedIn.isSignedIn) {
            libraryWriteMutex.withLock {
                val updated = libraryFlow.value.copy(account = signedIn)
                libraryFlow.value = updated
                fileStore.writeLibrarySnapshot(updated)
            }
            if (isOnline.value) {
                refreshSignedInLibrary()
            }
        }
        return signedIn
    }

    suspend fun refreshSignedInLibrary() {
        ensureInitialized()
        if (!isOnline.value) return
        Log.d(AUTH_LOG_TAG, "Refreshing signed-in channels and playlists")
        refreshSubscribedChannelsInternal()
        refreshUserPlaylistsInternal(forceRefresh = true)
    }

    override suspend fun signOut(): Account {
        ensureInitialized()
        Log.d(AUTH_LOG_TAG, "CachedYouTubeRepository.signOut() invoked")
        runCatching { source.signOut() }
        libraryWriteMutex.withLock {
            val updated = libraryFlow.value.copy(
                account = Account.SignedOut,
                subscribedChannelIds = emptySet()
            )
            libraryFlow.value = updated
            fileStore.writeLibrarySnapshot(updated)
        }
        channelsFlow.value = emptyList()
        if (source is NewPipeYouTubeRepository) {
            playlistWriteMutex.withLock {
                val localOnly = playlistsFlow.value.filter { it.id.startsWith("yt_pl_") }
                playlistsFlow.value = localOnly
                fileStore.writeUserPlaylists(localOnly, System.currentTimeMillis())
            }
        }
        return Account.SignedOut
    }

    // --- Settings & Cache Storage ---
    override suspend fun updateDefaultQuality(quality: YouTubeVideoQuality) = settingsStore.setDefaultQuality(quality)
    override suspend fun updateAutoplayNext(enabled: Boolean) = settingsStore.setAutoplayNext(enabled)
    override suspend fun updatePipEnabled(enabled: Boolean) = settingsStore.setPipEnabled(enabled)
    override suspend fun updatePauseWatchHistory(paused: Boolean) = settingsStore.setPauseWatchHistory(paused)
    override suspend fun updatePauseSearchHistory(paused: Boolean) = settingsStore.setPauseSearchHistory(paused)
    override suspend fun updateMaxCacheSize(option: CacheLimitOption) {
        settingsStore.setMaxCacheSize(option)
        fileStore.enforceCacheLimit(option.bytes)
    }

    override suspend fun updateAutoClearOption(option: AutoClearOption) {
        settingsStore.setAutoClearOption(option)
        fileStore.runAutoClear(option.maxAgeMs)
    }

    override suspend fun updateCacheImagesOnlyOnWifi(onlyWifi: Boolean) = settingsStore.setCacheImagesOnlyOnWifi(onlyWifi)
    override suspend fun updateSimulateOffline(simulate: Boolean) = settingsStore.setSimulateOffline(simulate)
    override suspend fun updateSimulateSlowOrError(simulate: Boolean) = settingsStore.setSimulateSlowOrError(simulate)

    override suspend fun getStorageBreakdown(): YouTubeStorageBreakdown = fileStore.computeStorageBreakdown()

    override suspend fun clearImagesCache() {
        fileStore.clearImages()
    }

    override suspend fun clearMetadataCache() {
        fileStore.clearMetadataCache()
        indexedVideos.clear()
        indexedChannels.clear()
        indexedPlaylists.clear()
    }

    override suspend fun clearAllHistory() {
        fileStore.clearHistory()
        historyFlow.value = emptyList()
        searchHistoryFlow.value = emptyList()
    }

    override suspend fun clearEverything() {
        fileStore.clearEverything()
        historyFlow.value = emptyList()
        searchHistoryFlow.value = emptyList()
        libraryFlow.value = YouTubeLibrarySnapshot()
        playlistsFlow.value = emptyList()
        channelsFlow.value = emptyList()
        indexedVideos.clear()
        indexedChannels.clear()
        indexedPlaylists.clear()
    }

    // Direct source pass-throughs
    override suspend fun fetchFeedRemote(category: String) = source.fetchFeedRemote(category)
    override suspend fun fetchWatchRemote(videoId: String) = source.fetchWatchRemote(videoId)
    override suspend fun fetchSubscribedChannelsRemote() = source.fetchSubscribedChannelsRemote()
    override suspend fun fetchChannelDetailRemote(channelId: String) = source.fetchChannelDetailRemote(channelId)
    override suspend fun fetchUserPlaylistsRemote() = source.fetchUserPlaylistsRemote()
    override suspend fun fetchPlaylistDetailRemote(playlistId: String) = source.fetchPlaylistDetailRemote(playlistId)
    override suspend fun fetchSearchRemote(query: String, filter: YouTubeSearchFilter) =
        source.fetchSearchRemote(query, filter)

    // --- Helpers ---
    private suspend fun enforceCacheBudget() {
        fileStore.enforceCacheLimit(settingsStore.state.value.maxCacheSize.bytes)
    }

    private suspend fun mutateUserPlaylists(transform: (List<Playlist>) -> List<Playlist>) {
        playlistWriteMutex.withLock {
            val base = if (playlistsFlow.value.isNotEmpty()) {
                playlistsFlow.value
            } else {
                fileStore.readUserPlaylists()?.playlists ?: emptyList()
            }
            val updated = transform(base)
            playlistsFlow.value = updated
            updated.forEach { indexedPlaylists[it.id] = it }
            fileStore.writeUserPlaylists(updated, System.currentTimeMillis())
        }
    }

    private suspend fun mutateUserPlaylist(playlistId: String, transform: (Playlist) -> Playlist) {
        mutateUserPlaylists { list ->
            val idx = list.indexOfFirst { it.id == playlistId }
            if (idx >= 0) {
                list.toMutableList().apply { set(idx, transform(list[idx])) }
            } else {
                val diskPl = indexedPlaylists[playlistId]
                if (diskPl != null) {
                    val updated = transform(diskPl)
                    list + updated
                } else {
                    list
                }
            }
        }
    }

    private fun recomputePlaylistStats(playlist: Playlist): Playlist {
        val reindexed = playlist.items.mapIndexed { idx, item -> item.copy(position = idx) }
        val totalSec = reindexed.sumOf { it.video.durationSec }
        val cover = reindexed.firstOrNull()?.video?.thumbnailUrl ?: playlist.coverUrl
        return playlist.copy(
            items = reindexed,
            videoCount = reindexed.size,
            totalDurationText = LocalYouTubeLibraryStore.formatTotalDuration(totalSec),
            coverUrl = cover,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun searchOfflineIndex(query: String, filter: YouTubeSearchFilter): SearchResultsBundle {
        val q = query.trim().lowercase()
        val vids = if (filter == YouTubeSearchFilter.ALL || filter == YouTubeSearchFilter.VIDEOS) {
            indexedVideos.values.filter {
                it.title.lowercase().contains(q) ||
                    it.channelName.lowercase().contains(q) ||
                    it.category.lowercase().contains(q)
            }.toList()
        } else emptyList()
        val chs = if (filter == YouTubeSearchFilter.ALL || filter == YouTubeSearchFilter.CHANNELS) {
            indexedChannels.values.filter {
                it.name.lowercase().contains(q) || it.handle.lowercase().contains(q)
            }.toList()
        } else emptyList()
        val pls = if (filter == YouTubeSearchFilter.ALL || filter == YouTubeSearchFilter.PLAYLISTS) {
            indexedPlaylists.values.filter {
                it.title.lowercase().contains(q) || it.description.lowercase().contains(q)
            }.toList()
        } else emptyList()
        return SearchResultsBundle(
            query = query,
            filter = filter,
            videos = vids,
            channels = chs,
            playlists = pls,
            isFromCache = true,
            isStale = true
        )
    }

    private fun applySubscriptionOverride(channel: Channel?, lib: YouTubeLibrarySnapshot): Channel? {
        if (channel == null) return null
        return if (lib.subscribedChannelIds.isEmpty()) {
            channel
        } else {
            channel.copy(isSubscribed = channel.id in lib.subscribedChannelIds)
        }
    }

    private fun applySubscriptionOverrides(channels: List<Channel>, lib: YouTubeLibrarySnapshot): List<Channel> {
        if (lib.subscribedChannelIds.isEmpty()) return channels
        return channels.map { it.copy(isSubscribed = it.id in lib.subscribedChannelIds) }
    }

    private fun isLegacyFakeChannelId(id: String): Boolean = id in LEGACY_FAKE_CHANNEL_IDS

    private fun isLegacyFakeChannel(channel: Channel): Boolean =
        channel.id in LEGACY_FAKE_CHANNEL_IDS ||
            channel.avatarUrl.contains(LEGACY_FAKE_HOST, ignoreCase = true) ||
            channel.bannerUrl.contains(LEGACY_FAKE_HOST, ignoreCase = true)

    private fun isLegacyFakePlaylist(playlist: Playlist): Boolean =
        playlist.id in LEGACY_FAKE_PLAYLIST_IDS ||
            playlist.coverUrl.contains(LEGACY_FAKE_HOST, ignoreCase = true) ||
            playlist.items.any { isLegacyFakeVideo(it.video) }

    private fun isLegacyFakeVideo(video: Video): Boolean =
        video.thumbnailUrl.contains(LEGACY_FAKE_HOST, ignoreCase = true) ||
            video.channelAvatarUrl.contains(LEGACY_FAKE_HOST, ignoreCase = true) ||
            video.channelId in LEGACY_FAKE_CHANNEL_IDS

    companion object {
        private const val AUTH_LOG_TAG = "YouTubeAuth"
        private const val LEGACY_FAKE_HOST = "fake.mika.yt"
        private val LEGACY_FAKE_CHANNEL_IDS = setOf(
            "ch_lofi_garden",
            "ch_neon_pulse",
            "ch_acoustic_loft",
            "ch_hifi_journal",
            "ch_midnight_vinyl"
        )
        private val LEGACY_FAKE_PLAYLIST_IDS = setOf(
            "yt_pl_late_night",
            "yt_pl_acoustic",
            "yt_pl_deep_crate"
        )
    }
}
