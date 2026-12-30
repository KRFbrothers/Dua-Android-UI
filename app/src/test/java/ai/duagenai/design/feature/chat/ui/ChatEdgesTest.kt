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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/** The chat's top bar and composer share the 16dp screen gutter; the messages' text sits 4dp inside it. */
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
    fun theTopBarAndComposerShareOneGutterAndTheMessagesSitInsideIt() {
        assertDp(16f, described(R.string.back).left)
        assertDp(16f, tagged("chat_bar_capsule").left)
        assertDp(411f - 16f, tagged("chat_bar_capsule").right)
        assertDp(411f - 20f, tagged("chat_user_pill").right)
        assertDp(20f, tagged("chat_plain_reply").left)
        assertDp(411f - 20f, tagged("chat_plain_reply").right)
    }

    /** The chat is Dua's own, so its reply needs no face or name: they are in the top bar only. */
    @Test
    fun theReplySitsUnderItsThoughtWithNoNameAboveIt() {
        assertTrue(tagged("chat_thought_card").bottom <= tagged("chat_plain_reply").top)
        val names = compose.onAllNodesWithText("Dua AI", useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(1, names.size)
    }

    @Test
    fun theThoughtCardIsAsWideAsTheReply() {
        assertDp(tagged("chat_plain_reply").left.value, tagged("chat_thought_card").left)
        assertDp(tagged("chat_plain_reply").right.value, tagged("chat_thought_card").right)
    }

    @Test
    fun theNameStartsRightAfterBackAndTakesNoMoreRoomThanItNeeds() {
        val name = tagged("chat_name_pill")
        assertDp(8f, name.left - described(R.string.back).right)
        assertTrue(name.right < described(R.string.tasks_detail_more_cd).left - 8.dp)
    }

    @Test
    fun theTopBarHasOneCircleAtTheRightAndTheNameIsAsTallAsIt() {
        val more = described(R.string.tasks_detail_more_cd)
        assertDp(411f - 16f, more.right)
        val name = tagged("chat_name_pill")
        assertDp(more.top.value, name.top)
        assertDp(more.bottom.value, name.bottom)
        compose
            .onNodeWithContentDescription(compose.activity.getString(R.string.chat_search_cd))
            .assertDoesNotExist()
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

    private fun header(
        onOpenTaskHistory: (() -> Unit)?,
        onOpenWorkspace: (() -> Unit)? = { opened += "workspace" },
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentChatHeaderPill(
                    agentId = "dua-everything",
                    name = "Everything",
                    onBack = {},
                    onOpenProfile = {},
                    onOpenWorkspace = onOpenWorkspace,
                    verified = false,
                    onToggleSearch = { opened += "search" },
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
        // As large as Home's title (owner decision 30 Dec 2026).
        assertEquals(
            20.sp,
            layouts
                .single()
                .layoutInput.style.fontSize,
        )
    }

    @Test
    fun theMoreMenuHasSearchTaskHistoryAndTheWorkspace() {
        header(onOpenTaskHistory = { opened += "history" })
        useEach(R.string.chat_search_cd, R.string.chat_task_history_title, R.string.agent_action_workspace)
        assertEquals(listOf("search", "history", "workspace"), opened)
    }

    private fun useEach(vararg items: Int) {
        for (item in items) {
            compose.onNodeWithContentDescription(string(R.string.tasks_detail_more_cd)).performClick()
            compose.waitForIdle()
            compose.onNodeWithText(string(item)).performClick()
            compose.waitForIdle()
            compose.onNodeWithText(string(item)).assertDoesNotExist()
        }
    }

    @Test
    fun withoutTaskHistoryTheMenuHasSearchAndTheWorkspace() {
        header(onOpenTaskHistory = null)
        useEach(R.string.chat_search_cd, R.string.agent_action_workspace)
        assertEquals(listOf("search", "workspace"), opened)
    }

    /** People and groups have nothing but Search, so the circle is Search itself. */
    @Test
    fun withOnlySearchTheCircleSearchesAtOnce() {
        header(onOpenTaskHistory = null, onOpenWorkspace = null)
        compose.onNodeWithContentDescription(string(R.string.tasks_detail_more_cd)).assertDoesNotExist()
        compose.onNodeWithContentDescription(string(R.string.chat_search_cd)).performClick()
        assertEquals(listOf("search"), opened)
    }
}
