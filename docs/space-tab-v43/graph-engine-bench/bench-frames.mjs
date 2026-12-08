/**
 * bench-frames.mjs — measure frame smoothness of the SHIPPED graph engine.
 *
 * Runs the production offscreen path (physics + draw both in the worker) in a
 * real Chromium, at several graph sizes, and reports:
 *   - avg / p95 / max frame interval  (ms)  -> FPS
 *   - avg / p95 tick time             (ms)  -> layout cost
 *   - avg / p95 draw time             (ms)  -> canvas cost
 *   - long frames (work > 16.67ms) and dropped frames (interval > 33.3ms)
 *   - settle time (kick -> simulation end)
 *
 * Usage: node bench-frames.mjs [--sizes 100,250,500] [--budget 20000] [--out results-frames.json]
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

const SIZES = arg('sizes', '100,250,500').split(',').map(Number);
const BUDGET = Number(arg('budget', '20000'));
const OUT = arg('out', 'results-frames.json');

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
};

const server = http.createServer((req, res) => {
  const url = decodeURIComponent(req.url.split('?')[0]);
  const file = path.join(__dirname, url === '/' ? 'bench-frames.html' : url);
  if (!file.startsWith(__dirname)) { res.writeHead(403).end(); return; }
  fs.readFile(file, (err, buf) => {
    if (err) { res.writeHead(404).end('not found'); return; }
    res.writeHead(200, {
      'Content-Type': MIME[path.extname(file)] || 'application/octet-stream',
      'Cache-Control': 'no-store',
    });
    res.end(buf);
  });
});

const port = await new Promise((r) => server.listen(0, '127.0.0.1', () => r(server.address().port)));
const base = `http://127.0.0.1:${port}`;

const browser = await chromium.launch({
  args: ['--no-sandbox', '--disable-dev-shm-usage', '--enable-features=SharedArrayBuffer'],
});
const page = await browser.newPage({ viewport: { width: 1280, height: 900 } });
const consoleErrors = [];
page.on('console', (m) => { if (m.type() === 'error') consoleErrors.push(m.text()); });
page.on('pageerror', (e) => consoleErrors.push('pageerror: ' + e.message));

await page.goto(base + '/bench-frames.html', { waitUntil: 'domcontentloaded' });

const env = await page.evaluate(() => ({
  hardwareConcurrency: navigator.hardwareConcurrency || 0,
  userAgent: navigator.userAgent,
  offscreenCanvas: typeof OffscreenCanvas !== 'undefined',
  sharedArrayBuffer: typeof SharedArrayBuffer !== 'undefined',
}));

const runs = [];
for (const n of SIZES) {
  process.stdout.write(`[${n} nodes] running ... `);
  try {
    const r = await page.evaluate(
      ({ n, budget }) => window.runBench(n, { budgetMs: budget }),
      { n, budget: BUDGET }
    );
    runs.push(r);
    const l = r.last || {};
    process.stdout.write(
      `ok  frames=${l.frames}  avg=${l.avgFrameMs}ms  p95=${l.p95FrameMs}ms  ` +
      `tick=${l.avgTickMs}ms  draw=${l.avgDrawMs}ms  jank=${l.jankPct}%  ` +
      `settle=${l.settleMs}ms  (${r.reason})\n`
    );
  } catch (e) {
    runs.push({ n, error: String(e) });
    process.stdout.write(`FAIL ${e}\n`);
  }
}

const report = {
  generatedAt: new Date().toISOString(),
  environment: {
    ...env,
    osCores: os.cpus().length,
    cpuModel: (os.cpus()[0] || {}).model || 'unknown',
    totalMemMB: Math.round(os.totalmem() / 1048576),
    platform: os.platform(),
    arch: os.arch(),
    note: 'Headless Chromium in a 1-vCPU sandbox — NOT an Android device.',
  },
  sizes: SIZES,
  budgetMs: BUDGET,
  consoleErrors,
  runs,
};

fs.writeFileSync(path.join(__dirname, OUT), JSON.stringify(report, null, 2));
console.log(`\nwrote ${OUT} — ${runs.length} runs, ${consoleErrors.length} console errors`);
console.log('env:', JSON.stringify(report.environment));

await browser.close();
server.close();
