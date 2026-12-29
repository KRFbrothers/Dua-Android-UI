package ai.duagenai.design.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Current device connectivity exposed down the Compose tree from `DuaGenAINavHost`.
 * Defaults to `true` for previews and unit tests that do not supply a [NetworkMonitor].
 */
val LocalIsOnline = compositionLocalOf { true }

/**
 * Observes device network connectivity via [ConnectivityManager.registerDefaultNetworkCallback]
 * (available at `minSdk` 24) and exposes a [StateFlow] of whether the active network has
 * validated internet access ([NetworkCapabilities.NET_CAPABILITY_INTERNET] and
 * [NetworkCapabilities.NET_CAPABILITY_VALIDATED]).
 *
 * Always holds the application context (never an Activity) and defaults to `true` when
 * [ConnectivityManager] is unavailable in unit tests or previews.
 */
class NetworkMonitor private constructor(
    initialOnline: Boolean,
    private val connectivityManager: ConnectivityManager?,
) {
    private val _isOnline = MutableStateFlow(initialOnline)

    /** `true` when the device has a validated internet connection, or when connectivity cannot be observed. */
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    internal var networkCallback: ConnectivityManager.NetworkCallback? = null
        private set

    constructor(context: Context) : this(
        initialOnline = resolveInitialOnline(context.applicationContext ?: context),
        connectivityManager =
            (context.applicationContext ?: context)
                .getSystemService(ConnectivityManager::class.java),
    )

    /** Test/preview constructor that starts with [initialOnline] and does not touch Android services. */
    internal constructor(initialOnline: Boolean = true) : this(
        initialOnline = initialOnline,
        connectivityManager = null,
    )

    init {
        val cm = connectivityManager
        if (cm != null) {
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        val caps = cm.getNetworkCapabilities(network)
                        _isOnline.value = caps?.isValidatedInternet() ?: isNetworkOnline(cm)
                    }

                    override fun onLost(network: Network) {
                        val active = cm.activeNetwork
                        _isOnline.value =
                            if (active != null && active != network) {
                                cm.getNetworkCapabilities(active).isValidatedInternet()
                            } else {
                                false
                            }
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities,
                    ) {
                        _isOnline.value = networkCapabilities.isValidatedInternet()
                    }

                    override fun onUnavailable() {
                        _isOnline.value = false
                    }
                }
            val registered =
                runCatching {
                    cm.registerDefaultNetworkCallback(callback)
                    true
                }.getOrDefault(false)
            if (registered) {
                networkCallback = callback
            } else {
                _isOnline.value = true
            }
        }
    }

    /** Updates [isOnline] directly in unit and Compose UI tests. */
    internal fun setOnlineForTest(online: Boolean) {
        _isOnline.value = online
    }

    /** Unregisters the underlying [ConnectivityManager.NetworkCallback], if any. */
    fun unregister() {
        val cb = networkCallback ?: return
        networkCallback = null
        runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
    }

    companion object {
        private fun resolveInitialOnline(appContext: Context): Boolean {
            val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return true
            return runCatching { isNetworkOnline(cm) }.getOrDefault(true)
        }

        private fun isNetworkOnline(cm: ConnectivityManager): Boolean {
            val active = cm.activeNetwork ?: return false
            return cm.getNetworkCapabilities(active).isValidatedInternet()
        }

        private fun NetworkCapabilities?.isValidatedInternet(): Boolean =
            this != null &&
                hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
