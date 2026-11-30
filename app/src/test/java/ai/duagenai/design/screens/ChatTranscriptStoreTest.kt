package ai.duagenai.design.screens

import ai.duagenai.design.data.ApiError
import ai.duagenai.design.data.CHAT_HISTORY_MAX_CHARS
import ai.duagenai.design.data.CHAT_HISTORY_MAX_TURNS
import ai.duagenai.design.data.CHAT_READ_TIMEOUT_MS
import ai.duagenai.design.data.HttpTransport
import ai.duagenai.design.data.JsonHttpClient
import ai.duagenai.design.data.RemoteChatDataSource
import ai.duagenai.design.data.chatHistoryBefore
import ai.duagenai.design.data.parseAgentReply
import ai.duagenai.design.data.streamErrorOf

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The agent reply parser.
 *
 * The servers stream `data: {"type":"text","delta":"..."}` — `delta` is the
 * field name in the backend's wire format (`apps/api/src/core/sse.mjs`) and in
 * the engine (`app.py`). The parser used to read `text` only, so every streamed
 * answer came back as an empty string with no error. These tests pin the real
 * field name so that regression cannot come back silently.
 */
@RunWith(AndroidJUnit4::class)
// Robolectric 4.12.2 has no SDK 36 runtime; without this pin it would pick
// targetSdk (36) and fail. Same pin as DuaGenAINavHostTest.
@Config(sdk = [34])
class ChatTranscriptStoreTest {

    @Test
    fun `reads delta from a streamed text event`() {
        val body = "event: text\ndata: {\"type\":\"text\",\"delta\":\"Namaste\"}\n\n"
        assertEquals("Namaste", parseAgentReply(body))
    }

    @Test
    fun `concatenates every delta in order`() {
        val body = buildString {
            append("event: text\ndata: {\"type\":\"text\",\"delta\":\"Dua \"}\n\n")
            append("event: text\ndata: {\"type\":\"text\",\"delta\":\"Gen \"}\n\n")
            append("event: text\ndata: {\"type\":\"text\",\"delta\":\"AI\"}\n\n")
        }
        assertEquals("Dua Gen AI", parseAgentReply(body))
    }

    @Test
    fun `ignores thinking events and keeps only the answer`() {
        val body = buildString {
            append("event: thinking\ndata: {\"type\":\"thinking\",\"delta\":\"soch raha hoon\"}\n\n")
            append("event: text\ndata: {\"type\":\"text\",\"delta\":\"Jawab\"}\n\n")
        }
        assertEquals("Jawab", parseAgentReply(body))
    }

    @Test
    fun `still accepts the older text key`() {
        val body = "event: text\ndata: {\"type\":\"text\",\"text\":\"purana server\"}\n\n"
        assertEquals("purana server", parseAgentReply(body))
    }

    @Test
    fun `skips heartbeats and the done marker`() {
        val body = buildString {
            append(": heartbeat\n\n")
            append("event: text\ndata: {\"type\":\"text\",\"delta\":\"ok\"}\n\n")
            append("data: [DONE]\n\n")
        }
        assertEquals("ok", parseAgentReply(body))
    }

    @Test
    fun `falls back to a plain json body when there is no data line`() {
        assertEquals("plain", parseAgentReply("{\"text\":\"plain\"}"))
    }

    @Test
    fun `chat markdown turns stars into bold bullets and code`() {
        val styled = formatChatMarkdown("* **Heading:** use `code`\n- next")

        assertEquals("• Heading: use code\n• next", styled.text)
        assertFalse(styled.text.contains("*"))
        assertFalse(styled.text.contains("`"))
        val bold = styled.spanStyles.first { it.item.fontWeight == FontWeight.Bold }
        assertEquals("Heading:", styled.text.substring(bold.start, bold.end))
        val code = styled.spanStyles.first { it.item.fontFamily == FontFamily.Monospace }
        assertEquals("code", styled.text.substring(code.start, code.end))
    }

    @Test
    fun `chat markdown leaves ordinary text alone`() {
        val styled = formatChatMarkdown("Hello — 2 * 3")
        assertEquals("Hello — 2 * 3", styled.text)
        assertTrue(styled.spanStyles.isEmpty())
    }

    @Test
    fun `a read timeout is not an offline failure`() {
        val timeout = HttpTransport { _, _, _, _ -> throw SocketTimeoutException("Read timed out") }
        val timedOut = runCatching {
            JsonHttpClient(transport = timeout, label = "Chat request")
                .requestOrThrow("POST", "https://api.example/api/chat", "{}")
        }.exceptionOrNull() as ApiError

        assertTrue(timedOut.timedOut)
        assertTrue(timedOut.retryable)
        assertEquals(null, timedOut.status)
        assertEquals("Chat request: the response took too long.", timedOut.userMessage)
        assertFalse(timedOut.userMessage.contains("Read timed out"))

        val offline = HttpTransport { _, _, _, _ -> throw java.io.IOException("no route to host") }
        val disconnected = runCatching {
            JsonHttpClient(transport = offline, label = "Chat request")
                .requestOrThrow("POST", "https://api.example/api/chat", "{}")
        }.exceptionOrNull() as ApiError

        assertFalse(disconnected.timedOut)
        assertEquals("Chat request: no connection.", disconnected.userMessage)
        assertEquals(180_000, CHAT_READ_TIMEOUT_MS)
    }

    @Test
    fun `a streamed read timeout uses the same timeout error`() {
        val timeout = HttpTransport { _, _, _, _ -> throw SocketTimeoutException("timeout") }
        val error = runCatching {
            JsonHttpClient(transport = timeout, label = "Chat request")
                .stream("POST", "https://api.example/api/chat", "{}") { }
        }.exceptionOrNull() as ApiError

        assertTrue(error.timedOut)
        assertEquals("Chat request: the response took too long.", error.userMessage)
    }

    /**
     * Cancelling a stream must not send the message a second time.
     *
     * `streamMessage` falls back to a non-streaming POST when the stream fails
     * before any chunk arrives. A `CancellationException` is not a failure — it
     * means the caller went away (screen left, scope cleared) — so it has to be
     * rethrown before that fallback. Without the guard the user's abandoned
     * message was posted again, and the thread showed a duplicate reply.
     */
    @Test
    fun `a cancelled stream is rethrown and never falls back to a second post`() {
        var posts = 0
        val cancelling = HttpTransport { _, _, _, _ ->
            posts++
            throw CancellationException("scope cleared")
        }
        val source = RemoteChatDataSource(
            client = JsonHttpClient(transport = cancelling, label = "Chat request"),
        )

        val thrown = runCatching {
            runBlocking {
                source.streamMessage(chatId = "chat_1", text = "hello", skills = emptySet())
            }
        }.exceptionOrNull()

        assertTrue(
            "the CancellationException must reach the caller, got $thrown",
            thrown is CancellationException,
        )
        assertEquals("exactly one POST — no fallback retry", 1, posts)
    }

    /**
     * The same guard on the non-cancellation path: a real failure before any
     * chunk still falls back, so the fix above did not disable the fallback.
     */
    @Test
    fun `a genuine stream failure still falls back to one non-streaming post`() {
        var posts = 0
        val failing = HttpTransport { _, _, _, _ ->
            posts++
            if (posts == 1) throw java.io.IOException("stream broke")
            "{\"text\":\"fallback answer\"}"
        }
        val source = RemoteChatDataSource(
            client = JsonHttpClient(transport = failing, label = "Chat request"),
        )

        val reply = runBlocking {
            source.streamMessage(chatId = "chat_1", text = "hello", skills = emptySet())
        }

        assertEquals("fallback answer", reply)
        assertEquals("stream POST plus one fallback POST", 2, posts)
    }

    /**
     * The server's `event: error` must reach the UI.
     *
     * Both servers end a failed reply with
     * `{"type":"error","message":"...","status":502}`. The parser used to skip
     * it, so a failed reply showed as a blank or cut-off answer with no error.
     */
    @Test
    fun `a streamed error event becomes an api error with the server message`() {
        val body = buildString {
            append("event: text\ndata: {\"type\":\"text\",\"delta\":\"Partial\"}\n\n")
            append("event: error\ndata: {\"type\":\"error\",\"message\":\"Model stopped mid-reply. Partial reply kept; retry.\",\"status\":502}\n\n")
        }
        val error = runCatching { parseAgentReply(body) }.exceptionOrNull() as ApiError

        assertEquals(502, error.status)
        assertTrue(error.retryable)
        assertEquals("Model stopped mid-reply. Partial reply kept; retry.", error.userMessage)
    }

    @Test
    fun `an error event with the error key and no status still has a message`() {
        val error = streamErrorOf(JSONObject("{\"type\":\"error\",\"error\":\"Engine busy.\"}"))
        assertEquals(null, error.status)
        assertEquals("Engine busy.", error.userMessage)

        val bare = streamErrorOf(JSONObject("{\"type\":\"error\",\"status\":504}"))
        assertEquals("Chat request: the server is unavailable.", bare.userMessage)
    }

    @Test
    fun `a stream that ends in an error keeps the partial text and throws once`() {
        var posts = 0
        val transport = HttpTransport { _, _, _, _ ->
            posts++
            "event: text\ndata: {\"type\":\"text\",\"delta\":\"Half \"}\n\n" +
                "event: error\ndata: {\"type\":\"error\",\"message\":\"Reply hit the server time limit.\",\"status\":504}\n\n"
        }
        val source = RemoteChatDataSource(
            client = JsonHttpClient(transport = transport, label = "Chat request"),
        )
        val shown = StringBuilder()

        val thrown = runCatching {
            runBlocking {
                source.streamMessage(
                    chatId = "chat_1",
                    text = "hello",
                    skills = emptySet(),
                    onChunk = { _, _, delta -> shown.append(delta) },
                )
            }
        }.exceptionOrNull()

        assertEquals("Half ", shown.toString())
        assertTrue("expected ApiError, got $thrown", thrown is ApiError)
        assertEquals("Reply hit the server time limit.", (thrown as ApiError).userMessage)
        assertEquals("no fallback POST after a server error", 1, posts)
    }

    @Test
    fun `dua work never falls back to the non-streaming post the engine rejects`() {
        var posts = 0
        val failing = HttpTransport { _, _, _, _ ->
            posts++
            throw java.io.IOException("stream broke")
        }
        val source = RemoteChatDataSource(
            client = JsonHttpClient(transport = failing, label = "Chat request"),
        )

        val thrown = runCatching {
            runBlocking {
                source.streamMessage(chatId = AGENT_CHAT_ID, text = "hello", skills = emptySet())
            }
        }.exceptionOrNull()

        assertTrue("expected ApiError, got $thrown", thrown is ApiError)
        assertEquals("Chat request: no connection.", (thrown as ApiError).userMessage)
        assertEquals("only the stream POST", 1, posts)
    }

    // ---- Dua Work history (the engine thread used to get only 1 message) ----

    /** Captures every request body; replies with one SSE text chunk. */
    private fun recordingSource(bodies: MutableList<String?>): RemoteChatDataSource {
        val transport = HttpTransport { _, _, body, _ ->
            bodies += body
            "data: {\"type\":\"text\",\"delta\":\"ok\"}\n\n"
        }
        return RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
    }

    @Test
    fun `dua work sends prior turns in order as user and model with the new turn last`() {
        val bodies = mutableListOf<String?>()
        val history = listOf(
            SavedMessage(SavedMessage.USER, "mera naam Fareed hai", "9:00 PM"),
            SavedMessage(SavedMessage.AGENT, "Hi Fareed!", "9:00 PM", agentId = "dua-work"),
            SavedMessage(SavedMessage.AGENT, "   ", "9:00 PM"),
            SavedMessage("system", "not a chat turn", "9:00 PM"),
        )

        runBlocking {
            recordingSource(bodies).streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "mera naam kya hai?",
                skills = emptySet(),
                history = history,
            )
        }

        val messages = JSONObject(bodies.single()!!).getJSONArray("messages")
        assertEquals(3, messages.length())
        assertEquals("user", messages.getJSONObject(0).getString("role"))
        assertEquals("mera naam Fareed hai", messages.getJSONObject(0).getString("text"))
        assertEquals("model", messages.getJSONObject(1).getString("role"))
        assertEquals("Hi Fareed!", messages.getJSONObject(1).getString("text"))
        assertEquals("user", messages.getJSONObject(2).getString("role"))
        assertEquals("mera naam kya hai?", messages.getJSONObject(2).getString("text"))
    }

    @Test
    fun `dua work history keeps the newest 20 turns within the 24000 char cap`() {
        val many = (1..30).map { i ->
            SavedMessage(if (i % 2 == 1) SavedMessage.USER else SavedMessage.AGENT, "turn $i", "9:00 PM")
        }
        val bodies = mutableListOf<String?>()
        runBlocking {
            recordingSource(bodies).streamMessage(
                chatId = AGENT_CHAT_ID, text = "new", skills = emptySet(), history = many,
            )
        }
        val byCount = JSONObject(bodies.single()!!).getJSONArray("messages")
        assertEquals(CHAT_HISTORY_MAX_TURNS + 1, byCount.length())
        assertEquals("turn 11", byCount.getJSONObject(0).getString("text"))
        assertEquals("turn 30", byCount.getJSONObject(CHAT_HISTORY_MAX_TURNS - 1).getString("text"))
        assertEquals("new", byCount.getJSONObject(CHAT_HISTORY_MAX_TURNS).getString("text"))

        val big = CHAT_HISTORY_MAX_CHARS / 2 - 100
        val long = listOf(
            SavedMessage(SavedMessage.USER, "a".repeat(big), "9:00 PM"),
            SavedMessage(SavedMessage.AGENT, "b".repeat(big), "9:00 PM"),
            SavedMessage(SavedMessage.USER, "c".repeat(big), "9:00 PM"),
        )
        bodies.clear()
        runBlocking {
            recordingSource(bodies).streamMessage(
                chatId = AGENT_CHAT_ID, text = "new", skills = emptySet(), history = long,
            )
        }
        val byChars = JSONObject(bodies.single()!!).getJSONArray("messages")
        assertEquals("oldest turn dropped to fit the cap", 3, byChars.length())
        assertTrue(byChars.getJSONObject(0).getString("text").startsWith("b"))
        assertTrue(byChars.getJSONObject(1).getString("text").startsWith("c"))
        assertEquals("new", byChars.getJSONObject(2).getString("text"))
    }

    @Test
    fun `a normal node thread payload is unchanged even when history is passed`() {
        val bodies = mutableListOf<String?>()
        runBlocking {
            recordingSource(bodies).streamMessage(
                chatId = "chat_1",
                text = "hello",
                skills = setOf("code-reviewer"),
                history = listOf(SavedMessage(SavedMessage.USER, "earlier", "9:00 PM")),
            )
        }
        assertEquals(
            "{\"model\":\"Dua\",\"mode\":\"auto\",\"stream\":true," +
                "\"messages\":[{\"role\":\"user\",\"text\":\"hello\"}]}",
            bodies.single(),
        )
    }

    @Test
    fun `retry does not send the failed user turn twice and skips the offline reply`() {
        val canned = "offline canned reply"
        val transcript = listOf(
            SavedMessage(SavedMessage.USER, "first", "9:00 PM"),
            SavedMessage(SavedMessage.AGENT, canned, "9:00 PM"),
            SavedMessage(SavedMessage.AGENT, "real answer", "9:00 PM"),
            SavedMessage(SavedMessage.USER, "try again", "9:01 PM"),
        )

        val onRetry = chatHistoryBefore(transcript, "try again", alreadyRecorded = true, skipAgentText = canned)
        assertEquals(listOf("first", "real answer"), onRetry.map { it.text })

        // A normal send reads the store before its bubble is appended: nothing is dropped.
        val onSend = chatHistoryBefore(transcript, "try again", alreadyRecorded = false, skipAgentText = canned)
        assertEquals(listOf("first", "real answer", "try again"), onSend.map { it.text })

        val bodies = mutableListOf<String?>()
        runBlocking {
            recordingSource(bodies).streamMessage(
                chatId = AGENT_CHAT_ID, text = "try again", skills = emptySet(), history = onRetry,
            )
        }
        val messages = JSONObject(bodies.single()!!).getJSONArray("messages")
        val texts = (0 until messages.length()).map { messages.getJSONObject(it).getString("text") }
        assertEquals(listOf("first", "real answer", "try again"), texts)
    }
}
