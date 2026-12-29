package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `GlobalSearchSectionHeader`, `GlobalSearchRow` and the empty state. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SearchResultsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun screen() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SearchScreen(
                    results =
                        (1..5).map { SearchResult("c$it", SearchKind.Chat, "Plan $it", "Chat") } +
                            SearchResult("s1", SearchKind.Space, "Plan brief.md", "Space · document", badge = "MD"),
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun aTypedWordShowsCappedSectionsWithTheirCountsAndBadges() {
        screen()
        compose.onNodeWithTag("search_field").performTextInput("plan")
        compose.waitForIdle()
        compose.onNodeWithText("CHATS (5)").assertExists()
        compose.onNodeWithTag("search_result_Chat_c3").assertExists()
        compose.onNodeWithTag("search_result_Chat_c4").assertDoesNotExist()
        compose.onNodeWithText("CANVASES (1)").assertExists()
        compose.onNodeWithText("MD").assertExists()
    }

    @Test
    fun noMatchOffersShowAllAndClearSearch() {
        screen()
        compose.onNodeWithTag("global_search_scope_agents").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("search_field").performTextInput("plan")
        compose.waitForIdle()
        compose.onNodeWithText("No matches for “plan”").assertExists()

        compose.onNodeWithTag("search_empty_show_all").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("global_search_scope_all").assertIsSelected()
        compose.onNodeWithText("CHATS (5)").assertExists()

        compose.onNodeWithTag("search_field").performTextInput("zzz")
        compose.waitForIdle()
        compose.onNodeWithTag("search_empty_clear").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("search_section_Commands").assertExists()
    }
}
