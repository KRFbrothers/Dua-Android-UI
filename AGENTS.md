# AGENTS.md

Rules for any agent or human in `Dua-Android-UI` (formerly `teamily-android-ui`). Read before touching a file. A rulebook, not a history.

**Goal.** Dua Gen AI is a private app for the owner and a friend circle of at most 20 people, installed from the debug APK releases of this repository. It is not on the Play Store and has no billing. Build for that size: no store listing, payments or scale work unless the owner asks for it.

**Citations.** Name the file plus a function, class, constant or heading, never a line number. Numbers rot in one or two commits: the previous revision of this file carried 94 of them, and the backend repo watched `API_CONTRACT.md` shift 15 to 25 lines under one new section at the top. A name survives that. Label each code claim `FACT` (read in the file), `ASSUMPTION` (your guess) or `Not found in code`. Never present an assumption as a fact. `CLAUDE.md`, `.aider.conf.yml` and `.gemini/settings.json` all point at this file, so every agent reads what you write here.

## 1. Shape

Kotlin plus Jetpack Compose, one Gradle module `:app`, `rootProject.name = "DuaGenAI"` (`settings.gradle.kts`). The Gradle root is the repo root; there is no `android/` directory. `applicationId` and `namespace` are `ai.duagenai.design`. 69 Kotlin files sit under `app/src/main/java`, 14 in `screens/`, 14 in `data/`, 6 in `core/designsystem/`, 7 in `core/ui/`, 1 in `core/di/`, 22 in `feature/` (3 in `feature/chat/`, 3 in `feature/home/`, 3 in `feature/agents/`, 3 in `feature/memory/`, 3 in `feature/artifacts/`, 3 in `feature/settings/`, 3 in `feature/voice/`, and `feature/TabViewModelSupport.kt`). `FACT:` Live Voice is Gemini Live: `VoiceLiveViewModel` (`feature/voice/VoiceLiveViewModel.kt`) asks dua-api for a session (`RemoteVoiceLiveSessionApi` in `data/VoiceLiveClient.kt`, `POST /api/voice/session` with `mode` `audio` or `vision`, released with `POST /api/voice/session-end`), opens the Gemini socket through `RfcLiveSocket` (`data/LiveWebSocket.kt`, a dependency-free RFC 6455 client), and streams the mic and, in vision mode, 1 fps JPEG camera frames from `feature/voice/VoiceLiveMedia.kt`; `VoiceLiveRoute` feeds the stateless `VoiceLiveScreen` in `ChatScreen.kt`. The ephemeral `token` is never logged or shown: `VoiceLiveSession.toString` redacts it. `FACT:` dependencies are wired by hand, no Hilt or Koin: `DuaGenAIApplication` (the `android:name` of `<application>` in `AndroidManifest.xml`) builds one `DefaultAppContainer` from `core/di/AppContainer.kt`, and `DuaGenAINavHost` reads its repositories from that container, falling back to building them itself under `@Preview`. `FACT:` the chat thread is MVVM with unidirectional data flow: `ChatViewModel` (`feature/chat/ChatViewModel.kt`) owns send, stream, Stop, Retry, history loading and context chips and exposes one `StateFlow<ChatUiState>` plus a `Channel`-backed `ChatUiEvent` flow; `ChatRoute` collects them with `collectAsStateWithLifecycle` and renders the stateless `ChatScreen(uiState = …)` overload in `ChatScreen.kt`. The `ChatScreen(chatId = …)` overload stays as the backward-compatible entry and delegates to `ChatRoute`. `ChatTranscriptStore` remains the single writer of every transcript. `FACT:` the bottom dock has five tabs, `HomeTab` in `HomeScreen.kt`: Chats, Agents (`Managed`), Discover, Space (the `ARTIFACTS` route) and Me (the `ME` route), mapped by `navigateToTab` in `DuaGenAINavHost.kt`. `FACT:` four tab ViewModels follow the same pattern: `HomeViewModel`, `AgentsViewModel`, `MemoryViewModel` and `ArtifactsViewModel` own list, filter, refresh and mutation state as a `StateFlow`, with `Channel`-backed snackbar events on Memory and Artifacts for delete/undo; each `*Route` collects with `collectAsStateWithLifecycle` and feeds the existing `HomeScreen`, `AgentsScreen`, `MemoryScreen` and `ArtifactsScreen`. ViewModels `bind()` the current `AppContainer` repository so they do not keep a stale repo across sign-in or sign-out; `repository.load()` still runs from a `LaunchedEffect` so Compose tests advance the in-memory delay. The `MemoryScreen(repository = …)` and `ArtifactsScreen(repository = …)` overloads stay as backward-compatible entries and delegate to their routes. `FACT:` Settings, Profile, Appearance, Notifications and Storage follow the same pattern: `SettingsViewModel` (`feature/settings/SettingsViewModel.kt`) owns theme, notifications, storage, profile fields and sign-out / password-reset actions as a `StateFlow<SettingsUiState>` plus a `Channel`-backed `SettingsUiEvent` flow, always re-throwing `CancellationException`; `SettingsRoute`, `ProfileRoute`, `AppearanceRoute`, `NotificationsRoute` and `StorageRoute` collect with `collectAsStateWithLifecycle` and feed the existing screens in `SettingsScreen.kt`. `FACT:` shared UI used across features lives in `core/ui/` (`ChatBar.kt`, `ComposerSheets.kt`, `DuaControls.kt` for the shared search field, switch and segmented control, `QuickActionChips.kt`, `SidebarDrawer.kt`, `TouchTargets.kt`, `UrlOpener.kt`) and design tokens live in `core/designsystem/` (moved from `theme/`). `FACT:` `DuaGenAINavHost` is a thin router over `*Route` composables and activity-scoped ViewModels; it still builds repositories itself when the `AppContainer` is missing (`@Preview`) or when a test passes signed-out seeds / repository overrides, and it still collects `TokenStore.session` so a sign-in rebuilds those fallbacks. The app is a UI client for two backends, the Node API and the Python engine; both hosts arrive as generated `BuildConfig` fields resolved by `ApiConfig`, never as a literal in a screen. `README.md` is a real README: what the repo is, requirements, build and test commands, how to point the app at another backend, release signing, what CI runs, and a layout table. The old `documents/M3-design_v01/` design archive was removed (git history keeps it); `app/src/main/java` is the only source.

**Not found in code:** no backend, no `gradle/libs.versions.toml`, no Room, no `app/schemas/`, no KSP or KAPT, no `MigrationTest`, no `supabase/`, no `webpages/`, no Dependabot config. `FACT:` a `pull_request` CI trigger does exist, in `.github/workflows/pr-checks.yml` under `on: pull_request: branches: [main]`, with `types` that include `edited` so a PR retargeted to `main` is still checked; it runs `:app:testDebugUnitTest`, `:app:lintDebug` (against `app/lint-baseline.xml`) and `:app:minifyReleaseWithR8`, not `assembleDebug`. `FACT:` `CONTRIBUTING.md` exists at the repo root and covers branch, commit and PR conventions.

## 2. Toolchain

AGP `9.1.1` and Kotlin Compose plugin `2.2.21` (`build.gradle.kts` root), Gradle wrapper `9.9.3` (`gradle-wrapper.properties`), CI JDK 21 Temurin. `compileSdk` 36, `targetSdk` 36, `minSdk` 24, `versionCode` 2, `versionName` `"1.1"` (`defaultConfig`). `sourceCompatibility` and `targetCompatibility` 17, `jvmTarget` `JVM_17`.

`FACT:` the Kotlin Android plugin is not applied, only `com.android.application` and `org.jetbrains.kotlin.plugin.compose`, so Kotlin comes from AGP 9 built-in support. `FACT:` `gradle.properties` no longer sets `android.suppressUnsupportedCompileSdk` (a leftover from an earlier `compileSdk 37.1` that suppressed nothing at `compileSdk` 36). CI installs `platforms;android-36` and `build-tools;37.0.0`. `FACT:` `core-ktx` 1.19.1 and `activity-compose` 1.13.0 (upgraded with `lifecycle-runtime-compose` 2.11.0, `datastore-preferences` 1.3.0, `kotlinx-coroutines-android` 1.11.0 and the `androidx.test` libraries); Compose BOM `2026.11.01` ships Material3 1.5.0. Robolectric 4.18.1 with the matching `android-all-instrumented:14-robolectric-10818077-i7` jar. `FACT:` `isMinifyEnabled` and `isShrinkResources` are true for `release`, and `pr-checks.yml` runs `:app:minifyReleaseWithR8` on every PR; keep rules live in `app/proguard-rules.pro`. `FACT:` a `release` signing config now exists, created by `signingConfigs` in `app/build.gradle.kts` only when all four values are present, read from `keystore.properties` at the repo root or from the `DUA_KEYSTORE_PATH`, `DUA_KEYSTORE_PASSWORD`, `DUA_KEY_ALIAS` and `DUA_KEY_PASSWORD` environment variables. `FACT:` `checkReleaseSigning` fails `assembleRelease` and `bundleRelease` when no key is configured, so an unsigned release artefact is never produced silently. `gradle.properties` sets `-Xmx2048m` for the Gradle daemon and `-Xmx1024m` for the Kotlin compile daemon, and turns the configuration cache, parallel build and build cache on, so any new task must be configuration-cache safe.

## 3. Commands

**CI-only checks.** DO NOT run `./gradlew :app:testDebugUnitTest`, `./gradlew :app:lintDebug`, or `./gradlew :app:minifyReleaseWithR8` locally on the owner's machine (low-RAM laptop hangs). Verification workflow: push the branch, open a PR (or Draft PR) targeting `main`, and let `.github/workflows/pr-checks.yml` run all unit tests, lint, and R8 checks on GitHub Actions. Check results via `gh pr checks` / `gh run view --log-failed`. Never claim tests passed until GitHub Actions `PR checks` is green. See 6.18.

Run from the repo root. The unit test and lint lines below are what CI runs; they are listed for reference, not to run on the owner's machine.

```bash
./gradlew :app:assembleDebug              # debug APK
./gradlew :app:testDebugUnitTest          # JVM unit tests, a CI gate on every PR
./gradlew :app:lintDebug                  # Android lint, pr-checks.yml runs it against app/lint-baseline.xml
./gradlew :app:connectedDebugAndroidTest  # needs a device, CI does not run it
```

Point the app elsewhere without editing source: `-PduaApiBaseUrl`, `-PduaApiBaseUrlDebug` or `DUA_API_BASE_URL`, same pattern for the engine, per `apiBaseUrlFor` in `app/build.gradle.kts`.

`FACT:` the release workflow is `debug-apk-release.yml`, name `Debug APK Release`. It runs `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon --stacktrace`, then publishes a release tagged `debug-apk-<run_number>` and refuses to overwrite an existing tag. It never runs `lintDebug`, `assembleRelease` or `connectedDebugAndroidTest`, and has no secret scan and no audit. `FACT:` its SDK step installs `platforms;android-36` and `build-tools;37.0.0` and fails the job if the install fails. The license pipe still ends with `|| true` because `yes` gets a broken pipe after `sdkmanager` exits.

**A build may be impossible where you run.** A missing Android SDK (`ANDROID_HOME` unset, `sdkmanager` absent) still blocks the build. `gradle.properties` sets `-Xmx2048m` so the daemon can start when free RAM is under 4 GB. Never claim a build or a unit test passed unless you read a green result for that commit, from GitHub Actions for the 6.18 checks.

## 4. What must never be committed

`.gitignore` blocks `.gradle/`, `build/`, `local.properties`, `*.iml`, `.idea/`, `.kotlin/`, `*.apk`, `*.aab`, `*.ap_`, `*.dex`, `*.class`, `*.jks`, `*.keystore`, `keystore.properties`, `signing.properties`, `google-services.json`, `.env`, `.env.*`, `*.log` and `node_modules/`.

`FACT:` no keystore, `.env` or signing file appears anywhere in git history. Check with `git log --all --pretty=format: --name-only --diff-filter=A | sort -u | grep -icE 'keystore|\.jks|\.keystore|\.env$|\.env\.|signing|\.p12|\.pem'` and expect 0; use `--all`, not `HEAD`, or the number tells you nothing about the history. `FACT:` the CI debug APK is signed with one fixed debug keystore, written by `debug-apk-release.yml` from the repository secret `DUA_DEBUG_KEYSTORE_B64` and passed to the `debug` signing config through `DUA_DEBUG_KEYSTORE_PATH`; the keystore is never committed. Without the secret the run warns and uses a one-off key.

Before any push read `git status --short` and `git diff --cached` line by line. A committed secret is reported and rotated, never quietly deleted in a later commit.

## 5. Branch and PR

`FACT:` observed branches are `feat/<topic>` and `fix/<topic>` in kebab case, merged through PRs (`fix/chat-markdown-timeout-and-polish`, `fix/audit-p0-p1-theme-a11y-state`, `docs/agents-md-fix-false-claims` in `git log`).

## 6. Rules

**6.1 Read-only by default.** Change nothing until the task asks, then the smallest safe change.

**6.2 Ambiguous task: ask, do not guess.** One short question, 2 to 4 concrete options with one marked `(Recommended)`, and one line on what the wrong pick costs. Ask only when the answer changes the work. Never build the wrong thing and report it as done.

**6.3 One phase, then stop.** Report it, stop for review, state what you did not do. If a command fails, retry with a fix at most 3 times, then stop with the exact command, the error and what changed.

**6.4 Never push to `main`.** Push a branch, open a PR, and get an explicit owner yes in the PR thread before merging or publishing a release, every time. `FACT:` three workflows exist. `.github/workflows/pr-checks.yml` runs on `pull_request` to `main` and runs `:app:testDebugUnitTest`, `:app:lintDebug` and `:app:minifyReleaseWithR8` with `contents: read`. `.github/workflows/agents-md-check.yml` runs on `pull_request` to `main` and on `push` to `main`, and runs `scripts/check-agents-md.mjs` with `contents: read`. `.github/workflows/debug-apk-release.yml` runs on `push` to `main` and on `workflow_dispatch`, and it publishes a GitHub Release and a `debug-apk-<run_number>` tag. So a PR is tested before merge, and the APK build and the release happen only after a push to `main`. `FACT:` `main` has no branch protection (a private repo on the free plan cannot have it), so a direct push still lands, but the first step of `debug-apk-release.yml` publishes a release only when the commit is the `merge_commit_sha` of a merged PR into `main`; a direct push fails there and publishes nothing.

**6.5 Every PR carries a short Hinglish summary.** 3 to 6 lines: what changed, why, what you ran, what you could not run, and the risk. The owner decides from that, not from the diff.

**6.6 Never weaken a test to make it pass,** and never claim a check passed whose result you did not read. No deleted assertion, no `@Ignore`, no loosened expected value, no changed `@Config`. Fix the code, or report the failure with the error. If a test is genuinely wrong, say why in the PR body and change it in its own commit. `FACT:` the JVM unit tests are a release gate ahead of `assembleDebug` in CI. `FACT:` no Kotlin linter or formatter is configured beyond `kotlin.code.style=official`; Android lint runs in `pr-checks.yml` against `app/lint-baseline.xml`. Never write "lint passed" unless `PR checks` ran `lintDebug` green on that commit.

**6.7 Every claim carries a file path** plus a function, class, constant or heading. Re-read the file at the commit you report on. No bare assertion, no inferred behaviour, no invented test result, no number carried over from the backend repo.

**6.8 This file is validated by CI.** `FACT:` `scripts/check-agents-md.mjs` checks every machine-checkable claim in this file against the repo, and `.github/workflows/agents-md-check.yml` runs it on every pull request to `main` and on every push to `main`. A wrong edit fails the PR. Claims that cannot be checked mechanically are listed in the script as skipped with a reason, so they are visible, not silently ignored. If you add a checkable claim here, add its check in the same PR.

**6.9 In-place edits only, no duplicates.** Update the canonical file, never `*V2.kt`, `*New.kt`, `*Copy.kt` or an unrequested helper. Search for an existing equivalent first.

**6.10 No dependency add or upgrade without owner approval.** Versions live directly in `app/build.gradle.kts`; there is no version catalog.

**6.11 Compose only, no XML UI.** `themes.xml` exists only for the launch window theme. Do not add layouts, and do not port a web UI.

**6.12 Zero hardcoded colors outside the design tokens.** No `Color(0xFF...)`, `Color.White`, `Color.Black`, `Color.Gray` under `app/src/main/java/ai/duagenai/design/` except `core/designsystem/` (and `theme/` if that package ever returns). Use `MaterialTheme.colorScheme.*` or the tokens in `core/designsystem/` (`Color.kt`, `TeamilyTokens.kt`, `DuaGenAITheme.kt`, `TeamilyTypography.kt`, `Shape.kt`, `TeamilyEffects.kt`). Screens use these tokens and the shared components in `core/ui/`, never their own colour, font or size. `FACT:` the rule holds today, 0 matches.

**6.13 48dp touch targets.** Every interactive element keeps at least 48dp by 48dp. `core/ui/TouchTargets.kt` exists to enforce it.

**6.14 Strings in `strings.xml`.** `app/src/main/res/values/strings.xml` is the one copy source. `FACT:` 0 `text = "..."` literals remain in `screens/`, 0 `Text("...")` literals and 0 `contentDescription = "..."` literals. Do not add more.

**6.15 UI design freeze.** On a data or API task, do not change colors, typography, spacing, shapes or navigation unless the task asks.

**6.16 No database here, so no migration rules apply.** `FACT:` no Room, no schema directory, no migration file, no SQL. The test-locally-then-owner-applies, never-edit-a-migration and mandatory-rollback rules live in the backend repo's `AGENTS.md`. If a future change adds a local database, add those rules to this file in the same PR, and ship a migration plus a rollback, never a schema by hand.

**6.17 One official agent, `Dua Work`; `personal-agent` is removed.** Never re-add it, never call it official, never add a second pinned agent without an owner decision recorded in the backend repo, and do not invent a skill list. `FACT:` `HomeScreen.kt` renders `DuaWorkHeroCard` for `Dua Work` using `strings.xml` (`dua_work_title`) and does not repeat Dua Work as a pinned row. `FACT:` `BaseRemoteRepository.kt` maps `isOfficialAgentId` (`dua-work`, fallback `dua-agent`) to `Dua Work` while blocking delete via `isOfficialAgentId`. `FACT:` skill state partially lags: `DuaAgentSkills` in `core/ui/ComposerSheets.kt` still hardcodes five starter skills, and `InMemorySkillsDataSource` still seeds every skill with `isStarter = true` and refuses to delete a starter. 0 matches for the literal `personal-agent` id across `app/src`, and 0 for the display-name forms (`Personal Agent`, `PERSONAL_AGENT`).

**6.18 Tests, lint and R8 run only on GitHub Actions.** DO NOT run `./gradlew :app:testDebugUnitTest`, `./gradlew :app:lintDebug`, or `./gradlew :app:minifyReleaseWithR8` locally on the owner's machine (low-RAM laptop hangs). Verification workflow: push the branch, open a PR (or Draft PR) targeting `main`, and let `.github/workflows/pr-checks.yml` run all unit tests, lint, and R8 checks on GitHub Actions. Check results via `gh pr checks` / `gh run view --log-failed`. Never claim tests passed until GitHub Actions `PR checks` is green.

**6.19 Design source of truth: Google Stitch only.** The one design source is the owner's Google Stitch project "Multi-Module Design System" (its `DESIGN.md` and screens). Penpot was dropped on 6 Dec 2026: Penpot boards, Penpot PNG exports, `teamily.zip` CSS, the old rulebook v0.6 and the old "1:1 spec" are history, not spec, even where a code comment still names them. If a comment, an old PR or a memory disagrees with Stitch, Stitch wins; fix the comment, not the design. Approved decisions, keep them:
- Light background `#FFFFFF`. `#EEF2EF` is only Teamily web's outer frame / chrome fill, never the screen background.
- Dark background `#1D2120`, dark card surface `#1A231E`.
- Primary green `#087C45` in both light and dark.
- Font Lato (`TeamilySansFontFamily`); code text uses the system default monospace (`FontFamily.Monospace`).
- Navigation: five dock tabs Chats, Agents, Discover, Space, Me, plus the Sidebar and the Dua | Work toggle. Do not add, remove, rename or reorder them without the owner.
- These values live only as tokens in `core/designsystem/`. Change a value there, in a token PR, never in a screen.

New UI is designed in Stitch and approved by the owner first, then coded one screen at a time.

## 7. Cross-repo

`API_CONTRACT.md` lives in `KRFbrothers/Dua-Backend` and the app never names it. What the app does cite is the backend's SSE wire format, in comments in `ChatTranscriptStore.kt` and `ChatTranscriptStoreTest.kt` pointing at `sse.mjs`. Treat `API_CONTRACT.md` as the contract of record by convention and update it in the same coordinated change as any shape you touch.

Do not change these without a matching backend change: the `X-Dua-Native: 1` header sent on every call including anonymous ones, the no-redirect policy on authenticated requests (`instanceFollowRedirects` false, there to keep the bearer token from following a 3xx to another host), the auth header handling, the SSE `delta` field name, or `POST /api/chat` on either process. Personal chat goes to the Node API, agent chat to the Python engine; both are cross-repo surfaces.

## 8. Done

Behaviour implemented. Existing file edited in place, nothing duplicated, no unrelated file touched. GitHub Actions `PR checks` (unit tests, lint, R8) green on the PR head commit and reported honestly, or the failure stated with the exact error; never run them locally (6.18). No new hardcoded color, hardcoded string or sub-48dp target. Diff read for secrets. Every limitation named with the check you could not run.

## 9. Known defects, do not repeat them

The session token is stored through `EncryptedTokenStore`, encrypted with an AES-256-GCM key in the AndroidKeyStore; `SessionPersistence` keeps a plain-text copy in `noBackupFilesDir` only when the keystore is unavailable. An expired access token is renewed after a `401` by `TokenStore.refreshSession` (`POST /api/account/refresh`), with the refresh token stored encrypted next to it; a refused refresh signs the user out. `androidx.security:security-crypto` (deprecated upstream) remains only so `readLegacyToken` can migrate a token saved by an older build. One 6095-line test class in `nav/`. Robolectric pinned to `@Config(sdk = [34])` in every test file that uses `@Config` while `compileSdk` is 36. Unit tests resolve `android-all-instrumented:14-robolectric-10818077-i7` through Gradle and copy it into the local Maven repository before the tests run.

**Fixed, do not regress.** Release signing: `signingConfigs` creates a `release` config from `keystore.properties` or the `DUA_KEYSTORE_*` / `DUA_KEY_*` environment variables, and `checkReleaseSigning` fails the release build when no key is present. `versionCode` is 2 and is bumped by hand on every release. `POST_NOTIFICATIONS` is declared in `AndroidManifest.xml` and requested at runtime by `MainActivity` through `rememberNotificationPermission` in `NotificationPermission.kt`, guarded by `Build.VERSION_CODES.TIRAMISU` so API 24 to 32 never prompt. It is asked at launch, not only on the Notifications screen, because `defaultNotificationState` has Push and TaskUpdates true, so a fresh install shows the switches on while the system drops every notification. `RECORD_AUDIO` is declared in `AndroidManifest.xml` and requested at runtime by `VoiceLiveScreen` in `ChatScreen.kt` through `rememberAudioPermission` and `RequestAudioPermissionOnOpen` in `NotificationPermission.kt`, with a fallback UI to retry or open system settings when denied. `README.md` is a real README, not a truncated one-liner.

## 10. Open items

The five-skill starter set in `core/ui/ComposerSheets.kt` remains against 6.17. Remove `androidx.security:security-crypto` and `readLegacyToken` in `SessionStore.kt` once one release with the migration has shipped. No Kotlin linter or formatter. No release keystore is committed, so `assembleRelease` fails until one is supplied; that is deliberate, not a defect.
