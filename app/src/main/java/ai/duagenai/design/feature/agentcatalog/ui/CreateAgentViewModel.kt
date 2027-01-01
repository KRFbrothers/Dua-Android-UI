package ai.duagenai.design.feature.agentcatalog.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.UiText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the Create Agent route owns, produced only by [CreateAgentViewModel]. */
data class CreateAgentUiState(
    /** True while the prompt is being written. */
    val generating: Boolean = false,
    /** True when the last try to write the prompt failed, until the description is edited. */
    val generateFailed: Boolean = false,
    /** Counts the prompts written so far. */
    val generatedCount: Int = 0,
    /** The latest prompt written, or null before the first one. */
    val generatedPrompt: String? = null,
    /** True while the create-agent request is in flight. */
    val creating: Boolean = false,
    /** Error message from the last failed create attempt, or null when none. */
    val createError: UiText? = null,
    /** True once the server confirmed agent creation and the screen may close. */
    val created: Boolean = false,
)

/**
 * Owns Create Agent's prompt writing and submission state: whether either runs, whether it failed,
 * the prompt written, and confirmation that the agent was created. The name, description, prompt
 * and team switch stay in the screen, which keeps them across a rotation or process death with
 * `rememberSaveable`. The route passes the server calls in.
 */
class CreateAgentViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(CreateAgentUiState())
    val uiState: StateFlow<CreateAgentUiState> = _uiState.asStateFlow()

    /**
     * Writes the prompt with [generate], on [scope] (the screen's), so leaving the screen or turning
     * the phone stops it, as the old `rememberCoroutineScope` did.
     */
    fun generate(
        description: String,
        name: String,
        scope: CoroutineScope,
        generate: suspend (description: String, name: String) -> String,
    ) {
        if (_uiState.value.generating) return
        _uiState.update { it.copy(generating = true, generateFailed = false) }
        scope.launch {
            try {
                val written = generate(description, name)
                _uiState.update { it.copy(generatedPrompt = written, generatedCount = it.generatedCount + 1) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(generateFailed = true) }
            } finally {
                _uiState.update { it.copy(generating = false) }
            }
        }
    }

    /** The description changed after a failure, so the failure is no longer shown. */
    fun clearGenerateFailure() {
        if (_uiState.value.generateFailed) _uiState.update { it.copy(generateFailed = false) }
    }

    /**
     * Submits the new agent via [create] on [scope] (defaults to [viewModelScope] so a rotation
     * does not drop an in-flight request). Guards against duplicate taps while creating or once
     * confirmed, and keeps the screen open with an error message on failure.
     */
    fun submit(
        scope: CoroutineScope = viewModelScope,
        create: suspend () -> WriteResult,
    ) {
        if (_uiState.value.creating || _uiState.value.created) return
        _uiState.update { it.copy(creating = true, createError = null) }
        scope.launch {
            try {
                when (val result = create()) {
                    WriteResult.Success -> {
                        _uiState.update { it.copy(creating = false, created = true) }
                    }

                    is WriteResult.Failure -> {
                        val message = result.message.trim()
                        val error =
                            if (message.isNotEmpty()) {
                                UiText.DynamicString(message)
                            } else {
                                UiText.StringResource(R.string.create_agent_failed)
                            }
                        _uiState.update { it.copy(creating = false, createError = error) }
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(creating = false) }
                throw e
            } catch (e: Exception) {
                val message = (e as? ApiError)?.userMessage?.trim().orEmpty()
                val error =
                    if (message.isNotEmpty()) {
                        UiText.DynamicString(message)
                    } else {
                        UiText.StringResource(R.string.create_agent_failed)
                    }
                _uiState.update { it.copy(creating = false, createError = error) }
            }
        }
    }

    /** Clears the creation error after the user edits an input. */
    fun clearCreateError() {
        if (_uiState.value.createError != null) _uiState.update { it.copy(createError = null) }
    }

    /** Marks the creation confirmation as handled once navigation runs. */
    fun consumeCreated() {
        if (_uiState.value.created) _uiState.update { it.copy(created = false) }
    }

    companion object {
        /** Built inside the feature, so `core/di/AppContainer.kt` gains no import of `feature/agentcatalog`. */
        fun factory(): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CreateAgentViewModel() }
            }
    }
}

/** Async submit callback for Create Agent returning the server [WriteResult]. */
typealias CreateAgentSubmitter =
    suspend (name: String, avatar: String?, description: String, prompt: String, team: Boolean) -> WriteResult

/** Collects [CreateAgentViewModel] and feeds [CreateAgentContent], the Create Agent screen. */
@Composable
fun CreateAgentRoute(
    viewModel: CreateAgentViewModel,
    modifier: Modifier = Modifier,
    onCreate: (name: String, avatar: String?, description: String, prompt: String) -> Unit =
        { _, _, _, _ -> },
    onCancel: () -> Unit = {},
    onGeneratePrompt: (suspend (description: String, name: String) -> String)? = null,
    onCreateTeam: ((name: String, avatar: String?, description: String, prompt: String) -> Unit)? = null,
    onSubmit: CreateAgentSubmitter? = null,
    onCreated: () -> Unit = {},
    canCreateTeam: Boolean = onCreateTeam != null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val latestOnCreated by rememberUpdatedState(onCreated)
    LaunchedEffect(state.created) {
        if (state.created) {
            viewModel.consumeCreated()
            latestOnCreated()
        }
    }
    CreateAgentContent(
        modifier = modifier,
        onCreate = onCreate,
        onCancel = onCancel,
        onGeneratePrompt = onGeneratePrompt,
        onCreateTeam = onCreateTeam,
        canCreateTeam = canCreateTeam,
        generating = state.generating,
        generateFailed = state.generateFailed,
        generatedCount = state.generatedCount,
        generatedPrompt = state.generatedPrompt,
        creating = state.creating,
        created = state.created,
        createError = state.createError,
        onSubmit =
            onSubmit?.let { submit ->
                { name, avatar, description, prompt, team ->
                    viewModel.submit { submit(name, avatar, description, prompt, team) }
                }
            },
        onCreateErrorDismiss = viewModel::clearCreateError,
        onGenerate = { description, name ->
            if (onGeneratePrompt != null) {
                viewModel.generate(description, name, scope) { d, n -> onGeneratePrompt(d, n) }
            }
        },
        onGenerateFailureShown = viewModel::clearGenerateFailure,
    )
}
