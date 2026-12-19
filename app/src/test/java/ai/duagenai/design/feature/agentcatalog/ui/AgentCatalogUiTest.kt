package ai.duagenai.design.feature.agentcatalog.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.model.AgentCatalogItem
import ai.duagenai.design.core.model.AgentCatalogPage
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.data.AgentsDataSource
import ai.duagenai.design.core.data.AgentsRepository
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import ai.duagenai.design.core.model.CreatedTeam
import ai.duagenai.design.core.data.InMemoryAgentsDataSource
import ai.duagenai.design.core.model.TeamCreateRequest
import ai.duagenai.design.core.model.TeamTemplate
import ai.duagenai.design.core.model.TeamTemplateAgent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Agent Teams templates against an in-memory source. The ready-made agent catalog screen was
 * removed (owner, 19 Dec 2026, Dua-Duet audit), so its tests went with it.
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
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentTeamsPane(
                    repository = AgentsRepository(source),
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

}
