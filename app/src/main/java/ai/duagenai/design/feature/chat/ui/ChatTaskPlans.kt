package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.DuaTaskRunner
import ai.duagenai.design.core.data.DuaTasksClient
import ai.duagenai.design.core.data.createTaskWithoutStarting
import ai.duagenai.design.core.data.safeChatErrorMessage
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.FailureCause
import ai.duagenai.design.core.ui.classifyFailure
import ai.duagenai.design.core.ui.failureGlyph
import ai.duagenai.design.core.ui.formatFailureSnackbar
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDuaHaptics
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.ArrayList

/** Dua-Backend's limit for a task's prompt (`tasks.mjs`). */
internal const val TASK_PROMPT_MAX = 4000
internal const val PLAN_CARD_RESTORE_CONCURRENCY = 4
internal const val KEY_PLAN_IDS = "chat_plan_task_ids"

/** Which plan operation failed so an inline recovery button can re-run the right request. */
internal enum class PlanFailureOperation { Create, Start, Cancel }

/** Structured inline failure state for a plan card, preserved until the user retries or dismisses. */
internal data class PlanFailureState(
    val key: String,
    val taskId: String?,
    val prompt: String,
    val operation: PlanFailureOperation,
    val cause: FailureCause,
)

/**
 * Classifies [error] using the shared [classifyFailure] mapper and scrubs any detail through
 * [safeChatErrorMessage] so raw exception messages, stack traces, or tokens never reach UI copy.
 */
internal fun sanitizePlanFailureCause(error: Throwable): FailureCause {
    val classified = classifyFailure(error)
    return classified.copy(detail = safeChatErrorMessage(classified.detail))
}

/**
 * Owns Dua AI task history loading, plan creation without auto-start, starting/cancelling waiting
 * plans, and restoring plan cards when a chat reopens.
 *
 * Extracted from [ChatViewModel] without changing behavior or concurrency guards.
 */
internal class ChatTaskPlans(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val chatId: String,
    private val isOfficialAgent: Boolean,
    private val tasksDataSource: DuaTasksClient,
    private val transcriptStore: ChatTranscriptStore,
    private val saved: SavedValues,
    private val strings: ChatStrings,
    private val sessionToken: () -> String?,
    private val currentPlanCards: () -> List<PlanCardUi>,
    private val updateState: ((ChatUiState) -> ChatUiState) -> Unit,
    private val showSnackbar: (String) -> Unit,
    /** Runs a started task's steps; without it (tests, previews) a task is only marked as started. */
    private val taskRunner: DuaTaskRunner? = null,
) {
    init {
        taskRunner?.let { runner -> scope.launch { runner.updates.collect(::applyTaskToCards) } }
    }

    /** Tasks with a Start or Cancel call in flight, so a second tap does nothing. */
    private val startingTaskIds = HashSet<String>()
    private val cancellingTaskIds = HashSet<String>()
    private val planPrompts = HashMap<String, Pair<String, String?>>()

    private val _taskHistoryError = MutableStateFlow<FailureCause?>(null)

    /** Categorized failure cause for [loadTaskHistory], or null when loaded or idle. */
    val taskHistoryError: StateFlow<FailureCause?> = _taskHistoryError.asStateFlow()

    private val _planFailures = MutableStateFlow<Map<String, PlanFailureState>>(emptyMap())

    /** Inline failure causes keyed by [PlanCardUi.key] so failed plans stay visible with recovery actions. */
    val planFailures: StateFlow<Map<String, PlanFailureState>> = _planFailures.asStateFlow()

    /** Loads the owner's recent Dua AI tasks for the header Task History drawer (`GET /api/tasks`). */
    fun loadTaskHistory() {
        if (sessionToken() == null) return
        _taskHistoryError.value = null
        updateState { it.copy(taskHistoryLoading = true) }
        scope.launch {
            try {
                val tasks = withContext(ioDispatcher) { tasksDataSource.fetchAll() }
                _taskHistoryError.value = null
                updateState { it.copy(taskHistory = tasks, taskHistoryLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _taskHistoryError.value = sanitizePlanFailureCause(e)
                updateState { it.copy(taskHistoryLoading = false) }
            }
        }
    }

    /**
     * Plans a Dua AI task (`POST /api/tasks`) and shows a plan card. Does not start it.
     * The owner starts it with [startTask] or leaves it with [cancelPlan]. [channelId] ties it to the channel.
     */
    fun createTaskPlan(
        prompt: String,
        channelId: String? = null,
    ) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || !isOfficialAgent) return
        val refused =
            when {
                sessionToken() == null -> strings.signInRequired
                trimmed.length > TASK_PROMPT_MAX -> strings.taskTooLong
                currentPlanCards().any { it.phase == PlanCardPhase.Planning } -> strings.taskPlanBusy
                else -> null
            }
        if (refused != null) {
            if (refused.isNotEmpty()) showSnackbar(refused)
            return
        }
        val key =
            java.util.UUID
                .randomUUID()
                .toString()
        planPrompts[key] = trimmed to channelId
        _planFailures.value -= key
        updateState { state ->
            state.copy(
                planCards =
                    state.planCards +
                        PlanCardUi(
                            key = key,
                            taskId = null,
                            title = chatPreviewText(trimmed).ifBlank { trimmed },
                            steps = emptyList(),
                            phase = PlanCardPhase.Planning,
                        ),
            )
        }
        scope.launch {
            try {
                val created =
                    withContext(ioDispatcher) { createTaskWithoutStarting(tasksDataSource, trimmed, channelId) }
                rememberPlanId(created.id)
                _planFailures.value -= key
                updateState { state ->
                    state.copy(
                        planCards =
                            state.planCards.map { card ->
                                if (card.key == key) planCardFromTask(created, key = key) else card
                            },
                        taskHistory = listOf(created) + state.taskHistory.filterNot { it.id == created.id },
                    )
                }
                if (strings.taskCreated.isNotEmpty()) showSnackbar(strings.taskCreated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val cause = sanitizePlanFailureCause(e)
                _planFailures.value += (
                    key to
                        PlanFailureState(
                            key = key,
                            taskId = null,
                            prompt = trimmed,
                            operation = PlanFailureOperation.Create,
                            cause = cause,
                        )
                )
                updateState { state ->
                    state.copy(
                        planCards =
                            state.planCards.map { card ->
                                if (card.key == key) card.copy(phase = PlanCardPhase.Failed, busy = false) else card
                            },
                    )
                }
            }
        }
    }

    /**
     * Explicit user-initiated retry for a failed plan card. Never runs automatically.
     */
    fun retryFailedPlan(key: String) {
        val failure = _planFailures.value[key] ?: return
        _planFailures.value -= key
        when (failure.operation) {
            PlanFailureOperation.Create -> {
                val savedPrompt = planPrompts.remove(key)
                updateState { state -> state.copy(planCards = state.planCards.filterNot { it.key == key }) }
                createTaskPlan(savedPrompt?.first ?: failure.prompt, savedPrompt?.second)
            }

            PlanFailureOperation.Start -> {
                failure.taskId?.let(::startTask)
            }

            PlanFailureOperation.Cancel -> {
                failure.taskId?.let(::cancelPlan)
            }
        }
    }

    /** Dismisses an inline failure notice, removing unsaved failed plan cards from the thread. */
    fun dismissFailedPlan(key: String) {
        val failure = _planFailures.value[key]
        _planFailures.value -= key
        planPrompts.remove(key)
        if (failure == null || failure.taskId == null) {
            updateState { state -> state.copy(planCards = state.planCards.filterNot { it.key == key }) }
        }
    }

    /**
     * Starts one waiting plan (`POST /api/tasks/:id/start`) and runs its steps. A second tap while the first is in
     * flight does nothing.
     */
    fun startTask(taskId: String) {
        if (taskId.isBlank() || sessionToken() == null || !isOfficialAgent) return
        val card = currentPlanCards().firstOrNull { it.taskId == taskId } ?: return
        if (card.phase != PlanCardPhase.Ready || card.busy) return
        if (taskId in cancellingTaskIds) return
        if (!startingTaskIds.add(taskId)) return
        _planFailures.value -= card.key
        setCardBusy(taskId, busy = true)
        scope.launch {
            try {
                val started =
                    withContext(ioDispatcher) { taskRunner?.start(taskId) ?: tasksDataSource.start(taskId) }
                _planFailures.value -= card.key
                applyTaskToCards(started)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val cause = sanitizePlanFailureCause(e)
                _planFailures.value += (
                    card.key to
                        PlanFailureState(
                            key = card.key,
                            taskId = taskId,
                            prompt = planPrompts[card.key]?.first ?: card.title,
                            operation = PlanFailureOperation.Start,
                            cause = cause,
                        )
                )
                val msg = formatFailureSnackbar(cause.detail, strings.taskFailed.ifEmpty { strings.replyFailed })
                if (msg.isNotEmpty()) showSnackbar(msg)
            } finally {
                startingTaskIds.remove(taskId)
                setCardBusy(taskId, busy = false)
            }
        }
    }

    /**
     * Cancels a waiting or running plan (`POST /api/tasks/:id/cancel`). Routes through [taskRunner] when available so
     * any active background step loop halts immediately.
     */
    fun cancelPlan(taskId: String) {
        if (taskId.isBlank() || sessionToken() == null || !isOfficialAgent) return
        val card = currentPlanCards().firstOrNull { it.taskId == taskId } ?: return
        if ((card.phase != PlanCardPhase.Ready && card.phase != PlanCardPhase.Running) || card.busy) return
        if (taskId in startingTaskIds) return
        if (!cancellingTaskIds.add(taskId)) return
        _planFailures.value -= card.key
        setCardBusy(taskId, busy = true)
        scope.launch {
            try {
                val cancelled =
                    withContext(ioDispatcher) { taskRunner?.cancel(taskId) ?: tasksDataSource.cancel(taskId) }
                _planFailures.value -= card.key
                applyTaskToCards(cancelled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val cause = sanitizePlanFailureCause(e)
                _planFailures.value += (
                    card.key to
                        PlanFailureState(
                            key = card.key,
                            taskId = taskId,
                            prompt = planPrompts[card.key]?.first ?: card.title,
                            operation = PlanFailureOperation.Cancel,
                            cause = cause,
                        )
                )
                val msg = formatFailureSnackbar(cause.detail, strings.taskFailed.ifEmpty { strings.replyFailed })
                if (msg.isNotEmpty()) showSnackbar(msg)
            } finally {
                cancellingTaskIds.remove(taskId)
                setCardBusy(taskId, busy = false)
            }
        }
    }

    /** Reloads this chat's plan cards from the saved task rows, so a reopened chat shows the real status. */
    fun restorePlanCards() {
        val ids = knownPlanIds()
        if (ids.isEmpty() || sessionToken() == null) return
        scope.launch {
            try {
                val semaphore = Semaphore(PLAN_CARD_RESTORE_CONCURRENCY)
                val tasks =
                    coroutineScope {
                        ids
                            .map { id ->
                                async(ioDispatcher) {
                                    semaphore.withPermit {
                                        runCatching { tasksDataSource.fetchOne(id) }
                                            .onFailure { if (it is CancellationException) throw it }
                                            .getOrNull()
                                    }
                                }
                            }.awaitAll()
                            .filterNotNull()
                    }
                if (tasks.isEmpty()) return@launch
                updateState { state -> state.copy(planCards = mergePlanCards(state.planCards, tasks)) }
                tasks.forEach { taskRunner?.run(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("ChatViewModel", "Failed to restore plan cards", e)
            }
        }
    }

    private fun rememberPlanId(taskId: String) {
        transcriptStore.rememberPlanTask(chatId, taskId)
        val current = saved.get<ArrayList<String>>(KEY_PLAN_IDS) ?: arrayListOf()
        if (taskId !in current) saved[KEY_PLAN_IDS] = ArrayList(current + taskId)
    }

    private fun knownPlanIds(): List<String> {
        val stored = saved.get<ArrayList<String>>(KEY_PLAN_IDS).orEmpty()
        return (transcriptStore.planTaskIds(chatId) + stored).distinct()
    }

    private fun setCardBusy(
        taskId: String,
        busy: Boolean,
    ) {
        updateState { state ->
            state.copy(
                planCards =
                    state.planCards.map { card ->
                        if (card.taskId == taskId) card.copy(busy = busy) else card
                    },
            )
        }
    }

    private fun applyTaskToCards(task: DuaTask) {
        val isBusy = task.id in startingTaskIds || task.id in cancellingTaskIds
        updateState { state ->
            state.copy(
                planCards =
                    state.planCards.map { card ->
                        if (card.taskId == task.id) {
                            planCardFromTask(task, key = card.key).copy(busy = isBusy)
                        } else {
                            card
                        }
                    },
                taskHistory = state.taskHistory.map { if (it.id == task.id) task else it },
            )
        }
    }

    private fun mergePlanCards(
        current: List<PlanCardUi>,
        tasks: List<DuaTask>,
    ): List<PlanCardUi> {
        val fresh = tasks.associateBy { it.id }
        val updated =
            current.map { card ->
                val task = card.taskId?.let { fresh[it] }
                if (task == null) card else planCardFromTask(task, key = card.key)
            }
        val seen = updated.mapNotNull { it.taskId }.toSet()
        return updated + tasks.filter { it.id !in seen }.map { planCardFromTask(it) }
    }
}

/**
 * Inline error state for the chat Task History sheet when [ChatTaskPlans.loadTaskHistory] fails.
 * Displays the categorized [FailureCause] and [failureGlyph] with an explicit Retry or Sign in action
 * instead of collapsing into an empty sheet.
 */
@Composable
internal fun TaskHistoryErrorState(
    cause: FailureCause,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onSignIn: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val haptics = rememberDuaHaptics()
    val isAuth = cause.category == FailureCategory.Auth && onSignIn != null
    val causeText = cause.detail?.takeIf { it.isNotBlank() } ?: stringResource(cause.messageRes)
    Surface(
        shape = TeamilyShapes.card,
        color = palette.dangerSoft,
        border = BorderStroke(sizes.strokeThin, scheme.error.copy(alpha = 0.35f)),
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("task_history_error")
                .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.s14),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = failureGlyph(cause.category),
                    contentDescription = null,
                    tint = scheme.error,
                    modifier = Modifier.size(sizes.iconBase).testTag("task_history_error_glyph"),
                )
                Text(
                    text = stringResource(R.string.chat_task_history_error_title),
                    style = DuaGenAITextStyles.pillLabel,
                    color = palette.dangerInk,
                )
            }
            DuaStatusMessage(
                text = causeText,
                style = DuaGenAITextStyles.supportingText,
                color = palette.textPrimary,
                liveRegionMode = LiveRegionMode.Assertive,
                modifier = Modifier.testTag("task_history_error_cause"),
            )
            DuaButton(
                variant = DuaButtonVariant.Tonal,
                onClick = {
                    haptics.confirm()
                    if (isAuth) onSignIn() else onRetry()
                },
                modifier =
                    Modifier
                        .minTouchTarget()
                        .heightIn(min = sizes.touchTarget)
                        .testTag(if (isAuth) "task_history_sign_in" else "task_history_retry"),
            ) {
                Text(
                    text = stringResource(if (isAuth) R.string.action_sign_in else R.string.action_retry),
                    style = DuaGenAITextStyles.button,
                )
            }
        }
    }
}

/**
 * Inline failure cause and explicit recovery actions for a failed chat plan card so failed plans
 * remain visible instead of disappearing behind a snackbar-only error.
 */
@Composable
internal fun FailedPlanInlineRecovery(
    failure: PlanFailureState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onEditPrompt: (() -> Unit)? = null,
    onSignIn: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val haptics = rememberDuaHaptics()
    val reduceMotion = rememberReduceMotion()
    val isAuth = failure.cause.category == FailureCategory.Auth && onSignIn != null
    val causeText = failure.cause.detail?.takeIf { it.isNotBlank() } ?: stringResource(failure.cause.messageRes)
    Surface(
        shape = TeamilyShapes.card,
        color = palette.dangerSoft,
        border = BorderStroke(if (reduceMotion) sizes.strokeThin else 1.dp, scheme.error.copy(alpha = 0.35f)),
        modifier =
            modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .testTag("plan_card_error_${failure.key}")
                .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.s12),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = failureGlyph(failure.cause.category),
                    contentDescription = null,
                    tint = scheme.error,
                    modifier = Modifier.size(sizes.iconBase).testTag("plan_card_error_glyph"),
                )
                Text(
                    text = stringResource(R.string.chat_plan_failed_title),
                    style = DuaGenAITextStyles.pillLabel,
                    color = palette.dangerInk,
                )
            }
            DuaStatusMessage(
                text = causeText,
                style = DuaGenAITextStyles.supportingText,
                color = palette.textPrimary,
                liveRegionMode = LiveRegionMode.Assertive,
                modifier = Modifier.testTag("plan_card_error_cause"),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaButton(
                    onClick = {
                        haptics.confirm()
                        if (isAuth) onSignIn() else onRetry()
                    },
                    modifier =
                        Modifier
                            .minTouchTarget()
                            .heightIn(min = sizes.touchTarget)
                            .testTag(if (isAuth) "plan_card_sign_in" else "plan_card_retry"),
                ) {
                    Text(
                        text = stringResource(if (isAuth) R.string.action_sign_in else R.string.action_retry),
                        style = DuaGenAITextStyles.button,
                    )
                }
                if (onEditPrompt != null) {
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = {
                            haptics.confirm()
                            onEditPrompt()
                        },
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .heightIn(min = sizes.touchTarget)
                                .testTag("plan_card_edit_retry"),
                    ) {
                        Text(
                            text = stringResource(R.string.tasks_detail_edit_retry),
                            style = DuaGenAITextStyles.button,
                        )
                    }
                } else if (onDismiss != null) {
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = {
                            haptics.reject()
                            onDismiss()
                        },
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .heightIn(min = sizes.touchTarget)
                                .testTag("plan_card_dismiss"),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_plan_dismiss),
                            style = DuaGenAITextStyles.button,
                        )
                    }
                }
            }
        }
    }
}
