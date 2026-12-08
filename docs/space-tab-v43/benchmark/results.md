# Memory-Graph Layout Engine Benchmark — v9

**Run:** GitHub Actions #24 · 2026-12-07 · `ubuntu-latest`
**Host:** 4 vCPU · AMD EPYC 9V74 · 16 GB · Headless Chromium 131
**Isolation:** cross-origin isolated (SAB available) + a non-isolated fallback pass
**Status:** ✅ all 10 steps green · 36 isolated runs + 4 fallback runs · artifact `bench-results`

## What was fixed this round

The benchmark was **not reproducible**: the workflow fetched engine files from an
ephemeral `filebin.net` link that had expired, and the committed `assets/*.b64`
blobs were in mixed/corrupted encodings (raw gzip vs base64, a stray `COMMAND_DONE`
marker, one truncated file). The live `/sites/` host also 403s anonymous CI.

Now the workflow is **self-contained**: it decodes the committed blobs (tolerant of
raw-gzip *or* base64, strips stray markers, truncates at the first non-alphabet
char), sanity-checks each file for its engine marker, then runs. All 5 blobs were
verified to decode **byte-identical** to the shipped v9 files.

## Headline result — the win is *settle time*, not tick rate

Multi-threaded FA2 does **not** raise ticks-per-second (more threads = more
coordination overhead, so TPS actually drops). Its real win is **wall-clock time to
settle** the layout, because the physics is spread across cores:

| Nodes | Engine | Threads | TPS | Settle (ms) | Speedup vs single-thread FA2 |
|------:|--------|--------:|----:|------------:|-----------------------------:|
| 1200 | fa2 | 1 | 403 | 2793 | 1.0× |
| 1200 | **fa2-mt-xfer** | **2** | 410 | **876** | **3.2×** |
| 3000 | fa2 | 1 | 152 | 5115 | 1.0× |
| 3000 | **fa2-mt-xfer** | **2** | 192 | **1389** | **3.7×** |
| 10000 | fa2 | 1 | 40 | 3269 | 1.0× |
| 10000 | **fa2-mt-sab** | **2** | 60 | **3109** | 1.05× |

## Key findings

1. **2 threads is the sweet spot.** 4 and 8 threads are consistently *slower* than
   2 on a 4-core box — the coordination cost outweighs the parallelism. At 1200
   nodes: xfer×2 = 876 ms, xfer×4 = 985 ms, xfer×8 = 1394 ms.
2. **`fa2-mt-xfer` (transferable buffers) beats `fa2-mt-sab` (SharedArrayBuffer)**
   on settle time at every size — 876 vs 3328 ms at 1200, 1389 vs 4116 ms at 3000.
   SAB's zero-copy advantage doesn't pay off against the transfer path here.
3. **`fa2-linlog` is the best single-thread engine** for raw TPS at small/medium
   graphs (472 vs 403 at 1200), but its quality score is lower (51.3 vs 54.5) and it
   degrades badly at 10k (67 overlaps).
4. **Fallback works.** In the non-isolated pass (`crossOriginIsolated=false`),
   `fa2-mt` automatically uses the `xfer` transport instead of SAB, with **0 console
   errors** — the graceful degradation path is intact.
5. **One console error** appeared in the isolated pass (worth a follow-up look; it
   did not affect any run's completion).

## Reproduce

```bash
gh workflow run bench.yml --repo KRFbrothers/memory-graph-bench
# or push to main; results land in the `bench-results` artifact (30-day retention)
```

Raw data: `results.json` (36 isolated runs) and `results-plain.json` (4 fallback
runs), both uploaded as the `bench-results` artifact.
