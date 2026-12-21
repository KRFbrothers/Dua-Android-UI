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
        assertEquals(Color(0xFF17201B), s.secondary)
        assertEquals(Color(0xFFFFFFFF), s.onSecondary)
        assertEquals(Color(0xFFE3EAE6), s.secondaryContainer)
        assertEquals(Color(0xFF0B4F80), s.tertiary)
        assertEquals(Color(0xFFFFFFFF), s.onTertiary)
        assertEquals(Color(0xFFEEF2EF), s.surfaceVariant)
        assertEquals(Color(0xFF7A867E), s.outline)
        assertEquals(Color(0xFFE3EAE6), s.outlineVariant)
        assertEquals(Color(0xFFB3262E), s.error)
        assertEquals(Color(0xFFFBE7E8), s.errorContainer)
        assertEquals(Color(0xFFB3262E), s.onErrorContainer)
    }

    @Test
    fun darkScheme_matchesDuaDuetRoles() {
        val s = DuaGenAITheme.darkScheme(TeamilyDarkPalette)
        assertEquals(Color(0xFFF7F9F7), s.onPrimaryContainer)
        assertEquals(Color(0xFFCBE7D2), s.secondary)
        assertEquals(Color(0xFF17201B), s.onSecondary)
        assertEquals(Color(0xFF323B36), s.secondaryContainer)
        assertEquals(Color(0xFF69B1FF), s.tertiary)
        assertEquals(Color(0xFF1D2120), s.onTertiary)
        assertEquals(Color(0xFF323B36), s.surfaceVariant)
        assertEquals(Color(0xFF7A867E), s.outline)
        assertEquals(Color(0xFF465048), s.outlineVariant)
        assertEquals(Color(0xFFFF9A9A), s.error)
        assertEquals(Color(0xFF1D2120), s.onError)
        assertEquals(Color(0xFF3A1417), s.errorContainer)
        assertEquals(Color(0xFFFF9A9A), s.onErrorContainer)
    }

    @Test
    fun materialShapes_matchDuaDuetShapes() {
        assertEquals(RoundedCornerShape(4.dp), DuagenAIMaterialShapes.extraSmall)
        assertEquals(RoundedCornerShape(6.dp), DuagenAIMaterialShapes.small)
        assertEquals(RoundedCornerShape(10.dp), DuagenAIMaterialShapes.medium)
        assertEquals(RoundedCornerShape(16.dp), DuagenAIMaterialShapes.large)
        assertEquals(RoundedCornerShape(22.dp), DuagenAIMaterialShapes.extraLarge)
    }

    @Test
    fun searchFill_matchesDuaDuetSearchField() {
        // Search field fill: muted surface at 78% (#EEF2EF light, #323B36 dark).
        assertEquals(Color(0xFFEEF2EF).copy(alpha = 0.78f), TeamilyLightPalette.searchFill)
        assertEquals(Color(0xFF323B36).copy(alpha = 0.78f), TeamilyDarkPalette.searchFill)
    }
}
