package dev.sagor.mika.youtube.data.cache

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import dev.sagor.mika.youtube.data.storage.YouTubeSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class ConnectivityObserver(
    context: Context,
    settingsStore: YouTubeSettingsStore,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _networkOnline = MutableStateFlow(readInitialOnline())
    private val _onWifi = MutableStateFlow(readInitialWifi())

    val isDeviceOnline: StateFlow<Boolean> = _networkOnline.asStateFlow()
    val isWifiConnected: StateFlow<Boolean> = _onWifi.asStateFlow()

    val isOnline: StateFlow<Boolean> = combine(_networkOnline, settingsStore.settingsFlow) { netOnline, settings ->
        netOnline && !settings.simulateOffline
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = _networkOnline.value && !settingsStore.state.value.simulateOffline
    )

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshNow()
        }

        override fun onLost(network: Network) {
            refreshNow()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            refreshNow()
        }
    }

    private val registered = java.util.concurrent.atomic.AtomicBoolean(false)

    init {
        runCatching {
            connectivityManager?.let { cm ->
                cm.registerDefaultNetworkCallback(networkCallback)
                registered.set(true)
            }
        }
    }

    fun unregister() {
        if (registered.compareAndSet(true, false)) {
            runCatching {
                connectivityManager?.unregisterNetworkCallback(networkCallback)
            }
        }
    }

    fun refreshNow() {
        _networkOnline.value = readInitialOnline()
        _onWifi.value = readInitialWifi()
    }

    private fun readInitialOnline(): Boolean {
        val cm = connectivityManager ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } else {
            true
        }
        return hasInternet && validated
    }

    private fun readInitialWifi(): Boolean {
        val cm = connectivityManager ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }
}
