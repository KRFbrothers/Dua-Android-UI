package ai.duagenai.design.core.network

import kotlinx.coroutines.runBlocking
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Verifies that [Throwable.safeUserMessage], [ApiError.forStatus], and
 * [JsonHttpClient.request] never leak raw exception messages or HTTP status
 * numbers to user-facing text.
 */
class SafeErrorMapperTest {
    @Test
    fun safeUserMessageReturnsApiErrorUserMessage() {
        val error = ApiError.forStatus(503, "Tasks")
        assertEquals(error.userMessage, error.safeUserMessage("Fallback message."))
    }

    @Test
    fun safeUserMessageFallsBackForRawExceptions() {
        val fallback = "Could not load tasks. Try again."
        assertEquals(
            fallback,
            IOException("Unable to resolve host \"dua-api.internal\": No address").safeUserMessage(fallback),
        )
        assertEquals(
            fallback,
            JSONException("No value for items").safeUserMessage(fallback),
        )
        assertEquals(
            fallback,
            IllegalStateException("HTTP 500 internal trace").safeUserMessage(fallback),
        )
    }

    @Test
    fun safeUserMessageFallsBackWhenApiErrorUserMessageIsBlank() {
        val blank = ApiError(status = 500, retryable = true, userMessage = "   ")
        assertEquals("Fallback.", blank.safeUserMessage("Fallback."))
    }

    @Test
    fun apiErrorForStatusPreservesNumericStatusWithoutLeakingHttpCodes() {
        val codes = listOf(400, 401, 403, 404, 408, 409, 418, 422, 429, 500, 502, 503)
        for (code in codes) {
            val error = ApiError.forStatus(code, "Schedule")
            assertEquals("status must remain intact for diagnostics", code, error.status)
            assertFalse(
                "userMessage for $code must not contain raw HTTP label: ${error.userMessage}",
                error.userMessage.contains("HTTP", ignoreCase = true),
            )
            assertFalse(
                "userMessage for $code must not contain numeric status: ${error.userMessage}",
                error.userMessage.contains(code.toString()),
            )
            assertTrue("userMessage for $code must be non-blank", error.userMessage.isNotBlank())
        }
    }

    @Test
    fun jsonHttpClientRequestDoesNotFormatRawHttpStatusCodes() {
        val transport = HttpTransport { _, _, _, _ -> throw HttpStatusException(502, "Bad Gateway") }
        val client = JsonHttpClient(transport = transport, label = "Tasks request", retryPolicy = RetryPolicy.None)

        val thrown =
            runCatching { runBlocking { client.requestOrThrow("GET", "https://api.example/v1/tasks") } }
                .exceptionOrNull()

        assertTrue(thrown is ApiError)
        val message = (thrown as? ApiError)?.userMessage.orEmpty()
        assertFalse("message must not leak HTTP label: $message", message.contains("HTTP", ignoreCase = true))
        assertFalse("message must not leak numeric status: $message", message.contains("502"))
        assertTrue("message must be non-blank", message.isNotBlank())
    }
}
