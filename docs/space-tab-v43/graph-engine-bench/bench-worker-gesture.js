/*!
 * force-worker.js — Memory graph force layout + renderer, inside a Web Worker.
 *
 * THREE CONTEXTS, one file, zero duplication:
 *   1. new Worker('./force-worker.js') + {type:'attach', canvas: OffscreenCanvas}
 *        -> simulation AND drawing both run here. Nothing is posted per tick.
 *   2. new Worker('./force-worker.js') without attach
 *        -> simulation here, positions posted to the main thread which draws.
 *   3. <script src="./force-worker.js">
 *        -> only window.ForceCore is exposed, for the no-Worker fallback.
 * The guard is `typeof importScripts === 'function'`.
 *
 * Spec: memory-graph-force-layout-spec (spring-electrical model, d3-force compatible)
 *
 * AUDIT FIXES IN THIS FILE (v4):
 *   A2  contextlost / contextrestored on the OffscreenCanvas
 *   B4  attach payload validated before getContext
 *   F1  onmessage source check
 *   G1  Barnes–Hut quadtree on flat typed arrays — zero per-tick allocation
 *   G2  label width cache + spatial hash + hard label cap
 *   G3  collision grid uses numeric keys, not string concatenation
 *   G5  deterministic jiggle hash instead of Math.random()
 *   G6  summary() computed once per draw
 */
(function (global) {
  'use strict';

  var IS_WORKER = (typeof importScripts === 'function');

  /* ==========================================================
     1. PARAMETERS  (all tunables in one place)
     ========================================================== */
  var CFG = {
    repulsion:      180,     // k_r — Coulomb constant, >0 pushes apart
    linkDistance:   60,      // L0 — spring rest length
    linkStrength:   0.35,    // k_s — spring stiffness
    gravity:        0.06,    // pull every node toward the canvas centre
    centerStrength: 0.02,    // shift the whole centroid back to centre
    collisionPad:   8,       // extra gap between node discs
    velocityDecay:  0.6,     // damping: v *= (1 - velocityDecay)
    alphaMin:       0.001,
    alphaDecay:     0.0228,  // 1 - alphaMin^(1/300)  => settles in ~300 ticks
    maxSpeed:       14,
    theta:          0.9,     // Barnes–Hut opening angle
    bhThreshold:    300,     // exact O(n^2) below this, quadtree above
    simpleNodes:    200,     // simplified-view thresholds
    simpleEdges:    600,
    simpleDegree:   6,
    tickMs:         16,      // ~60 ticks/s
    labelCap:       200      // G2: never place more than this many labels
  };

  /* ==========================================================
     2. STATE
     ========================================================== */
  var nodes = [];
  var links = [];
  var index = new Map();      // id -> node
  var N = 0;
  var width = 800, height = 600;
  var alpha = 0, alphaTarget = 0;
  var running = false, paused = false, timer = null;
  var pool = [];              // recycled ArrayBuffers (zero-copy handshake)

  /* --- renderer state (only used when an OffscreenCanvas is attached) --- */
  var canvas = null;          // OffscreenCanvas
  var ctx = null;             // its 2d context
  var dpr = 1;
  var camera = { x: 0, y: 0, k: 1 };
  var labelMinZoom = 0.85;
  var hasCanvas = false;
  var drawCount = 0;
  /* ---- BENCH INSTRUMENTATION (added by benchmark/instrument.py) ---- */
  var __tickMs = [], __drawMs = [], __frameMs = [];
  var __longFrames = 0, __dropped = 0, __frameCount = 0, __lastFrameAt = 0;
  var __settleStart = 0, __settleMs = null;
  /* ---- GESTURE WINDOWS (added by benchmark/instrument_gesture.py) ---- */
  var __phase = null, __win = {};
  function __w() { return __phase ? __win[__phase] : null; }
  function __openPhase(name) {
    __phase = name;
    __win[name] = { draw: [], tick: [], frames: [], lastFrame: 0,
                    ticks: 0, tickDraws: 0, cameraDraws: 0, hit: [] };
  }
  function __pct2(arr, p) {
    if (!arr.length) return 0;
    var a = arr.slice().sort(function (x, y) { return x - y; });
    return Math.round(a[Math.min(a.length - 1, Math.floor(a.length * p))] * 100) / 100;
  }
  function __avg2(arr) {
    if (!arr.length) return 0;
    var s = 0; for (var i = 0; i < arr.length; i++) s += arr[i];
    return Math.round(s / arr.length * 100) / 100;
  }
  function __closePhase(name) {
    var w = __win[name];
    if (!w) return null;
    return {
      drawCount: w.draw.length,
      avgDrawMs: __avg2(w.draw),
      maxDrawMs: __pct2(w.draw, 1),
      tickCount: w.ticks,
      tickDraws: w.tickDraws,
      cameraDraws: w.cameraDraws,
      avgTickMs: __avg2(w.tick),
      maxTickMs: __pct2(w.tick, 1),
      frameCount: w.frames.length,
      avgFrameMs: __avg2(w.frames),
      p95FrameMs: __pct2(w.frames, 0.95),
      maxFrameMs: __pct2(w.frames, 1),
      over50: w.frames.filter(function (v) { return v > 50; }).length,
      over33: w.frames.filter(function (v) { return v > 33.34; }).length,
      /* hit-test cost measured INSIDE the worker: the pan path asks for a
         hit test on every pointerdown, so in the pan window this is the
         per-gesture-start cost, not a per-frame one. */
      hitCount: w.hit.length,
      /* 3 decimals: a hit test on a few hundred nodes is well under 1ms,
         and rounding to 2 turned every sample into 0.00 — a number that
         looks measured but carries no information. */
      avgHitMs: w.hit.length ? Math.round(__avg2(w.hit) * 1000) / 1000 : null,
      maxHitMs: w.hit.length ? Math.round(__pct2(w.hit, 1) * 1000) / 1000 : null,
      alpha: Math.round(alpha * 1e4) / 1e4,
      alphaTarget: CFG.alphaTarget
    };
  }
  var firstSent = false;      // 'first' message (first painted frame)
  var progressAt = 0;         // last 'progress' message timestamp
  var tickTotal = 0;          // ticks since the last progress message
  var tickTicket = 0;         // v7: guards async MT ticks against supersession

  /* G2: label width cache. The font never changes, so a text -> width map is
     valid for the whole session. Cleared if it grows past a sane bound. */
  var labelWidths = new Map();

  /* ==========================================================
     3. INIT / RESET
     Keeps x/y of nodes it already knows, so re-initing after a
     filter change does not make the graph jump. `positions` lets a
     cached layout be restored verbatim (instant first paint).
     ========================================================== */
  function reset(payload) {
    payload = payload || {};
    if (payload.width)  width  = payload.width;
    if (payload.height) height = payload.height;
    if (payload.config) {
      for (var key in payload.config) {
        if (Object.prototype.hasOwnProperty.call(CFG, key)) CFG[key] = payload.config[key];
      }
    }

    var prev = index;
    index = new Map();

    /* optional seed: Float32Array(n*2) or [[x,y],...] — cached layout */
    var seed = payload.positions || null;
    var seedIds = payload.positionIds || null;
    var seedMap = null;
    if (seed && seedIds) {
      seedMap = new Map();
      for (var s = 0; s < seedIds.length; s++) {
        seedMap.set(seedIds[s], [seed[s * 2], seed[s * 2 + 1]]);
      }
    }

    nodes = (payload.nodes || []).map(function (raw, i) {
      var old = prev.get(raw.id);
      var cached = seedMap ? seedMap.get(raw.id) : null;
      var r = raw.radius || 10;
      var x, y;
      if (old)            { x = old.x; y = old.y; }
      else if (cached)    { x = cached[0]; y = cached[1]; }
      else if (raw.x != null) { x = raw.x; y = raw.y; }
      else {
        /* phyllotaxis spiral — deterministic, no overlap at t=0 */
        x = width  / 2 + Math.cos(i * 2.399963) * Math.sqrt(i) * 24;
        y = height / 2 + Math.sin(i * 2.399963) * Math.sqrt(i) * 24;
      }
      return {
        id: raw.id,
        label: raw.label || '',
        x: x, y: y,
        vx: 0, vy: 0,
        radius: r,
        mass: raw.mass || Math.max(1, r / 8),
        degree: 0,
        fx: null, fy: null,      // pinned position while dragging
        __i: i                   // N9: stable insertion index for pair dedupe
      };
    });
    N = nodes.length;
    for (var i = 0; i < N; i++) index.set(nodes[i].id, nodes[i]);

    links = (payload.links || []).map(function (raw) {
      var s = index.get(raw.source), t = index.get(raw.target);
      if (!s || !t || s === t) return null;      // self-links and dangling refs dropped
      s.degree++; t.degree++;
      return {
        source:   s,
        target:   t,
        distance: raw.distance || CFG.linkDistance,
        strength: raw.strength != null ? raw.strength : CFG.linkStrength
      };
    }).filter(Boolean);

    /* v6: engine selection. 'force' (default) or 'fa2'. Switching engines
       resets the FA2 adaptive-speed state, because its prevDx/prevDy are only
       meaningful for the engine that produced them. */
    if (payload.engine === 'fa2' || payload.engine === 'force') {
      if (payload.engine !== ENGINE) {
        ENGINE = payload.engine;
        FA2.prevDx = null; FA2.prevDy = null;
        FA2.speedEfficiency = 1; FA2.speed = 1;
      }
    }
    if (payload.fa2) {
      for (var fk in payload.fa2) {
        if (Object.prototype.hasOwnProperty.call(FA2, fk)) FA2[fk] = payload.fa2[fk];
      }
    }

    /* v7: the node set just changed, so any sub-worker's cached mass array is
       stale. Tear them down; the next tick respawns them at the new size.
       Doing it here (rather than lazily inside the tick) keeps the first tick
       after a load from being served by workers holding the OLD graph. */
    if (MT.workers.length) { mtStop(); }
    MT.broken = false;
    MT.forces = [];
    MT.posBuf = [];

    /* alpha 0 => "paint this layout, do not simulate" (cache hit path) */
    alpha = payload.alpha != null ? payload.alpha : 1;
    alphaTarget = 0;
    running = alpha > CFG.alphaMin;
    paused = false;
    firstSent = false;          // every init starts a new draw-chain
    progressAt = 0;
    tickTotal = 0;
    tickTicket++;               // invalidate any in-flight async tick

    return { nodes: N, links: links.length };
  }

  function byId(id) { return index.get(id); }

  /* ==========================================================
     4. FORCES
     ========================================================== */

  /* G5: deterministic jiggle. Two coincident nodes used to be separated with
     Math.random(), which made the same input produce a different layout on
     every run — cached layouts could not be reproduced and visual regression
     tests were flaky. A hash of the node index gives a stable direction. */
  var JX = 0, JY = 0;
  function jiggle(i) {
    var h = (i * 2654435761) >>> 0;
    JX = ((h & 0xffff) / 65535) - 0.5;
    JY = (((h >>> 16) & 0xffff) / 65535) - 0.5;
    if (JX === 0 && JY === 0) JX = 0.5;
  }

  /* --- 4a. Many-body repulsion: F = k_r / d^2 (Coulomb) --- */
  function applyRepulsion() {
    if (N > CFG.bhThreshold) return applyRepulsionBH();
    for (var i = 0; i < N; i++) {
      var p = nodes[i];
      for (var j = i + 1; j < N; j++) {
        var q = nodes[j];
        var dx = p.x - q.x, dy = p.y - q.y;
        var d2 = dx * dx + dy * dy;
        if (d2 < 25) {                       // jiggle, prevents divide-by-zero
          jiggle(i + j); dx = JX; dy = JY; d2 = 25;
        }
        var w = CFG.repulsion * alpha / d2 * q.mass;
        p.vx += dx * w; p.vy += dy * w;
        q.vx -= dx * w; q.vy -= dy * w;
      }
    }
  }

  /* --- 4b. Barnes–Hut quadtree on FLAT TYPED ARRAYS (G1) ---
     The old version allocated a fresh object graph every tick: 1200 nodes at
     60fps meant ~72k objects/second, which showed up as GC pauses and a TPS
     ceiling around 46. Everything now lives in preallocated typed arrays and
     is reused tick after tick — zero steady-state allocation. */
  var QT = {
    cap: 0, count: 0,
    qx: null, qy: null, qsize: null,
    mass: null, cx: null, cy: null, wx: null, wy: null,
    kids: null, pt: null, leaf: null
  };
  var bhStack = new Int32Array(0);

  function qtAlloc(cap) {
    QT.qx    = new Float32Array(cap);
    QT.qy    = new Float32Array(cap);
    QT.qsize = new Float32Array(cap);
    QT.mass  = new Float64Array(cap);
    QT.cx    = new Float64Array(cap);
    QT.cy    = new Float64Array(cap);
    QT.wx    = new Float64Array(cap);
    QT.wy    = new Float64Array(cap);
    QT.kids  = new Int32Array(cap * 4);
    QT.pt    = new Int32Array(cap);
    QT.leaf  = new Uint8Array(cap);
    QT.cap   = cap;
  }

  function qtEnsure(n) {
    if (QT.cap >= n) return;
    var cap = QT.cap ? QT.cap : 1024;
    while (cap < n) cap *= 2;
    qtAlloc(cap);
  }

  /* v6: the pool used to be sized once as N*8+64 and never grown. That is
     enough for a compact spring layout, but ForceAtlas2 can fling nodes far
     apart, which deepens the quadtree; once QT.count passed the cap, qtNew
     returned an out-of-range index, QT.kids read back 0 instead of -1, and
     qtInsert recursed into node 0 forever (RangeError, 0 ticks). Growing the
     pool on demand removes the ceiling entirely. Indices stay valid across a
     grow, so a grow in the middle of an insert is safe. */
  function qtGrow() {
    var old = QT;
    var cap = QT.cap ? QT.cap * 2 : 1024;
    qtAlloc(cap);
    if (old.qx) {
      QT.qx.set(old.qx); QT.qy.set(old.qy); QT.qsize.set(old.qsize);
      QT.mass.set(old.mass); QT.cx.set(old.cx); QT.cy.set(old.cy);
      QT.wx.set(old.wx); QT.wy.set(old.wy);
      QT.kids.set(old.kids); QT.pt.set(old.pt); QT.leaf.set(old.leaf);
    }
  }

  function qtNew(qx, qy, size) {
    if (QT.count >= QT.cap) qtGrow();
    var i = QT.count++;
    QT.qx[i] = qx; QT.qy[i] = qy; QT.qsize[i] = size;
    QT.mass[i] = 0; QT.cx[i] = 0; QT.cy[i] = 0; QT.wx[i] = 0; QT.wy[i] = 0;
    QT.pt[i] = -1; QT.leaf[i] = 1;
    var k = i * 4;
    QT.kids[k] = QT.kids[k + 1] = QT.kids[k + 2] = QT.kids[k + 3] = -1;
    return i;
  }

  function qtQuadrant(qi, p) {
    return (p.y >= QT.qy[qi] ? 2 : 0) + (p.x >= QT.qx[qi] ? 1 : 0);
  }

  function qtSubdivide(qi) {
    var h = QT.qsize[qi] / 4;
    var qx = QT.qx[qi], qy = QT.qy[qi], s = QT.qsize[qi] / 2;
    QT.leaf[qi] = 0;
    var k = qi * 4;
    QT.kids[k]     = qtNew(qx - h, qy - h, s);
    QT.kids[k + 1] = qtNew(qx + h, qy - h, s);
    QT.kids[k + 2] = qtNew(qx - h, qy + h, s);
    QT.kids[k + 3] = qtNew(qx + h, qy + h, s);
  }

  function qtInsert(qi, pi) {
    var p = nodes[pi];
    var m = p.mass;
    QT.mass[qi] += m;
    QT.wx[qi] += p.x * m;
    QT.wy[qi] += p.y * m;
    QT.cx[qi] = QT.wx[qi] / QT.mass[qi];
    QT.cy[qi] = QT.wy[qi] / QT.mass[qi];

    if (QT.leaf[qi]) {
      if (QT.pt[qi] === -1) { QT.pt[qi] = pi; return; }
      if (QT.pt[qi] === pi) return;
      /* N2: two nodes at the SAME coordinates would fall into the same
         quadrant at every level, so subdividing never separates them and the
         recursion never terminates (RangeError, 0 ticks). merge() hits this
         on its normal path because a new node is seeded at its neighbour's
         exact centroid. Once the cell is smaller than any meaningful distance
         we stop subdividing and keep both points in this leaf. */
      /* v6: also stop when the cell size is not a finite, shrinking number.
         If a coordinate ever went non-finite the root size became Infinity,
         halving it changed nothing, and the guard below never fired — the
         recursion ran until the stack blew. */
      if (!(QT.qsize[qi] > 1e-6)) { QT.pt[qi] = pi; return; }
      var old = QT.pt[qi];
      qtSubdivide(qi);
      QT.pt[qi] = -1;
      qtInsert(QT.kids[qi * 4 + qtQuadrant(qi, nodes[old])], old);
    }
    qtInsert(QT.kids[qi * 4 + qtQuadrant(qi, p)], pi);
  }

  function applyRepulsionBH() {
    /* worst case a quadtree holds ~4 leaves per point plus internal nodes */
    qtEnsure(N * 8 + 64);
    QT.count = 0;

    var x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity, i;
    for (i = 0; i < N; i++) {
      var p0 = nodes[i];
      if (p0.x < x0) x0 = p0.x; if (p0.y < y0) y0 = p0.y;
      if (p0.x > x1) x1 = p0.x; if (p0.y > y1) y1 = p0.y;
    }
    if (!isFinite(x0)) { x0 = y0 = 0; x1 = y1 = 1; }
    var size = Math.max(x1 - x0, y1 - y0) || 1;
    var root = qtNew((x0 + x1) / 2, (y0 + y1) / 2, size * 1.02);
    for (i = 0; i < N; i++) qtInsert(root, i);

    if (bhStack.length < QT.count + 8) bhStack = new Int32Array(QT.count + 64);

    for (i = 0; i < N; i++) {
      var p = nodes[i];
      var sp = 0;
      bhStack[sp++] = root;
      while (sp) {
        var qi = bhStack[--sp];
        var qm = QT.mass[qi];
        if (!qm) continue;
        if (QT.leaf[qi] && QT.pt[qi] === i) continue;      // skip self
        var dx = p.x - QT.cx[qi], dy = p.y - QT.cy[qi];
        var d2 = dx * dx + dy * dy;
        if (d2 < 25) { jiggle(i); dx = JX; dy = JY; d2 = 25; }
        if (QT.leaf[qi] || (QT.qsize[qi] / Math.sqrt(d2)) < CFG.theta) {
          var w = CFG.repulsion * alpha * qm / d2;
          p.vx += dx * w; p.vy += dy * w;
        } else {
          var k = qi * 4;
          if (QT.kids[k]     >= 0) bhStack[sp++] = QT.kids[k];
          if (QT.kids[k + 1] >= 0) bhStack[sp++] = QT.kids[k + 1];
          if (QT.kids[k + 2] >= 0) bhStack[sp++] = QT.kids[k + 2];
          if (QT.kids[k + 3] >= 0) bhStack[sp++] = QT.kids[k + 3];
        }
      }
    }
  }

  /* --- 4c. Springs: F = k_s * (d - L0)  (Hooke) --- */
  function applyLinks() {
    for (var i = 0; i < links.length; i++) {
      var l = links[i], s = l.source, t = l.target;
      var dx = t.x - s.x, dy = t.y - s.y;
      var d = Math.sqrt(dx * dx + dy * dy) || 1;
      var f = (d - l.distance) / d * l.strength * alpha;
      var bs = s.mass / (s.mass + t.mass);
      var bt = t.mass / (s.mass + t.mass);
      if (s.fx == null) { s.vx += dx * f * bs; s.vy += dy * f * bs; }
      if (t.fx == null) { t.vx -= dx * f * bt; t.vy -= dy * f * bt; }
    }
  }

  /* --- 4d. Gravity + centroid centering --- */
  function applyGravity() {
    if (!N) return;
    var cx = width / 2, cy = height / 2, i;
    var mx = 0, my = 0;
    for (i = 0; i < N; i++) { mx += nodes[i].x; my += nodes[i].y; }
    mx /= N; my /= N;

    var shiftX = (cx - mx) * CFG.centerStrength * alpha;
    var shiftY = (cy - my) * CFG.centerStrength * alpha;

    for (i = 0; i < N; i++) {
      var p = nodes[i];
      p.x += shiftX; p.y += shiftY;
      if (p.fx != null) continue;
      p.vx += (cx - p.x) * CFG.gravity * alpha;
      p.vy += (cy - p.y) * CFG.gravity * alpha;
    }
  }

  /* --- 4e. Collision resolution (hard constraint, not a force) --- */
  function pushApart(p, q) {
    var min = p.radius + q.radius + CFG.collisionPad;
    var dx = q.x - p.x, dy = q.y - p.y;
    var d = Math.sqrt(dx * dx + dy * dy);
    if (d === 0) { dx = 0.5; dy = 0.5; d = 0.7071; }
    if (d >= min) return;
    var push = (min - d) / d * 0.5;
    var ws = q.mass / (p.mass + q.mass);
    var wt = p.mass / (p.mass + q.mass);
    if (p.fx == null) { p.x -= dx * push * ws * 2; p.y -= dy * push * ws * 2; }
    if (q.fx == null) { q.x += dx * push * wt * 2; q.y += dy * push * wt * 2; }
  }

  /* G3: numeric cell key. The old version built a string per node per tick
     ("12:7"), which is 72k string allocations/second at 1200 nodes. An exact
     integer key avoids the allocation and the GC churn entirely. */
  function cellKey(gx, gy) {
    return (gx + 100000) * 200001 + (gy + 100000);
  }

  /* N8: the collision grid used to allocate a fresh Map plus one array per
     occupied cell on EVERY tick (~1200 arrays + a Map at 1200 nodes, 60x/s).
     It is now an open-addressed hash table over three flat typed arrays that
     are allocated once and reused: colHead (slot -> node index+1, 0 = empty,
     -1 = occupied with an empty list), colKey (slot -> cell key, for
     verification) and colNext (node index -> next node index+1 in the same
     cell). Per tick the only work is colHead.fill(0), which allocates nothing. */
  var colCap = 0, colHead = null, colKey = null, colNext = null;

  function colEnsure(n) {
    var cap = 1;
    while (cap < n * 2) cap <<= 1;
    if (cap !== colCap) {
      colCap = cap;
      colHead = new Int32Array(cap);
      colKey = new Float64Array(cap);
    }
    if (!colNext || colNext.length < n + 8) colNext = new Int32Array(n + 8);
  }

  function colHash(key) {
    var lo = key % 4294967296;
    var hi = Math.floor(key / 4294967296);
    var h = (lo | 0) ^ (hi | 0);
    h = Math.imul(h ^ (h >>> 16), 0x45d9f3b);
    h = Math.imul(h ^ (h >>> 16), 0x45d9f3b);
    return (h ^ (h >>> 16)) >>> 0;
  }

  function colSlot(key, create) {
    var mask = colCap - 1;
    var h = colHash(key) & mask;
    for (;;) {
      var head = colHead[h];
      if (head === 0) {
        if (!create) return -1;
        colKey[h] = key;
        colHead[h] = -1;
        return h;
      }
      if (colKey[h] === key) return h;
      h = (h + 1) & mask;
    }
  }

  function resolveCollisions() {
    var i, j, p, q;
    if (N > CFG.bhThreshold) {
      /* uniform grid hashing — O(n) instead of O(n^2) */
      var cell = 0;
      for (i = 0; i < N; i++) {
        var want = nodes[i].radius * 2 + CFG.collisionPad;
        if (want > cell) cell = want;
      }
      if (!cell) return;
      colEnsure(N);
      colHead.fill(0);
      for (i = 0; i < N; i++) {
        p = nodes[i];
        var h = colSlot(cellKey(Math.floor(p.x / cell), Math.floor(p.y / cell)), true);
        colNext[i] = colHead[h];
        colHead[h] = i + 1;
      }
      for (i = 0; i < N; i++) {
        p = nodes[i];
        var gx = Math.floor(p.x / cell), gy = Math.floor(p.y / cell);
        for (var ox = -1; ox <= 1; ox++) {
          for (var oy = -1; oy <= 1; oy++) {
            var slot = colSlot(cellKey(gx + ox, gy + oy), false);
            if (slot < 0) continue;
            for (var e = colHead[slot]; e > 0; e = colNext[e - 1]) {
              q = nodes[e - 1];
              /* N9: dedupe on the numeric insertion index. The old check was
                 `q.id <= p.id`, a LEXICOGRAPHIC string compare ('n10' < 'n9'),
                 so some pairs were resolved twice and others never. */
              if (q.__i <= p.__i) continue;
              pushApart(p, q);
            }
          }
        }
      }
      return;
    }
    for (i = 0; i < N; i++) {
      p = nodes[i];
      for (j = i + 1; j < N; j++) pushApart(p, nodes[j]);
    }
  }

  /* --- 4f. Integration: damp, clamp speed, advance --- */
  function integrate() {
    var damp = 1 - CFG.velocityDecay;
    for (var i = 0; i < N; i++) {
      var p = nodes[i];
      if (p.fx != null) { p.x = p.fx; p.y = p.fy; p.vx = 0; p.vy = 0; continue; }
      p.vx *= damp; p.vy *= damp;
      var sp = Math.sqrt(p.vx * p.vx + p.vy * p.vy);
      var cap = CFG.maxSpeed * alpha + 1;
      if (sp > cap) { var s = cap / sp; p.vx *= s; p.vy *= s; }
      p.x += p.vx; p.y += p.vy;
    }
  }

  /* ==========================================================
     4g. FORCEATLAS2 ENGINE  (v6 — alternative layout, same protocol)
     ------------------------------------------------------------------
     A second, independent layout engine. It does NOT replace the spring-
     electrical model above; `engine` in the init payload (or a `setEngine`
     message) selects which one `stepOnce()` runs. Everything else — the
     renderer, the message protocol, the cache, the hit test — is shared.

     ForceAtlas2 (Jacomy et al. 2014) differs from the spring model in three
     ways that matter at 1200+ nodes:
       * repulsion is 1/d, not 1/d^2, and is weighted by (degree+1) on BOTH
         sides — hubs push harder, so communities separate instead of the
         whole graph inflating uniformly;
       * attraction is d^2 (linear in distance), so long edges pull hard and
         short edges barely pull — this is what makes FA2 layouts compact;
       * a global adaptive speed replaces per-node damping: the engine watches
         how much nodes "swing" versus how much they actually move, and scales
         the whole step so it neither crawls nor explodes.

     The adaptive speed is the part people get wrong. The implementation below
     follows Gephi's ForceAtlas2.java: per node we keep the previous force,
     accumulate `swinging` (|F - F_prev|) and `traction` (|F + F_prev|), then
     derive a target speed from their ratio.
     ========================================================== */
  var ENGINE = 'force';

  var FA2 = {
    /* v6: constants chosen so the equilibrium edge length lands near the
       spring model's linkDistance (60px) on a 1200x800 canvas.
       Equilibrium is where repulsion == attraction:
           kr * deg_i * deg_j / d  ==  d^2 / ka
       For deg=1 that gives d* = (kr*ka)^(1/3). With kr=30, ka=7200:
       d* = (216000)^(1/3) = 60.  The earlier kr=600/ka=1 put d* at ~8px, so
       the graph collapsed to a dot and then oscillated apart — the forces were
       also ~1000x too large for a 1px-per-tick step, which is what actually
       blew the layout up. */
    kr: 60,               // repulsion constant (1/d model), divided by N
    /* v7: LinLog needs its own repulsion constant. Its attraction is
       log(1+d), not d^2, so the equilibrium that used to come from
       (kr*ka)^(1/3) no longer applies: for a degree-1 pair it is
       kr/d == log(1+d). At the 60px edge length every engine here targets,
       that is 60*log(61) = 246. Keeping it separate means tuning LinLog can
       never disturb the normal FA2 layout. */
    krLinLog: 246,        // v7: repulsion constant when linLog is on
    ka: 3600,             // attraction constant (d^2 model) -> d* = 60px
    kg: 0.05,             // gravity constant
    threads: 1,           // v7: >1 splits the repulsion pass across workers
    cooling: 0.995,       // v6: per-tick multiplier on the step (see fa2Step)
    jitterTolerance: 1.0,
    speed: 1,
    speedEfficiency: 1,
    swinging: 0,
    traction: 0,
    prevDx: null,
    prevDy: null,
    strongGravity: true,  // f = kg*(deg+1), independent of distance
    /* v9: Gephi's "Dissuade Hubs". Attraction is divided by (1+degree) of the
       endpoint, so a hub pulls its many neighbours weakly and drifts out to
       the periphery instead of sitting in the middle. It is the counterpart to
       strongGravity: one keeps hubs central, the other pushes them out. Both
       are independent toggles and both compose with linLog. */
    dissuadeHubs: false,
    linLog: false,
    /* v9: transport for the multi-threaded repulsion. 'auto' picks
       SharedArrayBuffer when the page is cross-origin isolated and falls back
       to transferables otherwise; 'sab'/'xfer' force one for benchmarking. */
    transport: 'auto',
    outbound: true,
    maxStep: 10,          // hard clamp on the adaptive speed
    maxDisp: 20,          // v6: hard clamp on per-tick displacement (px)
    maxCoord: 1e5         // v6: absolute position clamp, keeps the quadtree finite
  };

  function fa2Ensure() {
    if (!FA2.prevDx || FA2.prevDx.length < N) {
      FA2.prevDx = new Float32Array(N);
      FA2.prevDy = new Float32Array(N);
    }
  }

  /* --- FA2 repulsion: f = kr * (deg_i+1) * (deg_j+1) / d ---
     v6: kr is divided by N. FA2's repulsion is summed over every pair, so the
     force on one node grows linearly with the node count; with a fixed kr the
     equilibrium distance therefore grows as N^(1/3) and a 1200-node graph
     inflates to thousands of pixels. Normalising by N makes the equilibrium
     distance independent of N, which is what you want for a layout that has to
     fit a fixed canvas. */
  function fa2Repulsion(from, to) {
    if (from == null) from = 0;
    if (to == null) to = N;
    /* v7: LinLog gets its own repulsion constant so its equilibrium edge
       length matches the other engines (see FA2.krLinLog). */
    var kr = (FA2.linLog ? FA2.krLinLog : FA2.kr) / Math.max(1, N), i, j;
    if (N <= CFG.bhThreshold) {
      for (i = from; i < to; i++) {
        var p = nodes[i], wi = p.degree + 1;
        for (j = i + 1; j < N; j++) {
          var q = nodes[j];
          var dx = p.x - q.x, dy = p.y - q.y;
          var d2 = dx * dx + dy * dy;
          if (d2 < 1e-4) { jiggle(i + j); dx = JX; dy = JY; d2 = 1e-4; }
          var d = Math.sqrt(d2);
          var f = kr * wi * (q.degree + 1) / d;
          var ux = dx / d, uy = dy / d;
          p.vx += ux * f; p.vy += uy * f;
          q.vx -= ux * f; q.vy -= uy * f;
        }
      }
      return;
    }

    /* Barnes-Hut with the 1/d kernel. A cell is approximated by its centroid
       and total mass, which is the same approximation Gephi uses for large
       graphs. Degree weighting is folded into the cell mass. */
    qtEnsure(N * 8 + 64);
    QT.count = 0;
    var x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity;
    for (i = 0; i < N; i++) {
      var p0 = nodes[i];
      if (p0.x < x0) x0 = p0.x; if (p0.y < y0) y0 = p0.y;
      if (p0.x > x1) x1 = p0.x; if (p0.y > y1) y1 = p0.y;
    }
    if (!isFinite(x0)) { x0 = y0 = 0; x1 = y1 = 1; }
    var size = Math.max(x1 - x0, y1 - y0) || 1;
    var root = qtNew((x0 + x1) / 2, (y0 + y1) / 2, size * 1.02);
    for (i = 0; i < N; i++) qtInsert(root, i);

    if (bhStack.length < QT.count + 8) bhStack = new Int32Array(QT.count + 64);

    for (i = from; i < to; i++) {
      var p = nodes[i], wi = p.degree + 1, sp = 0;
      bhStack[sp++] = root;
      while (sp) {
        var qi = bhStack[--sp];
        var qm = QT.mass[qi];
        if (!qm) continue;
        if (QT.leaf[qi] && QT.pt[qi] === i) continue;
        var dx = p.x - QT.cx[qi], dy = p.y - QT.cy[qi];
        var d2 = dx * dx + dy * dy;
        if (d2 < 1e-4) { jiggle(i); dx = JX; dy = JY; d2 = 1e-4; }
        var d = Math.sqrt(d2);
        if (QT.leaf[qi] || (QT.qsize[qi] / d) < CFG.theta) {
          var f = kr * wi * qm / d;
          p.vx += (dx / d) * f; p.vy += (dy / d) * f;
        } else {
          var k = qi * 4;
          if (QT.kids[k]     >= 0) bhStack[sp++] = QT.kids[k];
          if (QT.kids[k + 1] >= 0) bhStack[sp++] = QT.kids[k + 1];
          if (QT.kids[k + 2] >= 0) bhStack[sp++] = QT.kids[k + 2];
          if (QT.kids[k + 3] >= 0) bhStack[sp++] = QT.kids[k + 3];
        }
      }
    }
  }

  /* --- FA2 attraction: f = d^2 / ka, distributed by degree --- */
  function fa2Attraction() {
    var ka = FA2.ka;
    for (var i = 0; i < links.length; i++) {
      var l = links[i], s = l.source, t = l.target;
      var dx = t.x - s.x, dy = t.y - s.y;
      var d2 = dx * dx + dy * dy;
      if (d2 < 1e-4) continue;
      var d = Math.sqrt(d2);
      /* v7: LinLog attraction is log(1+d) (Noack 2005), not d^2. Long edges
         pull far less than under normal FA2, so clusters stay tight and the
         bridges between them stretch -- that is the character LinLog is
         chosen for. Repulsion keeps its 1/d kernel in both modes. */
      var fBase = FA2.linLog ? Math.log(1 + d) : (d2 / ka);
      var ux = dx / d, uy = dy / d;
      /* outbound attraction distribution: a hub pulls its neighbours harder
         than a leaf pulls the hub, which keeps hubs central */
      var ws = FA2.outbound ? (s.degree + 1) / (s.degree + t.degree + 2) : 0.5;
      var wt = 1 - ws;
      /* v9: Dissuade Hubs. Gephi divides the attraction a node receives by
         (1 + its own degree). Applied per endpoint rather than scaling the
         pair force globally, so the pair stays symmetric when the flag is off
         and the hub's own pull is the only thing that shrinks when it is on. */
      var fs = FA2.dissuadeHubs ? fBase / (1 + s.degree) : fBase;
      var ft = FA2.dissuadeHubs ? fBase / (1 + t.degree) : fBase;
      if (s.fx == null) { s.vx += ux * fs * ws; s.vy += uy * fs * ws; }
      if (t.fx == null) { t.vx -= ux * ft * wt; t.vy -= uy * ft * wt; }
    }
  }

  /* --- FA2 gravity: f = kg * (deg+1) * distance-to-centre --- */
  function fa2Gravity() {
    if (!N) return;
    var cx = width / 2, cy = height / 2, kg = FA2.kg;
    for (var i = 0; i < N; i++) {
      var p = nodes[i];
      if (p.fx != null) continue;
      var dx = cx - p.x, dy = cy - p.y;
      var d = Math.sqrt(dx * dx + dy * dy) || 1;
      /* v9: Gephi's two gravity modes.
         strongGravity  f = kg * (degree + 1)  — no distance term, so a hub is
                        held as hard at the edge as at the centre and the graph
                        stays compact around its hubs.
         plain          f = kg * d             — the pull grows with distance,
                        which lets communities drift apart.

         The plain mode is divided by a reference radius. Gephi works in a
         normalised coordinate space where the same `gravity` constant is
         meaningful in both modes; here the canvas is 1200x800, so an
         un-normalised kg*d is ~300x stronger than kg*(deg+1) at a typical
         distance. Measured effect of leaving it un-normalised: the per-tick
         displacement pinned at its 20px clamp and the layout never settled
         (4000/4000 ticks, 59s). Normalising restores the same force magnitude
         at a typical distance while keeping the \"grows with distance\" shape. */
      var f = FA2.strongGravity
        ? kg * (p.degree + 1)
        : kg * d / 300;
      p.vx += (dx / d) * f; p.vy += (dy / d) * f;
    }
  }

  /* --- FA2 adaptive speed (Gephi's ForceAtlas2.java, transcribed) ---
     The first draft used `speed = 0.1 + sqrt(targetSpeed)`, which is not what
     Gephi does and made the layout explode: a large traction/swinging ratio
     produced a large speed, which produced a larger swing, which produced a
     larger speed. Gephi's speed is a plain ratio, and its stability comes from
     `speedEfficiency` halving whenever the system is swinging more than twice
     as hard as it is actually moving. */
  function fa2AdaptiveSpeed() {
    fa2Ensure();
    var totalSwinging = 0, totalTraction = 0, i;
    for (i = 0; i < N; i++) {
      var p = nodes[i];
      var dx = p.vx, dy = p.vy;
      var ox = FA2.prevDx[i], oy = FA2.prevDy[i];
      var sw = Math.sqrt((dx - ox) * (dx - ox) + (dy - oy) * (dy - oy));
      var tr = Math.sqrt((dx + ox) * (dx + ox) + (dy + oy) * (dy + oy));
      totalSwinging += p.mass * sw;
      totalTraction += p.mass * tr;
      FA2.prevDx[i] = dx;
      FA2.prevDy[i] = dy;
    }
    FA2.swinging = totalSwinging;
    FA2.traction = totalTraction;

    var n = Math.max(1, N);
    var estimated = 0.05 * Math.sqrt(n);
    var minJT = Math.sqrt(estimated);
    var maxJT = 10;
    var jt = FA2.jitterTolerance *
             Math.max(minJT, Math.min(maxJT, estimated * totalTraction / (n * n)));

    var minSpeedEfficiency = 0.05;
    if (totalTraction > 0 && totalSwinging / totalTraction > 2.0) {
      if (FA2.speedEfficiency > minSpeedEfficiency) FA2.speedEfficiency *= 0.5;
      jt = Math.max(jt, FA2.jitterTolerance);
    }

    var targetSpeed = totalSwinging > 0
      ? jt * FA2.speedEfficiency * totalTraction / totalSwinging
      : 0;

    if (totalSwinging > FA2.jitterTolerance * totalTraction) {
      if (FA2.speedEfficiency < 1.0) FA2.speedEfficiency *= 1.3;
    }

    FA2.speed = Math.min(FA2.maxStep, Math.max(0, targetSpeed));
    return FA2.speed;
  }

  function fa2Integrate(speed) {
    var lim = FA2.maxCoord;
    var maxDisp = FA2.maxDisp;
    for (var i = 0; i < N; i++) {
      var p = nodes[i];
      if (p.fx != null) { p.x = p.fx; p.y = p.fy; p.vx = 0; p.vy = 0; continue; }
      var dx = p.vx * speed, dy = p.vy * speed;
      /* v6: clamp the per-tick displacement. FA2's attraction is d^2, so a
         node that is momentarily far from its neighbours gets a huge pull; the
         adaptive speed damps the average but not the outlier. Clamping the
         step is what keeps the layout from oscillating apart. */
      var d = Math.sqrt(dx * dx + dy * dy);
      if (d > maxDisp) { var s = maxDisp / d; dx *= s; dy *= s; }
      p.x += dx;
      p.y += dy;
      if (!(p.x > -lim && p.x < lim)) p.x = p.x > 0 ? lim : -lim;
      if (!(p.y > -lim && p.y < lim)) p.y = p.y > 0 ? lim : -lim;
      p.vx = 0; p.vy = 0;          // FA2 accumulates force, not velocity
    }
  }

  /* ==========================================================
     4h. MULTI-THREADED REPULSION  (v7)
     ------------------------------------------------------------------
     Only the repulsion pass is parallelised. It is the one part of FA2 that
     is a pure function of all positions, so it splits by target node with no
     reduction race: worker k owns nodes [from,to) and returns their forces
     already summed over every node. Attraction, gravity, the adaptive speed
     and integration all stay here — they are cheap and they need the whole
     graph in one place anyway.

     WHY MESSAGE-PASSING, NOT SharedArrayBuffer
     The static host sends no COOP/COEP headers, so `SharedArrayBuffer` is
     undefined there. Transferables work everywhere, so buffers are MOVED back
     and forth and recycled: steady state allocates nothing per tick.

     FAILURE POLICY
     Any sub-worker error, or a graph that is too small to be worth the
     round-trip, drops the engine back to single-threaded for the rest of the
     session. A layout engine that is slower must never become a layout engine
     that is broken.
     ========================================================== */
  var MT = {
    active: false,       // sub-workers are up and being used
    broken: false,       // tried and failed; never retry this session
    k: 0,
    transport: null,     // v9: 'sab' | 'xfer'
    workers: [],
    ready: 0,
    seq: 0,
    pending: 0,
    forces: null,        // k slots of {from,to,arr}
    posBuf: [],          // recycled position buffers, one per worker
    sab: null,           // v9: { ctrl: Int32Array, pos: Float32Array, vel: Float32Array }
    massArr: null,
    inFlight: false
  };

  /* Float/Int32 views over one 4-byte buffer: the only way to publish a float
     through Atomics, which needs an integer array. */
  var SAB_F = new Float32Array(1);
  var SAB_I = new Int32Array(SAB_F.buffer);

  /* SharedArrayBuffer only exists when the page is cross-origin isolated
     (COOP: same-origin + COEP). Checked per call rather than cached, because a
     service worker that adds the headers can make it appear after load. */
  function sabAvailable() {
    /* v9 BUG FIX: `typeof SharedArrayBuffer === 'function'` is NOT enough.
       Chromium keeps the constructor defined on a non-cross-origin-isolated
       page (so that SABs received over postMessage still work), but calling
       `new SharedArrayBuffer(n)` throws a SecurityError. The first v9 CI run
       proved it: the plain (non-isolated) run chose the 'sab' transport and
       reported active:true, so the fallback path was never exercised.
       Isolation is the actual precondition, and `crossOriginIsolated` is the
       only reliable way to ask for it from inside a worker. */
    return IS_WORKER &&
           self.crossOriginIsolated === true &&
           typeof SharedArrayBuffer === 'function' &&
           typeof Atomics === 'object' && Atomics !== null &&
           typeof Atomics.wait === 'function';
  }

  function mtPreferSab() {
    if (FA2.transport === 'xfer') return false;
    return sabAvailable();
  }

  function mtCanRun() {
    return IS_WORKER && typeof Worker === 'function' && !MT.broken && N > 400;
  }

  /* Allocate the shared region. Layout, one buffer each so the views stay
     simple:
       ctrl  Int32Array(8)   [0]=generation [1]=done [2]=quit
                             [5]=kr bits [6]=theta bits
       pos   Float32Array(N*2)   read-only for workers during a generation
       vel   Float32Array(N*2)   worker k writes rows [from,to) only
     vel is fully overwritten every generation, so it never needs zeroing. */
  function mtSabAlloc(k) {
    var ctrl = new SharedArrayBuffer(8 * 4);
    var pos = new SharedArrayBuffer(N * 2 * 4);
    var vel = new SharedArrayBuffer(N * 2 * 4);
    MT.sab = {
      ctrlBuf: ctrl, posBuf: pos, velBuf: vel,
      ctrl: new Int32Array(ctrl),
      pos: new Float32Array(pos),
      vel: new Float32Array(vel)
    };
    Atomics.store(MT.sab.ctrl, 0, 0);
    Atomics.store(MT.sab.ctrl, 1, 0);
    Atomics.store(MT.sab.ctrl, 2, 0);
    Atomics.store(MT.sab.ctrl, 3, k);
  }

  /* Spawn k sub-workers. Returns true when all of them have handshaken. */
  function mtSpawn(k, cb) {
    if (!mtCanRun()) { cb(false); return; }
    /* never more slices than nodes: an empty slice would never bump `done` */
    if (k > N) k = N;
    if (MT.active && MT.k === k) { cb(true); return; }

    mtStop();

    var useSab = mtPreferSab();
    var mass = new Array(N);
    var deg = new Array(N);
    for (var i = 0; i < N; i++) {
      mass[i] = nodes[i].mass || 1;
      /* v9: the FA2 force weight is (degree+1), not mass — see the note in
         fa2-thread.js. Both are shipped so the sub-worker can accumulate cell
         mass and weight the force correctly. */
      deg[i] = (nodes[i].degree || 0) + 1;
    }

    var spawned = 0, ok = true, finished = false;
    MT.k = k;
    MT.ready = 0;
    MT.forces = [];
    MT.transport = useSab ? 'sab' : 'xfer';
    MT.degArr = deg;          // xfer path re-sends it with every slice

    if (useSab) {
      /* second line of defence: even with crossOriginIsolated true, an
         allocation can fail (memory pressure, a future policy change). Any
         throw must demote this spawn to the transferables transport rather
         than leave MT half-built. */
      try { mtSabAlloc(k); } catch (e) { useSab = false; MT.transport = 'xfer'; }
    }

    /* v9 BUG FIX: v7/v8 called this once after the spawn loop, where
       `spawned === k` is already true but not a single 'ready' has come back
       yet (the handshake is asynchronous). MT.active was therefore computed as
       false on every single attempt, mtStop() tore the fresh workers down, and
       the engine silently fell back to single-threaded for the whole session.
       Every "MT" number reported before v9 was the sync fallback wearing an MT
       label. The completion test must be `ready === k`, and it must be driven
       by the handshake, not by the loop that sent it. */
    function finish() {
      if (finished) return;
      if (!ok) { finished = true; MT.broken = true; mtStop(); cb(false); return; }
      if (MT.ready !== k) return;          // still waiting for handshakes
      finished = true;
      MT.active = true;
      cb(true);
    }

    for (var w = 0; w < k; w++) {
      var sub;
      try {
        /* relative to THIS worker's own URL, so the file must sit beside it */
        sub = new Worker('fa2-thread.js');
      } catch (e) { ok = false; break; }

      (function (wi, wo) {
        wo.onmessage = function (e) {
          var m = e.data || {};
          if (m.type === 'ready') {
            MT.ready++;
            finish();
            return;
          }
          if (m.type === 'forces') {
            MT.pending--;
            if (m.positions) MT.posBuf[wi] = m.positions;   // recycle
            if (m.forces && MT.forces[wi]) MT.forces[wi].arr = m.forces;
            if (MT.pending === 0 && MT.onGather) {
              var g = MT.onGather;
              MT.onGather = null;
              g(true);
            }
          }
        };
        wo.onerror = function () {
          ok = false;
          MT.broken = true;
          if (MT.onGather) { var g2 = MT.onGather; MT.onGather = null; g2(false); }
        };
        if (useSab && MT.sab) {
          wo.postMessage({
            type: 'sabInit',
            ctrl: MT.sab.ctrlBuf, pos: MT.sab.posBuf, vel: MT.sab.velBuf,
            n: N, mass: mass, deg: deg, k: k, slot: wi
          });
        } else {
          wo.postMessage({ type: 'init', n: N, mass: mass, deg: deg, cells: wi });
        }
        MT.workers.push(wo);
        spawned++;
      })(w, sub);
    }
    if (!ok) { MT.broken = true; mtStop(); cb(false); return; }
    /* covers a handshake that somehow completed before the loop ended */
    finish();
  }

  function mtStop() {
    /* Signal quit first so a shared-memory worker parked in Atomics.wait sees
       it and returns on its own, instead of being killed mid-write. Then
       terminate anyway: the loop polls with a 200ms tick, so a terminate right
       after the notify is still safe (nothing is half-written that anybody
       reads — the parent owns the buffers and drops them below). */
    if (MT.sab) {
      try {
        Atomics.store(MT.sab.ctrl, 2, 1);
        Atomics.add(MT.sab.ctrl, 0, 1);
        Atomics.notify(MT.sab.ctrl, 0);
        Atomics.notify(MT.sab.ctrl, 1);
      } catch (e) {}
    }
    for (var i = 0; i < MT.workers.length; i++) {
      try { MT.workers[i].postMessage({ type: 'bye' }); } catch (e) {}
      try { MT.workers[i].terminate(); } catch (e) {}
    }
    MT.workers = [];
    MT.active = false;
    MT.pending = 0;
    MT.onGather = null;
    MT.inFlight = false;
    MT.sab = null;
  }

  /* SAB dispatch: publish, notify, block until every slice is done.
     Blocking is what removes the per-tick event-loop round trip — the parent
     thread is parked in the kernel instead of waking up K times. The wait has
     a deadline so a worker that never comes back degrades to single-threaded
     instead of hanging the graph. */
  function mtDispatchSab(cb) {
    var sab = MT.sab;
    if (!MT.active || !sab) { cb(false); return; }

    var kr = (FA2.linLog ? FA2.krLinLog : FA2.kr) / Math.max(1, N);
    var theta = CFG.theta;
    var ctrl = sab.ctrl, pos = sab.pos, vel = sab.vel;

    for (var i = 0; i < N; i++) {
      pos[i * 2] = nodes[i].x;
      pos[i * 2 + 1] = nodes[i].y;
    }

    /* publish params as float BITS through Atomics: a plain Float32Array
       write is not guaranteed visible before the generation bump */
    SAB_F[0] = kr;   Atomics.store(ctrl, 5, SAB_I[0]);
    SAB_F[0] = theta; Atomics.store(ctrl, 6, SAB_I[0]);

    Atomics.store(ctrl, 1, 0);                 /* reset done counter */
    Atomics.add(ctrl, 0, 1);                   /* new generation     */
    Atomics.notify(ctrl, 0);                   /* wake every waiter  */

    var k = MT.k;
    var deadline = Date.now() + 250;           /* a 250ms tick is already dead */
    while (Atomics.load(ctrl, 1) < k) {
      var left = deadline - Date.now();
      if (left <= 0) { cb(false); return; }
      Atomics.wait(ctrl, 1, Atomics.load(ctrl, 1), left > 20 ? 20 : left);
    }

    /* exclusive rows: assign, do not accumulate */
    for (var t = 0; t < N; t++) {
      var p = nodes[t];
      p.vx = vel[t * 2];
      p.vy = vel[t * 2 + 1];
    }
    cb(true);
  }

  /* Fan the repulsion out. `cb(ok)` fires when every slice is back. */
  function mtDispatch(cb) {
    if (MT.transport === 'sab') { mtDispatchSab(cb); return; }

    var k = MT.k;
    if (!MT.active || !k) { cb(false); return; }

    var kr = (FA2.linLog ? FA2.krLinLog : FA2.kr) / Math.max(1, N);
    var theta = CFG.theta;
    var per = Math.ceil(N / k);

    MT.seq++;
    var id = MT.seq;
    MT.pending = k;
    MT.onGather = function (okAll) {
      if (!okAll) { cb(false); return; }
      /* sum the slices into the live node velocities */
      for (var w = 0; w < k; w++) {
        var slot = MT.forces[w];
        if (!slot || !slot.arr) { cb(false); return; }
        var arr = slot.arr, n = arr.length / 2;
        for (var i = 0; i < n; i++) {
          var p = nodes[slot.from + i];
          if (!p) continue;
          p.vx += arr[i * 2];
          p.vy += arr[i * 2 + 1];
        }
      }
      cb(true);
    };

    for (var w2 = 0; w2 < k; w2++) {
      var from = w2 * per;
      var to = Math.min(N, from + per);
      if (from >= to) { MT.pending--; continue; }

      var buf = MT.posBuf[w2];
      if (!buf || buf.length < N * 2) buf = new Float32Array(N * 2);
      for (var i2 = 0; i2 < N; i2++) {
        buf[i2 * 2] = nodes[i2].x;
        buf[i2 * 2 + 1] = nodes[i2].y;
      }
      MT.forces[w2] = MT.forces[w2] || {};
      MT.forces[w2].from = from;
      MT.forces[w2].to = to;

      try {
        MT.workers[w2].postMessage({
          type: 'slice', id: id, n: N, from: from, to: to,
          positions: buf, kr: kr, theta: theta, deg: MT.degArr
        }, [buf.buffer]);
      } catch (e) {
        MT.broken = true;
        cb(false);
        return;
      }
    }

    if (MT.pending === 0) { var g = MT.onGather; MT.onGather = null; g(true); }
  }

  /* Everything after the repulsion pass, shared by the single- and
     multi-threaded paths so the two can never drift apart. */
  function fa2AfterForces() {
    fa2Attraction();
    fa2Gravity();
    var speed = fa2AdaptiveSpeed();
    /* v6: a cooling factor on top of the adaptive speed. Gephi relies on the
       adaptive speed alone, but that only damps oscillation — it does not
       guarantee the layout stops, because the d^2 attraction keeps nudging
       nodes forever. A slow geometric decay (0.995/tick) makes the step shrink
       monotonically, so the layout provably converges. */
    FA2.cooling = Math.max(0.02, FA2.cooling * 0.998);
    fa2Integrate(speed * FA2.cooling);
    resolveCollisions();

    /* FA2 has no alpha. We synthesise one from the actual per-tick movement:
       when the mean displacement falls below a fraction of a pixel the layout
       has stopped moving, which is the only definition of "settled" that
       matters. The earlier version used swinging/traction, but that ratio
       stays high while the graph is still slowly drifting, so it never
       reported done. */
    var moved = 0, i;
    var seeded = 0;
    for (i = 0; i < N; i++) {
      var p = nodes[i];
      /* v6: on the very first tick __px is undefined, so the "movement" was
         measured as 0 and the layout reported settled after one tick. Seed it
         from the pre-integration position instead, and never report done on a
         tick where any node was still being seeded. */
      if (p.__px == null) { p.__px = p.x; p.__py = p.y; seeded++; continue; }
      var dx = p.x - p.__px;
      var dy = p.y - p.__py;
      moved += Math.sqrt(dx * dx + dy * dy);
      p.__px = p.x; p.__py = p.y;
    }
    if (seeded) return { alpha: 1, done: false };
    var meanMove = N ? moved / N : 0;
    /* map mean movement to a 0..1 alpha so the shared progress/end protocol
       and the UI keep working: 1px/tick -> ~0.5, 0.25px/tick -> ~0.12 */
    alpha = Math.max(0, Math.min(1, meanMove / 2));
    /* v6: 0.25px/tick mean movement is visually stationary at any zoom the
       user will actually use. 0.05 was so strict that a 1200-node graph never
       reported done inside 4000 ticks even though it had stopped moving. */
    if (meanMove < 0.25) {
      alpha = 0;
      return { alpha: 0, done: true };
    }
    return { alpha: alpha, done: false };
  }

  /* Synchronous FA2 tick: repulsion on this thread, then the shared tail. */
  function fa2StepSync() {
    if (!N) return { alpha: 0, done: true };
    fa2Repulsion();
    return fa2AfterForces();
  }

  function zeroForces() {
    for (var i = 0; i < N; i++) { nodes[i].vx = 0; nodes[i].vy = 0; }
  }

  /* Async FA2 tick. Falls back to the synchronous path whenever the
     sub-workers are unavailable, so callers never have to special-case it.
     With the SAB transport the tick is actually synchronous under the hood
     (it blocks on the workers), so `cb` still fires exactly once either way. */
  function fa2StepAsync(cb) {
    if (!N) { cb({ alpha: 0, done: true }); return; }
    if (!(FA2.threads > 1) || ENGINE !== 'fa2') { cb(fa2StepSync()); return; }

    /* First async tick spawns the sub-workers; the tick after the handshake
       starts using them. Spawning is inside the tick rather than at reset so
       a graph that never runs FA2-multi never pays for the workers. */
    if (!MT.active && !MT.broken && !MT.workers.length) {
      mtSpawn(FA2.threads, function (ok) {
        if (!ok) { cb(fa2StepSync()); return; }
        fa2StepAsync(cb);
      });
      return;
    }
    if (!MT.active || MT.broken) { cb(fa2StepSync()); return; }

    zeroForces();                 // the slices accumulate into vx/vy

    /* The SAB path blocks with its own deadline, so an outer setTimeout guard
       would only fire after the tick had already given up. */
    var sabPath = MT.transport === 'sab';
    var finished = false;
    var guard = sabPath ? null : setTimeout(function () {
      if (finished) return;
      finished = true;
      MT.broken = true;
      mtStop();
      zeroForces();
      cb(fa2StepSync());
    }, 8000);

    mtDispatch(function (ok) {
      if (finished) return;
      finished = true;
      if (guard) clearTimeout(guard);
      if (!ok) {
        /* a partial sum may already be in vx/vy — reset before redoing it */
        MT.broken = true;
        mtStop();
        zeroForces();
        cb(fa2StepSync());
        return;
      }
      cb(fa2AfterForces());
    });
  }

  /* ==========================================================
     5. ONE TICK + ALPHA DECAY
     ========================================================== */
  function stepOnceRaw() {
    if (!N) return { alpha: 0, done: true };
    if (ENGINE === 'fa2') return fa2StepSync();

    applyRepulsion();
    applyLinks();
    applyGravity();
    integrate();
    resolveCollisions();

    alpha += (alphaTarget - alpha) * CFG.alphaDecay;

    if (alpha < CFG.alphaMin && Math.abs(alpha - alphaTarget) < CFG.alphaMin) {
      alpha = alphaTarget;
      return { alpha: 0, done: true };
    }
    return { alpha: alpha, done: false };
  }

  function stepOnce() {
    var __t = performance.now();
    var __r = stepOnceRaw();
    var __d = performance.now() - __t;
    __tickMs.push(__d);
    var w = __w();
    if (w) { w.tick.push(__d); w.ticks++; }
    return __r;
  }

  /* ==========================================================
     6. SIMPLIFIED-VIEW RULE
     ========================================================== */
  function summary() {
    var avg = N ? (links.length * 2 / N) : 0;
    var why = [];
    if (N > CFG.simpleNodes) why.push('nodes');
    if (links.length > CFG.simpleEdges) why.push('edges');
    if (avg > CFG.simpleDegree) why.push('degree');
    return {
      simplified: why.length > 0,
      reasons: why,
      nodeCount: N,
      edgeCount: links.length,
      avgDegree: Math.round(avg * 100) / 100
    };
  }

  /* ==========================================================
     7. RENDERER  (runs here when an OffscreenCanvas is attached)
     ========================================================== */
  function attachCanvas(off, payload) {
    /* B4: validate before touching getContext. A bad payload used to throw
       inside the worker, which surfaced as an uncaught error and left the
       main thread with a transferred canvas it could never draw on. */
    if (!off || typeof off.getContext !== 'function') return false;
    canvas = off;
    try {
      ctx = canvas.getContext('2d', { alpha: true });
    } catch (e) {
      ctx = null;
    }
    dpr = payload.dpr || 1;
    width = payload.width || width;
    height = payload.height || height;
    if (payload.labelMinZoom != null) labelMinZoom = payload.labelMinZoom;
    hasCanvas = !!ctx;
    if (hasCanvas) {
      /* A2: an OffscreenCanvas 2d context can be lost (GPU reset, memory
         pressure, mobile backgrounding). Without these handlers the ctx
         reference goes stale and draw() silently paints nothing while the
         simulation keeps running — the graph looks frozen. */
      try {
        canvas.addEventListener('contextlost', function (e) {
          if (e && e.preventDefault) e.preventDefault();   // allow restore
          hasCanvas = false;
          global.postMessage({ type: 'contextlost' });
        });
        canvas.addEventListener('contextrestored', function () {
          try { ctx = canvas.getContext('2d', { alpha: true }); } catch (err) { ctx = null; }
          hasCanvas = !!ctx;
          if (hasCanvas) { sizeCanvas(); draw(); }
          global.postMessage({ type: 'contextrestored', ok: hasCanvas });
        });
      } catch (e) { /* older engines: no context-loss events, nothing to do */ }
      sizeCanvas();
    }
    return hasCanvas;
  }

  function sizeCanvas() {
    if (!canvas) return;
    canvas.width  = Math.max(1, Math.round(width  * dpr));
    canvas.height = Math.max(1, Math.round(height * dpr));
  }

  /* G2: measureText is text shaping — expensive, and the font is constant, so
     the width of a given label never changes. Cache it. */
  function labelWidth(text) {
    var w = labelWidths.get(text);
    if (w === undefined) {
      w = ctx.measureText(text).width;
      if (labelWidths.size > 4000) labelWidths.clear();
      labelWidths.set(text, w);
    }
    return w;
  }

  function drawRaw() {
    if (!hasCanvas) return;
    drawCount++;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, width, height);

    /* dot grid, so panning is visible even on an empty canvas */
    ctx.fillStyle = 'rgba(16,24,16,.055)';
    var step = 26 * camera.k;
    if (step > 9) {
      var ox = camera.x % step, oy = camera.y % step;
      for (var gx = ox; gx < width; gx += step) {
        for (var gy = oy; gy < height; gy += step) {
          ctx.fillRect(gx, gy, 1.2, 1.2);
        }
      }
    }

    if (!N) return;

    /* G6: one summary per draw, reused by the 'first' message below */
    var s = summary();

    ctx.save();
    ctx.translate(camera.x, camera.y);
    ctx.scale(camera.k, camera.k);

    /* edges — hidden in simplified view, which is the whole point */
    if (!s.simplified) {
      ctx.strokeStyle = 'rgba(27,131,84,.22)';
      ctx.lineWidth = 1 / camera.k;
      ctx.beginPath();
      for (var i = 0; i < links.length; i++) {
        var a = links[i].source, b = links[i].target;
        ctx.moveTo(a.x, a.y);
        ctx.lineTo(b.x, b.y);
      }
      ctx.stroke();
    }

    /* nodes */
    var labels = [];
    for (var n = 0; n < N; n++) {
      var p = nodes[n];
      var hub = p.degree > 3;

      ctx.beginPath();
      ctx.arc(p.x, p.y, p.radius, 0, Math.PI * 2);
      ctx.fillStyle = hub ? '#146b44' : '#d3e8d6';
      ctx.fill();
      ctx.lineWidth = 1.2 / camera.k;
      ctx.strokeStyle = hub ? '#0f3d29' : '#9ec7ac';
      ctx.stroke();

      if (camera.k >= labelMinZoom && p.label) {
        labels.push({ x: p.x, y: p.y, r: p.radius, text: p.label, hub: hub, deg: p.degree });
      }
    }

    /* G2: label placement.
       Old: every label measured every frame, then an O(L^2) AABB scan — at
       1200 labels that is ~1.4M comparisons per frame and a measureText call
       per label, which is why zooming in stuttered.
       New: (a) widths cached, (b) hard cap on how many labels we even try,
       (c) placed boxes bucketed into a 64px spatial hash so each candidate
       only tests its 3x3 neighbourhood. */
    if (labels.length) {
      if (labels.length > CFG.labelCap) {
        /* hubs first, then by degree — the labels worth keeping */
        labels.sort(function (a, b) {
          if (a.hub !== b.hub) return a.hub ? -1 : 1;
          return b.deg - a.deg;
        });
        labels.length = CFG.labelCap;
      }

      ctx.font = '600 11px -apple-system,BlinkMacSystemFont,"Segoe UI",Inter,sans-serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'top';

      var CELL = 64;
      var buckets = new Map();
      var placedCount = 0;

      for (var L = 0; L < labels.length; L++) {
        var lb = labels[L];
        if (!lb.hub && labels.length > 60 && placedCount > 60) continue;   // declutter
        var tw = labelWidth(lb.text);
        var box = { x: lb.x - tw / 2 - 2, y: lb.y + lb.r + 5, w: tw + 4, h: 14 };

        var bx0 = Math.floor(box.x / CELL), by0 = Math.floor(box.y / CELL);
        var bx1 = Math.floor((box.x + box.w) / CELL), by1 = Math.floor((box.y + box.h) / CELL);
        var clash = false;
        for (var cx2 = bx0; cx2 <= bx1 && !clash; cx2++) {
          for (var cy2 = by0; cy2 <= by1 && !clash; cy2++) {
            var bucket = buckets.get(cellKey(cx2, cy2));
            if (!bucket) continue;
            for (var p2 = 0; p2 < bucket.length; p2++) {
              var q2 = bucket[p2];
              if (box.x < q2.x + q2.w && box.x + box.w > q2.x &&
                  box.y < q2.y + q2.h && box.y + box.h > q2.y) { clash = true; break; }
            }
          }
        }
        if (clash) continue;

        for (var cx3 = bx0; cx3 <= bx1; cx3++) {
          for (var cy3 = by0; cy3 <= by1; cy3++) {
            var kk = cellKey(cx3, cy3);
            var bb = buckets.get(kk);
            if (!bb) { bb = []; buckets.set(kk, bb); }
            bb.push(box);
          }
        }
        placedCount++;

        ctx.fillStyle = 'rgba(255,255,255,.9)';
        ctx.fillRect(box.x, box.y - 1, box.w, box.h);
        ctx.fillStyle = lb.hub ? '#0f3d29' : '#4a514a';
        ctx.fillText(lb.text, lb.x, box.y);
      }
    }

    ctx.restore();

    /* Tell the main thread the first frame is on screen. Without this the
       main thread has no way to measure first paint, because it never learns
       that anything was drawn. Sent once per draw-chain. */
    if (!firstSent) {
      firstSent = true;
      global.postMessage({ type: 'first', alpha: alpha, nodeCount: s.nodeCount,
                           edgeCount: s.edgeCount, avgDegree: s.avgDegree,
                           simplified: s.simplified, reasons: s.reasons,
                           drawCount: drawCount });
    }
  }

  /* hit test in GRAPH coordinates — the main thread converts pointer -> graph
     using the camera it owns, so no positions ever cross the boundary. */
  function hitTest(gx, gy) {
    var best = -1, bestD = Infinity;
    for (var i = 0; i < N; i++) {
      var p = nodes[i];
      var dx = p.x - gx, dy = p.y - gy;
      var d = Math.sqrt(dx * dx + dy * dy);
      var reach = p.radius + 10 / camera.k;
      if (d < reach && d < bestD) { bestD = d; best = i; }
    }
    return best;
  }

  /* ==========================================================
     8. ZERO-COPY SNAPSHOT  (only for the no-canvas worker mode)
     ========================================================== */
  function snapshot() {
    var buf = pool.pop();
    if (!buf || buf.byteLength < N * 8) buf = new ArrayBuffer(N * 8);
    var f32 = new Float32Array(buf, 0, N * 2);
    for (var i = 0; i < N; i++) {
      f32[i * 2]     = nodes[i].x;
      f32[i * 2 + 1] = nodes[i].y;
    }
    return buf;
  }

  /* ==========================================================
     9. WORKER LOOP + MESSAGE PROTOCOL
     ========================================================== */
  function loop() {
    /* single-chain guard: never let two tick chains run at once */
    if (timer) { clearTimeout(timer); timer = null; }
    if (!running || paused || !N) return;

    /* v7: the multi-threaded FA2 tick is asynchronous (it waits for the
       sub-workers). A ticket guards against a reply that arrives after a
       kick/pause/stop has already started a newer chain — without it two
       chains could interleave and the physics would run twice per frame,
       exactly the bug N4 fixed for the main-thread loop. */
    if (ENGINE === 'fa2' && MT.active && FA2.threads > 1) {
      var ticket = ++tickTicket;
      fa2StepAsync(function (r) {
        if (ticket !== tickTicket) return;   // superseded
        if (timer) { clearTimeout(timer); timer = null; }
        afterStep(r);
      });
      return;
    }

    afterStep(stepOnce());
  }

  function afterStep(r) {
    if (!running || paused) return;
    /* ---- BENCH: frame accounting ---- */
    var __now = performance.now();
    if (__lastFrameAt) {
      var __gap = __now - __lastFrameAt;
      __frameMs.push(__gap);
      if (__gap > 33.34) __dropped++;
    }
    __lastFrameAt = __now;
    __frameCount++;
    var s = summary();

    if (hasCanvas) {
      /* ---- OffscreenCanvas path: draw here, post nothing per tick ---- */
      var __w0 = performance.now();
      draw();
      tickTotal++;
      if (performance.now() - __w0 > 16.67) __longFrames++;

      /* A throttled 'progress' message (~4/s) so the main thread can show
         alpha/TPS. This is the ONLY per-tick traffic and it carries no
         positions — 4 small objects per second, not 60 buffers. */
      var nowMs = Date.now();
      if (!progressAt) progressAt = nowMs;
      if (nowMs - progressAt >= 250) {
        global.postMessage({ type: 'progress', alpha: Math.round(alpha * 1e4) / 1e4,
                             ticks: tickTotal, nodeCount: s.nodeCount,
                             edgeCount: s.edgeCount, avgDegree: s.avgDegree,
                             simplified: s.simplified, reasons: s.reasons,
                             drawCount: drawCount,
                             perf: __perf() });
        progressAt = nowMs;
        tickTotal = 0;
      }

      if (r.done) {
        running = false;
        if (__settleMs == null && __settleStart) __settleMs = performance.now() - __settleStart;
        global.postMessage({ type: 'end', alpha: 0, nodeCount: s.nodeCount,
                             edgeCount: s.edgeCount, avgDegree: s.avgDegree,
                             simplified: s.simplified, reasons: s.reasons,
                             drawCount: drawCount, perf: __perf() });
        return;
      }
      timer = setTimeout(loop, CFG.tickMs);
      return;
    }

    /* ---- legacy path: positions to the main thread, which draws ---- */
    /* N6: `hasCanvas` is false both when no canvas was ever attached AND when
       an attached canvas lost its context. In the second case the main thread
       is in offscreen mode and ignores `tick` entirely, so posting 60
       messages/s plus 60 transferred buffers per second is pure waste while
       the GPU is resetting. Only the true no-canvas worker mode posts. */
    if (canvas) {
      timer = setTimeout(loop, CFG.tickMs);
      return;
    }
    var buf = snapshot();
    global.postMessage({
      type: r.done ? 'end' : 'tick',
      alpha: Math.round(r.alpha * 1e4) / 1e4,
      nodeCount: s.nodeCount,
      edgeCount: s.edgeCount,
      avgDegree: s.avgDegree,
      simplified: s.simplified,
      reasons: s.reasons,
      positions: buf
    }, [buf]);                                  // <- transferred, not copied
    if (r.done) { running = false; return; }
    timer = setTimeout(loop, CFG.tickMs);
  }

  function draw(__src) {
    if (!hasCanvas) return;
    var __t = performance.now();
    drawRaw();
    var __d = performance.now() - __t;
    __drawMs.push(__d);
    var w = __w();
    if (w) {
      w.draw.push(__d);
      var __nf = performance.now();
      if (w.lastFrame) w.frames.push(__nf - w.lastFrame);
      w.lastFrame = __nf;
      if (__src === 'camera') w.cameraDraws++; else w.tickDraws++;
    }
  }

  function __pct(arr, p) {
    if (!arr.length) return 0;
    var a = arr.slice().sort(function (x, y) { return x - y; });
    var i = Math.min(a.length - 1, Math.floor(a.length * p));
    return Math.round(a[i] * 100) / 100;
  }
  function __avg(arr) {
    if (!arr.length) return 0;
    var s = 0; for (var i = 0; i < arr.length; i++) s += arr[i];
    return Math.round(s / arr.length * 100) / 100;
  }
  function __perf() {
    return {
      frames: __frameCount,
      avgFrameMs: __avg(__frameMs),
      p95FrameMs: __pct(__frameMs, 0.95),
      maxFrameMs: __pct(__frameMs, 1),
      avgTickMs: __avg(__tickMs),
      p95TickMs: __pct(__tickMs, 0.95),
      avgDrawMs: __avg(__drawMs),
      p95DrawMs: __pct(__drawMs, 0.95),
      longFrames: __longFrames,
      dropped: __dropped,
      jankPct: __frameCount ? Math.round(__longFrames * 1000 / __frameCount) / 10 : 0,
      settleMs: __settleMs == null ? null : Math.round(__settleMs)
    };
  }

  function kick(a) {
    __settleStart = performance.now(); __settleMs = null;
    paused = false;
    alpha = Math.max(alpha, a);
    alphaTarget = 0;
    running = true;
    firstSent = false;          // a new draw-chain: report its first frame
    progressAt = 0;
    tickTotal = 0;
    if (timer) { clearTimeout(timer); timer = null; }
    loop();
  }

  if (IS_WORKER) {
    self.onmessage = function (e) {
      /* F1: a dedicated worker can only be posted to by its creator, so this
         is belt-and-braces — but it keeps the file safe if it is ever reused
         as a SharedWorker, where any connected port could post. */
      if (e.source && e.source !== self) return;

      var m = e.data || {};
      var p, info;
      switch (m.type) {

        /* ---- liveness probe: the main thread only transfers the canvas to a
               worker that has answered this (E1) ---- */
        case 'ping':
          global.postMessage({ type: 'pong' });
          break;

        /* ---- OffscreenCanvas handshake ---- */
        case 'attach':
          info = attachCanvas(m.canvas, m);
          global.postMessage({ type: 'attached', ok: info, dpr: dpr,
                               width: width, height: height });
          break;

        case 'camera':
          camera.x = m.x; camera.y = m.y; camera.k = m.k;
          /* a pan/zoom frame: the main thread asked for this draw, the sim
             loop did not. Tagged so the window can separate the two. */
          draw('camera');
          break;

        case 'hit': {
          var __h0 = performance.now();
          p = hitTest(m.x, m.y);
          var __w2 = __w();
          if (__w2) __w2.hit.push(performance.now() - __h0);
          global.postMessage({
            type: 'hitResult',
            reqId: m.reqId,
            index: p,
            id: p >= 0 ? nodes[p].id : null
          });
          break;
        }

        /* ---- gesture window control (benchmark/instrument_gesture.py) ---- */
        case 'benchPhase': {
          var __res = m.report ? __closePhase(m.report) : null;
          if (m.name) __openPhase(m.name); else __phase = null;
          global.postMessage({ type: 'benchPhaseResult', report: m.report || null,
                               phase: __phase, paused: paused,
                               running: running, perf: __res });
          break;
        }

        case 'init':
          info = reset(m);
          global.postMessage({ type: 'ready', nodes: info.nodes, links: info.links,
                               alpha: alpha, engine: ENGINE });
          if (hasCanvas) draw();
          if (alpha > CFG.alphaMin) kick(alpha);
          break;

        /* v6: switch layout engine on a live graph. The positions are kept, so
           the graph does not jump — the new engine just takes over the forces
           from where the old one left off. */
        case 'setEngine':
          if (m.engine === 'fa2' || m.engine === 'force') {
            if (m.engine !== ENGINE) {
              ENGINE = m.engine;
              FA2.prevDx = null; FA2.prevDy = null;
              FA2.speedEfficiency = 1; FA2.speed = 1;
            }
            if (m.fa2) {
              for (var fk2 in m.fa2) {
                if (Object.prototype.hasOwnProperty.call(FA2, fk2)) FA2[fk2] = m.fa2[fk2];
              }
            }
            global.postMessage({ type: 'engine', engine: ENGINE });
            if (m.reheat !== false) kick(m.alpha != null ? m.alpha : 0.6);
            else if (hasCanvas) draw();
          }
          break;

        case 'reheat': kick(m.alpha != null ? m.alpha : 0.5); break;

        /* ---- v7: flip LinLog / thread count on the live graph, keeping the
               current positions. This is the toggle the demo uses; it is
               separate from 'setEngine' because it does not change which
               family of forces runs, only their shape and parallelism. ---- */
        case 'setFa2':
          var changed = false;
          if (m.linLog != null && !!m.linLog !== !!FA2.linLog) {
            FA2.linLog = !!m.linLog;
            changed = true;
          }
          if (m.threads != null) {
            var want = Math.max(1, Math.min(8, m.threads | 0));
            if (want !== FA2.threads) { FA2.threads = want; changed = true; }
          }
          FA2.prevDx = null; FA2.prevDy = null;
          FA2.speedEfficiency = 1;
          if (MT.active || MT.workers.length) mtStop();
          MT.broken = false;
          global.postMessage({ type: 'fa2', linLog: FA2.linLog, threads: FA2.threads,
                               mtActive: false });
          if (changed) kick(m.alpha != null ? m.alpha : 0.5);
          else if (hasCanvas) draw();
          break;

        case 'pin':
          p = byId(m.id);
          if (p) { p.fx = m.x; p.fy = m.y; if (!running) kick(0.3); }
          break;

        case 'move':
          p = byId(m.id);
          if (p) { p.fx = m.x; p.fy = m.y; if (hasCanvas && !running) draw(); }
          break;

        case 'unpin':
          p = byId(m.id);
          if (p) { p.fx = null; p.fy = null; kick(0.2); }
          break;

        case 'resize':
          width = m.width; height = m.height;
          if (m.dpr) dpr = m.dpr;
          sizeCanvas();
          draw();
          /* Only re-heat if the layout is actually live. A cached layout is
             painted at alpha 0 and must STAY at 0 — a resize is not a reason
             to start simulating and make the graph drift. */
          if (alpha > CFG.alphaMin) kick(0.3);
          break;

        case 'config':
          if (m.config) {
            for (var key in m.config) {
              if (Object.prototype.hasOwnProperty.call(CFG, key)) CFG[key] = m.config[key];
            }
          }
          kick(0.4);
          break;

        case 'pause':
          paused = true;
          if (timer) { clearTimeout(timer); timer = null; }
          break;

        case 'resume':
          if (paused) { paused = false; if (alpha > CFG.alphaMin) kick(alpha); }
          break;

        case 'recycle':
          if (m.buffer && m.buffer.byteLength) pool.push(m.buffer);
          break;

        /* ---- read the settled layout back out (for IndexedDB caching) ---- */
        case 'dump':
          var dbuf = snapshot();
          global.postMessage({
            type: 'dump',
            reqId: m.reqId,
            ids: nodes.map(function (n) { return n.id; }),
            positions: dbuf,
            alpha: alpha,
            nodeCount: N,
            edgeCount: links.length
          }, [dbuf]);                       // transferred, not copied
          break;

        case 'stop':
          running = false;
          tickTicket++;                 // v7: drop any in-flight async tick
          if (timer) { clearTimeout(timer); timer = null; }
          mtStop();                     // v7: sub-workers must not outlive us
          break;
      }
    };
  }

  /* ==========================================================
     10. PUBLIC SURFACE (used by the main-thread fallback)
     ========================================================== */
  global.ForceCore = {
    isWorker: IS_WORKER,
    config: CFG,
    fa2: FA2,
    reset: reset,
    stepOnce: stepOnce,
    /* v7: the benchmark harness calls this to run a tick that may be
       multi-threaded. It always answers synchronously by falling back when the
       sub-workers are not up, so the tight timing loop stays valid. */
    stepOnceAsync: fa2StepAsync,
    summary: summary,
    mt: function () {
      return {
        active: MT.active, broken: MT.broken, k: MT.k, ready: MT.ready,
        /* v9: which transport actually engaged, and whether the platform
           could offer shared memory at all */
        transport: MT.transport, sab: sabAvailable()
      };
    },
    mtStop: mtStop,
    /* v9: spawn the sub-workers WITHOUT advancing the simulation. The bench
       harness needs the handshake done before it starts timing, and the only
       other way to trigger a spawn (stepOnceAsync) also runs a tick — which
       left every MT run exactly one tick ahead of its single-threaded
       counterpart and made the layouts look different when they were not. */
    mtWarm: function (k, cb) { mtSpawn(k, cb); },
    engine: function (e) {
      if (e === 'fa2' || e === 'force') {
        if (e !== ENGINE) { ENGINE = e; FA2.prevDx = null; FA2.prevDy = null; FA2.speedEfficiency = 1; }
      }
      return ENGINE;
    },
    kick: function (a) { alpha = Math.max(alpha, a == null ? 0.5 : a); alphaTarget = 0; },
    isDone: function () { return alpha <= CFG.alphaMin; },
    nodes: function () { return nodes; },
    links: function () { return links; },
    alpha: function () { return alpha; }
  };

})(typeof self !== 'undefined' ? self : this);