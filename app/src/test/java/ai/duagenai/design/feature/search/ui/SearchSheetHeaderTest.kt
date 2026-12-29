package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `GlobalSearchSheet` header: title, match count, Close and the scope pills. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SearchSheetHeaderTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var closed = 0

    private fun screen() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SearchScreen(
                    results =
                        listOf(
                            SearchResult("c1", SearchKind.Chat, "Roadmap planning", "Chat"),
                            SearchResult("c2", SearchKind.Chat, "Road trip", "Chat"),
                            SearchResult("a1", SearchKind.Agent, "Research helper", "Agent"),
                        ),
                    onBack = { closed++ },
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun theHeaderShowsTheTaglineThenTheMatchCount() {
        screen()
        compose.onNodeWithTag("global_search_title").assertTextEquals("Search & Commands")
        compose.onNodeWithTag("global_search_subtitle").assertTextEquals("Jump anywhere across your workspace")

        compose.onNodeWithTag("search_field").performTextInput("road")
        compose.waitForIdle()
        compose.onNodeWithTag("global_search_subtitle").assertTextEquals("2 matches across Dua")
        compose
            .onNode(hasText("2") and hasAnyAncestor(hasTestTag("global_search_scope_chats")), useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun aPillPicksItsScopeAndCloseLeavesSearch() {
        screen()
        compose.onNodeWithTag("global_search_scope_all").assertIsSelected()
        compose.onNodeWithTag("global_search_scope_agents").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("global_search_scope_agents").assertIsSelected()

        compose.onNodeWithTag("global_search_close_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, closed)
    }
}
