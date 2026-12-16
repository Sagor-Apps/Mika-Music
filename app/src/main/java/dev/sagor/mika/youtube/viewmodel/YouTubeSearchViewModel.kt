package dev.sagor.mika.youtube.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.sagor.mika.youtube.data.YouTubeRepository
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.SearchResultsBundle
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeSearchFilter
import dev.sagor.mika.youtube.model.YouTubeUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class YouTubeSearchViewModel(
    private val repository: YouTubeRepository
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = repository.isOnline

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _submittedQuery = MutableStateFlow("")
    val submittedQuery: StateFlow<String> = _submittedQuery.asStateFlow()

    private val _activeFilter = MutableStateFlow(YouTubeSearchFilter.ALL)
    val activeFilter: StateFlow<YouTubeSearchFilter> = _activeFilter.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _searchState = MutableStateFlow<YouTubeUiState<SearchResultsBundle>>(
        YouTubeUiState.Empty("Search YouTube videos, channels, and playlists")
    )
    val searchState: StateFlow<YouTubeUiState<SearchResultsBundle>> = _searchState.asStateFlow()

    val searchHistory: StateFlow<List<String>> = repository.observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val userPlaylists: StateFlow<List<Playlist>> = repository.observeUserPlaylists()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var suggestionJob: Job? = null
    private var searchJob: Job? = null

    fun onQueryChanged(newQuery: String) {
        _query.value = newQuery
        if (newQuery.isBlank()) {
            _submittedQuery.value = ""
            searchJob?.cancel()
            _searchState.value = YouTubeUiState.Empty("Search YouTube videos, channels, and playlists")
        }
        suggestionJob?.cancel()
        suggestionJob = viewModelScope.launch {
            delay(120L)
            _suggestions.value = repository.getSearchSuggestions(newQuery)
        }
    }

    fun submitQuery(queryOverride: String = _query.value) {
        val clean = queryOverride.trim()
        if (clean.isEmpty()) return
        _query.value = clean
        _submittedQuery.value = clean
        _suggestions.value = emptyList()
        viewModelScope.launch {
            repository.commitSearchQuery(clean)
        }
        executeSearch(clean, _activeFilter.value)
    }

    fun selectFilter(filter: YouTubeSearchFilter) {
        _activeFilter.value = filter
        val q = _submittedQuery.value
        if (q.isNotBlank()) {
            executeSearch(q, filter)
        }
    }

    fun retrySearch() {
        val q = _submittedQuery.value.ifBlank { _query.value.trim() }
        if (q.isNotBlank()) {
            executeSearch(q, _activeFilter.value)
        }
    }

    fun removeHistoryItem(item: String) {
        viewModelScope.launch { repository.removeSearchHistoryItem(item) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { repository.clearSearchHistory() }
    }

    fun toggleWatchLater(video: Video) {
        viewModelScope.launch { repository.toggleWatchLater(video) }
    }

    fun addVideoToPlaylist(playlistId: String, video: Video) {
        viewModelScope.launch { repository.addVideoToPlaylist(playlistId, video) }
    }

    fun createPlaylistAndAdd(
        title: String,
        description: String,
        privacy: dev.sagor.mika.youtube.model.PlaylistPrivacy,
        video: Video
    ) {
        viewModelScope.launch {
            val created = repository.createPlaylist(title, description, privacy)
            repository.addVideoToPlaylist(created.id, video)
        }
    }

    private fun executeSearch(query: String, filter: YouTubeSearchFilter) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            repository.search(query, filter).collect { state ->
                _searchState.value = state
            }
        }
    }

    class Factory(private val repository: YouTubeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return YouTubeSearchViewModel(repository) as T
        }
    }
}
