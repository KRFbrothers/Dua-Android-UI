package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DuaWorkScreensInteractionTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun agentOverviewActionButtonsInvokeCallbacksAndRespectDisabledState() {
        var shares = 0
        var edits = 0
        var profiles = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentOverviewScreen(
                    onShare = { shares++ },
                    onEditProfile = { edits++ },
                    onViewPublicProfile = { profiles++ },
                )
            }
        }
        compose.onNodeWithText("Share").performClick()
        compose.onNodeWithText("Edit profile").performClick()
        compose.onNodeWithText("View public profile").performClick()

        assertEquals(1, shares)
        assertEquals(1, edits)
        assertEquals(1, profiles)
    }

    @Test
    fun agentOverviewDisablesActionsWithoutDestination() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentOverviewScreen(publicUrl = null)
            }
        }
        compose.onNodeWithText("Edit profile").assertIsNotEnabled()
        compose.onNodeWithText("View public profile").assertIsNotEnabled()
        compose.onNodeWithText("Channels").assertDoesNotExist()
    }
}
