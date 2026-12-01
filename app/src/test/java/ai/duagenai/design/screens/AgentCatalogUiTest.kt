package ai.duagenai.design.screens

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.data.AgentCatalogItem
import ai.duagenai.design.data.AgentCatalogPage
import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.AgentsDataSource
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.InMemoryAgentsDataSource
import androidx.activity.ComponentActivity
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The agent catalog screen against an in-memory catalog: list, filter, preview and Chat. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AgentCatalogUiTest {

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
}
