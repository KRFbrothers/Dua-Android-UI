package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.data.InMemoryMemoryDataSource
import ai.duagenai.design.core.data.MemoryDataSource
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.network.ApiError
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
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

    @Test
    fun createMemorySheetWaitsForServerSuccessAndPreservesInputOnFailure() {
        var attempt = 0
        val secondAttempt = CompletableDeferred<MemoryItem>()
        val inner = InMemoryMemoryDataSource(seed = emptyList(), loadDelayMs = 0)
        val source =
            object : MemoryDataSource by inner {
                override suspend fun add(item: MemoryItem): MemoryItem {
                    attempt += 1
                    if (attempt == 1) {
                        throw ApiError(status = 500, retryable = true, userMessage = "Memory store unavailable.")
                    }
                    secondAttempt.await()
                    return inner.add(item)
                }
            }
        val repo = MemoryRepository(dataSource = source)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                MemoryScreen(repository = repo)
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("space_new_button")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("space_new_button").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("space_new_memory")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("space_new_memory").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_create_sheet")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("memory_create_title").performTextInput("Packing list")
        compose.onNodeWithTag("memory_create_body").performTextInput("Passport and charger")
        compose.onNodeWithTag("memory_create_submit").performSemanticsAction(SemanticsActions.OnClick)

        // Failure keeps the sheet open with typed inputs intact and shows inline error.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_create_error")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Memory store unavailable.").assertExists()
        compose.onNodeWithText("Packing list").assertExists()
        compose.onNodeWithText("Passport and charger").assertExists()

        // Retry stays open with loading indicator until server confirms.
        compose.onNodeWithTag("memory_create_submit").assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_create_error")).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("memory_create_sheet").assertExists()
        compose.onNodeWithTag("memory_create_submit").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Saving memory page").assertExists()

        secondAttempt.complete(
            MemoryItem(
                id = "mem_1",
                title = "Packing list",
                summary = "Passport and charger",
                timestamp = "",
                category = "Note",
            ),
        )
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_create_sheet")).fetchSemanticsNodes().isEmpty()
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
