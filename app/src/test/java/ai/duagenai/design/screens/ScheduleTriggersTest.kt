package ai.duagenai.design.screens

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.data.AgentTriggerItem
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The Schedule screen signed in: it lists the owner's Dua AI schedules with their time in
 * plain words, a switch saves through the server and goes back if the server says no.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ScheduleTriggersTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val brief = AgentTriggerItem(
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
        compose.onNodeWithText("Schedules are demo. What Dua AI can schedule is NOT RECORDED.").assertDoesNotExist()
    }

    @Test
    fun `signed in with no schedules it says how to add one`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaScheduleRoute(onBack = {}, load = { emptyList() })
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("schedule_empty")).fetchSemanticsNodes().isNotEmpty()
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
                        if (fail) error("Only the Dua AI owner can use agent triggers.")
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
            compose.onAllNodes(hasText("Only the Dua AI owner can use agent triggers.")).fetchSemanticsNodes().isNotEmpty()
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
        waitForText("Network down")
        compose.onNodeWithText("Try again").performClick()
        waitForText("Morning brief")
    }
    @Test
    fun `the Morning brief is the brief schedule, else the earliest daily one`() {
        val weekly = AgentTriggerItem("w", "dua-ai", cronExpr = "0 18 * * 5", prompt = "Weekly summary")
        val daily9 = AgentTriggerItem("d9", "dua-ai", cronExpr = "0 9 * * *", prompt = "Check backups")
        val daily7off = AgentTriggerItem("d7", "dua-ai", cronExpr = "0 7 * * *", prompt = "Early", enabled = false)
        assertEquals("t1", pickMorningBrief(listOf(weekly, daily9, brief))?.id)
        assertEquals("d9", pickMorningBrief(listOf(weekly, daily7off, daily9))?.id)
        assertNull(pickMorningBrief(listOf(weekly, daily7off)))
        assertNull(pickMorningBrief(emptyList()))
    }

    @Test
    fun `the home card shows the real brief time`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua, morningBrief = MorningBriefTime.At(brief))
            }
        }
        compose.onNodeWithTag("dua_home_brief_time").assertTextEquals("From Dua AI \u00b7 11:00 AM")
    }

    @Test
    fun `the home card says when no brief is scheduled`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua, morningBrief = MorningBriefTime.NotScheduled)
            }
        }
        compose.onNodeWithTag("dua_home_brief_time").assertTextEquals("From Dua AI \u00b7 Not scheduled yet")
    }
}
