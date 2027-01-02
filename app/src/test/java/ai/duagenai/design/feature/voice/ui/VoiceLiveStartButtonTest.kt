package ai.duagenai.design.feature.voice.ui

import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.LiveSocket
import ai.duagenai.design.core.network.LiveSocketFactory
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.FailureRecoveryAction
import ai.duagenai.design.core.ui.RuntimePermissionState
import ai.duagenai.design.core.ui.failureCauseFor
import ai.duagenai.design.feature.voice.data.VoiceLiveMode
import ai.duagenai.design.feature.voice.data.VoiceLiveSession
import ai.duagenai.design.feature.voice.data.VoiceLiveSessionApi
import android.Manifest
import android.app.Application
import android.content.ContextWrapper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/**
 * Voice Live never starts by itself: the owner taps Start.
 *
 * The defect this pins: `VoiceLiveRoute` called `vm.start()` as soon as the mic grant and
 * the session were there, so opening the screen opened the mic and a billed session.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class VoiceLiveStartButtonTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** Counts session requests and fails each one, so no socket is ever needed. */
    private class CountingSessions : VoiceLiveSessionApi {
        val started = AtomicInteger()

        override suspend fun start(mode: VoiceLiveMode): VoiceLiveSession {
            started.incrementAndGet()
            throw IOException("no network in this test")
        }

        override suspend fun end(sessionId: String) = Unit
    }

    private class NoMic : VoiceLiveMic {
        override fun start(
            sampleRate: Int,
            onChunk: (ByteArray) -> Unit,
        ) = Unit

        override fun stop() = Unit
    }

    private class NoSpeaker : VoiceLiveSpeaker {
        override fun start(sampleRate: Int) = Unit

        override fun play(pcm: ByteArray) = Unit

        override fun flush() = Unit

        override fun setMuted(muted: Boolean) = Unit

        override fun stop() = Unit
    }

    private class NoCamera : VoiceLiveCamera {
        override fun start(
            facing: VoiceLiveCameraFacing,
            maxFrameDim: Int,
            onJpeg: (ByteArray) -> Unit,
        ) = Unit

        override fun stop() = Unit
    }

    private val sessions = CountingSessions()

    private fun viewModel() =
        VoiceLiveViewModel(
            sessions = sessions,
            sockets =
                LiveSocketFactory { _, _ ->
                    object : LiveSocket {
                        override fun send(text: String) = false

                        override fun close(code: Int) = Unit
                    }
                },
            mic = NoMic(),
            speaker = NoSpeaker(),
            camera = NoCamera(),
        )

    private fun grantMic() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.RECORD_AUDIO)
    }

    private fun route(
        signedIn: Boolean = true,
        onBack: () -> Unit = {},
        onSignIn: () -> Unit = {},
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveRoute(
                    onBack = onBack,
                    signedIn = signedIn,
                    voiceViewModel = viewModel(),
                    onSignIn = onSignIn,
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `with the mic granted and signed in nothing starts until Start is tapped`() {
        grantMic()
        route()

        assertEquals("opening the screen must not start a call", 0, sessions.started.get())
        compose.onNodeWithTag("voice_live_start_button").assertIsDisplayed()
        compose.onNodeWithText("Tap Start to talk to Dua.").assertIsDisplayed()
    }

    @Test
    fun `tapping Start starts exactly one call`() {
        grantMic()
        route()

        compose.onNodeWithTag("voice_live_start_button").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { sessions.started.get() >= 1 }
        compose.waitForIdle()

        assertEquals(1, sessions.started.get())
    }

    @Test
    fun `the End button still leaves the screen`() {
        grantMic()
        var left = 0
        route(onBack = { left++ })

        compose.onNodeWithContentDescription("End voice session").performClick()
        compose.waitForIdle()

        assertEquals(1, left)
        assertEquals("leaving never starts a call", 0, sessions.started.get())
    }

    @Test
    fun `signed out there is no Start button and nothing starts`() {
        grantMic()
        route(signedIn = false)

        assertEquals(0, sessions.started.get())
        assertEquals(0, startButtons())
    }

    @Test
    fun `without the mic grant the screen shows no Start button`() {
        var started = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveScreen(
                    onBack = {},
                    audioPermission =
                        RuntimePermissionState(
                            granted = false,
                            denied = false,
                            request = {},
                            requestIfUnasked = {},
                            openSettings = {},
                        ),
                    onStart = { started++ },
                )
            }
        }
        compose.waitForIdle()

        assertEquals(0, startButtons())
        assertEquals(0, started)
    }

    @Test
    fun `signed out shows inline sign-in button that invokes onSignIn`() {
        grantMic()
        var signInClicks = 0
        route(signedIn = false, onSignIn = { signInClicks++ })

        compose.onNodeWithTag("voice_live_sign_in_button").assertIsDisplayed()
        compose.onNodeWithText("Sign in").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_sign_in_button").performClick()
        compose.waitForIdle()

        assertEquals(1, signInClicks)
        assertEquals(0, sessions.started.get())
    }

    @Test
    fun `signed in hides sign-in button and dead Add control is absent`() {
        grantMic()
        route(signedIn = true)

        assertEquals(0, signInButtons())
        compose.onNodeWithContentDescription("Add context").assertDoesNotExist()
        compose.onNodeWithText("Add").assertDoesNotExist()
    }

    @Test
    fun `signed out without mic grant shows both sign-in button and mic permission card`() {
        var signInClicks = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveScreen(
                    onBack = {},
                    signedIn = false,
                    audioPermission =
                        RuntimePermissionState(
                            granted = false,
                            denied = false,
                            request = {},
                            requestIfUnasked = {},
                            openSettings = {},
                        ),
                    onSignIn = { signInClicks++ },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("voice_live_sign_in_button").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_mic_permission_card").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_sign_in_button").performClick()
        compose.waitForIdle()

        assertEquals(1, signInClicks)
    }

    private fun startButtons() = compose.onAllNodes(hasTestTag("voice_live_start_button")).fetchSemanticsNodes().size

    private fun signInButtons() = compose.onAllNodes(hasTestTag("voice_live_sign_in_button")).fetchSemanticsNodes().size

    @Test
    fun `captions overlay shows when captionsEnabled is true, hides when false, and omits dead Add button`() {
        val sampleTurns =
            listOf(
                VoiceTranscriptTurn(
                    id = 1L,
                    speaker = VoiceTranscriptSpeaker.User,
                    text = "Summarize my tasks",
                    isFinal = true,
                ),
                VoiceTranscriptTurn(
                    id = 2L,
                    speaker = VoiceTranscriptSpeaker.Assistant,
                    text = "You have two tasks due today.",
                    isFinal = true,
                ),
            )
        val captionsState = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveScreen(
                    onBack = {},
                    uiState =
                        VoiceLiveUiState(
                            phase = VoiceLivePhase.Live,
                            captionsEnabled = captionsState.value,
                            transcript = sampleTurns,
                        ),
                    audioPermission =
                        RuntimePermissionState(
                            granted = true,
                            denied = false,
                            request = {},
                            requestIfUnasked = {},
                            openSettings = {},
                        ),
                    onCaptionsToggle = { captionsState.value = !captionsState.value },
                )
            }
        }
        compose.waitForIdle()

        // Captions panel is hidden when captionsEnabled is false.
        assertEquals(0, compose.onAllNodes(hasTestTag("voice_live_captions_panel")).fetchSemanticsNodes().size)
        // Dead Add button is omitted from the bottom dock.
        assertEquals(
            0,
            compose
                .onAllNodes(
                    androidx.compose.ui.test
                        .hasContentDescription("Add context"),
                ).fetchSemanticsNodes()
                .size,
        )

        // Tapping the captions toggle enables captions and displays the spoken turns.
        compose.onNodeWithTag("voice_live_captions_toggle").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("voice_live_captions_panel").assertIsDisplayed()
        compose.onNodeWithText("Summarize my tasks").assertIsDisplayed()
        compose.onNodeWithText("You have two tasks due today.").assertIsDisplayed()

        // Tapping again hides the panel without losing the transcript.
        compose.onNodeWithTag("voice_live_captions_toggle").performClick()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodes(hasTestTag("voice_live_captions_panel")).fetchSemanticsNodes().size)
    }

    @Test
    fun `appendVoiceTranscript writes user and assistant turns into ChatTranscriptStore without blank rows`() {
        val store = ChatTranscriptStore()
        val turns =
            listOf(
                VoiceTranscriptTurn(
                    id = 1L,
                    speaker = VoiceTranscriptSpeaker.User,
                    text = "  What is next?  ",
                    isFinal = true,
                ),
                VoiceTranscriptTurn(id = 2L, speaker = VoiceTranscriptSpeaker.Assistant, text = "   ", isFinal = true),
                VoiceTranscriptTurn(
                    id = 3L,
                    speaker = VoiceTranscriptSpeaker.Assistant,
                    text = "Design review at 3 PM.",
                    isFinal = true,
                ),
            )

        appendVoiceTranscript(store, "dua-voice-test", turns, time = "2:00 PM")

        val saved = store.threads.value["dua-voice-test"].orEmpty()
        assertEquals(2, saved.size)
        assertEquals(SavedMessage.USER, saved[0].who)
        assertEquals("What is next?", saved[0].text)
        assertEquals("2:00 PM", saved[0].time)
        assertEquals(SavedMessage.AGENT, saved[1].who)
        assertEquals("Design review at 3 PM.", saved[1].text)
    }

    @Test
    fun `shouldStopVoiceOnDispose keeps call alive only during configuration changes`() {
        val changingActivity =
            object : ComponentActivity() {
                override fun isChangingConfigurations(): Boolean = true
            }
        val finishingActivity =
            object : ComponentActivity() {
                override fun isChangingConfigurations(): Boolean = false
            }

        assertEquals(false, shouldStopVoiceOnDispose(changingActivity))
        assertEquals(false, shouldStopVoiceOnDispose(ContextWrapper(changingActivity)))
        assertEquals(true, shouldStopVoiceOnDispose(finishingActivity))
        assertEquals(true, shouldStopVoiceOnDispose(ApplicationProvider.getApplicationContext<Application>()))
    }

    @Test
    fun `orb pulse animation does not recompose VoiceLiveScreen across a 2-second window`() {
        var compositions = 0
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    VoiceLiveScreen(
                        onBack = {},
                        modifier = Modifier.countVoiceLiveCompositions { compositions++ },
                        uiState =
                            VoiceLiveUiState(
                                phase = VoiceLivePhase.Live,
                                micMuted = false,
                            ),
                        audioPermission =
                            RuntimePermissionState(
                                granted = true,
                                denied = false,
                                request = {},
                                requestIfUnasked = {},
                                openSettings = {},
                            ),
                    )
                }
            }
            compose.mainClock.advanceTimeByFrame()
            val baseline = compositions
            assertEquals(1, baseline)

            val stepMs = 50L
            var elapsedMs = 0L
            while (elapsedMs < 2_000L) {
                compose.mainClock.advanceTimeBy(stepMs)
                compose.mainClock.advanceTimeByFrame()
                elapsedMs += stepMs
            }

            val extraRecompositions = compositions - baseline
            println("METRIC VoiceLiveScreen extra recompositions over 2000ms: $extraRecompositions")
            assertEquals(
                "VoiceLiveScreen must not recompose on orb animation frames",
                0,
                extraRecompositions,
            )
            compose.onNodeWithTag("voice_live_status").assertIsDisplayed()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `orb renders without extra recompositions when muted or reduced motion is enabled`() {
        val resolver = compose.activity.contentResolver
        val previous =
            Settings.Global.getFloat(
                resolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var compositions = 0
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    VoiceLiveScreen(
                        onBack = {},
                        modifier = Modifier.countVoiceLiveCompositions { compositions++ },
                        uiState =
                            VoiceLiveUiState(
                                phase = VoiceLivePhase.Live,
                                micMuted = true,
                            ),
                        audioPermission =
                            RuntimePermissionState(
                                granted = true,
                                denied = false,
                                request = {},
                                requestIfUnasked = {},
                                openSettings = {},
                            ),
                    )
                }
            }
            compose.mainClock.advanceTimeByFrame()
            val baseline = compositions
            assertEquals(1, baseline)

            repeat(20) {
                compose.mainClock.advanceTimeBy(100L)
                compose.mainClock.advanceTimeByFrame()
            }

            assertEquals(0, compositions - baseline)
            compose.onNodeWithTag("voice_live_status").assertIsDisplayed()
        } finally {
            compose.mainClock.autoAdvance = true
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previous)
        }
    }

    private fun grantedMic() =
        RuntimePermissionState(
            granted = true,
            denied = false,
            request = {},
            requestIfUnasked = {},
            openSettings = {},
        )

    /** Renders the screen with the given state and returns how many extra times it recomposed in 2s. */
    private fun extraRecompositionsOverTwoSeconds(
        micMuted: Boolean,
        darkTheme: Boolean = false,
        shortScreen: Boolean = false,
    ): Int {
        var compositions = 0
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = darkTheme) {
                    Box(
                        modifier =
                            if (shortScreen) {
                                Modifier.fillMaxWidth().height(380.dp)
                            } else {
                                Modifier.fillMaxSize()
                            },
                    ) {
                        VoiceLiveScreen(
                            onBack = {},
                            modifier = Modifier.countVoiceLiveCompositions { compositions++ },
                            uiState =
                                VoiceLiveUiState(
                                    phase = VoiceLivePhase.Live,
                                    micMuted = micMuted,
                                ),
                            audioPermission = grantedMic(),
                        )
                    }
                }
            }
            compose.mainClock.advanceTimeByFrame()
            val baseline = compositions
            assertEquals(1, baseline)
            compose.onNodeWithTag("voice_live_status").assertIsDisplayed()

            var elapsedMs = 0L
            while (elapsedMs < 2_000L) {
                compose.mainClock.advanceTimeBy(50L)
                compose.mainClock.advanceTimeByFrame()
                elapsedMs += 50L
            }
            compose.onNodeWithTag("voice_live_status").assertIsDisplayed()
            return compositions - baseline
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `orb halo renders idle with the mic muted and does not recompose per frame`() {
        assertEquals(0, extraRecompositionsOverTwoSeconds(micMuted = true))
    }

    @Test
    fun `orb halo morphs while active without recomposing VoiceLiveScreen per frame`() {
        assertEquals(0, extraRecompositionsOverTwoSeconds(micMuted = false))
    }

    @Test
    fun `orb halo morphs in dark theme without recomposing VoiceLiveScreen per frame`() {
        assertEquals(0, extraRecompositionsOverTwoSeconds(micMuted = false, darkTheme = true))
    }

    @Test
    fun `compact half-size orb renders and morphs without recomposing per frame`() {
        assertEquals(0, extraRecompositionsOverTwoSeconds(micMuted = false, shortScreen = true))
    }

    @Test
    fun `orb halo stays a calm static shape with reduced motion while active`() {
        val resolver = compose.activity.contentResolver
        val previous =
            Settings.Global.getFloat(
                resolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            assertEquals(0, extraRecompositionsOverTwoSeconds(micMuted = false))
        } finally {
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previous)
        }
    }

    @Test
    fun `audio-only goAway and audio session limit never show 2-minute camera limit copy`() {
        var reconnectClicks = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveScreen(
                    onBack = {},
                    uiState =
                        VoiceLiveUiState(
                            phase = VoiceLivePhase.Ended,
                            mode = VoiceLiveMode.Audio,
                            limitReached = true,
                            endReason = VoiceLiveEndReason.ServerReconnect,
                            failureCause =
                                failureCauseFor(FailureCategory.Server, retryable = true)
                                    .copy(recoveryAction = FailureRecoveryAction.Reconnect),
                        ),
                    audioPermission = grantedMic(),
                    onReconnect = { reconnectClicks++ },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Camera calls stop at 2 minutes. Tap to continue.").assertDoesNotExist()
        compose
            .onNodeWithText("The voice server refreshed your connection. Tap Reconnect to continue.")
            .assertIsDisplayed()
        compose.onNodeWithTag("voice_live_failure_glyph").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_reconnect_button").performClick()
        compose.waitForIdle()
        assertEquals(1, reconnectClicks)
    }

    @Test
    fun `audio session limit shows audio-specific limit copy and never camera limit copy`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveScreen(
                    onBack = {},
                    uiState =
                        VoiceLiveUiState(
                            phase = VoiceLivePhase.Ended,
                            mode = VoiceLiveMode.Audio,
                            limitReached = true,
                            endReason = VoiceLiveEndReason.AudioSessionLimit,
                            failureCause =
                                failureCauseFor(FailureCategory.SessionLimit, retryable = true)
                                    .copy(recoveryAction = FailureRecoveryAction.Reconnect),
                        ),
                    audioPermission = grantedMic(),
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Camera calls stop at 2 minutes. Tap to continue.").assertDoesNotExist()
        compose
            .onNodeWithText("This audio session reached its time limit. Tap Reconnect to start a new call.")
            .assertIsDisplayed()
        compose.onNodeWithTag("voice_live_failure_glyph").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_reconnect_button").assertIsDisplayed()
    }

    @Test
    fun `vision camera limit shows 2-minute camera limit copy and reconnect button`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveScreen(
                    onBack = {},
                    uiState =
                        VoiceLiveUiState(
                            phase = VoiceLivePhase.Ended,
                            mode = VoiceLiveMode.Vision,
                            limitReached = true,
                            endReason = VoiceLiveEndReason.CameraTimeLimit,
                            failureCause =
                                failureCauseFor(FailureCategory.SessionLimit, retryable = true)
                                    .copy(recoveryAction = FailureRecoveryAction.Reconnect),
                        ),
                    audioPermission = grantedMic(),
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Camera calls stop at 2 minutes. Tap to continue.").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_failure_glyph").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_reconnect_button").assertIsDisplayed()
    }

    @Test
    fun `auth failure shows Sign in button instead of Reconnect and invokes onSignIn`() {
        var signInClicks = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveScreen(
                    onBack = {},
                    signedIn = true,
                    uiState =
                        VoiceLiveUiState(
                            phase = VoiceLivePhase.Failed,
                            failureCause = failureCauseFor(FailureCategory.Auth, retryable = false),
                        ),
                    audioPermission = grantedMic(),
                    onSignIn = { signInClicks++ },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Your session expired. Sign in to continue using Live Voice.").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_failure_glyph").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_reconnect_button").assertDoesNotExist()
        compose.onNodeWithTag("voice_live_sign_in_button").performClick()
        compose.waitForIdle()
        assertEquals(1, signInClicks)
    }

    @Test
    fun `daily audio limit notice hides Reconnect and never shows camera limit copy`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveScreen(
                    onBack = {},
                    uiState =
                        VoiceLiveUiState(
                            phase = VoiceLivePhase.Failed,
                            mode = VoiceLiveMode.Audio,
                            errorMessage = "Daily live voice limit reached (30 min).",
                            failureCause =
                                failureCauseFor(
                                    FailureCategory.SessionLimit,
                                    detail = "Daily live voice limit reached (30 min).",
                                    retryable = false,
                                ),
                        ),
                    audioPermission = grantedMic(),
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Camera calls stop at 2 minutes. Tap to continue.").assertDoesNotExist()
        compose.onNodeWithText("Daily live voice limit reached (30 min).").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_failure_glyph").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_reconnect_button").assertDoesNotExist()
    }

    @Test
    fun `audio focus failure shows focus copy, failure glyph, and Reconnect button`() {
        var reconnectClicks = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveScreen(
                    onBack = {},
                    uiState =
                        VoiceLiveUiState(
                            phase = VoiceLivePhase.Failed,
                            failureCause = failureCauseFor(FailureCategory.AudioFocus, retryable = true),
                        ),
                    audioPermission = grantedMic(),
                    onReconnect = { reconnectClicks++ },
                )
            }
        }
        compose.waitForIdle()

        compose
            .onNodeWithText(
                "Another app or call is using your microphone. Pause other audio and tap Reconnect.",
            ).assertIsDisplayed()
        compose.onNodeWithTag("voice_live_failure_glyph").assertIsDisplayed()
        compose.onNodeWithTag("voice_live_reconnect_button").performClick()
        compose.waitForIdle()
        assertEquals(1, reconnectClicks)
    }
}

private fun Modifier.countVoiceLiveCompositions(onComposed: () -> Unit): Modifier =
    this.then(VoiceLiveCompositionCounterElement(onComposed))

private class VoiceLiveCompositionCounterElement(
    private val onComposed: () -> Unit,
) : ModifierNodeElement<VoiceLiveCompositionCounterNode>() {
    override fun create(): VoiceLiveCompositionCounterNode {
        onComposed()
        return VoiceLiveCompositionCounterNode()
    }

    override fun update(node: VoiceLiveCompositionCounterNode) {
        onComposed()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "countVoiceLiveCompositions"
    }

    override fun equals(other: Any?): Boolean = false

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class VoiceLiveCompositionCounterNode : Modifier.Node()
