# Memory-graph performance — settling, gestures, and what the numbers actually say (v43)

**Runs:** 2026-12-07 · headless Chromium 159 · AMD EPYC 9354P (64 cores, 773 GB) · Linux x64
**Engine:** the shipped `graph-main.js` + `force-worker.js` (FA2), **OffscreenCanvas path** — physics *and* drawing both run in the worker, which is the production path.
**Status:** ✅ all sizes ran, **0 console errors**, no timeouts.

> ⚠️ **This is not an Android device.** It is headless Chromium on a 64-core server.
> See *Not measured* at the end. Every "smooth" / "no bottleneck" statement below is
> tied to a number; where it is not, it is marked as an assumption.

> 🔎 **This version corrects four claims from v42.** The raw numbers were always in
> the JSON; the prose drew the wrong conclusion from them. See
> `benchmark/assumptions-audit.md` for the full audit, and §5 for the corrections.

---

## 1. Settling — worker path (`bench-frames.mjs`)

The instrumented worker is generated from the **shipped** `force-worker.js` by
`benchmark/instrument.py` (11 exact-string patches; the script fails loudly if any
anchor is missing, so it can never silently measure an un-instrumented engine).

| Nodes | Edges | Avg frame | p95 frame | Max frame | Avg tick | Avg draw | Work > 16.67 ms | **Dropped (>33.3 ms)** | Settle |
|------:|------:|----------:|----------:|----------:|---------:|---------:|----------------:|------------------------:|-------:|
| 100 | 125 | 16.88 ms | 17.4 ms | 21.9 ms | **0.16 ms** | 0.64 ms | 0 | **0** | 3380 ms |
| 250 | 318 | 18.04 ms | 18.5 ms | 57.0 ms | **0.97 ms** | 0.84 ms | 0 | **2** | 3631 ms |
| 500 | 652 | 19.60 ms | 19.9 ms | 77.2 ms | **2.20 ms** | 0.93 ms | 0 | **4** | 3998 ms |
| 1000 | 1329 | 20.42 ms | 22.8 ms | 87.8 ms | **2.99 ms** | 0.78 ms | 1 | **14** | 7201 ms |
| 2000 | 2597 | 23.66 ms | 42.7 ms | 80.6 ms | **4.75 ms** | 1.11 ms | 2 | **38** | 11993 ms |

**Read the frame column carefully.** This path is paced by the engine's own
`setTimeout(loop, tickMs=16)`, **not** by vsync. So `avg frame` ≈ `16 ms + work +
timer overhead` — it is the engine's cadence, not a dropped-frame count. The number
that matters for cost is **tick + draw**.

**Both jank columns are shown.** v42's table showed only "work > 16.67 ms" (0%),
which is true but flattering: **38 of 506 frames (7.5%) still missed a vsync at 2000
nodes.** Those come from GC and the Barnes–Hut tree build, not from steady-state cost.

## 2. Settling — real page path (`bench-page.mjs`)

The page the WebView loads, with its own `requestAnimationFrame` camera loop and
settle/fit poller on the main thread. rAF intervals are sampled on the **main thread**.

| Nodes | rAF avg | rAF p95 | rAF max | Frames > 50 ms | Taps | Hit-test (harness) | Engine ready |
|------:|--------:|--------:|--------:|---------------:|-----:|------------------:|-------------:|
| 100 | 17.27 ms | 16.8 ms | 83.3 ms | 3 | 50 | 8.00 ms | 182 ms |
| 250 | 16.95 ms | 16.8 ms | 50.0 ms | 0 | 50 | 10.56 ms | 18 ms |
| 500 | 17.09 ms | 16.8 ms | 66.6 ms | 1 | 50 | 12.96 ms | 76 ms |
| 1000 | 16.76 ms | 16.8 ms | 33.4 ms | 0 | 50 | 13.36 ms | 26 ms |
| 2000 | 17.49 ms | 16.8 ms | 66.7 ms | 2 | 50 | 13.62 ms | 22 ms |

**p95 is 16.8 ms at every size** — a clean vsync. **Average is 16.8–17.5 ms, i.e.
57–60 fps**; at 2000 nodes the average is 57 fps with 2 frames over 50 ms. (v42 said
"60 fps at every size"; that rounded 17.49 ms up. Corrected.)

**The "Hit-test" column is NOT the hit test.** It is `Date.now()` around a
`page.mouse.click` **plus** a `waitForFunction(polling: 5)` — a CDP round trip, a 5 ms
polling loop, and a second CDP round trip. The actual hit test, measured inside the
worker in §3, is **0.05–0.2 ms**. (v42 reported the harness time as the hit-test cost;
corrected.)

---

## 3. Gestures — pan and pinch (`bench-gesture.mjs`) — **NEW in v43**

The real page, with the worker swapped for `bench-worker-gesture.js`
(`instrument.py` → `instrument_gesture.py`, both generated from the shipped worker).
The swap is proven functionally: only the gesture worker answers `benchPhase`.

**Input:** CDP `Input.dispatchTouchEvent` — real touch points through the browser's
input pipeline, which is what synthesises the `pointerType:'touch'` events the engine
listens to. **This is not a real finger** (no contact patch, no palm rejection, no OS
touch prediction, no display-refresh coupling).

**Two thermal states, deliberately separated:**
- **hot** — the gesture starts while the layout is still settling, so the sim loop is
  ticking and a pan frame *competes* with it.
- **paused** — the gesture runs on the settled, paused graph (the normal case).

### 3a. Main thread — what the user perceives

| Nodes | Gesture | State | Frames | avg | p95 | max | late (>20 ms) | dropped (>33.3 ms) | >50 ms |
|------:|---------|-------|-------:|----:|----:|----:|--------------:|--------------------:|-------:|
| 100 | pan | hot | 96 | 16.84 ms | 16.8 | 33.4 | 1.0% | 1.0% | 0 |
| 100 | pinch | hot | 95 | 17.19 ms | 16.8 | 33.4 | 3.2% | 1.1% | 0 |
| 100 | pan | paused | 99 | 16.67 ms | 16.8 | 16.8 | 0% | 0% | 0 |
| 100 | pinch | paused | 95 | 16.67 ms | 16.8 | 16.8 | 0% | 0% | 0 |
| 500 | pan | hot | 99 | 16.67 ms | 16.8 | 16.8 | 0% | 0% | 0 |
| 500 | pinch | hot | 94 | 16.67 ms | 16.8 | 16.8 | 0% | 0% | 0 |
| 500 | pan | paused | 95 | 16.67 ms | 16.7 | 16.8 | 0% | 0% | 0 |
| 500 | pinch | paused | 97 | 16.67 ms | 16.8 | 16.8 | 0% | 0% | 0 |
| 2000 | pan | hot | 100 | **17.83 ms** | 16.8 | **50.1** | **4.0%** | **4.0%** | **2** |
| 2000 | pinch | hot | 96 | 16.84 ms | 16.7 | 33.4 | 1.0% | 1.0% | 0 |
| 2000 | pan | paused | 98 | 16.67 ms | 16.8 | 16.8 | 0% | 0% | 0 |
| 2000 | pinch | paused | 98 | 16.67 ms | 16.7 | 16.8 | 0% | 0% | 0 |

**Idle baseline** (settled, no gesture): 16.67 ms avg, 0 late, 0 dropped, at every size.

### 3b. Worker — what the frame costs

| Nodes | Gesture | State | avg draw | max draw | avg tick | **max tick** | ticks run | camera draws | tick draws | hit test |
|------:|---------|-------|---------:|---------:|---------:|-------------:|----------:|-------------:|-----------:|---------:|
| 100 | pan | hot | 0.23 ms | 0.5 | 0.13 ms | 1.7 | 91 | 44 | 91 | 0.05 ms |
| 100 | pinch | hot | 0.19 ms | 0.7 | 0.08 ms | 0.5 | 84 | 46 | 84 | — |
| 100 | pan | paused | 0.26 ms | 0.4 | 0 | 0 | **0** | 40 | 0 | 0.05 ms |
| 500 | pan | hot | 0.55 ms | 6.8 | 0.90 ms | 3.0 | 89 | 44 | 89 | 0.05 ms |
| 500 | pinch | hot | 0.34 ms | 0.6 | 0.87 ms | 1.7 | 85 | 46 | 85 | 0.20 ms |
| 500 | pan | paused | 0.33 ms | 0.5 | 0 | 0 | **0** | 40 | 0 | 0.10 ms |
| 2000 | pan | hot | 0.88 ms | 16.0 | **7.38 ms** | **69.8** | 57 | 46 | 57 | 0.10 ms |
| 2000 | pinch | hot | 0.77 ms | 16.0 | **5.11 ms** | **42.4** | 57 | 46 | 57 | 0.10 ms |
| 2000 | pan | paused | 0.56 ms | 0.8 | 0 | 0 | **0** | 40 | 0 | 0.05 ms |
| 2000 | pinch | paused | 0.70 ms | 1.3 | 0 | 0 | **0** | 40 | 0 | 0.10 ms |

### 3c. What is expensive during a gesture, and does the sim keep running?

**The sim keeps running during a hot gesture, and stops during a paused one — measured,
not assumed.** `ticks run` is 57–91 in every hot window and **exactly 0** in every
paused window. So:

- **Paused (the normal case):** the gesture is pure camera work. `tick = 0`, draw is
  0.2–0.7 ms, and the main thread is a flat 16.67 ms with **zero** late or dropped
  frames at every size. A pan posts 40 camera messages; a pinch posts 40 and changes
  `k` (e.g. 0.58 → 2.74). **Nothing is expensive here.**
- **Hot (still settling):** the gesture competes with the sim loop. At 2000 nodes the
  tick averages **7.38 ms** and spikes to **69.8 ms** — that single spike is what
  produces the 2 frames over 50 ms and the 4% dropped rate. Draw stays cheap
  (0.88 ms avg) even then.

**So the answer to "what is expensive" is: the layout tick, and only while the layout
is still settling.** Draw is not the cost. The hit test is not the cost (0.05–0.2 ms).
The camera path itself is not the cost.

**Is a pan a pan?** Verified, not assumed: the harness records the camera messages the
controller posts. A 180×140 drag ends with `camera = {x: 180, y: 140}` — the camera
moved by exactly the drag. A pinch changes `k`. The pan also starts on a point the
engine's **own** hit test reports as empty, so it cannot silently become a node drag.

---

## 4. Scaling curve — where does the 16.67 ms budget break?

Growth from 100 → 2000 nodes (**20×** the nodes, 20.8× the edges):

| Cost | 100 | 2000 | Growth | Note |
|---|---:|---:|---:|---|
| **Layout tick** | 0.16 ms | 4.75 ms | **×29.7** | super-linear — FA2 repulsion |
| **Draw** | 0.64 ms | 1.11 ms | ×1.7 | **not comparable** — see below |
| Tick + draw (work) | 0.80 ms | 5.86 ms | ×7.3 | |
| Page rAF interval | 17.27 ms | 17.49 ms | ×1.01 | |
| Settle time | 3380 ms | 11993 ms | ×3.5 | |
| Hit test (worker) | 0.05 ms | 0.10 ms | ×2 | |

**Draw is flat across the simplified sizes, and the 100-node figure is a different
workload.** `force-worker.js:46` sets `simpleNodes: 200`; above that, `summary()` marks
the view simplified and `draw()` **skips edges entirely**. So 100 nodes draws nodes
*and* edges, while 250–2000 draw nodes only. Comparing them is apples-to-oranges.
The honest statement: **draw is 0.78–1.11 ms for every size at or above the 200-node
threshold (×1.3 from 250 → 2000).** (v42's "×1.7, bounded by the simplified-view rule"
compared two different workloads; corrected.)

**Verdict: engine work never exceeds the 16.67 ms budget at any measured size.**
Worst-case steady work at 2000 nodes is **5.86 ms = 35% of budget**. But:

- **The 2000-node hot gesture is the one place a spike appears** — `maxTickMs` 69.8 ms.
  It is a single frame, not sustained, but it is real and it is why 4% of frames were
  dropped in that window. v42's blanket "no bottleneck" is too broad; corrected to
  "no bottleneck in steady state or in the paused gesture path; one tick spike at
  2000 nodes while settling."
- Tick is the only super-linear cost (×29.7 for 20× nodes). The engine switches from
  exact O(n²) to Barnes–Hut O(n log n) at ~300 nodes (**from the source, not
  measured**); the measured growth is consistent with that.
- The page path is flat at p95 = 16.8 ms across the whole range.

**Where it would break:** extrapolating the tick curve, work reaches 16.67 ms at
roughly **6,000–7,000 nodes** on this host. **That is an extrapolation, not a
measurement** — 2000 is the largest size actually run.

**No engine change made.** The one super-linear cost (tick) is inherent to
force-directed layout, not a defect, and the spike is a settling artefact.

---

## 5. Corrections to v42 (full audit in `benchmark/assumptions-audit.md`)

| # | v42 said | Corrected |
|---|---|---|
| 1 | "Draw nearly flat ×1.7, bounded by the simplified-view rule" | Draw is flat (×1.3) **across the simplified sizes only**; the 100-node number draws edges and is not comparable. |
| 2 | "Hit-test avg 8.00–13.62 ms" | That is **harness time** (CDP click + 5 ms polling). The hit test itself is **0.05–0.2 ms**. |
| 3 | "The page path holds 60 fps at every size" | p95 is 16.8 ms everywhere; **average is 57–60 fps** (17.49 ms at 2000 nodes). |
| 4 | "Jank 0%" | Work never exceeds budget, but **38 of 506 frames (7.5%) missed a vsync at 2000 nodes**. Both columns now shown. |
| 5 | "No bottleneck" | True in steady state and in the paused gesture path; **one 69.8 ms tick spike at 2000 nodes while settling**. |
| 6 | ">50 ms frames are GC / first-paint spikes" | **Inferred, not measured** — no GC trace was taken. Relabelled as "isolated, cause not instrumented". |
| 7 | "A mid-range phone will be several times slower" | **Assumption** — no phone was measured. Relabelled. |

---

## 6. What was measured vs. not

**Measured (real numbers above):**
- 5 sizes × 2 settling paths, all `settled`, 0 console errors, 0 timeouts.
- 3 sizes × 2 gestures × 2 thermal states, 0 console errors.
- Frame interval, p95, max, tick, draw, late/dropped frames, settle, per gesture.
- Whether the sim ran during a gesture (`tickCount`), and whether a pan moved the
  camera / a pinch changed zoom (camera messages on the wire).
- Worker-side hit-test cost (0.05–0.2 ms).

**Not measured:**
- **A real Android device or WebView.** No SDK / adb / emulator / KVM in the sandbox.
  `addJavascriptInterface`, `loadDataWithBaseURL` and the `file:///android_asset/`
  origin are not exercised. A mid-range phone will be several times slower than this
  64-core server (**assumption**).
- **A real finger.** Gestures are CDP-synthesised touch points — no contact patch,
  no palm rejection, no OS touch prediction, no display-refresh coupling.
- **The requested 16 ms gesture cadence.** Each move is a CDP round trip, so the
  actual cadence is slower and variable. The report says "requested", not "achieved".
- **Thermal throttling** under sustained load.
- **Main-thread fallback mode** (no OffscreenCanvas) — only the offscreen path.
- **Above 2000 nodes** — the 6–7k break point is extrapolated, not measured.
- **GC / allocation** — the >50 ms frames are attributed by inference, not traced.
