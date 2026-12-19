package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ===========================================================================
//  DuagenAI — Color.kt (Option A: Aibo Paper-Minimalist + Brand Clay)
//  ---------------------------------------------------------------------------
//  Hex literals stay in core design-system tokens. Composables use
//  MaterialTheme.colorScheme.<role> so light and dark switch together.
//
//  Source: Aibo Design System (tokens.css + contrast-report.json 54/54 AA).
//  Palette assertions live in `HeroCardTintTest` and
//  `DuaGenAINavHostTest`; keep them synchronized with these tokens.
// ===========================================================================

// ---------------------------------------------------------------------------
//  Brand palette — raw tokens (Aibo Paper-Minimalist + Brand Clay)
// ---------------------------------------------------------------------------

// Primary — Brand Clay (#D97757) with Brand Ink (#141413) on-primary contrast
val DuagenAIGreen          = Color(0xFFD97757)
val DuagenAIGreenOn        = Color(0xFF141413)
val DuagenAIGreenSoft      = Color(0xFFF6E3DB)
val DuagenAIGreenInk       = Color(0xFFC0502B)

// Hero card tint — warm stone tonal fill (--color-neutral-200: #ECEAE7),
// kept separate from DuagenAIGreenSoft so nav bar pill and hero card diverge.
val DuagenAIHeroCard      = Color(0xFFECEAE7)

// Hero card fill in the DARK theme (--color-neutral-100 dark: #262624).
val DuagenAIHeroFill      = Color(0xFF262624)

// Ember accent — sirf dots / indicators / hover ke liye, TEXT ke liye nahi
val DuagenAIMint           = Color(0xFFFFA359)

// Primary gradient — Brand Clay → Ember. CTA / hero surfaces ke liye.
val DuagenAIPrimaryGradient = Brush.linearGradient(
    colors = listOf(DuagenAIGreen, DuagenAIMint),
)

// Canvas / surfaces (Warm Paper #FAF9F5 + crisp #FFFFFF floating chrome)
val DuagenAICanvas         = Color(0xFFFAF9F5)
val DuagenAISurface        = Color(0xFFFFFFFF)
val DuagenAISurfaceLow     = Color(0xFFF5F5F5)
// Dua Gen Ai canvas `layer-base`: warm stone layer under sheet and top bar.
val DuagenAILayerBase      = Color(0xFFECEAE7)
/** Frosted floating composer/dock: white at 94%. */
val DuagenAIGlass          = Color(0xF0FFFFFF)

// Ink (text — 17.50:1 AAA contrast on #FAF9F5)
/** Charcoal ink `action-black`: voice and send circles. */
val DuagenAIActionBlack     = Color(0xFF141413)
val DuagenAIActionBlackDark = Color(0xFFFAF9F5)
val DuagenAIOnActionLight   = Color(0xFFFAF9F5)
val DuagenAIInk            = Color(0xFF141413)
// WCAG AA verified muted text (4.54:1 on #FAF9F5, 4.78:1 on #FFFFFF).
val DuagenAIInk2           = Color(0xFF727278)
// Dua-Duet LightTextLede (8.92:1 on #FAF9F5) and LightTextSubtle (4.60:1 on #FAF9F5).
val DuagenAIInkLede        = Color(0xFF444746)
val DuagenAIInkSubtle      = Color(0xFF717177)

// Lines (hairline #E3DACC + 3.02:1 WCAG AA border-strong #9A8F7F)
val DuagenAILine           = Color(0xFFE3DACC)
val DuagenAILineStrong     = Color(0xFF9A8F7F)
// Dua-Duet LightBorderOnFill: 3.01:1 on #ECEAE7.
val DuagenAILineOnFill     = Color(0xFF918574)

// Warning — WCAG AA verified warning text (4.81:1 on #FAF9F5).
val DuagenAIWarning        = Color(0xFF8A6A00)
val DuagenAIWarningSoft    = Color(0xFFFBF3D9)

// Success and info status (Dua-Duet LightStatusSuccess 6.31:1, LightStatusInfo on #FAF9F5).
val DuagenAISuccess        = Color(0xFF0F6B2C)
val DuagenAISuccessSoft    = Color(0xFFE6F4EA)
val DuagenAIInfo           = Color(0xFF0B4F80)
val DuagenAIInfoSoft       = Color(0xFFE4F1FB)

// Error — WCAG AA verified error text (6.16:1 on #FAF9F5).
val DuagenAIError          = Color(0xFFB3262E)
val DuagenAIErrorOn        = Color(0xFFFFFFFF)
val DuagenAIErrorSoft      = Color(0xFFFBE7E8)
val DuagenAIErrorInk       = Color(0xFF8C1A21)

// Dua-Duet TileMint: the profile initial's fill in the home top bar (both themes, with Brand Ink).
val DuagenAITileMint       = Color(0xFF9BE3B8)

// ---------------------------------------------------------------------------
//  Dark palette — raw tokens (54/54 WCAG AA verified)
// ---------------------------------------------------------------------------

// Dark primary — Brand Clay (#D97757) with Brand Ink (#141413), 5.9:1, as in
// Dua-Duet `Theme.kt`. Accent text stays Ember (#FFA359, 9.34:1 on #141413).
val DuagenAIGreenDark      = Color(0xFFD97757)
val DuagenAIGreenDarkOn    = Color(0xFF141413)
val DuagenAIGreenDarkSoft  = Color(0xFF362219)
val DuagenAIGreenDarkInk   = Color(0xFFFFA359)

val DuagenAIBrandSoftDark  = Color(0xFF362219)

// Dark card surface (--color-neutral-0 dark: #1E1E1C).
val DuagenAISurfaceDarkCard = Color(0xFF1E1E1C)
// Dua Gen Ai canvas `layer-base` in dark (#141413).
val DuagenAILayerBaseDark  = Color(0xFF141413)
/** Frosted dark floating chrome: #1E1E1C at 92%. */
val DuagenAIGlassDark      = Color(0xEB1E1E1C)
val DuagenAISurfaceDarkHigh = Color(0xFF262624)
val DuagenAISurfaceDarkHighest = Color(0xFF3A3A37)
// Dua-Duet DarkSurfaceMuted and DarkChromeActive.
val DuagenAISurfaceDarkMuted = Color(0xFF21201E)
val DuagenAIChromeActiveDark = Color(0xFF34322E)
// Dua-Duet DarkBorderOnFill: 3.03:1 on #3A3A37.
val DuagenAILineOnFillDark = Color(0xFF84847E)
// Dark border-strong (Dua-Duet DarkBorderStrong): 3.34:1 on #141413, 3.03:1 on #1E1E1C.
val DuagenAILineStrongDark = Color(0xFF696964)

val DuagenAIInkDark        = Color(0xFFFAF9F5)
// Dark on-surface-variant (8.24:1 on #141413, 7.47:1 on #1E1E1C).
val DuagenAIInk2Dark       = Color(0xFFADADB1)
// Dua-Duet DarkTextLede (12.44:1) and DarkTextSubtle (5.32:1) on #141413.
val DuagenAIInkLedeDark    = Color(0xFFD6D4CE)
val DuagenAIInkSubtleDark  = Color(0xFF8A8A86)

// Dark status (Dua-Duet DarkStatusSuccess / Info / Amber and their fills).
val DuagenAISuccessDark    = Color(0xFF7FE39A)
val DuagenAISuccessDarkSoft = Color(0xFF12301C)
val DuagenAIInfoDark       = Color(0xFF69B1FF)
val DuagenAIInfoDarkSoft   = Color(0xFF0E2A3D)
val DuagenAIWarningDark    = Color(0xFFFFD452)
val DuagenAIWarningDarkSoft = Color(0xFF33290A)

val DuagenAIErrorDark      = Color(0xFFFF9A9A)
val DuagenAIErrorDarkSoft  = Color(0xFF3A1417)
val DuagenAIErrorDarkInk   = Color(0xFFFF9A9A)