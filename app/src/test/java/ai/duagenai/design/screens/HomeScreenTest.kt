package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.ConversationsUiState
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp")
class HomeScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `tapping Dua AI hero card triggers onOpenDuaAiChat`() {
        var opened = false
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    conversationsState = ConversationsUiState.Loaded(emptyList()),
                    onOpenDuaAiChat = { opened = true },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("home_hero_card")
            .assertIsDisplayed()
            .performClick()

        assertTrue(opened)
    }

    @Test
    fun `tapping voice entry in Dua mode triggers onOpenVoiceLive`() {
        var voiceOpened = false
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    onOpenVoiceLive = { voiceOpened = true },
                )
            }
        }
        compose.waitForIdle()

        val voiceCd = compose.activity.getString(R.string.chat_voice_input_cd)
        compose.onNodeWithContentDescription(voiceCd)
            .assertIsDisplayed()
            .performClick()

        assertTrue(voiceOpened)
    }

    @Test
    fun `tapping empty state new chat button triggers onNewChat`() {
        var newChatTriggered = false
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    conversationsState = ConversationsUiState.Loaded(emptyList()),
                    onNewChat = { newChatTriggered = true },
                )
            }
        }
        compose.waitForIdle()

        val actionLabel = compose.activity.getString(R.string.home_empty_chats_action)
        compose.onNodeWithTag("home_empty_chats_state").assertIsDisplayed()
        compose.onNodeWithText(actionLabel)
            .assertIsDisplayed()
            .performClick()
        compose.waitForIdle()

        assertTrue(newChatTriggered)
    }

    @Test
    fun `tapping Agent segment switches mode from Dua to Agent`() {
        var currentMode by mutableStateOf(HomeMode.Dua)
        val recordedModes = mutableListOf<HomeMode>()

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = currentMode,
                    onModeChange = { next ->
                        recordedModes += next
                        currentMode = next
                    },
                )
            }
        }
        compose.waitForIdle()

        val agentModeCd = compose.activity.getString(R.string.home_mode_cd, HomeMode.Agent.label)
        compose.onNodeWithContentDescription(agentModeCd)
            .assertIsDisplayed()
            .performClick()

        compose.waitForIdle()
        assertEquals(listOf(HomeMode.Agent), recordedModes)
        compose.onNodeWithTag("home_hero_card").assertIsDisplayed()
    }

    @Test
    fun `search filters conversations and shows clearable no match state`() {
        val sampleConversations = listOf(
            ConversationItem(
                id = "c1",
                title = "Sprint planning",
                lastMessagePreview = "Backlog review",
            ),
        )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    conversationsState = ConversationsUiState.Loaded(sampleConversations),
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Sprint planning").assertIsDisplayed()

        compose.onNodeWithTag("home_search_input").performTextInput("zzzz")
        compose.waitForIdle()
        compose.onNodeWithTag("home_no_match_state").assertIsDisplayed()
        compose.onNodeWithText("Sprint planning").assertDoesNotExist()

        compose.onNodeWithTag("home_clear_filter_button").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Sprint planning").assertIsDisplayed()
        compose.onNodeWithTag("home_no_match_state").assertDoesNotExist()
    }
}
