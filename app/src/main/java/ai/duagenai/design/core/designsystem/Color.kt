package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ===========================================================================
//  DuagenAI — Color.kt
//  ---------------------------------------------------------------------------
//  YAHI EK FILE me hex literals hain. Kisi bhi composable me Color(0xFF...) mat
//  likho — hamesha MaterialTheme.colorScheme.<role> use karo, taaki light/dark
//  apne aap switch ho.
//
//  Source: DuagenAI Android design reference (brand token palette) + M3 slot
//  mapping. Contrast ratios sRGB relative luminance se verify kiye gaye hain
//  (WCAG AA: text 4.5:1, non-text/UI 3:1).
//
//  NOTE: `tertiary` original design tokens me nahi tha — teal accent derive
//  kiya gaya hai (secondary mint se alag rakhne ke liye). Baaki sab brand
//  tokens se seedha mapped hai.
//
//  Live app theme is still `DuaGenAITheme` in this same package. It reads these
//  tokens. Dark primary stays `DuagenAIGreen` (#087C45), not `DuagenAIGreenDark`,
//  because `DuaGenAINavHostTest` freezes that green in both schemes.
// ===========================================================================

// ---------------------------------------------------------------------------
//  Brand palette — raw tokens (design se)
// ---------------------------------------------------------------------------

// Primary — brand green
val DuagenAIGreen          = Color(0xFF087C45)
val DuagenAIGreenOn        = Color(0xFFFFFFFF)
val DuagenAIGreenSoft      = Color(0xFFDDF3E5)
val DuagenAIGreenInk       = Color(0xFF066A3B)

// Hero card tint — its OWN raw token, deliberately NOT DuagenAIGreenSoft.
// The nav bar's selected pill and the Dua AI hero card used to resolve to
// the same constant, so restyling one silently restyled the other. They stay
// separate tokens even though the real Teamily AI app paints them almost the
// same pale green.
val DuagenAIHeroCard      = Color(0xFFDDF3E6)

// Hero card fill in the DARK theme, taken 1:1 from the Teamily AI reference
// screenshot (#253D30). Kept as its own raw token so the screen never carries
// the hex and so light/dark can diverge without touching the composable.
val DuagenAIHeroFill      = Color(0xFF253D30)

// Mint accent — sirf dots / indicators ke liye, TEXT ke liye nahi
val DuagenAIMint           = Color(0xFF42D982)

// Primary gradient — brand green → mint. CTA / hero surfaces ke liye.
// Dono stop already-defined brand tokens hain, koi naya hex nahi.
val DuagenAIPrimaryGradient = Brush.linearGradient(
    colors = listOf(DuagenAIGreen, DuagenAIMint),
)

// Teal — derived tertiary accent
val DuagenAITeal           = Color(0xFF0A6B6B)
val DuagenAITealOn         = Color(0xFFFFFFFF)
val DuagenAITealSoft       = Color(0xFFD3EDEC)
val DuagenAITealInk        = Color(0xFF00494C)

// Canvas / surfaces
val DuagenAICanvas         = Color(0xFFEEF2EF)
val DuagenAISurface        = Color(0xFFFFFFFF)
val DuagenAISurfaceLow     = Color(0xFFF6F8F5)
// Dua Gen Ai canvas `layer-base`: the darker layer under the sheet and the top bar (light).
val DuagenAILayerBase      = Color(0xFFEBEFEA)
/** Dua Warm `glass`: the floating composer, white at 62%. */
val DuagenAIGlass          = Color(0x9EFFFFFF)

// Ink (text)
/** Dua Warm `action-black`: the voice and send circles. Light near-black, dark pale green. */
val DuagenAIActionBlack     = Color(0xFF17201B)
val DuagenAIActionBlackDark = Color(0xFFCBE7D2)
val DuagenAIOnActionLight   = Color(0xFFFFFFFF)
val DuagenAIInk            = Color(0xFF182B23)
// Dua Warm light on-surface-variant (6 Dec 2026).
val DuagenAIInk2           = Color(0xFF59625D)

// Lines
val DuagenAILine           = Color(0xFFDDE6E0)
val DuagenAILineStrong     = Color(0xFF7D8D84)

// Secondary — Dua Warm light secondary / on-secondary (6 Dec 2026).
val DuagenAISecondary      = Color(0xFF42664D)
val DuagenAISecondaryOn    = Color(0xFFFFFFFF)

// Warning — Dua Warm light warning. No M3 role; screens adopt it
// when a warning state is restyled to the Dua Warm design.
val DuagenAIWarning        = Color(0xFF9B6E00)

// Error
val DuagenAIError          = Color(0xFFB3261E)
val DuagenAIErrorOn        = Color(0xFFFFFFFF)
val DuagenAIErrorSoft      = Color(0xFFF9DEDC)
val DuagenAIErrorInk       = Color(0xFF410E0B)

// ---------------------------------------------------------------------------
//  Dark palette — raw tokens
// ---------------------------------------------------------------------------

val DuagenAIGreenDark      = Color(0xFFCBE7D2)
val DuagenAIGreenDarkOn    = Color(0xFF17201B)
val DuagenAIGreenDarkSoft  = Color(0xFF235039)
val DuagenAIGreenDarkInk   = Color(0xFFA2E4B6)

val DuagenAIBrandSoftDark  = Color(0xFF183826)

val DuagenAITealDark       = Color(0xFF7FD3D8)
val DuagenAITealDarkOn     = Color(0xFF00363A)
val DuagenAITealDarkSoft   = Color(0xFF004F53)
val DuagenAITealDarkInk    = Color(0xFF9BF0F4)

// Dark card surface, Dua Warm `surface-card` (owner decision 8 Dec 2026).
val DuagenAISurfaceDarkCard = Color(0xFF282E2C)
// Dua Gen Ai canvas `layer-base` in dark.
val DuagenAILayerBaseDark  = Color(0xFF131715)
/** Dua Warm dark `glass`: the dark card surface at 62%. */
val DuagenAIGlassDark      = Color(0x9E282E2C)
val DuagenAISurfaceDarkHigh = Color(0xFF272E2B)
val DuagenAISurfaceDarkHighest = Color(0xFF323B36)

val DuagenAIInkDark        = Color(0xFFF7F9F7)
// Dua Warm dark on-surface-variant (6 Dec 2026).
val DuagenAIInk2Dark       = Color(0xFFB4BFB8)

// Secondary dark value.
val DuagenAISecondaryDark  = Color(0xFFA8D0B1)

val DuagenAIErrorDark      = Color(0xFFF2B8B5)
val DuagenAIErrorDarkOn    = Color(0xFF601410)
val DuagenAIErrorDarkSoft  = Color(0xFF8C1D18)
val DuagenAIErrorDarkInk   = Color(0xFFF9DEDC)
