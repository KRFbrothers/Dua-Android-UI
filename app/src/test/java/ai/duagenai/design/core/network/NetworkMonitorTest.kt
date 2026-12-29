package ai.duagenai.design.core.network

import ai.duagenai.design.core.di.DefaultAppContainer
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class NetworkMonitorTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `initial state reflects validated internet and updates on callbacks`() {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val shadowCm = shadowOf(cm)
        val network = checkNotNull(cm.activeNetwork)

        val validatedCaps =
            ShadowNetworkCapabilities.newInstance().also { caps ->
                shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
        shadowCm.setNetworkCapabilities(network, validatedCaps)

        val monitor = NetworkMonitor(context)
        try {
            assertTrue(monitor.isOnline.value)
            val callback = checkNotNull(monitor.networkCallback)

            // Losing NET_CAPABILITY_VALIDATED (e.g., captive portal) marks offline.
            val unvalidatedCaps =
                ShadowNetworkCapabilities.newInstance().also { caps ->
                    shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }
            callback.onCapabilitiesChanged(network, unvalidatedCaps)
            assertFalse(monitor.isOnline.value)

            // Regaining both INTERNET and VALIDATED marks online again.
            callback.onCapabilitiesChanged(network, validatedCaps)
            assertTrue(monitor.isOnline.value)

            // Losing the active network marks offline.
            callback.onLost(network)
            assertFalse(monitor.isOnline.value)

            // Network becoming available again with validated capabilities marks online.
            shadowCm.setNetworkCapabilities(network, validatedCaps)
            callback.onAvailable(network)
            assertTrue(monitor.isOnline.value)
        } finally {
            monitor.unregister()
        }
    }

    @Test
    fun `initial state is false when active network lacks validated capability`() {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val shadowCm = shadowOf(cm)
        val network = checkNotNull(cm.activeNetwork)
        val noInternetCaps = ShadowNetworkCapabilities.newInstance()
        shadowCm.setNetworkCapabilities(network, noInternetCaps)

        val monitor = NetworkMonitor(context)
        try {
            assertFalse(monitor.isOnline.value)
        } finally {
            monitor.unregister()
        }
    }

    @Test
    fun `defaults to online when ConnectivityManager is unavailable`() {
        val noServiceContext =
            object : ContextWrapper(context) {
                override fun getApplicationContext(): Context = this

                override fun getSystemService(name: String): Any? =
                    if (name == Context.CONNECTIVITY_SERVICE) null else super.getSystemService(name)
            }
        val monitor = NetworkMonitor(noServiceContext)
        assertTrue(monitor.isOnline.value)
    }

    @Test
    fun `DefaultAppContainer exposes lazy networkMonitor and honors test override`() {
        val override = NetworkMonitor(initialOnline = false)
        val container =
            DefaultAppContainer(
                context = context,
                accountDataSourceOverride = null,
                realtimeClientOverride = null,
                networkMonitorOverride = override,
            )
        assertSame(override, container.networkMonitor)
        assertFalse(container.networkMonitor.isOnline.value)

        val defaultContainer = DefaultAppContainer(context)
        assertNotNull(defaultContainer.networkMonitor)
        assertSame(defaultContainer.networkMonitor, defaultContainer.networkMonitor)
        defaultContainer.networkMonitor.unregister()
    }
}
