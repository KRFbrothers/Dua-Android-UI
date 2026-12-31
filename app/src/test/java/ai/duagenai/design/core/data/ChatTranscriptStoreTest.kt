package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.formatChatMarkdown
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyMonoFontFamily
import ai.duagenai.design.core.model.AnsweredBy
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.CHAT_READ_TIMEOUT_MS
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.feature.chat.ui.ChatContextStatus
import ai.duagenai.design.feature.chat.ui.ChatScreen
import ai.duagenai.design.feature.chat.ui.ChatUiState
import ai.duagenai.design.feature.chat.ui.PlanCardPhase
import ai.duagenai.design.feature.chat.ui.PlanCardUi
import ai.duagenai.design.feature.chat.ui.chatContextStatus
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.net.SocketTimeoutException

// Robolectric 4.12.2 has no SDK 36 runtime; without this pin it would pick
// targetSdk (36) and fail. Same pin as DuaGenAINavHostTest.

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
@Config(sdk = [34])
class ChatTranscriptStoreTest {
    /** Drives the real ChatScreen for the error-bubble tests below. */
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `reads delta from a streamed text event`() {
        val body = "event: text\ndata: {\"type\":\"text\",\"delta\":\"Namaste\"}\n\n"
        assertEquals("Namaste", parseAgentReply(body))
    }

    @Test
    fun `concatenates every delta in order`() {
        val body =
            buildString {
                append("event: text\ndata: {\"type\":\"text\",\"delta\":\"Dua \"}\n\n")
                append("event: text\ndata: {\"type\":\"text\",\"delta\":\"Gen \"}\n\n")
                append("event: text\ndata: {\"type\":\"text\",\"delta\":\"AI\"}\n\n")
            }
        assertEquals("Dua Gen AI", parseAgentReply(body))
    }

    @Test
    fun `ignores thinking events and keeps only the answer`() {
        val body =
            buildString {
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
        val body =
            buildString {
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
        val code = styled.spanStyles.first { it.item.fontFamily == TeamilyMonoFontFamily }
        assertEquals("code", styled.text.substring(code.start, code.end))
    }

    @Test
    fun `chat markdown turns single stars into italics`() {
        val styled = formatChatMarkdown("*(Note: no **id** column).*\n* one *two*, three")

        assertEquals("(Note: no id column).\n• one two, three", styled.text)
        val italics =
            styled.spanStyles
                .filter { it.item.fontStyle == FontStyle.Italic }
                .map { styled.text.substring(it.start, it.end) }
        assertEquals(listOf("(Note: no id column).", "two"), italics)
    }

    @Test
    fun `chat markdown keeps stars that are not italics`() {
        listOf(
            "2*3*4",
            "*.kt and *.java",
            "(*.kt|*.java)",
            "SELECT a.* FROM a, b.*",
            "*half",
            "*a\nb*",
            "* ",
        ).forEach { raw ->
            val styled = formatChatMarkdown(raw)
            assertTrue(raw, styled.spanStyles.none { it.item.fontStyle == FontStyle.Italic })
        }
        assertEquals("SELECT a.* FROM a, b.*", formatChatMarkdown("SELECT a.* FROM a, b.*").text)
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
        val timedOut =
            runCatching {
                runBlocking {
                    JsonHttpClient(transport = timeout, label = "Chat request")
                        .requestOrThrow("POST", "https://api.example/api/chat", "{}")
                }
            }.exceptionOrNull() as ApiError

        assertTrue(timedOut.timedOut)
        assertTrue(timedOut.retryable)
        assertEquals(null, timedOut.status)
        assertEquals("Chat request: the response took too long.", timedOut.userMessage)
        assertFalse(timedOut.userMessage.contains("Read timed out"))

        val offline = HttpTransport { _, _, _, _ -> throw java.io.IOException("no route to host") }
        val disconnected =
            runCatching {
                runBlocking {
                    JsonHttpClient(transport = offline, label = "Chat request")
                        .requestOrThrow("POST", "https://api.example/api/chat", "{}")
                }
            }.exceptionOrNull() as ApiError

        assertFalse(disconnected.timedOut)
        assertEquals("Chat request: no connection.", disconnected.userMessage)
        assertEquals(180_000, CHAT_READ_TIMEOUT_MS)
    }

    @Test
    fun `a streamed read timeout uses the same timeout error`() {
        val timeout = HttpTransport { _, _, _, _ -> throw SocketTimeoutException("timeout") }
        val error =
            runCatching {
                runBlocking {
                    JsonHttpClient(transport = timeout, label = "Chat request")
                        .stream("POST", "https://api.example/api/chat", "{}") { }
                }
            }.exceptionOrNull() as ApiError

        assertTrue(error.timedOut)
        assertEquals("Chat request: the response took too long.", error.userMessage)
    }

    /**
     * Cancelling a stream must not send the message a second time.
     *
     * `streamMessage` used to fall back to a non-streaming POST when the stream
     * failed before any chunk arrived (that fallback is now gone entirely). A
     * `CancellationException` is not a failure — it means the caller went away
     * (screen left, scope cleared) — so it is rethrown untouched. Without the
     * guard the user's abandoned message was posted again, and the thread
     * showed a duplicate reply.
     */
    @Test
    fun `a cancelled stream is rethrown and never falls back to a second post`() {
        var posts = 0
        val cancelling =
            HttpTransport { _, _, _, _ ->
                posts++
                throw CancellationException("scope cleared")
            }
        val source =
            RemoteChatDataSource(
                client = JsonHttpClient(transport = cancelling, label = "Chat request"),
            )

        val thrown =
            runCatching {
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
     * chunk is surfaced as the error and is NOT re-posted.
     *
     * This test used to assert the opposite (a second, non-streaming POST
     * after the stream broke). That fallback was removed on purpose: the
     * server may already have started the model and tools for the first
     * POST, so a blind re-post could double the cost and the actions. The
     * user retries by hand from the error bubble instead.
     */
    @Test
    fun `a genuine stream failure is surfaced and never re-posted`() {
        var posts = 0
        val failing =
            HttpTransport { _, _, _, _ ->
                posts++
                if (posts == 1) throw java.io.IOException("stream broke")
                "{\"text\":\"fallback answer\"}"
            }
        val source =
            RemoteChatDataSource(
                client = JsonHttpClient(transport = failing, label = "Chat request"),
            )

        val thrown =
            runCatching {
                runBlocking {
                    source.streamMessage(chatId = "chat_1", text = "hello", skills = emptySet())
                }
            }.exceptionOrNull()

        assertTrue("expected ApiError, got $thrown", thrown is ApiError)
        assertEquals("Chat request: no connection.", (thrown as ApiError).userMessage)
        assertTrue((thrown as ApiError).retryable)
        assertEquals("only the stream POST, no fallback POST", 1, posts)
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
        val body =
            buildString {
                append("event: text\ndata: {\"type\":\"text\",\"delta\":\"Partial\"}\n\n")
                append(
                    "event: error\ndata: {\"type\":\"error\",\"message\":\"Model stopped mid-reply. Partial reply kept; retry.\",\"status\":502}\n\n",
                )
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

    /** Photos, PDFs and videos go as top-level `attachments`, filtered to what each process accepts. */
    @Test
    fun `files are sent as attachments within each target's limits`() {
        val bodies = mutableListOf<String?>()
        val transport =
            HttpTransport { _, _, body, _ ->
                bodies += body
                "event: text\ndata: {\"type\":\"text\",\"delta\":\"ok\"}\n\n"
            }
        val source =
            RemoteChatDataSource(
                client = JsonHttpClient(transport = transport, label = "Chat request"),
            )
        val photo = ChatFilePayload("cat.jpg", "image/jpeg", "AAAA", 3)
        val video = ChatFilePayload("clip.mp4", "video/mp4", "BBBB", 3)
        runBlocking {
            source.streamMessage(
                AGENT_CHAT_ID,
                "look",
                emptySet(),
                emptyList(),
                conversationId = null,
                files = listOf(photo, video),
            )
            source.streamMessage(
                "chat_1",
                "look",
                emptySet(),
                emptyList(),
                conversationId = null,
                files = listOf(photo, video),
            )
            source.streamMessage("chat_1", "no files", emptySet(), emptyList(), conversationId = null)
        }

        val engine = JSONObject(bodies[0]!!).getJSONArray("attachments")
        assertEquals(2, engine.length())
        assertEquals("cat.jpg", engine.getJSONObject(0).getString("name"))
        assertEquals("image/jpeg", engine.getJSONObject(0).getString("mimeType"))
        assertEquals("AAAA", engine.getJSONObject(0).getString("data"))
        assertEquals("video/mp4", engine.getJSONObject(1).getString("mimeType"))
        // The Node API takes JPEG/PNG/WebP/PDF only, so the video stays out there.
        val api = JSONObject(bodies[1]!!).getJSONArray("attachments")
        assertEquals(1, api.length())
        assertEquals("cat.jpg", api.getJSONObject(0).getString("name"))
        assertFalse(JSONObject(bodies[2]!!).has("attachments"))
    }

    @Test
    fun `sendableFiles keeps the count and byte budgets`() {
        val mb = 1024 * 1024

        fun pdf(
            name: String,
            bytes: Int,
        ) = ChatFilePayload(name, "application/pdf", "AAAA", bytes)
        // API: 3 files, 2 MB total; a file that does not fit is skipped, a later small one still goes.
        val api =
            sendableFiles(
                listOf(pdf("a", mb), pdf("big", 2 * mb), pdf("b", mb / 2), pdf("c", 1), pdf("d", 1)),
                engine = false,
            )
        assertEquals(listOf("a", "b", "c"), api.map { it.name })
        // Engine: 3 MB total, audio/video allowed, unknown types never.
        val engine =
            sendableFiles(
                listOf(
                    pdf("a", 2 * mb),
                    ChatFilePayload("v", "video/mp4", "AAAA", 2 * mb),
                    ChatFilePayload("z", "application/zip", "AAAA", 1),
                    pdf("b", mb),
                ),
                engine = true,
            )
        assertEquals(listOf("a", "b"), engine.map { it.name })
        // An empty payload never goes out.
        assertTrue(sendableFiles(listOf(ChatFilePayload("e", "image/png", "", 0)), engine = true).isEmpty())
    }

    @Test
    fun `a file payload never prints its bytes`() {
        assertFalse(ChatFilePayload("cat.jpg", "image/jpeg", "SECRETBYTES", 8).toString().contains("SECRETBYTES"))
    }

    /** Dua AI's composer mode goes out as `agentMode` on the engine body only; a normal thread never sends it. */
    @Test
    fun `agentMode is sent only for a Dua AI thread`() {
        val bodies = mutableListOf<String?>()
        val transport =
            HttpTransport { _, _, body, _ ->
                bodies += body
                "event: text\ndata: {\"type\":\"text\",\"delta\":\"ok\"}\n\n"
            }
        val source =
            RemoteChatDataSource(
                client = JsonHttpClient(transport = transport, label = "Chat request"),
            )
        runBlocking {
            source.streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "Plan it",
                skills = emptySet(),
                history = emptyList(),
                conversationId = null,
                agentMode = "agentic",
            )
            source.streamMessage(
                chatId = "chat_1",
                text = "Hi",
                skills = emptySet(),
                history = emptyList(),
                conversationId = null,
                agentMode = "instant",
            )
            source.streamMessage(AGENT_CHAT_ID, "Hi", emptySet(), emptyList(), conversationId = null)
        }

        assertEquals("agentic", JSONObject(bodies[0]!!).getString("agentMode"))
        assertFalse(JSONObject(bodies[1]!!).has("agentMode"))
        assertFalse(JSONObject(bodies[2]!!).has("agentMode"))
    }

    /** thinkingLevel goes on the Dua AI engine body only, and only when the user picked one. */
    @Test
    fun `thinkingLevel is sent only for a Dua AI engine turn when chosen`() {
        val bodies = mutableListOf<String?>()
        val transport =
            HttpTransport { _, _, body, _ ->
                bodies += body
                "event: text\ndata: {\"type\":\"text\",\"delta\":\"ok\"}\n\n"
            }
        val source =
            RemoteChatDataSource(
                client = JsonHttpClient(transport = transport, label = "Chat request"),
            )
        runBlocking {
            source.streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "Plan it",
                skills = emptySet(),
                history = emptyList(),
                conversationId = null,
                thinkingLevel = "high",
            )
            source.streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "Plan it",
                skills = emptySet(),
                history = emptyList(),
                conversationId = null,
                thinkingLevel = "medium",
            )
            source.streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "Plan it",
                skills = emptySet(),
                history = emptyList(),
                conversationId = null,
                thinkingLevel = "low",
            )
            source.streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "Plan it",
                skills = emptySet(),
                history = emptyList(),
                conversationId = null,
            )
            source.streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "Plan it",
                skills = emptySet(),
                history = emptyList(),
                conversationId = null,
                thinkingLevel = "nope",
            )
            source.streamMessage(
                chatId = "chat_1",
                text = "Hi",
                skills = emptySet(),
                history = emptyList(),
                conversationId = null,
                thinkingLevel = "high",
            )
            source.streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "@Writer blog likho",
                skills = emptySet(),
                history = emptyList(),
                conversationId = null,
                thinkingLevel = "high",
                viaApi = true,
            )
        }

        assertEquals("high", JSONObject(bodies[0]!!).getString("thinkingLevel"))
        assertEquals("medium", JSONObject(bodies[1]!!).getString("thinkingLevel"))
        assertEquals("low", JSONObject(bodies[2]!!).getString("thinkingLevel"))
        assertFalse(JSONObject(bodies[3]!!).has("thinkingLevel"))
        assertFalse(JSONObject(bodies[4]!!).has("thinkingLevel"))
        assertFalse(JSONObject(bodies[5]!!).has("thinkingLevel"))
        assertFalse(JSONObject(bodies[6]!!).has("thinkingLevel"))
    }

    /** #3: a Dua AI turn that @mentions an agent goes to the Node chat with the same conversation. */
    @Test
    fun `a viaApi Dua AI turn goes to the node chat without engine fields`() {
        val calls = mutableListOf<Pair<String, String?>>()
        val transport =
            HttpTransport { _, url, body, _ ->
                calls += url to body
                "event: text\ndata: {\"type\":\"text\",\"delta\":\"ok\"}\n\n"
            }
        val source =
            RemoteChatDataSource(
                client = JsonHttpClient(transport = transport, label = "Chat request"),
            )
        val uuid = "11111111-2222-4333-8444-555555555555"
        runBlocking {
            source.streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "@Writer blog likho",
                skills = setOf("web"),
                history = emptyList(),
                conversationId = uuid,
                agentMode = null,
                viaApi = true,
            )
        }
        val (url, body) = calls.single()
        assertTrue(url.endsWith("/api/chat"))
        assertFalse(url.endsWith(AGENT_GATEWAY_PATH))
        val json = JSONObject(body!!)
        assertEquals("auto", json.getString("mode"))
        assertEquals(uuid, json.getString("conversation_id"))
        assertFalse(json.has("skills"))
        assertFalse(json.has("agentMode"))
    }

    /** #4: Memory / Recall chips go out as the engine's `contextActions`, never to the Node chat. */
    @Test
    fun `contextActions go only on the engine body`() {
        val bodies = mutableListOf<String?>()
        val transport =
            HttpTransport { _, _, body, _ ->
                bodies += body
                "event: text\ndata: {\"type\":\"text\",\"delta\":\"ok\"}\n\n"
            }
        val source = RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
        runBlocking {
            source.streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "yaad rakho",
                skills = emptySet(),
                history = emptyList(),
                conversationId = null,
                contextActions = listOf("remember", "recall", "remember", "bogus"),
            )
            source.streamMessage(
                chatId = "chat_1",
                text = "hi",
                skills = emptySet(),
                history = emptyList(),
                conversationId = null,
                contextActions = listOf("recall"),
            )
            source.streamMessage(AGENT_CHAT_ID, "plain", emptySet(), emptyList(), conversationId = null)
        }
        assertEquals("[\"remember\",\"recall\"]", JSONObject(bodies[0]!!).getJSONArray("contextActions").toString())
        assertFalse(JSONObject(bodies[1]!!).has("contextActions"))
        assertFalse(JSONObject(bodies[2]!!).has("contextActions"))
    }

    @Test
    fun `reply suggestions reach their sink cleaned and add no text`() {
        val got = mutableListOf<List<String>>()
        val parser = ChatStreamParser(onReplySuggestions = { got += it })
        listOf(
            """data: {"type":"text","delta":"Goa ya Manali?"}""",
            "",
            "event: reply_suggestions",
            """data: {"type":"reply_suggestions","replies":["  Goa\n chalo ","goa chalo",7,"","${"x".repeat(41)}","Manali","Dono","Fourth"]}""",
            "",
            """data: {"type":"reply_suggestions","replies":[]}""",
            "",
            """data: {"type":"done"}""",
            "",
        ).forEach(parser::accept)
        assertEquals("Goa ya Manali?", parser.finish())
        assertEquals(listOf(listOf("Goa chalo", "Manali", "Dono")), got)
    }

    /** Duet quick replies: only a Dua AI engine turn asks for them. */
    @Test
    fun `replySuggestions goes only on the engine body and reaches the sink`() {
        val bodies = mutableListOf<String?>()
        val transport =
            HttpTransport { _, _, body, _ ->
                bodies += body
                "event: text\ndata: {\"type\":\"text\",\"delta\":\"ok\"}\n\n" +
                    "event: reply_suggestions\ndata: {\"type\":\"reply_suggestions\",\"replies\":[\"Haan\"]}\n\n"
            }
        val source = RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
        val seen = mutableListOf<List<String>>()
        runBlocking {
            withContext(ReplySuggestionSink { seen += it }) {
                source.streamMessage(AGENT_CHAT_ID, "hi", emptySet(), emptyList(), conversationId = null)
            }
            source.streamMessage("chat_1", "hi", emptySet(), emptyList(), conversationId = null)
        }
        assertTrue(JSONObject(bodies[0]!!).getBoolean("replySuggestions"))
        assertFalse(JSONObject(bodies[1]!!).has("replySuggestions"))
        assertTrue(JSONObject(bodies[0]!!).getBoolean("canvasLinks"))
        assertFalse(JSONObject(bodies[1]!!).has("canvasLinks"))
        assertTrue(JSONObject(bodies[0]!!).getBoolean("replyCharts"))
        assertFalse(JSONObject(bodies[1]!!).has("replyCharts"))
        assertEquals(listOf(listOf("Haan")), seen)
    }

    @Test
    fun `the context status follows what the chat is doing`() {
        val base = ChatUiState(chatId = AGENT_CHAT_ID, chatTitle = "Dua AI", isOfficialAgent = true)
        assertEquals(ChatContextStatus.Ready, chatContextStatus(base))
        assertEquals(ChatContextStatus.Working, chatContextStatus(base.copy(isStreaming = true)))
        val waiting = PendingAgentApproval(id = "a1", tool = "send_email", title = "Send it?")
        assertEquals(ChatContextStatus.NeedsInput, chatContextStatus(base.copy(pendingApprovals = listOf(waiting))))
        assertEquals(
            ChatContextStatus.Ready,
            chatContextStatus(base.copy(pendingApprovals = listOf(waiting.copy(resolutionStatus = "approved")))),
        )
        val plan =
            PlanCardUi(key = "t1", taskId = "t1", title = "Plan", steps = emptyList(), phase = PlanCardPhase.Ready)
        assertEquals(ChatContextStatus.NeedsInput, chatContextStatus(base.copy(planCards = listOf(plan))))
    }

    @Test
    fun `the context header names the last canvas and opens it on tap`() {
        val opened = mutableListOf<SpaceSavedEvent>()
        val canvas = SpaceSavedEvent(SpaceSavedEvent.Target.Artifact, "art_1", "Trip plan", "document")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = AGENT_CHAT_ID,
                            chatTitle = "Dua AI",
                            isOfficialAgent = true,
                            contextCanvas = canvas,
                            pendingApprovals =
                                listOf(
                                    PendingAgentApproval(id = "a1", tool = "send_email", title = "Send it?"),
                                ),
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    onOpenSpaceSave = { opened += it },
                )
            }
        }
        compose.onNodeWithText("Document: Trip plan · Needs input", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("chat_context_header").assertHasClickAction().performClick()
        compose.waitForIdle()
        assertEquals(listOf(canvas), opened)
    }

    @Test
    fun `a tap on a quick reply sends that text`() {
        val sent = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = AGENT_CHAT_ID,
                            chatTitle = "Dua AI",
                            messages =
                                listOf(
                                    SavedMessage(SavedMessage.USER, "Trip plan karo", "10:00"),
                                    SavedMessage(SavedMessage.AGENT, "Goa ya Manali?", "10:00"),
                                ),
                            isOfficialAgent = true,
                            replySuggestions = listOf("Goa chalo", "Manali"),
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    onQuickReply = { sent += it },
                )
            }
        }
        compose.onNodeWithTag("chat_quick_replies").assertExists()
        compose.onNodeWithText("Manali").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(listOf("Manali"), sent)
    }

    /** Chat channels: a Dua AI engine turn asks for the rule event and channel links; the rule reaches the sink. */
    @Test
    fun `channel flags go only on the engine body and a saved rule reaches the sink`() {
        val bodies = mutableListOf<String?>()
        val transport =
            HttpTransport { _, _, body, _ ->
                bodies += body
                "event: text\ndata: {\"type\":\"text\",\"delta\":\"Saved.\"}\n\n" +
                    "event: channel_rule_saved\ndata: {\"type\":\"channel_rule_saved\",\"id\":\"r1\"," +
                    "\"rule\":\" Only important mails \",\"channelId\":\"c1\"}\n\n" +
                    "data: {\"type\":\"channel_rule_saved\",\"id\":\"\",\"rule\":\"No id\"}\n\n"
            }
        val source = RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
        val rules = mutableListOf<String>()
        runBlocking {
            withContext(ChannelRuleSink { rules += it }) {
                source.streamMessage(AGENT_CHAT_ID, "save it", emptySet(), emptyList(), conversationId = null)
            }
            source.streamMessage("chat_1", "hi", emptySet(), emptyList(), conversationId = null)
        }
        assertTrue(JSONObject(bodies[0]!!).getBoolean("channelRules"))
        assertTrue(JSONObject(bodies[0]!!).getBoolean("channelLinks"))
        assertFalse(JSONObject(bodies[1]!!).has("channelRules"))
        assertFalse(JSONObject(bodies[1]!!).has("channelLinks"))
        assertEquals(listOf("Only important mails"), rules)
    }

    @Test
    fun `space save events reach onSpaceSaved and add no text`() {
        val saves = mutableListOf<SpaceSavedEvent>()
        val parser = ChatStreamParser(onSpaceSaved = { saves += it })
        listOf(
            """data: {"type":"text","delta":"Saved."}""",
            "",
            "event: space_artifact_saved",
            """data: {"type":"space_artifact_saved","id":"art_1","title_or_topic":"Trip plan","kind":"document"}""",
            "",
            "event: space_memory_saved",
            """data: {"type":"space_memory_saved","id":"mem_1","title_or_topic":"Chai","kind":"memory"}""",
            "",
            """data: {"type":"space_memory_saved","id":"","title_or_topic":"No id"}""",
            "",
            """data: {"type":"done"}""",
            "",
        ).forEach(parser::accept)
        assertEquals("Saved.", parser.finish())
        assertEquals(
            listOf(
                SpaceSavedEvent(SpaceSavedEvent.Target.Artifact, "art_1", "Trip plan", "document"),
                SpaceSavedEvent(SpaceSavedEvent.Target.Memory, "mem_1", "Chai", "memory"),
            ),
            saves,
        )
    }

    @Test
    fun `a memory event reaches onMemoryFact and adds no text`() {
        val facts = mutableListOf<String>()
        val parser = ChatStreamParser(onMemoryFact = { facts += it })
        listOf(
            """data: {"type":"text","delta":"Noted"}""",
            "",
            """data: {"type":"memory","fact":"  Birthday is 5 March  "}""",
            "",
            """data: {"type":"memory","fact":"   "}""",
            "",
            """data: {"type":"done"}""",
            "",
        ).forEach(parser::accept)
        assertEquals("Noted", parser.finish())
        assertEquals(listOf("Birthday is 5 March"), facts)
    }

    @Test
    fun `an agent_suggestion event reaches onSuggestion and adds no text`() {
        val suggestions = mutableListOf<AgentSuggestion>()
        val texts = StringBuilder()
        val parser =
            ChatStreamParser(
                onText = { _, _, delta -> texts.append(delta) },
                onSuggestion = { suggestions += it },
            )
        listOf(
            """data: {"type":"text","delta":"Here you go"}""",
            "",
            """data: {"type":"agent_suggestion","agentId":"writer","agentName":"Writer","reason":"Blog fits"}""",
            "",
            """data: {"type":"agent_suggestion","agentName":"No id"}""",
            "",
            """data: {"type":"done"}""",
            "",
        ).forEach(parser::accept)
        assertEquals("Here you go", parser.finish())
        assertEquals("Here you go", texts.toString())
        assertEquals(listOf(AgentSuggestion("writer", "Writer", "Blog fits")), suggestions)
    }

    @Test
    fun `a stream that ends in an error keeps the partial text and throws once`() {
        var posts = 0
        val transport =
            HttpTransport { _, _, _, _ ->
                posts++
                "event: text\ndata: {\"type\":\"text\",\"delta\":\"Half \"}\n\n" +
                    "event: error\ndata: {\"type\":\"error\",\"message\":\"Reply hit the server time limit.\",\"status\":504}\n\n"
            }
        val source =
            RemoteChatDataSource(
                client = JsonHttpClient(transport = transport, label = "Chat request"),
            )
        val shown = StringBuilder()

        val thrown =
            runCatching {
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
    fun `dua ai never falls back to the non-streaming post the engine rejects`() {
        var posts = 0
        val failing =
            HttpTransport { _, _, _, _ ->
                posts++
                throw java.io.IOException("stream broke")
            }
        val source =
            RemoteChatDataSource(
                client = JsonHttpClient(transport = failing, label = "Chat request"),
            )

        val thrown =
            runCatching {
                runBlocking {
                    source.streamMessage(chatId = AGENT_CHAT_ID, text = "hello", skills = emptySet())
                }
            }.exceptionOrNull()

        assertTrue("expected ApiError, got $thrown", thrown is ApiError)
        assertEquals("Chat request: no connection.", (thrown as ApiError).userMessage)
        assertEquals("only the stream POST", 1, posts)
    }

    // ---- Dua AI history (the engine thread used to get only 1 message) ----

    /** Captures every request body; replies with one SSE text chunk. */
    private fun recordingSource(bodies: MutableList<String?>): RemoteChatDataSource {
        val transport =
            HttpTransport { _, _, body, _ ->
                bodies += body
                "data: {\"type\":\"text\",\"delta\":\"ok\"}\n\n"
            }
        return RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
    }

    @Test
    fun `dua ai sends prior turns in order as user and model with the new turn last`() {
        val bodies = mutableListOf<String?>()
        val history =
            listOf(
                SavedMessage(SavedMessage.USER, "mera naam Fareed hai", "9:00 PM"),
                SavedMessage(SavedMessage.AGENT, "Hi Fareed!", "9:00 PM", agentId = "dua-ai"),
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
    fun `dua ai history keeps the newest 20 turns within the 24000 char cap`() {
        val many =
            (1..30).map { i ->
                SavedMessage(if (i % 2 == 1) SavedMessage.USER else SavedMessage.AGENT, "turn $i", "9:00 PM")
            }
        val bodies = mutableListOf<String?>()
        runBlocking {
            recordingSource(bodies).streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "new",
                skills = emptySet(),
                history = many,
            )
        }
        val byCount = JSONObject(bodies.single()!!).getJSONArray("messages")
        assertEquals(CHAT_HISTORY_MAX_TURNS + 1, byCount.length())
        assertEquals("turn 11", byCount.getJSONObject(0).getString("text"))
        assertEquals("turn 30", byCount.getJSONObject(CHAT_HISTORY_MAX_TURNS - 1).getString("text"))
        assertEquals("new", byCount.getJSONObject(CHAT_HISTORY_MAX_TURNS).getString("text"))

        val big = CHAT_HISTORY_MAX_CHARS / 2 - 100
        val long =
            listOf(
                SavedMessage(SavedMessage.USER, "a".repeat(big), "9:00 PM"),
                SavedMessage(SavedMessage.AGENT, "b".repeat(big), "9:00 PM"),
                SavedMessage(SavedMessage.USER, "c".repeat(big), "9:00 PM"),
            )
        bodies.clear()
        runBlocking {
            recordingSource(bodies).streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "new",
                skills = emptySet(),
                history = long,
            )
        }
        val byChars = JSONObject(bodies.single()!!).getJSONArray("messages")
        assertEquals("oldest turn dropped to fit the cap", 3, byChars.length())
        assertTrue(byChars.getJSONObject(0).getString("text").startsWith("b"))
        assertTrue(byChars.getJSONObject(1).getString("text").startsWith("c"))
        assertEquals("new", byChars.getJSONObject(2).getString("text"))
    }

    @Test
    fun `a normal node thread sends the earlier turns before the new one`() {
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
                "\"messages\":[{\"role\":\"user\",\"text\":\"earlier\"}," +
                "{\"role\":\"user\",\"text\":\"hello\"}]}",
            bodies.single(),
        )
    }

    @Test
    fun `retry does not send the failed user turn twice and skips the offline reply`() {
        val canned = "offline canned reply"
        val transcript =
            listOf(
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
                chatId = AGENT_CHAT_ID,
                text = "try again",
                skills = emptySet(),
                history = onRetry,
            )
        }
        val messages = JSONObject(bodies.single()!!).getJSONArray("messages")
        val texts = (0 until messages.length()).map { messages.getJSONObject(it).getString("text") }
        assertEquals(listOf("first", "real answer", "try again"), texts)
    }

    // ---- conversation_id, SSE errors, no blind re-post ----

    private val conversationUuid = "3f2b8c1e-9a4d-4e7f-b1c2-5d6e7f8a9b0c"

    @Test
    fun `python engine payload carries conversation_id only when a thread uuid is active`() {
        val bodies = mutableListOf<String?>()
        runBlocking {
            recordingSource(bodies).streamMessage(
                chatId = AGENT_CHAT_ID,
                text = "hello",
                skills = emptySet(),
                conversationId = conversationUuid,
            )
        }
        assertEquals(conversationUuid, JSONObject(bodies.single()!!).getString("conversation_id"))

        // New / unpersisted chats: null, blank, or a local route id → key omitted.
        for (absent in listOf(null, "", "   ", AGENT_CHAT_ID, "not-a-uuid")) {
            bodies.clear()
            runBlocking {
                recordingSource(bodies).streamMessage(
                    chatId = AGENT_CHAT_ID,
                    text = "hello",
                    skills = emptySet(),
                    conversationId = absent,
                )
            }
            assertFalse(
                "conversation_id must be omitted for '$absent'",
                JSONObject(bodies.single()!!).has("conversation_id"),
            )
        }

        // The overload without an id (what older callers use) omits it too.
        bodies.clear()
        runBlocking {
            recordingSource(bodies).streamMessage(chatId = AGENT_CHAT_ID, text = "hello", skills = emptySet())
        }
        assertFalse(JSONObject(bodies.single()!!).has("conversation_id"))

        // sendMessage builds the same engine payload.
        bodies.clear()
        runBlocking {
            recordingSource(bodies).sendMessage(
                chatId = AGENT_CHAT_ID,
                text = "hello",
                skills = emptySet(),
                conversationId = conversationUuid,
            )
        }
        assertEquals(conversationUuid, JSONObject(bodies.single()!!).getString("conversation_id"))
    }

    @Test
    fun `node payload is byte identical without a conversation and adds only a passed uuid`() {
        val bodies = mutableListOf<String?>()
        runBlocking {
            recordingSource(bodies).streamMessage(chatId = "chat_1", text = "hello", skills = emptySet())
        }
        assertEquals(
            "{\"model\":\"Dua\",\"mode\":\"auto\",\"stream\":true," +
                "\"messages\":[{\"role\":\"user\",\"text\":\"hello\"}]}",
            bodies.single(),
        )

        // Code review #9: a persisted thread's UUID is no longer dropped on the
        // Node path; it is the only extra key.
        bodies.clear()
        runBlocking {
            recordingSource(bodies).streamMessage(
                chatId = "chat_1",
                text = "hello",
                skills = emptySet(),
                conversationId = conversationUuid,
            )
        }
        assertEquals(
            "{\"model\":\"Dua\",\"mode\":\"auto\",\"stream\":true," +
                "\"messages\":[{\"role\":\"user\",\"text\":\"hello\"}]," +
                "\"conversation_id\":\"$conversationUuid\"}",
            bodies.single(),
        )
    }

    /** Streams [body] once for every POST and counts the POSTs. */
    private class CountingTransport(
        private val reply: () -> String,
    ) : HttpTransport {
        var posts = 0

        override fun execute(
            method: String,
            url: String,
            body: String?,
            token: String?,
        ): String {
            if (method == "POST") posts++
            return reply()
        }
    }

    private fun failureOf(
        transport: HttpTransport,
        chatId: String,
        shown: StringBuilder = StringBuilder(),
    ): Throwable? =
        runCatching {
            runBlocking {
                RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
                    .streamMessage(
                        chatId = chatId,
                        text = "hello",
                        skills = emptySet(),
                        onChunk = { _, _, delta -> shown.append(delta) },
                    )
            }
        }.exceptionOrNull()

    @Test
    fun `an sse error event with no text is an error and never an empty success`() {
        for (chatId in listOf(AGENT_CHAT_ID, "chat_1")) {
            val bodies =
                listOf(
                    // engine / Node: `event: error` + typed payload
                    "event: error\ndata: {\"type\":\"error\",\"message\":\"Engine busy, try again.\",\"status\":503}\n\n",
                    // `event: error` whose JSON has no type
                    "event: error\ndata: {\"message\":\"Engine busy, try again.\",\"status\":503}\n\n",
                    // no event line, payload with only an `error` field
                    "data: {\"error\":\"Engine busy, try again.\",\"status\":503}\n\n",
                    // `error` as an object with its own message
                    "data: {\"type\":\"error\",\"error\":{\"message\":\"Engine busy, try again.\"},\"status\":503}\n\n",
                )
            for (body in bodies) {
                val transport = CountingTransport { body }
                val shown = StringBuilder()
                val thrown = failureOf(transport, chatId, shown)
                assertTrue("expected ApiError for $body, got $thrown", thrown is ApiError)
                assertEquals("Engine busy, try again.", (thrown as ApiError).userMessage)
                assertEquals(503, thrown.status)
                assertTrue(thrown.retryable)
                assertEquals("nothing rendered as a reply", "", shown.toString())
                assertEquals("one POST only", 1, transport.posts)
            }
        }
    }

    @Test
    fun `a stream that ends with no text surfaces an empty reply error`() {
        for (body in listOf(
            "event: done\ndata: {\"type\":\"done\"}\n\n",
            ": heartbeat\n\nevent: thinking\ndata: {\"type\":\"thinking\",\"delta\":\"hmm\"}\n\n",
            "",
        )) {
            val transport = CountingTransport { body }
            val thrown = failureOf(transport, AGENT_CHAT_ID)
            assertTrue("expected ChatReplyException for '$body', got $thrown", thrown is ChatReplyException)
            assertEquals(ChatReplyException.Reason.EMPTY_REPLY, (thrown as ChatReplyException).reason)
            assertEquals(1, transport.posts)
        }
        val empty = runCatching { parseAgentReply("event: done\ndata: {\"type\":\"done\"}\n\n") }.exceptionOrNull()
        assertTrue("parseAgentReply must not return an empty success, got $empty", empty is ChatReplyException)
    }

    @Test
    fun `server error text that looks like a stack trace or a token never reaches the ui`() {
        val unsafe =
            listOf(
                "Traceback (most recent call last) in handler",
                "java.lang.IllegalStateException: boom",
                "ValueError: bad input",
                "at ai.duagenai.Engine.run(Engine.kt:42)",
                "File \"app.py\", line 12, in api_chat",
                "Upstream rejected Bearer abc.def.ghi",
                "key AIzaSyA1234567890abcdefghijklmnopqrs leaked",
                "token=dua_secret_token_987654321",
                "jwt eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.sig",
                "sk-live_abcdefghijklmnop",
                "two\nlines",
            )
        for (message in unsafe) {
            assertNull("must reject: $message", safeChatErrorMessage(message))
            val error = streamErrorOf(JSONObject().put("type", "error").put("message", message).put("status", 502))
            assertEquals("Chat request: the server is unavailable.", error.userMessage)
        }

        val long = "Reply failed. " + "x ".repeat(200)
        val capped = safeChatErrorMessage(long)!!
        assertEquals(CHAT_ERROR_MESSAGE_MAX_CHARS, capped.length)
        assertTrue(capped.endsWith("\u2026"))

        // An unsafe HTTP error body is replaced by the curated sentence too.
        val transport =
            HttpTransport { _, _, _, _ ->
                throw HttpStatusException(500, "{\"error\":\"psycopg2.OperationalError: password=hunter2\"}")
            }
        val thrown = failureOf(transport, AGENT_CHAT_ID) as ApiError
        assertEquals("Chat request: the server is unavailable.", thrown.userMessage)
    }

    @Test
    fun `a read timeout, socket drop or server error never triggers a second post`() {
        val failures: List<Pair<String, () -> Nothing>> =
            listOf(
                "read timeout" to { throw SocketTimeoutException("Read timed out") },
                "socket drop" to { throw java.net.SocketException("Connection reset") },
                "server 502" to { throw HttpStatusException(502, "{\"error\":\"Bad gateway\"}") },
                "server 500 no body" to { throw HttpStatusException(500, null) },
            )
        for (chatId in listOf("chat_1", "dua-3f2b8c1e", AGENT_CHAT_ID)) {
            for ((name, fail) in failures) {
                val transport = CountingTransport { fail() }
                val thrown = failureOf(transport, chatId)
                assertTrue("$name on $chatId: expected ApiError, got $thrown", thrown is ApiError)
                assertEquals("$name on $chatId: exactly one POST /api/chat", 1, transport.posts)
            }
        }
        val timedOut = failureOf(CountingTransport { throw SocketTimeoutException("t") }, "chat_1") as ApiError
        assertTrue(timedOut.timedOut)
    }

    @Test
    fun `a socket drop after partial text keeps the text and does not re-post`() {
        var posts = 0
        val transport =
            object : HttpTransport {
                override fun execute(
                    method: String,
                    url: String,
                    body: String?,
                    token: String?,
                ): String = error("unused")

                override fun stream(
                    method: String,
                    url: String,
                    body: String?,
                    token: String?,
                    onLine: (String) -> Unit,
                    onDisconnectReady: ((() -> Unit) -> Unit)?,
                ) {
                    posts++
                    onLine("event: text")
                    onLine("data: {\"type\":\"text\",\"delta\":\"Half \"}")
                    onLine("")
                    throw java.io.IOException("unexpected end of stream")
                }
            }
        val shown = StringBuilder()
        val thrown = failureOf(transport, "chat_1", shown)
        assertEquals("Half ", shown.toString())
        assertTrue("expected ApiError, got $thrown", thrown is ApiError)
        assertEquals(1, posts)
    }

    @Test
    fun `an explicit non sse json reply is parsed from the same response without a second post`() {
        val ok = CountingTransport { "{\"text\":\"plain answer\"}" }
        val shown = StringBuilder()
        val reply =
            runBlocking {
                RemoteChatDataSource(client = JsonHttpClient(transport = ok, label = "Chat request"))
                    .streamMessage(
                        chatId = "chat_1",
                        text = "hello",
                        skills = emptySet(),
                        onChunk = { _, _, delta -> shown.append(delta) },
                    )
            }
        assertEquals("plain answer", reply)
        assertEquals("plain answer", shown.toString())
        assertEquals(1, ok.posts)

        val failed = CountingTransport { "{\"error\":\"Sign in again.\"}" }
        val thrown = failureOf(failed, "chat_1") as ApiError
        assertEquals("Sign in again.", thrown.userMessage)
        assertEquals(1, failed.posts)

        val garbage = CountingTransport { "<html>oops</html>" }
        val malformed = failureOf(garbage, "chat_1") as ApiError
        assertEquals("Chat request: unexpected response.", malformed.userMessage)
        assertEquals(1, garbage.posts)
    }

    /** Opens a Dua AI thread whose first send gets [body] from the "server". */
    private fun showThreadReplying(body: String): Pair<ChatTranscriptStore, CountingTransport> {
        val store = ChatTranscriptStore()
        val transport = CountingTransport { body }
        val source = RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    chatId = AGENT_CHAT_ID,
                    chatTitle = "Dua AI",
                    transcriptStore = store,
                    chatDataSource = source,
                    conversationId = conversationUuid,
                    initialMessage = "hello",
                )
            }
        }
        return store to transport
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `an sse error event marks the message with retry and writes no empty reply`() {
        val (store, transport) =
            showThreadReplying(
                "event: error\ndata: {\"type\":\"error\",\"message\":\"The Dua AI engine could not answer right now. Please try again.\",\"status\":502}\n\n",
            )
        waitForText("Not sent · Tap to retry")
        // Said once, on the message (owner decision 30 Dec 2026): no second line with the reason.
        compose.onNodeWithTag("chat_error_banner").assertDoesNotExist()
        val thread = store.threads.value[AGENT_CHAT_ID].orEmpty()
        assertEquals(listOf(SavedMessage.USER), thread.map { it.who })
        assertEquals(1, transport.posts)
    }

    @Test
    fun `an empty stream marks the message with retry`() {
        val (store, transport) = showThreadReplying("event: done\ndata: {\"type\":\"done\"}\n\n")
        waitForText("Not sent · Tap to retry")
        compose.onNodeWithTag("chat_error_banner").assertDoesNotExist()
        assertEquals(
            listOf(SavedMessage.USER),
            store.threads.value[AGENT_CHAT_ID]
                .orEmpty()
                .map { it.who },
        )
        assertEquals(1, transport.posts)
    }

    /**
     * Server history fetched for a saved conversation must replace the empty
     * seed the screen wrote first. `ensure` used to drop it, so a signed-in
     * user opened a saved chat and saw an empty thread.
     */
    @Test
    fun `fetched history replaces an empty seed but never a live thread`() {
        val store = ChatTranscriptStore()
        val history =
            listOf(
                SavedMessage(who = SavedMessage.USER, text = "pehla sawaal", time = "10:00"),
                SavedMessage(who = SavedMessage.AGENT, text = "pehla jawab", time = "10:01"),
            )

        store.ensure("conv-1", emptyList())
        store.replaceIfEmpty("conv-1", history)
        assertEquals(history, store.threads.value["conv-1"])

        // The user already sent a message while the fetch ran: keep it.
        val live = listOf(SavedMessage(who = SavedMessage.USER, text = "naya", time = "10:05"))
        store.ensure("conv-2", live)
        store.replaceIfEmpty("conv-2", history)
        assertEquals(live, store.threads.value["conv-2"])
    }

    @Test
    fun `missed server messages are added after the thread's last message`() {
        fun user(
            text: String,
            id: String? = null,
        ) = SavedMessage(SavedMessage.USER, text, "10:00", serverId = id)

        fun agent(
            text: String,
            id: String? = null,
        ) = SavedMessage(SavedMessage.AGENT, text, "10:01", serverId = id)
        val server =
            listOf(user("hi", "u1"), agent("hello", "a1"), user("hi", "u2"), agent("hello again, friend", "a2"))

        fun merged(vararg local: SavedMessage): List<Pair<String, String?>> {
            val store = ChatTranscriptStore()
            store.ensure("c", local.toList())
            store.addMissedMessages("c", server)
            return store.threads.value["c"]
                .orEmpty()
                .map { it.text to it.serverId }
        }
        val whole = server.map { it.text to it.serverId }

        // Left before any text came; the repeated "hi" is the second one, not the first.
        assertEquals(whole, merged(user("hi", "u1"), agent("hello", "a1"), user("hi")))
        // Left part-way through the reply: it is completed, not shown twice.
        assertEquals(whole, merged(user("hi", "u1"), agent("hello", "a1"), user("hi"), agent("hello again")))
        // Nothing is missing.
        assertEquals(whole, merged(*server.toTypedArray()))
        // The last message never reached the server: nothing is put after it.
        assertEquals(
            listOf("hi" to "u1", "not sent" to null),
            merged(user("hi", "u1"), user("not sent")),
        )
    }

    /**
     * Stop cancels the reply job. The blocking SSE read loop must notice and
     * end the stream, so no delta after the cancel reaches the thread.
     */
    @Test
    fun `a cancelled stream stops delivering deltas`() {
        val shown = StringBuilder()
        var job: kotlinx.coroutines.Job? = null
        val cancelled = java.util.concurrent.CountDownLatch(1)
        val transport =
            object : HttpTransport {
                override fun execute(
                    method: String,
                    url: String,
                    body: String?,
                    token: String?,
                ): String = error("unused")

                override fun stream(
                    method: String,
                    url: String,
                    body: String?,
                    token: String?,
                    onLine: (String) -> Unit,
                    onDisconnectReady: ((() -> Unit) -> Unit)?,
                ) {
                    onLine("data: {\"type\":\"text\",\"delta\":\"Pehle \"}")
                    // The user taps Stop while the server is still sending.
                    job?.cancel()
                    cancelled.countDown()
                    onLine("data: {\"type\":\"text\",\"delta\":\"baad mein\"}")
                }
            }
        val source =
            RemoteChatDataSource(
                client = JsonHttpClient(transport = transport, label = "Chat request"),
            )

        var thrown: Throwable? = null
        runBlocking {
            val started = kotlinx.coroutines.CompletableDeferred<Unit>()
            job =
                launch(kotlinx.coroutines.Dispatchers.IO) {
                    started.await()
                    thrown =
                        runCatching {
                            source.streamMessage(
                                chatId = "chat_1",
                                text = "hello",
                                skills = emptySet(),
                                onChunk = { _, _, delta -> synchronized(shown) { shown.append(delta) } },
                            )
                        }.exceptionOrNull()
                }
            started.complete(Unit)
            job!!.join()
        }

        assertEquals(0L, cancelled.count)
        assertEquals("Pehle ", synchronized(shown) { shown.toString() })
        assertTrue("expected CancellationException, got $thrown", thrown is CancellationException)
    }

    /**
     * The non-stream Node path must treat a 200 `{"error":...}` as the
     * server's error and a reply with no text as EMPTY_REPLY, the same way the
     * stream path does. It used to return "" — an empty bubble, no Retry.
     */
    @Test
    fun `node sendMessage never turns an error body or missing text into an empty reply`() {
        fun send(reply: String): Throwable? =
            runCatching {
                runBlocking {
                    RemoteChatDataSource(
                        client =
                            JsonHttpClient(
                                transport = HttpTransport { _, _, _, _ -> reply },
                                label = "Chat request",
                            ),
                    ).sendMessage(chatId = "chat_1", text = "hello", skills = emptySet())
                }
            }.exceptionOrNull()

        val error = send("{\"error\":\"Sign in again.\"}")
        assertTrue("expected ApiError, got $error", error is ApiError)
        assertEquals("Sign in again.", (error as ApiError).userMessage)

        val empty = send("{\"ok\":true}")
        assertTrue("expected ChatReplyException, got $empty", empty is ChatReplyException)
        assertEquals(ChatReplyException.Reason.EMPTY_REPLY, (empty as ChatReplyException).reason)

        val ok =
            runBlocking {
                RemoteChatDataSource(
                    client =
                        JsonHttpClient(
                            transport = HttpTransport { _, _, _, _ -> "{\"text\":\"jawab\"}" },
                            label = "Chat request",
                        ),
                ).sendMessage(chatId = "chat_1", text = "hello", skills = emptySet())
            }
        assertEquals("jawab", ok)
    }

    /**
     * A GET that fails with a retryable 503 waits before the next attempt.
     * Cancelling the caller during that wait must end it at once and send no
     * further request; `Thread.sleep` used to finish the wait and fire again.
     */
    @Test
    fun `a cancelled caller sends no retry after the backoff`() {
        val calls =
            java.util.concurrent.atomic
                .AtomicInteger(0)
        val firstFailed = kotlinx.coroutines.CompletableDeferred<Unit>()
        val failing =
            HttpTransport { _, _, _, _ ->
                calls.incrementAndGet()
                firstFailed.complete(Unit)
                throw HttpStatusException(503, null)
            }
        val client =
            JsonHttpClient(
                transport = failing,
                label = "Artifacts request",
                retryPolicy =
                    ai.duagenai.design.core.network
                        .RetryPolicy(maxAttempts = 3, baseDelayMs = 10_000L),
            )

        val started = System.currentTimeMillis()
        runBlocking {
            val job =
                launch(kotlinx.coroutines.Dispatchers.IO) {
                    client.requestOrThrow("GET", "https://api.example/v1/artifacts")
                }
            firstFailed.await()
            job.cancel()
            job.join()
        }

        assertEquals("no retry after cancel", 1, calls.get())
        assertTrue(
            "the 10s backoff must end on cancel",
            System.currentTimeMillis() - started < 5_000,
        )
    }

    /**
     * Node `/api/chat` answers a non-UUID `conversation_id` with 400
     * "Invalid conversation_id." (`UUID` in dua-backend
     * apps/api/src/core/conversations.mjs). A new Home chat (`dua-<uuid>`), a
     * group (`group_<uuid>`) or a made agent must therefore omit the key, and a
     * server conversation UUID must still be sent.
     */
    @Test
    fun `node payload sends conversation_id only as a uuid`() {
        val bodies = mutableListOf<String?>()

        fun sent(
            chatId: String,
            conversationId: String? = null,
        ): String? {
            bodies.clear()
            runBlocking {
                recordingSource(bodies).streamMessage(
                    chatId = chatId,
                    text = "hello",
                    skills = emptySet(),
                    conversationId = conversationId,
                )
            }
            val body = JSONObject(bodies.single()!!)
            return if (body.has("conversation_id")) body.getString("conversation_id") else null
        }

        for (local in listOf("dua-$conversationUuid", "group_$conversationUuid", "made_agent_x", "chat_1")) {
            assertNull("no conversation_id for $local", sent(local))
        }
        assertEquals(conversationUuid, sent(conversationUuid))
        assertEquals(conversationUuid, sent("chat_1", conversationId = conversationUuid))
        assertEquals(conversationUuid, sent("dua-$conversationUuid", conversationId = conversationUuid))
    }

    /**
     * P2/P3: a thread the app made locally is saved on the server under the
     * UUID after its prefix, and only a real conversation id is ever sent.
     */
    @Test
    fun `server conversation id reads the uuid of a local thread`() {
        assertEquals(
            conversationUuid,
            ai.duagenai.design.core.data
                .serverConversationId(conversationUuid),
        )
        assertEquals(
            conversationUuid,
            ai.duagenai.design.core.data
                .serverConversationId("dua-$conversationUuid"),
        )
        assertEquals(
            conversationUuid,
            ai.duagenai.design.core.data
                .serverConversationId("group_$conversationUuid"),
        )
        for (none in listOf("chat_1", AGENT_CHAT_ID, "dua-ai", "made_agent_x", "group_x", "dua-")) {
            assertNull(
                "no server id for $none",
                ai.duagenai.design.core.data
                    .serverConversationId(none),
            )
        }
    }

    /** Only a new Dua thread id (`dua-` plus a full UUID) counts as a Dua AI chat by its id. */
    @Test
    fun `a new Dua chat id is dua plus a full uuid and nothing else`() {
        assertTrue(
            ai.duagenai.design.core.data
                .isNewDuaChatId(
                    ai.duagenai.design.nav
                        .newDuaChatId(),
                ),
        )
        assertTrue(
            ai.duagenai.design.core.data
                .isNewDuaChatId("dua-$conversationUuid"),
        )
        for (other in listOf(
            "dua-ai",
            "chat_agent",
            "dua-helper",
            "dua-",
            conversationUuid,
            "group_$conversationUuid",
            AGENT_CHAT_ID,
        )) {
            assertFalse(
                "not a new Dua chat: $other",
                ai.duagenai.design.core.data
                    .isNewDuaChatId(other),
            )
        }
    }

    /** Creating a group used to send `group_<uuid>` and get 400 "Invalid id.". */
    @Test
    fun `creating a local thread on the server sends only its uuid`() {
        val bodies = mutableListOf<String?>()
        val transport =
            HttpTransport { _, _, body, _ ->
                bodies += body
                "{\"conversation\":{\"id\":\"$conversationUuid\",\"title\":\"Team\"}}"
            }
        val source =
            ai.duagenai.design.core.data.RemoteConversationsDataSource(
                client = JsonHttpClient(transport = transport, label = "Create conversation"),
            )

        val stored =
            runBlocking {
                source.add(
                    ai.duagenai.design.core.model
                        .ConversationItem(id = "group_$conversationUuid", title = "Team"),
                )
            }
        assertEquals(conversationUuid, JSONObject(bodies.single()!!).getString("id"))
        assertEquals(conversationUuid, stored.id)

        bodies.clear()
        runBlocking {
            source.add(
                ai.duagenai.design.core.model
                    .ConversationItem(id = "chat_1", title = "Local"),
            )
        }
        assertFalse("a chat_ id is never sent", JSONObject(bodies.single()!!).has("id"))
    }

    /**
     * P2: a new Home chat (`dua-<uuid>`) of a signed-in user creates its server
     * conversation before the first send, and that send carries the UUID, so
     * the backend saves the messages and the chat survives an app restart.
     */
    @Test
    fun `a new signed in home chat is saved on the server before its first send`() {
        val chatId = "dua-$conversationUuid"
        val created = mutableListOf<String>()
        val conversations =
            object : ai.duagenai.design.core.data.ConversationsDataSource by
            ai.duagenai.design.core.data
                .InMemoryConversationsDataSource() {
                override suspend fun add(
                    item: ai.duagenai.design.core.model.ConversationItem,
                ): ai.duagenai.design.core.model.ConversationItem {
                    created += item.id
                    return item.copy(
                        id =
                            ai.duagenai.design.core.data
                                .serverConversationId(item.id)!!,
                    )
                }
            }
        val bodies = mutableListOf<String?>()
        var saved = 0
        val store = ChatTranscriptStore()
        TokenStore.token = "signed-in"
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    ChatScreen(
                        chatId = chatId,
                        chatTitle = "Plan my week",
                        transcriptStore = store,
                        chatDataSource = recordingSource(bodies),
                        conversationsSource = conversations,
                        onConversationSaved = { saved++ },
                        initialMessage = "hello",
                    )
                }
            }
            compose.waitUntil(timeoutMillis = 10_000) { synchronized(bodies) { bodies.isNotEmpty() } }

            assertEquals(listOf(chatId), created)
            assertEquals(1, saved)
            assertEquals(conversationUuid, JSONObject(bodies.first()!!).getString("conversation_id"))
        } finally {
            TokenStore.token = null
        }
    }

    /**
     * P4: the Dua AI thread of a signed-in user gets a server conversation
     * (agentId `dua-ai`) before its first send, and the engine request
     * carries its UUID, so the engine saves the turn in dua_messages.
     */
    @Test
    fun `a signed in dua ai thread sends its server conversation uuid to the engine`() {
        val added = mutableListOf<ai.duagenai.design.core.model.ConversationItem>()
        val conversations =
            object : ai.duagenai.design.core.data.ConversationsDataSource by
            ai.duagenai.design.core.data
                .InMemoryConversationsDataSource() {
                override suspend fun add(
                    item: ai.duagenai.design.core.model.ConversationItem,
                ): ai.duagenai.design.core.model.ConversationItem {
                    added += item
                    return item
                }
            }
        val bodies = mutableListOf<String?>()
        val store = ChatTranscriptStore()
        TokenStore.token = "signed-in"
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    ChatScreen(
                        chatId = AGENT_CHAT_ID,
                        chatTitle = "Dua AI",
                        transcriptStore = store,
                        chatDataSource = recordingSource(bodies),
                        conversationsSource = conversations,
                        initialMessage = "hello",
                    )
                }
            }
            compose.waitUntil(timeoutMillis = 10_000) { synchronized(bodies) { bodies.isNotEmpty() } }

            val created = added.single()
            assertEquals(ai.duagenai.design.core.data.OFFICIAL_AGENT_ID, created.agentId)
            assertEquals(created.id, JSONObject(bodies.first()!!).getString("conversation_id"))
        } finally {
            TokenStore.token = null
        }
    }

    /** An existing dua-ai conversation is reused, not created again. */
    @Test
    fun `a dua ai thread reuses the owners existing dua ai conversation`() {
        val existing =
            ai.duagenai.design.core.model.ConversationItem(
                id = conversationUuid,
                title = "Dua AI",
                agentId = ai.duagenai.design.core.data.OFFICIAL_AGENT_ID,
            )
        var adds = 0
        val conversations =
            object : ai.duagenai.design.core.data.ConversationsDataSource by
            ai.duagenai.design.core.data
                .InMemoryConversationsDataSource(listOf(existing)) {
                override suspend fun add(
                    item: ai.duagenai.design.core.model.ConversationItem,
                ): ai.duagenai.design.core.model.ConversationItem {
                    adds++
                    return item
                }
            }
        val bodies = mutableListOf<String?>()
        val store = ChatTranscriptStore()
        TokenStore.token = "signed-in"
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    ChatScreen(
                        chatId = AGENT_CHAT_ID,
                        chatTitle = "Dua AI",
                        transcriptStore = store,
                        chatDataSource = recordingSource(bodies),
                        conversationsSource = conversations,
                        initialMessage = "hello",
                    )
                }
            }
            compose.waitUntil(timeoutMillis = 10_000) { synchronized(bodies) { bodies.isNotEmpty() } }

            assertEquals(0, adds)
            assertEquals(conversationUuid, JSONObject(bodies.first()!!).getString("conversation_id"))
        } finally {
            TokenStore.token = null
        }
    }

    /**
     * A saved Dua AI conversation opened from History (a UUID chat id with
     * agentId dua-ai) is answered by the engine with its own UUID, not by
     * the Node chat, and no new conversation is created.
     */
    @Test
    fun `a dua ai conversation opened from history stays on the engine`() {
        var adds = 0
        val conversations =
            object : ai.duagenai.design.core.data.ConversationsDataSource by
            ai.duagenai.design.core.data
                .InMemoryConversationsDataSource() {
                override suspend fun add(
                    item: ai.duagenai.design.core.model.ConversationItem,
                ): ai.duagenai.design.core.model.ConversationItem {
                    adds++
                    return item
                }
            }
        val bodies = mutableListOf<String?>()
        val store = ChatTranscriptStore()
        TokenStore.token = "signed-in"
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    ChatScreen(
                        chatId = conversationUuid,
                        chatTitle = "Dua AI",
                        transcriptStore = store,
                        chatDataSource = recordingSource(bodies),
                        conversationsSource = conversations,
                        isDuaAiConversation = true,
                        initialMessage = "hello",
                    )
                }
            }
            compose.waitUntil(timeoutMillis = 10_000) { synchronized(bodies) { bodies.isNotEmpty() } }

            val sent = JSONObject(bodies.first()!!)
            assertEquals("the engine payload", "agent", sent.getString("mode"))
            assertEquals(conversationUuid, sent.getString("conversation_id"))
            assertEquals(0, adds)
            assertTrue(
                "the reply lands in this thread",
                store.threads.value[conversationUuid]
                    .orEmpty()
                    .isNotEmpty(),
            )
        } finally {
            TokenStore.token = null
        }
    }

    @Test
    fun `streamMessage parses progress and approval SSE events and submitAgentAction posts decision`() {
        var actionUrl: String? = null
        var actionBody: String? = null
        val transport =
            object : HttpTransport {
                override fun execute(
                    method: String,
                    url: String,
                    body: String?,
                    token: String?,
                ): String {
                    actionUrl = url
                    actionBody = body
                    return """{"status":"done","tool":"propose_changes","text":"Created pull request #42."}"""
                }

                override fun stream(
                    method: String,
                    url: String,
                    body: String?,
                    token: String?,
                    onLine: (String) -> Unit,
                    onDisconnectReady: ((() -> Unit) -> Unit)?,
                ) {
                    onLine("""data: {"type":"progress","step":"plan","label":"Planning…","state":"active"}""")
                    onLine("")
                    onLine(
                        """data: {"type":"approval","id":"approval_1234567890","tool":"propose_changes","title":"Create PR","details":["branch: feat/demo"],"expiresIn":900,"diff":"+ hello","diffTruncated":true}""",
                    )
                    onLine("")
                    onLine("""data: {"type":"done"}""")
                    onLine("")
                }
            }
        val source = RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
        val progressEvents = mutableListOf<ChatProgressEvent>()
        val approvals = mutableListOf<PendingAgentApproval>()

        val prevOverride = ApiConfig.overrideEngineBaseUrl
        ApiConfig.overrideEngineBaseUrl = "https://engine.example"
        try {
            val reply =
                runBlocking {
                    source.streamMessage(
                        chatId = AGENT_CHAT_ID,
                        text = "ship it",
                        skills = emptySet(),
                        conversationId = null,
                        onProgress = { progressEvents += it },
                        onApproval = { approvals += it },
                    )
                }
            assertEquals("", reply)
            assertEquals(listOf(ChatProgressEvent("plan", "Planning…", "active")), progressEvents)
            assertEquals(1, approvals.size)
            val approval = approvals.single()
            assertEquals("approval_1234567890", approval.id)
            assertEquals("Create PR", approval.title)
            assertEquals(listOf("branch: feat/demo"), approval.details)
            assertEquals("+ hello", approval.diff)
            assertTrue(approval.diffTruncated)

            val result =
                runBlocking {
                    source.submitAgentAction(approvalId = approval.id, approve = true)
                }
            assertEquals("https://engine.example/api/agent/action", actionUrl)
            val sentAction = JSONObject(actionBody!!)
            assertEquals("approval_1234567890", sentAction.getString("id"))
            assertEquals("approve", sentAction.getString("decision"))
            assertEquals("done", result.status)
            assertEquals("Created pull request #42.", result.text)
        } finally {
            ApiConfig.overrideEngineBaseUrl = prevOverride
        }
    }

    @Test
    fun `chat screen renders live progress label and inline approval card`() {
        val approved = mutableListOf<String>()
        val rejected = mutableListOf<String>()
        val approval =
            PendingAgentApproval(
                id = "act_ui_1234567890",
                tool = "propose_changes",
                title = "Update release notes",
                details = listOf("file: CHANGELOG.md"),
                diff = "+ Added live progress",
                diffTruncated = false,
            )
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = true) {
                    ChatScreen(
                        uiState =
                            ChatUiState(
                                chatId = AGENT_CHAT_ID,
                                chatTitle = "Dua AI",
                                isStreaming = true,
                                progressStatus = "Searching notes…",
                                pendingApprovals = listOf(approval),
                                isOfficialAgent = true,
                            ),
                        draftState = TextFieldState(),
                        snackbarHostState = SnackbarHostState(),
                        onApproveAction = { approved += it },
                        onRejectAction = { rejected += it },
                    )
                }
            }
            // The thread auto-scrolls to its newest row with animateScrollToItem.
            // With the clock paused (TypingBubble animates forever), one frame is
            // not enough for that scroll to settle, so the card can still be moving
            // under the click. Let it settle, then bring each target into view
            // before touching it, the way a person would scroll to it.
            compose.mainClock.advanceTimeBy(SCROLL_SETTLE_MS)
            compose.onNodeWithText("Searching notes…").assertIsDisplayed()
            compose.onNodeWithTag("chat_approval_card_act_ui_1234567890").assertIsDisplayed()
            compose.onNodeWithText("Update release notes").assertIsDisplayed()
            compose.onNodeWithTag("chat_approval_diff_toggle_act_ui_1234567890").performScrollTo().performClick()
            compose.mainClock.advanceTimeBy(SCROLL_SETTLE_MS)
            compose.onNodeWithTag("chat_approval_diff_act_ui_1234567890").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("chat_approval_approve_act_ui_1234567890").performScrollTo().performClick()
            compose.mainClock.advanceTimeByFrame()
            compose.onNodeWithTag("chat_approval_reject_act_ui_1234567890").performScrollTo().performClick()
            compose.mainClock.advanceTimeByFrame()
            assertEquals(listOf("act_ui_1234567890"), approved)
            assertEquals(listOf("act_ui_1234567890"), rejected)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `a2ui store removes one chat and clears all chats`() {
        A2uiSurfaceStore.clear()
        try {
            val one = A2uiSurfaceModel("s1", "One", null, emptyList())
            val two = A2uiSurfaceModel("s2", "Two", null, emptyList())
            A2uiSurfaceStore.put("chat-a", one)
            A2uiSurfaceStore.put("chat-b", two)

            A2uiSurfaceStore.remove("chat-a")
            A2uiSurfaceStore.remove("chat-missing")
            assertEquals(mapOf("chat-b" to listOf(two)), A2uiSurfaceStore.all.value)

            A2uiSurfaceStore.clear()
            assertTrue(A2uiSurfaceStore.all.value.isEmpty())
        } finally {
            A2uiSurfaceStore.clear()
        }
    }

    @Test
    fun `a2ui store keeps the twenty most recently updated chats`() {
        A2uiSurfaceStore.clear()
        try {
            val surface = A2uiSurfaceModel("s1", "One", null, emptyList())
            for (i in 0 until 20) A2uiSurfaceStore.put("chat-$i", surface)
            assertEquals(20, A2uiSurfaceStore.all.value.size)

            // Updating the oldest chat makes it the newest, so the next new chat evicts chat-1.
            A2uiSurfaceStore.put("chat-0", surface.copy(surfaceId = "s2"))
            assertEquals(
                "chat-0",
                A2uiSurfaceStore.all.value.keys
                    .last(),
            )

            A2uiSurfaceStore.put("chat-20", surface)
            val kept = A2uiSurfaceStore.all.value
            assertEquals(20, kept.size)
            assertTrue("chat-1" !in kept)
            assertEquals(listOf("s1", "s2"), kept.getValue("chat-0").map { it.surfaceId })
            assertEquals("chat-20", kept.keys.last())
        } finally {
            A2uiSurfaceStore.clear()
        }
    }

    @Test
    fun `a2ui surface parses beside text and team events`() {
        val surfaces = mutableListOf<A2uiSurfaceModel>()
        val progress = mutableListOf<ChatProgressEvent>()
        val text = StringBuilder()
        val parser =
            ChatStreamParser(
                onText = { _, _, delta -> text.append(delta) },
                onProgress = { progress += it },
                onA2uiSurface = { surfaces += it },
            )
        parser
            .accept(
                """data: {"type":"team_plan","route":"team","plan":[{"agentId":"agent-a","agentName":"Researcher","task":"Compare"}]}""",
            )
        parser
            .accept(
                """data: {"type":"a2ui_surface","surfaceId":"s1","title":"Trip","subtitle":"Pick and confirm","items":[{"type":"toggle","id":"t1","label":"Notify me","subtitle":"Every morning","checked":true},{"type":"checklist_item","id":"c1","label":"Book train"},{"type":"action_button","id":"b1","label":"Confirm","actionName":"confirm_trip","payload":{"trip":"goa"}},{"type":"video","id":"v1","label":"Unknown"}]}""",
            )
        parser.accept("""data: {"type":"team_step","agentId":"agent-a","agentName":"Researcher","status":"done"}""")
        parser.accept("""data: {"type":"text","delta":"Hello"}""")

        assertEquals("Hello", text.toString())
        assertEquals(listOf("active", "done"), progress.map { it.state })
        assertEquals(1, surfaces.size)
        val surface = surfaces.single()
        assertEquals("s1", surface.surfaceId)
        assertEquals("Trip", surface.title)
        assertEquals("Pick and confirm", surface.subtitle)
        assertEquals(
            listOf(
                A2uiSurfaceItem.Toggle("t1", "Notify me", "Every morning", true),
                A2uiSurfaceItem.ChecklistItem("c1", "Book train", false),
                A2uiSurfaceItem.ActionButton("b1", "Confirm", "confirm_trip", """{"trip":"goa"}"""),
            ),
            surface.items,
        )
        assertEquals("Hello", parser.finish())
    }

    @Test
    fun `broken and unknown a2ui components are ignored and items are capped`() {
        val surfaces = mutableListOf<A2uiSurfaceModel>()
        val parser = ChatStreamParser(onA2uiSurface = { surfaces += it })
        parser.accept("data: {not json")
        parser.accept("""data: {"type":"a2ui_surface","title":"No id","items":[]}""")
        parser
            .accept(
                """data: {"type":"a2ui_surface","surfaceId":"s2","title":"Mixed","items":["x",{"type":"checklist_item","label":"No id"},{"type":"action_button","id":"b","label":"No action"},{"type":"checklist_item","id":"c1","label":"Kept"}]}""",
            )
        parser
            .accept(
                """data: {"type":"a2ui_surface","surfaceId":"s3","items":[{"type":"toggle","id":"t","label":"No title"}]}""",
            )
        parser
            .accept(
                """data: {"type":"a2ui_surface","surfaceId":"s4","title":"Many","items":[{"type":"checklist_item","id":"i0","label":"Item 0"},{"type":"checklist_item","id":"i1","label":"Item 1"},{"type":"checklist_item","id":"i2","label":"Item 2"},{"type":"checklist_item","id":"i3","label":"Item 3"},{"type":"checklist_item","id":"i4","label":"Item 4"},{"type":"checklist_item","id":"i5","label":"Item 5"},{"type":"checklist_item","id":"i6","label":"Item 6"},{"type":"checklist_item","id":"i7","label":"Item 7"},{"type":"checklist_item","id":"i8","label":"Item 8"},{"type":"checklist_item","id":"i9","label":"Item 9"},{"type":"checklist_item","id":"i10","label":"Item 10"},{"type":"checklist_item","id":"i11","label":"Item 11"},{"type":"checklist_item","id":"i12","label":"Item 12"},{"type":"checklist_item","id":"i13","label":"Item 13"},{"type":"checklist_item","id":"i14","label":"Item 14"},{"type":"checklist_item","id":"i15","label":"Item 15"},{"type":"checklist_item","id":"i16","label":"Item 16"},{"type":"checklist_item","id":"i17","label":"Item 17"},{"type":"checklist_item","id":"i18","label":"Item 18"},{"type":"checklist_item","id":"i19","label":"Item 19"}]}""",
            )

        assertEquals(2, surfaces.size)
        assertEquals(listOf("c1"), surfaces[0].items.map { it.id })
        assertEquals(A2UI_ITEMS_MAX, surfaces[1].items.size)
        assertEquals("", parser.finish())
    }

    @Test
    fun `team plan creates active steps and truncates task labels`() {
        val progress = mutableListOf<ChatProgressEvent>()
        val parser = ChatStreamParser(onProgress = { progress += it })
        val task = "x".repeat(121)
        parser.accept(
            """data: {"type":"team_plan","route":"team","plan":[{"agentId":"agent-a","agentName":"Researcher","task":"$task"},{"agentName":"Broken","task":"ignored"}]}""",
        )

        assertEquals(
            listOf(ChatProgressEvent("team:agent-a", "Researcher: ${task.take(120)}", "active")),
            progress,
        )
    }

    @Test
    fun `team step emits a terminal update for its planned step`() {
        val progress = mutableListOf<ChatProgressEvent>()
        val parser = ChatStreamParser(onProgress = { progress += it })
        parser.accept(
            """data: {"type":"team_plan","route":"single","plan":[{"agentId":"agent-a","agentName":"Researcher","task":"Compare launch windows"},{"agentId":"agent-b","agentName":"Writer","task":"Draft a summary"},{"agentId":"agent-c","agentName":"Reviewer","task":"Check the summary"}]}""",
        )
        parser.accept(
            """data: {"type":"team_step","agentId":"agent-a","agentName":"Researcher","status":"done"}""",
        )
        parser.accept(
            """data: {"type":"team_step","agentId":"agent-b","agentName":"Writer","status":"failed"}""",
        )
        parser.accept(
            """data: {"type":"team_step","agentId":"agent-c","agentName":"Reviewer","status":"skipped"}""",
        )

        assertEquals(listOf("team:agent-a", "team:agent-b", "team:agent-c"), progress.take(3).map { it.step })
        assertEquals(listOf("active", "active", "active"), progress.take(3).map { it.state })
        assertEquals(listOf("team:agent-a", "team:agent-b", "team:agent-c"), progress.drop(3).map { it.step })
        assertEquals(listOf("done", "failed", "skipped"), progress.drop(3).map { it.state })
        assertEquals("Researcher: Compare launch windows", progress[3].label)
    }

    @Test
    fun `broken team payloads are ignored`() {
        val progress = mutableListOf<ChatProgressEvent>()
        val parser = ChatStreamParser(onProgress = { progress += it })
        parser
            .accept(
                """data: {"type":"team_plan","route":"unknown","plan":[{"agentId":"agent-a","agentName":"Researcher","task":"ignored"}]}""",
            )
        parser
            .accept(
                """data: {"type":"team_plan","route":"team","plan":[{"agentId":"agent-a","agentName":" ","task":"ignored"}]}""",
            )
        parser.accept("""data: {"type":"team_step","agentId":"unknown","agentName":"Researcher","status":"failed"}""")
        parser.accept("""data: {"type":"team_step","agentId":"agent-a","agentName":"Researcher","status":"unknown"}""")

        assertTrue(progress.isEmpty())
    }

    @Test
    fun `ordinary stream events keep their existing callbacks`() {
        val answer = StringBuilder()
        val completed = mutableListOf<Pair<String?, String?>>()
        val progress = mutableListOf<ChatProgressEvent>()
        val parser =
            ChatStreamParser(
                onText = { _, _, delta -> answer.append(delta) },
                onAgentDone = { agentId, agentName -> completed += agentId to agentName },
                onProgress = { progress += it },
            )
        parser.accept("""data: {"type":"progress","step":"plan","label":"Planning…","state":"active"}""")
        parser.accept("""data: {"type":"text","delta":"Answer","agentId":"agent-a","agentName":"Researcher"}""")
        parser.accept("""data: {"type":"agent_done","agentId":"agent-a","agentName":"Researcher"}""")
        parser.accept("""data: {"type":"done","agentId":"agent-a","agentName":"Researcher"}""")

        assertEquals("Answer", answer.toString())
        assertEquals(listOf("agent-a" to "Researcher", "agent-a" to "Researcher"), completed)
        assertEquals(listOf(ChatProgressEvent("plan", "Planning…", "active")), progress)
    }

    @Test
    fun `the stream parser hands thinking events to onThinking and keeps them out of the answer`() {
        val thoughts = mutableListOf<Triple<String?, String?, String>>()
        val answer = StringBuilder()
        val parser =
            ChatStreamParser(
                onText = { _, _, delta -> answer.append(delta) },
                onThinking = { agentId, agentName, delta -> thoughts += Triple(agentId, agentName, delta) },
            )
        listOf(
            "event: thinking",
            """data: {"type":"thinking","delta":"Pehle plan banata hoon."}""",
            "",
            "event: thinking",
            """data: {"type":"thinking","delta":""}""",
            "",
            "event: text",
            """data: {"type":"text","delta":"Jawab"}""",
            "",
            "event: thinking",
            """data: {"type":"thinking","delta":"step","agentId":"a1","agentName":"Helper"}""",
            "",
        ).forEach(parser::accept)
        assertEquals("Jawab", answer.toString())
        assertEquals(
            listOf(Triple(null, null, "Pehle plan banata hoon."), Triple("a1", "Helper", "step")),
            thoughts,
        )
    }

    @Test
    fun `the store keeps thoughts on Dua AI's own reply only`() {
        val store = ChatTranscriptStore()
        store.appendOrUpdateStreaming("t1", null, null, "Hi", "10:00", thinking = "plan")
        store.appendOrUpdateStreaming("t1", null, null, " there", "10:00", thinking = "ignored")
        store.appendThinking("t1", " more")
        assertEquals(
            "Hi there",
            store.threads.value["t1"]!!
                .last()
                .text,
        )
        assertEquals(
            "plan more",
            store.threads.value["t1"]!!
                .last()
                .thinking,
        )

        store.appendOrUpdateStreaming("t1", "a1", "Helper", "Yo", "10:01")
        store.appendThinking("t1", "not mine")
        assertEquals(
            "",
            store.threads.value["t1"]!!
                .last()
                .thinking,
        )

        // Thoughts live only in memory: the Parcel round trip drops them.
        val parcel = android.os.Parcel.obtain()
        try {
            val withThoughts = SavedMessage(SavedMessage.AGENT, "A", "10:00", thinking = "plan")
            withThoughts.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            assertEquals(withThoughts.copy(thinking = ""), SavedMessage.CREATOR.createFromParcel(parcel))
        } finally {
            parcel.recycle()
        }
    }

    @Test
    fun `what Dua AI saved shows as canvas cards that open on tap`() {
        val opened = mutableListOf<SpaceSavedEvent>()
        val page =
            SpaceSavedEvent(SpaceSavedEvent.Target.Artifact, id = "art_1", title = "Launch plan", kind = "document")
        val fact = SpaceSavedEvent(SpaceSavedEvent.Target.Memory, id = "mem_1")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = AGENT_CHAT_ID,
                            chatTitle = "Dua AI",
                            messages =
                                listOf(
                                    SavedMessage(SavedMessage.USER, "Write a launch plan", "10:00"),
                                    SavedMessage(SavedMessage.AGENT, "Done, it is in Space.", "10:00"),
                                ),
                            isOfficialAgent = true,
                            spaceSaves = listOf(page, fact),
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    onOpenSpaceSave = { opened += it },
                )
            }
        }
        compose.onNodeWithText("Launch plan").assertIsDisplayed()
        compose.onNodeWithText("Saved to Canvases").assertIsDisplayed()
        // A memory with no title falls back to "Memory".
        compose.onNodeWithText("Saved to Memory").assertIsDisplayed()
        compose.onNodeWithContentDescription("Open Launch plan").performClick()
        compose.onNodeWithContentDescription("Open Memory").performClick()
        compose.waitForIdle()
        assertEquals(listOf(page, fact), opened)
    }

    @Test
    fun `a Dua AI reply shows its thought card closed and a tap opens it`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = AGENT_CHAT_ID,
                            chatTitle = "Dua AI",
                            messages =
                                listOf(
                                    SavedMessage(SavedMessage.USER, "Plan my trip", "10:00"),
                                    SavedMessage(
                                        SavedMessage.AGENT,
                                        "Here is the plan.",
                                        "10:00",
                                        thinking = "Checking the dates first.",
                                    ),
                                ),
                            isOfficialAgent = true,
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.onNodeWithText("Thought process").assertIsDisplayed()
        compose.onNodeWithText("Checking the dates first.").assertDoesNotExist()
        compose.onNodeWithContentDescription("Expand thoughts").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Checking the dates first.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Collapse thoughts").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Checking the dates first.").assertDoesNotExist()
    }

    @Test
    fun `live thoughts show open above the typing bubble`() {
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = true) {
                    ChatScreen(
                        uiState =
                            ChatUiState(
                                chatId = AGENT_CHAT_ID,
                                chatTitle = "Dua AI",
                                messages = listOf(SavedMessage(SavedMessage.USER, "Plan my trip", "10:00")),
                                isStreaming = true,
                                liveThinking = "Comparing two routes.",
                                isOfficialAgent = true,
                            ),
                        draftState = TextFieldState(),
                        snackbarHostState = SnackbarHostState(),
                    )
                }
            }
            compose.mainClock.advanceTimeBy(SCROLL_SETTLE_MS)
            compose.onNodeWithTag("chat_thought_card").assertIsDisplayed()
            compose.onNodeWithText("Comparing two routes.").assertIsDisplayed()
            compose.onNodeWithContentDescription("Collapse thoughts").assertIsDisplayed()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `the thread follows a reply that grows while it streams`() {
        val state =
            androidx.compose.runtime.mutableStateOf(
                ChatUiState(
                    chatId = AGENT_CHAT_ID,
                    chatTitle = "Dua AI",
                    messages =
                        listOf(
                            SavedMessage(SavedMessage.USER, "Plan my trip", "10:00"),
                            SavedMessage(SavedMessage.AGENT, "Start.", "10:00"),
                        ),
                    isOfficialAgent = true,
                ),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                ChatScreen(
                    uiState = state.value,
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
        val long = (1..120).joinToString("\n") { "Line $it of the plan." }
        state.value =
            state.value.copy(
                messages = state.value.messages.dropLast(1) + SavedMessage(SavedMessage.AGENT, long, "10:00"),
            )
        compose.waitForIdle()
        val range =
            compose
                .onAllNodes(
                    androidx.compose.ui.test
                        .hasScrollToIndexAction(),
                )[0]
                .fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("the list never scrolled", range.value() > 0f)
        assertEquals(range.maxValue(), range.value(), 0.5f)
    }

    /** Contract: Dua-Backend `API_CONTRACT.md`, "Auto agent". */
    @Test
    fun `agentAuto goes only on an engine body that asks and agent_selected comes before the text`() {
        val bodies = mutableListOf<String?>()
        val transport =
            HttpTransport { _, _, body, _ ->
                bodies += body
                "data: {\"type\":\"agent_selected\",\"agentId\":\"writer\"," +
                    "\"agentName\":\"Writer\",\"reason\":\"\"}\n\n" +
                    "data: {\"type\":\"text\",\"delta\":\"ok\"}\n\n"
            }
        val source = RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
        val order = mutableListOf<String>()

        fun send(
            chatId: String,
            previous: String?,
            asks: Boolean,
        ) = runBlocking {
            val turn = AutoAgentTurn(previous) { id, name -> order += "$id/$name" }
            withContext(if (asks) turn else kotlin.coroutines.EmptyCoroutineContext) {
                source.streamMessage(
                    chatId = chatId,
                    text = "hi",
                    skills = emptySet(),
                    history = emptyList(),
                    conversationId = null,
                    onChunk = { _, _, delta -> order += delta },
                )
            }
        }
        send(AGENT_CHAT_ID, previous = "writer", asks = true)
        assertEquals(listOf("writer/Writer", "ok"), order)
        send(AGENT_CHAT_ID, previous = null, asks = true)
        send(AGENT_CHAT_ID, previous = null, asks = false)
        send("chat_1", previous = "writer", asks = true)

        val sent = bodies.map { JSONObject(it!!) }
        assertEquals(listOf(true, true, false, false), sent.map { it.optBoolean("agentAuto") })
        assertEquals("writer", sent[0].getString("previousAgentId"))
        for (i in 1..3) assertFalse(sent[i].has("previousAgentId"))
        for (i in 2..3) assertFalse(sent[i].has("agentAuto"))
    }

    /** Contract: Dua-Backend `API_CONTRACT.md`, "Stopping a reply". */
    @Test
    fun `runId goes with a real conversation only and stopReply posts the same id`() {
        val calls = mutableListOf<Triple<String, String, String?>>()
        val transport =
            HttpTransport { method, url, body, _ ->
                calls += Triple(method, url, body)
                if (url.endsWith("/stop")) "{\"stopped\":true}" else "data: {\"type\":\"text\",\"delta\":\"ok\"}\n\n"
            }
        val client = JsonHttpClient(transport = transport, label = "Chat request")
        val source = RemoteChatDataSource(client = client)
        val conversation = "0f8fad5b-d9cb-469f-a165-70867728950e"
        val run = ReplyRun("7c9e6679-7425-40de-944b-e07fc1f90ae7")
        runBlocking {
            for ((chatId, conversationId) in listOf(
                AGENT_CHAT_ID to conversation,
                "chat_1" to conversation,
                AGENT_CHAT_ID to null,
            )) {
                withContext(run) {
                    source.streamMessage(
                        chatId = chatId,
                        text = "hi",
                        skills = emptySet(),
                        history = emptyList(),
                        conversationId = conversationId,
                    )
                }
            }
            RemoteConversationsDataSource(client).stopReply(conversation, run.id)
        }

        val bodies = calls.map { JSONObject(it.third!!) }
        assertEquals(listOf(run.id, run.id, "", run.id), bodies.map { it.optString("runId") })
        assertEquals("POST", calls.last().first)
        assertTrue(calls.last().second.endsWith("/api/conversations/$conversation/stop"))
        assertEquals(1, bodies.last().length())
    }

    @Test
    fun `replyLanguage goes only on a Dua AI engine body and only when listed`() {
        val bodies = mutableListOf<String?>()
        val transport =
            HttpTransport { _, _, body, _ ->
                bodies += body
                "event: text\ndata: {\"type\":\"text\",\"delta\":\"ok\"}\n\n"
            }
        val source = RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
        runBlocking {
            for ((chatId, language, viaApi) in listOf(
                Triple(AGENT_CHAT_ID, "Hindi", false),
                Triple(AGENT_CHAT_ID, "Klingon", false),
                Triple(AGENT_CHAT_ID, null, false),
                Triple(AGENT_CHAT_ID, "Hindi", true),
                Triple("chat_1", "Hindi", false),
            )) {
                source.streamMessage(
                    chatId = chatId,
                    text = "hi",
                    skills = emptySet(),
                    history = emptyList(),
                    conversationId = null,
                    viaApi = viaApi,
                    replyLanguage = language,
                )
            }
        }
        assertEquals("Hindi", JSONObject(bodies[0]!!).getString("replyLanguage"))
        for (i in 1..4) assertFalse(JSONObject(bodies[i]!!).has("replyLanguage"))
    }

    @Test
    fun `connector names are read from the list and blanks are skipped`() {
        val raw =
            """{"connectors":[{"name":"docs","kind":"research"},{"name":"  "},""" +
                """{"kind":"x"},{"name":" crm ","write":true}]}"""
        assertEquals(listOf("docs", "crm"), parseConnectorNames(raw))
        assertEquals(emptyList<String>(), parseConnectorNames("not json"))
        assertEquals(emptyList<String>(), parseConnectorNames("{}"))
    }

    @Test
    fun `thought card expanded state stays with its message when earlier messages prepend`() {
        val firstAgent = SavedMessage(SavedMessage.AGENT, "First answer", "10:00", thinking = "First thought.")
        val secondAgent = SavedMessage(SavedMessage.AGENT, "Second answer", "10:01", thinking = "Second thought.")
        val state =
            androidx.compose.runtime.mutableStateOf(
                ChatUiState(
                    chatId = AGENT_CHAT_ID,
                    chatTitle = "Dua AI",
                    messages = listOf(firstAgent),
                    isOfficialAgent = true,
                ),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                ChatScreen(
                    uiState = state.value,
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.onNodeWithContentDescription("Expand thoughts").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("First thought.").assertIsDisplayed()

        // Insert a newer/different message before firstAgent: keying on localId must keep firstAgent expanded.
        state.value = state.value.copy(messages = listOf(secondAgent, firstAgent))
        compose.waitForIdle()
        compose.onNodeWithText("First thought.").assertIsDisplayed()
        compose.onNodeWithText("Second thought.").assertDoesNotExist()
    }

    @Test
    fun `scrolled-up reader stays put when a new message arrives`() {
        val initial =
            (1..30).map { i ->
                SavedMessage(
                    who = if (i % 2 == 1) SavedMessage.USER else SavedMessage.AGENT,
                    text = "Turn $i: " + "details ".repeat(12),
                    time = "10:00",
                )
            }
        val state =
            androidx.compose.runtime.mutableStateOf(
                ChatUiState(
                    chatId = AGENT_CHAT_ID,
                    chatTitle = "Dua AI",
                    messages = initial,
                    isOfficialAgent = true,
                ),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                ChatScreen(
                    uiState = state.value,
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeDown() }
        compose.waitForIdle()
        val beforeRange =
            compose
                .onNode(hasScrollToIndexAction())
                .fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("expected reader to be scrolled away from bottom", beforeRange.value() < beforeRange.maxValue() - 1f)

        state.value =
            state.value.copy(
                messages = state.value.messages + SavedMessage(SavedMessage.AGENT, "New incoming turn", "10:01"),
            )
        compose.waitForIdle()
        val afterRange =
            compose
                .onNode(hasScrollToIndexAction())
                .fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("scrolled-up reader should not be yanked to bottom", afterRange.value() < afterRange.maxValue() - 1f)
    }

    @Test
    fun `appendOrUpdateStreaming evaluates timeProvider only when creating a new agent message`() {
        val store = ChatTranscriptStore()
        var timeCalls = 0
        val provider = {
            timeCalls++
            "10:0$timeCalls AM"
        }

        repeat(500) { idx ->
            store.appendOrUpdateStreaming(
                chatId = "t_lazy_time",
                agentId = null,
                agentName = null,
                delta = "c$idx ",
                timeProvider = provider,
            )
        }
        assertEquals("timeProvider must run once for the initial bubble, not per chunk", 1, timeCalls)

        repeat(50) { idx ->
            store.appendOrUpdateStreaming(
                chatId = "t_lazy_time",
                agentId = "agent_2",
                agentName = "Helper",
                delta = "h$idx ",
                timeProvider = provider,
            )
        }
        assertEquals("timeProvider must run once more when a second agent bubble starts", 2, timeCalls)

        val messages = store.threads.value["t_lazy_time"]!!
        assertEquals(2, messages.size)
        assertEquals("10:01 AM", messages[0].time)
        assertEquals((0 until 500).joinToString("") { "c$it " }, messages[0].text)
        assertEquals("10:02 AM", messages[1].time)
        assertEquals((0 until 50).joinToString("") { "h$it " }, messages[1].text)
    }

    @Test
    fun `nowLabel returns a valid clock label across repeated calls`() {
        val pattern = Regex("""^\d{1,2}:\d{2} [AP]M$""")
        repeat(20) {
            val label =
                ai.duagenai.design.core.common
                    .nowLabel()
            assertTrue("unexpected clock label: $label", pattern.matches(label))
        }
    }

    /**
     * dua-api's daily token limit (`CHAT_TOKEN_LIMIT_MESSAGE` in `chat-token-limit.mjs`): the sentence has a
     * blank line in it, and a resend cannot work before tomorrow. Checked as an SSE event and as a plain 429.
     */
    @Test
    fun `the daily token limit keeps the server message and is not retryable`() {
        val json =
            JSONObject()
                .put("type", "error")
                .put("error", "Aaj ka chat limit poora ho gaya hai.\n\nPlease try again tomorrow.")
                .put("message", "Aaj ka chat limit poora ho gaya hai.\n\nPlease try again tomorrow.")
                .put("status", 429)
                .put("code", "token_limit")
                .put("retryable", false)
        val transports =
            listOf(
                HttpTransport { _, _, _, _ -> "event: error\ndata: $json\n\n" },
                HttpTransport { _, _, _, _ -> throw HttpStatusException(429, json.toString()) },
            )
        for (chatId in listOf(AGENT_CHAT_ID, "chat_1")) {
            for (transport in transports) {
                val error =
                    runCatching {
                        runBlocking {
                            RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
                                .streamMessage(chatId = chatId, text = "hello", skills = emptySet())
                        }
                    }.exceptionOrNull() as ApiError

                assertEquals("Aaj ka chat limit poora ho gaya hai. Please try again tomorrow.", error.userMessage)
                assertEquals("token_limit", error.code)
                assertFalse(error.retryable)
            }
        }
    }

    @Test
    fun `an ordinary 429 stays retryable`() {
        val error =
            streamErrorOf(
                JSONObject().put("message", "Gemini is busy.").put("status", 429).put("code", "rate_limited"),
            )
        assertEquals("Gemini is busy.", error.userMessage)
        assertTrue(error.retryable)
    }

    /** Contract: Dua-Backend `API_CONTRACT.md`, "Who answered". */
    @Test
    fun `answered_by becomes the reply label and an unknown one stays silent`() {
        val seen = mutableListOf<Pair<String?, AnsweredBy>>()
        val parser = ChatStreamParser(onAnsweredBy = { agentId, answeredBy -> seen += agentId to answeredBy })
        listOf(
            "{\"type\":\"answered_by\",\"kind\":\"normal\"}",
            "{\"type\":\"answered_by\",\"kind\":\"agent\",\"agentId\":\"writer\",\"agentName\":\"Writer\"}",
            "{\"type\":\"answered_by\",\"kind\":\"sub_agents\",\"agents\":[\"Research\",\" Code \",\"\",7]}",
            "{\"type\":\"answered_by\",\"kind\":\"sub_agents\",\"agents\":[]}",
            "{\"type\":\"answered_by\",\"kind\":\"sub_agents\"}",
            "{\"type\":\"answered_by\",\"kind\":\"robot\"}",
            "{\"type\":\"answered_by\"}",
        ).forEach { parser.accept("data: $it") }
        assertEquals(
            listOf(
                null to AnsweredBy.Normal,
                "writer" to AnsweredBy.Agent,
                null to AnsweredBy.SubAgents(listOf("Research", "Code")),
            ),
            seen,
        )
    }

    @Test
    fun `only the Dua AI engine body asks for answered_by and its event reaches the sink`() {
        val bodies = mutableListOf<String?>()
        val transport =
            HttpTransport { _, _, body, _ ->
                bodies += body
                "data: {\"type\":\"text\",\"delta\":\"ok\"}\n\ndata: {\"type\":\"answered_by\",\"kind\":\"agent\"}\n\n"
            }
        val source = RemoteChatDataSource(client = JsonHttpClient(transport = transport, label = "Chat request"))
        val seen = mutableListOf<AnsweredBy>()
        for (chatId in listOf(AGENT_CHAT_ID, "chat_1")) {
            runBlocking {
                withContext(AnsweredBySink { _, answeredBy -> seen += answeredBy }) {
                    source.streamMessage(chatId = chatId, text = "hi", skills = emptySet())
                }
            }
        }
        assertEquals(listOf(AnsweredBy.Agent, AnsweredBy.Agent), seen)
        // An older dua-api answers 400 to an unknown field on /api/chat, so a normal chat never sends one.
        assertEquals(listOf(true, false), bodies.map { JSONObject(it!!).has("answeredBy") })
    }

    @Test
    fun `setAnsweredBy marks this turn's reply of that agent and survives the server id backfill`() {
        val store = ChatTranscriptStore()
        store.append("t", SavedMessage(SavedMessage.AGENT, "Old", "10:00"))
        store.append("t", SavedMessage(SavedMessage.USER, "Next", "10:01"))
        store.setAnsweredBy("t", null, AnsweredBy.Normal)
        assertTrue("an older reply is never relabelled", store.threads.value["t"]!!.all { it.answeredBy == null })

        store.appendOrUpdateStreaming("t", "writer", "Writer", "Draft", "10:01")
        store.appendOrUpdateStreaming("t", "coder", "Coder", "Code", "10:01")
        store.setAnsweredBy("t", "writer", AnsweredBy.Agent)
        store.mergeServerMessageIds(
            "t",
            listOf(SavedMessage(SavedMessage.AGENT, "Draft", "10:01", agentId = "writer", serverId = "s-1")),
        )
        val rows = store.threads.value["t"]!!
        assertEquals(listOf(null, null, AnsweredBy.Agent, null), rows.map { it.answeredBy })
        assertEquals("s-1", rows[2].serverId)
    }

    @Test
    fun `sendMessage streamMessage and submitAgentAction refresh once on 401 and succeed on retry`() =
        runBlocking {
            // sendMessage
            val sendTokens = mutableListOf<String?>()
            val sendRefreshes = mutableListOf<String?>()
            val sendSource =
                RemoteChatDataSource(
                    client =
                        JsonHttpClient(
                            transport =
                                HttpTransport { _, _, _, token ->
                                    sendTokens += token
                                    if (token ==
                                        "expired"
                                    ) {
                                        throw HttpStatusException(401, """{"error":"Sign in again."}""")
                                    }
                                    """{"text":"Recovered reply"}"""
                                },
                            label = "Chat request",
                            tokenProvider =
                                ai.duagenai.design.core.network
                                    .TokenProvider { "expired" },
                            sessionRefresher =
                                ai.duagenai.design.core.network.SessionRefresher { failed ->
                                    sendRefreshes += failed
                                    "fresh"
                                },
                            isOnline = { true },
                        ),
                )
            assertEquals("Recovered reply", sendSource.sendMessage("chat_1", "hello", emptySet()))
            assertEquals(listOf<String?>("expired", "fresh"), sendTokens)
            assertEquals(listOf<String?>("expired"), sendRefreshes)

            // streamMessage
            val streamTokens = mutableListOf<String?>()
            val streamRefreshes = mutableListOf<String?>()
            val streamTransport =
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
                        streamTokens += token
                        if (token == "expired") throw HttpStatusException(401, """{"error":"Sign in again."}""")
                        onLine("event: text")
                        onLine("""data: {"type":"text","delta":"Streamed reply"}""")
                        onLine("")
                    }
                }
            val streamSource =
                RemoteChatDataSource(
                    client =
                        JsonHttpClient(
                            transport = streamTransport,
                            label = "Chat request",
                            tokenProvider =
                                ai.duagenai.design.core.network
                                    .TokenProvider { "expired" },
                            sessionRefresher =
                                ai.duagenai.design.core.network.SessionRefresher { failed ->
                                    streamRefreshes += failed
                                    "fresh"
                                },
                            isOnline = { true },
                        ),
                )
            assertEquals("Streamed reply", streamSource.streamMessage("chat_1", "hello", emptySet()))
            assertEquals(listOf<String?>("expired", "fresh"), streamTokens)
            assertEquals(listOf<String?>("expired"), streamRefreshes)

            // submitAgentAction
            val actionTokens = mutableListOf<String?>()
            val actionRefreshes = mutableListOf<String?>()
            val actionSource =
                RemoteChatDataSource(
                    client =
                        JsonHttpClient(
                            transport =
                                HttpTransport { _, _, _, token ->
                                    actionTokens += token
                                    if (token ==
                                        "expired"
                                    ) {
                                        throw HttpStatusException(401, """{"error":"Sign in again."}""")
                                    }
                                    """{"status":"done","text":"Action completed","tool":"send_email"}"""
                                },
                            label = "Chat request",
                            tokenProvider =
                                ai.duagenai.design.core.network
                                    .TokenProvider { "expired" },
                            sessionRefresher =
                                ai.duagenai.design.core.network.SessionRefresher { failed ->
                                    actionRefreshes += failed
                                    "fresh"
                                },
                            isOnline = { true },
                        ),
                )
            val result = actionSource.submitAgentAction("approval_1", approve = true)
            assertEquals(AgentActionResult(status = "done", text = "Action completed", tool = "send_email"), result)
            assertEquals(listOf<String?>("expired", "fresh"), actionTokens)
            assertEquals(listOf<String?>("expired"), actionRefreshes)
        }

    @Test
    fun `offline chat requests fast-fail without calling the transport`() =
        runBlocking {
            var transportCalls = 0
            val transport =
                object : HttpTransport {
                    override fun execute(
                        method: String,
                        url: String,
                        body: String?,
                        token: String?,
                    ): String {
                        transportCalls++
                        return """{"text":"unexpected"}"""
                    }

                    override fun stream(
                        method: String,
                        url: String,
                        body: String?,
                        token: String?,
                        onLine: (String) -> Unit,
                        onDisconnectReady: ((() -> Unit) -> Unit)?,
                    ) {
                        transportCalls++
                        onLine("""data: {"type":"text","delta":"unexpected"}""")
                    }
                }
            try {
                ai.duagenai.design.core.network.HttpClientProvider
                    .bindConnectivity { false }
                assertFalse(
                    ai.duagenai.design.core.network.HttpClientProvider
                        .isOnline(),
                )

                val injected =
                    RemoteChatDataSource(
                        client =
                            JsonHttpClient(
                                transport = transport,
                                label = "Chat request",
                                isOnline = {
                                    ai.duagenai.design.core.network.HttpClientProvider
                                        .isOnline()
                                },
                            ),
                    )
                val sendErr =
                    runCatching { injected.sendMessage("chat_1", "hi", emptySet()) }.exceptionOrNull() as ApiError
                val streamErr =
                    runCatching { injected.streamMessage("chat_1", "hi", emptySet()) }.exceptionOrNull() as ApiError
                val actionErr =
                    runCatching { injected.submitAgentAction("approval_1", approve = true) }
                        .exceptionOrNull() as ApiError

                assertEquals(0, transportCalls)
                listOf(sendErr, streamErr, actionErr).forEach { error ->
                    assertNull(error.status)
                    assertTrue(error.retryable)
                }

                // Default constructor also reads HttpClientProvider.isOnline() and fast-fails offline.
                val defaultSource = RemoteChatDataSource()
                val defaultSendErr =
                    runCatching { defaultSource.sendMessage("chat_1", "hi", emptySet()) }.exceptionOrNull() as ApiError
                val defaultStreamErr =
                    runCatching { defaultSource.streamMessage("chat_1", "hi", emptySet()) }
                        .exceptionOrNull() as ApiError
                val defaultActionErr =
                    runCatching { defaultSource.submitAgentAction("approval_1", approve = false) }
                        .exceptionOrNull() as ApiError

                listOf(defaultSendErr, defaultStreamErr, defaultActionErr).forEach { error ->
                    assertNull(error.status)
                    assertTrue(error.retryable)
                }
            } finally {
                ai.duagenai.design.core.network.HttpClientProvider
                    .bindConnectivity { true }
            }
            assertTrue(
                ai.duagenai.design.core.network.HttpClientProvider
                    .isOnline(),
            )
        }

    @Test
    fun `401 does not loop when session refresh returns null or the same expired token`() =
        runBlocking {
            for (refreshResult in listOf<String?>(null, "expired")) {
                var executeCalls = 0
                var streamCalls = 0
                var refreshCalls = 0
                val transport =
                    object : HttpTransport {
                        override fun execute(
                            method: String,
                            url: String,
                            body: String?,
                            token: String?,
                        ): String {
                            executeCalls++
                            throw HttpStatusException(401, """{"error":"Sign in again."}""")
                        }

                        override fun stream(
                            method: String,
                            url: String,
                            body: String?,
                            token: String?,
                            onLine: (String) -> Unit,
                            onDisconnectReady: ((() -> Unit) -> Unit)?,
                        ) {
                            streamCalls++
                            throw HttpStatusException(401, """{"error":"Sign in again."}""")
                        }
                    }
                val source =
                    RemoteChatDataSource(
                        client =
                            JsonHttpClient(
                                transport = transport,
                                label = "Chat request",
                                tokenProvider =
                                    ai.duagenai.design.core.network
                                        .TokenProvider { "expired" },
                                sessionRefresher =
                                    ai.duagenai.design.core.network.SessionRefresher {
                                        refreshCalls++
                                        refreshResult
                                    },
                                isOnline = { true },
                            ),
                    )

                val sendErr =
                    runCatching { source.sendMessage("chat_1", "hi", emptySet()) }.exceptionOrNull() as ApiError
                assertEquals(401, sendErr.status)
                assertEquals(1, executeCalls)
                assertEquals(1, refreshCalls)

                val streamErr =
                    runCatching { source.streamMessage("chat_1", "hi", emptySet()) }.exceptionOrNull() as ApiError
                assertEquals(401, streamErr.status)
                assertEquals(1, streamCalls)
                assertEquals(2, refreshCalls)

                val actionErr =
                    runCatching { source.submitAgentAction("approval_1", approve = true) }.exceptionOrNull() as ApiError
                assertEquals(401, actionErr.status)
                assertEquals(2, executeCalls)
                assertEquals(3, refreshCalls)
            }
        }

    @Test
    fun `mid-stream SSE failure does not retry and preserves partial text`() =
        runBlocking {
            var streamCalls = 0
            var refreshCalls = 0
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
                        onLine("event: text")
                        onLine("""data: {"type":"text","delta":"Partial "}""")
                        onLine("")
                        throw java.io.IOException("connection reset")
                    }
                }
            val source =
                RemoteChatDataSource(
                    client =
                        JsonHttpClient(
                            transport = transport,
                            label = "Chat request",
                            tokenProvider =
                                ai.duagenai.design.core.network
                                    .TokenProvider { "valid" },
                            sessionRefresher =
                                ai.duagenai.design.core.network.SessionRefresher {
                                    refreshCalls++
                                    "fresh"
                                },
                            isOnline = { true },
                        ),
                )
            val shown = StringBuilder()
            val error =
                runCatching {
                    source.streamMessage(
                        chatId = "chat_1",
                        text = "hello",
                        skills = emptySet(),
                        onChunk = { _, _, delta -> shown.append(delta) },
                    )
                }.exceptionOrNull() as ApiError

            assertEquals("Partial ", shown.toString())
            assertNull(error.status)
            assertTrue(error.retryable)
            assertEquals(1, streamCalls)
            assertEquals(0, refreshCalls)
        }

    @Test
    fun `mergeServerMessageIds preserves FIFO duplicates, exclusions, partial tail, and no-op identity`() {
        fun user(
            text: String,
            id: String? = null,
        ) = SavedMessage(SavedMessage.USER, text, "10:00", serverId = id)

        fun agent(
            text: String,
            id: String? = null,
        ) = SavedMessage(SavedMessage.AGENT, text, "10:01", serverId = id)

        val store = ChatTranscriptStore()
        store.hideServerRows(listOf("u-hidden"))
        store.ensure(
            "c",
            listOf(
                user("hi", "u0"),
                user("  hi  "),
                user("hi"),
                agent("hello again"),
            ),
        )
        val fetched =
            listOf(
                user("hi", "u0"),
                user("hi", "u-hidden"),
                user("hi", "u1"),
                user(" hi ", "u2"),
                agent("hello again, friend", "a2"),
            )

        store.mergeServerMessageIds("c", fetched)
        val afterFirst = store.threads.value["c"]!!
        assertEquals(listOf("u0", "u1", "u2", "a2"), afterFirst.map { it.serverId })
        assertEquals("hello again, friend", afterFirst.last().text)

        // Repeating the merge with all serverIds linked must not allocate a replacement list.
        store.mergeServerMessageIds("c", fetched)
        org.junit.Assert.assertSame(afterFirst, store.threads.value["c"])
    }

    @Test
    fun `setMessagePinned and syncPinnedMessages skip list allocation on no-op and update atomically`() {
        val store = ChatTranscriptStore()
        store.ensure(
            "c",
            listOf(
                SavedMessage(SavedMessage.USER, "One", "10:00", serverId = "m1", pinned = true),
                SavedMessage(SavedMessage.AGENT, "Two", "10:01", serverId = "m2", pinned = false),
                SavedMessage(SavedMessage.USER, "Three", "10:02", serverId = "m3", pinned = true),
                SavedMessage(SavedMessage.USER, "Local only", "10:03", serverId = null, pinned = false),
            ),
        )
        val initialRef = store.threads.value["c"]!!

        // No-op single pin calls return the existing list reference unchanged.
        store.setMessagePinned("c", "m1", true)
        store.setMessagePinned("c", "missing", true)
        store.setMessagePinned("c", "   ", true)
        org.junit.Assert.assertSame(initialRef, store.threads.value["c"])

        // No-op batch sync returns the existing list reference unchanged.
        store.syncPinnedMessages("c", pinnedIds = setOf("m1", "m3"), syncedIds = setOf("m1", "m2", "m3"))
        org.junit.Assert.assertSame(initialRef, store.threads.value["c"])

        // Batch sync pins m2 and unpins m1 while leaving m3 (not in syncedIds) and unlinked row untouched.
        store.syncPinnedMessages("c", pinnedIds = setOf("m2"), syncedIds = setOf("m1", "m2"))
        val afterBatch = store.threads.value["c"]!!
        assertEquals(listOf(false, true, true, false), afterBatch.map { it.pinned })

        // Repeating the same batch sync is a zero-allocation no-op.
        store.syncPinnedMessages("c", pinnedIds = setOf("m2"), syncedIds = setOf("m1", "m2"))
        org.junit.Assert.assertSame(afterBatch, store.threads.value["c"])

        // Calling syncPinnedMessages with syncedIds = null reconciles every server-backed row.
        store.syncPinnedMessages("c", pinnedIds = emptySet())
        assertEquals(listOf(false, false, false, false), store.threads.value["c"]!!.map { it.pinned })
    }

    @Test
    fun `addMissedMessages and mergeRealtimeMessages backfill and append in a single state update`() =
        runBlocking {
            fun user(
                text: String,
                id: String? = null,
            ) = SavedMessage(SavedMessage.USER, text, "10:00", serverId = id)

            fun agent(
                text: String,
                id: String? = null,
            ) = SavedMessage(SavedMessage.AGENT, text, "10:01", serverId = id)

            val fetched = listOf(user("hi", "u1"), agent("hello", "a1"), user("next", "u2"))

            // addMissedMessages: backfills u1 and appends a1 + u2 in one _threads.update emission.
            val missedStore = ChatTranscriptStore()
            missedStore.ensure("c", listOf(user("hi")))
            var missedEmissions = 0
            val missedJob =
                launch(kotlinx.coroutines.Dispatchers.Unconfined) {
                    missedStore.threads.collect { missedEmissions++ }
                }
            missedStore.addMissedMessages("c", fetched)
            missedJob.cancel()
            // 1 initial replay emission + 1 atomic update emission = 2.
            assertEquals(2, missedEmissions)
            val afterMissed = missedStore.threads.value["c"]!!
            assertEquals(listOf("u1", "a1", "u2"), afterMissed.map { it.serverId })
            missedStore.addMissedMessages("c", fetched)
            org.junit.Assert.assertSame(afterMissed, missedStore.threads.value["c"])

            // mergeRealtimeMessages: backfills u1 and appends a1 + u2 in one _threads.update emission.
            val realtimeStore = ChatTranscriptStore()
            realtimeStore.ensure("c", listOf(user("hi")))
            var realtimeEmissions = 0
            val realtimeJob =
                launch(kotlinx.coroutines.Dispatchers.Unconfined) {
                    realtimeStore.threads.collect { realtimeEmissions++ }
                }
            realtimeStore.mergeRealtimeMessages("c", fetched)
            realtimeJob.cancel()
            assertEquals(2, realtimeEmissions)
            val afterRealtime = realtimeStore.threads.value["c"]!!
            assertEquals(listOf("u1", "a1", "u2"), afterRealtime.map { it.serverId })
            realtimeStore.mergeRealtimeMessages("c", fetched)
            org.junit.Assert.assertSame(afterRealtime, realtimeStore.threads.value["c"])
        }

    @Test
    fun `500-message backfill and batch pin sync scale linearly and beat quadratic baseline by 10x`() {
        val count = 500
        val local =
            List(count) { i ->
                val who = if (i % 2 == 0) SavedMessage.USER else SavedMessage.AGENT
                SavedMessage(
                    who = who,
                    text = "  message-${i % 100}  ",
                    time = "10:00",
                    serverId = null,
                    pinned = false,
                )
            }
        val fetched =
            List(count) { i ->
                val who = if (i % 2 == 0) SavedMessage.USER else SavedMessage.AGENT
                SavedMessage(who = who, text = "message-${i % 100}", time = "10:00", serverId = "s-$i", pinned = false)
            }
        val syncedIds = fetched.mapNotNull { it.serverId }.toSet()
        val pinnedIds = fetched.filterIndexed { i, _ -> i % 5 == 0 }.mapNotNull { it.serverId }.toSet()

        fun runOptimized(): List<SavedMessage> {
            val store = ChatTranscriptStore()
            store.ensure("c", local)
            store.mergeServerMessageIds("c", fetched)
            store.syncPinnedMessages("c", pinnedIds = pinnedIds, syncedIds = syncedIds)
            return store.threads.value["c"]!!
        }

        fun runQuadraticBaseline(): List<SavedMessage> {
            val used = HashSet<Int>()
            var current =
                local.map { row ->
                    val matchIdx =
                        fetched.indices.firstOrNull { remoteIdx ->
                            val remote = fetched[remoteIdx]
                            remoteIdx !in used &&
                                remote.who == row.who &&
                                !remote.serverId.isNullOrBlank() &&
                                remote.text.trim() == row.text.trim()
                        } ?: -1
                    if (matchIdx >= 0) {
                        used += matchIdx
                        row.copy(serverId = fetched[matchIdx].serverId)
                    } else {
                        row
                    }
                }
            for (msg in fetched) {
                val id = msg.serverId ?: continue
                val pin = id in pinnedIds
                current =
                    current.map { row ->
                        if (row.serverId == id && row.pinned != pin) row.copy(pinned = pin) else row
                    }
            }
            return current
        }

        // Verify exact equivalence first.
        val baselineResult = runQuadraticBaseline()
        val optimizedResult = runOptimized()
        assertEquals(baselineResult, optimizedResult)
        assertEquals(fetched.map { it.serverId }, optimizedResult.map { it.serverId })
        assertEquals(count / 5, optimizedResult.count { it.pinned })

        // Warm up JIT for both paths.
        val store = ChatTranscriptStore()
        repeat(10) {
            store.clear("c")
            store.ensure("c", local)
            store.mergeServerMessageIds("c", fetched)
            store.syncPinnedMessages("c", pinnedIds = pinnedIds, syncedIds = syncedIds)
            runQuadraticBaseline()
        }

        val iterations = 15
        var optNanos = 0L
        repeat(iterations) {
            store.clear("c")
            store.ensure("c", local)
            val start = System.nanoTime()
            store.mergeServerMessageIds("c", fetched)
            store.syncPinnedMessages("c", pinnedIds = pinnedIds, syncedIds = syncedIds)
            optNanos += System.nanoTime() - start
        }
        optNanos = optNanos.coerceAtLeast(1L)

        val baseStart = System.nanoTime()
        repeat(iterations) { runQuadraticBaseline() }
        val baseNanos = (System.nanoTime() - baseStart).coerceAtLeast(1L)

        val speedup = baseNanos.toDouble() / optNanos.toDouble()
        assertTrue(
            "Expected >=10x speedup on 500-message reconciliation, got ${"%.1f".format(speedup)}x " +
                "(baseline=${baseNanos / 1_000_000}ms, optimized=${optNanos / 1_000_000}ms)",
            speedup >= 10.0,
        )
    }
}

/** Long enough for animateScrollToItem to finish while the main clock is paused. */
private const val SCROLL_SETTLE_MS = 1_000L
