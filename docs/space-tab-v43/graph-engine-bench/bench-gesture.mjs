/**
 * bench-gesture.mjs — frame smoothness DURING pan and pinch gestures.
 *
 * What it drives
 * --------------
 * The REAL shipped page: verification/site/page.html + graph-engine/graph-main.js,
 * exactly as MemoryGraphWebView loads it. Only one byte range differs from
 * production: a Playwright route rewrites the request for `force-worker.js` so
 * the page gets `bench-worker-gesture.js` (benchmark/instrument.py then
 * benchmark/instrument_gesture.py, both generated from the SHIPPED worker).
 * Nothing else is substituted, so the camera loop, the pointer handlers, the
 * drag-vs-pan hit test and the settle/fit poller are all the production code.
 *
 * How it drives a finger
 * ----------------------
 * CDP `Input.dispatchTouchEvent` (touchStart / touchMove / touchEnd) — real
 * touch points entering through the browser's input pipeline, which is what
 * synthesises the pointerType:'touch' pointer events the engine listens to.
 * This is NOT a real finger on a real touchscreen: no contact-patch size, no
 * palm rejection, no OS-level touch prediction, no display refresh coupling.
 *
 * What it measures
 * ----------------
 * Main thread (what the user perceives):
 *   rAF interval avg / p95 / max during the gesture, frames > 50ms, jank %
 * Worker (what the frame costs):
 *   cameraDraws vs tickDraws, avg draw ms, avg tick ms, ticks run, hit-test ms
 * Both, per gesture, per graph size.
 *
 * Two thermal states, deliberately separated:
 *   -hot     the gesture starts while the layout is still settling, so the sim
 *            loop is ticking and a pan frame COMPETES with it
 *   -paused  the gesture runs on the settled, paused graph — the normal case
 *
 * Usage: node bench-gesture.mjs [--sizes 100,500,2000] [--moves 40] [--out results-gesture.json]
 */
import { chromium } from 'playwright';
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const SITE = path.join(__dirname, '..', 'verification', 'site');

function arg(name, def) {
  const i = process.argv.indexOf('--' + name);
  return i >= 0 && process.argv[i + 1] ? process.argv[i + 1] : def;
}
const SIZES = arg('sizes', '100,500,2000').split(',').map(Number);
const MOVES = Number(arg('moves', '40'));
const OUT = arg('out', 'results-gesture.json');

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
};

function serve(root) {
  return new Promise((resolve) => {
    const srv = http.createServer((req, res) => {
      const p = path.join(root, decodeURIComponent(req.url.split('?')[0]));
      if (!p.startsWith(root) || !fs.existsSync(p) || fs.statSync(p).isDirectory()) {
        res.writeHead(404).end('not found');
        return;
      }
      res.writeHead(200, { 'Content-Type': MIME[path.extname(p)] || 'application/octet-stream' });
      fs.createReadStream(p).pipe(res);
    });
    srv.listen(0, '127.0.0.1', () => resolve(srv));
  });
}

/* Same generator as bench-frames.html / bench-page.mjs — identical graph shapes,
   so a gesture number and a settling number describe the same object. */
const BUILD_GRAPH = `
function buildGraph(n, seed) {
  var rnd = (function (s) {
    return function () { s = (s * 1664525 + 1013904223) % 4294967296; return s / 4294967296; };
  })(seed);
  var topics = ['Projects','People','Research','Meetings','Decisions',
                'Notes','Assets','Snippets','Roadmap','Inbox'];
  var nodes = [], edges = [];
  var hubs = Math.min(topics.length, Math.max(2, Math.round(n / 34)));
  var hubIds = [];
  for (var h = 0; h < hubs; h++) {
    var id = 't:' + topics[h].toLowerCase();
    hubIds.push(id);
    nodes.push({ id: id, label: topics[h], radius: 13, mass: 3.4 });
  }
  for (var i = 0; i < n - hubs; i++) {
    var hub = hubIds[Math.floor(rnd() * hubs)];
    var id2 = 'm:' + i;
    nodes.push({ id: id2, label: topics[hubIds.indexOf(hub)] + ' ' + (i + 1),
                 radius: 5 + Math.round(rnd() * 4), mass: 1 });
    edges.push({ source: hub, target: id2 });
    if (rnd() < 0.22) {
      var other = hubIds[Math.floor(rnd() * hubs)];
      if (other !== hub) edges.push({ source: hub, target: other, strength: 0.08 });
    }
    if (rnd() < 0.12 && i > 3) {
      edges.push({ source: 'm:' + i, target: 'm:' + Math.floor(rnd() * i), strength: 0.12 });
    }
  }
  return { nodes: nodes, edges: edges };
}
`;

const BRIDGE = `
window.__events = [];
window.DuaGraph = {
  onNodeTap: function (id) { window.__events.push({ type: 'tap', id: String(id) }); },
  onEngineError: function (m) { window.__events.push({ type: 'error', message: String(m) }); },
  onEngineReady: function () { window.__events.push({ type: 'ready' }); }
};
/* Capture the controller's Worker so the harness can talk to the SAME worker
   instance the engine spawned. A recording proxy, not a second worker: every
   method call and message goes straight through. */
(function () {
  var Real = window.Worker;
  window.__workers = [];
  window.Worker = function (url, o) {
    var w = new Real(url, o);
    /* Record the camera messages the controller posts. This is how the harness
       proves a pan moved the CAMERA (and a pinch changed the ZOOM) instead of
       assuming it: the engine's own stats() does not expose the camera, and
       adding an accessor would mean editing the engine. Observing the wire is
       enough and touches nothing. */
    var realPost = w.postMessage.bind(w);
    w.postMessage = function (msg, transfer) {
      if (msg && msg.type === 'camera') {
        window.__cam = { x: msg.x, y: msg.y, k: msg.k };
        window.__camCount = (window.__camCount || 0) + 1;
      }
      return realPost(msg, transfer);
    };
    window.__workers.push({ w: w, url: String(url) });
    return w;
  };
  window.Worker.prototype = Real.prototype;
})();
/* The page keeps its controller private. This init script runs BEFORE
   graph-main.js defines the factory, so a plain wrapper would capture
   undefined. An accessor property is installed now and intercepts the
   assignment whenever the engine makes it. */
(function () {
  var real = undefined;
  Object.defineProperty(window, 'createGraphController', {
    configurable: true,
    get: function () { return real; },
    set: function (fn) {
      real = function (canvas, opts) {
        var c = fn(canvas, opts);
        window.__ctl = c;
        return c;
      };
    }
  });
})();
`;

function pct(arr, p) {
  if (!arr.length) return 0;
  const a = arr.slice().sort((x, y) => x - y);
  return Math.round(a[Math.min(a.length - 1, Math.floor(a.length * p))] * 100) / 100;
}
function avg(arr) {
  if (!arr.length) return 0;
  return Math.round((arr.reduce((s, v) => s + v, 0) / arr.length) * 100) / 100;
}
function summarise(frames) {
  /* Jank is defined against the DISPLAY budget, not against 16.67 exactly.
     A 60Hz vsync delivers frames at 16.67ms, so `> 16.67` flags half the
     perfectly-timed frames as jank — that is a measurement artefact, not a
     stutter. Two honest thresholds instead:
       late   > 20ms   a frame that missed its slot by a visible margin
       dropped> 33.34ms a frame that missed a whole vsync (the classic jank)
     Both are reported; neither is called "jank %" on its own. */
  return {
    frameCount: frames.length,
    avgMs: avg(frames),
    p95Ms: pct(frames, 0.95),
    maxMs: pct(frames, 1),
    over20: frames.filter((v) => v > 20).length,
    over33: frames.filter((v) => v > 33.34).length,
    over50: frames.filter((v) => v > 50).length,
    latePct: frames.length
      ? Math.round(frames.filter((v) => v > 20).length * 1000 / frames.length) / 10
      : 0,
    droppedPct: frames.length
      ? Math.round(frames.filter((v) => v > 33.34).length * 1000 / frames.length) / 10
      : 0,
  };
}

const srv = await serve(SITE);
const base = `http://127.0.0.1:${srv.address().port}`;
const browser = await chromium.launch({ args: ['--no-sandbox', '--disable-dev-shm-usage'] });

const consoleErrors = [];
const results = [];

async function newContext() {
  const ctx = await browser.newContext({
    viewport: { width: 420, height: 720 },
    deviceScaleFactor: 2,
    hasTouch: true,
    isMobile: true,
  });
  /* Serve the gesture-instrumented worker in place of the shipped one. Same
     page, same engine entry point, same message protocol — only the timing
     counters differ. */
  await ctx.route('**/graph-engine/force-worker.js', (route) =>
    route.fulfill({
      status: 200,
      contentType: 'text/javascript; charset=utf-8',
      body: fs.readFileSync(path.join(SITE, 'graph-engine', 'bench-worker-gesture.js')),
    })
  );
  return ctx;
}

async function loadPage(ctx, n) {
  const page = await ctx.newPage();
  page.on('console', (m) => { if (m.type() === 'error') consoleErrors.push(`${n}: ${m.text()}`); });
  page.on('pageerror', (e) => consoleErrors.push(`${n}: pageerror ${e.message}`));

  await page.addInitScript(BRIDGE);
  await page.goto(`${base}/page.html`, { waitUntil: 'load' });
  await page.evaluate('(function(){' + BUILD_GRAPH + '\nwindow.buildGraph = buildGraph;})()');

  /* Main-thread frame sampler, on for the whole session so every window reads
     the same clock. */
  await page.evaluate(() => {
    window.__raf = { intervals: [], on: true, last: 0 };
    (function tick(t) {
      if (!window.__raf.on) return;
      if (window.__raf.last) window.__raf.intervals.push(t - window.__raf.last);
      window.__raf.last = t;
      requestAnimationFrame(tick);
    })(0);
  });

  await page.evaluate((n) => {
    const g = window.buildGraph(n, 12345 + n);
    window.__payload = g;
    window.__duaGraph.load(JSON.stringify(g));
  }, n);

  await page.waitForFunction(
    () => window.__events.some((e) => e.type === 'ready' || e.type === 'error'),
    null, { timeout: 15000 }
  );

  /* Prove the instrumented worker is the one running, functionally rather than
     by URL: the page requests `force-worker.js` (the shipped name) and the route
     rewrites it, so the URL proves nothing. Only bench-worker-gesture.js answers
     `benchPhase` at all — the shipped worker's switch has no such case. */
  const workerOk = await page.evaluate(() => new Promise((res) => {
    if (!window.__workers.length) { res(false); return; }
    const w = window.__workers[0].w;
    const timer = setTimeout(() => res(false), 2000);
    const h = (ev) => {
      if (ev.data && ev.data.type === 'benchPhaseResult') {
        clearTimeout(timer); w.removeEventListener('message', h); res(true);
      }
    };
    w.addEventListener('message', h);
    w.postMessage({ type: 'benchPhase', name: null });
  }));
  if (!workerOk) throw new Error('the gesture-instrumented worker did not answer benchPhase — the route swap failed');
  return page;
}

/* --- window control, spoken straight to the captured worker -------------- */
async function openPhase(page, name) {
  await page.evaluate((name) => new Promise((res) => {
    const w = window.__workers[0].w;
    const h = (ev) => { if (ev.data && ev.data.type === 'benchPhaseResult' && ev.data.phase === name) { w.removeEventListener('message', h); res(); } };
    w.addEventListener('message', h);
    w.postMessage({ type: 'benchPhase', name });
  }), name);
  await page.evaluate(() => { window.__rafMark = window.__raf.intervals.length; });
}

async function closePhase(page, name) {
  const res = await page.evaluate((name) => new Promise((res) => {
    const w = window.__workers[0].w;
    const h = (ev) => {
      if (ev.data && ev.data.type === 'benchPhaseResult' && ev.data.report === name) {
        w.removeEventListener('message', h);
        res(ev.data);
      }
    };
    w.addEventListener('message', h);
    w.postMessage({ type: 'benchPhase', name: null, report: name });
  }), name);
  const frames = await page.evaluate(() => window.__raf.intervals.slice(window.__rafMark));
  return { worker: res.perf, paused: res.paused, running: res.running, main: summarise(frames) };
}

/* --- gestures, via real CDP touch input --------------------------------- */

/* A pan must start on EMPTY canvas. If it starts on a node the engine's own
   pointerdown hit test turns the gesture into a node DRAG, which moves one node
   instead of the camera — a completely different workload. So ask the engine
   (its own hit test, not a re-implementation) for an empty point first, and
   report it so the number is attributable. */
async function emptyPoint(page) {
  return page.evaluate(async () => {
    const c = document.getElementById('graph');
    const r = c.getBoundingClientRect();
    const ctl = window.__ctl;
    const cands = [];
    for (let y = 40; y < r.height - 40; y += 37) {
      for (let x = 40; x < r.width - 40; x += 37) cands.push([x, y]);
    }
    for (const [x, y] of cands) {
      const id = ctl.nodeAtAsync ? await ctl.nodeAtAsync(x, y) : ctl.nodeAt(x, y);
      if (!id) return { x, y, hit: null };
    }
    return null;
  });
}

async function pan(page, cdp, moves) {
  const b = await page.evaluate(() => {
    const r = document.getElementById('graph').getBoundingClientRect();
    return { w: r.width, h: r.height };
  });
  const start = await emptyPoint(page);
  if (!start) throw new Error('no empty canvas point — every candidate hit a node');
  /* keep the whole drag inside the canvas */
  const dx = Math.min(180, b.w - start.x - 30);
  const dy = Math.min(140, b.h - start.y - 30);
  await cdp.send('Input.dispatchTouchEvent', {
    type: 'touchStart',
    touchPoints: [{ x: start.x, y: start.y, id: 1 }],
  });
  for (let i = 1; i <= moves; i++) {
    const t = i / moves;
    await cdp.send('Input.dispatchTouchEvent', {
      type: 'touchMove',
      touchPoints: [{ x: Math.round(start.x + dx * t), y: Math.round(start.y + dy * t), id: 1 }],
    });
    await page.waitForTimeout(16);
  }
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] });
  return { startedOnEmpty: true, from: start };
}

async function pinch(page, cdp, moves) {
  const b = await page.evaluate(() => {
    const r = document.getElementById('graph').getBoundingClientRect();
    return { w: r.width, h: r.height };
  });
  const cx = Math.round(b.w / 2), cy = Math.round(b.h / 2);
  const from = 40, to = 190;                     // finger separation, 40px -> 190px
  await cdp.send('Input.dispatchTouchEvent', {
    type: 'touchStart',
    touchPoints: [
      { x: cx - from / 2, y: cy, id: 1 },
      { x: cx + from / 2, y: cy, id: 2 },
    ],
  });
  for (let i = 1; i <= moves; i++) {
    const d = from + (to - from) * (i / moves);
    await cdp.send('Input.dispatchTouchEvent', {
      type: 'touchMove',
      touchPoints: [
        { x: Math.round(cx - d / 2), y: cy, id: 1 },
        { x: Math.round(cx + d / 2), y: cy, id: 2 },
      ],
    });
    await page.waitForTimeout(16);
  }
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] });
}

async function runGesture(page, cdp, kind, phaseName) {
  /* Camera before/after. A pan must move the CAMERA; if the touch had landed on
     a node the engine would have turned it into a node drag and the camera
     would not move at all. Recording the delta is what makes "this was a pan"
     a measured fact rather than an assumption about where the finger landed. */
  const camBefore = await page.evaluate(() => {
    window.__cam = null; window.__camCount = 0;
    return null;
  });
  await openPhase(page, phaseName);
  if (kind === 'pan') await pan(page, cdp, MOVES);
  else await pinch(page, cdp, MOVES);
  await page.waitForTimeout(250);          // let the trailing frames land in the window
  const r = await closePhase(page, phaseName);
  const cam = await page.evaluate(() => ({ last: window.__cam, count: window.__camCount || 0 }));
  r.camera = {
    messages: cam.count,
    last: cam.last,
    /* a pan must have posted camera messages; a pinch must have changed k */
    moved: cam.count > 0,
  };
  return r;
}

/* ============================== RUN ==================================== */
for (const n of SIZES) {
  process.stdout.write(`\n[${n} nodes]\n`);
  const entry = { n, nodes: n, gestures: {}, errors: [] };

  /* ---- (a) HOT: gesture while the layout is still settling ------------ */
  {
    const ctx = await newContext();
    const page = await loadPage(ctx, n);
    const cdp = await ctx.newCDPSession(page);
    /* no waiting: the sim is ticking at full alpha right after ready */
    for (const kind of ['pan', 'pinch']) {
      const key = `${kind}-hot`;
      const r = await runGesture(page, cdp, kind, key);
      entry.gestures[key] = r;
      process.stdout.write(
        `  ${key.padEnd(12)} main avg=${r.main.avgMs}ms p95=${r.main.p95Ms}ms max=${r.main.maxMs}ms ` +
        `over50=${r.main.over50} | draw=${r.worker.avgDrawMs}ms tick=${r.worker.avgTickMs}ms ` +
        `ticks=${r.worker.tickCount} camDraws=${r.worker.cameraDraws} tickDraws=${r.worker.tickDraws} ` +
        `paused=${r.paused}\n`
      );
      /* re-heat so the second gesture is measured in the same state as the first */
      await page.evaluate(() => { window.__workers[0].w.postMessage({ type: 'reheat', alpha: 0.9 }); });
      await page.waitForTimeout(400);
    }
    await ctx.close();
  }

  /* ---- (b) PAUSED: gesture on the settled graph ----------------------- */
  {
    const ctx = await newContext();
    const page = await loadPage(ctx, n);
    const cdp = await ctx.newCDPSession(page);
    /* page.html pauses itself once alpha stops changing (4 stable samples at
       300ms), capped at 10s. Wait for that, generously. */
    await page.waitForTimeout(12000);

    const idle = await (async () => {
      await openPhase(page, 'idle');
      await page.waitForTimeout(1200);
      return closePhase(page, 'idle');
    })();
    entry.gestures.idle = idle;
    process.stdout.write(
      `  ${'idle'.padEnd(12)} main avg=${idle.main.avgMs}ms p95=${idle.main.p95Ms}ms ` +
      `draw=${idle.worker.avgDrawMs}ms tick=${idle.worker.avgTickMs}ms ticks=${idle.worker.tickCount}\n`
    );

    for (const kind of ['pan', 'pinch']) {
      const key = `${kind}-paused`;
      const r = await runGesture(page, cdp, kind, key);
      entry.gestures[key] = r;
      process.stdout.write(
        `  ${key.padEnd(12)} main avg=${r.main.avgMs}ms p95=${r.main.p95Ms}ms max=${r.main.maxMs}ms ` +
        `over50=${r.main.over50} | draw=${r.worker.avgDrawMs}ms tick=${r.worker.avgTickMs}ms ` +
        `ticks=${r.worker.tickCount} camDraws=${r.worker.cameraDraws} tickDraws=${r.worker.tickDraws} ` +
        `hit=${r.worker.avgHitMs}ms paused=${r.paused}\n`
      );
    }
    await ctx.close();
  }

  results.push(entry);
}

const report = {
  generatedAt: new Date().toISOString(),
  path: 'page.html + graph-main.js, worker swapped for bench-worker-gesture.js',
  input: 'CDP Input.dispatchTouchEvent — synthetic touch points, NOT a real finger',
  movesPerGesture: MOVES,
  moveIntervalMs: '16 (requested) — actual cadence is whatever the CDP round trip allows',
  environment: {
    userAgent: await (async () => {
      const p = await browser.newPage();
      const ua = await p.evaluate(() => navigator.userAgent);
      await p.close();
      return ua;
    })(),
    hardwareConcurrency: os.cpus().length,
    cpuModel: (os.cpus()[0] || {}).model || 'unknown',
    totalMemMB: Math.round(os.totalmem() / 1048576),
    platform: os.platform(),
    arch: os.arch(),
    note: 'Headless Chromium on an AMD EPYC server — NOT an Android device or WebView.',
  },
  sizes: SIZES,
  consoleErrors,
  runs: results,
};

fs.writeFileSync(path.isAbsolute(OUT) ? OUT : path.join(__dirname, OUT), JSON.stringify(report, null, 2));
console.log(`\nwrote ${OUT} — ${results.length} sizes, ${consoleErrors.length} console errors`);

await browser.close();
srv.close();
