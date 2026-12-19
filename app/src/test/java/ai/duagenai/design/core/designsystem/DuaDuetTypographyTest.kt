package ai.duagenai.design.core.designsystem

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pins the type roles ported from Dua-Duet `ui/theme/Type.kt` (`DuaTypography`). */
class DuaDuetTypographyTest {

    private val t = TeamilyTypography

    @Test
    fun displayAndHeadlineLarge_useNewsreader() {
        assertEquals(TeamilySerifFontFamily, t.displayLarge.fontFamily)
        assertEquals(42.sp, t.displayLarge.fontSize)
        assertEquals(46.sp, t.displayLarge.lineHeight)
        assertEquals(TeamilySerifFontFamily, t.displayMedium.fontFamily)
        assertEquals(36.sp, t.displayMedium.fontSize)
        assertEquals(FontWeight.Bold, t.displayMedium.fontWeight)
        assertEquals(TeamilySerifFontFamily, t.displaySmall.fontFamily)
        assertEquals(FontWeight.Medium, t.displaySmall.fontWeight)
        assertEquals(TeamilySerifFontFamily, t.headlineLarge.fontFamily)
        assertEquals(30.sp, t.headlineLarge.fontSize)
        assertEquals(FontWeight.SemiBold, t.headlineLarge.fontWeight)
    }

    @Test
    fun uiRoles_useInter() {
        listOf(
            t.headlineMedium, t.headlineSmall, t.titleLarge, t.titleMedium, t.titleSmall,
            t.bodyLarge, t.bodyMedium, t.bodySmall, t.labelLarge, t.labelMedium, t.labelSmall,
        ).forEach { assertEquals(TeamilySansFontFamily, it.fontFamily) }
    }

    @Test
    fun uiRoles_matchDuaDuetSizes() {
        assertEquals(24.sp, t.headlineMedium.fontSize)
        assertEquals(20.sp, t.titleLarge.fontSize)
        assertEquals(FontWeight.SemiBold, t.titleLarge.fontWeight)
        assertEquals(16.sp, t.titleMedium.fontSize)
        assertEquals(22.sp, t.titleMedium.lineHeight)
        assertEquals(16.sp, t.bodyLarge.fontSize)
        assertEquals(23.sp, t.bodyLarge.lineHeight)
        assertEquals(14.sp, t.bodyMedium.fontSize)
        assertEquals(12.sp, t.bodySmall.fontSize)
        assertEquals(14.sp, t.labelLarge.fontSize)
        assertEquals(FontWeight.Medium, t.labelLarge.fontWeight)
        assertEquals(12.sp, t.labelSmall.fontSize)
    }
}
