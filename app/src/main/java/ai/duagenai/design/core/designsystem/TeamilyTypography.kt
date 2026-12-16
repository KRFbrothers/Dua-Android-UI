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
 * Aibo Paper-Minimalist typography scale. Anthropic and JetBrains font files
 * are not present, so the existing Lato resources remain the UI family.
 * Display roles use the editorial scale; title, body, and label roles retain
 * the requested UI Sans sizes and weights.
 * ==========================================================================*/

/** Lato 400 / 500 / 700 / 900 from `res/font`. */
val TeamilySansFontFamily: FontFamily = FontFamily(
    Font(R.font.lato_regular, FontWeight.Normal),
    Font(R.font.lato_medium, FontWeight.Medium),
    Font(R.font.lato_bold, FontWeight.Bold),
    Font(R.font.lato_black, FontWeight.Black),
)

/**
 * Lato's ascender/descender metrics put extra font padding above the glyphs on
 * Android, so text sits visually low inside chips, pills and buttons. Every
 * slot below starts from this base: no font padding, glyphs centred in the
 * full line height (nothing trimmed).
 */
private val TeamilyBaseTextStyle = TextStyle(
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    ),
)

/** The spec's M3 type scale for the given sans family (Lato in the app). */
fun teamilyTypography(sans: FontFamily = TeamilySansFontFamily): Typography = Typography(
    displayLarge = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 40.sp),
    displayMedium = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 38.sp),
    displaySmall = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineLarge = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    // 22/28 keeps headlineSmall one step below headlineMedium; both were 24/32,
    // so the two roles rendered identically.
    headlineSmall = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 28.sp),
    titleSmall = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    // `body-lg` 16/24 and `body-md` 14/20 (6 Dec 2026). The sizes stay
    // apart (16 vs 14), so the two roles still render differently.
    bodyLarge = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    // `label-lg` 14/18 700, `label-md` 12/16 500, `label-sm` 12/16 500.
    labelLarge = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.1.sp),
    labelMedium = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelSmall = TeamilyBaseTextStyle.copy(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.25.sp),
)

/** Kit typography with Lato 400 / 500 / 700 / 900. */
val TeamilyTypography: Typography = teamilyTypography()
