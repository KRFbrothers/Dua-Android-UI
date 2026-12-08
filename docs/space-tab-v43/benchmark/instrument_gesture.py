#!/usr/bin/env python3
"""
instrument_gesture.py — build bench-worker-gesture.js on top of the ALREADY
instrumented worker, adding per-GESTURE-WINDOW accounting.

Why this exists
---------------
bench-worker-instrumented.js (benchmark/instrument.py) accumulates one set of
counters for a whole run. That answers "how expensive is the layout overall",
but it cannot answer "how expensive is the layout *while a finger is dragging*",
because the two are mixed into the same averages.

This script adds named windows. The harness posts

    { type: 'benchPhase', name: 'pan' }                 // open a window
    { type: 'benchPhase', name: null, report: 'pan' }   // close it, get numbers

and the worker replies with `{ type: 'benchPhaseResult', ... }` carrying, for
that window only:

    drawCount / avg+max drawMs      how long canvas drawing took
    tickCount / avg+max tickMs      how long the layout step took
    ticks                           whether the simulation ran at all in the window
    paused                          the engine's own pause flag
    tickDraws / cameraDraws         draws caused by the sim loop vs by a camera post
    frameGaps avg/p95/max/over50    interval between consecutive DRAWS in the window

That last split is the point: during a pan the main thread posts `camera`
messages, and each one makes the worker draw on top of whatever the sim loop is
already drawing. Without the split you cannot tell a pan frame from a tick frame.

Chaining, not copying
---------------------
This reads bench-worker-instrumented.js (produced by instrument.py from the
SHIPPED force-worker.js) and patches it. It never reads force-worker.js itself,
so there is exactly one path from the shipped engine to either bench worker, and
every anchor below fails loudly if a future engine edit moves it.
"""
import sys, os

HERE = os.path.dirname(__file__)
SRC = os.path.join(HERE, '..', 'graph-engine', 'bench-worker-instrumented.js')
DST = os.path.join(HERE, '..', 'graph-engine', 'bench-worker-gesture.js')

if not os.path.exists(SRC):
    sys.exit('bench-worker-instrumented.js is missing — run benchmark/instrument.py first')

src = open(SRC, encoding='utf-8').read()
orig_len = len(src)
applied = []


def patch(name, old, new, count=1):
    global src
    n = src.count(old)
    if n != count:
        sys.exit(f'ANCHOR FAIL [{name}]: expected {count} occurrence(s), found {n}\n'
                 f'  anchor: {old[:160]!r}')
    src = src.replace(old, new, count)
    applied.append(name)


# ---- 1. window state + helpers -------------------------------------------
patch('state',
      "  var __settleStart = 0, __settleMs = null;\n",
      "  var __settleStart = 0, __settleMs = null;\n"
      "  /* ---- GESTURE WINDOWS (added by benchmark/instrument_gesture.py) ---- */\n"
      "  var __phase = null, __win = {};\n"
      "  function __w() { return __phase ? __win[__phase] : null; }\n"
      "  function __openPhase(name) {\n"
      "    __phase = name;\n"
      "    __win[name] = { draw: [], tick: [], frames: [], lastFrame: 0,\n"
      "                    ticks: 0, tickDraws: 0, cameraDraws: 0, hit: [] };\n"
      "  }\n"
      "  function __pct2(arr, p) {\n"
      "    if (!arr.length) return 0;\n"
      "    var a = arr.slice().sort(function (x, y) { return x - y; });\n"
      "    return Math.round(a[Math.min(a.length - 1, Math.floor(a.length * p))] * 100) / 100;\n"
      "  }\n"
      "  function __avg2(arr) {\n"
      "    if (!arr.length) return 0;\n"
      "    var s = 0; for (var i = 0; i < arr.length; i++) s += arr[i];\n"
      "    return Math.round(s / arr.length * 100) / 100;\n"
      "  }\n"
      "  function __closePhase(name) {\n"
      "    var w = __win[name];\n"
      "    if (!w) return null;\n"
      "    return {\n"
      "      drawCount: w.draw.length,\n"
      "      avgDrawMs: __avg2(w.draw),\n"
      "      maxDrawMs: __pct2(w.draw, 1),\n"
      "      tickCount: w.ticks,\n"
      "      tickDraws: w.tickDraws,\n"
      "      cameraDraws: w.cameraDraws,\n"
      "      avgTickMs: __avg2(w.tick),\n"
      "      maxTickMs: __pct2(w.tick, 1),\n"
      "      frameCount: w.frames.length,\n"
      "      avgFrameMs: __avg2(w.frames),\n"
      "      p95FrameMs: __pct2(w.frames, 0.95),\n"
      "      maxFrameMs: __pct2(w.frames, 1),\n"
      "      over50: w.frames.filter(function (v) { return v > 50; }).length,\n"
      "      over33: w.frames.filter(function (v) { return v > 33.34; }).length,\n"
      "      /* hit-test cost measured INSIDE the worker: the pan path asks for a\n"
      "         hit test on every pointerdown, so in the pan window this is the\n"
      "         per-gesture-start cost, not a per-frame one. */\n"
      "      hitCount: w.hit.length,\n"
      "      /* 3 decimals: a hit test on a few hundred nodes is well under 1ms,\n"
      "         and rounding to 2 turned every sample into 0.00 — a number that\n"
      "         looks measured but carries no information. */\n"
      "      avgHitMs: w.hit.length ? Math.round(__avg2(w.hit) * 1000) / 1000 : null,\n"
      "      maxHitMs: w.hit.length ? Math.round(__pct2(w.hit, 1) * 1000) / 1000 : null,\n"
      "      alpha: Math.round(alpha * 1e4) / 1e4,\n"
      "      alphaTarget: CFG.alphaTarget\n"
      "    };\n"
      "  }\n")

# ---- 2. draw(): tag the source, record into the open window --------------
patch('draw-window',
      "  function draw() {\n"
      "    if (!hasCanvas) return;\n"
      "    var __t = performance.now();\n"
      "    drawRaw();\n"
      "    __drawMs.push(performance.now() - __t);\n"
      "  }\n",
      "  function draw(__src) {\n"
      "    if (!hasCanvas) return;\n"
      "    var __t = performance.now();\n"
      "    drawRaw();\n"
      "    var __d = performance.now() - __t;\n"
      "    __drawMs.push(__d);\n"
      "    var w = __w();\n"
      "    if (w) {\n"
      "      w.draw.push(__d);\n"
      "      var __nf = performance.now();\n"
      "      if (w.lastFrame) w.frames.push(__nf - w.lastFrame);\n"
      "      w.lastFrame = __nf;\n"
      "      if (__src === 'camera') w.cameraDraws++; else w.tickDraws++;\n"
      "    }\n"
      "  }\n")

# ---- 3. stepOnce(): count ticks inside the window ------------------------
patch('tick-window',
      "  function stepOnce() {\n"
      "    var __t = performance.now();\n"
      "    var __r = stepOnceRaw();\n"
      "    __tickMs.push(performance.now() - __t);\n"
      "    return __r;\n"
      "  }\n",
      "  function stepOnce() {\n"
      "    var __t = performance.now();\n"
      "    var __r = stepOnceRaw();\n"
      "    var __d = performance.now() - __t;\n"
      "    __tickMs.push(__d);\n"
      "    var w = __w();\n"
      "    if (w) { w.tick.push(__d); w.ticks++; }\n"
      "    return __r;\n"
      "  }\n")

# ---- 4. the camera case: this is the PAN frame path ---------------------
patch('camera-tag',
      "        case 'camera':\n"
      "          camera.x = m.x; camera.y = m.y; camera.k = m.k;\n"
      "          draw();\n"
      "          break;\n",
      "        case 'camera':\n"
      "          camera.x = m.x; camera.y = m.y; camera.k = m.k;\n"
      "          /* a pan/zoom frame: the main thread asked for this draw, the sim\n"
      "             loop did not. Tagged so the window can separate the two. */\n"
      "          draw('camera');\n"
      "          break;\n")

# ---- 5. the hit test, which the pan path runs on every pointerdown -------
patch('hit-window',
      "        case 'hit':\n"
      "          p = hitTest(m.x, m.y);\n",
      "        case 'hit': {\n"
      "          var __h0 = performance.now();\n"
      "          p = hitTest(m.x, m.y);\n"
      "          var __w2 = __w();\n"
      "          if (__w2) __w2.hit.push(performance.now() - __h0);\n")

patch('hit-window-close',
      "            id: p >= 0 ? nodes[p].id : null\n"
      "          });\n"
      "          break;\n",
      "            id: p >= 0 ? nodes[p].id : null\n"
      "          });\n"
      "          break;\n"
      "        }\n")

# ---- 6. the window message ----------------------------------------------
patch('phase-case',
      "        case 'init':\n"
      "          info = reset(m);\n",
      "        /* ---- gesture window control (benchmark/instrument_gesture.py) ---- */\n"
      "        case 'benchPhase': {\n"
      "          var __res = m.report ? __closePhase(m.report) : null;\n"
      "          if (m.name) __openPhase(m.name); else __phase = null;\n"
      "          global.postMessage({ type: 'benchPhaseResult', report: m.report || null,\n"
      "                               phase: __phase, paused: paused,\n"
      "                               running: running, perf: __res });\n"
      "          break;\n"
      "        }\n"
      "\n"
      "        case 'init':\n"
      "          info = reset(m);\n")

open(DST, 'w', encoding='utf-8').write(src)
print(f'wrote {os.path.basename(DST)}  ({orig_len} -> {len(src)} bytes)')
print(f'applied {len(applied)} patches on top of the instrumented worker: '
      + ', '.join(applied))
