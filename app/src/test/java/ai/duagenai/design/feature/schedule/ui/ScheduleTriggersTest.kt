package ai.duagenai.design.feature.schedule.ui

import ai.duagenai.design.core.common.CronSummary
import ai.duagenai.design.core.common.describeCron
import ai.duagenai.design.core.common.formatClock12
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.feature.search.ui.matches
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.TimeZone

/**
 * The Schedule screen signed in: it lists the owner's Dua AI schedules with their time in
 * plain words, a switch saves through the server and goes back if the server says no.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ScheduleTriggersTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val brief =
        AgentTriggerItem(
            id = "t1",
            agentId = "dua-ai",
            cronExpr = "0 11 * * *",
            prompt = "Morning brief",
            enabled = true,
        )

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `simple cron lines read as plain words`() {
        assertEquals(CronSummary.Daily(11, 0), describeCron("0 11 * * *"))
        assertEquals(CronSummary.Weekly(1, 9, 0), describeCron("0 9 * * 1"))
        assertEquals(CronSummary.Weekly(0, 18, 30), describeCron("30 18 * * 7"))
        assertEquals(CronSummary.Hourly(0), describeCron("0 * * * *"))
        assertEquals(CronSummary.Custom("*/5 * * * *"), describeCron("*/5 * * * *"))
        assertEquals(CronSummary.Custom("0 11 1 * *"), describeCron("0 11 1 * *"))
        assertNull(describeCron("  "))
        assertNull(describeCron(null))
    }

    @Test
    fun `clock text matches the canvas copy`() {
        assertEquals("11:00 AM", formatClock12(11, 0))
        assertEquals("12:05 AM", formatClock12(0, 5))
        assertEquals("12:00 PM", formatClock12(12, 0))
        assertEquals("6:00 PM", formatClock12(18, 0))
    }

    @Test
    fun `signed in it lists the owner's schedules with their time`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaScheduleRoute(onBack = {}, load = { listOf(brief) }, setEnabled = { t, on -> t.copy(enabled = on) })
            }
        }
        waitForText("Morning brief")
        compose.onNodeWithText("Every day, 11:00 AM").assertExists()
        compose.onNodeWithText("Weekly summary").assertDoesNotExist()
        compose.onNodeWithText("Sign in to save a Dua schedule.").assertDoesNotExist()
    }

    @Test
    fun `signed in with no schedules it says how to add one`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaScheduleRoute(onBack = {}, load = { emptyList() })
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose
                .onAllNodes(
                    androidx.compose.ui.test
                        .hasTestTag("schedule_empty"),
                ).fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithTag("schedule_empty").assertExists()
    }

    @Test
    fun `a switch saves and goes back when the server says no`() {
        var saved: Pair<String, Boolean>? = null
        var fail = false
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaScheduleRoute(
                    onBack = {},
                    load = { listOf(brief) },
                    setEnabled = { t, on ->
                        if (fail) {
                            throw ApiError(
                                status = 403,
                                retryable = false,
                                userMessage = "Only the Dua AI owner can use agent triggers.",
                            )
                        }
                        saved = t.id to on
                        t.copy(enabled = on)
                    },
                )
            }
        }
        waitForText("Morning brief")
        val row = hasText("Morning brief", substring = false).and(isToggleable())
        compose.onNode(row, useUnmergedTree = false).assertIsOn()
        compose.onNode(row).performClick()
        compose.waitForIdle()
        assertEquals("t1" to false, saved)
        compose.onNode(row).assertIsOff()

        fail = true
        compose.onNode(row).performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose
                .onAllNodes(hasText("Only the Dua AI owner can use agent triggers."))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNode(row).assertIsOff()
    }

    @Test
    fun `a failed load shows the error and Try again`() {
        var calls = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaScheduleRoute(onBack = {}, load = {
                    calls++
                    if (calls == 1) error("Network down") else listOf(brief)
                })
            }
        }
        waitForText("Schedules could not load.")
        compose.onNodeWithText("Network down").assertDoesNotExist()
        compose.onNodeWithText("Try again").performClick()
        waitForText("Morning brief")
    }

    @Test
    fun `deleting a schedule asks for confirmation before invoking onDelete`() {
        val deleted = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaScheduleScreen(
                    onBack = {},
                    onNewSchedule = {},
                    load = ScheduleLoad.Loaded(listOf(brief)),
                    onSave = { _, _, _, _ -> },
                    onDelete = { deleted += it.id },
                )
            }
        }
        compose.onNodeWithTag("automation_delete_t1").performClick()
        compose.waitForIdle()
        assertEquals(emptyList<String>(), deleted)
        compose.onNodeWithText("Delete schedule?").assertExists()
        compose.onNodeWithText("\u201cMorning brief\u201d will be deleted permanently.").assertExists()

        compose.onNodeWithTag("schedule_delete_cancel").performClick()
        compose.waitForIdle()
        assertEquals(emptyList<String>(), deleted)
        compose.onNodeWithText("Delete schedule?").assertDoesNotExist()

        compose.onNodeWithTag("automation_delete_t1").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("schedule_delete_confirm").performClick()
        compose.waitForIdle()
        assertEquals(listOf("t1"), deleted)
    }

    @Test
    fun `a page long prompt keeps the card and the delete question short`() {
        val page = "Weekly digest of every release. ".repeat(5).trim() + "\n\n" + "Check one more source.\n".repeat(40)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaScheduleScreen(
                    onBack = {},
                    onNewSchedule = {},
                    load = ScheduleLoad.Loaded(listOf(brief.copy(prompt = page))),
                    onSave = { _, _, _, _ -> },
                    onDelete = {},
                )
            }
        }
        val card = compose.onNodeWithTag("automation_t1").getUnclippedBoundsInRoot()
        assertTrue("card is ${card.bottom - card.top} tall", card.bottom - card.top < 200.dp)

        compose.onNodeWithTag("automation_delete_t1").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("\u2026\u201d will be deleted permanently.", substring = true).assertExists()
        compose.onNodeWithText("Check one more source.\u201d", substring = true).assertDoesNotExist()
    }

    @Test
    fun `schedule card formats last run timestamp in local IST timezone across UTC midnight`() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val withLastRun = brief.copy(lastRunAt = "2026-12-07T19:30:00Z")
        val withUnreadableLastRun =
            brief.copy(id = "t2", prompt = "Evening brief", lastRunAt = "not-a-timestamp")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaScheduleScreen(
                    onBack = {},
                    onNewSchedule = {},
                    load = ScheduleLoad.Loaded(listOf(withLastRun, withUnreadableLastRun)),
                    onSave = { _, _, _, _ -> },
                    zone = ist,
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Last run: 8 Dec, 1:00 AM").assertExists()
        compose.onNodeWithText("2026-12-07T19:30:00Z", substring = true).assertDoesNotExist()
        compose.onNodeWithText("not-a-timestamp", substring = true).assertDoesNotExist()
    }

    @Test
    fun `schedule create editor stays open with inputs on failure and closes only on server confirmation`() {
        var busy by mutableStateOf(false)
        var saveError by mutableStateOf<String?>(null)
        var saveToken by mutableIntStateOf(0)
        var saveCalls = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaScheduleScreen(
                    onBack = {},
                    onNewSchedule = {},
                    load = ScheduleLoad.Loaded(listOf(brief)),
                    onSave = { _, _, _, _ ->
                        saveCalls += 1
                        busy = true
                        saveError = null
                    },
                    busy = busy,
                    saveError = saveError,
                    saveSuccessToken = saveToken,
                    onClearSaveError = { saveError = null },
                )
            }
        }
        compose.onNodeWithTag("schedule_new").performClick()
        compose.onNodeWithTag("automation_prompt").performTextReplacement("Daily standup notes")
        compose.onNodeWithTag("automation_preset_0_18_*_*_*").performClick()
        compose.onNodeWithTag("automation_save").assertIsEnabled().performClick()
        compose.waitForIdle()

        // While in flight, editor stays open and shows loading indicator without duplicate submits.
        assertEquals(1, saveCalls)
        compose.onNodeWithTag("automation_save").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Saving schedule").assertExists()
        compose.onNodeWithText("Daily standup notes").assertExists()

        // On server failure, editor stays open with inputs intact and shows the error.
        busy = false
        saveError = "Could not save the schedule."
        compose.waitForIdle()
        compose.onNodeWithTag("automation_save_error").assertExists()
        compose.onNodeWithText("Could not save the schedule.").assertExists()
        compose.onNodeWithText("Daily standup notes").assertExists()
        compose.onNodeWithText("0 18 * * *").assertExists()

        // On retry success, saveSuccessToken increments and closes the editor.
        compose.onNodeWithTag("automation_save").assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(2, saveCalls)
        busy = false
        saveToken += 1
        compose.waitForIdle()
        compose.onNodeWithTag("automation_prompt").assertDoesNotExist()
        compose.onNodeWithTag("schedule_new").assertExists()
    }
}
