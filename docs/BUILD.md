# Build, CI and release

How the app is built, tested, signed and released. `AGENTS.md` is the rulebook and wins where the two disagree. `scripts/check-agents-md.mjs` checks this file too, so change a number here in the PR that changes it in the code. Tests, lint and R8 run on GitHub Actions only (`AGENTS.md` 6.18).

## The project

Dua Gen AI is one Gradle module, `:app`, in Kotlin and Jetpack Compose (`rootProject.name = "DuaGenAI"` in `settings.gradle.kts`). The Gradle root is the repo root; there is no `android/` directory. `applicationId` and `namespace` are `ai.duagenai.design`. The app is a UI client for two backends, the Node API and the Python engine; both hosts arrive as generated `BuildConfig` fields resolved by `ApiConfig`, never as a literal in a screen. `README.md` is a real README: what the repo is, requirements, build and test commands, how to point the app at another backend, release signing, what CI runs, and a layout table. The old `documents/M3-design_v01/` design archive was removed (git history keeps it); `app/src/main/java` is the only source.

## Versions and Gradle

AGP `9.1.1` and Kotlin Compose plugin `2.2.21` (`build.gradle.kts` root), Gradle wrapper `9.9.3` (`gradle-wrapper.properties`), CI JDK 21 Temurin. `compileSdk` 37, `targetSdk` 36, `minSdk` 24, `versionCode` 2, `versionName` `"1.1"` (`defaultConfig`). `sourceCompatibility` and `targetCompatibility` 17, `jvmTarget` `JVM_17`. The one blur library is Haze `1.7.2` (`dev.chrisbanes.haze:haze`, owner request 23 Dec 2026): it is built with Kotlin 2.2.21, and `1.7.3` needs Kotlin 2.3.

`FACT:` the Kotlin Android plugin is not applied, only `com.android.application`, `org.jetbrains.kotlin.plugin.compose`, and `org.jetbrains.kotlin.plugin.serialization` (for Navigation 3 `@Serializable` `NavKey` classes), so Kotlin comes from AGP 9 built-in support. `FACT:` `gradle.properties` no longer sets `android.suppressUnsupportedCompileSdk` (a leftover from an earlier `compileSdk 37.1` that suppressed nothing at `compileSdk` 36). CI installs `platforms;android-37.0` and `build-tools;37.0.0`. `FACT:` `core-ktx` 1.19.1, `core-splashscreen` 1.2.0, `profileinstaller` 1.4.1, `work-runtime-ktx` 2.12.0, and `activity-compose` 1.13.0 (upgraded with `lifecycle-runtime-compose` 2.11.0, `datastore-preferences` 1.3.0, `kotlinx-coroutines-android` 1.11.0 and the `androidx.test` libraries); Compose BOM `2026.11.01` ships Material3 1.5.0. Robolectric 4.18.1 with the matching `android-all-instrumented:14-robolectric-10818077-i7` jar. `FACT:` `isMinifyEnabled` and `isShrinkResources` are true for `release` (and `perf`, which inherits `release` with `signingConfig = debug` for local device testing), and `pr-checks.yml` runs `:app:minifyReleaseWithR8` on every PR; keep rules live in `app/proguard-rules.pro`. `FACT:` a `release` signing config now exists, created by `signingConfigs` in `app/build.gradle.kts` only when all four values are present, read from `keystore.properties` at the repo root or from the `DUA_KEYSTORE_PATH`, `DUA_KEYSTORE_PASSWORD`, `DUA_KEY_ALIAS` and `DUA_KEY_PASSWORD` environment variables. `FACT:` `checkReleaseSigning` fails `assembleRelease` and `bundleRelease` when no key is configured, so an unsigned release artefact is never produced silently. `gradle.properties` sets `-Xmx2048m` for the Gradle daemon and `-Xmx1024m` for the Kotlin compile daemon, and turns the configuration cache, parallel build and build cache on, so any new task must be configuration-cache safe.

## Commands

**CI-only checks.** DO NOT run `./gradlew :app:testDebugUnitTest`, `./gradlew :app:lintDebug`, or `./gradlew :app:minifyReleaseWithR8` locally on the owner's machine (low-RAM laptop hangs). Verification workflow: push the branch, open a PR (or Draft PR) targeting `main`, and let `.github/workflows/pr-checks.yml` run all unit tests, lint, and R8 checks on GitHub Actions. Check results via `gh pr checks` / `gh run view --log-failed`. Never claim tests passed until GitHub Actions `PR checks` is green. See 6.18.

Run from the repo root. The unit test and lint lines below are what CI runs; they are listed for reference, not to run on the owner's machine.

```bash
./gradlew :app:assembleDebug              # debug APK
./gradlew :app:testDebugUnitTest          # JVM unit tests, a CI gate on every PR
./gradlew :app:lintDebug                  # Android lint, pr-checks.yml runs it against app/lint-baseline.xml
./gradlew :app:connectedDebugAndroidTest  # needs a device, CI does not run it
```

Point the app elsewhere without editing source: `-PduaApiBaseUrl`, `-PduaApiBaseUrlDebug` or `DUA_API_BASE_URL`, same pattern for the engine, per `apiBaseUrlFor` in `app/build.gradle.kts`. The unit test steps of `pr-checks.yml` and `debug-apk-release.yml` set `DUA_API_BASE_URL` and `DUA_ENGINE_BASE_URL` to a closed local port, so no test reaches the live services; the APK build job does not set them.

`FACT:` the release workflow is `debug-apk-release.yml`, name `Debug APK Release`. It sets workflow-level `permissions` to `contents: read` and splits into two jobs: a read-only `test` job (`contents: read`, `pull-requests: read`) that runs the release guard and `./gradlew :app:testDebugUnitTest`, followed by `build-and-publish` (`needs: test`, `contents: write`) that restores the debug keystore, runs `./gradlew :app:assembleDebug :app:assemblePerf`, verifies signing certificates, generates `SHA256SUMS.txt` and GitHub build provenance attestations (`actions/attest-build-provenance` with job-level `id-token: write` and `attestations: write`), and publishes a release tagged `debug-apk-<run_number>` with both debug and perf APKs plus `SHA256SUMS.txt` while refusing to overwrite an existing tag. Both Gradle invocations use `--no-daemon --max-workers=1`, a 2 GB Kotlin daemon, and `--stacktrace`. It never runs `lintDebug`, `assembleRelease` or `connectedDebugAndroidTest`, and has no secret scan and no audit. `FACT:` its SDK step installs `platforms;android-37.0` and `build-tools;37.0.0` and fails the job if the install fails. The license pipe still ends with `|| true` because `yes` gets a broken pipe after `sdkmanager` exits.

**A build may be impossible where you run.** A missing Android SDK (`ANDROID_HOME` unset, `sdkmanager` absent) still blocks the build. `gradle.properties` sets `-Xmx2048m` so the daemon can start when free RAM is under 4 GB. Never claim a build or a unit test passed unless you read a green result for that commit, from GitHub Actions for the 6.18 checks.

## Workflows

`FACT:` three workflows exist. `.github/workflows/pr-checks.yml` runs on every `pull_request` to `main` (without `paths-ignore`), uses an in-workflow `changes` path-filter job to skip `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:minifyReleaseWithR8`, and the standalone `ktlint` `kotlin-style` check on Markdown-only PRs, and reports a final `PR checks gate` job with `contents: read`. `.github/workflows/agents-md-check.yml` runs on `pull_request` to `main` and on `push` to `main` (without `paths-ignore`), and runs both `scripts/check-agents-md.mjs` (`AGENTS.md claims`) and a SHA-pinned Gitleaks `secret-scan` job (`Secret scan`, configured by `.gitleaks.toml`) with `contents: read`. `.github/workflows/debug-apk-release.yml` runs on `push` to `main` and on `workflow_dispatch` with workflow-level `contents: read`: its read-only `test` job (`contents: read`, `pull-requests: read`) runs the release guard and unit tests, and its `build-and-publish` job (`needs: test`, `contents: write`) builds the APKs and publishes a GitHub Release and a `debug-apk-<run_number>` tag. So a PR is tested before merge, and the APK build and the release happen only after a push to `main`. `FACT:` `main` has branch protection (a GitHub setting, turned on 23 Dec 2026, so it cannot be read in this repo): a PR is required with 0 approvals, `AGENTS.md claims` must pass, admins are included, and force pushes and deletion are off. `PR checks gate` is not yet required in `main` branch protection; adding it requires explicit owner approval (`AGENTS.md` 5). As a second guard, the first step of the `test` job in `debug-apk-release.yml` blocks `build-and-publish` unless the commit is the `merge_commit_sha` of a merged PR into `main`.

`FACT:` the JVM unit tests are a release gate ahead of `assembleDebug` in CI. `FACT:` Kotlin style is configured in `.editorconfig` (aligned with `kotlin.code.style=official` in `gradle.properties`) and enforced in `.github/workflows/pr-checks.yml` by the standalone `kotlin-style` job running pinned `ktlint` against `ktlint-baseline.xml` without Gradle; Android lint runs in `pr-checks.yml` against `app/lint-baseline.xml`. Never write "lint passed" unless `PR checks` ran `lintDebug` green on that commit.

`FACT:` all four Gradle CI jobs (`unit-tests` and `r8-release` in `.github/workflows/pr-checks.yml`, plus `test` and `build-and-publish` in `.github/workflows/debug-apk-release.yml`) configure `gradle/actions/setup-gradle` with `gradle-home-cache-excludes` excluding `caches/build-cache-1`, `caches/*/transforms`, and `caches/transforms-*` so high-churn build cache and transform entries do not evict shared wrapper and dependency caches. `.github/workflows/pr-checks.yml` sets `cache-read-only: true` on `unit-tests` and `r8-release` so pull requests never write to the cache, and `.github/workflows/debug-apk-release.yml` sets `cache-cleanup: on-success` on `test` and `build-and-publish` so unused Gradle User Home entries are purged on every green release build.

`FACT:` `scripts/check-agents-md.mjs` checks every machine-checkable claim in `AGENTS.md` and in this file, `docs/SCREENS.md`, `docs/DECISIONS.md` and `docs/DESIGN.md` against the repo, and `.github/workflows/agents-md-check.yml` runs it on every pull request to `main` and on every push to `main`. A wrong edit fails the PR. Claims that cannot be checked mechanically are listed in the script as skipped with a reason, so they are visible, not silently ignored. If you add a checkable claim to any of them, add its check in the same PR.

## Not in this repository

**Not found in code:** no backend, no `gradle/libs.versions.toml`, no Room, no `app/schemas/`, no KSP or KAPT, no `MigrationTest`, no `supabase/`, no `webpages/`, no Dependabot config. `FACT:` a `pull_request` CI trigger does exist, in `.github/workflows/pr-checks.yml` under `on: pull_request: branches: [main]`, with `types` that include `edited` so a PR retargeted to `main` is still checked; it runs `:app:testDebugUnitTest`, `:app:lintDebug` (against `app/lint-baseline.xml`) and `:app:minifyReleaseWithR8`, not `assembleDebug`. `FACT:` `CONTRIBUTING.md` exists at the repo root and covers branch, commit and PR conventions.

`FACT:` no Room, no schema directory, no migration file, no SQL. The test-locally-then-owner-applies, never-edit-a-migration and mandatory-rollback rules live in the backend repo's `AGENTS.md`. If a future change adds a local database, add those rules to `AGENTS.md` in the same PR, and ship a migration plus a rollback, never a schema by hand.

## Signing and secrets

`.gitignore` blocks `.gradle/`, `build/`, `local.properties`, `*.iml`, `.idea/`, `.kotlin/`, `*.apk`, `*.aab`, `*.ap_`, `*.dex`, `*.class`, `*.jks`, `*.keystore`, `keystore.properties`, `signing.properties`, `google-services.json`, `.env`, `.env.*`, `*.log` and `node_modules/`.

`FACT:` no keystore, `.env` or signing file appears anywhere in git history. Check with `git log --all --pretty=format: --name-only --diff-filter=A | sort -u | grep -icE 'keystore|\.jks|\.keystore|\.env$|\.env\.|signing|\.p12|\.pem'` and expect 0; use `--all`, not `HEAD`, or the number tells you nothing about the history. `FACT:` the CI debug APK is signed with one fixed debug keystore, written by `debug-apk-release.yml` from the repository secret `DUA_DEBUG_KEYSTORE_B64` and passed to the `debug` signing config through `DUA_DEBUG_KEYSTORE_PATH`; the keystore is never committed. Without the secret the run warns and uses a one-off key.

**This repository is public (seen on GitHub, 23 Dec 2026).** Anyone can read what is pushed, including PR text, and download the release APKs.

`FACT:` `.github/workflows/agents-md-check.yml` runs a SHA-pinned Gitleaks `secret-scan` job on every pull request and push to `main` using `.gitleaks.toml` with `contents: read`. For fast local feedback before pushing (without running Gradle), opt in to the repository Git hooks once per clone with `git config core.hooksPath .githooks`; `.githooks/pre-commit` runs `node scripts/check-agents-md.mjs` and, when `gitleaks` is installed, `gitleaks protect --staged --redact`.

Before any push read `git status --short` and `git diff --cached` line by line. A committed secret is reported and rotated, never quietly deleted in a later commit.

Release signing: `signingConfigs` creates a `release` config from `keystore.properties` or the `DUA_KEYSTORE_*` / `DUA_KEY_*` environment variables, and `checkReleaseSigning` fails the release build when no key is present. `versionCode` is 2; the debug APK releases do not change it, so bump it by hand before a signed release build.

## Tests

One 6326-line test class in `nav/`. Robolectric pinned to `@Config(sdk = [34])` in every test file that uses `@Config` while `compileSdk` is 37. Unit tests resolve `android-all-instrumented:14-robolectric-10818077-i7` through Gradle and copy it into the local Maven repository before the tests run.

## Open items

Remove `androidx.security:security-crypto` and `readLegacyToken` in `SessionStore.kt` once one release with the migration has shipped. No release keystore is committed, so `assembleRelease` fails until one is supplied; that is deliberate, not a defect.
