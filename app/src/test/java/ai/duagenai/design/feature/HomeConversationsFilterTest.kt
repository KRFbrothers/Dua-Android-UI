package ai.duagenai.design.feature

import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.feature.home.HomeFilter
import ai.duagenai.design.feature.home.visibleHomeConversations
import org.junit.Assert.assertEquals
import org.junit.Test

/** Dua AI's chats stay on its own screen: the Chats list never shows them. */
class HomeConversationsFilterTest {

    private val chats = listOf(
        ConversationItem(id = "dua", title = "Help me make a new artifact", agentId = OFFICIAL_AGENT_ID),
        ConversationItem(id = "agent", title = "Research notes", agentId = "writer-agent"),
        ConversationItem(id = "team", title = "Launch team", agentId = "team-agent", isGroup = true, pinned = true),
    )

    @Test
    fun duaAiChatsAreHiddenInEveryFilter() {
        for (filter in HomeFilter.entries) {
            val ids = visibleHomeConversations(chats, "", filter).map { it.id }
            assertEquals("filter $filter", false, "dua" in ids)
        }
        assertEquals(listOf("agent", "team"), visibleHomeConversations(chats, "", HomeFilter.All).map { it.id })
        assertEquals(listOf("agent", "team"), visibleHomeConversations(chats, "", HomeFilter.Agents).map { it.id })
        assertEquals(listOf("team"), visibleHomeConversations(chats, "", HomeFilter.Pinned).map { it.id })
    }
}
