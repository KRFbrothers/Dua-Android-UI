package ai.duagenai.design.screens

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.data.AgentInstructionItem
import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.AgentTriggerItem
import ai.duagenai.design.data.AgentsDataSource
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.InMemoryAgentsDataSource
import ai.duagenai.design.data.InMemorySkillsDataSource
import ai.duagenai.design.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.data.SkillItem
import ai.duagenai.design.data.SkillsRepository
import ai.duagenai.design.nav.DuaGenAINavHost
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.ProfileListKinds
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.core.content.edit
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import ai.duagenai.design.feature.me.ui.ProfileListScreen
import ai.duagenai.design.core.ui.SettingsRow

/**
 * Tests for the agent profile Instructions/Triggers loading and running,
 * removal of local hardcoded skill/agent copies, and Profile agent counts.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AgentProfileAndSkillsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private class FakeProfileAgentsSource(
        agents: List<AgentItem> = emptyList(),
        private val inner: InMemoryAgentsDataSource = InMemoryAgentsDataSource(agents),
    ) : AgentsDataSource by inner {
        var instructionsGate: CompletableDeferred<Unit>? = null
        var triggersGate: CompletableDeferred<Unit>? = null
        var failInstructions = false
        var failTriggers = false
        var failRun = false
        var instructionRows: List<AgentInstructionItem> = emptyList()
        var triggerRows: List<AgentTriggerItem> = emptyList()
        val fetchedInstructionAgentIds = mutableListOf<String>()
        val fetchedTriggerAgentIds = mutableListOf<String>()
        val ranTriggers = mutableListOf<Pair<String, String>>()

        override suspend fun fetchInstructions(agentId: String): List<AgentInstructionItem> {
            fetchedInstructionAgentIds += agentId
            instructionsGate?.await()
            if (failInstructions) throw IllegalStateException("instructions down")
            return instructionRows
        }

        override suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem> {
            fetchedTriggerAgentIds += agentId
            triggersGate?.await()
            if (failTriggers) throw IllegalStateException("triggers down")
            return triggerRows
        }

        override suspend fun runTrigger(agentId: String, triggerId: String): AgentTriggerItem {
            if (failRun) throw IllegalStateException("run failed")
            ranTriggers += agentId to triggerId
            val updated = triggerRows.first { it.id == triggerId }.copy(lastRunAt = "Just now")
            triggerRows = triggerRows.map { if (it.id == triggerId) updated else it }
            return updated
        }
    }

    @Test
    fun `agent profile shows loading, empty, error with Retry, and Run calls runTrigger`() {
        val source = FakeProfileAgentsSource(
            agents = listOf(
                AgentItem(id = OFFICIAL_AGENT_ID, name = DUA_AI_TITLE, isOfficial = true, editable = true),
            ),
        ).apply {
            instructionsGate = CompletableDeferred()
            triggersGate = CompletableDeferred()
            failInstructions = true
            failTriggers = true
        }
        val agentsRepo = AgentsRepository(source)
        val skillsRepo = SkillsRepository(InMemorySkillsDataSource())
        lateinit var backStack: NavBackStack<NavKey>

        compose.setContent {
            backStack = rememberNavBackStack(DuaNavKey.Home)
            DuaGenAITheme(darkTheme = false) {
                DuaGenAINavHost(
                    backStack = backStack,
                    agentsRepositoryOverride = agentsRepo,
                    skillsRepositoryOverride = skillsRepo,
                )
            }
        }
        compose.waitForIdle()

        compose.runOnUiThread {
            backStack.add(DuaNavKey.AgentProfile(AGENT_CHAT_ID, DUA_AI_TITLE))
        }
        compose.waitForIdle()

        // Resolves chat_agent -> dua-ai and shows loading indicators while in flight.
        assertEquals(listOf(OFFICIAL_AGENT_ID), source.fetchedInstructionAgentIds)
        assertEquals(listOf(OFFICIAL_AGENT_ID), source.fetchedTriggerAgentIds)
        compose.onNodeWithContentDescription("Loading instructions").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Loading triggers").performScrollTo().assertIsDisplayed()

        // Complete both loads with failures -> error + Retry on each section.
        source.instructionsGate?.complete(Unit)
        source.triggersGate?.complete(Unit)
        source.instructionsGate = null
        source.triggersGate = null
        compose.waitForIdle()

        compose.onNodeWithText("Instructions could not load.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Triggers could not load.").performScrollTo().assertIsDisplayed()
        val retryButtons = compose.onAllNodes(hasText("Retry") and hasClickAction()).fetchSemanticsNodes()
        assertEquals(2, retryButtons.size)

        // Retry with empty server lists -> shows honest empty states (no fake rows).
        source.failInstructions = false
        source.failTriggers = false
        compose.onAllNodes(hasText("Retry") and hasClickAction())[0].performClick()
        compose.onAllNodes(hasText("Retry") and hasClickAction())[0].performClick()
        compose.waitForIdle()

        compose.onNodeWithText("No instructions yet.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("No triggers yet.").performScrollTo().assertIsDisplayed()

        // Re-open with real instructions and triggers -> lists them, and Run calls runTrigger + refreshes.
        source.instructionRows = listOf(
            AgentInstructionItem(id = "i1", agentId = OFFICIAL_AGENT_ID, instruction = "Answer in bullet points"),
            AgentInstructionItem(id = "i2", agentId = OFFICIAL_AGENT_ID, instruction = "Skip fluff", isActive = false),
        )
        source.triggerRows = listOf(
            AgentTriggerItem(id = "t1", agentId = OFFICIAL_AGENT_ID, cronExpr = "0 9 * * *", prompt = "Daily digest"),
        )
        compose.runOnUiThread { backStack.removeLastOrNull() }
        compose.waitForIdle()
        compose.runOnUiThread { backStack.add(DuaNavKey.AgentProfile(AGENT_CHAT_ID, DUA_AI_TITLE)) }
        compose.waitForIdle()

        compose.onNodeWithText("Answer in bullet points").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Skip fluff").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Paused").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Daily digest").performScrollTo().assertIsDisplayed()

        val triggersBeforeRun = source.fetchedTriggerAgentIds.size
        compose.onNodeWithTag("trigger_run_t1").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(listOf(OFFICIAL_AGENT_ID to "t1"), source.ranTriggers)
        assertTrue(source.fetchedTriggerAgentIds.size > triggersBeforeRun)
        compose.onNodeWithText("Trigger started.").assertIsDisplayed()
        compose.onNodeWithText("Last: Just now", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `run trigger failure shows error snackbar`() {
        val source = FakeProfileAgentsSource(
            agents = listOf(
                AgentItem(id = OFFICIAL_AGENT_ID, name = DUA_AI_TITLE, isOfficial = true, editable = true),
            ),
        ).apply {
            failRun = true
            triggerRows = listOf(
                AgentTriggerItem(id = "t1", agentId = OFFICIAL_AGENT_ID, cronExpr = "0 9 * * *", prompt = "Daily digest"),
            )
        }
        val agentsRepo = AgentsRepository(source)
        lateinit var backStack: NavBackStack<NavKey>

        compose.setContent {
            backStack = rememberNavBackStack(DuaNavKey.Home)
            DuaGenAITheme(darkTheme = false) {
                DuaGenAINavHost(
                    backStack = backStack,
                    agentsRepositoryOverride = agentsRepo,
                    skillsRepositoryOverride = SkillsRepository(InMemorySkillsDataSource()),
                )
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread {
            backStack.add(DuaNavKey.AgentProfile(OFFICIAL_AGENT_ID, DUA_AI_TITLE))
        }
        compose.waitForIdle()

        compose.onNodeWithTag("trigger_run_t1").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Could not run trigger. Try again.").assertIsDisplayed()
    }

    @Test
    fun `no hardcoded skill ids remain anywhere in app src main`() {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val mainDir = listOf(File(cwd, "app/src/main"), File(cwd, "src/main")).firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main from ${cwd.absolutePath}")
        val forbidden = listOf(
            "DuaAgentSkills",
            "DEFAULT_DUA_SKILLS",
            "frontend-developer",
            "backend-architect",
            "api-tester",
            "devops-automator",
            "code-reviewer",
        )
        val hits = mutableListOf<String>()
        mainDir.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
            .forEach { file ->
                val text = file.readText()
                for (needle in forbidden) {
                    if (text.contains(needle)) {
                        hits += "${file.relativeTo(mainDir).path}: $needle"
                    }
                }
            }
        assertEquals("Expected zero hardcoded skill references in app/src/main", emptyList<String>(), hits)
    }

    @Test
    fun `in memory skills data source starts empty and allows deleting any skill`() = runBlocking {
        val source = InMemorySkillsDataSource()
        assertEquals(emptyList<SkillItem>(), source.fetch())

        val added = source.add(SkillItem(id = "custom-1", title = "Custom", isStarter = true))
        assertEquals(listOf(added), source.fetch())

        source.delete("custom-1")
        assertEquals(emptyList<SkillItem>(), source.fetch())
    }

    @Test
    fun `profile agent count and list match server user-made agents and ignore old made_agents`() {
        val prefs = compose.activity.applicationContext
            .getSharedPreferences("dua_local_ui_state", Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putString("made_agents", "Legacy Local Agent\tStar\tPink\tmade_agent_legacy")
        }

        val agentsRepo = AgentsRepository(
            InMemoryAgentsDataSource(
                listOf(
                    AgentItem(id = OFFICIAL_AGENT_ID, name = DUA_AI_TITLE, isOfficial = true, editable = true),
                    AgentItem(id = "agent_1", name = "Researcher", description = "Finds facts"),
                    AgentItem(id = "agent_2", name = "Planner", description = "Plans steps"),
                ),
            ),
        )
        lateinit var backStack: NavBackStack<NavKey>

        compose.setContent {
            backStack = rememberNavBackStack(DuaNavKey.Home)
            DuaGenAITheme(darkTheme = false) {
                DuaGenAINavHost(
                    backStack = backStack,
                    agentsRepositoryOverride = agentsRepo,
                    skillsRepositoryOverride = SkillsRepository(InMemorySkillsDataSource()),
                )
            }
        }
        compose.waitForIdle()

        // Profile stat tile shows 2 (user-made agents only, excluding Dua AI and ignoring made_agents).
        compose.runOnUiThread { backStack.add(DuaNavKey.Profile) }
        compose.waitForIdle()
        compose.onNode(hasScrollAction() and hasAnyDescendant(hasText("Name")))
            .performScrollToNode(hasText("2") and hasText("AGENTS"))
        compose.onNode(hasText("2") and hasText("AGENTS")).assertIsDisplayed()

        // Profile -> Agents list shows only server user-made agents, not Dua AI or Legacy Local Agent.
        compose.onNode(hasText("2") and hasText("AGENTS")).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Researcher").assertIsDisplayed()
        compose.onNodeWithText("Planner").assertIsDisplayed()
        assertTrue(compose.onAllNodes(hasText("Legacy Local Agent")).fetchSemanticsNodes().isEmpty())
        // Scope to the list rows: the closed sidebar drawer keeps its "Dua AI" header
        // (drawer_title) composed off-screen, so a whole-screen search always finds it.
        // Each ProfileListScreen row is a clickable SettingsRow, so a Dua AI row would match.
        assertTrue(
            compose.onAllNodes(
                hasText(DUA_AI_TITLE) and hasAnyAncestor(hasClickAction()) and !hasTestTag("drawer_title"),
            ).fetchSemanticsNodes().isEmpty(),
        )
    }
}
