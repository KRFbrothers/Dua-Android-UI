package ai.duagenai.design.feature

import ai.duagenai.design.core.ui.DuaFeatures
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.FRIEND_GROUP_AGENT_ID
import ai.duagenai.design.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.feature.home.HomeFilter
import ai.duagenai.design.feature.home.visibleHomeConversations
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Dua AI's chats stay on its own screen: the Chats list never shows them. */
class HomeConversationsFilterTest {

    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    private val chats = listOf(
        ConversationItem(id = "dua", title = "Help me make a new artifact", agentId = OFFICIAL_AGENT_ID),
        ConversationItem(id = "agent", title = "Research notes", agentId = "writer-agent"),
        ConversationItem(id = "group", title = "Family", agentId = FRIEND_GROUP_AGENT_ID),
    )

    @Test
    fun duaAiChatsAreHiddenInEveryFilter() {
        for (filter in HomeFilter.entries) {
            val ids = visibleHomeConversations(chats, "", filter).map { it.id }
            assertEquals("filter $filter", false, "dua" in ids)
        }
        assertEquals(listOf("agent", "group"), visibleHomeConversations(chats, "", HomeFilter.All).map { it.id })
    }
}
