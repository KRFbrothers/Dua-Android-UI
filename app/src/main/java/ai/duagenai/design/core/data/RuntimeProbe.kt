package ai.duagenai.design.core.data

import ai.duagenai.design.core.network.ApiConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/* ============================================================================
 *  Asking the backends whether they are actually up
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  The Runtimes screen used to print `"$subtitle · $value · Ready"` for every
 *  row. Nothing had ever asked. `Ready` was a literal in a string template, so
 *  the screen claimed a healthy environment on a plane, on a dead backend, and
 *  on a build pointed at a host that does not exist.
 *
 *  That is a status nothing measured. The fix is to ask, and report the answer,
 *  including "I could not ask".
 *
 *  WHAT CAN AND CANNOT BE PROBED
 *  -----------------------------
 *  Two things are real and reachable from the app:
 *
 *    - the Node API's `/readyz`, which checks its own dependencies and answers
 *      200 `{"status":"ready"}` or 503 `{"status":"not_ready","failed":[...]}`;
 *    - the Python engine's `/`, which answers 200 with a JSON banner while it
 *      is running.
 *
 *  The SANDBOX runtimes an agent's code runs inside (Python, Node.js, Chromium)
 *  are not: no endpoint reports them, so the screen does not list them.
 *
 *  TESTABILITY
 *  -----------
 *  The network sits behind [RuntimeHttpTransport], a one-method seam, so a test
 *  drives a full probe against a fake server with no socket.
 * ==========================================================================*/

/** One HTTP answer, status included. A 503 is an ANSWER here, not an exception. */
data class RuntimeHttpResponse(
    val status: Int,
    val body: String,
)

/**
 * The one-method seam between [RuntimeProbe] and the network.
 *
 * A `fun interface`, so a test can write `RuntimeHttpTransport { url -> ... }`
 * inline and assert exactly which URL was asked.
 */
fun interface RuntimeHttpTransport {
    /** GETs [url] and returns the response. Throws on a transport failure. */
    fun get(url: String): RuntimeHttpResponse
}

/**
 * The default transport: a plain [HttpURLConnection].
 *
 * Deliberately dependency-free, and it does NOT throw on a non-2xx status: a
 * readiness endpoint answers 503 precisely to say "not ready", and turning that
 * into an exception would throw away the reason it gave.
 */
class UrlConnectionRuntimeTransport(
    private val connectTimeoutMs: Int = 10_000,
    /**
     * How long to wait for the response.
     *
     * 20s: both services run on Cloud Run and scale to zero, so the first call
     * after idle pays a cold start. Long enough to cover it, short enough that a
     * person still waits.
     */
    private val readTimeoutMs: Int = 20_000,
) : RuntimeHttpTransport {
    override fun get(url: String): RuntimeHttpResponse {
        val connection =
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", "application/json")
                // The contract asks the native client for this on every call,
                // including anonymous ones. A health check is anonymous.
                setRequestProperty("X-Dua-Native", "1")
                // A health endpoint has no legitimate reason to redirect, and
                // following one would send the request to a host of the server's
                // choosing.
                instanceFollowRedirects = false
            }
        try {
            val code = connection.responseCode
            // On a non-2xx the body lives in errorStream. `/readyz` puts its
            // `failed` list there on a 503, and that list is the whole point of
            // asking.
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return RuntimeHttpResponse(code, text)
        } finally {
            connection.disconnect()
        }
    }
}

/**
 * What one probe found.
 *
 * Four cases, and the screen renders each differently on purpose. None of them
 * is a guess, and [NotReported] exists so that "I have no way to know" is a
 * state the UI can show instead of a green word.
 */
sealed interface RuntimeStatus {
    /** The service answered and said it can do real work. */
    data class Ready(
        val detail: String,
    ) : RuntimeStatus

    /**
     * The service answered, and said it cannot do real work.
     *
     * @param detail a short sentence safe to show. Never a stack trace, a URL
     *   or a token.
     */
    data class NotReady(
        val detail: String,
    ) : RuntimeStatus

    /**
     * The service could not be asked, or answered with something unusable.
     *
     * @param retryable whether asking again could plausibly work. A 5xx or a
     *   timeout is retryable; a malformed answer is not.
     */
    data class Unreachable(
        val detail: String,
        val retryable: Boolean,
    ) : RuntimeStatus

    /**
     * Nothing measures this, so nothing is claimed.
     *
     * The sandbox runtimes (Python, Node.js, Chromium) are inside the agent's
     * execution environment. No endpoint reports them and the app cannot see
     * inside a sandbox, so this is the honest answer rather than `Ready`.
     */
    data object NotReported : RuntimeStatus
}

/**
 * Probes the two backends the app actually talks to.
 *
 * @param transport where the request goes. Defaults to the real
 *   [UrlConnectionRuntimeTransport]; a test injects a fake.
 */
class RuntimeProbe(
    private val transport: RuntimeHttpTransport = UrlConnectionRuntimeTransport(),
) {
    /**
     * Asks the Node API whether it is ready.
     *
     * `/readyz` is the readiness endpoint, not `/healthz`: liveness only says
     * the process can answer, while readiness checks the dependencies the
     * service needs. A green row must mean the second one.
     */
    suspend fun probeApi(): RuntimeStatus =
        withContext(Dispatchers.IO) {
            ask(ApiConfig.url("/readyz")) { response ->
                val payload = runCatching { JSONObject(response.body) }.getOrNull()
                when {
                    response.status in 200..299 -> {
                        val status = payload?.optString("status").orEmpty()
                        if (status == "ready") {
                            RuntimeStatus.Ready(detail = checksSummary(payload))
                        } else {
                            // A 2xx that does not say "ready" is not a ready service.
                            RuntimeStatus.NotReady(detail = "The backend did not say it is ready.")
                        }
                    }

                    response.status == 503 -> {
                        RuntimeStatus.NotReady(
                            detail = failedSummary(payload) ?: "The backend is not ready.",
                        )
                    }

                    else -> {
                        RuntimeStatus.Unreachable(
                            detail =
                                if (response.status >= 500) {
                                    "The service is temporarily unavailable."
                                } else {
                                    "The service could not be reached."
                                },
                            retryable = response.status >= 500 || response.status == 429,
                        )
                    }
                }
            }
        }

    /**
     * Asks the Python engine whether it is running.
     *
     * The engine has no readiness route; its `/` answers a JSON banner while the
     * process is up. That is a liveness answer, and the screen words it as one.
     */
    suspend fun probeEngine(): RuntimeStatus =
        withContext(Dispatchers.IO) {
            ask(ApiConfig.engineUrl("/")) { response ->
                if (response.status in 200..299) {
                    val payload = runCatching { JSONObject(response.body) }.getOrNull()
                    val banner = payload?.optString("status").orEmpty()
                    if (banner.isNotEmpty()) {
                        RuntimeStatus.Ready(detail = banner)
                    } else {
                        RuntimeStatus.Ready(detail = "The engine is responding.")
                    }
                } else {
                    RuntimeStatus.Unreachable(
                        detail =
                            if (response.status >= 500) {
                                "The AI chat service is temporarily unavailable."
                            } else {
                                "The AI chat service could not be reached."
                            },
                        retryable = response.status >= 500 || response.status == 429,
                    )
                }
            }
        }

    /**
     * Runs [read] over one GET, turning every transport failure into a status.
     *
     * A [CancellationException] is ALWAYS rethrown untouched: a cancelled
     * coroutine is not a failed probe, and swallowing it would break the
     * caller's structured concurrency.
     */
    private inline fun ask(
        url: String,
        read: (RuntimeHttpResponse) -> RuntimeStatus,
    ): RuntimeStatus =
        try {
            read(transport.get(url))
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            RuntimeStatus.Unreachable("The request timed out.", retryable = true)
        } catch (e: IOException) {
            RuntimeStatus.Unreachable("Could not reach the server.", retryable = true)
        } catch (e: Exception) {
            // Never surface `e.message`: it can carry a hostname or a class
            // name, neither of which belongs on screen.
            RuntimeStatus.Unreachable("The check failed.", retryable = true)
        }

    /** "supabase" — the checks that passed. The row already says Ready, so this never repeats it. */
    private fun checksSummary(payload: JSONObject?): String {
        val checks = payload?.optJSONObject("checks") ?: return ""
        val names = checks.keys().asSequence().toList()
        return names.filter { checks.optJSONObject(it)?.optBoolean("ok") == true }.joinToString(", ")
    }

    /** "supabase failed" — which dependency failed, when the service names it. */
    private fun failedSummary(payload: JSONObject?): String? {
        val failed = payload?.optJSONArray("failed") ?: return null
        if (failed.length() == 0) return null
        val names = (0 until failed.length()).mapNotNull { failed.optString(it).takeIf(String::isNotEmpty) }
        if (names.isEmpty()) return null
        return "${names.joinToString(", ")} failed"
    }
}
