package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.MemoryUiState
import ai.duagenai.design.core.data.RemoteMemoryDataSource
import ai.duagenai.design.core.auth.TokenStore
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Unit tests for Unified Single Memory on Space > Memory:
 *   1. List shows the memory text plus the "how Dua knows" line (source + date).
 *   2. Forget opens confirmation ("Dua ye bhool jayega") and removes the row on confirm.
 *   3. Empty state renders when there are no memories.
 *   4. Old-server fallback: missing source fields hide the source line, and 404/405 on
 *      `/forget` falls back to existing `DELETE /api/memories/:id`.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MemoryForgetAndProvenanceTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private data class Call(val method: String, val url: String, val body: String?)

    private class FakeTransport(private val handler: (Call) -> String) : HttpTransport {
        val calls = mutableListOf<Call>()
        override fun execute(method: String, url: String, body: String?, token: String?): String {
            val call = Call(method, url, body)
            calls += call
            return handler(call)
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

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `list shows source provenance line and Forget removes row after confirmation`() {
        val server = FakeTransport { call ->
            when {
                call.method == "GET" && call.url.contains("/api/memories") -> """
                    {
                      "memories": [
                        {
                          "id": "mem_1",
                          "text": "Prefers Jetpack Compose for UI",
                          "title": "Prefers Jetpack Compose for UI",
                          "summary": "",
                          "category": "Preference",
                          "scope": "global",
                          "source_type": "chat",
                          "source_label": "Android refactor",
                          "created_at": "2026-12-14T10:00:00Z",
                          "forgotten": false
                        }
                      ],
                      "has_more": false,
                      "next_cursor": null
                    }
                """.trimIndent()
                call.method == "POST" && call.url.endsWith("/api/memories/mem_1/forget") ->
                    """{"memory":{"id":"mem_1","forgotten":true}}"""
                call.method == "GET" && call.url.contains("/topics") -> """{"topics":[]}"""
                else -> """{"memories":[]}"""
            }
        }
        val source = RemoteMemoryDataSource(
            baseUrl = ApiConfig.url("/api/memories"),
            client = JsonHttpClient(transport = server, tokenProvider = TokenStore.provider),
        )
        val repo = MemoryRepository(dataSource = source, loadDelayMs = 0)

        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }

        waitForText("Prefers Jetpack Compose for UI")
        waitForText("How Dua knows: Chat \u00b7 Android refactor \u00b7 14 Dec 2026")

        compose.onNodeWithTag("memory_more_mem_1").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Forget option Prefers Jetpack Compose for UI").performClick()
        waitForText("Dua ye bhool jayega")

        compose.onNode(hasText("Forget") and !hasContentDescription("Forget option Prefers Jetpack Compose for UI"))
            .performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Prefers Jetpack Compose for UI")).fetchSemanticsNodes().isEmpty()
        }
        assertEquals(1, server.calls.count { it.method == "POST" && it.url.endsWith("/api/memories/mem_1/forget") })
        waitForText("Abhi koi memory nahi hai")
    }

    @Test
    fun `empty state renders when no memories are present`() {
        val repo = MemoryRepository(seed = emptyList(), loadDelayMs = 0)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }
        waitForText("Abhi koi memory nahi hai")
    }

    @Test
    fun `old server without source fields hides source line and falls back to DELETE on forget`() {
        val server = FakeTransport { call ->
            when {
                call.method == "GET" && call.url.contains("/api/memories/topics") -> """{"topics":[]}"""
                call.method == "GET" && call.url.contains("/api/memories") -> """
                    {"memories":[{"id":"old_1","title":"Brand green","summary":"Uses #087C45","timestamp":"4d ago","category":"Preference"}]}
                """.trimIndent()
                call.method == "POST" && call.url.endsWith("/api/memories/old_1/forget") ->
                    throw HttpStatusException(404, """{"error":"Not found"}""")
                call.method == "DELETE" && call.url.endsWith("/api/memories/old_1") -> ""
                else -> """{"memories":[]}"""
            }
        }
        val source = RemoteMemoryDataSource(
            baseUrl = ApiConfig.url("/api/memories"),
            client = JsonHttpClient(transport = server, tokenProvider = TokenStore.provider),
        )
        val repo = MemoryRepository(dataSource = source, loadDelayMs = 0)

        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }

        waitForText("Brand green")
        assertEquals(0, compose.onAllNodes(hasTestTag("memory_provenance_old_1")).fetchSemanticsNodes().size)

        runBlocking { repo.forget("old_1") }
        assertEquals(1, server.calls.count { it.method == "POST" && it.url.endsWith("/api/memories/old_1/forget") })
        assertEquals(1, server.calls.count { it.method == "DELETE" && it.url.endsWith("/api/memories/old_1") })
        assertEquals(0, (repo.state.value as MemoryUiState.Loaded).memories.size)
    }

    @Test
    fun `memoryProvenanceSummary returns null when source fields are absent`() {
        val plain = MemoryItem(id = "m", title = "Fact", summary = "", timestamp = "Today", category = "Note")
        assertEquals(null, memoryProvenanceSummary(plain))

        val fromTask = MemoryItem(
            id = "m2",
            title = "Daily digest preference",
            summary = "",
            timestamp = "Today",
            category = "Preference",
            sourceType = "task",
            sourceLabel = "Morning digest",
            createdAt = "2026-12-14T08:00:00Z",
        )
        assertEquals("Task \u00b7 Morning digest \u00b7 14 Dec 2026", memoryProvenanceSummary(fromTask))
    }
}
