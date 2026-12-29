package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryListQuery
import ai.duagenai.design.core.model.MemoryReorganizeResult
import ai.duagenai.design.core.model.MemoryVersion
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.RetryPolicy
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
 * Memory pages client: body, tags, topic and the row times on list / create / PUT responses,
 * the tag and topic rules, and [MemoryRepository.updatePage].
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MemoryPagesTest {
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

    private fun source(server: FakeServer) =
        RemoteMemoryDataSource(
            baseUrl = ApiConfig.url("/api/memories"),
            client = JsonHttpClient(transport = server, tokenProvider = TokenStore.provider),
        )

    private val listJson =
        """
        {"memories":[
          {"id":"mem_page","title":"Launch plan","summary":"Q3","timestamp":"","category":"Project","url":null,
           "scope":"global","sourceConversationId":null,"body":"# Launch\n\n- step one","tags":["launch","q3"],
           "topic":"Dua App","createdAtMs":1796160000000,"updatedAtMs":1796163600000},
          {"id":"mem_old","title":"Old fact","summary":"","timestamp":"","category":"Note"}
        ]}
        """.trimIndent()

    @Test
    fun `list reads body, tags, topic and times, and an old row gets defaults`() =
        runBlocking {
            val items = source(FakeServer { listJson }).fetch()
            val page = items.first { it.id == "mem_page" }
            assertEquals("# Launch\n\n- step one", page.body)
            assertEquals(listOf("launch", "q3"), page.tags)
            assertEquals("Dua App", page.topic)
            assertEquals(1796160000000L, page.createdAtMs)
            assertEquals(1796163600000L, page.updatedAtMs)
            val old = items.first { it.id == "mem_old" }
            assertEquals("", old.body)
            assertEquals(emptyList<String>(), old.tags)
            assertEquals("", old.topic)
            assertEquals(0L, old.createdAtMs)
        }

    @Test
    fun `updatePage sends PUT with only the given fields and returns the stored memory`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    assertEquals("PUT", call.method)
                    """{"memory":{"id":"mem_page","title":"Launch plan","summary":"Q3","category":"Project","scope":"global",
               "body":"New body","tags":["launch"],"topic":"Dua App","createdAtMs":1,"updatedAtMs":2}}"""
                }
            val stored = source(server).updatePage("mem_page", body = "New body", tags = listOf("launch"))
            val sent = JSONObject(server.calls.single().body!!)
            assertEquals("https://api.example/api/memories/mem_page", server.calls.single().url)
            assertEquals("New body", sent.getString("body"))
            assertEquals("launch", sent.getJSONArray("tags").getString(0))
            assertFalse(sent.has("topic"))
            assertEquals("New body", stored.body)
            assertEquals("Dua App", stored.topic)
            assertEquals("Launch plan", stored.title)
            assertEquals(2L, stored.updatedAtMs)
        }

    @Test
    fun `create sends page fields only when they are set`() =
        runBlocking {
            val server = FakeServer { call -> """{"memory":${JSONObject(call.body!!)}}""" }
            source(server).add(MemoryItem("m1", "Plain", "", "", "Note"))
            assertFalse(JSONObject(server.calls[0].body!!).has("body"))
            assertFalse(JSONObject(server.calls[0].body!!).has("tags"))
            assertFalse(JSONObject(server.calls[0].body!!).has("topic"))
            source(server).add(MemoryItem("m2", "Page", "", "", "Note", body = "Hi", tags = listOf("a"), topic = "T"))
            val sent = JSONObject(server.calls[1].body!!)
            assertEquals("Hi", sent.getString("body"))
            assertEquals("a", sent.getJSONArray("tags").getString(0))
            assertEquals("T", sent.getString("topic"))
        }

    @Test
    fun `parseMemoryTags follows the server rule`() {
        assertEquals(listOf("Android", "UI kit", "v1.2"), parseMemoryTags(" Android , android, UI   kit,, v1.2 "))
        assertEquals(emptyList<String>(), parseMemoryTags(""))
        assertEquals(listOf("सेहत"), parseMemoryTags("सेहत"))
        assertNull(parseMemoryTags("-leading"))
        assertNull(parseMemoryTags("quote\"d"))
        assertNull(parseMemoryTags("x".repeat(31)))
        assertEquals(listOf("x".repeat(30)), parseMemoryTags("x".repeat(30)))
        assertNull(parseMemoryTags((0..10).joinToString(",") { "t$it" }))
        assertEquals(10, parseMemoryTags((0..9).joinToString(",") { "t$it" })!!.size)
    }

    @Test
    fun `cleanMemoryTopic trims, collapses spaces and caps at 40`() {
        assertEquals("Dua App", cleanMemoryTopic("  Dua   App "))
        assertEquals(40, cleanMemoryTopic("x".repeat(50)).length)
    }

    @Test
    fun `repository updatePage replaces the row, and refuses bad input before the server`() =
        runBlocking {
            val repo =
                MemoryRepository(
                    seed = listOf(MemoryItem("m1", "Launch plan", "", "", "Project")),
                    loadDelayMs = 0,
                )
            repo.load()
            assertEquals(
                WriteResult.Success,
                repo.updatePage("m1", body = "Body", tags = listOf("launch"), topic = "  Dua   App "),
            )
            val row = (repo.state.value as MemoryUiState.Loaded).memories.single()
            assertEquals("Body", row.body)
            assertEquals(listOf("launch"), row.tags)
            assertEquals("Dua App", row.topic)
            assertTrue(row.updatedAtMs > 0)

            assertTrue(repo.updatePage("m1", body = "x".repeat(MemoryPageRules.BODY_MAX + 1)) is WriteResult.Failure)
            assertTrue(repo.updatePage("m1", tags = listOf("bad,tag")) is WriteResult.Failure)
            assertTrue(repo.updatePage("m1", topic = "x".repeat(41)) is WriteResult.Failure)
            val missing = repo.updatePage("nope", body = "x")
            assertEquals(WriteResult.Failure("Memory not found."), missing)
            assertEquals("Body", (repo.state.value as MemoryUiState.Loaded).memories.single().body)
        }

    @Test
    fun `a source without page support says so instead of pretending to save`() =
        runBlocking {
            val bare =
                object : MemoryDataSource {
                    override suspend fun fetch(): List<MemoryItem> = listOf(MemoryItem("m1", "T", "", "", "Note"))

                    override suspend fun add(item: MemoryItem): MemoryItem = item

                    override suspend fun delete(id: String) = Unit
                }
            val repo = MemoryRepository(dataSource = bare)
            repo.load()
            val result = repo.updatePage("m1", body = "x")
            assertEquals(WriteResult.Failure("Memory pages are not available here."), result)
        }

    @Test
    fun `reorganize posts once, parses the result and the repository reloads the list`() =
        runBlocking {
            var listed = 0
            val server =
                FakeServer { call ->
                    when {
                        call.method == "POST" && call.url.endsWith("/api/memories/reorganize") -> {
                            """{"merged":2,"deleted":2,"topicsRenamed":1,"topicsAssigned":3,"sourceCount":9,"aiSkipped":false,
                       "profile":{"id":"mem_profile","title":"My profile"},"nextActions":null}"""
                        }

                        call.method == "GET" -> {
                            listed++
                            """{"memories":[{"id":"mem_profile","title":"My profile","summary":"Builds Dua.","category":"profile"}]}"""
                        }

                        else -> {
                            error("unexpected ${call.method} ${call.url}")
                        }
                    }
                }
            val repo = MemoryRepository(dataSource = source(server))
            val (result, write) = repo.reorganize()
            assertEquals(WriteResult.Success, write)
            assertEquals(
                MemoryReorganizeResult(
                    merged = 2,
                    deleted = 2,
                    topicsRenamed = 1,
                    topicsAssigned = 3,
                    aiSkipped = false,
                ),
                result,
            )
            assertEquals("https://api.example/api/memories/reorganize", server.calls.first().url)
            assertEquals(1, listed)
            val loaded = (repo.state.value as MemoryUiState.Loaded).memories
            assertTrue(loaded.single().isGeneratedPage)
        }

    @Test
    fun `reorganize reports the server message, and a source without a server refuses`() =
        runBlocking {
            assertTrue(parseMemoryReorganize("""{"aiSkipped":true}""").aiSkipped)
            val (result, write) = MemoryRepository(loadDelayMs = 0).reorganize()
            assertNull(result)
            assertEquals(WriteResult.Failure("Memory reorganize is not available here."), write)
            assertTrue(MemoryItem(NEXT_ACTIONS_MEMORY_ID, "Next actions", "", "", "next_actions").isGeneratedPage)
            assertFalse(MemoryItem("mem_x", "X", "", "", "Note").isGeneratedPage)
        }

    @Test(expected = ApiError::class)
    fun `a reorganize answer that is not JSON is malformed`() {
        parseMemoryReorganize("<html>")
    }

    @Test
    fun `versions reads the history newest first and restore posts the version id`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    when {
                        call.method == "GET" && call.url.endsWith("/api/memories/mem_page/versions") -> {
                            """{"versions":[
                      {"id":7,"memoryId":"mem_page","title":"Launch plan","summary":"Q3","body":"Old body","tags":["launch"],
                       "topic":"Dua App","editedAtMs":1796160000000,"recordedAt":"2026-12-02T00:00:00Z"},
                      {"id":0,"title":"skipped, no id"},
                      {"id":3,"memoryId":"mem_page","title":"First"}
                    ]}"""
                        }

                        call.method == "POST" && call.url.endsWith("/api/memories/mem_page/restore") -> {
                            """{"memory":{"id":"mem_page","title":"Launch plan","summary":"Q3","category":"Project","scope":"global",
                       "body":"Old body","tags":["launch"],"topic":"Dua App","createdAtMs":1,"updatedAtMs":9}}"""
                        }

                        else -> {
                            error("unexpected ${call.method} ${call.url}")
                        }
                    }
                }
            val versions = source(server).versions("mem_page")
            assertEquals(listOf(7L, 3L), versions.map { it.id })
            assertEquals(
                MemoryVersion(7, "Launch plan", "Q3", "Old body", listOf("launch"), "Dua App", 1796160000000L),
                versions[0],
            )
            assertEquals("", versions[1].body)
            assertEquals(emptyList<String>(), versions[1].tags)

            val restored = source(server).restoreVersion("mem_page", 7)
            val post = server.calls.last()
            assertEquals(7L, JSONObject(post.body!!).getLong("versionId"))
            assertEquals("Old body", restored.body)
            assertEquals(9L, restored.updatedAtMs)
        }

    @Test(expected = ApiError::class)
    fun `a history answer without a versions list is malformed`() {
        parseMemoryVersions("""{"memories":[]}""")
    }

    @Test
    fun `repository restore puts the old page back and keeps the replaced one as a version`() =
        runBlocking {
            val repo =
                MemoryRepository(
                    seed = listOf(MemoryItem("m1", "T", "", "", "Note", body = "First", topic = "A")),
                    loadDelayMs = 0,
                )
            repo.load()
            assertEquals(WriteResult.Success, repo.updatePage("m1", body = "Second"))
            val (before, ok) = repo.versions("m1")
            assertEquals(WriteResult.Success, ok)
            assertEquals(listOf("First"), before!!.map { it.body })

            assertEquals(WriteResult.Success, repo.restoreVersion("m1", before.single().id))
            assertEquals("First", (repo.state.value as MemoryUiState.Loaded).memories.single().body)
            val (after, _) = repo.versions("m1")
            assertEquals(listOf("Second", "First"), after!!.map { it.body })

            assertEquals(WriteResult.Failure("Version not found."), repo.restoreVersion("m1", 999))
        }

    @Test
    fun `a source without history says so instead of pretending`() =
        runBlocking {
            val bare =
                object : MemoryDataSource {
                    override suspend fun fetch(): List<MemoryItem> = listOf(MemoryItem("m1", "T", "", "", "Note"))

                    override suspend fun add(item: MemoryItem): MemoryItem = item

                    override suspend fun delete(id: String) = Unit
                }
            val repo = MemoryRepository(dataSource = bare)
            repo.load()
            val (versions, result) = repo.versions("m1")
            assertNull(versions)
            assertEquals(WriteResult.Failure("Memory history is not available here."), result)
            assertEquals(WriteResult.Failure("Memory history is not available here."), repo.restoreVersion("m1", 1))
        }

    // ------------------------------------------------------------ Space Phase 1

    private fun pagedSource(server: FakeServer) =
        RemoteMemoryDataSource(
            baseUrl = ApiConfig.url("/api/memories"),
            client =
                JsonHttpClient(
                    transport = server,
                    tokenProvider = TokenStore.provider,
                    retryPolicy = RetryPolicy.None,
                ),
        )

    private val unreadJson =
        """
        {"memories":[
          {"id":"m1","title":"One","summary":"s","timestamp":"","category":"Note","is_new":true,"importance":80,"readAt":null},
          {"id":"m2","title":"Two","summary":"s","timestamp":"","category":"Note","is_new":true},
          {"id":"m3","title":"Three","summary":"s","timestamp":"","category":"Note","is_new":false,"readAt":"2026-12-14T10:00:00Z"}
        ],"has_more":false,"next_cursor":null,"unread_count":5}
        """.trimIndent()

    private fun memories(repo: MemoryRepository) = (repo.state.value as MemoryUiState.Loaded).memories

    @Test
    fun `a page reads is_new, importance, readAt and the server unread_count`() =
        runBlocking {
            val server = FakeServer { unreadJson }
            val repo = MemoryRepository(dataSource = pagedSource(server))
            repo.load()
            assertEquals(5, repo.unreadCount.value)
            val one = memories(repo).first { it.id == "m1" }
            assertEquals(true, one.isNew)
            assertEquals(80, one.importance)
            assertNull(one.readAt)
            assertEquals("2026-12-14T10:00:00Z", memories(repo).first { it.id == "m3" }.readAt)
            assertTrue(
                server.calls
                    .single()
                    .url
                    .contains("limit=50"),
            )

            // An old row without read state keeps the time-based badge path.
            val old = source(FakeServer { listJson }).fetch().first { it.id == "mem_old" }
            assertNull(old.isNew)
            assertEquals(50, old.importance)
        }

    @Test
    fun `opening a memory posts read and the unread count drops at once`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    when {
                        call.url.endsWith("/m1/read") -> {
                            """{"memory":{"id":"m1","title":"One","summary":"s","category":"Note",""" +
                                """"is_new":false,"readAt":"2026-12-14T11:00:00Z"}}"""
                        }

                        else -> {
                            unreadJson
                        }
                    }
                }
            val repo = MemoryRepository(dataSource = pagedSource(server))
            repo.load()
            assertEquals(WriteResult.Success, repo.markRead("m1"))
            assertEquals("POST", server.calls.last().method)
            assertEquals("https://api.example/api/memories/m1/read", server.calls.last().url)
            assertEquals(4, repo.unreadCount.value)
            val one = memories(repo).first { it.id == "m1" }
            assertEquals(false, one.isNew)
            assertEquals("2026-12-14T11:00:00Z", one.readAt)

            // Already read: no request, no change.
            val calls = server.calls.size
            repo.markRead("m3")
            assertEquals(calls, server.calls.size)
            assertEquals(4, repo.unreadCount.value)
        }

    @Test
    fun `mark all read zeroes the count and a failure rolls it back`() =
        runBlocking {
            var fail = false
            val server =
                FakeServer { call ->
                    when {
                        call.url.endsWith("/read-all") -> {
                            if (fail) throw HttpStatusException(500) else """{"updated":5,"unread_count":0}"""
                        }

                        else -> {
                            unreadJson
                        }
                    }
                }
            val repo = MemoryRepository(dataSource = pagedSource(server))
            repo.load()

            fail = true
            val failed = repo.markAllRead()
            assertTrue(failed is WriteResult.Failure)
            assertEquals(5, repo.unreadCount.value)
            assertEquals(listOf(true, true, false), memories(repo).map { it.isNew })

            fail = false
            assertEquals(WriteResult.Success, repo.markAllRead())
            assertEquals("https://api.example/api/memories/read-all", server.calls.last().url)
            assertEquals(0, repo.unreadCount.value)
            assertTrue(memories(repo).none { it.isNew == true })
        }

    @Test
    fun `a failed mark read rolls the NEW badge and the unread count back`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    if (call.url.endsWith("/m1/read")) throw HttpStatusException(500) else unreadJson
                }
            val repo = MemoryRepository(dataSource = pagedSource(server))
            repo.load()
            val result = repo.markRead("m1")
            assertTrue(result is WriteResult.Failure)
            assertEquals(5, repo.unreadCount.value)
            assertEquals(true, memories(repo).first { it.id == "m1" }.isNew)
        }

    @Test
    fun `topics come from GET topics and the topic filter goes to the server`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    if (call.url.endsWith("/api/memories/topics")) {
                        """{"topics":[{"topic":"Dua App","count":7},{"topic":"","count":3},{"topic":"Travel","count":2}]}"""
                    } else {
                        unreadJson
                    }
                }
            val repo = MemoryRepository(dataSource = pagedSource(server))
            assertNull(repo.topics.value)
            repo.loadTopics()
            assertEquals(listOf("Dua App" to 7, "Travel" to 2), repo.topics.value)
            assertEquals("GET", server.calls.single().method)

            assertTrue(repo.setListQuery(MemoryListQuery(topic = "Dua App")))
            repo.load()
            val url = server.calls.last().url
            assertTrue(url, url.contains("topic=Dua%20App"))
            assertTrue(url, url.contains("limit=50"))
        }

    @Test
    fun `a failed topics load keeps the last chips`() =
        runBlocking {
            var down = false
            val server =
                FakeServer {
                    if (down) throw HttpStatusException(503) else """{"topics":[{"topic":"Travel","count":2}]}"""
                }
            val repo = MemoryRepository(dataSource = pagedSource(server))
            repo.loadTopics()
            down = true
            repo.loadTopics()
            assertEquals(listOf("Travel" to 2), repo.topics.value)
        }

    @Test
    fun `a 403 from the owner-only list is an owner-only error, not Sign in`() =
        runBlocking {
            val server = FakeServer { throw HttpStatusException(403, """{"error":"Owner only."}""") }
            val repo = MemoryRepository(dataSource = pagedSource(server))
            repo.load()
            val error = repo.state.value as MemoryUiState.Error
            assertTrue(error.ownerOnly)
            assertFalse(error.retryable)
        }

    @Test
    fun `the in-memory source has no server topics`() =
        runBlocking {
            val repo = MemoryRepository(loadDelayMs = 0)
            repo.loadTopics()
            assertNull(repo.topics.value)
        }

    @Test
    fun `enhancePrompt posts prompt and memoryIds and parses enhancedPrompt`() =
        runBlocking {
            val server = FakeServer { """{"enhancedPrompt":"Improved Kotlin prompt","usedMemoryCount":1}""" }
            val repo = MemoryRepository(dataSource = pagedSource(server))
            val improved = repo.enhancePrompt("  make card  ", memoryIds = listOf("m1"))
            assertEquals("Improved Kotlin prompt", improved)
            val call = server.calls.single()
            assertEquals("POST", call.method)
            assertEquals("https://api.example/api/memories/enhance-prompt", call.url)
            val sent = org.json.JSONObject(call.body!!)
            assertEquals("make card", sent.getString("prompt"))
            assertEquals("m1", sent.getJSONArray("memoryIds").getString(0))
        }
}
