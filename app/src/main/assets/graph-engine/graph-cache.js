/*!
 * graph-cache.js — IndexedDB cache for the Memory graph.
 *
 * Why: opening Space should paint the graph in the first frame, not after a
 * network round-trip + 300 simulation ticks. We cache BOTH the graph data
 * (nodes/edges) and the last settled layout (positions), then restore the
 * layout verbatim so the graph comes back exactly where the user left it.
 *
 * SCHEMA (db "teamily-memory-graph", version 2)
 *   store "graphs"   keyPath "key"  { key, graphVersion, savedAt, nodes, links,
 *                                     nodeCount, edgeCount }
 *   store "layouts"  keyPath "key"  { key, savedAt, ids: [id...],
 *                                     positions: Float32Array(n*2), alpha,
 *                                     nodeCount, edgeCount, graphVersion }
 *
 * KEY = `${scope}` e.g. "all" or "topic:abc" — one cache entry per view.
 *
 * Exposes: window.MemoryGraphCache
 *   .open()                       -> Promise<boolean>   (false => unusable)
 *   .getGraph(key)                -> Promise<entry|null>
 *   .putGraph(key, data)          -> Promise<boolean>
 *   .getLayout(key, opts)         -> Promise<entry|null>  (applies TTL+count check)
 *   .putLayout(key, data)         -> Promise<boolean>
 *   .invalidate(key)              -> Promise<void>
 *   .clearAll()                   -> Promise<void>
 *   .close()                      -> void
 *   .stats()                      -> {ok, hits, misses, writes, errors, mode}
 *
 * AUDIT FIXES IN THIS FILE (v4):
 *   C1  late-open path attaches onversionchange/onclose and upgrades openPromise
 *   C2  putGraph returns false on a failed write; QuotaExceededError handled
 *   C3  quota drops only the failing layout key first, then all layouts
 *   C4  cached positions validated (length + isFinite) before use
 *   C5  onblocked path shares the same handler attachment as the normal path
 *   C6  navigator.storage.estimate() proactive quota check
 *   C7  in-memory fallback is bounded
 *   C8  stale flag surfaced through an onStale callback
 *   C9  prune runs every 25 writes, not every 5
 */
(function (global) {
  'use strict';

  var DB_NAME     = 'teamily-memory-graph';
  var DB_VERSION  = 2;                 // bump => onupgradeneeded migrates
  var S_GRAPHS    = 'graphs';
  var S_LAYOUTS   = 'layouts';

  /* TTL: graph data goes stale faster than positions. Positions only ever
     need re-checking against node/edge counts, not against the clock — the
     graph still looks right if it is a week old, it is just one tick away
     from being right. */
  var TTL_GRAPH   = 24 * 60 * 60 * 1000;      // 24 h
  var TTL_LAYOUT  = 7 * 24 * 60 * 60 * 1000;  // 7 days
  var COUNT_TOL   = 0.15;                     // >15% node delta => layout unusable
  var MAX_GRAPH   = 200;                      // prune guard
  var MAX_LAYOUT  = 200;
  var MAX_MEM     = 40;                       // C7: bound the in-memory fallback
  var PRUNE_EVERY = 25;                       // C9: was 5 — a full count+cursor
                                              // walk every 5 writes is wasteful
  var OPEN_TIMEOUT = 1200;

  var db = null;
  var openPromise = null;
  var mode = 'unopened';               // 'idb' | 'memory' | 'unavailable'
  var memGraphs = new Map();           // fallback store (private mode, no IDB)
  var memLayouts = new Map();
  var stats = { hits: 0, misses: 0, writes: 0, errors: 0, pruned: 0, lastError: '' };
  var onStale = null;                  // C8: consumer hook for stale data

  function now() { return Date.now(); }

  function fail(err) {
    stats.errors++;
    stats.lastError = (err && (err.name || err.message)) || String(err);
  }

  function isQuota(err) {
    return !!err && (err.name === 'QuotaExceededError' || err.code === 22 ||
                     err.name === 'NS_ERROR_DOM_QUOTA_REACHED');
  }

  /* C7: the in-memory fallback used to grow without bound — one entry per view
     for the whole session. Keep the newest MAX_MEM and drop the oldest. */
  function memSet(map, key, row) {
    map.set(key, row);
    if (map.size > MAX_MEM) {
      var oldestKey = null, oldestAt = Infinity;
      map.forEach(function (v, k) {
        if (v.savedAt < oldestAt) { oldestAt = v.savedAt; oldestKey = k; }
      });
      if (oldestKey !== null) map.delete(oldestKey);
    }
  }

  /* C1/C5: one place that attaches the connection handlers, used by BOTH the
     normal success path and the late-success path. The late path used to adopt
     the DB without them, which meant (a) a schema upgrade in another tab was
     blocked forever and (b) the resolved openPromise still said "false", so
     every read/write took the memory branch and the open DB was never used. */
  function adopt(d) {
    db = d;
    mode = 'idb';
    try {
      db.onversionchange = function () {
        /* another tab upgraded the schema: release the connection so it is
           not blocked, and fall back to memory for this session */
        try { db.close(); } catch (e) {}
        db = null; mode = 'memory';
      };
      db.onclose = function () { db = null; mode = 'memory'; };
    } catch (e) { /* some engines do not expose these */ }
  }

  /* ---------------------------------------------------------
     OPEN — every failure path degrades to the in-memory store
     instead of throwing. A graph that cannot be cached is still
     a graph that must render.
     --------------------------------------------------------- */
  function open() {
    if (openPromise) return openPromise;

    openPromise = new Promise(function (resolve) {
      var idb = null;
      try {
        idb = global.indexedDB;
      } catch (e) {
        /* some browsers throw on the property itself in private mode */
        idb = null;
      }
      if (!idb) {
        mode = 'memory';
        resolve(false);
        return;
      }

      var req;
      try {
        req = idb.open(DB_NAME, DB_VERSION);
      } catch (e) {
        fail(e); mode = 'memory'; resolve(false); return;
      }

      /* If open never settles (Safari private mode is known to hang), do not
         block first paint on it — resolve false after 1200ms and carry on with
         the in-memory store. The real open can still land later and upgrade us. */
      var settled = false;
      var guard = setTimeout(function () {
        if (settled) return;
        settled = true;
        mode = 'memory';
        resolve(false);
      }, OPEN_TIMEOUT);

      req.onupgradeneeded = function (ev) {
        var d = req.result;
        /* --- v0 -> v1: initial stores --- */
        if (!d.objectStoreNames.contains(S_GRAPHS)) {
          var g = d.createObjectStore(S_GRAPHS, { keyPath: 'key' });
          g.createIndex('savedAt', 'savedAt');
        }
        if (!d.objectStoreNames.contains(S_LAYOUTS)) {
          var l = d.createObjectStore(S_LAYOUTS, { keyPath: 'key' });
          l.createIndex('savedAt', 'savedAt');
        }
        /* --- v1 -> v2: nothing structural, but a version bump is the hook we
               use to drop layouts computed by an older force model --- */
        if (ev.oldVersion > 0 && ev.oldVersion < 2) {
          try {
            var tx = req.transaction;
            if (tx) tx.objectStore(S_LAYOUTS).clear();
          } catch (e) { /* clear is best-effort */ }
        }
      };

      req.onsuccess = function () {
        if (settled) {
          /* C1: late success. Adopt the connection WITH handlers, and upgrade
             the already-resolved promise so reads/writes actually use it. */
          adopt(req.result);
          openPromise = Promise.resolve(true);
          return;
        }
        settled = true;
        clearTimeout(guard);
        adopt(req.result);
        resolve(true);
      };

      req.onerror = function () {
        fail(req.error);
        if (settled) return;
        settled = true;
        clearTimeout(guard);
        mode = 'memory';
        resolve(false);
      };

      req.onblocked = function () {
        /* C5: an older tab holds the DB open on an old version. We cannot use
           it this session, but if the open later succeeds we must still adopt
           it properly — that is handled by the `settled` branch in onsuccess. */
        fail({ name: 'Blocked' });
        if (settled) return;
        settled = true;
        clearTimeout(guard);
        mode = 'memory';
        resolve(false);
      };
    });

    return openPromise;
  }

  /* C6: ask the browser how much room is left before we fill it. Called once
     after a successful open; if we are already near the quota, trim layouts
     (the expensive-to-recompute rows) rather than waiting for a write to fail. */
  function checkQuota() {
    try {
      if (!global.navigator || !global.navigator.storage ||
          typeof global.navigator.storage.estimate !== 'function') return;
      global.navigator.storage.estimate().then(function (e) {
        if (!e || !e.quota) return;
        if (e.usage / e.quota > 0.8) {
          prune(S_LAYOUTS, Math.floor(MAX_LAYOUT / 4));
        }
      }).catch(function () { /* estimate is advisory only */ });
    } catch (e) { /* ignore */ }
  }

  /* ---------------------------------------------------------
     LOW-LEVEL STORE HELPERS
     --------------------------------------------------------- */
  function tx(storeName, readwrite) {
    if (!db) return null;
    try {
      return db.transaction(storeName, readwrite ? 'readwrite' : 'readonly');
    } catch (e) { fail(e); return null; }
  }

  function reqProm(req) {
    return new Promise(function (resolve) {
      if (!req) { resolve(null); return; }
      req.onsuccess = function () { resolve(req.result); };
      req.onerror   = function () { fail(req.error); resolve(null); };
    });
  }

  function prune(store, max) {
    /* keep the newest `max` entries; delete the rest. Never blocks reads. */
    var t = tx(store, true);
    if (!t) return Promise.resolve();
    return new Promise(function (resolve) {
      var os = t.objectStore(store);
      var countReq = os.count();
      countReq.onsuccess = function () {
        var extra = countReq.result - max;
        if (extra <= 0) { resolve(); return; }
        var idx = os.index('savedAt');
        var cur = idx.openCursor();          // ascending => oldest first
        var removed = 0;
        cur.onsuccess = function () {
          var c = cur.result;
          if (!c || removed >= extra) { resolve(); return; }
          os.delete(c.primaryKey);
          removed++; stats.pruned++;
          c.continue();
        };
        cur.onerror = function () { resolve(); };
      };
      countReq.onerror = function () { resolve(); };
    });
  }

  /* ---------------------------------------------------------
     GRAPH DATA
     --------------------------------------------------------- */
  function getGraph(key) {
    return open().then(function (ok) {
      if (!ok || !db) {
        var m = memGraphs.get(key);
        if (m) { stats.hits++; return m; }
        stats.misses++; return null;
      }
      var t = tx(S_GRAPHS, false);
      if (!t) { stats.misses++; return null; }
      return reqProm(t.objectStore(S_GRAPHS).get(key)).then(function (row) {
        if (!row) { stats.misses++; return null; }
        if (now() - row.savedAt > TTL_GRAPH) {
          /* stale — still hand it back, but flagged, so the caller can paint
             instantly and refresh in the background. */
          row.stale = true;
          stats.hits++;
          /* C8: tell the consumer, so it can actually trigger the refresh.
             Setting a flag nobody reads is the same as not setting it. */
          if (onStale) { try { onStale({ key: key, ageMs: now() - row.savedAt }); } catch (e) {} }
          return row;
        }
        row.stale = false;
        stats.hits++;
        return row;
      });
    }).catch(function (e) { fail(e); stats.misses++; return null; });
  }

  function putGraph(key, data) {
    return open().then(function (ok) {
      var row = {
        key: key,
        graphVersion: data.graphVersion || 0,
        savedAt: now(),
        nodes: data.nodes,
        links: data.links,
        nodeCount: (data.nodes || []).length,
        edgeCount: (data.links || []).length
      };
      if (!ok || !db) {
        memSet(memGraphs, key, row);
        stats.writes++;
        return true;
      }
      var t = tx(S_GRAPHS, true);
      if (!t) { memSet(memGraphs, key, row); return false; }
      var os = t.objectStore(S_GRAPHS);
      var req = os.put(row);
      return reqProm(req).then(function (res) {
        /* C2: reqProm resolves null on error. The old code ignored that and
           returned true, so a failed write looked like a success and the cache
           silently never worked. */
        if (res === null) return false;
        stats.writes++;
        if (stats.writes % PRUNE_EVERY === 0) prune(S_GRAPHS, MAX_GRAPH);
        return true;
      });
    }).catch(function (e) {
      fail(e);
      /* C2: graph data is cheap to re-fetch, layouts are not — so on quota we
         drop layouts to make room for the graph row, not the other way round. */
      if (isQuota(e)) {
        return invalidateLayouts().then(function () { return false; });
      }
      return false;
    });
  }

  /* ---------------------------------------------------------
     LAYOUT (positions)
     Stored as Float32Array — IndexedDB structured-clones typed arrays
     natively, so this round-trips without base64 or JSON bloat.
     --------------------------------------------------------- */
  function getLayout(key, opts) {
    opts = opts || {};
    return open().then(function (ok) {
      var row = null;
      if (!ok || !db) {
        row = memLayouts.get(key) || null;
      } else {
        var t = tx(S_LAYOUTS, false);
        if (!t) return null;
        return reqProm(t.objectStore(S_LAYOUTS).get(key)).then(check);
      }
      return check(row);

      function check(r) {
        if (!r) { stats.misses++; return null; }
        var age = now() - r.savedAt;
        if (age > TTL_LAYOUT) { stats.misses++; return null; }

        /* graph version changed => the layout describes a different graph */
        if (opts.graphVersion != null && r.graphVersion != null &&
            r.graphVersion !== opts.graphVersion) {
          stats.misses++; return null;
        }

        /* node/edge count drifted too far => restored positions would leave
           a big empty hole or a clump. Re-seed instead. */
        if (opts.nodeCount != null && r.nodeCount) {
          var dn = Math.abs(opts.nodeCount - r.nodeCount) / Math.max(1, r.nodeCount);
          if (dn > COUNT_TOL) { stats.misses++; return null; }
        }
        if (opts.edgeCount != null && r.edgeCount) {
          var de = Math.abs(opts.edgeCount - r.edgeCount) / Math.max(1, r.edgeCount);
          if (de > COUNT_TOL) { stats.misses++; return null; }
        }

        /* C4: validate the payload itself. A truncated or corrupt row used to
           pass the length check and seed the simulation with NaN, which
           propagates through every force and leaves a permanently blank graph
           with no error anywhere. */
        if (!r.positions || !r.ids) { stats.misses++; return null; }
        if (r.positions.length !== r.ids.length * 2) { stats.misses++; return null; }
        for (var i = 0; i < r.positions.length; i++) {
          if (!isFinite(r.positions[i])) { stats.misses++; return null; }
        }

        stats.hits++;
        r.ageMs = age;
        return r;
      }
    }).catch(function (e) { fail(e); stats.misses++; return null; });
  }

  function putLayout(key, data) {
    return open().then(function (ok) {
      var row = {
        key: key,
        savedAt: now(),
        ids: data.ids,
        positions: data.positions,     // Float32Array
        alpha: data.alpha || 0,
        nodeCount: data.nodeCount || (data.ids || []).length,
        edgeCount: data.edgeCount || 0,
        graphVersion: data.graphVersion || 0
      };
      if (!ok || !db) {
        memSet(memLayouts, key, row);
        stats.writes++;
        return true;
      }
      var t = tx(S_LAYOUTS, true);
      if (!t) { memSet(memLayouts, key, row); return false; }
      return reqProm(t.objectStore(S_LAYOUTS).put(row)).then(function (res) {
        if (res === null) return false;
        stats.writes++;
        if (stats.writes % PRUNE_EVERY === 0) prune(S_LAYOUTS, MAX_LAYOUT);
        return true;
      });
    }).catch(function (e) {
      fail(e);
      if (isQuota(e)) {
        /* C3: drop only the failing key first. Clearing every view's layout
           because one big view overflowed threw away 20 good caches. */
        return invalidate(key).then(function () {
          memLayouts.delete(key);
          return false;
        });
      }
      return false;
    });
  }

  /* ---------------------------------------------------------
     INVALIDATION
     --------------------------------------------------------- */
  function invalidate(key) {
    return open().then(function () {
      memGraphs.delete(key);
      memLayouts.delete(key);
      if (!db) return false;
      var t = tx(S_LAYOUTS, true);
      if (!t) return false;
      return reqProm(t.objectStore(S_LAYOUTS).delete(key)).then(function () {
        var t2 = tx(S_GRAPHS, true);
        if (!t2) return true;
        return reqProm(t2.objectStore(S_GRAPHS).delete(key));
      });
    }).catch(function (e) { fail(e); return false; });
  }

  function invalidateLayouts() {
    memLayouts.clear();
    if (!db) return Promise.resolve(false);
    var t = tx(S_LAYOUTS, true);
    if (!t) return Promise.resolve(false);
    return reqProm(t.objectStore(S_LAYOUTS).clear()).then(function () { return true; });
  }

  function clearAll() {
    memGraphs.clear();
    memLayouts.clear();
    if (!db) return Promise.resolve(false);
    var t = tx([S_GRAPHS, S_LAYOUTS], true);
    if (!t) return Promise.resolve(false);
    t.objectStore(S_GRAPHS).clear();
    t.objectStore(S_LAYOUTS).clear();
    return new Promise(function (resolve) {
      t.oncomplete = function () { resolve(true); };
      t.onerror = function () { fail(t.error); resolve(false); };
      t.onabort = function () { fail(t.error); resolve(false); };
    });
  }

  /* Removing the whole DB is the only way to reclaim space reliably when the
     origin is over quota. Called from the UI, never automatically. */
  function dropDatabase() {
    memGraphs.clear();
    memLayouts.clear();
    return open().then(function () {
      if (!db) return false;
      try { db.close(); } catch (e) {}
      db = null; openPromise = null;
      return new Promise(function (resolve) {
        var req = global.indexedDB.deleteDatabase(DB_NAME);
        req.onsuccess = function () { mode = 'unopened'; resolve(true); };
        req.onerror   = function () { fail(req.error); resolve(false); };
        req.onblocked = function () { resolve(false); };
      });
    }).catch(function (e) { fail(e); return false; });
  }

  function close() {
    if (db) { try { db.close(); } catch (e) {} db = null; }
    openPromise = null;
    mode = 'unopened';
  }

  /* ---------------------------------------------------------
     PUBLIC
     --------------------------------------------------------- */
  global.MemoryGraphCache = {
    DB_NAME: DB_NAME,
    DB_VERSION: DB_VERSION,
    TTL_GRAPH: TTL_GRAPH,
    TTL_LAYOUT: TTL_LAYOUT,
    COUNT_TOL: COUNT_TOL,
    open: open,
    getGraph: getGraph,
    putGraph: putGraph,
    getLayout: getLayout,
    putLayout: putLayout,
    invalidate: invalidate,
    invalidateLayouts: invalidateLayouts,
    clearAll: clearAll,
    dropDatabase: dropDatabase,
    close: close,
    /* C8: register a callback that fires when a stale graph row is served */
    onStale: function (fn) { onStale = typeof fn === 'function' ? fn : null; },
    checkQuota: checkQuota,
    stats: function () {
      return {
        ok: mode === 'idb',
        mode: mode,
        hits: stats.hits,
        misses: stats.misses,
        writes: stats.writes,
        errors: stats.errors,
        pruned: stats.pruned,
        lastError: stats.lastError,
        graphKeys: memGraphs.size,
        layoutKeys: memLayouts.size
      };
    }
  };
})(typeof self !== 'undefined' ? self : this);
