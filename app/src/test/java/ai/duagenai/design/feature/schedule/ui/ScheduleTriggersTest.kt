package ai.duagenai.design.feature.schedule.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.AgentTriggerItem
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.countOpenTasks
import ai.duagenai.design.core.common.CronSummary
import ai.duagenai.design.core.common.MorningBriefTime
import ai.duagenai.design.core.common.TodayItem
import ai.duagenai.design.core.common.TodaySchedule
import ai.duagenai.design.core.common.describeCron
import ai.duagenai.design.core.common.formatClock12
import ai.duagenai.design.core.common.pickMorningBrief
import ai.duagenai.design.core.common.pickTodaySchedule
import ai.duagenai.design.core.common.todayCronDay
import ai.duagenai.design.feature.home.ui.HomeMode
import ai.duagenai.design.feature.home.ui.HomeScreen
import ai.duagenai.design.feature.search.ui.matches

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
        compose.onNodeWithText("Sign in to save a Dua AI schedule.").assertDoesNotExist()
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

    /**
     * The Morning brief time and a Today row each open Schedule.
     * The floating dock covers the bottom of the sheet. Scroll to the end
     * first so the feed's bottom inset lifts the Today row clear of the dock,
     * the same way the home tests lift a bottom row before tapping it.
     */
    @Test
    fun `the brief time and a today row open the schedule screen`() {
        var opens = 0
        val plants = AgentTriggerItem("p", "dua-ai", cronExpr = "45 16 * * *", prompt = "Water the plants")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    morningBrief = MorningBriefTime.At(brief),
                    today = TodaySchedule.Loaded(listOf(TodayItem(16, 45, plants))),
                    onOpenSchedule = { opens++ },
                )
            }
        }
        compose.onNodeWithTag("dua_home_brief_time").performScrollTo().performClick()
        compose.onNodeWithTag("dua_home_today_row").performScrollTo()
        compose.onNodeWithTag("dua_home_feed").performTouchInput { swipeUp() }
        compose.onNodeWithTag("dua_home_today_row").performClick()
        assertEquals(2, opens)
    }

    @Test
    fun `turning a schedule off on the schedule screen removes it from the Today card`() {
        var triggers by mutableStateOf(listOf(brief))
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                Column {
                    DuaScheduleRoute(
                        onBack = {},
                        sharedTriggers = triggers,
                        onSetEnabled = { trigger, on ->
                            triggers = triggers.map { if (it.id == trigger.id) it.copy(enabled = on) else it }
                        },
                    )
                    HomeScreen(
                        mode = HomeMode.Dua,
                        today = TodaySchedule.Loaded(pickTodaySchedule(triggers, todayCronDay())),
                    )
                }
            }
        }
        waitForText("Morning brief")
        compose.onNodeWithText("Nothing scheduled for today").assertDoesNotExist()
        val row = hasText("Morning brief", substring = false).and(isToggleable())
        compose.onNode(row).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Nothing scheduled for today").assertExists()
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

    @Test
    fun `today's schedules are daily ones plus weekly ones for today, earliest first`() {
        val friday6pm = AgentTriggerItem("w", "dua-ai", cronExpr = "0 18 * * 5", prompt = "Weekly summary")
        val daily9 = AgentTriggerItem("d9", "dua-ai", cronExpr = "0 9 * * *", prompt = "Check backups")
        val off = AgentTriggerItem("d7", "dua-ai", cronExpr = "0 7 * * *", prompt = "Early", enabled = false)
        val hourly = AgentTriggerItem("h", "dua-ai", cronExpr = "0 * * * *", prompt = "Every hour")
        val late = AgentTriggerItem("d22", "dua-ai", cronExpr = "30 22 * * *", prompt = "Night")
        // Friday is 5: the weekly one joins, the switched-off and hourly ones stay out.
        assertEquals(
            listOf("d9", "t1", "w"),
            pickTodaySchedule(listOf(friday6pm, hourly, off, late, daily9, brief), todayDay = 5).map { it.trigger.id },
        )
        // Monday: no weekly one, so the late daily one fills the third row.
        assertEquals(
            listOf("d9", "t1", "d22"),
            pickTodaySchedule(listOf(friday6pm, hourly, off, late, daily9, brief), todayDay = 1).map { it.trigger.id },
        )
        assertEquals(TodayItem(11, 0, brief), pickTodaySchedule(listOf(brief), todayDay = 0).single())
        assertEquals(emptyList<TodayItem>(), pickTodaySchedule(listOf(off, hourly), todayDay = 3))
    }

    @Test
    fun `the cron day for today counts Sunday as 0`() {
        val sunday = java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.DECEMBER, 13) }
        val monday = java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.DECEMBER, 14) }
        assertEquals(0, todayCronDay(sunday))
        assertEquals(1, todayCronDay(monday))
    }

    @Test
    fun `the Today card shows today's real schedules`() {
        val plants = AgentTriggerItem("p", "dua-ai", cronExpr = "45 16 * * *", prompt = "Water the plants")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    today = TodaySchedule.Loaded(listOf(TodayItem(16, 45, plants))),
                )
            }
        }
        compose.onAllNodesWithTag("dua_home_today_row").assertCountEquals(1)
        compose.onNodeWithText("4:45 PM").assertExists()
        compose.onNodeWithText("Water the plants").assertExists()
        compose.onNodeWithText("Midday check-in").assertDoesNotExist()
    }

    @Test
    fun `the Today card says when nothing is scheduled or the load failed`() {
        var today by mutableStateOf<TodaySchedule>(TodaySchedule.Loaded(emptyList()))
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua, today = today)
            }
        }
        compose.onNodeWithText("Nothing scheduled for today").assertExists()
        today = TodaySchedule.Failed
        compose.onNodeWithText("Couldn't load today's schedule").assertExists()
    }

    @Test
    fun `signed out the Today card shows nothing scheduled`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua)
            }
        }
        compose.onNodeWithText("Nothing scheduled for today").assertExists()
        compose.onNodeWithText("Midday check-in").assertDoesNotExist()
    }

    @Test
    fun `open tasks are the ones waiting or running`() {
        fun task(id: String, state: DuaTaskState) = DuaTask(id, "Task $id", state, createdAtMs = 0L)
        val tasks = listOf(
            task("q", DuaTaskState.Queued),
            task("r", DuaTaskState.Running),
            task("c", DuaTaskState.Completed),
            task("f", DuaTaskState.Failed),
            task("s", DuaTaskState.Stopped),
            task("t", DuaTaskState.TimedOut),
        )
        assertEquals(2, countOpenTasks(tasks))
        assertEquals(0, countOpenTasks(emptyList()))
    }

    @Test
    fun `the Tasks and Schedule tiles show real counts`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    openTasks = 2,
                    today = TodaySchedule.Loaded(listOf(TodayItem(11, 0, brief))),
                )
            }
        }
        compose.onNodeWithText("2 open tasks").assertExists()
        compose.onNodeWithText("1 today").assertExists()
    }

    @Test
    fun `the tiles say when nothing is open or scheduled`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua, openTasks = 0, today = TodaySchedule.Loaded(emptyList()))
            }
        }
        compose.onNodeWithText("No open tasks").assertExists()
        compose.onNodeWithText("Nothing today").assertExists()
    }

    @Test
    fun `before the counts load the tiles keep their plain subtitles`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua, openTasks = null, today = TodaySchedule.Loading)
            }
        }
        compose.onNodeWithText("Open tasks").assertExists()
        compose.onNodeWithText("Upcoming").assertExists()
    }
}
