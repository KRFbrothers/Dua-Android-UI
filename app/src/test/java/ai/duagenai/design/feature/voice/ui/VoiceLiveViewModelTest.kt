package ai.duagenai.design.feature.voice.ui

import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.LiveSocket
import ai.duagenai.design.core.network.LiveSocketFactory
import ai.duagenai.design.core.network.LiveSocketListener
import ai.duagenai.design.feature.voice.data.VoiceLiveAudioFormat
import ai.duagenai.design.feature.voice.data.VoiceLiveMode
import ai.duagenai.design.feature.voice.data.VoiceLiveSession
import ai.duagenai.design.feature.voice.data.VoiceLiveSessionApi
import ai.duagenai.design.feature.voice.data.VoiceLiveVideoFormat
import android.util.Base64
import android.view.Surface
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
    ) = VoiceLiveSession(
        sessionId = id,
        provider = "gemini",
        mode = mode,
        wsUrl = "wss://generativelanguage.googleapis.com/ws/x",
        model = "gemini-3.8-live",
        token = token,
        expiresAt = 0,
        maxSeconds = maxSeconds,
        instructions = "Be brief.",
        voice = "Aoede",
        audio = VoiceLiveAudioFormat(),
        video = if (mode == VoiceLiveMode.Vision) VoiceLiveVideoFormat() else null,
    )

    private inner class FakeSessions : VoiceLiveSessionApi {
        val started = mutableListOf<VoiceLiveMode>()
        val ended = mutableListOf<String>()
        var failWith: Exception? = null
        var maxSeconds = 600

        override suspend fun start(mode: VoiceLiveMode): VoiceLiveSession {
            failWith?.let { throw it }
            started += mode
            return session(mode, id = "s${started.size}", maxSeconds = maxSeconds)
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

        override fun connect(
            url: String,
            listener: LiveSocketListener,
        ): LiveSocket {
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

        override fun setMuted(muted: Boolean) = Unit

        override fun stop() {
            running = false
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
}
