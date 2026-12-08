# Graph performance benchmark (v43)

Measures how the **shipped** graph engine behaves at 100–2000 nodes, on the
production OffscreenCanvas path — settling, and now **pan / pinch gestures**.
Full write-up and numbers: **`frames-results.md`**.
Assumption audit: **`assumptions-audit.md`**.

## Files

| File | What it is |
|---|---|
| `instrument.py` | Generates `graph-engine/bench-worker-instrumented.js` from the **shipped** `force-worker.js` via 11 exact-string patches. Fails loudly if any anchor is missing, so it can never silently measure an un-instrumented engine. |
| `instrument_gesture.py` | Chains on top of the above to generate `graph-engine/bench-worker-gesture.js`, adding per-gesture-window accounting (`benchPhase`). Also fails loudly on a missing anchor. |
| `frames-results.md` | The report: settling + gesture tables, scaling, bottleneck verdict, corrections to v42, what was not measured. |
| `assumptions-audit.md` | Every claim traced to its evidence; the four v42 claims that were wrong and how they were fixed. |
| `../graph-engine/bench-frames.html` | Page that attaches an OffscreenCanvas to the instrumented worker. |
| `../graph-engine/bench-frames.mjs` | Runner for the worker (settling) path → `results-frames.json`. |
| `../graph-engine/bench-page.mjs` | Runner for the **real page** path (`page.html` + `graph-main.js`) → `results-page.json`. |
| `../graph-engine/bench-gesture.mjs` | Runner for **pan / pinch** via CDP touch input → `results-gesture.json`. |

## Run

```bash
cd graph-engine
python3 ../benchmark/instrument.py
python3 ../benchmark/instrument_gesture.py
cp bench-worker-gesture.js ../verification/site/graph-engine/   # the page serves it from there
NODE_PATH=/workspace/node_modules node bench-frames.mjs --sizes 100,250,500,1000,2000 --budget 40000
NODE_PATH=/workspace/node_modules node bench-page.mjs   --sizes 100,250,500,1000,2000
NODE_PATH=/workspace/node_modules node bench-gesture.mjs --sizes 100,500,2000 --moves 40
```

## Headline — settling (worker path)

| Nodes | Edges | Avg tick | Avg draw | Work | Work > 16.67 ms | Dropped (>33.3 ms) | Settle |
|------:|------:|---------:|---------:|-----:|----------------:|-------------------:|-------:|
| 100 | 125 | 0.16 ms | 0.64 ms | 0.80 ms | 0 | 0 | 3380 ms |
| 250 | 318 | 0.97 ms | 0.84 ms | 1.81 ms | 0 | 2 | 3631 ms |
| 500 | 652 | 2.20 ms | 0.93 ms | 3.13 ms | 0 | 4 | 3998 ms |
| 1000 | 1329 | 2.99 ms | 0.78 ms | 3.77 ms | 1 | 14 | 7201 ms |
| 2000 | 2597 | 4.75 ms | 1.11 ms | 5.86 ms | 2 | 38 | 11993 ms |

## Headline — gestures (real page, CDP touch)

| Nodes | Gesture | State | rAF avg | rAF p95 | dropped | avg tick | max tick | ticks run |
|------:|---------|-------|--------:|--------:|--------:|---------:|---------:|----------:|
| 100 | pan | paused | 16.67 ms | 16.8 | 0% | 0 | 0 | 0 |
| 500 | pan | paused | 16.67 ms | 16.7 | 0% | 0 | 0 | 0 |
| 2000 | pan | paused | 16.67 ms | 16.8 | 0% | 0 | 0 | 0 |
| 2000 | pan | hot | 17.83 ms | 16.8 | 4.0% | 7.38 ms | **69.8 ms** | 57 |
| 2000 | pinch | hot | 16.84 ms | 16.7 | 1.0% | 5.11 ms | 42.4 ms | 57 |

**Bottleneck: the layout tick** (×29.7 from 100→2000 nodes, FA2 repulsion), and only
while the layout is still settling. In the normal (paused) case a gesture is pure
camera work — tick 0, draw 0.2–0.7 ms, zero dropped frames at every size. The one
real spike is a 69.8 ms tick at 2000 nodes while settling. **No engine code changed.**

**Not an Android device** — headless Chromium on a 64-core server, and the gestures
are CDP-synthesised touch points, not a real finger. See `frames-results.md` →
*Not measured*.
