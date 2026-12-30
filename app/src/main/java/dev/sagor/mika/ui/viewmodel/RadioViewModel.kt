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
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteIds: StateFlow<Set<String>> = radioRepository.favoriteIdsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    private val _unavailableErrorStation = MutableStateFlow<RadioStation?>(null)
    val unavailableErrorStation: StateFlow<RadioStation?> = _unavailableErrorStation.asStateFlow()

    private val _unavailableFavoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val unavailableFavoriteIds: StateFlow<Set<String>> = _unavailableFavoriteIds.asStateFlow()

    private val browseCache = mutableMapOf<String, List<RadioStation>>()
    private var browseJob: Job? = null
    private var searchJob: Job? = null
    private var favoriteCheckJob: Job? = null
    private var lastFavoriteCheckMs: Long = 0L

    init {
        loadBrowseFilter(DEFAULT_RADIO_FILTERS.first(), forceRefresh = false)
        viewModelScope.launch {
            app.playbackController.liveStreamError.collect { failure ->
                if (failure != null) {
                    _playbackError.value = failure.message
                    val matchingFav = if (failure.stationUuid.isNotBlank()) {
                        favorites.value.firstOrNull { it.stationUuid.trim() == failure.stationUuid }
                    } else null
                    _unavailableErrorStation.value = matchingFav
                    if (matchingFav != null) {
                        _unavailableFavoriteIds.value = _unavailableFavoriteIds.value + failure.stationUuid
                    }
                }
            }
        }
    }

    fun selectTab(tab: RadioTab) {
        _selectedTab.value = tab
        if (tab == RadioTab.FAVORITES) {
            checkFavoritesAvailability()
        }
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
            val saved = radioRepository.toggleFavorite(station)
            if (!saved) {
                val cleanUuid = station.stationUuid.trim()
                _unavailableFavoriteIds.value = _unavailableFavoriteIds.value - cleanUuid
                if (_unavailableErrorStation.value?.stationUuid?.trim() == cleanUuid) {
                    _unavailableErrorStation.value = null
                }
            }
        }
    }

    fun removeFavoriteAndClearError(station: RadioStation) {
        val cleanUuid = station.stationUuid.trim()
        viewModelScope.launch {
            radioRepository.removeFavoriteById(cleanUuid)
            _unavailableFavoriteIds.value = _unavailableFavoriteIds.value - cleanUuid
            _unavailableErrorStation.value = null
            _playbackError.value = null
            app.playbackController.clearLiveStreamError()
        }
    }

    fun clearPlaybackError() {
        _playbackError.value = null
        _unavailableErrorStation.value = null
        app.playbackController.clearLiveStreamError()
    }

    private fun checkFavoritesAvailability() {
        val now = System.currentTimeMillis()
        if (favoriteCheckJob?.isActive == true || now - lastFavoriteCheckMs < 120_000L) return
        val snapshot = favorites.value
        if (snapshot.isEmpty()) return
        lastFavoriteCheckMs = now
        favoriteCheckJob = viewModelScope.launch {
            val deadIds = mutableSetOf<String>()
            snapshot.forEach { station ->
                val uuid = station.stationUuid.trim()
                if (uuid.isEmpty()) return@forEach
                val res = radioRepository.refreshFavoriteByUuid(uuid)
                if (res.isSuccess) {
                    val fresh = res.getOrNull()
                    if (fresh == null || isDeadOrPlaylistUrl(fresh.streamUrl)) {
                        deadIds.add(uuid)
                    }
                }
            }
            _unavailableFavoriteIds.value = deadIds
        }
    }

    private fun isDeadOrPlaylistUrl(url: String): Boolean {
        val clean = url.trim()
        if (clean.isEmpty()) return true
        if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) return true
        val pathOnly = clean.substringBefore('?').substringBefore('#').lowercase()
        return listOf(".pls", ".asx", ".wax", ".wpl", ".ram", ".m3u", ".mpd").any { pathOnly.endsWith(it) }
    }

    fun playStation(station: RadioStation, contextList: List<RadioStation>, refreshIfStale: Boolean = true) {
        _playbackError.value = null
        _unavailableErrorStation.value = null
        app.playbackController.clearLiveStreamError()
        val cleanStationUuid = station.stationUuid.trim()
        val cleanStreamUrl = station.streamUrl.trim()
        val current = app.playbackController.playbackState.value.currentSong
        val isSameStation = current != null &&
            current.isLiveStream &&
            (
                (current.radioStationUuid.isNotBlank() && current.radioStationUuid.trim() == cleanStationUuid) ||
                    (current.contentUri.isNotBlank() && current.contentUri.trim() == cleanStreamUrl)
                )
        if (isSameStation) {
            app.playbackController.togglePlayPause()
            return
        }
        if (refreshIfStale && isDeadOrPlaylistUrl(cleanStreamUrl) && cleanStationUuid.isNotEmpty()) {
            viewModelScope.launch {
                val refreshed = radioRepository.refreshFavoriteByUuid(cleanStationUuid).getOrNull()
                if (refreshed != null && !isDeadOrPlaylistUrl(refreshed.streamUrl)) {
                    val updatedList = contextList.map {
                        if (it.stationUuid.trim() == cleanStationUuid) refreshed else it
                    }
                    playStation(refreshed, updatedList, refreshIfStale = false)
                } else {
                    _unavailableFavoriteIds.value = _unavailableFavoriteIds.value + cleanStationUuid
                    _unavailableErrorStation.value = station.takeIf { cleanStationUuid in favoriteIds.value }
                    _playbackError.value = "This station is no longer available"
                }
            }
            return
        }
        val normalizedStation = station.copy(stationUuid = cleanStationUuid, streamUrl = cleanStreamUrl)
        val normalizedList = contextList.map {
            it.copy(stationUuid = it.stationUuid.trim(), streamUrl = it.streamUrl.trim())
        }
        val sourceList = if (normalizedList.any { it.stationUuid == cleanStationUuid && it.streamUrl == cleanStreamUrl }) {
            normalizedList
        } else {
            listOf(normalizedStation) + normalizedList.filterNot { it.stationUuid == cleanStationUuid }
        }
        val queue = sourceList.map { it.toLiveSong() }
        val target = queue.firstOrNull {
            it.radioStationUuid == cleanStationUuid && it.contentUri == cleanStreamUrl
        } ?: normalizedStation.toLiveSong()
        app.playbackController.playSong(target, queue)
    }

    /**
     * Plays a favorite station by first calling Radio-Browser's click/resolve endpoint
     * (`GET {host}/json/url/{stationuuid}`) to get the freshest stream URL and register the play.
     * Falls back to the stored URL only if the resolve call itself fails due to network/API errors.
     */
    fun refreshAndPlayFavorite(station: RadioStation) {
        val cleanUuid = station.stationUuid.trim()
        val current = app.playbackController.playbackState.value.currentSong
        val hasError = _playbackError.value != null || app.playbackController.liveStreamError.value != null
        val isSameStation = !hasError &&
            current != null &&
            current.isLiveStream &&
            cleanUuid.isNotEmpty() &&
            current.radioStationUuid.trim() == cleanUuid
        if (isSameStation) {
            app.playbackController.togglePlayPause()
            return
        }
        if (cleanUuid.isEmpty()) {
            playStation(station, favorites.value, refreshIfStale = false)
            return
        }
        viewModelScope.launch {
            _playbackError.value = null
            _unavailableErrorStation.value = null
            app.playbackController.clearLiveStreamError()

            val resolveResult = radioRepository.resolveFavoriteStreamUrl(cleanUuid)
            if (resolveResult.isSuccess) {
                val resolvedUrl = resolveResult.getOrNull()?.trim().orEmpty()
                if (resolvedUrl.isNotEmpty() && !isDeadOrPlaylistUrl(resolvedUrl)) {
                    _unavailableFavoriteIds.value = _unavailableFavoriteIds.value - cleanUuid
                    val updatedStation = station.copy(stationUuid = cleanUuid, streamUrl = resolvedUrl)
                    val updatedList = favorites.value.map {
                        if (it.stationUuid.trim() == cleanUuid) updatedStation else it
                    }
                    playStation(updatedStation, updatedList, refreshIfStale = false)
                    return@launch
                }
                // Server explicitly returned empty/not-ok: double-check via refreshFavoriteByUuid
                val refreshedRes = radioRepository.refreshFavoriteByUuid(cleanUuid)
                val refreshed = refreshedRes.getOrNull()
                if (refreshed != null && !isDeadOrPlaylistUrl(refreshed.streamUrl)) {
                    _unavailableFavoriteIds.value = _unavailableFavoriteIds.value - cleanUuid
                    val updatedList = favorites.value.map {
                        if (it.stationUuid.trim() == cleanUuid) refreshed else it
                    }
                    playStation(refreshed, updatedList, refreshIfStale = false)
                } else {
                    _unavailableFavoriteIds.value = _unavailableFavoriteIds.value + cleanUuid
                    _unavailableErrorStation.value = station
                    _playbackError.value = "This station is no longer available"
                }
            } else {
                // Network/API failure: fall back to stored URL if valid
                if (!isDeadOrPlaylistUrl(station.streamUrl)) {
                    playStation(station, favorites.value, refreshIfStale = false)
                } else {
                    _unavailableFavoriteIds.value = _unavailableFavoriteIds.value + cleanUuid
                    _unavailableErrorStation.value = station
                    _playbackError.value = "This station is no longer available"
                }
            }
        }
    }
}
