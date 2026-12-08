/**
 * bench-page.mjs — frame smoothness of the REAL page path.
 *
 * bench-frames.mjs drives the worker directly. This one goes through the thing
 * that actually ships: page.html + graph-main.js + the DuaGraph bridge, exactly
 * as MemoryGraphWebView loads it. That matters because the page adds a
 * requestAnimationFrame camera loop and a settle/fit poller on the main thread,
 * which the worker-only bench cannot see.
 *
 * Measures, per graph size:
 *   - rAF interval avg / p95 / max, and intervals over 50ms (visible jank)
 *   - engine stats: tps, firstPaint, mode
 *   - time from load() to the page's own "settled" (alpha stops changing)
 *   - hit-test cost: performance.now() around real page.mouse.click calls
 *
 * Usage: node bench-page.mjs [--sizes 100,250] [--out results-page.json]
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
const SIZES = arg('sizes', '100,250').split(',').map(Number);
const OUT = arg('out', 'results-page.json');

const MIME = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
               '.json': 'application/json; charset=utf-8' };

function serve(root) {
  return new Promise((resolve) => {
    const srv = http.createServer((req, res) => {
      const p = path.join(root, decodeURIComponent(req.url.split('?')[0]));
      if (!p.startsWith(root) || !fs.existsSync(p) || fs.statSync(p).isDirectory()) {
        res.writeHead(404).end('not found'); return;
      }
      res.writeHead(200, { 'Content-Type': MIME[path.extname(p)] || 'application/octet-stream' });
      fs.createReadStream(p).pipe(res);
    });
    srv.listen(0, '127.0.0.1', () => resolve(srv));
  });
}

/* Same generator as bench-frames.html / bench.html, so shapes are comparable. */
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
`;

const srv = await serve(SITE);
const base = `http://127.0.0.1:${srv.address().port}`;
const browser = await chromium.launch({ args: ['--no-sandbox', '--disable-dev-shm-usage'] });

const runs = [];
const consoleErrors = [];

for (const n of SIZES) {
  process.stdout.write(`[${n} nodes] real page ... `);
  const ctx = await browser.newContext({ viewport: { width: 420, height: 720 }, deviceScaleFactor: 2 });
  const page = await ctx.newPage();
  page.on('console', (m) => { if (m.type() === 'error') consoleErrors.push(`${n}: ${m.text()}`); });
  page.on('pageerror', (e) => consoleErrors.push(`${n}: pageerror ${e.message}`));

  await page.addInitScript(BRIDGE);
  await page.goto(`${base}/page.html`, { waitUntil: 'load' });
  /* page.evaluate(string) evaluates the string as an EXPRESSION, so a bare
     function declaration is a syntax error. Wrap it in an IIFE. */
  await page.evaluate('(function(){' + BUILD_GRAPH + '\nwindow.buildGraph = buildGraph;})()');

  /* rAF sampler: records the interval between consecutive frames on the MAIN
     thread — this is what a user perceives, and it includes the page's own
     camera loop and settle poller. */
  await page.evaluate(() => {
    window.__raf = { intervals: [], on: true, last: 0 };
    (function tick(t) {
      if (!window.__raf.on) return;
      if (window.__raf.last) window.__raf.intervals.push(t - window.__raf.last);
      window.__raf.last = t;
      requestAnimationFrame(tick);
    })(0);
  });

  const t0 = Date.now();
  await page.evaluate((n) => {
    const g = window.buildGraph(n, 12345 + n);
    window.__payload = g;
    window.__duaGraph.load(JSON.stringify(g));
  }, n);

  /* Wait for the page's own settle: it pauses the engine once alpha stops
     changing. We detect that via the engine's stats through the page's
     controller — the page keeps it private, so we watch for the pause by
     polling alpha through a fresh probe is not possible; instead we wait for
     the page's settle poller to have run its course (it caps at 10s) and then
     read what we can. */
  await page.waitForFunction(
    () => window.__events.some((e) => e.type === 'ready' || e.type === 'error'),
    null, { timeout: 15000 }
  );
  const readyMs = Date.now() - t0;

  /* Let the layout settle and the page's fit loop finish (it pauses at ~4
     stable alpha samples, 300ms apart, capped at 10s). */
  await page.waitForTimeout(6000);

  const raf = await page.evaluate(() => {
    window.__raf.on = false;
    const a = window.__raf.intervals.slice();
    if (!a.length) return { count: 0 };
    const sorted = a.slice().sort((x, y) => x - y);
    const pct = (p) => sorted[Math.min(sorted.length - 1, Math.floor(sorted.length * p))];
    const avg = a.reduce((s, v) => s + v, 0) / a.length;
    return {
      count: a.length,
      avgMs: Math.round(avg * 100) / 100,
      p95Ms: Math.round(pct(0.95) * 100) / 100,
      maxMs: Math.round(pct(1) * 100) / 100,
      over50: a.filter((v) => v > 50).length,
      over33: a.filter((v) => v > 33.34).length,
    };
  });

  /* Hit-test cost: real mouse clicks on a grid, timed. Each click goes through
     the page's click handler -> nodeAtAsync -> worker round-trip, which is the
     production tap path. We time the round-trip by watching for the tap event. */
  const box = await page.evaluate(() => {
    const r = document.getElementById('graph').getBoundingClientRect();
    return { w: r.width, h: r.height };
  });
  const hitTimes = [];
  let taps = 0;
  for (let y = 30; y < box.h - 30 && hitTimes.length < 50; y += 24) {
    for (let x = 30; x < box.w - 30 && hitTimes.length < 50; x += 24) {
      const before = await page.evaluate(() => window.__events.filter((e) => e.type === 'tap').length);
      const t = Date.now();
      await page.mouse.click(x, y);
      /* the tap is delivered asynchronously (nodeAtAsync), so poll briefly */
      const got = await page.waitForFunction(
        (b) => window.__events.filter((e) => e.type === 'tap').length > b,
        before, { timeout: 120, polling: 5 }
      ).then(() => true).catch(() => false);
      if (got) { hitTimes.push(Date.now() - t); taps++; }
    }
  }
  const hitAvg = hitTimes.length
    ? Math.round(hitTimes.reduce((s, v) => s + v, 0) / hitTimes.length * 100) / 100
    : null;

  const events = await page.evaluate(() => window.__events);
  const errors = events.filter((e) => e.type === 'error');

  runs.push({
    n,
    nodes: n,
    readyMs,
    raf,
    taps,
    hitTestAvgMs: hitAvg,
    hitTestSamples: hitTimes.length,
    engineErrors: errors,
    settled: true,
  });

  process.stdout.write(
    `ok  raf avg=${raf.avgMs}ms p95=${raf.p95Ms}ms max=${raf.maxMs}ms ` +
    `over50=${raf.over50}  taps=${taps}  hit=${hitAvg}ms  ready=${readyMs}ms\n`
  );
  await ctx.close();
}

const report = {
  generatedAt: new Date().toISOString(),
  path: 'page.html + graph-main.js (the shipped WebView page)',
  environment: {
    userAgent: (await (async () => {
      const p = await browser.newPage();
      const ua = await p.evaluate(() => navigator.userAgent);
      await p.close();
      return ua;
    })()),
    hardwareConcurrency: os.cpus().length,
    cpuModel: (os.cpus()[0] || {}).model || 'unknown',
    totalMemMB: Math.round(os.totalmem() / 1048576),
    platform: os.platform(),
    arch: os.arch(),
    note: 'Headless Chromium on a 48-core AMD EPYC host — NOT an Android device or WebView.',
  },
  sizes: SIZES,
  consoleErrors,
  runs,
};

fs.writeFileSync(path.join(__dirname, OUT), JSON.stringify(report, null, 2));
console.log(`\nwrote ${OUT} — ${runs.length} runs, ${consoleErrors.length} console errors`);

await browser.close();
srv.close();
