package ai.duagenai.design.core.designsystem

import ai.duagenai.design.R
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/* ============================================================================
 * Typography from Dua-Duet `ui/theme/Type.kt` (`DuaTypeScale`, `DuaTypography`):
 * Inter for UI text, Newsreader for the large display and headline roles.
 * Both are SIL Open Font License 1.1 upstream releases; their license texts
 * ship in `assets/licenses/`. Dua-Duet sets `labelSmall` in a JetBrains Mono
 * file modified by a third party, which is not brought here, so `labelSmall`
 * uses Inter Medium at the same size.
 * ==========================================================================*/

/** Inter 400 / 500 / 600 / 700 plus 400 and 500 italic from `res/font`. */
val TeamilySansFontFamily: FontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.inter_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.inter_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.inter_bold, FontWeight.Bold, FontStyle.Normal),
    Font(R.font.inter_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.inter_medium_italic, FontWeight.Medium, FontStyle.Italic),
)

/** Newsreader 400 / 500 / 600 / 700 plus 400 and 600 italic from `res/font`. */
val TeamilySerifFontFamily: FontFamily = FontFamily(
    Font(R.font.newsreader, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.newsreader_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.newsreader_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.newsreader_bold, FontWeight.Bold, FontStyle.Normal),
    Font(R.font.newsreader_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.newsreader_semibold_italic, FontWeight.SemiBold, FontStyle.Italic),
)

/** Dua-Duet `DuaTypeScale`: text-xs through text-4xl. */
object TeamilyTypeScale {
    val xs = TextStyle(fontFamily = TeamilySansFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp)
    val sm = TextStyle(fontFamily = TeamilySansFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp)
    val base = TextStyle(fontFamily = TeamilySansFontFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp)
    val lg = TextStyle(fontFamily = TeamilySansFontFamily, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 28.sp)
    val xl = TextStyle(fontFamily = TeamilySansFontFamily, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 28.sp)
    val xl2 = TextStyle(fontFamily = TeamilySansFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp)
    val xl3 = TextStyle(fontFamily = TeamilySerifFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.4).sp)
    val xl4 = TextStyle(fontFamily = TeamilySerifFontFamily, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-0.6).sp)
}

/** The M3 type scale, role for role as Dua-Duet `DuaTypography`. */
val TeamilyTypography: Typography = Typography(
    displayLarge = TeamilyTypeScale.xl4.copy(fontSize = 42.sp, lineHeight = 46.sp),
    displayMedium = TeamilyTypeScale.xl4,
    displaySmall = TeamilyTypeScale.xl3.copy(fontWeight = FontWeight.Medium),
    headlineLarge = TeamilyTypeScale.xl3,
    headlineMedium = TeamilyTypeScale.xl2.copy(letterSpacing = (-0.4).sp),
    headlineSmall = TeamilyTypeScale.xl.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = TeamilyTypeScale.xl.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TeamilyTypeScale.base.copy(fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    titleSmall = TeamilyTypeScale.sm.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = TeamilyTypeScale.base.copy(lineHeight = 23.sp),
    bodyMedium = TeamilyTypeScale.sm,
    bodySmall = TeamilyTypeScale.xs,
    labelLarge = TeamilyTypeScale.sm.copy(fontWeight = FontWeight.Medium),
    labelMedium = TeamilyTypeScale.xs.copy(fontWeight = FontWeight.Medium),
    labelSmall = TeamilyTypeScale.xs.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
)
