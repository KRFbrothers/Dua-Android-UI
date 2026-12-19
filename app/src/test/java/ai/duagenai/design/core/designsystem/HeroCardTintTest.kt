package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The Dua AI hero card and the nav bar's selected pill must be independent
 * tokens.
 *
 * They used to resolve to the same raw constant (`DuagenAIGreenSoft`) in the
 * light palette, so restyling the nav pill would silently repaint the hero
 * card. These tests pin the separation in both themes, and pin the nav pill's
 * value so a future hero-card tweak cannot drift it.
 */
class HeroCardTintTest {

    @Test
    fun light_heroCardTint_isNotTheNavPill() {
        val p = TeamilyLightPalette
        assertNotEquals(
            "hero card fill must not equal the nav pill fill",
            p.navSelected,
            p.cardHeroColor,
        )
    }

    @Test
    fun dark_heroCardTint_isNotTheNavPill() {
        val p = TeamilyDarkPalette
        assertNotEquals(
            "hero card fill must not equal the nav pill fill",
            p.navSelected,
            p.cardHeroColor,
        )
    }

    @Test
    fun light_navPill_usesBrandSoftAndClayText() {
        // The nav pill follows the Aibo Paper-Minimalist + Brand Clay palette:
        // DuagenAIGreenSoft (#F6E3DB) fill and DuagenAIGreenInk (#C0502B) content.
        assertEquals(Color(0xFFF6E3DB), TeamilyLightPalette.navSelected)
        assertEquals(Color(0xFFC0502B), TeamilyLightPalette.navSelectedContent)
    }

    @Test
    fun dark_navPill_usesBrandSoftDarkAndEmberText() {
        assertEquals(Color(0xFF362219), TeamilyDarkPalette.navSelected)
        assertEquals(Color(0xFFFFA359), TeamilyDarkPalette.navSelectedContent)
    }

    @Test
    fun light_heroCardTint_isTheDedicatedToken() {
        assertEquals(DuagenAIHeroCard, TeamilyLightPalette.cardHeroColor)
    }

    @Test
    fun dark_heroCardTint_isTheDedicatedToken() {
        assertEquals(DuagenAIHeroFill, TeamilyDarkPalette.cardHeroColor)
    }

    @Test
    fun dark_heroCardTint_matchesTheReference() {
        // Aibo Paper-Minimalist dark neutral-100 (#262624), DuagenAIHeroFill.
        assertEquals(Color(0xFF262624), TeamilyDarkPalette.cardHeroColor)
    }

    @Test
    fun summaryCard_usesBrandSoftTokensInBothThemes() {
        // The Tool & Skill Configuration card uses its own Brand Soft fill,
        // separate from the neutral hero-card surface.
        // Light summary card follows DuagenAIGreenSoft in the Brand Clay palette (#F6E3DB).
        assertEquals(Color(0xFFF6E3DB), TeamilyLightPalette.cardSummaryColor)
        assertEquals(Color(0xFF362219), TeamilyDarkPalette.cardSummaryColor)
    }

    @Test
    fun summaryCard_isNotTheHeroCard() {
        assertNotEquals(
            "the summary card must not follow the hero card's tint",
            TeamilyLightPalette.cardHeroColor,
            TeamilyLightPalette.cardSummaryColor,
        )
    }

    @Test
    fun lightPalette_matchesPaperAndClayTokens() {
        val p = TeamilyLightPalette
        assertEquals(Color(0xFFFAF9F5), p.bgCanvas)
        assertEquals(Color(0xFFFFFFFF), p.bgSurface)
        assertEquals(Color(0xFFF5F5F5), p.bgElevated)
        assertEquals(Color(0xFFECEAE7), p.bgLayerBase)
        assertEquals(Color(0xF0FFFFFF), p.bgGlass)
        assertEquals(Color(0xFF141413), p.textPrimary)
        assertEquals(Color(0xFF727278), p.textSecondary)
        assertEquals(Color(0xFFE3DACC), p.border)
        assertEquals(Color(0xFF9A8F7F), p.borderStrong)
        assertEquals(Color(0xFFD97757), p.accent)
        assertEquals(Color(0xFFF6E3DB), p.accentSoft)
        assertEquals(Color(0xFFC0502B), p.accentText)
        assertEquals(Color(0xFFFFA359), p.accentHover)
        assertEquals(Color(0xFF141413), p.actionBlack)
        assertEquals(Color(0xFF8A6A00), DuagenAIWarning)
        assertEquals(Color(0xFFB3262E), DuagenAIError)
    }

    @Test
    fun darkPalette_matchesCharcoalAndEmberTokens() {
        val p = TeamilyDarkPalette
        assertEquals(Color(0xFF141413), p.bgCanvas)
        assertEquals(Color(0xFF1E1E1C), p.bgSurface)
        assertEquals(Color(0xFF262624), p.bgElevated)
        assertEquals(Color(0xFF262624), p.cardHeroColor)
        assertEquals(Color(0xEB1E1E1C), p.bgGlass)
        assertEquals(Color(0xFFFAF9F5), p.textPrimary)
        assertEquals(Color(0xFFADADB1), p.textSecondary)
        assertEquals(Color(0xFFD97757), p.accent)
        assertEquals(Color(0xFF696964), p.borderStrong)
        assertEquals(Color(0xFF362219), p.accentSoft)
        assertEquals(Color(0xFFFFA359), p.accentText)
        assertEquals(Color(0xFF141413), p.accentContrast)
        assertEquals(Color(0xFFFAF9F5), p.actionBlack)
        assertEquals(Color(0xFFFF9A9A), p.danger)
    }
}
