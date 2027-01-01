package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.AGENT_SYSTEM_PROMPT_MAX_CHARS
import ai.duagenai.design.core.common.CREATE_AGENT_NAME_MAX_CHARS
import ai.duagenai.design.core.common.isOfficialAgentThread
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.model.AgentLook
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.ui.AgentAvatar
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.EngineRuntimeSection
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

/**
 * Dua Warm AgentSettingsScreen: edit an agent's photo, nickname, description, instructions, and
 * default [EngineRuntime]. Save stays disabled until something changes; [onSave] returns true when
 * it was stored (the caller then goes back).
 */
@Composable
internal fun AgentSettingsContent(
    agentId: String,
    agentName: String,
    description: String,
    avatar: String?,
    modifier: Modifier = Modifier,
    systemPrompt: String = "",
    engineRuntime: EngineRuntime = EngineRuntime.AUTO,
    onSaveEngineRuntime: ((EngineRuntime) -> Unit)? = null,
    onBack: () -> Unit = {},
    /** [avatar] is null when it was not changed. */
    onSave: suspend (name: String, description: String, systemPrompt: String, avatar: String?) -> Boolean =
        { _, _, _, _ -> true },
    /** From [AgentSettingsViewModel]: a save is running. */
    saving: Boolean = false,
    /** Saves [name], [description], [systemPrompt] and [avatar]; [onSaved] gets whether it was stored. */
    onSaveRequested: (
        name: String,
        description: String,
        systemPrompt: String,
        avatar: String?,
        save: suspend (name: String, description: String, systemPrompt: String, avatar: String?) -> Boolean,
        onSaved: (Boolean) -> Unit,
    ) -> Unit = { _, _, _, _, _, _ -> },
) {
    val scheme = MaterialTheme.colorScheme
    var name by rememberSaveable(agentId, agentName) { mutableStateOf(agentName) }
    var about by rememberSaveable(agentId, description) { mutableStateOf(description) }
    var instructions by rememberSaveable(agentId, systemPrompt) { mutableStateOf(systemPrompt) }
    var pickedRuntimeApi by rememberSaveable(agentId, engineRuntime) { mutableStateOf(engineRuntime.apiValue) }
    val pickedRuntime = EngineRuntime.fromApiValue(pickedRuntimeApi)
    // The avatar chosen here, until Save. Dua AI keeps its mark, so it has no options (owner 23 Dec 2026).
    var picked by rememberSaveable(agentId) { mutableStateOf<String?>(null) }
    val newAvatar = picked?.takeIf { it != (avatar ?: AgentLook.fromSeed(agentId).encode()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failedMsg = stringResource(R.string.agent_settings_save_failed)
    val profileChanged =
        name.trim() != agentName ||
            about.trim() != description ||
            instructions.trim() != systemPrompt.trim() ||
            newAvatar != null
    val runtimeChanged = onSaveEngineRuntime != null && pickedRuntime != engineRuntime
    val changed = profileChanged || runtimeChanged
    val canSave = changed && name.trim().isNotEmpty() && !saving
    Box(modifier.fillMaxSize().background(scheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                DuaIconButton(
                    onClick = onBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Icon(
                        DuaIcons.ArrowLeft,
                        contentDescription = null,
                        tint = scheme.onSurface,
                        modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
                    )
                }
                Text(
                    stringResource(R.string.agent_settings_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                DuaButton(
                    onClick = {
                        if (!profileChanged && runtimeChanged) {
                            onSaveEngineRuntime?.invoke(pickedRuntime)
                            onBack()
                        } else {
                            onSaveRequested(name.trim(), about.trim(), instructions.trim(), newAvatar, onSave) { ok ->
                                if (ok) {
                                    if (runtimeChanged) onSaveEngineRuntime?.invoke(pickedRuntime)
                                    onBack()
                                } else {
                                    scope.launch {
                                        snackbar.currentSnackbarData?.dismiss()
                                        snackbar.showSnackbar(failedMsg)
                                    }
                                }
                            }
                        }
                    },
                    enabled = canSave,
                    modifier =
                        Modifier
                            .align(Alignment.CenterEnd)
                            .sizeIn(minHeight = 48.dp)
                            .testTag("agent_settings_save"),
                ) {
                    if (saving) {
                        DuaLoadingIndicator(
                            contentDescription = stringResource(R.string.agent_settings_saving_cd),
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(stringResource(R.string.agent_settings_save))
                    }
                }
            }
            // Above the scroll, so every pick shows on it at once.
            AgentAvatar(
                agentId = agentId,
                avatar = picked ?: avatar,
                size = 96.dp,
                contentDescription = stringResource(R.string.cd_avatar, agentName),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!isOfficialAgentThread(agentId)) {
                    Text(
                        stringResource(R.string.agent_settings_avatar).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )
                    val current = picked ?: avatar
                    val bot = if (current == null) AgentLook.fromSeed(agentId) else AgentLook.parse(current)
                    AgentLookPicker(
                        look = bot ?: AgentLook.fromSeed(agentId),
                        selected = bot != null,
                        onLookChange = { picked = it.encode() },
                    )
                }
                if (onSaveEngineRuntime != null) {
                    EngineRuntimeSection(
                        selected = pickedRuntime,
                        onSelect = { pickedRuntimeApi = it.apiValue },
                        horizontalPadding = false,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    stringResource(R.string.agent_settings_basic_info).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )
                DuaTextField(
                    value = name,
                    onValueChange = { name = it.replace('\n', ' ').take(CREATE_AGENT_NAME_MAX_CHARS) },
                    modifier = Modifier.fillMaxWidth().testTag("agent_settings_name"),
                    singleLine = true,
                    isRequired = true,
                    label = { Text(stringResource(R.string.agent_settings_nickname)) },
                    keyboardOptions =
                        KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                )
                DuaTextField(
                    value = about,
                    onValueChange = { about = it.take(500) },
                    modifier = Modifier.fillMaxWidth().testTag("agent_settings_description"),
                    minLines = 4,
                    label = { Text(stringResource(R.string.agent_settings_description)) },
                )
                DuaTextField(
                    value = instructions,
                    onValueChange = { instructions = it.take(AGENT_SYSTEM_PROMPT_MAX_CHARS) },
                    modifier = Modifier.fillMaxWidth().testTag("agent_settings_instructions"),
                    minLines = 4,
                    label = { Text(stringResource(R.string.agent_settings_instructions)) },
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }
}

/**
 * Edit agent as the nav entry and the existing tests call it: same parameters as before, now backed
 * by an [AgentSettingsViewModel] from [AgentSettingsViewModel.factory].
 */
@Composable
fun DuaAgentSettingsScreen(
    agentId: String,
    agentName: String,
    description: String,
    avatar: String?,
    modifier: Modifier = Modifier,
    systemPrompt: String = "",
    engineRuntime: EngineRuntime = EngineRuntime.AUTO,
    onSaveEngineRuntime: ((EngineRuntime) -> Unit)? = null,
    onBack: () -> Unit = {},
    /** [avatar] is null when it was not changed. */
    onSave: suspend (name: String, description: String, systemPrompt: String, avatar: String?) -> Boolean =
        { _, _, _, _ -> true },
) {
    val viewModel: AgentSettingsViewModel = viewModel(factory = AgentSettingsViewModel.factory())
    AgentSettingsRoute(
        viewModel = viewModel,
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
    )
}
