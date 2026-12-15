package ai.duagenai.design.core.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.model.McpDiscoveryResult
import ai.duagenai.design.core.network.TokenProvider

/**
 * MCP tool discovery asks the server, and reports what it actually said.
 *
 * The point of this file is the thing the audit found missing: a tool count
 * that came from the server rather than from the app's imagination. So the
 * tests drive a fake MCP server through the real [McpToolDiscovery] and pin
 * three behaviours that matter:
 *
 *   1. a real `tools/list` answer becomes a real count;
 *   2. a `stdio` server is reported as unprobeable, NOT as zero tools and NOT
 *      as a failure the user could retry forever;
 *   3. a broken server produces a sentence, never a stack trace or a hostname.
 *
 * No socket is opened: [McpHttpTransport] is the seam.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class McpToolDiscoveryTest {

    private companion object {
        /** A stand-in for the Dua API host (ApiConfig.BASE_URL in the app). */
        const val DUA_API = "https://api.dua.test"
    }

    /** Records every request so a test can assert the handshake really happened. */
    private class FakeServer(
        private val respond: (method: String, call: Int) -> McpHttpResponse,
    ) : McpHttpTransport {
        val methods = mutableListOf<String>()
        val bodies = mutableListOf<String>()
        val headers = mutableListOf<Map<String, String>>()

        override fun post(url: String, body: String, headers: Map<String, String>): McpHttpResponse {
            val method = org.json.JSONObject(body).optString("method")
            methods += method
            bodies += body
            this.headers += headers
            return respond(method, methods.size)
        }
    }

    private fun jsonRpc(result: String): McpHttpResponse = McpHttpResponse(
        status = 200,
        body = """{"jsonrpc":"2.0","id":2,"result":$result}""",
    )

    @Test
    fun `a real tools list becomes the real count`() = runBlocking {
        val server = FakeServer { method, _ ->
            when (method) {
                "initialize" -> McpHttpResponse(
                    status = 200,
                    body = """{"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2025-06-18"}}""",
                    headers = mapOf("mcp-session-id" to "sess-123"),
                )
                "notifications/initialized" -> McpHttpResponse(202, "")
                else -> jsonRpc(
                    """{"tools":[
                        {"name":"query","description":"Run SQL"},
                        {"name":"list_tables","description":"List tables"},
                        {"name":"describe","description":"Describe a table"}
                    ]}""",
                )
            }
        }

        val result = McpToolDiscovery(server).discover("http", "https://mcp.example.com/rpc")

        assertTrue("expected Found, got $result", result is McpDiscoveryResult.Found)
        val tools = (result as McpDiscoveryResult.Found).tools
        assertEquals(3, tools.size)
        assertEquals("query", tools[0].name)
        assertEquals("Run SQL", tools[0].description)
    }

    @Test
    fun `the handshake runs initialize then tools list`() = runBlocking {
        val server = FakeServer { method, _ ->
            when (method) {
                "initialize" -> McpHttpResponse(200, """{"jsonrpc":"2.0","id":1,"result":{}}""")
                "notifications/initialized" -> McpHttpResponse(202, "")
                else -> jsonRpc("""{"tools":[]}""")
            }
        }

        McpToolDiscovery(server).discover("http", "https://mcp.example.com/rpc")

        assertEquals(
            listOf("initialize", "notifications/initialized", "tools/list"),
            server.methods,
        )
    }

    @Test
    fun `the session id from initialize is echoed on later calls`() = runBlocking {
        val server = FakeServer { method, _ ->
            when (method) {
                "initialize" -> McpHttpResponse(
                    status = 200,
                    body = """{"jsonrpc":"2.0","id":1,"result":{}}""",
                    headers = mapOf("mcp-session-id" to "sess-abc"),
                )
                "notifications/initialized" -> McpHttpResponse(202, "")
                else -> jsonRpc("""{"tools":[{"name":"a"}]}""")
            }
        }

        McpToolDiscovery(server).discover("http", "https://mcp.example.com/rpc")

        // initialize carries no session (there is none yet); the two later
        // calls must carry the one the server handed out.
        assertEquals(null, server.headers[0][McpToolDiscovery.SESSION_HEADER])
        assertEquals("sess-abc", server.headers[1][McpToolDiscovery.SESSION_HEADER])
        assertEquals("sess-abc", server.headers[2][McpToolDiscovery.SESSION_HEADER])
    }

    @Test
    fun `a stdio server is reported as unprobeable without any request`() = runBlocking {
        val server = FakeServer { _, _ -> error("a stdio server must never be called") }

        val result = McpToolDiscovery(server).discover("stdio", "npx -y @modelcontextprotocol/server-postgres")

        assertEquals(McpDiscoveryResult.Unsupported, result)
        assertTrue("no request may be sent for stdio", server.methods.isEmpty())
    }

    @Test
    fun `an empty tool list is a real answer, not a failure`() = runBlocking {
        val server = FakeServer { method, _ ->
            when (method) {
                "initialize" -> McpHttpResponse(200, """{"jsonrpc":"2.0","id":1,"result":{}}""")
                "notifications/initialized" -> McpHttpResponse(202, "")
                else -> jsonRpc("""{"tools":[]}""")
            }
        }

        val result = McpToolDiscovery(server).discover("http", "https://mcp.example.com/rpc")

        assertTrue(result is McpDiscoveryResult.Found)
        assertEquals(0, (result as McpDiscoveryResult.Found).tools.size)
    }

    @Test
    fun `an SSE framed answer is read from its data line`() = runBlocking {
        val server = FakeServer { method, _ ->
            when (method) {
                "initialize" -> McpHttpResponse(200, """{"jsonrpc":"2.0","id":1,"result":{}}""")
                "notifications/initialized" -> McpHttpResponse(202, "")
                else -> McpHttpResponse(
                    status = 200,
                    body = "event: message\ndata: {\"jsonrpc\":\"2.0\",\"id\":2,\"result\":{\"tools\":[{\"name\":\"x\"},{\"name\":\"y\"}]}}\n\n",
                )
            }
        }

        val result = McpToolDiscovery(server).discover("http", "https://mcp.example.com/rpc")

        assertTrue("expected Found, got $result", result is McpDiscoveryResult.Found)
        assertEquals(2, (result as McpDiscoveryResult.Found).tools.size)
    }

    @Test
    fun `a 500 is a retryable failure with a sentence, not a stack trace`() = runBlocking {
        val server = FakeServer { method, _ ->
            if (method == "initialize") McpHttpResponse(200, """{"jsonrpc":"2.0","id":1,"result":{}}""")
            else McpHttpResponse(500, "boom")
        }

        val result = McpToolDiscovery(server).discover("http", "https://mcp.example.com/rpc")

        assertTrue(result is McpDiscoveryResult.Failed)
        val failed = result as McpDiscoveryResult.Failed
        assertTrue("a 5xx is worth retrying", failed.retryable)
        assertFalse("the message must not leak a hostname", failed.message.contains("mcp.example.com"))
        assertFalse("the message must not leak a class name", failed.message.contains("Exception"))
    }

    @Test
    fun `a JSON-RPC error is reported with the server's own message`() = runBlocking {
        val server = FakeServer { method, _ ->
            when (method) {
                "initialize" -> McpHttpResponse(200, """{"jsonrpc":"2.0","id":1,"result":{}}""")
                "notifications/initialized" -> McpHttpResponse(202, "")
                else -> McpHttpResponse(
                    status = 200,
                    body = """{"jsonrpc":"2.0","id":2,"error":{"code":-32601,"message":"Method not found"}}""",
                )
            }
        }

        val result = McpToolDiscovery(server).discover("http", "https://mcp.example.com/rpc")

        assertTrue(result is McpDiscoveryResult.Failed)
        assertEquals("Method not found", (result as McpDiscoveryResult.Failed).message)
    }

    @Test
    fun `a non-http endpoint is refused without a request`() = runBlocking {
        val server = FakeServer { _, _ -> error("must not be called") }

        val result = McpToolDiscovery(server).discover("http", "localhost:3000/sse")

        assertTrue(result is McpDiscoveryResult.Failed)
        assertFalse("a malformed endpoint will never work", (result as McpDiscoveryResult.Failed).retryable)
        assertTrue(server.methods.isEmpty())
    }

    @Test
    fun `a body that is not JSON-RPC is a retryable failure`() = runBlocking {
        val server = FakeServer { method, _ ->
            when (method) {
                "initialize" -> McpHttpResponse(200, """{"jsonrpc":"2.0","id":1,"result":{}}""")
                "notifications/initialized" -> McpHttpResponse(202, "")
                else -> McpHttpResponse(200, "<html>not an mcp server</html>")
            }
        }

        val result = McpToolDiscovery(server).discover("http", "https://mcp.example.com/rpc")

        assertTrue(result is McpDiscoveryResult.Failed)
        assertTrue((result as McpDiscoveryResult.Failed).retryable)
    }

    @Test
    fun `a tool with no name is skipped rather than counted`() = runBlocking {
        val server = FakeServer { method, _ ->
            when (method) {
                "initialize" -> McpHttpResponse(200, """{"jsonrpc":"2.0","id":1,"result":{}}""")
                "notifications/initialized" -> McpHttpResponse(202, "")
                else -> jsonRpc("""{"tools":[{"name":"real"},{"description":"no name here"}]}""")
            }
        }

        val result = McpToolDiscovery(server).discover("http", "https://mcp.example.com/rpc")

        assertEquals(1, (result as McpDiscoveryResult.Found).tools.size)
    }

    // ---- The auth header on the handshake ------------------------------------
    //
    // The Dua token goes only to the Dua API host ([DUA_API]); see the "other host"
    // tests below. These three use that host because they pin the header itself.
    //
    // The bug this pins: `tools/list` sent `Authorization: Bearer <token>` and
    // `initialize` sent `emptyMap()`. An auth-gated server answered the
    // handshake with 401, no session id was issued, and the user was told the
    // server had failed while their token was perfectly valid.

    @Test
    fun `initialize carries the same bearer token as tools list`() = runBlocking {
        val server = FakeServer { method, _ ->
            when (method) {
                "initialize" -> McpHttpResponse(200, """{"jsonrpc":"2.0","id":1,"result":{}}""")
                "notifications/initialized" -> McpHttpResponse(202, "")
                else -> jsonRpc("""{"tools":[{"name":"a"}]}""")
            }
        }

        McpToolDiscovery(server, TokenProvider { "tok-abc" }, { DUA_API })
            .discover("http", "$DUA_API/mcp")

        assertEquals(
            listOf("initialize", "notifications/initialized", "tools/list"),
            server.methods,
        )
        server.headers.forEachIndexed { index, headers ->
            assertEquals(
                "call ${server.methods[index]} must carry the token",
                "Bearer tok-abc",
                headers["Authorization"],
            )
        }
    }

    @Test
    fun `a 401 on initialize is reported as a token problem, not a broken server`() = runBlocking {
        val server = FakeServer { method, _ ->
            if (method == "initialize") McpHttpResponse(401, """{"error":"unauthorized"}""")
            else error("tools/list must not run after a refused handshake")
        }

        val result = McpToolDiscovery(server, TokenProvider { "stale" })
            .discover("http", "https://mcp.example.com/rpc")

        assertTrue("expected Failed, got $result", result is McpDiscoveryResult.Failed)
        val failed = result as McpDiscoveryResult.Failed
        assertTrue(
            "the message must name the token, got: ${failed.message}",
            failed.message.contains("token"),
        )
        assertFalse("a bad token is not worth retrying", failed.retryable)
        assertFalse("the message must not leak a hostname", failed.message.contains("mcp.example.com"))
        assertEquals("no tools/list after a refused handshake", listOf("initialize"), server.methods)
    }

    @Test
    fun `a 500 on initialize is a retryable failure`() = runBlocking {
        val server = FakeServer { _, _ -> McpHttpResponse(503, "cold start") }

        val result = McpToolDiscovery(server, TokenProvider { "tok" })
            .discover("http", "https://mcp.example.com/rpc")

        assertTrue(result is McpDiscoveryResult.Failed)
        assertTrue("a 5xx handshake is worth retrying", (result as McpDiscoveryResult.Failed).retryable)
    }

    @Test
    fun `no token means no Authorization header at all`() = runBlocking {
        val server = FakeServer { method, _ ->
            when (method) {
                "initialize" -> McpHttpResponse(200, """{"jsonrpc":"2.0","id":1,"result":{}}""")
                "notifications/initialized" -> McpHttpResponse(202, "")
                else -> jsonRpc("""{"tools":[]}""")
            }
        }

        McpToolDiscovery(server, TokenProvider { null }, { DUA_API })
            .discover("http", "$DUA_API/mcp")

        server.headers.forEach { headers ->
            assertFalse("an anonymous server must not get an empty bearer", headers.containsKey("Authorization"))
        }
    }

    @Test
    fun `a blank token is treated as no token`() = runBlocking {
        val server = FakeServer { method, _ ->
            when (method) {
                "initialize" -> McpHttpResponse(200, """{"jsonrpc":"2.0","id":1,"result":{}}""")
                "notifications/initialized" -> McpHttpResponse(202, "")
                else -> jsonRpc("""{"tools":[]}""")
            }
        }

        McpToolDiscovery(server, TokenProvider { "   " }, { DUA_API })
            .discover("http", "$DUA_API/mcp")

        server.headers.forEach { headers ->
            assertFalse("whitespace is not a token", headers.containsKey("Authorization"))
        }
    }

    // ---- The Dua token never reaches another host ------------------------------
    //
    // The bug this pins: the discovery sent `Authorization: Bearer <Dua token>` to ANY
    // server URL the user added, so a third-party MCP server received the owner's
    // Dua session.

    private fun answeringServer() = FakeServer { method, _ ->
        when (method) {
            "initialize" -> McpHttpResponse(200, """{"jsonrpc":"2.0","id":1,"result":{}}""")
            "notifications/initialized" -> McpHttpResponse(202, "")
            else -> jsonRpc("""{"tools":[{"name":"a"}]}""")
        }
    }

    @Test
    fun `another host gets no Authorization header on any call`() = runBlocking {
        val server = answeringServer()

        val result = McpToolDiscovery(server, TokenProvider { "tok-secret" }, { DUA_API })
            .discover("http", "https://mcp.example.com/rpc")

        assertTrue("discovery still works without the token", result is McpDiscoveryResult.Found)
        assertEquals(
            listOf("initialize", "notifications/initialized", "tools/list"),
            server.methods,
        )
        server.headers.forEachIndexed { index, headers ->
            assertFalse(
                "call ${server.methods[index]} must not carry Authorization",
                headers.keys.any { it.equals("Authorization", ignoreCase = true) },
            )
            assertFalse("the token must not travel in any header", headers.values.any { "tok-secret" in it })
        }
    }

    @Test
    fun `a look-alike host does not get the token`() = runBlocking {
        val lookAlikes = listOf(
            "https://api.dua.test.evil.example/mcp",
            "https://evil-api.dua.test/mcp",
            "https://api.dua.test@evil.example/mcp",
            "https://evil.example/mcp?host=api.dua.test",
            "https://evil.example/api.dua.test/mcp",
        )
        for (url in lookAlikes) {
            val server = answeringServer()

            McpToolDiscovery(server, TokenProvider { "tok-secret" }, { DUA_API }).discover("http", url)

            assertEquals("$url must be asked", 3, server.methods.size)
            server.headers.forEach { headers ->
                assertFalse("$url must not get Authorization", headers.containsKey("Authorization"))
            }
        }
    }

    @Test
    fun `the Dua host gets the token on every call, whatever its letter case`() = runBlocking {
        val server = answeringServer()

        McpToolDiscovery(server, TokenProvider { "tok-abc" }, { DUA_API })
            .discover("http", "https://API.Dua.Test/mcp")

        assertEquals(3, server.headers.size)
        server.headers.forEach { headers -> assertEquals("Bearer tok-abc", headers["Authorization"]) }
    }

    // ---- https only -----------------------------------------------------------

    @Test
    fun `an http URL is refused with a clear message and no request`() = runBlocking {
        for (url in listOf("http://mcp.example.com/rpc", "http://api.dua.test/mcp", "HTTP://mcp.example.com/rpc")) {
            val server = FakeServer { _, _ -> error("must not be called for $url") }

            val result = McpToolDiscovery(server, TokenProvider { "tok-secret" }, { DUA_API })
                .discover("http", url)

            assertTrue("expected Failed for $url, got $result", result is McpDiscoveryResult.Failed)
            val failed = result as McpDiscoveryResult.Failed
            assertTrue("the message must name https, got: ${failed.message}", failed.message.contains("https://"))
            assertFalse("retrying http will never work", failed.retryable)
            assertTrue("no request for $url", server.methods.isEmpty())
        }
    }
}
