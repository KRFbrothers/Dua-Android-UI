package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** "Can wait" on All tasks: older tasks fold away, are counted, and "See them" opens them. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TaskCanWaitTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun task(
        id: String,
        state: DuaTaskState,
        ageMs: Long,
        endedAgoMs: Long? = null,
    ) = DuaTask(
        id = id,
        title = "Task $id",
        state = state,
        createdAtMs = NOW - ageMs,
        endedAtMs = endedAgoMs?.let { NOW - it } ?: 0L,
    )

    private fun screen(
        vararg tasks: DuaTask,
        onTaskAction: (DuaTask, DuaTaskAction) -> Unit = { _, _ -> },
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksScreen(
                    load = TasksLoad.Loaded(tasks.toList()),
                    onRetry = {},
                    onAdd = {},
                    nowMs = NOW,
                    onTaskAction = onTaskAction,
                )
            }
        }
        compose.waitForIdle()
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    fun aTaskCanWaitFromThreeDaysOn() {
        assertFalse(task("a", DuaTaskState.Queued, 3 * DAY - 1).canWait(NOW))
        assertTrue(task("b", DuaTaskState.Queued, 3 * DAY).canWait(NOW))
    }

    /** An old task that was retried and failed today is news again. */
    @Test
    fun theAgeCountsFromWhenTheTaskEnded() {
        assertFalse(task("a", DuaTaskState.Failed, 30 * DAY, endedAgoMs = DAY).canWait(NOW))
        assertTrue(task("b", DuaTaskState.Failed, 30 * DAY, endedAgoMs = 4 * DAY).canWait(NOW))
    }

    @Test
    fun aTaskWithNoTimeIsNeverHidden() {
        assertFalse(task("a", DuaTaskState.Queued, ageMs = NOW).canWait(NOW))
    }

    @Test
    fun olderTasksComeLastAndARunningOneStaysUnderWorkingNow() {
        val sections =
            buildTaskSections(
                listOf(
                    task("oldFailed", DuaTaskState.Failed, 6 * DAY),
                    task("new", DuaTaskState.Queued, DAY),
                    task("oldQueued", DuaTaskState.Queued, 5 * DAY),
                    task("oldRunning", DuaTaskState.Running, 9 * DAY),
                ),
                NOW,
            )
        assertEquals(
            listOf(
                "needs_you" to listOf("new"),
                "working" to listOf("oldRunning"),
                "can_wait" to listOf("oldFailed", "oldQueued"),
            ),
            sections.map { section -> section.key to section.tasks.map { it.id } },
        )
    }

    @Test
    fun canWaitStartsFoldedWithItsCountAndOpensOnATap() {
        val calls = mutableListOf<Pair<String, DuaTaskAction>>()
        screen(
            task("new", DuaTaskState.Queued, DAY),
            task("old", DuaTaskState.Failed, 6 * DAY),
        ) { task, action -> calls += task.id to action }
        compose.onNodeWithText("Can wait \u00b7 1").assertExists()
        compose.onNodeWithTag("task_row_new").assertExists()
        compose.onNodeWithTag("task_row_old").assertDoesNotExist()
        compose.onNodeWithTag("tasks_nothing_new").assertDoesNotExist()

        click("tasks_can_wait_header")
        compose.onNodeWithTag("task_row_old").assertExists()
        compose.onNodeWithContentDescription("Retry Task old").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("old" to DuaTaskAction.Retry), calls)

        click("tasks_can_wait_header")
        compose.onNodeWithTag("task_row_old").assertDoesNotExist()
    }

    @Test
    fun seeThemOpensTheOlderTasksWhenNothingNewNeedsTheOwner() {
        screen(
            task("old1", DuaTaskState.Failed, 6 * DAY),
            task("old2", DuaTaskState.Queued, 12 * DAY),
        )
        compose.onNodeWithText("Needs you").assertDoesNotExist()
        compose.onNodeWithText("Nothing new needs you").assertExists()
        compose.onNodeWithText("2 older tasks are under Can wait.").assertExists()

        click("tasks_see_them")
        compose.onNodeWithTag("tasks_nothing_new").assertDoesNotExist()
        compose.onNodeWithText("Nothing new needs you.").assertExists()
        compose.onNodeWithTag("task_row_old1").assertExists()
        compose.onNodeWithTag("task_row_old2").assertExists()
    }

    /** With a long list of running tasks the older ones are off the page, so "See them" goes to them. */
    @Test
    fun seeThemScrollsToTheOlderTasks() {
        val running = Array(20) { task("r$it", DuaTaskState.Running, DAY) }
        screen(*running, task("old", DuaTaskState.Queued, 6 * DAY))
        compose.onNodeWithTag("task_row_old").assertDoesNotExist()

        click("tasks_see_them")
        compose.onNodeWithTag("task_row_old").assertIsDisplayed()
    }

    @Test
    fun theSearchFindsAnOlderTaskWithoutOpeningCanWait() {
        screen(task("old", DuaTaskState.Queued, 6 * DAY))
        click("tasks_search_open")
        compose.onNodeWithTag("tasks_search_input").performTextInput("old")
        compose.waitForIdle()
        compose.onNodeWithTag("task_row_old").assertExists()
    }

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val DAY = 24 * 60 * 60_000L
    }
}
