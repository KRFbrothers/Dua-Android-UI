package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.data.pulseTasks
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.feature.tasks.ui.DuaTaskAction
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Workspace Pulse (Dua-Duet `HomeScreen`), which the clean Dua home no longer draws: which tasks show, the header, and Start / Stop / Retry. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class HomePulseTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @After
    fun clearTasks() = TaskAttention.clear()

    private fun task(id: String, state: DuaTaskState, at: Long, title: String = "Task $id") =
        DuaTask(id = id, title = title, state = state, createdAtMs = at)

    @Test
    fun pulsePicksTwoOpenTasksFailedFirstThenRunningThenQueued() {
        val tasks = listOf(
            task("q", DuaTaskState.Queued, 5),
            task("r", DuaTaskState.Running, 1),
            task("d", DuaTaskState.Completed, 9),
            task("s", DuaTaskState.Stopped, 9),
            task("f", DuaTaskState.Failed, 2),
            task("t", DuaTaskState.TimedOut, 3),
        )
        assertEquals(listOf("t", "f"), pulseTasks(tasks).map { it.id })
        assertEquals(listOf("t", "f", "r", "q"), pulseTasks(tasks, max = 10).map { it.id })
        assertTrue(pulseTasks(listOf(task("d", DuaTaskState.Completed, 1))).isEmpty())
    }

    @Test
    fun replacingATaskUpdatesTheListAndTheDot() {
        TaskAttention.update(listOf(task("q", DuaTaskState.Queued, 1)))
        assertTrue(TaskAttention.needsOwner.value)
        TaskAttention.replace(task("q", DuaTaskState.Running, 1))
        assertEquals(DuaTaskState.Running, TaskAttention.tasks.value.single().state)
        assertFalse(TaskAttention.needsOwner.value)
    }

    private fun pulse(
        tasks: List<DuaTask>,
        needsYou: Int = 0,
        onOpenTasks: () -> Unit = {},
        onAction: ((DuaTask, DuaTaskAction) -> Unit)? = null,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeWorkspacePulse(
                    tasks = tasks,
                    needsYouCount = needsYou,
                    busyTaskIds = emptySet(),
                    onOpenTasks = onOpenTasks,
                    onAction = onAction,
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun noOpenTasksShowsNoPulse() {
        pulse(emptyList())
        compose.onNodeWithTag("home_workspace_pulse_section").assertDoesNotExist()
    }

    @Test
    fun theHeaderCountsTasksThatNeedYouAndAllTasksOpensTasks() {
        var opened = 0
        pulse(listOf(task("q", DuaTaskState.Queued, 1, "Plan the week")), needsYou = 1, onOpenTasks = { opened++ })
        compose.onNodeWithText("NEEDS YOU (1)").assertExists()
        compose.onNodeWithText("Plan the week").assertExists()
        compose.onNodeWithTag("home_pulse_view_all_tasks").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, opened)
    }

    @Test
    fun withNothingWaitingTheHeaderSaysWorkspacePulse() {
        pulse(listOf(task("r", DuaTaskState.Running, 1)))
        compose.onNodeWithText("WORKSPACE PULSE").assertExists()
    }

    @Test
    fun theCircleStartsAQueuedTaskAndStopsARunningOne() {
        val calls = mutableListOf<Pair<String, DuaTaskAction>>()
        pulse(
            listOf(
                task("q", DuaTaskState.Queued, 1, "Plan the week"),
                task("r", DuaTaskState.Running, 2, "Check mails"),
            ),
            onAction = { t, a -> calls += t.id to a },
        )
        compose.onNodeWithContentDescription("Start Plan the week").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Stop Check mails").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("q" to DuaTaskAction.Start, "r" to DuaTaskAction.Cancel), calls)
    }

    @Test
    fun theCircleRetriesAFailedTask() {
        val calls = mutableListOf<Pair<String, DuaTaskAction>>()
        pulse(listOf(task("f", DuaTaskState.Failed, 1, "Draft reply")), onAction = { t, a -> calls += t.id to a })
        compose.onNodeWithContentDescription("Retry Draft reply").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("f" to DuaTaskAction.Retry), calls)
    }

    @Test
    fun signedOutCardsHaveNoCircle() {
        pulse(listOf(task("q", DuaTaskState.Queued, 1)))
        compose.onNodeWithTag("home_pulse_run_q").assertDoesNotExist()
    }

    @Test
    fun aCardOpensToShowWhatDuaWrote() {
        pulse(listOf(task("f", DuaTaskState.Failed, 1, "Draft reply").copy(error = "Mail server timed out", steps = listOf("Read inbox"))))
        // The clickable card merges its children, so the details' own tag is in the unmerged tree.
        compose.onNodeWithTag("home_pulse_details_f", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("home_pulse_task_card_0").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("home_pulse_details_f", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Mail server timed out").assertExists()
        compose.onNodeWithText("• Read inbox").assertExists()
    }

    /** The clean Dua home draws no Pulse or chips; its open tasks are in the Everything Hub behind the orb. */
    @Test
    fun theCleanHomeKeepsOpenTasksInTheEverythingHub() {
        var opened = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    pulseTasks = listOf(task("q", DuaTaskState.Queued, 1, "Plan the week")),
                    pulseNeedsYouCount = 1,
                    onOpenTasks = { opened++ },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("home_workspace_pulse_section").assertDoesNotExist()
        compose.onNodeWithTag("home_smart_prompts").assertDoesNotExist()
        compose.onNodeWithText("Plan the week").assertDoesNotExist()

        compose.onNodeWithTag("dua_home_top_pill").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("everything_hub_overlay").assertExists()
        compose.onNodeWithText("Plan the week").assertExists()
        compose.onNodeWithText("All tasks").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, opened)
        compose.onNodeWithTag("everything_hub_overlay").assertDoesNotExist()
    }

    /** The Home Everything Hub lists the owner's resolved (Completed) tasks in the Channel Hub's Resolved section. */
    @Test
    fun theEverythingHubShowsResolvedTasksAndOpensTasksFromOne() {
        var opened = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    hubTasks = listOf(
                        task("q", DuaTaskState.Queued, 1, "Plan the week"),
                        task("d", DuaTaskState.Completed, 2, "Send the invoice"),
                    ),
                    onOpenTasks = { opened++ },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("dua_home_top_pill").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("everything_hub_overlay").assertExists()
        compose.onNodeWithTag("everything_hub_resolved_section").performScrollTo()
        compose.onNodeWithTag("everything_hub_resolved_section").assertIsDisplayed()
        compose.onNodeWithText("Send the invoice").assertExists()
        compose.onNodeWithTag("everything_hub_resolved_d").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, opened)
        compose.onNodeWithTag("everything_hub_overlay").assertDoesNotExist()
    }

    /** Without resolved tasks (here the Pulse fallback, hubTasks null) the Everything Hub draws no Resolved section. */
    @Test
    fun theEverythingHubHidesResolvedWhenNoTaskIsResolved() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    pulseTasks = listOf(task("q", DuaTaskState.Queued, 1, "Plan the week")),
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("dua_home_top_pill").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("everything_hub_overlay").assertExists()
        compose.onNodeWithText("Plan the week").assertExists()
        compose.onNodeWithTag("everything_hub_resolved_section").assertDoesNotExist()
    }
}
