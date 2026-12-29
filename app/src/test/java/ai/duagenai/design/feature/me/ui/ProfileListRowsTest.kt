package ai.duagenai.design.feature.me.ui

import ai.duagenai.design.core.common.artifactTime
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.profileAgentRows
import ai.duagenai.design.core.model.profileArtifactRows
import ai.duagenai.design.core.model.profileChatRows
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date
import java.util.TimeZone

class ProfileListRowsTest {
    @Test
    fun chatRowsAndCountUseRealConversationData() {
        val conversations =
            listOf(
                ConversationItem(id = "chat-1", title = "Research", lastMessagePreview = "Find recent papers"),
                ConversationItem(id = "chat-2", title = "Planning", lastMessagePreview = "Next week's schedule"),
            )

        val rows = profileChatRows(conversations)

        assertEquals(2, rows.size)
        assertEquals(listOf("chat-1", "chat-2"), rows.map { it.id })
        assertEquals(listOf("Research", "Planning"), rows.map { it.title })
    }

    @Test
    fun artifactRowsAndCountUseRealArtifactData() {
        val artifacts =
            listOf(
                ArtifactItem(
                    id = "artifact-1",
                    title = "Launch plan",
                    type = "Document",
                    timestamp = "Today",
                    sizeBytes = 120,
                ),
                ArtifactItem(
                    id = "artifact-2",
                    title = "Dashboard",
                    type = "Webpage",
                    timestamp = "Yesterday",
                    sizeBytes = 240,
                ),
            )

        val rows = profileArtifactRows(artifacts)

        assertEquals(2, rows.size)
        assertEquals(listOf("artifact-1", "artifact-2"), rows.map { it.id })
        assertEquals(listOf("Launch plan", "Dashboard"), rows.map { it.title })
        assertEquals(listOf("Document", "Webpage"), rows.map { it.subtitle })
        assertEquals(listOf("Today", "Yesterday"), rows.map { it.meta })
    }

    /** "Just now" is saved with a canvas and never changes: a nine-day-old one still said it. */
    @Test
    fun aCanvasShowsWhenItWasMadeNotItsStoredJustNow() {
        val now = Date(1_797_962_400_000L) // 2026-12-22T18:00:00Z
        val utc = TimeZone.getTimeZone("UTC")

        fun time(
            createdAt: String,
            stored: String = "Just now",
        ) = artifactTime(
            ArtifactItem(
                id = "a",
                title = "Snapshot",
                type = "Document",
                timestamp = stored,
                sizeBytes = 1,
                createdAt = createdAt,
            ),
            now,
            utc,
        )

        assertEquals("13 Dec", time("2026-12-13T03:30:00.123456+00:00"))
        assertEquals("5:55 PM", time("2026-12-22T17:55:00+00:00"))
        assertEquals("30 Nov 2025", time("2025-11-30T10:00:00+00:00"))
        assertEquals("", time(""))
        assertEquals("Yesterday", time("", stored = "Yesterday"))
    }

    @Test
    fun profileAgentRowsUsesProvidedFallbackSubtitleWhenDescriptionIsBlank() {
        val agents =
            listOf(
                AgentItem(id = "a1", name = "Writer", description = "Drafts notes"),
                AgentItem(id = "a2", name = "Helper", description = "   "),
            )
        val rows = profileAgentRows(agents, fallbackSubtitle = "Custom fallback")
        assertEquals(listOf("Drafts notes", "Custom fallback"), rows.map { it.subtitle })

        val legacyRows = profileAgentRows(listOf("LocalBot"), fallbackSubtitle = "Custom fallback")
        assertEquals("Custom fallback", legacyRows.last().subtitle)
    }
}
