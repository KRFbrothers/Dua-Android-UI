package ai.duagenai.design.core.data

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
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.auth.TokenStore

/**
 * Skill catalog client (`GET /api/skills/catalog`, `GET /api/skills/catalog/:slug`,
 * `POST /api/skills/install`) and the `SKILL.md` frontmatter parser used by
 * the Skill Library's Upload tab.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SkillCatalogTest {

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
        // The list never carries bodyMd.
        assertNull(first.bodyMd)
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
    fun `remote source calls the catalog, details and install endpoints`() = runBlocking {
        val server = FakeServer { call ->
            when {
                call.method == "GET" && call.url.contains("/api/skills/catalog/pdf-summarizer") ->
                    """{"skill":{"slug":"pdf-summarizer","title":"PDF Summarizer","version":"1.2.0","installed":false,"bodyMd":"# PDF\n**Use** it","sourceUrl":null}}"""
                call.method == "GET" -> pageJson
                call.method == "POST" && call.url.endsWith("/api/skills/install") ->
                    """{"installed":true,"version":"1.2.0","skill":{"id":"pdf-summarizer","title":"PDF Summarizer","enabled":true,"isStarter":false}}"""
                else -> error("unexpected ${call.method} ${call.url}")
            }
        }
        val source = RemoteSkillsDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))

        val page = source.fetchCatalog(query = "pdf", category = "document", limit = 25, offset = 25)
        assertEquals(2, page.skills.size)
        assertEquals(
            "https://api.example/api/skills/catalog?q=pdf&category=document&limit=25&offset=25",
            server.calls.last().url,
        )

        val details = source.fetchCatalogSkill("pdf-summarizer")
        assertEquals("# PDF\n**Use** it", details.bodyMd)
        assertEquals("1.2.0", details.version)

        val installed = source.installSkill("pdf-summarizer")
        assertEquals("pdf-summarizer", installed.id)
        assertTrue(installed.enabled)
        assertEquals("pdf-summarizer", JSONObject(server.calls.last().body!!).getString("slug"))
    }

    @Test
    fun `repository install adds the row to the loaded list`() = runBlocking {
        val server = FakeServer { call ->
            when {
                call.method == "GET" && call.url.endsWith("/api/skills") -> """{"skills":[]}"""
                call.method == "POST" -> """{"installed":true,"skill":{"id":"brainstorming","title":"Brainstorming","enabled":true}}"""
                call.method == "PUT" -> """{"skill":{"id":"brainstorming","title":"Brainstorming","enabled":false}}"""
                else -> error("unexpected ${call.method} ${call.url}")
            }
        }
        val repo = SkillsRepository(RemoteSkillsDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider)))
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
    fun `frontmatter parser reads name, description and body`() {
        val md = """
            ---
            name: pdf-summarizer
            description: "Summarize long PDFs: key points first"
            license: MIT
            ---
            # PDF Summarizer

            Read the file, then **summarize**.
        """.trimIndent()
        val parsed = parseSkillMarkdown(md)
        assertEquals("pdf-summarizer", parsed.name)
        assertEquals("Summarize long PDFs: key points first", parsed.description)
        assertEquals("# PDF Summarizer\n\nRead the file, then **summarize**.", parsed.body)
    }

    @Test
    fun `frontmatter parser is safe with CRLF, BOM, no frontmatter and an unclosed block`() {
        val crlf = parseSkillMarkdown("﻿---\r\nname: 'quoted'\r\ndescription: x\r\n---\r\nBody line\r\n")
        assertEquals("quoted", crlf.name)
        assertEquals("x", crlf.description)
        assertEquals("Body line", crlf.body)

        val none = parseSkillMarkdown("# Heading Name\n\nJust text")
        assertEquals("Heading Name", none.name)
        assertEquals("", none.description)
        assertEquals("# Heading Name\n\nJust text", none.body)

        // No closing ---: everything is body, nothing is swallowed.
        val unclosed = parseSkillMarkdown("---\nname: x\nstill body")
        assertEquals("---\nname: x\nstill body", unclosed.body)
        assertEquals("", unclosed.name)

        val empty = parseSkillMarkdown("")
        assertEquals("", empty.name)
        assertEquals("", empty.body)
    }

    @Test
    fun `skill slug is backend-valid`() {
        assertEquals("pdf-summarizer", skillSlugOf("PDF Summarizer"))
        assertEquals("a-b", skillSlugOf("  --A__b!!  "))
        assertEquals("", skillSlugOf("!!!"))
        val long = skillSlugOf("x".repeat(80))
        assertEquals(64, long.length)
        assertTrue(Regex("^[a-z0-9][a-z0-9-]{0,63}$").matches(skillSlugOf("Hello World 2")))
    }
}
