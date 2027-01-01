package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.data.AgentsDataSource
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.InMemoryAgentsDataSource
import ai.duagenai.design.core.data.InMemoryConversationsDataSource
import ai.duagenai.design.core.data.InMemorySkillsDataSource
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.AgentInstructionItem
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.feature.agentprofile.navigation.clearAgentHistory
import ai.duagenai.design.feature.agentprofile.navigation.deleteAgent
import ai.duagenai.design.nav.DuaGenAINavHost
import ai.duagenai.design.nav.DuaNavKey
import android.content.Context
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.core.content.edit
import androidx.lifecycle.ViewModelProvider
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.io.File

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
        var deleteGate: CompletableDeferred<Unit>? = null
        var failInstructions = false
        var failTriggers = false
        var failRun = false
        var failDelete = false
        var cancelDelete = false
        var instructionRows: List<AgentInstructionItem> = emptyList()
        var triggerRows: List<AgentTriggerItem> = emptyList()
        val fetchedInstructionAgentIds = mutableListOf<String>()
        val fetchedTriggerAgentIds = mutableListOf<String>()
        val ranTriggers = mutableListOf<Pair<String, String>>()
        val deletedIds = mutableListOf<String>()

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

        override suspend fun runTrigger(
            agentId: String,
            triggerId: String,
        ): AgentTriggerItem {
            if (failRun) throw IllegalStateException("run failed")
            ranTriggers += agentId to triggerId
            val updated = triggerRows.first { it.id == triggerId }.copy(lastRunAt = "Just now")
            triggerRows = triggerRows.map { if (it.id == triggerId) updated else it }
            return updated
        }

        override suspend fun delete(id: String) {
            deletedIds += id
            deleteGate?.await()
            if (cancelDelete) throw CancellationException("delete cancelled")
            if (failDelete) throw IllegalStateException("delete rejected")
            inner.delete(id)
        }
    }

    private class FakeClearConversationsSource(
        seed: List<ConversationItem> = emptyList(),
        private val inner: InMemoryConversationsDataSource = InMemoryConversationsDataSource(seed),
    ) : ConversationsDataSource by inner {
        var clearGate: CompletableDeferred<Unit>? = null
        var failClear = false
        var cancelClear = false
        val clearedConversationIds = mutableListOf<String>()
        var onClearCalled: (() -> Unit)? = null

        override suspend fun clearMessages(conversationId: String) {
            clearedConversationIds += conversationId
            onClearCalled?.invoke()
            clearGate?.await()
            if (cancelClear) throw CancellationException("clear cancelled")
            if (failClear) throw IllegalStateException("clear failed")
            inner.clearMessages(conversationId)
        }
    }

    @Test
    fun `agent profile shows loading, empty, error with Retry, and Run calls runTrigger`() {
        val source =
            FakeProfileAgentsSource(
                agents =
                    listOf(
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
        compose.onNodeWithContentDescription("Loading schedules").performScrollTo().assertIsDisplayed()

        // Complete both loads with failures -> error + Retry on each section.
        source.instructionsGate?.complete(Unit)
        source.triggersGate?.complete(Unit)
        source.instructionsGate = null
        source.triggersGate = null
        compose.waitForIdle()

        compose.onNodeWithText("Instructions could not load.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Schedules could not load.").performScrollTo().assertIsDisplayed()
        val retryButtons = compose.onAllNodes(hasText("Retry") and hasClickAction()).fetchSemanticsNodes()
        assertEquals(2, retryButtons.size)

        // Retry with empty server lists -> shows honest empty states (no fake rows).
        source.failInstructions = false
        source.failTriggers = false
        compose.onAllNodes(hasText("Retry") and hasClickAction())[0].performClick()
        compose.onAllNodes(hasText("Retry") and hasClickAction())[0].performClick()
        compose.waitForIdle()

        compose.onNodeWithText("No instructions yet.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("No schedules yet.").performScrollTo().assertIsDisplayed()

        // Re-open with real instructions and triggers -> lists them, and Run calls runTrigger + refreshes.
        source.instructionRows =
            listOf(
                AgentInstructionItem(id = "i1", agentId = OFFICIAL_AGENT_ID, instruction = "Answer in bullet points"),
                AgentInstructionItem(
                    id = "i2",
                    agentId = OFFICIAL_AGENT_ID,
                    instruction = "Skip fluff",
                    isActive = false,
                ),
            )
        source.triggerRows =
            listOf(
                AgentTriggerItem(
                    id = "t1",
                    agentId = OFFICIAL_AGENT_ID,
                    cronExpr = "0 9 * * *",
                    prompt = "Daily digest",
                ),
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
        compose.onNodeWithText("Schedule started.").assertIsDisplayed()
        compose.onNodeWithText("Last: Just now", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `run trigger failure shows error snackbar`() {
        val source =
            FakeProfileAgentsSource(
                agents =
                    listOf(
                        AgentItem(id = OFFICIAL_AGENT_ID, name = DUA_AI_TITLE, isOfficial = true, editable = true),
                    ),
            ).apply {
                failRun = true
                triggerRows =
                    listOf(
                        AgentTriggerItem(
                            id = "t1",
                            agentId = OFFICIAL_AGENT_ID,
                            cronExpr = "0 9 * * *",
                            prompt = "Daily digest",
                        ),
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

        compose.onNodeWithText("Could not run schedule. Try again.").assertIsDisplayed()
    }

    @Test
    fun `no hardcoded skill ids remain anywhere in app src main`() {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val mainDir =
            listOf(File(cwd, "app/src/main"), File(cwd, "src/main")).firstOrNull { it.isDirectory }
                ?: error("Could not locate app/src/main from ${cwd.absolutePath}")
        val forbidden =
            listOf(
                "DuaAgentSkills",
                "DEFAULT_DUA_SKILLS",
                "frontend-developer",
                "backend-architect",
                "api-tester",
                "devops-automator",
                "code-reviewer",
            )
        val hits = mutableListOf<String>()
        mainDir
            .walkTopDown()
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
    fun `in memory skills data source starts empty and allows deleting any skill`() =
        runBlocking {
            val source = InMemorySkillsDataSource()
            assertEquals(emptyList<SkillItem>(), source.fetch())

            val added = source.add(SkillItem(id = "custom-1", title = "Custom", isStarter = true))
            assertEquals(listOf(added), source.fetch())

            source.delete("custom-1")
            assertEquals(emptyList<SkillItem>(), source.fetch())
        }

    @Test
    fun `profile agent count and list match server user-made agents and ignore old made_agents`() {
        val prefs =
            compose.activity.applicationContext
                .getSharedPreferences("dua_local_ui_state", Context.MODE_PRIVATE)
        prefs.edit(commit = true) {
            putString("made_agents", "Legacy Local Agent\tStar\tPink\tmade_agent_legacy")
        }

        val agentsRepo =
            AgentsRepository(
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
        compose
            .onNode(hasScrollAction() and hasAnyDescendant(hasText("Name")))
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
            compose
                .onAllNodes(
                    hasText(DUA_AI_TITLE) and hasAnyAncestor(hasClickAction()) and !hasTestTag("drawer_title"),
                ).fetchSemanticsNodes()
                .isEmpty(),
        )
    }

    @Test
    fun `agent profile overflow sheet uses modal DuaSheet with labeled scrim and Back and Escape dismissal`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentProfileScreen(
                    agentId = OFFICIAL_AGENT_ID,
                    agentName = DUA_AI_TITLE,
                    canDelete = false,
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("More").performClick()
        compose.waitForIdle()

        // Rendered inside Material3 ModalBottomSheet (dialog window) with action rows and disabled Delete.
        compose.onNode(isDialog()).assertExists()
        compose.onNodeWithText("Share").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Clear Chat History").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Delete agent").assertIsDisplayed().assertIsNotEnabled()

        // Platform modal sheet exposes a labeled clickable dismiss scrim.
        val scrimNodes =
            compose
                .onAllNodes(
                    hasAnyAncestor(isDialog()) and hasClickAction() and
                        SemanticsMatcher("has non-blank contentDescription") {
                            it.config
                                .getOrNull(SemanticsProperties.ContentDescription)
                                ?.any { desc -> desc.isNotBlank() } == true
                        },
                ).fetchSemanticsNodes()
        assertTrue("ModalBottomSheet must expose a labeled dismiss scrim", scrimNodes.isNotEmpty())

        // System Back on the modal sheet's dialog window dismisses the overflow sheet.
        compose.runOnUiThread {
            val dialog = requireNotNull(ShadowDialog.getLatestDialog()) as ComponentDialog
            dialog.onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()
        compose.onNodeWithText("Clear Chat History").assertDoesNotExist()

        // Re-open and dismiss with hardware Escape key on the modal sheet's dialog window.
        compose.onNodeWithContentDescription("More").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Clear Chat History").assertIsDisplayed()
        compose.runOnUiThread {
            val dialog = requireNotNull(ShadowDialog.getLatestDialog())
            dialog.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE))
            dialog.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ESCAPE))
        }
        compose.waitForIdle()
        compose.onNodeWithText("Clear Chat History").assertDoesNotExist()
    }

    @Test
    fun `agent profile overflow sheet triggers clear history and delete confirmations for user-made agents`() {
        var cleared = 0
        var deleted = 0

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentProfileScreen(
                    agentId = "made_agent_custom",
                    agentName = "Custom Agent",
                    canDelete = true,
                    onClearHistory = { cleared++ },
                    onDelete = { deleted++ },
                )
            }
        }
        compose.waitForIdle()

        // Clear Chat History opens confirm dialog and invokes callback.
        compose.onNodeWithContentDescription("More").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Clear Chat History").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Clear chat history?").assertIsDisplayed()
        compose
            .onNodeWithText(
                "All your chats with this agent will be deleted everywhere. This can't be undone.",
            ).assertIsDisplayed()
        compose.onNodeWithText("Clear").performClick()
        compose.waitForIdle()
        assertEquals(1, cleared)

        // Delete agent is enabled for user-made agents, opens confirm dialog, and invokes callback.
        compose.onNodeWithContentDescription("More").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete agent").assertIsEnabled().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete Custom Agent?").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()
        compose.waitForIdle()
        assertEquals(1, deleted)
    }

    @Test
    fun `failed agent delete keeps profile, preserves transcript, disables repeat taps, and shows snackbar`() {
        val agentId = "made_agent_fail"
        val source =
            FakeProfileAgentsSource(
                agents =
                    listOf(
                        AgentItem(id = agentId, name = "Custom Agent", isOfficial = false, editable = true),
                    ),
            ).apply {
                deleteGate = CompletableDeferred()
                failDelete = true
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

        val transcriptStore = ViewModelProvider(compose.activity)[ChatTranscriptStore::class.java]
        transcriptStore.append(agentId, SavedMessage(who = "user", text = "Keep me", time = "09:00"))

        compose.runOnUiThread {
            backStack.add(DuaNavKey.AgentProfile(agentId, "Custom Agent"))
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("More").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete agent").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete").performClick()
        compose.waitForIdle()

        // While in flight, Delete agent is disabled so duplicate taps cannot fire.
        compose.onNodeWithContentDescription("More").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete agent").assertIsNotEnabled()
        compose.onNodeWithText("Clear Chat History").assertIsNotEnabled()
        compose.runOnUiThread {
            val dialog = requireNotNull(ShadowDialog.getLatestDialog()) as ComponentDialog
            dialog.onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()

        // Complete delete with failure -> stays on AgentProfile, transcript intact, snackbar shown.
        source.deleteGate?.complete(Unit)
        compose.waitForIdle()

        assertEquals(listOf(agentId), source.deletedIds)
        assertTrue("User must remain on AgentProfile after failed delete", backStack.last() is DuaNavKey.AgentProfile)
        assertEquals(1, transcriptStore.threads.value[agentId]?.size)
        compose.onNodeWithText("Could not load agents.").assertIsDisplayed()
    }

    @Test
    fun `successful agent delete clears transcript and pops to Home`() {
        val agentId = "made_agent_ok"
        val source =
            FakeProfileAgentsSource(
                agents =
                    listOf(
                        AgentItem(id = agentId, name = "Custom Agent", isOfficial = false, editable = true),
                    ),
            )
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

        val transcriptStore = ViewModelProvider(compose.activity)[ChatTranscriptStore::class.java]
        transcriptStore.append(agentId, SavedMessage(who = "user", text = "Remove me", time = "09:00"))

        compose.runOnUiThread {
            backStack.add(DuaNavKey.AgentProfile(agentId, "Custom Agent"))
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("More").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete agent").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete").performClick()
        compose.waitForIdle()

        assertEquals(listOf(agentId), source.deletedIds)
        assertEquals(DuaNavKey.Home, backStack.last())
        assertTrue(transcriptStore.threads.value[agentId].isNullOrEmpty())
    }

    @Test
    fun `failed clear history preserves local transcript and shows error snackbar without false success toast`() {
        val agentId = "made_agent_clear_fail"
        val convId = "conv_fail_1"
        val previousToken = TokenStore.token
        TokenStore.token = "test-token"
        try {
            val agentsRepo =
                AgentsRepository(
                    FakeProfileAgentsSource(
                        agents =
                            listOf(
                                AgentItem(id = agentId, name = "Custom Agent", isOfficial = false, editable = true),
                            ),
                    ),
                )
            val convSource =
                FakeClearConversationsSource(
                    seed = listOf(ConversationItem(id = convId, title = "Thread", agentId = agentId)),
                ).apply {
                    clearGate = CompletableDeferred()
                    failClear = true
                }
            val convRepo = ConversationsRepository(convSource)
            lateinit var backStack: NavBackStack<NavKey>

            compose.setContent {
                backStack = rememberNavBackStack(DuaNavKey.Home)
                DuaGenAITheme(darkTheme = false) {
                    DuaGenAINavHost(
                        backStack = backStack,
                        agentsRepositoryOverride = agentsRepo,
                        conversationsRepositoryOverride = convRepo,
                        skillsRepositoryOverride = SkillsRepository(InMemorySkillsDataSource()),
                    )
                }
            }
            compose.waitForIdle()

            val transcriptStore = ViewModelProvider(compose.activity)[ChatTranscriptStore::class.java]
            transcriptStore.append(agentId, SavedMessage(who = "user", text = "Keep local", time = "09:00"))
            transcriptStore.append(convId, SavedMessage(who = "user", text = "Keep conv", time = "09:00"))

            compose.runOnUiThread {
                backStack.add(DuaNavKey.AgentProfile(agentId, "Custom Agent"))
            }
            compose.waitForIdle()

            compose.onNodeWithContentDescription("More").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Clear Chat History").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Clear").performClick()
            compose.waitForIdle()

            // Premature cleared notice must NOT appear while server call is in flight.
            compose.onNodeWithText("Chat history cleared").assertDoesNotExist()
            compose.onNodeWithContentDescription("More").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Clear Chat History").assertIsNotEnabled()
            compose.runOnUiThread {
                val dialog = requireNotNull(ShadowDialog.getLatestDialog()) as ComponentDialog
                dialog.onBackPressedDispatcher.onBackPressed()
            }
            compose.waitForIdle()

            convSource.clearGate?.complete(Unit)
            compose.waitForIdle()

            assertEquals(listOf(convId), convSource.clearedConversationIds)
            assertEquals(1, transcriptStore.threads.value[agentId]?.size)
            assertEquals(1, transcriptStore.threads.value[convId]?.size)
            compose.onNodeWithText("Chat history cleared").assertDoesNotExist()
            compose.onNodeWithText("Could not clear chat history. Try again.").assertIsDisplayed()
        } finally {
            TokenStore.token = previousToken
        }
    }

    @Test
    fun `successful clear history waits for server before wiping local transcript and shows cleared snackbar`() {
        val agentId = "made_agent_clear_ok"
        val convId = "conv_ok_1"
        val previousToken = TokenStore.token
        TokenStore.token = "test-token"
        try {
            val agentsRepo =
                AgentsRepository(
                    FakeProfileAgentsSource(
                        agents =
                            listOf(
                                AgentItem(id = agentId, name = "Custom Agent", isOfficial = false, editable = true),
                            ),
                    ),
                )
            val convSource =
                FakeClearConversationsSource(
                    seed = listOf(ConversationItem(id = convId, title = "Thread", agentId = agentId)),
                )
            val convRepo = ConversationsRepository(convSource)
            lateinit var backStack: NavBackStack<NavKey>

            compose.setContent {
                backStack = rememberNavBackStack(DuaNavKey.Home)
                DuaGenAITheme(darkTheme = false) {
                    DuaGenAINavHost(
                        backStack = backStack,
                        agentsRepositoryOverride = agentsRepo,
                        conversationsRepositoryOverride = convRepo,
                        skillsRepositoryOverride = SkillsRepository(InMemorySkillsDataSource()),
                    )
                }
            }
            compose.waitForIdle()

            val transcriptStore = ViewModelProvider(compose.activity)[ChatTranscriptStore::class.java]
            transcriptStore.append(agentId, SavedMessage(who = "user", text = "Hello", time = "09:00"))
            transcriptStore.append(convId, SavedMessage(who = "user", text = "World", time = "09:00"))

            var localSizeDuringServerCall = -1
            convSource.onClearCalled = {
                localSizeDuringServerCall = transcriptStore.threads.value[agentId]?.size ?: 0
            }

            compose.runOnUiThread {
                backStack.add(DuaNavKey.AgentProfile(agentId, "Custom Agent"))
            }
            compose.waitForIdle()

            compose.onNodeWithContentDescription("More").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Clear Chat History").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Clear").performClick()
            compose.waitForIdle()

            assertEquals(1, localSizeDuringServerCall)
            assertEquals(listOf(convId), convSource.clearedConversationIds)
            assertTrue(transcriptStore.threads.value[agentId].isNullOrEmpty())
            assertTrue(transcriptStore.threads.value[convId].isNullOrEmpty())
            compose.onNodeWithText("Chat history cleared").assertIsDisplayed()
        } finally {
            TokenStore.token = previousToken
        }
    }

    @Test
    fun `clearAgentHistory and deleteAgent rethrow CancellationException without wiping local state`() =
        runBlocking {
            val agentId = "made_agent_cancel"
            val convId = "conv_cancel_1"
            val transcriptStore = ChatTranscriptStore()
            transcriptStore.append(agentId, SavedMessage(who = "user", text = "Keep", time = "09:00"))
            transcriptStore.append(convId, SavedMessage(who = "user", text = "Keep", time = "09:00"))

            val convSource =
                FakeClearConversationsSource(
                    seed = listOf(ConversationItem(id = convId, title = "Thread", agentId = agentId)),
                ).apply { cancelClear = true }
            val convRepo = ConversationsRepository(convSource)

            var clearCancelled = false
            try {
                clearAgentHistory(
                    agentId = agentId,
                    resolvedAgentId = agentId,
                    conversationsRepository = convRepo,
                    transcriptStore = transcriptStore,
                )
            } catch (_: CancellationException) {
                clearCancelled = true
            }
            assertTrue("clearAgentHistory must rethrow CancellationException", clearCancelled)
            assertEquals(1, transcriptStore.threads.value[agentId]?.size)
            assertEquals(1, transcriptStore.threads.value[convId]?.size)

            val agentsSource =
                FakeProfileAgentsSource(
                    agents =
                        listOf(
                            AgentItem(id = agentId, name = "Custom Agent", isOfficial = false, editable = true),
                        ),
                ).apply { cancelDelete = true }
            val agentsRepo = AgentsRepository(agentsSource)
            agentsRepo.load()

            var deleteCancelled = false
            var forgot = false
            var popped = false
            try {
                deleteAgent(
                    agentId = agentId,
                    agentsRepository = agentsRepo,
                    transcriptStore = transcriptStore,
                    forgetAgent = { forgot = true },
                    popToHome = { popped = true },
                )
            } catch (_: CancellationException) {
                deleteCancelled = true
            }
            assertTrue("deleteAgent must rethrow CancellationException", deleteCancelled)
            assertEquals(1, transcriptStore.threads.value[agentId]?.size)
            assertTrue(!forgot && !popped)
        }

    @Test
    fun `agent profile displays saved systemPrompt and reflects updates saved in edit agent`() {
        val agentId = "made_agent_prompt"
        val source =
            FakeProfileAgentsSource(
                agents =
                    listOf(
                        AgentItem(
                            id = agentId,
                            name = "Researcher",
                            description = "Finds verified facts",
                            systemPrompt = "Always cite primary sources.",
                            isOfficial = false,
                            editable = true,
                        ),
                    ),
            )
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
            backStack.add(DuaNavKey.AgentProfile(agentId, "Researcher"))
        }
        compose.waitForIdle()

        // Profile displays the agent's saved systemPrompt even when /instructions returns empty.
        compose.onNodeWithTag("agent_profile_system_prompt").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Always cite primary sources.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("No instructions yet.").assertDoesNotExist()
        compose.onNodeWithText("1 instruction").performScrollTo().assertIsDisplayed()

        // Open Edit Agent -> shows current systemPrompt, allows editing and saving.
        compose.onNodeWithContentDescription("Edit agent").performScrollTo().performClick()
        compose.waitForIdle()

        compose
            .onNodeWithTag("agent_settings_instructions")
            .performScrollTo()
            .assertTextContains("Always cite primary sources.")
        compose
            .onNodeWithTag("agent_settings_instructions")
            .performScrollTo()
            .performTextReplacement("Respond in concise bullet points with links.")
        compose.onNodeWithTag("agent_settings_save").assertIsEnabled().performClick()
        compose.waitForIdle()

        // Returned to AgentProfile and the updated instructions are immediately displayed.
        assertTrue(backStack.last() is DuaNavKey.AgentProfile)
        compose
            .onNodeWithText("Respond in concise bullet points with links.")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
