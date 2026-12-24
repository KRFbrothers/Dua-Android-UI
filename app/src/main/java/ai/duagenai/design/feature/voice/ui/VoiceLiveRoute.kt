package ai.duagenai.design.feature.voice.ui

import ai.duagenai.design.feature.voice.data.VoiceLiveMode
import ai.duagenai.design.core.ui.RequestAudioPermissionOnOpen
import ai.duagenai.design.core.ui.rememberAudioPermission
import ai.duagenai.design.core.ui.rememberCameraPermission
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Live Voice destination: owns the mic and camera grants and the
 * [VoiceLiveViewModel], and renders the stateless [VoiceLiveScreen].
 *
 * The call starts only when the user is signed in and `RECORD_AUDIO` is
 * granted (asked when the screen opens, which is the user tapping Live
 * Voice). `CAMERA` is asked only when the camera toggle is tapped. Leaving
 * the screen, by back or by the End button, ends the session.
 */
@Composable
fun VoiceLiveRoute(
    onBack: () -> Unit,
    signedIn: Boolean,
    modifier: Modifier = Modifier,
    userName: String = "",
    voiceViewModel: VoiceLiveViewModel? = null,
    onSignIn: () -> Unit = {},
) {
    val context = LocalContext.current
    val vm = voiceViewModel ?: viewModel { VoiceLiveViewModel.create(context) }
    val uiState by vm.uiState.collectAsStateWithLifecycle()

    val audioPermission = rememberAudioPermission()
    RequestAudioPermissionOnOpen(audioPermission)
    val cameraPermission = rememberCameraPermission()
    var cameraWanted by rememberSaveable { mutableStateOf(false) }

    // The call never starts by itself: the owner taps Start. Losing the mic grant or the
    // session while the screen is open still ends it.
    LaunchedEffect(audioPermission.granted, signedIn) {
        if (!(audioPermission.granted && signedIn)) vm.stop()
    }
    // Turn the camera on once the grant the toggle asked for comes back.
    LaunchedEffect(cameraPermission.granted, cameraWanted) {
        if (cameraWanted && cameraPermission.granted) {
            cameraWanted = false
            vm.setCameraOn(true)
        }
    }
    DisposableEffect(vm) {
        onDispose { vm.stop() }
    }

    val leave = {
        vm.stop()
        onBack()
    }
    BackHandler(onBack = leave)

    VoiceLiveScreen(
        onBack = leave,
        modifier = modifier,
        userName = userName,
        uiState = uiState,
        signedIn = signedIn,
        audioPermission = audioPermission,
        cameraPermissionDenied = cameraPermission.denied && !cameraPermission.granted,
        onMicMutedChange = vm::setMicMuted,
        onSpeakerMutedChange = vm::setSpeakerMuted,
        onCameraToggle = {
            when {
                uiState.cameraOn -> vm.setCameraOn(false)
                cameraPermission.granted -> vm.setCameraOn(true)
                else -> {
                    cameraWanted = true
                    cameraPermission.request()
                }
            }
        },
        onSwitchCamera = vm::switchCamera,
        onStart = { vm.start(VoiceLiveMode.Audio) },
        onReconnect = vm::reconnect,
        onOpenAppSettings = cameraPermission.openSettings,
        onSignIn = {
            vm.stop()
            onSignIn()
        },
    )
}
