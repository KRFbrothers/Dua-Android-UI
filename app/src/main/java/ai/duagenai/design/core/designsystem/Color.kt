package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Color

// ===========================================================================
//  DuagenAI — Color.kt (Quiet Luxury: Silk Alabaster + Deep Espresso & Warm Bronze)
//  ---------------------------------------------------------------------------
//  Hex literals stay in core design-system tokens. Composables use
//  MaterialTheme.colorScheme.<role> so light and dark switch together.
//
//  Palette assertions live in `HeroCardTintTest`, `DuaDuetSchemeTest`,
//  `DuaOrbPaletteTest`, `FrostedChromeTest`, and `DuaGenAINavHostTest`;
//  keep them synchronized with these tokens.
// ===========================================================================

// ---------------------------------------------------------------------------
//  Brand palette — raw tokens (Quiet Luxury Light)
// ---------------------------------------------------------------------------

// Primary — Brushed Bronze accent (#9C6B3B) with white on-primary contrast (WCAG AA 4.59:1)
val DuagenAIGreen          = Color(0xFF9C6B3B)
val DuagenAIGreenOn        = Color(0xFFFFFFFF)
val DuagenAIGreenSoft      = Color(0xFFF6EFE7)
val DuagenAIGreenInk       = Color(0xFF7A512A)

// Hero card / muted surface tint (#F1EBE3), kept separate from DuagenAIGreenSoft (#F6EFE7)
// so nav bar pill and hero card diverge.
val DuagenAIHeroCard       = Color(0xFFF1EBE3)

// Hero card fill in the DARK theme (muted smoked espresso #2A241E).
val DuagenAIHeroFill       = Color(0xFF2A241E)

// Warm champagne / bronze highlight accent (#B38252)
val DuagenAIMint           = Color(0xFFB38252)

// Canvas / surfaces (Warm Silk #FAF8F5 + crisp #FFFFFF floating chrome)
val DuagenAICanvas         = Color(0xFFFAF8F5)
val DuagenAISurface        = Color(0xFFFFFFFF)
val DuagenAISurfaceLow     = Color(0xFFF1EBE3)
val DuagenAILayerBase      = Color(0xFFF1EBE3)
/** Frosted floating composer/dock: white at 85% (rgba(255,255,255,0.85)). */
val DuagenAIGlass          = Color(0xD9FFFFFF)
/** Reduced-blur fallback glass: white at 92% (rgba(255,255,255,0.92)). */
val DuagenAIGlassSafe      = Color(0xEBFFFFFF)
/** High-contrast / reduced-transparency glass: white at 96% (rgba(255,255,255,0.96)). */
val DuagenAIGlassA11y      = Color(0xF5FFFFFF)
/** Selected chrome pill overlay on light glass (rgba(246,239,231,0.80)). */
val DuagenAIChromeActive   = Color(0xCCF6EFE7)

/** Lit glass rim (light), top to bottom: white highlight, espresso hairline at 14%, then 18%. */
val DuagenAIGlassRimStart = Color(0xFFFFFFFF)
val DuagenAIGlassRimMid = Color(0x241C1917)
val DuagenAIGlassRimEnd = Color(0x2E1C1917)
/** Soft diffused floating chrome shadow (light): rgba(28,25,23,0.08). */
val DuagenAIChromeShadowLight = Color(0x141C1917)

// Light orb tokens (Quiet Luxury brushed bronze)
val DuagenAIOrbBright      = Color(0xFFC4935E)
val DuagenAIOrbMid         = Color(0xFF9C6B3B)
val DuagenAIOrbDeep        = Color(0xFF5A3B1E)
val DuagenAIOrbDotSoft     = Color(0xFFE5C9A8)
val DuagenAIOrbDotLight    = Color(0xFFFAF8F5)

// Ink & actions
/** Deep Espresso Black action ink: primary CTA, voice and send circles (#1C1917). */
val DuagenAIActionBlack     = Color(0xFF1C1917)
val DuagenAIActionBlackDark = Color(0xFFF5F2EB)
val DuagenAIOnActionLight   = Color(0xFFFAF8F5)
val DuagenAIInk            = Color(0xFF1C1917)
val DuagenAIInk2           = Color(0xFF6B655E)

// Lines (minimal warm hairline #ECE8E1 + borderStrong #857D73 meeting WCAG 1.4.11 3:1)
val DuagenAILine           = Color(0xFFECE8E1)
val DuagenAILineStrong     = Color(0xFF857D73)

// Warning (semantic status preserved)
val DuagenAIWarning        = Color(0xFF8A5F00)
val DuagenAIWarningSoft    = Color(0xFFFBF3DE)

// The violet the design uses for image artifacts and code numbers (`--code-number`).
val DuagenAIViolet         = Color(0xFF7A4A87)
val DuagenAIVioletDark     = Color(0xFFC9A0D6)

// Success and info status (semantic status preserved)
val DuagenAISuccess        = Color(0xFF066A3B)
val DuagenAIInfo           = Color(0xFF0A6B6B)
val DuagenAIInfoSoft       = Color(0xFFD3EDEC)

// Error (semantic status preserved)
val DuagenAIError          = Color(0xFFB3261E)
val DuagenAIErrorOn        = Color(0xFFFFFFFF)
val DuagenAIErrorSoft      = Color(0xFFF9DEDC)
val DuagenAIErrorInk       = Color(0xFFB3261E)

// Profile initial fill in the home top bar (warm champagne-bronze pastel).
val DuagenAITileMint       = Color(0xFFEBD9C5)

// ---------------------------------------------------------------------------
//  Warm Espresso / Obsidian Dark palette — raw tokens (Quiet Luxury Dark)
// ---------------------------------------------------------------------------

// Dark primary — Warm Brushed Bronze (#C4935E), on-primary (#141210), accentText (#D4A874).
val DuagenAIGreenDark      = Color(0xFFC4935E)
val DuagenAIGreenDarkOn    = Color(0xFF141210)
val DuagenAIGreenDarkSoft  = Color(0xFF33281D)
val DuagenAIGreenDarkInk   = Color(0xFFD4A874)

val DuagenAIBrandSoftDark  = Color(0xFF33281D)

// Dark surfaces (canvas #141210, surface #1E1B18, muted #2A241E, hairline #332D27)
val DuagenAISurfaceDarkCard = Color(0xFF1E1B18)
val DuagenAILayerBaseDark  = Color(0xFF141210)

/** Frosted dark floating chrome, lifted off the canvas: #302B26 at 82%. */
val DuagenAIGlassDark = Color(0xD1302B26)

/** Dark glass that content scrolls behind: #2B2723 at 98%, so muted text keeps its contrast. */
val DuagenAIGlassSafeDark = Color(0xFA2B2723)

/** High-contrast / reduced-transparency dark glass: the same #2B2723, fully opaque. */
val DuagenAIGlassA11yDark = Color(0xFF2B2723)
val DuagenAISurfaceDarkHigh = Color(0xFF2A241E)
val DuagenAISurfaceDarkHighest = Color(0xFF332D27)
val DuagenAISurfaceDarkMuted = Color(0xFF2A241E)
val DuagenAIChromeActiveDark = Color(0xFF2A241E)
/** Selected chrome pill overlay on dark glass (rgba(42,36,30,0.88)). */
val DuagenAIChromeActiveDarkGlass = Color(0xE02A241E)

/** Lit glass rim (dark), top to bottom: white at 55%, 14%, then 40%. */
val DuagenAIGlassRimStartDark = Color(0x8CFFFFFF)
val DuagenAIGlassRimMidDark = Color(0x24FFFFFF)
val DuagenAIGlassRimEndDark = Color(0x66FFFFFF)
/** Soft floating chrome shadow (dark): rgba(0,0,0,0.45). */
val DuagenAIChromeShadowDark  = Color(0x73000000)
val DuagenAILineStrongDark = Color(0xFF8E857A)

val DuagenAIInkDark        = Color(0xFFF5F2EB)
val DuagenAIInk2Dark       = Color(0xFFA8A096)

// Dark orb tokens (Quiet Luxury Dark)
val DuagenAIOrbBrightDark  = Color(0xFFD4A874)
val DuagenAIOrbMidDark     = Color(0xFFC4935E)
val DuagenAIOrbDeepDark    = Color(0xFF6B4824)
val DuagenAIOrbDotSoftDark = Color(0xFFE8CFAF)
val DuagenAIOrbDotLightDark = Color(0xFFF5F2EB)

// Dark status (semantic status preserved)
val DuagenAIInfoDark       = Color(0xFF7FD3D8)
val DuagenAIInfoDarkSoft   = Color(0xFF12302F)
val DuagenAIWarningDark    = Color(0xFFFFD100)
val DuagenAIWarningDarkSoft = Color(0xFF332C10)

val DuagenAIErrorDark      = Color(0xFFF2B8B5)
val DuagenAIErrorDarkSoft  = Color(0xFF3B2220)
val DuagenAIErrorDarkInk   = Color(0xFFF2B8B5)
/** Text on the dark error fill (`--on-error`). */
val DuagenAIErrorDarkOn    = Color(0xFF601410)

/** Subtle warm champagne radial ambient glow (light): rgba(246,239,231,0.95). */
val DuagenAIGlowLight = Color(0xF2F6EFE7)

/** Subtle warm bronze radial ambient glow (dark): rgba(196,147,94,0.15). */
val DuagenAIGlowDark = Color(0x26C4935E)

/** Bottom corner glow behind the glass dock: bronze at 20% (light), deep bronze at 45% (dark). */
val DuagenAICornerGlowLight = Color(0x33B38252)
val DuagenAICornerGlowDark = Color(0x736B4824)
