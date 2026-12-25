package ai.duagenai.design.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the Material roles and shapes ported from Dua-Duet `ui/theme/Theme.kt`
 * (`buildLightColorScheme`, `buildDarkColorScheme`, `DuaShapes`).
 */
class DuaDuetSchemeTest {

    @Test
    fun lightScheme_matchesDuaDuetRoles() {
        val s = DuaGenAITheme.lightScheme(TeamilyLightPalette)
        assertEquals(Color(0xFF14452F), s.secondary)
        assertEquals(Color(0xFFFAF8F3), s.onSecondary)
        assertEquals(Color(0xFFE2DDD2), s.secondaryContainer)
        assertEquals(Color(0xFF0A6B6B), s.tertiary)
        assertEquals(Color(0xFFFAF8F3), s.onTertiary)
        assertEquals(Color(0xFFEFEBE1), s.surfaceVariant)
        assertEquals(Color(0xFF717973), s.outline)
        assertEquals(Color(0xFFE2DDD2), s.outlineVariant)
        assertEquals(Color(0xFFB3261E), s.error)
        assertEquals(Color(0xFFF9DEDC), s.errorContainer)
        assertEquals(Color(0xFFB3261E), s.onErrorContainer)
    }

    @Test
    fun darkScheme_matchesDuaDuetRoles() {
        val s = DuaGenAITheme.darkScheme(TeamilyDarkPalette)
        assertEquals(Color(0xFFF4F2EE), s.onPrimaryContainer)
        assertEquals(Color(0xFFF4F2EE), s.secondary)
        assertEquals(Color(0xFF111314), s.onSecondary)
        assertEquals(Color(0xFF232629), s.secondaryContainer)
        assertEquals(Color(0xFF7FD3D8), s.tertiary)
        assertEquals(Color(0xFF0E0F10), s.onTertiary)
        assertEquals(Color(0xFF232629), s.surfaceVariant)
        assertEquals(Color(0xFF7E8287), s.outline)
        assertEquals(Color(0xFF2A2D31), s.outlineVariant)
        assertEquals(Color(0xFFFFB4AB), s.error)
        assertEquals(Color(0xFF690005), s.onError)
        assertEquals(Color(0xFF3B2220), s.errorContainer)
        assertEquals(Color(0xFFFFB4AB), s.onErrorContainer)
    }

    @Test
    fun materialShapes_matchDuaDuetShapes() {
        assertEquals(RoundedCornerShape(6.dp), DuagenAIMaterialShapes.extraSmall)
        assertEquals(RoundedCornerShape(7.dp), DuagenAIMaterialShapes.small)
        assertEquals(RoundedCornerShape(12.dp), DuagenAIMaterialShapes.medium)
        assertEquals(RoundedCornerShape(20.dp), DuagenAIMaterialShapes.large)
        assertEquals(RoundedCornerShape(22.dp), DuagenAIMaterialShapes.extraLarge)
    }

    @Test
    fun searchFill_matchesDuaDuetSearchField() {
        // Search field fill: muted surface at 78% (#EFEBE1 light, #232629 dark).
        assertEquals(Color(0xFFEFEBE1).copy(alpha = 0.78f), TeamilyLightPalette.searchFill)
        assertEquals(Color(0xFF232629).copy(alpha = 0.78f), TeamilyDarkPalette.searchFill)
    }

    @Test
    fun teamilyShapes_pinCentralizedComponentRadii() {
        assertEquals(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), TeamilyShapes.actionSheetTop)
        assertEquals(RoundedCornerShape(36.dp), TeamilyShapes.voiceDock)
    }

    @Test
    fun lightAccentText_andSemanticSuccess_areDistinctAndValid() {
        assertEquals(Color(0xFF14452F), TeamilyLightPalette.accentText)
        assertEquals(Color(0xFF066A3B), DuagenAISuccess)
    }
}
