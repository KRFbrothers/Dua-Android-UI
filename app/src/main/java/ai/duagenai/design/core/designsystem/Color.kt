package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ===========================================================================
//  DuagenAI — Color.kt
//  ---------------------------------------------------------------------------
//  YAHI EK FILE me raw hex literals hain (TeamilyTokens.kt ke palette aur
//  marks ke alawa). Kisi bhi composable me Color(0xFF...) mat likho — hamesha
//  MaterialTheme.colorScheme.<role> ya teamilyPalette() use karo, taaki
//  light/dark apne aap switch ho.
//
//  Source: `@dua` Warm Paper + Brand Clay palette (owner decision 18 Dec 2026,
//  replaces the Dua Warm green of AGENTS.md 6.19). Contrast ratios are sRGB
//  relative luminance (WCAG 2.1 AA: text 4.5:1, non-text / UI 3:1).
//
//  TEXT-SAFE CLAY: white on brand Clay #D97757 is only 3.12:1, so Clay is
//  never a fill under white text in light mode.
//    light primary  = DuagenAIClayDeep #C0502B  (white label 4.75:1, on paper 4.51:1)
//    dark primary   = DuagenAIClay     #D97757  (ink #141413 label 5.9:1)
//    Clay #D97757 and Ember #FFA359 are otherwise decoration: orb, glow,
//    gradient, dark text accents.
// ===========================================================================

// ---------------------------------------------------------------------------
//  Brand palette — raw tokens
// ---------------------------------------------------------------------------

/** `@dua` Brand Clay. Dark primary and decoration; never under white text. */
val DuagenAIClay           = Color(0xFFD97757)
/** Text-safe Clay: light primary fill (white 4.75:1) and light brand text (4.51:1 on paper). */
val DuagenAIClayDeep       = Color(0xFFC0502B)
/** Pressed Clay fill in light (white 5.6:1). */
val DuagenAIClayPressed    = Color(0xFFBF360C)
val DuagenAIClayOn         = Color(0xFFFFFFFF)
/** `@dua` soft tint: selected nav pill, summary card, user bubble (light). */
val DuagenAIClaySoft       = Color(0xFFF6E3DB)
/** Clay ink on the soft tint: 5.37:1 on #F6E3DB. */
val DuagenAIClayInk        = Color(0xFF9A4122)

// Hero card tint — its OWN raw token, deliberately NOT DuagenAIClaySoft.
// The nav bar's selected pill and the Dua AI hero card used to resolve to
// the same constant, so restyling one silently restyled the other. They stay
// separate tokens, a shade apart.
val DuagenAIHeroCard       = Color(0xFFF9ECE5)

// Hero card fill in the DARK theme: the `@dua` dark tint #362219.
// Kept as its own raw token so the screen never carries the hex and so
// light/dark can diverge without touching the composable.
val DuagenAIHeroFill       = Color(0xFF362219)

/** `@dua` Ember: dots, glow, gradient end and the dark brand text (9.34:1 on #141413). */
val DuagenAIEmber          = Color(0xFFFFA359)

// Primary gradient — Clay → Ember. CTA / hero surfaces ke liye.
// Dono stop already-defined brand tokens hain, koi naya hex nahi.
val DuagenAIPrimaryGradient = Brush.linearGradient(
    colors = listOf(DuagenAIClay, DuagenAIEmber),
)

// Amber — tertiary accent (`@dua` status amber).
val DuagenAIAmber          = Color(0xFF8A6A00)
val DuagenAIAmberOn        = Color(0xFFFFFFFF)
val DuagenAIAmberSoft      = Color(0xFFFBF3D9)
val DuagenAIAmberInk       = Color(0xFF5C4700)

// Canvas / surfaces
/** Muted fill (`@dua` neutral 200): assistant bubbles, active nav pill, layer under the sheet. */
val DuagenAICanvas         = Color(0xFFECEAE7)
val DuagenAISurface        = Color(0xFFFFFFFF)
/** `@dua` Warm Paper: the light screen background. */
val DuagenAISurfaceLow     = Color(0xFFFAF9F5)
// Canvas `layer-base`: the darker layer under the sheet and the top bar (light).
val DuagenAILayerBase      = Color(0xFFECEAE7)
/** `glass`: the floating composer, white at 62%. */
val DuagenAIGlass          = Color(0x9EFFFFFF)

// Ink (text)
/** `action-black`: the voice and send circles. Light ink, dark paper. */
val DuagenAIActionBlack     = Color(0xFF141413)
val DuagenAIActionBlackDark = Color(0xFFFAF9F5)
val DuagenAIOnActionLight   = Color(0xFFFFFFFF)
/** `@dua` ink: 17.5:1 on paper. */
val DuagenAIInk            = Color(0xFF141413)
/** Secondary text: 5.42:1 on paper, 4.76:1 on the muted fill. */
val DuagenAIInk2           = Color(0xFF66666B)

// Lines
/** Hairline (`@dua` neutral 300). */
val DuagenAILine           = Color(0xFFE3DACC)
/** Strong border: 3.02:1 on paper, 3.18:1 on white. */
val DuagenAILineStrong     = Color(0xFF9A8F7F)

// Secondary — `@dua` lede ink (8.92:1 on paper).
val DuagenAISecondary      = Color(0xFF444746)
val DuagenAISecondaryOn    = Color(0xFFFFFFFF)

// Warning — `@dua` status amber. No M3 role; screens adopt it
// when a warning state is restyled.
val DuagenAIWarning        = Color(0xFF8A6A00)

// Error — `@dua` status error (6.16:1 on paper).
val DuagenAIError          = Color(0xFFB3262E)
val DuagenAIErrorOn        = Color(0xFFFFFFFF)
val DuagenAIErrorSoft      = Color(0xFFFBE7E8)
val DuagenAIErrorInk       = Color(0xFF410E0B)

// ---------------------------------------------------------------------------
//  Dark palette — raw tokens
// ---------------------------------------------------------------------------

/** Ink on the dark Clay fill: 5.9:1 on #D97757. */
val DuagenAIClayDarkOn     = Color(0xFF141413)
/** `@dua` dark tint: soft fills in dark (paper text 14.2:1, Ember 7.6:1). */
val DuagenAIClaySoftDark   = Color(0xFF362219)

val DuagenAIAmberDark      = Color(0xFFFFD452)
val DuagenAIAmberDarkOn    = Color(0xFF33290A)
val DuagenAIAmberDarkSoft  = Color(0xFF33290A)
val DuagenAIAmberDarkInk   = Color(0xFFFFD452)

/** `@dua` dark canvas. */
val DuagenAICanvasDark     = Color(0xFF141413)
/** `@dua` dark surface: cards and the dock. */
val DuagenAISurfaceDarkCard = Color(0xFF1E1E1C)
// Canvas `layer-base` in dark: one step under the canvas.
val DuagenAILayerBaseDark  = Color(0xFF0F0F0E)
/** Dark `glass`: the dark card surface at 62%. */
val DuagenAIGlassDark      = Color(0x9E1E1E1C)
/** `@dua` dark surface-raised. */
val DuagenAISurfaceDarkHigh = Color(0xFF262624)
/** `@dua` dark hairline: outline and chrome fill. */
val DuagenAISurfaceDarkHighest = Color(0xFF3A3A37)

val DuagenAIInkDark        = Color(0xFFFAF9F5)
/** Dark secondary text: 7.47:1 on #1E1E1C. */
val DuagenAIInk2Dark       = Color(0xFFADADB1)

// Secondary dark value (`@dua` dark lede).
val DuagenAISecondaryDark  = Color(0xFFD6D4CE)

val DuagenAIErrorDark      = Color(0xFFFF9A9A)
val DuagenAIErrorDarkOn    = Color(0xFF3A1417)
val DuagenAIErrorDarkSoft  = Color(0xFF3A1417)
val DuagenAIErrorDarkInk   = Color(0xFFFF9A9A)
