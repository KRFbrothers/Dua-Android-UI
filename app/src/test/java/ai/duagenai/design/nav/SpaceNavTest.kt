package ai.duagenai.design.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/* ============================================================================
 *  SpaceNavTest — the Space route, on a plain JVM
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  The real nav host is not in this kit, so the dock-to-shell navigation cannot
 *  be exercised end to end here. What CAN be pinned is the part that lives in
 *  the kit: the route constant, and the fact that it is distinct from the
 *  artifacts route (reusing that constant would silently change what the
 *  Artifacts route shows).
 *
 *  The three edits to the real host are listed in `nav/NAV_HOST_PATCH.md`; this
 *  test covers the kit's half of them.
 * ==========================================================================*/

class SpaceNavTest {

    @Test
    fun `the space route is a distinct constant`() {
        assertEquals("space", SPACE_ROUTE)
        // It must NOT be the artifacts route: the artifacts route keeps rendering
        // the standalone Artifacts screen, while Space renders the shell.
        assertNotEquals("artifacts", SPACE_ROUTE)
    }

    @Test
    fun `the route is a valid path segment`() {
        // A route is used as a navigation path; it must not contain a slash or a
        // space, or the NavHost would treat it as a nested path.
        assertTrue(SPACE_ROUTE.matches(Regex("[a-z0-9_-]+")))
    }
}
