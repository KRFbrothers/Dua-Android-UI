# Space tab kit v43 — how it was merged into this app

Source: `space-tab-artifacts-memory_v43.zip` (92 files). This folder keeps the kit's own docs
(`KIT_README.md`, `NAV_HOST_PATCH.md`), the graph benchmark write-ups (`benchmark/`) and the
benchmark tools/results plus the React hook (`graph-engine-bench/`). Nothing in `docs/` is built
into the APK. The runtime engine (`graph-main.js`, `force-worker.js`, `fa2-thread.js`,
`graph-cache.js`) is in `app/src/main/assets/graph-engine/`.

## Added (new files, package adjusted to this repo)
- `screens/SpaceTabShell.kt` — adapted: reuses this app's `ArtifactsScreen` / `MemoryScreen`
  (their Stitch header cells switch the shell's tab; no second segmented control, no shell-level
  Retry gate that would hide the 401 "Sign in" action). Adds the Memory List | Graph toggle and a
  graph-tap dialog with related artifacts.
- `screens/SpaceModels.kt`, `screens/MemoryGraphView.kt`, `screens/MemoryGraphWebView.kt`,
  `screens/GraphBridge.kt`, `screens/RelatedSection.kt`, `data/RelatedItems.kt`,
  `nav/SpaceRoute.kt`, `nav/SpaceRoutes.kt`.
- Tests: `SpaceShellAndGraphTest`, `GraphBridgeTest` (now Robolectric: it uses `org.json`),
  `GraphPageTest`, `RelatedItemsTest`, `SpaceNavTest`, plus new `ArtifactTagsTest` and two
  `DuaGenAINavHostTest` cases for the `SPACE` route.

## Kept the repo's version (kit file not copied)
`ApiConfig.kt`, `JsonHttpClient.kt`, `BaseRemoteRepository.kt`, `ArtifactsRepository.kt`,
`MemoryRepository.kt`, `ArtifactsScreen.kt`, `MemoryScreen.kt`, `cube/CubePickerScreen.kt`,
`util/UrlOpener.kt` (repo: `core/ui/UrlOpener.kt`), `AccountApi.kt`, `AccountSessionStore.kt`,
`EncryptedKeyValueStore.kt`, `TokenProvider.kt`, `TokenRefresher.kt`, `ProfileScreen.kt`,
`SignInValidation.kt`, `StaleDataBanner.kt`, and the kit's tests for those
(`AccountApiTest`, `RemoteDataSourcesTest`, `SessionAndRefreshTest`, kit `DuaGenAINavHostTest`).
The repo already has newer versions of all of these (sign-in/refresh/logout in
`BaseRemoteRepository.kt` + `SessionStore.kt`, base URL from `BuildConfig`, SSE fixes from PR #299).

## Small additive edits to existing files
- `ArtifactItem.tags` (default empty) read from an optional `tags` array.
- `MemoryScreen(repository = …)` passes `onSelectArtifact` / `onNew` through to `MemoryRoute`.
- `DuaGenAINavHost.kt`: NAV_HOST_PATCH edits 1 (`SPACE`), 2 (`homeTabFor`), 3 (destination).
  Edit 2's `navigateToTab(HomeTab.Space) -> SPACE` was NOT applied: the existing Space tab already
  is the Artifact | Memory surface, and the "Space dot clears when Space opens" behaviour and its
  test depend on the dock opening `ARTIFACTS`.

## Kit bugs fixed while merging
- `MemoryGraphWebView`: the payload was pushed before the page loaded (lost on first show); the
  bridge callbacks ran off the main thread; lint `JavascriptInterface` error. Fixed.
- Toggle/related-row touch targets raised to 48dp; all UI text moved to `strings.xml`.
