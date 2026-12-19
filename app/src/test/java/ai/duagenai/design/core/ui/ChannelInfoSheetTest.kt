package ai.duagenai.design.core.ui

import ai.duagenai.design.core.data.ChannelRule
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.AgentTriggerItem
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Channel info: the channel, its saved rules with Delete, and the empty, loading and failed states. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp")
class ChannelInfoSheetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val email = ChatChannel(
        id = "c1", title = "Email checker", group = "Work", icon = "mail", color = "blue", subtitle = "Important mails only",
    )

    private fun content(
        rules: ChannelRulesState,
        channel: ChatChannel = email,
        deleteFailed: Boolean = false,
        onDelete: (ChannelRule) -> Unit = {},
        onRetry: () -> Unit = {},
        schedules: List<AgentTriggerItem>? = null,
        onManageSchedules: (() -> Unit)? = null,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChannelInfoContent(
                    channel = channel,
                    rules = rules,
                    deleteFailed = deleteFailed,
                    onDeleteRule = onDelete,
                    onRetry = onRetry,
                    schedules = schedules,
                    onManageSchedules = onManageSchedules,
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun showsTheChannelAndItsRulesWithDelete() {
        val deleted = mutableListOf<ChannelRule>()
        val rule = ChannelRule("r1", "Only important mails")
        content(ChannelRulesState.Loaded(listOf(rule, ChannelRule("r2", "Update me at 8"))), onDelete = { deleted += it })
        compose.onNodeWithTag("channel_info_title").assertTextEquals("Email checker")
        compose.onNodeWithText("Work · Important mails only").assertExists()
        compose.onNodeWithText("Only important mails").assertExists()
        compose.onNodeWithContentDescription("Delete rule: Only important mails").performClick()
        compose.waitForIdle()
        assertEquals(listOf(rule), deleted)
    }

    @Test
    fun noRulesSaysHowToAddOne() {
        content(ChannelRulesState.Loaded(emptyList()))
        compose.onNodeWithTag("channel_info_rules_empty").assertExists()
    }

    @Test
    fun loadingAndFailedStates() {
        var retried = 0
        content(ChannelRulesState.Failed, deleteFailed = true, onRetry = { retried++ })
        compose.onNodeWithText("The rules could not be loaded.").assertExists()
        compose.onNodeWithTag("channel_info_delete_failed").assertExists()
        compose.onNodeWithTag("channel_info_retry").performClick()
        compose.waitForIdle()
        assertEquals(1, retried)
    }

    @Test
    fun loadingShowsAProgressRing() {
        content(ChannelRulesState.Loading)
        compose.onNodeWithTag("channel_info_loading").assertExists()
    }

    @Test
    fun everythingExplainsItself() {
        content(ChannelRulesState.Loaded(emptyList()), channel = ChatChannel(id = "e", title = "Everything", everything = true))
        compose.onNodeWithText(
            "Everything takes any request. Dua answers here and follows the matching channel's rules.",
        ).assertExists()
    }

    @Test
    fun listsTheChannelSchedulesAndOpensTheScheduleScreen() {
        var opened = 0
        content(
            ChannelRulesState.Loaded(emptyList()),
            schedules = listOf(AgentTriggerItem(id = "t1", agentId = "dua-ai", conversationId = "c1", cronExpr = "0 8 * * *", prompt = "Check important mails")),
            onManageSchedules = { opened++ },
        )
        compose.onNodeWithTag("channel_schedule_t1").assertExists()
        compose.onNodeWithText("Check important mails").assertExists()
        compose.onNodeWithTag("channel_info_manage_schedules").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, opened)
    }

    @Test
    fun noSchedulesSaysWhatTheyDo() {
        content(ChannelRulesState.Loaded(emptyList()), schedules = emptyList(), onManageSchedules = {})
        compose.onNodeWithTag("channel_info_schedules_empty").assertExists()
    }

    @Test
    fun schedulesLoadingShowsAProgressRing() {
        content(ChannelRulesState.Loaded(emptyList()), schedules = null, onManageSchedules = {})
        compose.onNodeWithTag("channel_info_schedules_loading").assertExists()
    }

    @Test
    fun noScheduleActionHidesTheSchedulesPart() {
        content(ChannelRulesState.Loaded(emptyList()))
        compose.onNodeWithTag("channel_info_manage_schedules").assertDoesNotExist()
    }
}
