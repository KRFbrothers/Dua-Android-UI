package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Floating chrome (dock, composer, expanded Smart Pill) is a translucent glass
 * fill over the canvas. Text on it must still meet WCAG 2.1 AA (4.5:1) in both
 * themes once the glass is composited over the canvas.
 */
class FrostedChromeTest {

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return if (la > lb) la / lb else lb / la
    }

    @Test
    fun light_inkOnGlass_meetsAA() {
        val p = TeamilyLightPalette
        val glass = p.bgGlass.compositeOver(p.bgCanvas)
        assertTrue(contrast(p.textPrimary, glass) >= 4.5)
    }

    @Test
    fun dark_inkOnGlass_meetsAA() {
        val p = TeamilyDarkPalette
        val glass = p.bgGlass.compositeOver(p.bgCanvas)
        assertTrue(contrast(p.textPrimary, glass) >= 4.5)
    }

    @Test
    fun chromeShadow_isTheSoftFourDpLift() {
        assertEquals(4.dp, DuaGenAISizes().chromeShadow)
    }

    @Test
    fun smartPill_shadowAndPadding_matchDuaDuet() {
        assertEquals(6.dp, DuaGenAISizes().pillShadow)
        assertEquals(10.dp, DuaGenAISizes().pillShadowDark)
        assertEquals(9.dp, DuaGenAISpacing().s9)
        assertEquals(15.dp, DuaGenAISpacing().s15)
    }

    @Test
    fun glassFallbacks_andChromeActive_matchPrototype() {
        assertEquals(Color(0xBDFFFFFF), TeamilyLightPalette.bgGlass)
        assertEquals(Color(0xEBFFFFFF), TeamilyLightPalette.bgGlassSafe)
        assertEquals(Color(0xF5FFFFFF), TeamilyLightPalette.bgGlassA11y)
        assertEquals(Color(0xCCE3EAE6), TeamilyLightPalette.chromeActive)
        assertEquals(Color(0xB8282E2C), TeamilyDarkPalette.bgGlass)
        assertEquals(Color(0xEB282E2C), TeamilyDarkPalette.bgGlassSafe)
        assertEquals(Color(0xF5282E2C), TeamilyDarkPalette.bgGlassA11y)
        assertEquals(Color(0xE0323B36), TeamilyDarkPalette.chromeActive)
    }
}
