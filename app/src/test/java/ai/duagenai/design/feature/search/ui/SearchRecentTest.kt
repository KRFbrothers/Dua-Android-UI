package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Recent stays short, and a long tab draws only the rows on screen but reaches the last one. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SearchRecentTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun screen() {
        val message =
            SearchResult(
                "msg_1",
                SearchKind.Chat,
                "Message",
                "Hello",
                scopes = setOf(SearchScope.Messages, SearchScope.Chats),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SearchScreen(
                    results = listOf(message) + (1..60).map { SearchResult("c$it", SearchKind.Chat, "Chat $it") },
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun recentShowsEightRowsAndNoSingleMessages() {
        screen()
        compose.onNodeWithText("RECENT (8)").assertExists()
        compose.onNodeWithTag("search_result_Chat_c8").assertExists()
        compose.onNodeWithTag("search_result_Chat_c9").assertDoesNotExist()
        compose.onNodeWithTag("search_result_Chat_msg_1").assertDoesNotExist()
    }

    @Test
    fun aLongTabIsLazyAndReachesItsLastRow() {
        screen()
        compose.onNodeWithTag("global_search_scope_chats").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("CHATS (61)").assertExists()
        compose.onNodeWithTag("search_result_Chat_c60").assertDoesNotExist()
        compose.onNodeWithTag("search_list").performScrollToNode(hasTestTag("search_result_Chat_c60"))
        compose.onNodeWithTag("search_result_Chat_c60").assertExists()
    }
}
