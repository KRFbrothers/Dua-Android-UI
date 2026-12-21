package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ===========================================================================
//  DuagenAI — Color.kt (Dua Warm 5 + Frosted Glass)
//  ---------------------------------------------------------------------------
//  Hex literals stay in core design-system tokens. Composables use
//  MaterialTheme.colorScheme.<role> so light and dark switch together.
//
//  Palette assertions live in `HeroCardTintTest`, `DuaDuetSchemeTest`,
//  `DuaOrbPaletteTest`, `FrostedChromeTest`, and `DuaGenAINavHostTest`;
//  keep them synchronized with these tokens.
// ===========================================================================

// ---------------------------------------------------------------------------
//  Brand palette — raw tokens (Dua Warm 5 Light)
// ---------------------------------------------------------------------------

// Primary — Dua Warm 5 Emerald accent (#087C45) with white on-primary contrast
val DuagenAIGreen          = Color(0xFF087C45)
val DuagenAIGreenOn        = Color(0xFFFFFFFF)
val DuagenAIGreenSoft      = Color(0xFFDDF3E5)
val DuagenAIGreenInk       = Color(0xFF066A3B)

// Hero card / muted surface tint (#EEF2EF), kept separate from DuagenAIGreenSoft
// so nav bar pill and hero card diverge.
val DuagenAIHeroCard      = Color(0xFFEEF2EF)

// Hero card fill in the DARK theme (muted #323B36).
val DuagenAIHeroFill      = Color(0xFF323B36)

// Orb / mint highlight accent (#5BD190)
val DuagenAIMint           = Color(0xFF5BD190)

// Primary gradient — accent -> orbBright. CTA / hero surfaces.
val DuagenAIPrimaryGradient = Brush.linearGradient(
    colors = listOf(DuagenAIGreen, DuagenAIMint),
)

// Canvas / surfaces (Dua Warm 5 Light #F6F8F5 + crisp #FFFFFF floating chrome)
val DuagenAICanvas         = Color(0xFFF6F8F5)
val DuagenAISurface        = Color(0xFFFFFFFF)
val DuagenAISurfaceLow     = Color(0xFFEEF2EF)
val DuagenAILayerBase      = Color(0xFFEEF2EF)
/** Frosted floating composer/dock: white at 72% (rgba(255,255,255,0.72)). */
val DuagenAIGlass          = Color(0xB8FFFFFF)

// Ink & actions
/** Deep forest action ink: voice and send circles (#17201B). */
val DuagenAIActionBlack     = Color(0xFF17201B)
val DuagenAIActionBlackDark = Color(0xFFCBE7D2)
val DuagenAIOnActionLight   = Color(0xFFFFFFFF)
val DuagenAIInk            = Color(0xFF182B23)
val DuagenAIInk2           = Color(0xFF59625D)
val DuagenAIInkLede        = Color(0xFF444746)
val DuagenAIInkSubtle      = Color(0xFF59625D)

// Lines (hairline #E3EAE6 + borderStrong #7A867E)
val DuagenAILine           = Color(0xFFE3EAE6)
val DuagenAILineStrong     = Color(0xFF7A867E)
val DuagenAILineOnFill     = Color(0xFF7A867E)

// Warning
val DuagenAIWarning        = Color(0xFF8A6A00)
val DuagenAIWarningSoft    = Color(0xFFFBF3D9)

// Success and info status
val DuagenAISuccess        = Color(0xFF0F6B2C)
val DuagenAISuccessSoft    = Color(0xFFE6F4EA)
val DuagenAIInfo           = Color(0xFF0B4F80)
val DuagenAIInfoSoft       = Color(0xFFE4F1FB)

// Error
val DuagenAIError          = Color(0xFFB3262E)
val DuagenAIErrorOn        = Color(0xFFFFFFFF)
val DuagenAIErrorSoft      = Color(0xFFFBE7E8)
val DuagenAIErrorInk       = Color(0xFF8C1A21)

// Profile initial fill in the home top bar.
val DuagenAITileMint       = Color(0xFF9BE3B8)

// ---------------------------------------------------------------------------
//  Warm Dark palette — raw tokens (Dua Warm 5 Dark)
// ---------------------------------------------------------------------------

// Dark primary — Emerald accent (#087C45) with white on-primary, mint accentText (#A2E4B6).
val DuagenAIGreenDark      = Color(0xFF087C45)
val DuagenAIGreenDarkOn    = Color(0xFFFFFFFF)
val DuagenAIGreenDarkSoft  = Color(0xFF235039)
val DuagenAIGreenDarkInk   = Color(0xFFA2E4B6)

val DuagenAIBrandSoftDark  = Color(0xFF235039)

// Dark surfaces (canvas #1D2120, surface #282E2C, muted #323B36, hairline #465048)
val DuagenAISurfaceDarkCard = Color(0xFF282E2C)
val DuagenAILayerBaseDark  = Color(0xFF1D2120)
/** Frosted dark floating chrome: #282E2C at 72% (rgba(40,46,44,0.72)). */
val DuagenAIGlassDark      = Color(0xB8282E2C)
val DuagenAISurfaceDarkHigh = Color(0xFF323B36)
val DuagenAISurfaceDarkHighest = Color(0xFF465048)
val DuagenAISurfaceDarkMuted = Color(0xFF323B36)
val DuagenAIChromeActiveDark = Color(0xFF323B36)
val DuagenAILineOnFillDark = Color(0xFF7A867E)
val DuagenAILineStrongDark = Color(0xFF7A867E)

val DuagenAIInkDark        = Color(0xFFF7F9F7)
val DuagenAIInk2Dark       = Color(0xFFB4BFB8)
val DuagenAIInkLedeDark    = Color(0xFFD6D4CE)
val DuagenAIInkSubtleDark  = Color(0xFFB4BFB8)

// Dark orb tokens (Dua Warm 5)
val DuagenAIOrbBrightDark  = Color(0xFF5BD190)
val DuagenAIOrbMidDark     = Color(0xFF087C45)
val DuagenAIOrbDeepDark    = Color(0xFF044726)
val DuagenAIOrbDotSoftDark = Color(0xFF8EE0AC)
val DuagenAIOrbDotLightDark = Color(0xFFF7F9F7)

// Dark status
val DuagenAISuccessDark    = Color(0xFF7FE39A)
val DuagenAISuccessDarkSoft = Color(0xFF12301C)
val DuagenAIInfoDark       = Color(0xFF69B1FF)
val DuagenAIInfoDarkSoft   = Color(0xFF0E2A3D)
val DuagenAIWarningDark    = Color(0xFFFFD452)
val DuagenAIWarningDarkSoft = Color(0xFF33290A)

val DuagenAIErrorDark      = Color(0xFFFF9A9A)
val DuagenAIErrorDarkSoft  = Color(0xFF3A1417)
val DuagenAIErrorDarkInk   = Color(0xFFFF9A9A)