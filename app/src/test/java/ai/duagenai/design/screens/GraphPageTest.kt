package ai.duagenai.design.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/* ============================================================================
 *  GraphPageTest — the page contract, pinned
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  v40 fixed two bugs that were INVISIBLE from Kotlin: the page's tap handler
 *  called the engine's synchronous `nodeAt`, which returns -1 for every point
 *  once the canvas is transferred to the worker (so taps were silently lost),
 *  and nothing ever called `fit()`, so a graph whose layout settled away from
 *  the origin was drawn off-screen (a blank canvas with a running engine).
 *
 *  Both live in the generated HTML, which no Kotlin type can check. These
 *  assertions pin the exact strings that make them work, so a later edit that
 *  drops the async tap path or the fit loop fails here instead of on a device.
 * ==========================================================================*/

class GraphPageTest {

    private val html = GraphBridgePayload.html()

    @Test
    fun thePageLoadsTheRealEngineFromAssets() {
        assertTrue(
            "the page must load the project's own engine, not a second one",
            html.contains("graph-engine/graph-main.js"),
        )
        assertTrue(
            "the worker must be named with its asset folder or it 404s",
            html.contains("graph-engine/force-worker.js"),
        )
    }

    @Test
    fun theTapHandlerUsesTheAsyncHitTest() {
        // The sync nodeAt cannot see positions once the canvas is offscreen.
        assertTrue(
            "the tap handler must prefer nodeAtAsync (offscreen-safe)",
            html.contains("nodeAtAsync"),
        )
        assertTrue(
            "the sync nodeAt must remain as the main-thread fallback",
            html.contains("controller.nodeAt("),
        )
    }

    @Test
    fun thePageFitsTheGraphAfterLoading() {
        assertTrue("the page must call fit()", html.contains("controller.fit()"))
        assertTrue(
            "the fit must wait for the layout to settle, not fire on a fixed timer",
            html.contains("stats().alpha"),
        )
        assertTrue(
            "the layout must be frozen once settled, or the fit goes stale",
            html.contains("controller.pause()"),
        )
    }

    @Test
    fun thePageStillReportsEngineFailures() {
        assertTrue(
            "a missing engine must reach onEngineError, or the canvas stays blank",
            html.contains("onEngineError"),
        )
        assertTrue(
            "the script tag must carry an onerror handler",
            html.contains("graph-main.js failed to load"),
        )
    }

    @Test
    fun thePageDoesNotReimplementTheEngine() {
        // A second physics implementation is the failure this whole file guards
        // against: the page must only wire, never simulate.
        assertFalse(
            "the page must not contain its own force simulation",
            html.contains("requestAnimationFrame") && html.contains("repulsion"),
        )
    }
}
