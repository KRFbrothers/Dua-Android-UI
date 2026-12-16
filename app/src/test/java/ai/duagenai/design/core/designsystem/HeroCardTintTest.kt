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
    fun light_navPill_isUnchanged() {
        // Synced with Aibo Paper-Minimalist + Brand Clay (DuagenAIGreenSoft / DuagenAIGreenInk).
        assertEquals(Color(0xFFF6E3DB), TeamilyLightPalette.navSelected)
        assertEquals(Color(0xFFC0502B), TeamilyLightPalette.navSelectedContent)
    }

    @Test
    fun dark_navPill_isUnchanged() {
        assertEquals(Color(0xFF545A56), TeamilyDarkPalette.navSelected)
        assertEquals(Color(0xFFC1F0CE), TeamilyDarkPalette.navSelectedContent)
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
        // Synced with Aibo Paper-Minimalist dark neutral-100 (--color-neutral-100 dark: #262624).
        assertEquals(Color(0xFF262624), TeamilyDarkPalette.cardHeroColor)
    }

    @Test
    fun summaryCard_keepsItsOldValue_inBothThemes() {
        // Synced with Aibo Paper-Minimalist soft clay surface in light (#F6E3DB)
        // and dark neutral-200 (#3A3A37) / brand soft dark.
        assertEquals(Color(0xFFF6E3DB), TeamilyLightPalette.cardSummaryColor)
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
