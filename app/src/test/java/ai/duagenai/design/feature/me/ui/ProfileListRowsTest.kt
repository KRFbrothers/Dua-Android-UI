package ai.duagenai.design.feature.me.ui

import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ConversationItem
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileListRowsTest {

    @Test
    fun chatRowsAndCountUseRealConversationData() {
        val conversations = listOf(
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
        val artifacts = listOf(
            ArtifactItem(id = "artifact-1", title = "Launch plan", type = "Document", timestamp = "Today", sizeBytes = 120),
            ArtifactItem(id = "artifact-2", title = "Dashboard", type = "Webpage", timestamp = "Yesterday", sizeBytes = 240),
        )

        val rows = profileArtifactRows(artifacts)

        assertEquals(2, rows.size)
        assertEquals(listOf("artifact-1", "artifact-2"), rows.map { it.id })
        assertEquals(listOf("Launch plan", "Dashboard"), rows.map { it.title })
        assertEquals(listOf("Document", "Webpage"), rows.map { it.subtitle })
    }
}