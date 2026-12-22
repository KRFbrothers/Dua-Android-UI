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

// Hero card / muted surface tint (#E7E5DE), kept separate from DuagenAIGreenSoft
// so nav bar pill and hero card diverge.
val DuagenAIHeroCard      = Color(0xFFE7E5DE)

// Hero card fill in the DARK theme (muted #323B36).
val DuagenAIHeroFill      = Color(0xFF323B36)

// Orb / mint highlight accent (#5BD190)
val DuagenAIMint           = Color(0xFF5BD190)

// Primary gradient — accent -> orbBright. CTA / hero surfaces.
val DuagenAIPrimaryGradient = Brush.linearGradient(
    colors = listOf(DuagenAIGreen, DuagenAIMint),
)

// Canvas / surfaces (warm off-white Light #F2F1EC + crisp #FFFFFF floating chrome)
val DuagenAICanvas         = Color(0xFFF2F1EC)
val DuagenAISurface        = Color(0xFFFFFFFF)
val DuagenAISurfaceLow     = Color(0xFFE7E5DE)
val DuagenAILayerBase      = Color(0xFFE7E5DE)
/** Frosted floating composer/dock: white at 74% (rgba(255,255,255,0.74)). */
val DuagenAIGlass          = Color(0xBDFFFFFF)
/** Reduced-blur fallback glass: white at 92% (rgba(255,255,255,0.92)). */
val DuagenAIGlassSafe      = Color(0xEBFFFFFF)
/** High-contrast / reduced-transparency glass: white at 96% (rgba(255,255,255,0.96)). */
val DuagenAIGlassA11y      = Color(0xF5FFFFFF)
/** Selected chrome pill overlay on light glass (rgba(227,234,230,0.80)). */
val DuagenAIChromeActive   = Color(0xCCE3EAE6)
/** Diagonal 145deg warm-neutral glass rim (light): start/end, a crisp edge on the off-white canvas. */
val DuagenAIGlassRimStart  = Color(0xE6D8D6CE)
val DuagenAIGlassRimEnd    = Color(0xF2CCCAC0)
/** Soft floating chrome shadow (light): rgba(24,43,35,0.14). */
val DuagenAIChromeShadowLight = Color(0x24182B23)

// Light orb tokens (dua-interactive-prototype-v2.html)
val DuagenAIOrbBright      = Color(0xFF34A86B)
val DuagenAIOrbMid         = Color(0xFF087C45)
val DuagenAIOrbDeep        = Color(0xFF055931)
val DuagenAIOrbDotSoft     = Color(0xFFA2E4B6)
val DuagenAIOrbDotLight    = Color(0xFFF7F9F7)

// Ink & actions
/** Deep forest action ink: voice and send circles (#17201B). */
val DuagenAIActionBlack     = Color(0xFF17201B)
val DuagenAIActionBlackDark = Color(0xFFCBE7D2)
val DuagenAIOnActionLight   = Color(0xFFFFFFFF)
val DuagenAIInk            = Color(0xFF182B23)
val DuagenAIInk2           = Color(0xFF59625D)
val DuagenAIInkLede        = Color(0xFF444746)
val DuagenAIInkSubtle      = Color(0xFF59625D)

// Lines (warm hairline #DCDAD2 + borderStrong #7A867E)
val DuagenAILine           = Color(0xFFDCDAD2)
val DuagenAILineStrong     = Color(0xFF7A867E)
val DuagenAILineOnFill     = Color(0xFF7A867E)

// Warning (dua_warm_5_design_system.md)
val DuagenAIWarning        = Color(0xFF8A5F00)
val DuagenAIWarningSoft    = Color(0xFFFBF3DE)

// The violet the design uses for image artifacts and code numbers (`--code-number`).
val DuagenAIViolet         = Color(0xFF7A4A87)
val DuagenAIVioletDark     = Color(0xFFC9A0D6)

// Fill of the selected tab in the floating dock.
val DuagenAIDockActive     = Color(0xFFCDEBD9)

// Success and info status (dua_warm_5_design_system.md)
val DuagenAISuccess        = Color(0xFF066A3B)
val DuagenAISuccessSoft    = Color(0xFFDDF3E5)
val DuagenAIInfo           = Color(0xFF0A6B6B)
val DuagenAIInfoSoft       = Color(0xFFD3EDEC)

// Error (dua_warm_5_design_system.md)
val DuagenAIError          = Color(0xFFB3261E)
val DuagenAIErrorOn        = Color(0xFFFFFFFF)
val DuagenAIErrorSoft      = Color(0xFFF9DEDC)
val DuagenAIErrorInk       = Color(0xFFB3261E)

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
/** Reduced-blur fallback dark glass: #282E2C at 92% (rgba(40,46,44,0.92)). */
val DuagenAIGlassSafeDark  = Color(0xEB282E2C)
/** High-contrast / reduced-transparency dark glass: #282E2C at 96% (rgba(40,46,44,0.96)). */
val DuagenAIGlassA11yDark  = Color(0xF5282E2C)
val DuagenAISurfaceDarkHigh = Color(0xFF323B36)
val DuagenAISurfaceDarkHighest = Color(0xFF465048)
val DuagenAISurfaceDarkMuted = Color(0xFF323B36)
val DuagenAIChromeActiveDark = Color(0xFF323B36)
/** Selected chrome pill overlay on dark glass (rgba(50,59,54,0.88)). */
val DuagenAIChromeActiveDarkGlass = Color(0xE0323B36)
/** Diagonal 145deg specular glass rim (dark): start/end. */
val DuagenAIGlassRimStartDark = Color(0x38F7F9F7)
val DuagenAIGlassRimEndDark   = Color(0xBF465048)
/** Soft floating chrome shadow (dark): rgba(0,0,0,0.42). */
val DuagenAIChromeShadowDark  = Color(0x6B000000)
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

// Dark status (dua_warm_5_design_system.md)
val DuagenAISuccessDark    = Color(0xFFA2E4B6)
val DuagenAISuccessDarkSoft = Color(0xFF1E3A2B)
val DuagenAIInfoDark       = Color(0xFF7FD3D8)
val DuagenAIInfoDarkSoft   = Color(0xFF12302F)
val DuagenAIWarningDark    = Color(0xFFFFD100)
val DuagenAIWarningDarkSoft = Color(0xFF332C10)

val DuagenAIErrorDark      = Color(0xFFF2B8B5)
val DuagenAIErrorDarkSoft  = Color(0xFF3B2220)
val DuagenAIErrorDarkInk   = Color(0xFFF2B8B5)
/** Text on the dark error fill (`--on-error`). */
val DuagenAIErrorDarkOn    = Color(0xFF601410)
