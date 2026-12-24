package ai.duagenai.design.core.network

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class JsonHttpClientOfflineTest {

    @After
    fun resetProviderConnectivity() {
        HttpClientProvider.bindConnectivity { true }
    }

    @Test
    fun `requestOrThrow fast-fails when offline with zero transport calls and no backoff`() = runBlocking {
        var transportCalls = 0
        val client = JsonHttpClient(
            transport = HttpTransport { _, _, _, _ ->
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
    fun `stream fast-fails when offline with zero transport calls and no backoff`() = runBlocking {
        var streamCalls = 0
        val transport = object : HttpTransport {
            override fun execute(method: String, url: String, body: String?, token: String?): String = "{}"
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
        val client = JsonHttpClient(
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

    @Test
    fun `requestOrThrow stops retrying immediately when device drops offline after attempt 1`() = runBlocking {
        var online = true
        var transportCalls = 0
        val client = JsonHttpClient(
            transport = HttpTransport { _, _, _, _ ->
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
    fun `requestOrThrow still retries IOException when online`() = runBlocking {
        var transportCalls = 0
        val client = JsonHttpClient(
            transport = HttpTransport { _, _, _, _ ->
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
