package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.ui.NotificationPermissionState
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class NotificationsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun hidesPermissionBannerWhenGranted() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NotificationsScreen(
                    notificationPermission =
                        NotificationPermissionState(
                            granted = true,
                            denied = false,
                            request = {},
                            requestIfUnasked = {},
                            openSettings = {},
                        ),
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("notifications_permission_banner").assertDoesNotExist()
    }

    @Test
    fun showsAllowButtonBeforeDenialAndRequestsPermission() {
        var requestCount = 0
        var settingsCount = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NotificationsScreen(
                    notificationPermission =
                        NotificationPermissionState(
                            granted = false,
                            denied = false,
                            request = { requestCount++ },
                            requestIfUnasked = {},
                            openSettings = { settingsCount++ },
                        ),
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("notifications_permission_banner").assertExists()
        compose
            .onNodeWithTag("notifications_permission_action")
            .assertTextEquals("Allow notifications")
            .performClick()
        compose.waitForIdle()
        assertEquals(1, requestCount)
        assertEquals(0, settingsCount)
    }

    @Test
    fun showsOpenSettingsButtonAfterDenialAndOpensSettings() {
        var requestCount = 0
        var settingsCount = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NotificationsScreen(
                    notificationPermission =
                        NotificationPermissionState(
                            granted = false,
                            denied = true,
                            request = { requestCount++ },
                            requestIfUnasked = {},
                            openSettings = { settingsCount++ },
                        ),
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("notifications_permission_banner").assertExists()
        compose
            .onNodeWithTag("notifications_permission_action")
            .assertTextEquals("Open settings")
            .performClick()
        compose.waitForIdle()
        assertEquals(0, requestCount)
        assertEquals(1, settingsCount)
    }

    @Test
    fun enablingSwitchWhileUngrantedRequestsPermissionAndDisablingDoesNot() {
        var requestCount = 0
        val toggles = mutableListOf<Pair<NotificationSetting, Boolean>>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NotificationsScreen(
                    onToggle = { setting, checked -> toggles += setting to checked },
                    notificationPermission =
                        NotificationPermissionState(
                            granted = false,
                            denied = false,
                            request = { requestCount++ },
                            requestIfUnasked = {},
                            openSettings = {},
                        ),
                )
            }
        }
        compose.waitForIdle()

        // Weekly summary defaults to off; enabling it while ungranted requests permission.
        compose.onNodeWithText(NotificationSetting.WeeklySummary.label).performClick()
        compose.waitForIdle()
        assertEquals(1, requestCount)
        assertEquals(listOf(NotificationSetting.WeeklySummary to true), toggles)

        // Push notifications defaults to on; disabling it does not request permission.
        compose.onNodeWithText(NotificationSetting.Push.label).performClick()
        compose.waitForIdle()
        assertEquals(1, requestCount)
        assertEquals(
            listOf(
                NotificationSetting.WeeklySummary to true,
                NotificationSetting.Push to false,
            ),
            toggles,
        )
    }

    @Test
    fun testNotificationSnackbarOffersOpenSettingsActionWhenUngranted() {
        var settingsCount = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NotificationsScreen(
                    notificationPermission =
                        NotificationPermissionState(
                            granted = false,
                            denied = false,
                            request = {},
                            requestIfUnasked = {},
                            openSettings = { settingsCount++ },
                        ),
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("notifications_test_button").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Allow notifications in system settings to test alerts.").assertExists()
        compose.onNodeWithText("Open settings").performClick()
        compose.waitForIdle()
        assertEquals(1, settingsCount)
    }
}
