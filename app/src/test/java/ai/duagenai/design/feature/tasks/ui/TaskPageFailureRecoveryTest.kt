package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.DuaTaskStepState
import ai.duagenai.design.core.ui.FailureCategory
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Verifies [TaskPage] structured failure causes, `failureGlyph`, and `TaskPageActions` recovery
 * buttons (`Edit & retry`, `Reconnect`, `Sign in`, and `Retry`) on failed and timed-out tasks.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TaskPageFailureRecoveryTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun failedTaskShowsFailureGlyphCauseAndEditAndRetryAlongsideRetry() {
        val task =
            DuaTask(
                id = "f1",
                title = "Weekly report",
                prompt = "Summarize weekly metrics",
                state = DuaTaskState.Failed,
                createdAtMs = 1L,
                error = "Server temporarily unavailable",
                steps = listOf("Collect metrics"),
                stepStates = listOf(DuaTaskStepState.Failed),
            )
        var retried = 0
        var editedTask: DuaTask? = null

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                TaskPage(
                    task = task,
                    nowMs = 100L,
                    busy = false,
                    onAction = { if (it == DuaTaskAction.Retry) retried++ },
                    onOpenStudio = null,
                    onDismiss = {},
                    onEditAndRetry = { editedTask = it },
                )
            }
        }
        compose.waitForIdle()

        assertEquals(FailureCategory.Server, taskFailureCause(task).category)
        compose.onNodeWithTag("task_view_error_glyph").assertExists()
        compose
            .onNodeWithText(compose.activity.getString(R.string.failure_cause_server))
            .assertExists()
        compose
            .onNodeWithTag("task_view_retry_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performSemanticsAction(SemanticsActions.OnClick)
        compose
            .onNodeWithTag("task_view_edit_retry_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertEquals(1, retried)
        assertEquals(task, editedTask)
    }

    @Test
    fun timedOutTaskWithoutErrorTextShowsTimeoutCauseGlyphAndEditAndRetry() {
        val task =
            DuaTask(
                id = "t1",
                title = "Deep research",
                state = DuaTaskState.TimedOut,
                createdAtMs = 1L,
                error = null,
            )
        var edited = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                TaskPage(
                    task = task,
                    nowMs = 100L,
                    busy = false,
                    onAction = {},
                    onOpenStudio = null,
                    onDismiss = {},
                    onEditAndRetry = { edited++ },
                )
            }
        }
        compose.waitForIdle()

        assertEquals(FailureCategory.Timeout, taskFailureCause(task).category)
        compose.onNodeWithTag("task_view_error").assertExists()
        compose.onNodeWithTag("task_view_error_glyph").assertExists()
        compose
            .onNodeWithText(compose.activity.getString(R.string.failure_cause_timeout))
            .assertExists()
        compose
            .onNodeWithTag("task_view_edit_retry_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertEquals(1, edited)
    }

    @Test
    fun connectorFailureShowsReconnectAlongsideRetryAndInvokesOnReconnect() {
        val task =
            DuaTask(
                id = "c1",
                title = "Sync Gmail",
                state = DuaTaskState.Failed,
                createdAtMs = 1L,
                error = "Gmail connector token expired",
            )
        var reconnected = 0
        var retried = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                TaskPage(
                    task = task,
                    nowMs = 100L,
                    busy = false,
                    onAction = { if (it == DuaTaskAction.Retry) retried++ },
                    onOpenStudio = null,
                    onDismiss = {},
                    onReconnect = { reconnected++ },
                )
            }
        }
        compose.waitForIdle()

        assertEquals(FailureCategory.Auth, taskFailureCause(task).category)
        compose.onNodeWithText(compose.activity.getString(R.string.tasks_detail_reconnect)).assertIsDisplayed()
        compose
            .onNodeWithTag("task_view_auth_recovery_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performSemanticsAction(SemanticsActions.OnClick)
        compose
            .onNodeWithTag("task_view_retry_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertEquals(1, reconnected)
        assertEquals(1, retried)
    }

    @Test
    fun authFailureShowsSignInAlongsideRetry() {
        val task =
            DuaTask(
                id = "a1",
                title = "Fetch workspace",
                state = DuaTaskState.Failed,
                createdAtMs = 1L,
                error = "Unauthorized session, please sign in",
            )
        var reconnected = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                TaskPage(
                    task = task,
                    nowMs = 100L,
                    busy = false,
                    onAction = {},
                    onOpenStudio = null,
                    onDismiss = {},
                    onReconnect = { reconnected++ },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText(compose.activity.getString(R.string.action_sign_in)).assertIsDisplayed()
        compose
            .onNodeWithTag("task_view_auth_recovery_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertEquals(1, reconnected)
    }
}
