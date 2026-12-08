package ai.duagenai.design.screens

import org.json.JSONArray
import org.json.JSONObject

/* ============================================================================
 *  The Kotlin <-> JS bridge for the memory graph
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  [MemoryGraphView]'s Ready branch used to draw a node/edge SUMMARY. The real
 *  engine (`graph-engine/graph-main.js` + `force-worker.js` + `fa2-thread.js`)
 *  already exists and already knows how to lay out a graph; what was missing was
 *  the wire between Kotlin and that engine.
 *
 *  This file is that wire, and ONLY that wire:
 *    • [GraphBridgePayload.toJson]  — Kotlin graph -> the JSON the engine reads
 *    • [GraphBridgePayload.parseTap] — the engine's tap event -> a memory id
 *    • [GraphBridgePayload.parseError] — the engine's error event -> a message
 *
 *  It is pure: no Compose, no Android, no WebView. That is what lets
 *  [GraphBridgeTest] verify the payload shape and the event parsing on a plain
 *  JVM, which is the part that actually breaks when the two sides drift.
 *
 *  THE CONTRACT (both sides must agree)
 *  ------------------------------------
 *  Kotlin -> JS, injected as `window.__duaGraph.load(<json>)`:
 *      { "nodes": [ { "id", "label", "category", "radius" } ],
 *        "edges": [ { "source", "target", "category" } ] }
 *
 *  JS -> Kotlin, via the `DuaGraph` JavascriptInterface:
 *      onNodeTap(id)        — a node was tapped
 *      onEngineError(msg)   — the engine failed to start or threw
 *      onEngineReady()      — the layout is running
 *
 *  The ids are the MEMORY ids, unchanged, so a tap maps straight back to the
 *  [MemoryItem] the list would open — no parallel id space.
 * ==========================================================================*/

/** The bridge's payload and event parsing. */
object GraphBridgePayload {

    /** The JS interface name the WebView registers. Both sides use this constant. */
    const val JS_INTERFACE = "DuaGraph"

    /** The global the page exposes to receive a graph. */
    const val LOAD_FUNCTION = "__duaGraph.load"

    /** The engine's own entry point, from `graph-engine/graph-main.js`. */
    const val ENGINE_FACTORY = "createGraphController"

    /**
     * Serialises [graph] to the JSON the engine reads.
     *
     * Field names are the engine's own (`source`/`target`, not `from`/`to`), so
     * the page needs no adapter. A node's `radius` is rounded to one decimal:
     * the engine only draws it, and a long float would bloat the payload for no
     * visible gain.
     */
    fun toJson(graph: MemoryGraphData): String {
        val nodes = JSONArray()
        graph.nodes.forEach { n ->
            nodes.put(
                JSONObject()
                    .put("id", n.id)
                    .put("label", n.label)
                    .put("category", n.category)
                    .put("radius", (Math.round(n.radius * 10f) / 10f).toDouble()),
            )
        }
        val edges = JSONArray()
        graph.edges.forEach { e ->
            edges.put(
                JSONObject()
                    .put("source", e.source)
                    .put("target", e.target)
                    .put("category", e.category),
            )
        }
        return JSONObject()
            .put("nodes", nodes)
            .put("edges", edges)
            .toString()
    }

    /**
     * Parses a tap event into a memory id, or null when the event is unusable.
     *
     * The engine may send either a bare id string or a JSON object
     * (`{"id":"mem_x"}`); both are accepted, because a bridge that only handles
     * one shape breaks silently the day the page changes. A blank id is null —
     * a tap that names nothing must not open a random memory.
     */
    fun parseTap(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        if (text.startsWith("{")) {
            return try {
                JSONObject(text).optString("id").takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            }
        }
        // A bare id, possibly quoted.
        return text.trim('"').takeIf { it.isNotBlank() }
    }

    /**
     * Parses an engine error event into a message for the Error state.
     *
     * Never returns blank: an error with no text still has to say something, so
     * the fallback names the failure rather than showing an empty dialog.
     */
    fun parseError(raw: String?): String {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return "Graph engine failed to start."
        if (text.startsWith("{")) {
            return try {
                JSONObject(text).optString("message").takeIf { it.isNotBlank() }
                    ?: "Graph engine failed to start."
            } catch (_: Exception) {
                text
            }
        }
        return text
    }

    /**
     * Quotes [value] as a JS string literal.
     *
     * The payload is JSON, which is not a JS string literal: it must be quoted
     * and its own quotes escaped, or the injected call is a syntax error. Doing
     * it here (rather than with a template literal) keeps a `</script>`-like
     * sequence in a memory title from breaking out of the call.
     *
     * Lives in this pure file (not the WebView host) so it is testable on a
     * plain JVM — the escaping is exactly the part that breaks silently.
     */
    fun jsString(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\u2028", "\\u2028")
            .replace("\u2029", "\\u2029")
        return "\"$escaped\""
    }

    /**
     * The HTML the WebView loads.
     *
     * It is deliberately tiny: it defines `window.__duaGraph.load`, forwards the
     * three events to the [JS_INTERFACE], and then loads the REAL engine from
     * `assets/graph-engine/`. No physics, no layout, no second engine — the
     * engine is the project's own `graph-main.js`.
     *
     * If the engine script fails to load (a missing asset, a CSP block), the
     * `onerror` handler reports it through `onEngineError`, which is what turns
     * a silent blank canvas into the Error state with Retry.
     */
    fun html(): String = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1" />
<style>
  html, body { margin:0; padding:0; height:100%; background:transparent; overflow:hidden; }
  #graph { width:100%; height:100%; display:block; touch-action:none; }
</style>
</head>
<body>
<canvas id="graph"></canvas>
<script>
(function () {
  var bridge = window.$JS_INTERFACE;
  function fail(msg) {
    try { if (bridge && bridge.onEngineError) bridge.onEngineError(String(msg)); } catch (e) {}
  }
  var controller = null;
  window.__duaGraph = {
    load: function (json) {
      try {
        var data = typeof json === 'string' ? JSON.parse(json) : json;
        var canvas = document.getElementById('graph');
        if (!window.$ENGINE_FACTORY) { fail('Graph engine not loaded.'); return; }
        if (!controller) {
          controller = window.$ENGINE_FACTORY(canvas, {
            engine: 'fa2',
            cache: false,
            /* The engine's default workerUrl is 'force-worker.js', relative to
               the page. The page is served from file:///android_asset/, so the
               worker must be named with its asset folder or the worker 404s and
               the engine silently drops to the main thread. */
            workerUrl: 'graph-engine/force-worker.js',
            onError: function (m) { if (m) fail(m); },
            onFatal: function (m) { fail(m || 'Graph engine stopped.'); }
          });
          /* The engine has no tap callback of its own: it hit-tests every
             pointerdown to tell a drag from a pan. We reuse that SAME test on a
             click, so a tap selects a node without a second geometry
             implementation.
             v40: `nodeAt` only works in main-thread mode — once the canvas is
             transferred to the worker the positions live there and it returns
             -1 for every point, so taps were silently lost. `nodeAtAsync` posts
             the same hit test to the worker; we prefer it and fall back to the
             sync one for the main-thread path. */
          canvas.addEventListener('click', function (ev) {
            try {
              var rect = canvas.getBoundingClientRect();
              var x = ev.clientX - rect.left, y = ev.clientY - rect.top;
              function deliver(id) {
                if (id && bridge && bridge.onNodeTap) bridge.onNodeTap(String(id));
              }
              if (typeof controller.nodeAtAsync === 'function') {
                controller.nodeAtAsync(x, y).then(deliver, function () {});
              } else {
                deliver(controller.nodeAt(x, y));
              }
            } catch (e) {}
          });
        }
        controller.load(data.nodes || [], data.edges || []);
        /* v40: the engine starts at k=1 around the origin, so a graph whose
           layout settles anywhere else is drawn OFF-SCREEN — the canvas looks
           blank even though the engine is running.
           This CANNOT hang off the engine's `firstPaint` event: that fires from
           draw(), and draw() returns immediately in offscreen mode (the worker
           owns the canvas), so in the production path it never fires at all.
           Poll the engine's own `stats().alpha` — the simulation's temperature —
           and fit once it has cooled, which is exactly when the layout has
           stopped moving. Fitting earlier fits a shape that no longer exists a
           moment later, and the graph drifts off-centre. */
        (function settle() {
          var started = Date.now();
          var lastAlpha = null, stable = 0, fitting = false;
          (function tick() {
            var a = 1;
            try { a = controller.stats().alpha; } catch (x) {}
            /* alpha is the simulation's temperature. It does NOT reach zero —
               it plateaus (measured: ~0.32 for this graph), so waiting for a
               low value never fires. "Settled" is therefore alpha no longer
               CHANGING, not alpha being small. */
            if (lastAlpha !== null && Math.abs(a - lastAlpha) < 0.001) stable++; else stable = 0;
            lastAlpha = a;
            /* Fit repeatedly while the layout spreads, so the graph stays
               centred and visible the whole time instead of only at the end.
               One fit in flight at a time: fit() round-trips to the worker. */
            if (!fitting) {
              fitting = true;
              try { controller.fit(); } catch (x) {}
              setTimeout(function () { fitting = false; }, 500);
            }
            if (stable >= 4 || Date.now() - started > 10000) {
              /* Settled: freeze the layout (a static graph view wants a still
                 one) and take a final fit so the framing is exact. */
              try { controller.pause(); } catch (x) {}
              setTimeout(function () { try { controller.fit(); } catch (x) {} }, 300);
              return;
            }
            setTimeout(tick, 300);
          })();
        })();
        try { if (bridge && bridge.onEngineReady) bridge.onEngineReady(); } catch (e) {}
      } catch (e) { fail(e && e.message ? e.message : e); }
    }
  };
  window.addEventListener('error', function (e) { fail(e && e.message ? e.message : 'script error'); });
})();
</script>
<script src="graph-engine/graph-main.js"
        onerror="window.$JS_INTERFACE && window.$JS_INTERFACE.onEngineError && window.$JS_INTERFACE.onEngineError('graph-main.js failed to load')"></script>
</body>
</html>
""".trimIndent()
}
