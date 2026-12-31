package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.network.LocalIsOnline
import ai.duagenai.design.core.network.NetworkMonitor
import ai.duagenai.design.feature.agentprofile.ui.DuaAgentArtifactsScreen
import ai.duagenai.design.feature.agentprofile.ui.DuaAgentProfileScreen
import ai.duagenai.design.feature.computers.ui.ComputersScreen
import ai.duagenai.design.feature.computers.ui.ComputersUiState
import ai.duagenai.design.feature.notifications.ui.NotificationFilter
import ai.duagenai.design.feature.notifications.ui.NotificationsInboxScreen
import ai.duagenai.design.feature.schedule.ui.DuaScheduleScreen
import ai.duagenai.design.feature.schedule.ui.ScheduleLoad
import ai.duagenai.design.feature.tasks.ui.DuaTasksScreen
import ai.duagenai.design.feature.tasks.ui.TasksFilter
import ai.duagenai.design.feature.tasks.ui.TasksLoad
import ai.duagenai.design.nav.DuaGenAINavHost
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

    @Test
    fun `ListLoadingState supports compact rowCount with Polite live region`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ListLoadingState(
                    contentDescription = "Loading instructions",
                    testTag = "compact_loading",
                    rowCount = 2,
                )
            }
        }
        compose
            .onNodeWithTag("compact_loading")
            .assertIsDisplayed()
            .assert(politeLiveRegion)
    }

    @Test
    fun `AgentCatalogErrorRow auto-retries once when connectivity returns`() {
        var online by mutableStateOf(false)
        var retries = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides online) {
                    AgentCatalogErrorRow(message = "Catalog unavailable", onRetry = { retries++ })
                }
            }
        }
        compose.waitForIdle()
        assertEquals(0, retries)

        online = true
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun `DuaTasksScreen auto-retries once on reconnect in Failed state`() {
        var online by mutableStateOf(false)
        var retries = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides online) {
                    DuaTasksScreen(
                        load = TasksLoad.Failed("Could not load tasks."),
                        filter = TasksFilter.All,
                        onFilterChange = {},
                        onRetry = { retries++ },
                        onAdd = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        assertEquals(0, retries)

        online = true
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun `ComputersScreen auto-retries once on reconnect in Error state`() {
        var online by mutableStateOf(false)
        var retries = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides online) {
                    ComputersScreen(
                        uiState = ComputersUiState.Error("Couldn't load your computers."),
                        pairCode = null,
                        onOpenDrawer = {},
                        onRetry = { retries++ },
                        onCheckAgain = {},
                        onAdd = {},
                        onDismissPairCode = {},
                        onRemove = {},
                        onSignIn = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        assertEquals(0, retries)

        online = true
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun `DuaScheduleScreen auto-retries once on reconnect in Failed state`() {
        var online by mutableStateOf(false)
        var retries = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides online) {
                    DuaScheduleScreen(
                        onBack = {},
                        onNewSchedule = {},
                        load = ScheduleLoad.Failed("Schedules could not load."),
                        onRetry = { retries++ },
                    )
                }
            }
        }
        compose.waitForIdle()
        assertEquals(0, retries)

        online = true
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun `NotificationsInboxScreen auto-retries once on reconnect in error state`() {
        var online by mutableStateOf(false)
        var retries = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides online) {
                    NotificationsInboxScreen(
                        items = null,
                        error = "Could not load notifications.",
                        filter = NotificationFilter.All,
                        snackbarHostState = remember { SnackbarHostState() },
                        onFilterChange = {},
                        onRetry = { retries++ },
                        onMarkAllRead = {},
                        onMarkRead = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        assertEquals(0, retries)

        online = true
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun `DuaAgentArtifactsScreen auto-retries once on reconnect in error state`() {
        var online by mutableStateOf(false)
        var retries = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides online) {
                    DuaAgentArtifactsScreen(
                        artifacts = null,
                        loadError = "Could not load canvases.",
                        onRetry = { retries++ },
                    )
                }
            }
        }
        compose.waitForIdle()
        assertEquals(0, retries)

        online = true
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun `DuaAgentProfileScreen auto-retries instructions and triggers once on reconnect`() {
        var online by mutableStateOf(false)
        var instructionRetries = 0
        var triggerRetries = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides online) {
                    DuaAgentProfileScreen(
                        instructionsError = "Instructions could not load.",
                        onRetryInstructions = { instructionRetries++ },
                        triggersError = "Schedules could not load.",
                        onRetryTriggers = { triggerRetries++ },
                    )
                }
            }
        }
        compose.waitForIdle()
        assertEquals(0, instructionRetries)
        assertEquals(0, triggerRetries)

        online = true
        compose.waitForIdle()
        assertEquals(1, instructionRetries)
        assertEquals(1, triggerRetries)
    }
}
