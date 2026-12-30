package ai.duagenai.design.feature.voice.ui

import ai.duagenai.design.core.common.nowLabel
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.ui.RequestAudioPermissionOnOpen
import ai.duagenai.design.core.ui.rememberAudioPermission
import ai.duagenai.design.core.ui.rememberCameraPermission
import ai.duagenai.design.feature.voice.data.VoiceLiveMode
import ai.duagenai.design.nav.newDuaChatId
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.concurrent.atomic.AtomicReference

/**
 * Live Voice destination: owns the mic and camera grants and the
 * [VoiceLiveViewModel], and renders the stateless [VoiceLiveScreen].
 *
 * The call starts only when the user is signed in and `RECORD_AUDIO` is
 * granted (asked when the screen opens, which is the user tapping Live
 * Voice). `CAMERA` is asked only when the camera toggle is tapped. Leaving
 * the screen, by back or by the End button, ends the session, appends any
 * captured spoken turns to [transcriptStore], and opens that Dua chat thread.
 */
@Composable
fun VoiceLiveRoute(
    onBack: () -> Unit,
    signedIn: Boolean,
    modifier: Modifier = Modifier,
    userName: String = "",
    duplexBetaEnabled: Boolean = false,
    onDuplexBetaChange: (Boolean) -> Unit = {},
    voiceViewModel: VoiceLiveViewModel? = null,
    onSignIn: () -> Unit = {},
    transcriptStore: ChatTranscriptStore? = null,
    onOpenChat: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val handoffChatIdRef = remember { AtomicReference<String?>(null) }
    val onTranscriptReady: (List<VoiceTranscriptTurn>) -> Unit =
        remember(transcriptStore) {
            { turns ->
                if (transcriptStore != null && turns.isNotEmpty()) {
                    val chatId = handoffChatIdRef.updateAndGet { it ?: newDuaChatId() }!!
                    appendVoiceTranscript(transcriptStore, chatId, turns)
                }
            }
        }
    val vm =
        voiceViewModel ?: viewModel {
            VoiceLiveViewModel.create(context, onTranscriptReady = onTranscriptReady)
        }
    val uiState by vm.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(vm, duplexBetaEnabled) {
        vm.setDuplexBetaEnabled(duplexBetaEnabled)
    }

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
    DisposableEffect(vm, context) {
        val stopHandler = { vm.stop() }
        VoiceLiveService.onStopRequested = stopHandler
        onDispose {
            if (VoiceLiveService.onStopRequested === stopHandler) {
                VoiceLiveService.onStopRequested = null
            }
            if (shouldStopVoiceOnDispose(context)) {
                vm.stop()
            }
        }
    }

    val leave = {
        vm.stop()
        val chatId = handoffChatIdRef.get()
        if (chatId != null && onOpenChat != null) {
            onOpenChat(chatId)
        } else {
            onBack()
        }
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
        onCaptionsToggle = vm::toggleCaptions,
        onDuplexBetaChange = { enabled ->
            vm.setDuplexBetaEnabled(enabled)
            onDuplexBetaChange(enabled)
        },
        onCameraToggle = {
            when {
                uiState.cameraOn -> {
                    vm.setCameraOn(false)
                }

                cameraPermission.granted -> {
                    vm.setCameraOn(true)
                }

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

/**
 * Returns false only when [context] belongs to an [Activity] being recreated for a
 * configuration change (rotation, fold/unfold, window resize), so an active Live Voice
 * session stays alive while [VoiceLiveViewModel.onCleared] handles final teardown.
 */
internal fun shouldStopVoiceOnDispose(context: Context): Boolean {
    var current: Context? = context
    while (current != null) {
        if (current is Activity) {
            return !current.isChangingConfigurations
        }
        current = (current as? ContextWrapper)?.baseContext
    }
    return true
}

/** Appends finalized voice transcript turns to [chatId] in [store] as [SavedMessage] entries. */
internal fun appendVoiceTranscript(
    store: ChatTranscriptStore,
    chatId: String,
    turns: List<VoiceTranscriptTurn>,
    time: String = nowLabel(),
) {
    for (turn in turns) {
        val text = turn.text.trim()
        if (text.isEmpty()) continue
        val who =
            when (turn.speaker) {
                VoiceTranscriptSpeaker.User -> SavedMessage.USER
                VoiceTranscriptSpeaker.Assistant -> SavedMessage.AGENT
            }
        store.append(
            chatId,
            SavedMessage(who = who, text = text, time = time, sentAtMs = System.currentTimeMillis()),
        )
    }
}
