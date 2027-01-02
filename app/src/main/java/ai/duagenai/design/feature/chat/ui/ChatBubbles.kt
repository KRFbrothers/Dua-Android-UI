package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.designsystem.DemoBadge
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalReadingMode
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.TeamilyMotion
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.readingModeMetrics
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.AnsweredBy
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.LocalIsOnline
import ai.duagenai.design.core.ui.AgentAvatar
import ai.duagenai.design.core.ui.ChatMarkdown
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.FailureCause
import ai.duagenai.design.core.ui.VerifiedCheck
import ai.duagenai.design.core.ui.classifyFailureMessage
import ai.duagenai.design.core.ui.failureGlyph
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDuaHaptics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** The agent avatar on top of a message. */
private val AGENT_AVATAR_SIZE = 28.dp

/** What is happening while a reply is on its way, as one accent line: the composer already shows that it runs. */
@Composable
internal fun TypingBubble(
    statusLabel: String? = null,
    thinking: String = "",
    skillProgress: SkillProgressState? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val activeStatus = statusLabel?.takeIf { it.isNotBlank() }
    val typingCd =
        if (activeStatus == null) {
            stringResource(R.string.chat_typing_cd)
        } else {
            stringResource(R.string.chat_progress_cd, activeStatus)
        }
    Column(Modifier.padding(horizontal = spacing.xs)) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = AGENT_AVATAR_SIZE)
                    .testTag("chat_streaming_card")
                    .semantics {
                        contentDescription = typingCd
                        liveRegion = LiveRegionMode.Polite
                    },
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = activeStatus ?: stringResource(R.string.chat_thinking),
                style = DuaGenAITextStyles.chatRowTitle.copy(fontWeight = FontWeight.SemiBold),
                color = teamilyPalette().accentText,
                maxLines = 2,
            )
        }
        skillProgress?.let { SkillProgressChip(it, Modifier.padding(top = spacing.xs)) }
        if (thinking.isNotBlank()) {
            Spacer(Modifier.height(spacing.sm))
            ThoughtCard(thought = thinking, isThinkingActive = true)
        }
    }
}

/**
 * Dua AI's thought summary (the `thinking` stream events) in the Dua-Duet
 * `AssistantChatCard` "Thinking steps" look: a muted 22dp card with the Clay sparkle and
 * label, open while Dua AI is thinking, closed once the answer starts, and a tap opens or
 * closes it. The body renders through [ChatMarkdown] in a white card with a hairline.
 */
@Composable
private fun ThoughtCard(
    thought: String,
    isThinkingActive: Boolean,
) {
    if (thought.isBlank()) return
    LocalThoughtCardCompositionObserver.current?.invoke()
    val reduceMotion = rememberReduceMotion()
    var expanded by rememberSaveable { mutableStateOf(isThinkingActive) }
    var userToggled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isThinkingActive) {
        if (!userToggled) expanded = isThinkingActive
    }
    val chevronRotationState =
        animateFloatAsState(
            targetValue = if (expanded) 180f else 0f,
            animationSpec = TeamilyMotion.tweenOrSnap(reduceMotion, 220),
            label = "thoughtChevron",
        )
    Surface(
        modifier =
            Modifier
                // As wide as the reply card under it.
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
                .clickable(role = Role.Button) {
                    userToggled = true
                    expanded = !expanded
                }.testTag("chat_thought_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = teamilyPalette().cardFill,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ThoughtHeaderLabel(
                    isThinkingActive = isThinkingActive,
                    reduceMotion = reduceMotion,
                )
                Icon(
                    imageVector = DuaIcons.ChevronDown,
                    contentDescription =
                        stringResource(
                            if (expanded) R.string.chat_thoughts_collapse_cd else R.string.chat_thoughts_expand_cd,
                        ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = chevronRotationState.value },
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter =
                    expandVertically(TeamilyMotion.tweenOrSnap(reduceMotion, 220)) +
                        fadeIn(TeamilyMotion.tweenOrSnap(reduceMotion, 180)),
                exit =
                    shrinkVertically(TeamilyMotion.tweenOrSnap(reduceMotion, 200)) +
                        fadeOut(TeamilyMotion.tweenOrSnap(reduceMotion, 150)),
            ) {
                Surface(
                    shape = TeamilyShapes.lg,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, teamilyPalette().border),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                ) {
                    SelectionContainer {
                        LocalThoughtBodyCompositionObserver.current?.invoke()
                        ChatMarkdown(
                            raw = thought.trim(),
                            modifier =
                                Modifier
                                    .padding(12.dp)
                                    .testTag("chat_thought_body"),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Isolated header label for [ThoughtCard] that owns the active-thinking pulse transition and
 * reads its alpha inside draw-phase `graphicsLayer` so the card body never recomposes per frame.
 */
@Composable
private fun ThoughtHeaderLabel(
    isThinkingActive: Boolean,
    reduceMotion: Boolean,
) {
    val pulseAlphaState =
        if (isThinkingActive && !reduceMotion) {
            val pulse = rememberInfiniteTransition(label = "thoughtPulse")
            pulse.animateFloat(
                initialValue = 0.45f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
                label = "thoughtPulseAlpha",
            )
        } else {
            null
        }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier.graphicsLayer {
                alpha = pulseAlphaState?.value ?: 1f
            },
    ) {
        Icon(
            imageVector = DuaIcons.Sparkles,
            contentDescription = null,
            tint = teamilyPalette().accentText,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text =
                stringResource(
                    if (isThinkingActive) R.string.chat_thinking else R.string.chat_thought_process,
                ),
            style = MaterialTheme.typography.labelMedium,
            color = teamilyPalette().accentText,
        )
    }
}

/**
 * Inline approval card for an engine write-tool request (`type: "approval"` SSE event).
 * Transitions cleanly from pending Approve/Reject buttons to the settled server outcome.
 */
@Composable
internal fun AgentApprovalCard(
    approval: PendingAgentApproval,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val haptics = rememberDuaHaptics()
    var showDiff by rememberSaveable(approval.id) { mutableStateOf(false) }
    val settled = approval.resolutionStatus != null
    val statusLabel =
        when (approval.resolutionStatus) {
            "done" -> stringResource(R.string.chat_approval_done)
            "rejected" -> stringResource(R.string.chat_approval_rejected)
            "failed" -> stringResource(R.string.chat_approval_failed)
            else -> stringResource(R.string.chat_approval_badge)
        }
    val statusColor =
        when (approval.resolutionStatus) {
            "failed" -> MaterialTheme.colorScheme.error
            "rejected" -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> teamilyPalette().accentText
        }
    val border =
        if (settled) {
            BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        } else {
            BorderStroke(1.dp, teamilyPalette().accentText)
        }

    Surface(
        shape = DuagenAIShapeTokens.chatBubble,
        color = MaterialTheme.colorScheme.surface,
        border = border,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("chat_approval_card_${approval.id}")
                .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = statusLabel,
                    style = DuaGenAITextStyles.pillLabel,
                    color = statusColor,
                )
                if (!settled && approval.expiresInSeconds >= 60) {
                    Text(
                        text =
                            stringResource(
                                R.string.chat_approval_expires_min,
                                approval.expiresInSeconds / 60,
                            ),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = approval.title,
                style = DuaGenAITextStyles.chatReply.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            approval.details.forEach { detail ->
                Text(
                    text = detail,
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!approval.diff.isNullOrBlank()) {
                DuaTextButton(
                    onClick = { showDiff = !showDiff },
                    modifier =
                        Modifier
                            .minTouchTarget()
                            .heightIn(min = 48.dp)
                            .testTag("chat_approval_diff_toggle_${approval.id}"),
                ) {
                    Text(
                        text =
                            if (showDiff) {
                                stringResource(R.string.chat_approval_hide_diff)
                            } else {
                                stringResource(R.string.chat_approval_show_diff)
                            },
                        style = DuaGenAITextStyles.button,
                    )
                }
                if (showDiff) {
                    Surface(
                        shape = TeamilyShapes.xs,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("chat_approval_diff_${approval.id}"),
                    ) {
                        Column(modifier = Modifier.padding(spacing.sm)) {
                            Text(
                                text = approval.diff,
                                style = DuaGenAITextStyles.chatBody.merge(TeamilyMonoStyle),
                                color = MaterialTheme.colorScheme.onSurface,
                                softWrap = false,
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            )
                            if (approval.diffTruncated) {
                                Spacer(Modifier.height(spacing.xs))
                                Text(
                                    text = stringResource(R.string.chat_approval_diff_truncated),
                                    style = DuaGenAITextStyles.meta,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            if (!approval.resolutionText.isNullOrBlank()) {
                Text(
                    text = approval.resolutionText,
                    style = DuaGenAITextStyles.chatBody,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                if (!approval.errorMessage.isNullOrBlank()) {
                    DuaStatusMessage(
                        text = approval.errorMessage,
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.error,
                        liveRegionMode = LiveRegionMode.Assertive,
                    )
                }
                Row(
                    modifier = Modifier.padding(top = spacing.smd),
                    horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = {
                            haptics.reject()
                            onReject()
                        },
                        enabled = !approval.submitting,
                        modifier =
                            Modifier
                                .weight(1f)
                                .minTouchTarget()
                                .heightIn(min = 48.dp)
                                .testTag("chat_approval_reject_${approval.id}"),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_approval_reject),
                            style = DuaGenAITextStyles.pillLabel,
                        )
                    }
                    DuaButton(
                        onClick = {
                            haptics.confirm()
                            onApprove()
                        },
                        enabled = !approval.submitting,
                        modifier =
                            Modifier
                                .weight(1f)
                                .minTouchTarget()
                                .heightIn(min = 48.dp)
                                .testTag("chat_approval_approve_${approval.id}"),
                    ) {
                        Text(
                            text =
                                if (approval.submitting) {
                                    stringResource(R.string.chat_approval_submitting)
                                } else {
                                    stringResource(R.string.chat_approval_approve)
                                },
                            style = DuaGenAITextStyles.pillLabel,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Inline error notice for a failed chat send or an interrupted mid-stream reply: displays what
 * happened, the categorized failure cause with its shared glyph, and explicit user-initiated
 * recovery actions (Retry, Edit prompt, or Sign in / Reconnect).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatErrorBubble(
    message: String,
    chatTitle: String,
    onRetry: (() -> Unit)?,
    cause: FailureCause? = null,
    isInterruptedReply: Boolean = false,
    onEditPrompt: (() -> Unit)? = null,
    reconnectLabel: String? = null,
    onReconnect: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val reduceMotion = rememberReduceMotion()
    val isOnline = LocalIsOnline.current
    val resolvedCause =
        cause ?: classifyFailureMessage(message, retryable = onRetry != null)
    val effectiveCategory =
        if (!isOnline &&
            resolvedCause.category != FailureCategory.Auth &&
            resolvedCause.category != FailureCategory.SessionLimit
        ) {
            FailureCategory.Offline
        } else {
            resolvedCause.category
        }
    val headline =
        stringResource(
            if (isInterruptedReply) {
                R.string.chat_reply_interrupted_title
            } else {
                R.string.chat_send_failed_title
            },
        )
    val causeBody =
        when {
            effectiveCategory == FailureCategory.Offline && !isOnline -> {
                stringResource(R.string.failure_cause_offline)
            }

            message.isNotBlank() -> {
                message
            }

            else -> {
                stringResource(resolvedCause.messageRes)
            }
        }
    val errorCd = stringResource(R.string.chat_bubble_cd, chatTitle)
    Surface(
        shape = TeamilyShapes.lg,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier =
            Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = TeamilyMotion.tweenOrSnap(reduceMotion, 200))
                .testTag("chat_error_banner")
                .semantics {
                    contentDescription = errorCd
                    liveRegion = LiveRegionMode.Polite
                },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.s14, vertical = spacing.smd),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = failureGlyph(effectiveCategory),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = headline,
                    style = DuaGenAITextStyles.snippet.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Text(
                text = causeBody,
                style = DuaGenAITextStyles.snippet,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            val reconnectAction = onReconnect
            val reconnectText = reconnectLabel?.takeIf { it.isNotBlank() }
            if (onRetry != null || onEditPrompt != null || (reconnectAction != null && reconnectText != null)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    if (onRetry != null) {
                        DuaTextButton(
                            onClick = onRetry,
                            modifier =
                                Modifier
                                    .minTouchTarget()
                                    .heightIn(min = 48.dp)
                                    .testTag("chat_error_retry"),
                            contentColor = MaterialTheme.colorScheme.error,
                        ) {
                            Text(
                                text = stringResource(R.string.chat_retry),
                                style = DuaGenAITextStyles.button,
                            )
                        }
                    }
                    if (onEditPrompt != null) {
                        DuaTextButton(
                            onClick = onEditPrompt,
                            modifier =
                                Modifier
                                    .minTouchTarget()
                                    .heightIn(min = 48.dp)
                                    .testTag("chat_error_edit_prompt"),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.chat_edit_prompt),
                                style = DuaGenAITextStyles.button,
                            )
                        }
                    }
                    if (reconnectAction != null && reconnectText != null) {
                        DuaTextButton(
                            onClick = reconnectAction,
                            modifier =
                                Modifier
                                    .minTouchTarget()
                                    .heightIn(min = 48.dp)
                                    .testTag("chat_error_reconnect"),
                            contentColor = MaterialTheme.colorScheme.error,
                        ) {
                            Text(
                                text = reconnectText,
                                style = DuaGenAITextStyles.button,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * An agent message: plain text on the canvas with no card, as wide as the thread (owner decisions 29 and 30 Dec 2026).
 * With [showHeader] the writer's own face and name sit above it, once per run of its replies. The latest reply has its
 * actions under it; pressing and holding an older one opens the same menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AgentBubble(
    msg: SavedMessage,
    title: String,
    avatar: String? = null,
    verified: Boolean = false,
    isLatest: Boolean = false,
    showHeader: Boolean = true,
    searchHighlighted: Boolean = false,
    selected: Boolean = false,
    feedbackRating: String? = null,
    feedbackBusy: Boolean = false,
    onFeedback: ((String) -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    onRowClick: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val optionsLongClickLabel = stringResource(R.string.chat_message_options_long_click_label)
    val rowClickModifier =
        if (onRowClick != null || onMoreClick != null) {
            Modifier.combinedClickable(
                role = Role.Button,
                onLongClickLabel = if (onMoreClick != null) optionsLongClickLabel else null,
                onClick = { onRowClick?.invoke() },
                onLongClick = if (onMoreClick != null) ({ onMoreClick() }) else null,
            )
        } else {
            Modifier
        }
    Column(modifier = rowClickModifier) {
        if (showHeader) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AgentAvatar(
                    agentId = msg.agentId?.takeIf { it.isNotBlank() } ?: OFFICIAL_AGENT_ID,
                    avatar = avatar,
                    size = AGENT_AVATAR_SIZE,
                    contentDescription = null,
                )
                Text(
                    text = title,
                    style = DuaGenAITextStyles.pillLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (verified) VerifiedCheck()
            }
            Spacer(Modifier.height(spacing.xs))
        }
        // Dua AI's own reply, or its chosen agent's, keeps its thought summary, closed.
        if (msg.thinking.isNotBlank()) {
            ThoughtCard(thought = msg.thinking, isThinkingActive = false)
            Spacer(Modifier.height(spacing.sm))
        }
        PlainReply(msg = msg, isLatest = isLatest, marked = selected || searchHighlighted)
        // A pinned older reply keeps its pin.
        val hasActions =
            (onFeedback != null || onRegenerate != null || onMoreClick != null) && (isLatest || msg.pinned)
        if (hasActions && msg.text.isNotBlank()) {
            MessageFeedbackBar(
                modifier = Modifier.alignIconsWithText(),
                rating = feedbackRating,
                busy = feedbackBusy,
                pinned = msg.pinned,
                // An older reply keeps only More; its menu has the rest.
                onFeedback = if (isLatest && msg.text != AGENT_REPLY) onFeedback else null,
                onRegenerate = onRegenerate,
                onMoreClick = onMoreClick,
                onCopy = if (isLatest) onCopy else null,
                answeredBy = if (isLatest) msg.answeredBy else null,
            )
        }
        // The offline canned reply is not a real answer: say so.
        if (msg.text == AGENT_REPLY) {
            Spacer(Modifier.height(spacing.xs))
            DemoBadge()
        }
    }
}

/** A reply: its text on the canvas, inside an accent edge only while it is selected or found. */
@Composable
private fun PlainReply(
    msg: SavedMessage,
    isLatest: Boolean,
    marked: Boolean,
) {
    val spacing = LocalDuaGenAISpacing.current
    val text: @Composable () -> Unit = { ChatMarkdown(raw = msg.text) }
    Surface(
        // A rounded shape would clip the corners of text that has no padding.
        shape = if (marked) DuagenAIShapeTokens.chatBubble else RectangleShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = if (marked) BorderStroke(2.dp, teamilyPalette().accentText) else null,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("chat_plain_reply")
                .then(
                    if (isLatest) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
                ),
    ) {
        Box(Modifier.padding(if (marked) spacing.s12 else 0.dp)) {
            // Text selection would take the long press, and an older reply needs it for its menu, which has Copy.
            if (isLatest) SelectionContainer { text() } else text()
        }
    }
}

/** Moves the action row left, so its first 18dp glyph, not its 48dp target, lines up with the text above. */
private fun Modifier.alignIconsWithText(): Modifier =
    layout { measurable, constraints ->
        val shift = 14.dp.roundToPx()
        val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + shift))
        layout((placeable.width - shift).coerceAtLeast(0), placeable.height) { placeable.place(-shift, 0) }
    }

/**
 * The actions under a reply, as Dua-Duet `AssistantChatCard`'s row, but plain muted icons so the
 * reply stays the focus (owner decision 23 Dec 2026). The latest reply has Copy (a tick once
 * copied), Helpful, Not helpful, Regenerate and More; an older one only its pin ([ChatMoreAction]) while it is pinned.
 * Colour marks a choice only. Save to Space, Save to Memory and
 * Create task live inside the More sheet. [answeredBy] is the label at the right end of the row
 * (owner decision 27 Dec 2026): what wrote this reply, or nothing when the server did not say.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageFeedbackBar(
    rating: String?,
    busy: Boolean,
    modifier: Modifier = Modifier,
    pinned: Boolean = false,
    onFeedback: ((String) -> Unit)?,
    onRegenerate: (() -> Unit)?,
    onMoreClick: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
    answeredBy: AnsweredBy? = null,
) {
    val scheme = MaterialTheme.colorScheme
    var namesOpen by remember(answeredBy) { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    FlowRow(modifier) {
        if (onCopy != null) {
            ChatActionPill(
                icon = if (copied) DuaIcons.Check else DuaIcons.Copy,
                contentDescription =
                    stringResource(
                        if (copied) R.string.chat_copied_short else R.string.chat_action_copy,
                    ),
                tag = "chat_feedback_copy",
                tint = if (copied) teamilyPalette().accentText else scheme.onSurfaceVariant,
                onClick = {
                    onCopy()
                    copied = true
                },
            )
        }
        if (onFeedback != null) {
            ChatActionPill(
                icon = if (rating == "up") DuaIcons.ThumbsUpFilled else DuaIcons.ThumbsUp,
                contentDescription = stringResource(R.string.chat_feedback_up_cd),
                tag = "chat_feedback_up",
                enabled = !busy,
                tint = if (rating == "up") teamilyPalette().accentText else scheme.onSurfaceVariant,
                onClick = { onFeedback("up") },
            )
            ChatActionPill(
                icon = if (rating == "down") DuaIcons.ThumbsDownFilled else DuaIcons.ThumbsDown,
                contentDescription = stringResource(R.string.chat_feedback_down_cd),
                tag = "chat_feedback_down",
                enabled = !busy,
                tint = if (rating == "down") scheme.error else scheme.onSurfaceVariant,
                onClick = { onFeedback("down") },
            )
        }
        if (onRegenerate != null) {
            ChatActionPill(
                icon = DuaIcons.RefreshCw,
                contentDescription = stringResource(R.string.chat_feedback_regen_cd),
                tag = "chat_feedback_regenerate",
                enabled = !busy,
                onClick = onRegenerate,
            )
        }
        if (onMoreClick != null) ChatMoreAction(pinned = pinned, onClick = onMoreClick)
        if (answeredBy != null) {
            // Fills what is left of the row; on a narrow phone it takes the next line, still at the right.
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                AnsweredByLabel(answeredBy, namesOpen, onToggleNames = { namesOpen = !namesOpen })
            }
        }
    }
    if (namesOpen && answeredBy is AnsweredBy.SubAgents) SubAgentNames(answeredBy.names)
}

/** "Normal" in quiet grey, "Agent" and "2 sub-agents" in the accent; the last one opens the names on a tap. */
@Composable
private fun AnsweredByLabel(
    answeredBy: AnsweredBy,
    namesOpen: Boolean,
    onToggleNames: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val names = (answeredBy as? AnsweredBy.SubAgents)?.names
    val icon =
        when (answeredBy) {
            AnsweredBy.Normal -> DuaIcons.MessageSquare
            AnsweredBy.Agent -> DuaIcons.Sparkles
            is AnsweredBy.SubAgents -> DuaIcons.Users
        }
    val text =
        when (answeredBy) {
            AnsweredBy.Normal -> {
                stringResource(R.string.chat_answered_normal)
            }

            AnsweredBy.Agent -> {
                stringResource(R.string.chat_answered_agent)
            }

            is AnsweredBy.SubAgents -> {
                val count = answeredBy.names.size
                pluralStringResource(R.plurals.chat_answered_sub_agents, count, count)
            }
        }
    val tint =
        if (answeredBy == AnsweredBy.Normal) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            teamilyPalette().accentText
        }
    val toggleLabel =
        stringResource(
            if (namesOpen) R.string.chat_answered_hide_names else R.string.chat_answered_show_names,
        )
    Row(
        modifier =
            Modifier
                // The row never breaks its own text, so FlowRow moves it down whole when it does not fit.
                .width(IntrinsicSize.Max)
                .heightIn(min = LocalDuaGenAISizes.current.touchTarget)
                .then(
                    if (names == null) {
                        Modifier
                    } else {
                        Modifier.clickable(onClickLabel = toggleLabel, role = Role.Button, onClick = onToggleNames)
                    },
                ).semantics(mergeDescendants = true) {}
                .testTag("chat_answered_by"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(text = text, style = DuaGenAITextStyles.meta, color = tint, maxLines = 1, softWrap = false)
        if (names != null) {
            Icon(
                imageVector = if (namesOpen) DuaIcons.ChevronUp else DuaIcons.ChevronDown,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** The sub-agents that finished their part of this reply, one per line, under the action row. */
@Composable
private fun SubAgentNames(names: List<String>) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier = Modifier.fillMaxWidth().testTag("chat_answered_by_names"),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        HorizontalDivider(color = teamilyPalette().border)
        names.forEach { name ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Icon(
                    imageVector = DuaIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = name,
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A reply's More: the pin when it is pinned, as in [UserBubble]. */
@Composable
private fun ChatMoreAction(
    pinned: Boolean,
    onClick: () -> Unit,
) {
    ChatActionPill(
        icon = if (pinned) DuaIcons.Pin else DuaIcons.MoreVertical,
        contentDescription = stringResource(R.string.chat_message_more_cd),
        tag = "chat_message_more",
        tint = if (pinned) teamilyPalette().accentText else MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = onClick,
    )
}

/** One action under a reply: an 18dp icon with no circle in a 48dp target. */
@Composable
private fun ChatActionPill(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        modifier =
            Modifier
                .requiredSize(LocalDuaGenAISizes.current.touchTarget)
                .testTag(tag)
                .semantics { this.contentDescription = contentDescription },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
    }
}

/** Dua-Duet `UserChatBubble` keeps one line under this many characters as a capsule. */
internal const val USER_PILL_MAX_CHARS = 44

/**
 * A user message, as Dua-Duet `UserChatBubble`: the Clay soft fill on the right, a capsule
 * for one short line and a 22dp card for anything longer.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun UserBubble(
    msg: SavedMessage,
    isLatest: Boolean = false,
    searchHighlighted: Boolean = false,
    selected: Boolean = false,
    isPlayingAudio: Boolean = false,
    audioTranscript: String? = null,
    transcribingAudio: Boolean = false,
    onToggleAudio: (() -> Unit)? = null,
    onTranscribeAudio: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    onRowClick: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    failureCategory: FailureCategory? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val optionsLongClickLabel = stringResource(R.string.chat_message_options_long_click_label)
    val interactionModifier =
        if (onRowClick != null || onMoreClick != null) {
            Modifier.combinedClickable(
                role = Role.Button,
                onLongClickLabel = if (onMoreClick != null) optionsLongClickLabel else null,
                onClick = { onRowClick?.invoke() },
                onLongClick = if (onMoreClick != null) ({ onMoreClick() }) else null,
            )
        } else {
            Modifier
        }
    Row(
        modifier = Modifier.fillMaxWidth().then(interactionModifier),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.Bottom,
    ) {
        // A press and hold opens the menu, so only a pinned message shows its pin here.
        if (onMoreClick != null && msg.pinned) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.minTouchTarget().testTag("chat_user_message_more"),
            ) {
                Icon(
                    imageVector = DuaIcons.Pin,
                    contentDescription = stringResource(R.string.chat_message_more_cd),
                    tint = teamilyPalette().accentText,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        // Dua Warm 5 (`08-chat-active`): user-bubble fill, capsule for one short line, else 20dp card.
        val (attachments, text) = remember(msg.text) { splitSentAttachments(msg.text) }
        val shortPill =
            attachments.isEmpty() && text.length < USER_PILL_MAX_CHARS && '\n' !in text &&
                msg.audioPath == null
        // A photo sits close to the bubble's edge; the text under it keeps its own space.
        val readingMode = LocalReadingMode.current
        val contentPadding =
            if (attachments.isEmpty()) {
                PaddingValues(
                    horizontal = spacing.lg,
                    vertical =
                        when (readingMode) {
                            ReadingMode.Compact -> spacing.smd
                            ReadingMode.Balanced -> spacing.s12
                            ReadingMode.Calm -> spacing.lg
                        },
                )
            } else {
                PaddingValues(6.dp)
            }
        Column(horizontalAlignment = Alignment.End) {
            Surface(
                shape = if (shortPill) CircleShape else DuagenAIShapeTokens.chatBubble,
                color = teamilyPalette().userBubble,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                border =
                    when {
                        selected || searchHighlighted -> BorderStroke(2.dp, teamilyPalette().accentText)
                        onRetry != null -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
                        else -> null
                    },
                modifier =
                    Modifier
                        .widthIn(max = 320.dp)
                        .testTag(if (shortPill) "chat_user_pill" else "chat_user_card")
                        .then(
                            if (isLatest) {
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            } else {
                                Modifier
                            },
                        ),
            ) {
                Column(
                    modifier = Modifier.padding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    if (msg.audioPath != null && onToggleAudio != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            IconButton(
                                onClick = onToggleAudio,
                                modifier = Modifier.minTouchTarget().testTag("voice_note_play_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (isPlayingAudio) DuaIcons.Pause else DuaIcons.Play,
                                    contentDescription =
                                        stringResource(
                                            if (isPlayingAudio) R.string.voice_note_pause else R.string.voice_note_play,
                                        ),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            if (onTranscribeAudio != null && audioTranscript.isNullOrBlank()) {
                                DuaTextButton(
                                    onClick = onTranscribeAudio,
                                    enabled = !transcribingAudio,
                                    modifier = Modifier.minTouchTarget(),
                                ) {
                                    Text(
                                        text =
                                            stringResource(
                                                if (transcribingAudio) {
                                                    R.string.voice_note_transcribing
                                                } else {
                                                    R.string.voice_note_transcribe
                                                },
                                            ),
                                        style = DuaGenAITextStyles.meta,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                    SentAttachmentList(attachments, onRowClick, onMoreClick)
                    if (text.isNotBlank()) {
                        Text(
                            text = text,
                            style = readingModeMetrics(LocalReadingMode.current).userBody,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier =
                                if (attachments.isEmpty()) {
                                    Modifier
                                } else {
                                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                },
                        )
                    }
                    if (!audioTranscript.isNullOrBlank() && !msg.text.contains(audioTranscript)) {
                        Text(
                            text = audioTranscript,
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }
            if (onRetry != null) {
                DuaTextButton(
                    onClick = onRetry,
                    modifier =
                        Modifier
                            .minTouchTarget()
                            .testTag("chat_retry_failed")
                            // There is no error banner under it, so TalkBack hears of the failure here.
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    contentColor = MaterialTheme.colorScheme.error,
                ) {
                    val isOnline = LocalIsOnline.current
                    Icon(
                        imageVector =
                            failureGlyph(
                                if (!isOnline) FailureCategory.Offline else failureCategory ?: FailureCategory.Unknown,
                            ),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(spacing.xs))
                    Text(
                        text =
                            stringResource(
                                if (isOnline) {
                                    R.string.chat_not_sent_retry
                                } else {
                                    R.string.chat_not_sent_offline
                                },
                            ),
                        style = DuaGenAITextStyles.snippet.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@androidx.compose.runtime.Immutable
internal data class ChatMessageRowState(
    val index: Int,
    val isLatest: Boolean,
    val isStreamingLatest: Boolean,
    val isSearchMatch: Boolean,
    val selectionActive: Boolean,
    val isSelected: Boolean,
    val showHeader: Boolean,
    val senderTitle: String,
    val senderAvatar: String? = null,
    /** Dua wrote it, so its name carries the check. */
    val senderVerified: Boolean = false,
    val showRetry: Boolean,
    val failureCategory: FailureCategory? = null,
    val feedbackRating: String?,
    val feedbackBusy: Boolean,
    val isPlayingAudio: Boolean,
    val audioTranscript: String?,
    val transcribingAudio: Boolean,
)

@androidx.compose.runtime.Immutable
internal class ChatMessageRowActions(
    val onToggleSelected: (Int) -> Unit,
    val onOpenActions: (SavedMessage) -> Unit,
    val onRateFeedback: (SavedMessage, String) -> Unit,
    val onRegenerate: (SavedMessage) -> Unit,
    val onCopyMessage: (SavedMessage) -> Unit,
    val onToggleAudio: (String) -> Unit,
    val onTranscribeAudio: (String) -> Unit,
    val onRetry: () -> Unit,
)

/** Optional test-only observer invoked whenever [ThoughtCard] composes or recomposes. */
internal val LocalThoughtCardCompositionObserver =
    androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

/** Optional test-only observer invoked whenever [ThoughtCard]'s markdown body composes or recomposes. */
internal val LocalThoughtBodyCompositionObserver =
    androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

/** Optional test-only observer invoked whenever [SkillProgressChip] composes or recomposes. */
internal val LocalSkillProgressChipCompositionObserver =
    androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

/** Optional test-only observer invoked whenever [ChatMessageRow] composes or recomposes for a message `localId`. */
internal val LocalChatMessageRowObserver =
    androidx.compose.runtime.staticCompositionLocalOf<((String) -> Unit)?> { null }

@Composable
internal fun ChatMessageRow(
    msg: SavedMessage,
    state: ChatMessageRowState,
    actions: ChatMessageRowActions,
) {
    LocalChatMessageRowObserver.current?.invoke(msg.localId)
    when (msg.who) {
        SavedMessage.AGENT -> {
            val msgId = msg.serverId
            AgentBubble(
                msg = msg,
                title = state.senderTitle,
                avatar = state.senderAvatar,
                verified = state.senderVerified,
                isLatest = state.isLatest && !state.isStreamingLatest,
                showHeader = state.showHeader,
                searchHighlighted = state.isSearchMatch,
                selected = state.isSelected,
                feedbackRating = state.feedbackRating,
                feedbackBusy = state.feedbackBusy,
                onFeedback =
                    if (!msgId.isNullOrBlank()) {
                        { rating -> actions.onRateFeedback(msg, rating) }
                    } else {
                        null
                    },
                onRegenerate =
                    if (state.isLatest && !state.isStreamingLatest && msg.text != AGENT_REPLY) {
                        { actions.onRegenerate(msg) }
                    } else {
                        null
                    },
                onMoreClick = {
                    if (state.selectionActive) {
                        actions.onToggleSelected(state.index)
                    } else {
                        actions.onOpenActions(msg)
                    }
                },
                onRowClick =
                    if (state.selectionActive) {
                        { actions.onToggleSelected(state.index) }
                    } else {
                        null
                    },
                onCopy =
                    if (state.selectionActive) {
                        null
                    } else {
                        { actions.onCopyMessage(msg) }
                    },
            )
        }

        else -> {
            UserBubble(
                msg = msg,
                isLatest = state.isLatest,
                searchHighlighted = state.isSearchMatch,
                selected = state.isSelected,
                isPlayingAudio = state.isPlayingAudio,
                audioTranscript = state.audioTranscript,
                transcribingAudio = state.transcribingAudio,
                onToggleAudio =
                    msg.audioPath?.let { path ->
                        { actions.onToggleAudio(path) }
                    },
                onTranscribeAudio =
                    msg.audioPath?.let { path ->
                        { actions.onTranscribeAudio(path) }
                    },
                onMoreClick = {
                    if (state.selectionActive) {
                        actions.onToggleSelected(state.index)
                    } else {
                        actions.onOpenActions(msg)
                    }
                },
                onRowClick =
                    if (state.selectionActive) {
                        { actions.onToggleSelected(state.index) }
                    } else {
                        null
                    },
                onRetry = if (state.showRetry) actions.onRetry else null,
                failureCategory = if (state.showRetry) state.failureCategory else null,
            )
        }
    }
}

/**
 * Compact, accessible live status chip shown near the active streaming assistant reply
 * while the engine runs progressive skill discovery (`search_skills` / `load_skill`).
 */
@Composable
internal fun SkillProgressChip(
    state: SkillProgressState,
    modifier: Modifier = Modifier,
) {
    LocalSkillProgressChipCompositionObserver.current?.invoke()
    val spacing = LocalDuaGenAISpacing.current
    val reduceMotion = rememberReduceMotion()
    val pulseAlphaState =
        if (reduceMotion) {
            null
        } else {
            val transition = rememberInfiniteTransition(label = "skillProgressPulse")
            transition.animateFloat(
                initialValue = 0.72f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 900),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "skillProgressAlpha",
            )
        }
    val icon =
        when (state) {
            SkillProgressState.Searching -> DuaIcons.Sparkles
            SkillProgressState.Loading -> DuaIcons.Wrench
        }
    val label =
        when (state) {
            SkillProgressState.Searching -> stringResource(R.string.chat_skill_searching)
            SkillProgressState.Loading -> stringResource(R.string.chat_skill_loading)
        }
    Surface(
        shape = TeamilyShapes.capsule,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier =
            modifier
                .testTag("chat_skill_progress_chip")
                .semantics(mergeDescendants = true) {
                    contentDescription = label
                    liveRegion = LiveRegionMode.Polite
                },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.smd, vertical = spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(16.dp)
                        .graphicsLayer {
                            alpha = pulseAlphaState?.value ?: 1f
                        },
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}
