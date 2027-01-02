package ai.duagenai.design.feature.voice.ui

import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.LiveSocket
import ai.duagenai.design.core.network.LiveSocketFactory
import ai.duagenai.design.core.network.LiveSocketListener
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.FailureRecoveryAction
import ai.duagenai.design.feature.voice.data.LiveInteractionsProtocol
import ai.duagenai.design.feature.voice.data.VoiceLiveAudioFormat
import ai.duagenai.design.feature.voice.data.VoiceLiveMode
import ai.duagenai.design.feature.voice.data.VoiceLiveSession
import ai.duagenai.design.feature.voice.data.VoiceLiveSessionApi
import ai.duagenai.design.feature.voice.data.VoiceLiveSessionMode
import ai.duagenai.design.feature.voice.data.VoiceLiveVideoFormat
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Base64
import android.view.Surface
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class VoiceLiveViewModelTest {
    private val dispatcher: TestDispatcher = StandardTestDispatcher()
    private val token = "auth_tokens/SECRET-ephemeral-xyz"

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ------------------------------------------------------------------ fakes

    private fun session(
        mode: VoiceLiveMode,
        id: String = "s-${mode.wire}",
        maxSeconds: Int = 600,
        sessionMode: VoiceLiveSessionMode = VoiceLiveSessionMode.Standard,
    ) = VoiceLiveSession(
        sessionId = id,
        provider = "gemini",
        mode = mode,
        wsUrl =
            if (sessionMode == VoiceLiveSessionMode.DuplexBeta) {
                LiveInteractionsProtocol.WS_URL
            } else {
                "wss://generativelanguage.googleapis.com/ws/x"
            },
        model = if (sessionMode == VoiceLiveSessionMode.DuplexBeta) "gemini-live-duplex-1" else "gemini-3.8-live",
        token = token,
        expiresAt = 0,
        maxSeconds = maxSeconds,
        instructions = "Be brief.",
        voice = if (sessionMode == VoiceLiveSessionMode.DuplexBeta) "Fola" else "Aoede",
        audio = VoiceLiveAudioFormat(),
        video = if (mode == VoiceLiveMode.Vision) VoiceLiveVideoFormat() else null,
        apiVersion = "v1beta",
        transport = sessionMode.transport,
        interactionId = if (sessionMode == VoiceLiveSessionMode.DuplexBeta) "int-$id" else null,
    )

    private inner class FakeSessions : VoiceLiveSessionApi {
        val started = mutableListOf<VoiceLiveMode>()
        val startedSessionModes = mutableListOf<VoiceLiveSessionMode>()
        val ended = mutableListOf<String>()
        var failWith: Exception? = null
        var failDuplexWith: Exception? = null
        var maxSeconds = 600

        override suspend fun start(mode: VoiceLiveMode): VoiceLiveSession = start(mode, VoiceLiveSessionMode.Standard)

        override suspend fun start(
            mode: VoiceLiveMode,
            sessionMode: VoiceLiveSessionMode,
        ): VoiceLiveSession {
            startedSessionModes += sessionMode
            if (sessionMode == VoiceLiveSessionMode.DuplexBeta) {
                failDuplexWith?.let { throw it }
            }
            failWith?.let { throw it }
            started += mode
            return session(mode, id = "s${started.size}", maxSeconds = maxSeconds, sessionMode = sessionMode)
        }

        override suspend fun end(sessionId: String) {
            ended += sessionId
        }
    }

    private class FakeSocket : LiveSocket {
        val sent = mutableListOf<String>()
        var closed = false

        override fun send(text: String): Boolean {
            if (closed) return false
            sent += text
            return true
        }

        override fun close(code: Int) {
            closed = true
        }
    }

    private class FakeSockets : LiveSocketFactory {
        val urls = mutableListOf<String>()
        val sockets = mutableListOf<FakeSocket>()
        val listeners = mutableListOf<LiveSocketListener>()
        var failWith: Exception? = null

        override fun connect(
            url: String,
            listener: LiveSocketListener,
        ): LiveSocket {
            failWith?.let { throw it }
            urls += url
            listeners += listener
            return FakeSocket().also { sockets += it }
        }

        val socket get() = sockets.last()
        val listener get() = listeners.last()
    }

    private class FakeMic : VoiceLiveMic {
        var rate = 0
        var running = false
        var onChunk: ((ByteArray) -> Unit)? = null

        override fun start(
            sampleRate: Int,
            onChunk: (ByteArray) -> Unit,
        ) {
            rate = sampleRate
            running = true
            this.onChunk = onChunk
        }

        override fun stop() {
            running = false
        }
    }

    private class FakeSpeaker : VoiceLiveSpeaker {
        var rate = 0
        var running = false
        var flushes = 0
        var pauseCount = 0
        var resumeCount = 0
        val played = mutableListOf<ByteArray>()

        override fun start(sampleRate: Int) {
            rate = sampleRate
            running = true
        }

        override fun play(pcm: ByteArray) {
            played += pcm
        }

        override fun flush() {
            flushes++
        }

        override fun pause() {
            pauseCount++
        }

        override fun resume() {
            resumeCount++
        }

        override fun setMuted(muted: Boolean) = Unit

        override fun stop() {
            running = false
        }
    }

    private class FakeAudioSession : VoiceLiveAudioSession {
        var acquireResult = true
        var acquireCount = 0
        var releaseCount = 0
        var listener: VoiceLiveAudioSessionListener? = null

        override fun acquire(listener: VoiceLiveAudioSessionListener): Boolean {
            acquireCount++
            this.listener = listener
            return acquireResult
        }

        override fun release() {
            releaseCount++
            listener = null
        }
    }

    private class FakeCamera : VoiceLiveCamera {
        var running = false
        var facing: VoiceLiveCameraFacing? = null
        var maxDim = 0
        var onJpeg: ((ByteArray) -> Unit)? = null

        override fun start(
            facing: VoiceLiveCameraFacing,
            maxFrameDim: Int,
            onJpeg: (ByteArray) -> Unit,
        ) {
            running = true
            this.facing = facing
            maxDim = maxFrameDim
            this.onJpeg = onJpeg
        }

        override fun stop() {
            running = false
        }
    }

    private var now = 0L
    private val sessions = FakeSessions()
    private val sockets = FakeSockets()
    private val mic = FakeMic()
    private val speaker = FakeSpeaker()
    private val camera = FakeCamera()
    private val audioSession = FakeAudioSession()
    private val serviceCommands = mutableListOf<VoiceLiveServiceCommand>()

    private fun viewModel(onTranscriptReady: (List<VoiceTranscriptTurn>) -> Unit = {}) =
        VoiceLiveViewModel(
            sessions = sessions,
            sockets = sockets,
            mic = mic,
            speaker = speaker,
            camera = camera,
            endScope = CoroutineScope(dispatcher),
            clock = { now },
            onTranscriptReady = onTranscriptReady,
            audioSession = audioSession,
            onServiceStateChange = { serviceCommands += it },
        )

    private fun realtimeKind(frame: String): String? =
        JSONObject(frame)
            .optJSONObject("realtimeInput")
            ?.keys()
            ?.asSequence()
            ?.firstOrNull()

    // ------------------------------------------------------------------ tests

    @Test
    fun `audio call sends setup on open and streams the mic only after setupComplete`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            assertEquals(VoiceLivePhase.Connecting, vm.uiState.value.phase)
            runCurrent()

            assertEquals(listOf(VoiceLiveMode.Audio), sessions.started)
            assertTrue(sockets.urls.single().endsWith("?access_token=auth_tokens%2FSECRET-ephemeral-xyz"))

            sockets.listener.onOpen(sockets.socket)
            val setup = JSONObject(sockets.socket.sent.single()).getJSONObject("setup")
            assertEquals("models/gemini-3.8-live", setup.getString("model"))
            assertFalse(mic.running)

            sockets.listener.onMessage("""{"setupComplete":{}}""")
            assertEquals(VoiceLivePhase.Live, vm.uiState.value.phase)
            assertTrue(mic.running)
            assertEquals(16_000, mic.rate)
            assertEquals(24_000, speaker.rate)
            assertFalse(camera.running)

            mic.onChunk!!(byteArrayOf(1, 2, 3, 4))
            val audio = JSONObject(sockets.socket.sent.last()).getJSONObject("realtimeInput").getJSONObject("audio")
            assertEquals("audio/pcm;rate=16000", audio.getString("mimeType"))

            vm.setMicMuted(true)
            val count = sockets.socket.sent.size
            mic.onChunk!!(byteArrayOf(5, 6))
            assertEquals(count, sockets.socket.sent.size)
            assertNull(vm.uiState.value.visionSecondsLeft)

            vm.stop()
            advanceUntilIdle()
        }

    @Test
    fun `model audio plays and interrupted flushes playback for barge-in`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")

            val b64 = Base64.encodeToString(byteArrayOf(9, 9, 9, 9), Base64.NO_WRAP)
            sockets.listener.onMessage(
                """{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm;rate=24000","data":"$b64"}}]}}}""",
            )
            assertEquals(1, speaker.played.size)
            assertTrue(vm.uiState.value.modelSpeaking)

            sockets.listener.onMessage("""{"serverContent":{"interrupted":true}}""")
            assertEquals(1, speaker.flushes)
            assertFalse(vm.uiState.value.modelSpeaking)
            // The call goes on after a barge-in.
            assertEquals(VoiceLivePhase.Live, vm.uiState.value.phase)

            vm.stop()
            advanceUntilIdle()
        }

    @Test
    fun `camera on starts a vision session and frames are capped at 1 fps`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.setCameraOn(true)
            runCurrent()
            assertEquals(listOf(VoiceLiveMode.Vision), sessions.started)
            assertEquals(VoiceLiveMode.Vision, vm.uiState.value.mode)

            sockets.listener.onOpen(sockets.socket)
            assertFalse(camera.running)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            assertTrue(camera.running)
            assertEquals(768, camera.maxDim)
            assertEquals(VoiceLiveCameraFacing.Back, camera.facing)

            val frame = byteArrayOf(-1, -40, -1)
            camera.onJpeg!!(frame)
            camera.onJpeg!!(frame)
            now += 999
            camera.onJpeg!!(frame)
            assertEquals(1, sockets.socket.sent.count { realtimeKind(it) == "video" })
            now += 1
            camera.onJpeg!!(frame)
            assertEquals(2, sockets.socket.sent.count { realtimeKind(it) == "video" })
            val video = JSONObject(sockets.socket.sent.last()).getJSONObject("realtimeInput").getJSONObject("video")
            assertEquals("image/jpeg", video.getString("mimeType"))

            vm.switchCamera()
            assertEquals(VoiceLiveCameraFacing.Front, camera.facing)
            assertTrue(camera.running)

            vm.stop()
            advanceUntilIdle()
        }

    @Test
    fun `turning the camera on during an audio call ends it and starts a vision call`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            val audioSocket = sockets.socket

            vm.setCameraOn(true)
            runCurrent()
            advanceUntilIdle()

            assertTrue(audioSocket.closed)
            assertEquals(listOf("s1"), sessions.ended)
            assertEquals(listOf(VoiceLiveMode.Audio, VoiceLiveMode.Vision), sessions.started)
            assertTrue(vm.uiState.value.cameraOn)

            vm.stop()
            advanceUntilIdle()
        }

    @Test
    fun `vision guard stops at 115 seconds and releases camera, mic and session`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.setCameraOn(true)
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            runCurrent()
            assertEquals(115, vm.uiState.value.visionSecondsLeft)

            advanceTimeBy(114_000)
            runCurrent()
            assertEquals(VoiceLivePhase.Live, vm.uiState.value.phase)
            assertEquals(1, vm.uiState.value.visionSecondsLeft)
            assertTrue(camera.running)

            advanceTimeBy(1_001)
            runCurrent()
            advanceUntilIdle()
            val state = vm.uiState.value
            assertEquals(VoiceLivePhase.Ended, state.phase)
            assertTrue(state.limitReached)
            assertNull(state.visionSecondsLeft)
            assertFalse(camera.running)
            assertFalse(mic.running)
            assertFalse(speaker.running)
            assertTrue(sockets.socket.closed)
            assertEquals(listOf("s1"), sessions.ended)

            // One tap reconnects with the camera still on.
            vm.reconnect()
            runCurrent()
            assertEquals(listOf(VoiceLiveMode.Vision, VoiceLiveMode.Vision), sessions.started)
            assertEquals(VoiceLivePhase.Connecting, vm.uiState.value.phase)
            assertEquals(listOf("s1"), sessions.ended)

            vm.stop()
            advanceUntilIdle()
        }

    @Test
    fun `guard follows a shorter server reservation`() {
        assertEquals(115, VoiceLiveViewModel.guardSecondsFor(session(VoiceLiveMode.Vision, maxSeconds = 600)))
        assertEquals(60, VoiceLiveViewModel.guardSecondsFor(session(VoiceLiveMode.Vision, maxSeconds = 60)))
        assertEquals(600, VoiceLiveViewModel.guardSecondsFor(session(VoiceLiveMode.Audio, maxSeconds = 600)))
    }

    @Test
    fun `stop ends the session exactly once`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")

            vm.stop()
            vm.stop()
            sockets.listener.onClosed(1000)
            advanceUntilIdle()

            assertEquals(listOf("s1"), sessions.ended)
            assertEquals(VoiceLivePhase.Idle, vm.uiState.value.phase)
            assertFalse(mic.running)
            assertTrue(sockets.socket.closed)
        }

    @Test
    fun `socket failure ends the session and never shows the token`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onFailure(IOException("handshake failed for ${sockets.urls.single()}"))
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(VoiceLivePhase.Failed, state.phase)
            assertFalse(state.toString().contains("SECRET"))
            assertNull(state.errorMessage)
            assertEquals(listOf("s1"), sessions.ended)
        }

    @Test
    fun `goAway ends the call and offers reconnect`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            sockets.listener.onMessage("""{"goAway":{"timeLeft":"5s"}}""")
            advanceUntilIdle()

            assertTrue(vm.uiState.value.limitReached)
            assertEquals(listOf("s1"), sessions.ended)
        }

    @Test
    fun `a refused start shows the server sentence and opens no socket`() =
        runTest(dispatcher) {
            sessions.failWith =
                ApiError(429, retryable = true, userMessage = "Daily live voice limit reached (30 min).")
            val vm = viewModel()
            vm.start()
            advanceUntilIdle()

            assertEquals(VoiceLivePhase.Failed, vm.uiState.value.phase)
            assertEquals("Daily live voice limit reached (30 min).", vm.uiState.value.errorMessage)
            assertTrue(sockets.urls.isEmpty())
            assertTrue(sessions.ended.isEmpty())
        }

    @Test
    fun `frame throttle allows one frame per interval`() {
        var clock = 0L
        val throttle = FrameThrottle(1_000L) { clock }
        assertTrue(throttle.tryAcquire())
        assertFalse(throttle.tryAcquire())
        clock = 999
        assertFalse(throttle.tryAcquire())
        clock = 1_000
        assertTrue(throttle.tryAcquire())
    }

    @Test
    fun `streaming transcripts assemble ordered turns and finalize on speaker change, turnComplete, and interrupted`() =
        runTest(dispatcher) {
            val vm = viewModel()
            assertFalse(vm.uiState.value.captionsEnabled)
            vm.toggleCaptions()
            assertTrue(vm.uiState.value.captionsEnabled)
            vm.toggleCaptions()
            assertFalse(vm.uiState.value.captionsEnabled)

            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")

            sockets.listener.onMessage("""{"serverContent":{"inputTranscription":{"text":"Plan"}}}""")
            sockets.listener.onMessage("""{"serverContent":{"inputTranscription":{"text":" my day"}}}""")
            assertEquals(1, vm.uiState.value.transcript.size)
            assertEquals(
                VoiceTranscriptSpeaker.User,
                vm.uiState.value.transcript[0]
                    .speaker,
            )
            assertEquals(
                "Plan my day",
                vm.uiState.value.transcript[0]
                    .text,
            )
            assertFalse(
                vm.uiState.value.transcript[0]
                    .isFinal,
            )

            // Speaker change finalizes user turn and starts assistant turn.
            sockets.listener.onMessage("""{"serverContent":{"outputTranscription":{"text":"Sure,"}}}""")
            sockets.listener.onMessage("""{"serverContent":{"outputTranscription":{"text":" let's start."}}}""")
            assertEquals(2, vm.uiState.value.transcript.size)
            assertTrue(
                vm.uiState.value.transcript[0]
                    .isFinal,
            )
            assertEquals(
                VoiceTranscriptSpeaker.Assistant,
                vm.uiState.value.transcript[1]
                    .speaker,
            )
            assertEquals(
                "Sure, let's start.",
                vm.uiState.value.transcript[1]
                    .text,
            )
            assertFalse(
                vm.uiState.value.transcript[1]
                    .isFinal,
            )

            // TurnComplete finalizes the assistant turn.
            sockets.listener.onMessage("""{"serverContent":{"turnComplete":true}}""")
            assertTrue(
                vm.uiState.value.transcript[1]
                    .isFinal,
            )

            // Barge-in (Interrupted) finalizes the in-progress turn cleanly.
            sockets.listener.onMessage("""{"serverContent":{"outputTranscription":{"text":"Next up"}}}""")
            assertEquals(3, vm.uiState.value.transcript.size)
            assertFalse(
                vm.uiState.value.transcript[2]
                    .isFinal,
            )
            sockets.listener.onMessage("""{"serverContent":{"interrupted":true}}""")
            assertTrue(
                vm.uiState.value.transcript[2]
                    .isFinal,
            )

            vm.stop()
            advanceUntilIdle()
        }

    @Test
    fun `teardown hands off captured spoken turns exactly once even on repeated stop and close`() =
        runTest(dispatcher) {
            val handoffs = mutableListOf<List<VoiceTranscriptTurn>>()
            val vm = viewModel(onTranscriptReady = { handoffs += it })
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")

            sockets.listener.onMessage("""{"serverContent":{"inputTranscription":{"text":"Hello Dua"}}}""")
            sockets.listener.onMessage("""{"serverContent":{"outputTranscription":{"text":"Hi there!"}}}""")

            vm.stop()
            vm.stop()
            sockets.listener.onClosed(1000)
            advanceUntilIdle()

            assertEquals(1, handoffs.size)
            assertEquals(2, handoffs.single().size)
            assertEquals(VoiceTranscriptSpeaker.User, handoffs.single()[0].speaker)
            assertEquals("Hello Dua", handoffs.single()[0].text)
            assertEquals(VoiceTranscriptSpeaker.Assistant, handoffs.single()[1].speaker)
            assertEquals("Hi there!", handoffs.single()[1].text)
            assertTrue(handoffs.single().all { it.isFinal })
        }

    @Test
    fun `teardown with no spoken turns skips transcript handoff`() =
        runTest(dispatcher) {
            val handoffs = mutableListOf<List<VoiceTranscriptTurn>>()
            val vm = viewModel(onTranscriptReady = { handoffs += it })
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            sockets.listener.onMessage("""{"serverContent":{"inputTranscription":{"text":"   "}}}""")

            vm.stop()
            advanceUntilIdle()

            assertTrue(handoffs.isEmpty())
        }

    @Test
    fun `surfaceRotationToDegrees maps Surface rotation constants`() {
        assertEquals(0, Camera2FrameSource.surfaceRotationToDegrees(Surface.ROTATION_0))
        assertEquals(90, Camera2FrameSource.surfaceRotationToDegrees(Surface.ROTATION_90))
        assertEquals(180, Camera2FrameSource.surfaceRotationToDegrees(Surface.ROTATION_180))
        assertEquals(270, Camera2FrameSource.surfaceRotationToDegrees(Surface.ROTATION_270))
    }

    @Test
    fun `frameRotationDegrees accounts for display rotation for front and back cameras`() {
        val back = VoiceLiveCameraFacing.Back
        val front = VoiceLiveCameraFacing.Front

        // Phone back camera (sensorOrientation = 90)
        assertEquals(90, Camera2FrameSource.frameRotationDegrees(90, 0, back))
        assertEquals(0, Camera2FrameSource.frameRotationDegrees(90, 90, back))
        assertEquals(270, Camera2FrameSource.frameRotationDegrees(90, 180, back))
        assertEquals(180, Camera2FrameSource.frameRotationDegrees(90, 270, back))

        // Phone front camera (sensorOrientation = 270)
        assertEquals(270, Camera2FrameSource.frameRotationDegrees(270, 0, front))
        assertEquals(0, Camera2FrameSource.frameRotationDegrees(270, 90, front))
        assertEquals(90, Camera2FrameSource.frameRotationDegrees(270, 180, front))
        assertEquals(180, Camera2FrameSource.frameRotationDegrees(270, 270, front))

        // Natural-landscape tablet back camera (sensorOrientation = 0)
        assertEquals(0, Camera2FrameSource.frameRotationDegrees(0, 0, back))
        assertEquals(270, Camera2FrameSource.frameRotationDegrees(0, 90, back))
        assertEquals(180, Camera2FrameSource.frameRotationDegrees(0, 180, back))
        assertEquals(90, Camera2FrameSource.frameRotationDegrees(0, 270, back))
    }

    @Test
    fun `muting stops mic and sends audioStreamEnd and unmuting restarts mic`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            assertTrue(mic.running)

            vm.setMicMuted(true)
            assertFalse(mic.running)
            val endFrame = JSONObject(sockets.socket.sent.last()).getJSONObject("realtimeInput")
            assertTrue(endFrame.getBoolean("audioStreamEnd"))

            vm.setMicMuted(false)
            assertTrue(mic.running)

            vm.stop()
            advanceUntilIdle()
        }

    @Test
    fun `audio focus transient loss pauses audio and keeps service active until gain`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            assertEquals(1, audioSession.acquireCount)
            assertEquals(listOf(VoiceLiveServiceCommand.Start), serviceCommands)

            audioSession.listener!!.onFocusStateChanged(VoiceAudioFocusState.TransientPaused)
            assertEquals(VoiceAudioFocusState.TransientPaused, vm.uiState.value.audioFocusState)
            assertEquals(1, speaker.pauseCount)
            assertFalse(mic.running)
            val pausedFrame = JSONObject(sockets.socket.sent.last()).getJSONObject("realtimeInput")
            assertTrue(pausedFrame.getBoolean("audioStreamEnd"))
            assertEquals(VoiceLiveServiceCommand.UpdatePaused(paused = true), serviceCommands.last())
            assertEquals(VoiceLivePhase.Live, vm.uiState.value.phase)

            audioSession.listener!!.onFocusStateChanged(VoiceAudioFocusState.Active)
            assertEquals(VoiceAudioFocusState.Active, vm.uiState.value.audioFocusState)
            assertEquals(1, speaker.resumeCount)
            assertTrue(mic.running)
            assertEquals(VoiceLiveServiceCommand.UpdatePaused(paused = false), serviceCommands.last())

            vm.stop()
            advanceUntilIdle()
            assertEquals(1, audioSession.releaseCount)
            assertEquals(VoiceLiveServiceCommand.Stop, serviceCommands.last())
        }

    @Test
    fun `permanent audio focus loss tears down audio, focus, and foreground service`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")

            audioSession.listener!!.onFocusStateChanged(VoiceAudioFocusState.Lost)
            advanceUntilIdle()

            assertEquals(VoiceLivePhase.Ended, vm.uiState.value.phase)
            assertFalse(mic.running)
            assertFalse(speaker.running)
            assertEquals(1, audioSession.releaseCount)
            assertEquals(VoiceLiveServiceCommand.Stop, serviceCommands.last())
            assertEquals(listOf("s1"), sessions.ended)
        }

    @Test
    fun `failed audio focus request fails call and releases resources`() =
        runTest(dispatcher) {
            audioSession.acquireResult = false
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            advanceUntilIdle()

            assertEquals(VoiceLivePhase.Failed, vm.uiState.value.phase)
            assertFalse(mic.running)
            assertFalse(speaker.running)
            assertEquals(1, audioSession.releaseCount)
            assertEquals(VoiceLiveServiceCommand.Stop, serviceCommands.last())
        }

    @Test
    fun `goAway preserves resumable session handle for reconnect`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            sockets.listener.onMessage(
                """{"sessionResumptionUpdate":{"newHandle":"handle-abc","resumable":true}}""",
            )
            sockets.listener.onMessage("""{"goAway":{"timeLeft":"5s"}}""")
            advanceUntilIdle()
            assertTrue(vm.uiState.value.limitReached)

            vm.reconnect()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            val resumed =
                JSONObject(sockets.socket.sent.single())
                    .getJSONObject("setup")
                    .getJSONObject("sessionResumption")
            assertEquals("handle-abc", resumed.getString("handle"))

            vm.stop()
            advanceUntilIdle()
        }

    @Test
    fun `audio focus state machine handles granted, delayed, failed, transient, duck, gain, and loss`() {
        assertEquals(
            VoiceAudioFocusState.Active,
            VoiceAudioFocusStateMachine.onRequestResult(AudioManager.AUDIOFOCUS_REQUEST_GRANTED),
        )
        assertEquals(
            VoiceAudioFocusState.TransientPaused,
            VoiceAudioFocusStateMachine.onRequestResult(AudioManager.AUDIOFOCUS_REQUEST_DELAYED),
        )
        assertEquals(
            VoiceAudioFocusState.Failed,
            VoiceAudioFocusStateMachine.onRequestResult(AudioManager.AUDIOFOCUS_REQUEST_FAILED),
        )
        assertEquals(
            VoiceAudioFocusState.TransientPaused,
            VoiceAudioFocusStateMachine.onFocusChange(
                VoiceAudioFocusState.Active,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            ),
        )
        assertEquals(
            VoiceAudioFocusState.TransientPaused,
            VoiceAudioFocusStateMachine.onFocusChange(
                VoiceAudioFocusState.Active,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            ),
        )
        assertEquals(
            VoiceAudioFocusState.Active,
            VoiceAudioFocusStateMachine.onFocusChange(
                VoiceAudioFocusState.TransientPaused,
                AudioManager.AUDIOFOCUS_GAIN,
            ),
        )
        assertEquals(
            VoiceAudioFocusState.Lost,
            VoiceAudioFocusStateMachine.onFocusChange(
                VoiceAudioFocusState.Active,
                AudioManager.AUDIOFOCUS_LOSS,
            ),
        )
    }

    @Test
    fun `selectPreferredCommunicationDevice prioritizes wired, usb, bluetooth, speaker, then earpiece`() {
        val earpiece = VoiceAudioDevice(id = 1, type = AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)
        val speakerDev = VoiceAudioDevice(id = 2, type = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        val sco = VoiceAudioDevice(id = 3, type = AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
        val usb = VoiceAudioDevice(id = 4, type = AudioDeviceInfo.TYPE_USB_DEVICE)
        val wired = VoiceAudioDevice(id = 5, type = AudioDeviceInfo.TYPE_WIRED_HEADSET)

        assertNull(selectPreferredCommunicationDevice(emptyList()))
        assertEquals(earpiece, selectPreferredCommunicationDevice(listOf(earpiece)))
        assertEquals(speakerDev, selectPreferredCommunicationDevice(listOf(earpiece, speakerDev)))
        assertEquals(sco, selectPreferredCommunicationDevice(listOf(earpiece, speakerDev, sco)))
        assertEquals(usb, selectPreferredCommunicationDevice(listOf(earpiece, speakerDev, sco, usb)))
        assertEquals(wired, selectPreferredCommunicationDevice(listOf(earpiece, speakerDev, sco, usb, wired)))
    }

    @Test
    fun `VoiceLiveService declares microphone and mediaPlayback foreground service types`() {
        val expectedApi30 =
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        assertEquals(expectedApi30, VoiceLiveService.foregroundServiceTypesForSdk(Build.VERSION_CODES.R))
        assertEquals(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            VoiceLiveService.foregroundServiceTypesForSdk(Build.VERSION_CODES.Q),
        )
        assertEquals(0, VoiceLiveService.foregroundServiceTypesForSdk(Build.VERSION_CODES.P))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val info =
            context.packageManager.getServiceInfo(
                ComponentName(context, VoiceLiveService::class.java),
                PackageManager.GET_META_DATA,
            )
        assertEquals(expectedApi30, info.foregroundServiceType)
    }

    @Test
    fun `duplex beta defaults off and uses standard session mode`() =
        runTest(dispatcher) {
            val vm = viewModel()
            assertFalse(vm.uiState.value.duplexBetaEnabled)
            vm.start()
            runCurrent()
            assertEquals(listOf(VoiceLiveSessionMode.Standard), sessions.startedSessionModes)
            assertEquals(VoiceLiveSessionMode.Standard, vm.uiState.value.activeSessionMode)
            vm.stop()
            advanceUntilIdle()
        }

    @Test
    fun `duplex session sends interaction complete on stop and skips audioStreamEnd on mute`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.setDuplexBetaEnabled(true)
            vm.start()
            runCurrent()

            assertEquals(listOf(VoiceLiveSessionMode.DuplexBeta), sessions.startedSessionModes)
            assertTrue(sockets.urls.single().contains("auth_token="))
            sockets.listener.onOpen(sockets.socket)
            val connectFrame = JSONObject(sockets.socket.sent.single())
            assertEquals("interaction.connect", connectFrame.getString("event_type"))
            assertEquals("int-s1", connectFrame.getString("interaction_id"))

            sockets.listener.onMessage("""{"event_type":"interaction.connected"}""")
            assertEquals(VoiceLivePhase.Live, vm.uiState.value.phase)
            assertEquals(1, audioSession.acquireCount)
            assertTrue(mic.running)

            mic.onChunk!!(byteArrayOf(1, 2, 3, 4))
            assertEquals("input.audio.append", JSONObject(sockets.socket.sent.last()).getString("event_type"))

            val beforeMuteCount = sockets.socket.sent.size
            vm.setMicMuted(true)
            assertFalse(mic.running)
            assertEquals(beforeMuteCount, sockets.socket.sent.size)

            vm.stop()
            advanceUntilIdle()
            assertEquals("interaction.complete", JSONObject(sockets.socket.sent.last()).getString("event_type"))
            assertTrue(sockets.socket.closed)
            assertEquals(1, audioSession.releaseCount)
            assertEquals(listOf("s1"), sessions.ended)
        }

    @Test
    fun `standard session does not send interaction complete on stop`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")

            vm.stop()
            advanceUntilIdle()
            assertTrue(sockets.socket.sent.none { it.contains("interaction.complete") })
        }

    @Test
    fun `stale function result is dropped after barge-in or cancel while active tool succeeds`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.setDuplexBetaEnabled(true)
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"event_type":"interaction.connected"}""")

            sockets.listener.onMessage(
                """{"event_type":"function_call","call_id":"call-ok","name":"search","arguments":{"q":"dua"}}""",
            )
            assertTrue(vm.sendFunctionResult("call-ok", "search", "found"))
            val sentFrame = JSONObject(sockets.socket.sent.last())
            assertEquals("function_result", sentFrame.getString("event_type"))
            assertEquals("call-ok", sentFrame.getString("call_id"))

            // Duplicate or already-completed call_id is dropped.
            assertFalse(vm.sendFunctionResult("call-ok", "search", "stale"))

            // Barge-in cancels active tool calls so late results are dropped client-side.
            sockets.listener.onMessage(
                """{"event_type":"function_call","call_id":"call-stale","name":"fetch","arguments":{}}""",
            )
            sockets.listener.onMessage("""{"event_type":"output.interrupted"}""")
            assertFalse(vm.sendFunctionResult("call-stale", "fetch", "late"))
            assertTrue(sockets.socket.sent.none { it.contains("call-stale") })

            // Explicit cancel also drops active tool calls.
            sockets.listener.onMessage(
                """{"event_type":"function_call","call_id":"call-cancelled","name":"fetch","arguments":{}}""",
            )
            vm.cancelActiveTools()
            assertFalse(vm.sendFunctionResult("call-cancelled", "fetch", "late"))

            vm.stop()
            advanceUntilIdle()
        }

    @Test
    fun `duplex start failure falls back automatically to standard with non-blocking notice`() =
        runTest(dispatcher) {
            sessions.failDuplexWith = ApiError(400, retryable = false, userMessage = "Unsupported mode")
            val vm = viewModel()
            vm.setDuplexBetaEnabled(true)
            vm.start()
            runCurrent()

            assertEquals(
                listOf(VoiceLiveSessionMode.DuplexBeta, VoiceLiveSessionMode.Standard),
                sessions.startedSessionModes,
            )
            assertEquals(VoiceLiveSessionMode.Standard, vm.uiState.value.activeSessionMode)
            assertTrue(vm.uiState.value.duplexFallbackNotice)
            assertEquals(VoiceLivePhase.Connecting, vm.uiState.value.phase)

            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            assertEquals(VoiceLivePhase.Live, vm.uiState.value.phase)
            assertTrue(vm.uiState.value.duplexFallbackNotice)

            vm.stop()
            advanceUntilIdle()
        }

    @Test
    fun `duplex socket failure before connect falls back once without looping`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.setDuplexBetaEnabled(true)
            vm.start()
            runCurrent()

            // First Duplex socket fails before interaction.connected -> fallback to Standard.
            sockets.listener.onFailure(IOException("duplex failed"))
            runCurrent()

            assertEquals(
                listOf(VoiceLiveSessionMode.DuplexBeta, VoiceLiveSessionMode.Standard),
                sessions.startedSessionModes,
            )
            assertTrue(vm.uiState.value.duplexFallbackNotice)
            assertEquals(VoiceLiveSessionMode.Standard, vm.uiState.value.activeSessionMode)

            // If fallback also fails, stop cleanly in Failed state with no retry loop.
            sockets.listener.onFailure(IOException("standard failed"))
            advanceUntilIdle()

            assertEquals(2, sessions.startedSessionModes.size)
            assertEquals(VoiceLivePhase.Failed, vm.uiState.value.phase)
        }

    @Test
    fun `offline failure on session start and socket connect preserves Offline cause without leaking detail`() =
        runTest(dispatcher) {
            sessions.failWith = UnknownHostException("sensitive-host-name")
            val vm = viewModel()
            vm.start()
            advanceUntilIdle()

            val startFailure = vm.uiState.value
            assertEquals(VoiceLivePhase.Failed, startFailure.phase)
            assertEquals(FailureCategory.Offline, startFailure.failureCause?.category)
            assertEquals(FailureRecoveryAction.CheckConnection, startFailure.failureCause?.recoveryAction)
            assertNull(startFailure.errorMessage)
            assertNull(startFailure.failureCause?.detail)
            assertFalse(startFailure.toString().contains("sensitive-host-name"))

            sessions.failWith = null
            sockets.failWith = IOException("socket connect failed $token")
            vm.reconnect()
            advanceUntilIdle()

            val socketFailure = vm.uiState.value
            assertEquals(VoiceLivePhase.Failed, socketFailure.phase)
            assertEquals(FailureCategory.Offline, socketFailure.failureCause?.category)
            assertNull(socketFailure.errorMessage)
            assertNull(socketFailure.failureCause?.detail)
            assertFalse(socketFailure.toString().contains("SECRET"))
        }

    @Test
    fun `timeout failure on session start and socket failure preserves Timeout cause`() =
        runTest(dispatcher) {
            sessions.failWith = ApiError(408, retryable = true, timedOut = true, userMessage = "Request timed out.")
            val vm = viewModel()
            vm.start()
            advanceUntilIdle()

            assertEquals(VoiceLivePhase.Failed, vm.uiState.value.phase)
            assertEquals(
                FailureCategory.Timeout,
                vm.uiState.value.failureCause
                    ?.category,
            )
            assertEquals(
                FailureRecoveryAction.Retry,
                vm.uiState.value.failureCause
                    ?.recoveryAction,
            )

            sessions.failWith = null
            vm.reconnect()
            runCurrent()
            sockets.listener.onFailure(SocketTimeoutException("read timed out $token"))
            advanceUntilIdle()

            val socketTimeout = vm.uiState.value
            assertEquals(VoiceLivePhase.Failed, socketTimeout.phase)
            assertEquals(FailureCategory.Timeout, socketTimeout.failureCause?.category)
            assertNull(socketTimeout.errorMessage)
            assertFalse(socketTimeout.toString().contains("SECRET"))
        }

    @Test
    fun `auth failure on session start and protocol error preserves Auth cause with SignIn recovery`() =
        runTest(dispatcher) {
            sessions.failWith = ApiError(401, retryable = false, userMessage = "Sign in again.")
            val vm = viewModel()
            vm.start()
            advanceUntilIdle()

            val apiAuth = vm.uiState.value
            assertEquals(VoiceLivePhase.Failed, apiAuth.phase)
            assertEquals(FailureCategory.Auth, apiAuth.failureCause?.category)
            assertEquals(FailureRecoveryAction.SignIn, apiAuth.failureCause?.recoveryAction)
            assertEquals(false, apiAuth.failureCause?.retryable)

            sessions.failWith = null
            vm.setDuplexBetaEnabled(true)
            vm.reconnect()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"event_type":"interaction.connected"}""")
            sockets.listener.onMessage("""{"event_type":"error","error":{"code":"unauthorized"}}""")
            advanceUntilIdle()

            val protocolAuth = vm.uiState.value
            assertEquals(VoiceLivePhase.Failed, protocolAuth.phase)
            assertEquals(FailureCategory.Auth, protocolAuth.failureCause?.category)
            assertEquals(FailureRecoveryAction.SignIn, protocolAuth.failureCause?.recoveryAction)
            assertNull(protocolAuth.failureCause?.detail)
        }

    @Test
    fun `server error, pre-setup close, goAway, and reconnect required preserve Server cause`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onClosed(1011)
            advanceUntilIdle()

            val preSetupClose = vm.uiState.value
            assertEquals(VoiceLivePhase.Failed, preSetupClose.phase)
            assertEquals(FailureCategory.Server, preSetupClose.failureCause?.category)
            assertEquals(FailureRecoveryAction.Reconnect, preSetupClose.failureCause?.recoveryAction)

            vm.reconnect()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            sockets.listener.onMessage("""{"goAway":{"timeLeft":"5s"}}""")
            advanceUntilIdle()

            val goAwayState = vm.uiState.value
            assertEquals(VoiceLivePhase.Ended, goAwayState.phase)
            assertEquals(VoiceLiveEndReason.ServerReconnect, goAwayState.endReason)
            assertEquals(FailureCategory.Server, goAwayState.failureCause?.category)
            assertEquals(FailureRecoveryAction.Reconnect, goAwayState.failureCause?.recoveryAction)

            vm.setDuplexBetaEnabled(true)
            vm.reconnect()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"event_type":"interaction.connected"}""")
            sockets.listener.onMessage("""{"event_type":"interaction.requires_reconnection"}""")
            advanceUntilIdle()

            val reconnectRequired = vm.uiState.value
            assertEquals(VoiceLivePhase.Ended, reconnectRequired.phase)
            assertEquals(VoiceLiveEndReason.ServerReconnect, reconnectRequired.endReason)
            assertEquals(FailureCategory.Server, reconnectRequired.failureCause?.category)
        }

    @Test
    fun `audio focus acquire failure, focus failed, and permanent focus loss preserve AudioFocus cause`() =
        runTest(dispatcher) {
            audioSession.acquireResult = false
            val vm = viewModel()
            vm.start()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            advanceUntilIdle()

            assertEquals(VoiceLivePhase.Failed, vm.uiState.value.phase)
            assertEquals(
                FailureCategory.AudioFocus,
                vm.uiState.value.failureCause
                    ?.category,
            )
            assertEquals(
                FailureRecoveryAction.EndOtherAudio,
                vm.uiState.value.failureCause
                    ?.recoveryAction,
            )

            audioSession.acquireResult = true
            vm.reconnect()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            audioSession.listener!!.onFocusStateChanged(VoiceAudioFocusState.Failed)
            advanceUntilIdle()

            assertEquals(VoiceLivePhase.Failed, vm.uiState.value.phase)
            assertEquals(
                FailureCategory.AudioFocus,
                vm.uiState.value.failureCause
                    ?.category,
            )

            vm.reconnect()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            audioSession.listener!!.onFocusStateChanged(VoiceAudioFocusState.Lost)
            advanceUntilIdle()

            assertEquals(VoiceLivePhase.Ended, vm.uiState.value.phase)
            assertEquals(
                FailureCategory.AudioFocus,
                vm.uiState.value.failureCause
                    ?.category,
            )
        }

    @Test
    fun `session limits distinguish camera 2-minute limit, audio session limit, and daily audio limit`() =
        runTest(dispatcher) {
            sessions.failWith =
                ApiError(429, retryable = true, userMessage = "Daily live voice limit reached (30 min).")
            val vm = viewModel()
            vm.start(VoiceLiveMode.Audio)
            advanceUntilIdle()

            val dailyLimit = vm.uiState.value
            assertEquals(VoiceLivePhase.Failed, dailyLimit.phase)
            assertEquals(FailureCategory.SessionLimit, dailyLimit.failureCause?.category)
            assertEquals(false, dailyLimit.failureCause?.retryable)
            assertNull(dailyLimit.endReason)

            sessions.failWith = null
            sessions.maxSeconds = 5
            vm.reconnect()
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            advanceTimeBy(5_001)
            runCurrent()
            advanceUntilIdle()

            val audioLimit = vm.uiState.value
            assertEquals(VoiceLivePhase.Ended, audioLimit.phase)
            assertEquals(VoiceLiveMode.Audio, audioLimit.mode)
            assertEquals(VoiceLiveEndReason.AudioSessionLimit, audioLimit.endReason)
            assertEquals(FailureCategory.SessionLimit, audioLimit.failureCause?.category)

            sessions.maxSeconds = 600
            vm.setCameraOn(true)
            runCurrent()
            sockets.listener.onOpen(sockets.socket)
            sockets.listener.onMessage("""{"setupComplete":{}}""")
            advanceTimeBy(115_001)
            runCurrent()
            advanceUntilIdle()

            val cameraLimit = vm.uiState.value
            assertEquals(VoiceLivePhase.Ended, cameraLimit.phase)
            assertEquals(VoiceLiveMode.Vision, cameraLimit.mode)
            assertEquals(VoiceLiveEndReason.CameraTimeLimit, cameraLimit.endReason)
            assertEquals(FailureCategory.SessionLimit, cameraLimit.failureCause?.category)
        }
}
