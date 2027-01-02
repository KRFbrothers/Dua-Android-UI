package ai.duagenai.design.core.ui

import ai.duagenai.design.core.data.ChannelRule
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Channel info in the Dua-Duet ChannelHub look: the hero and the counted rules section. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp")
class ChannelInfoHubDuetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theHeroAndTheCountedRulesSectionShow() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChannelInfoContent(
                    channel = ChatChannel(id = "c1", title = "Email checker", icon = "mail", color = "blue"),
                    rules =
                        ChannelRulesState.Loaded(
                            listOf(ChannelRule("r1", "Only important mails"), ChannelRule("r2", "Update me at 8")),
                        ),
                    deleteFailed = false,
                    onDeleteRule = {},
                    onRetry = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("channel_info_hero").assertExists()
        compose.onNodeWithText("Saved rules · 2").assertExists()
        compose.onNodeWithTag("channel_rule_r2").assertExists()
    }

    private fun canvas(
        id: String,
        chat: String?,
    ) = ArtifactItem(id = id, title = id, type = "document", timestamp = "", sizeBytes = 0, conversationId = chat)

    @Test
    fun aChannelShowsOnlyItsOwnCanvasesAndEverythingShowsAll() {
        val all = listOf(canvas("mine", "c1"), canvas("other", "c2"), canvas("manual", null))
        val channel = ChatChannel(id = "c1", title = "Email checker")
        assertEquals(listOf("mine"), channelArtifacts(channel, all).map { it.id })
        assertEquals(all, channelArtifacts(channel.copy(everything = true), all))
    }

    @Test
    fun aChannelsOwnTasksTakeThePlaceOfTheAllTasksRow() {
        hub(tasks = null, channelTasks = { Text("My channel tasks") })
        compose.onNodeWithText("My channel tasks").assertExists()
        compose.onNodeWithTag("channel_hub_all_tasks").assertDoesNotExist()
        compose.onNodeWithTag("channel_hub_important_header").assertDoesNotExist()
    }

    /** Signed out a channel has no tasks of its own to show, so its hub keeps the way to Tasks. */
    @Test
    fun withoutItsOwnTasksTheHubKeepsOnlyTheAllTasksRow() {
        hub(tasks = null)
        compose.onNodeWithTag("channel_hub_important_header").assertDoesNotExist()
        compose.onNodeWithTag("channel_hub_all_tasks").assertExists()
    }

    @Test
    fun anImportantTaskOpensThatTask() {
        val opened = mutableListOf<String>()
        hub(
            tasks = listOf(DuaTask(id = "t1", title = "Mail digest", state = DuaTaskState.Failed, createdAtMs = 1)),
            onOpenTask = { opened += it.id },
        )
        compose.onNodeWithText("Mail digest").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("t1"), opened)
    }

    private fun delete(
        step: ChannelDeleteStep?,
        runningSchedules: Int? = 0,
    ) = ChannelDelete(step = step, runningSchedules = runningSchedules, onAsk = {}, onCancel = {}, onConfirm = {})

    @Test
    fun onlyAChannelThatCanBeDeletedOffersIt() {
        hub(tasks = null)
        compose.onNodeWithTag("channel_delete").assertDoesNotExist()
    }

    @Test
    fun deletingAsksFirstAndSaysWhichSchedulesKeepRunning() {
        hub(tasks = null, delete = delete(ChannelDeleteStep.Ask, runningSchedules = 1))
        compose.onNodeWithTag("channel_delete").assertExists()
        compose.onNodeWithText("Delete “Email checker”?").assertExists()
        compose
            .onNodeWithTag("channel_delete_schedules")
            .assertTextEquals("1 schedule will keep running. To stop it, turn it off in Schedule first.")
        compose.onNodeWithTag("channel_delete_failed").assertDoesNotExist()
    }

    /** Schedules that did not load must not read as none. */
    @Test
    fun unknownSchedulesAreStillWarnedAbout() {
        hub(tasks = null, delete = delete(ChannelDeleteStep.Ask, runningSchedules = null))
        compose
            .onNodeWithTag("channel_delete_schedules")
            .assertTextEquals("Any schedules it has will keep running. To stop them, turn them off in Schedule first.")
    }

    @Test
    fun aFailedDeleteKeepsTheDialogWithTryAgain() {
        hub(tasks = null, delete = delete(ChannelDeleteStep.Failed))
        compose.onNodeWithTag("channel_delete_failed").assertExists()
        compose.onNodeWithText("Try again").assertExists()
        compose.onNodeWithTag("channel_delete_schedules").assertDoesNotExist()
    }

    private fun hub(
        tasks: List<DuaTask>?,
        onOpenTask: (DuaTask) -> Unit = {},
        channelTasks: (@Composable () -> Unit)? = null,
        delete: ChannelDelete? = null,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChannelInfoContent(
                    channel = ChatChannel(id = "c1", title = "Email checker"),
                    rules = ChannelRulesState.Loaded(emptyList()),
                    deleteFailed = false,
                    onDeleteRule = {},
                    onRetry = {},
                    tasks = tasks,
                    onOpenTasks = {},
                    onOpenTask = onOpenTask,
                    channelTasks = channelTasks,
                    delete = delete,
                )
            }
        }
        compose.waitForIdle()
    }
}
