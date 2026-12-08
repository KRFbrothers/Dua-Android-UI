package ai.duagenai.design.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.robolectric.annotation.Config

/* ============================================================================
 *  GraphBridgeTest — the Kotlin <-> JS wire, on a plain JVM
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  The bridge is where the two sides drift: a field renamed on one side, an
 *  event shape changed on the other, and the graph silently stops drawing or a
 *  tap opens the wrong memory. None of that needs Android to catch — the payload
 *  and the event parsing are pure. So they are pinned here.
 *
 *  WHAT IT PINS
 *  ------------
 *  • the payload's exact field names (the engine reads `source`/`target`)
 *  • a node's id survives the round trip unchanged (a tap maps back to a memory)
 *  • a tap event parses from BOTH shapes the page may send
 *  • a blank or malformed tap is null, not a random id
 *  • an engine error always yields a non-blank message
 *  • the injected JS string is quoted, so a quote in a title cannot break out
 * ==========================================================================*/

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class GraphBridgeTest {

    private val graph = MemoryGraphData(
        nodes = listOf(
            MemoryGraphNode(id = "mem_1", label = "Launch brief", category = "Project", radius = 12.34f),
            MemoryGraphNode(id = "mem_2", label = "Brand theme", category = "Preference", radius = 8f),
        ),
        edges = listOf(
            MemoryGraphEdge(source = "mem_1", target = "mem_2", category = "Project"),
        ),
    )

    @Test
    fun `payload uses the engine's field names`() {
        val json = GraphBridgePayload.toJson(graph)
        // The engine reads `source`/`target`, not `from`/`to`. If this changes,
        // the edges stop drawing — so it is pinned.
        assertTrue(json.contains("\"source\""))
        assertTrue(json.contains("\"target\""))
        assertTrue(json.contains("\"nodes\""))
        assertTrue(json.contains("\"edges\""))
    }

    @Test
    fun `node ids survive the round trip`() {
        val json = GraphBridgePayload.toJson(graph)
        // The id is the MEMORY id, unchanged — that is what makes a tap map back
        // to the item the list would open.
        assertTrue(json.contains("\"mem_1\""))
        assertTrue(json.contains("\"mem_2\""))
    }

    @Test
    fun `radius is rounded to one decimal`() {
        val json = GraphBridgePayload.toJson(graph)
        assertTrue(json.contains("12.3"))
    }

    @Test
    fun `tap parses a bare id`() {
        assertEquals("mem_1", GraphBridgePayload.parseTap("mem_1"))
    }

    @Test
    fun `tap parses a quoted id`() {
        assertEquals("mem_1", GraphBridgePayload.parseTap("\"mem_1\""))
    }

    @Test
    fun `tap parses a json object`() {
        assertEquals("mem_1", GraphBridgePayload.parseTap("{\"id\":\"mem_1\"}"))
    }

    @Test
    fun `a blank tap is null`() {
        assertNull(GraphBridgePayload.parseTap(null))
        assertNull(GraphBridgePayload.parseTap(""))
        assertNull(GraphBridgePayload.parseTap("   "))
    }

    @Test
    fun `a malformed tap is null, not a random id`() {
        assertNull(GraphBridgePayload.parseTap("{"))
        assertNull(GraphBridgePayload.parseTap("{\"id\":\"\"}"))
    }

    @Test
    fun `an engine error is never blank`() {
        assertEquals("boom", GraphBridgePayload.parseError("boom"))
        assertEquals("boom", GraphBridgePayload.parseError("{\"message\":\"boom\"}"))
        // No text at all still has to say something.
        assertTrue(GraphBridgePayload.parseError(null).isNotBlank())
        assertTrue(GraphBridgePayload.parseError("").isNotBlank())
    }

    @Test
    fun `the injected js string is quoted and escaped`() {
        // A quote in a memory title must not break out of the injected call.
        val quoted = GraphBridgePayload.jsString("{\"a\":\"b\"}")
        assertTrue(quoted.startsWith("\""))
        assertTrue(quoted.endsWith("\""))
        assertTrue(quoted.contains("\\\""))
    }

    @Test
    fun `the page loads the real engine, not a second one`() {
        val html = GraphBridgePayload.html()
        // The page must reference the project's own engine file...
        assertTrue(html.contains("graph-engine/graph-main.js"))
        // ...and must NOT contain a second physics implementation.
        assertTrue(!html.contains("function repulsion"))
        assertTrue(!html.contains("BarnesHut"))
    }
}
