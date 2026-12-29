package ai.duagenai.design.feature.agentcatalog.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.AgentsDataSource
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.InMemoryAgentsDataSource
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.AgentCatalogItem
import ai.duagenai.design.core.model.AgentCatalogPage
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.CreatedTeam
import ai.duagenai.design.core.model.TeamCreateRequest
import ai.duagenai.design.core.model.TeamTemplate
import ai.duagenai.design.core.model.TeamTemplateAgent
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.AgentTeamsState
import ai.duagenai.design.feature.agents.ui.AgentsRoute
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Agent Teams templates and the Agents tab's Ready-made list (owner decision 23 Dec 2026)
 * against an in-memory source.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AgentCatalogUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun resetFeaturesBeforeTest() {
        DuaFeatures.resetForTests()
    }

    @After
    fun resetFeaturesAfterTest() {
        DuaFeatures.resetForTests()
    }

    private class FakeCatalogSource(
        private val inner: InMemoryAgentsDataSource = InMemoryAgentsDataSource(),
        installedSlugs: Set<String> = emptySet(),
    ) : AgentsDataSource by inner {
        val catalog =
            listOf(
                AgentCatalogItem(
                    "budget-coach",
                    "Budget Coach",
                    "Builds a monthly budget",
                    "finance",
                    "auto",
                    "1.0.0",
                    installed = "budget-coach" in installedSlugs,
                ),
                AgentCatalogItem(
                    "code-reviewer",
                    "Code Reviewer",
                    "Reviews a diff for bugs",
                    "engineering",
                    "reasoning",
                    "1.0.0",
                    installed = "code-reviewer" in installedSlugs,
                ),
            )
        val installs = mutableListOf<String>()
        val categories = mutableListOf<String?>()

        override suspend fun fetchCatalog(
            query: String,
            category: String?,
            limit: Int,
            offset: Int,
        ): AgentCatalogPage {
            categories += category
            val rows =
                catalog.filter {
                    (query.isBlank() || it.name.contains(query, ignoreCase = true)) &&
                        (category == null || category == "all" || it.category == category)
                }
            return AgentCatalogPage(rows.drop(offset).take(limit), total = rows.size, limit = limit, offset = offset)
        }

        override suspend fun fetchCatalogAgent(slug: String): AgentCatalogItem =
            catalog.first { it.slug == slug }.copy(systemPrompt = "You are $slug. Be precise.")

        val templates =
            listOf(
                TeamTemplate(
                    slug = "launch-crew",
                    name = "Launch crew",
                    description = "Plan and ship a launch",
                    category = "marketing",
                    tags = emptyList(),
                    agents =
                        listOf(
                            TeamTemplateAgent("copy-writer", "Copy Writer"),
                            TeamTemplateAgent("budget-coach", "Budget Coach"),
                        ),
                ),
                TeamTemplate(
                    slug = "broken-team",
                    name = "Broken team",
                    description = "",
                    category = "",
                    tags = emptyList(),
                    agents = listOf(TeamTemplateAgent("gone", "Gone", available = false)),
                ),
            )
        val teamRequests = mutableListOf<TeamCreateRequest>()

        override suspend fun fetchTeamTemplates(): List<TeamTemplate> = templates

        override suspend fun createTeam(request: TeamCreateRequest): CreatedTeam {
            teamRequests += request
            return CreatedTeam("team-1", request.title.orEmpty(), listOf("copy-writer", "budget-coach"))
        }

        override suspend fun installAgent(slug: String): AgentItem {
            installs += slug
            val entry = catalog.first { it.slug == slug }
            return inner.add(AgentItem(id = slug, name = entry.name, description = entry.description))
        }
    }

    private fun waitForTag(tag: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `Teams pane creates a team and opens it`() {
        val source = FakeCatalogSource()
        val opened = mutableListOf<Pair<String, String>>()
        val vm = AgentsViewModel(initialAgents = AgentsRepository(source))
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentTeamsPane(
                    viewModel = vm,
                    query = "",
                    onOpenChat = { id, title -> opened += id to title },
                )
            }
        }
        waitForTag("team_template_card_launch-crew")
        // The approved Penpot card shows the agents as an avatar stack; their
        // names are in the stack's TalkBack description, not as visible text.
        compose.onNodeWithContentDescription("Copy Writer", substring = true).assertExists()
        // A template whose agent left the catalog says so.
        compose.onNodeWithText("An agent of this team is no longer in the catalog.").assertExists()

        compose.onNodeWithContentDescription("Create team Launch crew").performClick()
        waitForTag("team_create_pane")
        compose.onNodeWithTag("team_create_submit").performClick()

        compose.waitUntil(timeoutMillis = 5_000) { opened.isNotEmpty() }
        assertEquals("team-1" to "Launch crew", opened.single())
        val sent = source.teamRequests.single()
        assertEquals("launch-crew", sent.templateSlug)
        assertEquals("Launch crew", sent.title)
    }

    /** The work belongs to the view model: Back does not cut it off, and does not open the chat. */
    @Test
    fun `a team is still made after Create is closed and its chat does not jump open`() {
        val gate = CompletableDeferred<Unit>()
        val source = FakeCatalogSource()
        val slow =
            object : AgentsDataSource by source {
                override suspend fun createTeam(request: TeamCreateRequest): CreatedTeam {
                    gate.await()
                    return source.createTeam(request)
                }
            }
        val opened = mutableListOf<String>()
        val vm = AgentsViewModel(initialAgents = AgentsRepository(slow))
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentTeamsPane(viewModel = vm, query = "", onOpenChat = { id, _ -> opened += id })
            }
        }
        waitForTag("team_template_card_launch-crew")
        compose.onNodeWithContentDescription("Create team Launch crew").performClick()
        waitForTag("team_create_pane")
        compose.onNodeWithTag("team_create_submit").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { vm.uiState.value.teams.creating }
        compose.onNodeWithTag("team_create_submit").assertIsNotEnabled()

        compose.onNodeWithContentDescription("Back to teams").performClick()
        compose.waitForIdle()
        gate.complete(Unit)
        compose.waitUntil(timeoutMillis = 5_000) { !vm.uiState.value.teams.creating }
        assertEquals(1, source.teamRequests.size)
        compose.waitForIdle()
        assertNull(vm.uiState.value.teams.created)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun `a failed Create says why and stays open`() {
        val source =
            object : AgentsDataSource by FakeCatalogSource() {
                override suspend fun createTeam(request: TeamCreateRequest): CreatedTeam =
                    throw ApiError(status = 503, retryable = true, userMessage = "Teams are busy.")
            }
        val vm = AgentsViewModel(initialAgents = AgentsRepository(source))
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentTeamsPane(viewModel = vm, query = "", onOpenChat = { _, _ -> })
            }
        }
        waitForTag("team_template_card_launch-crew")
        compose.onNodeWithContentDescription("Create team Launch crew").performClick()
        waitForTag("team_create_pane")
        compose.onNodeWithTag("team_create_submit").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Teams are busy.")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("team_create_pane").assertExists()
    }

    @Test
    fun `team create request needs a name and every template agent`() {
        val source = FakeCatalogSource()
        val launch = source.templates[0]
        assertEquals(
            TeamCreateRequest(templateSlug = "launch-crew", title = "Big launch"),
            teamCreateRequest(launch, "  Big   launch "),
        )
        assertNull(teamCreateRequest(launch, "   "))
        assertNull(teamCreateRequest(launch, "x".repeat(101)))
        assertNull(teamCreateRequest(source.templates[1], "Team"))
    }

    @Test
    fun `a team template card shows its category in small capitals above the name`() {
        val source = FakeCatalogSource()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                TeamTemplatesList(state = AgentTeamsState(templates = source.templates), onCreate = {})
            }
        }
        waitForTag("team_template_card_launch-crew")
        val category = compose.onNodeWithTag("team_template_category_launch-crew", useUnmergedTree = true)
        category.assertTextEquals("MARKETING")
        val name = compose.onNodeWithText("Launch crew", useUnmergedTree = true)
        assertTrue(category.getBoundsInRoot().bottom <= name.getBoundsInRoot().top)
        // A template without a category shows no label.
        assertTrue(
            compose
                .onAllNodes(hasTestTag("team_template_category_broken-team"), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isEmpty(),
        )
    }

    // ---- Ready-made list of the Agents tab (owner decision 23 Dec 2026)

    private val opened = mutableListOf<Pair<String, String>>()

    private fun showAgents(source: AgentsDataSource): AgentsViewModel {
        val repo = AgentsRepository(source)
        val vm = AgentsViewModel(initialAgents = repo)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsRoute(viewModel = vm, onOpenReadyMadeChat = { id, name -> opened += id to name })
            }
        }
        vm.retry()
        return vm
    }

    @Test
    fun `Ready-made adds an agent once and then opens its chat`() {
        val source = FakeCatalogSource()
        val vm = showAgents(source)
        compose.onNodeWithTag("agents_pill_mine").assertIsSelected()
        compose.onNodeWithTag("agents_pill_ready_made").performClick()
        waitForTag("ready_made_card_budget-coach")
        compose.onNodeWithTag("agents_inline_filter").assertDoesNotExist()

        compose.onNodeWithContentDescription("Add Budget Coach to My agents").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            vm.uiState.value.readyMade.items
                .orEmpty()
                .any { it.installed }
        }
        assertTrue(
            vm.uiState.value.agents
                .any { it.id == "budget-coach" },
        )

        // A second add must not reach the server: it would overwrite the owner's edits.
        vm.addReadyMade(source.catalog.first { it.slug == "budget-coach" })
        compose.waitForIdle()
        assertEquals(listOf("budget-coach"), source.installs)

        compose.onNodeWithContentDescription("Chat with Budget Coach").performClick()
        assertEquals(listOf("budget-coach" to "Budget Coach"), opened)
        assertEquals(listOf("budget-coach"), source.installs)
    }

    @Test
    fun `an agent that is already in My agents only offers Chat`() {
        // The server's flag says no, the owner's list says yes: still no second install.
        val inner = InMemoryAgentsDataSource(listOf(AgentItem(id = "code-reviewer", name = "My reviewer")))
        val source = FakeCatalogSource(inner)
        val vm = showAgents(source)
        compose.waitUntil(timeoutMillis = 5_000) {
            vm.uiState.value.agents
                .isNotEmpty()
        }
        compose.onNodeWithTag("agents_pill_ready_made").performClick()
        waitForTag("ready_made_card_code-reviewer")
        compose.onNodeWithContentDescription("Add Code Reviewer to My agents").assertDoesNotExist()
        compose.onNodeWithContentDescription("Chat with Code Reviewer").performClick()
        // The chat opens under the owner's own name for it.
        assertEquals(listOf("code-reviewer" to "My reviewer"), opened)
        assertTrue(source.installs.isEmpty())
    }

    @Test
    fun `a card opens the details with the instructions`() {
        showAgents(FakeCatalogSource())
        compose.onNodeWithTag("agents_pill_ready_made").performClick()
        waitForTag("ready_made_card_code-reviewer")
        compose.onNodeWithTag("ready_made_card_code-reviewer").performClick()
        waitForTag("ready_made_detail")
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("You are code-reviewer. Be precise.")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("ready_made_detail_action").assertExists()
        compose.onNodeWithTag("ready_made_detail_close").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("ready_made_detail")).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun `a failed ready-made load shows the error and Retry loads it`() {
        var fail = true
        val good = FakeCatalogSource()
        val source =
            object : AgentsDataSource by good {
                override suspend fun fetchCatalog(
                    query: String,
                    category: String?,
                    limit: Int,
                    offset: Int,
                ): AgentCatalogPage {
                    if (fail) throw ApiError(status = 503, retryable = true, userMessage = "Catalog is down.")
                    return good.fetchCatalog(query, category, limit, offset)
                }
            }
        showAgents(source)
        compose.onNodeWithTag("agents_pill_ready_made").performClick()
        waitForTag("ready_made_error")
        compose.onNodeWithText("Catalog is down.").assertExists()
        fail = false
        compose.onNodeWithContentDescription("Retry loading ready-made agents").performClick()
        waitForTag("ready_made_card_budget-coach")
    }

    @Test
    fun `a failed Add shows why and keeps Add`() {
        val good = FakeCatalogSource()
        val source =
            object : AgentsDataSource by good {
                override suspend fun installAgent(slug: String): AgentItem =
                    throw ApiError(status = 503, retryable = true, userMessage = "Could not add it now.")
            }
        showAgents(source)
        compose.onNodeWithTag("agents_pill_ready_made").performClick()
        waitForTag("ready_made_card_budget-coach")
        compose.onNodeWithContentDescription("Add Budget Coach to My agents").performClick()
        // The card merges its texts into one node, so look for the words the owner reads, not a tag.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Could not add it now.")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Add Budget Coach to My agents").assertExists()
    }

    @Test
    fun `Ready-made loads page 2 on scroll and shows inline retry on page 2 failure`() {
        val all =
            List(30) { index ->
                AgentCatalogItem("catalog-$index", "Catalog Agent $index", "Description $index")
            }
        var failPage2 = true
        val offsets = mutableListOf<Int>()
        val source =
            object : AgentsDataSource by InMemoryAgentsDataSource() {
                override suspend fun fetchCatalog(
                    query: String,
                    category: String?,
                    limit: Int,
                    offset: Int,
                ): AgentCatalogPage {
                    offsets += offset
                    if (offset > 0 && failPage2) {
                        throw ApiError(status = 503, retryable = true, userMessage = "More agents unavailable.")
                    }
                    return AgentCatalogPage(
                        all.drop(offset).take(limit),
                        total = all.size,
                        limit = limit,
                        offset = offset,
                    )
                }
            }
        val vm = showAgents(source)
        compose.onNodeWithTag("agents_pill_ready_made").performClick()
        waitForTag("ready_made_card_catalog-0")
        assertEquals(listOf(0), offsets)

        // Scroll near the end of page 1 to trigger page 2, which fails while keeping page 1 loaded.
        compose.onNodeWithTag("ready_made_list").performScrollToNode(hasTestTag("ready_made_card_catalog-24"))
        waitForTag("agent_catalog_error")
        compose.onNodeWithText("More agents unavailable.").assertExists()
        assertEquals(
            25,
            vm.uiState.value.readyMade.items
                ?.size,
        )

        // Tapping Retry loads page 2 and renders its cards.
        failPage2 = false
        compose.onNodeWithText("Retry").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            vm.uiState.value.readyMade.items
                ?.size == 30
        }
        compose.onNodeWithTag("ready_made_list").performScrollToNode(hasTestTag("ready_made_card_catalog-29"))
        compose.onNodeWithTag("ready_made_card_catalog-29").assertExists()
    }

    @Test
    fun `Ready-made search loads later pages when page 1 has no matches`() {
        val all =
            List(25) { index ->
                AgentCatalogItem("common-$index", "Common Agent $index", "Standard helper")
            } +
                listOf(
                    AgentCatalogItem("rare-match", "Quantum Helper", "Finds quantum answers"),
                )
        val source =
            object : AgentsDataSource by InMemoryAgentsDataSource() {
                override suspend fun fetchCatalog(
                    query: String,
                    category: String?,
                    limit: Int,
                    offset: Int,
                ): AgentCatalogPage =
                    AgentCatalogPage(all.drop(offset).take(limit), total = all.size, limit = limit, offset = offset)
            }
        val vm = showAgents(source)
        compose.onNodeWithTag("agents_pill_ready_made").performClick()
        waitForTag("ready_made_card_common-0")

        vm.setQuery("Quantum")
        waitForTag("ready_made_card_rare-match")
        compose.onNodeWithTag("ready_made_empty").assertDoesNotExist()
    }
}
