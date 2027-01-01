package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.core.model.EngineRuntime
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

/** Everything the Edit agent route owns, produced only by [AgentSettingsViewModel]. */
data class AgentSettingsUiState(
    /** True while a save runs, so Save cannot be tapped twice. */
    val saving: Boolean = false,
)

/**
 * Owns Edit agent's save: whether it runs, and whether it was stored. The typed name, description
 * and picked look stay in the screen, which keeps them across a rotation or process death with
 * `rememberSaveable`. The route passes the save call in.
 */
class AgentSettingsViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AgentSettingsUiState())
    val uiState: StateFlow<AgentSettingsUiState> = _uiState.asStateFlow()

    /**
     * Saves on [scope] (the screen's), so leaving the screen stops it, as the old
     * `rememberCoroutineScope` did. [onSaved] gets true when [save] stored it, false when it did not
     * or threw.
     */
    fun save(
        name: String,
        description: String,
        systemPrompt: String,
        avatar: String?,
        scope: CoroutineScope,
        save: suspend (name: String, description: String, systemPrompt: String, avatar: String?) -> Boolean,
        onSaved: (Boolean) -> Unit,
    ) {
        if (_uiState.value.saving) return
        _uiState.update { it.copy(saving = true) }
        scope.launch {
            val ok =
                try {
                    save(name, description, systemPrompt, avatar)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
            _uiState.update { it.copy(saving = false) }
            onSaved(ok)
        }
    }

    companion object {
        /** Built inside the feature, so `core/di/AppContainer.kt` gains no import of `feature/agentprofile`. */
        fun factory(): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { AgentSettingsViewModel() }
            }
    }
}

/** Collects [AgentSettingsViewModel] and feeds [AgentSettingsContent], the Edit agent screen. */
@Composable
fun AgentSettingsRoute(
    viewModel: AgentSettingsViewModel,
    agentId: String,
    agentName: String,
    description: String,
    avatar: String?,
    modifier: Modifier = Modifier,
    systemPrompt: String = "",
    engineRuntime: EngineRuntime = EngineRuntime.AUTO,
    onSaveEngineRuntime: ((EngineRuntime) -> Unit)? = null,
    onBack: () -> Unit = {},
    onSave: suspend (name: String, description: String, systemPrompt: String, avatar: String?) -> Boolean =
        { _, _, _, _ -> true },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    AgentSettingsContent(
        agentId = agentId,
        agentName = agentName,
        description = description,
        avatar = avatar,
        modifier = modifier,
        systemPrompt = systemPrompt,
        engineRuntime = engineRuntime,
        onSaveEngineRuntime = onSaveEngineRuntime,
        onBack = onBack,
        onSave = onSave,
        saving = state.saving,
        onSaveRequested = { name, about, instructions, picked, save, onSaved ->
            viewModel.save(name, about, instructions, picked, scope, save, onSaved)
        },
    )
}
