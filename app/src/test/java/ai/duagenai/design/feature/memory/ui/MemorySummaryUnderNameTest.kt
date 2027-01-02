package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.model.MemoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The line under a memory's name is left out when it only says the name again. */
class MemorySummaryUnderNameTest {
    private val story = "TL;DR: Two stories about nature, one on a restless river and one on a patient mountain."

    private fun memory(
        text: String,
        summary: String,
    ) = MemoryItem(id = "m", title = "Title", summary = summary, timestamp = "", category = "note", text = text)

    @Test
    fun `a summary that is the start of the name is left out`() {
        assertNull(memory(story, story).summaryUnderName)
        assertNull(memory("$story\n\n---\nStory 1", "$story --- Story\u2026").summaryUnderName)
        assertNull(memory(story, "TL;DR: Two stories...").summaryUnderName)
    }

    @Test
    fun `a summary that says more stays`() {
        val more = "Sleep is best before eleven, as the owner said twice."
        assertEquals(more, memory("Sleep", more).summaryUnderName)
        assertEquals("Asleep by eleven", memory("Sleep", "Asleep by eleven").summaryUnderName)
    }

    @Test
    fun `a blank summary is left out`() {
        assertNull(memory("Sleep", " ").summaryUnderName)
    }
}
