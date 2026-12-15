package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.common.DuaFeatures
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DuaWorkScreensInteractionTest {

    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun connectAppSearchFiltersAndClearsApps() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentConnectAppScreen()
            }
        }
        compose.onNodeWithText("Gmail").assertIsDisplayed()
        compose.onNodeWithText("Supabase").assertIsDisplayed()

        compose.onNodeWithTag("agent_connect_app_search").performTextInput("Supa")
        compose.onNodeWithText("Supabase").assertIsDisplayed()
        compose.onNodeWithText("Gmail").assertDoesNotExist()

        compose.onNodeWithTag("agent_connect_app_clear").performClick()
        compose.onNodeWithText("Gmail").assertIsDisplayed()
    }

    @Test
    fun agentApiTabsSwitchSelectionAndContent() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentApiScreen()
            }
        }
        compose.onNode(hasText("Setup") and isSelectable()).assertIsSelected()
        compose.onNode(hasText("Keys") and isSelectable()).assertIsNotSelected()
        compose.onNodeWithText("Website Widget").assertIsDisplayed()

        compose.onNode(hasText("Keys") and isSelectable()).performClick()
        compose.onNode(hasText("Keys") and isSelectable()).assertIsSelected()
        compose.onNode(hasText("Setup") and isSelectable()).assertIsNotSelected()
        compose.onNodeWithText("Website Widget").assertDoesNotExist()
        compose.onNodeWithText("Coming soon").assertIsDisplayed()
    }

    @Test
    fun agentOverviewActionButtonsInvokeCallbacksAndRespectDisabledState() {
        var shares = 0
        var edits = 0
        var profiles = 0
        var channels = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentOverviewScreen(
                    onShare = { shares++ },
                    onEditProfile = { edits++ },
                    onViewPublicProfile = { profiles++ },
                    onOpenChannels = { channels++ },
                )
            }
        }
        compose.onNodeWithText("Share").performClick()
        compose.onNodeWithText("Edit profile").performClick()
        compose.onNodeWithText("View public profile").performClick()
        compose.onNodeWithText("Channels").performClick()

        assertEquals(1, shares)
        assertEquals(1, edits)
        assertEquals(1, profiles)
        assertEquals(1, channels)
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
        compose.onNodeWithText("Channels").assertIsNotEnabled()
    }
}
