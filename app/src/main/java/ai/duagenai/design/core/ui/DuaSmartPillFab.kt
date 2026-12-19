package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.duaOrbPalette
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.hypot

/** How long a finger must stay down on the pill before Voice opens. */
internal const val HOLD_VOICE_DURATION_MS = 450L

/**
 * Dua's Smart Pill: an expanded capsule (small orb + label) that morphs into a
 * collapsed [LocalDuaGenAISizes] `orbFab` orb, with the [DuaWaveFoldOrb]
 * running continuously inside both.
 *
 * - Tap calls [onTap]. Holding for [HOLD_VOICE_DURATION_MS] calls
 *   [onLongPressVoice], with a sweep ring as feedback; moving more than 8dp
 *   cancels the hold, so a scroll never opens Voice.
 * - TalkBack gets one button with a click action and a "Speak to Dua"
 *   long-click action, so Voice does not depend on a timed gesture.
 * - Every colour comes from [teamilyPalette] and [duaOrbPalette]; every label
 *   from `strings.xml`. The touch target never drops below 48dp.
 * - Fills, shadow, padding and label follow Dua-Duet `DuaSmartPillFab`.
 *   [micRms] passes a live mic level (0..1) to the orb in Voice;
 *   [onHoldCancelled] runs when a drag cancels a hold.
 */
@Composable
fun DuaSmartPillFab(
    state: DuaSmartOrbState,
    onTap: () -> Unit,
    onLongPressVoice: () -> Unit,
    modifier: Modifier = Modifier,
    pendingApprovals: Int = 1,
    isCollapsed: Boolean = false,
    micRms: Float = 0f,
    onHoldCancelled: (() -> Unit)? = null,
) {
    val palette = teamilyPalette()
    val orbPalette = duaOrbPalette()
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val reduceMotion = rememberReduceMotion()
    val haptics = rememberDuaHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPressVoice by rememberUpdatedState(onLongPressVoice)
    val currentOnHoldCancelled by rememberUpdatedState(onHoldCancelled)
    val isDark = DuaGenAITheme.isDark

    var isPressed by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    val safeApprovals = pendingApprovals.coerceAtLeast(1)
    val pillLabel = when (state) {
        DuaSmartOrbState.IDLE -> stringResource(R.string.smart_pill_ask)
        DuaSmartOrbState.THINKING -> stringResource(R.string.smart_pill_thinking)
        DuaSmartOrbState.APPROVAL ->
            pluralStringResource(R.plurals.smart_pill_approvals, safeApprovals, safeApprovals)
        DuaSmartOrbState.VOICE -> stringResource(R.string.smart_pill_listening)
    }
    val accessibleDesc = stringResource(R.string.smart_pill_cd, pillLabel)
    val voiceActionLabel = stringResource(R.string.smart_pill_action_voice)

    // As in Dua-Duet: Approval fills with Clay in light and Ember in dark, with
    // ink on top (5.9:1 on Clay, 9.3:1 on Ember). Voice uses the action black.
    // Idle and Thinking sit on the card surface, 96% in light, solid in dark.
    val approvalFill = if (isDark) palette.accentText else palette.accent
    val targetContainerColor = when {
        isCollapsed -> Color.Transparent
        state == DuaSmartOrbState.APPROVAL -> approvalFill
        state == DuaSmartOrbState.VOICE -> palette.actionBlack
        else -> palette.bgSurface.copy(alpha = if (isDark) 1f else 0.96f)
    }
    // The idle edge keeps the 3:1 WCAG 1.4.11 [duaOrbPalette] pillEdge.
    val targetBorderColor = when {
        isCollapsed -> Color.Transparent
        state == DuaSmartOrbState.APPROVAL -> approvalFill
        state == DuaSmartOrbState.VOICE -> palette.actionBlack
        else -> orbPalette.pillEdge
    }
    val targetInkColor = when (state) {
        DuaSmartOrbState.APPROVAL -> palette.accentContrast
        DuaSmartOrbState.VOICE -> palette.onAction
        else -> palette.textPrimary
    }

    val colorSpec = tween<Color>(if (reduceMotion) 0 else COLOR_MS)
    val containerColor by animateColorAsState(targetContainerColor, colorSpec, label = "smart_pill_bg")
    val borderColor by animateColorAsState(targetBorderColor, colorSpec, label = "smart_pill_border")
    val inkColor by animateColorAsState(targetInkColor, colorSpec, label = "smart_pill_ink")

    val orbSize by animateDpAsState(
        targetValue = if (isCollapsed) sizes.orbFab else sizes.orbPill,
        animationSpec = if (reduceMotion) {
            tween(0)
        } else {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
        },
        label = "smart_pill_orb_size",
    )
    val padSpec = tween<Dp>(if (reduceMotion) 0 else COLOR_MS)
    val startPadding by animateDpAsState(if (isCollapsed) 0.dp else spacing.sm, padSpec, label = "pad_start")
    val endPadding by animateDpAsState(if (isCollapsed) 0.dp else spacing.s15, padSpec, label = "pad_end")
    val verticalPadding by animateDpAsState(if (isCollapsed) 0.dp else spacing.s5, padSpec, label = "pad_v")
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "smart_pill_press_scale",
    )

    val dragSlopPx = with(density) { spacing.smd.toPx() }

    Surface(
        shape = CircleShape,
        color = containerColor,
        border = if (isCollapsed) null else BorderStroke(sizes.strokeThin, borderColor),
        shadowElevation = when {
            isCollapsed -> 0.dp
            isDark -> sizes.pillShadowDark
            else -> sizes.pillShadow
        },
        modifier = modifier
            .defaultMinSize(minWidth = sizes.touchTarget, minHeight = sizes.touchTarget)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = accessibleDesc
                onClick(label = pillLabel) {
                    currentOnTap()
                    true
                }
                onLongClick(label = voiceActionLabel) {
                    currentOnLongPressVoice()
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    var holdFired = false
                    var cancelledByDrag = false
                    isPressed = true
                    holdProgress = 0f

                    fun fireVoice() {
                        holdFired = true
                        isPressed = false
                        holdProgress = 0f
                        haptics.longPress()
                        currentOnLongPressVoice()
                    }

                    // Frame-clock timer: it follows the test clock too, unlike wall time.
                    val timerJob = scope.launch {
                        val startMs = withFrameMillis { it }
                        while (!holdFired && !cancelledByDrag) {
                            val elapsed = withFrameMillis { it } - startMs
                            holdProgress = (elapsed.toFloat() / HOLD_VOICE_DURATION_MS).coerceIn(0f, 1f)
                            if (elapsed >= HOLD_VOICE_DURATION_MS) {
                                fireVoice()
                            }
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                // A lift after a full hold whose frame never ran still counts as a hold.
                                if (!holdFired && !cancelledByDrag && change != null &&
                                    change.uptimeMillis - down.uptimeMillis >= HOLD_VOICE_DURATION_MS
                                ) {
                                    fireVoice()
                                }
                                break
                            }
                            val dist = hypot(
                                change.position.x - startPos.x,
                                change.position.y - startPos.y,
                            )
                            if (dist > dragSlopPx && !holdFired) {
                                cancelledByDrag = true
                                currentOnHoldCancelled?.invoke()
                                break
                            }
                        }
                    } finally {
                        timerJob.cancel()
                        isPressed = false
                        holdProgress = 0f
                    }

                    if (!holdFired && !cancelledByDrag) {
                        currentOnTap()
                    }
                }
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(
                start = startPadding,
                end = endPadding,
                top = verticalPadding,
                bottom = verticalPadding,
            ),
        ) {
            DuaWaveFoldOrb(
                orbSize = orbSize,
                state = state,
                showAmbientHalo = isCollapsed,
                showApprovalBadge = isCollapsed,
                onApprovalPill = !isCollapsed,
                isCompact = !isCollapsed,
                holdProgress = holdProgress,
                micRms = micRms,
            )
            AnimatedVisibility(
                visible = !isCollapsed,
                enter = if (reduceMotion) fadeIn(tween(0)) else fadeIn(tween(180)) + expandHorizontally(tween(200)),
                exit = if (reduceMotion) fadeOut(tween(0)) else fadeOut(tween(140)) + shrinkHorizontally(tween(180)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(spacing.s9))
                    // As in Dua-Duet: Thinking sweeps Clay text over the muted ink.
                    if (state == DuaSmartOrbState.THINKING) {
                        DuaTextShimmer(
                            text = pillLabel,
                            style = DuaShimmerStyle.WarmClaySweep,
                            pace = DuaShimmerPace.BALANCED,
                            textStyle = DuaGenAITextStyles.smartPill,
                            baseColor = palette.textSecondary,
                            highlightColor = palette.accentText,
                            maxLines = 1,
                        )
                    } else {
                        Text(
                            text = pillLabel,
                            style = DuaGenAITextStyles.smartPill,
                            color = inkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private const val COLOR_MS = 220
