# Contributing to Dua-Android-UI

How humans and AI agents work in this repository. The canonical rulebook is [`AGENTS.md`](AGENTS.md); where the two overlap, `AGENTS.md` wins.

Read [`AGENTS.md`](AGENTS.md) first. `CLAUDE.md`, `.aider.conf.yml`, and `.gemini/settings.json` all point to it.

---

## 1. What this repository is

A Kotlin + Jetpack Compose Android app with one Gradle module `:app` (`applicationId` and `namespace`: `ai.duagenai.design`). It is a UI client for two backends in `KRFbrothers/Dua-Backend`: the Node API and the Python engine. Both hosts arrive as generated `BuildConfig` fields resolved by `ApiConfig`, never as hardcoded literals.

There is no backend, no database, no Room, and no migrations here. Backend rules live in the backend repository's `AGENTS.md`.

---

## 2. Setup

Requirements: JDK 21, Android SDK with `platforms;android-37.0` and `build-tools;37.0.0`.

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Do not run these on the owner's laptop, which is low on memory and hangs (`AGENTS.md` 6.18). GitHub Actions runs the tests, lint and R8 on every pull request.

---

## 3. Branches, commits and pull requests

- Branch from `main` as `feat/<topic>`, `fix/<topic>`, `chore/<topic>` or `docs/<topic>`. Never push to `main`.
- One topic per pull request, opened as a draft. Commit titles are plain sentences in the imperative.
- The pull request body has a 3 to 6 line Hinglish summary: what changed, why, what you ran, what you could not run, and the risk.
- `PR checks` and `AGENTS.md claims` must be green, and the owner says yes before a merge. Every merge to `main` publishes an APK release.
