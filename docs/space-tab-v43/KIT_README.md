# space-tab-artifacts-memory

Artifacts + Memory (Space tab) feature — UI screens, repositories, shared helpers,
tests, aur Memory-Graph layout engine (ForceAtlas2 + benchmark).

Ye zip **sirf wahi** rakhta hai jo actually bana hai. Kuch add nahi kiya.

---

## 1. Kya bana hai (what's built)

### Artifacts screen — `screens/ArtifactsScreen.kt`
- Grid layout, artifact cards
- Long-press context menu (Open / Open in new tab / Share / Delete)
- Swipe-to-delete (delete confirmation + undo)
- Pull-to-refresh (repository ke `load()` se wired)
- Filter button + bottom sheet (type chips: All/Image/Document/Webpage/Video/Link/Code)
- Preview caption (name · type · size)
- "No match" empty panel

### Memory screen — `screens/MemoryScreen.kt`
- List layout
- Filter chips (list ko narrow karte hain)
- Search filter
- Swipe-to-delete with undo snackbar
- Long-press context menu (Open / Delete)
- Detail dialog (URL ho to "Open source" button)
- Pull-to-refresh

### Shared "Open in new tab" helper — `util/UrlOpener.kt`
- Ek hi helper jo Artifacts aur Memory dono use karte hain
- Allow-list: sirf `http` / `https` schemes (javascript:, intent:, file:, data:, content: reject)
- Caller ke fallback ke saath (Memory detail dialog, Artifacts disabled menu item)

### Repositories — `data/`
- `ArtifactsRepository.kt` — repository + `RemoteArtifactsDataSource` (GET/POST/DELETE, envelope + bare-array parsing, JSONObject body, encoded id)
- `MemoryRepository.kt` — repository + `RemoteMemoryDataSource` (same contract)
- `BaseRemoteRepository.kt` — shared base (load/refresh/add/delete) + **stale-data-on-error** (`lastError`)
- `JsonHttpClient.kt` — shared HTTP client: **Bearer token injection**, header map, path-segment encoding
- `TokenProvider.kt` — `TokenProvider` seam + `SessionTokenProvider` (app-wide session token)
- `ApiConfig.kt` — **real host** (one place) + `x-dua-native` header constants
- `AccountApi.kt` — **sign-in / sign-out flow**: `POST /api/account/email-login`, `POST /api/account/logout`, `AccountSession`, `AccountSessionStore` (in-memory default)

### Stale-data banner — `screens/StaleDataBanner.kt`
- Non-blocking "Couldn't refresh — showing saved data" banner + Retry, shared by both screens

### Cube picker — `screens/CubePickerScreen.kt`
- 42 cubes, search/filter, 48dp touch targets

### Tests
- `tests/DuaGenAINavHostTest.kt` — **81 `@Test`** (Compose/Robolectric; Android SDK chahiye)
- `tests/RemoteDataSourcesTest.kt` — **22 `@Test`** (pure JVM; actually chale, 22/22 green)
  - GET parsing (bare array + envelope), POST body/URL, DELETE method + encoded id
  - Authorization header present/absent/blank, per-request re-read
  - non-2xx + malformed JSON, stale-data-on-error, retry clears error, empty state, demo fallback
- `tests/AccountApiTest.kt` — **18 `@Test`** (pure JVM; actually chale, 18/18 green)
  - sign-in POSTs to the real endpoint, email lowercased, password verbatim
  - `x-dua-native: 1` header always sent
  - success publishes token to `SessionTokenProvider`; failure leaves it null
  - failed re-login does NOT sign out a working session
  - sign-out clears token even when the server call fails
  - **end-to-end**: request after sign-in carries `Authorization: Bearer …`; after sign-out it does not
  - token read per-request, not at construction
  - base URL is the real host (no `example`, no `/v1`, no trailing slash)

### Space tab shell — `screens/SpaceTabShell.kt`
- Artifacts | Memory segmented control (tab navigation, `rememberSaveable`)
- Dono EXISTING screens reuse karta hai — koi duplicate list/state machine nahi
- Per-tab gate: loading (spinner), error (message + Retry), empty (honest empty state)
- `Role.RadioButton` (bottom nav ka `Role.Tab` se collide nahi karta)

### Space models — `screens/SpaceModels.kt`
- `SpaceTab`, `MemoryGraphNode/Edge/Data`, `MemoryGraphViewState`
- **Zero Compose import** — isliye pure-JVM test ho sakta hai
- `MemoryGraphData.from(memories)`: memory → node, shared category → edge (spanning path, clique nahi), degree → radius (20dp cap)

### Memory graph view — `screens/MemoryGraphView.kt`
- `MemoryViewToggle` (List | Graph) — MemoryScreen ke TopAppBar me wired
- `MemoryGraphView` — loading / empty / error+Retry / ready
- Node tap → SAME detail dialog jo list kholta hai
- Engine dobara nahi likha — `graph-engine/` reuse

### Graph engine — `graph-engine/`
Memory-Graph layout engine (worker + FA2 + benchmark):
- `force-worker.js` — worker: Spring + ForceAtlas2 (LinLog, Strong Gravity, Dissuade Hubs), MT
- `fa2-thread.js` — multi-threaded FA2 repulsion worker
- `graph-main.js` — main-thread controller (renderer, hit test, cache, protocol)
- `graph-cache.js` — IndexedDB layout cache
- `use-memory-graph.js` — React hook (StrictMode-safe)
- `use-memory-graph.d.ts` — TypeScript types
- `bench.html` — A/B benchmark page (Spring / FA2 / LinLog / MT)
- `bench-worker.js` — benchmark worker
- `bench-runner.mjs` — CI benchmark runner
- `results.json` — raw benchmark results

### Benchmark results — `benchmark/results.md`
- v9 benchmark write-up (CI run #24, 4 vCPU, 36 isolated + 4 fallback runs)

### Related items (v39) — `data/RelatedItems.kt` + `screens/RelatedSection.kt`
- **Ek hi jagah** relationship: artifact aur memory related hain jab unke tags intersect karein
- Memory ka `category` bhi ek key hai (sirf category wali memory bhi relate karti hai)
- Case-insensitive, trimmed, blank tag wildcard nahi
- Dono directions ek hi function se — `memoriesFor()` / `artifactsFor()` — isliye drift nahi ho sakta
- `RelatedSection` ek hi renderer dono screens ke liye, explicit empty state ke saath
- Tap karne par doosre tab ka wahi detail khulta hai (Space shell hand-off)

### Space route (v39) — `nav/SpaceRoutes.kt` + `nav/SpaceRoute.kt`
- `SPACE_ROUTE = "space"` — `artifacts` route se alag, taaki purana behaviour na badle
- `SpaceDestination` existing `SpaceTabShell` render karta hai (duplicate nahi)
- `nav/NAV_HOST_PATCH.md` — real nav host ke liye exact 3 edits (host is kit me nahi hai)

### Persistent session (v39) — `data/AccountSessionStore.kt` + `data/EncryptedKeyValueStore.kt`
- `PersistentAccountSessionStore` — ek JSON blob, ek atomic write
- `KeyValueStore` seam: Android par `EncryptedSharedPreferences`, test me map
- Corrupt/missing blob = signed out, crash nahi
- `restoreSession()` app start par token set karta hai
- `AccountSessionStoreProvider.install(context)` — `Application.onCreate` se

### Token refresh (v39) — `data/TokenRefresher.kt`
- `AccountApi.refresh()` — `POST /api/account/refresh`
- **Single-flight**: `AtomicBoolean` gate, ek hi refresh, baaki wait karte hain
- Refresh fail = session clear + `onSignedOut()`, infinite loop nahi
- Bounded wait (10s), stuck refresh caller ko hang nahi karta

### Profile sign-in form (v39) — `screens/ProfileScreen.kt` + `screens/SignInValidation.kt`
- Email + password fields, Sign in button
- Teen states: submitting (disabled + spinner), error (backend ka message, form bhara), success (email + Sign out)
- `validateSignIn()` pure function — blank field network tak nahi jaata
- Token `AccountApi` set karta hai, screen nahi

### Graph WebView binding (v39) — `screens/GraphBridge.kt` + `screens/MemoryGraphWebView.kt`
- `MemoryGraphView` ka Ready branch ab asli engine chalata hai, summary nahi
- `GraphBridgePayload` — pure: payload JSON, tap parsing, error parsing, `jsString`
- Page `graph-engine/graph-main.js` load karta hai (engine dobara nahi likha)
- Node tap: engine ka apna `nodeAt()` hit-test reuse (naya `graph-main.js` accessor)
- Engine load fail = error + Retry, blank canvas nahi

---

## 2. Kya baaki hai (what's remaining)

- **Real device testing** — saara verification headless/CI tha, asli phone par nahi.
- **Compose UI tests** — `DuaGenAINavHostTest.kt` (81 tests) Robolectric/Compose maangta hai;
  sandbox me Android SDK nahi, isliye wo nahi chale. Pure-JVM tests (75) chale.
- **Nav host patch apply karna** — `nav/NAV_HOST_PATCH.md` ke 3 edits real host par
  lagane hain; host is kit me nahi hai, isliye dock→shell navigation end-to-end verify nahi hua.
- **`androidx.security:security-crypto` dependency** — `EncryptedKeyValueStore.kt` ke liye
  app module me add karni hogi (README section 3 me likha hai).
- **Live backend sign-in (200)** — server owner-locked hai, owner ka password nahi;
  sirf 401/403/400 shapes live verify hue.
- **Graph engine on-device** — WebView me engine chalna device par verify nahi hua.

---

## 3. Kaise chalana hai (how to run)

### Kotlin screens / tests
Ye files `ai.duagenai.design` package ke liye hain. Apne Android project me daalo:

```
app/src/main/java/ai/duagenai/design/screens/   <- screens/*.kt, data/*.kt, util/*.kt
app/src/main/java/ai/duagenai/design/cube/      <- CubePickerScreen.kt
app/src/test/java/ai/duagenai/design/nav/       <- tests/DuaGenAINavHostTest.kt
```

Tests chalane ke liye (Compose UI test + Robolectric deps chahiye):

```bash
./gradlew test
```

### Graph engine (browser)
`graph-engine/` ko ek static server se serve karo (worker + module fetch ke liye
`file://` se nahi chalega):

```bash
cd graph-engine
python3 -m http.server 8080
# phir kholo: http://localhost:8080/bench.html
```

Benchmark CI me chalane ke liye:

```bash
node bench-runner.mjs
```

### React hook
`use-memory-graph.js` ko apne React app me import karo:

```js
import { useMemoryGraph } from './use-memory-graph.js';

const { containerRef, status, api } = useMemoryGraph({ nodes, edges, engine: 'fa2' });
```

Types `use-memory-graph.d.ts` me hain. `tsc --noEmit --strict` se verify kiya gaya.

---

## 4. Verification (jo actually chala)

- Graph engine: headless Chromium, 22/22 probes pass, 0 console errors
- Benchmark: CI run #24, 10/10 steps green, 36 isolated + 4 fallback runs
- Types: `tsc --noEmit --strict` → 0 errors
- **Data layer + AccountApi compile**: `kotlinc data/*.kt` → 0 errors
- **`AccountApiTest`**: **OK (18 tests)** — 0 failures
- **`SpaceShellAndGraphTest`**: **OK (16 tests)** — 0 failures (pure JVM)
  - SpaceTab set + labels
  - per-tab empty predicate (Artifacts + Memory, Loading/Error not empty)
  - memory→graph: empty, one node per memory, shared-category edges, n-1 path not clique, separate categories, isolated node, degree→radius, 20dp cap, determinism, every edge endpoint is a real node
  - graph view state machine (4 distinct states, error message)
- **`RemoteDataSourcesTest` + `AccountApiTest`**: **OK (40 tests)** — regression clean

**Kya verify nahi kiya:**
- **Compose UI render / tab tap** — Compose compile nahi hua (Android SDK nahi hai). `SpaceTabShell`, `MemoryGraphView`, `MemoryViewToggle` ka rendering, segmented control ka actual switch, aur node tap se detail khulna **on-device/instrumented test ke bina verify nahi hua**.
- **WebView/canvas me engine chalna** — `MemoryGraphView` ka Ready branch summary render karta hai; asli engine binding nahi chala.
- **Bade graph par smoothness** — koi device measurement nahi.
- **Live backend probe** (real host, `curl`):
  - `POST /api/account/email-login` **with** `x-dua-native: 1` → **403** `"Only the configured personal account can use this Dua server."` (reached the owner lock)
  - same call **without** the header → **400** `"Email authentication is only available from the Android app."` (proves the header is required)
  - `GET /api/artifacts` → **401** `"Sign in from Profile to use Artifacts."` (route exists, wants a token)
  - `GET /api/account/session` → **200** `{"configured":true,"user":null}`

**Kya verify nahi kiya:**
- **Successful sign-in** — server owner-locked hai (`DUA_ALLOWED_EMAIL`), aur owner ka
  password mere paas nahi. Isliye 200 + real token wala path **live verify nahi hua**;
  wo path fake transport se test kiya gaya (18 tests).
- **Screens / sign-in UI** — Compose compile nahi hua (Android SDK nahi hai).
- **`DuaGenAINavHostTest.kt` (81 tests)** — Robolectric/Compose, Android runtime chahiye.
- **Asli Android device.**

---

## 5. v40 — graph engine verified in a real browser (WebView path)

v39 wired the WebView but never ran it. v40 runs the **real** page in a real
Chromium and fixes the two bugs that only a real run exposes.

### What was wrong (both invisible from Kotlin)

1. **Taps were silently lost.** The page's click handler called the engine's
   synchronous `nodeAt()`. That reads `positions`, which only exists on the main
   thread — once the canvas is transferred to the offscreen worker (the
   production path), it returns `-1` for every point. The engine already had the
   async `hitTest()` for exactly this; v40 exposes it as `nodeAtAsync()` and the
   page prefers it, falling back to the sync one for main-thread mode.
2. **The graph was drawn off-screen.** The engine starts at `k=1` around the
   origin and nothing ever called `fit()`, so a layout that settles away from
   the origin is invisible — a blank canvas with a running engine. v40 fits the
   graph, but only once the layout has settled: `alpha` (the simulation's
   temperature) plateaus rather than reaching zero, so "settled" is alpha no
   longer *changing*. Fitting on a fixed timer fits a shape that no longer
   exists a moment later, and the graph drifts off-centre.

### How it was verified

`verification/verify-graph.js` serves the page over HTTP, runs the real
`graph-engine/`, and drives it with real mouse clicks. `verification/Harness.kt`
generates the page and payload from the **actual Kotlin** (`GraphBridgePayload`),
so the browser run is not a hand-copy.

| Check | Result |
|---|---|
| Engine factory present, `onEngineReady` fires | pass |
| Nodes + edges actually painted (screenshot) | **6 nodes, 3 edges** — matches the payload |
| Graph centred after fit | centre (420,721) vs canvas (420,720) |
| Graph fills the canvas | 84% × 45% |
| **Real click → `onNodeTap` with a memory id** | pass — `mem_notes`, a real id |
| Missing engine → `onEngineError` (Error + Retry) | pass — `"graph-main.js failed to load"` |
| Empty graph loads without error | pass |
| **11/11 browser checks** | pass |
| **96/96 pure-JVM tests** (incl. new `GraphPageTest`) | pass |

Evidence: `verification/browser-report.json`, `verification/graph-drawn.png`.

### Still not verified

- **A real Android device / emulator.** The sandbox has no Android SDK, no
  `adb`, no emulator, and no KVM. The run above is a real Chromium executing the
  real page and the real engine — the closest faithful stand-in — but it is not
  an Android WebView, so `addJavascriptInterface`, `loadDataWithBaseURL` and the
  `file:///android_asset/` origin are **not** exercised.
- **Compose UI** (`MemoryGraphView`, `SpaceTabShell`, `ProfileScreen`) — still
  not compiled; no Android SDK.
- **`DuaGenAINavHostTest.kt` (81 tests)** — Robolectric/Compose, needs Android.


---

## v41 — Frame smoothness at 100–500 nodes

Measured the shipped engine on the production OffscreenCanvas path, at 100 / 250 /
500 nodes, in headless Chromium. Full report: **`benchmark/frames-results.md`**.

| Nodes | Avg frame | Avg tick | Avg draw | Jank | Settle |
|------:|----------:|---------:|---------:|-----:|-------:|
| 100 | 16.69 ms | 0.12 ms | 0.47 ms | 0% | 3341 ms |
| 250 | 17.48 ms | 0.65 ms | 0.70 ms | 0% | 3519 ms |
| 500 | 18.38 ms | 1.74 ms | 0.88 ms | 0.5% | 3819 ms |

Real-page path (`page.html` + `graph-main.js`): rAF avg 16.7 ms, 0 frames over
50 ms, hit-test 7.8 ms (100 nodes) → 10.6 ms (250 nodes).

**Bottleneck: the layout tick** (×14.5 from 100→500 nodes). All costs stay well
under the 16.67 ms budget, so **no engine code was changed**.

**Not an Android device** — headless Chromium on a 48-core server. See
`benchmark/frames-results.md` → *Not measured*.

## v42 — Scaling curve extended to 1000 and 2000 nodes

Same benchmark setup as v41, run at **100 / 250 / 500 / 1000 / 2000** nodes in one
run on one host (EPYC 9354P, 64 cores). All five sizes reached `settled`, 0 console
errors, no timeouts. Full report: **`benchmark/frames-results.md`**.

| Nodes | Edges | Avg tick | Avg draw | Work (tick+draw) | Jank | Settle |
|------:|------:|---------:|---------:|-----------------:|-----:|-------:|
| 100 | 125 | 0.16 ms | 0.64 ms | 0.80 ms | 0% | 3380 ms |
| 250 | 318 | 0.97 ms | 0.84 ms | 1.81 ms | 0% | 3631 ms |
| 500 | 652 | 2.20 ms | 0.93 ms | 3.13 ms | 0% | 3998 ms |
| 1000 | 1329 | 2.99 ms | 0.78 ms | 3.77 ms | 0.3% | 7201 ms |
| 2000 | 2597 | 4.75 ms | 1.11 ms | 5.86 ms | 0.4% | 11993 ms |

Real-page path (`page.html` + `graph-main.js`) stays **flat at 60 fps**: rAF p95
16.8 ms at every size, hit-test 8.0 ms (100) → 13.6 ms (2000).

**Verdict:** the 16.67 ms budget is **not broken** at any measured size — worst work
is 5.86 ms (35% of budget) at 2000 nodes. Tick is the only super-linear cost
(×29.7 for 20× nodes, FA2 repulsion). Extrapolated break point ≈ 6–7k nodes
(not measured). **No engine code changed.**

**Not an Android device** — headless Chromium on a 64-core server. See
`benchmark/frames-results.md` → *Not measured*.

## v43 — Gesture smoothness (pan / pinch) + assumptions audit

Measured frame smoothness **during pan and pinch gestures** on the real page, at
100 / 500 / 2000 nodes, in two thermal states (hot = still settling, paused =
settled). Full report: **`benchmark/frames-results.md`**; audit:
**`benchmark/assumptions-audit.md`**.

| Nodes | Gesture | State | rAF avg | rAF p95 | dropped | avg tick | max tick | ticks run |
|------:|---------|-------|--------:|--------:|--------:|---------:|---------:|----------:|
| 100 | pan | paused | 16.67 ms | 16.8 | 0% | 0 | 0 | 0 |
| 500 | pan | paused | 16.67 ms | 16.7 | 0% | 0 | 0 | 0 |
| 2000 | pan | paused | 16.67 ms | 16.8 | 0% | 0 | 0 | 0 |
| 2000 | pan | hot | 17.83 ms | 16.8 | 4.0% | 7.38 ms | **69.8 ms** | 57 |
| 2000 | pinch | hot | 16.84 ms | 16.7 | 1.0% | 5.11 ms | 42.4 ms | 57 |

**What is expensive during a gesture:** the layout tick — and only while the layout
is still settling. In the normal (paused) case a gesture is pure camera work: tick
is **0**, draw 0.2–0.7 ms, and the main thread is a flat 16.67 ms with **zero**
dropped frames at every size. The one real spike is a **69.8 ms tick at 2000 nodes
while settling**, which is what produces the 4% dropped rate in that window.

**Does the sim keep running during a gesture?** Measured, not assumed: `ticks run`
is 57–91 in every hot window and **exactly 0** in every paused window.

**Is a pan a pan?** Verified: the harness records the camera messages the controller
posts. A 180×140 drag ends with `camera = {x: 180, y: 140}`. The pan also starts on a
point the engine's **own** hit test reports as empty, so it cannot silently become a
node drag.

### Assumptions audit — four v42 claims corrected

The raw numbers were always in the JSON; the v42 *prose* drew the wrong conclusion
from them. Full audit in `benchmark/assumptions-audit.md`.

| # | v42 said | Corrected |
|---|---|---|
| 1 | "Draw nearly flat ×1.7, bounded by the simplified-view rule" | Draw is flat (×1.3) **across the simplified sizes only**; the 100-node number draws edges (`simpleNodes: 200`) and is not comparable. |
| 2 | "Hit-test avg 8.00–13.62 ms" | That is **harness time** (CDP click + 5 ms polling). The hit test itself is **0.05–0.2 ms** (measured in the worker). |
| 3 | "The page path holds 60 fps at every size" | p95 is 16.8 ms everywhere; **average is 57–60 fps** (17.49 ms at 2000 nodes). |
| 4 | "Jank 0%" | Work never exceeds budget, but **38 of 506 frames (7.5%) missed a vsync at 2000 nodes**. Both columns now shown. |
| 5 | "No bottleneck" | True in steady state and in the paused gesture path; **one 69.8 ms tick spike at 2000 nodes while settling**. |

**Not an Android device** — headless Chromium on a 64-core server, and the gestures
are CDP-synthesised touch points, not a real finger. See `benchmark/frames-results.md`
→ *Not measured*.
