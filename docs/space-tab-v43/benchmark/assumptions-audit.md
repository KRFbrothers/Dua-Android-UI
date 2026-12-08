# Assumptions audit — v42 report + v43 gesture numbers

**Audited:** `benchmark/frames-results.md` (v42) and the v43 gesture results.
**Method:** every number in the report was traced back to the JSON it came from
(`results-frames.json`, `results-page.json`, `results-gesture.json`) and to the
code that produced it. Where a claim could not be traced, it is marked **NO
EVIDENCE**.

**Verdict up front:** the raw measurements are sound and reproducible. **Four
claims in the v42 report are wrong or overstated**, and one of them (the draw
comparison) invalidates a conclusion. All four are corrected in
`frames-results.md` in this version. Nothing was hidden — the numbers were
always in the JSON; the *prose* drew the wrong conclusion from them.

---

## A. Findings that changed a conclusion

### A1. "Draw is nearly flat (×1.7) — bounded by the simplified-view rule" — **WRONG COMPARISON**

| | |
|---|---|
| **Claim** | Draw grows only ×1.7 from 100 → 2000 nodes, so drawing is cheap and node-count-independent. |
| **What was assumed** | That the 100-node and 2000-node runs draw the same thing. |
| **Evidence** | `force-worker.js:46-48` — `simpleNodes: 200`, `simpleEdges: 600`. `summary()` sets `simplified: true` when `N > 200`. So **100 nodes draws nodes AND edges; 250/500/1000/2000 draw nodes only, edges skipped** (`draw()`: `if (!s.simplified) { ...edges... }`). |
| **Why it matters** | The ×1.7 "flat draw" is partly *because 2000 nodes draws zero edges*. Comparing 100 (unsimplified) to 2000 (simplified) is apples-to-oranges. The honest statement is: **draw is flat across the simplified sizes (250→2000: 0.84→1.11 ms, ×1.3), and the 100-node number is a different workload.** |
| **Corrected wording** | "Draw stays between 0.8 and 1.1 ms for every size at or above the 200-node simplification threshold. The 100-node figure (0.64 ms) is not comparable — that run still draws edges." |

### A2. "Hit-test avg 8.00–13.62 ms" — **MEASUREMENT ARTEFACT, ~50–100× INFLATED**

| | |
|---|---|
| **Claim** | A tap costs 8–13.6 ms (v42 §2 table). |
| **What was assumed** | That the timed interval is the hit test. |
| **Evidence** | `bench-page.mjs` times `Date.now()` around `page.mouse.click(...)` **plus** `page.waitForFunction(..., { polling: 5 })`. That is a CDP round trip + a 5 ms polling loop + a second CDP round trip. The v43 gesture bench measures the **same hit test inside the worker**: `avgHitMs` = **0.05–0.2 ms** (`results-gesture.json`, `hitCount` 1–4 per gesture). |
| **Why it matters** | 8–13.6 ms is harness overhead, not engine cost. Reporting it as "hit-test cost" overstates the tap path by two orders of magnitude. |
| **Corrected wording** | "The worker-side hit test costs 0.05–0.2 ms. The 8–13.6 ms figure in v42 is the *end-to-end harness* time (CDP click + 5 ms polling + CDP read), not the hit test." |

### A3. "The page path holds 60 fps at every size" — **OVERSTATED**

| | |
|---|---|
| **Claim** | 60 fps at every size. |
| **Evidence** | `results-page.json`: avg rAF is 17.27 / 16.95 / 17.09 / 16.76 / **17.49** ms. 17.49 ms = **57.2 fps**, not 60. p95 is 16.8 ms (that part is true), but max reaches 66.7 ms and there are 2 frames > 50 ms at 2000 nodes. |
| **Corrected wording** | "p95 frame interval is 16.8 ms (a clean vsync) at every size. Average is 16.8–17.5 ms, i.e. 57–60 fps; at 2000 nodes the average is 57 fps with 2 frames over 50 ms." |

### A4. "Jank 0%" in the worker table — **TRUE BUT MISLEADING**

| | |
|---|---|
| **Claim** | Jank 0% at 100–500 nodes. |
| **Evidence** | `results-frames.json`: `dropped` = 0 / 2 / 4 / 14 / **38**. Jank is defined as *work* > 16.67 ms (0%), but **38 frames missed a vsync at 2000 nodes**. Both are in the JSON; the table showed only the flattering one in the headline. |
| **Corrected wording** | Report both columns side by side and say plainly: "work never exceeds budget; 38 of 506 frames (7.5%) still missed a vsync at 2000 nodes, from GC and the Barnes–Hut build, not from steady-state cost." |

---

## B. Claims that are correct but were not labelled as estimates

| Claim | Status | Correct label |
|---|---|---|
| "Break point ≈ 6,000–7,000 nodes" | **EXTRAPOLATION** | Already labelled "extrapolation, not a measurement" in v42 — **correct as written**. |
| "Tick is O(n²) below ~300, Barnes–Hut above" | **FROM THE ENGINE SOURCE**, not measured | `force-worker.js` chooses the algorithm; the benchmark did not measure the crossover. Should read "the engine switches at ~300 nodes (source), and the measured ×29.7 growth is consistent with that." |
| "The handful of >50 ms frames are one-off GC / first-paint spikes" | **INFERRED, NOT MEASURED** | No GC trace was taken. Correct wording: "cause not instrumented; they are isolated, not sustained." |
| "A mid-range phone will be several times slower" | **ASSUMPTION** | No phone was measured. Keep, but as an explicit assumption, not a finding. |
| "0 console errors" | **MEASURED** | True — `consoleErrors: []` in all three JSONs. |

---

## C. Cross-run contamination check (v40/v41/v42 → v43)

| Check | Result |
|---|---|
| Any v41 number copied into v42? | **No.** v42 regenerated all five sizes; `results-frames.json` `generatedAt` = 2026-12-07T10:34:13Z, one run. v42 explicitly warns the hosts differ (9254 vs 9354P). |
| Any v42 number copied into v43 gesture results? | **No.** `results-gesture.json` `generatedAt` = 2026-12-07T10:58:52Z, separate run, separate harness. |
| Are v42 and v43 comparable? | **Only loosely.** Same host (EPYC 9354P, 64 cores), but v42 measures *settling* and v43 measures *gestures*. They are different workloads and are not put in the same table. |
| Is the v43 host the same as v42? | **Yes** — both `AMD EPYC 9354P`, 64 cores. Stated in both reports. |

---

## D. v43 gesture numbers — what is measured vs assumed

| Item | Measured? | Note |
|---|---|---|
| Main-thread rAF interval during gesture | **YES** | `window.__raf` sampler, per-window slice. |
| Worker draw / tick time during gesture | **YES** | Instrumented worker, per-window arrays. |
| Whether the sim ran during the gesture | **YES** | `tickCount` per window (0 = paused, >0 = running). |
| Whether a pan moved the camera | **YES** | Camera messages observed on the wire; `last` = `{x:180, y:140}` for a 180×140 drag. |
| Whether a pinch changed zoom | **YES** | `k` changes (e.g. 0.58 → 2.74). |
| That the touch is a *real finger* | **NO — ASSUMED NOT** | CDP `Input.dispatchTouchEvent` synthesises touch points. No contact patch, no palm rejection, no OS touch prediction, no display-refresh coupling. Stated in the report. |
| That the gesture cadence is 16 ms | **NO — REQUESTED, NOT ACHIEVED** | `waitForTimeout(16)` between moves, but each move is a CDP round trip; actual cadence is slower and variable. The report says "requested", not "achieved". |
| That this is an Android WebView | **NO** | Headless Chromium on a server. Stated. |
| Hit-test cost during gesture | **YES** | 0.05–0.2 ms, worker-side, 3 decimals. |
| Jank % | **REDEFINED** | v43 reports `latePct` (>20 ms) and `droppedPct` (>33.34 ms) instead of a single "jank %", because `>16.67` flags half of perfectly-timed frames. |

---

## E. Things the report says that are simply not verified

- **"Smooth"** — never used as a bare claim in v43; every use is tied to a
  number (p95, dropped count). If it appears anywhere without a number, treat it
  as unverified.
- **"No bottleneck"** — v42 said this. It is defensible for *work per frame*
  (max 5.86 ms of 16.67), but **not** for the 2000-node gesture case, where
  `maxTickMs` reached **69.8 ms** in one window. That is a real spike, and v43
  reports it rather than calling the whole thing bottleneck-free.
- **Android device behaviour** — not measured at any point in v40–v43. Every
  report says so; this audit confirms it is still true.

---

## F. Summary table

| # | Claim | Assumed? | Evidence? | Fixed in v43 report? |
|---|---|---|---|---|
| A1 | Draw flat ×1.7 (100→2000) | Yes — different workloads | Contradicted by `simpleNodes:200` | **Yes** |
| A2 | Hit-test 8–13.6 ms | Yes — harness time | Contradicted by worker 0.05–0.2 ms | **Yes** |
| A3 | 60 fps at every size | Yes — rounded up | avg 17.49 ms = 57 fps | **Yes** |
| A4 | Jank 0% | Yes — one of two columns | 38 dropped frames at 2000 | **Yes** |
| B1 | Break point 6–7k | Labelled extrapolation | — | Already correct |
| B2 | O(n²)→Barnes–Hut at 300 | From source | Not measured | **Yes** (relabelled) |
| B3 | >50 ms frames are GC | Inferred | No GC trace | **Yes** (relabelled) |
| B4 | Phone several× slower | Assumption | No phone | **Yes** (relabelled) |
| C | No cross-run copying | — | Timestamps + separate JSONs | Verified clean |
| D | Gesture numbers | Mixed | See table D | Stated per row |
| E | "No bottleneck" | Overbroad | maxTick 69.8 ms at 2000 | **Yes** |
