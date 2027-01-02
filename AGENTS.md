# AGENTS.md

Rules for any agent or human in `Dua-Android-UI`. Dua is a private Android app for its owner: Kotlin, Jetpack Compose, one Gradle module, a UI client for two backends in `KRFbrothers/Dua-Backend`. It is installed from this repository's debug APK releases. No store listing, billing or scale work unless the owner asks.

**Always**
- Make the smallest change that does the task, in the existing file.
- Put strings in `strings.xml`, colours in `core/designsystem/`, and keep touch targets at 48dp.
- Say what you ran, what you could not run, and what you did not verify.

**Ask the owner first**
- Merging a PR or publishing a release, every time.
- Adding or upgrading a dependency.
- Adding, moving or removing a screen, tab or feature, or bringing a deleted one back.

**Never**
- Run tests, lint, R8 or any Gradle build on the owner's machine. It hangs; GitHub Actions runs them.
- Push to `main`, or commit a secret. This repository is public (seen on GitHub, 23 Dec 2026).
- Weaken a test, or say a check passed when you did not read a green result.

## 1. Shape

All code is under `app/src/main/java/ai/duagenai/design/`:

| Folder | What goes there |
| --- | --- |
| `feature/<name>/` | One feature: `ui/`, plus `navigation/` and `data/` when it needs them |
| `core/ui/` | Composables that more than one feature uses |
| `core/designsystem/` | Colours, type, shapes: the only place for a colour value |
| `core/data/`, `core/network/`, `core/model/` | Repositories and API clients, HTTP and sockets, data classes |
| `core/common/`, `core/di/` | Helpers without UI, and `AppContainer.kt`, where dependencies are wired by hand |
| `nav/` | Navigation 3 keys, the navigator and the nav host |

A ViewModel owns the state as one `StateFlow`, with one-time events in a `Channel`. A `*Route` collects it and feeds a stateless `*Screen` (shortened from `ComputersRoute.kt`):

```kotlin
@Composable
fun ComputersRoute(viewModel: ComputersViewModel, onOpenDrawer: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ComputersScreen(uiState = uiState, onOpenDrawer = onOpenDrawer, onRetry = viewModel::load)
}

// In a screen: text from strings.xml, colour from the theme, 36dp drawn but 48dp tappable.
Icon(
    imageVector = icon,
    contentDescription = stringResource(R.string.computers_refresh_cd),
    tint = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.minTouchTarget().size(36.dp),
)
```

**Read these when the task touches them.** Read the whole part before you start, and update it in the same PR.

| Read | When |
| --- | --- |
| `docs/SCREENS.md` | Changing any screen, sign-in, permissions, or moving a file: what each screen shows, how it is wired, file counts per folder |
| `docs/DECISIONS.md` | Adding, moving or removing a screen, tab or tile |
| `docs/DESIGN.md` | Any colour, font, size or shape, or new UI |
| `docs/BUILD.md` | Gradle, versions, signing, CI or a release |
| `docs/FEATURE_TEMPLATE.md` | Building a new feature |

## 2. Stack

Kotlin with Compose Material 3 and Navigation 3, `minSdk` 24, `compileSdk` 37, JDK 21. JSON is parsed by hand over `HttpURLConnection`: no Hilt, Koin, Retrofit, OkHttp or Room. Versions live in `app/build.gradle.kts`; there is no version catalog. Do not copy version numbers into this file.

## 3. Commands

Safe to run here (no Gradle or Android SDK needed):

```bash
node scripts/check-agents-md.mjs             # checks this file and docs/ against the code, takes seconds
ktlint "app/src/**/*.kt" "**/*.kts"          # standalone Kotlin style check (ktlint 2.0.0, no Gradle, matches CI kotlin-style, 6.18)
ktlint --format "app/src/**/*.kt" "**/*.kts" # auto-formats Kotlin sources and scripts to match .editorconfig (ktlint_official)
git config core.hooksPath .githooks          # opt-in local pre-commit hook (check-agents-md + ktlint + gitleaks, no Gradle)
git status --short && git diff               # read both before every commit
gh pr checks <number>                        # result of the checks on GitHub
gh run view <run-id> --log-failed            # why a check failed
```

GitHub Actions only, never on the owner's machine (6.18): `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:minifyReleaseWithR8`, `:app:assembleDebug`. Push a branch and open a draft PR to run them.

## 4. What must never be committed

Keystores, `keystore.properties`, `signing.properties`, `google-services.json`, `.env` files, tokens and keys. Anyone can read what is pushed, PR text and screenshots included. Read `git diff --cached` line by line before a push. CI runs `Secret scan` (Gitleaks in `.github/workflows/agents-md-check.yml`) on every PR and push to `main`; enable `.githooks/pre-commit` (`git config core.hooksPath .githooks`) for local staged scans. A committed secret is reported and rotated, never quietly deleted in a later commit.

## 5. Branch and PR

- Branch from `main` as `feat/<topic>`, `fix/<topic>`, `chore/<topic>` or `docs/<topic>`. One topic per PR, opened as a draft.
- Commit titles are plain sentences in the imperative: "Show Quick Skills failures instead of hiding them".
- The PR body has the 3 to 6 line Hinglish summary of 6.5.
- `main` is protected on GitHub since 23 Dec 2026, for the owner too: changes come only through a PR, and `AGENTS.md claims`, `Secret scan` and `PR checks gate` (which covers unit tests, lint, R8, and `Kotlin style`) must pass on a branch that is up to date with `main` (read on GitHub, 1 Jan 2027). Never change the protection without an explicit owner yes. A merge to `main` publishes an APK release.

## 6. Rules

Code comments and docs cite these numbers. Do not renumber them.

**6.1 Read-only by default.** Change nothing until the task asks, then the smallest safe change.

**6.2 Ambiguous task: ask, do not guess.** One short question with 2 to 4 options, one marked `(Recommended)`, and what the wrong pick costs. Ask only when the answer changes the work. Never build the wrong thing and report it as done.

**6.3 One phase, then stop.** Report it, say what you did not do, and stop for review. If a command fails, retry with a fix at most 3 times, then stop with the exact command and error.

**6.4 Never push to `main`.** Push a branch, open a PR, and get an explicit owner yes in the PR thread before you merge or publish a release, every time.

**6.5 Every PR carries a short Hinglish summary.** 3 to 6 lines: what changed, why, what you ran, what you could not run, and the risk. The owner decides from that, not from the diff.

**6.6 Never weaken a test to make it pass.** No deleted assertion, no `@Ignore`, no loosened expected value, no changed `@Config`. Fix the code. If a test is wrong, say why in the PR body and change it in its own commit.

**6.7 Every claim carries a file path** plus a function, class, constant or heading, never a line number: those rot in one or two commits. Label a claim `FACT` (read in the file), `ASSUMPTION` (your guess) or `Not found in code`. No invented test result and no number carried over from the backend repo.

**6.8 CI checks this file.** `scripts/check-agents-md.mjs` checks every machine-checkable claim here and in `docs/SCREENS.md`, `docs/DECISIONS.md`, `docs/DESIGN.md` and `docs/BUILD.md`. Never delete a check to make it pass. A new checkable claim brings its check in the same PR. Keep this file short: detail and history go in `docs/`.

**6.9 In-place edits only, no duplicates.** Never `*V2.kt`, `*New.kt`, `*Copy.kt` or an unrequested helper. Search for an existing equivalent first.

**6.10 No dependency add or upgrade without owner approval.**

**6.11 Compose only, no XML UI.** `themes.xml` exists only for the launch window theme. Do not port a web UI.

**6.12 Zero hardcoded colors outside the design tokens.** No `Color(0xFF...)`, `Color.White`, `Color.Black` or `Color.Gray` outside `core/designsystem/`. Use `MaterialTheme.colorScheme.*` or the tokens, and never a screen's own font or size.

**6.13 48dp touch targets.** Use the helpers in `core/ui/TouchTargets.kt`.

**6.14 Strings in `strings.xml`, in English.** No Hinglish labels, hints or errors in the app (owner decision 23 Dec 2026).

**6.15 UI design freeze.** On a data or API task, do not change colors, typography, spacing, shapes or navigation unless the task asks.

**6.16 No database here.** A change that adds one also adds the backend repo's migration rules to this file, and ships a migration plus a rollback.

**6.17 One official agent.** Its id is `dua-ai` and its shown name is `Dua`. Never add a second official or pinned agent, bring back a retired one, or invent a skill list.

**6.18 Tests, lint and R8 run only on GitHub Actions.** The owner's laptop is low on RAM and hangs. Push, open a draft PR, and read the result there.

**6.19 The design is "Dua app design (Botanical Glass)".** Its colours are the owner's Botanical Glass (light) and Smoked Obsidian Glass (dark) palette (25 Dec 2026; light values changed to "Warm saaf" on 2 Jan 2027; root `DESIGN.md`). It wins over any older design or comment that names Aibo, Clay or Stitch. `Dua-Duet` is the reference only for which parts a screen has. The owner approves new UI first; then it is coded one screen at a time.

## 7. Cross-repo

These are contracts with `KRFbrothers/Dua-Backend`. Do not change one without the matching backend change, and update its `API_CONTRACT.md` with it:

- the `X-Dua-Native: 1` header, sent on every call, anonymous ones too
- no redirects on authenticated requests (`instanceFollowRedirects` false), so a 3xx cannot carry the bearer token to another host
- the auth header handling and the SSE `delta` field name
- `POST /api/chat` for personal chat and `/api/agent/chat` (`AGENT_GATEWAY_PATH` in `RemoteChatDataSource.kt`) for agent chat, both on the Node API; only agent action approvals call the Python engine directly
- both hosts come from `BuildConfig` through `ApiConfig`, never a literal in a screen

## 8. Done

- [ ] The behaviour works, the existing file was edited in place, and no unrelated file changed.
- [ ] `node scripts/check-agents-md.mjs` passes, and `docs/` matches what you changed.
- [ ] GitHub Actions `PR checks gate` (unit tests, lint, R8, `Kotlin style`), `AGENTS.md claims`, and `Secret scan` are green on the PR's head commit, or the exact error is reported.
- [ ] No hardcoded colour or string, no touch target under 48dp, no secret in the diff.
- [ ] Every limitation is named, with the check you could not run.
