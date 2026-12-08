package ai.duagenai.design.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/* ============================================================================
 *  The WebView host for the memory graph
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  [MemoryGraphView]'s Ready branch needs a real surface for the engine to draw
 *  into. This is that surface: an [AndroidView] wrapping a [WebView] that loads
 *  [GraphBridgePayload.html] and hands it the graph through
 *  [GraphBridgePayload.LOAD_FUNCTION].
 *
 *  IT DOES NOT RE-IMPLEMENT THE ENGINE
 *  -----------------------------------
 *  The page loads the project's own `graph-engine/graph-main.js` from assets.
 *  This file only:
 *    • creates the WebView and registers the [DuaGraphBridge] JS interface
 *    • injects the graph JSON once the page is ready
 *    • forwards the engine's three events back to Kotlin
 *
 *  WHY THE EVENTS ARE CALLBACKS, NOT STATE
 *  ---------------------------------------
 *  The engine is imperative and lives outside Compose's snapshot system. Pushing
 *  its events into Compose state from a JS thread would be a race; instead the
 *  host calls the caller's lambdas, and the caller decides what state to set.
 * ==========================================================================*/

/**
 * The JS interface the page calls.
 *
 * Every method is annotated [JavascriptInterface] and runs on a WebView thread,
 * so each one only forwards to a lambda — no Compose state is touched here.
 */
class DuaGraphBridge(
    private val onNodeTap: (String) -> Unit,
    private val onEngineError: (String) -> Unit,
    private val onEngineReady: () -> Unit,
) {
    @JavascriptInterface
    fun onNodeTap(id: String?) {
        GraphBridgePayload.parseTap(id)?.let(onNodeTap)
    }

    @JavascriptInterface
    fun onEngineError(message: String?) {
        onEngineError(GraphBridgePayload.parseError(message))
    }

    @JavascriptInterface
    fun onEngineReady() {
        onEngineReady()
    }
}

/**
 * The engine host.
 *
 * @param graph the already-converted graph. The host re-injects it whenever the
 *   graph changes, so a refresh redraws without recreating the WebView.
 * @param onNodeTap receives the tapped memory's id.
 * @param onEngineError receives a message when the engine fails to start.
 * @param onEngineReady fires once the layout is running.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MemoryGraphWebView(
    graph: MemoryGraphData,
    onNodeTap: (String) -> Unit,
    onEngineError: (String) -> Unit,
    onEngineReady: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The JS bridge is created once with the WebView, so it reads the CURRENT
    // callbacks through rememberUpdatedState instead of keeping stale ones.
    val currentTap by rememberUpdatedState(onNodeTap)
    val currentError by rememberUpdatedState(onEngineError)
    val currentReady by rememberUpdatedState(onEngineReady)
    val payload = remember(graph) { GraphBridgePayload.toJson(graph) }
    // The page loads asynchronously: a payload pushed before it has finished
    // loading would hit an undefined `window.__duaGraph`. So the latest payload
    // is kept here and pushed from onPageFinished as well as on every change.
    val page = remember { GraphPageState() }
    page.payload = payload

    AndroidView(
        modifier = modifier,
        factory = { context ->
            // @JavascriptInterface methods run on a WebView binder thread; hop
            // to the main thread before touching Compose state.
            val main = Handler(Looper.getMainLooper())
            val jsBridge = DuaGraphBridge(
                onNodeTap = { id -> main.post { currentTap(id) } },
                onEngineError = { message -> main.post { currentError(message) } },
                onEngineReady = { main.post { currentReady() } },
            )
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                // The page is local (loadDataWithBaseURL), so no network is
                // needed; blocking it keeps the engine from reaching out.
                settings.blockNetworkLoads = true
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        page.loaded = true
                        page.push(view)
                    }
                }
                addJavascriptInterface(jsBridge, GraphBridgePayload.JS_INTERFACE)
                loadDataWithBaseURL(
                    "file:///android_asset/",
                    GraphBridgePayload.html(),
                    "text/html",
                    "utf-8",
                    null,
                )
            }
        },
        update = { webView ->
            // Re-inject on every graph change once the page is up. The page's
            // `load` is idempotent: it re-mounts the engine with the new data.
            if (page.loaded) page.push(webView)
        },
    )
}

/** The page's load flag and the newest payload, shared by onPageFinished and update. */
private class GraphPageState {
    var loaded: Boolean = false
    var payload: String = "{}"

    fun push(webView: WebView) {
        webView.evaluateJavascript(
            "window.${GraphBridgePayload.LOAD_FUNCTION}(${GraphBridgePayload.jsString(payload)});",
            null,
        )
    }
}
