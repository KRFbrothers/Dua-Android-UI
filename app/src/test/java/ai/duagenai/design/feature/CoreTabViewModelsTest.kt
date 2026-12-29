package ai.duagenai.design.feature

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.AgentsDataSource
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.InMemoryAgentsDataSource
import ai.duagenai.design.core.data.InMemoryConversationsDataSource
import ai.duagenai.design.core.data.InMemorySkillsDataSource
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.model.AgentCatalogItem
import ai.duagenai.design.core.model.AgentCatalogPage
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.AgentsTab
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.AutomationsNotice
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.ScheduleChannel
import ai.duagenai.design.core.model.TeamTemplate
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.UiText
import ai.duagenai.design.feature.agents.ui.AgentsSort
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ui.ArtifactFilter
import ai.duagenai.design.feature.artifacts.ui.ArtifactViewMode
import ai.duagenai.design.feature.artifacts.ui.ArtifactsUiEvent
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.home.ui.HomeFilter
import ai.duagenai.design.feature.home.ui.HomeMode
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.memory.ui.MemoryCategory
import ai.duagenai.design.feature.memory.ui.MemoryUiEvent
import ai.duagenai.design.feature.memory.ui.MemoryViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.data.AgentsUiState as AgentsLoadState
import ai.duagenai.design.core.data.ArtifactsUiState as ArtifactsLoadState
import ai.duagenai.design.core.data.MemoryUiState as MemoryLoadState

/**
 * Phase 3 tab ViewModels: search filtering, refresh, and mutations, using the
 * in-memory repositories already on the classpath.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class CoreTabViewModelsTest {
    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    private val dispatcher: TestDispatcher = StandardTestDispatcher()
    private val viewModelStore = ViewModelStore()
    private var created = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        Dispatchers.resetMain()
    }

    private inline fun <reified T : ViewModel> remember(crossinline create: () -> T): T {
        val factory = viewModelFactory { initializer { create() } }
        return ViewModelProvider(viewModelStore, factory)["vm-${created++}", T::class.java]
    }

    // ------------------------------------------------------------------ Home

    @Test
    fun `home loads conversations, refresh stays loaded, and mode changes`() =
        runTest(dispatcher) {
            val repo =
                ConversationsRepository(
                    dataSource =
                        InMemoryConversationsDataSource(
                            listOf(ConversationItem(id = "c1", title = "Sprint planning", agentId = "writer-agent")),
                        ),
                )
            val vm = remember { HomeViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            val loaded = vm.uiState.value.conversationsState
            assertTrue(loaded is ConversationsUiState.Loaded)
            assertEquals(
                listOf("Sprint planning"),
                vm.uiState.value.conversations
                    .map { it.title },
            )

            val loadsBefore = repo.loadCount
            vm.refresh()
            advanceUntilIdle()
            assertTrue(repo.loadCount > loadsBefore)
            assertTrue(vm.uiState.value.conversationsState is ConversationsUiState.Loaded)
            assertFalse(vm.uiState.value.isRefreshing)

            vm.setMode(HomeMode.Agent)
            assertEquals(HomeMode.Agent, vm.uiState.value.mode)
        }

    @Test
    fun `home search and filter narrow visibleConversations and merge remote query hits`() =
        runTest(dispatcher) {
            val initial =
                listOf(
                    ConversationItem(id = "c1", title = "Sprint planning", agentId = "writer-agent", pinned = true),
                    ConversationItem(id = "c2", title = "Design sync", agentId = "writer-agent", isGroup = true),
                    ConversationItem(
                        id = "c3",
                        title = "Release checklist",
                        agentId = "writer-agent",
                        lastMessagePreview = "Deploy build",
                    ),
                )
            val extraServerMatch = ConversationItem(id = "c4", title = "Old sprint retro", agentId = "writer-agent")
            val delegate = InMemoryConversationsDataSource(initial)
            val source =
                object : ConversationsDataSource by delegate {
                    override suspend fun fetch(query: String?): List<ConversationItem> =
                        delegate.fetch(query) +
                            if (query.equals("sprint", ignoreCase = true)) listOf(extraServerMatch) else emptyList()
                }
            val repo = ConversationsRepository(dataSource = source)
            val vm = remember { HomeViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            assertEquals(
                listOf("c1", "c2", "c3"),
                vm.uiState.value.visibleConversations
                    .map { it.id },
            )

            vm.setFilter(HomeFilter.Pinned)
            assertEquals(
                listOf("c1"),
                vm.uiState.value.visibleConversations
                    .map { it.id },
            )

            vm.setFilter(HomeFilter.Agents)
            assertEquals(
                listOf("c1", "c2", "c3"),
                vm.uiState.value.visibleConversations
                    .map { it.id },
            )
            assertEquals(3, vm.uiState.value.conversations.size)

            vm.setFilter(HomeFilter.All)
            vm.setSearchQuery("sprint")
            assertEquals(
                listOf("c1"),
                vm.uiState.value.visibleConversations
                    .map { it.id },
            )
            advanceUntilIdle()
            assertEquals(
                listOf("c1", "c4"),
                vm.uiState.value.visibleConversations
                    .map { it.id },
            )

            vm.clearSearchAndFilter()
            assertEquals("", vm.uiState.value.searchQuery)
            assertEquals(HomeFilter.All, vm.uiState.value.filter)
            assertEquals(
                listOf("c1", "c2", "c3"),
                vm.uiState.value.visibleConversations
                    .map { it.id },
            )
        }

    @Test
    fun `home renameConversation trims, ignores blank, and surfaces failures`() =
        runTest(dispatcher) {
            val initial = ConversationItem(id = "c1", title = "Sprint planning", agentId = "writer-agent")
            val delegate = InMemoryConversationsDataSource(listOf(initial))
            var shouldFail = false
            val source =
                object : ConversationsDataSource by delegate {
                    override suspend fun rename(
                        id: String,
                        title: String,
                    ): ConversationItem {
                        if (shouldFail) throw IllegalStateException("offline")
                        return delegate.rename(id, title)
                    }
                }
            val repo = ConversationsRepository(dataSource = source)
            val vm = remember { HomeViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            // Blank and unchanged titles are ignored without mutating state.
            vm.renameConversation(initial, "   ", "Rename failed")
            vm.renameConversation(initial, "Sprint planning", "Rename failed")
            advanceUntilIdle()
            assertEquals(
                "Sprint planning",
                vm.uiState.value.conversations
                    .single()
                    .title,
            )

            // Valid title is trimmed and persisted through the repository.
            vm.renameConversation(initial, "  Q4 Sprint planning  ", "Rename failed")
            advanceUntilIdle()
            assertEquals(
                "Q4 Sprint planning",
                vm.uiState.value.conversations
                    .single()
                    .title,
            )
            assertEquals(
                "Q4 Sprint planning",
                vm.uiState.value.visibleConversations
                    .single()
                    .title,
            )

            // Repository error emits the failure event and leaves the stored title unchanged.
            shouldFail = true
            vm.renameConversation(
                vm.uiState.value.conversations
                    .single(),
                "New title",
                "Could not rename",
            )
            advanceUntilIdle()
            assertEquals("Could not rename", vm.events.first())
            assertEquals(
                "Q4 Sprint planning",
                vm.uiState.value.conversations
                    .single()
                    .title,
            )
        }

    // ------------------------------------------------------------------ Agents

    @Test
    fun `agents chatted with last come first, the others keep their order`() =
        runTest(dispatcher) {
            val agents =
                AgentsRepository(
                    dataSource =
                        InMemoryAgentsDataSource(
                            listOf("a1", "a2", "a3", "a4").map { AgentItem(id = it, name = "Agent $it") },
                        ),
                )
            val chats =
                ConversationsRepository(
                    dataSource =
                        InMemoryConversationsDataSource(
                            listOf(
                                ConversationItem(
                                    "c1",
                                    "Old",
                                    agentId = "a3",
                                    lastMessageAt = "2026-12-20T08:00:00+00:00",
                                ),
                                ConversationItem(
                                    "c2",
                                    "New",
                                    agentId = "a4",
                                    lastMessageAt = "2026-12-22T08:00:00+00:00",
                                ),
                                ConversationItem(
                                    "c3",
                                    "Older",
                                    agentId = "a4",
                                    lastMessageAt = "2026-12-01T08:00:00+00:00",
                                ),
                                ConversationItem("c4", "Not a server time", agentId = "a2", lastMessageAt = "9:15 PM"),
                            ),
                        ),
                )
            val vm = remember { AgentsViewModel(initialAgents = agents) }
            vm.bindConversations(chats)
            agents.load()
            chats.load()
            advanceUntilIdle()

            assertEquals(
                listOf("a4", "a3", "a1", "a2"),
                vm.uiState.value.visibleAgents
                    .map { it.id },
            )
            vm.setSort(AgentsSort.Newest)
            assertEquals(
                listOf("a1", "a2", "a3", "a4"),
                vm.uiState.value.visibleAgents
                    .map { it.id },
            )
        }

    @Test
    fun `agents search and sort filter the visible list, refresh reloads`() =
        runTest(dispatcher) {
            val repo =
                AgentsRepository(
                    dataSource =
                        InMemoryAgentsDataSource(
                            listOf(
                                AgentItem(id = "a1", name = "Researcher", description = "Finds sources"),
                                AgentItem(id = "a2", name = "Writer", description = "Drafts posts"),
                            ),
                        ),
                )
            val skills = SkillsRepository(dataSource = InMemorySkillsDataSource())
            val vm = remember { AgentsViewModel(initialAgents = repo, initialSkills = skills) }
            vm.retry()
            advanceUntilIdle()

            assertEquals(2, vm.uiState.value.agents.size)
            assertEquals(2, vm.uiState.value.visibleAgents.size)
            assertTrue(vm.uiState.value.skills != null || vm.uiState.value.skillsState != null)

            vm.setQuery("write")
            assertEquals(
                listOf("Writer"),
                vm.uiState.value.visibleAgents
                    .map { it.name },
            )
            vm.setQuery("")
            vm.setSort(AgentsSort.Name)
            assertEquals(
                listOf("Researcher", "Writer"),
                vm.uiState.value.visibleAgents
                    .map { it.name },
            )
            vm.selectTab(AgentsTab.Teams)
            assertEquals(AgentsTab.Teams, vm.uiState.value.selectedTab)

            val loadsBefore = repo.loadCount
            vm.refresh()
            advanceUntilIdle()
            assertTrue(repo.loadCount > loadsBefore)
            assertTrue(vm.uiState.value.loadState is AgentsLoadState.Loaded)
        }

    @Test
    fun `agent schedules load, add, edit, switch, run and delete through the repository`() =
        runTest(dispatcher) {
            val repo =
                AgentsRepository(
                    dataSource = InMemoryAgentsDataSource(listOf(AgentItem(id = "a1", name = "Researcher"))),
                )
            val vm = remember { AgentsViewModel(initialAgents = repo) }
            vm.retry()
            advanceUntilIdle()

            vm.openAutomations("a1")
            advanceUntilIdle()
            assertEquals("a1", vm.uiState.value.automationsAgentId)
            assertTrue(
                vm.uiState.value.triggers
                    .isEmpty(),
            )
            assertFalse(vm.uiState.value.triggersLoading)

            vm.saveTrigger(null, "0 8 * * *", "Morning summary", true)
            advanceUntilIdle()
            val added =
                vm.uiState.value.triggers
                    .single()
            assertEquals("Morning summary", added.prompt)
            assertEquals("0 8 * * *", added.cronExpr)
            assertEquals("schedule", added.triggerType)
            assertEquals(AutomationsNotice.Saved, vm.uiState.value.automationsNotice)
            assertFalse(vm.uiState.value.triggerBusy)

            vm.saveTrigger(added, "0 18 * * *", "Evening summary", true)
            advanceUntilIdle()
            assertEquals(
                listOf("Evening summary"),
                vm.uiState.value.triggers
                    .map { it.prompt },
            )
            assertEquals(
                "0 18 * * *",
                vm.uiState.value.triggers
                    .single()
                    .cronExpr,
            )

            vm.toggleTrigger(
                vm.uiState.value.triggers
                    .single(),
            )
            advanceUntilIdle()
            assertFalse(
                vm.uiState.value.triggers
                    .single()
                    .enabled,
            )

            vm.runTrigger(
                vm.uiState.value.triggers
                    .single(),
            )
            advanceUntilIdle()
            assertEquals(AutomationsNotice.Ran, vm.uiState.value.automationsNotice)
            assertTrue(
                !vm.uiState.value.triggers
                    .single()
                    .lastRunAt
                    .isNullOrBlank(),
            )

            vm.deleteTrigger(
                vm.uiState.value.triggers
                    .single(),
            )
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.triggers
                    .isEmpty(),
            )
            assertEquals(AutomationsNotice.Deleted, vm.uiState.value.automationsNotice)

            vm.closeAutomations()
            assertEquals(null, vm.uiState.value.automationsAgentId)
        }

    @Test
    fun `my automations lists every agent's schedules, switches one, and a template opens the official agent`() =
        runTest(dispatcher) {
            val repo =
                AgentsRepository(
                    dataSource =
                        InMemoryAgentsDataSource(
                            listOf(
                                AgentItem(id = "a1", name = "Researcher"),
                                AgentItem(id = "dua-ai", name = "Dua AI", isOfficial = true),
                            ),
                        ),
                )
            val vm = remember { AgentsViewModel(initialAgents = repo) }
            vm.retry()
            advanceUntilIdle()
            repo.addTrigger("a1", "schedule", "0 8 * * *", "Morning summary", null, true)
            repo.addTrigger("dua-ai", "schedule", "0 18 * * *", "Evening brief", null, true)

            assertEquals(null, vm.uiState.value.allTriggers)
            vm.loadAllTriggers()
            advanceUntilIdle()
            assertEquals(
                setOf("Morning summary", "Evening brief"),
                vm.uiState.value.allTriggers
                    .orEmpty()
                    .map { it.prompt }
                    .toSet(),
            )
            assertFalse(vm.uiState.value.allTriggersLoading)

            val evening =
                vm.uiState.value.allTriggers
                    .orEmpty()
                    .first { it.prompt == "Evening brief" }
            vm.toggleListedTrigger(evening)
            advanceUntilIdle()
            assertFalse(
                vm.uiState.value.allTriggers
                    .orEmpty()
                    .first { it.id == evening.id }
                    .enabled,
            )
            assertFalse(vm.uiState.value.triggerBusy)

            assertTrue(vm.startTemplate("Every morning, summarize progress"))
            advanceUntilIdle()
            assertEquals("dua-ai", vm.uiState.value.scheduleAgentId)
            assertEquals("Every morning, summarize progress", vm.uiState.value.scheduleDraft)
            assertEquals(null, vm.uiState.value.automationsAgentId)

            vm.clearScheduleDraft()
            advanceUntilIdle()
            assertEquals(null, vm.uiState.value.scheduleDraft)
            assertEquals(
                2,
                vm.uiState.value.allTriggers
                    .orEmpty()
                    .size,
            )
        }

    @Test
    fun `a channel's schedule is Dua AI's with the channel's conversation, and another opening clears the channel`() =
        runTest(dispatcher) {
            val channelId = "11111111-2222-3333-4444-555555555555"
            val repo =
                AgentsRepository(
                    dataSource =
                        InMemoryAgentsDataSource(
                            listOf(
                                AgentItem(id = "a1", name = "Researcher"),
                                AgentItem(id = "dua-ai", name = "Dua AI", isOfficial = true),
                            ),
                        ),
                )
            val vm = remember { AgentsViewModel(initialAgents = repo) }
            vm.retry()
            advanceUntilIdle()

            vm.openScheduleForChannel(channelId, "Email checker")
            advanceUntilIdle()
            assertEquals(ScheduleChannel(channelId, "Email checker"), vm.uiState.value.scheduleChannel)
            assertEquals("dua-ai", vm.uiState.value.scheduleAgentId)

            vm.saveTrigger(null, "0 8 * * *", "Check important mails", true)
            advanceUntilIdle()
            val saved =
                vm.uiState.value.allTriggers
                    .orEmpty()
                    .single()
            assertEquals("dua-ai", saved.agentId)
            assertEquals(channelId, saved.conversationId)
            assertEquals(channelId, repo.fetchTriggers("dua-ai").single().conversationId)

            vm.openSchedule("a1")
            assertEquals(null, vm.uiState.value.scheduleChannel)
            vm.saveTrigger(null, "0 9 * * *", "Research digest", true)
            advanceUntilIdle()
            val plain = repo.fetchTriggers("a1").single()
            assertEquals(null, plain.conversationId)
        }

    @Test
    fun `loadAllTriggers fetches agent triggers in bounded parallel batches preserving agent order`() =
        runTest(dispatcher) {
            val agentIds = listOf("a1", "a2", "a3", "a4", "a5", "a6", "a7", "dua-ai")
            val delaysMs =
                mapOf(
                    "a1" to 120L,
                    "a2" to 80L,
                    "a3" to 100L,
                    "a4" to 100L,
                    "a5" to 100L,
                    "a6" to 100L,
                    "a7" to 100L,
                    "dua-ai" to 100L,
                )
            val delegate =
                InMemoryAgentsDataSource(
                    agentIds.map { id -> AgentItem(id = id, name = "Agent $id", isOfficial = id == "dua-ai") },
                )
            var inFlight = 0
            var peakInFlight = 0
            val source =
                object : AgentsDataSource by delegate {
                    override suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem> {
                        inFlight += 1
                        if (inFlight > peakInFlight) peakInFlight = inFlight
                        try {
                            delay(delaysMs.getValue(agentId))
                            return delegate.fetchTriggers(agentId)
                        } finally {
                            inFlight -= 1
                        }
                    }
                }
            val repo = AgentsRepository(dataSource = source)
            val vm = remember { AgentsViewModel(initialAgents = repo) }
            vm.retry()
            advanceUntilIdle()
            agentIds.forEach { id ->
                repo.addTrigger(id, "schedule", "0 8 * * *", "Prompt for $id", null, true)
            }

            val startMs = currentTime
            vm.loadAllTriggers()
            advanceUntilIdle()
            val elapsedMs = currentTime - startMs

            assertEquals(4, peakInFlight)
            assertEquals(220L, elapsedMs)
            assertTrue(elapsedMs < delaysMs.values.sum())
            assertFalse(vm.uiState.value.allTriggersLoading)
            assertEquals(null, vm.uiState.value.allTriggersError)
            assertEquals(
                agentIds,
                vm.uiState.value.allTriggers
                    .orEmpty()
                    .map { it.agentId },
            )
        }

    @Test
    fun `loadAllTriggers cancels sibling fetches and sets error when one agent fetch fails`() =
        runTest(dispatcher) {
            val agentIds = listOf("a1", "a2", "a3", "a4", "a5", "dua-ai")
            val delegate =
                InMemoryAgentsDataSource(
                    agentIds.map { id -> AgentItem(id = id, name = "Agent $id", isOfficial = id == "dua-ai") },
                )
            val cancelledAgents = mutableListOf<String>()
            val source =
                object : AgentsDataSource by delegate {
                    override suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem> {
                        try {
                            if (agentId == "a2") {
                                delay(50L)
                                throw ApiError(status = 500, retryable = true, userMessage = "Trigger fetch failed")
                            }
                            delay(500L)
                            return delegate.fetchTriggers(agentId)
                        } catch (e: CancellationException) {
                            cancelledAgents += agentId
                            throw e
                        }
                    }
                }
            val repo = AgentsRepository(dataSource = source)
            val vm = remember { AgentsViewModel(initialAgents = repo) }
            vm.retry()
            advanceUntilIdle()

            val startMs = currentTime
            vm.loadAllTriggers()
            advanceUntilIdle()
            val elapsedMs = currentTime - startMs

            assertEquals(50L, elapsedMs)
            assertFalse(vm.uiState.value.allTriggersLoading)
            assertEquals(null, vm.uiState.value.allTriggers)
            assertEquals(UiText.DynamicString("Trigger fetch failed"), vm.uiState.value.allTriggersError)
            assertTrue(cancelledAgents.containsAll(listOf("a1", "a3", "a4")))
        }

    /** A request on the network cannot be called back: it may fail after the newer one has answered. */
    @Test
    fun `a dropped agents request that fails late does not touch the newer answer`() =
        runTest(dispatcher) {
            val writer = AgentCatalogItem(slug = "writer")
            val coder = AgentCatalogItem(slug = "coder")
            val source =
                object : AgentsDataSource by InMemoryAgentsDataSource(listOf(AgentItem(id = "a1", name = "A1"))) {
                    var held: CompletableDeferred<Unit>? = null

                    private suspend fun hold() {
                        held?.let { withContext(NonCancellable) { it.await() } }
                    }

                    override suspend fun fetchCatalog(
                        query: String,
                        category: String?,
                        limit: Int,
                        offset: Int,
                    ): AgentCatalogPage {
                        hold()
                        return AgentCatalogPage(agents = listOf(writer, coder), total = 2)
                    }

                    override suspend fun fetchCatalogAgent(slug: String): AgentCatalogItem {
                        hold()
                        return AgentCatalogItem(slug = slug, systemPrompt = "You are $slug.")
                    }

                    override suspend fun fetchTeamTemplates(): List<TeamTemplate> {
                        hold()
                        return listOf(TeamTemplate(slug = "launch"))
                    }

                    override suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem> {
                        hold()
                        return emptyList()
                    }
                }
            val vm = remember { AgentsViewModel(initialAgents = AgentsRepository(dataSource = source)) }
            vm.retry()
            advanceUntilIdle()

            // Starts [first], drops it for [second], lets that one answer, and only then fails [first].
            fun dropThenFail(
                first: () -> Unit,
                second: () -> Unit,
            ) {
                val old = CompletableDeferred<Unit>()
                source.held = old
                first()
                advanceUntilIdle()
                source.held = null
                second()
                advanceUntilIdle()
                old.completeExceptionally(ApiError(status = 503, retryable = true, userMessage = "Too late."))
                advanceUntilIdle()
            }

            dropThenFail(vm::loadReadyMade, vm::loadReadyMade)
            assertEquals(
                listOf("writer", "coder"),
                vm.uiState.value.readyMade.items
                    ?.map { it.slug },
            )
            assertEquals(null, vm.uiState.value.readyMade.error)

            dropThenFail({ vm.openReadyMadeDetail(writer) }, { vm.openReadyMadeDetail(coder) })
            assertEquals(
                "You are coder.",
                vm.uiState.value.readyMade.detail
                    ?.instructions,
            )
            assertEquals(
                null,
                vm.uiState.value.readyMade.detail
                    ?.error,
            )

            dropThenFail(vm::loadTeams, vm::loadTeams)
            assertEquals(
                listOf("launch"),
                vm.uiState.value.teams.templates
                    ?.map { it.slug },
            )
            assertEquals(null, vm.uiState.value.teams.error)

            dropThenFail(vm::loadAllTriggers, vm::loadAllTriggers)
            assertEquals(emptyList<AgentTriggerItem>(), vm.uiState.value.allTriggers)
            assertEquals(null, vm.uiState.value.allTriggersError)
        }

    // ------------------------------------------------------------------ Memory

    @Test
    fun `memory search and category filter, add and delete-undo`() =
        runTest(dispatcher) {
            val repo =
                MemoryRepository(
                    seed =
                        listOf(
                            MemoryItem(
                                id = "m1",
                                title = "Dark mode",
                                summary = "Prefers dark",
                                timestamp = "1",
                                category = "Preference",
                            ),
                            MemoryItem(
                                id = "m2",
                                title = "Q3 budget",
                                summary = "Finance note",
                                timestamp = "2",
                                category = "Finance",
                            ),
                        ),
                    loadDelayMs = 0,
                )
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            assertEquals(2, vm.uiState.value.memories.size)
            vm.setQuery("budget")
            assertEquals(
                listOf("Q3 budget"),
                vm.uiState.value.visibleMemories
                    .map { it.title },
            )
            vm.setQuery("")
            vm.setCategory(MemoryCategory.Preference)
            assertEquals(
                listOf("Dark mode"),
                vm.uiState.value.visibleMemories
                    .map { it.title },
            )
            vm.setCategory(MemoryCategory.All)

            vm.add(MemoryItem(id = "m3", title = "New fact", summary = "Added", timestamp = "3", category = "Note"))
            advanceUntilIdle()
            assertEquals(3, vm.uiState.value.memories.size)

            val toDelete =
                vm.uiState.value.memories
                    .first { it.id == "m3" }
            vm.delete(toDelete, deletedMessage = "Memory deleted", undoFailedMessage = "undo failed")
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.memories.size)
            assertEquals(MemoryUiEvent.Deleted("Memory deleted"), vm.events.first())

            vm.undoDelete()
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.memories
                    .any { it.title == "New fact" },
            )

            val loadsBefore = repo.loadCount
            vm.refresh()
            advanceUntilIdle()
            assertTrue(repo.loadCount > loadsBefore)
            assertTrue(vm.uiState.value.loadState is MemoryLoadState.Loaded)
        }

    // ------------------------------------------------------------------ Artifacts

    @Test
    fun `artifacts search and view mode, delete-undo, refresh`() =
        runTest(dispatcher) {
            val repo =
                ArtifactsRepository(
                    seed =
                        listOf(
                            ArtifactItem(
                                id = "x1",
                                title = "Brand hero",
                                type = "Image",
                                timestamp = "1",
                                sizeBytes = 10,
                            ),
                            ArtifactItem(
                                id = "x2",
                                title = "Meeting notes",
                                type = "Document",
                                timestamp = "2",
                                sizeBytes = 20,
                            ),
                        ),
                    loadDelayMs = 0,
                )
            val vm = remember { ArtifactsViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            assertEquals(2, vm.uiState.value.artifacts.size)
            vm.setQuery("hero")
            assertEquals(
                listOf("Brand hero"),
                vm.uiState.value.visibleArtifacts
                    .map { it.title },
            )
            vm.setQuery("")
            vm.setFilter(ArtifactFilter.Document)
            assertEquals(
                listOf("Meeting notes"),
                vm.uiState.value.visibleArtifacts
                    .map { it.title },
            )
            vm.setFilter(ArtifactFilter.All)
            vm.setViewMode(ArtifactViewMode.Grid)
            assertEquals(ArtifactViewMode.Grid, vm.uiState.value.viewMode)

            val toDelete =
                vm.uiState.value.artifacts
                    .first { it.id == "x2" }
            vm.delete(toDelete, "Artifact deleted", "undo failed")
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.artifacts.size)
            assertEquals(ArtifactsUiEvent.Deleted("Artifact deleted"), vm.events.first())
            vm.undoDelete()
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.artifacts.size)

            val loadsBefore = repo.loadCount
            vm.refresh()
            advanceUntilIdle()
            assertTrue(repo.loadCount > loadsBefore)
            assertTrue(vm.uiState.value.loadState is ArtifactsLoadState.Loaded)
        }

    @Test
    fun `a saved Agent Teams tab falls back to Agents while the tab is hidden`() {
        DuaFeatures.resetForTests()
        DuaFeatures.setAgentTeamsTabForTests(false)
        val hidden = remember { AgentsViewModel(savedState = SavedStateHandle(mapOf("agents_tab" to "Teams"))) }
        assertEquals(AgentsTab.Agents, hidden.uiState.value.selectedTab)
        val automations =
            remember { AgentsViewModel(savedState = SavedStateHandle(mapOf("agents_tab" to "Automations"))) }
        assertEquals(AgentsTab.Automations, automations.uiState.value.selectedTab)

        DuaFeatures.showAllForTests()
        val shown = remember { AgentsViewModel(savedState = SavedStateHandle(mapOf("agents_tab" to "Teams"))) }
        assertEquals(AgentsTab.Teams, shown.uiState.value.selectedTab)
    }
}
