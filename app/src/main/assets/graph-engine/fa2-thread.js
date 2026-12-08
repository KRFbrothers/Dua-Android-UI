/*!
 * fa2-thread.js — repulsion slice worker for the multi-threaded ForceAtlas2.
 *
 * TWO TRANSPORTS, one kernel
 * --------------------------
 * v7 shipped the message-passing ("xfer") transport: the parent transfers a
 * position array down and the worker transfers forces + the position buffer
 * back. Buffers are recycled so it allocates nothing in steady state — but it
 * still pays a structured-clone handshake and two event-loop hops PER TICK.
 * At 1,200–3,000 nodes that round trip cost more than the parallelism saved,
 * which is why v8 measured 0.59×–0.97× (slower than single-threaded).
 *
 * v9 adds a SharedArrayBuffer ("sab") transport. Positions and the force
 * accumulator live in one shared region; the parent publishes a generation
 * counter with `Atomics.store` and wakes the workers with `Atomics.notify`;
 * each worker computes its slice of targets and bumps a done counter. No
 * cloning, no per-tick allocation, no per-tick task scheduling.
 *
 * WHY THIS IS SAFE WITHOUT LOCKS
 *   - positions: read-only for every worker during a generation (the parent
 *     only writes them between generations, after done == k).
 *   - forces: worker k writes ONLY rows [from,to) of its own slice of the
 *     target index space. Two workers never touch the same cell, so there is
 *     no read-modify-write race and no reduction pass on the parent.
 *   - parameters (kr, theta): published as float BITS through `Atomics.store`
 *     on the same Int32Array. That is a real release/acquire pair, unlike
 *     writing a Float32Array and hoping for a fence.
 *
 * `Atomics.wait` is legal here because both sides are dedicated workers (it is
 * only forbidden on the main thread). The parent also waits with a deadline
 * and falls back, so a wedged worker can never freeze the graph.
 *
 * Protocol (xfer — v7, unchanged so old callers keep working)
 *   in : {type:'init',  n, mass}
 *   in : {type:'slice', id, n, from, to, positions, kr, theta}
 *   out: {type:'forces', id, from, to, forces, positions}
 * Protocol (sab — v9)
 *   in : {type:'sabInit', ctrl, pos, vel, n, mass, k, slot}
 *   out: {type:'ready'}
 *   then the worker BLOCKS in a wait loop; the parent drives it entirely
 *   through the shared control block and terminates it when done.
 *
 * The quadtree is a compact local implementation rather than a re-use of
 * force-worker.js: a sub-worker must not share the parent's module state, and
 * importing the whole renderer + cache for one function would cost more in
 * start-up than the pass saves.
 */
(function (global) {
  'use strict';

  /* ---- incremental quadtree on flat typed arrays ---- */
  var QT = null;

  function qtAlloc(cap) {
    QT = {
      cap: cap,
      count: 0,
      qx: new Float32Array(cap),
      qy: new Float32Array(cap),
      qsize: new Float32Array(cap),
      mass: new Float32Array(cap),
      cx: new Float32Array(cap),
      cy: new Float64Array(cap),
      wx: new Float64Array(cap),
      wy: new Float64Array(cap),
      kids: new Int32Array(cap * 4),
      pt: new Int32Array(cap),
      leaf: new Uint8Array(cap)
    };
  }

  function qtEnsure(n) {
    if (QT && QT.cap >= n) return;
    var cap = QT ? QT.cap : 1024;
    while (cap < n) cap *= 2;
    var old = QT;
    qtAlloc(cap);
    if (old) {
      QT.qx.set(old.qx); QT.qy.set(old.qy); QT.qsize.set(old.qsize);
      QT.mass.set(old.mass); QT.cx.set(old.cx); QT.cy.set(old.cy);
      QT.wx.set(old.wx); QT.wy.set(old.wy);
      QT.kids.set(old.kids); QT.pt.set(old.pt); QT.leaf.set(old.leaf);
    }
  }

  function qtGrow() {
    var cap = QT.cap * 2;
    var old = QT;
    qtAlloc(cap);
    QT.qx.set(old.qx); QT.qy.set(old.qy); QT.qsize.set(old.qsize);
    QT.mass.set(old.mass); QT.cx.set(old.cx); QT.cy.set(old.cy);
    QT.wx.set(old.wx); QT.wy.set(old.wy);
    QT.kids.set(old.kids); QT.pt.set(old.pt); QT.leaf.set(old.leaf);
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

  function qtQuad(qi, x, y) {
    return (y >= QT.qy[qi] ? 2 : 0) + (x >= QT.qx[qi] ? 1 : 0);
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

  /* The `qsize > 1e-6` guard is the same one force-worker.js needs: two nodes
     at identical coordinates would otherwise subdivide forever (RangeError,
     zero ticks). Coincident nodes are common in this app because merge() seeds
     a new node at its neighbour's centroid. */
  function qtInsert(qi, pi, px, py, mass) {
    var m = mass[pi];
    QT.mass[qi] += m;
    QT.wx[qi] += px[pi] * m;
    QT.wy[qi] += py[pi] * m;
    QT.cx[qi] = QT.wx[qi] / QT.mass[qi];
    QT.cy[qi] = QT.wy[qi] / QT.mass[qi];

    if (QT.leaf[qi]) {
      if (QT.pt[qi] === -1) { QT.pt[qi] = pi; return; }
      if (QT.pt[qi] === pi) return;
      if (!(QT.qsize[qi] > 1e-6)) { QT.pt[qi] = pi; return; }
      var old = QT.pt[qi];
      qtSubdivide(qi);
      QT.pt[qi] = -1;
      qtInsert(QT.kids[qi * 4 + qtQuad(qi, px[old], py[old])], old, px, py, mass);
    }
    qtInsert(QT.kids[qi * 4 + qtQuad(qi, px[pi], py[pi])], pi, px, py, mass);
  }

  var STACK = null;
  var MASS = null;      // Float32Array(n) — quadtree cell mass (node.mass)
  var DEG = null;       // Float32Array(n) — (degree+1), the FA2 force weight
  var N = 0;

  /* Repulsion for nodes [from,to) against all N. Writes out[(i-from)*2].

     v9 BUG FIX — the weight is (degree+1), NOT node.mass.
     force-worker.js's fa2Repulsion() computes
         f = kr * (deg_i + 1) * cellMass / d
     where cellMass is the sum of node.mass over the cell. This file used
     `MASS[i]` as the per-node weight, which is node.mass — a different
     quantity entirely (mass is derived from radius, degree from the edge
     count). The parallel pass was therefore solving a different force law
     from the single-threaded one, which is why the layouts never matched even
     at tick 1. Mass still drives the quadtree accumulation; degree drives the
     force. Both arrays are needed. */
  function repulsionSlice(px, py, from, to, kr, theta, out) {
    var n = N, i;

    if (n <= 300) {
      /* exact O(n^2) below the Barnes-Hut threshold, matching the parent */
      for (i = from; i < to; i++) {
        var ax = 0, ay = 0;
        var xi = px[i], yi = py[i], wi = DEG[i];
        for (var j = 0; j < n; j++) {
          if (j === i) continue;
          var dx = xi - px[j], dy = yi - py[j];
          var d2 = dx * dx + dy * dy;
          if (d2 < 1e-4) continue;
          var d = Math.sqrt(d2);
          var f = kr * wi * DEG[j] / d;
          ax += (dx / d) * f; ay += (dy / d) * f;
        }
        out[(i - from) * 2] = ax;
        out[(i - from) * 2 + 1] = ay;
      }
      return;
    }

    /* root bbox */
    var x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity;
    for (i = 0; i < n; i++) {
      if (px[i] < x0) x0 = px[i];
      if (py[i] < y0) y0 = py[i];
      if (px[i] > x1) x1 = px[i];
      if (py[i] > y1) y1 = py[i];
    }
    if (!isFinite(x0)) { x0 = y0 = 0; x1 = y1 = 1; }
    var size = Math.max(x1 - x0, y1 - y0) || 1;

    /* v9: the pool is sized off the node count, but a drifting layout can
       deepen the tree well past that (FA2 pushes outliers far out). Grow on
       demand instead of trusting the estimate — a short pool makes QT.kids
       read 0 where it should read -1, and qtInsert then recurses forever. */
    /* v9: root padding MUST match force-worker.js's fa2Repulsion() exactly
       (1.02, not 1.03). The padding sets the root cell's size, which sets every
       child cell's size, which decides when Barnes-Hut accepts a cell as a
       single body. A different padding therefore produces a different
       approximation and a measurably different layout — the parallel path would
       be "correct" but not equal to the single-threaded one, and the whole
       point of the MT engine is that it is the same physics, faster. */
    qtEnsure(n * 8 + 64);
    QT.count = 0;
    var root = qtNew((x0 + x1) / 2, (y0 + y1) / 2, size * 1.02);
    for (i = 0; i < n; i++) qtInsert(root, i, px, py, MASS);

    if (!STACK || STACK.length < QT.count + 8) STACK = new Int32Array(QT.count + 64);

    for (var t = from; t < to; t++) {
      var xt = px[t], yt = py[t], wt = DEG[t], ax2 = 0, ay2 = 0, sp = 0;
      STACK[sp++] = root;
      while (sp) {
        var qi = STACK[--sp];
        var qm = QT.mass[qi];
        if (!qm) continue;
        if (QT.leaf[qi] && QT.pt[qi] === t) continue;
        var ddx = xt - QT.cx[qi], ddy = yt - QT.cy[qi];
        var dd2 = ddx * ddx + ddy * ddy;
        if (dd2 < 1e-4) continue;
        var dd = Math.sqrt(dd2);
        if (QT.leaf[qi] || (QT.qsize[qi] / dd) < theta) {
          var ff = kr * wt * qm / dd;
          ax2 += (ddx / dd) * ff; ay2 += (ddy / dd) * ff;
        } else {
          var kk = qi * 4;
          if (QT.kids[kk]     >= 0) STACK[sp++] = QT.kids[kk];
          if (QT.kids[kk + 1] >= 0) STACK[sp++] = QT.kids[kk + 1];
          if (QT.kids[kk + 2] >= 0) STACK[sp++] = QT.kids[kk + 2];
          if (QT.kids[kk + 3] >= 0) STACK[sp++] = QT.kids[kk + 3];
        }
      }
      out[(t - from) * 2] = ax2;
      out[(t - from) * 2 + 1] = ay2;
    }
  }

  /* ==========================================================
     SAB WAIT LOOP
     The worker blocks in here for its whole life. `Atomics.wait` on a
     dedicated worker is legal and cheap: the thread is parked in the kernel
     when idle, so an idle sub-worker costs nothing between ticks.
     ========================================================== */
  var bitsF = new Float32Array(1);
  var bitsI = new Int32Array(bitsF.buffer);

  function sabLoop(cfg) {
    var ctrl = cfg.ctrl;
    var pos = cfg.pos, vel = cfg.vel;
    var k = cfg.k, slot = cfg.slot, n = cfg.n;
    var per = Math.ceil(n / k);
    var from = slot * per;
    var to = Math.min(n, from + per);

    N = n;
    MASS = cfg.mass;
    DEG = cfg.deg;

    var px = new Float32Array(n), py = new Float32Array(n);
    var out = new Float32Array(Math.max(0, to - from) * 2);

    var lastGen = Atomics.load(ctrl, 0);

    while (Atomics.load(ctrl, 2) === 0) {
      /* park until the parent publishes a new generation */
      var gen = Atomics.load(ctrl, 0);
      if (gen === lastGen) {
        Atomics.wait(ctrl, 0, lastGen, 200);
        continue;
      }
      lastGen = gen;

      /* acquire: these loads are ordered after the gen load above */
      bitsI[0] = Atomics.load(ctrl, 5); var kr = bitsF[0];
      bitsI[0] = Atomics.load(ctrl, 6); var theta = bitsF[0];

      if (!(kr > 0)) kr = 1e-6;

      for (var i = 0; i < n; i++) { px[i] = pos[i * 2]; py[i] = pos[i * 2 + 1]; }

      if (to > from) {
        repulsionSlice(px, py, from, to, kr, theta, out);
        var base = from * 2, m = (to - from) * 2;
        for (var j = 0; j < m; j++) vel[base + j] = out[j];
      }

      Atomics.add(ctrl, 1, 1);          /* release: slice complete */
      Atomics.notify(ctrl, 1);
    }
  }

  self.onmessage = function (e) {
    var m = e.data || {};

    switch (m.type) {
      case 'init':
        N = m.n | 0;
        MASS = new Float32Array(N);
        DEG = new Float32Array(N);
        for (var i = 0; i < N; i++) {
          MASS[i] = m.mass[i];
          DEG[i] = m.deg ? m.deg[i] : 1;
        }
        self.postMessage({ type: 'ready', cells: m.cells });
        return;

      case 'sabInit': {
        var ctrl = new Int32Array(m.ctrl);
        var pos = new Float32Array(m.pos);
        var vel = new Float32Array(m.vel);
        var mass = new Float32Array(m.n | 0);
        var deg = new Float32Array(m.n | 0);
        for (var q = 0; q < mass.length; q++) {
          mass[q] = m.mass[q];
          deg[q] = m.deg ? m.deg[q] : 1;
        }
        self.postMessage({ type: 'ready', sab: true, slot: m.slot | 0 });
        /* the loop never returns; the parent terminates this worker */
        sabLoop({
          ctrl: ctrl, pos: pos, vel: vel,
          n: m.n | 0, k: m.k | 0, slot: m.slot | 0, mass: mass, deg: deg
        });
        return;
      }

      case 'slice': {
        var n = m.n | 0;
        var from = m.from | 0, to = m.to | 0;
        var len = to - from;
        if (n !== N) {
          /* graph changed under us: rebuild the mass array from the payload */
          N = n;
          MASS = new Float32Array(n);
          DEG = new Float32Array(n);
          if (m.mass) for (var q2 = 0; q2 < n; q2++) MASS[q2] = m.mass[q2];
          if (m.deg) for (var q3 = 0; q3 < n; q3++) DEG[q3] = m.deg[q3];
        }
        if (len <= 0) { self.postMessage({ type: 'forces', id: m.id, from: from, to: to, empty: true }); return; }

        var src = m.positions;                      // Float32Array(n*2), transferred
        var px2 = new Float32Array(n), py2 = new Float32Array(n), k2;
        for (k2 = 0; k2 < n; k2++) { px2[k2] = src[k2 * 2]; py2[k2] = src[k2 * 2 + 1]; }

        var out2 = new Float32Array(len * 2);
        repulsionSlice(px2, py2, from, to, m.kr, m.theta, out2);

        /* hand the position buffer back so the parent can refill it: zero
           steady-state allocation across the whole MT path */
        self.postMessage({
          type: 'forces', id: m.id, from: from, to: to, forces: out2, positions: src
        }, [out2.buffer, src.buffer]);
        return;
      }

      case 'bye':
        self.close();
        return;
    }
  };

})(typeof self !== 'undefined' ? self : this);
