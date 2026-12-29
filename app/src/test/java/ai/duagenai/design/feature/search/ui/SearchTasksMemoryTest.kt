package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTaskState
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `GlobalSearchSheet` Tasks and Memory sections. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SearchTasksMemoryTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<SearchResult>()

    private fun screen() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SearchScreen(
                    results =
                        listOf(
                            SearchResult("c1", SearchKind.Chat, "Weekly sync", "Chat"),
                            SearchResult(
                                "t1",
                                SearchKind.Task,
                                "Weekly report",
                                "Failed · Mail timed out",
                                taskState = DuaTaskState.Failed,
                            ),
                            SearchResult("m1", SearchKind.Memory, "Weekly gym plan", "Mon, Wed, Fri"),
                        ),
                    onOpen = { opened += it },
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun tasksAndMemoriesWaitForAWordThenGetTheirOwnSections() {
        screen()
        compose.onNodeWithText("RECENT (1)").assertExists()
        compose.onNodeWithTag("search_result_Task_t1").assertDoesNotExist()

        compose.onNodeWithTag("search_field").performTextInput("weekly")
        compose.waitForIdle()
        compose.onNodeWithTag("search_section_Tasks").assertExists()
        compose.onNodeWithTag("search_section_Memory").assertExists()
        compose.onNodeWithText("TASKS (1)").assertExists()
        compose.onNodeWithText("MEMORY (1)").assertExists()

        compose.onNodeWithTag("search_result_Memory_m1").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("m1"), opened.map { it.id })
    }

    @Test
    fun theTasksPillListsTasksWithoutAWord() {
        screen()
        compose.onNodeWithTag("global_search_scope_tasks").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("search_result_Task_t1").assertExists()
        compose.onNodeWithTag("search_result_Chat_c1").assertDoesNotExist()
    }
}
