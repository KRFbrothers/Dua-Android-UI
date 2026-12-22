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
        // The nav pill follows the Dua Warm 5 palette:
        // DuagenAIGreenSoft (#DDF3E5) fill and DuagenAIGreenInk (#066A3B) content.
        assertEquals(Color(0xFFDDF3E5), TeamilyLightPalette.navSelected)
        assertEquals(Color(0xFF066A3B), TeamilyLightPalette.navSelectedContent)
    }

    @Test
    fun dark_navPill_usesBrandSoftDarkAndEmberText() {
        assertEquals(Color(0xFF235039), TeamilyDarkPalette.navSelected)
        assertEquals(Color(0xFFA2E4B6), TeamilyDarkPalette.navSelectedContent)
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
        // Dua Warm 5 dark muted (#323B36), DuagenAIHeroFill.
        assertEquals(Color(0xFF323B36), TeamilyDarkPalette.cardHeroColor)
    }

    @Test
    fun summaryCard_usesBrandSoftTokensInBothThemes() {
        // The Tool & Skill Configuration card uses its own userBubble/soft fill,
        // separate from the neutral hero-card surface.
        assertEquals(Color(0xFFDDF3E5), TeamilyLightPalette.cardSummaryColor)
        assertEquals(Color(0xFF235039), TeamilyDarkPalette.cardSummaryColor)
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
        assertEquals(Color(0xFFF6F8F5), p.bgCanvas)
        assertEquals(Color(0xFFFFFFFF), p.bgSurface)
        assertEquals(Color(0xFFEEF2EF), p.bgElevated)
        assertEquals(Color(0xFFEEF2EF), p.bgLayerBase)
        assertEquals(Color(0xBDFFFFFF), p.bgGlass)
        assertEquals(Color(0xFF182B23), p.textPrimary)
        assertEquals(Color(0xFF59625D), p.textSecondary)
        assertEquals(Color(0xFFE3EAE6), p.border)
        assertEquals(Color(0xFF7A867E), p.borderStrong)
        assertEquals(Color(0xFF087C45), p.accent)
        assertEquals(Color(0xFFDDF3E5), p.accentSoft)
        assertEquals(Color(0xFF066A3B), p.accentText)
        assertEquals(Color(0xFF5BD190), p.accentHover)
        assertEquals(Color(0xFF17201B), p.actionBlack)
        assertEquals(Color(0xFFFFFFFF), p.onAction)
        assertEquals(Color(0xFF8A5F00), DuagenAIWarning)
        assertEquals(Color(0xFFB3261E), DuagenAIError)
    }

    @Test
    fun darkPalette_matchesCharcoalAndEmberTokens() {
        val p = TeamilyDarkPalette
        assertEquals(Color(0xFF1D2120), p.bgCanvas)
        assertEquals(Color(0xFF282E2C), p.bgSurface)
        assertEquals(Color(0xFF323B36), p.bgElevated)
        assertEquals(Color(0xFF323B36), p.cardHeroColor)
        assertEquals(Color(0xB8282E2C), p.bgGlass)
        assertEquals(Color(0xFFF7F9F7), p.textPrimary)
        assertEquals(Color(0xFFB4BFB8), p.textSecondary)
        assertEquals(Color(0xFF087C45), p.accent)
        assertEquals(Color(0xFF7A867E), p.borderStrong)
        assertEquals(Color(0xFF235039), p.accentSoft)
        assertEquals(Color(0xFFA2E4B6), p.accentText)
        assertEquals(Color(0xFFFFFFFF), p.accentContrast)
        assertEquals(Color(0xFFCBE7D2), p.actionBlack)
        assertEquals(Color(0xFF17201B), p.onAction)
        assertEquals(Color(0xFFF2B8B5), p.danger)
    }
}
