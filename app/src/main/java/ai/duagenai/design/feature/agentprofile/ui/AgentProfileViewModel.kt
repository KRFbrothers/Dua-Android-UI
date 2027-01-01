package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.model.AgentInstructionItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.network.ApiError
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the Agent Profile route owns, produced only by [AgentProfileViewModel]. */
data class AgentProfileUiState(
    /** The agent these lists belong to; null before the route's first load. */
    val agentId: String? = null,
    val instructions: List<AgentInstructionItem> = emptyList(),
    val instructionsLoading: Boolean = true,
    val instructionsError: String? = null,
    val triggers: List<AgentTriggerItem> = emptyList(),
    val triggersLoading: Boolean = true,
    val triggersError: String? = null,
    /** The trigger being run now, or null. */
    val runningTriggerId: String? = null,
    /** A one-line result for the screen's snackbar (run, clear history, delete), until consumed. */
    val notice: String? = null,
    val clearingHistory: Boolean = false,
    val deletingAgent: Boolean = false,
)

/** The sentences the route reads from `strings.xml`, used when a failure has no safe message of its own. */
data class AgentProfileMessages(
    val instructionsLoadFailed: String,
    val triggersLoadFailed: String,
    val triggerRunSuccess: String,
    val triggerRunFailed: String,
    val historyCleared: String,
    val clearHistoryFailed: String,
    val deleteAgentFailed: String,
)

/**
 * Owns the Agent Profile state that used to be `remember` in the nav entry: the instructions and
 * triggers loads with their retry, running a trigger, clearing history and deleting the agent, and
 * the notice those leave for the snackbar. The route passes the data calls in, so this class never
 * builds a repository. Run, clear and delete run on the caller's scope, as before, so they finish
 * even if the profile closes. Sheet, skill and confirm choices stay in [DuaAgentProfileScreen],
 * which keeps them across a rotation or process death with `rememberSaveable`.
 */
class AgentProfileViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AgentProfileUiState())
    val uiState: StateFlow<AgentProfileUiState> = _uiState.asStateFlow()

    private var instructionsJob: Job? = null
    private var triggersJob: Job? = null

    /** Starts a new agent from empty lists, as `remember(resolvedAgentId)` did; the same agent keeps its state. */
    private fun forAgent(agentId: String) {
        if (_uiState.value.agentId == agentId) return
        instructionsJob?.cancel()
        triggersJob?.cancel()
        _uiState.value = AgentProfileUiState(agentId = agentId)
    }

    /** Loads [agentId]'s instructions. Called by the route on start, on return to the screen, and on retry. */
    fun loadInstructions(
        agentId: String,
        failedText: String,
        scope: CoroutineScope,
        fetch: suspend (String) -> List<AgentInstructionItem>,
    ) {
        forAgent(agentId)
        instructionsJob?.cancel()
        _uiState.update { it.copy(instructionsLoading = true, instructionsError = null) }
        instructionsJob =
            scope.launch {
                try {
                    val loaded = fetch(agentId)
                    _uiState.update { it.copy(instructions = loaded, instructionsLoading = false) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(instructionsLoading = false, instructionsError = e.safeMessage(failedText))
                    }
                }
            }
    }

    /** Loads [agentId]'s triggers. Called by the route on start, on return to the screen, and on retry. */
    fun loadTriggers(
        agentId: String,
        failedText: String,
        scope: CoroutineScope,
        fetch: suspend (String) -> List<AgentTriggerItem>,
    ) {
        forAgent(agentId)
        triggersJob?.cancel()
        _uiState.update { it.copy(triggersLoading = true, triggersError = null) }
        triggersJob =
            scope.launch {
                try {
                    val loaded = fetch(agentId)
                    _uiState.update { it.copy(triggers = loaded, triggersLoading = false) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it.copy(triggersLoading = false, triggersError = e.safeMessage(failedText)) }
                }
            }
    }

    /** Runs one trigger, unless one is already running, then reloads the triggers and leaves a notice. */
    fun runTrigger(
        agentId: String,
        triggerId: String,
        messages: AgentProfileMessages,
        scope: CoroutineScope,
        run: suspend (agentId: String, triggerId: String) -> Unit,
        fetchTriggers: suspend (String) -> List<AgentTriggerItem>,
    ) {
        if (_uiState.value.runningTriggerId != null) return
        _uiState.update { it.copy(runningTriggerId = triggerId) }
        scope.launch {
            try {
                run(agentId, triggerId)
                try {
                    val loaded = fetchTriggers(agentId)
                    _uiState.update { it.copy(triggers = loaded) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // As before: a failed reload after a successful run keeps the old list.
                }
                _uiState.update { it.copy(notice = messages.triggerRunSuccess) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(notice = messages.triggerRunFailed) }
            } finally {
                _uiState.update { it.copy(runningTriggerId = null) }
            }
        }
    }

    /**
     * Clears the agent's history. Signed out there is no server history, so [clearLocal] runs at once.
     * Does nothing while history is being cleared or the agent deleted.
     */
    fun clearHistory(
        signedIn: Boolean,
        messages: AgentProfileMessages,
        scope: CoroutineScope,
        clearLocal: () -> Unit,
        clear: suspend () -> Unit,
    ) {
        val state = _uiState.value
        if (state.clearingHistory || state.deletingAgent) return
        if (!signedIn) {
            clearLocal()
            _uiState.update { it.copy(notice = messages.historyCleared) }
            return
        }
        _uiState.update { it.copy(clearingHistory = true) }
        scope.launch {
            try {
                clear()
                _uiState.update { it.copy(notice = messages.historyCleared) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(notice = e.safeMessage(messages.clearHistoryFailed)) }
            } finally {
                _uiState.update { it.copy(clearingHistory = false) }
            }
        }
    }

    /** Deletes the agent. Does nothing while it is being deleted or its history cleared. */
    fun deleteAgent(
        messages: AgentProfileMessages,
        scope: CoroutineScope,
        delete: suspend () -> WriteResult,
    ) {
        val state = _uiState.value
        if (state.deletingAgent || state.clearingHistory) return
        _uiState.update { it.copy(deletingAgent = true) }
        scope.launch {
            try {
                when (val result = delete()) {
                    WriteResult.Success -> {
                        Unit
                    }

                    is WriteResult.Failure -> {
                        val notice = result.message.takeIf { it.isNotBlank() } ?: messages.deleteAgentFailed
                        _uiState.update { it.copy(notice = notice) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(notice = e.safeMessage(messages.deleteAgentFailed)) }
            } finally {
                _uiState.update { it.copy(deletingAgent = false) }
            }
        }
    }

    /** The screen showed [notice]. */
    fun consumeNotice() {
        _uiState.update { it.copy(notice = null) }
    }

    companion object {
        /** Built inside the feature, so `core/di/AppContainer.kt` gains no import of `feature/agentprofile`. */
        fun factory(): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { AgentProfileViewModel() }
            }
    }
}

/** The server's safe sentence when there is one, else [fallback]. */
private fun Exception.safeMessage(fallback: String): String =
    (this as? ApiError)?.userMessage?.takeIf { it.isNotBlank() } ?: fallback

/**
 * Collects [AgentProfileViewModel] and feeds the stateless [DuaAgentProfileScreen]. [agentId] is the
 * id the profile shows; [resolvedAgentId] is the id the server knows it by. Loads run on the
 * composition's scope, so leaving the screen cancels them, as the old `LaunchedEffect`s did.
 */
@Composable
fun AgentProfileRoute(
    viewModel: AgentProfileViewModel,
    agentId: String,
    resolvedAgentId: String,
    agentName: String,
    messages: AgentProfileMessages,
    signedIn: () -> Boolean,
    fetchInstructions: suspend (String) -> List<AgentInstructionItem>,
    fetchTriggers: suspend (String) -> List<AgentTriggerItem>,
    runTrigger: suspend (agentId: String, triggerId: String) -> Unit,
    clearLocalHistory: () -> Unit,
    clearHistory: suspend () -> Unit,
    deleteAgent: suspend () -> WriteResult,
    /** The nav host's scope: run, clear and delete finish even if the profile closes, as before. */
    actionScope: CoroutineScope,
    muted: Boolean = false,
    onMutedChange: (Boolean) -> Unit = {},
    pinned: Boolean = false,
    onPinnedChange: (Boolean) -> Unit = {},
    skillsList: List<SkillItem> = emptyList(),
    systemPrompt: String = "",
    replyLanguage: String? = null,
    onReplyLanguageChange: ((String?) -> Unit)? = null,
    canDelete: Boolean = false,
    avatar: String? = null,
    canEditLook: Boolean = false,
    onBack: () -> Unit = {},
    onOpenWorkspace: () -> Unit = {},
    onOpenOverview: () -> Unit = {},
    onOpenVoiceCall: () -> Unit = {},
    onAddSkill: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val loadScope = rememberCoroutineScope()
    val currentFetchInstructions by rememberUpdatedState(fetchInstructions)
    val currentFetchTriggers by rememberUpdatedState(fetchTriggers)
    LaunchedEffect(viewModel, resolvedAgentId) {
        viewModel.loadInstructions(resolvedAgentId, messages.instructionsLoadFailed, loadScope) {
            currentFetchInstructions(it)
        }
        viewModel.loadTriggers(resolvedAgentId, messages.triggersLoadFailed, loadScope) {
            currentFetchTriggers(it)
        }
    }
    DuaAgentProfileScreen(
        agentId = agentId,
        agentName = agentName,
        onBack = onBack,
        onOpenWorkspace = onOpenWorkspace,
        onOpenOverview = onOpenOverview,
        onOpenVoiceCall = onOpenVoiceCall,
        muted = muted,
        onMutedChange = onMutedChange,
        pinned = pinned,
        onPinnedChange = onPinnedChange,
        skillsList = skillsList,
        systemPrompt = systemPrompt,
        instructionsList = state.instructions,
        instructionsLoading = state.instructionsLoading,
        instructionsError = state.instructionsError,
        onRetryInstructions = {
            viewModel.loadInstructions(resolvedAgentId, messages.instructionsLoadFailed, loadScope) {
                currentFetchInstructions(it)
            }
        },
        triggersList = state.triggers,
        triggersLoading = state.triggersLoading,
        triggersError = state.triggersError,
        onRetryTriggers = {
            viewModel.loadTriggers(resolvedAgentId, messages.triggersLoadFailed, loadScope) {
                currentFetchTriggers(it)
            }
        },
        onRunTrigger = { triggerId ->
            viewModel.runTrigger(resolvedAgentId, triggerId, messages, actionScope, runTrigger, fetchTriggers)
        },
        runningTriggerId = state.runningTriggerId,
        triggerNotice = state.notice,
        onConsumeTriggerNotice = viewModel::consumeNotice,
        replyLanguage = replyLanguage,
        onReplyLanguageChange = onReplyLanguageChange,
        onAddSkill = onAddSkill,
        onClearHistory = {
            viewModel.clearHistory(signedIn(), messages, actionScope, clearLocalHistory, clearHistory)
        },
        clearingHistory = state.clearingHistory,
        canDelete = canDelete,
        avatar = avatar,
        canEditLook = canEditLook,
        onOpenSettings = onOpenSettings,
        onDelete = { viewModel.deleteAgent(messages, actionScope, deleteAgent) },
        deletingAgent = state.deletingAgent,
    )
}
