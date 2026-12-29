package ai.duagenai.design.core.designsystem

import ai.duagenai.design.core.ui.SHIMMER_REDUCE_MOTION_MIN_ALPHA
import ai.duagenai.design.feature.agentprofile.ui.agentColors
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
    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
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
        assertEquals(Color(0xB8FAF8F3), TeamilyLightPalette.bgGlass)
        assertEquals(Color(0xE0FAF8F3), TeamilyLightPalette.bgGlassSafe)
        assertEquals(Color(0xF5FAF8F3), TeamilyLightPalette.bgGlassA11y)
        assertEquals(Color(0xB8E1EAE3), TeamilyLightPalette.chromeActive)
        assertEquals(Color(0xAD181A1C), TeamilyDarkPalette.bgGlass)
        assertEquals(Color(0xE0181A1C), TeamilyDarkPalette.bgGlassSafe)
        assertEquals(Color(0xFF181A1C), TeamilyDarkPalette.bgGlassA11y)
        assertEquals(Color(0xCC232629), TeamilyDarkPalette.chromeActive)
    }

    @Test
    fun frostedGlassFill_selectsSafeByDefault_andA11yForHighContrast() {
        assertEquals(TeamilyLightPalette.bgGlassSafe, frostedGlassFill(TeamilyLightPalette, highContrast = false))
        assertEquals(TeamilyLightPalette.bgGlassA11y, frostedGlassFill(TeamilyLightPalette, highContrast = true))
        assertEquals(TeamilyDarkPalette.bgGlassSafe, frostedGlassFill(TeamilyDarkPalette, highContrast = false))
        assertEquals(TeamilyDarkPalette.bgGlassA11y, frostedGlassFill(TeamilyDarkPalette, highContrast = true))
    }

    @Test
    fun light_secondaryInkOnGlassFallbacks_overWorstCaseInk_meetsAA() {
        val p = TeamilyLightPalette
        val safeGlass = p.bgGlassSafe.compositeOver(p.textPrimary)
        val a11yGlass = p.bgGlassA11y.compositeOver(p.textPrimary)
        assertTrue(contrast(p.textSecondary, safeGlass) >= 4.5)
        assertTrue(contrast(p.textSecondary, a11yGlass) >= 4.5)
    }

    @Test
    fun dark_secondaryInkOnGlassFallbacks_overWorstCaseInk_meetsAA() {
        val p = TeamilyDarkPalette
        val safeGlass = p.bgGlassSafe.compositeOver(p.textPrimary)
        val a11yGlass = p.bgGlassA11y.compositeOver(p.textPrimary)
        assertTrue(contrast(p.textSecondary, safeGlass) >= 4.5)
        assertTrue(contrast(p.textSecondary, a11yGlass) >= 4.5)
    }

    @Test
    fun light_bookmarkOn_usesWarningAmber_andMeetsNonTextContrast() {
        val p = TeamilyLightPalette
        assertEquals(DuagenAIWarning, p.bookmarkOn)
        assertTrue(contrast(p.bookmarkOn, p.bgCanvas) >= 4.91)
        assertTrue(contrast(p.bookmarkOn, p.bgSurface) >= 5.31)
    }

    @Test
    fun dark_accentText_meetsContrastOnDarkSurfaces() {
        val p = TeamilyDarkPalette
        assertTrue(contrast(p.accentText, p.bgElevated) >= 6.95)
        assertTrue(contrast(p.accentText, p.bgSurface) >= 7.8)
    }

    @Test
    fun borderStrong_andAccentTextBorders_meetNonTextContrast() {
        for (p in listOf(TeamilyLightPalette, TeamilyDarkPalette)) {
            assertTrue(contrast(p.borderStrong, p.bgSurface) >= 3.05)
            assertTrue(contrast(p.borderStrong, p.bgCanvas) >= 3.05)
            assertTrue(contrast(p.borderStrong, p.bgElevated) >= 3.0)
            assertTrue(contrast(p.accentText, p.bgSurface) >= 3.0)
            assertTrue(contrast(p.accentText, p.accentSoft) >= 3.0)
        }
    }

    @Test
    fun reducedMotionShimmer_secondaryText_meetsAA() {
        val light = TeamilyLightPalette
        val lightShimmer =
            light.textSecondary.copy(alpha = SHIMMER_REDUCE_MOTION_MIN_ALPHA).compositeOver(light.bgCanvas)
        assertTrue(contrast(lightShimmer, light.bgCanvas) >= 4.71)

        val dark = TeamilyDarkPalette
        val darkShimmer = dark.textSecondary.copy(alpha = SHIMMER_REDUCE_MOTION_MIN_ALPHA).compositeOver(dark.bgSurface)
        assertTrue(contrast(darkShimmer, dark.bgSurface) >= 6.40)
    }

    @Test
    fun selectedDockTab_standsOutFromTheDock_andItsGlyphIsReadable() {
        for (p in listOf(TeamilyLightPalette, TeamilyDarkPalette)) {
            val dock = p.bgGlass.compositeOver(p.bgCanvas)
            // The ring marks the selected tab, so it carries the 3:1 non-text contrast; the fill is decoration.
            assertTrue(contrast(p.borderStrong, dock) >= 3.0)
            assertTrue(contrast(p.textPrimary, p.dockActive) >= 4.5)
            assertTrue(contrast(p.textSecondary, dock) >= 4.5)
        }
    }

    @Test
    fun agentEditButtonLabel_meetsAA_inBothThemes() {
        for ((palette, dark) in listOf(TeamilyLightPalette to false, TeamilyDarkPalette to true)) {
            val colors = agentColors(palette, dark)
            assertTrue(contrast(colors.buttonInk, colors.button) >= 4.5)
        }
    }
}
