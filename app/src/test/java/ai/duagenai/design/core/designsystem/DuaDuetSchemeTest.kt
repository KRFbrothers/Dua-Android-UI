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
        assertEquals(Color(0xFF1C1917), s.secondary)
        assertEquals(Color(0xFFFFFFFF), s.onSecondary)
        assertEquals(Color(0xFFECE8E1), s.secondaryContainer)
        assertEquals(Color(0xFF0A6B6B), s.tertiary)
        assertEquals(Color(0xFFFFFFFF), s.onTertiary)
        assertEquals(Color(0xFFF1EBE3), s.surfaceVariant)
        assertEquals(Color(0xFF857D73), s.outline)
        assertEquals(Color(0xFFECE8E1), s.outlineVariant)
        assertEquals(Color(0xFFB3261E), s.error)
        assertEquals(Color(0xFFF9DEDC), s.errorContainer)
        assertEquals(Color(0xFFB3261E), s.onErrorContainer)
    }

    @Test
    fun darkScheme_matchesDuaDuetRoles() {
        val s = DuaGenAITheme.darkScheme(TeamilyDarkPalette)
        assertEquals(Color(0xFFF5F2EB), s.onPrimaryContainer)
        assertEquals(Color(0xFFF5F2EB), s.secondary)
        assertEquals(Color(0xFF1C1917), s.onSecondary)
        assertEquals(Color(0xFF2A241E), s.secondaryContainer)
        assertEquals(Color(0xFF7FD3D8), s.tertiary)
        assertEquals(Color(0xFF141210), s.onTertiary)
        assertEquals(Color(0xFF2A241E), s.surfaceVariant)
        assertEquals(Color(0xFF8E857A), s.outline)
        assertEquals(Color(0xFF332D27), s.outlineVariant)
        assertEquals(Color(0xFFF2B8B5), s.error)
        assertEquals(Color(0xFF601410), s.onError)
        assertEquals(Color(0xFF3B2220), s.errorContainer)
        assertEquals(Color(0xFFF2B8B5), s.onErrorContainer)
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
        // Search field fill: muted surface at 78% (#F1EBE3 light, #2A241E dark).
        assertEquals(Color(0xFFF1EBE3).copy(alpha = 0.78f), TeamilyLightPalette.searchFill)
        assertEquals(Color(0xFF2A241E).copy(alpha = 0.78f), TeamilyDarkPalette.searchFill)
    }

    @Test
    fun teamilyShapes_pinCentralizedComponentRadii() {
        assertEquals(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), TeamilyShapes.actionSheetTop)
        assertEquals(RoundedCornerShape(36.dp), TeamilyShapes.voiceDock)
    }

    @Test
    fun lightAccentText_andSemanticSuccess_areDistinctAndValid() {
        assertEquals(Color(0xFF7A512A), TeamilyLightPalette.accentText)
        assertEquals(Color(0xFF066A3B), DuagenAISuccess)
    }
}
