# Dua Android architecture

This file describes how the app is built **today** and the **one standard structure** every feature should follow. It is a plan document. Writing it moved no code. Each move happens later, one feature per PR, after the owner approves this plan.

`AGENTS.md` is still the rulebook. If this file and `AGENTS.md` disagree, `AGENTS.md` wins. Every path below is under `app/src/main/java/ai/duagenai/design/` unless it says otherwise.

How to read the labels:
- **Today**: what the code does at the commit this file was written on (`main` at `f54ee14`, after PR #425 removed friend circle).
- **Target**: where we want to be. It does not exist yet unless it says so.

---

## 0. Complete App Architecture Diagrams (Current)

These diagrams reflect the current layered structure under `app/src/main/java/ai/duagenai/design/` (`screens/`, `data/`, and `duaavatar/` from the older audit below have already been migrated into `core/` and `feature/`).

### 0.1 High-level app architecture

```mermaid
flowchart TB
    subgraph App["App Shell & Navigation"]
        A["DuaGenAIApplication"] --> DI["DefaultAppContainer (core/di/AppContainer.kt)"]
        MA["MainActivity"] --> NH["DuaGenAINavHost (nav/DuaGenAINavHost.kt)"]
        NK["DuaNavKeys (nav/DuaNavKeys.kt)"] --> NH
    end

    subgraph UI["Shared Design & UI"]
        DS["core/designsystem/ (Botanical Glass tokens, Theme, Type, Shapes)"]
        CUI["core/ui/ (ChatBar, Dock, Sidebar, Controls, TouchTargets)"]
    end

    subgraph Features["Feature Modules (feature/*)"]
        F1["home, chat, voice"]
        F2["agents, agentcatalog, agentprofile, create, schedule"]
        F3["artifacts, memory, tasks, nextactions"]
        F4["search, notifications, computers, make, me, settings, login, onboarding"]
    end

    subgraph Core["Shared Core Layers"]
        CD["core/data/ (Repositories & API Clients)"]
        CM["core/model/ (Data Classes)"]
        CC["core/common/ (Helpers & DuaFeatures)"]
        CN["core/network/ (JsonHttpClient, ApiConfig, NetworkMonitor, LiveWebSocket)"]
        CA["core/auth/ (TokenStore, SessionStore, GoogleSignIn)"]
        NOTIF["core/notifications/ (DuaNotificationManager, NotificationSyncWorker)"]
    end

    subgraph Backend["External Services (KRFbrothers/Dua-Backend)"]
        NODE["Node API (POST /api/chat, /api/agent/chat, REST APIs)"]
        PY["Python Engine (Agent action approvals only)"]
        SUPA["Supabase Realtime"]
    end

    DI --> CD
    DI --> CA
    DI --> CN
    DI --> NOTIF
    NH --> Features
    Features --> CUI
    CUI --> DS
    Features --> CD
    Features --> CC
    CD --> CM
    CD --> CN
    CN --> CA
    CN --> NODE
    CN --> PY
    CN --> SUPA
```

### 0.2 Chat feature breakdown (`feature/chat/ui/`)

```mermaid
flowchart LR
    CR["ChatRoute"] -->|"collectAsStateWithLifecycle()"| CS["ChatScreen (stateless Compose)"]
    CS -->|"User actions"| CVM["ChatViewModel (public facade)"]
    CVM -->|"StateFlow / Channel"| CR

    CVM --> SB["ChatStreamBuffer"]
    CVM --> TP["ChatTaskPlans"]
    CVM --> VN["ChatVoiceNotes"]
    CVM --> MA["ChatMessageActions"]
    CVM --> MEM["ChatMemory (PR #682)"]

    SB --> TS["ChatTranscriptStore"]
    TP --> TASKS["DuaTasksClient"]
    VN --> FILES["RemoteFilesDataSource"]
    MA --> CONV["ConversationsDataSource"]
    MA --> ART["ArtifactsDataSource"]
    MEM --> MREPO["MemoryRepository"]
```

### 0.3 Streaming reply data flow (UDF)

```mermaid
sequenceDiagram
    actor User
    participant Screen as ChatScreen
    participant VM as ChatViewModel
    participant Buf as ChatStreamBuffer
    participant Store as ChatTranscriptStore
    participant API as Dua-Backend (SSE)

    User->>Screen: Tap Send
    Screen->>VM: send(text, skills)
    VM->>API: POST /api/chat or /api/agent/chat (X-Dua-Native: 1)
    loop SSE delta events
        API-->>VM: delta / thinking chunk
        VM->>Buf: bufferTextChunk / appendThinking
        Buf-->>Store: flush (ordered, frame-paced)
        Store-->>VM: threads StateFlow update
        VM-->>Screen: ChatUiState emitted
    end
    API-->>VM: stream complete
    VM->>Buf: flush(includeLiveThinking)
```

---

## 1. The app today (audit)

### 1.1 The basics

| Question | Answer today |
| --- | --- |
| Language | Kotlin only. 96 Kotlin files in `app/src/main/java`, 64 test files in `app/src/test/java`. |
| UI toolkit | Jetpack Compose with Material 3. No XML layouts (`themes.xml` is only for the launch window). |
| Modules | One Gradle module, `:app`. Package and `namespace` are `ai.duagenai.design`; `applicationId` is `ai.krfbrothers.dua`. |
| Navigation | Jetpack Navigation 3: one `NavDisplay` in `nav/DuaGenAINavHost.kt`, keys in `nav/DuaNavKeys.kt`. |
| Dependency injection (DI) | By hand. No Hilt, no Koin. `DuaGenAIApplication` builds one `DefaultAppContainer` (`core/di/AppContainer.kt`). |
| Network | Plain `HttpURLConnection` wrapped by `JsonHttpClient` (`data/JsonHttpClient.kt`). JSON is parsed by hand with `org.json`. No Retrofit, no OkHttp. |
| Local storage | DataStore and SharedPreferences (`data/SettingsStore.kt`, `data/SessionStore.kt`, `nav/PersistedState.kt`). No database. |
| State | `ViewModel` + `StateFlow` for the big tabs; plain `remember` state inside the screen for the smaller screens. |

### 1.2 Current folders

| Folder | Files | What is in it |
| --- | --- | --- |
| (root) | 1 | `DuaGenAIApplication.kt`: starts the app and owns the `AppContainer`. |
| `core/designsystem/` | 7 | Botanical Glass tokens: colours (`Color.kt`, `TeamilyTokens.kt`), theme (`DuaGenAITheme.kt`), Lato and JetBrains Mono type (`TeamilyTypography.kt`), shapes, effects, bot art. |
| `core/ui/` | 12 | Shared composables: chat bar, composer sheets, `DuaControls.kt` (chip, icon button, search field, switch), top bar, sidebar drawer, touch targets, haptics, URL opener, and `DuaFeatures.kt` (the hide/show flags). |
| `core/di/` | 1 | `AppContainer.kt`: the hand-made DI container. Its `viewModelFactory` comes from `appViewModelFactory` in `DuaGenAIApplication.kt`. |
| `core/notifications/` | 2 | System notifications and the background sync worker. |
| `data/` | 17 | Everything that talks to the backend or stores data: HTTP client, API config, session/token, settings, and one or more data sources per area. |
| `duaavatar/` | 2 | Avatar editor screen and monogram drawing. |
| `feature/` | 22 | The newer MVVM code: `chat`, `home`, `agents`, `memory`, `artifacts` (Space), `settings`, `voice`, plus `TabViewModelSupport.kt`. Each has a `*Route`, a `*ViewModel` and a `*UiState` file (`voice` keeps `VoiceLiveUiState` inside `VoiceLiveViewModel.kt`). |
| `nav/` | 7 | `MainActivity`, the NavHost, the nav keys, the three entry files (`MainTabEntries.kt`, `AgentEntries.kt`, `SettingsEntries.kt`) and `PersistedState.kt`. |
| `screens/` | 25 | The screen composables. Some are big and hold several features in one file. |

### 1.3 How each part is done today

**Screens.** Every screen is a Compose function. There are two styles:
- *Stateless screen fed by a Route* (the newer style). Example: `MemoryRoute` (`feature/memory/MemoryRoute.kt`) collects `MemoryViewModel.uiState` with `collectAsStateWithLifecycle` and passes it to `MemoryScreen` (`screens/MemoryScreen.kt`). Chat, Home, Agents, Memory, Space, Settings and Voice Live work this way.
- *Screen that loads its own data* (the older style). The nav entry passes `suspend` lambdas and the screen keeps `remember` state and a `LaunchedEffect`. Example: `NotificationsInboxScreen(load = …, markRead = …)` in `screens/NotificationsInboxScreen.kt`. Tasks, Schedule and the Notifications inbox work this way.

**ViewModels.** Seven exist: `ChatViewModel`, `HomeViewModel`, `AgentsViewModel`, `MemoryViewModel`, `ArtifactsViewModel`, `SettingsViewModel`, `VoiceLiveViewModel`. Each exposes one `StateFlow<…UiState>`; Chat, Home, Memory, Space and Settings also send one-time events through a `Channel`. Each has `companion object { fun create(extras: CreationExtras); val Factory }` and reads its repository from a `CreationExtras.Key`. Tab ViewModels `bind()` the current repository so a sign-in or sign-out does not leave a stale one. `ChatTranscriptStore` (`data/ChatTranscriptStore.kt`) is also a `ViewModel`, but it lives in `data/`.

**API calls.** `HttpClientProvider.client` (`data/JsonHttpClient.kt`) is the shared client. It adds the bearer token, the `X-Dua-Native: 1` header, retries and one token refresh on `401`. Base URLs come only from `ApiConfig` (`data/ApiConfig.kt`). Each area has a `Remote…DataSource` class with `suspend` functions that call `requestOrThrow(...)` and parse JSON by hand.

**Models.** Plain Kotlin `data class`es, written in the same file as the data source that fills them (for example `NotificationItem` and `AgentItem` in `data/BaseRemoteRepository.kt`). There is no separate model package.

**Repositories.** `BaseRemoteRepository<T, S>` (`data/BaseRemoteRepository.kt`) is a shared base: it keeps the list in a `StateFlow`, loads, refreshes and does optimistic add/update/delete. Conversations, Agents, Skills, Memory and Space use it, each with a `Remote…` and an `InMemory…` data source (the in-memory one is used signed-out and in tests).

**DI.** `DefaultAppContainer` creates `SettingsStore`, the notification manager, the account data source and the five repositories (rebuilt when the session token changes). Its `viewModelFactory` returns the app's one ViewModel factory, `appViewModelFactory` in `DuaGenAIApplication.kt` (root package), which has one `initializer` per ViewModel; it lives there because `core/` must not import `feature/`. `DuaGenAINavHost` reads the container and, when there is none (`@Preview`, some tests), builds the repositories itself.

**Navigation.** `DuaNavKey` is one `@Serializable sealed interface` in `nav/DuaNavKeys.kt` (32 keys). `rememberNavBackStack` saves the back stack, so the key class names are part of saved state, and `app/proguard-rules.pro` keeps `ai.duagenai.design.nav.DuaNavKey` by that exact name. `DuaNavigator` holds the helpers (`navigate`, `popBack`, `openChat`, `navigateToTab` …). Every `entry<DuaNavKey.X>` block lives in one of the three `nav/*Entries.kt` files.

**Hidden features.** `DuaFeatures` (`core/ui/DuaFeatures.kt`) holds on/off flags. A flag only removes the way in (a row, a tile, a tab). The screen, its nav entry and its code stay.

### 1.4 Where the same thing is written in different ways

1. **Two screen styles.** Route + ViewModel for 7 features, but local `remember` state + `suspend` lambdas for Tasks, Schedule and Notifications inbox.
2. **Routes live in two places.** `HomeRoute`, `MemoryRoute` … are in `feature/`, but `DuaTasksRoute`, `DuaScheduleRoute` and `DuaCodeRoute` are in `screens/`.
3. **Three ways to say "loading / done / failed".** Sealed `Loading / Loaded / Error` (`ConversationsUiState`, `AgentsUiState` … in `data/`), a private `TasksLoad` in `screens/DuaTasksScreen.kt`, and a nullable list plus an `error` string (`NotificationsInboxScreen`). None of them is called `Success`.
4. **Same class name twice.** `AgentsUiState`, `MemoryUiState` and `ArtifactsUiState` each exist once in `data/` (the sealed load state) and once in `feature/…/` (the screen state). They are different classes with the same short name.
5. **Data sources are created in many places.** In `AppContainer`, in the `DuaGenAINavHost` fallback, inside nav entries (`RemoteTasksDataSource`, `RemoteBriefDataSource`, `RemoteImagineApi`, `RemoteBuildApi`, `RemoteFilesDataSource`), inside ViewModels (`ChatViewModel`, and `SettingsViewModel` builds `RemoteAccountDataSource` in several functions) and inside screens (`SettingsScreen.kt`, and `LiveFlows.kt` builds `RuntimeProbe` and `McpToolDiscovery`).
6. **ViewModel creation is not in one place.** Six ViewModels are in the app's ViewModel factory (`appViewModelFactory` in `DuaGenAIApplication.kt`, handed out by `AppContainer.viewModelFactory`); `VoiceLiveViewModel` is made inside `VoiceLiveRoute` with `viewModel { VoiceLiveViewModel.create(context) }`. Each ViewModel also has its own `Factory`.
7. **Not every HTTP call goes through `JsonHttpClient`.** `RuntimeProbe.kt`, `McpToolDiscovery.kt`, `ImagineClient.kt` and `GoogleSignIn.kt` also use `HttpURLConnection` directly (some of these call other hosts, so this is not always wrong).
8. **Several error types.** `ApiError` and `HttpStatusException` (`JsonHttpClient.kt`), `WriteResult.Failure`, `ChatReplyException`, `LiveSocketException`, `GoogleSignInException`, and plain `String` messages in UI state.
9. **Very big files that hold many features.** `data/BaseRemoteRepository.kt` (2,876 lines: conversations, agents, catalog, teams, skills, tasks, brief, workflows, account, notifications), `screens/DuaWorkScreens.kt` (agent profile, workspace, settings, new group, connect app …), `screens/LiveFlows.kt` (Me, profile lists, settings directory, connectors, runtimes, language, channels, Create), `screens/ChatScreen.kt` (chat and the Voice Live screen), `screens/SettingsScreen.kt` (settings and login).
10. **Shared things in odd places.** `DuaFeatures` (flags, not UI) is in `core/ui/`; `HomeMode` is in `screens/` but used by `feature/home` and `nav/`; `NotificationPermission.kt` and `PreviewFixtures.kt` are in `screens/`; `duaavatar/` is a top-level package; `Handle` is in `feature/TabViewModelSupport.kt`.
11. **Two naming families.** Older design names say `Teamily` (`TeamilyTokens`, `TeamilyTypography`, `TeamilySansFontFamily`); newer ones say `Dua`. Screen files are named both `Dua…Screen` and `…Screen`.

---

## 2. Target structure

All of this stays inside the one `:app` module. A folder here is a Kotlin **package**, not a new Gradle module. Splitting into Gradle modules would change the build, so it is out of scope.

```
ai/duagenai/design/
├── DuaGenAIApplication.kt     (stays)
├── nav/                       app shell: MainActivity, DuaGenAINavHost, DuaNavKeys (stays)
├── core/
│   ├── designsystem/          Botanical Glass tokens: colours, theme, Lato type, shapes (exists)
│   ├── ui/                    shared composables used by 2+ features (exists)
│   ├── network/               the one HTTP client, ApiConfig, API errors (new)
│   ├── auth/                  session and token storage, sign-in helpers (new)
│   ├── data/                  shared repositories, data sources used by 2+ features, settings storage (new)
│   ├── model/                 data classes used by 2+ features (new)
│   ├── common/                small helpers with no UI (new)
│   ├── di/                    AppContainer (exists)
│   └── notifications/         system notifications and the sync worker (exists)
└── feature/
    └── <name>/
        ├── ui/                <Name>Screen, <Name>Route, <Name>ViewModel, <Name>UiState
        ├── data/              <Name>Repository, <Name>DataSource, API calls, mappers (only if no other feature uses them)
        └── navigation/        <name>Entries(): the entry<DuaNavKey.X> blocks for this feature
```

### 2.1 Each folder in simple words

- **`nav/`**: the front door. It starts the app, holds the list of all screen addresses (`DuaNavKey`) and decides which screen to show. Keys **stay here**: the saved back stack and `proguard-rules.pro` depend on the exact class name `ai.duagenai.design.nav.DuaNavKey`, so moving a key would break "reopen where I was" after the app is killed.
- **`core/designsystem/`**: the look. Colours, fonts, sizes, shapes. A screen never writes its own colour (`AGENTS.md` rule 6.12).
- **`core/ui/`**: Lego pieces many screens share: buttons, chips, search field, top bar, sidebar, chat bar. If only one feature uses a piece, it lives in that feature instead.
- **`core/network/`**: the one way to talk to the server. `JsonHttpClient`, `HttpClientProvider`, `ApiConfig` (the server address) and the error types. Screens never build URLs.
- **`core/auth/`**: who is signed in. Token storage and refresh (`TokenStore`, `SessionStore.kt`), Google sign-in. Kept apart so nobody changes it by accident.
- **`core/data/`**: shared shelves of data. `BaseRemoteRepository`, `SettingsStore`, and the data sources that more than one feature reads (for example account, conversations, agents, tasks).
- **`core/model/`**: shared shapes of data, like `ConversationItem`, `AgentItem`, `AgentTriggerItem`, `NotificationItem`.
- **`core/common/`**: small helpers with no screen (date helpers, `Handle`).
- **`core/di/`**: the box that builds shared objects once and hands them out.
- **`core/notifications/`**: phone notifications and the background check for new ones.
- **`feature/<name>/ui/`**: what you see on one feature and its brain (ViewModel) and its current state (UiState).
- **`feature/<name>/data/`**: how that one feature gets and saves its data.
- **`feature/<name>/navigation/`**: how the app opens that feature (its `entry<…>` block).

### 2.2 Why this differs from the example list

- **`core/ui/` stays next to `core/designsystem/`.** The repo already splits tokens (`designsystem`) from shared composables (`ui`), and `AGENTS.md` names both. Merging them would only add churn.
- **`core/auth/` is added.** Session and token code is the riskiest code in the app. A folder of its own makes "do not touch auth" easy to see in a PR.
- **`DuaFeatures` stays in `core/ui/` for now.** The example put it in `core/common`. Many files, tests and `AGENTS.md` (checked by CI) cite `core/ui/DuaFeatures.kt`. Moving it is possible, but it is the last, optional step (see the table).
- **Nav keys stay in `nav/DuaNavKeys.kt`.** Only the `entry<…>` blocks move to `feature/<name>/navigation/`. Reason above.
- **Package names stay as they are.** `feature/artifacts` is Space on screen; renaming it to `space` would touch many tests for no gain.
- **Old load states keep the name `Loaded`.** The template uses `Success` for new code. Renaming `Loaded` in old code is a logic-free rename but touches many tests, so it is not part of the move PRs.

### 2.3 Rules for the target

1. A feature may import `core/*`. A feature must not import another feature's `data/` or `ui/` internals. If two features need it, it moves to `core/`.
2. `core/*` never imports `feature/*`.
3. Only `core/network` builds HTTP requests to the Dua backend. Only `ApiConfig` knows the base URLs.
4. One `entry<DuaNavKey.X>` per key, inside its feature's `navigation/` file. `DuaGenAINavHost` calls each feature's entry function.
5. Every ViewModel is registered in the app's ViewModel factory (`appViewModelFactory` in `DuaGenAIApplication.kt`), not in `core/di/AppContainer.kt`, so `core/` does not import `feature/`.
6. Hidden features keep working through `DuaFeatures`. A hidden feature is moved like any other; it stays hidden and is not deleted.

---

## 3. Moving existing features (Step 2 rules)

One feature per PR, low risk first. A move PR may only move, rename or split files and fix imports.

- No new feature, no UI change, no logic change. So a move PR does **not** add a ViewModel or a Repository to a screen that has none today; that would be new logic. It only puts the existing files in the right folders. Bringing old screens fully onto the template is a separate, later decision for the owner.
- No change to API URLs, auth, tokens, headers or backend contracts (`AGENTS.md` section 7).
- `DuaFeatures` flags keep working. Hidden stays hidden.
- Tests: fix the import (or move the test file to the matching package). Never delete or weaken a test.
- `docs/SCREENS.md` (Where things are) has file counts per folder that CI checks (`scripts/check-agents-md.mjs`). A move PR updates those counts and any path it changes, in the same PR.
- Tests, lint and R8 run on GitHub Actions only (`AGENTS.md` rule 6.18).

---

## 4. Worked example: Notifications inbox

**Why this one.** It is the smallest real feature that loads data from the server: one screen file (`screens/NotificationsInboxScreen.kt`, about 315 lines), one nav entry (`DuaNavKey.NotificationInbox` in `nav/SettingsEntries.kt`), one test file (`screens/NotificationsInboxScreenTest.kt`) and no other screen imports it. Its data calls (`fetchNotifications`, `markNotificationRead`) live in `RemoteAccountDataSource`, which other code also uses, so it also shows what stays shared.

### Today

```
screens/NotificationsInboxScreen.kt   screen + NotificationFilter + isUnread / isFrom / utcToday helpers + preview
nav/SettingsEntries.kt                entry<DuaNavKey.NotificationInbox> { NotificationsInboxScreen(load = accountDataSource::fetchNotifications, …) }
data/BaseRemoteRepository.kt          NotificationItem, RemoteAccountDataSource.fetchNotifications / markNotificationRead
test: screens/NotificationsInboxScreenTest.kt
```

### After the move (Step 2, files only)

```
feature/notifications/ui/NotificationsInboxScreen.kt      the same screen and preview, package changed
feature/notifications/ui/NotificationsInboxUiState.kt     NotificationFilter, isUnread, isFrom, utcToday (split out, same code)
feature/notifications/navigation/NotificationsEntries.kt  notificationsEntries(): the same entry<DuaNavKey.NotificationInbox> block
nav/SettingsEntries.kt                                    the block removed; DuaGenAINavHost calls notificationsEntries(...)
nav/DuaNavKeys.kt                                         unchanged (the key stays)
data/BaseRemoteRepository.kt                              unchanged in this PR (NotificationItem is also used by
                                                          core/notifications/NotificationSyncWorker.kt, so it goes to
                                                          core/model and core/data in a later shared-data PR)
test: feature/notifications/ui/NotificationsInboxScreenTest.kt  moved, imports fixed, assertions unchanged
```

What it looks like in code after the move:

```kotlin
// feature/notifications/navigation/NotificationsEntries.kt
package ai.duagenai.design.feature.notifications.navigation

internal fun EntryProviderScope<NavKey>.notificationsEntries(
    accountDataSource: RemoteAccountDataSource,
    navigator: DuaNavigator,
) {
    entry<DuaNavKey.NotificationInbox> {
        NotificationsInboxScreen(
            load = accountDataSource::fetchNotifications,
            markRead = accountDataSource::markNotificationRead,
            onBack = navigator::popBack,
        )
    }
}
```

**What does not change:** the screen still keeps its own state (no ViewModel is added in a move PR), the same API calls, the same strings, the same look, the same test assertions.

**Gap left on purpose, since closed in part:** compared with `docs/FEATURE_TEMPLATE.md` this feature had no `NotificationsViewModel`, no `Loading / Success / Error` UiState and no `NotificationsRepository` after the move. The owner later chose to bring the old screens onto ViewModels one cleanup PR at a time: `NotificationsViewModel` and `NotificationsRoute` were added in PR #725 (`feature/notifications/ui/NotificationsViewModel.kt`), as `TasksViewModel` (PR #722), `ScheduleViewModel` (PR #724) and `SearchViewModel` for Search were, and later `NextActionsViewModel`, `CreateAgentViewModel`, `AgentProfileViewModel` and `AgentSettingsViewModel`. There is still no `NotificationsRepository`.

**How to test on the phone after that PR:** open the notifications inbox (from Space or Me, or by tapping a phone notification), check the list loads, the Unread chip count, tap a row (it turns read), and "mark all read".

---

## 5. All features: where they are and where they go

Risk: **low** = one or two files, few users of the code, small tests. **medium** = several files or shared data. **high** = big files, many tests (the 6,111-line `nav/DuaGenAINavHostTest.kt` drives many screens through the NavHost), auth, or chat streaming.

Friend circle (friend groups, DMs, invites) was removed by PR #425, so it is not in this table.

| # (PR order) | Feature | Current location | Target location | Risk | Notes |
| --- | --- | --- | --- | --- | --- |
| 1 | Notifications inbox | `screens/NotificationsInboxScreen.kt`, entry in `nav/SettingsEntries.kt` | `feature/notifications/` | low | Worked example above. |
| 2 | Next actions | `screens/NextActionsScreen.kt`, entry in `nav/AgentEntries.kt` | `feature/nextactions/` | low | Entry reads `MemoryViewModel` state; that stays. |
| 3 | Meeting notes (deleted) | Screen deleted. `nav/AgentEntries.kt` keeps an entry for `DuaNavKey.MeetingNotes` that goes straight back | none | n/a | Key and entry stay so a saved back stack still opens. |
| 4 | Code (hidden: `DuaFeatures.code`) | `screens/DuaCodeScreen.kt` (with `DuaCodeRoute`), entry in `nav/MainTabEntries.kt` | `feature/code/` | low | Stays hidden, not deleted. |
| 5 | Computers | `feature/computers/` (data, ui, navigation; entry in `navigation/ComputersEntries.kt`) | `feature/computers/` (done) | low | Deleted 15 Dec 2026, brought back 18 Dec 2026 (owner decision). Reads the owner-only `/api/computers` routes; Dua sees folder names only. |
| 6 | Make | `screens/DuaMakeScreen.kt`, entry in `nav/MainTabEntries.kt` | `feature/make/` | low | |
| 7 | Discover (deleted) | Screen, nav key and entry deleted | none | n/a | Permanently deleted (owner decision 15 Dec 2026). |
| 8 | Onboarding | `screens/OnboardingScreen.kt`, called from `nav/MainActivity.kt` | `feature/onboarding/ui/` | low | Not a nav entry; only the import in `MainActivity` changes. |
| 9 | Avatar editor | `duaavatar/DuaProfile.kt` (`AvatarEditorScreen`), entry in `nav/SettingsEntries.kt` | `feature/avatar/`; `duaavatar/Monogram.kt` to `core/ui/` | medium | Monogram is also used by `core/ui/DuaControls.kt` and `LiveFlows.kt`. |
| 10 | Tasks | `screens/DuaTasksScreen.kt` (with `DuaTasksRoute`), entry in `nav/MainTabEntries.kt` | `feature/tasks/` | medium | `DuaTask` and `RemoteTasksDataSource` are also used by Chat and Home, so they wait for the shared-data PR. |
| 11 | Schedule | `screens/DuaScheduleScreen.kt` (with `DuaScheduleRoute`), entry in `nav/MainTabEntries.kt` | `feature/schedule/` | medium | Shares agent schedules (`AgentTriggerItem`) with Home and Agents. |
| 12 | Search | `screens/SearchScreen.kt`, large entry in `nav/MainTabEntries.kt` | `feature/search/` | medium | The entry reads Home, Agents and Space ViewModels. |
| 13 | Skills library | `screens/SkillLibraryScreen.kt` (also `QuickSkillsSheet` used by Chat), entry in `nav/AgentEntries.kt` | `feature/skills/` | medium | `QuickSkillsSheet` is used by `ChatScreen.kt`; it may need to go to `core/ui/`. |
| 14 | Create (Image, Video, Website, Slides …; `DuaFeatures.demoCreateTiles` hidden) | `CreateKindScreen` in `screens/LiveFlows.kt`, entry in `nav/MainTabEntries.kt`, `data/ImagineClient.kt`, `data/BuildClient.kt` | `feature/create/` | medium | Split out of `LiveFlows.kt`. Hidden tiles stay hidden. |
| 15 | Me and profile lists (`DuaFeatures.socialProfile` hidden) | `PublicProfileScreen`, `ProfileListScreen` in `screens/LiveFlows.kt`, entries in `nav/MainTabEntries.kt` and `nav/SettingsEntries.kt` | `feature/me/` | medium | Split out of `LiveFlows.kt`. |
| 16 | Agent catalog, Create agent, Teams (`DuaFeatures.agentTeamsTab`) | `screens/AgentCatalogScreen.kt`, entries in `nav/AgentEntries.kt` | `feature/agentcatalog/` | medium | Also shown inline on the Agents tab (`agentsCatalogInline`). |
| 17 | Settings sections (Connectors, Runtimes, Language, Channels, directory; several hidden by `demoConnectors`, `channels`, `noEffectSettings`, `mcpToggle`) | `screens/LiveFlows.kt` (`SettingsDirectory` is drawn by `SettingsScreen.kt`), `DuaNavKey.SettingsSection` entry in `nav/SettingsEntries.kt` | `feature/settings/` | medium | Split out of `LiveFlows.kt`; after this `LiveFlows.kt` should be empty and can go in the same PR. |
| 18 | Settings, Profile, Appearance, Notifications, Storage (`DuaFeatures.storage` hidden) | `screens/SettingsScreen.kt`, `feature/settings/`, entries in `nav/SettingsEntries.kt` | `feature/settings/` (ui, navigation) | medium | Profile and sign-out actions are near auth code; move only. |
| 19 | Login | `LoginScreen`, `AccountSignInDialog` in `screens/SettingsScreen.kt`, entry in `nav/SettingsEntries.kt` | `feature/login/` | high | Sign-in. Move only, no change to how tokens are saved. |
| 20 | Memory | `screens/MemoryScreen.kt`, `screens/MemoryPageScreen.kt`, `feature/memory/`, `data/MemoryRepository.kt` | `feature/memory/` | high | Big screen and tests; `MemoryRepository` is also used by Chat. |
| 21 | Space (artifacts; `websiteTile`, `slidesTile` on) | `screens/ArtifactsScreen.kt`, `feature/artifacts/`, `data/ArtifactsRepository.kt` | `feature/artifacts/` | high | 2,896-line screen; WebView lock-down code must move unchanged. |
| 22 | Agents tab and Automations (`agentsInlineSearch`, `agentKindBadge` hidden) | `screens/AgentsScreen.kt`, `screens/AgentAutomationsScreen.kt`, `feature/agents/` | `feature/agents/` | high | Agents data is shared with Home, Chat, Schedule. |
| 23 | Agent profile and workspace (Settings, Connect app, Mail/API/Live sites, New group; hidden by `agentMailApiSites`, `demoConnectors`, `agentConnectorsRow`, `createGroup`) | `screens/DuaWorkScreens.kt`, entries in `nav/AgentEntries.kt` | `feature/agentprofile/` | high | 2,888-line file and the biggest nav entry. Hidden parts stay hidden. |
| 24 | Home (Dua home and Chats; `briefRows`, `homeSuggests` hidden) | `screens/HomeScreen.kt`, `feature/home/` | `feature/home/`; `HomeMode` and `HomeBottomNav` checked for `core/ui/` | high | Dock, drawer and NavHost all use it. |
| 25 | Voice Live | `feature/voice/`, `VoiceLiveScreen` in `screens/ChatScreen.kt`, `data/VoiceLiveClient.kt`, `data/LiveWebSocket.kt` | `feature/voice/` | high | Mic, camera and a live socket. |
| 26 | Chat | `screens/ChatScreen.kt`, `feature/chat/`, `data/ChatTranscriptStore.kt` | `feature/chat/` | high | Streaming and transcript code; last feature to move. |

Shared code, after the features (each its own PR):

| # | What | Current | Target | Risk |
| --- | --- | --- | --- | --- |
| 27 | Shared models | data classes inside `data/*.kt` | `core/model/` | medium |
| 28 | Shared data and repositories | `data/BaseRemoteRepository.kt`, `data/SettingsStore.kt`, other `data/*` used by 2+ features | `core/data/` (split by area) | high |
| 29 | Network | `data/JsonHttpClient.kt`, `data/ApiConfig.kt` | `core/network/` | high |
| 30 | Auth | `data/SessionStore.kt`, `data/GoogleSignIn.kt` | `core/auth/` | high |
| 31 | Small helpers | `feature/TabViewModelSupport.kt`, `screens/NotificationPermission.kt`, `screens/PreviewFixtures.kt` | `core/common/`, `core/ui/` | low |
| 32 | `DuaFeatures` (optional) | `core/ui/DuaFeatures.kt` | `core/common/` | medium (many `AGENTS.md` citations) |

When every row is done, `screens/`, `data/` and `duaavatar/` are empty and are removed.
