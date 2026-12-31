package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.ConversationItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which chats Agents chats and Chat history list, and in what order. */
class HomeConversationsFilterTest {
    private val writer = AgentItem(id = "writer-agent", name = "Writer")
    private val chats =
        listOf(
            ConversationItem(id = "dua", title = "Help me make a new artifact", agentId = OFFICIAL_AGENT_ID),
            ConversationItem(id = "agent", title = "Research notes", agentId = "writer-agent"),
            ConversationItem(id = "team", title = "Launch team", agentId = "team-agent", isGroup = true, pinned = true),
        )

    private fun chat(
        id: String,
        agentId: String = "writer-agent",
        at: String = "",
        createdAt: String = "",
        pinned: Boolean = false,
        isGroup: Boolean = false,
    ) = ConversationItem(
        id = id,
        title = "Chat $id",
        agentId = agentId,
        lastMessageAt = at,
        createdAt = createdAt,
        pinned = pinned,
        isGroup = isGroup,
    )

    /** Dua AI's chats stay on its own screen: neither list ever shows them. */
    @Test
    fun duaAiChatsAreHiddenEverywhere() {
        assertEquals(listOf("agent", "team"), visibleHomeConversations(chats, "").map { it.id })
        assertEquals(listOf("team", "agent"), historyChats(chats, "", HomeFilter.All).map { it.id })
        assertEquals(listOf("team"), historyChats(chats, "", HomeFilter.Pinned).map { it.id })
    }

    @Test
    fun searchAlsoMatchesTheAgentsName() {
        assertEquals(listOf("agent"), visibleHomeConversations(chats, " writer ", listOf(writer)).map { it.id })
        assertEquals(emptyList<String>(), visibleHomeConversations(chats, "writer").map { it.id })
    }

    @Test
    fun eachKnownAgentShowsItsNewestChatAndItsPinnedOnes() {
        val list =
            listOf(
                chat("old", at = "2026-12-01T10:00:00Z"),
                chat("new", at = "2026-12-30T10:00:00Z"),
                chat("not started", createdAt = "2026-12-02T10:00:00Z"),
                chat("pinned", at = "2026-10-01T10:00:00Z", pinned = true),
                chat("group", at = "2026-11-01T10:00:00Z", isGroup = true),
                chat("unknown 1", agentId = "deleted-agent"),
                chat("unknown 2", agentId = "deleted-agent"),
            )
        assertEquals(
            listOf("new", "pinned", "group", "unknown 1", "unknown 2"),
            latestAgentChats(list, setOf("writer-agent")).map { it.id },
        )
        assertEquals("new", latestAgentChat(list, "writer-agent")?.id)
        assertNull(latestAgentChat(list, "other-agent"))
    }

    @Test
    fun historyPutsPinnedFirstThenTheNewest() {
        val list =
            listOf(
                chat("a", at = "2026-12-01T10:00:00Z"),
                chat("b", at = "2026-12-30T10:00:00Z"),
                chat("c", at = "2026-11-01T10:00:00Z", pinned = true),
            )
        assertEquals(listOf("c", "b", "a"), historyChats(list, "", HomeFilter.All).map { it.id })
    }
}
