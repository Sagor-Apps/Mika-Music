package dev.sagor.mika.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.mika.MikaApplication
import dev.sagor.mika.model.RadioSearchMode
import dev.sagor.mika.model.RadioStation
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class RadioTab(val label: String) {
    BROWSE("Browse"),
    SEARCH("Search"),
    FAVORITES("Favorites")
}

data class RadioFilterChip(
    val id: String,
    val label: String,
    val country: String? = null,
    val countryCode: String? = null,
    val tag: String? = null
)

val DEFAULT_RADIO_FILTERS = listOf(
    RadioFilterChip(id = "top", label = "Top"),
    RadioFilterChip(id = "c_bd", label = "Bangladesh", country = "Bangladesh", countryCode = "BD"),
    RadioFilterChip(id = "c_in", label = "India", country = "India", countryCode = "IN"),
    RadioFilterChip(id = "c_us", label = "USA", country = "United States", countryCode = "US"),
    RadioFilterChip(id = "c_uk", label = "UK", country = "United Kingdom", countryCode = "GB"),
    RadioFilterChip(id = "t_pop", label = "Pop", tag = "pop"),
    RadioFilterChip(id = "t_rock", label = "Rock", tag = "rock"),
    RadioFilterChip(id = "t_jazz", label = "Jazz", tag = "jazz"),
    RadioFilterChip(id = "t_lofi", label = "Lo-Fi", tag = "lofi"),
    RadioFilterChip(id = "t_news", label = "News", tag = "news"),
    RadioFilterChip(id = "t_classical", label = "Classical", tag = "classical")
)

class RadioViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MikaApplication
    private val radioRepository = app.radioRepository

    private val _selectedTab = MutableStateFlow(RadioTab.BROWSE)
    val selectedTab: StateFlow<RadioTab> = _selectedTab.asStateFlow()

    private val _selectedFilter = MutableStateFlow(DEFAULT_RADIO_FILTERS.first())
    val selectedFilter: StateFlow<RadioFilterChip> = _selectedFilter.asStateFlow()

    private val _browseStations = MutableStateFlow<List<RadioStation>>(emptyList())
    val browseStations: StateFlow<List<RadioStation>> = _browseStations.asStateFlow()

    private val _isBrowseLoading = MutableStateFlow(false)
    val isBrowseLoading: StateFlow<Boolean> = _isBrowseLoading.asStateFlow()

    private val _browseError = MutableStateFlow<String?>(null)
    val browseError: StateFlow<String?> = _browseError.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchMode = MutableStateFlow(RadioSearchMode.ALL)
    val searchMode: StateFlow<RadioSearchMode> = _searchMode.asStateFlow()

    private val _searchResults = MutableStateFlow<List<RadioStation>>(emptyList())
    val searchResults: StateFlow<List<RadioStation>> = _searchResults.asStateFlow()

    private val _isSearchLoading = MutableStateFlow(false)
    val isSearchLoading: StateFlow<Boolean> = _isSearchLoading.asStateFlow()

    private val _searchError = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError.asStateFlow()

    val favorites: StateFlow<List<RadioStation>> = radioRepository.favoritesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteIds: StateFlow<Set<String>> = radioRepository.favoriteIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val browseCache = mutableMapOf<String, List<RadioStation>>()
    private var browseJob: Job? = null
    private var searchJob: Job? = null

    init {
        loadBrowseFilter(DEFAULT_RADIO_FILTERS.first(), forceRefresh = false)
    }

    fun selectTab(tab: RadioTab) {
        _selectedTab.value = tab
    }

    fun selectFilter(filter: RadioFilterChip) {
        _selectedFilter.value = filter
        val cached = browseCache[filter.id]
        if (cached != null) {
            browseJob?.cancel()
            _browseStations.value = cached
            _browseError.value = null
            _isBrowseLoading.value = false
            return
        }
        loadBrowseFilter(filter, forceRefresh = false)
    }

    fun refreshBrowse() {
        loadBrowseFilter(_selectedFilter.value, forceRefresh = true)
    }

    private fun loadBrowseFilter(filter: RadioFilterChip, forceRefresh: Boolean) {
        browseJob?.cancel()
        browseJob = viewModelScope.launch {
            _isBrowseLoading.value = forceRefresh || _browseStations.value.isEmpty() || !browseCache.containsKey(filter.id)
            _browseError.value = null
            val result = when {
                filter.countryCode != null -> radioRepository.fetchByCountryCode(filter.countryCode, forceRefresh = forceRefresh)
                filter.country != null -> radioRepository.fetchByCountry(filter.country, forceRefresh = forceRefresh)
                filter.tag != null -> radioRepository.fetchByTag(filter.tag, forceRefresh = forceRefresh)
                else -> radioRepository.fetchTopStations(forceRefresh = forceRefresh)
            }
            result.onSuccess { list ->
                browseCache[filter.id] = list
                if (_selectedFilter.value.id == filter.id) {
                    _browseStations.value = list
                    _browseError.value = null
                }
            }.onFailure { err ->
                if (_selectedFilter.value.id == filter.id) {
                    _browseError.value = err.message ?: "Failed to load radio stations"
                }
            }
            if (_selectedFilter.value.id == filter.id) {
                _isBrowseLoading.value = false
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        scheduleSearch(debounceMs = 380L)
    }

    fun setSearchMode(mode: RadioSearchMode) {
        _searchMode.value = mode
        if (_searchQuery.value.isNotBlank()) {
            scheduleSearch(debounceMs = 100L)
        }
    }

    fun executeSearchNow() {
        scheduleSearch(debounceMs = 0L)
    }

    private fun scheduleSearch(debounceMs: Long) {
        searchJob?.cancel()
        val q = _searchQuery.value.trim()
        if (q.isEmpty()) {
            _searchResults.value = emptyList()
            _searchError.value = null
            _isSearchLoading.value = false
            return
        }
        searchJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _isSearchLoading.value = true
            _searchError.value = null
            radioRepository.searchStations(q, _searchMode.value)
                .onSuccess { list ->
                    _searchResults.value = list
                    _searchError.value = null
                }
                .onFailure { err ->
                    _searchError.value = err.message ?: "Search failed"
                }
            _isSearchLoading.value = false
        }
    }

    fun toggleFavorite(station: RadioStation) {
        viewModelScope.launch {
            radioRepository.toggleFavorite(station)
        }
    }

    fun playStation(station: RadioStation, contextList: List<RadioStation>) {
        val current = app.playbackController.playbackState.value.currentSong
        val isSameStation = current != null &&
            current.isLiveStream &&
            (
                (current.radioStationUuid.isNotBlank() && current.radioStationUuid == station.stationUuid) ||
                    (current.contentUri.isNotBlank() && current.contentUri == station.streamUrl)
                )
        if (isSameStation) {
            app.playbackController.togglePlayPause()
            return
        }
        val sourceList = if (contextList.any { it.stationUuid == station.stationUuid && it.streamUrl == station.streamUrl }) {
            contextList
        } else {
            listOf(station) + contextList.filterNot { it.stationUuid == station.stationUuid }
        }
        val queue = sourceList.map { it.toLiveSong() }
        val target = queue.firstOrNull {
            it.radioStationUuid == station.stationUuid && it.contentUri == station.streamUrl
        } ?: station.toLiveSong()
        app.playbackController.playSong(target, queue)
    }
}
