package ai.duagenai.design.core.network

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class JsonHttpClientOfflineTest {
    @After
    fun resetProviderConnectivity() {
        HttpClientProvider.bindConnectivity { true }
    }

    @Test
    fun `requestOrThrow fast-fails when offline with zero transport calls and no backoff`() =
        runBlocking {
            var transportCalls = 0
            val client =
                JsonHttpClient(
                    transport =
                        HttpTransport { _, _, _, _ ->
                            transportCalls++
                            "{}"
                        },
                    label = "Chats",
                    retryPolicy = RetryPolicy(maxAttempts = 3, baseDelayMs = 10_000L),
                    isOnline = { false },
                )

            val startMs = System.currentTimeMillis()
            try {
                client.requestOrThrow("GET", "https://api.example/chats")
                fail("Expected ApiError when offline")
            } catch (e: ApiError) {
                assertTrue(e.retryable)
                assertTrue(e.userMessage.contains("Chats"))
            }
            val elapsedMs = System.currentTimeMillis() - startMs

            assertEquals(0, transportCalls)
            assertTrue("Expected fast-fail without retry backoff, took ${elapsedMs}ms", elapsedMs < 2_000L)
        }

    @Test
    fun `stream fast-fails when offline with zero transport calls and no backoff`() =
        runBlocking {
            var streamCalls = 0
            val transport =
                object : HttpTransport {
                    override fun execute(
                        method: String,
                        url: String,
                        body: String?,
                        token: String?,
                    ): String = "{}"

                    override fun stream(
                        method: String,
                        url: String,
                        body: String?,
                        token: String?,
                        onLine: (String) -> Unit,
                        onDisconnectReady: ((() -> Unit) -> Unit)?,
                    ) {
                        streamCalls++
                    }
                }
            val client =
                JsonHttpClient(
                    transport = transport,
                    label = "Chat stream",
                    retryPolicy = RetryPolicy(maxAttempts = 3, baseDelayMs = 10_000L),
                    isOnline = { false },
                )

            val startMs = System.currentTimeMillis()
            try {
                client.stream("GET", "https://api.example/stream") {}
                fail("Expected ApiError when offline")
            } catch (e: ApiError) {
                assertTrue(e.retryable)
                assertTrue(e.userMessage.contains("Chat stream"))
            }
            val elapsedMs = System.currentTimeMillis() - startMs

            assertEquals(0, streamCalls)
            assertTrue("Expected fast-fail without retry backoff, took ${elapsedMs}ms", elapsedMs < 2_000L)
        }

    /** The daily token limit holds until tomorrow, so it is sent once; an ordinary 429 is still tried again. */
    @Test
    fun `a token limit 429 is not sent again but a rate limit 429 is`() =
        runBlocking {
            for ((code, expectedCalls) in listOf("token_limit" to 1, "rate_limited" to 3)) {
                var calls = 0
                val client =
                    JsonHttpClient(
                        transport =
                            HttpTransport { _, _, _, _ ->
                                calls++
                                throw HttpStatusException(429, """{"error":"Limit reached.","code":"$code"}""")
                            },
                        label = "Chats",
                        retryPolicy = RetryPolicy(maxAttempts = 3, baseDelayMs = 0L),
                    )
                try {
                    client.requestOrThrow("GET", "https://api.example/chats")
                    fail("Expected ApiError for $code")
                } catch (e: ApiError) {
                    assertEquals("Limit reached.", e.userMessage)
                    assertEquals(code, e.code)
                    assertEquals(code != "token_limit", e.retryable)
                }
                assertEquals("calls for $code", expectedCalls, calls)
            }
        }

    /** Stop while the server is silent: the connection must close now, not at the next line. */
    @Test
    fun `cancelling a silent stream disconnects at once`() =
        runBlocking {
            val reading = CountDownLatch(1)
            val disconnected = CountDownLatch(1)
            var closedInTime = false
            var calls = 0
            val transport =
                object : HttpTransport {
                    override fun execute(
                        method: String,
                        url: String,
                        body: String?,
                        token: String?,
                    ): String = "{}"

                    override fun stream(
                        method: String,
                        url: String,
                        body: String?,
                        token: String?,
                        onLine: (String) -> Unit,
                        onDisconnectReady: ((() -> Unit) -> Unit)?,
                    ) {
                        calls++
                        onDisconnectReady?.invoke { disconnected.countDown() }
                        reading.countDown()
                        // A blocked socket read: only a disconnect ends it.
                        closedInTime = disconnected.await(10, TimeUnit.SECONDS)
                        throw IOException("Socket closed")
                    }
                }
            val client = JsonHttpClient(transport = transport, label = "Chat stream", isOnline = { true })
            var thrown: Throwable? = null
            val job =
                launch(Dispatchers.IO) {
                    try {
                        client.stream("POST", "https://api.example/stream") {}
                    } catch (e: Throwable) {
                        thrown = e
                    }
                }
            assertTrue(reading.await(10, TimeUnit.SECONDS))
            job.cancel()
            job.join()

            assertTrue("the connection stayed open after the cancel", closedInTime)
            assertTrue("expected CancellationException, got $thrown", thrown is CancellationException)
            assertEquals(1, calls)
        }

    @Test
    fun `a stream that ends by itself is not disconnected`() =
        runBlocking {
            var disconnects = 0
            val transport =
                object : HttpTransport {
                    override fun execute(
                        method: String,
                        url: String,
                        body: String?,
                        token: String?,
                    ): String = "{}"

                    override fun stream(
                        method: String,
                        url: String,
                        body: String?,
                        token: String?,
                        onLine: (String) -> Unit,
                        onDisconnectReady: ((() -> Unit) -> Unit)?,
                    ) {
                        onDisconnectReady?.invoke { disconnects++ }
                        onLine("data: ok")
                    }
                }
            val lines = mutableListOf<String>()
            // The inner launch is joined with the watcher in it, so nothing can disconnect later.
            launch(Dispatchers.IO) {
                JsonHttpClient(transport = transport, label = "Chat stream", isOnline = { true })
                    .stream("POST", "https://api.example/stream") { lines += it }
            }.join()

            assertEquals(listOf("data: ok"), lines)
            assertEquals(0, disconnects)
        }

    @Test
    fun `requestOrThrow stops retrying immediately when device drops offline after attempt 1`() =
        runBlocking {
            var online = true
            var transportCalls = 0
            val client =
                JsonHttpClient(
                    transport =
                        HttpTransport { _, _, _, _ ->
                            transportCalls++
                            online = false
                            throw IOException("Network dropped")
                        },
                    label = "Artifacts",
                    retryPolicy = RetryPolicy(maxAttempts = 3, baseDelayMs = 10_000L),
                    isOnline = { online },
                )

            val startMs = System.currentTimeMillis()
            try {
                client.requestOrThrow("GET", "https://api.example/artifacts")
                fail("Expected ApiError when device drops offline")
            } catch (e: ApiError) {
                assertTrue(e.retryable)
            }
            val elapsedMs = System.currentTimeMillis() - startMs

            assertEquals(1, transportCalls)
            assertTrue("Expected immediate fail after offline drop, took ${elapsedMs}ms", elapsedMs < 2_000L)
        }

    @Test
    fun `requestOrThrow still retries IOException when online`() =
        runBlocking {
            var transportCalls = 0
            val client =
                JsonHttpClient(
                    transport =
                        HttpTransport { _, _, _, _ ->
                            transportCalls++
                            if (transportCalls < 2) throw IOException("Transient glitch")
                            """{"ok":true}"""
                        },
                    label = "Memory",
                    retryPolicy = RetryPolicy(maxAttempts = 3, baseDelayMs = 10L),
                    isOnline = { true },
                )

            val body = client.requestOrThrow("GET", "https://api.example/memory")
            assertEquals("""{"ok":true}""", body)
            assertEquals(2, transportCalls)
        }
}
