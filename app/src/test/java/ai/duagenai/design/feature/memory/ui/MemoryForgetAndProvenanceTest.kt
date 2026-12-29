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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Unit tests for Unified Single Memory on Space > Memory:
 *   1. List shows the memory text plus the "how Dua knows" line (source + date).
 *   2. Forget opens confirmation ("Dua will forget") and removes the row on confirm.
 *   3. Empty state renders when there are no memories.
 *   4. Old-server fallback: missing source fields hide the source line, and 404/405 on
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
    fun `list shows source provenance line and Forget removes row after confirmation`() {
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
        waitForText("How Dua knows: Chat \u00b7 Android refactor \u00b7 14 Dec 2026")

        compose.onNodeWithTag("memory_more_mem_1").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Forget option Prefers Jetpack Compose for UI").performClick()
        waitForText("Dua will forget")

        compose
            .onNode(hasText("Forget") and !hasContentDescription("Forget option Prefers Jetpack Compose for UI"))
            .performClick()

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
    fun `old server without source fields hides source line and falls back to DELETE on forget`() {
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
    fun `more button exposes menu state and card exposes custom accessibility actions`() {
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

        compose
            .onNodeWithTag("memory_more_mem_a11y")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Collapsed"))
        compose.onNodeWithTag("memory_more_mem_a11y").performClick()
        compose.waitForIdle()
        compose
            .onNodeWithTag("memory_more_mem_a11y")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expanded"))
        compose.onNodeWithContentDescription("Edit page Prefers dark mode").assertExists()

        val cardNode = compose.onNodeWithContentDescription("Memory: Prefers dark mode").fetchSemanticsNode()
        val actionLabels = cardNode.config[SemanticsActions.CustomActions].map { it.label }
        assertTrue(actionLabels.containsAll(listOf("Open", "Edit page", "Make Group", "Forget", "Delete")))
    }

    @Test
    fun `detail dialog exposes single-tap Edit page, Toggle Scope, and Forget actions`() {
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
                    ),
                loadDelayMs = 0,
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }
        waitForText("Morning coffee")

        // Tap card -> detail dialog shows Toggle Scope, Forget, and Edit page.
        compose.onNodeWithContentDescription("Memory: Morning coffee").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_detail_edit_page").assertExists()
        compose.onNodeWithTag("memory_detail_toggle_scope").assertExists()
        compose.onNodeWithTag("memory_detail_forget").assertExists()

        // Tap Forget -> opens confirmation dialog.
        compose.onNodeWithTag("memory_detail_forget").performClick()
        waitForText("Dua will forget")
        compose.onNode(hasText("Cancel")).performClick()
        compose.waitForIdle()

        // Re-open detail dialog and tap Edit page -> opens MemoryPageScreen.
        compose.onNodeWithContentDescription("Memory: Morning coffee").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_detail_edit_page").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Back to Memory").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isEmpty()
        }

        // Re-open detail dialog and Toggle Scope from global to group.
        compose.onNodeWithContentDescription("Memory: Morning coffee").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_detail_toggle_scope").performClick()
        compose.waitForIdle()
        val updated = (repo.state.value as MemoryUiState.Loaded).memories.first { it.id == "mem_detail" }
        assertEquals("group", updated.scope)
    }
}
