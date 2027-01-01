package ai.duagenai.design.core.designsystem

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Pins the type roles of the "Dua app design (Dua Warm)" system: Lato everywhere, JetBrains Mono for code, no serif. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DuaDuetTypographyTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val t = TeamilyTypography

    @Test
    fun everyRole_usesLato() {
        listOf(
            t.displayLarge,
            t.displayMedium,
            t.displaySmall,
            t.headlineLarge,
            t.headlineMedium,
            t.headlineSmall,
            t.titleLarge,
            t.titleMedium,
            t.titleSmall,
            t.bodyLarge,
            t.bodyMedium,
            t.bodySmall,
            t.labelLarge,
            t.labelMedium,
            t.labelSmall,
        ).forEach { assertEquals(TeamilySansFontFamily, it.fontFamily) }
    }

    /** Without a 600 file a SemiBold role would silently draw with the Bold one. */
    @Test
    fun bundledWeights_coverTheRoles() {
        fun weights(family: FontFamily) = (family as FontListFontFamily).fonts.map { it.weight.weight }
        assertEquals(listOf(400, 500, 600, 700, 900), weights(TeamilySansFontFamily))
        assertEquals(listOf(400, 500), weights(TeamilyMonoFontFamily))
    }

    @Test
    fun monoAndTabularNumbers_keepTheRolesSize() {
        val code = t.bodyLarge.merge(TeamilyMonoStyle)
        assertEquals(TeamilyMonoFontFamily, code.fontFamily)
        assertEquals(t.bodyLarge.fontSize, code.fontSize)
        assertEquals(t.bodyLarge.lineHeight, code.lineHeight)
        assertEquals(t.bodyLarge.copy(fontFeatureSettings = "tnum"), t.bodyLarge.withTabularNumbers())
    }

    @Test
    fun statNumber_usesTabularNumbers() {
        var statStyle: TextStyle? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                statStyle = DuaGenAITextStyles.statNumber
            }
        }
        assertEquals("tnum", statStyle?.fontFeatureSettings)
        assertEquals(20.sp, statStyle?.fontSize)
    }

    @Test
    fun displayRoles_keepTheirSizes() {
        assertEquals(42.sp, t.displayLarge.fontSize)
        assertEquals(46.sp, t.displayLarge.lineHeight)
        assertEquals(FontWeight.SemiBold, t.displayLarge.fontWeight)
        assertEquals(36.sp, t.displayMedium.fontSize)
        assertEquals(40.sp, t.displayMedium.lineHeight)
        assertEquals(FontWeight.SemiBold, t.displayMedium.fontWeight)
        assertEquals(30.sp, t.displaySmall.fontSize)
        assertEquals(36.sp, t.displaySmall.lineHeight)
        assertEquals(FontWeight.SemiBold, t.displaySmall.fontWeight)
    }

    @Test
    fun namedRoles_matchTheDesign() {
        assertEquals(28.sp, t.headlineMedium.fontSize)
        assertEquals(34.sp, t.headlineMedium.lineHeight)
        assertEquals(FontWeight.SemiBold, t.headlineMedium.fontWeight)
        assertEquals(20.sp, t.titleLarge.fontSize)
        assertEquals(26.sp, t.titleLarge.lineHeight)
        assertEquals(FontWeight.SemiBold, t.titleLarge.fontWeight)
        assertEquals(16.sp, t.titleMedium.fontSize)
        assertEquals(22.sp, t.titleMedium.lineHeight)
        assertEquals(15.sp, t.bodyLarge.fontSize)
        assertEquals(22.sp, t.bodyLarge.lineHeight)
        assertEquals(14.sp, t.bodyMedium.fontSize)
        assertEquals(20.sp, t.bodyMedium.lineHeight)
        assertEquals(12.sp, t.labelMedium.fontSize)
        assertEquals(FontWeight.Medium, t.labelMedium.fontWeight)
    }

    @Test
    fun otherUiRoles_keepTheirSizes() {
        assertEquals(12.sp, t.bodySmall.fontSize)
        assertEquals(14.sp, t.labelLarge.fontSize)
        assertEquals(FontWeight.Medium, t.labelLarge.fontWeight)
        assertEquals(12.sp, t.labelSmall.fontSize)
    }

    @Test
    fun textStyles_meetTwelveSpFloorAndMatchKickerAndMeta() {
        var styles: Map<String, TextStyle> = emptyMap()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                styles =
                    mapOf(
                        "eyebrow" to DuaGenAITextStyles.eyebrow,
                        "kicker" to DuaGenAITextStyles.kicker,
                        "rowTitle" to DuaGenAITextStyles.rowTitle,
                        "snippet" to DuaGenAITextStyles.snippet,
                        "meta" to DuaGenAITextStyles.meta,
                        "bubble" to DuaGenAITextStyles.bubble,
                        "chatBody" to DuaGenAITextStyles.chatBody,
                        "chatReply" to DuaGenAITextStyles.chatReply,
                        "button" to DuaGenAITextStyles.button,
                        "pillLabel" to DuaGenAITextStyles.pillLabel,
                        "statNumber" to DuaGenAITextStyles.statNumber,
                        "heroTitle" to DuaGenAITextStyles.heroTitle,
                        "supportingText" to DuaGenAITextStyles.supportingText,
                        "chatRowTitle" to DuaGenAITextStyles.chatRowTitle,
                        "chatRowName" to DuaGenAITextStyles.chatRowName,
                        "listSection" to DuaGenAITextStyles.listSection,
                        "chatRowTime" to DuaGenAITextStyles.chatRowTime,
                        "emptyTitle" to DuaGenAITextStyles.emptyTitle,
                        "emptyBody" to DuaGenAITextStyles.emptyBody,
                        "sectionLabel" to DuaGenAITextStyles.sectionLabel,
                        "screenTitle" to DuaGenAITextStyles.screenTitle,
                        "innerTitle" to DuaGenAITextStyles.innerTitle,
                        "heroHeading" to DuaGenAITextStyles.heroHeading,
                        "filterChip" to DuaGenAITextStyles.filterChip,
                        "tabLabel" to DuaGenAITextStyles.tabLabel,
                        "chipLabel" to DuaGenAITextStyles.chipLabel,
                        "cardTitle" to DuaGenAITextStyles.cardTitle,
                        "cardBody" to DuaGenAITextStyles.cardBody,
                        "actionLabel" to DuaGenAITextStyles.actionLabel,
                    )
            }
        }

        styles.forEach { (name, style) ->
            assertTrue(
                "$name fontSize ${style.fontSize} must be >= 12sp",
                style.fontSize.value >= 12f,
            )
            assertEquals(
                "$name fontSize ${style.fontSize} must be an integer sp value",
                0f,
                style.fontSize.value % 1f,
            )
        }

        val kicker = requireNotNull(styles["kicker"])
        assertEquals(12.sp, kicker.fontSize)
        assertEquals(16.sp, kicker.lineHeight)
        assertEquals(FontWeight.SemiBold, kicker.fontWeight)
        assertEquals(0.08.em, kicker.letterSpacing)

        val meta = requireNotNull(styles["meta"])
        assertEquals(12.sp, meta.fontSize)
        assertEquals(16.sp, meta.lineHeight)
        assertEquals(FontWeight.Normal, meta.fontWeight)
    }
}
