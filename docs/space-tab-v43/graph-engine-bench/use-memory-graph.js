/*!
 * use-memory-graph.js — React hook around the v6 graph controller.
 *
 * WHY THIS FILE EXISTS
 * --------------------
 * The controller in graph-main.js is a vanilla factory: you hand it a <canvas>
 * and it owns that canvas until destroy(). That contract is hostile to React,
 * and doubly hostile to StrictMode, for one specific reason:
 *
 *   transferControlToOffscreen() may be called ONCE per canvas element, and
 *   after it the element has no main-thread 2d context ever again.
 *
 * React 18/19 StrictMode in development runs every effect as
 *   mount -> cleanup -> mount
 * on the SAME DOM node. If the hook used a <canvas> that React renders, the
 * first mount would transfer it, the cleanup would destroy the controller, and
 * the second mount would be handed a canvas that is already gone — the graph
 * would be permanently blank, and no amount of correct teardown would help.
 *
 * So the hook does NOT use a canvas that React owns. It renders a plain <div>
 * container and creates the <canvas> itself inside the effect. Cleanup removes
 * that canvas from the DOM. The second mount therefore gets a brand-new
 * element, and the transfer is legal again. This is the whole trick, and it is
 * why the hook is StrictMode-correct rather than merely StrictMode-tolerant.
 *
 * Everything else follows from that:
 *   - the controller is created in the effect and destroyed in cleanup, so
 *     there is exactly one live worker per mounted component;
 *   - data changes go through a separate effect that calls load()/merge() on
 *     the existing controller instead of rebuilding it;
 *   - status is pushed into React state at a throttled rate, because onFrame
 *     fires up to 60x/s and re-rendering at that rate would be worse than the
 *     graph.
 *
 * Exposes: window.useMemoryGraph, window.__graphStats
 */
(function (global) {
  'use strict';

  var React = global.React;
  if (!React) throw new Error('use-memory-graph.js must load after React');

  var useState = React.useState;
  var useEffect = React.useEffect;
  var useRef = React.useRef;
  var useCallback = React.useCallback;

  /* ==========================================================
     INSTRUMENTATION
     The demo needs to PROVE there is no leak, not assert it.
     These counters wrap the real platform APIs, so the numbers
     are what the browser actually did.
     ========================================================== */
  var STATS = {
    workersSpawned: 0,
    workersTerminated: 0,
    workersAlive: 0,
    listenersAdded: 0,
    listenersRemoved: 0,
    timersSet: 0,
    timersCleared: 0,
    rafsRequested: 0,
    rafsCancelled: 0,
    observersCreated: 0,
    observersDisconnected: 0
  };
  global.__graphStats = STATS;

  var instrumented = false;
  function instrument() {
    if (instrumented) return;
    instrumented = true;

    /* --- Worker --- */
    if (global.Worker) {
      var RealWorker = global.Worker;
      var Wrapped = function (url, opts) {
        var w = new RealWorker(url, opts);
        STATS.workersSpawned++;
        STATS.workersAlive++;
        var realTerminate = w.terminate.bind(w);
        var dead = false;
        w.terminate = function () {
          if (!dead) { dead = true; STATS.workersTerminated++; STATS.workersAlive--; }
          return realTerminate();
        };
        return w;
      };
      Wrapped.prototype = RealWorker.prototype;
      global.Worker = Wrapped;
    }

    /* --- EventTarget listeners (canvas, window, document) --- */
    if (global.EventTarget && global.EventTarget.prototype) {
      var proto = global.EventTarget.prototype;
      var realAdd = proto.addEventListener;
      var realRemove = proto.removeEventListener;
      proto.addEventListener = function (type, fn, opt) {
        if (this instanceof global.HTMLElement || this === global || this === global.document) {
          STATS.listenersAdded++;
        }
        return realAdd.call(this, type, fn, opt);
      };
      proto.removeEventListener = function (type, fn, opt) {
        if (this instanceof global.HTMLElement || this === global || this === global.document) {
          STATS.listenersRemoved++;
        }
        return realRemove.call(this, type, fn, opt);
      };
    }

    /* --- timers --- */
    var realSetTimeout = global.setTimeout;
    var realClearTimeout = global.clearTimeout;
    global.setTimeout = function (fn, ms) {
      STATS.timersSet++;
      var id = realSetTimeout(function () {
        STATS.timersCleared++;          // a fired timer is no longer pending
        return fn.apply(this, arguments);
      }, ms);
      return id;
    };
    global.clearTimeout = function (id) {
      if (id) STATS.timersCleared++;
      return realClearTimeout(id);
    };

    /* --- rAF --- */
    var realRaf = global.requestAnimationFrame;
    var realCaf = global.cancelAnimationFrame;
    if (realRaf) {
      global.requestAnimationFrame = function (fn) {
        STATS.rafsRequested++;
        return realRaf(function (t) {
          STATS.rafsCancelled++;        // a fired frame is no longer pending
          return fn(t);
        });
      };
      global.cancelAnimationFrame = function (id) {
        if (id) STATS.rafsCancelled++;
        return realCaf(id);
      };
    }

    /* --- ResizeObserver --- */
    if (global.ResizeObserver) {
      var RealRO = global.ResizeObserver;
      var WrappedRO = function (cb) {
        var ro = new RealRO(cb);
        STATS.observersCreated++;
        var realDisconnect = ro.disconnect.bind(ro);
        var done = false;
        ro.disconnect = function () {
          if (!done) { done = true; STATS.observersDisconnected++; }
          return realDisconnect();
        };
        return ro;
      };
      WrappedRO.prototype = RealRO.prototype;
      global.ResizeObserver = WrappedRO;
    }
  }

  /* ==========================================================
     THE HOOK
     ========================================================== */
  var DEFAULTS = {
    engine: 'force',
    mode: 'auto',
    cache: true,
    cacheKey: 'hook',
    graphVersion: 1,
    workerUrl: 'force-worker.js',
    autoPause: true,
    throttleMs: 250,
    /* v7: FA2 sub-options. `linLog` switches the attraction to log(1+d);
       `threads` > 1 splits the repulsion pass across sub-workers. Both are
       inert unless engine is 'fa2'. */
    linLog: false,
    threads: 1
  };

  function useMemoryGraph(options) {
    options = options || {};
    var opts = {};
    for (var k in DEFAULTS) opts[k] = options[k] !== undefined ? options[k] : DEFAULTS[k];

    var containerRef = useRef(null);
    var controllerRef = useRef(null);
    var loadedRef = useRef(false);
    var lastEmitRef = useRef(0);
    var mountedRef = useRef(false);

    var [status, setStatus] = useState({
      mode: 'init',
      alpha: 1,
      tps: 0,
      nodeCount: 0,
      edgeCount: 0,
      avgDegree: 0,
      simplified: false,
      cache: 'off',
      firstPaint: null,
      error: '',
      fatal: '',
      engine: opts.engine,
      ready: false
    });

    /* ---- 1. lifecycle: create the canvas + controller, tear both down ---- */
    useEffect(function () {
      instrument();
      mountedRef.current = true;
      loadedRef.current = false;

      var host = containerRef.current;
      if (!host) return;

      /* the canvas is OURS, not React's — see the header comment */
      var canvas = document.createElement('canvas');
      canvas.style.display = 'block';
      canvas.style.width = '100%';
      canvas.style.height = '100%';
      canvas.setAttribute('aria-label', 'Memory graph');
      host.appendChild(canvas);

      if (!global.createGraphController) {
        setStatus(function (s) {
          return Object.assign({}, s, { mode: 'error', error: 'graph-main.js not loaded', fatal: 'graph-main.js not loaded' });
        });
        return function () { if (canvas.parentNode) canvas.parentNode.removeChild(canvas); };
      }

      var controller = global.createGraphController(canvas, {
        workerUrl: opts.workerUrl,
        mode: opts.mode,
        cache: opts.cache,
        cacheKey: opts.cacheKey,
        graphVersion: opts.graphVersion,
        engine: opts.engine,
        fa2: { linLog: !!opts.linLog, threads: opts.threads },   // v7
        autoPause: opts.autoPause,

        onFrame: function (f) {
          /* throttle: onFrame can fire 60x/s in main-thread mode */
          var now = performance.now();
          if (now - lastEmitRef.current < opts.throttleMs) return;
          lastEmitRef.current = now;
          setStatus(function (s) {
            return Object.assign({}, s, {
              mode: f.mode,
              alpha: f.alpha,
              tps: f.tps,
              nodeCount: f.nodeCount,
              edgeCount: f.edgeCount,
              avgDegree: f.avgDegree,
              simplified: f.simplified,
              cache: f.cache,
              ready: true
            });
          });
        },
        onSimplify: function () {},
        onMode: function (m) {
          setStatus(function (s) { return Object.assign({}, s, { mode: m }); });
        },
        onCache: function (e) {
          if (e.type === 'firstPaint') {
            setStatus(function (s) {
              return Object.assign({}, s, { firstPaint: e.ms, cache: e.state });
            });
          }
        },
        onError: function (msg) {
          if (!msg) return;
          setStatus(function (s) { return Object.assign({}, s, { error: msg }); });
        },
        onFatal: function (msg) {
          setStatus(function (s) { return Object.assign({}, s, { fatal: msg, mode: 'dead' }); });
        }
      });

      controllerRef.current = controller;

      /* NOTE: the first data load is NOT done here. The data effect below owns
         it. Doing it in both places was the leak: this effect loaded (spawning
         a worker), then the data effect saw loadedRef already true and called
         merge(), which booted a SECOND worker on the same controller. One
         mount, two workers. */

      return function cleanup() {
        mountedRef.current = false;
        var c = controllerRef.current;
        controllerRef.current = null;
        loadedRef.current = false;
        if (c) {
          try { c.destroy(); } catch (e) {}
        }
        /* remove the canvas so the next mount gets a fresh, untransferred one */
        if (canvas.parentNode) canvas.parentNode.removeChild(canvas);
      };
      /* deliberately empty deps: this effect owns the element's whole life.
         Options that change at runtime are handled by the effects below. */
      // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    /* ---- 2. data: load on first data, merge afterwards ---- */
    var data = options.data;
    useEffect(function () {
      var c = controllerRef.current;
      if (!c || !data || !data.nodes) return;
      var edges = data.edges || data.links || [];
      if (!loadedRef.current) {
        c.load(data.nodes, edges);
        loadedRef.current = true;
      } else {
        /* merge keeps existing positions and eases new nodes in — the whole
           point of the cache + fresh-fetch path */
        c.merge(data.nodes, edges);
      }
      // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [data]);

    /* ---- 3. engine switch without rebuilding ---- */
    var engine = options.engine;
    useEffect(function () {
      var c = controllerRef.current;
      if (!c || !engine) return;
      if (c.engine && c.engine() === engine) return;
      c.setEngine(engine);
    }, [engine]);

    /* ---- 3b. FA2 sub-options (v7, extended v9) ---- */
    var linLog = options.linLog;
    var threads = options.threads;
    var strongGravity = options.strongGravity;
    var dissuadeHubs = options.dissuadeHubs;
    var transport = options.transport;
    useEffect(function () {
      var c = controllerRef.current;
      if (!c || !c.setFa2) return;
      c.setFa2({
        linLog: !!linLog,
        threads: threads || 1,
        /* v9: undefined means "leave the engine default alone" (strongGravity
           defaults to true), so only an explicit boolean is forwarded. */
        strongGravity: strongGravity == null ? undefined : !!strongGravity,
        dissuadeHubs: dissuadeHubs == null ? undefined : !!dissuadeHubs,
        transport: transport || undefined
      });
    }, [linLog, threads, strongGravity, dissuadeHubs, transport]);

    /* ---- 4. imperative handle ---- */
    var api = {
      fit: useCallback(function () { if (controllerRef.current) controllerRef.current.fit(); }, []),
      reheat: useCallback(function (a) { if (controllerRef.current) controllerRef.current.reheat(a); }, []),
      pause: useCallback(function () { if (controllerRef.current) controllerRef.current.pause(); }, []),
      resume: useCallback(function () { if (controllerRef.current) controllerRef.current.resume(); }, []),
      setEngine: useCallback(function (e) { if (controllerRef.current) controllerRef.current.setEngine(e); }, []),
      setFa2: useCallback(function (o) { if (controllerRef.current && controllerRef.current.setFa2) return controllerRef.current.setFa2(o); }, []),
      getFa2: useCallback(function () { return controllerRef.current && controllerRef.current.fa2 ? controllerRef.current.fa2() : null; }, []),
      load: useCallback(function (nodes, edges) { if (controllerRef.current) controllerRef.current.load(nodes, edges); }, []),
      merge: useCallback(function (nodes, edges) { if (controllerRef.current) controllerRef.current.merge(nodes, edges); }, []),
      saveLayout: useCallback(function () { if (controllerRef.current) controllerRef.current.saveLayout(); }, []),
      getController: function () { return controllerRef.current; }
    };

    return {
      containerRef: containerRef,
      status: status,
      api: api
    };
  }

  global.useMemoryGraph = useMemoryGraph;
  global.__graphStatsReset = function () {
    STATS.workersSpawned = 0;
    STATS.workersTerminated = 0;
    STATS.workersAlive = 0;
    STATS.listenersAdded = 0;
    STATS.listenersRemoved = 0;
    STATS.timersSet = 0;
    STATS.timersCleared = 0;
    STATS.rafsRequested = 0;
    STATS.rafsCancelled = 0;
    STATS.observersCreated = 0;
    STATS.observersDisconnected = 0;
  };

})(typeof window !== 'undefined' ? window : this);
