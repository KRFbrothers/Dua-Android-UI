# Design

The tokens and the rules for new UI. `AGENTS.md` is the rulebook and wins where the two disagree. What each screen shows is in `docs/SCREENS.md`.

## Quiet Luxury (Silk Alabaster + Deep Espresso & Warm Bronze)

The owner selected Quiet Luxury (Silk Alabaster + Deep Espresso & Warm Bronze) to replace the Dua Warm 5 palette while keeping the same component chrome, typography, shapes, and semantic status colors. `Dua-Duet` stays the reference for which parts a screen has. Approved tokens, keep them:
- Light: canvas `#FAF8F5` (Warm Silk, with a subtle warm champagne radial ambient glow via `quietLuxuryAmbientGlow` in `TeamilyEffects.kt` respecting `rememberReduceMotion()`), surface `#FFFFFF`, muted/hero `#F1EBE3`, soft pill `#F6EFE7`, glass `#D9FFFFFF` (85% translucent white, safe fallback `#EBFFFFFF`, high-contrast `#F5FFFFFF`), ink `#1C1917` (Deep Espresso Black), muted ink `#6B655E`, line `#ECE8E1`, strong line `#857D73`, primary brushed bronze `#9C6B3B` with on-primary `#FFFFFF`, accent text `#7A512A`, action ink `#1C1917` with on-action `#FAF8F5`, success `#066A3B`, warning `#8A5F00`, error `#B3261E`.
- Dark: canvas `#141210` (Deep Espresso Obsidian), card `#1E1B18` (Smoked Espresso), muted/hero `#2A241E`, soft `#33281D`, line `#332D27`, strong line `#8E857A`, glass `#C71E1B18` (safe `#EB1E1B18`, high-contrast `#F51E1B18`), ink `#F5F2EB` (Warm Ivory), muted ink `#A8A096`, primary warm bronze `#C4935E` with on-primary `#141210`, accent text `#D4A874`, action ink `#F5F2EB`, warning `#FFD100`, error `#F2B8B5` with on-error `#601410`.
- Material roles and shapes: `DuaGenAITheme.lightScheme` / `darkScheme` map secondary to the action ink, tertiary to info (`#0A6B6B` light, `#7FD3D8` dark) and surfaceVariant to `#F1EBE3` / `#2A241E`; `DuagenAIMaterialShapes` (`Shape.kt`) sets the five M3 slots to 6, 7, 12, 20 and 22dp. `DuaDuetSchemeTest` pins them.
- Typography: Lato for every role (`TeamilySansFontFamily`, `res/font/lato_*.ttf`, weights 400, 500, 600, 700 and 900); there is no serif family. Code, tags and commands use JetBrains Mono (`role.merge(TeamilyMonoStyle)`, `res/font/jetbrains_mono_*.ttf`, 400 and 500), and a timer or count that changes on screen uses `withTabularNumbers()`. Both families are SIL OFL 1.1 with the license text in `app/src/main/assets/licenses/`; every font family in `res/font` needs its own `<family>-OFL.txt` there. `TeamilyTypography` holds the scale and `DuaDuetTypographyTest` pins it. Inter and Newsreader are removed.
- Migration note: the canvas layout is the target. Code is moved to it one small PR at a time, and each PR deletes the old code it replaces (no duplicates, no leftovers). `HomeMode` stays on purpose: it is the internal switch the Dua and Chats dock tabs set, so the one `DuaNavKey.Home` draws either the Dua AI home or the Chats home; it is not a user toggle. Until a PR lands, `docs/SCREENS.md` describes the current app, not the target; update it in the PR that changes a screen.
- These values live only as tokens in `core/designsystem/`. Change a value there, in a token PR, never in a screen.

New UI follows the Dua app design (Dua Warm) palette and is approved by the owner first, then coded one screen at a time.

- Offline status chrome: `OfflineStatusBanner` in `DuaFeedbackControls.kt` renders a slim, non-blocking top banner above `NavDisplay` in `DuaGenAINavHost.kt` when `LocalIsOnline` is `false`. It uses `teamilyPalette().warningSoft` as background and `teamilyPalette().warning` as foreground ink (WCAG AA contrast in Light and Warm Dark), respects `rememberReduceMotion()`, and exposes `LiveRegionMode.Polite` semantics.

## Using the tokens

Use `MaterialTheme.colorScheme.*`, `MaterialTheme.typography.*`, `DuaGenAITextStyles.*`, or the tokens in `core/designsystem/` (`Color.kt`, `TeamilyTokens.kt`, `DuaGenAITheme.kt`, `TeamilyTypography.kt`, `Shape.kt`, `TeamilyEffects.kt`). Screens use these tokens and the shared components in `core/ui/`, never their own colour, font, size, or raw `TextStyle(` outside `core/designsystem/`. `FACT:` the rule holds today, 0 matches.

All app text is English (owner decision 23 Dec 2026); do not add Hinglish labels, hints or error messages. `app/src/main/res/values/strings.xml` is the one copy source. `FACT:` 0 `text = "..."` literals remain in `app/src/main/java`, 0 `Text("...")` literals, 0 `contentDescription = "..."` literals, 0 `SheetColumn(title = "...")` literals, 0 `SheetSectionLabel("...")` literals, 0 `SectionLabel("...")` literals and 0 `const val *_LABEL = "..."` declarations. Do not add more.
