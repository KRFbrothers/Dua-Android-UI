package ai.duagenai.design.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler

/* ============================================================================
 *  Opening a URL in a new tab — ONE shared helper.
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  Two screens hand a URL to the platform: the Artifacts context menu's "Open in
 *  new tab" and the Memory context menu's "Open". They used to each carry their
 *  own copy of the logic — ArtifactsScreen held a `LocalUriHandler` and a
 *  `?: { uriHandler.openUri(it) }` fallback, and MemoryScreen had its own. Two
 *  copies of one rule drift: one of them grows a null check the other forgets,
 *  and the two screens start behaving differently for the same input.
 *
 *  So the rule lives here, once, and both screens call it.
 *
 *  THE CONTRACT
 *  ------------
 *  [UrlOpener.open] takes a NULLABLE url and returns whether it opened anything:
 *
 *    • an https url with a host -> the launcher is called, `true` is returned
 *    • null / blank -> nothing happens, `false` is returned
 *    • any other scheme (`http:`, `intent:`, `file:`, `javascript:`, `content:`…) or a
 *      malformed url -> nothing happens, `false` is returned
 *    • the platform cannot open it (no app handles it) -> `false`, no crash
 *
 *  WHY THE SCHEME CHECK
 *  --------------------
 *  Both URLs come from the server (`artifact.url`, `memory.url`). Handing an
 *  arbitrary scheme to ACTION_VIEW lets server data pick which app on the
 *  phone gets launched and with what. "Open in new tab" only ever means a web
 *  page, so only https goes out: plain http would send the user to an
 *  unencrypted page the network can read or rewrite. And `LocalUriHandler.openUri` throws
 *  when no app can handle the uri, which used to crash the app on a tap.
 *
 *  That boolean is the whole point. A caller that gets `false` knows the tap
 *  could not do anything, so it can show a fallback (Memory opens its detail
 *  dialog) or disable the control (Artifacts disables the menu item). A helper
 *  that returned Unit would leave the caller guessing, and the guess is how a
 *  control ends up looking live while doing nothing.
 *
 *  WHY A LAUNCHER INTERFACE
 *  ------------------------
 *  [UrlLauncher] is the seam. The default implementation is the platform's own
 *  [LocalUriHandler] — which issues an ACTION_VIEW intent on Android — so a
 *  screen needs no Context plumbing. A test passes its own launcher and observes
 *  the URL without leaving the process, which is what makes the intent path
 *  testable at all.
 *
 *  No new library: `LocalUriHandler` is Compose UI, already a dependency.
 * ==========================================================================*/

/**
 * Where a URL actually goes.
 *
 * A `fun interface`, so a lambda is a launcher: `UrlLauncher { handler.openUri(it) }`.
 * The default is the platform handler; a test supplies its own.
 */
fun interface UrlLauncher {
    /** Hands [url] to the platform. Only ever called with a non-blank url. */
    fun open(url: String)
}

/**
 * The one entry point for "open this URL in a new tab".
 *
 * @param launcher where the URL goes. Defaults to the platform's own handler.
 */
class UrlOpener(
    private val launcher: UrlLauncher,
) {
    /**
     * Opens [url] in a new tab / the external browser.
     *
     * @return `true` when the url was handed to the platform, `false` when it
     *   was null, blank, not https, malformed, or the platform could not open
     *   it. The caller uses the `false` to show a fallback or to keep the
     *   control disabled — never to swallow the tap.
     */
    fun open(url: String?): Boolean {
        val target = url?.trim()
        if (target.isNullOrEmpty() || !isWebUrl(target)) return false
        return try {
            launcher.open(target)
            true
        } catch (_: RuntimeException) {
            // ActivityNotFoundException, or the IllegalArgumentException
            // LocalUriHandler wraps it in: no app can open this url.
            false
        }
    }

    companion object {
        /** True for an absolute `https` url with a host. */
        internal fun isWebUrl(url: String): Boolean {
            val uri =
                try {
                    java.net.URI(url)
                } catch (_: java.net.URISyntaxException) {
                    return false
                }
            val scheme = uri.scheme?.lowercase() ?: return false
            return scheme == "https" && !uri.host.isNullOrBlank()
        }
    }
}

/**
 * The [UrlOpener] a composable should use.
 *
 * Defaults to the platform handler ([LocalUriHandler], an ACTION_VIEW intent on
 * Android). Pass [launcher] to override it — that is the hook the tests use to
 * observe the URL without leaving the process.
 */
@Composable
fun rememberUrlOpener(launcher: UrlLauncher? = null): UrlOpener {
    val handler = LocalUriHandler.current
    return remember(launcher, handler) {
        UrlOpener(launcher ?: UrlLauncher { handler.openUri(it) })
    }
}
