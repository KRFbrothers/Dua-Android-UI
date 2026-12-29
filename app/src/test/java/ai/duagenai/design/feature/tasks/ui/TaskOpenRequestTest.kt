package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.data.TaskOpenRequest
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A task asked for from Global search opens in its detail sheet on the Tasks tab. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TaskOpenRequestTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @After
    fun clear() = TaskOpenRequest.consume()

    private fun screen(tasks: List<DuaTask>) {
        compose.setContent {
            val requested by TaskOpenRequest.taskId.collectAsState()
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(
                    load = { tasks },
                    openTaskRequest = requested,
                    onOpenTaskRequestHandled = TaskOpenRequest::consume,
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun aRequestedTaskOpensItsSheetEvenWhenTheFilterHidesIt() {
        TaskOpenRequest.request("done")
        screen(
            listOf(DuaTask(id = "done", title = "Send the invoice", state = DuaTaskState.Completed, createdAtMs = 1)),
        )
        compose.onNodeWithTag("task_detail_view_sheet").assertExists()
        compose.onNodeWithText("Send the invoice").assertExists()
        assertNull(TaskOpenRequest.taskId.value)
    }

    @Test
    fun anUnknownTaskIsDroppedWithoutASheet() {
        TaskOpenRequest.request("gone")
        screen(listOf(DuaTask(id = "q", title = "Plan the trip", state = DuaTaskState.Queued, createdAtMs = 1)))
        compose.onNodeWithTag("task_detail_view_sheet").assertDoesNotExist()
        assertNull(TaskOpenRequest.taskId.value)
    }
}
