package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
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

    /** Edit agent on [agentId]; every Save lands in the returned list as name to avatar. */
    private fun editAgent(
        agentId: String,
        avatar: String?,
    ): List<Pair<String, String?>> {
        val saved = mutableListOf<Pair<String, String?>>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentSettingsScreen(
                    agentId = agentId,
                    agentName = "Research",
                    description = "",
                    avatar = avatar,
                    onSave = { name, _, _, picked -> saved.add(name to picked) },
                )
            }
        }
        return saved
    }

    @Test
    fun editAgentSavesThePickedAvatar() {
        val saved = editAgent("research", "look:smile.mint.none.none.none")
        compose.onNodeWithTag("agent_settings_save").assertIsNotEnabled()
        compose.onNodeWithTag("agent_look_mint").assertIsSelected()

        compose.onNodeWithTag("agent_look_pink").performScrollTo().performClick()
        compose.onNodeWithText("Hat").performScrollTo().performClick()
        compose.onNodeWithTag("agent_look_crown").performScrollTo().performClick()
        compose.onNodeWithTag("agent_look_crown").assertIsSelected()
        compose.onNodeWithTag("agent_settings_save").performClick()
        compose.waitForIdle()

        assertEquals(listOf<Pair<String, String?>>("Research" to "look:smile.pink.crown.none.none"), saved)
    }

    @Test
    fun editAgentSendsNoAvatarWhenOnlyTheNameChanged() {
        val saved = editAgent("research", null)
        compose.onNodeWithTag("agent_settings_name").performScrollTo().performTextReplacement("Finder")
        compose.onNodeWithTag("agent_settings_save").performClick()
        compose.waitForIdle()

        assertEquals(listOf<Pair<String, String?>>("Finder" to null), saved)
    }

    @Test
    fun duaAiHasNoAvatarOptions() {
        editAgent(OFFICIAL_AGENT_ID, null)
        compose.onNodeWithTag("agent_look_mint").assertDoesNotExist()
        compose.onNodeWithTag("agent_settings_name").assertExists()
    }

    @Test
    fun theWorkspacePencilOpensEditAgent() {
        var edits = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentWorkspaceScreen(agentId = "research", agentName = "Research", onOpenSettings = { edits++ })
            }
        }
        compose.onNodeWithContentDescription("Edit agent").performClick()
        assertEquals(1, edits)
    }

    @Test
    fun editAgentLoadsEditsAndSavesInstructionsWithLoadingAndErrorFeedback() {
        val gate = CompletableDeferred<Boolean>()
        val savedPrompts = mutableListOf<String>()
        var backed = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentSettingsScreen(
                    agentId = "research",
                    agentName = "Research",
                    description = "Finds facts",
                    systemPrompt = "Always cite sources.",
                    avatar = null,
                    onBack = { backed++ },
                    onSave = { _, _, prompt, _ ->
                        savedPrompts += prompt
                        gate.await()
                    },
                )
            }
        }
        compose.waitForIdle()

        compose
            .onNodeWithTag("agent_settings_instructions")
            .performScrollTo()
            .assertTextContains("Always cite sources.")
        compose.onNodeWithTag("agent_settings_save").assertIsNotEnabled()

        compose
            .onNodeWithTag("agent_settings_instructions")
            .performScrollTo()
            .performTextReplacement("Use bullet points and cite sources.")
        compose.onNodeWithTag("agent_settings_save").assertIsEnabled().performClick()
        compose.waitForIdle()

        // While save is in flight, button is disabled and shows a loading indicator.
        compose.onNodeWithTag("agent_settings_save").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Saving agent changes").assertIsDisplayed()

        // Failure keeps the user on the screen with their edits and shows error snackbar.
        gate.complete(false)
        compose.waitForIdle()
        assertEquals(listOf("Use bullet points and cite sources."), savedPrompts)
        assertEquals(0, backed)
        compose.onNodeWithText("Could not save. Try again.").assertIsDisplayed()
        compose
            .onNodeWithTag("agent_settings_instructions")
            .performScrollTo()
            .assertTextContains("Use bullet points and cite sources.")
    }
}
