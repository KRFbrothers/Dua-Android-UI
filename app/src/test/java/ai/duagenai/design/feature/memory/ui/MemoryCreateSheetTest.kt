package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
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

/** The new memory page sheet: its fields, the topic pills and Create. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MemoryCreateSheetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aTopicPillFillsTheTopicAndCreateSendsTheFields() {
        val created = mutableListOf<Triple<String, String, String>>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                MemoryCreateSheetContent(
                    onCancel = {},
                    onCreate = { title, topic, body -> created += Triple(title, topic, body) },
                )
            }
        }
        compose.onNodeWithTag("memory_create_submit").assertIsNotEnabled()
        compose.onNodeWithTag("memory_create_title").performTextInput("Trip plan")
        compose.onNodeWithTag("memory_create_body").performTextInput("Book the train.")
        compose.onNodeWithTag("memory_create_topic_pill_1").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose
            .onNodeWithTag("memory_create_submit")
            .assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf(Triple("Trip plan", "Personal", "Book the train.")), created)
    }

    @Test
    fun newTopicOpensItsFieldAndASecondTapOnAPillTakesTheTopicOff() {
        val created = mutableListOf<Triple<String, String, String>>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                MemoryCreateSheetContent(
                    onCancel = {},
                    onCreate = { title, topic, body -> created += Triple(title, topic, body) },
                )
            }
        }

        fun tap(tag: String) {
            compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
            compose.waitForIdle()
        }
        compose.onNodeWithTag("memory_create_title").performTextInput("Trip plan")
        compose.onNodeWithTag("memory_create_topic").assertDoesNotExist()
        tap("memory_create_topic_pill_3")
        compose.onNodeWithTag("memory_create_topic").performTextInput("Travel")
        tap("memory_create_submit")
        tap("memory_create_topic_pill_0")
        tap("memory_create_topic_pill_0")
        tap("memory_create_submit")
        assertEquals(listOf("Travel", ""), created.map { it.second })
    }
}
