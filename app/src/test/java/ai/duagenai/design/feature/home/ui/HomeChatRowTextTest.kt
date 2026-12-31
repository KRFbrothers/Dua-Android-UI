package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.core.common.artifactTime
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.formatChatMarkdown
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.common.parseIsoTimestamp
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.feature.memory.ui.memoryProvenanceSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date
import java.util.TimeZone

/** Home rows: chats saved with the default "Dua" title show their message instead. */
class HomeChatRowTextTest {
    private fun row(
        item: ConversationItem,
        failed: Boolean = false,
        agent: AgentItem? = null,
    ) = homeChatRowText(item, failed = failed, failedText = "Failed", emptyText = "Tap to open", agent = agent)

    @Test
    fun aChatWithAnAgent_showsTheAgentsName_untilTheOwnerRenamesIt() {
        val writer = AgentItem(id = "writer", name = "Writer")
        val chat =
            ConversationItem(id = "6", title = "Writer", agentId = "writer", lastMessagePreview = "Draft is ready")
        assertEquals("Writer" to "Draft is ready", row(chat, agent = writer))
        assertEquals("Writer" to "Tap to open", row(chat.copy(lastMessagePreview = ""), agent = writer))
        assertEquals("Writer" to "Failed", row(chat, failed = true, agent = writer))
        assertEquals(
            "Diwali post" to "Writer \u00b7 Draft is ready",
            row(chat.copy(title = "Diwali post"), agent = writer),
        )

        // Chat history has one line: the chat's own name, else its last message, else the agent.
        assertEquals("Diwali post", historyRowTitle(chat.copy(title = "Diwali post"), writer))
        assertEquals("Draft is ready", historyRowTitle(chat, writer))
        assertEquals("Writer", historyRowTitle(chat.copy(lastMessagePreview = ""), writer))
    }

    @Test
    fun defaultTitle_showsMessageAsTitle_andTheAppNameUnderIt() {
        val item = ConversationItem(id = "1", title = "Dua", lastMessagePreview = "Hello Dua, give me 3 tips")
        assertEquals("Hello Dua, give me 3 tips" to "Dua", row(item))
        assertEquals("Hello Dua, give me 3 tips" to "Dua", row(item.copy(title = "Dua Gen AI")))
    }

    @Test
    fun namedChat_keepsItsTitle() {
        val item = ConversationItem(id = "2", title = "Trip plan", lastMessagePreview = "TL;DR: done")
        assertEquals("Trip plan" to "TL;DR: done", row(item))
    }

    @Test
    fun group_keepsDefaultTitle() {
        val item = ConversationItem(id = "3", title = "Dua", isGroup = true, lastMessagePreview = "hi")
        assertEquals("Dua" to "hi", row(item))
    }

    @Test
    fun defaultTitle_withoutMessage_showsTheAppName() {
        val item = ConversationItem(id = "4", title = "Dua")
        assertEquals("Dua" to "Tap to open", row(item))
        // A chat saved under the old name does not show it.
        assertEquals("Dua" to "Tap to open", row(item.copy(title = "Dua Gen AI")))
    }

    @Test
    fun failedSend_keepsTitle_andShowsFailure() {
        val item = ConversationItem(id = "5", title = "Dua", lastMessagePreview = "hi")
        assertEquals("Dua" to "Failed", row(item, failed = true))
    }

    @Test
    fun formattersAndMarkdownParity_holdAcrossEdgeCases() {
        val utc = TimeZone.getTimeZone("UTC")
        val kolkata = TimeZone.getTimeZone("Asia/Kolkata")
        val now = Date(1796672400000L) // 2026-12-07T19:40:00Z
        assertEquals("7:29 PM", formatChatTime("2026-12-07T19:29:48.830326+00:00", now, utc))
        assertEquals("12:59 AM", formatChatTime("2026-12-07T19:29:48.830326+00:00", now, kolkata))
        assertEquals("7:29 PM", formatChatTime("2026-12-08T00:59:48.123456+05:30", now, utc))
        assertEquals("7 Dec", formatChatTime("2026-12-07T18:29:00Z", now, kolkata))
        assertEquals("6:29 PM", formatChatTime("2026-12-07T18:29:00Z", now, utc))
        assertEquals("31 Dec 2025", formatChatTime("2025-12-31T23:59:59.999Z", now, utc))
        assertEquals("1 Jan", formatChatTime("2025-12-31T23:59:59.999Z", now, kolkata))
        assertEquals("not-a-timestamp", formatChatTime("not-a-timestamp", now, utc))

        val art =
            ArtifactItem(
                id = "a1",
                title = "Spec",
                type = "Doc",
                timestamp = "Just now",
                sizeBytes = 1,
                createdAt = "2026-12-07T19:29:48.500Z",
            )
        assertEquals("7:29 PM", artifactTime(art, now, utc))
        assertEquals("", artifactTime(art.copy(createdAt = ""), now, utc))
        assertEquals("2 Dec", artifactTime(art.copy(createdAt = "", timestamp = "2 Dec"), now, utc))

        val channelUuid = "123e4567-e89b-12d3-a456-426614174000"
        val blockMarkRegex = Regex("^(#{1,6}|>)\\s+")
        listOf(
            "## **TL;DR:** done\n`now`",
            "> * **Heading:** use `code` and *nested **bold** text*\n- second line",
            "Hello — 2 * 3 and 2*3*4 and *.kt",
            "Saved **[Trip plan](dua://canvas/art_1)** for you.",
            "See [Open in Email](dua://channel/$channelUuid) and [bad](dua://canvas/a b)",
            "Web [link](https://example.com) and https://example.com/a",
            "```kotlin\nval x = 1\n```\n**unclosed bold",
            "### Heading\n> Quote\n* bullet\n- dash",
            "",
        ).forEach { raw ->
            val noBlockMarks = raw.lineSequence().joinToString(" ") { it.trim().replace(blockMarkRegex, "") }
            val expected =
                formatChatMarkdown(noBlockMarks)
                    .text
                    .replace("```", "")
                    .replace("**", "")
                    .trim()
            assertEquals("Parity mismatch for: $raw", expected, chatPreviewText(raw))
        }

        val originalZone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(utc)
            val mem =
                MemoryItem(
                    id = "m1",
                    title = "Fact",
                    summary = "",
                    timestamp = "3d ago",
                    category = "Note",
                    sourceType = "chat",
                    sourceLabel = "Design review",
                    createdAt = "2026-12-14T10:15:30.830326Z",
                )
            assertEquals("Chat \u00b7 Design review \u00b7 14 Dec 2026", memoryProvenanceSummary(mem))
            assertEquals(
                "Chat \u00b7 Design review \u00b7 5 Nov 2026",
                memoryProvenanceSummary(mem.copy(createdAt = "2026-11-05")),
            )
            assertEquals(
                "Chat \u00b7 Design review \u00b7 7 Dec 2026",
                memoryProvenanceSummary(mem.copy(createdAt = "", createdAtMs = 1796672400000L)),
            )
            assertEquals(
                "Chat \u00b7 Design review \u00b7 3d ago",
                memoryProvenanceSummary(mem.copy(createdAt = "not-a-date")),
            )
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
            assertEquals(
                "Chat \u00b7 Design review \u00b7 15 Dec 2026",
                memoryProvenanceSummary(mem.copy(createdAt = "2026-12-14T15:00:00Z")),
            )
        } finally {
            TimeZone.setDefault(originalZone)
        }
    }

    @Test
    fun parseIsoTimestamp_andFormatChatTime_handleZOffsetsFractionsWhitespaceAndMalformed() {
        val utc = TimeZone.getTimeZone("UTC")
        val now = Date(1796672400000L) // 2026-12-07T19:40:00Z
        val expectedInstant = Date(1796671788000L) // 2026-12-07T19:29:48Z

        assertEquals(expectedInstant, parseIsoTimestamp("2026-12-07T19:29:48Z"))
        assertEquals(expectedInstant, parseIsoTimestamp("2026-12-07T19:29:48+00:00"))
        assertEquals(expectedInstant, parseIsoTimestamp("2026-12-07T19:29:48.830326Z"))
        assertEquals(expectedInstant, parseIsoTimestamp("2026-12-07T19:29:48.830326+00:00"))
        assertEquals(expectedInstant, parseIsoTimestamp("2026-12-08T00:59:48.123456+05:30"))
        assertEquals(expectedInstant, parseIsoTimestamp("  2026-12-07T19:29:48.830326Z \n"))
        assertNull(parseIsoTimestamp(""))
        assertNull(parseIsoTimestamp("   "))
        assertNull(parseIsoTimestamp("not-a-timestamp"))

        assertEquals("7:29 PM", formatChatTime("  2026-12-07T19:29:48.830326Z  ", now, utc))
        assertEquals("7:29 PM", formatChatTime("  2026-12-07T19:29:48+00:00  ", now, utc))
        assertEquals("  not-a-timestamp  ", formatChatTime("  not-a-timestamp  ", now, utc))
        assertEquals("", formatChatTime("", now, utc))
    }

    @Test
    fun benchmark1000Rows_runsQuickly() {
        val utc = TimeZone.getTimeZone("UTC")
        val now = Date(1796672400000L)
        val channelUuid = "123e4567-e89b-12d3-a456-426614174000"
        val rows =
            List(1_000) { i ->
                ConversationItem(
                    id = "c-$i",
                    title = if (i % 3 == 0) "Dua" else "Conversation $i",
                    lastMessagePreview =
                        "## **Summary $i:** *check* `code_$i` (2 * 3) " +
                            "[Doc](dua://canvas/art_$i) [Ch](dua://channel/$channelUuid)",
                    lastMessageAt =
                        when (i % 3) {
                            0 -> "2026-12-07T19:29:48.830326+00:00"
                            1 -> "2026-12-02T12:25:43.120Z"
                            else -> "2025-01-03T08:00:00+00:00"
                        },
                )
            }
        val memories =
            List(1_000) { i ->
                MemoryItem(
                    id = "m-$i",
                    title = "Fact $i",
                    summary = "",
                    timestamp = "Today",
                    category = "Note",
                    sourceType = if (i % 2 == 0) "chat" else "task",
                    sourceLabel = "Source $i",
                    createdAt = "2026-12-14T10:15:30.830326Z",
                )
            }
        // Warm up JIT.
        rows.take(100).forEach {
            row(it)
            formatChatTime(it.lastMessageAt, now, utc)
        }
        memories.take(100).forEach { memoryProvenanceSummary(it) }

        val startNs = System.nanoTime()
        var checksum = 0
        rows.forEach {
            val (t, s) = row(it)
            val tm = formatChatTime(it.lastMessageAt, now, utc)
            checksum += t.length + s.length + tm.length
        }
        val homeMs = (System.nanoTime() - startNs) / 1_000_000.0

        val memStartNs = System.nanoTime()
        memories.forEach {
            checksum += memoryProvenanceSummary(it)?.length ?: 0
        }
        val memMs = (System.nanoTime() - memStartNs) / 1_000_000.0

        println("BENCHMARK_AFTER home_1000_ms=$homeMs memory_1000_ms=$memMs checksum=$checksum")
        assertTrue(checksum > 0)
    }
}
