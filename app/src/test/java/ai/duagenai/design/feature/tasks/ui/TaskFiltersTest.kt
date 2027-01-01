package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** All tasks' filters: Active or Done, and search. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TaskFiltersTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun task(
        id: String,
        state: DuaTaskState,
        at: Long,
        title: String = "Task $id",
    ) = DuaTask(id = id, title = title, state = state, createdAtMs = at)

    private val tasks =
        listOf(
            task("q", DuaTaskState.Queued, 5, "Plan the trip"),
            task("r", DuaTaskState.Running, 4, "Draft reply"),
            task("d", DuaTaskState.Completed, 9, "Old report"),
            task("s", DuaTaskState.Stopped, 8, "Stopped scan"),
            task("f", DuaTaskState.Failed, 2, "Mail digest"),
            task("t", DuaTaskState.TimedOut, 3, "Slow export"),
        )

    @Test
    fun activeShowsOpenTasksNeedsYouFirst() {
        assertEquals(listOf("t", "f", "q", "r"), filterTasks(tasks, "", TasksView.Active).map { it.id })
    }

    @Test
    fun doneShowsFinishedThenStopped() {
        assertEquals(listOf("d", "s"), filterTasks(tasks, "", TasksView.Done).map { it.id })
    }

    /** Every state is in exactly one half, so no task can be hidden from both. */
    @Test
    fun everyTaskIsInOneHalf() {
        val all = DuaTaskState.entries.map { task(it.name, it, 1) }
        val shown = TasksView.entries.flatMap { filterTasks(all, "", it) }.map { it.id }
        assertEquals(all.map { it.id }.sorted(), shown.sorted())
    }

    @Test
    fun searchMatchesTitleOrPromptInsideTheHalf() {
        assertEquals(listOf("r"), filterTasks(tasks, "draft", TasksView.Active).map { it.id })
        assertEquals(emptyList<String>(), filterTasks(tasks, "draft", TasksView.Done).map { it.id })
        // The search on the page looks in both halves.
        assertEquals(listOf("r", "d"), filterTasks(tasks, "r", null).map { it.id }.filter { it in setOf("r", "d") })
        val withPrompt = listOf(task("p", DuaTaskState.Queued, 1, "Untitled").copy(prompt = "Find cheap flights"))
        assertEquals(listOf("p"), filterTasks(withPrompt, "flights", TasksView.Active).map { it.id })
    }

    private fun screen(tasks: List<DuaTask> = this.tasks) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(load = { tasks })
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun doneShowsFinishedTasksAndActiveBringsBackTheOpenOnes() {
        screen()
        compose.onNodeWithText("Old report").assertDoesNotExist()
        compose.onNodeWithText("Draft reply").assertExists()

        compose.onNodeWithTag("tasks_view_done").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Old report").assertExists()
        compose.onNodeWithText("Draft reply").assertDoesNotExist()

        compose.onNodeWithTag("tasks_view_active").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Old report").assertDoesNotExist()
        compose.onNodeWithText("Draft reply").assertExists()
    }

    /** An empty half says so in one line, and a page with no task at all says how to add one. */
    @Test
    fun anEmptyHalfSaysSo() {
        screen(listOf(task("d", DuaTaskState.Completed, 9, "Old report")))
        compose.onNodeWithText("Nothing needs you right now.").assertExists()
        compose.onNodeWithText("No tasks yet").assertDoesNotExist()
    }

    /** A task added while Done is open is shown at once: the list goes back to Active. */
    @Test
    fun addingATaskFromDoneShowsItInActive() {
        screen()
        compose.onNodeWithTag("tasks_view_done").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("tasks_add_field").performTextInput("Book the train")
        compose.waitForIdle()
        compose.onNodeWithTag("tasks_add_send").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Book the train").assertExists()
    }

    @Test
    fun searchLooksInBothHalvesAndSaysWhenNothingMatches() {
        screen()
        compose.onNodeWithTag("tasks_search_open").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("tasks_view_active").assertDoesNotExist()
        compose.onNodeWithTag("tasks_add_field").assertDoesNotExist()
        compose.onNodeWithTag("tasks_search_input").performTextInput("rep")
        compose.waitForIdle()
        compose.onNodeWithText("Draft reply").assertExists()
        compose.onNodeWithText("Old report").assertExists()
        compose.onNodeWithText("Plan the trip").assertDoesNotExist()

        compose.onNodeWithTag("tasks_search_input").performTextInput("zzz")
        compose.waitForIdle()
        compose.onNodeWithTag("tasks_no_match").assertExists()
        compose.onNodeWithTag("tasks_search_clear").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Draft reply").assertExists()
    }

    @Test
    fun quickAddClampsInputToTaskPromptMaxAndClearsOnSubmit() {
        val added = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksScreen(
                    load = TasksLoad.Loaded(emptyList()),
                    onRetry = {},
                    onAdd = { added += it },
                )
            }
        }
        compose.waitForIdle()

        val oversized = "a".repeat(TASK_PROMPT_MAX + 25)
        // The arrow is there only once something is typed.
        compose.onNodeWithTag("tasks_add_send").assertDoesNotExist()
        compose.onNodeWithTag("tasks_add_field").performTextInput(oversized)
        compose.waitForIdle()
        compose.onNodeWithTag("tasks_add_send").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertEquals(1, added.size)
        assertEquals(TASK_PROMPT_MAX, added.single().length)
        assertEquals("a".repeat(TASK_PROMPT_MAX), added.single())
    }

    /** Only the list scrolls, so a dock it hid must return when an error or an empty result replaces it. */
    @Test
    fun theDockComesBackWhenTheListGoes() {
        var load by mutableStateOf<TasksLoad>(
            TasksLoad.Loaded(List(40) { task("n$it", DuaTaskState.Queued, System.currentTimeMillis() - it) }),
        )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksScreen(
                    load = load,
                    onRetry = {},
                    onAdd = {},
                    bottomBar = { Text("Dock") },
                )
            }
        }
        compose.onNodeWithText("Dock").assertIsDisplayed()

        compose.onNodeWithTag("tasks_list").performTouchInput { swipeUp() }
        compose.waitForIdle()
        compose.onNodeWithText("Dock").assertDoesNotExist()

        load = TasksLoad.Failed("No connection")
        compose.waitForIdle()
        compose.onNodeWithText("Dock").assertIsDisplayed()
    }
}
