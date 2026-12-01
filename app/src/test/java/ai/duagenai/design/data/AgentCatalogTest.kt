package ai.duagenai.design.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Agent catalog client (`GET /api/agents/catalog`, `GET /api/agents/catalog/:slug`,
 * `POST /api/agents/install`) and the repository install that feeds the Agents tab.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AgentCatalogTest {

    private data class Call(val method: String, val url: String, val body: String?)

    private class FakeServer(private val answer: (Call) -> String) : HttpTransport {
        val calls = mutableListOf<Call>()
        override fun execute(method: String, url: String, body: String?, token: String?): String {
            val call = Call(method, url, body)
            calls += call
            return answer(call)
        }
    }

    @Before
    fun setUp() {
        ApiConfig.overrideBaseUrl = "https://api.example"
        TokenStore.clear()
    }

    @After
    fun tearDown() {
        ApiConfig.overrideBaseUrl = null
        TokenStore.clear()
    }

    private val pageJson = """
        {"agents":[
          {"slug":"code-reviewer","name":"Code Reviewer","description":"Reviews diffs","category":"engineering","mode":"reasoning","version":"1.0.0","installed":true},
          {"slug":"budget-coach","name":"Budget Coach","description":"Budgets","category":"finance","mode":"auto","version":"1.0.0","installed":false},
          {"name":"no slug, dropped"}
        ],
        "total":12,"limit":25,"offset":0,"categories":["productivity","engineering"]}
    """.trimIndent()

    @Test
    fun `catalog page parses agents, total, mode and installed`() {
        val page = parseAgentCatalogPage(pageJson)
        assertEquals(2, page.agents.size)
        assertEquals(12, page.total)
        assertEquals(listOf("productivity", "engineering"), page.categories)
        val first = page.agents[0]
        assertEquals("code-reviewer", first.slug)
        assertEquals("Code Reviewer", first.name)
        assertEquals("engineering", first.category)
        assertEquals("reasoning", first.mode)
        assertTrue(first.installed)
        assertFalse(page.agents[1].installed)
        // The list never carries the system prompt.
        assertNull(first.systemPrompt)
    }

    @Test
    fun `agent catalog path carries query, category, limit and offset`() {
        assertEquals(
            "/api/agents/catalog?q=code%20review&category=engineering&limit=25&offset=25",
            agentCatalogPath(" code review ", "Engineering", 25, 25),
        )
        assertEquals("/api/agents/catalog?limit=25&offset=0", agentCatalogPath("", "all", 25, 0))
    }

    @Test
    fun `remote source calls the catalog, details and install endpoints`() = runBlocking {
        val server = FakeServer { call ->
            when {
                call.method == "GET" && call.url.contains("/api/agents/catalog/code-reviewer") ->
                    """{"agent":{"slug":"code-reviewer","name":"Code Reviewer","version":"1.0.0","installed":false,"systemPrompt":"You review code.","sourceUrl":null}}"""
                call.method == "GET" -> pageJson
                call.method == "POST" && call.url.endsWith("/api/agents/install") ->
                    """{"installed":true,"version":"1.0.0","agent":{"id":"code-reviewer","name":"Code Reviewer","mode":"reasoning","systemPrompt":"You review code.","isOfficial":false}}"""
                else -> error("unexpected ${call.method} ${call.url}")
            }
        }
        val source = RemoteAgentsDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))

        val page = source.fetchCatalog(query = "code", category = "engineering", limit = 25, offset = 0)
        assertEquals(2, page.agents.size)
        assertEquals(
            "https://api.example/api/agents/catalog?q=code&category=engineering&limit=25&offset=0",
            server.calls.last().url,
        )

        val details = source.fetchCatalogAgent("code-reviewer")
        assertEquals("You review code.", details.systemPrompt)

        val installed = source.installAgent("code-reviewer")
        assertEquals("code-reviewer", installed.id)
        assertEquals("Code Reviewer", installed.name)
        assertEquals("code-reviewer", JSONObject(server.calls.last().body!!).getString("slug"))
    }

    @Test
    fun `repository install adds the agent to the loaded roster`() = runBlocking {
        val server = FakeServer { call ->
            when {
                call.method == "GET" && call.url.endsWith("/api/agents") -> """{"agents":[]}"""
                call.method == "POST" -> """{"installed":true,"agent":{"id":"budget-coach","name":"Budget Coach","isOfficial":false}}"""
                else -> error("unexpected ${call.method} ${call.url}")
            }
        }
        val repo = AgentsRepository(RemoteAgentsDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider)))
        repo.load()
        val (agent, result) = repo.install("budget-coach")
        assertEquals(WriteResult.Success, result)
        assertEquals("budget-coach", agent?.id)
        val after = (repo.state.value as AgentsUiState.Loaded).agents
        assertTrue(after.any { it.id == "budget-coach" })
    }

    @Test
    fun `a source without a catalog answers an empty page and a failed install`() = runBlocking {
        val repo = AgentsRepository(InMemoryAgentsDataSource())
        assertTrue(repo.fetchCatalog("", null, offset = 0).agents.isEmpty())
        val (agent, result) = repo.install("anything")
        assertNull(agent)
        assertTrue(result is WriteResult.Failure)
    }
}
