package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Smart Pill's edge is its only boundary on the canvas, so it must meet
 * WCAG 2.1 non-text contrast (3:1) in both themes.
 */
class DuaOrbPaletteTest {
    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return if (la > lb) la / lb else lb / la
    }

    @Test
    fun light_pillEdge_meetsNonTextContrastOnCanvas() {
        assertTrue(contrast(DuaOrbLightPalette.pillEdge, DuagenAICanvas) >= 3.0)
    }

    @Test
    fun dark_pillEdge_meetsNonTextContrastOnCanvas() {
        assertTrue(contrast(DuaOrbDarkPalette.pillEdge, DuagenAILayerBaseDark) >= 3.0)
    }

    @Test
    fun orb_glass_isTheBrandGreen() {
        assertTrue(DuaOrbLightPalette.luminousHighlight == DuagenAIOrbBright)
        assertTrue(DuaOrbLightPalette.primaryGlass == DuagenAIOrbMid)
        assertTrue(DuaOrbLightPalette.deepCore == DuagenAIOrbDeep)
        assertTrue(DuaOrbLightPalette.dotBack == DuagenAIOrbDotSoft)
        assertTrue(DuaOrbLightPalette.dotFront == DuagenAIOrbDotLight)
        // Dark orb highlight is orbBright (#7DE0AA).
        assertTrue(DuaOrbDarkPalette.luminousHighlight == DuagenAIOrbBrightDark)
        assertTrue(DuaOrbDarkPalette.primaryGlass == DuagenAIOrbMidDark)
        assertTrue(DuaOrbDarkPalette.deepCore == DuagenAIOrbDeepDark)
        assertTrue(DuaOrbDarkPalette.dotBack == DuagenAIOrbDotSoftDark)
        assertTrue(DuaOrbDarkPalette.dotFront == DuagenAIOrbDotLightDark)
    }
}
