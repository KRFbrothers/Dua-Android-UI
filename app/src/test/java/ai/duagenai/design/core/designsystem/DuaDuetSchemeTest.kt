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
        assertEquals(Color(0xFFDCDAD2), s.secondaryContainer)
        assertEquals(Color(0xFF0A6B6B), s.tertiary)
        assertEquals(Color(0xFFFFFFFF), s.onTertiary)
        assertEquals(Color(0xFFE7E5DE), s.surfaceVariant)
        assertEquals(Color(0xFF7A867E), s.outline)
        assertEquals(Color(0xFFDCDAD2), s.outlineVariant)
        assertEquals(Color(0xFFB3261E), s.error)
        assertEquals(Color(0xFFF9DEDC), s.errorContainer)
        assertEquals(Color(0xFFB3261E), s.onErrorContainer)
    }

    @Test
    fun darkScheme_matchesDuaDuetRoles() {
        val s = DuaGenAITheme.darkScheme(TeamilyDarkPalette)
        assertEquals(Color(0xFFF7F9F7), s.onPrimaryContainer)
        assertEquals(Color(0xFFCBE7D2), s.secondary)
        assertEquals(Color(0xFF17201B), s.onSecondary)
        assertEquals(Color(0xFF323B36), s.secondaryContainer)
        assertEquals(Color(0xFF7FD3D8), s.tertiary)
        assertEquals(Color(0xFF1D2120), s.onTertiary)
        assertEquals(Color(0xFF323B36), s.surfaceVariant)
        assertEquals(Color(0xFF7A867E), s.outline)
        assertEquals(Color(0xFF465048), s.outlineVariant)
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
        // Search field fill: muted surface at 78% (#E7E5DE light, #323B36 dark).
        assertEquals(Color(0xFFE7E5DE).copy(alpha = 0.78f), TeamilyLightPalette.searchFill)
        assertEquals(Color(0xFF323B36).copy(alpha = 0.78f), TeamilyDarkPalette.searchFill)
    }

    @Test
    fun teamilyShapes_pinCentralizedComponentRadii() {
        assertEquals(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), TeamilyShapes.actionSheetTop)
        assertEquals(RoundedCornerShape(36.dp), TeamilyShapes.voiceDock)
    }

    @Test
    fun lightAccentText_matchesSuccessInk() {
        assertEquals(DuagenAISuccess, TeamilyLightPalette.accentText)
    }
}
