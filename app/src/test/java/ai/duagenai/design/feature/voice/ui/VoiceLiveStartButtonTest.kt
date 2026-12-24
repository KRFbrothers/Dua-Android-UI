package ai.duagenai.design.feature.voice.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.network.LiveSocket
import ai.duagenai.design.core.network.LiveSocketFactory
import ai.duagenai.design.feature.voice.data.VoiceLiveMode
import ai.duagenai.design.feature.voice.data.VoiceLiveSession
import ai.duagenai.design.feature.voice.data.VoiceLiveSessionApi
import ai.duagenai.design.core.ui.RuntimePermissionState
import android.Manifest
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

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
        override fun start(sampleRate: Int, onChunk: (ByteArray) -> Unit) = Unit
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

    private fun viewModel() = VoiceLiveViewModel(
        sessions = sessions,
        sockets = LiveSocketFactory { _, _ ->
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
        compose.onNodeWithText("Tap Start to talk to Dua Gen AI.").assertIsDisplayed()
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
                    audioPermission = RuntimePermissionState(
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
    fun `signed in hides sign-in button and dead Add and Captions controls are absent`() {
        grantMic()
        route(signedIn = true)

        assertEquals(0, signInButtons())
        compose.onNodeWithContentDescription("Add context").assertDoesNotExist()
        compose.onNodeWithText("Add").assertDoesNotExist()
        compose.onNodeWithContentDescription("Captions toggle").assertDoesNotExist()
    }

    @Test
    fun `signed out without mic grant shows both sign-in button and mic permission card`() {
        var signInClicks = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveScreen(
                    onBack = {},
                    signedIn = false,
                    audioPermission = RuntimePermissionState(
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

    private fun startButtons() =
        compose.onAllNodes(hasTestTag("voice_live_start_button")).fetchSemanticsNodes().size

    private fun signInButtons() =
        compose.onAllNodes(hasTestTag("voice_live_sign_in_button")).fetchSemanticsNodes().size
}
