/*!
 * bench-worker.js — A/B(/C/D) benchmark harness for the layout engines.
 *
 * Loads force-worker.js with importScripts() so the physics is EXACTLY the
 * production code (no copy, no drift), then replaces the message handler with
 * a synchronous benchmark protocol. Running the loop here rather than on the
 * main thread is what makes the per-tick numbers meaningful: no rAF, no
 * compositor, no layout, no GC from the page — just stepOnce() in a tight
 * loop with performance.now() around it.
 *
 * ENGINES
 *   force        spring-electrical (d3-force compatible)
 *   fa2          ForceAtlas2, d^2 attraction, Gephi defaults
 *   fa2-linlog   ForceAtlas2, log(1+d) attraction (Noack)
 *   fa2-sm       ForceAtlas2, strongGravity OFF (f = kg*d)
 *   fa2-dh       ForceAtlas2, dissuadeHubs ON (attraction / (1+deg))
 *   fa2-mt       ForceAtlas2 with the repulsion pass split across K workers
 *
 * The multi-threaded engine runs over one of two transports:
 *   sab   SharedArrayBuffer + Atomics  (needs COOP+COEP on the page)
 *   xfer  transferables               (works everywhere, v7/v8 behaviour)
 * The engine name selects it: 'fa2-mt' = auto, 'fa2-mt-sab' / 'fa2-mt-xfer'
 * force one so the two can be compared on the same host.
 *
 * The multi-threaded engine is ASYNC at the physics level (it waits for
 * sub-workers), but this harness still measures wall-clock per tick, which
 * is the number that matters: a tick that takes 4ms on 4 threads is a 4ms tick
 * even though it was assembled from four replies. With the SAB transport that
 * wall clock is the main thread actually blocking, which is the honest cost.
 *
 * Protocol
 *   in : { type:'bench', id, nodes, links, engine, fa2, maxTicks, alphaMin,
 *          width, height, threads }
 *   out: { type:'benchResult', id, engine, n, edges, ticks, settleMs,
 *          tickAvg, tickP50, tickP95, tickMax, tps, alphaEnd, done,
 *          quality:{...}, heap, mt }
 *   in : { type:'cancel', id }
 */
importScripts('force-worker.js');

var Core = self.ForceCore;
var cancelled = {};
var running = false;

self.onmessage = function (e) {
  var m = e.data || {};

  if (m.type === 'cancel') { cancelled[m.id] = true; return; }
  if (m.type !== 'bench') return;
  if (running) { self.postMessage({ type: 'busy', id: m.id }); return; }

  running = true;
  var id = m.id;
  cancelled[id] = false;

  var width = m.width || 1200;
  var height = m.height || 800;
  var maxTicks = m.maxTicks || 4000;

  var engineName = m.engine || 'force';
  /* v9: the mt family carries its transport in the name so one run plan can
     compare SAB against transferables without a second parameter. */
  var isMt = engineName === 'fa2-mt' || engineName === 'fa2-mt-sab' || engineName === 'fa2-mt-xfer';
  var isFa2 = engineName === 'fa2' || engineName === 'fa2-linlog' ||
              engineName === 'fa2-sm' || engineName === 'fa2-dh' || isMt;

  /* fa2 settings must be in place BEFORE reset(): reset() copies payload.fa2
     into the FA2 object, and the multi-threaded path reads FA2.threads. */
  var fa2 = {};
  if (m.fa2) {
    for (var k in m.fa2) {
      if (Object.prototype.hasOwnProperty.call(Core.fa2, k)) fa2[k] = m.fa2[k];
    }
  }
  /* every mode is opt-in here so one engine name fully describes the model */
  fa2.linLog = engineName === 'fa2-linlog';
  fa2.dissuadeHubs = engineName === 'fa2-dh';
  fa2.strongGravity = engineName !== 'fa2-sm';
  if (isMt) {
    fa2.threads = Math.max(2, m.threads || 4);
    fa2.transport = engineName === 'fa2-mt-sab' ? 'sab'
                  : engineName === 'fa2-mt-xfer' ? 'xfer' : 'auto';
  } else {
    fa2.threads = 1;
    fa2.transport = 'auto';
  }

  Core.engine(isFa2 ? 'fa2' : 'force');

  var info = Core.reset({
    width: width,
    height: height,
    alpha: 1,
    engine: isFa2 ? 'fa2' : 'force',
    fa2: fa2,
    nodes: m.nodes,
    links: m.links
  });

  /* ---- warm-up.
     v9 BUG FIX: this used to run 10 synchronous ticks for the MT engines and 1
     for everything else. `stepOnce()` is always single-threaded, so those 10
     ticks were real simulation steps — the "MT" run had already advanced 10
     ticks before the first timed one. That is why a 1-tick comparison showed
     MT at edgeMean 421.8 against single-threaded 478.9: they were not the same
     tick at all. Warm-up must not change the simulation state, so every engine
     now gets exactly ONE tick (enough to grow the quadtree). */
  Core.stepOnce();

  var times = new Float64Array(maxTicks);
  var ticks = 0;
  var done = false;
  var t0 = 0;
  var settleMs = 0;
  var mtReady = false;

  /* The multi-threaded engine is asynchronous (it waits for sub-worker
     replies), so the loop has to be too. Its per-tick time therefore INCLUDES
     the message round trip — which is the honest number, because that is what
     a real frame pays. The single-threaded engines resolve synchronously and
     the await adds only a microtask. */
  function runLoop() {
    if (cancelled[id]) return finish();

    var a = performance.now();
    var r = Core.stepOnce();
    var b = performance.now();
    times[ticks++] = b - a;
    if (r.done) { done = true; settleMs = b - t0; return finish(); }
    if (ticks >= maxTicks) return finish();
    setTimeout(runLoop, 0);
  }

  function runLoopMt() {
    if (cancelled[id]) return finish();

    var a = performance.now();
    var answered = false;
    Core.stepOnceAsync(function (r) {
      if (answered) return;
      answered = true;
      var b = performance.now();
      times[ticks++] = b - a;
      if (r && r.done) { done = true; settleMs = b - t0; return finish(); }
      if (ticks >= maxTicks) return finish();
      setTimeout(runLoopMt, 0);
    });
  }

  function finish() {
    if (!settleMs) settleMs = performance.now() - t0;
    report();
  }

  /* v9 BUG FIX: the handshake used to be driven by a synchronous spin loop.
     A worker's 'ready' message is delivered by the event loop, and a spin loop
     never yields to it — so `mt().active` could never flip inside the loop and
     every MT run reported active:false. The handshake must be awaited
     asynchronously, and the timed loop must not start until it is done. */
  function startTimed() {
    t0 = performance.now();
    if (isMt) runLoopMt();
    else runLoop();
  }

  if (isMt) {
    var deadline = Date.now() + 5000;
    (function waitReady() {
      var st = Core.mt ? Core.mt() : null;
      if (st && st.active) { mtReady = true; return startTimed(); }
      if (st && st.broken) return startTimed();          // fallback, flagged
      if (Date.now() > deadline) return startTimed();    // give up, flagged
      /* mtWarm() spawns without stepping, so the handshake costs no ticks and
         the MT run starts from exactly the same state as the single-threaded
         one. The setTimeout yields to the event loop so 'ready' can arrive. */
      Core.mtWarm(FA2threads(), function () { setTimeout(waitReady, 0); });
    })();
  } else {
    startTimed();
  }

  function FA2threads() { return Math.max(2, m.threads || 4); }

  function report() {
  /* ---- per-tick percentiles (sorted copy of the used prefix) ---- */
  var used = Array.prototype.slice.call(times.subarray(0, ticks));
  used.sort(function (x, y) { return x - y; });
  function pct(p) {
    if (!used.length) return 0;
    var idx = Math.min(used.length - 1, Math.max(0, Math.round((used.length - 1) * p)));
    return used[idx];
  }
  var sum = 0;
  for (var s = 0; s < used.length; s++) sum += used[s];
  var avg = used.length ? sum / used.length : 0;

  var quality = measureQuality(Core.nodes(), Core.links());
  /* read the MT state BEFORE tearing the sub-workers down, or every run would
     report threads:0 and look as if the parallel path never engaged */
  var mt = Core.mt ? Core.mt() : null;

  var heap = 0;
  if (performance.memory) heap = performance.memory.usedJSHeapSize;

  Core.mtStop && Core.mtStop();

  self.postMessage({
    type: 'benchResult',
    id: id,
    engine: engineName,
    n: info.nodes,
    edges: info.links,
    threads: mt ? mt.k : 1,
    mtActive: mt ? mt.active : false,
    mtTransport: mt ? mt.transport : null,
    sabAvailable: mt ? !!mt.sab : false,
    /* v9: a run whose MT never came up is a FALLBACK run, not an MT run.
       Flag it so the page can never present it as a parallel result. */
    mtRequested: isMt,
    mtReady: isMt ? mtReady : null,
    ticks: ticks,
    settleMs: Math.round(settleMs),
    tickAvg: round3(avg),
    tickP50: round3(pct(0.5)),
    tickP95: round3(pct(0.95)),
    tickMax: round3(used.length ? used[used.length - 1] : 0),
    tps: avg > 0 ? Math.round(1000 / avg) : 0,
    alphaEnd: round3(Core.alpha()),
    done: done,
    quality: quality,
    heap: heap
  });

  running = false;
  }   /* end report() */
};    /* end self.onmessage */

function round3(v) { return Math.round(v * 1000) / 1000; }

/* ==========================================================
   QUALITY METRICS
   These are the numbers that tell you whether a layout is
   actually readable, not just whether it finished.
   ========================================================== */
function measureQuality(nodes, links) {
  var n = nodes.length, e = links.length;
  if (!n) return { edgeMean: 0, edgeP50: 0, edgeP95: 0, edgeCV: 0,
                   overlaps: 0, overlapPct: 0, crossings: 0, crossingPerEdge: 0,
                   area: 0, density: 0, score: 0, centroidSpread: 0 };

  /* --- edge length distribution --- */
  var lens = new Float64Array(e);
  var sum = 0;
  for (var i = 0; i < e; i++) {
    var a = links[i].source, b = links[i].target;
    var dx = a.x - b.x, dy = a.y - b.y;
    var d = Math.sqrt(dx * dx + dy * dy);
    lens[i] = d;
    sum += d;
  }
  var mean = e ? sum / e : 0;
  var sorted = Array.prototype.slice.call(lens).sort(function (x, y) { return x - y; });
  function pct(p) {
    if (!sorted.length) return 0;
    return sorted[Math.min(sorted.length - 1, Math.round((sorted.length - 1) * p))];
  }
  var varSum = 0;
  for (var v = 0; v < e; v++) { var dd = lens[v] - mean; varSum += dd * dd; }
  var sd = e ? Math.sqrt(varSum / e) : 0;
  var cv = mean > 0 ? sd / mean : 0;      // coefficient of variation: lower = more uniform

  /* --- node overlaps (O(n^2) once, on the final frame only) --- */
  var overlaps = 0;
  for (var p1 = 0; p1 < n; p1++) {
    var A = nodes[p1];
    for (var p2 = p1 + 1; p2 < n; p2++) {
      var B = nodes[p2];
      var ddx = A.x - B.x, ddy = A.y - B.y;
      var rr = A.radius + B.radius;
      if (ddx * ddx + ddy * ddy < rr * rr) overlaps++;
    }
  }

  /* --- edge crossings
     O(e^2) is too slow at 3000 nodes / 4000 edges (16M pairs). We sample a
     deterministic subset of edge pairs instead and scale the count, which is
     enough to compare two layouts of the SAME graph fairly. */
  var crossings = 0;
  var maxPairs = 400000;
  var totalPairs = e * (e - 1) / 2;
  var stride = totalPairs > maxPairs ? Math.ceil(totalPairs / maxPairs) : 1;
  var pairIdx = 0, sampled = 0;
  for (var i2 = 0; i2 < e; i2++) {
    var l1 = links[i2];
    for (var j2 = i2 + 1; j2 < e; j2++) {
      pairIdx++;
      if (stride > 1 && (pairIdx % stride) !== 0) continue;
      sampled++;
      if (segmentsCross(l1.source, l1.target, links[j2].source, links[j2].target)) crossings++;
    }
  }
  var crossingsScaled = stride > 1 ? Math.round(crossings * stride) : crossings;

  /* --- bounding area + density --- */
  var x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity;
  for (var q = 0; q < n; q++) {
    var P = nodes[q];
    if (P.x < x0) x0 = P.x; if (P.y < y0) y0 = P.y;
    if (P.x > x1) x1 = P.x; if (P.y > y1) y1 = P.y;
  }
  var area = isFinite(x0) ? Math.max(1, (x1 - x0) * (y1 - y0)) : 0;
  var density = area ? n / area * 10000 : 0;   // nodes per 100x100 box

  /* centroid spread: how much the graph's mass is concentrated. LinLog
     separates communities, so it should show a larger spread than plain FA2;
     this is the cheap numeric proxy for "the layout looks different". */
  var mcx = 0, mcy = 0;
  for (var c = 0; c < n; c++) { mcx += nodes[c].x; mcy += nodes[c].y; }
  mcx /= Math.max(1, n); mcy /= Math.max(1, n);
  var spread = 0;
  for (var c2 = 0; c2 < n; c2++) {
    var sdx = nodes[c2].x - mcx, sdy = nodes[c2].y - mcy;
    spread += Math.sqrt(sdx * sdx + sdy * sdy);
  }
  spread = n ? spread / n : 0;

  /* --- composite score (0..100, higher is better) ---
     Weighted so that readability problems dominate: overlaps are the worst
     (you cannot read a node you cannot see), then crossings, then edge-length
     uniformity. Area is a mild bonus — a compact layout is easier to scan. */
  var overlapPct = n ? overlaps / n * 100 : 0;
  var crossPerEdge = e ? crossingsScaled / e : 0;
  var sOverlap = Math.max(0, 100 - overlapPct * 8);
  var sCross = Math.max(0, 100 - crossPerEdge * 1.2);
  var sUniform = Math.max(0, 100 - cv * 90);
  var score = Math.round((sOverlap * 0.45 + sCross * 0.35 + sUniform * 0.20) * 10) / 10;

  /* v9: a digest of the FINAL positions, so two runs can be compared for
     EXACT equality rather than "looks similar". Positions are quantised to
     1/100 px before hashing: float accumulation order legitimately differs
     between the single-thread and parallel paths at the 1e-12 level, and
     anything that meaningful will never survive a hundredth of a pixel. */
  var h = 2166136261 >>> 0;
  for (var d3 = 0; d3 < n; d3++) {
    var qx = Math.round(nodes[d3].x * 100);
    var qy = Math.round(nodes[d3].y * 100);
    h ^= qx & 0xffffffff; h = Math.imul(h, 16777619) >>> 0;
    h ^= qy & 0xffffffff; h = Math.imul(h, 16777619) >>> 0;
  }
  var posDigest = (h >>> 0).toString(16);

  return {
    edgeMean: Math.round(mean * 10) / 10,
    edgeP50: Math.round(pct(0.5) * 10) / 10,
    edgeP95: Math.round(pct(0.95) * 10) / 10,
    edgeCV: Math.round(cv * 1000) / 1000,
    overlaps: overlaps,
    overlapPct: Math.round(overlapPct * 100) / 100,
    crossings: crossingsScaled,
    crossingPerEdge: Math.round(crossPerEdge * 100) / 100,
    area: Math.round(area),
    density: Math.round(density * 100) / 100,
    centroidSpread: Math.round(spread * 10) / 10,
    posDigest: posDigest,
    score: score
  };
}

/* proper segment intersection, ignoring shared endpoints (adjacent edges
   always "touch" at a node and that is not a crossing) */
function segmentsCross(a1, a2, b1, b2) {
  if (a1 === b1 || a1 === b2 || a2 === b1 || a2 === b2) return false;
  var d1 = orient(b1, b2, a1), d2 = orient(b1, b2, a2);
  var d3 = orient(a1, a2, b1), d4 = orient(a1, a2, b2);
  if (((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) &&
      ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))) return true;
  return false;
}

function orient(p, q, r) {
  return (q.x - p.x) * (r.y - p.y) - (q.y - p.y) * (r.x - p.x);
}
