package ai.duagenai.design.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/* ============================================================================
 *  Asking an MCP server what tools it actually exposes
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  The MCP list used to show a tool count that nothing had ever measured: the
 *  three seeded servers carried invented numbers (4, 12, 3), and a manually
 *  added server was given `toolCount = 1` so the chip would render. Both were
 *  claims about a connection that was never made.
 *
 *  Removing the fake numbers left the opposite problem: a real server the user
 *  adds shows no count at all, because nothing asks it. This file is that ask.
 *
 *  It speaks the actual Model Context Protocol over HTTP: `initialize`, then
 *  `notifications/initialized`, then `tools/list`, and it counts what comes
 *  back. The number on screen is therefore the number the server reported.
 *
 *  WHAT IT CANNOT DO, AND SAYS SO
 *  ------------------------------
 *  A `stdio` server is a CHILD PROCESS (`npx -y @modelcontextprotocol/...`).
 *  Android has no way to spawn one from an app, so a stdio server can never be
 *  probed on the device. That is reported as [McpDiscoveryResult.Unsupported]
 *  rather than as a failure or, worse, as a made-up count. The screen shows the
 *  honest sentence instead of a number.
 *
 *  TESTABILITY
 *  -----------
 *  The network sits behind [McpHttpTransport], a one-method seam, so a test
 *  drives a full discovery against a fake server with no socket. The default
 *  [UrlConnectionMcpTransport] is dependency-free: `HttpURLConnection` and
 *  `org.json` are both on the platform, and no HTTP library is added.
 *
 *  WHY NOT REUSE [JsonHttpClient]
 *  ------------------------------
 *  MCP needs two things that client deliberately does not expose: the response
 *  HEADERS (the `Mcp-Session-Id` a server hands out during `initialize` must be
 *  echoed on every later call) and `text/event-stream` responses, which frame
 *  the JSON-RPC payload as `data:` lines. Bolting both onto the shared client
 *  would change a signature every existing caller and test depends on, so the
 *  MCP transport is its own small seam instead.
 * ==========================================================================*/

/** One tool a server reported, as it described itself. */
data class McpToolInfo(
    val name: String,
    val description: String = "",
)

/**
 * The outcome of asking one server for its tools.
 *
 * Three cases, and the screen renders each differently on purpose: a count, a
 * retryable error, or the plain statement that this transport cannot be probed
 * on a phone. None of them is a guess.
 */
sealed interface McpDiscoveryResult {

    /** The server answered and listed these tools. May be empty \u2014 that is a real answer. */
    data class Found(val tools: List<McpToolInfo>) : McpDiscoveryResult

    /**
     * The server could not be asked, or answered with an error.
     *
     * @param message a short sentence safe to show. Never a stack trace, a URL
     *   or a token.
     * @param retryable whether asking again could plausibly work. A 5xx or a
     *   timeout is retryable; a malformed endpoint is not.
     */
    data class Failed(val message: String, val retryable: Boolean) : McpDiscoveryResult

    /**
     * This transport cannot be probed from the app at all.
     *
     * Only `stdio` today: it is a child process, and Android cannot start one.
     * Distinct from [Failed] because retrying will never help and the screen
     * must not offer a Retry that cannot succeed.
     */
    data object Unsupported : McpDiscoveryResult
}

/** A raw HTTP response, headers included. */
data class McpHttpResponse(
    val status: Int,
    val body: String,
    /** Lower-cased header names, so a lookup does not depend on server casing. */
    val headers: Map<String, String> = emptyMap(),
)

/**
 * The one-method seam between [McpToolDiscovery] and the network.
 *
 * A `fun interface`, so a test can write `McpHttpTransport { url, body, headers
 * -> ... }` inline and assert exactly what was sent.
 */
fun interface McpHttpTransport {
    /** POSTs [body] to [url] and returns the response. Throws on a transport failure. */
    fun post(url: String, body: String, headers: Map<String, String>): McpHttpResponse
}

/**
 * The default transport: a plain [HttpURLConnection].
 *
 * Deliberately dependency-free. A non-2xx status is RETURNED, not thrown \u2014 the
 * caller decides what a 404 from an MCP endpoint means, and the error body is
 * where a JSON-RPC server puts its explanation.
 */
class UrlConnectionMcpTransport(
    private val connectTimeoutMs: Int = 10_000,
    /**
     * How long to wait for the response.
     *
     * 20s: an MCP server is often a container that scales to zero, so the first
     * `initialize` after idle pays a cold start. Long enough to cover it, short
     * enough that a person still waits.
     */
    private val readTimeoutMs: Int = 20_000,
) : McpHttpTransport {

    override fun post(url: String, body: String, headers: Map<String, String>): McpHttpResponse {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doOutput = true
            // MCP over HTTP answers either a plain JSON body or an SSE stream;
            // asking for both is what the spec tells a client to send.
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json, text/event-stream")
            // A JSON-RPC endpoint has no legitimate reason to redirect, and
            // following one would carry the bearer token to a host of the
            // server's choosing.
            instanceFollowRedirects = false
            headers.forEach { (name, value) -> setRequestProperty(name, value) }
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            // On a non-2xx the body lives in errorStream, and that is where a
            // JSON-RPC server puts `{"error":{...}}`.
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val responseHeaders = connection.headerFields
                .filterKeys { it != null }
                .mapKeys { it.key.lowercase() }
                .mapValues { (_, values) -> values.joinToString(",") }
            return McpHttpResponse(code, text, responseHeaders)
        } finally {
            connection.disconnect()
        }
    }
}

/**
 * Discovers the tools an MCP server exposes, over HTTP.
 *
 * @param transport where the request goes. Defaults to the real
 *   [UrlConnectionMcpTransport]; a test injects a fake.
 * @param tokenProvider the auth seam. The Dua token it returns is sent ONLY to
 *   the Dua API host; any other host gets no `Authorization` header.
 *   Defaults to [TokenProvider.None] \u2014 an anonymous request.
 */
class McpToolDiscovery(
    private val transport: McpHttpTransport = UrlConnectionMcpTransport(),
    private val tokenProvider: TokenProvider = TokenProvider.None,
    private val duaApiBaseUrl: () -> String = { ApiConfig.BASE_URL },
) {

    /**
     * Asks the server at [endpoint] for its tool list.
     *
     * @param transportName the server's transport, as the user chose it
     *   (`stdio` / `http` / `sse`). `stdio` short-circuits to
     *   [McpDiscoveryResult.Unsupported] without touching the network.
     * @param endpoint the server's command or URL.
     */
    suspend fun discover(transportName: String, endpoint: String): McpDiscoveryResult =
        withContext(Dispatchers.IO) {
            val kind = transportName.trim().lowercase()
            if (kind == STDIO) {
                // A child process, not an address. Android cannot start one, so
                // there is nothing to ask and no count to show.
                return@withContext McpDiscoveryResult.Unsupported
            }

            val url = endpoint.trim()
            if (url.startsWith("http://", ignoreCase = true)) {
                // Plain http would send the request (and any header) in the clear.
                return@withContext McpDiscoveryResult.Failed(
                    message = "Sirf https:// URL chalega. http:// server se connect nahi hota.",
                    retryable = false,
                )
            }
            if (!url.startsWith("https://", ignoreCase = true)) {
                return@withContext McpDiscoveryResult.Failed(
                    message = "Endpoint https:// URL nahi hai.",
                    retryable = false,
                )
            }

            try {
                val sessionId = when (val handshake = initialize(url)) {
                    is InitializeOutcome.Rejected -> return@withContext McpDiscoveryResult.Failed(
                        message = handshake.message,
                        retryable = handshake.retryable,
                    )
                    is InitializeOutcome.Accepted -> handshake.sessionId
                }
                val headers = buildMap {
                    sessionId?.let { put(SESSION_HEADER, it) }
                    putAll(authHeaders(url))
                }
                val response = transport.post(
                    url,
                    rpcRequest(id = 2, method = "tools/list", params = JSONObject()),
                    headers,
                )
                if (response.status !in 200..299) {
                    return@withContext McpDiscoveryResult.Failed(
                        message = "Server ne HTTP ${response.status} diya.",
                        retryable = response.status >= 500 || response.status == 429,
                    )
                }
                val payload = jsonPayloadOf(response.body)
                    ?: return@withContext McpDiscoveryResult.Failed(
                        message = "Server ka jawab JSON-RPC nahi tha.",
                        retryable = true,
                    )
                payload.optJSONObject("error")?.let { error ->
                    return@withContext McpDiscoveryResult.Failed(
                        message = error.optString("message", "Server ne error diya."),
                        retryable = false,
                    )
                }
                val tools = payload.optJSONObject("result")?.optJSONArray("tools")
                    ?: return@withContext McpDiscoveryResult.Failed(
                        message = "Jawab me tools list nahi thi.",
                        retryable = true,
                    )
                McpDiscoveryResult.Found(parseTools(tools))
            } catch (e: CancellationException) {
                // A cancelled coroutine is not a failed discovery.
                throw e
            } catch (e: SocketTimeoutException) {
                McpDiscoveryResult.Failed("Server ne time out kar diya.", retryable = true)
            } catch (e: IOException) {
                McpDiscoveryResult.Failed("Server tak nahi pahunch paye.", retryable = true)
            } catch (e: Exception) {
                // Never surface `e.message`: it can carry a hostname or a class
                // name, neither of which belongs on screen.
                McpDiscoveryResult.Failed("Discovery fail ho gayi.", retryable = true)
            }
        }

    /**
     * The auth header, or nothing when there is no token.
     *
     * One function so `initialize`, `notifications/initialized` and `tools/list`
     * cannot drift apart. They used to: `tools/list` sent the bearer token and
     * `initialize` sent `emptyMap()`, so an auth-gated server answered the
     * handshake with 401, no session id was issued, and the user was told the
     * server had failed \u2014 with a token that was perfectly valid.
     */
    private fun authHeaders(url: String): Map<String, String> {
        // The token is the user's Dua session. A server the user typed in is a
        // third party, so it never sees it: only the Dua API host gets the header.
        if (!isDuaApiHost(url)) return emptyMap()
        val token = tokenProvider.token()?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyMap()
        return mapOf("Authorization" to "Bearer $token")
    }

    /** True only when [url] is https and its host equals the host of [duaApiBaseUrl]. */
    private fun isDuaApiHost(url: String): Boolean {
        val target = hostOf(url) ?: return false
        val dua = hostOf(duaApiBaseUrl()) ?: return false
        return url.startsWith("https://", ignoreCase = true) && target == dua
    }

    private fun hostOf(url: String): String? =
        runCatching { URI(url.trim()).host }.getOrNull()?.lowercase()?.takeIf { it.isNotEmpty() }

    /**
     * Runs the MCP handshake and returns the session id, if the server issued one.
     *
     * A server that does not require a session simply omits the header, and the
     * later calls go out without it \u2014 which is correct, not a failure.
     *
     * A non-2xx answer is NOT swallowed into `null`: a 401 here is the one
     * failure the user can actually act on (their token is wrong or missing),
     * and reporting it as a generic `tools/list` error hides that.
     */
    private fun initialize(url: String): InitializeOutcome {
        val body = rpcRequest(
            id = 1,
            method = "initialize",
            params = JSONObject().apply {
                put("protocolVersion", PROTOCOL_VERSION)
                put("capabilities", JSONObject())
                put("clientInfo", JSONObject().put("name", CLIENT_NAME).put("version", CLIENT_VERSION))
            },
        )
        val response = transport.post(url, body, authHeaders(url))
        if (response.status !in 200..299) {
            return InitializeOutcome.Rejected(
                message = when (response.status) {
                    401, 403 -> "Server ne token accept nahi kiya (HTTP ${response.status})."
                    else -> "Server ne handshake pe HTTP ${response.status} diya."
                },
                retryable = response.status >= 500 || response.status == 429,
            )
        }
        val sessionId = response.headers[SESSION_HEADER.lowercase()]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        // The spec requires this notification after `initialize`. A server that
        // does not need it ignores it, so a failure here is not fatal \u2014 the
        // `tools/list` call below is the one that has to work.
        runCatching {
            transport.post(
                url,
                JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("method", "notifications/initialized")
                    .toString(),
                buildMap {
                    sessionId?.let { put(SESSION_HEADER, it) }
                    putAll(authHeaders(url))
                },
            )
        }
        return InitializeOutcome.Accepted(sessionId)
    }

    /** What the handshake produced: a session id, or the reason it was refused. */
    private sealed interface InitializeOutcome {
        data class Accepted(val sessionId: String?) : InitializeOutcome
        data class Rejected(val message: String, val retryable: Boolean) : InitializeOutcome
    }

    /**
     * Reads the JSON-RPC envelope out of a response body.
     *
     * Accepts both shapes an MCP HTTP server may answer with:
     *
     *   \u2022 a plain JSON body \u2014 `{"jsonrpc":"2.0","result":{...}}`
     *   \u2022 an SSE stream \u2014 `event: message` followed by `data: {...}` lines
     *
     * For a stream the LAST `data:` line carrying a `result` or an `error` wins,
     * because a server may emit progress notifications before the answer.
     */
    private fun jsonPayloadOf(raw: String): JSONObject? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        if (text.startsWith("{")) return runCatching { JSONObject(text) }.getOrNull()

        val dataLines = text.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("data:") }
            .map { it.removePrefix("data:").trim() }
            .filter { it.startsWith("{") }
            .toList()

        for (line in dataLines.asReversed()) {
            val obj = runCatching { JSONObject(line) }.getOrNull() ?: continue
            if (obj.has("result") || obj.has("error")) return obj
        }
        return null
    }

    /** Maps `result.tools[]` to [McpToolInfo], skipping entries with no name. */
    private fun parseTools(array: JSONArray): List<McpToolInfo> {
        val out = ArrayList<McpToolInfo>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            if (name.isEmpty()) continue
            out += McpToolInfo(name = name, description = obj.optString("description", "").trim())
        }
        return out
    }

    private fun rpcRequest(id: Int, method: String, params: JSONObject): String =
        JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id)
            .put("method", method)
            .put("params", params)
            .toString()

    companion object {
        /** The transport that cannot be probed from an app. */
        const val STDIO = "stdio"

        /** The header a server uses to hand out a session during `initialize`. */
        const val SESSION_HEADER = "Mcp-Session-Id"

        /** The MCP revision this client speaks. */
        const val PROTOCOL_VERSION = "2025-06-18"

        private const val CLIENT_NAME = "DuaGenAI"
        private const val CLIENT_VERSION = "1.0"
    }
}
