# Dua-Android-UI

The Android UI client for Dua: Kotlin plus Jetpack Compose, one Gradle module `:app`, `applicationId` `ai.krfbrothers.dua` and `namespace` `ai.duagenai.design`.

This repository is the **client only**. There is no backend, no database, no Room and no migrations here. The app talks to two services that live in `KRFbrothers/dua-backend`: the Node API for personal chat and the Python engine for agent chat. Both hosts arrive as generated `BuildConfig` fields resolved by `ApiConfig`, never as a literal in a screen.

## Requirements

- JDK 21
- Android SDK with `platforms;android-37.0` and `build-tools;37.0.0` (the same packages CI installs)
- `compileSdk` 37, `targetSdk` 36, `minSdk` 24

## Build and test

Run from the repository root.

```bash
./gradlew :app:testDebugUnitTest          # JVM unit tests, a CI gate on every PR
./gradlew :app:assembleDebug              # debug APK
./gradlew :app:lintDebug                  # Android lint, pr-checks.yml runs it against app/lint-baseline.xml
./gradlew :app:connectedDebugAndroidTest  # needs a device, CI does not run it
```

`gradle.properties` sets `-Xmx2048m` for the Gradle daemon and turns the configuration cache, parallel build and build cache on, so any new Gradle task must be configuration-cache safe.

## Pointing the app at another backend

The base URLs are not Kotlin literals. Precedence, highest first:

1. `-PduaApiBaseUrlDebug` / `-PduaApiBaseUrlRelease` (per build type)
2. `-PduaApiBaseUrl` (all build types)
3. `DUA_API_BASE_URL` (environment)
4. the live Cloud Run service (the default)

The engine follows the same pattern with `duaEngineBaseUrl*` and `DUA_ENGINE_BASE_URL`.

```bash
./gradlew :app:assembleDebug -PduaApiBaseUrl=http://10.0.2.2:8080
DUA_API_BASE_URL=https://staging.example ./gradlew :app:assembleRelease
```

`:app:testDebugUnitTest` isolates backend URLs automatically in both local and CI runs by passing `dua.test.apiBaseUrl` and `dua.test.engineBaseUrl` set to `https://127.0.0.1:9` as test JVM system properties, keeping `BuildConfig` unchanged. To override them for live integration testing, pass `-PduaTestApiBaseUrl` / `DUA_TEST_API_BASE_URL` or `-PduaTestEngineBaseUrl` / `DUA_TEST_ENGINE_BASE_URL`.

## Release signing

A release build must be signed with the same key as the build already installed, or Android refuses to install it as an update. The key is never in this repository: `.gitignore` blocks `*.jks`, `*.keystore`, `keystore.properties` and `signing.properties`.

Provide the four values either in `keystore.properties` at the repository root:

```properties
storeFile=/absolute/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

or as environment variables, which is what CI uses: `DUA_KEYSTORE_PATH`, `DUA_KEYSTORE_PASSWORD`, `DUA_KEY_ALIAS`, `DUA_KEY_PASSWORD`.

When neither is present, `assembleRelease` and `bundleRelease` fail on the `checkReleaseSigning` task with the reason, rather than producing an unsigned APK that installs nowhere.

`versionCode` (`defaultConfig` in `app/build.gradle.kts`) is bumped by hand before a signed release build. The debug APK releases do not change it.

## What CI runs

| Workflow | Trigger | What it does |
|---|---|---|
| `.github/workflows/pr-checks.yml` | `pull_request` to `main` | Runs `changes` path filtering, `./gradlew :app:testDebugUnitTest`, `:app:lintDebug`, `:app:minifyReleaseWithR8`, standalone `kotlin-style` (`ktlint`), and `PR checks gate` with `contents: read` |
| `.github/workflows/agents-md-check.yml` | `pull_request` to `main`, `push` to `main` | Runs `AGENTS.md claims` (`node scripts/check-agents-md.mjs`) and Gitleaks `Secret scan` with `contents: read` |
| `.github/workflows/debug-apk-release.yml` | `push` to `main`, `workflow_dispatch` | Runs the read-only `test` job (release guard and `:app:testDebugUnitTest`, not repeated when the PR already passed it on identical code), then builds debug and `perf` APKs, writes `SHA256SUMS.txt`, signs provenance via `actions/attest-build-provenance` (skipped while the repository is private, where GitHub does not offer it), and publishes a GitHub Release tagged `debug-apk-<run_number>` |

A pull request is tested before merge, and the APK build and the release happen only after a push to `main`. `main` is protected on GitHub: changes come only through a pull request, and `AGENTS.md claims`, `Secret scan` and `PR checks gate` must pass on a branch that is up to date with `main`. `pr-checks.yml` runs `changes` on every pull request and always reports `PR checks gate`, while skipping Gradle and `ktlint` jobs when only Markdown, `docs/`, `scripts/`, hook, secret-scan or release workflow files changed. `debug-apk-release.yml` also starts with a release guard in its `test` job: it publishes only when the commit is the merge of a pull request.

`pr-checks.yml` deliberately does not run `assembleDebug` (the expensive half). It runs `lintDebug` against `app/lint-baseline.xml` (which records the warnings that existed when it was turned on, so a PR fails only on a new issue) and standalone `ktlint` with no baseline file.

## Contributing

Read [`AGENTS.md`](AGENTS.md) first. It is the rulebook for both humans and AI agents, and `CLAUDE.md`, `.aider.conf.yml` and `.gemini/settings.json` all point at it. The human workflow around it is in [`CONTRIBUTING.md`](CONTRIBUTING.md).

Short version: branch off `main`, never commit to `main`, one branch one job, and a pull request carries a short Hinglish summary of what changed, what you ran, what you could not run, and the risk.

## Layout

All code is under `app/src/main/java/ai/duagenai/design/`:

| Path | What it is |
|---|---|
| `feature/<name>/` | One feature each: its screens and ViewModel, plus its navigation entries and data when it needs them |
| `core/ui/` | Composables that more than one feature uses |
| `core/designsystem/` | Colours, type and shapes |
| `core/data/`, `core/network/`, `core/model/` | Repositories and API clients, HTTP and sockets, data classes |
| `core/di/` | `AppContainer`, the manual DI container owned by `DuaGenAIApplication` |
| `nav/` | `MainActivity`, the navigation keys, the navigator and `DuaGenAINavHost` |

App text is in `app/src/main/res/values/strings.xml`. [`docs/SCREENS.md`](docs/SCREENS.md) lists every feature folder and what each screen shows.

## License

See [`LICENSE`](LICENSE).
