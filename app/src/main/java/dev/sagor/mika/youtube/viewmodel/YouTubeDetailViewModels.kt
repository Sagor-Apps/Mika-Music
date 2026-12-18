package dev.sagor.mika.youtube.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.sagor.mika.youtube.data.ActiveYouTubeSession
import dev.sagor.mika.youtube.data.YouTubeRepository
import dev.sagor.mika.youtube.data.YouTubeSessionController
import dev.sagor.mika.youtube.model.ChannelDetailData
import dev.sagor.mika.youtube.model.ChannelTab
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistItem
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import dev.sagor.mika.youtube.model.PlaylistSortOrder
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.WatchDetailData
import dev.sagor.mika.youtube.model.YouTubeLibrarySnapshot
import dev.sagor.mika.youtube.model.YouTubeUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class YouTubeChannelViewModel(
    private val channelId: String,
    private val repository: YouTubeRepository
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = repository.isOnline
    val userPlaylists: StateFlow<List<Playlist>> = repository.observeUserPlaylists()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedTab = MutableStateFlow(ChannelTab.VIDEOS)
    val selectedTab: StateFlow<ChannelTab> = _selectedTab.asStateFlow()

    private val _state = MutableStateFlow<YouTubeUiState<ChannelDetailData>>(YouTubeUiState.Loading)
    val state: StateFlow<YouTubeUiState<ChannelDetailData>> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(forceRefresh = false)
    }

    fun selectTab(tab: ChannelTab) {
        _selectedTab.value = tab
    }

    fun retry() {
        load(forceRefresh = true)
    }

    fun toggleSubscribe() {
        viewModelScope.launch {
            val nowSubscribed = repository.toggleSubscribe(channelId)
            val current = _state.value
            if (current is YouTubeUiState.Success) {
                _state.value = current.copy(
                    data = current.data.copy(
                        channel = current.data.channel.copy(isSubscribed = nowSubscribed)
                    )
                )
            }
        }
    }

    fun toggleWatchLater(video: Video) {
        viewModelScope.launch { repository.toggleWatchLater(video) }
    }

    fun addVideoToPlaylist(playlistId: String, video: Video) {
        viewModelScope.launch { repository.addVideoToPlaylist(playlistId, video) }
    }

    fun createPlaylistAndAdd(title: String, privacy: PlaylistPrivacy, video: Video) {
        viewModelScope.launch {
            val pl = repository.createPlaylist(title, "", privacy)
            repository.addVideoToPlaylist(pl.id, video)
        }
    }

    private fun load(forceRefresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            repository.observeChannelDetail(channelId, forceRefresh).collect {
                _state.value = it
            }
        }
    }

    class Factory(
        private val channelId: String,
        private val repository: YouTubeRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return YouTubeChannelViewModel(channelId, repository) as T
        }
    }
}

class YouTubePlaylistDetailViewModel(
    private val playlistId: String,
    private val repository: YouTubeRepository
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = repository.isOnline
    val allUserPlaylists: StateFlow<List<Playlist>> = repository.observeUserPlaylists()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _playlistState = MutableStateFlow<YouTubeUiState<Playlist>>(YouTubeUiState.Loading)
    val playlistState: StateFlow<YouTubeUiState<Playlist>> = _playlistState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(PlaylistSortOrder.MANUAL)
    val sortOrder: StateFlow<PlaylistSortOrder> = _sortOrder.asStateFlow()

    private val _selectedItemIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedItemIds: StateFlow<Set<String>> = _selectedItemIds.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<YouTubeSnackbarEvent>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<YouTubeSnackbarEvent> = _snackbarEvents.asSharedFlow()

    val visibleItems: StateFlow<List<PlaylistItem>> = combine(
        _playlistState,
        _searchQuery,
        _sortOrder
    ) { state, query, sort ->
        val items = (state as? YouTubeUiState.Success)?.data?.items.orEmpty()
        val filtered = if (query.isBlank()) {
            items
        } else {
            val q = query.trim().lowercase()
            items.filter {
                it.video.title.lowercase().contains(q) ||
                    it.video.channelName.lowercase().contains(q)
            }
        }
        when (sort) {
            PlaylistSortOrder.MANUAL -> filtered.sortedBy { it.position }
            PlaylistSortOrder.DATE_ADDED -> filtered.sortedByDescending { it.addedAt }
            PlaylistSortOrder.TITLE -> filtered.sortedBy { it.video.title.lowercase() }
            PlaylistSortOrder.DURATION -> filtered.sortedByDescending { it.video.durationSec }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var detailJob: Job? = null

    init {
        load(forceRefresh = false)
        viewModelScope.launch {
            repository.observeUserPlaylists().collect { lists ->
                val updated = lists.firstOrNull { it.id == playlistId }
                if (updated != null) {
                    _playlistState.value = YouTubeUiState.Success(
                        data = updated,
                        isFromCache = !isOnline.value,
                        isStale = false
                    )
                }
            }
        }
    }

    fun retry() = load(forceRefresh = true)

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setSortOrder(order: PlaylistSortOrder) {
        _sortOrder.value = order
    }

    fun toggleSelection(itemId: String) {
        val current = _selectedItemIds.value
        _selectedItemIds.value = if (itemId in current) current - itemId else current + itemId
    }

    fun clearSelection() {
        _selectedItemIds.value = emptySet()
    }

    fun selectAllVisible() {
        _selectedItemIds.value = visibleItems.value.map { it.id }.toSet()
    }

    fun rename(newTitle: String) {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newTitle)
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Playlist renamed"))
        }
    }

    fun updateDescription(desc: String) {
        viewModelScope.launch {
            repository.updatePlaylistDescription(playlistId, desc)
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Description updated"))
        }
    }

    fun updatePrivacy(privacy: PlaylistPrivacy) {
        viewModelScope.launch {
            repository.updatePlaylistPrivacy(playlistId, privacy)
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Privacy set to ${privacy.label}"))
        }
    }

    fun duplicate(): Unit {
        viewModelScope.launch {
            val copy = repository.duplicatePlaylist(playlistId)
            if (copy != null) {
                _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Duplicated as \"${copy.title}\""))
            }
        }
    }

    fun mergeFrom(sourcePlaylistId: String) {
        viewModelScope.launch {
            repository.mergePlaylists(sourcePlaylistId, playlistId)
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Playlists merged"))
        }
    }

    fun deletePlaylist(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            onDeleted()
        }
    }

    fun removeDuplicates() {
        val before = (_playlistState.value as? YouTubeUiState.Success)?.data ?: return
        val seenVideoIds = mutableSetOf<String>()
        val duplicateItemIds = mutableSetOf<String>()
        before.items.sortedBy { it.position }.forEach { item ->
            if (!seenVideoIds.add(item.video.id)) {
                duplicateItemIds.add(item.id)
            }
        }
        if (duplicateItemIds.isEmpty()) {
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("No duplicate videos found"))
            return
        }
        viewModelScope.launch {
            repository.removeItemsFromPlaylist(playlistId, duplicateItemIds)
            _selectedItemIds.value = _selectedItemIds.value - duplicateItemIds
            _snackbarEvents.tryEmit(
                YouTubeSnackbarEvent(
                    message = "Removed ${duplicateItemIds.size} duplicate(s)",
                    undoActionLabel = "Undo",
                    onUndo = { repository.restorePlaylistSnapshot(before) }
                )
            )
        }
    }

    fun removeItems(itemIds: Set<String>) {
        val before = (_playlistState.value as? YouTubeUiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.removeItemsFromPlaylist(playlistId, itemIds)
            _selectedItemIds.value = emptySet()
            _snackbarEvents.tryEmit(
                YouTubeSnackbarEvent(
                    message = "Removed ${itemIds.size} item(s)",
                    undoActionLabel = "Undo",
                    onUndo = { repository.restorePlaylistSnapshot(before) }
                )
            )
        }
    }

    fun moveSelectedTo(targetPlaylistId: String) {
        val ids = _selectedItemIds.value
        if (ids.isEmpty()) return
        val before = (_playlistState.value as? YouTubeUiState.Success)?.data ?: return
        val targetBefore = allUserPlaylists.value.firstOrNull { it.id == targetPlaylistId }
        viewModelScope.launch {
            repository.moveItemsToPlaylist(ids, playlistId, targetPlaylistId)
            _selectedItemIds.value = emptySet()
            _snackbarEvents.tryEmit(
                YouTubeSnackbarEvent(
                    message = "Moved ${ids.size} item(s)",
                    undoActionLabel = "Undo",
                    onUndo = {
                        repository.restorePlaylistSnapshot(before)
                        if (targetBefore != null) {
                            repository.restorePlaylistSnapshot(targetBefore)
                        }
                    }
                )
            )
        }
    }

    fun copySelectedTo(targetPlaylistId: String) {
        val ids = _selectedItemIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.copyItemsToPlaylist(ids, playlistId, targetPlaylistId)
            _selectedItemIds.value = emptySet()
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Copied ${ids.size} item(s)"))
        }
    }

    fun persistReorder(orderedIds: List<String>) {
        if (_sortOrder.value != PlaylistSortOrder.MANUAL) {
            _sortOrder.value = PlaylistSortOrder.MANUAL
        }
        viewModelScope.launch {
            repository.reorderPlaylistItems(playlistId, orderedIds)
        }
    }

    private fun load(forceRefresh: Boolean) {
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            repository.observePlaylistDetail(playlistId, forceRefresh).collect {
                _playlistState.value = it
            }
        }
    }

    class Factory(
        private val playlistId: String,
        private val repository: YouTubeRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return YouTubePlaylistDetailViewModel(playlistId, repository) as T
        }
    }
}

class YouTubeWatchViewModel(
    initialVideoId: String,
    private val repository: YouTubeRepository,
    private val sessionController: YouTubeSessionController? = null,
    private val sharedSpeedFlow: StateFlow<Float>? = null
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = repository.isOnline
    val userPlaylists: StateFlow<List<Playlist>> = repository.observeUserPlaylists()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val libraryState: StateFlow<YouTubeLibrarySnapshot> = repository.observeLibrary()
        .stateIn(viewModelScope, SharingStarted.Eagerly, YouTubeLibrarySnapshot())
    val activeSession: StateFlow<ActiveYouTubeSession?> = sessionController?.session
        ?: MutableStateFlow(null)

    val settingsState: StateFlow<dev.sagor.mika.youtube.model.YouTubeSettingsState> = repository.settings

    private val _localPlaybackSpeed = MutableStateFlow(
        sharedSpeedFlow?.value?.coerceIn(0.25f, 2.5f)
            ?: sessionController?.session?.value?.playbackSpeed
            ?: 1.0f
    )
    val localPlaybackSpeed: StateFlow<Float> = _localPlaybackSpeed.asStateFlow()

    private val _localLooping = MutableStateFlow(false)
    val localLooping: StateFlow<Boolean> = _localLooping.asStateFlow()

    private val _currentVideoId = MutableStateFlow(initialVideoId)
    val currentVideoId: StateFlow<String> = _currentVideoId.asStateFlow()

    private val _watchState = MutableStateFlow<YouTubeUiState<WatchDetailData>>(YouTubeUiState.Loading)
    val watchState: StateFlow<YouTubeUiState<WatchDetailData>> = _watchState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<YouTubeSnackbarEvent>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<YouTubeSnackbarEvent> = _snackbarEvents.asSharedFlow()

    private var watchJob: Job? = null

    init {
        val speedSource = sharedSpeedFlow ?: sessionController?.sharedSpeedState
        speedSource?.let { flow ->
            viewModelScope.launch {
                flow.collect { speed ->
                    _localPlaybackSpeed.value = speed.coerceIn(0.25f, 2.5f)
                }
            }
        }
        loadVideo(initialVideoId)
    }

    fun playQueueIndex(index: Int) {
        val target = sessionController?.session?.value?.queue?.getOrNull(index) ?: return
        sessionController.playQueueIndex(index)
        loadVideo(target.id)
    }

    fun clearSkippedSponsorBanner() {
        sessionController?.clearSkippedSponsorNotice()
    }

    fun pauseIfNotBackground() {
        if (!settingsState.value.backgroundAudioEnabled && activeSession.value?.isPlaying == true) {
            sessionController?.pause()
        }
    }

    fun openRelatedVideo(videoId: String) {
        flushPendingWrites()
        loadVideo(videoId)
    }

    fun retry() {
        loadVideo(_currentVideoId.value)
    }

    private fun loadVideo(videoId: String) {
        _currentVideoId.value = videoId
        watchJob?.cancel()
        watchJob = viewModelScope.launch {
            var recorded = false
            repository.observeWatchDetail(videoId).collect { state ->
                _watchState.value = state
                if (state is YouTubeUiState.Success && !recorded) {
                    recorded = true
                    val existingResume = state.data.resumePositionMs
                    repository.recordWatch(state.data.video, existingResume)
                    sessionController?.activateVideo(
                        video = state.data.video,
                        relatedVideos = state.data.relatedVideos,
                        resumePositionMs = existingResume,
                        isLiked = state.data.isLiked,
                        autoPlay = false
                    )
                }
            }
        }
    }

    fun togglePlayerPlayPause() {
        val current = (_watchState.value as? YouTubeUiState.Success)?.data ?: return
        val sc = sessionController
        if (sc != null) {
            if (sc.session.value?.video?.id != current.video.id) {
                sc.activateVideo(
                    video = current.video,
                    relatedVideos = current.relatedVideos,
                    resumePositionMs = current.resumePositionMs,
                    isLiked = current.isLiked,
                    autoPlay = true
                )
            } else {
                sc.togglePlayPause()
            }
        } else {
            updateResumePosition(current.resumePositionMs + 15_000L)
        }
    }

    fun seekTo(positionMs: Long) {
        val current = (_watchState.value as? YouTubeUiState.Success)?.data ?: return
        val totalMs = YouTubeSessionController.parseDurationMs(current.video.durationText)
        val clamped = if (totalMs > 0L) positionMs.coerceIn(0L, totalMs) else positionMs.coerceAtLeast(0L)
        val sc = sessionController
        if (sc != null) {
            if (sc.session.value?.video?.id != current.video.id) {
                sc.activateVideo(
                    video = current.video,
                    relatedVideos = current.relatedVideos,
                    resumePositionMs = clamped,
                    isLiked = current.isLiked,
                    autoPlay = false
                )
            } else {
                sc.seekTo(clamped)
            }
        } else {
            updateResumePosition(clamped)
            _watchState.value = YouTubeUiState.Success(current.copy(resumePositionMs = clamped))
        }
    }

    fun seekBy(deltaMs: Long) {
        val current = (_watchState.value as? YouTubeUiState.Success)?.data ?: return
        val sessionPos = if (sessionController?.session?.value?.video?.id == current.video.id) {
            sessionController.session.value?.positionMs ?: current.resumePositionMs
        } else {
            current.resumePositionMs
        }
        seekTo(sessionPos + deltaMs)
    }

    fun skipNext() {
        val current = (_watchState.value as? YouTubeUiState.Success)?.data ?: return
        val nextVid = current.relatedVideos.firstOrNull() ?: return
        openRelatedVideo(nextVid.id)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 2.5f)
        _localPlaybackSpeed.value = clamped
        sessionController?.setPlaybackSpeed(clamped)
        _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Playback speed ${clamped}x"))
    }

    fun setQuality(quality: dev.sagor.mika.youtube.model.YouTubeVideoQuality) {
        sessionController?.setSelectedQuality(quality)
        viewModelScope.launch { repository.updateDefaultQuality(quality) }
        _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Video quality: ${quality.label}"))
    }

    fun toggleLooping() {
        val next = !(sessionController?.session?.value?.isLooping ?: _localLooping.value)
        _localLooping.value = next
        sessionController?.toggleLooping()
        _snackbarEvents.tryEmit(YouTubeSnackbarEvent(if (next) "Loop video enabled" else "Loop video off"))
    }

    fun setAutoplayNext(enabled: Boolean) {
        sessionController?.setAutoplayNext(enabled)
        viewModelScope.launch { repository.updateAutoplayNext(enabled) }
    }

    fun setSleepTimer(minutes: Int?) {
        sessionController?.setSleepTimer(minutes)
        _snackbarEvents.tryEmit(
            YouTubeSnackbarEvent(
                if (minutes == null) "Sleep timer turned off" else "Sleep timer set for $minutes min"
            )
        )
    }

    fun toggleLike() {
        val current = (_watchState.value as? YouTubeUiState.Success)?.data ?: return
        viewModelScope.launch {
            val nowLiked = repository.toggleLike(current.video)
            sessionController?.updateLike(current.video.id, nowLiked)
            val latest = (_watchState.value as? YouTubeUiState.Success)?.data ?: return@launch
            _watchState.value = YouTubeUiState.Success(latest.copy(isLiked = nowLiked))
            _snackbarEvents.tryEmit(
                YouTubeSnackbarEvent(if (nowLiked) "Added to Liked videos" else "Removed from Liked videos")
            )
        }
    }

    fun toggleWatchLater() {
        val current = (_watchState.value as? YouTubeUiState.Success)?.data ?: return
        viewModelScope.launch {
            val nowSaved = repository.toggleWatchLater(current.video)
            val latest = (_watchState.value as? YouTubeUiState.Success)?.data ?: return@launch
            _watchState.value = YouTubeUiState.Success(latest.copy(isInWatchLater = nowSaved))
            _snackbarEvents.tryEmit(
                YouTubeSnackbarEvent(if (nowSaved) "Saved to Watch later" else "Removed from Watch later")
            )
        }
    }

    fun toggleSubscribe() {
        val current = (_watchState.value as? YouTubeUiState.Success)?.data ?: return
        val ch = current.channel ?: return
        viewModelScope.launch {
            val nowSub = repository.toggleSubscribe(ch.id)
            val latest = (_watchState.value as? YouTubeUiState.Success)?.data ?: return@launch
            _watchState.value = YouTubeUiState.Success(
                latest.copy(channel = ch.copy(isSubscribed = nowSub))
            )
        }
    }

    fun addVideoToPlaylist(playlistId: String, video: Video) {
        viewModelScope.launch {
            repository.addVideoToPlaylist(playlistId, video)
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Added to playlist"))
        }
    }

    fun createPlaylistAndAdd(title: String, privacy: PlaylistPrivacy, video: Video) {
        viewModelScope.launch {
            val pl = repository.createPlaylist(title, "", privacy)
            repository.addVideoToPlaylist(pl.id, video)
            _snackbarEvents.tryEmit(YouTubeSnackbarEvent("Added to \"${pl.title}\""))
        }
    }

    fun updateResumePosition(positionMs: Long) {
        val vid = _currentVideoId.value
        repository.updateResumePosition(vid, positionMs)
    }

    fun flushPendingWrites() {
        viewModelScope.launch {
            repository.flushPendingWrites()
        }
    }

    override fun onCleared() {
        super.onCleared()
        flushPendingWrites()
    }

    class Factory(
        private val videoId: String,
        private val repository: YouTubeRepository,
        private val sessionController: YouTubeSessionController? = null,
        private val sharedSpeedFlow: StateFlow<Float>? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return YouTubeWatchViewModel(videoId, repository, sessionController, sharedSpeedFlow) as T
        }
    }
}
