package ai.duagenai.design.feature.search.navigation

import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.SavedMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The chat rows of Search show plain text, not the marks a reply is written with. */
class ChatResultsTest {

    private fun chat(preview: String) = ConversationItem(id = "c1", title = "Trip", lastMessagePreview = preview)

    private fun message(text: String) = SavedMessage(who = SavedMessage.AGENT, text = text, time = "")

    @Test
    fun aChatRowShowsItsLastMessageWithoutMarks() {
        val rows = chatResults(listOf(chat("## Plan\n**Day 1** in Pune")), emptyMap(), "Chat")
        assertEquals(listOf("Plan Day 1 in Pune"), rows.map { it.meta })
    }

    @Test
    fun aChatWithNothingToShowSaysChat() {
        assertEquals("Chat", chatResults(listOf(chat("")), emptyMap(), "Chat").single().meta)
        assertEquals("Chat", chatResults(listOf(chat("****")), emptyMap(), "Chat").single().meta)
    }

    @Test
    fun aMessageRowIsPlainAndOpensTheChatAtItsMessage() {
        val threads = mapOf("c1" to listOf(message("  "), message("**Day 2** in Goa")))
        val row = chatResults(listOf(chat("hi")), threads, "Chat").last()
        assertEquals("msg_c1_1", row.id)
        assertEquals("Trip", row.title)
        assertEquals("Day 2 in Goa", row.meta)
        assertEquals("in Goa", row.highlightText)
        assertEquals("c1", row.conversationId)
    }

    @Test
    fun aPreviewTheServerJoinedIntoOneLineHasNoMarksInside() {
        val rows = chatResults(listOf(chat("**TL;DR:** A story. --- ### The sea Room # 5")), emptyMap(), "Chat")
        assertEquals("TL;DR: A story. The sea Room # 5", rows.single().meta)
    }

    @Test
    fun theTextToFindIsPlainAndStandsInTheMessage() {
        listOf(
            "**TL;DR:** Thanks! What shall we do today?\n\n---\n\nPick one:" to "Thanks! What shall we do today?",
            "## Plan for the trip\n- Pune" to "Plan for the trip",
            "Spending:\n```dua-chart\n{\"type\":\"bar\",\"title\":\"A long title\"}\n```" to "Spending:",
            "hello" to "hello",
            "***" to "***"
        ).forEach { (sent, expected) ->
            assertEquals(expected, textToFind(sent))
            assertTrue(sent.contains(textToFind(sent)))
        }
    }

    @Test
    fun aLongMessageRowStaysShort() {
        val row = chatResults(emptyList(), mapOf("c1" to listOf(message("a".repeat(5_000)))), "Chat").single()
        assertEquals(140, row.meta.length)
    }
}
