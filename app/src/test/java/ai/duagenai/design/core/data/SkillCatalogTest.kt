package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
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
 * Skill catalog client (`GET /api/skills/catalog`, `GET /api/skills/catalog/:slug`,
 * `POST /api/skills/install`) and the `SKILL.md` frontmatter parser used by
 * the Skill Library's Upload tab.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SkillCatalogTest {
    private data class Call(
        val method: String,
        val url: String,
        val body: String?,
    )

    private class FakeServer(
        private val answer: (Call) -> String,
    ) : HttpTransport {
        val calls = mutableListOf<Call>()

        override fun execute(
            method: String,
            url: String,
            body: String?,
            token: String?,
        ): String {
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

    private val pageJson =
        """
        {"skills":[
          {"slug":"pdf-summarizer","title":"PDF Summarizer","description":"Summarize PDFs","category":"document","version":"1.2.0","installed":true},
          {"slug":"brainstorming","title":"Brainstorming","description":"Ideas","category":"creative","version":"0.1.0","installed":false},
          {"title":"no slug, dropped"}
        ],
        "total":60,"limit":25,"offset":0,"categories":["productivity","document"]}
        """.trimIndent()

    @Test
    fun `catalog page parses skills, total and installed`() {
        val page = parseCatalogPage(pageJson)
        assertEquals(2, page.skills.size)
        assertEquals(60, page.total)
        assertEquals(25, page.limit)
        assertEquals(listOf("productivity", "document"), page.categories)
        val first = page.skills[0]
        assertEquals("pdf-summarizer", first.slug)
        assertEquals("PDF Summarizer", first.title)
        assertEquals("Summarize PDFs", first.description)
        assertEquals("document", first.category)
        assertEquals("1.2.0", first.version)
        assertTrue(first.installed)
        assertFalse(page.skills[1].installed)
    }

    @Test
    fun `an empty page past the end keeps the real total`() {
        val page = parseCatalogPage("""{"skills":[],"total":60,"limit":25,"offset":75}""")
        assertTrue(page.skills.isEmpty())
        assertEquals(60, page.total)
        assertEquals(75, page.offset)
    }

    @Test
    fun `pagination offset moves by the page and stops at the end`() {
        assertEquals(25, nextCatalogOffset(loaded = 25, total = 60, lastPageSize = 25))
        assertEquals(50, nextCatalogOffset(loaded = 50, total = 60, lastPageSize = 25))
        // Third page holds the last 10 rows: nothing more to ask for.
        assertNull(nextCatalogOffset(loaded = 60, total = 60, lastPageSize = 10))
        // A short page ends paging even if total still says more.
        assertNull(nextCatalogOffset(loaded = 30, total = 60, lastPageSize = 5))
        // An empty page never loops.
        assertNull(nextCatalogOffset(loaded = 25, total = 60, lastPageSize = 0))
        assertNull(nextCatalogOffset(loaded = 0, total = 0, lastPageSize = 0))
    }

    @Test
    fun `catalog path carries query, category, limit and offset`() {
        assertEquals(
            "/api/skills/catalog?q=pdf%20tools&category=document&limit=25&offset=50",
            catalogPath(" pdf tools ", "Document", 25, 50),
        )
        // "all" and a blank query send no filter.
        assertEquals("/api/skills/catalog?limit=25&offset=0", catalogPath("", "all", 25, 0))
        assertEquals("/api/skills/catalog?limit=25&offset=0", catalogPath("  ", null, 25, -3))
    }

    @Test
    fun `remote source calls the catalog and install endpoints`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    when {
                        call.method == "GET" -> {
                            pageJson
                        }

                        call.method == "POST" && call.url.endsWith("/api/skills/install") -> {
                            """{"installed":true,"version":"1.2.0","skill":{"id":"pdf-summarizer","title":"PDF Summarizer","enabled":true,"isStarter":false}}"""
                        }

                        else -> {
                            error("unexpected ${call.method} ${call.url}")
                        }
                    }
                }
            val source = RemoteSkillsDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))

            val page = source.fetchCatalog(query = "pdf", category = "document", limit = 25, offset = 25)
            assertEquals(2, page.skills.size)
            assertEquals(
                "https://api.example/api/skills/catalog?q=pdf&category=document&limit=25&offset=25",
                server.calls.last().url,
            )

            val installed = source.installSkill("pdf-summarizer")
            assertEquals("pdf-summarizer", installed.id)
            assertTrue(installed.enabled)
            assertEquals("pdf-summarizer", JSONObject(server.calls.last().body!!).getString("slug"))
        }

    @Test
    fun `repository install adds the row to the loaded list`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    when {
                        call.method == "GET" && call.url.endsWith("/api/skills") -> {
                            """{"skills":[]}"""
                        }

                        call.method == "POST" -> {
                            """{"installed":true,"skill":{"id":"brainstorming","title":"Brainstorming","enabled":true}}"""
                        }

                        call.method == "PUT" -> {
                            """{"skill":{"id":"brainstorming","title":"Brainstorming","enabled":false}}"""
                        }

                        else -> {
                            error("unexpected ${call.method} ${call.url}")
                        }
                    }
                }
            val repo =
                SkillsRepository(
                    RemoteSkillsDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider)),
                )
            repo.load()
            assertEquals(WriteResult.Success, repo.install("brainstorming"))
            val after = (repo.state.value as SkillsUiState.Loaded).skills
            assertEquals(listOf("brainstorming"), after.map { it.id })

            assertEquals(WriteResult.Success, repo.setEnabled(after.first(), false))
            val put = server.calls.last()
            assertEquals("PUT", put.method)
            assertTrue(put.url.endsWith("/api/skills/brainstorming"))
            assertFalse(JSONObject(put.body!!).getBoolean("enabled"))
            assertFalse((repo.state.value as SkillsUiState.Loaded).skills.first().enabled)
        }

    @Test
    fun `parseCatalogPage parses 3-level items metadata and installed filter path`() =
        runBlocking {
            val json =
                """
                {
                  "items": [
                    {
                      "slug": "skill-creator",
                      "name": "Skill Creator",
                      "description": "Create new Dua skills",
                      "category": "development",
                      "tags": ["skills", "meta"],
                      "allowed_tools": ["search_skills", "load_skill"],
                      "current_version": "1.0.0",
                      "is_official": true,
                      "is_installed": true,
                      "is_pinned": true,
                      "pinned_version": "1.0.0"
                    }
                  ],
                  "total": 35,
                  "limit": 20,
                  "offset": 0,
                  "has_more": true,
                  "next_offset": 20,
                  "categories": ["productivity", "development", "automation"]
                }
                """.trimIndent()
            val page = parseCatalogPage(json)
            assertEquals(1, page.skills.size)
            assertTrue(page.hasMore)
            assertEquals(20, page.nextOffset)
            val item = page.skills.first()
            assertEquals("skill-creator", item.slug)
            assertEquals("Skill Creator", item.name)
            assertEquals("1.0.0", item.currentVersion)
            assertTrue(item.isOfficial)
            assertTrue(item.isInstalled)
            assertTrue(item.isPinned)
            assertEquals("1.0.0", item.pinnedVersion)
            assertEquals(listOf("skills", "meta"), item.tags)
            assertEquals(listOf("search_skills", "load_skill"), item.allowedTools)
            assertEquals(
                "/api/skills/catalog?q=creator&category=development&limit=20&offset=0&installed=true",
                catalogPath("creator", "development", 20, 0, installed = true),
            )
        }

    @Test
    fun `remote fetchCatalogDetail calls GET catalog slug and parses body_markdown`() =
        runBlocking {
            val detailJson =
                """
                {
                  "skill": {
                    "slug": "skill-creator",
                    "name": "Skill Creator",
                    "description": "Guided skill authoring",
                    "category": "development",
                    "tags": ["authoring"],
                    "allowed_tools": ["search_skills"],
                    "current_version": "1.0.0",
                    "version": "1.0.0",
                    "is_official": true,
                    "is_installed": false,
                    "body_markdown": "# Skill Creator\nFollow the interview flow."
                  }
                }
                """.trimIndent()
            val server =
                FakeServer { call ->
                    when {
                        call.method == "GET" && call.url.endsWith("/api/skills/catalog/skill-creator") -> detailJson
                        else -> error("unexpected ${call.method} ${call.url}")
                    }
                }
            val source = RemoteSkillsDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))
            val detail = source.fetchCatalogDetail("skill-creator")
            assertEquals("skill-creator", detail.skill.slug)
            assertEquals("1.0.0", detail.version)
            assertEquals(listOf("search_skills"), detail.skill.allowedTools)
            assertTrue(detail.bodyMarkdown.contains("Follow the interview flow."))
        }

    @Test
    fun `remote generateSkill calls POST skills generate and parses draft`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    assertEquals("POST", call.method)
                    assertTrue(call.url.endsWith("/api/skills/generate"))
                    val req = JSONObject(call.body ?: "{}")
                    assertEquals("Summarize weekly standups", req.getString("description"))
                    """
                    {
                      "skill": {
                        "title": "Standup Summarizer",
                        "summary": "Turns raw standup notes into crisp bullets",
                        "body": "# Standup Summarizer\nGroup updates by owner."
                      }
                    }
                    """.trimIndent()
                }
            val source = RemoteSkillsDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))
            val draft = source.generateSkill(description = "Summarize weekly standups")
            assertEquals("Standup Summarizer", draft.title)
            assertEquals("Turns raw standup notes into crisp bullets", draft.summary)
            assertTrue(draft.body.contains("Group updates by owner."))
        }

    @Test
    fun `repository importFromGitHub and importPackage return NotAvailable on 404 or 501`() =
        runBlocking {
            val notFoundSource =
                object : SkillsDataSource by InMemorySkillsDataSource(seed = emptyList()) {
                    override suspend fun importSkillFromGitHub(url: String) =
                        throw ApiError(status = 404, retryable = false, userMessage = "Not found")

                    override suspend fun importSkillPackage(
                        fileName: String,
                        contentBase64: String,
                        mimeType: String,
                    ) = throw ApiError(status = 501, retryable = false, userMessage = "Not implemented")
                }
            val repo = SkillsRepository(notFoundSource)
            assertEquals(
                SkillImportResult.NotAvailable,
                repo.importFromGitHub("https://github.com/owner/repo"),
            )
            assertEquals(
                SkillImportResult.NotAvailable,
                repo.importPackage("my.skill", "UEs=", "application/zip"),
            )
        }
}
