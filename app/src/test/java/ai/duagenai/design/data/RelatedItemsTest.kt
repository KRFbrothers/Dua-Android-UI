package ai.duagenai.design.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/* ============================================================================
 *  RelatedItemsTest — the artifact<->memory mapping, on a plain JVM
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  The relationship is the one piece of this feature that is pure logic, and the
 *  one piece that is easy to get subtly wrong (a one-way match, a case
 *  mismatch, an empty tag matching everything). It is verified here, without
 *  Android, so the rule is pinned independently of whether the screens render.
 *
 *  WHAT IT PINS
 *  ------------
 *  • a shared tag relates the two items
 *  • BOTH directions agree — the symmetry that stops the two screens drifting
 *  • no shared tag gives an empty list (the empty state is reachable)
 *  • an untagged item relates to nothing (an empty tag is not a wildcard)
 *  • a memory's CATEGORY counts as a key
 *  • matching is case-insensitive and whitespace-trimmed
 * ==========================================================================*/

class RelatedItemsTest {

    private fun artifact(id: String, vararg tags: String) = ArtifactItem(
        id = id,
        title = "Artifact $id",
        type = "Document",
        timestamp = "2h ago",
        sizeBytes = 1024L,
        url = null,
        tags = tags.toList(),
    )

    private fun memory(id: String, category: String, vararg tags: String) = MemoryItem(
        id = id,
        title = "Memory $id",
        summary = "summary",
        timestamp = "1h ago",
        category = category,
        url = null,
        tags = tags.toList(),
    )

    @Test
    fun `a shared tag relates the two items`() {
        val a = artifact("a1", "Launch", "Deck")
        val m = memory("m1", "Project", "Launch")
        assertTrue(RelatedItems.areRelated(a, m))
        assertEquals(listOf("Launch"), RelatedItems.sharedKeys(a, m))
    }

    @Test
    fun `both directions agree`() {
        val a = artifact("a1", "Launch", "Deck")
        val m = memory("m1", "Project", "Launch")
        val artifacts = listOf(a)
        val memories = listOf(m)

        // The artifact sees the memory...
        assertEquals(listOf(m), RelatedItems.memoriesFor(a, memories))
        // ...and the memory sees the artifact. Same pair, opposite ends.
        assertEquals(listOf(a), RelatedItems.artifactsFor(m, artifacts))
    }

    @Test
    fun `no shared tag gives an empty list`() {
        val a = artifact("a1", "Finance")
        val m = memory("m1", "Project", "Launch")
        assertFalse(RelatedItems.areRelated(a, m))
        assertTrue(RelatedItems.memoriesFor(a, listOf(m)).isEmpty())
        assertTrue(RelatedItems.artifactsFor(m, listOf(a)).isEmpty())
    }

    @Test
    fun `an untagged artifact relates to nothing`() {
        val a = artifact("a1") // no tags
        val m = memory("m1", "Project", "Launch")
        assertFalse(RelatedItems.areRelated(a, m))
        assertTrue(RelatedItems.memoriesFor(a, listOf(m)).isEmpty())
    }

    @Test
    fun `a memory with only a category still relates`() {
        // The memory has no tags of its own; its CATEGORY is its key.
        val a = artifact("a1", "Finance")
        val m = memory("m1", "Finance")
        assertTrue(RelatedItems.areRelated(a, m))
        assertEquals(listOf("Finance"), RelatedItems.sharedKeys(a, m))
    }

    @Test
    fun `matching is case-insensitive and trimmed`() {
        val a = artifact("a1", "  launch ")
        val m = memory("m1", "Project", "LAUNCH")
        assertTrue(RelatedItems.areRelated(a, m))
    }

    @Test
    fun `a blank tag is not a wildcard`() {
        // Two items that both carry a blank tag must NOT be related: an empty
        // tag is the absence of a key, not a key that matches everything.
        val a = artifact("a1", "   ")
        val m = memory("m1", "Project", "")
        assertFalse(RelatedItems.areRelated(a, m))
    }

    @Test
    fun `order follows the caller's list`() {
        val a = artifact("a1", "Launch")
        val m1 = memory("m1", "Project", "Launch")
        val m2 = memory("m2", "Project", "Launch")
        // The result is in the order given, not re-sorted.
        assertEquals(listOf(m1, m2), RelatedItems.memoriesFor(a, listOf(m1, m2)))
        assertEquals(listOf(m2, m1), RelatedItems.memoriesFor(a, listOf(m2, m1)))
    }

    @Test
    fun `shared keys are distinct`() {
        // The same tag twice on the artifact must not appear twice.
        val a = artifact("a1", "Launch", "launch")
        val m = memory("m1", "Project", "Launch")
        assertEquals(listOf("Launch"), RelatedItems.sharedKeys(a, m))
    }
}
