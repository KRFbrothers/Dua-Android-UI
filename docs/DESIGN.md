# Design

The tokens and the rules for new UI. `AGENTS.md` is the rulebook and wins where the two disagree. What each screen shows is in `docs/SCREENS.md`.

## Botanical Glass (Light) + Smoked Obsidian Glass (Dark)

The owner chose this palette on 25 Dec 2026 in place of Quiet Luxury. The palette and the core rules are in the root `DESIGN.md`; this file adds the rules for single components. `Dua-Duet` stays the reference for which parts a screen has. Keep these rules:
- Status colours did not change with the palette, apart from the dark error (`#FFB4AB`): success `#066A3B`, warning `#8A5F00` light and `#FFD100` dark, error `#B3261E` light, info `#0A6B6B` light and `#7FD3D8` dark.
- Glass: floating chrome has the soft shadow of `frostedChromeShadow` (4dp; ink at 30% light, black at 50% dark). It lays the canvas colour under the fill, so the shadow never shows through the glass. `Modifier.frostedGlass()` (message box, round icon buttons, floating title pill, voice captions) adds the 1dp specular rim of the root `DESIGN.md`. The selected dock tab is a quiet pill (`dockActive`) with a `borderStrong` ring and a `textPrimary` glyph, so the voice button is the only solid circle: forest green in light, Warm Chalk in dark. The Everything Hub button on Dua home uses the message box fill (`bgGlassSafe`), so it stands out in dark too. Cards and lists stay flat.
- Charts (`ChatChart.kt`, owner-approved mock-up 24 Dec 2026): one series in `accent`, names in `textSecondary`, numbers in `textPrimary`, a card with a `border` hairline. No second hue: a chart never tells things apart by colour alone.
- Floating chat card (`FloatingChats.kt`, look set by the owner 24 Dec 2026): `FloatingChatColors` in `core/designsystem/TeamilyTokens.kt`, one solid colour per state in light and dark: charcoal for Working, bronze (`DuagenAINeedsYou`, not the accent) for Needs you, green for Answer ready, red for Reply failed. The state is always written too.
- Material roles and shapes: `DuaGenAITheme.lightScheme` / `darkScheme` map secondary to the action ink, tertiary to info (`#0A6B6B` light, `#7FD3D8` dark) and surfaceVariant to `#EFEBE1` / `#232629`; `DuagenAIMaterialShapes` (`Shape.kt`) sets the five M3 slots to 6, 7, 12, 20 and 22dp. `DuaDuetSchemeTest` pins them.
- Typography: Lato for every role (`TeamilySansFontFamily`, `res/font/lato_*.ttf`, weights 400, 500, 600, 700 and 900); there is no serif family. Code, tags and commands use JetBrains Mono (`role.merge(TeamilyMonoStyle)`, `res/font/jetbrains_mono_*.ttf`, 400 and 500), and a timer or count that changes on screen uses `withTabularNumbers()`. Both families are SIL OFL 1.1 with the license text in `app/src/main/assets/licenses/`; every font family in `res/font` needs its own `<family>-OFL.txt` there. `TeamilyTypography` holds the scale and `DuaDuetTypographyTest` pins it. Inter and Newsreader are removed.
- Migration note: the canvas layout is the target. Code is moved to it one small PR at a time, and each PR deletes the old code it replaces (no duplicates, no leftovers). `HomeMode` stays on purpose: it is the internal switch the Dua and Chats dock tabs set, so the one `DuaNavKey.Home` draws either the Dua AI home or the Chats home; it is not a user toggle. Until a PR lands, `docs/SCREENS.md` describes the current app, not the target; update it in the PR that changes a screen.
- These values live only as tokens in `core/designsystem/`. Change a value there, in a token PR, never in a screen.

New UI follows the Dua app design (Dua Warm) layout with the palette above and is approved by the owner first, then coded one screen at a time.

- Offline status chrome: `OfflineStatusBanner` in `DuaFeedbackControls.kt` renders a slim, non-blocking top banner above `NavDisplay` in `DuaGenAINavHost.kt` when `LocalIsOnline` is `false`. It uses `teamilyPalette().warningSoft` as background and `teamilyPalette().warning` as foreground ink (WCAG AA contrast in light and dark), respects `rememberReduceMotion()`, and exposes `LiveRegionMode.Polite` semantics.

## Using the tokens

Use `MaterialTheme.colorScheme.*`, `MaterialTheme.typography.*`, `DuaGenAITextStyles.*`, or the tokens in `core/designsystem/` (`Color.kt`, `TeamilyTokens.kt`, `DuaGenAITheme.kt`, `TeamilyTypography.kt`, `Shape.kt`, `TeamilyEffects.kt`). Screens use these tokens and the shared components in `core/ui/`, never their own colour, font, size, or raw `TextStyle(` outside `core/designsystem/`. `FACT:` the rule holds today, 0 matches.

All app text is English (owner decision 23 Dec 2026); do not add Hinglish labels, hints or error messages. `app/src/main/res/values/strings.xml` is the one copy source. `FACT:` 0 `text = "..."` literals remain in `app/src/main/java`, 0 `Text("...")` literals, 0 `contentDescription = "..."` literals, 0 `SheetColumn(title = "...")` literals, 0 `SheetSectionLabel("...")` literals, 0 `SectionLabel("...")` literals and 0 `const val *_LABEL = "..."` declarations. Do not add more.
