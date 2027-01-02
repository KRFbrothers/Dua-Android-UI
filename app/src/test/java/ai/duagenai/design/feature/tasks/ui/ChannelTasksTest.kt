package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A channel's own tasks on its Channel info. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp")
class ChannelTasksTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @After
    fun tearDown() = TaskAttention.clear()

    private fun task(
        id: String,
        state: DuaTaskState,
        chat: String? = "c1",
    ) = DuaTask(id = id, title = "Task $id", state = state, createdAtMs = 1L, conversationId = chat)

    private fun section(
        load: TasksLoad,
        onRetry: () -> Unit = {},
        onTaskAction: (DuaTask, DuaTaskAction) -> Unit = { _, _ -> },
        onOpenTask: (DuaTask) -> Unit = {},
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ChannelTasksSection(
                        channelId = "c1",
                        load = load,
                        onRetry = onRetry,
                        onAdd = {},
                        onTaskAction = onTaskAction,
                        onOpenTask = onOpenTask,
                        nowMs = 2L,
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    fun onlyTheChannelsOwnTasksShowWithWhatNeedsTheOwnerFirst() {
        val calls = mutableListOf<Pair<String, DuaTaskAction>>()
        val opened = mutableListOf<String>()
        section(
            TasksLoad.Loaded(
                listOf(
                    task("running", DuaTaskState.Running),
                    task("waiting", DuaTaskState.Queued, chat = "C1"),
                    task("failed", DuaTaskState.Failed),
                    task("other", DuaTaskState.Failed, chat = "c2"),
                    task("old", DuaTaskState.Failed, chat = null),
                ),
            ),
            onTaskAction = { task, action -> calls += task.id to action },
            onOpenTask = { opened += it.id },
        )
        compose.onNodeWithText("Tasks \u00b7 3").assertExists()
        compose.onNodeWithTag("task_row_other").assertDoesNotExist()
        compose.onNodeWithTag("task_row_old").assertDoesNotExist()
        val tops =
            listOf("failed", "waiting", "running").map {
                compose.onNodeWithTag("task_row_$it").getUnclippedBoundsInRoot().top
            }
        assertEquals(tops.sorted(), tops)
        listOf("failed", "waiting", "running").forEach { tap("task_run_button_$it") }
        assertEquals(
            listOf(
                "failed" to DuaTaskAction.Retry,
                "waiting" to DuaTaskAction.Start,
                "running" to DuaTaskAction.Cancel,
            ),
            calls,
        )
        tap("task_row_waiting")
        assertEquals(listOf("waiting"), opened)
    }

    @Test
    fun finishedTasksStayFoldedUntilTapped() {
        section(TasksLoad.Loaded(listOf(task("d", DuaTaskState.Completed), task("s", DuaTaskState.Stopped))))
        compose.onNodeWithText("Done \u00b7 2").assertExists()
        compose.onNodeWithTag("task_row_d").assertDoesNotExist()
        compose.onNodeWithTag("channel_tasks_empty").assertDoesNotExist()
        tap("channel_tasks_done")
        compose.onNodeWithTag("task_row_d").assertExists()
        compose.onNodeWithTag("task_row_s").assertExists()
    }

    @Test
    fun aChannelWithNoTasksSaysSoAndOffersToAddOne() {
        section(TasksLoad.Loaded(listOf(task("other", DuaTaskState.Queued, chat = "c2"))))
        compose.onNodeWithTag("channel_tasks_empty").assertExists()
        compose.onNodeWithTag("channel_tasks_add").assertExists()
        compose.onNodeWithTag("channel_tasks_done").assertDoesNotExist()
    }

    @Test
    fun aFailedLoadSaysSoWithRetryAndNotThatThereAreNoTasks() {
        var retried = 0
        section(TasksLoad.Failed(""), onRetry = { retried++ })
        compose.onNodeWithText("Couldn\u2019t load your tasks.").assertExists()
        compose.onNodeWithTag("channel_tasks_empty").assertDoesNotExist()
        tap("channel_tasks_retry")
        assertEquals(1, retried)
    }

    private fun route(
        load: suspend () -> List<DuaTask>,
        onCreate: suspend (String) -> DuaTask = { error("unused") },
        onAction: suspend (DuaTask, DuaTaskAction) -> DuaTask = { _, _ -> error("unused") },
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChannelTasksRoute(
                    viewModel = viewModel(factory = TasksViewModel.factory()),
                    channel = ChatChannel(id = "c1", title = "Trips"),
                    load = load,
                    onCreateTask = onCreate,
                    onAction = onAction,
                    onOpenTask = {},
                )
            }
        }
        compose.waitForIdle()
    }

    /** The shared list feeds search and the Sidebar's dot, so a channel must not cut it down to its own tasks. */
    @Test
    fun aNewTaskLandsInTheChannelAndTheSharedListStaysWhole() {
        val prompts = mutableListOf<String>()
        route(
            load = { listOf(task("other", DuaTaskState.Queued, chat = "c2")) },
            onCreate = { prompt ->
                prompts += prompt
                task("new", DuaTaskState.Queued)
            },
        )
        tap("channel_tasks_add")
        compose.onNodeWithText("New task in Trips").assertExists()
        compose.onNodeWithTag("task_create_title_input").performTextInput("Book train")
        tap("task_create_submit")
        assertEquals(listOf("Book train"), prompts)
        compose.onNodeWithTag("task_create_sheet").assertDoesNotExist()
        compose.onNodeWithTag("task_row_new").assertExists()
        assertEquals(
            setOf("new", "other"),
            TaskAttention.tasks.value
                .map { it.id }
                .toSet(),
        )
    }

    @Test
    fun aFailedStartIsToldOnThePage() {
        route(
            load = { listOf(task("q", DuaTaskState.Queued)) },
            onAction = { _, _ -> throw IllegalStateException("no") },
        )
        tap("task_run_button_q")
        compose.onNodeWithTag("channel_tasks_error").assertExists()
        assertTrue(TaskAttention.loaded.value)
    }
}
