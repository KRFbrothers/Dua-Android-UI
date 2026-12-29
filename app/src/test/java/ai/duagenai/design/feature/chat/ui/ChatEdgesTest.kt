package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.ui.AgentChatHeaderPill
import ai.duagenai.design.core.ui.LocalThreadAgent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The chat's top bar, messages and composer share the 16dp screen gutter. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatEdgesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun tagged(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun described(id: Int) =
        compose.onNodeWithContentDescription(compose.activity.getString(id)).getUnclippedBoundsInRoot()

    private fun assertDp(
        expected: Float,
        actual: Dp,
    ) = assertEquals(expected, actual.value, 0.6f)

    @Before
    fun openChat() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = "dua-edges",
                            chatTitle = "Dua AI",
                            messages =
                                listOf(
                                    SavedMessage(SavedMessage.USER, "Plan my trip", "10:00"),
                                    SavedMessage(
                                        SavedMessage.AGENT,
                                        "Here is a plan.",
                                        "10:01",
                                        thinking = "Comparing two routes.",
                                    ),
                                ),
                            isOfficialAgent = true,
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun theTopBarMessagesAndComposerShareOneGutter() {
        assertDp(16f, described(R.string.back).left)
        assertDp(16f, tagged("chat_bar_capsule").left)
        assertDp(411f - 16f, tagged("chat_bar_capsule").right)
        assertDp(411f - 16f, tagged("chat_user_pill").right)
        assertDp(16f, tagged("chat_agent_bubble").left)
        assertDp(411f - 16f, tagged("chat_agent_bubble").right)
    }

    /** The logo and name sit on one row on top, so the reply under them has the whole width. */
    @Test
    fun theReplySitsUnderTheLogoAndName() {
        val label = compose.activity.getString(R.string.chat_bubble_cd, "Dua AI")
        val mark = compose.onNodeWithContentDescription(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertDp(16f, mark.left)
        assertTrue(mark.bottom <= tagged("chat_thought_card").top)
        assertTrue(tagged("chat_thought_card").bottom <= tagged("chat_agent_bubble").top)
    }

    @Test
    fun theThoughtCardIsAsWideAsTheReply() {
        assertDp(tagged("chat_agent_bubble").left.value, tagged("chat_thought_card").left)
        assertDp(tagged("chat_agent_bubble").right.value, tagged("chat_thought_card").right)
    }

    /** At 1px per dp an odd leftover pixel alone makes the gaps differ by 1dp, so this runs at a phone's density. */
    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
    fun aShortNamePillHasTheSameGapOnBothSides() {
        val pill = tagged("chat_name_pill")
        val before = pill.left - described(R.string.back).right
        val after = described(R.string.chat_search_cd).left - pill.right
        assertDp(before.value, after)
        assertTrue(before.value >= 8f)
    }

    @Test
    fun theTopBarButtonsDoNotTouch() {
        val gap = described(R.string.tasks_detail_more_cd).left - described(R.string.chat_search_cd).right
        assertDp(8f, gap)
    }
}

/** A chat with an agent the owner made speaks for that agent; a Dua AI chat keeps Dua's own hint. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatAgentHintTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun openEmptyChat(agent: AgentItem?) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalThreadAgent provides agent) {
                    ChatScreen(
                        uiState = ChatUiState(chatId = "agent-sql", chatTitle = "SQL Helper"),
                        draftState = TextFieldState(),
                        snackbarHostState = SnackbarHostState(),
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun anAgentsEmptyChatNamesTheAgent() {
        openEmptyChat(AgentItem(id = "agent-sql", name = "SQL Helper"))
        compose.onNodeWithText("Message SQL Helper", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Ask Dua...", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aDuaChatKeepsItsHint() {
        openEmptyChat(null)
        compose.onNodeWithText("Ask Dua...", useUnmergedTree = true).assertExists()
    }
}

/** On a 363dp phone the Everything chat's name read "Ever...": three buttons took its room. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w363dp-h800dp")
class ChatHeaderNameTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun string(id: Int) = compose.activity.getString(id)

    private val opened = mutableListOf<String>()

    private fun header(onOpenTaskHistory: (() -> Unit)?) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentChatHeaderPill(
                    agentId = "dua-everything",
                    name = "Everything",
                    onBack = {},
                    onOpenProfile = {},
                    onOpenWorkspace = { opened += "workspace" },
                    verified = false,
                    onToggleSearch = {},
                    onOpenTaskHistory = onOpenTaskHistory,
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun theWholeNameShowsOnANarrowPhone() {
        header(onOpenTaskHistory = {})
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText("Everything", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse(layouts.single().isLineEllipsized(0))
    }

    @Test
    fun theMoreMenuHasTaskHistoryAndTheWorkspace() {
        header(onOpenTaskHistory = { opened += "history" })
        for (item in listOf(R.string.chat_task_history_title, R.string.agent_action_workspace)) {
            compose.onNodeWithContentDescription(string(R.string.tasks_detail_more_cd)).performClick()
            compose.waitForIdle()
            compose.onNodeWithText(string(item)).performClick()
            compose.waitForIdle()
            compose.onNodeWithText(string(item)).assertDoesNotExist()
        }
        assertEquals(listOf("history", "workspace"), opened)
    }

    @Test
    fun withoutTaskHistoryTheButtonOpensTheWorkspaceDirectly() {
        header(onOpenTaskHistory = null)
        compose.onNodeWithContentDescription(string(R.string.agent_action_workspace)).performClick()
        assertEquals(listOf("workspace"), opened)
    }
}
