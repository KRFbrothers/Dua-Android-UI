# Design

The tokens and the rules for new UI. `AGENTS.md` is the rulebook and wins where the two disagree. What each screen shows is in `docs/SCREENS.md`.

## Dua Warm

The owner supplied this design system and its 35 phone screens (light and dark) on 22 Dec 2026. It replaces Aibo Paper-Minimalist + Brand Clay as the palette, type and component-chrome authority. Aibo, the `Dua-Duet` theme values, Google Stitch, Penpot and older exports are history; where text below still says Clay or Newsreader, or an old comment conflicts with this section, this section wins and the text is corrected, not the design. `Dua-Duet` stays the reference for which parts a screen has. Approved tokens, keep them:
- Light: canvas `#F2F1EC` (warm off-white, owner decision 22 Dec 2026), surface `#FFFFFF`, muted/hero `#E7E5DE`, glass `#BDFFFFFF`, ink `#182B23`, muted ink `#59625D`, line `#DCDAD2`, strong line `#7A867E`, primary green `#087C45` with on-primary `#FFFFFF`, soft `#DDF3E5`, accent text `#066A3B`, action ink `#17201B`, warning `#8A5F00`, error `#B3261E`.
- Dark: canvas `#1D2120`, card `#282E2C`, muted `#323B36`, line `#465048`, strong line `#7A867E`, glass `#B8282E2C`, ink `#F7F9F7`, muted ink `#B4BFB8`, primary green `#087C45` with on-primary `#FFFFFF`, accent text `#A2E4B6`, soft `#235039`, action ink `#CBE7D2`, warning `#FFD100`, error `#F2B8B5` with on-error `#601410`.
- Material roles and shapes: `DuaGenAITheme.lightScheme` / `darkScheme` map secondary to the action ink, tertiary to info (`#0A6B6B` light, `#7FD3D8` dark) and surfaceVariant to `#E7E5DE` / `#323B36`; `DuagenAIMaterialShapes` (`Shape.kt`) sets the five M3 slots to 6, 7, 12, 20 and 22dp. `DuaDuetSchemeTest` pins them.
- Typography: Lato for every role (`TeamilySansFontFamily`, `res/font/lato_*.ttf`, weights 400, 500, 600, 700 and 900); there is no serif family. Code, tags and commands use JetBrains Mono (`role.merge(TeamilyMonoStyle)`, `res/font/jetbrains_mono_*.ttf`, 400 and 500), and a timer or count that changes on screen uses `withTabularNumbers()`. Both families are SIL OFL 1.1 with the license text in `app/src/main/assets/licenses/`; every font family in `res/font` needs its own `<family>-OFL.txt` there. `TeamilyTypography` holds the scale and `DuaDuetTypographyTest` pins it. Inter and Newsreader are removed.
- Migration note: the canvas layout is the target. Code is moved to it one small PR at a time, and each PR deletes the old code it replaces (no duplicates, no leftovers). `HomeMode` stays on purpose: it is the internal switch the Dua and Chats dock tabs set, so the one `DuaNavKey.Home` draws either the Dua AI home or the Chats home; it is not a user toggle. Until a PR lands, `docs/SCREENS.md` describes the current app, not the target; update it in the PR that changes a screen.
- These values live only as tokens in `core/designsystem/`. Change a value there, in a token PR, never in a screen.

New UI follows the Dua app design (Dua Warm) palette and is approved by the owner first, then coded one screen at a time.

- Offline status chrome: `OfflineStatusBanner` in `DuaFeedbackControls.kt` renders a slim, non-blocking top banner above `NavDisplay` in `DuaGenAINavHost.kt` when `LocalIsOnline` is `false`. It uses `teamilyPalette().warningSoft` as background and `teamilyPalette().warning` as foreground ink (WCAG AA contrast in Light and Warm Dark), respects `rememberReduceMotion()`, and exposes `LiveRegionMode.Polite` semantics.

## Using the tokens

Use `MaterialTheme.colorScheme.*`, `MaterialTheme.typography.*`, `DuaGenAITextStyles.*`, or the tokens in `core/designsystem/` (`Color.kt`, `TeamilyTokens.kt`, `DuaGenAITheme.kt`, `TeamilyTypography.kt`, `Shape.kt`, `TeamilyEffects.kt`). Screens use these tokens and the shared components in `core/ui/`, never their own colour, font, size, or raw `TextStyle(` outside `core/designsystem/`. `FACT:` the rule holds today, 0 matches.

All app text is English (owner decision 23 Dec 2026); do not add Hinglish labels, hints or error messages. `app/src/main/res/values/strings.xml` is the one copy source. `FACT:` 0 `text = "..."` literals remain in `app/src/main/java`, 0 `Text("...")` literals, 0 `contentDescription = "..."` literals, 0 `SheetColumn(title = "...")` literals, 0 `SheetSectionLabel("...")` literals, 0 `SectionLabel("...")` literals and 0 `const val *_LABEL = "..."` declarations. Do not add more.
