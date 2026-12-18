package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The Dua AI hero card and the nav bar's selected pill must be independent
 * tokens.
 *
 * They used to resolve to the same raw soft-tint constant in the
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
    fun light_navPill_isTheSoftTint() {
        // `@dua` soft tint with the Clay ink (5.37:1), owner decision 18 Dec 2026.
        assertEquals(Color(0xFFF6E3DB), TeamilyLightPalette.navSelected)
        assertEquals(Color(0xFF9A4122), TeamilyLightPalette.navSelectedContent)
    }

    @Test
    fun dark_navPill_isNeutralWithEmberLabel() {
        assertEquals(Color(0xFF45443F), TeamilyDarkPalette.navSelected)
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
    fun dark_heroCardTint_isTheDarkTint() {
        // The `@dua` dark tint: #362219.
        assertEquals(Color(0xFF362219), TeamilyDarkPalette.cardHeroColor)
    }

    @Test
    fun summaryCard_isTheSoftTint_inBothThemes() {
        // The Tool & Skill Configuration card is a different surface from the
        // hero card: it takes the plain `@dua` soft tint in each theme.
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
}
