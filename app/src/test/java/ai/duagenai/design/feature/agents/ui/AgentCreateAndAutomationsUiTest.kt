package ai.duagenai.design.feature.agents.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.common.canSaveTrigger
import ai.duagenai.design.core.common.circle
import ai.duagenai.design.core.common.formatLastRunAt
import ai.duagenai.design.core.common.isValidCronShape
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.AgentsTab
import ai.duagenai.design.core.ui.UiText
import ai.duagenai.design.feature.agentcatalog.ui.CreateAgentScreen
import ai.duagenai.design.feature.schedule.ui.DuaScheduleScreen
import ai.duagenai.design.feature.schedule.ui.ScheduleLoad
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.TimeZone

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
    private val trigger =
        AgentTriggerItem(id = "t1", agentId = "a1", cronExpr = "0 8 * * *", prompt = "Morning summary", enabled = true)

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
    fun `create agent shows loading while in flight and closes only after server success`() {
        val gate = CompletableDeferred<WriteResult>()
        var submitCalls = 0
        var createdCount = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateAgentScreen(
                    onSubmit = { _, _, _, _, _ ->
                        submitCalls++
                        gate.await()
                    },
                    onCreated = { createdCount++ },
                )
            }
        }
        compose.onNodeWithTag("create_agent_name").performTextReplacement("Scout")
        compose.onNodeWithTag("create_agent_submit").performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("create_agent_creating")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("create_agent_submit").assertIsNotEnabled()
        assertEquals(0, createdCount)
        assertEquals(1, submitCalls)

        gate.complete(WriteResult.Success)
        compose.waitUntil(timeoutMillis = 5_000) { createdCount == 1 }
        assertEquals(1, submitCalls)
    }

    @Test
    fun `create agent failure keeps inputs intact and displays the error`() {
        var createdCount = 0
        var result: WriteResult = WriteResult.Failure("Agent limit reached.")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateAgentScreen(
                    onGeneratePrompt = { description, name -> "You are $name. $description" },
                    onSubmit = { _, _, _, _, _ -> result },
                    onCreated = { createdCount++ },
                )
            }
        }
        compose.onNodeWithTag("create_agent_name").performTextReplacement("Scout")
        compose.onNodeWithTag("create_agent_describe").performTextReplacement("find cheap flights")
        compose.onNodeWithTag("create_agent_generate").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("create_agent_prompt")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("create_agent_prompt").performTextReplacement("Custom flight prompt")
        compose.onNodeWithTag("create_agent_submit").performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("create_agent_error")).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, createdCount)
        compose.onNodeWithText("Agent limit reached.").assertExists()
        compose.onNodeWithText("Scout").assertExists()
        compose.onNodeWithText("find cheap flights").assertExists()
        compose.onNodeWithText("Custom flight prompt").assertExists()

        // Blank server failure falls back to strings.xml copy.
        result = WriteResult.Failure("")
        compose.onNodeWithTag("create_agent_submit").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose
                .onAllNodes(hasText("Could not create the agent. Try again."))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        assertEquals(0, createdCount)

        // Retrying after the server recovers succeeds and closes.
        result = WriteResult.Success
        compose.onNodeWithTag("create_agent_submit").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { createdCount == 1 }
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
                    load =
                        ScheduleLoad
                            .Loaded(
                                listOf(
                                    trigger,
                                    trigger.copy(id = "t2", cronExpr = "5 4 * * 2", prompt = "Weekly scan"),
                                ),
                            ),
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
        assertNull(deleted)
        compose.onNodeWithTag("schedule_delete_confirm").performClick()
        assertEquals("t1", ran)
        assertEquals("t2", deleted)
    }

    @Test
    fun `Add schedule needs a prompt and a five field schedule, and Edit loads the saved values`() {
        var saved: List<Any?>? = null
        var saveToken by mutableIntStateOf(0)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaScheduleScreen(
                    onBack = {},
                    onNewSchedule = {},
                    load = ScheduleLoad.Loaded(listOf(trigger)),
                    onSave = { existing, cron, prompt, enabled ->
                        saved = listOf(existing?.id, cron, prompt, enabled)
                        saveToken += 1
                    },
                    saveSuccessToken = saveToken,
                    onRun = {},
                    onDelete = {},
                )
            }
        }
        compose.onNodeWithTag("schedule_new").performClick()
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
        compose.onNodeWithText("Open in Schedule").performClick()
        assertEquals("all", opened)
        compose.onNodeWithTag("my_automation_t1").performClick()
        assertEquals("a1", opened)
    }

    @Test
    fun `nextRunSummary formats common cron presets and ignores invalid expressions`() {
        assertEquals(UiText.StringResource(R.string.automations_next_run_daily, 8, 0), nextRunSummary("0 8 * * *"))
        assertEquals(
            UiText.StringResource(R.string.automations_next_run_interval, "30"),
            nextRunSummary("*/30 * * * *"),
        )
        assertEquals(UiText.StringResource(R.string.automations_next_run_hourly), nextRunSummary("0 * * * *"))
        assertEquals(null, nextRunSummary("0 8 * * 1-5"))
        assertEquals(null, nextRunSummary("0 8 * *"))
        assertEquals(null, nextRunSummary(null))
    }

    @After
    fun resetHiddenParts() {
        DuaFeatures.resetForTests()
        TimeZone.setDefault(originalZone)
    }

    private val originalZone: TimeZone = TimeZone.getDefault()

    @Test
    fun `with the Teams flag off the Agent Teams tab is hidden and tapping Automations opens Automations`() {
        DuaFeatures.setAgentTeamsTabForTests(false)
        var picked: AgentsTab? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(selectedTab = AgentsTab.Agents, onSelectTab = { picked = it })
            }
        }
        assertTrue(compose.onAllNodes(hasText("Agent Teams")).fetchSemanticsNodes().isEmpty())
        compose.onNode(hasContentDescription("Agents") and isSelected()).assertExists()
        compose.onNode(hasContentDescription("Automations") and isNotSelected()).performClick()
        assertEquals(AgentsTab.Automations, picked)
    }

    @Test
    fun `with the Teams flag off a hidden Teams selection shows the Agents tab instead`() {
        DuaFeatures.setAgentTeamsTabForTests(false)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(selectedTab = AgentsTab.Teams, onSelectTab = {})
            }
        }
        assertTrue(compose.onAllNodes(hasText("Agent Teams")).fetchSemanticsNodes().isEmpty())
        compose.onNode(hasContentDescription("Agents") and isSelected()).assertExists()
        compose.onNode(hasContentDescription("Automations") and isNotSelected()).assertExists()
    }

    @Test
    fun `with the flag on all three tabs show and each tap opens its own tab`() {
        DuaFeatures.showAllForTests()
        val picked = mutableListOf<AgentsTab>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(selectedTab = AgentsTab.Agents, onSelectTab = { picked += it })
            }
        }
        compose.onNode(hasContentDescription("Agent Teams") and isNotSelected()).performClick()
        compose.onNode(hasContentDescription("Automations") and isNotSelected()).performClick()
        assertEquals(listOf(AgentsTab.Teams, AgentsTab.Automations), picked)
    }

    @Test
    fun `last run is shown in the phone time zone and an unreadable value gives nothing`() {
        val kolkata = TimeZone.getTimeZone("Asia/Kolkata")
        val utc = TimeZone.getTimeZone("UTC")
        assertEquals("14 Dec, 9:25 PM", formatLastRunAt("2026-12-14T15:55:00+00:00", kolkata))
        assertEquals("14 Dec, 9:25 PM", formatLastRunAt("2026-12-14T15:55:00.123456+00:00", kolkata))
        assertEquals("14 Dec, 9:25 PM", formatLastRunAt("2026-12-14T15:55:00Z", kolkata))
        assertEquals("14 Dec, 9:25 PM", formatLastRunAt("2026-12-14T15:55:00.830326Z", kolkata))
        assertEquals("14 Dec, 9:25 PM", formatLastRunAt("  2026-12-14T15:55:00.830326Z  ", kolkata))
        assertEquals("14 Dec, 3:55 PM", formatLastRunAt("2026-12-14T15:55:00Z", utc))
        assertNull(formatLastRunAt("Just now", kolkata))
        assertNull(formatLastRunAt("   ", kolkata))
        assertNull(formatLastRunAt("", kolkata))
    }

    @Test
    fun `my automations rows show Last in the device time zone and hide an unreadable value`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
        val readable = trigger.copy(lastRunAt = "2026-12-14T15:55:00+00:00")
        val unreadable = trigger.copy(id = "t2", prompt = "Evening summary", lastRunAt = "not a time")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AutomationsTabContent(
                    agents = listOf(agent),
                    state = MyAutomationsUi(triggers = listOf(readable, unreadable)),
                    query = "",
                    contentPadding = PaddingValues(0.dp),
                    onLoad = {},
                    onOpenSchedule = {},
                    onStartTemplate = {},
                )
            }
        }
        compose.onNodeWithText("Last: 14 Dec, 9:25 PM").assertExists()
        compose.onNodeWithTag("my_automation_t2").assertExists()
        assertEquals(1, compose.onAllNodes(hasText("Last:", substring = true)).fetchSemanticsNodes().size)
        assertTrue(compose.onAllNodes(hasText("not a time", substring = true)).fetchSemanticsNodes().isEmpty())
    }

    private val writer = AgentItem(id = "w1", name = "Alpha Writer", description = "Writes posts")
    private val reviewer = AgentItem(id = "r1", name = "Beta Reviewer", description = "Reviews code")

    @Test
    fun `the inline search field filters the agents under the Dua-Duet top bar`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(agents = listOf(writer, reviewer))
            }
        }
        compose.onNodeWithTag("agents_inline_search").assertExists()
        // Dua-Duet AgentsScreen keeps the search circle (Global search) beside the inline field.
        compose.onNodeWithTag("agents_open_search").assertExists()
        // The sort toggle moved next to the field: one filter button, the inline one.
        assertEquals(1, compose.onAllNodes(hasContentDescription("Filter and sort agents")).fetchSemanticsNodes().size)
        compose.onNodeWithTag("agents_inline_filter").assertExists()
        compose.onNodeWithText("Alpha Writer").assertExists()
        compose.onNodeWithText("Beta Reviewer").assertExists()

        compose.onNodeWithTag("agents_inline_search").performTextReplacement("beta")
        compose.waitForIdle()

        compose.onNodeWithText("Beta Reviewer").assertExists()
        assertTrue(compose.onAllNodes(hasText("Alpha Writer")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `the inline search sends the typed query to the hoisted handler`() {
        val typed = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(agents = listOf(writer), query = "", onQueryChange = { typed += it })
            }
        }
        compose.onNodeWithTag("agents_inline_search").performTextReplacement("alpha")
        compose.waitForIdle()
        assertEquals(listOf("alpha"), typed)
    }

    @Test
    fun `the inline search field is wired to AgentsViewModel setQuery`() {
        val viewModel = AgentsViewModel()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsRoute(viewModel = viewModel)
            }
        }
        compose.onNodeWithTag("agents_inline_search").performTextReplacement("writer")
        compose.waitForIdle()
        assertEquals("writer", viewModel.uiState.value.searchQuery)
    }

    @Test
    fun `the inline search query filters the automations`() {
        val evening = trigger.copy(id = "t2", prompt = "Evening digest")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(
                    agents = listOf(agent),
                    selectedTab = AgentsTab.Automations,
                    onSelectTab = {},
                    onOpenSchedule = {},
                    myAutomations = MyAutomationsUi(triggers = listOf(trigger, evening)),
                )
            }
        }
        compose.onNodeWithText("Morning summary").assertExists()
        compose.onNodeWithTag("agents_inline_search").performTextReplacement("evening")
        compose.waitForIdle()
        compose.onNodeWithText("Evening digest").assertExists()
        assertTrue(compose.onAllNodes(hasText("Morning summary")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `the inline search query reaches the Agent Teams pane, shown by default`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(
                    selectedTab = AgentsTab.Teams,
                    onSelectTab = {},
                    teamsPane = { query, _ -> Text("pane:$query") },
                )
            }
        }
        compose.onNode(hasContentDescription("Agent Teams") and isSelected()).assertExists()
        compose.onNodeWithText("pane:").assertExists()
        compose.onNodeWithTag("agents_inline_search").performTextReplacement("crew")
        compose.waitForIdle()
        compose.onNodeWithText("pane:crew").assertExists()
    }

    @Test
    fun `an agent card has a Manage circle and a Chat pill, each with its own action`() {
        val managed = mutableListOf<Pair<String, String>>()
        val chatted = mutableListOf<Pair<String, String>>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(
                    agents = listOf(writer),
                    onManageAgent = { id, name -> managed += id to name },
                    onOpenChat = { id, name -> chatted += id to name },
                )
            }
        }
        compose.onNodeWithContentDescription("Manage ${writer.name}").performClick()
        compose.onNodeWithContentDescription("Chat with ${writer.name}").performClick()
        compose.waitForIdle()
        assertEquals(listOf(writer.id to writer.name), managed)
        assertEquals(listOf(writer.id to writer.name), chatted)
    }

    @Test
    fun `the large title follows the selected underline tab`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(agents = listOf(writer))
            }
        }
        compose.onNodeWithTag("agents_title").assertTextEquals("Agents")
        compose.onNodeWithTag("agents_tab_automations").assertIsNotSelected().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("agents_title").assertTextEquals("Automations")
        compose.onNodeWithTag("agents_tab_automations").assertIsSelected()
        compose.onNodeWithTag("agents_tab_agents").assertIsNotSelected()
    }

    @Test
    fun `an agent card has no Personal badge by default, so the name gets the full width`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(agents = listOf(AgentItem(id = "h1", name = "Android Helper")))
            }
        }
        compose.onNodeWithText("Android Helper").assertExists()
        assertTrue(compose.onAllNodes(hasTestTag("agent_kind_personal")).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodes(hasTestTag("agent_kind_team")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `with the badge flag on the Personal badge shows again`() {
        DuaFeatures.setAgentKindBadgeForTests(true)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(agents = listOf(AgentItem(id = "h1", name = "Android Helper")))
            }
        }
        compose.onNodeWithTag("agent_kind_personal").assertExists()
    }

    @Test
    fun `auth errors in My Automations and Runs wire Sign in to onSignIn`() {
        var signIns = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(
                    agents = listOf(agent),
                    selectedTab = AgentsTab.Automations,
                    onSelectTab = {},
                    onOpenSchedule = {},
                    onSignIn = { signIns++ },
                    myAutomations =
                        MyAutomationsUi(
                            error =
                                ai.duagenai.design.core.ui.UiText
                                    .DynamicString("Schedules: sign-in required."),
                            errorRetryable = false,
                            workflowRunsError =
                                ai.duagenai.design.core.ui.UiText
                                    .DynamicString("Runs: sign-in required."),
                            workflowRunsErrorRetryable = false,
                        ),
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("automations_error").assertExists()
        compose.onNodeWithContentDescription("Sign in").performClick()
        compose.waitForIdle()
        assertEquals(1, signIns)

        compose.onNodeWithText("Runs").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("workflow_runs_error").assertExists()
        compose.onNodeWithContentDescription("Sign in").performClick()
        compose.waitForIdle()
        assertEquals(2, signIns)
    }
}
