package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.network.LocalIsOnline
import ai.duagenai.design.core.network.NetworkMonitor
import ai.duagenai.design.nav.DuaGenAINavHost
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp")
class OfflineRecoveryUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val politeLiveRegion =
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    @Test
    fun `OfflineStatusBanner renders in light and dark themes with Polite live region`() {
        var darkTheme by mutableStateOf(false)
        var visible by mutableStateOf(true)

        compose.setContent {
            DuaGenAITheme(darkTheme = darkTheme) {
                OfflineStatusBanner(visible = visible, reduceMotion = true)
            }
        }

        compose
            .onNodeWithTag("offline_status_banner")
            .assertIsDisplayed()
            .assert(politeLiveRegion)
        compose.onNodeWithText("You're offline").assertIsDisplayed()

        darkTheme = true
        compose.waitForIdle()
        compose
            .onNodeWithTag("offline_status_banner")
            .assertIsDisplayed()
            .assert(politeLiveRegion)

        visible = false
        compose.waitForIdle()
        compose.onNodeWithTag("offline_status_banner").assertDoesNotExist()
    }

    @Test
    fun `ListErrorState auto-retries once when connectivity returns for retryable errors`() {
        var online by mutableStateOf(false)
        var retryCount = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides online) {
                    ListErrorState(
                        message = "Could not load chats",
                        onRetry = { retryCount++ },
                        retryContentDescription = "Retry",
                        signInContentDescription = "Sign in",
                        retryable = true,
                    )
                }
            }
        }

        compose.waitForIdle()
        assertEquals(0, retryCount)

        online = true
        compose.waitForIdle()
        assertEquals(1, retryCount)
    }

    @Test
    fun `ListErrorState does not auto-retry when retryable is false`() {
        var online by mutableStateOf(false)
        var retryCount = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides online) {
                    ListErrorState(
                        message = "Sign in required",
                        onRetry = { retryCount++ },
                        retryContentDescription = "Retry",
                        signInContentDescription = "Sign in",
                        retryable = false,
                    )
                }
            }
        }

        compose.waitForIdle()
        online = true
        compose.waitForIdle()
        assertEquals(0, retryCount)
    }

    @Test
    fun `ListErrorState does not spuriously auto-retry when already online`() {
        var retryCount = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides true) {
                    ListErrorState(
                        message = "Server error",
                        onRetry = { retryCount++ },
                        retryContentDescription = "Retry",
                        signInContentDescription = "Sign in",
                        retryable = true,
                    )
                }
            }
        }

        compose.waitForIdle()
        assertEquals(0, retryCount)
    }

    @Test
    fun `DuaGenAINavHost shows offline banner when offline and hides it on reconnect`() {
        val monitor = NetworkMonitor(initialOnline = false)

        compose.setContent {
            DuaGenAINavHost(networkMonitorOverride = monitor)
        }

        compose
            .onNodeWithTag("offline_status_banner")
            .assertIsDisplayed()
            .assert(politeLiveRegion)

        monitor.setOnlineForTest(true)
        compose.waitForIdle()
        compose.onNodeWithTag("offline_status_banner").assertDoesNotExist()
    }
}
