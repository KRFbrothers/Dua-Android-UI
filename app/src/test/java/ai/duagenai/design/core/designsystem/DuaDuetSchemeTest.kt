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
        assertEquals(Color(0xFF141413), s.secondary)
        assertEquals(Color(0xFFFFFFFF), s.onSecondary)
        assertEquals(Color(0xFFE3DACC), s.secondaryContainer)
        assertEquals(Color(0xFF0B4F80), s.tertiary)
        assertEquals(Color(0xFFFFFFFF), s.onTertiary)
        assertEquals(Color(0xFFECEAE7), s.surfaceVariant)
        assertEquals(Color(0xFF9A8F7F), s.outline)
        assertEquals(Color(0xFFE3DACC), s.outlineVariant)
        assertEquals(Color(0xFFB3262E), s.error)
        assertEquals(Color(0xFFFBE7E8), s.errorContainer)
        assertEquals(Color(0xFFB3262E), s.onErrorContainer)
    }

    @Test
    fun darkScheme_matchesDuaDuetRoles() {
        val s = DuaGenAITheme.darkScheme(TeamilyDarkPalette)
        assertEquals(Color(0xFFFAF9F5), s.onPrimaryContainer)
        assertEquals(Color(0xFFFAF9F5), s.secondary)
        assertEquals(Color(0xFF141413), s.onSecondary)
        assertEquals(Color(0xFF34322E), s.secondaryContainer)
        assertEquals(Color(0xFF69B1FF), s.tertiary)
        assertEquals(Color(0xFF141413), s.onTertiary)
        assertEquals(Color(0xFF21201E), s.surfaceVariant)
        assertEquals(Color(0xFF696964), s.outline)
        assertEquals(Color(0xFF3A3A37), s.outlineVariant)
        assertEquals(Color(0xFFFF9A9A), s.error)
        assertEquals(Color(0xFF141413), s.onError)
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
        // Dua-Duet DuaSearchField: surfaceMuted at 78% (#ECEAE7 light, #21201E dark).
        assertEquals(Color(0xFFECEAE7).copy(alpha = 0.78f), TeamilyLightPalette.searchFill)
        assertEquals(Color(0xFF21201E).copy(alpha = 0.78f), TeamilyDarkPalette.searchFill)
    }
}
