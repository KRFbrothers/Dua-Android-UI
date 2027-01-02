package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
    fun light_navPill_usesSageAndForestGreenText() {
        // The nav pill follows the Botanical Glass palette:
        // DuagenAIGreenSoft (#DCE8DF) fill and DuagenAIGreenInk (#14452F) content.
        assertEquals(Color(0xFFDCE8DF), TeamilyLightPalette.navSelected)
        assertEquals(Color(0xFF14452F), TeamilyLightPalette.navSelectedContent)
    }

    @Test
    fun dark_navPill_usesNeutralCharcoalAndEmeraldText() {
        assertEquals(Color(0xFF232629), TeamilyDarkPalette.navSelected)
        assertEquals(Color(0xFF52C488), TeamilyDarkPalette.navSelectedContent)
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
        // Smoked Graphite card (#181A1C), DuagenAIHeroFill.
        assertEquals(Color(0xFF181A1C), TeamilyDarkPalette.cardHeroColor)
    }

    @Test
    fun summaryCard_usesBrandSoftTokensInBothThemes() {
        // The Tool & Skill Configuration card uses its own userBubble/soft fill,
        // separate from the neutral hero-card surface.
        assertEquals(Color(0xFFDCE8DF), TeamilyLightPalette.cardSummaryColor)
        assertEquals(Color(0xFF232629), TeamilyDarkPalette.cardSummaryColor)
    }

    @Test
    fun userBubble_standsOutFromTheCanvas() {
        assertEquals(Color(0xFFC9DACE), TeamilyLightPalette.userBubble)
        assertEquals(Color(0xFF232629), TeamilyDarkPalette.userBubble)
        listOf(TeamilyLightPalette, TeamilyDarkPalette).forEach { p ->
            val tones = listOf(p.userBubble.luminance(), p.bgCanvas.luminance())
            val contrast = (tones.max() + 0.05f) / (tones.min() + 0.05f)
            assertTrue("bubble on canvas is $contrast", contrast >= 1.2f)
        }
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
    fun cardFill_isWhiteInLight_andKeepsTheDarkCard() {
        assertEquals(Color(0xFFFFFFFF), TeamilyLightPalette.cardFill)
        assertEquals(Color(0xFF232629), TeamilyDarkPalette.cardFill)
    }

    @Test
    fun lightColours_doNotReachTheDarkPalette() {
        // Shared by both themes before the light palette changed on 2 Jan 2027; dark keeps its values.
        assertEquals(Color(0xFF1F241F), TeamilyDarkPalette.tileInk)
        assertEquals(Color(0xFF1F241F), TeamilyDarkPalette.memoryTileInkDark)
        assertEquals(Color(0xFFE1EAE3), TeamilyDarkPalette.tileMint)
        assertEquals(Color(0xFFF2EFE9), TeamilyDarkPalette.greenCardInk)
    }

    @Test
    fun lightPalette_matchesBotanicalGlassTokens() {
        val p = TeamilyLightPalette
        assertEquals(Color(0xFFF3EFE6), p.bgCanvas)
        assertEquals(Color(0xFFFFFFFF), p.bgSurface)
        assertEquals(Color(0xFFF3EFE6), p.bgElevated)
        assertEquals(Color(0xFFF3EFE6), p.bgLayerBase)
        assertEquals(Color(0xB8FFFFFF), p.bgGlass)
        assertEquals(Color(0xFF1A1F1A), p.textPrimary)
        assertEquals(Color(0xFF4A524A), p.textSecondary)
        assertEquals(Color(0xFFD1C9B8), p.border)
        assertEquals(Color(0xFF6A726B), p.borderStrong)
        assertEquals(Color(0xFF14452F), p.accent)
        assertEquals(Color(0xFFDCE8DF), p.accentSoft)
        assertEquals(Color(0xFF14452F), p.accentText)
        assertEquals(Color(0xFF2D6A4F), p.accentHover)
        assertEquals(Color(0xFF14452F), p.actionBlack)
        assertEquals(Color(0xFFFFFFFF), p.onAction)
        assertEquals(Color(0xFF7A5200), DuagenAIWarning)
        assertEquals(Color(0xFFB3261E), DuagenAIError)
    }

    @Test
    fun darkPalette_matchesSmokedObsidianTokens() {
        val p = TeamilyDarkPalette
        assertEquals(Color(0xFF0E0F10), p.bgCanvas)
        assertEquals(Color(0xFF181A1C), p.bgSurface)
        assertEquals(Color(0xFF232629), p.bgElevated)
        assertEquals(Color(0xFF181A1C), p.cardHeroColor)
        assertEquals(Color(0xAD181A1C), p.bgGlass)
        assertEquals(Color(0xFFF4F2EE), p.textPrimary)
        assertEquals(Color(0xFF9A9DA1), p.textSecondary)
        assertEquals(Color(0xFF52C488), p.accent)
        assertEquals(Color(0xFF7E8287), p.borderStrong)
        assertEquals(Color(0xFF232629), p.accentSoft)
        assertEquals(Color(0xFF52C488), p.accentText)
        assertEquals(Color(0xFF0E0F10), p.accentContrast)
        assertEquals(Color(0xFFF4F2EE), p.actionBlack)
        assertEquals(Color(0xFF111314), p.onAction)
        assertEquals(Color(0xFFFFB4AB), p.danger)
    }
}
