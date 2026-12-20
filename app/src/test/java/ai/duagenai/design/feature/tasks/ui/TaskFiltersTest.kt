package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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

/** The Tasks screen's Dua-Duet filters: search, sort, status chips and the menu. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TaskFiltersTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun task(id: String, state: DuaTaskState, at: Long, title: String = "Task $id") =
        DuaTask(id = id, title = title, state = state, createdAtMs = at)

    private val tasks = listOf(
        task("q", DuaTaskState.Queued, 5, "Plan the trip"),
        task("r", DuaTaskState.Running, 4, "Draft reply"),
        task("d", DuaTaskState.Completed, 9, "Old report"),
        task("s", DuaTaskState.Stopped, 8, "Stopped scan"),
        task("f", DuaTaskState.Failed, 2, "Mail digest"),
        task("t", DuaTaskState.TimedOut, 3, "Slow export"),
    )

    @Test
    fun byDefaultOnlyOpenTasksShowNeedsYouFirst() {
        val shown = filterAndSortTasks(tasks, "", DEFAULT_TASK_STATES, TaskSort.Status)
        assertEquals(listOf("t", "f", "q", "r"), shown.map { it.id })
    }

    @Test
    fun recentSortsNewestFirstAndSearchMatchesTitleOrPrompt() {
        val all = DuaTaskState.entries.toSet()
        assertEquals(listOf("d", "s", "q", "r", "t", "f"), filterAndSortTasks(tasks, "", all, TaskSort.Recent).map { it.id })
        assertEquals(listOf("r"), filterAndSortTasks(tasks, "draft", all, TaskSort.Recent).map { it.id })
        val withPrompt = listOf(task("p", DuaTaskState.Queued, 1, "Untitled").copy(prompt = "Find cheap flights"))
        assertEquals(listOf("p"), filterAndSortTasks(withPrompt, "flights", all, TaskSort.Status).map { it.id })
    }

    @Test
    fun aChipFirstNarrowsToItsStateThenAddsAndRemovingTheLastGoesBack() {
        val onlyDone = quickToggleState(DEFAULT_TASK_STATES, DuaTaskState.Completed)
        assertEquals(setOf(DuaTaskState.Completed), onlyDone)
        val doneAndFailed = quickToggleState(onlyDone, DuaTaskState.Failed)
        assertEquals(setOf(DuaTaskState.Completed, DuaTaskState.Failed), doneAndFailed)
        assertEquals(DEFAULT_TASK_STATES, quickToggleState(setOf(DuaTaskState.Completed), DuaTaskState.Completed))
        assertEquals(DEFAULT_TASK_STATES - DuaTaskState.Queued, menuToggleState(DEFAULT_TASK_STATES, DuaTaskState.Queued))
    }

    private fun screen() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(load = { tasks })
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun theDoneChipShowsFinishedTasksAndResetBringsBackTheOpenOnes() {
        screen()
        compose.onNodeWithText("Old report").assertDoesNotExist()
        compose.onNodeWithText("Draft reply").assertExists()

        compose.onNodeWithTag("tasks_chip_status_completed").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Old report").assertExists()
        compose.onNodeWithText("Draft reply").assertDoesNotExist()
        compose.onNodeWithTag("tasks_filter_dot", useUnmergedTree = true).assertExists()

        compose.onNodeWithTag("tasks_chip_reset").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Old report").assertDoesNotExist()
        compose.onNodeWithText("Draft reply").assertExists()
    }

    @Test
    fun searchNarrowsTheListAndANoMatchOffersReset() {
        screen()
        compose.onNodeWithTag("tasks_search_toggle_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("tasks_search_input").performTextInput("plan")
        compose.waitForIdle()
        compose.onNodeWithText("Plan the trip").assertExists()
        compose.onNodeWithText("Draft reply").assertDoesNotExist()

        compose.onNodeWithTag("tasks_search_input").performTextInput("zzz")
        compose.waitForIdle()
        compose.onNodeWithTag("tasks_empty_reset_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Draft reply").assertExists()
    }

    @Test
    fun theSortChipCyclesFromStatusToRecent() {
        screen()
        compose.onNodeWithText("Sort: Status").assertExists()
        compose.onNodeWithTag("tasks_sort_cycle_chip").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Sort: Recent").assertExists()
    }
}
