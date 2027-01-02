package ai.duagenai.design.feature.voice.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilySansFontFamily
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.withTabularNumbers
import ai.duagenai.design.core.ui.AudioPermissionState
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaSwitchRow
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.FailureCause
import ai.duagenai.design.core.ui.RequestAudioPermissionOnOpen
import ai.duagenai.design.core.ui.failureCauseFor
import ai.duagenai.design.core.ui.failureGlyph
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberAudioPermission
import ai.duagenai.design.core.ui.rememberDuaHaptics
import ai.duagenai.design.feature.voice.data.VoiceLiveMode
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.MutableCubic

/**
 * Full-screen Voice Live, on the Voice Live screen: a back button and
 * title over the plain background, the pulsing green orb, an optional live
 * captions overlay, and the working controls (Video, Mute/Unmute, End) in
 * one outlined capsule at the bottom.
 *
 * Stateless about the call: [uiState] comes from `VoiceLiveViewModel`
 * (feature/voice) through `VoiceLiveRoute`, which also owns the mic and
 * camera grants. Called without them (previews) it renders an idle call.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceLiveScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    userName: String = "",
    uiState: VoiceLiveUiState = VoiceLiveUiState(),
    signedIn: Boolean = true,
    audioPermission: AudioPermissionState? = null,
    cameraPermissionDenied: Boolean = false,
    onMicMutedChange: (Boolean) -> Unit = {},
    onSpeakerMutedChange: (Boolean) -> Unit = {},
    onCaptionsToggle: () -> Unit = {},
    onDuplexBetaChange: (Boolean) -> Unit = {},
    onCameraToggle: () -> Unit = {},
    onSwitchCamera: () -> Unit = {},
    onStart: () -> Unit = {},
    onReconnect: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    val micPermission =
        audioPermission ?: rememberAudioPermission().also {
            RequestAudioPermissionOnOpen(it)
        }

    val isMicMuted = uiState.micMuted
    val isCameraOn = uiState.cameraOn
    val isSpeakerMuted = uiState.speakerMuted
    val isCaptionsOn = uiState.captionsEnabled
    val micActive = micPermission.granted && !isMicMuted
    val cameraLive = isCameraOn && uiState.phase == VoiceLivePhase.Live
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    val reduceMotion = rememberReduceMotion()
    val haptics = rememberDuaHaptics()

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        // Main vertical content
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            // Top bar: the round back button and the title on the
            // left, speaker, captions, and settings toggles on the right.
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back)) {
                    Icon(
                        DuaIcons.ArrowLeft,
                        contentDescription = null,
                        modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
                    )
                }
                Text(
                    text = stringResource(R.string.voice_live_title),
                    style = DuaGenAITextStyles.innerTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                DuaIconButton(
                    onClick = {
                        val nextSpeakerMuted = !isSpeakerMuted
                        haptics.toggle(!nextSpeakerMuted)
                        onSpeakerMutedChange(nextSpeakerMuted)
                    },
                    contentDescription = stringResource(R.string.voice_live_speaker_cd),
                    selected = !isSpeakerMuted,
                ) {
                    Icon(
                        imageVector =
                            if (isSpeakerMuted) {
                                DuaIcons.VolumeX
                            } else {
                                DuaIcons.Volume2
                            },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DuaIconButton(
                    onClick = {
                        haptics.toggle(!isCaptionsOn)
                        onCaptionsToggle()
                    },
                    contentDescription =
                        stringResource(
                            if (isCaptionsOn) {
                                R.string.voice_live_captions_on_cd
                            } else {
                                R.string.voice_live_captions_off_cd
                            },
                        ),
                    selected = isCaptionsOn,
                    modifier = Modifier.testTag("voice_live_captions_toggle"),
                ) {
                    Icon(
                        imageVector =
                            if (isCaptionsOn) {
                                DuaIcons.Captions
                            } else {
                                DuaIcons.CaptionsOff
                            },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DuaIconButton(
                    onClick = { showSettingsSheet = true },
                    contentDescription = stringResource(R.string.voice_live_settings_cd),
                    selected = uiState.duplexBetaEnabled,
                    modifier = Modifier.testTag("voice_live_settings_button"),
                ) {
                    Icon(
                        imageVector = DuaIcons.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Active-camera indicator: shown while frames are going to Gemini,
            // with the front/back switch and the vision time guard.
            if (cameraLive) {
                VoiceLiveCameraIndicator(
                    facing = uiState.cameraFacing,
                    secondsLeft = uiState.visionSecondsLeft,
                    onSwitchCamera = {
                        haptics.virtualKey()
                        onSwitchCamera()
                    },
                )
            }

            // Center Visualizer & Headline
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                // A short screen gets a half-size orb, so the headline and Start stay in view.
                val orbScale = if (maxHeight < CompactVoiceHeight) 0.5f else 1f
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    // The Dua Warm voice orb: a pulsing primaryContainer halo round a
                    // 112dp primary circle with five equaliser bars, calm when the
                    // mic is muted or not yet allowed.
                    VoiceLiveOrb(
                        orbScale = orbScale,
                        micActive = micActive,
                        reduceMotion = reduceMotion,
                    )

                    Spacer(Modifier.height(24.dp * orbScale))

                    // Headline ("Hi Fareed, what's the plan?" or default greeting)
                    val headline =
                        if (userName.isNotBlank()) {
                            stringResource(R.string.voice_live_greeting_name, userName)
                        } else {
                            stringResource(R.string.voice_live_greeting)
                        }

                    Text(
                        text = headline,
                        style = DuaGenAITextStyles.screenTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(8.dp))

                    // Status indication
                    val isCameraLimit =
                        uiState.endReason == VoiceLiveEndReason.CameraTimeLimit ||
                            (uiState.endReason == null && uiState.limitReached && uiState.mode == VoiceLiveMode.Vision)
                    val isAudioLimit =
                        uiState.endReason == VoiceLiveEndReason.AudioSessionLimit ||
                            (uiState.endReason == null && uiState.limitReached && uiState.mode == VoiceLiveMode.Audio)
                    val isServerReconnect = uiState.endReason == VoiceLiveEndReason.ServerReconnect
                    val resolvedCause: FailureCause? =
                        uiState.failureCause
                            ?: when {
                                isCameraLimit || isAudioLimit -> {
                                    failureCauseFor(FailureCategory.SessionLimit, retryable = true)
                                }

                                isServerReconnect -> {
                                    failureCauseFor(FailureCategory.Server, retryable = true)
                                }

                                uiState.phase == VoiceLivePhase.Failed -> {
                                    failureCauseFor(FailureCategory.Server, retryable = true)
                                }

                                else -> {
                                    null
                                }
                            }
                    val callProblem =
                        uiState.phase == VoiceLivePhase.Failed ||
                            uiState.limitReached ||
                            resolvedCause != null
                    val statusText =
                        when {
                            !micPermission.granted -> {
                                stringResource(R.string.voice_live_mic_permission_needed)
                            }

                            !signedIn -> {
                                stringResource(R.string.voice_live_sign_in)
                            }

                            isCameraLimit -> {
                                stringResource(R.string.voice_live_limit_reached)
                            }

                            isAudioLimit -> {
                                stringResource(R.string.voice_live_audio_limit_reached)
                            }

                            isServerReconnect -> {
                                stringResource(R.string.voice_live_server_reconnect)
                            }

                            resolvedCause != null -> {
                                voiceFailureStatusText(uiState.errorMessage, resolvedCause)
                            }

                            uiState.phase == VoiceLivePhase.Connecting -> {
                                stringResource(R.string.voice_live_connecting)
                            }

                            uiState.phase == VoiceLivePhase.Ended -> {
                                stringResource(R.string.voice_live_ended)
                            }

                            uiState.phase == VoiceLivePhase.Idle -> {
                                stringResource(R.string.voice_live_ready)
                            }

                            isMicMuted -> {
                                stringResource(R.string.voice_live_paused)
                            }

                            uiState.modelSpeaking -> {
                                stringResource(R.string.voice_live_speaking)
                            }

                            else -> {
                                stringResource(R.string.voice_live_listening)
                            }
                        }
                    val displayCause = if (micPermission.granted && signedIn) resolvedCause else null
                    val statusColor =
                        if (!micActive || callProblem) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    if (displayCause != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = failureGlyph(displayCause.category),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp).testTag("voice_live_failure_glyph"),
                            )
                            DuaStatusMessage(
                                text = statusText,
                                style =
                                    MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = TeamilySansFontFamily,
                                    ),
                                color = statusColor,
                                textAlign = TextAlign.Center,
                                liveRegionMode = LiveRegionMode.Polite,
                                modifier =
                                    Modifier
                                        .weight(1f, fill = false)
                                        .testTag("voice_live_status"),
                            )
                        }
                    } else {
                        DuaStatusMessage(
                            text = statusText,
                            style =
                                MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = TeamilySansFontFamily,
                                ),
                            color = statusColor,
                            textAlign = TextAlign.Center,
                            liveRegionMode = LiveRegionMode.Polite,
                            modifier = Modifier.testTag("voice_live_status"),
                        )
                    }

                    if (uiState.duplexFallbackNotice) {
                        Spacer(Modifier.height(8.dp))
                        DuaStatusMessage(
                            text = stringResource(R.string.voice_live_duplex_fallback),
                            style =
                                MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = TeamilySansFontFamily,
                                ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            liveRegionMode = LiveRegionMode.Polite,
                            modifier = Modifier.testTag("voice_live_duplex_fallback_notice"),
                        )
                    }

                    // The call starts only on this tap, never on its own.
                    val canStart = micPermission.granted && signedIn && uiState.phase == VoiceLivePhase.Idle
                    if (canStart) {
                        Spacer(Modifier.height(16.dp))
                        DuaButton(
                            onClick = {
                                haptics.confirm()
                                onStart()
                            },
                            modifier =
                                Modifier
                                    .minTouchTarget()
                                    .testTag("voice_live_start_button"),
                        ) {
                            Text(stringResource(R.string.voice_live_start))
                        }
                    }

                    val authFailure = signedIn && resolvedCause?.category == FailureCategory.Auth
                    val dailyLimitExhausted =
                        resolvedCause != null &&
                            resolvedCause.category == FailureCategory.SessionLimit &&
                            !resolvedCause.retryable &&
                            !isCameraLimit &&
                            !isAudioLimit
                    if (!signedIn || authFailure) {
                        Spacer(Modifier.height(16.dp))
                        DuaButton(
                            onClick = onSignIn,
                            modifier =
                                Modifier
                                    .minTouchTarget()
                                    .testTag("voice_live_sign_in_button"),
                        ) {
                            Text(stringResource(R.string.action_sign_in))
                        }
                    }

                    // 1-tap reconnect after a guard, goAway, drop, focus loss, or retryable failure.
                    val canReconnect =
                        micPermission.granted &&
                            signedIn &&
                            !authFailure &&
                            !dailyLimitExhausted &&
                            (
                                uiState.limitReached ||
                                    uiState.phase == VoiceLivePhase.Failed ||
                                    uiState.phase == VoiceLivePhase.Ended
                            )
                    if (canReconnect) {
                        Spacer(Modifier.height(16.dp))
                        DuaButton(
                            variant = DuaButtonVariant.Tonal,
                            onClick = {
                                haptics.confirm()
                                onReconnect()
                            },
                            modifier =
                                Modifier
                                    .minTouchTarget()
                                    .testTag("voice_live_reconnect_button"),
                        ) {
                            Text(stringResource(R.string.voice_live_reconnect))
                        }
                    }

                    if (cameraPermissionDenied) {
                        Spacer(Modifier.height(12.dp))
                        DuaStatusMessage(
                            text = stringResource(R.string.voice_live_camera_permission_needed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            liveRegionMode = LiveRegionMode.Assertive,
                        )
                        DuaTextButton(
                            onClick = onOpenAppSettings,
                            modifier =
                                Modifier
                                    .minTouchTarget()
                                    .testTag("voice_live_camera_settings_button"),
                        ) {
                            Text(stringResource(R.string.voice_live_mic_permission_settings))
                        }
                    }

                    if (!micPermission.granted) {
                        Spacer(Modifier.height(16.dp))
                        Surface(
                            shape = TeamilyShapes.card,
                            color = teamilyPalette().cardFill,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier =
                                Modifier
                                    .widthIn(max = 360.dp)
                                    .fillMaxWidth()
                                    .testTag("voice_live_mic_permission_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.voice_live_mic_permission_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    DuaButton(
                                        variant = DuaButtonVariant.Tonal,
                                        onClick = micPermission.request,
                                        modifier =
                                            Modifier
                                                .minTouchTarget()
                                                .testTag("voice_live_allow_mic_button"),
                                    ) {
                                        Text(stringResource(R.string.voice_live_mic_permission_allow))
                                    }
                                    if (micPermission.denied) {
                                        DuaTextButton(
                                            onClick = micPermission.openSettings,
                                            modifier =
                                                Modifier
                                                    .minTouchTarget()
                                                    .testTag("voice_live_mic_settings_button"),
                                        ) {
                                            Text(stringResource(R.string.voice_live_mic_permission_settings))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live captions overlay between the voice orb and bottom control dock.
            AnimatedVisibility(
                visible = isCaptionsOn,
                enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
                exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically(),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
            ) {
                VoiceLiveCaptionsPanel(
                    turns = uiState.transcript,
                    reduceMotion = reduceMotion,
                )
            }

            // Bottom control dock: one white 36dp panel with labelled controls and the red End.
            Surface(
                shape = TeamilyShapes.voiceDock,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 1. Camera toggle
                    VoiceDockItem(label = stringResource(R.string.voice_live_video_label), active = isCameraOn) {
                        DuaIconButton(
                            onClick = {
                                haptics.toggle(!isCameraOn)
                                onCameraToggle()
                            },
                            contentDescription = stringResource(R.string.voice_live_camera_cd),
                            selected = isCameraOn,
                        ) {
                            Icon(
                                if (isCameraOn) DuaIcons.Video else DuaIcons.VideoOff,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    // 2. Mic mute / permission toggle
                    VoiceDockItem(
                        label =
                            stringResource(
                                if (isMicMuted) R.string.voice_live_unmute_label else R.string.voice_live_mute_label,
                            ),
                        active = true,
                    ) {
                        DuaIconButton(
                            onClick = {
                                if (!micPermission.granted) {
                                    haptics.virtualKey()
                                    micPermission.request()
                                } else {
                                    val nextMicMuted = !isMicMuted
                                    haptics.toggle(!nextMicMuted)
                                    onMicMutedChange(nextMicMuted)
                                }
                            },
                            contentDescription = stringResource(R.string.voice_live_mic_cd),
                            selected = true,
                        ) {
                            Icon(
                                if (!micActive) DuaIcons.MicOff else DuaIcons.Mic,
                                contentDescription = null,
                                tint = if (!micActive) MaterialTheme.colorScheme.error else LocalContentColor.current,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    // 3. End: the red circle
                    VoiceDockItem(
                        label = stringResource(R.string.voice_live_end_label),
                        labelColor = MaterialTheme.colorScheme.error,
                    ) {
                        val endCd = stringResource(R.string.voice_live_end_cd)
                        Box(
                            modifier =
                                Modifier
                                    .minTouchTarget()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error)
                                    .clickable(role = Role.Button) {
                                        haptics.reject()
                                        onBack()
                                    }.semantics { contentDescription = endCd },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                DuaIcons.X,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        if (showSettingsSheet) {
            DuaSheet(
                onDismissRequest = { showSettingsSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                modifier = Modifier.testTag("voice_live_settings_sheet"),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.voice_live_settings_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier =
                            Modifier
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                                .semantics { heading() },
                    )
                    DuaSwitchRow(
                        title = stringResource(R.string.voice_live_duplex_title),
                        summary = stringResource(R.string.voice_live_duplex_subtitle),
                        checked = uiState.duplexBetaEnabled,
                        onCheckedChange = { enabled ->
                            haptics.toggle(enabled)
                            onDuplexBetaChange(enabled)
                        },
                        modifier = Modifier.testTag("voice_live_duplex_toggle"),
                    )
                }
            }
        }
    }
}

/** Below this height the voice orb is drawn at half size. */
private val CompactVoiceHeight = 420.dp

@Composable
private fun voiceFailureStatusText(
    errorMessage: String?,
    cause: FailureCause,
): String {
    errorMessage?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    return when (cause.category) {
        FailureCategory.Offline -> stringResource(R.string.voice_live_error_offline)
        FailureCategory.Timeout -> stringResource(R.string.voice_live_error_timeout)
        FailureCategory.Auth -> stringResource(R.string.voice_live_error_auth)
        FailureCategory.Server -> stringResource(R.string.voice_live_error)
        FailureCategory.AudioFocus -> stringResource(R.string.failure_cause_audio_focus)
        FailureCategory.SessionLimit -> stringResource(R.string.voice_live_daily_limit_reached)
        FailureCategory.Unknown -> stringResource(R.string.voice_live_error)
    }
}

/** Base heights for the five equalizer bars inside the voice orb. */
private val VoiceOrbBarHeights = listOf(16.dp, 28.dp, 32.dp, 24.dp, 16.dp)

/**
 * How far the active halo morphs from [MaterialShapes.Circle] toward
 * [MaterialShapes.Clover8Leaf]. Below 1 so the clover stays a subtle scallop.
 */
private val VoiceOrbMorphMax = 0.6f

/**
 * Isolated voice orb composable that owns the infinite pulse transition and defers all animated
 * state reads into draw-phase `graphicsLayer` and `drawBehind` blocks so [VoiceLiveScreen] never
 * recomposes or re-lays out on animation frames.
 *
 * The outer and mid halos are a Material 3 Expressive morph ([Morph] from [MaterialShapes.Circle]
 * to [MaterialShapes.Clover8Leaf]): a soft circle while idle, easing toward a subtle scalloped
 * clover while the mic is active. With [reduceMotion] no morph animation exists and both halos
 * stay circles. The 112dp core stays a circle, so the five equaliser bars stay centred inside it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VoiceLiveOrb(
    orbScale: Float,
    micActive: Boolean,
    reduceMotion: Boolean,
) {
    val pulseScaleState: State<Float>?
    val auraAlphaState: State<Float>?
    val morphState: State<Float>?
    if (reduceMotion) {
        pulseScaleState = null
        auraAlphaState = null
        morphState = null
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "VoiceLivePulse")
        pulseScaleState =
            infiniteTransition.animateFloat(
                initialValue = 0.88f,
                targetValue = 1.12f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(1600, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "PulseScale",
            )
        auraAlphaState =
            infiniteTransition.animateFloat(
                initialValue = 0.25f,
                targetValue = 0.65f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(1600, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "AuraAlpha",
            )
        morphState =
            infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = VoiceOrbMorphMax,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(2400, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "HaloMorph",
            )
    }

    // Built once; each frame only reads the morph at the current progress, in the draw phase.
    val haloMorph =
        remember {
            Morph(MaterialShapes.Circle, MaterialShapes.Clover8Leaf)
        }
    val haloPath = remember { Path() }
    val haloCubic = remember { MutableCubic() }
    val haloColor = MaterialTheme.colorScheme.primaryContainer
    val drawHalo: DrawScope.() -> Unit = {
        // Idle, muted or reduced motion: progress 0 is the plain circle.
        val progress = if (micActive) (morphState?.value ?: 0f) else 0f
        drawPath(
            haloMorph.writeHaloPath(haloPath, haloCubic, progress, size.width, size.height),
            color = haloColor,
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(168.dp * orbScale),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = if (micActive) (pulseScaleState?.value ?: 1f) else 1f
                        scaleX = scale
                        scaleY = scale
                        alpha = auraAlphaState?.value ?: 0.45f
                    }.drawBehind(drawHalo),
        )
        Box(
            modifier =
                Modifier
                    .size(140.dp * orbScale)
                    .drawBehind(drawHalo),
        )
        Box(
            modifier =
                Modifier
                    .size(112.dp * orbScale)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VoiceOrbBarHeights.forEachIndexed { i, h ->
                    Box(
                        modifier =
                            Modifier
                                .width(4.dp)
                                .height(h * orbScale)
                                .graphicsLayer {
                                    scaleY = if (micActive) (pulseScaleState?.value ?: 1f) else 0.65f
                                }.clip(CircleShape)
                                .background(
                                    if (i % 2 == 0) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimary
                                    },
                                ),
                    )
                }
            }
        }
    }
}

/**
 * Fills [out] with this morph at [progress], scaled from the normalised 0..1 shape space into a
 * [width] x [height] box. MaterialShapes polygons are centred on (0.5, 0.5).
 */
private fun Morph.writeHaloPath(
    out: Path,
    scratch: MutableCubic,
    progress: Float,
    width: Float,
    height: Float,
): Path {
    out.rewind()
    // forEachCubic reuses [scratch], so every coordinate is copied out during its callback.
    // One curve is held back to end the last curve exactly where the first one started.
    var started = false
    var startX = 0f
    var startY = 0f
    var control0X = 0f
    var control0Y = 0f
    var control1X = 0f
    var control1Y = 0f
    var endX = 0f
    var endY = 0f
    forEachCubic(progress, scratch) { c ->
        if (started) {
            out.cubicTo(control0X, control0Y, control1X, control1Y, endX, endY)
        } else {
            started = true
            startX = c.anchor0X * width
            startY = c.anchor0Y * height
            out.moveTo(startX, startY)
        }
        control0X = c.control0X * width
        control0Y = c.control0Y * height
        control1X = c.control1X * width
        control1Y = c.control1Y * height
        endX = c.anchor1X * width
        endY = c.anchor1Y * height
    }
    if (!started) return out
    out.cubicTo(control0X, control0Y, control1X, control1Y, startX, startY)
    out.close()
    return out
}

/**
 * Scrollable frosted live captions panel between the voice orb and the bottom
 * dock. Uses [LiveRegionMode.Polite] so TalkBack announces new speech turns
 * without interrupting ongoing navigation, and honours [reduceMotion].
 */
@Composable
private fun VoiceLiveCaptionsPanel(
    turns: List<VoiceTranscriptTurn>,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val lastTextLength = turns.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(turns.size, lastTextLength) {
        if (turns.isNotEmpty()) {
            val targetIndex = turns.lastIndex
            if (reduceMotion) {
                listState.scrollToItem(targetIndex)
            } else {
                listState.animateScrollToItem(targetIndex)
            }
        }
    }

    val shape = TeamilyShapes.card
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .frostedChromeShadow(shape = shape)
                .frostedGlass(shape = shape)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("voice_live_captions_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.voice_live_captions_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        if (turns.isEmpty()) {
            Text(
                text = stringResource(R.string.voice_live_captions_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp, max = 180.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                items(turns, key = { it.id }) { turn ->
                    val speakerLabel =
                        when (turn.speaker) {
                            VoiceTranscriptSpeaker.User -> stringResource(R.string.voice_live_caption_speaker_you)
                            VoiceTranscriptSpeaker.Assistant -> stringResource(R.string.voice_live_caption_speaker_dua)
                        }
                    val speakerColor =
                        when (turn.speaker) {
                            VoiceTranscriptSpeaker.User -> teamilyPalette().accentText
                            VoiceTranscriptSpeaker.Assistant -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = speakerLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = speakerColor,
                        )
                        Text(
                            text = turn.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

/** One dock control with its short label under it. The control itself carries the TalkBack name. */
@Composable
private fun VoiceDockItem(
    label: String,
    active: Boolean = false,
    labelColor: Color = if (active) teamilyPalette().accentText else MaterialTheme.colorScheme.onSurfaceVariant,
    control: @Composable () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        control()
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = labelColor,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/**
 * "Camera on" pill with the front/back switch. The dot and the label make the
 * camera's state visible at all times while frames leave the phone.
 */
@Composable
private fun VoiceLiveCameraIndicator(
    facing: VoiceLiveCameraFacing,
    secondsLeft: Int?,
    onSwitchCamera: () -> Unit,
) {
    val label =
        if (facing == VoiceLiveCameraFacing.Front) {
            stringResource(R.string.voice_live_camera_on_front)
        } else {
            stringResource(R.string.voice_live_camera_on_back)
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .testTag("voice_live_camera_indicator"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = TeamilyShapes.sheet,
            color = MaterialTheme.colorScheme.errorContainer,
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text =
                        if (secondsLeft != null) {
                            stringResource(
                                R.string.voice_live_camera_time_left,
                                label,
                                secondsLeft / 60,
                                secondsLeft % 60,
                            )
                        } else {
                            label
                        },
                    style = MaterialTheme.typography.labelLarge.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                IconButton(
                    onClick = onSwitchCamera,
                    modifier =
                        Modifier
                            .size(48.dp)
                            .testTag("voice_live_switch_camera_button"),
                ) {
                    Icon(
                        imageVector = DuaIcons.SwitchCamera,
                        contentDescription = stringResource(R.string.voice_live_switch_camera_cd),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
    }
}

@Preview(name = "Voice Live — Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun VoiceLiveLightPreview() =
    DuaGenAITheme(darkTheme = false) {
        VoiceLiveScreen(onBack = {}, userName = "Fareed")
    }

@Preview(name = "Voice Live — Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun VoiceLiveDarkPreview() =
    DuaGenAITheme(darkTheme = true) {
        VoiceLiveScreen(onBack = {}, userName = "Fareed")
    }
