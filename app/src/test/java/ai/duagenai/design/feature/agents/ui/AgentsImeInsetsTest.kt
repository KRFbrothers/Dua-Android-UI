package ai.duagenai.design.feature.agents.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [agentsContentBottomPx] is the inset math behind Agents search: the
 * Scaffold zeroes system-bar insets, the dock already consumes the
 * navigation bar, and the keyboard must not be stacked on top of that dock
 * padding.
 */
class AgentsImeInsetsTest {

    @Test
    fun usesDockPadding_whenImeIsClosed() {
        // The dock's measured height already includes navigation-bar padding.
        assertEquals(
            180,
            agentsContentBottomPx(
                imeBottomPx = 0,
                navigationBarBottomPx = 48,
                scaffoldInnerBottomPx = 180,
            ),
        )
    }

    @Test
    fun usesIme_whenTheKeyboardIsTallerThanTheDock() {
        assertEquals(
            320,
            agentsContentBottomPx(
                imeBottomPx = 320,
                navigationBarBottomPx = 48,
                scaffoldInnerBottomPx = 180,
            ),
        )
    }

    @Test
    fun usesNavigationBar_whenThereIsNoDockAndImeIsClosed() {
        assertEquals(
            48,
            agentsContentBottomPx(
                imeBottomPx = 0,
                navigationBarBottomPx = 48,
                scaffoldInnerBottomPx = 0,
            ),
        )
    }

    @Test
    fun doesNotStackImeOnTopOfDockPadding() {
        assertEquals(
            320,
            agentsContentBottomPx(
                imeBottomPx = 320,
                navigationBarBottomPx = 48,
                scaffoldInnerBottomPx = 180,
            ),
        )
    }
}
