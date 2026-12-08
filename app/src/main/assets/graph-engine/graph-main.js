/*!
 * graph-main.js — main-thread half of the Memory graph.
 *
 * Three render modes, chosen automatically:
 *
 *   'offscreen'  worker + OffscreenCanvas. The canvas is transferred once with
 *                transferControlToOffscreen(); physics AND drawing both run in
 *                the worker. Nothing is posted per tick. This module keeps only
 *                the camera and the pointer handlers.
 *
 *   'worker'     worker does physics, positions come back via transferable
 *                ArrayBuffers and this module draws them. (The pre-Offscreen
 *                path, kept as the fallback when OffscreenCanvas is missing.)
 *
 *   'main'       no worker at all — same physics file loaded as a <script>,
 *                stepped in requestAnimationFrame. Last resort.
 *
 * On top of that: IndexedDB caching (graph-cache.js) so a revisit paints the
 * cached layout on the first frame instead of after 300 ticks.
 *
 * Exposes: window.createGraphController(canvas, opts)
 *
 * AUDIT FIXES IN THIS FILE (v4):
 *   A1  a transferred canvas can never fall back to main-thread drawing —
 *       report it instead of painting nothing
 *   A3  DPR changes detected with matchMedia, not only on resize
 *   A4  transferred flag is controller-scoped, not a property on the element
 *   B1  pendingHits is a Map keyed by reqId (was a single slot that leaked)
 *   B2  strict reqId equality (no truthiness shortcut)
 *   B3  beginDrag guards nodes[idx]; load() clears in-flight hits
 *   B5  onerror ignores a stale worker instance
 *   B6  dumpWaiters cleared on teardown
 *   D1  destroy() does not leave a pending dump/save behind
 *   D2  scheduleCamera's rAF is cancelled on destroy
 *   D3  loadCore removes its <script> tag
 *   D4  destroy() clears pointers/drag/pan/pinch
 *   E1  worker ping/pong handshake BEFORE the canvas is transferred
 *   E2  onFatal callback so the host can show an overlay
 *   G4  hover hit-test throttled to one per frame
 *   G7  pointer list built without Array.from per move
 */
(function () {
  'use strict';

  var DEFAULTS = {
    workerUrl: 'force-worker.js',
    autoPause: true,
    labelMinZoom: 0.85,
    maxDpr: 2,
    cacheKey: 'all',          // one cache entry per view
    cache: true,              // set false to bypass IndexedDB entirely
    graphVersion: 1,          // bump when the data model changes
    engine: 'force',          // v6: 'force' (spring-electrical) | 'fa2' (ForceAtlas2)
    fa2: null,                // v6: ForceAtlas2 tuning overrides
    hitTimeout: 100,          // ms before a pointerdown is treated as a pan
    pingTimeout: 600          // E1: ms to wait for the worker's pong
  };

  function num(v, d) { return typeof v === 'number' && isFinite(v) ? v : d; }

  window.createGraphController = function (canvas, opts) {
    opts = Object.assign({}, DEFAULTS, opts || {});
    var onFrame    = opts.onFrame    || function () {};
    var onSimplify = opts.onSimplify || function () {};
    var onMode     = opts.onMode     || function () {};
    var onClosed   = opts.onClosed   || function () {};
    var onError    = opts.onError    || function () {};
    var onCache    = opts.onCache    || function () {};
    var onFatal    = opts.onFatal    || function () {};   // E2

    var W = 0, H = 0, DPR = 1;

    /* Camera: AUTHORITATIVE here. The worker only mirrors it for drawing.
       Reason: pointer events arrive here, so putting the camera in the worker
       would add a round trip to every pan frame. */
    var view = { x: 0, y: 0, k: 1 };

    var nodes = [];            // [{id,label,radius,mass,degree}]
    var links = [];            // [{source:<index>, target:<index>}]
    var positions = null;      // Float32Array(n*2) — only in 'worker' mode

    var mode = 'main';
    var worker = null, core = null;
    var offscreen = null;      // the OffscreenCanvas we transferred
    var rafId = 0, loopOn = false;
    var destroyed = false, hidden = false;
    var pausedByUser = false;
    var tickCount = 0, tickWindowStart = 0, tps = 0;
    var alpha = 1;
    var drawCount = 0;
    var cameraDirty = false;
    var camRaf = 0;            // D2
    var summary = { simplified: false, reasons: [], nodeCount: 0, edgeCount: 0, avgDegree: 0 };

    var drag = null;           // {index, id, pointerId}
    var pan = null;            // {x, y, vx, vy, pointerId}
    var pinch = null;
    var pointers = new Map();
    var pendingHits = new Map();   // B1: reqId -> {resolve, timer}
    var hitSeq = 0;
    var pendingSeed = null;    // seed waiting for the 'attached' handshake

    /* A4: controller-scoped. The old code wrote canvas.__transferred, which
       survived on the DOM element and confused a second controller that was
       handed the same element (React StrictMode, re-render). */
    var transferred = false;
    var dead = false;          // A1: canvas is gone, nothing can draw

    /* v6: which layout engine the worker runs. Kept here so a re-init (load,
       merge, mode switch) always re-sends the current choice. */
    var engine = (opts.engine === 'fa2') ? 'fa2' : 'force';

    /* v7: FA2 sub-options (LinLog attraction, repulsion thread count). Kept
       here so every re-init re-sends them, exactly like `engine`. */
    var fa2Opts = {
      linLog: !!(opts.fa2 && opts.fa2.linLog),
      threads: Math.max(1, Math.min(8, (opts.fa2 && opts.fa2.threads) | 0 || 1)),
      /* v9: Gephi's two independent FA2 modes. Defaults match the engine's own
         defaults (strongGravity on, dissuadeHubs off) so an untouched graph
         behaves exactly as it did in v8. */
      strongGravity: opts.fa2 && opts.fa2.strongGravity != null ? !!opts.fa2.strongGravity : true,
      dissuadeHubs: !!(opts.fa2 && opts.fa2.dissuadeHubs),
      transport: (opts.fa2 && opts.fa2.transport) || 'auto'
    };

    /* v9: one shape for the FA2 state, used by both the getter and setFa2's
       return value so the two can never disagree. Declared here because it
       closes over fa2Opts, which is per-controller. */
    function fa2State() {
      return {
        linLog: !!fa2Opts.linLog,
        threads: fa2Opts.threads,
        strongGravity: !!fa2Opts.strongGravity,
        dissuadeHubs: !!fa2Opts.dissuadeHubs,
        transport: fa2Opts.transport
      };
    }

    /* cache machinery */
    var cacheReady = false;
    var firstPaint = null;     // performance.now() of the first drawn frame
    var cacheState = 'off';    // 'off' | 'miss' | 'hit' | 'stale' | 'memory'

    /* =====================================================================
       1. CANVAS CONTEXT
       In 'offscreen' mode the canvas has NO main-thread context at all —
       calling getContext() after transferControlToOffscreen() throws. So the
       context is resolved lazily and only in the modes that need it.
       ===================================================================== */
    var ctx = null;

    function ensureCtx() {
      if (mode === 'offscreen' || transferred) return null;
      if (ctx) return ctx;
      try {
        ctx = canvas.getContext('2d', { alpha: true });
      } catch (e) {
        /* the canvas was transferred in an earlier life of this controller —
           there is no main-thread context to be had, ever */
        ctx = null;
      }
      return ctx;
    }

    /* A1: the one honest answer when the canvas is unrecoverable. Painting
       nothing and saying nothing is the worst possible outcome — the user sees
       an empty box and assumes the app is broken. */
    function goDead(reason) {
      if (dead) return;
      dead = true;
      mode = 'dead';
      onMode('dead');
      onError(reason);
      onFatal(reason);
    }

    /* =====================================================================
       2. SIZING
       ===================================================================== */
    function measure() {
      var rect = canvas.getBoundingClientRect();
      return {
        w: Math.max(1, Math.round(rect.width)),
        h: Math.max(1, Math.round(rect.height)),
        dpr: Math.min(window.devicePixelRatio || 1, opts.maxDpr)
      };
    }

    function resize() {
      if (dead) return;
      var m = measure();
      /* Guard: in the non-transferred modes, assigning canvas.width fires
         ResizeObserver again. Without this early return the observer re-enters
         forever and floods the worker. In offscreen mode the worker owns the
         backing store, so we only forward dimensions. */
      if (m.w === W && m.h === H && m.dpr === DPR) return;
      W = m.w; H = m.h; DPR = m.dpr;

      if (mode === 'offscreen') {
        post({ type: 'resize', width: W, height: H, dpr: DPR });
        return;
      }
      if (transferred) return;      // A1: no main-thread backing store
      sizeBackingStore();
      if (mode === 'worker') post({ type: 'resize', width: W, height: H });
      draw();
    }

    /* A3: moving a window between a retina and a non-retina display changes
       devicePixelRatio without necessarily firing `resize`. A matchMedia query
       pinned to the current ratio fires when it changes; we re-arm it each
       time so it keeps tracking. */
    var dprMq = null;
    function watchDpr() {
      if (!window.matchMedia) return;
      try {
        if (dprMq && dprMq.removeEventListener) dprMq.removeEventListener('change', onDprChange);
        dprMq = window.matchMedia('(resolution: ' + (window.devicePixelRatio || 1) + 'dppx)');
        if (dprMq.addEventListener) dprMq.addEventListener('change', onDprChange);
      } catch (e) { /* older engines: resize is all we get */ }
    }
    function onDprChange() {
      watchDpr();
      resize();
    }

    /* =====================================================================
       3. WORKER PLUMBING
       ===================================================================== */
    function post(msg, transfer) {
      if (!worker) return;
      if (transfer) worker.postMessage(msg, transfer);
      else worker.postMessage(msg);
    }

    function pushCamera() {
      camRaf = 0;
      cameraDirty = false;
      if (mode !== 'offscreen') return;
      post({ type: 'camera', x: view.x, y: view.y, k: view.k });
    }

    /* camera changes during a pan happen at pointermove rate (up to 120Hz);
       coalesce them to one message per frame */
    function scheduleCamera() {
      if (mode !== 'offscreen') return;
      if (cameraDirty) return;
      cameraDirty = true;
      camRaf = requestAnimationFrame(pushCamera);   // D2: id kept so it can cancel
    }

    function spawnWorker() {
      /* N1: never leave a previous worker running. boot() now reuses a live
         worker when the canvas is transferred, so reaching here means we
         genuinely need a new one — but a stale instance must still be killed
         rather than orphaned. */
      if (worker) {
        try { worker.postMessage({ type: 'stop' }); } catch (e) {}
        try { worker.terminate(); } catch (e) {}
        worker = null;
      }
      try {
        worker = new Worker(opts.workerUrl);
      } catch (err) {
        worker = null;
        return false;
      }

      worker.onmessage = function (ev) {
        var m = ev.data;
        if (!m) return;
        if (ev.target !== worker) return;      // stale instance

        if (m.type === 'pong') {
          if (pingWaiter) { var pw = pingWaiter; pingWaiter = null; pw(true); }
          return;
        }

        if (m.type === 'ready') {
          /* ack only — do NOT flush() here: that would send `init` again and
             the worker would answer `ready` again, an endless ping-pong that
             floods the channel and keeps resetting alpha to 1. */
          return;
        }

        if (m.type === 'attached') {
          if (!m.ok) {
            /* B4: the worker refused the canvas payload. We cannot draw on the
               main thread either (it is transferred), so this is fatal. */
            goDead('Worker could not take the canvas');
            return;
          }
          if (m.width) W = m.width;
          if (m.height) H = m.height;
          pushCamera();
          flush(pendingSeed);
          pendingSeed = null;
          return;
        }

        if (m.type === 'contextlost') {
          /* A2: the worker's 2d context died. It will try to restore itself;
             tell the host so it can show a "reconnecting" state. */
          onError('Canvas context lost — restoring');
          return;
        }

        if (m.type === 'contextrestored') {
          if (!m.ok) goDead('Canvas context could not be restored');
          else onError('');
          return;
        }

        if (m.type === 'hitResult') {
          settleHit(m);
          return;
        }

        if (m.type === 'dump') {
          if (m.reqId && dumpWaiters[m.reqId]) {
            if (dumpTimers[m.reqId]) { clearTimeout(dumpTimers[m.reqId]); delete dumpTimers[m.reqId]; }
            dumpWaiters[m.reqId](m);
            delete dumpWaiters[m.reqId];
          }
          return;
        }

        if (m.type === 'first') {
          /* the worker painted its first frame — this is the real first paint */
          applyStats(m);
          firstPaintNow();
          emit();
          return;
        }

        if (m.type === 'progress') {
          /* throttled (~4/s) alpha/TPS update; no positions, no draw */
          applyStats(m);
          if (m.ticks) { tickCount += m.ticks; }
          noteTick();
          emit();
          /* Save the layout periodically while it is still moving. Waiting for
             `end` means a user who leaves after 2s gets nothing cached — and
             a half-settled layout is still a far better first paint than a
             spiral. The 900ms debounce keeps this to ~1 write/second. */
          saveLayoutSoon();
          return;
        }

        if (m.type === 'tick' || m.type === 'end') {
          /* --- legacy worker path: positions arrive here and we draw --- */
          if (m.positions) {
            if (positions && positions.buffer.byteLength > 0 && worker) {
              worker.postMessage({ type: 'recycle', buffer: positions.buffer },
                                 [positions.buffer]);
            }
            positions = new Float32Array(m.positions);
          }
          applyStats(m);
          noteTick();
          draw();
          firstPaintNow();
          emit();
          if (m.type === 'end') saveLayoutSoon();
          return;
        }
      };

      worker.onerror = function (err) {
        if (err && err.target && err.target !== worker) return;   // B5: stale instance
        var msg = err && err.message ? err.message : 'worker error';
        onError(msg);
        /* A1: only fatal if the canvas is ALREADY in the worker. A CSP-blocked
           worker fires onerror during the ping handshake, before anything was
           transferred — that case must fall back to the main thread, not die. */
        if (transferred) {
          try { worker.terminate(); } catch (e) {}
          worker = null;
          goDead('Graph engine stopped — reload to restart');
          return;
        }
        if (mode !== 'main') {
          try { worker.terminate(); } catch (e) {}
          worker = null;
          /* if a ping is in flight, let it resolve false so boot() takes the
             main-thread path instead of waiting out the timeout */
          if (pingWaiter) { var pw = pingWaiter; pingWaiter = null; pw(false); }
          switchMode('main', true);
        }
      };

      return true;
    }

    /* E1: a CSP-blocked worker does NOT throw from `new Worker()` — it fails
       asynchronously via onerror. By then the canvas would already be
       transferred and unrecoverable. So we prove the worker is alive with a
       ping/pong round trip BEFORE handing it the canvas. */
    var pingWaiter = null;
    function pingWorker(cb) {
      if (!worker) { cb(false); return; }
      var done = false;
      var timer = setTimeout(function () {
        if (done) return;
        done = true;
        pingWaiter = null;
        cb(false);
      }, opts.pingTimeout);
      pingWaiter = function (ok) {
        if (done) return;
        done = true;
        clearTimeout(timer);
        cb(ok);
      };
      try {
        worker.postMessage({ type: 'ping' });
      } catch (e) {
        if (!done) { done = true; clearTimeout(timer); pingWaiter = null; cb(false); }
      }
    }

    function applyStats(m) {
      alpha = m.alpha;
      drawCount = m.drawCount || drawCount;
      summary = {
        simplified: m.simplified,
        reasons: m.reasons || [],
        nodeCount: m.nodeCount,
        edgeCount: m.edgeCount,
        avgDegree: m.avgDegree
      };
    }

    function flush(seed) {
      var payload = {
        type: 'init',
        width: W,
        height: H,
        alpha: seed && seed.alpha != null ? seed.alpha : 1,
        engine: engine,                       // v6
        fa2: { linLog: fa2Opts.linLog, threads: fa2Opts.threads,
               strongGravity: fa2Opts.strongGravity, dissuadeHubs: fa2Opts.dissuadeHubs,
               transport: fa2Opts.transport },   // v9
        nodes: nodes.map(function (n) {
          return { id: n.id, label: n.label, radius: n.radius, mass: n.mass };
        }),
        links: links.map(function (l) {
          return { source: nodes[l.source].id, target: nodes[l.target].id,
                   distance: l.distance, strength: l.strength };
        })
      };
      if (seed && seed.ids && seed.positions) {
        payload.positionIds = seed.ids;
        payload.positions = seed.positions;
      }
      post(payload);
    }

    /* =====================================================================
       4. HIT TESTING
       In 'offscreen' mode the node positions live only in the worker, so the
       hit test has to happen there: the main thread converts the pointer to
       GRAPH coordinates using its own camera, asks the worker, and gets an
       index back. In the other modes positions are here, so we test locally.
       ===================================================================== */
    function settleHit(m) {
      /* B2: strict equality. `m.reqId &&` skipped the check whenever reqId was
         0/undefined, letting a stale reply resolve the current request. */
      var p = pendingHits.get(m.reqId);
      if (!p) return;
      clearTimeout(p.timer);
      pendingHits.delete(m.reqId);
      p.resolve(m.index);
    }

    function hitTestLocal(clientX, clientY) {
      if (!positions) return -1;
      var g = toGraph(clientX, clientY);
      var best = -1, bestD = Infinity;
      for (var i = 0; i < nodes.length; i++) {
        var dx = positions[i * 2] - g.x, dy = positions[i * 2 + 1] - g.y;
        var d = Math.sqrt(dx * dx + dy * dy);
        var reach = nodes[i].radius + 10 / view.k;
        if (d < reach && d < bestD) { bestD = d; best = i; }
      }
      return best;
    }

    function hitTest(clientX, clientY) {
      if (mode !== 'offscreen') return Promise.resolve(hitTestLocal(clientX, clientY));
      var g = toGraph(clientX, clientY);
      var reqId = ++hitSeq;
      return new Promise(function (resolve) {
        /* B1: one entry per request. The old single slot meant a second
           pointerdown overwrote the first, whose promise then never settled —
           that pointer's pan stayed `pending` forever. */
        var timer = setTimeout(function () {
          if (pendingHits.has(reqId)) {
            pendingHits.delete(reqId);
            resolve(-1);
          }
        }, opts.hitTimeout);
        pendingHits.set(reqId, { resolve: resolve, timer: timer });
        post({ type: 'hit', x: g.x, y: g.y, reqId: reqId });
      });
    }

    function clearHits() {
      pendingHits.forEach(function (p) { clearTimeout(p.timer); p.resolve(-1); });
      pendingHits.clear();
    }

    /* =====================================================================
       5. MAIN-THREAD FALLBACK — same physics file, no worker
       ===================================================================== */
    function loadCore(cb) {
      if (window.ForceCore) return cb(null);
      var s = document.createElement('script');
      s.src = opts.workerUrl;
      s.onload = function () {
        s.remove();                       // D3: do not leave the tag behind
        if (window.ForceCore) cb(null);
        else cb(new Error('ForceCore missing'));
      };
      s.onerror = function () {
        s.remove();
        cb(new Error('cannot load force core'));
      };
      document.head.appendChild(s);
    }

    function coreNodes() {
      return nodes.map(function (n) {
        return { id: n.id, label: n.label, radius: n.radius, mass: n.mass };
      });
    }

    function coreLinks() {
      return links.map(function (l) {
        return { source: nodes[l.source].id, target: nodes[l.target].id,
                 distance: l.distance, strength: l.strength };
      });
    }

    /* Size the backing store for a mode that draws on the main thread. Called
       from every path that can land in 'worker' or 'main' — including the ones
       that only discover the mode is unavailable at boot time (a Worker
       constructor that throws, a CSP-blocked worker). Without this the canvas
       keeps its 300x150 default and the graph is drawn into a buffer nobody
       can see. */
    function sizeBackingStore() {
      if (transferred || dead) return;
      if (canvas.width !== Math.round(W * DPR) || canvas.height !== Math.round(H * DPR)) {
        canvas.width  = Math.round(W * DPR);
        canvas.height = Math.round(H * DPR);
      }
      ensureCtx();
    }

    function startMainThread(seed) {
      /* N4: a second load() used to start a SECOND rAF chain on top of the
         first — 120 TPS, physics stepped twice per frame, alpha decaying at
         double rate. Always stop the previous chain first. */
      stopMainThread();
      sizeBackingStore();
      loadCore(function (err) {
        if (err) { onError(err.message); onFatal(err.message); return; }
        core = window.ForceCore;
        core.reset({
          width: W, height: H,
          alpha: seed && seed.alpha != null ? seed.alpha : 1,
          nodes: coreNodes(),
          links: coreLinks(),
          positionIds: seed && seed.ids,
          positions: seed && seed.positions
        });
        loopOn = true;
        rafId = requestAnimationFrame(mainLoop);
      });
    }

    function mainLoop() {
      if (!loopOn || destroyed) return;
      var r = core.stepOnce();
      if (r.done) {
        loopOn = false; rafId = 0;
        draw(); emit();
        saveLayoutSoon();
        return;
      }
      /* No transfer here: the core owns the arrays, so we copy them out.
         This is the real cost the worker removes on big graphs. */
      var src = core.nodes();
      if (!positions || positions.length < src.length * 2) positions = new Float32Array(src.length * 2);
      for (var i = 0; i < src.length; i++) {
        positions[i * 2] = src[i].x;
        positions[i * 2 + 1] = src[i].y;
      }
      alpha = r.alpha;
      summary = core.summary();
      noteTick();
      draw();
      emit();
      rafId = requestAnimationFrame(mainLoop);
    }

    function stopMainThread() {
      loopOn = false;
      if (rafId) { cancelAnimationFrame(rafId); rafId = 0; }
    }

    /* =====================================================================
       6. STATS / EMIT
       ===================================================================== */
    function noteTick() {
      tickCount++;
      var now = performance.now();
      if (!tickWindowStart) tickWindowStart = now;
      if (now - tickWindowStart >= 1000) {
        tps = Math.round(tickCount * 1000 / (now - tickWindowStart));
        tickCount = 0;
        tickWindowStart = now;
      }
    }

    function firstPaintNow() {
      if (firstPaint != null) return;
      firstPaint = performance.now() - bootAt;
      onCache({ type: 'firstPaint', ms: Math.round(firstPaint), state: cacheState });
    }

    function emit() {
      onFrame({
        mode: mode, alpha: alpha, tps: tps,
        nodeCount: summary.nodeCount,
        edgeCount: summary.edgeCount,
        avgDegree: summary.avgDegree,
        simplified: summary.simplified,
        reasons: summary.reasons,
        zoom: view.k,
        started: mode === 'offscreen' ? !!summary.nodeCount : !!positions,
        draws: drawCount,
        cache: cacheState
      });
      onSimplify(summary);
    }

    /* =====================================================================
       7. DRAW  (only used when the worker does NOT own the canvas)
       ===================================================================== */
    function draw() {
      if (mode === 'offscreen' || dead) return;
      var c = ensureCtx();
      if (!c) return;
      drawCount++;
      firstPaintNow();

      c.setTransform(DPR, 0, 0, DPR, 0, 0);
      c.clearRect(0, 0, W, H);

      c.fillStyle = 'rgba(16,24,16,.055)';
      var step = 26 * view.k;
      if (step > 9) {
        var ox = view.x % step, oy = view.y % step;
        for (var gx = ox; gx < W; gx += step) {
          for (var gy = oy; gy < H; gy += step) c.fillRect(gx, gy, 1.2, 1.2);
        }
      }

      if (!positions || !nodes.length) return;

      c.save();
      c.translate(view.x, view.y);
      c.scale(view.k, view.k);

      if (!summary.simplified) {
        c.strokeStyle = 'rgba(27,131,84,.22)';
        c.lineWidth = 1 / view.k;
        c.beginPath();
        for (var i = 0; i < links.length; i++) {
          var a = links[i].source * 2, b = links[i].target * 2;
          c.moveTo(positions[a], positions[a + 1]);
          c.lineTo(positions[b], positions[b + 1]);
        }
        c.stroke();
      }

      var labels = [];
      for (var n = 0; n < nodes.length; n++) {
        var x = positions[n * 2], y = positions[n * 2 + 1];
        var r = nodes[n].radius;
        var hub = (nodes[n].degree || 0) > 3;

        c.beginPath();
        c.arc(x, y, r, 0, Math.PI * 2);
        c.fillStyle = hub ? '#146b44' : '#d3e8d6';
        c.fill();
        c.lineWidth = 1.2 / view.k;
        c.strokeStyle = hub ? '#0f3d29' : '#9ec7ac';
        c.stroke();

        if (view.k >= opts.labelMinZoom && nodes[n].label) {
          labels.push({ x: x, y: y, r: r, text: nodes[n].label, hub: hub });
        }
      }

      if (labels.length) {
        c.font = '600 11px -apple-system,BlinkMacSystemFont,"Segoe UI",Inter,sans-serif';
        c.textAlign = 'center';
        c.textBaseline = 'top';
        var placed = [];
        for (var L = 0; L < labels.length; L++) {
          var lb = labels[L];
          if (!lb.hub && labels.length > 60) continue;
          var tw = c.measureText(lb.text).width;
          var box = { x: lb.x - tw / 2 - 2, y: lb.y + lb.r + 5, w: tw + 4, h: 14 };
          var clash = false;
          for (var p2 = 0; p2 < placed.length; p2++) {
            var q2 = placed[p2];
            if (box.x < q2.x + q2.w && box.x + box.w > q2.x &&
                box.y < q2.y + q2.h && box.y + box.h > q2.y) { clash = true; break; }
          }
          if (clash) continue;
          placed.push(box);
          c.fillStyle = 'rgba(255,255,255,.9)';
          c.fillRect(box.x, box.y - 1, box.w, box.h);
          c.fillStyle = lb.hub ? '#0f3d29' : '#4a514a';
          c.fillText(lb.text, lb.x, box.y);
        }
      }

      c.restore();
    }

    /* =====================================================================
       8. INTERACTION (always on the main thread)
       ===================================================================== */
    function toGraph(clientX, clientY) {
      var r = canvas.getBoundingClientRect();
      return {
        x: (clientX - r.left - view.x) / view.k,
        y: (clientY - r.top - view.y) / view.k
      };
    }

    function onPointerDown(ev) {
      if (dead) return;
      canvas.setPointerCapture && canvas.setPointerCapture(ev.pointerId);
      pointers.set(ev.pointerId, { x: ev.clientX, y: ev.clientY });

      if (pointers.size === 2) {
        var it = pointerList();
        pinch = {
          dist: Math.hypot(it[0].x - it[1].x, it[0].y - it[1].y),
          k: view.k,
          cx: (it[0].x + it[1].x) / 2,
          cy: (it[0].y + it[1].y) / 2
        };
        drag = null; pan = null;
        return;
      }

      var pointerId = ev.pointerId;
      var sx = ev.clientX, sy = ev.clientY;
      canvas.style.cursor = 'grabbing';

      /* Optimistic pan: the gesture works from the first frame. If the hit
         test comes back as a node within `hitTimeout`, we convert to a drag. */
      pan = { x: sx, y: sy, vx: view.x, vy: view.y, pointerId: pointerId, pending: true };

      hitTest(sx, sy).then(function (idx) {
        if (destroyed) return;
        if (!pan || pan.pointerId !== pointerId) {
          /* the pointer moved for real, or was released, before we knew */
          if (idx >= 0 && drag === null && pointers.has(pointerId)) {
            beginDrag(idx, pointerId, sx, sy);
          }
          return;
        }
        if (idx >= 0) {
          pan = null;
          beginDrag(idx, pointerId, sx, sy);
        } else {
          pan.pending = false;
        }
      });
    }

    /* G7: two pointers at most, so build the list without Array.from */
    function pointerList() {
      var out = [];
      pointers.forEach(function (v) { out.push(v); });
      return out;
    }

    function beginDrag(idx, pointerId, clientX, clientY) {
      /* B3: the hit reply can arrive after load() replaced the node array, in
         which case nodes[idx] is undefined and the old code threw. */
      var n = nodes[idx];
      if (!n) return;
      drag = { index: idx, id: n.id, pointerId: pointerId, moved: false };
      var g = toGraph(clientX, clientY);
      if (worker) {
        post({ type: 'pin', id: drag.id, x: g.x, y: g.y });
      } else if (core) {
        var arr = core.nodes();
        for (var i = 0; i < arr.length; i++) {
          if (arr[i].id === drag.id) { arr[i].fx = g.x; arr[i].fy = g.y; }
        }
        core.kick(0.3);
        if (!loopOn) { loopOn = true; rafId = requestAnimationFrame(mainLoop); }
      }
    }

    /* G4: hover hit-testing is O(n) per pointermove. At 120Hz on 1200 nodes
       that is 144k distance checks a second just to pick a cursor. Coalesce to
       one per frame. */
    var hoverRaf = 0, hoverX = 0, hoverY = 0;
    function scheduleHover(x, y) {
      hoverX = x; hoverY = y;
      if (hoverRaf) return;
      hoverRaf = requestAnimationFrame(function () {
        hoverRaf = 0;
        if (destroyed || drag || pan || pinch) return;
        if (canvas.style.cursor === 'grabbing') return;
        if (mode === 'offscreen') { canvas.style.cursor = 'grab'; return; }
        canvas.style.cursor = hitTestLocal(hoverX, hoverY) >= 0 ? 'grab' : 'default';
      });
    }

    function onPointerMove(ev) {
      if (dead) return;
      if (pointers.has(ev.pointerId)) pointers.set(ev.pointerId, { x: ev.clientX, y: ev.clientY });

      if (pinch && pointers.size === 2) {
        var it = pointerList();
        var d = Math.hypot(it[0].x - it[1].x, it[0].y - it[1].y);
        if (pinch.dist > 0) {
          var k2 = Math.min(3, Math.max(0.3, pinch.k * (d / pinch.dist)));
          zoomAt(k2, pinch.cx, pinch.cy);
        }
        return;
      }

      if (drag) {
        drag.moved = true;
        var g = toGraph(ev.clientX, ev.clientY);
        if (worker) {
          post({ type: 'move', id: drag.id, x: g.x, y: g.y });
        } else if (core) {
          var arr = core.nodes();
          for (var i = 0; i < arr.length; i++) {
            if (arr[i].id === drag.id) { arr[i].fx = g.x; arr[i].fy = g.y; }
          }
        }
        return;
      }

      if (pan) {
        pan.pending = false;
        view.x = pan.vx + (ev.clientX - pan.x);
        view.y = pan.vy + (ev.clientY - pan.y);
        scheduleCamera();
        draw();
        return;
      }

      scheduleHover(ev.clientX, ev.clientY);
    }

    function onPointerUp(ev) {
      pointers.delete(ev.pointerId);
      if (pointers.size < 2) pinch = null;

      if (drag && drag.pointerId === ev.pointerId) {
        if (worker) post({ type: 'unpin', id: drag.id });
        else if (core) {
          var arr = core.nodes();
          for (var i = 0; i < arr.length; i++) {
            if (arr[i].id === drag.id) { arr[i].fx = null; arr[i].fy = null; }
          }
        }
        drag = null;
        saveLayoutSoon();
      }
      if (pan && pan.pointerId === ev.pointerId) {
        pan = null;
        saveLayoutSoon();
      }
      canvas.style.cursor = 'default';
    }

    function zoomAt(k2, cx, cy) {
      var r = canvas.getBoundingClientRect();
      var mx = cx - r.left, my = cy - r.top;
      view.x = mx - (mx - view.x) * (k2 / view.k);
      view.y = my - (my - view.y) * (k2 / view.k);
      view.k = k2;
      scheduleCamera();
      draw();
      emit();
    }

    function onWheel(ev) {
      if (dead) return;
      ev.preventDefault();
      var k2 = Math.min(3, Math.max(0.3, view.k * (ev.deltaY < 0 ? 1.1 : 0.9)));
      zoomAt(k2, ev.clientX, ev.clientY);
    }

    /* =====================================================================
       9. LIFECYCLE
       ===================================================================== */
    function onVisibility() {
      if (!opts.autoPause) return;
      hidden = document.hidden;
      if (hidden) {
        if (worker) post({ type: 'pause' });
        else stopMainThread();
        saveLayoutNow();
        return;
      }
      if (pausedByUser) return;            // user's pause wins over tab return
      if (worker) post({ type: 'resume' });
      else if (core) { loopOn = true; rafId = requestAnimationFrame(mainLoop); }
    }

    function onPageHide() {
      saveLayoutNow();
      destroy();
    }

    /* =====================================================================
       10. CACHE GLUE
       The rule: whatever we already know, paint it NOW. Only after the first
       frame do we go looking for newer data.
       ===================================================================== */
    var saveTimer = 0;
    var dumpWaiters = {};
    var dumpTimers = {};       // N11: timer handles, cleared on teardown
    var dumpSeq = 0;
    var lastSnap = null;       // N3: most recent dump, for a sync save on destroy

    function cacheOn() { return opts.cache && window.MemoryGraphCache && cacheReady; }

    /* cacheKey may be a string or a function. A function is the right choice
       when the view can change without rebuilding the controller (a filter, a
       node-count switch) — a fixed string would keep writing every layout
       under the first key, which is exactly the bug this guards against. */
    function cacheKey() {
      var base = typeof opts.cacheKey === 'function' ? opts.cacheKey() : opts.cacheKey;
      /* v6: a layout produced by ForceAtlas2 is not a valid seed for the spring
         engine (different equilibrium), so the engine is part of the key. */
      return base + '|' + engine;
    }

    function saveLayoutSoon() {
      if (saveTimer) return;
      saveTimer = setTimeout(function () {
        saveTimer = 0;
        saveLayoutNow();
      }, 900);
    }

    function readLayout() {
      /* D1: after destroy() there is no worker to answer and no point writing
         to the cache — resolve immediately instead of leaving a 2s timer. */
      if (destroyed) return Promise.resolve(null);
      /* ask the worker for its current positions; in the other modes we
         already hold them */
      if (mode !== 'offscreen') {
        return Promise.resolve(positions
          ? { ids: nodes.map(function (n) { return n.id; }),
              positions: new Float32Array(positions),
              alpha: alpha }
          : null);
      }
      if (!worker || !nodes.length) return Promise.resolve(null);
      var reqId = ++dumpSeq;
      return new Promise(function (resolve) {
        dumpWaiters[reqId] = resolve;
        post({ type: 'dump', reqId: reqId });
        /* 1200 nodes par worker tick loop me busy rehta hai — message queue me
           dump ka jawab 400ms se zyada le sakta hai. 2s generous hai aur cache
           save background me hota hai, isliye late jawab bhi theek hai. */
        /* N11: the timer handle is kept so teardown can clear it — otherwise
           every abandoned dump left a 2s timer holding a closure. */
        dumpTimers[reqId] = setTimeout(function () {
          delete dumpTimers[reqId];
          if (dumpWaiters[reqId]) { delete dumpWaiters[reqId]; resolve(null); }
        }, 2000);
      }).then(function (m) {
        if (!m || !m.positions) return null;
        var snap = { ids: m.ids, positions: new Float32Array(m.positions), alpha: m.alpha };
        lastSnap = snap;                 // N3: destroy() needs a sync snapshot
        return snap;
      });
    }

    /* N3: destroy() is synchronous, so it cannot await a `dump` round-trip
       (the worker is about to be terminated). In the non-offscreen modes the
       positions are already here; in offscreen mode we use the most recent
       dump, which the 900ms periodic save keeps fresh. */
    function snapshotNow() {
      if (mode !== 'offscreen') {
        return positions
          ? { ids: nodes.map(function (n) { return n.id; }),
              positions: new Float32Array(positions), alpha: alpha }
          : null;
      }
      return lastSnap;
    }

    function writeLayout(snap) {
      if (!snap || !snap.positions) return Promise.resolve(false);
      return window.MemoryGraphCache.putLayout(cacheKey(), {
        ids: snap.ids,
        positions: snap.positions,
        alpha: snap.alpha,
        nodeCount: snap.ids.length,
        edgeCount: links.length,
        graphVersion: opts.graphVersion
      }).then(function (ok) {
        onCache({ type: 'layoutSaved', ok: ok, stats: window.MemoryGraphCache.stats() });
        return ok;
      });
    }

    function saveLayoutNow() {
      if (destroyed) return;                 // D1
      if (!cacheOn() || !nodes.length) return;
      readLayout().then(function (snap) {
        if (destroyed || !snap || !snap.positions) return;
        writeLayout(snap);
      });
    }

    /* =====================================================================
       11. PUBLIC API
       ===================================================================== */
    function switchMode(next, silent) {
      if (transferred) {
        /* A1: once the canvas is in a worker, switching modes is impossible
           without a fresh element. Say so rather than half-switching. */
        goDead('Canvas is already transferred — reload to switch modes');
        return;
      }
      var was = mode;
      teardownGraph();
      pausedByUser = false;
      mode = next;
      ctx = null;
      positions = null;
      onMode(mode);
      if (!silent && was !== mode) onError(mode === 'main'
        ? 'Running physics on the main thread (no worker available)'
        : '');
      boot(null);
    }

    function chooseMode(want) {
      if (want === 'main') return 'main';
      var canWorker = (function () {
        try { return typeof Worker === 'function' && location.protocol !== 'file:'; }
        catch (e) { return false; }
      })();
      if (!canWorker) return 'main';
      if (want === 'worker') return 'worker';

      /* 'auto': prefer offscreen when the canvas supports the transfer */
      var canOffscreen = (function () {
        try {
          return typeof canvas.transferControlToOffscreen === 'function' &&
                 typeof OffscreenCanvas === 'function';
        } catch (e) { return false; }
      })();
      return canOffscreen ? 'offscreen' : 'worker';
    }

    function boot(seed) {
      if (dead) return;
      firstPaint = null;
      bootAt = performance.now();
      alpha = seed && seed.alpha != null ? seed.alpha : 1;
      drawCount = 0;
      summary = {
        simplified: false, reasons: [], nodeCount: nodes.length,
        edgeCount: links.length,
        avgDegree: nodes.length ? Math.round(links.length * 2 / nodes.length * 100) / 100 : 0
      };
      if (!nodes.length) { draw(); emit(); return; }

      if (mode === 'main') { startMainThread(seed); return; }

      /* N1: the transferred check MUST come before spawnWorker(). It used to
         come after, so every load()/merge() spawned a brand-new worker and
         left the previous one running its simulation forever (measured: 3
         spawns, 2 still alive after destroy). If the canvas is already in a
         worker, that worker owns it — reuse it, never respawn. */
      if (mode === 'offscreen' && transferred) {
        if (worker) { flush(seed); return; }
        /* A1: transferred but no worker — unrecoverable. */
        goDead('Graph engine stopped — reload to restart');
        return;
      }

      if (!spawnWorker()) {
        mode = 'main';
        onMode(mode);
        onError('Web Worker unavailable — running on main thread');
        startMainThread(seed);
        return;
      }

      if (mode === 'offscreen') {
        /* ---- THE TRANSFER ----
           transferControlToOffscreen() may only be called ONCE per canvas, and
           after it the element has no main-thread 2d context ever again. We
           only reach here when `transferred` is still false. */

        /* E1: prove the worker is alive BEFORE giving it the canvas. A
           CSP-blocked worker fails asynchronously, and by the time onerror
           fires the canvas would already be gone. */
        pingWorker(function (alive) {
          if (destroyed) return;
          /* the onerror handler may already have switched us to 'main' while
             the ping was in flight — do not start a second engine */
          if (mode !== 'offscreen') return;
          if (!alive) {
            /* the worker never answered: it is blocked or broken. We have not
               transferred anything yet, so a main-thread fallback is still
               possible. */
            try { worker.terminate(); } catch (e) {}
            worker = null;
            mode = 'main';
            onMode(mode);
            onError('Worker did not respond — running on main thread');
            startMainThread(seed);
            return;
          }
          doTransfer(seed);
        });
        return;
      }

      flush(seed);
    }

    function doTransfer(seed) {
      if (destroyed || dead) return;
      try {
        offscreen = canvas.transferControlToOffscreen();
      } catch (e) {
        offscreen = null;
        /* transfer refused: fall back to worker-draws-on-main-thread */
        mode = 'worker';
        onMode(mode);
        onError('transferControlToOffscreen failed — worker draws on the main thread');
        if (!spawnWorker()) { mode = 'main'; onMode(mode); startMainThread(seed); return; }
        flush(seed);
        return;
      }
      transferred = true;              // A4: controller-scoped
      pendingSeed = seed || null;      // consumed by the 'attached' handler
      post({
        type: 'attach',
        canvas: offscreen,
        width: W, height: H, dpr: DPR,
        labelMinZoom: opts.labelMinZoom
      }, [offscreen]);
      return;                          // flush() happens on 'attached'
    }

    function teardownGraph() {
      if (worker) {
        try { worker.postMessage({ type: 'stop' }); } catch (e) {}
        try { worker.terminate(); } catch (e) {}
        worker = null;
      }
      stopMainThread();
      core = null;
      positions = null;      // window.ForceCore stays cached: reload costs a request
      clearTimeout(saveTimer); saveTimer = 0;
      clearHits();                                   // B1
      /* B6: dump waiters used to survive teardown, each holding a closure for
         the full 2s timeout. */
      for (var k in dumpWaiters) { try { dumpWaiters[k](null); } catch (e) {} }
      dumpWaiters = {};
      /* N11: clear the 2s timers too, or each abandoned dump keeps a closure */
      for (var t in dumpTimers) { clearTimeout(dumpTimers[t]); }
      dumpTimers = {};
      if (camRaf) { cancelAnimationFrame(camRaf); camRaf = 0; cameraDirty = false; }  // D2
      if (hoverRaf) { cancelAnimationFrame(hoverRaf); hoverRaf = 0; }
      pingWaiter = null;
    }

    function load(nextNodes, nextLinks, o) {
      o = o || {};
      clearHits();                                   // B3: in-flight hits are stale
      nodes = (nextNodes || []).map(function (n) {
        return { id: n.id, label: n.label, radius: n.radius || 10,
                 mass: n.mass, degree: 0 };
      });
      var idx = new Map();
      nodes.forEach(function (n, i) { idx.set(n.id, i); });

      links = [];
      (nextLinks || []).forEach(function (l) {
        var s = idx.get(l.source), t = idx.get(l.target);
        if (s === undefined || t === undefined || s === t) return;
        links.push({ source: s, target: t, distance: l.distance, strength: l.strength });
        nodes[s].degree++; nodes[t].degree++;
      });

      boot(o.seed || null);
    }

    /* Merge newer data into the live graph WITHOUT resetting: existing nodes
       keep their position, new ones start at the centroid of their neighbours
       and are eased in by a gentle re-heat. This is the "fresh fetch arrived
       while the cached layout is already on screen" path. */
    function merge(nextNodes, nextLinks) {
      /* N10: oldIdx/oldPos were built here and never used — applyMerge builds
         its own maps from the snapshot. */
      if (mode === 'offscreen') {
        /* we cannot read positions synchronously; ask and merge on arrival */
        readLayout().then(function (snap) { applyMerge(nextNodes, nextLinks, snap); });
        return;
      }
      applyMerge(nextNodes, nextLinks, positions
        ? { ids: nodes.map(function (n) { return n.id; }), positions: positions }
        : null);
    }

    function applyMerge(nextNodes, nextLinks, snap) {
      var posOf = new Map();
      if (snap && snap.positions) {
        for (var i = 0; i < snap.ids.length; i++) {
          posOf.set(snap.ids[i], [snap.positions[i * 2], snap.positions[i * 2 + 1]]);
        }
      }

      var prevNodes = nodes.map(function (n, i) {
        var p = posOf.get(n.id);
        return { id: n.id, label: n.label, radius: n.radius, mass: n.mass, degree: n.degree,
                 x: p ? p[0] : null, y: p ? p[1] : null };
      });
      var prevById = new Map();
      prevNodes.forEach(function (n) { prevById.set(n.id, n); });

      /* rebuild node list, seeding unknown ids from an already-known neighbour */
      var built = [];
      var seen = new Map();
      (nextNodes || []).forEach(function (n) {
        if (seen.has(n.id)) return;
        var old = prevById.get(n.id);
        var x = old && old.x != null ? old.x : null;
        var y = old && old.y != null ? old.y : null;
        built.push({ id: n.id, label: n.label, radius: n.radius || 10,
                     mass: n.mass, degree: 0, x: x, y: y });
        seen.set(n.id, built.length - 1);
      });

      /* for genuinely new ids, average their neighbours' positions */
      var incomingLinks = (nextLinks || []).filter(function (l) {
        return seen.has(l.source) && seen.has(l.target);
      });
      var sumX = new Map(), sumY = new Map(), cnt = new Map();
      incomingLinks.forEach(function (l) {
        [[l.source, l.target], [l.target, l.source]].forEach(function (pair) {
          var a = seen.get(pair[0]), b = seen.get(pair[1]);
          var na = built[a], nb = built[b];
          if (na.x != null) return;
          if (nb.x == null) return;
          sumX.set(a, (sumX.get(a) || 0) + nb.x);
          sumY.set(a, (sumY.get(a) || 0) + nb.y);
          cnt.set(a, (cnt.get(a) || 0) + 1);
        });
      });
      built.forEach(function (n, i) {
        if (n.x != null) return;
        if (cnt.get(i)) {
          /* N2: seeding a new node at its neighbour's EXACT centroid puts two
             nodes on identical coordinates, which used to make the quadtree
             recurse forever. The worker now guards against that, but a tiny
             deterministic offset also keeps the layout stable and repeatable
             (same input -> same output, no Math.random). */
          var h = (i * 2654435761) >>> 0;
          var jx = ((h & 0xffff) / 65535 - 0.5) * 0.6;
          var jy = (((h >>> 16) & 0xffff) / 65535 - 0.5) * 0.6;
          n.x = sumX.get(i) / cnt.get(i) + jx;
          n.y = sumY.get(i) / cnt.get(i) + jy;
        }
      });

      var added = built.filter(function (n) { return prevById.get(n.id) === undefined || prevById.get(n.id).x == null; }).length;

      nodes = built.map(function (n) { n.degree = 0; return n; });
      links = [];
      incomingLinks.forEach(function (l) {
        var s = seen.get(l.source), t = seen.get(l.target);
        if (s === undefined || t === undefined || s === t) return;
        links.push({ source: s, target: t, distance: l.distance, strength: l.strength });
        nodes[s].degree++; nodes[t].degree++;
      });

      var seed = {
        ids: nodes.map(function (n) { return n.id; }),
        positions: new Float32Array(nodes.length * 2),
        alpha: 0.45                        // gentle: neighbours move, nothing flies
      };
      nodes.forEach(function (n, i) {
        seed.positions[i * 2] = n.x != null ? n.x : W / 2;
        seed.positions[i * 2 + 1] = n.y != null ? n.y : H / 2;
      });

      boot(seed);
      onCache({ type: 'merged', added: added, total: nodes.length });
    }

    function reheat(a) {
      a = a == null ? 0.6 : a;
      if (worker) post({ type: 'reheat', alpha: a });
      else if (core) {
        core.kick(a);
        if (!loopOn) { loopOn = true; rafId = requestAnimationFrame(mainLoop); }
      }
    }

    function zoomTo(k) {
      var r = canvas.getBoundingClientRect();
      zoomAt(Math.min(3, Math.max(0.3, k)), r.left + W / 2, r.top + H / 2);
    }

    function fit() {
      if (mode === 'offscreen') {
        /* positions are in the worker — ask for a centroid/bounds fit */
        readLayout().then(function (snap) {
          if (!snap) return;
          fitTo(snap.ids, snap.positions);
        });
        return;
      }
      if (!positions || !nodes.length) return;
      fitTo(nodes.map(function (n) { return n.id; }), positions);
    }

    function fitTo(ids, pos) {
      if (!pos || !ids.length) return;
      var x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity;
      for (var i = 0; i < ids.length; i++) {
        var x = pos[i * 2], y = pos[i * 2 + 1];
        if (!isFinite(x) || !isFinite(y)) continue;
        if (x < x0) x0 = x; if (y < y0) y0 = y;
        if (x > x1) x1 = x; if (y > y1) y1 = y;
      }
      if (!isFinite(x0)) return;
      /* v40: a layout that has not spread yet has a ~zero span, and dividing by
         it pins the zoom at the 2.4x ceiling — the graph then fills the canvas
         with one giant node. Fitting a collapsed layout is meaningless, so
         leave the camera alone and let a later fit (once it has spread) do it. */
      var spanX = x1 - x0, spanY = y1 - y0;
      if (spanX < 1 && spanY < 1) return;
      var pad = 40;
      var k = Math.min(2.4, Math.max(0.3, Math.min((W - pad * 2) / Math.max(1, spanX),
                                                  (H - pad * 2) / Math.max(1, spanY))));
      view.k = k;
      view.x = W / 2 - ((x0 + x1) / 2) * k;
      view.y = H / 2 - ((y0 + y1) / 2) * k;
      scheduleCamera();
      pushCamera();
      draw();
      emit();
    }

    function destroy() {
      if (destroyed) return;
      /* N3: saveLayoutNow() checks `destroyed` and returns immediately, so
         setting the flag first meant the layout was NEVER saved on unmount —
         every route change threw away the cached positions. Take a synchronous
         snapshot and write it BEFORE the flag flips and the worker dies. */
      if (cacheOn() && nodes.length) {
        var snap = snapshotNow();
        if (snap) writeLayout(snap);
      }
      destroyed = true;
      teardownGraph();
      /* D4: pointer state used to survive destroy, holding node references */
      pointers.clear();
      drag = null; pan = null; pinch = null;
      canvas.removeEventListener('pointerdown', onPointerDown);
      canvas.removeEventListener('pointermove', onPointerMove);
      canvas.removeEventListener('pointerup', onPointerUp);
      canvas.removeEventListener('pointercancel', onPointerUp);
      canvas.removeEventListener('wheel', onWheel);
      document.removeEventListener('visibilitychange', onVisibility);
      window.removeEventListener('pagehide', onPageHide);
      window.removeEventListener('resize', resize);
      if (dprMq && dprMq.removeEventListener) {
        try { dprMq.removeEventListener('change', onDprChange); } catch (e) {}
      }
      if (ro) { try { ro.disconnect(); } catch (e) {} }
      onClosed();
    }

    /* =====================================================================
       12. WIRE UP
       ===================================================================== */
    var ro = null;
    var bootAt = performance.now();

    canvas.addEventListener('pointerdown', onPointerDown);
    canvas.addEventListener('pointermove', onPointerMove);
    canvas.addEventListener('pointerup', onPointerUp);
    canvas.addEventListener('pointercancel', onPointerUp);
    canvas.addEventListener('wheel', onWheel, { passive: false });
    document.addEventListener('visibilitychange', onVisibility);
    window.addEventListener('pagehide', onPageHide);
    window.addEventListener('resize', resize);
    watchDpr();                                   // A3

    ro = window.ResizeObserver ? new ResizeObserver(resize) : null;
    if (ro) ro.observe(canvas);

    var m0 = measure();
    W = m0.w; H = m0.h; DPR = m0.dpr;

    mode = chooseMode(opts.mode || 'auto');

    /* Size the backing store AFTER the mode is resolved, not from the requested
       mode. The old code checked `opts.mode !== 'offscreen'`, so a caller that
       asked for 'offscreen' on a browser without OffscreenCanvas ended up in
       'worker' mode with a 300x150 default canvas — the worker drew into a
       buffer nobody could see, and resize() early-returned because W/H already
       matched the measured size. */
    if (mode !== 'offscreen') {
      canvas.width  = Math.round(W * DPR);
      canvas.height = Math.round(H * DPR);
      ensureCtx();
    }
    onMode(mode);

    /* kick the cache open in the background; if it is slow we simply do not
       use it this session (the graph still renders) */
    if (opts.cache && window.MemoryGraphCache) {
      cacheState = 'opening';
      window.MemoryGraphCache.open().then(function (ok) {
        cacheReady = true;
        cacheState = ok ? 'ready' : 'memory';
        if (ok) window.MemoryGraphCache.checkQuota();     // C6
        onCache({ type: 'ready', ok: ok, stats: window.MemoryGraphCache.stats() });
      });
    }

    return {
      load: load,
      merge: merge,
      reheat: reheat,
      /* v39: the host's node-tap hook. The engine already hit-tests every
         pointerdown (to decide drag vs pan); this exposes the SAME test so a
         host can turn a tap into a selection without re-implementing the
         geometry. Returns the node's id, or null when the point is empty.
         `clientX/clientY` are canvas-relative, exactly like the pointer events
         the engine already handles. */
      nodeAt: function (clientX, clientY) {
        var idx = hitTestLocal(clientX, clientY);
        return (idx >= 0 && nodes[idx]) ? nodes[idx].id : null;
      },
      /* v40: the ASYNC twin of nodeAt, for the offscreen mode.
         `nodeAt` reads `positions`, which only exists on the main thread; once
         the canvas is transferred the positions live in the worker, so
         `hitTestLocal` returns -1 and every tap is lost. `hitTest` already
         solves exactly this (it posts a 'hit' to the worker and resolves the
         index), and the engine's own pointerdown path uses it — this just
         exposes that same function to a host. No second geometry. */
      nodeAtAsync: function (clientX, clientY) {
        return hitTest(clientX, clientY).then(function (idx) {
          return (idx >= 0 && nodes[idx]) ? nodes[idx].id : null;
        });
      },
      fit: fit,
      resize: resize,
      zoomTo: zoomTo,
      mode: function () { return mode; },
      setMode: function (next) {
        if (transferred) {
          onError('Canvas is already transferred to the worker — reload the page to switch modes');
          return;
        }
        switchMode(chooseMode(next));
      },
      pause: function () {
        pausedByUser = true;
        if (worker) post({ type: 'pause' });
        else stopMainThread();
      },
      resume: function () {
        pausedByUser = false;
        if (worker) post({ type: 'resume' });
        else if (core) { loopOn = true; rafId = requestAnimationFrame(mainLoop); }
      },
      setCacheState: function (s) { cacheState = s; },
      /* v6: switch layout engine on the live graph. Positions are preserved, so
         the graph does not jump — the new engine takes over the forces. */
      setEngine: function (next, o) {
        o = o || {};
        if (next !== 'fa2' && next !== 'force') return engine;
        engine = next;
        if (worker) {
          post({ type: 'setEngine', engine: engine, fa2: o.fa2 || opts.fa2 || null,
                 alpha: o.alpha != null ? o.alpha : 0.6, reheat: o.reheat !== false });
        } else if (core) {
          core.engine(engine);
          if (o.reheat !== false) reheat(o.alpha != null ? o.alpha : 0.6);
        }
        return engine;
      },
      engine: function () { return engine; },
      /* v7: flip LinLog / thread count on the live graph. Positions are kept,
         so the graph does not jump — only the force shape changes. */
      setFa2: function (o) {
        o = o || {};
        if (o.linLog != null) fa2Opts.linLog = !!o.linLog;
        if (o.threads != null) fa2Opts.threads = Math.max(1, Math.min(8, o.threads | 0));
        /* v9: the two Gephi modes are independent toggles and compose with
           LinLog, so each is set on its own and never inferred from another. */
        if (o.strongGravity != null) fa2Opts.strongGravity = !!o.strongGravity;
        if (o.dissuadeHubs != null) fa2Opts.dissuadeHubs = !!o.dissuadeHubs;
        if (o.transport != null) fa2Opts.transport = o.transport;
        if (worker) {
          post({ type: 'setFa2', linLog: fa2Opts.linLog, threads: fa2Opts.threads,
                 strongGravity: fa2Opts.strongGravity, dissuadeHubs: fa2Opts.dissuadeHubs,
                 transport: fa2Opts.transport,
                 alpha: o.alpha != null ? o.alpha : 0.5 });
        } else if (core) {
          if (core.fa2) {
            core.fa2.linLog = !!fa2Opts.linLog;
            core.fa2.threads = fa2Opts.threads;
            core.fa2.strongGravity = !!fa2Opts.strongGravity;
            core.fa2.dissuadeHubs = !!fa2Opts.dissuadeHubs;
            core.fa2.transport = fa2Opts.transport;
          }
          if (o.reheat !== false) reheat(o.alpha != null ? o.alpha : 0.5);
        }
        return fa2State();
      },
      fa2: fa2State,
      saveLayout: saveLayoutNow,
      cacheStats: function () {
        return {
          ready: cacheReady,
          state: cacheState,
          stats: window.MemoryGraphCache ? window.MemoryGraphCache.stats() : null
        };
      },
      destroy: destroy,
      stats: function () {
        return { mode: mode, alpha: alpha, tps: tps, paused: pausedByUser,
                 summary: summary, firstPaint: firstPaint, dead: dead };
      },
      render: draw
    };
  };
})();
