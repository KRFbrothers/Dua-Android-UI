package ai.duagenai.design.feature.agentcatalog.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
)

/**
 * Owns Create Agent's prompt writing: whether it runs, whether it failed, and the prompt it wrote.
 * The name, description, prompt and team switch stay in the screen, which keeps them across a
 * rotation or process death with `rememberSaveable`. The route passes the server call in.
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

    companion object {
        /** Built inside the feature, so `core/di/AppContainer.kt` gains no import of `feature/agentcatalog`. */
        fun factory(): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CreateAgentViewModel() }
            }
    }
}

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
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    CreateAgentContent(
        modifier = modifier,
        onCreate = onCreate,
        onCancel = onCancel,
        onGeneratePrompt = onGeneratePrompt,
        onCreateTeam = onCreateTeam,
        generating = state.generating,
        generateFailed = state.generateFailed,
        generatedCount = state.generatedCount,
        generatedPrompt = state.generatedPrompt,
        onGenerate = { description, name ->
            if (onGeneratePrompt != null) {
                viewModel.generate(description, name, scope) { d, n -> onGeneratePrompt(d, n) }
            }
        },
        onGenerateFailureShown = viewModel::clearGenerateFailure,
    )
}
