package ai.duagenai.design.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The Dua Work hero card and the nav bar's selected pill must be independent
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
    fun light_navPill_isUnchanged() {
        // The nav pill must render exactly as before this refactor.
        assertEquals(Color(0xFFDDF3E5), TeamilyLightPalette.navSelected)
        assertEquals(Color(0xFF066A3B), TeamilyLightPalette.navSelectedContent)
    }

    @Test
    fun dark_navPill_isUnchanged() {
        assertEquals(Color(0xFF545A56), TeamilyDarkPalette.navSelected)
        assertEquals(Color(0xFFF7F9F7), TeamilyDarkPalette.navSelectedContent)
    }

    @Test
    fun light_heroCardTint_isTheDedicatedToken() {
        assertEquals(DuagenAIHeroCard, TeamilyLightPalette.cardHeroColor)
    }

    @Test
    fun dark_heroCardTint_isTheDedicatedToken() {
        assertEquals(DuagenAIHeroCardDark, TeamilyDarkPalette.cardHeroColor)
    }

    @Test
    fun dark_heroCardTint_keepsItsPreviousValue() {
        // Refactor, not redesign: the dark card must look exactly as before.
        assertEquals(Color(0xFF1E3A2B), TeamilyDarkPalette.cardHeroColor)
    }

    @Test
    fun summaryCard_keepsItsOldValue_inBothThemes() {
        // The Tool & Skill Configuration card is a different surface. Splitting
        // it off the hero token must not change how it renders.
        assertEquals(Color(0xFFDDF3E5), TeamilyLightPalette.cardSummaryColor)
        assertEquals(Color(0xFF1E3A2B), TeamilyDarkPalette.cardSummaryColor)
    }

    @Test
    fun summaryCard_isNotTheHeroCard() {
        assertNotEquals(
            "the summary card must not follow the hero card's tint",
            TeamilyLightPalette.cardHeroColor,
            TeamilyLightPalette.cardSummaryColor,
        )
    }
}
