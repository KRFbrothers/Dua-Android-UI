package ai.duagenai.design.screens

import androidx.core.view.WindowInsetsCompat
import androidx.core.view.ViewCompat
import androidx.core.graphics.Insets
import android.view.ViewGroup
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.DuaFeatures
import ai.duagenai.design.data.AgentCatalogItem
import ai.duagenai.design.data.AgentCatalogPage
import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.AgentsDataSource
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ApiError
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.performTextReplacement
import kotlinx.coroutines.awaitCancellation
import ai.duagenai.design.data.CircleProfile
import ai.duagenai.design.data.CreatedTeam
import ai.duagenai.design.data.InMemoryAgentsDataSource
import ai.duagenai.design.data.TeamCreateRequest
import ai.duagenai.design.data.TeamTemplate
import ai.duagenai.design.data.TeamTemplateAgent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The agent catalog screen against an in-memory catalog: list, filter, preview and Chat. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AgentCatalogUiTest {

    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private class FakeCatalogSource(
        private val inner: InMemoryAgentsDataSource = InMemoryAgentsDataSource(),
        installedSlugs: Set<String> = emptySet(),
    ) : AgentsDataSource by inner {
        val catalog = listOf(
            AgentCatalogItem("budget-coach", "Budget Coach", "Builds a monthly budget", "finance", "auto", "1.0.0", installed = "budget-coach" in installedSlugs),
            AgentCatalogItem("code-reviewer", "Code Reviewer", "Reviews a diff for bugs", "engineering", "reasoning", "1.0.0", installed = "code-reviewer" in installedSlugs),
        )
        val installs = mutableListOf<String>()
        val categories = mutableListOf<String?>()

        override suspend fun fetchCatalog(query: String, category: String?, limit: Int, offset: Int): AgentCatalogPage {
            categories += category
            val rows = catalog.filter {
                (query.isBlank() || it.name.contains(query, ignoreCase = true)) &&
                    (category == null || category == "all" || it.category == category)
            }
            return AgentCatalogPage(rows.drop(offset).take(limit), total = rows.size, limit = limit, offset = offset)
        }

        override suspend fun fetchCatalogAgent(slug: String): AgentCatalogItem =
            catalog.first { it.slug == slug }.copy(systemPrompt = "You are $slug. Be precise.")

        val templates = listOf(
            TeamTemplate(
                slug = "launch-crew",
                name = "Launch crew",
                description = "Plan and ship a launch",
                category = "marketing",
                tags = emptyList(),
                agents = listOf(TeamTemplateAgent("copy-writer", "Copy Writer"), TeamTemplateAgent("budget-coach", "Budget Coach")),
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
            return CreatedTeam("team-1", request.title.orEmpty(), listOf("copy-writer", "budget-coach"), request.memberIds)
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
    fun `lists catalog agents and Chat installs then opens the thread`() {
        val source = FakeCatalogSource()
        val opened = mutableListOf<Pair<String, String>>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentCatalogScreen(
                    repository = AgentsRepository(source),
                    onBack = {},
                    onOpenChat = { id, title -> opened += id to title },
                )
            }
        }
        compose.onNodeWithText("Agent catalog").assertExists()
        waitForTag("agent_catalog_card_budget-coach")
        compose.onNodeWithText("Code Reviewer").assertExists()

        compose.onNodeWithContentDescription("Chat with Budget Coach").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { opened.isNotEmpty() }
        assertEquals(listOf("budget-coach"), source.installs)
        assertEquals("budget-coach" to "Budget Coach", opened.single())
    }

    @Test
    fun `an installed agent opens without installing again`() {
        val source = FakeCatalogSource(installedSlugs = setOf("code-reviewer"))
        val opened = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                AgentCatalogScreen(
                    repository = AgentsRepository(source),
                    onBack = {},
                    onOpenChat = { id, _ -> opened += id },
                )
            }
        }
        waitForTag("agent_catalog_card_code-reviewer")
        compose.onNodeWithContentDescription("Chat with Code Reviewer").performClick()
        compose.waitForIdle()
        assertEquals(listOf("code-reviewer"), opened)
        assertTrue(source.installs.isEmpty())
    }

    @Test
    fun `category chip filters and the details sheet shows the prompt`() {
        val source = FakeCatalogSource()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentCatalogScreen(repository = AgentsRepository(source), onBack = {}, onOpenChat = { _, _ -> })
            }
        }
        waitForTag("agent_catalog_card_budget-coach")
        compose.onNodeWithTag("agent_category_engineering").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("agent_catalog_card_budget-coach")).fetchSemanticsNodes().isEmpty()
        }
        assertEquals("engineering", source.categories.last())
        compose.onNodeWithTag("agent_catalog_card_code-reviewer").assertExists()

        compose.onNodeWithContentDescription("Details for Code Reviewer").performClick()
        waitForTag("agent_catalog_details_prompt")
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("You are code-reviewer. Be precise.")).fetchSemanticsNodes().isNotEmpty()
        }
        // The card and the sheet both offer Chat.
        compose.onAllNodesWithContentDescription("Chat with Code Reviewer").onFirst().assertExists()
    }

    @Test
    fun `Teams view creates a team with a friend and opens it`() {
        val source = FakeCatalogSource()
        val opened = mutableListOf<Pair<String, String>>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentCatalogScreen(
                    repository = AgentsRepository(source),
                    onBack = {},
                    onOpenChat = { id, title -> opened += id to title },
                    loadCircle = {
                        listOf(
                            CircleProfile("me", "Me", "", "owner"),
                            CircleProfile("u-asha", "Asha", "", "member"),
                        )
                    },
                    loadAccountId = { "me" },
                )
            }
        }
        compose.onNodeWithTag("agent_catalog_view_teams").performClick()
        waitForTag("team_template_card_launch-crew")
        // The approved Penpot card shows the agents as an avatar stack; their
        // names are in the stack's TalkBack description, not as visible text.
        compose.onNodeWithContentDescription("Copy Writer", substring = true).assertExists()
        // A template whose agent left the catalog says so.
        compose.onNodeWithText("An agent of this team is no longer in the catalog.").assertExists()

        compose.onNodeWithContentDescription("Create team Launch crew").performClick()
        waitForTag("team_create_pane")
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasContentDescription("Add Asha")).fetchSemanticsNodes().isNotEmpty()
        }
        // The creator is never offered as their own friend.
        assertTrue(compose.onAllNodes(hasContentDescription("Add Me")).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithContentDescription("Add Asha").performClick()
        compose.onNodeWithTag("team_create_submit").performClick()

        compose.waitUntil(timeoutMillis = 5_000) { opened.isNotEmpty() }
        assertEquals("team-1" to "Launch crew", opened.single())
        val sent = source.teamRequests.single()
        assertEquals("launch-crew", sent.templateSlug)
        assertEquals("Launch crew", sent.title)
        assertEquals(listOf("u-asha"), sent.memberIds)
    }

    @Test
    fun `team create request needs a name, at most 19 friends and every agent`() {
        val source = FakeCatalogSource()
        val launch = source.templates[0]
        assertEquals(
            TeamCreateRequest(templateSlug = "launch-crew", title = "Big launch", memberIds = listOf("a")),
            teamCreateRequest(launch, "  Big   launch ", listOf("a")),
        )
        assertNull(teamCreateRequest(launch, "   ", emptyList()))
        assertNull(teamCreateRequest(launch, "x".repeat(101), emptyList()))
        assertNull(teamCreateRequest(launch, "Team", (1..20).map { "u$it" }))
        assertEquals(19, teamCreateRequest(launch, "Team", (1..19).map { "u$it" })?.memberIds?.size)
        assertNull(teamCreateRequest(source.templates[1], "Team", emptyList()))
    }

    @Test
    fun `with the Teams flag off the Teams chip hides and the Agents list stays`() {
        DuaFeatures.resetForTests()
        DuaFeatures.setAgentTeamsTabForTests(false)
        val source = FakeCatalogSource()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentCatalogScreen(repository = AgentsRepository(source), onBack = {}, onOpenChat = { _, _ -> })
            }
        }
        waitForTag("agent_catalog_card_budget-coach")
        compose.onNodeWithTag("agent_catalog_view_agents").assertExists()
        assertTrue(compose.onAllNodes(hasTestTag("agent_catalog_view_teams")).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("agent_catalog_card_code-reviewer").assertExists()
    }

    @Test
    fun `the catalog header sits below the status bar`() {
        val source = FakeCatalogSource()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentCatalogScreen(repository = AgentsRepository(source), onBack = {}, onOpenChat = { _, _ -> })
            }
        }
        val statusBarPx = 96
        val content = compose.activity.findViewById<ViewGroup>(android.R.id.content)
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusBarPx, 0, 0))
            .build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(content.getChildAt(0), insets) }
        compose.waitForIdle()
        val backTop = compose.onNodeWithContentDescription("Back").fetchSemanticsNode().boundsInRoot.top
        assertTrue("the back button (top $backTop px) must sit below the $statusBarPx px status bar", backTop >= statusBarPx)
    }

    /** A catalog that never answers ([hang]) or always fails. */
    private class BrokenCatalogSource(
        private val hang: Boolean,
        private val inner: InMemoryAgentsDataSource = InMemoryAgentsDataSource(),
    ) : AgentsDataSource by inner {
        override suspend fun fetchCatalog(query: String, category: String?, limit: Int, offset: Int): AgentCatalogPage {
            if (hang) awaitCancellation()
            throw ApiError(status = 500, retryable = true, userMessage = "Catalog down")
        }
    }

    @Test
    fun `a team template card shows its category in small capitals above the name`() {
        val source = FakeCatalogSource()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                TeamTemplatesList(repository = AgentsRepository(source), onCreate = {})
            }
        }
        waitForTag("team_template_card_launch-crew")
        val category = compose.onNodeWithTag("team_template_category_launch-crew", useUnmergedTree = true)
        category.assertTextEquals("MARKETING")
        val name = compose.onNodeWithText("Launch crew", useUnmergedTree = true)
        assertTrue(category.getBoundsInRoot().bottom <= name.getBoundsInRoot().top)
        // A template without a category shows no label.
        assertTrue(compose.onAllNodes(hasTestTag("team_template_category_broken-team"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `ready-made agents list the catalog agents not installed, under the user's own agents`() {
        val source = FakeCatalogSource(installedSlugs = setOf("budget-coach"))
        var seeAll = 0
        val opened = mutableListOf<Pair<String, String>>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(
                    agents = listOf(AgentItem(id = "mine", name = "My Writer")),
                    onBrowseCatalog = { seeAll++ },
                    catalogRepository = AgentsRepository(source),
                    onOpenChat = { id, title -> opened += id to title },
                )
            }
        }
        waitForTag("agents_ready_made_code-reviewer")
        compose.onNodeWithText("Ready-made agents").assertExists()
        assertTrue(compose.onAllNodes(hasTestTag("agents_ready_made_budget-coach")).fetchSemanticsNodes().isEmpty())
        // The section replaces the old box, and a catalog agent has no Personal badge.
        assertTrue(compose.onAllNodes(hasTestTag("agents_browse_catalog")).fetchSemanticsNodes().isEmpty())
        // Only "My Writer" carries a badge here (showAllForTests turns the badge flag on).
        assertEquals(1, compose.onAllNodes(hasTestTag("agent_kind_personal")).fetchSemanticsNodes().size)
        assertTrue(
            compose.onNodeWithText("My Writer").getBoundsInRoot().top <
                compose.onNodeWithTag("agents_ready_made").getBoundsInRoot().top,
        )

        compose.onNodeWithTag("agents_ready_made_see_all").performClick()
        assertEquals(1, seeAll)

        compose.onNodeWithContentDescription("Chat with Code Reviewer").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { opened.isNotEmpty() }
        assertEquals(listOf("code-reviewer" to "Code Reviewer"), opened)
        assertEquals(listOf("code-reviewer"), source.installs)
        // Installed now, so it leaves the section.
        waitForTag("agents_ready_made_empty")
        assertTrue(compose.onAllNodes(hasTestTag("agents_ready_made_code-reviewer")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `the inline search query filters the ready-made agents`() {
        val source = FakeCatalogSource()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(
                    agents = emptyList(),
                    onBrowseCatalog = {},
                    catalogRepository = AgentsRepository(source),
                )
            }
        }
        waitForTag("agents_ready_made_budget-coach")
        waitForTag("agents_ready_made_code-reviewer")
        compose.onNodeWithTag("agents_inline_search").performTextReplacement("code")
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("agents_ready_made_budget-coach")).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("agents_ready_made_code-reviewer").assertExists()
    }

    @Test
    fun `the ready-made section shows a loading row while the catalog loads`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(
                    agents = listOf(AgentItem(id = "mine", name = "My Writer")),
                    onBrowseCatalog = {},
                    catalogRepository = AgentsRepository(BrokenCatalogSource(hang = true)),
                )
            }
        }
        waitForTag("agent_catalog_loading")
        compose.onNodeWithTag("agents_ready_made").assertExists()
        assertTrue(compose.onAllNodes(hasTestTag("agents_ready_made_empty")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `the ready-made section shows the error row with Retry when the catalog fails`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(
                    agents = listOf(AgentItem(id = "mine", name = "My Writer")),
                    onBrowseCatalog = {},
                    catalogRepository = AgentsRepository(BrokenCatalogSource(hang = false)),
                )
            }
        }
        waitForTag("agent_catalog_error")
        compose.onNodeWithText("Catalog down").assertExists()
        compose.onNodeWithText("My Writer").assertExists()
    }

    @Test
    fun `with the inline catalog flag off the Browse ready-made agents box comes back`() {
        DuaFeatures.setAgentsCatalogInlineForTests(false)
        val source = FakeCatalogSource()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentsScreen(
                    agents = listOf(AgentItem(id = "mine", name = "My Writer")),
                    onBrowseCatalog = {},
                    catalogRepository = AgentsRepository(source),
                )
            }
        }
        compose.onNodeWithTag("agents_browse_catalog").assertExists()
        assertTrue(compose.onAllNodes(hasTestTag("agents_ready_made")).fetchSemanticsNodes().isEmpty())
    }
}
