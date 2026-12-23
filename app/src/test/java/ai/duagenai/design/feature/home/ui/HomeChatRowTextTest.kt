package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.core.model.ConversationItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** Home rows: chats saved with the default "Dua" title show their message instead. */
class HomeChatRowTextTest {

    private fun row(item: ConversationItem, failed: Boolean = false) =
        homeChatRowText(item, failed = failed, failedText = "Failed", emptyText = "Tap to open")

    @Test
    fun defaultTitle_showsMessageAsTitle_andTheAppNameUnderIt() {
        val item = ConversationItem(id = "1", title = "Dua", lastMessagePreview = "Hello Dua, give me 3 tips")
        assertEquals("Hello Dua, give me 3 tips" to "Dua Gen AI", row(item))
        assertEquals("Hello Dua, give me 3 tips" to "Dua Gen AI", row(item.copy(title = "Dua Gen AI")))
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
        assertEquals("Dua Gen AI" to "Tap to open", row(item))
    }

    @Test
    fun failedSend_keepsTitle_andShowsFailure() {
        val item = ConversationItem(id = "5", title = "Dua", lastMessagePreview = "hi")
        assertEquals("Dua Gen AI" to "Failed", row(item, failed = true))
    }
}
