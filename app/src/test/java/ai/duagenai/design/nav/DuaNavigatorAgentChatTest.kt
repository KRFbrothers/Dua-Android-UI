package ai.duagenai.design.nav

import ai.duagenai.design.core.common.AGENT_CHAT_PREFIX
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.serverConversationId
import ai.duagenai.design.core.model.ConversationItem
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** One agent can have several chats (owner decision 31 Dec 2026): which one an agent opens. */
class DuaNavigatorAgentChatTest {
    private val navigator = DuaNavigator(NavBackStack<NavKey>(DuaNavKey.Home))
    private val chats =
        listOf(
            ConversationItem(id = "old", title = "Old", agentId = "writer", lastMessageAt = "2026-12-01T10:00:00Z"),
            ConversationItem(id = "new", title = "New", agentId = "writer", lastMessageAt = "2026-12-30T10:00:00Z"),
        )

    private fun openedChat() = navigator.currentKey as DuaNavKey.Chat

    @Test
    fun anAgentOpensItsNewestChat() {
        navigator.openAgentChat("writer", "Writer", chats)
        assertEquals(DuaNavKey.Chat(chatId = "new", title = "Writer"), openedChat())
    }

    @Test
    fun startNewAlwaysMakesAnotherChatWithThatAgent() {
        navigator.openAgentChat("writer", "Writer", chats, startNew = true)
        val first = openedChat()
        assertTrue(first.chatId.startsWith(AGENT_CHAT_PREFIX))
        assertEquals(first.chatId.removePrefix(AGENT_CHAT_PREFIX), serverConversationId(first.chatId))
        assertEquals("writer", first.agentId)
        assertTrue(first.isNew)

        navigator.openAgentChat("writer", "Writer", chats, startNew = true)
        assertNotEquals(first.chatId, openedChat().chatId)
    }

    @Test
    fun anAgentWithNoChatYetGetsANewOne() {
        navigator.openAgentChat("sql", "SQL", chats)
        assertEquals("sql", openedChat().agentId)
    }

    @Test
    fun theOfficialAgentKeepsItsOneThread() {
        navigator.openAgentChat(OFFICIAL_AGENT_ID, "Dua", chats, startNew = true)
        assertEquals(DuaNavKey.Chat(chatId = OFFICIAL_AGENT_ID, title = "Dua"), openedChat())
    }
}
