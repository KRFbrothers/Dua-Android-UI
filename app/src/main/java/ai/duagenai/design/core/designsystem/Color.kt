package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Color

// ===========================================================================
//  DuagenAI — Color.kt (Botanical Glass (Light) + Smoked Obsidian Glass (Dark))
//  ---------------------------------------------------------------------------
//  Hex literals stay in core design-system tokens. Composables use
//  MaterialTheme.colorScheme.<role> so light and dark switch together.
//
//  Palette assertions live in `HeroCardTintTest`, `DuaDuetSchemeTest`,
//  `DuaOrbPaletteTest`, `FrostedChromeTest`, and `DuaGenAINavHostTest`;
//  keep them synchronized with these tokens.
// ===========================================================================

// ---------------------------------------------------------------------------
//  Brand palette — raw tokens (Botanical Glass, Light)
// ---------------------------------------------------------------------------

// Primary: Deep Forest Green (#14452F) with a white on-primary; the soft fill is Earthy Sage.
val DuagenAIGreen = Color(0xFF14452F)
val DuagenAIGreenOn = Color(0xFFFFFFFF)

/** The second line on a forest green card: 6.8:1 on [DuagenAIGreen]. */
val DuagenAIGreenOnMuted = Color(0xFFC9D6CC)
val DuagenAIGreenSoft = Color(0xFFDCE8DF)

// The owner's own message in a light chat: a step deeper than DuagenAIGreenSoft, which is hard to see on the canvas.
val DuagenAIUserBubble = Color(0xFFC9DACE)
val DuagenAIGreenInk = Color(0xFF14452F)

// Hero card / muted surface tint (#E9E4D8), kept separate from DuagenAIGreenSoft (#DCE8DF)
// so nav bar pill and hero card diverge.
val DuagenAIHeroCard = Color(0xFFE9E4D8)

// Hero card fill in the DARK theme (Smoked Graphite #181A1C).
val DuagenAIHeroFill = Color(0xFF181A1C)

// Hover / highlight step of the forest green (#2D6A4F)
val DuagenAIMint = Color(0xFF2D6A4F)

// Canvas / surfaces (Oat Beige #F3EFE6 + white cards and floating chrome, owner decision 2 Jan 2027)
val DuagenAICanvas = Color(0xFFF3EFE6)
val DuagenAISurface = Color(0xFFFFFFFF)
val DuagenAISurfaceLow = Color(0xFFE9E4D8)
val DuagenAILayerBase = Color(0xFFE9E4D8)

/** Frosted floating composer/dock: white at 72%. */
val DuagenAIGlass = Color(0xB8FFFFFF)

/** Reduced-blur fallback glass: white at 88% (keeps >= 4.5:1 AA contrast over worst-case ink). */
val DuagenAIGlassSafe = Color(0xE0FFFFFF)

/** High-contrast / reduced-transparency glass: white at 96%. */
val DuagenAIGlassA11y = Color(0xF5FFFFFF)

/** Selected chrome pill overlay on light glass (Earthy Sage at 72%). */
val DuagenAIChromeActive = Color(0xB8DCE8DF)

/** Soft diffused floating chrome shadow (light): rgba(26,31,26,0.30). */
val DuagenAIChromeShadowLight = Color(0x4D1A1F1A)

/** Top-left specular rim of [frostedGlass], fading to transparent: white at 72% (light) and 20% (dark). */
val DuagenAIGlassRimLight = Color(0xB8FFFFFF)
val DuagenAIGlassRimDark = Color(0x33FFFFFF)

// Light orb tokens (Botanical Glass forest green)
val DuagenAIOrbBright = Color(0xFF52C488)
val DuagenAIOrbMid = Color(0xFF14452F)
val DuagenAIOrbDeep = Color(0xFF0C2B1D)
val DuagenAIOrbDotSoft = Color(0xFFC5DFCE)
val DuagenAIOrbDotLight = Color(0xFFFAF8F3)

// Ink & actions

/** Primary action fill: CTA, voice and send circles. Forest green in light, Warm Chalk in dark. */
val DuagenAIActionBlack = Color(0xFF14452F)
val DuagenAIActionBlackDark = Color(0xFFF4F2EE)
val DuagenAIOnActionLight = Color(0xFFFFFFFF)

/** Ink on the Warm Chalk action fill in the dark theme. */
val DuagenAIOnActionDark = Color(0xFF111314)
val DuagenAIInk = Color(0xFF1A1F1A)
val DuagenAIInk2 = Color(0xFF4A524A)

// Lines (oat hairline #D1C9B8 + borderStrong #6A726B meeting WCAG 1.4.11 3:1)
val DuagenAILine = Color(0xFFD1C9B8)
val DuagenAILineStrong = Color(0xFF6A726B)

// Warning (semantic status preserved)
val DuagenAIWarning = Color(0xFF7A5200)
val DuagenAIWarningSoft = Color(0xFFFBF0D2)

// The violet the design uses for image artifacts and code numbers (`--code-number`).
val DuagenAIViolet = Color(0xFF7A4A87)
val DuagenAIVioletDark = Color(0xFFC9A0D6)

// Success and info status (semantic status preserved)
val DuagenAISuccess = Color(0xFF066A3B)
val DuagenAIInfo = Color(0xFF0A6B6B)
val DuagenAIInfoSoft = Color(0xFFD3EDEC)

// "Needs you" on the floating chat card: the owner's fixed bronze, apart from the green "Answer ready".
val DuagenAINeedsYou = Color(0xFF9C6B3B)
val DuagenAINeedsYouOn = Color(0xFFFFFFFF)

// Error (semantic status preserved)
val DuagenAIError = Color(0xFFB3261E)
val DuagenAIErrorOn = Color(0xFFFFFFFF)
val DuagenAIErrorSoft = Color(0xFFF9DEDC)
val DuagenAIErrorInk = Color(0xFFB3261E)

// Profile initial fill in the home top bar (Earthy Sage).
val DuagenAITileMint = Color(0xFFDCE8DF)

// Fixed art colours: the bot faces in both themes and the coloured tiles in dark. They do not follow the light palette.
val DuagenAIArtInk = Color(0xFF1F241F)
val DuagenAIArtMint = Color(0xFFE1EAE3)

/** Ink on the solid green cards in dark, where they keep their warm tone. Light uses [DuagenAIGreenOn]. */
val DuagenAIGreenOnWarm = Color(0xFFF2EFE9)

// ---------------------------------------------------------------------------
//  Dark palette: raw tokens (Smoked Obsidian Glass, neutral surfaces with a 5% green micro-accent)
// ---------------------------------------------------------------------------

// Dark primary: Botanical Emerald (#52C488), the micro-accent. Its soft fill is neutral charcoal, never a green wash.
val DuagenAIGreenDark = Color(0xFF52C488)
val DuagenAIGreenDarkOn = Color(0xFF0E0F10)
val DuagenAIGreenDarkSoft = Color(0xFF232629)
val DuagenAIGreenDarkInk = Color(0xFF52C488)

val DuagenAIBrandSoftDark = Color(0xFF232629)

// Dark surfaces (canvas #0E0F10, card #181A1C, elevated #232629, hairline #2A2D31)
val DuagenAISurfaceDarkCard = Color(0xFF181A1C)
val DuagenAILayerBaseDark = Color(0xFF0E0F10)

/** Frosted dark floating chrome: #181A1C at 68%. */
val DuagenAIGlassDark = Color(0xAD181A1C)

/** Dark glass that content scrolls behind: #181A1C at 88%, so muted text keeps >= 4.5:1 AA contrast. */
val DuagenAIGlassSafeDark = Color(0xE0181A1C)

/** High-contrast / reduced-transparency dark glass: the same #181A1C, fully opaque. */
val DuagenAIGlassA11yDark = Color(0xFF181A1C)
val DuagenAISurfaceDarkHigh = Color(0xFF232629)
val DuagenAISurfaceDarkHighest = Color(0xFF2A2D31)
val DuagenAISurfaceDarkMuted = Color(0xFF232629)
val DuagenAIChromeActiveDark = Color(0xFF232629)

/** Selected chrome pill overlay on dark glass (#232629 at 80%). */
val DuagenAIChromeActiveDarkGlass = Color(0xCC232629)

/** Soft floating chrome shadow (dark): rgba(0,0,0,0.50). */
val DuagenAIChromeShadowDark = Color(0x80000000)
val DuagenAILineStrongDark = Color(0xFF7E8287)

val DuagenAIInkDark = Color(0xFFF4F2EE)
val DuagenAIInk2Dark = Color(0xFF9A9DA1)

// Dark orb tokens (Smoked Obsidian Glass)
val DuagenAIOrbBrightDark = Color(0xFF7DE0AA)
val DuagenAIOrbMidDark = Color(0xFF52C488)
val DuagenAIOrbDeepDark = Color(0xFF14452F)
val DuagenAIOrbDotSoftDark = Color(0xFFC5DFCE)
val DuagenAIOrbDotLightDark = Color(0xFFF4F2EE)

// Dark status (semantic status preserved)
val DuagenAIInfoDark = Color(0xFF7FD3D8)
val DuagenAIInfoDarkSoft = Color(0xFF12302F)
val DuagenAIWarningDark = Color(0xFFFFD100)
val DuagenAIWarningDarkSoft = Color(0xFF332C10)

val DuagenAIErrorDark = Color(0xFFFFB4AB)
val DuagenAIErrorDarkSoft = Color(0xFF3B2220)
val DuagenAIErrorDarkInk = Color(0xFFFFB4AB)

/** Text on the dark error fill (`--on-error`). */
val DuagenAIErrorDarkOn = Color(0xFF690005)

/** Fill of the selected dock tab: Earthy Sage (light) and Elevated Charcoal (dark). */
val DuagenAIDockActive = Color(0xFFDCE8DF)
val DuagenAIDockActiveDark = Color(0xFF232629)
