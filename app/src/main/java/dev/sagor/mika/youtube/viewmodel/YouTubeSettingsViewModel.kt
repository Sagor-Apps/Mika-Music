package dev.sagor.mika.youtube.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.sagor.mika.youtube.data.YouTubeRepository
import dev.sagor.mika.youtube.model.Account
import dev.sagor.mika.youtube.model.AutoClearOption
import dev.sagor.mika.youtube.model.CacheLimitOption
import dev.sagor.mika.youtube.model.YouTubeLibrarySnapshot
import dev.sagor.mika.youtube.model.YouTubeSettingsState
import dev.sagor.mika.youtube.model.YouTubeStorageBreakdown
import dev.sagor.mika.youtube.model.YouTubeVideoQuality
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class YouTubeSettingsViewModel(
    private val repository: YouTubeRepository
) : ViewModel() {

    val settings: StateFlow<YouTubeSettingsState> = repository.settings
    val isOnline: StateFlow<Boolean> = repository.isOnline
    val isWifiConnected: StateFlow<Boolean> = repository.isWifiConnected

    val accountState: StateFlow<Account> = repository.observeLibrary()
        .map { it.account }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Account.SignedOut)

    private val _storageBreakdown = MutableStateFlow(YouTubeStorageBreakdown())
    val storageBreakdown: StateFlow<YouTubeStorageBreakdown> = _storageBreakdown.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        refreshStorageBreakdown()
    }

    fun refreshStorageBreakdown() {
        viewModelScope.launch {
            _storageBreakdown.value = repository.getStorageBreakdown()
        }
    }

    fun setDefaultQuality(quality: YouTubeVideoQuality) {
        viewModelScope.launch { repository.updateDefaultQuality(quality) }
    }

    fun setAutoplayNext(enabled: Boolean) {
        viewModelScope.launch { repository.updateAutoplayNext(enabled) }
    }

    fun setPipEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updatePipEnabled(enabled) }
    }

    fun setAdFreeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateAdFreeEnabled(enabled) }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateSponsorBlockEnabled(enabled) }
    }

    fun setBackgroundAudioEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateBackgroundAudioEnabled(enabled) }
    }

    fun setPauseWatchHistory(paused: Boolean) {
        viewModelScope.launch { repository.updatePauseWatchHistory(paused) }
    }

    fun setPauseSearchHistory(paused: Boolean) {
        viewModelScope.launch { repository.updatePauseSearchHistory(paused) }
    }

    fun setMaxCacheSize(option: CacheLimitOption) {
        viewModelScope.launch {
            repository.updateMaxCacheSize(option)
            refreshStorageBreakdown()
        }
    }

    fun setAutoClearOption(option: AutoClearOption) {
        viewModelScope.launch {
            repository.updateAutoClearOption(option)
            refreshStorageBreakdown()
        }
    }

    fun setCacheImagesOnlyOnWifi(onlyWifi: Boolean) {
        viewModelScope.launch { repository.updateCacheImagesOnlyOnWifi(onlyWifi) }
    }

    fun setSimulateOffline(simulate: Boolean) {
        viewModelScope.launch { repository.updateSimulateOffline(simulate) }
    }

    fun setSimulateSlowOrError(simulate: Boolean) {
        viewModelScope.launch { repository.updateSimulateSlowOrError(simulate) }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            repository.clearWatchHistory()
            refreshStorageBreakdown()
            _snackbarEvents.tryEmit("YouTube watch history cleared")
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
            refreshStorageBreakdown()
            _snackbarEvents.tryEmit("YouTube search history cleared")
        }
    }

    fun clearImagesCache() {
        viewModelScope.launch {
            repository.clearImagesCache()
            refreshStorageBreakdown()
            _snackbarEvents.tryEmit("YouTube image cache cleared")
        }
    }

    fun clearMetadataCache() {
        viewModelScope.launch {
            repository.clearMetadataCache()
            refreshStorageBreakdown()
            _snackbarEvents.tryEmit("YouTube metadata cache cleared")
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            refreshStorageBreakdown()
            _snackbarEvents.tryEmit("YouTube watch & search history cleared")
        }
    }

    fun clearEverything() {
        viewModelScope.launch {
            repository.clearEverything()
            refreshStorageBreakdown()
            _snackbarEvents.tryEmit("All YouTube cached files and data cleared")
        }
    }

    fun signInWithGoogle(account: Account? = null) {
        viewModelScope.launch {
            val acc = repository.signInWithGoogleAccount(account)
            _snackbarEvents.tryEmit("Signed in as ${acc.name}")
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _snackbarEvents.tryEmit("Signed out of YouTube")
        }
    }

    class Factory(private val repository: YouTubeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return YouTubeSettingsViewModel(repository) as T
        }
    }
}
