package ai.duagenai.design.feature.voice.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.RuntimePermissionState
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Verifies semantic haptics on all Live Voice controls in VoiceLiveScreen. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class VoiceLiveHapticsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private class RecordingHapticFeedback : HapticFeedback {
        val events = mutableListOf<HapticFeedbackType>()

        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            events.add(hapticFeedbackType)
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

    @Test
    fun startAndEndCallTriggerConfirmAndReject() {
        val recorder = RecordingHapticFeedback()
        var started = 0
        var ended = 0
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                DuaGenAITheme(darkTheme = false) {
                    VoiceLiveScreen(
                        onBack = { ended++ },
                        uiState = VoiceLiveUiState(phase = VoiceLivePhase.Idle),
                        audioPermission = grantedMic(),
                        onStart = { started++ },
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("voice_live_start_button").performClick()
        compose.onNodeWithContentDescription("End voice session").performClick()
        compose.waitForIdle()

        assertEquals(1, started)
        assertEquals(1, ended)
        assertEquals(listOf(HapticFeedbackType.Confirm, HapticFeedbackType.Reject), recorder.events)
    }

    @Test
    fun reconnectTriggersConfirm() {
        val recorder = RecordingHapticFeedback()
        var reconnected = 0
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                DuaGenAITheme(darkTheme = false) {
                    VoiceLiveScreen(
                        onBack = {},
                        uiState = VoiceLiveUiState(phase = VoiceLivePhase.Ended),
                        audioPermission = grantedMic(),
                        onReconnect = { reconnected++ },
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("voice_live_reconnect_button").performClick()
        compose.waitForIdle()

        assertEquals(1, reconnected)
        assertEquals(listOf(HapticFeedbackType.Confirm), recorder.events)
    }

    @Test
    fun binaryTogglesAndSwitchCameraTriggerExpectedHaptics() {
        val recorder = RecordingHapticFeedback()
        val state =
            mutableStateOf(
                VoiceLiveUiState(
                    phase = VoiceLivePhase.Live,
                    micMuted = false,
                    speakerMuted = false,
                    captionsEnabled = false,
                    cameraOn = true,
                    duplexBetaEnabled = false,
                ),
            )
        var cameraSwitched = 0
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                DuaGenAITheme(darkTheme = false) {
                    VoiceLiveScreen(
                        onBack = {},
                        uiState = state.value,
                        audioPermission = grantedMic(),
                        onMicMutedChange = { muted -> state.value = state.value.copy(micMuted = muted) },
                        onSpeakerMutedChange = { muted -> state.value = state.value.copy(speakerMuted = muted) },
                        onCaptionsToggle = {
                            state.value = state.value.copy(captionsEnabled = !state.value.captionsEnabled)
                        },
                        onCameraToggle = {
                            state.value = state.value.copy(cameraOn = !state.value.cameraOn)
                        },
                        onSwitchCamera = { cameraSwitched++ },
                        onDuplexBetaChange = { enabled ->
                            state.value = state.value.copy(duplexBetaEnabled = enabled)
                        },
                    )
                }
            }
        }
        compose.waitForIdle()

        // Switch camera -> VirtualKey
        compose.onNodeWithTag("voice_live_switch_camera_button").performClick()
        // Mute mic -> ToggleOff, Unmute mic -> ToggleOn
        compose.onNodeWithContentDescription("Microphone toggle").performClick()
        compose.onNodeWithContentDescription("Microphone toggle").performClick()
        // Mute speaker -> ToggleOff, Unmute speaker -> ToggleOn
        compose.onNodeWithContentDescription("Speaker toggle").performClick()
        compose.onNodeWithContentDescription("Speaker toggle").performClick()
        // Enable captions -> ToggleOn, Disable captions -> ToggleOff
        compose.onNodeWithTag("voice_live_captions_toggle").performClick()
        compose.onNodeWithTag("voice_live_captions_toggle").performClick()
        // Disable camera -> ToggleOff, Enable camera -> ToggleOn
        compose.onNodeWithContentDescription("Camera toggle").performClick()
        compose.onNodeWithContentDescription("Camera toggle").performClick()
        // Open settings sheet and toggle Duplex -> ToggleOn
        compose.onNodeWithTag("voice_live_settings_button").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("voice_live_duplex_toggle").performClick()
        compose.waitForIdle()

        assertEquals(1, cameraSwitched)
        assertEquals(
            listOf(
                HapticFeedbackType.VirtualKey,
                HapticFeedbackType.ToggleOff,
                HapticFeedbackType.ToggleOn,
                HapticFeedbackType.ToggleOff,
                HapticFeedbackType.ToggleOn,
                HapticFeedbackType.ToggleOn,
                HapticFeedbackType.ToggleOff,
                HapticFeedbackType.ToggleOff,
                HapticFeedbackType.ToggleOn,
                HapticFeedbackType.ToggleOn,
            ),
            recorder.events,
        )
    }
}
