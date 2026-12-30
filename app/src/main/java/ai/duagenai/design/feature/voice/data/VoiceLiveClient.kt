package ai.duagenai.design.feature.voice.data

import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.URLEncoder

/* ============================================================================
 *  Live Voice: the dua-api session contract and the Gemini Live wire format
 *
 *  CONTRACT OF RECORD
 *  ------------------
 *  `API_CONTRACT.md` in KRFbrothers/Dua-Backend, section "Imagine and voice"
 *  (Gemini Live, `voice-live.mjs`). The old xAI fields `url` and `session` are
 *  gone; the server now answers `POST /api/voice/session` with a single-use
 *  Gemini ephemeral `token`, a `wsUrl`, the `model`, the `instructions`, the
 *  `voice`, the `audio` rates and, in `vision` mode, the `video` limits.
 *  A session is released with `POST /api/voice/session-end {sessionId}`; the
 *  contract has no `DELETE /api/voice/session/<id>`.
 *
 *  THE TOKEN
 *  ---------
 *  [VoiceLiveSession.token] is a live credential for Google's socket. It is
 *  never logged, never put in an exception message and never shown in
 *  [VoiceLiveSession.toString]. It only leaves this process inside
 *  [VoiceLiveSession.connectUrl], which goes straight to the socket.
 * ==========================================================================*/

/** `mode` in `POST /api/voice/session`. Anything else is a `400` on the server. */
enum class VoiceLiveMode(
    val wire: String,
) {
    Audio("audio"),
    Vision("vision"),
    ;

    companion object {
        fun fromWire(value: String?): VoiceLiveMode? = entries.firstOrNull { it.wire == value }
    }
}

/** `audio` in the session response. Gemini Live takes 16 kHz in and plays 24 kHz out. */
data class VoiceLiveAudioFormat(
    val inputSampleRate: Int = DEFAULT_INPUT_RATE,
    val outputSampleRate: Int = DEFAULT_OUTPUT_RATE,
) {
    companion object {
        const val DEFAULT_INPUT_RATE = 16_000
        const val DEFAULT_OUTPUT_RATE = 24_000
    }
}

/** `video` in the session response, present only in `vision` mode. */
data class VoiceLiveVideoFormat(
    val maxFps: Int = 1,
    val maxFrameDim: Int = 768,
    val mimeType: String = "image/jpeg",
) {
    companion object {
        const val MAX_FPS = 1
        const val MAX_FRAME_DIM = 768
    }
}

/** The parsed `POST /api/voice/session` response. */
data class VoiceLiveSession(
    val sessionId: String,
    val provider: String,
    val mode: VoiceLiveMode,
    val wsUrl: String,
    val model: String,
    val token: String,
    /** Unix seconds. */
    val expiresAt: Long,
    /** Seconds reserved for this session; 0 when the server did not say. */
    val maxSeconds: Int,
    val instructions: String,
    val voice: String,
    val audio: VoiceLiveAudioFormat,
    val video: VoiceLiveVideoFormat?,
) {
    /**
     * `${wsUrl}?access_token=${token}`, the documented way to hand an ephemeral
     * token to the Gemini Live socket. Built here so no caller formats a string
     * that holds the token.
     */
    fun connectUrl(): String {
        val separator = if (wsUrl.contains('?')) '&' else '?'
        return wsUrl + separator + "access_token=" + URLEncoder.encode(token, "UTF-8")
    }

    /** The token is redacted so a log line or a crash report never carries it. */
    override fun toString(): String =
        "VoiceLiveSession(sessionId=$sessionId, provider=$provider, mode=${mode.wire}, " +
            "model=$model, expiresAt=$expiresAt, maxSeconds=$maxSeconds, voice=$voice, " +
            "audio=$audio, video=$video, token=<redacted>)"

    companion object {
        private const val LABEL = "Live voice"

        /**
         * Parses the session response. A body without a session id, a `wss://`
         * socket, a model or a token is an [ApiError]; its message never echoes
         * the body, because the body holds the token.
         */
        fun parse(body: String): VoiceLiveSession {
            val root =
                try {
                    JSONObject(body.trim())
                } catch (_: JSONException) {
                    throw ApiError.forMalformedResponse(LABEL)
                }
            root.optString("error", "").takeIf { it.isNotBlank() }?.let {
                throw ApiError.forMalformedResponse(LABEL, it)
            }
            val sessionId = root.optString("sessionId", "")
            val wsUrl = root.optString("wsUrl", "")
            val model = root.optString("model", "")
            val token = root.optString("token", "")
            if (sessionId.isBlank() || model.isBlank() || token.isBlank() || !wsUrl.startsWith("wss://")) {
                throw ApiError.forMalformedResponse(LABEL)
            }
            val audioObj = root.optJSONObject("audio")
            val videoObj = root.optJSONObject("video")
            val mode =
                VoiceLiveMode.fromWire(root.optString("mode", ""))
                    ?: if (videoObj != null) VoiceLiveMode.Vision else VoiceLiveMode.Audio
            return VoiceLiveSession(
                sessionId = sessionId,
                provider = root.optString("provider", "gemini"),
                mode = mode,
                wsUrl = wsUrl,
                model = model,
                token = token,
                expiresAt = root.optLong("expiresAt", 0L),
                maxSeconds = root.optInt("maxSeconds", 0).coerceAtLeast(0),
                instructions = root.optString("instructions", ""),
                voice = root.optString("voice", ""),
                audio =
                    VoiceLiveAudioFormat(
                        inputSampleRate =
                            audioObj?.optInt("inputSampleRate", VoiceLiveAudioFormat.DEFAULT_INPUT_RATE)
                                ?: VoiceLiveAudioFormat.DEFAULT_INPUT_RATE,
                        outputSampleRate =
                            audioObj?.optInt("outputSampleRate", VoiceLiveAudioFormat.DEFAULT_OUTPUT_RATE)
                                ?: VoiceLiveAudioFormat.DEFAULT_OUTPUT_RATE,
                    ),
                video =
                    videoObj?.let {
                        VoiceLiveVideoFormat(
                            // The app never sends faster than 1 fps or larger than 768 px,
                            // even if a future server offers more.
                            maxFps = it.optInt("maxFps", 1).coerceIn(1, VoiceLiveVideoFormat.MAX_FPS),
                            maxFrameDim =
                                it
                                    .optInt("maxFrameDim", 768)
                                    .coerceIn(64, VoiceLiveVideoFormat.MAX_FRAME_DIM),
                            mimeType = it.optString("mimeType", "image/jpeg").ifBlank { "image/jpeg" },
                        )
                    } ?: if (mode == VoiceLiveMode.Vision) VoiceLiveVideoFormat() else null,
            )
        }
    }
}

/** Starts and ends Live Voice sessions on dua-api. A seam so the ViewModel test needs no network. */
interface VoiceLiveSessionApi {
    suspend fun start(mode: VoiceLiveMode): VoiceLiveSession

    /** Releases the reserved minutes. Called on every stop, disconnect and error. */
    suspend fun end(sessionId: String)
}

/**
 * The real [VoiceLiveSessionApi], on the shared [JsonHttpClient], so the
 * `X-Dua-Native: 1` header, the bearer token and the no-redirect rule are the
 * same as every other call.
 */
class RemoteVoiceLiveSessionApi(
    private val http: JsonHttpClient = HttpClientProvider.client,
    private val urlOf: (String) -> String = ApiConfig::url,
) : VoiceLiveSessionApi {
    override suspend fun start(mode: VoiceLiveMode): VoiceLiveSession =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("mode", mode.wire).toString()
            VoiceLiveSession.parse(
                http.requestOrThrow("POST", urlOf("/api/voice/session"), body, label = "Live voice"),
            )
        }

    override suspend fun end(sessionId: String) {
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("sessionId", sessionId).toString()
            http.requestOrThrow("POST", urlOf("/api/voice/session-end"), body, label = "Live voice")
        }
    }
}

/** One message from the Gemini Live socket, reduced to what the app acts on. */
sealed interface GeminiLiveEvent {
    data object SetupComplete : GeminiLiveEvent

    /** 24 kHz 16-bit mono PCM from `serverContent.modelTurn.parts[].inlineData`. */
    class Audio(
        val pcm: ByteArray,
    ) : GeminiLiveEvent

    /** `serverContent.interrupted == true`: the user barged in, drop queued playback. */
    data object Interrupted : GeminiLiveEvent

    /** User speech transcript delta from `serverContent.inputTranscription.text`. */
    data class InputTranscript(
        val text: String,
    ) : GeminiLiveEvent

    /** Assistant speech transcript delta from `serverContent.outputTranscription.text`. */
    data class OutputTranscript(
        val text: String,
    ) : GeminiLiveEvent

    data object TurnComplete : GeminiLiveEvent

    /** `goAway`: Google will close the socket soon. */
    data object GoAway : GeminiLiveEvent

    /** `sessionResumptionUpdate`: server-issued handle to resume the session across reconnects. */
    data class SessionResumptionUpdate(
        val newHandle: String?,
        val resumable: Boolean,
    ) : GeminiLiveEvent
}

/**
 * Builds and reads Gemini Live socket frames.
 *
 * Shapes are from the Live API reference (ai.google.dev/api/live, read
 * 2026-12-01): the first client message is `setup`
 * (BidiGenerateContentSetup), media goes in `realtimeInput.audio` /
 * `realtimeInput.video` (`mediaChunks` is deprecated), and the server answers
 * `setupComplete`, then `serverContent` with `modelTurn`, `interrupted` and
 * `turnComplete`, `sessionResumptionUpdate`, and `goAway` before it closes.
 */
object GeminiLiveProtocol {
    /**
     * The `setup` frame. `model` gets the `models/` prefix the API requires.
     * Always enables `contextWindowCompression` (sliding window with server
     * defaults) and `sessionResumption` (passing [resumptionHandle] when
     * resuming after a `goAway`).
     */
    fun setupFrame(
        session: VoiceLiveSession,
        resumptionHandle: String? = null,
    ): String {
        val model = if (session.model.startsWith("models/")) session.model else "models/${session.model}"
        val generationConfig =
            JSONObject()
                .put("responseModalities", JSONArray().put("AUDIO"))
        if (session.voice.isNotBlank()) {
            generationConfig.put(
                "speechConfig",
                JSONObject().put(
                    "voiceConfig",
                    JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", session.voice)),
                ),
            )
        }
        val sessionResumption =
            JSONObject().apply {
                if (!resumptionHandle.isNullOrBlank()) {
                    put("handle", resumptionHandle)
                }
            }
        val setup =
            JSONObject()
                .put("model", model)
                .put("generationConfig", generationConfig)
                .put("inputAudioTranscription", JSONObject())
                .put("outputAudioTranscription", JSONObject())
                .put("sessionResumption", sessionResumption)
                .put("contextWindowCompression", JSONObject().put("slidingWindow", JSONObject()))
        if (session.instructions.isNotBlank()) {
            setup.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", session.instructions))),
            )
        }
        return JSONObject().put("setup", setup).toString()
    }

    /** One mic chunk: 16-bit little-endian mono PCM. */
    fun audioFrame(
        pcm: ByteArray,
        sampleRate: Int = VoiceLiveAudioFormat.DEFAULT_INPUT_RATE,
    ): String = realtimeInput("audio", pcm, "audio/pcm;rate=$sampleRate")

    /** Signals that the mic stream ended/paused so server VAD flushes without billing silence. */
    fun audioStreamEndFrame(): String =
        JSONObject()
            .put("realtimeInput", JSONObject().put("audioStreamEnd", true))
            .toString()

    /** One camera frame, already JPEG. */
    fun videoFrame(
        jpeg: ByteArray,
        mimeType: String = "image/jpeg",
    ): String = realtimeInput("video", jpeg, mimeType)

    private fun realtimeInput(
        kind: String,
        bytes: ByteArray,
        mimeType: String,
    ): String =
        JSONObject()
            .put(
                "realtimeInput",
                JSONObject().put(
                    kind,
                    JSONObject()
                        .put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                        .put("mimeType", mimeType),
                ),
            ).toString()

    /**
     * Reads one server message. Unknown or malformed messages give an empty
     * list: the socket stays up, and nothing from the message is echoed.
     * `interrupted` comes before any audio in the same message so a barge-in
     * flush never drops the new turn's first chunk.
     */
    fun parse(text: String): List<GeminiLiveEvent> {
        val root =
            try {
                JSONObject(text)
            } catch (_: JSONException) {
                return emptyList()
            }
        val events = mutableListOf<GeminiLiveEvent>()
        if (root.has("setupComplete")) events += GeminiLiveEvent.SetupComplete
        root.optJSONObject("serverContent")?.let { content ->
            if (content.optBoolean("interrupted", false)) events += GeminiLiveEvent.Interrupted
            val inputText = content.optJSONObject("inputTranscription")?.optString("text", "").orEmpty()
            if (inputText.isNotEmpty()) events += GeminiLiveEvent.InputTranscript(inputText)
            val parts = content.optJSONObject("modelTurn")?.optJSONArray("parts")
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                    val mime = inline.optString("mimeType", "")
                    if (mime.isNotEmpty() && !mime.startsWith("audio/pcm")) continue
                    val data = inline.optString("data", "")
                    if (data.isEmpty()) continue
                    val pcm = runCatching { Base64.decode(data, Base64.DEFAULT) }.getOrNull() ?: continue
                    events += GeminiLiveEvent.Audio(pcm)
                }
            }
            val outputText = content.optJSONObject("outputTranscription")?.optString("text", "").orEmpty()
            if (outputText.isNotEmpty()) events += GeminiLiveEvent.OutputTranscript(outputText)
            if (content.optBoolean("turnComplete", false)) events += GeminiLiveEvent.TurnComplete
        }
        root.optJSONObject("sessionResumptionUpdate")?.let { update ->
            val newHandle = update.optString("newHandle", "").takeIf { it.isNotBlank() }
            val resumable = update.optBoolean("resumable", false)
            events += GeminiLiveEvent.SessionResumptionUpdate(newHandle = newHandle, resumable = resumable)
        }
        if (root.has("goAway")) events += GeminiLiveEvent.GoAway
        return events
    }
}
