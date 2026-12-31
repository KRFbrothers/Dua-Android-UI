package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.A2uiSurfaceItem
import ai.duagenai.design.core.data.A2uiSurfaceModel
import ai.duagenai.design.core.data.A2uiSurfaceStore
import ai.duagenai.design.core.data.AgentSuggestion
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaSwitch
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.json.JSONObject

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun ChatTaskHistorySheet(
    tasks: List<DuaTask>,
    loading: Boolean,
    onDismiss: () -> Unit,
    onStartNewTask: (String) -> Unit,
    onOpenAllTasks: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    var draft by rememberSaveable { mutableStateOf("") }
    DuaSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.md)
                    .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.chat_task_history_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                DuaTextButton(
                    onClick = onOpenAllTasks,
                    modifier = Modifier.minTouchTarget().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.tasks_title), style = DuaGenAITextStyles.button)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaTextField(
                    value = draft,
                    onValueChange = { draft = it.take(500) },
                    label = { Text(stringResource(R.string.tasks_add_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                DuaButton(
                    onClick = {
                        val trimmed = draft.trim()
                        if (trimmed.isNotEmpty()) {
                            onStartNewTask(trimmed)
                            draft = ""
                        }
                    },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier.minTouchTarget().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.tasks_action_new_task), style = DuaGenAITextStyles.button)
                }
            }
            when {
                loading -> {
                    Box(Modifier.fillMaxWidth().padding(spacing.lg), contentAlignment = Alignment.Center) {
                        DuaLoadingIndicator(contentDescription = stringResource(R.string.chat_tasks_loading_cd))
                    }
                }

                tasks.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.chat_task_history_empty),
                        style = DuaGenAITextStyles.snippet,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = spacing.md),
                    )
                }

                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        tasks.take(6).forEach { task ->
                            Surface(
                                onClick = onOpenAllTasks,
                                shape = TeamilyShapes.md,
                                color = scheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Column(Modifier.padding(horizontal = spacing.md, vertical = spacing.sm)) {
                                    Text(
                                        text = task.title,
                                        style = DuaGenAITextStyles.chatBody.copy(fontWeight = FontWeight.Medium),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = taskStatusLabel(task.state),
                                        style = DuaGenAITextStyles.meta,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun taskStatusLabel(state: DuaTaskState): String =
    stringResource(
        when (state) {
            DuaTaskState.Queued -> R.string.tasks_status_queued
            DuaTaskState.Running -> R.string.tasks_status_running
            DuaTaskState.Completed -> R.string.tasks_status_done
            DuaTaskState.Failed -> R.string.tasks_status_failed
            DuaTaskState.Stopped -> R.string.tasks_status_stopped
            DuaTaskState.TimedOut -> R.string.tasks_status_timed_out
        },
    )

/**
 * Dua AI's suggested agent under its reply (#3, Teamily-style "bring an agent
 * in"). A tap only fills the composer with that agent's @mention and the last
 * question; the user still presses Send, so nothing runs without them.
 */
@Composable
internal fun AgentSuggestionCard(
    suggestion: AgentSuggestion,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.chat_agent_suggestion_ask, suggestion.agentName)
    Surface(
        onClick = onClick,
        shape = TeamilyShapes.card,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier =
            modifier
                .widthIn(max = 320.dp)
                .heightIn(min = 48.dp)
                .semantics { contentDescription = label },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = DuaIcons.UserPlus,
                contentDescription = null,
                tint = teamilyPalette().accentText,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (suggestion.reason.isNotBlank()) {
                    Text(
                        text = suggestion.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * What Dua AI saved to Space in this turn (`space_artifact_saved` /
 * `space_memory_saved`), as canvas cards under its reply (Duet touch guide 7,
 * the artifact link): an icon tile, the title and "Saved to Canvases" or
 * "Saved to Memory". A tap opens it, [onOpen] decides where.
 */
@Composable
internal fun SpaceSavedCards(
    saves: List<SpaceSavedEvent>,
    onOpen: ((SpaceSavedEvent) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier =
            modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .testTag("chat_space_saved"),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        saves.forEach { saved -> SpaceSavedCard(saved = saved, onOpen = onOpen) }
    }
}

/**
 * The chat's context header (Duet touch guide 5): "Document: Trip plan · Needs input"
 * under the top bar, for the last canvas Dua AI saved here. A tap opens that canvas.
 */
@Composable
internal fun ChatContextHeader(
    canvas: SpaceSavedEvent,
    status: ChatContextStatus,
    onOpen: ((SpaceSavedEvent) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val kind =
        stringResource(
            when (canvas.kind) {
                "code" -> R.string.chat_context_kind_code
                "website", "html" -> R.string.chat_context_kind_website
                "slides" -> R.string.chat_context_kind_slides
                "document" -> R.string.chat_context_kind_document
                else -> R.string.chat_space_card_artifact
            },
        )
    val title = canvas.title.ifBlank { stringResource(R.string.chat_space_card_artifact) }
    val statusLabel =
        stringResource(
            when (status) {
                ChatContextStatus.Working -> R.string.chat_context_status_working
                ChatContextStatus.NeedsInput -> R.string.chat_context_status_needs_input
                ChatContextStatus.Ready -> R.string.chat_context_status_ready
            },
        )
    val line = stringResource(R.string.chat_context_header, kind, title, statusLabel)
    val openCd = stringResource(R.string.chat_space_card_open_cd, line)
    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, palette.border),
        modifier =
            modifier
                .padding(horizontal = spacing.homeGutter, vertical = spacing.xs)
                .fillMaxWidth()
                .minTouchTarget()
                .clip(CircleShape)
                .then(if (onOpen != null) Modifier.clickable(role = Role.Button) { onOpen(canvas) } else Modifier)
                .semantics(mergeDescendants = true) { contentDescription = openCd }
                .testTag("chat_context_header"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(spacing.sm)
                        .clip(CircleShape)
                        .background(if (status == ChatContextStatus.NeedsInput) palette.warning else scheme.primary),
            )
            Text(
                text = line,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = DuaIcons.ExternalLink,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SpaceSavedCard(
    saved: SpaceSavedEvent,
    onOpen: ((SpaceSavedEvent) -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val artifact = saved.target == SpaceSavedEvent.Target.Artifact
    val title =
        saved.title.ifBlank {
            stringResource(if (artifact) R.string.chat_space_card_artifact else R.string.chat_space_card_memory)
        }
    val subtitle =
        stringResource(
            if (artifact) R.string.chat_space_saved_artifact else R.string.chat_space_saved_memory,
        )
    val openCd = stringResource(R.string.chat_space_card_open_cd, title)
    val icon =
        when {
            !artifact -> DuaIcons.Brain
            saved.kind == "code" -> DuaIcons.Code2
            saved.kind == "website" || saved.kind == "html" -> DuaIcons.Globe
            saved.kind == "slides" -> DuaIcons.Presentation
            else -> DuaIcons.FileText
        }
    Surface(
        onClick = { onOpen?.invoke(saved) },
        enabled = onOpen != null,
        shape = TeamilyShapes.card,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("chat_space_card_${saved.id}")
                .semantics(mergeDescendants = true) { contentDescription = openCd },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(TeamilyShapes.card)
                        .background(palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = DuaGenAITextStyles.rowTitle,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (onOpen != null) {
                Icon(
                    DuaIcons.ExternalLink,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * Dua AI's quick replies under its answer (Duet touch guide 8-9, engine
 * `reply_suggestions`): one capsule chip per reply, each at least 48dp tall.
 * A tap sends that text as the user's next message.
 */
@Composable
internal fun QuickReplyChips(
    replies: List<String>,
    onReply: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    FlowRow(
        modifier =
            modifier
                .widthIn(max = 320.dp)
                .testTag("chat_quick_replies"),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        replies.forEach { reply ->
            DuaChip(label = reply, onClick = { onReply(reply) }, role = Role.Button)
        }
    }
}

/**
 * A task plan in the Dua AI chat. Ready shows the steps plus Start and Cancel.
 * Start and Cancel stay at least 48dp. At most [ai.duagenai.design.feature.chat.ui.PLAN_CARD_STEP_LIMIT] steps.
 */
@Composable
internal fun PlanCard(
    card: PlanCardUi,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val planCd = stringResource(R.string.plan_card_cd)
    val steps = visiblePlanSteps(card.steps)
    val statusRes =
        when (card.phase) {
            PlanCardPhase.Planning -> R.string.plan_card_planning
            PlanCardPhase.Ready -> if (steps.isEmpty()) R.string.plan_card_no_steps else null
            PlanCardPhase.Running -> R.string.plan_card_running
            PlanCardPhase.Done -> R.string.tasks_status_done
            PlanCardPhase.Failed -> R.string.tasks_status_failed
            PlanCardPhase.Cancelled -> R.string.plan_card_cancelled
        }
    Surface(
        shape = TeamilyShapes.card,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier =
            modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .testTag("plan_card")
                .semantics { contentDescription = planCd },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = card.title,
                style = DuaGenAITextStyles.rowTitle,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (card.phase == PlanCardPhase.Planning) {
                DuaLoadingIndicator(
                    contentDescription = stringResource(R.string.plan_card_planning_cd),
                    modifier = Modifier.size(24.dp).testTag("plan_card_planning"),
                    color = scheme.primary,
                    strokeWidth = 2.dp,
                )
            }
            if (statusRes != null) {
                DuaStatusMessage(
                    text = stringResource(statusRes),
                    style = DuaGenAITextStyles.snippet,
                    color = scheme.onSurfaceVariant,
                    liveRegionMode = LiveRegionMode.Polite,
                    modifier = Modifier.testTag("plan_card_status"),
                )
            }
            steps.forEachIndexed { index, step ->
                Text(
                    text = stringResource(R.string.plan_card_step, index + 1, step),
                    style = DuaGenAITextStyles.chatBody,
                    color = scheme.onSurface,
                )
            }
            if (card.phase == PlanCardPhase.Ready && card.taskId != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = onCancel,
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .heightIn(min = 48.dp)
                                .testTag("plan_card_cancel"),
                    ) {
                        Text(text = stringResource(R.string.tasks_action_cancel), style = DuaGenAITextStyles.button)
                    }
                    DuaButton(
                        onClick = onStart,
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .heightIn(min = 48.dp)
                                .testTag("plan_card_start"),
                    ) {
                        Text(text = stringResource(R.string.tasks_action_start), style = DuaGenAITextStyles.button)
                    }
                }
            }
        }
    }
}

/**
 * "Save to Memory?" (#4): a fact Dua AI's `remember` tool proposed. Nothing is
 * saved until Save; Not now drops it.
 */
@Composable
internal fun MemoryFactCard(
    fact: String,
    saving: Boolean,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Surface(
        shape = TeamilyShapes.card,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier =
            modifier
                .widthIn(max = 320.dp)
                .testTag("chat_memory_fact"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.chat_memory_save_title),
                style = DuaGenAITextStyles.meta,
                color = teamilyPalette().accentText,
            )
            Text(
                text = fact,
                style = DuaGenAITextStyles.chatBody,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = onDismiss,
                    enabled = !saving,
                    modifier =
                        Modifier
                            .minTouchTarget()
                            .heightIn(min = 48.dp),
                ) {
                    Text(text = stringResource(R.string.chat_memory_not_now), style = DuaGenAITextStyles.button)
                }
                DuaButton(
                    onClick = onSave,
                    enabled = !saving,
                    modifier =
                        Modifier
                            .minTouchTarget()
                            .heightIn(min = 48.dp),
                ) {
                    Text(text = stringResource(R.string.chat_memory_save), style = DuaGenAITextStyles.button)
                }
            }
        }
    }
}

internal fun LazyListScope.chatTrailingItems(
    uiState: ChatUiState,
    chatTitle: String,
    draftState: TextFieldState,
    retryOnBubble: Boolean,
    showErrorBanner: Boolean,
    onApproveAction: (String) -> Unit,
    onRejectAction: (String) -> Unit,
    onSaveMemoryFact: (String) -> Unit,
    onDismissMemoryFact: (String) -> Unit,
    onStartPlan: (String) -> Unit,
    onCancelPlan: (String) -> Unit,
    onOpenSpaceSave: ((SpaceSavedEvent) -> Unit)?,
    onQuickReply: (String) -> Unit,
    onRetry: () -> Unit,
) {
    items(uiState.pendingApprovals, key = { it.id }) { approval ->
        AgentApprovalCard(
            approval = approval,
            onApprove = { onApproveAction(approval.id) },
            onReject = { onRejectAction(approval.id) },
        )
    }
    items(uiState.pendingMemoryFacts, key = { "memory_$it" }) { fact ->
        MemoryFactCard(
            fact = fact,
            saving = fact in uiState.savingMemoryFacts,
            onSave = { onSaveMemoryFact(fact) },
            onDismiss = { onDismissMemoryFact(fact) },
        )
    }
    items(uiState.planCards, key = { it.key }) { card ->
        PlanCard(
            card = card,
            onStart = { card.taskId?.let(onStartPlan) },
            onCancel = { card.taskId?.let(onCancelPlan) },
        )
    }
    a2uiSurfaceItems(chatId = uiState.chatId, onQuickReply = onQuickReply)
    if (uiState.spaceSaves.isNotEmpty()) {
        item(key = "space_saves") {
            SpaceSavedCards(saves = uiState.spaceSaves, onOpen = onOpenSpaceSave)
        }
    }
    if (uiState.replySuggestions.isNotEmpty() && !uiState.isStreaming) {
        item(key = "quick_replies") {
            QuickReplyChips(replies = uiState.replySuggestions, onReply = onQuickReply)
        }
    }
    val suggestion = uiState.agentSuggestion
    if (suggestion != null && !uiState.isStreaming) {
        item(key = "agent_suggestion") {
            AgentSuggestionCard(
                suggestion = suggestion,
                onClick = {
                    val question =
                        uiState.messages
                            .lastOrNull { it.who == SavedMessage.USER }
                            ?.text
                            .orEmpty()
                    draftState.edit { replace(0, length, agentMentionDraft(suggestion, question)) }
                },
            )
        }
    }
    if (showErrorBanner) {
        item(key = "chat_error") {
            ChatErrorBubble(
                message = uiState.errorMessage.orEmpty(),
                chatTitle = chatTitle,
                onRetry = if (!uiState.failedPrompt.isNullOrEmpty() && !retryOnBubble) onRetry else null,
            )
        }
    }
    if (uiState.isStreaming) {
        item(key = "typing_bubble") {
            TypingBubble(uiState.progressStatus, uiState.liveCardText, uiState.skillProgress)
        }
    }
}

@Composable
internal fun ChatThreadSheetsHost(
    uiState: ChatUiState,
    taskHistoryOpen: Boolean,
    onDismissTaskHistory: () -> Unit,
    actionMessage: SavedMessage?,
    onDismissActionMessage: () -> Unit,
    pinnedSheetOpen: Boolean,
    onDismissPinnedSheet: () -> Unit,
    forwardMessagesPending: List<SavedMessage>?,
    onDismissForwardMessages: () -> Unit,
    attachMemoryOpen: Boolean,
    onDismissAttachMemory: () -> Unit,
    onStartNewTask: (String) -> Unit,
    onOpenTasks: (() -> Unit)?,
    onCopyMessages: (List<SavedMessage>) -> Unit,
    onTogglePinMessage: (SavedMessage, String) -> Unit,
    onRateFeedback: (SavedMessage, String) -> Unit,
    onSaveMessagesToSpace: (List<SavedMessage>, String, String) -> Unit,
    onSaveMessageToMemory: (String) -> Unit,
    onOpenForwardPicker: (List<SavedMessage>) -> Unit,
    onSelectMessageIndex: (Int) -> Unit,
    onDeleteMessage: (SavedMessage, String) -> Unit,
    onJumpToMessageIndex: (Int) -> Unit,
    onForwardMessages: (String, List<SavedMessage>, String, String, Boolean) -> Unit,
    onAttachMemory: (MemoryItem) -> Unit,
    onDetachMemory: (String) -> Unit,
) {
    val savedToSpaceMsg = stringResource(R.string.chat_saved_to_space)
    val saveSpaceFailedMsg = stringResource(R.string.chat_save_space_failed)
    val pinFailedMsg = stringResource(R.string.chat_pin_failed)
    val deleteFailedMsg = stringResource(R.string.chat_delete_msg_failed)
    val forwardSentMsg = stringResource(R.string.chat_forward_sent)
    val forwardFailedMsg = stringResource(R.string.chat_forward_failed)
    val messages = uiState.messages
    var pendingDeleteMessage by remember { mutableStateOf<SavedMessage?>(null) }

    if (taskHistoryOpen) {
        ChatTaskHistorySheet(
            tasks = uiState.taskHistory,
            loading = uiState.taskHistoryLoading,
            onDismiss = onDismissTaskHistory,
            onStartNewTask = { prompt ->
                onStartNewTask(prompt)
                onDismissTaskHistory()
            },
            onOpenAllTasks = {
                onDismissTaskHistory()
                onOpenTasks?.invoke()
            },
        )
    }

    if (actionMessage != null) {
        val targetIndex = messages.indexOf(actionMessage)
        // The sheet holds the reply as it was when More was tapped. While that reply is still being
        // written it cannot be saved or made a task; once it is done, its whole text is used.
        val isReply =
            actionMessage.who == SavedMessage.AGENT && actionMessage.text.isNotBlank() &&
                actionMessage.text != AGENT_REPLY
        val current = currentActionMessage(uiState, actionMessage)
        val stillWriting = isActionMessageStillWriting(uiState, current)
        val replyText = current?.text ?: actionMessage.text
        MessageActionsSheet(
            msg = actionMessage,
            isPinned =
                actionMessage.pinned ||
                    (
                        !actionMessage.serverId.isNullOrBlank() &&
                            uiState.pinnedMessages.any { it.serverId == actionMessage.serverId }
                    ),
            pinBusy = !actionMessage.serverId.isNullOrBlank() && actionMessage.serverId in uiState.pinBusyIds,
            onDismiss = onDismissActionMessage,
            onCopy = {
                onCopyMessages(listOf(actionMessage))
                onDismissActionMessage()
            },
            onTogglePin =
                if (!actionMessage.serverId.isNullOrBlank()) {
                    {
                        onTogglePinMessage(actionMessage, pinFailedMsg)
                        onDismissActionMessage()
                    }
                } else {
                    null
                },
            rating = actionMessage.serverId?.let { uiState.feedbackRatings[it] },
            feedbackBusy = !actionMessage.serverId.isNullOrBlank() && actionMessage.serverId in uiState.feedbackBusyIds,
            onFeedback =
                if (
                    actionMessage.who == SavedMessage.AGENT && !actionMessage.serverId.isNullOrBlank() &&
                    actionMessage.text != AGENT_REPLY
                ) {
                    { rating ->
                        onRateFeedback(actionMessage, rating)
                        onDismissActionMessage()
                    }
                } else {
                    null
                },
            onSaveToSpace = {
                onSaveMessagesToSpace(listOf(actionMessage), savedToSpaceMsg, saveSpaceFailedMsg)
                onDismissActionMessage()
            },
            onSaveToMemory =
                if (isReply && !stillWriting) {
                    {
                        onDismissActionMessage()
                        onSaveMessageToMemory(replyText)
                    }
                } else {
                    null
                },
            onCreateTask =
                if (uiState.isOfficialAgent && isReply && !stillWriting) {
                    {
                        onDismissActionMessage()
                        onStartNewTask(replyText)
                    }
                } else {
                    null
                },
            onForward = {
                onDismissActionMessage()
                onOpenForwardPicker(listOf(actionMessage))
            },
            onSelect =
                if (targetIndex >= 0) {
                    {
                        onSelectMessageIndex(targetIndex)
                        onDismissActionMessage()
                    }
                } else {
                    null
                },
            onDelete = {
                pendingDeleteMessage = actionMessage
                onDismissActionMessage()
            },
        )
    }

    if (pinnedSheetOpen) {
        PinnedMessagesSheet(
            pinned = uiState.pinnedMessages,
            onDismiss = onDismissPinnedSheet,
            onJump = { pinMsg ->
                onDismissPinnedSheet()
                val idx = messages.indexOfFirst { it.serverId == pinMsg.serverId }
                if (idx in messages.indices) onJumpToMessageIndex(idx)
            },
            onUnpin = { pinMsg -> onTogglePinMessage(pinMsg, pinFailedMsg) },
        )
    }

    if (forwardMessagesPending != null) {
        ForwardTargetsSheet(
            targets = uiState.forwardTargets,
            canChooseMode = forwardMessagesPending.size > 1,
            onDismiss = onDismissForwardMessages,
            onPick = { target, combine ->
                onDismissForwardMessages()
                onForwardMessages(target.id, forwardMessagesPending, forwardSentMsg, forwardFailedMsg, !combine)
            },
        )
    }

    if (attachMemoryOpen) {
        MemoryPickerSheet(
            memories = uiState.availableMemories,
            attachedIds = uiState.attachedMemories.map { it.id }.toSet(),
            onToggleMemory = { memory, attached ->
                if (attached) onDetachMemory(memory.id) else onAttachMemory(memory)
            },
            onDismiss = onDismissAttachMemory,
        )
    }

    pendingDeleteMessage?.let { msg ->
        val preview =
            msg.text.trim().replace(Regex("\\s+"), " ").let { normalized ->
                if (normalized.length > 80) normalized.take(80).trimEnd() + "\u2026" else normalized
            }
        val bodyText =
            if (preview.isEmpty()) {
                stringResource(R.string.chat_delete_msg_body_empty)
            } else {
                stringResource(R.string.chat_delete_msg_body, preview)
            }
        DuaAlertDialog(
            onDismissRequest = { pendingDeleteMessage = null },
            title = { Text(stringResource(R.string.chat_delete_msg_title)) },
            text = { Text(bodyText) },
            confirmButton = {
                DuaButton(
                    variant = DuaButtonVariant.Destructive,
                    onClick = {
                        pendingDeleteMessage = null
                        onDeleteMessage(msg, deleteFailedMsg)
                    },
                    modifier = Modifier.testTag("chat_delete_msg_confirm"),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = { pendingDeleteMessage = null },
                    modifier = Modifier.testTag("chat_delete_msg_cancel"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

private fun currentActionMessage(
    uiState: ChatUiState,
    target: SavedMessage,
): SavedMessage? =
    uiState.streamingMessage?.takeIf { it.localId == target.localId }
        ?: uiState.messages.firstOrNull { it.localId == target.localId }

private fun isActionMessageStillWriting(
    uiState: ChatUiState,
    current: SavedMessage?,
): Boolean {
    if (!uiState.isStreaming) return false
    if (current == null) return true
    val streaming = uiState.streamingMessage
    return if (streaming != null) {
        current === streaming
    } else {
        current === uiState.messages.lastOrNull()
    }
}

/** This chat's A2UI surfaces, under its reply. An action goes out as a structured message through [onQuickReply]. */
private fun LazyListScope.a2uiSurfaceItems(
    chatId: String,
    onQuickReply: (String) -> Unit,
) {
    item(key = "a2ui_surfaces") {
        val all by A2uiSurfaceStore.all.collectAsStateWithLifecycle()
        val surfaces = all[chatId].orEmpty()
        if (surfaces.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(LocalDuaGenAISpacing.current.sm)) {
                surfaces.forEach { surface ->
                    A2uiSurfaceCard(
                        surface = surface,
                        onAction = { event -> onQuickReply(a2uiActionMessage(event)) },
                    )
                }
            }
        }
    }
}

/**
 * An A2UI v0.9 pilot action card: a glass card with toggle and checklist rows and action buttons.
 * Taps on rows change only this card's in-memory state. An action button reports [A2uiActionEvent]
 * with the rows' current state.
 */
@Composable
internal fun A2uiSurfaceCard(
    surface: A2uiSurfaceModel,
    onAction: (A2uiActionEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val checked =
        remember(surface) {
            mutableStateMapOf<String, Boolean>().apply {
                surface.items.forEach { item ->
                    when (item) {
                        is A2uiSurfaceItem.Toggle -> put(item.id, item.checked)
                        is A2uiSurfaceItem.ChecklistItem -> put(item.id, item.checked)
                        is A2uiSurfaceItem.ActionButton -> Unit
                    }
                }
            }
        }
    Surface(
        shape = TeamilyShapes.card,
        color = palette.bgGlassSafe,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier =
            modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .testTag("a2ui_surface_" + surface.surfaceId),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = surface.title,
                style = DuaGenAITextStyles.rowTitle,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            surface.subtitle?.let { subtitle ->
                Text(text = subtitle, style = DuaGenAITextStyles.snippet, color = scheme.onSurfaceVariant)
            }
            surface.items.forEach { item ->
                when (item) {
                    is A2uiSurfaceItem.Toggle -> {
                        A2uiCheckRow(
                            label = item.label,
                            subtitle = item.subtitle,
                            checked = checked[item.id] == true,
                            role = Role.Switch,
                            onToggle = { checked[item.id] = !(checked[item.id] == true) },
                            tag = "a2ui_toggle_" + item.id,
                        )
                    }

                    is A2uiSurfaceItem.ChecklistItem -> {
                        A2uiCheckRow(
                            label = item.label,
                            subtitle = null,
                            checked = checked[item.id] == true,
                            role = Role.Checkbox,
                            onToggle = { checked[item.id] = !(checked[item.id] == true) },
                            tag = "a2ui_check_" + item.id,
                        )
                    }

                    is A2uiSurfaceItem.ActionButton -> {
                        DuaButton(
                            onClick = {
                                onAction(
                                    A2uiActionEvent(
                                        surfaceId = surface.surfaceId,
                                        actionName = item.actionName,
                                        payload = item.payload,
                                        state = checked.toMap(),
                                    ),
                                )
                            },
                            modifier =
                                Modifier
                                    .minTouchTarget()
                                    .heightIn(min = 48.dp)
                                    .testTag("a2ui_action_" + item.id),
                        ) {
                            Text(text = item.label, style = DuaGenAITextStyles.button)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun A2uiCheckRow(
    label: String,
    subtitle: String?,
    checked: Boolean,
    role: Role,
    onToggle: () -> Unit,
    tag: String,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(TeamilyShapes.md)
                .toggleable(value = checked, role = role, onValueChange = { onToggle() })
                .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        if (role == Role.Checkbox) {
            Icon(
                imageVector = if (checked) DuaIcons.CheckSquare else DuaIcons.Square,
                contentDescription = null,
                tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = DuaGenAITextStyles.chatBody, color = scheme.onSurface)
            if (subtitle != null) {
                Text(text = subtitle, style = DuaGenAITextStyles.snippet, color = scheme.onSurfaceVariant)
            }
        }
        if (role == Role.Switch) {
            // The whole row is the toggle; the switch only shows its state.
            DuaSwitch(checked = checked, onCheckedChange = null)
        }
    }
}

/** An action button tap: the surface, the action, its payload, and the rows' current checked state by id. */
internal data class A2uiActionEvent(
    val surfaceId: String,
    val actionName: String,
    val payload: String?,
    val state: Map<String, Boolean>,
)

/**
 * The action as one structured chat message, sent through the chat's normal send path.
 * The backend does not read it yet; it arrives as the user's message text.
 */
internal fun a2uiActionMessage(event: A2uiActionEvent): String {
    val state = JSONObject()
    event.state.toSortedMap().forEach { (id, value) -> state.put(id, value) }
    return JSONObject()
        .put("type", "a2ui_action")
        .put("surfaceId", event.surfaceId)
        .put("actionName", event.actionName)
        .put("payload", event.payload ?: JSONObject.NULL)
        .put("state", state)
        .toString()
}
