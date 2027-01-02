package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.DuaTaskRunner
import ai.duagenai.design.core.data.DuaTasksClient
import ai.duagenai.design.core.data.createTaskWithoutStarting
import ai.duagenai.design.core.data.safeChatErrorMessage
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.network.ApiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.ArrayList

/** Dua-Backend's limit for a task's prompt (`tasks.mjs`). */
internal const val TASK_PROMPT_MAX = 4000
internal const val PLAN_CARD_RESTORE_CONCURRENCY = 4
internal const val KEY_PLAN_IDS = "chat_plan_task_ids"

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

    /** Loads the owner's recent Dua AI tasks for the header Task History drawer (`GET /api/tasks`). */
    fun loadTaskHistory() {
        if (sessionToken() == null) return
        updateState { it.copy(taskHistoryLoading = true) }
        scope.launch {
            try {
                val tasks = withContext(ioDispatcher) { tasksDataSource.fetchAll() }
                updateState { it.copy(taskHistory = tasks, taskHistoryLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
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
                updateState { state -> state.copy(planCards = state.planCards.filterNot { it.key == key }) }
                val msg =
                    (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) }
                        ?: strings.taskFailed.ifEmpty { strings.replyFailed }
                showSnackbar(msg)
            }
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
        setCardBusy(taskId, busy = true)
        scope.launch {
            try {
                val started =
                    withContext(ioDispatcher) { taskRunner?.start(taskId) ?: tasksDataSource.start(taskId) }
                applyTaskToCards(started)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg =
                    (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) }
                        ?: strings.taskFailed.ifEmpty { strings.replyFailed }
                showSnackbar(msg)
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
        setCardBusy(taskId, busy = true)
        scope.launch {
            try {
                val cancelled =
                    withContext(ioDispatcher) { taskRunner?.cancel(taskId) ?: tasksDataSource.cancel(taskId) }
                applyTaskToCards(cancelled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg =
                    (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) }
                        ?: strings.taskFailed.ifEmpty { strings.replyFailed }
                showSnackbar(msg)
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
