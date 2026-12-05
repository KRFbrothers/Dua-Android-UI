package ai.duagenai.design.screens

import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.ui.QuickActionChips
import ai.duagenai.design.core.ui.SidebarDrawer
import ai.duagenai.design.core.ui.touchTarget48

/**
 * Screen files that had no test of their own (audit M7): the drawer history
 * states, the quick-action chips, and the two 48dp touch-target helpers
 * (AGENTS.md 6.13).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SidebarAndChipsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun drawer(
        history: List<ChatRow>,
        state: ConversationsUiState?,
        onRetry: () -> Unit = {},
        onOpenChat: (String, String) -> Unit = { _, _ -> },
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SidebarDrawer(
                    signedIn = true,
                    mode = HomeMode.Dua,
                    history = history,
                    historyState = state,
                    onRetryHistory = onRetry,
                    onSelect = {},
                    onModeChange = {},
                    onOpenChat = onOpenChat,
                    onOpenProfile = {},
                )
            }
        }
    }

    @Test
    fun `drawer shows the honest empty state when there is no history`() {
        drawer(history = emptyList(), state = ConversationsUiState.Loaded(emptyList()))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("No conversations yet"))
        compose.onNodeWithText("No conversations yet").assertExists()
    }

    @Test
    fun `tapping a drawer history row opens that chat with its id and title`() {
        val opened = mutableListOf<Pair<String, String>>()
        drawer(
            history = listOf(ChatRow(chatId = "conv-7", name = "Q3 plan")),
            state = null,
            onOpenChat = { id, title -> opened += id to title },
        )
        // History now scrolls below the nav rows: bring the row into view first.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Q3 plan"))
        compose.onNodeWithText("Q3 plan").performClick()
        compose.waitForIdle()
        assertEquals(listOf("conv-7" to "Q3 plan"), opened)
    }

    @Test
    fun `a failed history load offers retry instead of an empty list`() {
        var retries = 0
        drawer(
            history = emptyList(),
            state = ConversationsUiState.Error("Conversations load nahi ho paye.", retryable = true),
            onRetry = { retries++ },
        )
        // Scroll the history into view first, so the absence check is real.
        compose.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasContentDescription("Retry loading conversations"))
        compose.onNodeWithText("No conversations yet").assertDoesNotExist()
        compose.onNodeWithContentDescription("Retry loading conversations").performClick()
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun `quick action chips show the label and report the tapped action`() {
        val picked = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickActionChips(
                    label = "Try one",
                    actions = listOf("Summarise", "Translate", "Draft email"),
                    onPick = { picked += it },
                )
            }
        }
        compose.onNodeWithText("Try one").assertExists()
        compose.onNodeWithText("Translate").performClick()
        compose.waitForIdle()
        assertEquals(listOf("Translate"), picked)
    }

    @Test
    fun `every quick action chip is a button with a 48dp touch target`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickActionChips(label = null, actions = listOf("Go"), onPick = {})
            }
        }
        // The 48dp rule is about the TAP area. minimumInteractiveComponentSize
        // extends the touch bounds; the node's drawn bounds can stay smaller
        // (a short label like "Go" is narrower than 48dp), so check touch bounds.
        val node = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .fetchSemanticsNode()
        val min = with(compose.density) { 48.dp.toPx() } - 0.5f
        val touch = node.touchBoundsInRoot
        assertTrue("touch width ${touch.width}px < 48dp", touch.width >= min)
        assertTrue("touch height ${touch.height}px < 48dp", touch.height >= min)
    }

    @Test
    fun `touchTarget48 gives a 48dp tap box without changing the drawn size`() {
        compose.setContent {
            Box(Modifier.testTag("parent")) {
                Box(
                    Modifier
                        .touchTarget48(Modifier.testTag("tap").clickable {})
                        .size(20.dp),
                )
            }
        }
        // The parent still lays out the 20dp control...
        compose.onNodeWithTag("parent").assertWidthIsEqualTo(20.dp).assertHeightIsEqualTo(20.dp)
        // ...while the tappable node is at least 48 x 48.
        compose.onNodeWithTag("tap").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }
}
