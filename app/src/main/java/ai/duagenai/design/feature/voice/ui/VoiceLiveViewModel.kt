package ai.duagenai.design.feature.voice.ui

import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.LiveSocket
import ai.duagenai.design.core.network.LiveSocketFactory
import ai.duagenai.design.core.network.LiveSocketListener
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.FailureCause
import ai.duagenai.design.core.ui.FailureRecoveryAction
import ai.duagenai.design.core.ui.classifyFailure
import ai.duagenai.design.core.ui.classifyFailureMessage
import ai.duagenai.design.core.ui.failureCauseFor
import ai.duagenai.design.feature.voice.data.GeminiLiveEvent
import ai.duagenai.design.feature.voice.data.GeminiLiveProtocol
import ai.duagenai.design.feature.voice.data.LiveInteractionsProtocol
import ai.duagenai.design.feature.voice.data.RemoteVoiceLiveSessionApi
import ai.duagenai.design.feature.voice.data.VoiceLiveMode
import ai.duagenai.design.feature.voice.data.VoiceLiveSession
import ai.duagenai.design.feature.voice.data.VoiceLiveSessionApi
import ai.duagenai.design.feature.voice.data.VoiceLiveSessionMode
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Where a Live Voice call is. */
enum class VoiceLivePhase { Idle, Connecting, Live, Ended, Failed }

enum class VoiceLiveCameraFacing { Back, Front }

/** Who spoke a live caption turn. */
enum class VoiceTranscriptSpeaker { User, Assistant }

/** Why a Live Voice call stopped when a session guard or server reconnect ended it. */
enum class VoiceLiveEndReason {
    CameraTimeLimit,
    AudioSessionLimit,
    ServerReconnect,
}

/** One ordered spoken turn assembled from streaming Gemini Live transcription deltas. */
data class VoiceTranscriptTurn(
    val id: Long,
    val speaker: VoiceTranscriptSpeaker,
    val text: String,
    val isFinal: Boolean = false,
)

/**
 * Everything the Live Voice screen renders.
 *
 * [errorMessage] is either a server sentence that [ApiError] already judged
 * safe to show, or null, in which case the screen shows its own string. It
 * never holds an exception message from the socket, so it cannot carry the token.
 */
data class VoiceLiveUiState(
    val phase: VoiceLivePhase = VoiceLivePhase.Idle,
    val mode: VoiceLiveMode = VoiceLiveMode.Audio,
    val micMuted: Boolean = false,
    val speakerMuted: Boolean = false,
    val captionsEnabled: Boolean = false,
    val transcript: List<VoiceTranscriptTurn> = emptyList(),
    val cameraOn: Boolean = false,
    val cameraFacing: VoiceLiveCameraFacing = VoiceLiveCameraFacing.Back,
    val modelSpeaking: Boolean = false,
    /** Seconds left before the vision guard ends the call; null in audio mode. */
    val visionSecondsLeft: Int? = null,
    /** True when the session time guard ended the call; the screen offers a 1-tap reconnect. */
    val limitReached: Boolean = false,
    val audioFocusState: VoiceAudioFocusState = VoiceAudioFocusState.Idle,
    val duplexBetaEnabled: Boolean = false,
    val activeSessionMode: VoiceLiveSessionMode = VoiceLiveSessionMode.Standard,
    val duplexFallbackNotice: Boolean = false,
    val errorMessage: String? = null,
    val failureCause: FailureCause? = null,
    val endReason: VoiceLiveEndReason? = null,
)

/** Foreground service commands emitted synchronously by [VoiceLiveViewModel]. */
sealed interface VoiceLiveServiceCommand {
    data object Start : VoiceLiveServiceCommand

    data class UpdatePaused(
        val paused: Boolean,
    ) : VoiceLiveServiceCommand

    data object Stop : VoiceLiveServiceCommand
}

/** 16 kHz 16-bit mono PCM microphone. */
interface VoiceLiveMic {
    fun start(
        sampleRate: Int,
        onChunk: (ByteArray) -> Unit,
    )

    fun stop()
}

/** 24 kHz 16-bit mono PCM playback. */
interface VoiceLiveSpeaker {
    fun start(sampleRate: Int)

    fun play(pcm: ByteArray)

    /** Drops everything queued and stops sound at once (barge-in). */
    fun flush()

    /** Pauses playback during transient audio focus loss without tearing down. */
    fun pause() = Unit

    /** Resumes playback when audio focus is regained. */
    fun resume() = Unit

    fun setMuted(muted: Boolean)

    fun stop()
}

/** JPEG frames, already scaled to [maxFrameDim] on the long side. Never written to disk. */
interface VoiceLiveCamera {
    fun start(
        facing: VoiceLiveCameraFacing,
        maxFrameDim: Int,
        onJpeg: (ByteArray) -> Unit,
    )

    fun stop()
}

/**
 * Lets a frame through at most once per [intervalMs]. The camera already
 * captures slowly; this is the hard 1 fps cap on what reaches the socket.
 */
class FrameThrottle(
    private val intervalMs: Long,
    private val clock: () -> Long,
) {
    private var last = Long.MIN_VALUE

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = clock()
        if (last != Long.MIN_VALUE && now - last < intervalMs) return false
        last = now
        return true
    }

    @Synchronized
    fun reset() {
        last = Long.MIN_VALUE
    }
}

/**
 * Live Voice over Gemini Live.
 *
 * Flow: `POST /api/voice/session` → open `wsUrl?access_token=…` → send
 * `setup` → wait for `setupComplete` → stream mic (and, in vision mode,
 * camera) as `realtimeInput` → play `serverContent` audio, flushing on
 * `interrupted`. Every way out (stop, back, socket close, socket failure,
 * `goAway`, the time guard, the ViewModel being cleared) goes through
 * [teardown], which releases the camera, mic and speaker, closes the socket
 * and calls `POST /api/voice/session-end` exactly once so the reserved daily
 * minutes are released.
 */
class VoiceLiveViewModel(
    private val sessions: VoiceLiveSessionApi,
    private val sockets: LiveSocketFactory,
    private val mic: VoiceLiveMic,
    private val speaker: VoiceLiveSpeaker,
    private val camera: VoiceLiveCamera,
    /** Outlives the ViewModel so session-end still runs after the screen is gone. */
    private val endScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    /** Called at most once per connection on teardown when at least one non-blank spoken turn was captured. */
    private val onTranscriptReady: (List<VoiceTranscriptTurn>) -> Unit = {},
    /** Audio focus and API 31+ communication device controller. */
    private val audioSession: VoiceLiveAudioSession = VoiceLiveAudioSession.NoOp,
    /** Foreground service commands emitted directly from foreground user actions and teardown. */
    private val onServiceStateChange: (VoiceLiveServiceCommand) -> Unit = {},
) : ViewModel() {
    private val _uiState = MutableStateFlow(VoiceLiveUiState())
    val uiState: StateFlow<VoiceLiveUiState> = _uiState.asStateFlow()

    private val transcriptLock = Any()
    private val nextTurnId = AtomicLong(1L)
    private val previousTurns = mutableListOf<VoiceTranscriptTurn>()

    @Volatile private var pendingResumptionHandle: String? = null

    /** One attempt: the session, its socket and its guard. Events from an older attempt are ignored. */
    private inner class Connection(
        val mode: VoiceLiveMode,
        val sessionMode: VoiceLiveSessionMode,
        val isFallback: Boolean = false,
        val initialResumptionHandle: String? = null,
    ) {
        @Volatile var session: VoiceLiveSession? = null

        @Volatile var socket: LiveSocket? = null

        @Volatile var setupDone = false

        @Volatile var latestResumptionHandle: String? = initialResumptionHandle
        val isLiveInteractions: Boolean
            get() = session?.isLiveInteractions ?: (sessionMode == VoiceLiveSessionMode.DuplexBeta)
        val ended = AtomicBoolean(false)
        val transcriptHandedOff = AtomicBoolean(false)
        val turns = mutableListOf<VoiceTranscriptTurn>()
        val toolLock = Any()
        val activeToolCallIds = mutableSetOf<String>()
        val cancelledToolCallIds = mutableSetOf<String>()
        var startJob: Job? = null
        var guardJob: Job? = null
        val throttle = FrameThrottle(1_000L, clock)
    }

    @Volatile private var current: Connection? = null

    /** Updates whether new calls request Duplex (English Beta). Defaults to false. */
    fun setDuplexBetaEnabled(enabled: Boolean) {
        _uiState.update { it.copy(duplexBetaEnabled = enabled) }
    }

    /** Dismisses the non-blocking notice shown after falling back from Duplex to standard voice. */
    fun dismissDuplexFallbackNotice() {
        _uiState.update { it.copy(duplexFallbackNotice = false) }
    }

    /** Marks any in-flight tool calls cancelled so stale `function_result` payloads are dropped. */
    fun cancelActiveTools() {
        val connection = current ?: return
        synchronized(connection.toolLock) {
            cancelActiveToolsLocked(connection)
        }
    }

    /**
     * Sends a `function_result` frame for [callId] only while the call is still active
     * and the tool call has not been cancelled by a barge-in or teardown.
     * Returns true when the payload was sent, or false when it was dropped.
     */
    fun sendFunctionResult(
        callId: String,
        name: String,
        result: String,
        isError: Boolean = false,
    ): Boolean {
        val connection = current ?: return false
        if (connection.ended.get() || !connection.setupDone) return false
        val allowed =
            synchronized(connection.toolLock) {
                if (callId in connection.cancelledToolCallIds || !connection.activeToolCallIds.remove(callId)) {
                    false
                } else {
                    true
                }
            }
        if (!allowed || !connection.isLiveInteractions) return false
        return connection.socket?.send(
            LiveInteractionsProtocol.functionResultFrame(
                callId = callId,
                name = name,
                result = result,
                isError = isError,
            ),
        ) == true
    }

    private fun cancelActiveToolsLocked(connection: Connection) {
        connection.cancelledToolCallIds += connection.activeToolCallIds
        connection.activeToolCallIds.clear()
    }

    /** Starts a call in [mode]. Does nothing while a call is connecting or live. */
    fun start(mode: VoiceLiveMode = VoiceLiveMode.Audio) {
        val sessionMode = VoiceLiveSessionMode.fromToggle(_uiState.value.duplexBetaEnabled)
        startInternal(mode, resumptionHandle = null, sessionMode = sessionMode, isFallback = false)
    }

    private fun startInternal(
        mode: VoiceLiveMode,
        resumptionHandle: String?,
        sessionMode: VoiceLiveSessionMode,
        isFallback: Boolean,
    ) {
        val phase = _uiState.value.phase
        if (phase == VoiceLivePhase.Connecting || phase == VoiceLivePhase.Live) return
        val connection =
            Connection(
                mode = mode,
                sessionMode = sessionMode,
                isFallback = isFallback,
                initialResumptionHandle = resumptionHandle,
            )
        pendingResumptionHandle = null
        current = connection
        onServiceStateChange(VoiceLiveServiceCommand.Start)
        _uiState.update {
            it.copy(
                phase = VoiceLivePhase.Connecting,
                mode = mode,
                activeSessionMode = sessionMode,
                cameraOn = if (mode == VoiceLiveMode.Vision) it.cameraOn else false,
                modelSpeaking = false,
                visionSecondsLeft = null,
                limitReached = false,
                audioFocusState = VoiceAudioFocusState.Idle,
                duplexFallbackNotice = isFallback,
                errorMessage = null,
                failureCause = null,
                endReason = null,
            )
        }
        connection.startJob =
            viewModelScope.launch {
                val session =
                    try {
                        sessions.start(mode, sessionMode)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: ApiError) {
                        if (shouldFallbackToStandard(connection)) {
                            fallbackToStandard(connection)
                        } else {
                            fail(connection, e.userMessage, classifyApiError(e))
                        }
                        return@launch
                    } catch (e: Exception) {
                        if (shouldFallbackToStandard(connection)) {
                            fallbackToStandard(connection)
                        } else {
                            fail(connection, null, classifyFailure(e).copy(detail = null))
                        }
                        return@launch
                    }
                connection.session = session
                if (connection.ended.get()) {
                    // Stopped while the session was being minted: release it now.
                    releaseSession(session.sessionId)
                    return@launch
                }
                connection.socket =
                    try {
                        sockets.connect(session.connectUrl(), listenerFor(connection))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (shouldFallbackToStandard(connection)) {
                            fallbackToStandard(connection)
                        } else {
                            fail(connection, null, classifyFailure(e).copy(detail = null))
                        }
                        return@launch
                    }
            }
    }

    /** Ends the call and releases everything. Safe to call more than once. */
    fun stop() {
        current?.let { teardown(it, VoicePhaseAfter.Idle) }
    }

    /** After the time guard or a `goAway`: one tap starts a fresh session with the same camera state. */
    fun reconnect() {
        val wantVision = _uiState.value.cameraOn
        val resumeHandle = pendingResumptionHandle
        val sessionMode = VoiceLiveSessionMode.fromToggle(_uiState.value.duplexBetaEnabled)
        current?.let { teardown(it, VoicePhaseAfter.Idle, keepResumptionHandle = true) }
        startInternal(
            mode = if (wantVision) VoiceLiveMode.Vision else VoiceLiveMode.Audio,
            resumptionHandle = resumeHandle,
            sessionMode = sessionMode,
            isFallback = false,
        )
    }

    fun setMicMuted(muted: Boolean) {
        val wasMuted = _uiState.value.micMuted
        _uiState.update { it.copy(micMuted = muted) }
        val connection = current ?: return
        if (!connection.setupDone || connection.ended.get() || wasMuted == muted) return
        if (muted) {
            mic.stop()
            // Duplex 1 recommends avoiding input.audio.stop; standard Bidi flushes server VAD.
            if (!connection.isLiveInteractions) {
                connection.socket?.send(GeminiLiveProtocol.audioStreamEndFrame())
            }
        } else if (_uiState.value.audioFocusState != VoiceAudioFocusState.TransientPaused) {
            val rate = connection.session?.audio?.inputSampleRate ?: return
            mic.start(rate) { chunk -> onMicChunk(connection, chunk) }
        }
    }

    fun setSpeakerMuted(muted: Boolean) {
        _uiState.update { it.copy(speakerMuted = muted) }
        speaker.setMuted(muted)
    }

    fun toggleCaptions() {
        _uiState.update { it.copy(captionsEnabled = !it.captionsEnabled) }
    }

    /**
     * Camera on needs a `vision` session (the mode is fixed when the session is
     * minted), so an audio call is ended and a vision call started. Camera off
     * keeps the vision call; the guard still applies to it.
     */
    fun setCameraOn(on: Boolean) {
        val state = _uiState.value
        if (!on) {
            _uiState.update { it.copy(cameraOn = false) }
            camera.stop()
            return
        }
        _uiState.update { it.copy(cameraOn = true) }
        val connection = current
        val live = state.phase == VoiceLivePhase.Live || state.phase == VoiceLivePhase.Connecting
        if (live && connection?.mode == VoiceLiveMode.Vision) {
            if (connection.setupDone) startCamera(connection)
            return
        }
        connection?.let { teardown(it, VoicePhaseAfter.Idle, keepCamera = true) }
        start(VoiceLiveMode.Vision)
    }

    fun switchCamera() {
        val next =
            if (_uiState.value.cameraFacing == VoiceLiveCameraFacing.Back) {
                VoiceLiveCameraFacing.Front
            } else {
                VoiceLiveCameraFacing.Back
            }
        _uiState.update { it.copy(cameraFacing = next) }
        val connection = current ?: return
        if (_uiState.value.cameraOn && connection.setupDone && !connection.ended.get()) {
            camera.stop()
            startCamera(connection)
        }
    }

    private fun listenerFor(connection: Connection) =
        object : LiveSocketListener {
            override fun onOpen(socket: LiveSocket) {
                val session = connection.session ?: return
                if (connection.ended.get()) return
                connection.socket = socket
                if (session.isLiveInteractions) {
                    session.interactionId?.let { id ->
                        socket.send(LiveInteractionsProtocol.connectFrame(id))
                    }
                } else {
                    socket.send(GeminiLiveProtocol.setupFrame(session, connection.initialResumptionHandle))
                }
            }

            override fun onMessage(text: String) {
                if (connection.ended.get()) return
                val events =
                    if (connection.isLiveInteractions) {
                        LiveInteractionsProtocol.parse(text)
                    } else {
                        GeminiLiveProtocol.parse(text)
                    }
                for (event in events) handle(connection, event)
            }

            override fun onClosed(code: Int) {
                if (connection.ended.get()) return
                if (!connection.setupDone && shouldFallbackToStandard(connection)) {
                    fallbackToStandard(connection)
                    return
                }
                // A clean close before the guard is still the end of the call.
                teardown(
                    connection = connection,
                    after = if (connection.setupDone) VoicePhaseAfter.Ended else VoicePhaseAfter.Failed,
                    sendComplete = false,
                    failureCause =
                        if (connection.setupDone) {
                            null
                        } else {
                            failureCauseFor(FailureCategory.Server, retryable = true)
                                .copy(recoveryAction = FailureRecoveryAction.Reconnect)
                        },
                )
            }

            override fun onFailure(error: Throwable) {
                if (!connection.setupDone && shouldFallbackToStandard(connection)) {
                    fallbackToStandard(connection)
                    return
                }
                // The raw error text is never shown so it cannot carry the token.
                fail(connection, null, classifyFailure(error).copy(detail = null))
            }
        }

    private fun handle(
        connection: Connection,
        event: GeminiLiveEvent,
    ) {
        val session = connection.session ?: return
        when (event) {
            GeminiLiveEvent.SetupComplete -> {
                if (connection.setupDone) return
                val acquired =
                    audioSession.acquire(
                        object : VoiceLiveAudioSessionListener {
                            override fun onFocusStateChanged(state: VoiceAudioFocusState) {
                                handleAudioFocus(connection, state)
                            }
                        },
                    )
                if (!acquired) {
                    fail(connection, null, failureCauseFor(FailureCategory.AudioFocus, retryable = true))
                    return
                }
                connection.setupDone = true
                _uiState.update { it.copy(phase = VoiceLivePhase.Live) }
                speaker.start(session.audio.outputSampleRate)
                speaker.setMuted(_uiState.value.speakerMuted)
                val focusState = _uiState.value.audioFocusState
                if (focusState == VoiceAudioFocusState.TransientPaused) {
                    speaker.pause()
                    onServiceStateChange(VoiceLiveServiceCommand.UpdatePaused(paused = true))
                } else if (!_uiState.value.micMuted) {
                    mic.start(session.audio.inputSampleRate) { chunk -> onMicChunk(connection, chunk) }
                }
                if (connection.mode == VoiceLiveMode.Vision && _uiState.value.cameraOn) startCamera(connection)
                startGuard(connection, session)
            }

            is GeminiLiveEvent.Audio -> {
                _uiState.update { if (it.modelSpeaking) it else it.copy(modelSpeaking = true) }
                speaker.play(event.pcm)
            }

            is GeminiLiveEvent.InputTranscript -> {
                appendTranscript(connection, VoiceTranscriptSpeaker.User, event.text)
            }

            is GeminiLiveEvent.OutputTranscript -> {
                appendTranscript(
                    connection,
                    VoiceTranscriptSpeaker.Assistant,
                    event.text,
                )
            }

            GeminiLiveEvent.Interrupted -> {
                synchronized(connection.toolLock) {
                    cancelActiveToolsLocked(connection)
                }
                speaker.flush()
                finalizeActiveTurn(connection)
                _uiState.update { it.copy(modelSpeaking = false) }
            }

            GeminiLiveEvent.TurnComplete -> {
                finalizeActiveTurn(connection)
                _uiState.update { it.copy(modelSpeaking = false) }
            }

            is GeminiLiveEvent.SessionResumptionUpdate -> {
                if (event.resumable && !event.newHandle.isNullOrBlank()) {
                    connection.latestResumptionHandle = event.newHandle
                }
            }

            GeminiLiveEvent.GoAway -> {
                pendingResumptionHandle = connection.latestResumptionHandle
                teardown(
                    connection = connection,
                    after = VoicePhaseAfter.LimitReached,
                    keepResumptionHandle = true,
                    failureCause =
                        failureCauseFor(FailureCategory.Server, retryable = true)
                            .copy(recoveryAction = FailureRecoveryAction.Reconnect),
                    endReason = VoiceLiveEndReason.ServerReconnect,
                )
            }

            is GeminiLiveEvent.FunctionCall -> {
                synchronized(connection.toolLock) {
                    if (event.callId !in connection.cancelledToolCallIds) {
                        connection.activeToolCallIds += event.callId
                    }
                }
            }

            GeminiLiveEvent.SessionReconnectRequired -> {
                teardown(
                    connection = connection,
                    after = VoicePhaseAfter.LimitReached,
                    sendComplete = false,
                    sendDisconnect = true,
                    failureCause =
                        failureCauseFor(FailureCategory.Server, retryable = true)
                            .copy(recoveryAction = FailureRecoveryAction.Reconnect),
                    endReason = VoiceLiveEndReason.ServerReconnect,
                )
            }

            GeminiLiveEvent.SessionCompleted -> {
                teardown(connection, VoicePhaseAfter.Ended, sendComplete = false)
            }

            is GeminiLiveEvent.Error -> {
                if (!connection.setupDone && shouldFallbackToStandard(connection)) {
                    fallbackToStandard(connection)
                } else {
                    fail(connection, null, classifyProtocolError(event.code))
                }
            }
        }
    }

    private fun handleAudioFocus(
        connection: Connection,
        state: VoiceAudioFocusState,
    ) {
        if (connection.ended.get() || current !== connection) return
        _uiState.update { it.copy(audioFocusState = state) }
        when (state) {
            VoiceAudioFocusState.Active -> {
                if (connection.setupDone) {
                    speaker.resume()
                    onServiceStateChange(VoiceLiveServiceCommand.UpdatePaused(paused = false))
                    if (!_uiState.value.micMuted) {
                        val rate = connection.session?.audio?.inputSampleRate ?: return
                        mic.start(rate) { chunk -> onMicChunk(connection, chunk) }
                    }
                }
            }

            VoiceAudioFocusState.TransientPaused -> {
                speaker.pause()
                mic.stop()
                if (connection.setupDone && !connection.isLiveInteractions) {
                    connection.socket?.send(GeminiLiveProtocol.audioStreamEndFrame())
                }
                onServiceStateChange(VoiceLiveServiceCommand.UpdatePaused(paused = true))
            }

            VoiceAudioFocusState.Lost -> {
                teardown(
                    connection = connection,
                    after = VoicePhaseAfter.Ended,
                    failureCause = failureCauseFor(FailureCategory.AudioFocus, retryable = true),
                )
            }

            VoiceAudioFocusState.Failed -> {
                fail(connection, null, failureCauseFor(FailureCategory.AudioFocus, retryable = true))
            }

            VoiceAudioFocusState.Idle -> {
                Unit
            }
        }
    }

    private fun appendTranscript(
        connection: Connection,
        speaker: VoiceTranscriptSpeaker,
        delta: String,
    ) {
        if (delta.isEmpty()) return
        val snapshot =
            synchronized(transcriptLock) {
                val turns = connection.turns
                val last = turns.lastOrNull()
                if (last != null && !last.isFinal && last.speaker == speaker) {
                    turns[turns.lastIndex] = last.copy(text = last.text + delta)
                } else {
                    finalizeActiveTurnLocked(turns)
                    turns +=
                        VoiceTranscriptTurn(
                            id = nextTurnId.getAndIncrement(),
                            speaker = speaker,
                            text = delta,
                            isFinal = false,
                        )
                }
                previousTurns + turns
            }
        if (current === connection) {
            _uiState.update { it.copy(transcript = snapshot) }
        }
    }

    private fun finalizeActiveTurn(connection: Connection) {
        val snapshot =
            synchronized(transcriptLock) {
                if (!finalizeActiveTurnLocked(connection.turns)) return
                previousTurns + connection.turns
            }
        if (current === connection) {
            _uiState.update { it.copy(transcript = snapshot) }
        }
    }

    private fun finalizeActiveTurnLocked(turns: MutableList<VoiceTranscriptTurn>): Boolean {
        val last = turns.lastOrNull() ?: return false
        if (last.isFinal) return false
        val trimmed = last.text.trim()
        if (trimmed.isEmpty()) {
            turns.removeAt(turns.lastIndex)
        } else {
            turns[turns.lastIndex] = last.copy(text = trimmed, isFinal = true)
        }
        return true
    }

    private fun onMicChunk(
        connection: Connection,
        chunk: ByteArray,
    ) {
        if (!connection.setupDone || connection.ended.get() || _uiState.value.micMuted) return
        val rate = connection.session?.audio?.inputSampleRate ?: return
        val frame =
            if (connection.isLiveInteractions) {
                LiveInteractionsProtocol.audioAppendFrame(chunk)
            } else {
                GeminiLiveProtocol.audioFrame(chunk, rate)
            }
        connection.socket?.send(frame)
    }

    private fun startCamera(connection: Connection) {
        val video = connection.session?.video ?: return
        connection.throttle.reset()
        camera.start(_uiState.value.cameraFacing, video.maxFrameDim) { jpeg ->
            if (!connection.setupDone || connection.ended.get() || !_uiState.value.cameraOn) return@start
            if (!connection.throttle.tryAcquire()) return@start
            val frame =
                if (connection.isLiveInteractions) {
                    LiveInteractionsProtocol.videoAppendFrame(jpeg, video.mimeType)
                } else {
                    GeminiLiveProtocol.videoFrame(jpeg, video.mimeType)
                }
            connection.socket?.send(frame)
        }
    }

    /**
     * Ends the call before Google does. Vision: [VISION_GUARD_SECONDS] (115 s,
     * under the 2-minute audio+video cap). Audio: the seconds dua-api reserved.
     */
    private fun startGuard(
        connection: Connection,
        session: VoiceLiveSession,
    ) {
        val limit = guardSecondsFor(session)
        if (limit <= 0) return
        val showCountdown = connection.mode == VoiceLiveMode.Vision
        connection.guardJob =
            viewModelScope.launch {
                for (elapsed in 0 until limit) {
                    if (showCountdown) _uiState.update { it.copy(visionSecondsLeft = limit - elapsed) }
                    delay(1_000L)
                }
                val reason =
                    if (connection.mode == VoiceLiveMode.Vision) {
                        VoiceLiveEndReason.CameraTimeLimit
                    } else {
                        VoiceLiveEndReason.AudioSessionLimit
                    }
                teardown(
                    connection = connection,
                    after = VoicePhaseAfter.LimitReached,
                    failureCause =
                        failureCauseFor(FailureCategory.SessionLimit, retryable = true)
                            .copy(recoveryAction = FailureRecoveryAction.Reconnect),
                    endReason = reason,
                )
            }
    }

    private fun shouldFallbackToStandard(connection: Connection): Boolean =
        connection.sessionMode == VoiceLiveSessionMode.DuplexBeta && !connection.isFallback

    private fun fallbackToStandard(connection: Connection) {
        if (!shouldFallbackToStandard(connection)) return
        if (!teardown(connection, VoicePhaseAfter.Idle, keepCamera = connection.mode == VoiceLiveMode.Vision)) return
        if (current !== connection) return
        startInternal(
            mode = connection.mode,
            resumptionHandle = null,
            sessionMode = VoiceLiveSessionMode.Standard,
            isFallback = true,
        )
    }

    private fun classifyApiError(error: ApiError): FailureCause {
        val base = classifyFailure(error)
        if (error.status == 429 &&
            base.category != FailureCategory.SessionLimit &&
            classifyFailureMessage(error.userMessage, retryable = error.retryable).category ==
            FailureCategory.SessionLimit
        ) {
            val safeDetail = error.userMessage.trim().takeIf { it.isNotEmpty() }
            return failureCauseFor(FailureCategory.SessionLimit, detail = safeDetail, retryable = false)
        }
        return base
    }

    private fun classifyProtocolError(code: String?): FailureCause {
        val classified = classifyFailureMessage(code, retryable = true).copy(detail = null)
        return if (classified.category == FailureCategory.Unknown) {
            failureCauseFor(FailureCategory.Server, retryable = true)
        } else {
            classified
        }
    }

    private fun fail(
        connection: Connection,
        message: String?,
        cause: FailureCause,
    ) {
        if (teardown(connection, VoicePhaseAfter.Failed, failureCause = cause) && current === connection) {
            _uiState.update { it.copy(errorMessage = message) }
        }
    }

    private enum class VoicePhaseAfter { Idle, Ended, Failed, LimitReached }

    /** Releases everything for [connection] once. Returns false when it was already torn down. */
    private fun teardown(
        connection: Connection,
        after: VoicePhaseAfter,
        keepCamera: Boolean = false,
        keepResumptionHandle: Boolean = false,
        sendComplete: Boolean = true,
        sendDisconnect: Boolean = false,
        failureCause: FailureCause? = null,
        endReason: VoiceLiveEndReason? = null,
    ): Boolean {
        if (!connection.ended.compareAndSet(false, true)) return false
        connection.guardJob?.cancel()
        synchronized(connection.toolLock) {
            cancelActiveToolsLocked(connection)
        }
        if (!keepResumptionHandle) {
            pendingResumptionHandle = null
        }
        // startJob is left to finish: if the server already minted a session,
        // the `ended` check in start() releases it.
        camera.stop()
        mic.stop()
        speaker.stop()
        audioSession.release()
        onServiceStateChange(VoiceLiveServiceCommand.Stop)
        if (connection.isLiveInteractions) {
            val socket = connection.socket
            if (socket != null) {
                when {
                    sendDisconnect -> socket.send(LiveInteractionsProtocol.disconnectFrame())
                    sendComplete -> socket.send(LiveInteractionsProtocol.completeFrame())
                }
            }
        }
        connection.socket?.close()
        connection.session?.let { releaseSession(it.sessionId) }
        var handoffTurns: List<VoiceTranscriptTurn> = emptyList()
        val finalTranscript =
            synchronized(transcriptLock) {
                finalizeActiveTurnLocked(connection.turns)
                val nonBlank =
                    connection.turns.mapNotNull { turn ->
                        turn.text
                            .trim()
                            .takeIf { it.isNotEmpty() }
                            ?.let { turn.copy(text = it, isFinal = true) }
                    }
                if (connection.transcriptHandedOff.compareAndSet(false, true)) {
                    handoffTurns = nonBlank
                    previousTurns += nonBlank
                    connection.turns.clear()
                }
                previousTurns.toList()
            }
        if (handoffTurns.isNotEmpty()) {
            onTranscriptReady(handoffTurns)
        }
        if (current === connection) {
            _uiState.update {
                it.copy(
                    phase =
                        when (after) {
                            VoicePhaseAfter.Idle -> VoiceLivePhase.Idle
                            VoicePhaseAfter.Ended, VoicePhaseAfter.LimitReached -> VoiceLivePhase.Ended
                            VoicePhaseAfter.Failed -> VoiceLivePhase.Failed
                        },
                    cameraOn = if (keepCamera || after == VoicePhaseAfter.LimitReached) it.cameraOn else false,
                    modelSpeaking = false,
                    visionSecondsLeft = null,
                    limitReached = after == VoicePhaseAfter.LimitReached,
                    audioFocusState = VoiceAudioFocusState.Idle,
                    transcript = finalTranscript,
                    errorMessage = if (after == VoicePhaseAfter.Idle) null else it.errorMessage,
                    failureCause = if (after == VoicePhaseAfter.Idle) null else failureCause,
                    endReason = if (after == VoicePhaseAfter.Idle) null else endReason,
                )
            }
        }
        return true
    }

    private fun releaseSession(sessionId: String) {
        endScope.launch {
            withContext(NonCancellable) {
                // Best effort: an unreleased reservation expires on the server anyway.
                runCatching { sessions.end(sessionId) }
            }
        }
    }

    override fun onCleared() {
        stop()
    }

    companion object {
        /** Google ends audio+video sessions at 2 minutes; stop 5 s before. */
        const val VISION_GUARD_SECONDS = 115

        fun guardSecondsFor(session: VoiceLiveSession): Int {
            val reserved = session.maxSeconds
            return if (session.mode == VoiceLiveMode.Vision) {
                if (reserved > 0) minOf(reserved, VISION_GUARD_SECONDS) else VISION_GUARD_SECONDS
            } else {
                reserved
            }
        }

        /** The production wiring: dua-api, the RFC 6455 socket, device media, focus/routing and FGS. */
        fun create(
            context: Context,
            onTranscriptReady: (List<VoiceTranscriptTurn>) -> Unit = {},
        ): VoiceLiveViewModel {
            val appContext = context.applicationContext ?: context
            return VoiceLiveViewModel(
                sessions = RemoteVoiceLiveSessionApi(),
                sockets = LiveSocketFactory.Default,
                mic = AudioRecordMic(),
                speaker = AudioTrackSpeaker(),
                camera = Camera2FrameSource(appContext),
                onTranscriptReady = onTranscriptReady,
                audioSession = PlatformVoiceLiveAudioSession(appContext),
                onServiceStateChange = { command ->
                    when (command) {
                        VoiceLiveServiceCommand.Start -> {
                            VoiceLiveService.start(appContext)
                        }

                        is VoiceLiveServiceCommand.UpdatePaused -> {
                            VoiceLiveService.updatePaused(appContext, command.paused)
                        }

                        VoiceLiveServiceCommand.Stop -> {
                            VoiceLiveService.stop(appContext)
                        }
                    }
                },
            )
        }
    }
}
