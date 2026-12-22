package ai.duagenai.design.core.designsystem

import ai.duagenai.design.R
import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

/* ============================================================================
 * Typography of the "Dua app design (Dua Warm)" system: Lato for every role,
 * no serif. The design names six roles (headlineMedium, titleLarge,
 * titleMedium, bodyLarge, bodyMedium, labelMedium); the other M3 slots sit
 * between them. Lato 2.015 is licensed under the SIL Open Font License 1.1,
 * its text ships in `assets/licenses/lato-OFL.txt`.
 * ==========================================================================*/

/** Lato 400 / 500 / 700 / 900 from `res/font`. A 600 role draws with the 700 file. */
val TeamilySansFontFamily: FontFamily = FontFamily(
    Font(R.font.lato_regular, FontWeight.Normal),
    Font(R.font.lato_medium, FontWeight.Medium),
    Font(R.font.lato_bold, FontWeight.Bold),
    Font(R.font.lato_black, FontWeight.Black),
)

/**
 * Lato's own metrics put extra font padding above the glyphs on Android, so text
 * sits low inside chips, pills and buttons. Every role starts from this base: no
 * font padding, glyphs centred in the full line height.
 */
private val LatoBase = TextStyle(
    fontFamily = TeamilySansFontFamily,
    fontWeight = FontWeight.Normal,
    letterSpacing = 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    ),
)

/** The M3 type scale. Roles the design names carry its exact numbers. */
val TeamilyTypography: Typography = Typography(
    displayLarge = LatoBase.copy(fontWeight = FontWeight.SemiBold, fontSize = 42.sp, lineHeight = 46.sp, letterSpacing = (-0.6).sp),
    displayMedium = LatoBase.copy(fontWeight = FontWeight.SemiBold, fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-0.6).sp),
    displaySmall = LatoBase.copy(fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.4).sp),
    headlineLarge = LatoBase.copy(fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.4).sp),
    // Design: section and sheet hero.
    headlineMedium = LatoBase.copy(fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.4).sp),
    // Design: sheet and dialog titles, the same size as a screen header.
    headlineSmall = LatoBase.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
    // Design: screen and section headers.
    titleLarge = LatoBase.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
    // Design: card and task titles.
    titleMedium = LatoBase.copy(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = LatoBase.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    // Design: chat bubbles.
    bodyLarge = LatoBase.copy(fontSize = 15.sp, lineHeight = 22.sp),
    // Design: card subtitles and suggestions.
    bodyMedium = LatoBase.copy(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = LatoBase.copy(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = LatoBase.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    // Design: timestamps, badges and status.
    labelMedium = LatoBase.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = LatoBase.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)
