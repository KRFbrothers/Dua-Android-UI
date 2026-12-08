#!/usr/bin/env python3
"""
instrument.py — build bench-worker-instrumented.js from the SHIPPED force-worker.js.

Why a patch script and not a hand-written copy: the benchmark must measure the
engine that actually ships. A copy would drift. This script applies a fixed set
of exact-string patches to force-worker.js and FAILS LOUDLY if any anchor is
missing, so a future edit to the engine cannot silently produce an
un-instrumented (or wrongly instrumented) benchmark.

What it adds (all inside the worker, so it measures the production offscreen
path where physics AND drawing both run off the main thread):

  __tickMs[]   time spent in stepOnce()      (layout tick)
  __drawMs[]   time spent in draw()          (canvas draw)
  __frameMs[]  wall-clock gap between frames (tick + draw + the 16ms timer)
  __longFrames frames whose WORK exceeded one 60fps budget (16.67ms) -> jank
  __dropped    frames whose INTERVAL exceeded 33.3ms (a missed vsync)

The numbers are posted on the existing throttled 'progress' message (~4/s) as
`perf`, so no new message type and no per-frame traffic is introduced.
"""
import sys, os, re

SRC = os.path.join(os.path.dirname(__file__), '..', 'graph-engine', 'force-worker.js')
DST = os.path.join(os.path.dirname(__file__), '..', 'graph-engine', 'bench-worker-instrumented.js')

src = open(SRC, encoding='utf-8').read()
orig_len = len(src)
applied = []


def patch(name, old, new, count=1):
    global src
    n = src.count(old)
    if n != count:
        sys.exit(f'ANCHOR FAIL [{name}]: expected {count} occurrence(s), found {n}\n'
                 f'  anchor: {old[:120]!r}')
    src = src.replace(old, new, count)
    applied.append(name)


# ---- 1. state ------------------------------------------------------------
patch('state',
      "  var drawCount = 0;\n",
      "  var drawCount = 0;\n"
      "  /* ---- BENCH INSTRUMENTATION (added by benchmark/instrument.py) ---- */\n"
      "  var __tickMs = [], __drawMs = [], __frameMs = [];\n"
      "  var __longFrames = 0, __dropped = 0, __frameCount = 0, __lastFrameAt = 0;\n"
      "  var __settleStart = 0, __settleMs = null;\n")

# ---- 2. wrap stepOnce ----------------------------------------------------
patch('stepOnce-rename',
      "  function stepOnce() {\n",
      "  function stepOnceRaw() {\n")

patch('stepOnce-wrapper',
      "  /* ==========================================================\n"
      "     6. SIMPLIFIED-VIEW RULE\n",
      "  function stepOnce() {\n"
      "    var __t = performance.now();\n"
      "    var __r = stepOnceRaw();\n"
      "    __tickMs.push(performance.now() - __t);\n"
      "    return __r;\n"
      "  }\n"
      "\n"
      "  /* ==========================================================\n"
      "     6. SIMPLIFIED-VIEW RULE\n")

# ---- 3. wrap draw --------------------------------------------------------
patch('draw-rename',
      "  function draw() {\n    if (!hasCanvas) return;\n",
      "  function drawRaw() {\n    if (!hasCanvas) return;\n")

patch('draw-wrapper',
      "  function kick(a) {\n",
      "  function draw() {\n"
      "    if (!hasCanvas) return;\n"
      "    var __t = performance.now();\n"
      "    drawRaw();\n"
      "    __drawMs.push(performance.now() - __t);\n"
      "  }\n"
      "\n"
      "  function kick(a) {\n")

# ---- 4. frame accounting in afterStep ------------------------------------
patch('afterStep-frame',
      "  function afterStep(r) {\n    if (!running || paused) return;\n    var s = summary();\n",
      "  function afterStep(r) {\n"
      "    if (!running || paused) return;\n"
      "    /* ---- BENCH: frame accounting ---- */\n"
      "    var __now = performance.now();\n"
      "    if (__lastFrameAt) {\n"
      "      var __gap = __now - __lastFrameAt;\n"
      "      __frameMs.push(__gap);\n"
      "      if (__gap > 33.34) __dropped++;\n"
      "    }\n"
      "    __lastFrameAt = __now;\n"
      "    __frameCount++;\n"
      "    var s = summary();\n")

# ---- 5. jank counter: work per frame ------------------------------------
patch('afterStep-jank',
      "      draw();\n      tickTotal++;\n",
      "      var __w0 = performance.now();\n"
      "      draw();\n"
      "      tickTotal++;\n"
      "      if (performance.now() - __w0 > 16.67) __longFrames++;\n")

# ---- 6. settle timing ---------------------------------------------------
patch('kick-settle',
      "  function kick(a) {\n    paused = false;\n",
      "  function kick(a) {\n"
      "    __settleStart = performance.now(); __settleMs = null;\n"
      "    paused = false;\n")

patch('end-settle',
      "      if (r.done) {\n        running = false;\n        global.postMessage({ type: 'end', alpha: 0, nodeCount: s.nodeCount,\n"
      "                             edgeCount: s.edgeCount, avgDegree: s.avgDegree,\n"
      "                             simplified: s.simplified, reasons: s.reasons,\n"
      "                             drawCount: drawCount });\n",
      "      if (r.done) {\n"
      "        running = false;\n"
      "        if (__settleMs == null && __settleStart) __settleMs = performance.now() - __settleStart;\n"
      "        global.postMessage({ type: 'end', alpha: 0, nodeCount: s.nodeCount,\n"
      "                             edgeCount: s.edgeCount, avgDegree: s.avgDegree,\n"
      "                             simplified: s.simplified, reasons: s.reasons,\n"
      "                             drawCount: drawCount, perf: __perf() });\n")

# ---- 7. attach perf to the throttled progress message -------------------
patch('progress-perf',
      "        global.postMessage({ type: 'progress', alpha: Math.round(alpha * 1e4) / 1e4,\n"
      "                             ticks: tickTotal, nodeCount: s.nodeCount,\n"
      "                             edgeCount: s.edgeCount, avgDegree: s.avgDegree,\n"
      "                             simplified: s.simplified, reasons: s.reasons,\n"
      "                             drawCount: drawCount });\n",
      "        global.postMessage({ type: 'progress', alpha: Math.round(alpha * 1e4) / 1e4,\n"
      "                             ticks: tickTotal, nodeCount: s.nodeCount,\n"
      "                             edgeCount: s.edgeCount, avgDegree: s.avgDegree,\n"
      "                             simplified: s.simplified, reasons: s.reasons,\n"
      "                             drawCount: drawCount,\n"
      "                             perf: __perf() });\n")

# ---- 8. the perf() helper ----------------------------------------------
patch('perf-helper',
      "  function kick(a) {\n",
      "  function __pct(arr, p) {\n"
      "    if (!arr.length) return 0;\n"
      "    var a = arr.slice().sort(function (x, y) { return x - y; });\n"
      "    var i = Math.min(a.length - 1, Math.floor(a.length * p));\n"
      "    return Math.round(a[i] * 100) / 100;\n"
      "  }\n"
      "  function __avg(arr) {\n"
      "    if (!arr.length) return 0;\n"
      "    var s = 0; for (var i = 0; i < arr.length; i++) s += arr[i];\n"
      "    return Math.round(s / arr.length * 100) / 100;\n"
      "  }\n"
      "  function __perf() {\n"
      "    return {\n"
      "      frames: __frameCount,\n"
      "      avgFrameMs: __avg(__frameMs),\n"
      "      p95FrameMs: __pct(__frameMs, 0.95),\n"
      "      maxFrameMs: __pct(__frameMs, 1),\n"
      "      avgTickMs: __avg(__tickMs),\n"
      "      p95TickMs: __pct(__tickMs, 0.95),\n"
      "      avgDrawMs: __avg(__drawMs),\n"
      "      p95DrawMs: __pct(__drawMs, 0.95),\n"
      "      longFrames: __longFrames,\n"
      "      dropped: __dropped,\n"
      "      jankPct: __frameCount ? Math.round(__longFrames * 1000 / __frameCount) / 10 : 0,\n"
      "      settleMs: __settleMs == null ? null : Math.round(__settleMs)\n"
      "    };\n"
      "  }\n"
      "\n"
      "  function kick(a) {\n")

open(DST, 'w', encoding='utf-8').write(src)
print(f'wrote {os.path.basename(DST)}  ({orig_len} -> {len(src)} bytes)')
print(f'applied {len(applied)} patches: ' + ', '.join(applied))
