package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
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

/** Dua-Duet `CreateTaskBottomSheet` on Tasks: title and details become one prompt. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class NewTaskSheetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun thePromptIsTheTitleThenTheDetails() {
        assertEquals("Book train", newTaskPrompt("  Book train ", "   "))
        assertEquals("Book train\n\nFriday, window seat", newTaskPrompt("Book train", "Friday, window seat"))
    }

    @Test
    fun createSendsThePromptAndIsOffWithoutATitle() {
        val created = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NewTaskSheetContent(initialTitle = "", adding = false, onClose = {}, onCreate = { created += it })
            }
        }
        compose.onNodeWithTag("task_create_submit").assertIsNotEnabled()
        compose.onNodeWithTag("task_create_title_input").performTextInput("Book train")
        compose.onNodeWithTag("task_create_summary_input").performTextInput("Friday")
        compose.waitForIdle()
        compose.onNodeWithTag("task_create_submit").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("Book train\n\nFriday"), created)
    }
}
