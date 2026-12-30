package ai.duagenai.design.feature.voice.data

import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.RetryPolicy
import ai.duagenai.design.core.network.TokenProvider
import ai.duagenai.design.core.network.WebSocketFrames
import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

/**
 * The dua-api Gemini Live session contract (API_CONTRACT.md, "Imagine and
 * voice") and the Gemini Live socket frames.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class VoiceLiveClientTest {
    private val token = "auth_tokens/SECRET-ephemeral-123"

    private fun audioBody(
        mode: String = "audio",
        video: String = "",
    ) = """
        {"sessionId":"5f0c2a52-6f43-4e0c-9a55-0c1d3d1f6b11","provider":"gemini","mode":"$mode",
         "wsUrl":"wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContentConstrained",
         "model":"gemini-3.8-live","token":"$token","expiresAt":1796170000,"maxSeconds":600,
         "instructions":"You are Dua.","voice":"Aoede",
         "audio":{"inputSampleRate":16000,"outputSampleRate":24000},"usage":{}$video}
        """.trimIndent()

    private val visionBody =
        audioBody(
            mode = "vision",
            video = ""","video":{"maxFps":1,"maxFrameDim":768,"mimeType":"image/jpeg"}""",
        )

    // ---------------------------------------------------------------- session response

    @Test
    fun `parses the audio session response`() {
        val session = VoiceLiveSession.parse(audioBody())
        assertEquals("5f0c2a52-6f43-4e0c-9a55-0c1d3d1f6b11", session.sessionId)
        assertEquals("gemini", session.provider)
        assertEquals(VoiceLiveMode.Audio, session.mode)
        assertTrue(session.wsUrl.endsWith("BidiGenerateContentConstrained"))
        assertEquals("gemini-3.8-live", session.model)
        assertEquals(token, session.token)
        assertEquals(1796170000L, session.expiresAt)
        assertEquals(600, session.maxSeconds)
        assertEquals("You are Dua.", session.instructions)
        assertEquals("Aoede", session.voice)
        assertEquals(16_000, session.audio.inputSampleRate)
        assertEquals(24_000, session.audio.outputSampleRate)
        assertNull(session.video)
    }

    @Test
    fun `parses the vision session response with video limits`() {
        val session = VoiceLiveSession.parse(visionBody)
        assertEquals(VoiceLiveMode.Vision, session.mode)
        val video = session.video
        assertNotNull(video)
        assertEquals(1, video!!.maxFps)
        assertEquals(768, video.maxFrameDim)
        assertEquals("image/jpeg", video.mimeType)
    }

    @Test
    fun `old xAI shape is rejected without echoing the body`() {
        val xai = """{"sessionId":"s1","url":"wss://api.x.ai/v1/realtime","session":{"client_secret":"$token"}}"""
        try {
            VoiceLiveSession.parse(xai)
            fail("expected ApiError")
        } catch (e: ApiError) {
            assertFalse(e.userMessage.contains("SECRET"))
            assertFalse(e.message.orEmpty().contains("SECRET"))
        }
    }

    @Test
    fun `a plain ws url is refused so the token never goes out unencrypted`() {
        val body = audioBody().replace("wss://", "ws://")
        try {
            VoiceLiveSession.parse(body)
            fail("expected ApiError")
        } catch (e: ApiError) {
            assertFalse(e.userMessage.contains("SECRET"))
        }
    }

    @Test
    fun `toString never prints the token`() {
        val text = VoiceLiveSession.parse(audioBody()).toString()
        assertFalse(text.contains("SECRET"))
        assertTrue(text.contains("<redacted>"))
    }

    @Test
    fun `connect url carries the token as the access_token query parameter`() {
        val url = VoiceLiveSession.parse(audioBody()).connectUrl()
        assertEquals(
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta." +
                "GenerativeService.BidiGenerateContentConstrained?access_token=auth_tokens%2FSECRET-ephemeral-123",
            url,
        )
    }

    // ---------------------------------------------------------------- client frames

    @Test
    fun `setup frame has model, audio modality, voice and system instruction`() {
        val frame = JSONObject(GeminiLiveProtocol.setupFrame(VoiceLiveSession.parse(audioBody())))
        assertEquals(setOf("setup"), frame.keys().asSequence().toSet())
        val setup = frame.getJSONObject("setup")
        assertEquals("models/gemini-3.8-live", setup.getString("model"))
        val gen = setup.getJSONObject("generationConfig")
        assertEquals("AUDIO", gen.getJSONArray("responseModalities").getString(0))
        assertEquals(1, gen.getJSONArray("responseModalities").length())
        assertEquals(
            "Aoede",
            gen
                .getJSONObject("speechConfig")
                .getJSONObject("voiceConfig")
                .getJSONObject("prebuiltVoiceConfig")
                .getString("voiceName"),
        )
        val parts = setup.getJSONObject("systemInstruction").getJSONArray("parts")
        assertEquals("You are Dua.", parts.getJSONObject(0).getString("text"))
        assertTrue(setup.has("inputAudioTranscription"))
        assertEquals(0, setup.getJSONObject("inputAudioTranscription").length())
        assertTrue(setup.has("outputAudioTranscription"))
        assertEquals(0, setup.getJSONObject("outputAudioTranscription").length())
        assertTrue(setup.has("sessionResumption"))
        assertEquals(0, setup.getJSONObject("sessionResumption").length())
        assertTrue(setup.getJSONObject("contextWindowCompression").has("slidingWindow"))
        assertFalse(frame.toString().contains("SECRET"))
    }

    @Test
    fun `setup frame passes resumption handle when resuming a session`() {
        val frame =
            JSONObject(
                GeminiLiveProtocol.setupFrame(
                    VoiceLiveSession.parse(audioBody()),
                    resumptionHandle = "resume-handle-42",
                ),
            )
        val resumption = frame.getJSONObject("setup").getJSONObject("sessionResumption")
        assertEquals("resume-handle-42", resumption.getString("handle"))
    }

    @Test
    fun `audioStreamEnd frame encodes realtimeInput audioStreamEnd`() {
        val input = JSONObject(GeminiLiveProtocol.audioStreamEndFrame()).getJSONObject("realtimeInput")
        assertTrue(input.getBoolean("audioStreamEnd"))
    }

    @Test
    fun `sessionResumptionUpdate parses resumable handle and non-resumable updates`() {
        val resumable =
            GeminiLiveProtocol.parse(
                """{"sessionResumptionUpdate":{"newHandle":"tok-123","resumable":true}}""",
            )
        assertEquals(
            listOf(GeminiLiveEvent.SessionResumptionUpdate(newHandle = "tok-123", resumable = true)),
            resumable,
        )
        val nonResumable =
            GeminiLiveProtocol.parse(
                """{"sessionResumptionUpdate":{"newHandle":"","resumable":false}}""",
            )
        assertEquals(
            listOf(GeminiLiveEvent.SessionResumptionUpdate(newHandle = null, resumable = false)),
            nonResumable,
        )
    }

    @Test
    fun `setup frame does not double the models prefix`() {
        val session = VoiceLiveSession.parse(audioBody().replace("\"gemini-3.8-live\"", "\"models/gemini-3.8-live\""))
        val setup = JSONObject(GeminiLiveProtocol.setupFrame(session)).getJSONObject("setup")
        assertEquals("models/gemini-3.8-live", setup.getString("model"))
    }

    @Test
    fun `audio frame is base64 PCM in realtimeInput audio`() {
        val pcm = byteArrayOf(1, 2, 3, 4, -1, -2)
        val audio =
            JSONObject(GeminiLiveProtocol.audioFrame(pcm))
                .getJSONObject("realtimeInput")
                .getJSONObject("audio")
        assertEquals("audio/pcm;rate=16000", audio.getString("mimeType"))
        assertArrayEquals(pcm, Base64.decode(audio.getString("data"), Base64.DEFAULT))
    }

    @Test
    fun `video frame is base64 JPEG in realtimeInput video`() {
        val jpeg = byteArrayOf(-1, -40, -1, -32, 9)
        val root = JSONObject(GeminiLiveProtocol.videoFrame(jpeg))
        val input = root.getJSONObject("realtimeInput")
        assertFalse(input.has("mediaChunks"))
        val video = input.getJSONObject("video")
        assertEquals("image/jpeg", video.getString("mimeType"))
        assertArrayEquals(jpeg, Base64.decode(video.getString("data"), Base64.DEFAULT))
    }

    // ---------------------------------------------------------------- server messages

    @Test
    fun `server messages map to events`() {
        assertEquals(listOf(GeminiLiveEvent.SetupComplete), GeminiLiveProtocol.parse("""{"setupComplete":{}}"""))

        val pcm = byteArrayOf(10, 20, 30, 40)
        val b64 = Base64.encodeToString(pcm, Base64.NO_WRAP)
        val audio =
            GeminiLiveProtocol.parse(
                """{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm;rate=24000","data":"$b64"}}]}}}""",
            )
        assertEquals(1, audio.size)
        assertArrayEquals(pcm, (audio[0] as GeminiLiveEvent.Audio).pcm)

        assertEquals(
            listOf(GeminiLiveEvent.Interrupted),
            GeminiLiveProtocol.parse("""{"serverContent":{"interrupted":true}}"""),
        )
        assertEquals(
            listOf(GeminiLiveEvent.TurnComplete),
            GeminiLiveProtocol.parse("""{"serverContent":{"turnComplete":true}}"""),
        )
        assertEquals(listOf(GeminiLiveEvent.GoAway), GeminiLiveProtocol.parse("""{"goAway":{"timeLeft":"10s"}}"""))
        assertTrue(GeminiLiveProtocol.parse("not json").isEmpty())
        assertTrue(GeminiLiveProtocol.parse("""{"usageMetadata":{}}""").isEmpty())
    }

    @Test
    fun `interrupted is reported before audio in the same message`() {
        val b64 = Base64.encodeToString(byteArrayOf(1, 2), Base64.NO_WRAP)
        val events =
            GeminiLiveProtocol.parse(
                """{"serverContent":{"interrupted":true,"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm","data":"$b64"}}]}}}""",
            )
        assertEquals(GeminiLiveEvent.Interrupted, events[0])
        assertTrue(events[1] is GeminiLiveEvent.Audio)
    }

    @Test
    fun `input and output transcriptions parse without breaking audio or barge-in ordering`() {
        val b64 = Base64.encodeToString(byteArrayOf(7, 8), Base64.NO_WRAP)
        val events =
            GeminiLiveProtocol.parse(
                """{"serverContent":{"interrupted":true,"inputTranscription":{"text":"Hey Dua"},"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm;rate=24000","data":"$b64"}}]},"outputTranscription":{"text":"Hi there"},"turnComplete":true}}""",
            )
        assertEquals(5, events.size)
        assertEquals(GeminiLiveEvent.Interrupted, events[0])
        assertEquals(GeminiLiveEvent.InputTranscript("Hey Dua"), events[1])
        assertTrue(events[2] is GeminiLiveEvent.Audio)
        assertEquals(GeminiLiveEvent.OutputTranscript("Hi there"), events[3])
        assertEquals(GeminiLiveEvent.TurnComplete, events[4])
    }

    @Test
    fun `empty transcription text is ignored while whitespace deltas are preserved`() {
        assertTrue(
            GeminiLiveProtocol
                .parse(
                    """{"serverContent":{"inputTranscription":{"text":""},"outputTranscription":{}}}""",
                ).isEmpty(),
        )
        assertEquals(
            listOf(GeminiLiveEvent.OutputTranscript(" world")),
            GeminiLiveProtocol.parse("""{"serverContent":{"outputTranscription":{"text":" world"}}}"""),
        )
    }

    @Test
    fun `non audio inline data is ignored`() {
        val b64 = Base64.encodeToString(byteArrayOf(1), Base64.NO_WRAP)
        val events =
            GeminiLiveProtocol.parse(
                """{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"mimeType":"image/png","data":"$b64"}},{"text":"hi"}]}}}""",
            )
        assertTrue(events.isEmpty())
    }

    // ---------------------------------------------------------------- dua-api calls

    private class Call(
        val method: String,
        val url: String,
        val body: String?,
        val token: String?,
    )

    private class FakeServer(
        private val answer: (Call) -> String,
    ) : HttpTransport {
        val calls = mutableListOf<Call>()

        override fun execute(
            method: String,
            url: String,
            body: String?,
            token: String?,
        ): String {
            val call = Call(method, url, body, token)
            calls += call
            return answer(call)
        }
    }

    private fun client(server: FakeServer) =
        JsonHttpClient(
            transport = server,
            tokenProvider = TokenProvider { "user-session" },
            retryPolicy = RetryPolicy.None,
        )

    @Test
    fun `start posts the mode and end posts session-end`() =
        runTest {
            val server =
                FakeServer { call ->
                    if (call.url.endsWith("/api/voice/session")) visionBody else """{"chargedSeconds":12}"""
                }
            val api = RemoteVoiceLiveSessionApi(client(server)) { "https://api.test$it" }

            val session = api.start(VoiceLiveMode.Vision)
            assertEquals(VoiceLiveMode.Vision, session.mode)
            api.end(session.sessionId)

            assertEquals(2, server.calls.size)
            val start = server.calls[0]
            assertEquals("POST", start.method)
            assertEquals("https://api.test/api/voice/session", start.url)
            assertEquals("vision", JSONObject(start.body!!).getString("mode"))
            assertEquals("user-session", start.token)
            val end = server.calls[1]
            assertEquals("POST", end.method)
            assertEquals("https://api.test/api/voice/session-end", end.url)
            assertEquals(session.sessionId, JSONObject(end.body!!).getString("sessionId"))
        }

    @Test
    fun `audio is the default mode`() =
        runTest {
            val server = FakeServer { audioBody() }
            val api = RemoteVoiceLiveSessionApi(client(server)) { "https://api.test$it" }
            api.start(VoiceLiveMode.Audio)
            assertEquals("audio", JSONObject(server.calls.single().body!!).getString("mode"))
        }

    @Test
    fun `a refused start shows the server sentence`() =
        runTest {
            val server =
                FakeServer {
                    throw HttpStatusException(429, """{"error":"Daily live voice limit reached (30 min)."}""")
                }
            val api = RemoteVoiceLiveSessionApi(client(server)) { "https://api.test$it" }
            try {
                api.start(VoiceLiveMode.Audio)
                fail("expected ApiError")
            } catch (e: ApiError) {
                assertEquals(429, e.status)
                assertEquals("Daily live voice limit reached (30 min).", e.userMessage)
            }
        }

    // ---------------------------------------------------------------- WebSocket frames

    @Test
    fun `accept key matches RFC 6455 example`() {
        assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", WebSocketFrames.acceptFor("dGhlIHNhbXBsZSBub25jZQ=="))
    }

    @Test
    fun `masked frames round trip for short and medium payloads`() {
        val mask = byteArrayOf(0x37, 0xFA.toByte(), 0x21, 0x3D)
        for (size in listOf(0, 5, 125, 126, 300, 70_000)) {
            val payload = ByteArray(size) { (it % 251).toByte() }
            val encoded = WebSocketFrames.encode(WebSocketFrames.OP_TEXT, payload, mask)
            // Client frames are masked: the mask bit is set.
            assertTrue(encoded[1].toInt() and 0x80 != 0)
            val frame = WebSocketFrames.read(ByteArrayInputStream(encoded))
            assertTrue(frame.fin)
            assertEquals(WebSocketFrames.OP_TEXT, frame.opcode)
            assertArrayEquals(payload, frame.payload)
        }
    }

    @Test
    fun `unmasked server frame is read`() {
        // RFC 6455 5.7: a single-frame unmasked text message containing "Hello".
        val bytes = byteArrayOf(0x81.toByte(), 0x05, 0x48, 0x65, 0x6c, 0x6c, 0x6f)
        val frame = WebSocketFrames.read(ByteArrayInputStream(bytes))
        assertEquals("Hello", String(frame.payload, Charsets.UTF_8))
    }

    // ---------------------------------------------------------------- Duplex Beta / Live Interactions

    @Test
    fun `session mode maps toggle to standard and duplex_beta`() {
        val standard = VoiceLiveSessionMode.fromToggle(false)
        assertEquals("standard", standard.wire)
        assertEquals("gemini-live-1", standard.model)
        assertEquals("v1beta", standard.apiVersion)
        assertEquals(VoiceLiveSession.TRANSPORT_BIDI, standard.transport)
        assertEquals("standard", VoiceLiveSessionMode.wireForToggle(false))

        val duplex = VoiceLiveSessionMode.fromToggle(true)
        assertEquals("duplex_beta", duplex.wire)
        assertEquals("gemini-live-duplex-1", duplex.model)
        assertEquals("v1beta", duplex.apiVersion)
        assertEquals(VoiceLiveSession.TRANSPORT_LIVE_INTERACTIONS, duplex.transport)
        assertEquals("duplex_beta", VoiceLiveSessionMode.wireForToggle(true))
    }

    @Test
    fun `duplex start requests mode duplex_beta and parses Live Interactions auth_token url`() =
        runTest {
            val duplexBody =
                """
                {"interactionId":"int-42","provider":"gemini","mode":"audio",
                 "wsUrl":"${LiveInteractionsProtocol.WS_URL}",
                 "model":"gemini-live-duplex-1","apiVersion":"v1beta","transport":"live_interactions",
                 "authToken":"$token","expiresAt":1796170000,"maxSeconds":300,
                 "instructions":"Be natural.","voice":"Fola",
                 "audio":{"inputSampleRate":16000,"outputSampleRate":24000}}
                """.trimIndent()
            val server = FakeServer { duplexBody }
            val api = RemoteVoiceLiveSessionApi(client(server)) { "https://api.test$it" }

            val session = api.start(VoiceLiveMode.Audio, VoiceLiveSessionMode.DuplexBeta)

            assertEquals("duplex_beta", JSONObject(server.calls.single().body!!).getString("mode"))
            assertTrue(session.isLiveInteractions)
            assertEquals("int-42", session.interactionId)
            assertEquals("int-42", session.sessionId)
            assertEquals("gemini-live-duplex-1", session.model)
            assertEquals(
                "${LiveInteractionsProtocol.WS_URL}?auth_token=auth_tokens%2FSECRET-ephemeral-123",
                session.connectUrl(),
            )
            assertFalse(session.toString().contains("SECRET"))
        }

    @Test
    fun `LiveInteractionsProtocol encodes client frames and parses server events`() {
        assertEquals(
            "interaction.complete",
            JSONObject(LiveInteractionsProtocol.completeFrame()).getString("event_type"),
        )
        assertEquals(
            "interaction.disconnect",
            JSONObject(LiveInteractionsProtocol.disconnectFrame()).getString("event_type"),
        )
        val audioFrame = JSONObject(LiveInteractionsProtocol.audioAppendFrame(byteArrayOf(1, 2, 3)))
        assertEquals("input.audio.append", audioFrame.getString("event_type"))
        assertArrayEquals(byteArrayOf(1, 2, 3), Base64.decode(audioFrame.getString("data"), Base64.DEFAULT))

        val videoFrame = JSONObject(LiveInteractionsProtocol.videoAppendFrame(byteArrayOf(4, 5)))
        assertEquals("input.video.append", videoFrame.getString("event_type"))
        assertEquals("image/jpeg", videoFrame.getString("mime_type"))
        assertArrayEquals(byteArrayOf(4, 5), Base64.decode(videoFrame.getString("data"), Base64.DEFAULT))

        val toolFrame = JSONObject(LiveInteractionsProtocol.functionResultFrame("call-1", "search", "ok"))
        assertEquals("function_result", toolFrame.getString("event_type"))
        assertEquals("call-1", toolFrame.getString("call_id"))
        assertEquals("search", toolFrame.getString("name"))
        assertFalse(toolFrame.getBoolean("is_error"))
        assertEquals("ok", toolFrame.getString("result"))

        assertEquals(
            listOf(GeminiLiveEvent.SetupComplete),
            LiveInteractionsProtocol.parse("""{"event_type":"interaction.connected"}"""),
        )
        val b64 = Base64.encodeToString(byteArrayOf(9, 8), Base64.NO_WRAP)
        val audioEvents =
            LiveInteractionsProtocol.parse("""{"event_type":"output.audio.append","data":"$b64"}""")
        assertArrayEquals(byteArrayOf(9, 8), (audioEvents.single() as GeminiLiveEvent.Audio).pcm)
        assertEquals(
            listOf(GeminiLiveEvent.InputTranscript("Hey")),
            LiveInteractionsProtocol.parse(
                """{"event_type":"output.transcript.delta","source":"user","text":"Hey"}""",
            ),
        )
        assertEquals(
            listOf(GeminiLiveEvent.OutputTranscript("Hi")),
            LiveInteractionsProtocol.parse(
                """{"event_type":"output.transcript.delta","source":"model","text":"Hi"}""",
            ),
        )
        assertEquals(
            listOf(GeminiLiveEvent.FunctionCall("c1", "lookup", """{"q":"hi"}""")),
            LiveInteractionsProtocol.parse(
                """{"event_type":"function_call","call_id":"c1","name":"lookup","arguments":{"q":"hi"}}""",
            ),
        )
        assertEquals(
            listOf(GeminiLiveEvent.SessionReconnectRequired),
            LiveInteractionsProtocol.parse("""{"event_type":"interaction.requires_reconnection"}"""),
        )
        assertEquals(
            listOf(GeminiLiveEvent.Error("quota_exceeded")),
            LiveInteractionsProtocol.parse("""{"event_type":"error","error":{"code":"quota_exceeded"}}"""),
        )
    }
}
