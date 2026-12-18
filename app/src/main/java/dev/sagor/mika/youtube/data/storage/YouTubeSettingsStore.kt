package dev.sagor.mika.youtube.data.storage

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.sagor.mika.youtube.model.AutoClearOption
import dev.sagor.mika.youtube.model.CacheLimitOption
import dev.sagor.mika.youtube.model.YouTubeSettingsState
import dev.sagor.mika.youtube.model.YouTubeVideoQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class YouTubeSettingsStore(
    private val paths: YouTubeStoragePaths,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private object Keys {
        val DEFAULT_QUALITY = stringPreferencesKey("yt_default_quality")
        val AUTOPLAY_NEXT = booleanPreferencesKey("yt_autoplay_next")
        val PIP_ENABLED = booleanPreferencesKey("yt_pip_enabled")
        val AD_FREE_ENABLED = booleanPreferencesKey("yt_ad_free_enabled")
        val SPONSOR_BLOCK_ENABLED = booleanPreferencesKey("yt_sponsor_block_enabled")
        val BACKGROUND_AUDIO_ENABLED = booleanPreferencesKey("yt_background_audio_enabled")
        val PAUSE_WATCH_HISTORY = booleanPreferencesKey("yt_pause_watch_history")
        val PAUSE_SEARCH_HISTORY = booleanPreferencesKey("yt_pause_search_history")
        val MAX_CACHE_SIZE = stringPreferencesKey("yt_max_cache_size")
        val AUTO_CLEAR_OPTION = stringPreferencesKey("yt_auto_clear_option")
        val CACHE_IMAGES_WIFI_ONLY = booleanPreferencesKey("yt_cache_images_wifi_only")
        val SIMULATE_OFFLINE = booleanPreferencesKey("yt_simulate_offline")
        val SIMULATE_SLOW_OR_ERROR = booleanPreferencesKey("yt_simulate_slow_or_error")
    }

    private val dataStore: DataStore<Preferences> = getOrCreateDataStore(
        file = paths.settingsDataStoreFile(),
        scope = scope
    )

    val settingsFlow: Flow<YouTubeSettingsState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            YouTubeSettingsState(
                defaultQuality = prefs[Keys.DEFAULT_QUALITY]
                    ?.let { raw -> YouTubeVideoQuality.entries.firstOrNull { it.name == raw } }
                    ?: YouTubeVideoQuality.AUTO,
                autoplayNext = prefs[Keys.AUTOPLAY_NEXT] ?: true,
                pipEnabled = prefs[Keys.PIP_ENABLED] ?: true,
                adFreeEnabled = prefs[Keys.AD_FREE_ENABLED] ?: true,
                sponsorBlockEnabled = prefs[Keys.SPONSOR_BLOCK_ENABLED] ?: true,
                backgroundAudioEnabled = prefs[Keys.BACKGROUND_AUDIO_ENABLED] ?: true,
                pauseWatchHistory = prefs[Keys.PAUSE_WATCH_HISTORY] ?: false,
                pauseSearchHistory = prefs[Keys.PAUSE_SEARCH_HISTORY] ?: false,
                maxCacheSize = prefs[Keys.MAX_CACHE_SIZE]
                    ?.let { raw -> CacheLimitOption.entries.firstOrNull { it.name == raw } }
                    ?: CacheLimitOption.MB_250,
                autoClearOption = prefs[Keys.AUTO_CLEAR_OPTION]
                    ?.let { raw -> AutoClearOption.entries.firstOrNull { it.name == raw } }
                    ?: AutoClearOption.DAYS_30,
                cacheImagesOnlyOnWifi = prefs[Keys.CACHE_IMAGES_WIFI_ONLY] ?: false,
                simulateOffline = prefs[Keys.SIMULATE_OFFLINE] ?: false,
                simulateSlowOrError = prefs[Keys.SIMULATE_SLOW_OR_ERROR] ?: false
            )
        }

    val state: StateFlow<YouTubeSettingsState> = settingsFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = YouTubeSettingsState()
    )

    suspend fun setDefaultQuality(quality: YouTubeVideoQuality) {
        dataStore.edit { it[Keys.DEFAULT_QUALITY] = quality.name }
    }

    suspend fun setAutoplayNext(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTOPLAY_NEXT] = enabled }
    }

    suspend fun setPipEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.PIP_ENABLED] = enabled }
    }

    suspend fun setAdFreeEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AD_FREE_ENABLED] = enabled }
    }

    suspend fun setSponsorBlockEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SPONSOR_BLOCK_ENABLED] = enabled }
    }

    suspend fun setBackgroundAudioEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BACKGROUND_AUDIO_ENABLED] = enabled }
    }

    suspend fun setPauseWatchHistory(paused: Boolean) {
        dataStore.edit { it[Keys.PAUSE_WATCH_HISTORY] = paused }
    }

    suspend fun setPauseSearchHistory(paused: Boolean) {
        dataStore.edit { it[Keys.PAUSE_SEARCH_HISTORY] = paused }
    }

    suspend fun setMaxCacheSize(option: CacheLimitOption) {
        dataStore.edit { it[Keys.MAX_CACHE_SIZE] = option.name }
    }

    suspend fun setAutoClearOption(option: AutoClearOption) {
        dataStore.edit { it[Keys.AUTO_CLEAR_OPTION] = option.name }
    }

    suspend fun setCacheImagesOnlyOnWifi(onlyWifi: Boolean) {
        dataStore.edit { it[Keys.CACHE_IMAGES_WIFI_ONLY] = onlyWifi }
    }

    suspend fun setSimulateOffline(simulate: Boolean) {
        dataStore.edit { it[Keys.SIMULATE_OFFLINE] = simulate }
    }

    suspend fun setSimulateSlowOrError(simulate: Boolean) {
        dataStore.edit { it[Keys.SIMULATE_SLOW_OR_ERROR] = simulate }
    }

    companion object {
        private val stores = ConcurrentHashMap<String, DataStore<Preferences>>()

        private fun getOrCreateDataStore(
            file: File,
            scope: CoroutineScope
        ): DataStore<Preferences> {
            val key = file.canonicalPath
            return stores.computeIfAbsent(key) {
                PreferenceDataStoreFactory.create(
                    scope = scope,
                    produceFile = { file }
                )
            }
        }
    }
}
