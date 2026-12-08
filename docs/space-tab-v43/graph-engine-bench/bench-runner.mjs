/**
 * bench-runner.mjs — headless Chromium driver for the layout-engine benchmark.
 *
 * Runs bench-worker.js directly (same physics as production, no page UI in the
 * way) and writes a JSON report. Designed to run on a multi-core CI host:
 * GitHub Actions ubuntu-latest gives 4 vCPU, which is the minimum needed for
 * the multi-threaded FA2 speedup to be measurable at all.
 *
 * v9: the static server can send COOP+COEP, which is what makes
 * `SharedArrayBuffer` exist in the page. That is the only way to test the new
 * shared-memory transport honestly, because the production host does not send
 * those headers. `--isolate 0` runs the same plan WITHOUT them, which is
 * exactly the transferables fallback path.
 *
 * Usage:  node bench-runner.mjs [--out results.json] [--sizes 1200,2000,3000,10000]
 *                               [--threads 2,4,8] [--reps 1] [--isolate 1]
 *                               [--engines force,fa2,fa2-linlog,fa2-sm,fa2-dh,fa2-mt-sab,fa2-mt-xfer]
 *                               [--timeout 600]
 */
import { chromium } from 'playwright';
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));

function arg(name, def) {
  const i = process.argv.indexOf('--' + name);
  return i >= 0 && process.argv[i + 1] ? process.argv[i + 1] : def;
}

const OUT = arg('out', 'results.json');
const SIZES = arg('sizes', '1200,2000,3000').split(',').map(Number);
const THREADS = arg('threads', '2,4,8').split(',').map(Number);
const REPS = Number(arg('reps', '1'));
const ISOLATE = arg('isolate', '1') === '1';
const TIMEOUT_S = Number(arg('timeout', '600'));
const ENGINES = arg('engines', 'force,fa2,fa2-linlog,fa2-mt').split(',');

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.ts': 'text/plain; charset=utf-8',
};

/* The isolation headers are the whole point of the v9 run:
     COOP: same-origin          -> severs the opener, required for isolation
     COEP: require-corp         -> every subresource must opt in
     CORP on our own responses  -> that opt-in, and it also covers workers
   Without COEP: require-corp the browser leaves `crossOriginIsolated` false
   and `SharedArrayBuffer` undefined, which is precisely the fallback case. */
function isolationHeaders(extra = {}) {
  if (!ISOLATE) return { ...extra };
  return {
    'Cross-Origin-Opener-Policy': 'same-origin',
    'Cross-Origin-Embedder-Policy': 'require-corp',
    'Cross-Origin-Resource-Policy': 'same-origin',
    ...extra,
  };
}

/* ---- tiny static server (workers need real HTTP, not file://) ---- */
const server = http.createServer((req, res) => {
  const url = decodeURIComponent(req.url.split('?')[0]);
  const file = path.join(__dirname, url === '/' ? 'bench.html' : url);
  if (!file.startsWith(__dirname)) { res.writeHead(403, isolationHeaders()).end(); return; }
  fs.readFile(file, (err, buf) => {
    if (err) { res.writeHead(404, isolationHeaders()).end('not found'); return; }
    res.writeHead(200, isolationHeaders({
      'Content-Type': MIME[path.extname(file)] || 'application/octet-stream',
      'Cache-Control': 'no-store',
    }));
    res.end(buf);
  });
});

const port = await new Promise((r) => server.listen(0, '127.0.0.1', () => r(server.address().port)));
const base = `http://127.0.0.1:${port}`;

const browser = await chromium.launch({
  args: [
    '--no-sandbox',
    '--disable-dev-shm-usage',
    /* keep every core available: Chromium otherwise caps renderer threads and
       the whole point of this run is measuring real parallelism */
    '--enable-features=SharedArrayBuffer',
  ],
});
const page = await browser.newPage();
const consoleErrors = [];
page.on('console', (m) => { if (m.type() === 'error') consoleErrors.push(m.text()); });
page.on('pageerror', (e) => consoleErrors.push('pageerror: ' + e.message));

await page.goto(base + '/bench.html', { waitUntil: 'domcontentloaded' });

/* ---- environment probe: what the browser actually sees ---- */
const env = await page.evaluate(() => ({
  hardwareConcurrency: navigator.hardwareConcurrency || 0,
  deviceMemory: navigator.deviceMemory || null,
  userAgent: navigator.userAgent,
  sharedArrayBuffer: typeof SharedArrayBuffer !== 'undefined',
  crossOriginIsolated: !!self.crossOriginIsolated,
  offscreenCanvas: typeof OffscreenCanvas !== 'undefined',
}));

const osCores = os.cpus().length;
const osLoad = os.loadavg();

/* ---- one benchmark run, driven from the page ---- */
async function runOne(n, engine, threads) {
  return page.evaluate(
    ({ n, engine, threads }) => new Promise((resolve, reject) => {
      // buildGraph lives in bench.html; reuse it so the graph is identical
      const g = window.buildGraph(n, 12345 + n);
      let w;
      try { w = new Worker('bench-worker.js'); } catch (e) { reject(String(e)); return; }
      const id = n + ':' + engine + ':' + threads;
      const timer = setTimeout(() => {
        try { w.terminate(); } catch (e) {}
        reject('timeout ' + id);
      }, 900000);
      w.onmessage = (ev) => {
        const m = ev.data;
        if (!m || m.type === 'busy') return;
        if (m.type !== 'benchResult' || m.id !== id) return;
        clearTimeout(timer);
        try { w.terminate(); } catch (e) {}
        resolve(m);
      };
      w.onerror = (err) => {
        clearTimeout(timer);
        try { w.terminate(); } catch (e) {}
        reject((err && err.message) || 'worker error');
      };
      w.postMessage({
        type: 'bench', id,
        nodes: g.nodes, links: g.edges,
        engine, threads,
        maxTicks: 4000, alphaMin: 0.001,
        width: 1200, height: 800,
      });
    }),
    { n, engine, threads }
  );
}

const runs = [];
const plan = [];
for (const n of SIZES) {
  for (const e of ENGINES) {
    if (e.endsWith('-mt') || e.endsWith('-mt-sab') || e.endsWith('-mt-xfer')) {
      for (const t of THREADS) plan.push({ n, engine: e, threads: t });
    } else {
      plan.push({ n, engine: e, threads: 1 });
    }
  }
}

let done = 0;
const started = Date.now();
for (const p of plan) {
  for (let rep = 0; rep < REPS; rep++) {
    const label = `${p.n} · ${p.engine}${/-mt/.test(p.engine) ? ' ×' + p.threads : ''}`;
    process.stdout.write(`[${++done}/${plan.length * REPS}] ${label} ... `);
    try {
      const r = await runOne(p.n, p.engine, p.threads);
      runs.push({ ...r, rep });
      process.stdout.write(
        `ok  ${r.tps} tps  ${r.settleMs}ms  ticks=${r.ticks}` +
        (regexMt(p.engine) ? `  [${r.mtTransport || 'none'}${r.mtActive ? '' : ' INACTIVE'}]` : '') + '\n'
      );
    } catch (e) {
      runs.push({ n: p.n, engine: p.engine, threads: p.threads, rep, error: String(e) });
      process.stdout.write(`FAIL ${e}\n`);
    }
  }
}

function regexMt(e) { return /-mt/.test(e); }

const report = {
  generatedAt: new Date().toISOString(),
  isolated: ISOLATE,
  environment: {
    ...env,
    osCores,
    osLoad,
    platform: os.platform(),
    release: os.release(),
    arch: os.arch(),
    cpuModel: (os.cpus()[0] || {}).model || 'unknown',
    totalMemMB: Math.round(os.totalmem() / 1048576),
    allocatableCpus: typeof os.availableParallelism === 'function' ? os.availableParallelism() : null,
  },
  sizes: SIZES,
  engines: ENGINES,
  threadCounts: THREADS,
  reps: REPS,
  elapsedMs: Date.now() - started,
  consoleErrors,
  runs,
};

fs.writeFileSync(path.join(__dirname, OUT), JSON.stringify(report, null, 2));
console.log(`\nwrote ${OUT} — ${runs.length} runs, ${consoleErrors.length} console errors`);
console.log('env:', JSON.stringify(report.environment));

await browser.close();
server.close();
