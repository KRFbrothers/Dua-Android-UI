# Dua-Android-UI

The Android UI client for Dua Gen AI: Kotlin plus Jetpack Compose, one Gradle module `:app`, `applicationId` and `namespace` `ai.duagenai.design`.

This repository is the **client only**. There is no backend, no database, no Room and no migrations here. The app talks to two services that live in `KRFbrothers/dua-backend`: the Node API for personal chat and the Python engine for agent chat. Both hosts arrive as generated `BuildConfig` fields resolved by `ApiConfig`, never as a literal in a screen.

## Requirements

- JDK 21
- Android SDK with `platforms;android-36` and `build-tools;37.0.0` (the same packages CI installs)
- `compileSdk` 36, `targetSdk` 36, `minSdk` 24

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

`versionCode` is bumped by hand on every release (`defaultConfig` in `app/build.gradle.kts`). Android will not install an update whose `versionCode` is not higher than the installed one.

## What CI runs

| Workflow | Trigger | What it does |
|---|---|---|
| `.github/workflows/pr-checks.yml` | `pull_request` to `main` | `./gradlew :app:testDebugUnitTest`, `:app:lintDebug` and `:app:minifyReleaseWithR8`, `contents: read` |
| `.github/workflows/agents-md-check.yml` | `pull_request` to `main`, `push` to `main` | `node scripts/check-agents-md.mjs`, checks the claims in `AGENTS.md` |
| `.github/workflows/codeql.yml` | `pull_request` to `main`, `push` to `main`, weekly | CodeQL security scanning for `actions` and `java-kotlin` |
| `.github/workflows/debug-apk-release.yml` | `push` to `main`, `workflow_dispatch` | Builds the debug APK and publishes a GitHub Release tagged `debug-apk-<run_number>` |

A pull request is tested before merge, and the APK build and the release happen only after a push to `main`. `main` has no branch protection (not available for a private repo on the free plan), so `debug-apk-release.yml` starts with a release guard: it publishes only when the commit is the merge of a pull request. A direct push to `main` fails the workflow and publishes no release.

`pr-checks.yml` deliberately does not run `assembleDebug` (the expensive half). It runs `lintDebug` against `app/lint-baseline.xml`, which records the warnings that existed when lint was turned on, so a PR fails only on a new lint issue.

## Contributing

Read [`AGENTS.md`](AGENTS.md) first. It is the rulebook for both humans and AI agents, and `CLAUDE.md`, `.aider.conf.yml` and `.gemini/settings.json` all point at it. The human workflow around it is in [`CONTRIBUTING.md`](CONTRIBUTING.md).

Short version: branch off `main`, never commit to `main`, one branch one job, and a pull request carries a short Hinglish summary of what changed, what you ran, what you could not run, and the risk.

## Layout

| Path | What it is |
|---|---|
| `app/src/main/java/ai/duagenai/design/screens/` | Compose screens |
| `app/src/main/java/ai/duagenai/design/data/` | Repositories, HTTP client, stores |
| `app/src/main/java/ai/duagenai/design/core/designsystem/` | Palette, typography, spacing, shapes (moved from `theme/`) |
| `app/src/main/java/ai/duagenai/design/nav/` | `MainActivity`, `DuaGenAINavHost`, routes |
| `app/src/main/java/ai/duagenai/design/core/di/` | `AppContainer`, the manual DI container owned by `DuaGenAIApplication` |
| `app/src/main/java/ai/duagenai/design/core/ui/` | Shared UI used across features: `ChatBar`, composer sheets, drawer, chips, touch targets, URL opener |
| `app/src/main/java/ai/duagenai/design/feature/chat/` | Chat thread MVVM: `ChatViewModel`, `ChatUiState`, `ChatRoute` |
| `app/src/main/java/ai/duagenai/design/feature/home/` | Chats tab (home) MVVM: `HomeViewModel`, `HomeUiState`, `HomeRoute` |
| `app/src/main/java/ai/duagenai/design/feature/agents/` | Agents tab MVVM: `AgentsViewModel`, `AgentsUiState`, `AgentsRoute` |
| `app/src/main/java/ai/duagenai/design/feature/memory/` | Memory view inside the Space tab, MVVM: `MemoryViewModel`, `MemoryUiState`, `MemoryRoute` |
| `app/src/main/java/ai/duagenai/design/feature/artifacts/` | Space tab (artifacts) MVVM: `ArtifactsViewModel`, `ArtifactsUiState`, `ArtifactsRoute` |
| `app/src/main/java/ai/duagenai/design/feature/settings/` | Settings/Profile/Appearance/Notifications/Storage MVVM: `SettingsViewModel`, `SettingsUiState`, `SettingsRoute` |
| `app/src/main/res/values/strings.xml` | The one copy source |

## License

See [`LICENSE`](LICENSE).
