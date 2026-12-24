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
        // The nav pill follows the Quiet Luxury palette:
        // DuagenAIGreenSoft (#F6EFE7) fill and DuagenAIGreenInk (#7A512A) content.
        assertEquals(Color(0xFFF6EFE7), TeamilyLightPalette.navSelected)
        assertEquals(Color(0xFF7A512A), TeamilyLightPalette.navSelectedContent)
    }

    @Test
    fun dark_navPill_usesBrandSoftDarkAndEmberText() {
        assertEquals(Color(0xFF2E2821), TeamilyDarkPalette.navSelected)
        assertEquals(Color(0xFFD9AE7C), TeamilyDarkPalette.navSelectedContent)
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
        // Quiet Luxury dark muted (#27282C), DuagenAIHeroFill.
        assertEquals(Color(0xFF27282C), TeamilyDarkPalette.cardHeroColor)
    }

    @Test
    fun summaryCard_usesBrandSoftTokensInBothThemes() {
        // The Tool & Skill Configuration card uses its own userBubble/soft fill,
        // separate from the neutral hero-card surface.
        assertEquals(Color(0xFFF6EFE7), TeamilyLightPalette.cardSummaryColor)
        assertEquals(Color(0xFF2E2821), TeamilyDarkPalette.cardSummaryColor)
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
        assertEquals(Color(0xFFFAF8F5), p.bgCanvas)
        assertEquals(Color(0xFFFFFFFF), p.bgSurface)
        assertEquals(Color(0xFFF1EBE3), p.bgElevated)
        assertEquals(Color(0xFFF1EBE3), p.bgLayerBase)
        assertEquals(Color(0xD9FFFFFF), p.bgGlass)
        assertEquals(Color(0xFF1C1917), p.textPrimary)
        assertEquals(Color(0xFF6B655E), p.textSecondary)
        assertEquals(Color(0xFFECE8E1), p.border)
        assertEquals(Color(0xFF857D73), p.borderStrong)
        assertEquals(Color(0xFF9C6B3B), p.accent)
        assertEquals(Color(0xFFF6EFE7), p.accentSoft)
        assertEquals(Color(0xFF7A512A), p.accentText)
        assertEquals(Color(0xFFB38252), p.accentHover)
        assertEquals(Color(0xFF1C1917), p.actionBlack)
        assertEquals(Color(0xFFFAF8F5), p.onAction)
        assertEquals(Color(0xFF8A5F00), DuagenAIWarning)
        assertEquals(Color(0xFFB3261E), DuagenAIError)
    }

    @Test
    fun darkPalette_matchesCharcoalAndEmberTokens() {
        val p = TeamilyDarkPalette
        assertEquals(Color(0xFF17181A), p.bgCanvas)
        assertEquals(Color(0xFF1F2023), p.bgSurface)
        assertEquals(Color(0xFF27282C), p.bgElevated)
        assertEquals(Color(0xFF27282C), p.cardHeroColor)
        assertEquals(Color(0xD1313236), p.bgGlass)
        assertEquals(Color(0xFFF7F6F3), p.textPrimary)
        assertEquals(Color(0xFFA5A5A8), p.textSecondary)
        assertEquals(Color(0xFFC99A66), p.accent)
        assertEquals(Color(0xFF808084), p.borderStrong)
        assertEquals(Color(0xFF2E2821), p.accentSoft)
        assertEquals(Color(0xFFD9AE7C), p.accentText)
        assertEquals(Color(0xFF17181A), p.accentContrast)
        assertEquals(Color(0xFFF7F6F3), p.actionBlack)
        assertEquals(Color(0xFF1C1917), p.onAction)
        assertEquals(Color(0xFFF2B8B5), p.danger)
    }
}
