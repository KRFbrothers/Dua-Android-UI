package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Verifies semantic haptics on TaskRunPill and TaskPageActions. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TaskHapticsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private class RecordingHapticFeedback : HapticFeedback {
        val events = mutableListOf<HapticFeedbackType>()

        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            events.add(hapticFeedbackType)
        }
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    fun taskRunPillTriggersConfirmForStartAndRetryAndRejectForStop() {
        val recorder = RecordingHapticFeedback()
        val actions = mutableListOf<Pair<String, DuaTaskAction>>()
        val tasks =
            listOf(
                DuaTask(id = "q", title = "Queued task", state = DuaTaskState.Queued, createdAtMs = NOW),
                DuaTask(id = "r", title = "Running task", state = DuaTaskState.Running, createdAtMs = NOW),
                DuaTask(id = "f", title = "Failed task", state = DuaTaskState.Failed, createdAtMs = NOW),
            )
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                DuaGenAITheme(darkTheme = false) {
                    DuaTasksScreen(
                        load = TasksLoad.Loaded(tasks),
                        onRetry = {},
                        onAdd = {},
                        nowMs = NOW,
                        onTaskAction = { task, action -> actions.add(task.id to action) },
                    )
                }
            }
        }
        compose.waitForIdle()

        tap("task_run_button_q")
        tap("task_run_button_r")
        tap("task_run_button_f")

        assertEquals(
            listOf(
                HapticFeedbackType.Confirm,
                HapticFeedbackType.Reject,
                HapticFeedbackType.Confirm,
            ),
            recorder.events,
        )
        assertEquals(
            listOf(
                "q" to DuaTaskAction.Start,
                "r" to DuaTaskAction.Cancel,
                "f" to DuaTaskAction.Retry,
            ),
            actions,
        )
    }

    @Test
    fun taskPageActionsTriggerConfirmForStartAndRejectForCancel() {
        val recorder = RecordingHapticFeedback()
        val actions = mutableListOf<DuaTaskAction>()
        val queued = DuaTask(id = "q", title = "Queued task", state = DuaTaskState.Queued, createdAtMs = NOW)
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                DuaGenAITheme(darkTheme = false) {
                    TaskPage(
                        task = queued,
                        nowMs = NOW,
                        busy = false,
                        onAction = { actions.add(it) },
                        onOpenStudio = null,
                        onDismiss = {},
                    )
                }
            }
        }
        compose.waitForIdle()

        tap("task_view_start_button")
        tap("task_view_cancel_button")

        assertEquals(listOf(HapticFeedbackType.Confirm, HapticFeedbackType.Reject), recorder.events)
        assertEquals(listOf(DuaTaskAction.Start, DuaTaskAction.Cancel), actions)
    }

    @Test
    fun taskPageStopTriggersReject() {
        val recorder = RecordingHapticFeedback()
        val actions = mutableListOf<DuaTaskAction>()
        val running = DuaTask(id = "r", title = "Running task", state = DuaTaskState.Running, createdAtMs = NOW)
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                DuaGenAITheme(darkTheme = false) {
                    TaskPage(
                        task = running,
                        nowMs = NOW,
                        busy = false,
                        onAction = { actions.add(it) },
                        onOpenStudio = null,
                        onDismiss = {},
                    )
                }
            }
        }
        compose.waitForIdle()

        tap("task_view_stop_button")

        assertEquals(listOf(HapticFeedbackType.Reject), recorder.events)
        assertEquals(listOf(DuaTaskAction.Cancel), actions)
    }

    @Test
    fun taskPageRetryTriggersConfirm() {
        val recorder = RecordingHapticFeedback()
        val actions = mutableListOf<DuaTaskAction>()
        val failed = DuaTask(id = "f", title = "Failed task", state = DuaTaskState.Failed, createdAtMs = NOW)
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                DuaGenAITheme(darkTheme = false) {
                    TaskPage(
                        task = failed,
                        nowMs = NOW,
                        busy = false,
                        onAction = { actions.add(it) },
                        onOpenStudio = null,
                        onDismiss = {},
                    )
                }
            }
        }
        compose.waitForIdle()

        tap("task_view_retry_button")

        assertEquals(listOf(HapticFeedbackType.Confirm), recorder.events)
        assertEquals(listOf(DuaTaskAction.Retry), actions)
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
