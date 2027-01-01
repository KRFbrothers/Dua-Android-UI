package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.MemoryUiState
import ai.duagenai.design.core.data.RemoteMemoryDataSource
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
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
 *   1. A memory's page says where Dua learned it.
 *   2. Forget asks first ("Dua will stop using") and removes the row on confirm.
 *   3. Empty state renders when there are no memories.
 *   4. Old-server fallback: missing source fields leave the source out, and 404/405 on
 *      `/forget` falls back to existing `DELETE /api/memories/:id`.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MemoryForgetAndProvenanceTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private data class Call(
        val method: String,
        val url: String,
        val body: String?,
    )

    private class FakeTransport(
        private val handler: (Call) -> String,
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
    fun `the page says where a memory came from and Forget removes it after confirmation`() {
        val server =
            FakeTransport { call ->
                when {
                    call.method == "GET" && call.url.contains("/api/memories") -> {
                        """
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
                    }

                    call.method == "POST" && call.url.endsWith("/api/memories/mem_1/forget") -> {
                        """{"memory":{"id":"mem_1","forgotten":true}}"""
                    }

                    call.method == "GET" && call.url.contains("/topics") -> {
                        """{"topics":[]}"""
                    }

                    else -> {
                        """{"memories":[]}"""
                    }
                }
            }
        val source =
            RemoteMemoryDataSource(
                baseUrl = ApiConfig.url("/api/memories"),
                client = JsonHttpClient(transport = server, tokenProvider = TokenStore.provider),
            )
        val repo = MemoryRepository(dataSource = source, loadDelayMs = 0)

        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }

        waitForText("Prefers Jetpack Compose for UI")
        compose.onNodeWithContentDescription("Memory: Prefers Jetpack Compose for UI").performClick()
        waitForText("learned from a chat")

        compose.onNodeWithTag("memory_page_menu").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_action_forget").performClick()
        waitForText("Dua will stop using")
        compose.onNode(hasText("Forget")).performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Prefers Jetpack Compose for UI")).fetchSemanticsNodes().isEmpty()
        }
        assertEquals(1, server.calls.count { it.method == "POST" && it.url.endsWith("/api/memories/mem_1/forget") })
        waitForText("No memories yet")
    }

    @Test
    fun `empty state renders when no memories are present`() {
        val repo = MemoryRepository(seed = emptyList(), loadDelayMs = 0)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }
        waitForText("No memories yet")
    }

    @Test
    fun `old server without source fields shows no source and falls back to DELETE on forget`() {
        val server =
            FakeTransport { call ->
                when {
                    call.method == "GET" && call.url.contains("/api/memories/topics") -> {
                        """{"topics":[]}"""
                    }

                    call.method == "GET" && call.url.contains("/api/memories") -> {
                        """
                        {"memories":[{"id":"old_1","title":"Brand green","summary":"Uses #087C45","timestamp":"4d ago","category":"Preference"}]}
                        """.trimIndent()
                    }

                    call.method == "POST" && call.url.endsWith("/api/memories/old_1/forget") -> {
                        throw HttpStatusException(404, """{"error":"Not found"}""")
                    }

                    call.method == "DELETE" && call.url.endsWith("/api/memories/old_1") -> {
                        ""
                    }

                    else -> {
                        """{"memories":[]}"""
                    }
                }
            }
        val source =
            RemoteMemoryDataSource(
                baseUrl = ApiConfig.url("/api/memories"),
                client = JsonHttpClient(transport = server, tokenProvider = TokenStore.provider),
            )
        val repo = MemoryRepository(dataSource = source, loadDelayMs = 0)

        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }

        waitForText("Brand green")
        compose.onNodeWithContentDescription("Memory: Brand green").performClick()
        waitForText("Updated recently")
        assertEquals(0, compose.onAllNodes(hasText("learned from", substring = true)).fetchSemanticsNodes().size)

        runBlocking { repo.forget("old_1") }
        assertEquals(1, server.calls.count { it.method == "POST" && it.url.endsWith("/api/memories/old_1/forget") })
        assertEquals(1, server.calls.count { it.method == "DELETE" && it.url.endsWith("/api/memories/old_1") })
        assertEquals(0, (repo.state.value as MemoryUiState.Loaded).memories.size)
    }

    @Test
    fun `memoryProvenanceSummary returns null when source fields are absent`() {
        val plain = MemoryItem(id = "m", title = "Fact", summary = "", timestamp = "Today", category = "Note")
        assertEquals(null, memoryProvenanceSummary(plain))

        val fromTask =
            MemoryItem(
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

    @Test
    fun `memoryProvenanceSummary formats ISO offsets fractional seconds fallbacks and malformed dates`() {
        val originalZone = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))

            val withFraction =
                MemoryItem(
                    id = "m-frac",
                    title = "Fact",
                    summary = "",
                    timestamp = "fallback",
                    category = "Note",
                    sourceType = "chat",
                    sourceLabel = "Design review",
                    createdAt = "2026-12-14T10:15:30.830326Z",
                )
            assertEquals("Chat \u00b7 Design review \u00b7 14 Dec 2026", memoryProvenanceSummary(withFraction))

            val withOffset = withFraction.copy(id = "m-off", createdAt = "2026-12-14T22:00:00.123+05:30")
            assertEquals("Chat \u00b7 Design review \u00b7 14 Dec 2026", memoryProvenanceSummary(withOffset))

            val dateOnly = withFraction.copy(id = "m-date", createdAt = "2026-11-05")
            assertEquals("Chat \u00b7 Design review \u00b7 5 Nov 2026", memoryProvenanceSummary(dateOnly))

            val epochFallback =
                withFraction.copy(
                    id = "m-epoch",
                    createdAt = "",
                    createdAtMs = 1796672400000L, // 2026-12-07T19:40:00Z
                )
            assertEquals("Chat \u00b7 Design review \u00b7 7 Dec 2026", memoryProvenanceSummary(epochFallback))

            val malformed = withFraction.copy(id = "m-bad", createdAt = "not-a-date", timestamp = "3d ago")
            assertEquals("Chat \u00b7 Design review \u00b7 3d ago", memoryProvenanceSummary(malformed))

            // Switch default timezone to verify ThreadLocal formatters do not leak stale zones.
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Pacific/Kiritimati")) // UTC+14
            val lateUtc = withFraction.copy(id = "m-tz", createdAt = "2026-12-14T15:00:00Z")
            assertEquals("Chat \u00b7 Design review \u00b7 15 Dec 2026", memoryProvenanceSummary(lateUtc))
        } finally {
            java.util.TimeZone.setDefault(originalZone)
        }
    }

    @Test
    fun `press and hold opens the actions and the row exposes them to a screen reader`() {
        val repo =
            MemoryRepository(
                seed =
                    listOf(
                        MemoryItem(
                            id = "mem_a11y",
                            title = "Prefers dark mode",
                            text = "Prefers dark mode",
                            summary = "Always use dark theme",
                            timestamp = "Today",
                            category = "Preference",
                            scope = "global",
                        ),
                    ),
                loadDelayMs = 0,
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }
        waitForText("Prefers dark mode")

        val row = compose.onNodeWithContentDescription("Memory: Prefers dark mode")
        val actionLabels = row.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        assertEquals(listOf("Forget", "Delete"), actionLabels)

        row.performTouchInput { longClick() }
        compose.waitForIdle()
        listOf("copy", "share", "save_file", "history", "forget", "delete").forEach {
            compose.onNodeWithTag("memory_action_$it").assertExists()
        }
        // Scope toggle is removed; no link and no source chat on this memory, and nothing is unread.
        listOf(
            "memory_action_scope",
            "memory_action_link",
            "memory_action_source_chat",
            "memory_mark_all_read",
        ).forEach {
            compose.onNodeWithTag(it).assertDoesNotExist()
        }
    }

    @Test
    fun `the page menu forgets after a question and omits the removed scope toggle`() {
        val repo =
            MemoryRepository(
                seed =
                    listOf(
                        MemoryItem(
                            id = "mem_detail",
                            title = "Morning coffee",
                            text = "Morning coffee",
                            summary = "Black coffee at 7am",
                            timestamp = "Today",
                            category = "Preference",
                            scope = "global",
                        ),
                        MemoryItem(
                            id = "mem_group",
                            title = "Team standup",
                            text = "Team standup",
                            summary = "Daily at 10am",
                            timestamp = "Today",
                            category = "Note",
                            scope = "group:team-chat",
                        ),
                    ),
                loadDelayMs = 0,
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }
        waitForText("Morning coffee")

        // Forget asks first, and Cancel keeps the page open.
        compose.onNodeWithContentDescription("Memory: Morning coffee").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_page_menu").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_action_scope").assertDoesNotExist()
        compose.onNodeWithTag("memory_action_forget").performClick()
        waitForText("Dua will stop using")
        compose.onNode(hasText("Cancel")).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_page").assertExists()

        // Confirming Forget removes the memory and closes its page.
        compose.onNodeWithTag("memory_page_menu").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_action_forget").performClick()
        waitForText("Dua will stop using")
        compose.onNode(hasText("Forget")).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_page").assertDoesNotExist()
        assertEquals(listOf("mem_group"), (repo.state.value as MemoryUiState.Loaded).memories.map { it.id })

        // Group-scoped memories also omit the broken scope toggle while keeping remaining actions.
        compose.onNodeWithContentDescription("Memory: Team standup").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_page_menu").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_action_scope").assertDoesNotExist()
        listOf("copy", "share", "save_file", "history", "forget", "delete").forEach {
            compose.onNodeWithTag("memory_action_$it").assertExists()
        }
    }
}
