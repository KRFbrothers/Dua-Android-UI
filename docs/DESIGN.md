---
name: Botanical Glass
colors:
  # Light Mode — Core Surfaces & Neutrals (90% Calm Canvas)
  background: '#F3EFE6'
  surface: '#F3EFE6'
  surface-bright: '#FAF8F3'
  surface-dim: '#E6E1D6'
  surface-container-lowest: '#FAF8F3'
  surface-container-low: '#F6F2E9'
  surface-container: '#EFEBE1'
  surface-container-high: '#E9E4D9'
  surface-container-highest: '#E2DDD2'
  frosted-surface: '#FAF8F3'
  oat-border: '#E2DDD2'
  outline: '#717973'
  outline-variant: '#E2DDD2'
  # Light Mode — Ink & Typography
  on-background: '#1F241F'
  on-surface: '#1F241F'
  ink-charcoal: '#1F241F'
  on-surface-variant: '#5C645C'
  on-surface-variant-light: '#5C645C'
  olive-muted: '#5E635B'
  inverse-surface: '#181A1C'
  inverse-on-surface: '#F4F2EE'
  # Light Mode — Focused Accents (10% Botanical Forest & Sage)
  primary: '#14452F'
  on-primary: '#F2EFE9'
  primary-container: '#E1EAE3'
  on-primary-container: '#14452F'
  inverse-primary: '#52C488'
  surface-tint: '#14452F'
  secondary: '#4E5B53'
  on-secondary: '#FAF8F3'
  secondary-container: '#E1EAE3'
  on-secondary-container: '#14452F'
  tertiary: '#5F2E30'
  on-tertiary: '#FAF8F3'
  tertiary-container: '#F4DFDE'
  on-tertiary-container: '#44191B'
  error: '#BA1A1A'
  on-error: '#FFFFFF'
  error-container: '#FFDAD6'
  on-error-container: '#93000A'
  # Dark Mode — Smoked Obsidian Glass (Clean Neutral Base + 5% Micro-Accent)
  dark-background: '#0E0F10'
  dark-surface: '#0E0F10'
  dark-surface-elevated: '#181A1C'
  dark-surface-container-high: '#232629'
  dark-active-tile: '#F4F2EE'
  dark-on-active-tile: '#111314'
  dark-on-surface: '#F4F2EE'
  dark-on-surface-variant: '#9A9DA1'
  on-surface-variant-dark: '#9A9DA1'
  dark-primary-accent: '#52C488'
  dark-on-primary: '#0E0F10'
  dark-secondary-container: '#232629'
  dark-on-secondary-container: '#F4F2EE'
  dark-border: '#2A2D31'
  dark-error: '#FFB4AB'
  dark-on-error: '#690005'
typography:
  display-sm:
    fontFamily: Lato
    fontSize: 36px
    fontWeight: '700'
    lineHeight: 44px
    letterSpacing: -0.02em
  display-sm-mobile:
    fontFamily: Lato
    fontSize: 28px
    fontWeight: '700'
    lineHeight: 36px
    letterSpacing: -0.015em
  headline-lg:
    fontFamily: Lato
    fontSize: 32px
    fontWeight: '700'
    lineHeight: 40px
    letterSpacing: -0.015em
  headline-lg-mobile:
    fontFamily: Lato
    fontSize: 24px
    fontWeight: '700'
    lineHeight: 32px
    letterSpacing: -0.01em
  headline-md:
    fontFamily: Lato
    fontSize: 22px
    fontWeight: '700'
    lineHeight: 28px
    letterSpacing: -0.01em
  headline-sm:
    fontFamily: Lato
    fontSize: 18px
    fontWeight: '700'
    lineHeight: 24px
    letterSpacing: 0em
  title-lg:
    fontFamily: Lato
    fontSize: 17px
    fontWeight: '600'
    lineHeight: 24px
    letterSpacing: 0em
  title-md:
    fontFamily: Lato
    fontSize: 15px
    fontWeight: '600'
    lineHeight: 20px
    letterSpacing: 0.005em
  body-lg:
    fontFamily: Lato
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
    letterSpacing: 0.01em
  body-md:
    fontFamily: Lato
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 20px
    letterSpacing: 0.01em
  body-sm:
    fontFamily: Lato
    fontSize: 12px
    fontWeight: '400'
    lineHeight: 16px
    letterSpacing: 0.015em
  label-lg:
    fontFamily: Lato
    fontSize: 14px
    fontWeight: '600'
    lineHeight: 20px
    letterSpacing: 0.01em
  label-md:
    fontFamily: Lato
    fontSize: 12px
    fontWeight: '600'
    lineHeight: 16px
    letterSpacing: 0.02em
  label-sm:
    fontFamily: Lato
    fontSize: 12px
    fontWeight: '500'
    lineHeight: 16px
    letterSpacing: 0.02em
rounded:
  sm: 0.625rem
  DEFAULT: 0.875rem
  md: 1.25rem
  lg: 1.5rem
  full: 9999px
spacing:
  gutter: 1rem
  margin: 1.25rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.5rem
  space-xl: 2rem
---

# Design — Botanical Glass

The tokens and the rules for new UI. `AGENTS.md` is the rulebook and wins where the two disagree. What each screen shows is in `docs/SCREENS.md`.

## Brand & Style

Botanical Glass is a calm, tactile design system for Dua-Android-UI — warm Oat Beige + Deep Forest Green in Light Mode, paired with clean neutral Smoked Obsidian Glass in Dark Mode. It prioritizes long-session readability and low-friction daily organization without clinical pure-white glare, muddy dark-green washes, or neon AI noise.

The aesthetic follows a Hybrid Glass rule: 90% calm, matte readable canvas for chat threads and content, paired with translucent frosted-glass floating chrome (top navigation, composer pill, bottom dock, modal sheets, and Everything Hub control tiles).

## Source of Truth (Android Compose)

- **Raw Color Tokens:** `app/src/main/java/ai/duagenai/design/core/designsystem/Color.kt`
- **Semantic Palette & Motion:** `TeamilyTokens.kt`, `DuaGenAITheme.kt` (`MaterialExpressiveTheme` + `MotionScheme.expressive()`)
- **Frosted Glass & Motion:** `TeamilyEffects.kt` (`Modifier.frostedGlass`, `rememberReduceMotion`)
- **Rule:** Never hardcode `Color(0x...)` inside Composables; always read `MaterialTheme.colorScheme` or `teamilyPalette()`. Keep `HeroCardTintTest`, `DuaDuetSchemeTest`, `DuaOrbPaletteTest`, `FrostedChromeTest`, and `DuaGenAINavHostTest` synced with `Color.kt`.

## Colors

Every token in this section matches the YAML frontmatter verbatim:

### Light Mode (Botanical Glass — Oat Beige + Deep Forest Green)

- **Canvas (`#F3EFE6`):** Oat Beige backdrop (`background` / `surface`) that eliminates harsh pure-white glare.
- **Elevated & Frosted Surface (`#FAF8F3`):** Creamy Travertine (`surface-bright` / `frosted-surface`), used solid on cards and at 85% opacity (`rgba(250, 248, 243, 0.85)`) on frosted floating bars (92% reduced-blur fallback, 96% high-contrast fallback).
- **Hairline Border (`#E2DDD2`):** Warm Stone (`oat-border` / `outline-variant`) for crisp 1dp structural edges.
- **Primary Accent (`#14452F`):** Deep Forest Green for high-intent CTAs, voice orb, and active states, paired with `#F2EFE9` (`on-primary`) text/icons.
- **Active Containers (`#E1EAE3`):** Earthy Sage (`primary-container` / `secondary-container`) for active dock pills, chips, and user chat bubbles.
- **Typography:** `#1F241F` (`on-surface`) primary ink, `#5C645C` (`on-surface-variant`) secondary text/timestamps, and `#5E635B` (`olive-muted`) inactive icons.

### Dark Mode (Smoked Obsidian Glass — Neutral Depth + Crisp Glass + 5% Micro-Accent)

- **Neutral Surfaces (`#0E0F10` / `#181A1C` / `#232629`):** Smoked Obsidian canvas (`dark-background` / `dark-surface`), Smoked Graphite cards (`dark-surface-elevated`), and Elevated Charcoal user bubbles & inactive glass tiles (`dark-surface-container-high` / `dark-secondary-container`) — zero green tint in backgrounds so text and glass layers stay razor-sharp.
- **High-Contrast Active Tiles (`#F4F2EE`):** Warm Chalk (`dark-active-tile`) paired with `#111314` (`dark-on-active-tile`) ink for active Everything Hub control tiles and high-intent pills, matching modern Android Control Center clarity.
- **Typography:** `#F4F2EE` (`dark-on-surface`) Warm Chalk primary ink and `#9A9DA1` (`dark-on-surface-variant`) cool silver-gray secondary text and icons.
- **5% Micro-Accent (`#52C488`):** Crisp Botanical Emerald (`dark-primary-accent`) used sparingly on live status dots, voice orb accents, active progress bars, and primary CTA highlights, paired with `#0E0F10` (`dark-on-primary`) ink.
- **Borders & Errors:** `#2A2D31` (`dark-border`) for matte cards, `rgba(255, 255, 255, 0.14)` for frosted glass rims, and `#FFB4AB` (`dark-error`) on `#690005` (`dark-on-error`) for dark-mode error states.

## Typography

Lato is bundled in `res/font/` across weights 400 (`lato_regular`), 500 (`lato_medium`), 600 (`lato_semibold`), 700 (`lato_bold`), and 900 (`lato_black`), paired with JetBrains Mono (regular / medium) for code and tabular metadata.

- **Minimum Floor:** 12sp across all labels and metadata to preserve glanceable readability.
- **Responsive Scaling:** On mobile viewports, `display-sm-mobile` (28sp) and `headline-lg-mobile` (24sp) replace desktop sizes (36sp / 32sp).

## Layout & Spacing

- **Fluid Grid:** Mobile-first ergonomics with 16dp–20dp horizontal margins and 16dp gutters; adapts cleanly to List-Detail panes on foldables and tablets.
- **3-Zone Vertical Architecture:** Floating frosted top bar, full-bleed scrollable content area (with edge-to-edge system bar insets), and floating bottom chrome stack (composer pill + 3+1 navigation dock).

## Elevation, Glass & Compose Rules

- **Hybrid Glass Rule:** Apply backdrop blur only to floating navigation, composer pill, bottom dock, modal sheets, and Everything Hub bento tiles. Keep chat messages and long reading lists on clean matte surfaces (`#FAF8F3` Light / `#181A1C` Dark) for zero eye fatigue and smooth scrolling.
- **Jetpack Compose (Haze):** Use a single shared `HazeState` (`LocalGlassSource`) with `16.dp`–`20.dp` blur radius, translucent tint (`rgba(250, 248, 243, 0.85)` Light / `rgba(24, 26, 28, 0.78)` Dark), and a subtle `1.dp` top-left specular rim highlight (`Brush.linearGradient` using `rgba(255, 255, 255, 0.14)` in Dark Mode).
- **Reduced Motion & High Contrast Fallback:** Honor `rememberReduceMotion()` and `high_text_contrast_enabled` by switching to high-opacity matte fills (`bgGlassA11y`) and snapping transitions.

## Shapes & Touch Targets

- **Pill-Shaped Chrome:** Full capsule radii (`999.dp`) for floating bars, composer, chips, avatars, and dock; 14dp–22dp rounded corners for cards and 28dp top corners for bottom sheets.
- **Accessibility Touch Floor:** Even when a circular button's visual surface is 40dp × 40dp, enforce a minimum 48dp × 48dp interactive touch target across all buttons, icon controls, and tiles.

## Components

- **Primary / Voice Action Button:** Visual 40dp × 40dp (48dp touch target) or pill. Light: `#14452F` fill + `#F2EFE9` icon. Dark: `#F4F2EE` pill or `#52C488` accent button with `#0E0F10` ink. Subtle spring press (`teamilyPressScale`) + haptic feedback.
- **Icon / Ghost Buttons:** 48dp touch target (36dp–40dp visual), `#5E635B` icon in Light Mode, `#9A9DA1` in Dark Mode.
- **Chips & User Bubbles:** Capsule (`rounded-full`) for chips and 20dp rounded for bubbles. Light: `#E1EAE3` fill + `#14452F` text; Dark: `#232629` fill + `#F4F2EE` text (active toggles switch to `#F4F2EE` fill + `#111314` ink).
- **Composer Pill:** Full-width frosted capsule with `#1F241F` / `#F4F2EE` input text and `#5C645C` / `#9A9DA1` placeholder.
- **Navigation Dock (3+1):** Split floating 58dp-tall frosted pill for 3 primary tabs + detached 58dp × 58dp circular Agents button.
- **Cards & Lists:** Solid `#FAF8F3` + 1dp `#E2DDD2` border (Light) or `#181A1C` + 1dp `#2A2D31` border (Dark).
- **Checkboxes & Radio Buttons:** 20dp × 20dp visual (48dp touch target), `#E2DDD2` / `#2A2D31` unselected border, `#14452F` (Light) / `#52C488` (Dark) active fill.

## Using the tokens

Use `MaterialTheme.colorScheme.*`, `MaterialTheme.typography.*`, `DuaGenAITextStyles.*`, or the tokens in `core/designsystem/` (`Color.kt`, `TeamilyTokens.kt`, `DuaGenAITheme.kt`, `TeamilyTypography.kt`, `Shape.kt`, `TeamilyEffects.kt`). Screens use these tokens and the shared components in `core/ui/`, never their own colour, font, size, or raw `TextStyle(` outside `core/designsystem/`. `FACT:` the rule holds today, 0 matches.

All app text is English (owner decision 23 Dec 2026); do not add Hinglish labels, hints or error messages. `app/src/main/res/values/strings.xml` is the one copy source. `FACT:` 0 `text = "..."` literals remain in `app/src/main/java`, 0 `Text("...")` literals, 0 `contentDescription = "..."` literals, 0 `SheetColumn(title = "...")` literals, 0 `SheetSectionLabel("...")` literals, 0 `SectionLabel("...")` literals and 0 `const val *_LABEL = "..."` declarations. Do not add more.
