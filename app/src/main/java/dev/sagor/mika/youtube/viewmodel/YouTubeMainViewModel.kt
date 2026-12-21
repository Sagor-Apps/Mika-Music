package dev.sagor.mika.youtube.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.sagor.mika.youtube.data.YouTubeRepository
import dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin
import dev.sagor.mika.youtube.data.cache.CachedYouTubeRepository
import dev.sagor.mika.youtube.data.cache.YouTubeCacheConstants
import dev.sagor.mika.youtube.model.Account
import dev.sagor.mika.youtube.model.Channel
import dev.sagor.mika.youtube.model.HistoryEntry
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import dev.sagor.mika.youtube.model.PlaylistsTabSortOrder
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeLibrarySnapshot
import dev.sagor.mika.youtube.model.YouTubeTab
import dev.sagor.mika.youtube.model.YouTubeUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class YouTubeSnackbarEvent(
    val message: String,
    val undoActionLabel: String? = null,
    val onUndo: (suspend () -> Unit)? = null
)

class YouTubeMainViewModel(
    private val repository: YouTubeRepository,
    private val sessionLogin: GoogleSessionWebViewLogin? = null
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = repository.isOnline
    val categories: List<String> = YouTubeCacheConstants.DEFAULT_CATEGORIES

    private val _selectedTab = MutableStateFlow(YouTubeTab.HOME)
    val selectedTab: StateFlow<YouTubeTab> = _selectedTab.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val tabScrollPositions = mutableMapOf<YouTubeTab, Pair<Int, Int>>()

    fun getTabScrollPosition(tab: YouTubeTab): Pair<Int, Int> = tabScrollPositions[tab] ?: (0 to 0)

    fun saveTabScrollPosition(tab: YouTubeTab, index: Int, offset: Int) {
        tabScrollPositions[tab] = index to offset
    }

    private val _homeFeedState = MutableStateFlow<YouTubeUiState<List<Video>>>(YouTubeUiState.Loading)
    val homeFeedState: StateFlow<YouTubeUiState<List<Video>>> = _homeFeedState.asStateFlow()

    private val _isRefreshingHome = MutableStateFlow(false)
    val isRefreshingHome: StateFlow<Boolean> = _isRefreshingHome.asStateFlow()

    private val _playlistSortOrder = MutableStateFlow(PlaylistsTabSortOrder.RECENTLY_ADDED)
    val playlistSortOrder: StateFlow<PlaylistsTabSortOrder> = _playlistSortOrder.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<YouTubeSnackbarEvent>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<YouTubeSnackbarEvent> = _snackbarEvents.asSharedFlow()

    val libraryState: StateFlow<YouTubeLibrarySnapshot> = repository.observeLibrary()
        .stateIn(viewModelScope, SharingStarted.Eagerly, YouTubeLibrarySnapshot())

    val historyState: StateFlow<List<HistoryEntry>> = repository.observeHistory()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val accountState: StateFlow<Account> = libraryState
        .combine(MutableStateFlow(Unit)) { lib, _ -> lib.account }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Account.SignedOut)

    val subscribedChannels: StateFlow<List<Channel>> = repository.observeSubscribedChannels()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val userPlaylists: StateFlow<List<Playlist>> = combine(
        repository.observeUserPlaylists(),
        _playlistSortOrder
    ) { playlists, sortOrder ->
        when (sortOrder) {
            PlaylistsTabSortOrder.RECENTLY_ADDED -> playlists.sortedByDescending { it.updatedAt }
            PlaylistsTabSortOrder.A_TO_Z -> playlists.sortedBy { it.title.lowercase() }
            PlaylistsTabSortOrder.MOST_VIDEOS -> playlists.sortedByDescending { it.videoCount }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _channelUpdatesState = MutableStateFlow<YouTubeUiState<List<Video>>>(YouTubeUiState.Loading)
    val channelUpdatesState: StateFlow<YouTubeUiState<List<Video>>> = _channelUpdatesState.asStateFlow()

    private val _isRefreshingChannelUpdates = MutableStateFlow(false)
    val isRefreshingChannelUpdates: StateFlow<Boolean> = _isRefreshingChannelUpdates.asStateFlow()

    private var feedJob: Job? = null
    private var updatesJob: Job? = null
    private var updatesLoadedOnce: Boolean = false

    init {
        loadHomeFeed(category = _selectedCategory.value, forceRefresh = false)
        if (sessionLogin != null) {
            viewModelScope.launch {
                var lastActive = false
                sessionLogin.sessionActive.collect { active ->
                    if (active && !lastActive) {
                        Log.d("YouTubeAuth", "YouTubeMainViewModel observed sessionActive -> refreshing feed & library")
                        if (!accountState.value.isSignedIn) {
                            repository.signInWithFakeGoogle()
                        } else if (repository is CachedYouTubeRepository) {
                            repository.refreshSignedInLibrary()
                        }
                        loadHomeFeed(category = _selectedCategory.value, forceRefresh = true)
                    }
                    lastActive = active
                }
            }
        }
    }

    fun selectTab(tab: YouTubeTab) {
        _selectedTab.value = tab
    }

    fun selectCategory(category: String) {
        if (_selectedCategory.value == category && _homeFeedState.value is YouTubeUiState.Success) return
        _selectedCategory.value = category
        loadHomeFeed(category = category, forceRefresh = false)
    }

    fun refreshHomeFeed() {
        loadHomeFeed(category = _selectedCategory.value, forceRefresh = true)
    }

    fun retryHomeFeed() {
        loadHomeFeed(category = _selectedCategory.value, forceRefresh = true)
    }

    private fun loadHomeFeed(category: String, forceRefresh: Boolean) {
        feedJob?.cancel()
        feedJob = viewModelScope.launch {
            if (forceRefresh) _isRefreshingHome.value = true
            repository.observeHomeFeed(category, forceRefresh).collect { state ->
                _homeFeedState.value = state
                if (state !is YouTubeUiState.Loading) {
                    _isRefreshingHome.value = false
                }
            }
            _isRefreshingHome.value = false
        }
    }

    fun loadChannelUpdates(forceRefresh: Boolean = false) {
        if (!forceRefresh && updatesLoadedOnce && _channelUpdatesState.value is YouTubeUiState.Success) {
            return
        }
        val channelsSnapshot = subscribedChannels.value
        if (channelsSnapshot.isEmpty()) {
            _channelUpdatesState.value = YouTubeUiState.Empty("Subscribe to channels to see all new uploads here.")
            _isRefreshingChannelUpdates.value = false
            return
        }
        updatesJob?.cancel()
        updatesJob = viewModelScope.launch {
            if (forceRefresh) _isRefreshingChannelUpdates.value = true
            else if (!updatesLoadedOnce) _channelUpdatesState.value = YouTubeUiState.Loading

            try {
                val sem = Semaphore(4)
                val targetChannels = channelsSnapshot.take(12)
                val perChannelVideos: List<List<Video>> = coroutineScope {
                    targetChannels.map { ch ->
                        async {
                            sem.withPermit {
                                val detail = repository.observeChannelDetail(ch.id, forceRefresh = forceRefresh)
                                    .firstOrNull { it !is YouTubeUiState.Loading }
                                (detail as? YouTubeUiState.Success)?.data?.videos.orEmpty().take(5)
                            }
                        }
                    }.awaitAll()
                }
                // Interleave newest videos round-robin so every subscribed channel appears near the top
                val maxDepth = perChannelVideos.maxOfOrNull { it.size } ?: 0
                val merged = mutableListOf<Video>()
                for (i in 0 until maxDepth) {
                    perChannelVideos.forEach { list ->
                        list.getOrNull(i)?.let { merged.add(it) }
                    }
                }
                val unique = merged.distinctBy { it.id }
                updatesLoadedOnce = true
                _channelUpdatesState.value = if (unique.isEmpty()) {
                    YouTubeUiState.Empty("No recent uploads found across your subscribed channels.")
                } else {
                    YouTubeUiState.Success(unique)
                }
            } catch (t: Throwable) {
                Log.w("YouTubeUpdates", "Failed loading channel updates: ${t.message}")
                _channelUpdatesState.value = YouTubeUiState.Error(t.message ?: "Couldn't load channel updates")
            } finally {
                _isRefreshingChannelUpdates.value = false
            }
        }
    }

    fun setPlaylistSortOrder(order: PlaylistsTabSortOrder) {
        _playlistSortOrder.value = order
    }

    fun createPlaylist(title: String, description: String, privacy: PlaylistPrivacy) {
        viewModelScope.launch {
            val created = repository.createPlaylist(title, description, privacy)
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Created \"${created.title}\""))
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            val deleted = repository.deletePlaylist(playlistId) ?: return@launch
            _snackbarEvents.tryEmit(
                YouTubeSnackbarEvent(
                    message = "Deleted \"${deleted.title}\"",
                    undoActionLabel = "Undo",
                    onUndo = { repository.restoreDeletedPlaylist(deleted) }
                )
            )
        }
    }

    fun duplicatePlaylist(playlistId: String) {
        viewModelScope.launch {
            val copy = repository.duplicatePlaylist(playlistId)
            if (copy != null) {
                _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Duplicated as \"${copy.title}\""))
            }
        }
    }

    fun toggleWatchLater(video: Video) {
        viewModelScope.launch {
            val added = repository.toggleWatchLater(video)
            _snackbarEvents.tryEmit(
                YouTubeSnackbarEvent(if (added) "Saved to Watch later" else "Removed from Watch later")
            )
        }
    }

    fun toggleLike(video: Video) {
        viewModelScope.launch {
            val liked = repository.toggleLike(video)
            _snackbarEvents.tryEmit(
                YouTubeSnackbarEvent(if (liked) "Added to Liked videos" else "Removed from Liked videos")
            )
        }
    }

    fun addVideoToPlaylist(playlistId: String, video: Video) {
        viewModelScope.launch {
            repository.addVideoToPlaylist(playlistId, video)
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Added to playlist"))
        }
    }

    fun removeFromHistory(entry: HistoryEntry) {
        viewModelScope.launch {
            repository.removeHistoryEntry(entry.video.id)
            _snackbarEvents.tryEmit(
                YouTubeSnackbarEvent(
                    message = "Removed from watch history",
                    undoActionLabel = "Undo",
                    onUndo = { repository.restoreHistoryEntry(entry) }
                )
            )
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            repository.clearWatchHistory()
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Watch history cleared"))
        }
    }

    fun signInWithGoogle() {
        viewModelScope.launch {
            val acc = repository.signInWithFakeGoogle()
            if (acc.isSignedIn) {
                loadHomeFeed(category = _selectedCategory.value, forceRefresh = true)
            }
            val msg = when {
                acc.isSignedIn -> "Signed in as ${acc.name}"
                sessionLogin?.hasActiveSession() == true -> "Signed in (session active). Profile is still syncing."
                else -> "Could not verify Google session. Please try signing in again."
            }
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent(msg))
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Signed out"))
        }
    }

    class Factory(
        private val repository: YouTubeRepository,
        private val sessionLogin: GoogleSessionWebViewLogin? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return YouTubeMainViewModel(repository, sessionLogin) as T
        }
    }
}
