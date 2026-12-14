package ai.duagenai.design.screens

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.AgentTriggerItem
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The one-line agent create flow and the schedules pane. Both open in the same window (no dialogs),
 * so typing into them works under Robolectric.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AgentCreateAndAutomationsUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val agent = AgentItem(id = "a1", name = "Researcher")
    private val trigger = AgentTriggerItem(id = "t1", agentId = "a1", cronExpr = "0 8 * * *", prompt = "Morning summary", enabled = true)

    @Test
    fun `cron shape and save rule`() {
        assertTrue(isValidCronShape("0 8 * * *"))
        assertTrue(isValidCronShape("  */15  9-17 * * 1-5 "))
        assertFalse(isValidCronShape("0 8 * *"))
        assertFalse(isValidCronShape("every day"))
        assertFalse(isValidCronShape(""))
        assertTrue(canSaveTrigger("Do it", "0 8 * * *"))
        assertFalse(canSaveTrigger("   ", "0 8 * * *"))
        assertFalse(canSaveTrigger("Do it", "0 8 * *"))
    }

    @Test
    fun `describe the agent in one line writes its prompt and Create sends both`() {
        var created: List<String>? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateAgentScreen(
                    onGeneratePrompt = { description, name -> "You are $name. $description" },
                    onCreate = { name, _, description, prompt -> created = listOf(name, description, prompt) },
                )
            }
        }
        compose.onNodeWithTag("create_agent_generate").assertIsNotEnabled()
        compose.onNodeWithTag("create_agent_name").performTextReplacement("Scout")
        compose.onNodeWithTag("create_agent_describe").performTextReplacement("find cheap flights")
        compose.onNodeWithTag("create_agent_generate").assertIsEnabled()
        compose.onNodeWithTag("create_agent_generate").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("create_agent_prompt")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("You are Scout. find cheap flights").assertExists()
        compose.onNodeWithTag("create_agent_prompt").performTextReplacement("You are Scout, a flight finder.")
        compose.onNodeWithText("Create").performClick()
        assertEquals(listOf("Scout", "find cheap flights", "You are Scout, a flight finder."), created)
    }

    @Test
    fun `a failed prompt shows a message and keeps what was typed`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateAgentScreen(onGeneratePrompt = { _, _ -> error("offline") })
            }
        }
        compose.onNodeWithTag("create_agent_describe").performTextReplacement("find cheap flights")
        compose.onNodeWithTag("create_agent_generate").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("create_agent_generate_failed")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("find cheap flights").assertExists()
    }

    @Test
    fun `the schedules list shows each schedule and its actions`() {
        var ran: String? = null
        var deleted: String? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                DuaScheduleScreen(
                    onBack = {},
                    onNewSchedule = {},
                    load = ScheduleLoad.Loaded(listOf(trigger, trigger.copy(id = "t2", cronExpr = "5 4 * * 2", prompt = "Weekly scan"))),
                    onSave = { _, _, _, _ -> },
                    onRun = { ran = it.id },
                    onDelete = { deleted = it.id },
                )
            }
        }
        compose.onNodeWithText("Morning summary").assertExists()
        // Plain words: every day at 8:00, and Tuesday at 4:05.
        compose.onNodeWithText("Every day, 8:00 AM").assertExists()
        compose.onNodeWithText("Every Tuesday, 4:05 AM").assertExists()
        compose.onNodeWithTag("automation_run_t1").performScrollTo().performClick()
        compose.onNodeWithTag("automation_delete_t2").performScrollTo().performClick()
        assertEquals("t1", ran)
        assertEquals("t2", deleted)
    }

    @Test
    fun `Add schedule needs a prompt and a five field schedule, and Edit loads the saved values`() {
        var saved: List<Any?>? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaScheduleScreen(
                    onBack = {},
                    onNewSchedule = {},
                    load = ScheduleLoad.Loaded(listOf(trigger)),
                    onSave = { existing, cron, prompt, enabled -> saved = listOf(existing?.id, cron, prompt, enabled) },
                    onRun = {},
                    onDelete = {},
                )
            }
        }
        compose.onNodeWithTag("schedule_new").performScrollTo().performClick()
        compose.onNodeWithTag("automation_save").assertIsNotEnabled()
        compose.onNodeWithTag("automation_prompt").performTextReplacement("Check the news")
        compose.onNodeWithTag("automation_save").assertIsNotEnabled()
        compose.onNodeWithTag("automation_cron").performTextReplacement("0 8 * *")
        compose.onNodeWithTag("automation_save").assertIsNotEnabled()
        compose.onNodeWithTag("automation_preset_0_18_*_*_*").performClick()
        compose.onNodeWithTag("automation_save").assertIsEnabled()
        compose.onNodeWithTag("automation_save").performClick()
        assertEquals(listOf(null, "0 18 * * *", "Check the news", true), saved)

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("automation_edit_t1")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("automation_edit_t1").performClick()
        compose.onNodeWithText("Morning summary").assertExists()
        compose.onNodeWithText("0 8 * * *").assertExists()
        compose.onNodeWithTag("automation_prompt").performTextReplacement("Morning digest")
        compose.onNodeWithTag("automation_save").performClick()
        assertEquals(listOf("t1", "0 8 * * *", "Morning digest", true), saved)
    }

    @Test
    fun `the pane shows loading, the empty line, a notice and an error`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentAutomationsScreen(
                    state = AgentAutomationsUi(agent, loading = true, error = "Schedules load nahi ho paye."),
                    onBack = {},
                    onOpenSchedule = {},
                )
            }
        }
        compose.onNodeWithText("Schedules load ho rahe hain…").assertExists()
        compose.onNodeWithText("Schedules load nahi ho paye.").assertExists()
        compose.onNodeWithText("Schedule mein kholo").assertExists()
        compose.onNodeWithTag("automation_add").assertDoesNotExist()
        assertTrue(compose.onAllNodes(hasText("Morning summary")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `automations lists schedules without edit controls and opens the schedule screen`() {
        var opened: String? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AutomationsTabContent(
                    agents = listOf(agent),
                    state = MyAutomationsUi(triggers = listOf(trigger)),
                    query = "",
                    contentPadding = PaddingValues(0.dp),
                    onLoad = {},
                    onOpenSchedule = { opened = it ?: "all" },
                    onStartTemplate = {},
                )
            }
        }
        compose.onNodeWithTag("automation_add").assertDoesNotExist()
        compose.onNodeWithTag("automation_run_t1").assertDoesNotExist()
        compose.onNodeWithTag("automation_edit_t1").assertDoesNotExist()
        compose.onNodeWithTag("automation_delete_t1").assertDoesNotExist()
        assertTrue(compose.onAllNodes(isToggleable()).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText("Schedule mein kholo").performClick()
        assertEquals("all", opened)
        compose.onNodeWithTag("my_automation_t1").performClick()
        assertEquals("a1", opened)
    }

    @Test
    fun `nextRunSummary formats common cron presets and ignores invalid expressions`() {
        assertEquals("08:00 IST", nextRunSummary("0 8 * * *"))
        assertEquals("Every 30m", nextRunSummary("*/30 * * * *"))
        assertEquals("Next hour (:00)", nextRunSummary("0 * * * *"))
        assertEquals(null, nextRunSummary("0 8 * * 1-5"))
        assertEquals(null, nextRunSummary("0 8 * *"))
        assertEquals(null, nextRunSummary(null))
    }
}
