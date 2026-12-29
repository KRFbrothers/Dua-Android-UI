package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Verifies heading semantics on ChatScreen task history and modal sheets. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatHeadingSemanticsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val isHeadingMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit)

    @Test
    fun taskHistorySheetTitleExposesHeading() {
        val title = compose.activity.getString(R.string.chat_task_history_title)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatTaskHistorySheet(
                    tasks = emptyList(),
                    loading = false,
                    onDismiss = {},
                    onStartNewTask = {},
                    onOpenAllTasks = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title).assert(isHeadingMatcher)
    }

    @Test
    fun pinnedMessagesSheetTitleExposesHeading() {
        val title = compose.activity.getString(R.string.chat_pinned_sheet_title)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                PinnedMessagesSheet(
                    pinned = listOf(SavedMessage(who = "assistant", text = "Pinned note", time = "10:00")),
                    onDismiss = {},
                    onJump = {},
                    onUnpin = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title).assert(isHeadingMatcher)
    }

    @Test
    fun forwardTargetsSheetTitleExposesHeading() {
        val title = compose.activity.getString(R.string.chat_forward_title)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ForwardTargetsSheet(
                    targets = listOf(ConversationItem(id = "c1", title = "Work chat")),
                    onDismiss = {},
                    onPick = { _, _ -> },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title).assert(isHeadingMatcher)
    }

    @Test
    fun memoryPickerSheetTitleExposesHeading() {
        val title = compose.activity.getString(R.string.chat_attach_memory_title)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                MemoryPickerSheet(
                    memories =
                        listOf(
                            MemoryItem(
                                id = "m1",
                                title = "Release notes",
                                summary = "Summary",
                                timestamp = "2026-12-23",
                                category = "work",
                            ),
                        ),
                    attachedIds = emptySet(),
                    onToggleMemory = { _, _ -> },
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title).assert(isHeadingMatcher)
    }
}
