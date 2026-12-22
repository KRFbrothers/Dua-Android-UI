package ai.duagenai.design.feature.settings.navigation

import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.core.ui.listLoad
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.me.ui.linesOf
import ai.duagenai.design.feature.settings.ui.AppearanceRoute
import ai.duagenai.design.feature.settings.ui.NotificationsRoute
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.feature.settings.ui.StorageRoute
import ai.duagenai.design.feature.settings.ui.AddConnectorScreen
import ai.duagenai.design.feature.settings.ui.CatalogApp
import ai.duagenai.design.feature.settings.ui.ChannelsScreen
import ai.duagenai.design.feature.settings.ui.ConnectorRow
import ai.duagenai.design.feature.settings.ui.ConnectorsScreen
import ai.duagenai.design.feature.settings.ui.LanguageScreen
import ai.duagenai.design.feature.settings.ui.RuntimesScreen
import ai.duagenai.design.feature.settings.ui.SkillConfigScreen
import ai.duagenai.design.feature.settings.ui.decodeChannels
import ai.duagenai.design.feature.settings.ui.decodeConnectors
import ai.duagenai.design.feature.settings.ui.encodeChannels
import ai.duagenai.design.feature.settings.ui.encodeConnectors
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.SettingsSections
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.launch

/** Registers the settingsSections entries (moved unchanged from SettingsEntries.kt). */
internal fun EntryProviderScope<NavKey>.settingsSectionsEntries(
    navigator: DuaNavigator,
    agentsViewModel: AgentsViewModel,
    settingsViewModel: SettingsViewModel,
    skillsRepository: SkillsRepository,
    connectorState: MutableState<String>,
    recentConnectorsState: MutableState<String>,
    channelState: MutableState<String>,
    languageIdState: MutableState<String>,
    enabledSkillsState: MutableState<String>,
) {
    entry<DuaNavKey.SettingsSection> { key ->
        when (key.section) {
            SettingsSections.APPEARANCE -> AppearanceRoute(
                viewModel = settingsViewModel,
                onBack = navigator::popBack,
            )
            SettingsSections.STORAGE -> StorageRoute(
                viewModel = settingsViewModel,
                onBack = navigator::popBack,
            )
            SettingsSections.NOTIFICATIONS -> NotificationsRoute(
                viewModel = settingsViewModel,
                onBack = navigator::popBack,
            )
            SettingsSections.CONNECTORS -> {
                val connectors = decodeConnectors(connectorState.value)
                ConnectorsScreen(
                    rows = connectors,
                    onChange = { connectorState.value = encodeConnectors(it) },
                    onAdd = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.ADD_CONNECTOR)) },
                    onBack = navigator::popBack,
                )
            }
            SettingsSections.ADD_CONNECTOR -> {
                val connectors = decodeConnectors(connectorState.value)
                val recent = recentConnectorsState.value
                AddConnectorScreen(
                    already = connectors.map { it.key }.toSet(),
                    recentKeys = linesOf(recent),
                    onAdd = { app: CatalogApp ->
                        if (connectors.none { it.key == app.key }) {
                            connectorState.value = encodeConnectors(
                                connectors + ConnectorRow(app.key, app.label, app.subtitle, true),
                            )
                        }
                        val next = listOf(app.key) + linesOf(recent).filter { it != app.key }
                        recentConnectorsState.value = next.take(10).joinToString("\n")
                    },
                    onBack = navigator::popBack,
                )
            }
            SettingsSections.RUNTIMES -> RuntimesScreen(onBack = navigator::popBack)
            SettingsSections.LANGUAGE -> LanguageScreen(
                selectedId = languageIdState.value,
                onSelect = { languageIdState.value = it },
                onBack = navigator::popBack,
            )
            SettingsSections.CHANNELS -> ChannelsScreen(
                rows = decodeChannels(channelState.value),
                onChange = { channelState.value = encodeChannels(it) },
                onBack = navigator::popBack,
            )
            SettingsSections.SKILLS -> {
                val scope = rememberCoroutineScope()
                val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
                val remoteSkills = agentsState.skills
                val enabledSkills = remoteSkills?.filter { it.enabled }?.map { it.id }
                    ?: enabledSkillsState.value.split(',').filter { it.isNotEmpty() }
                SkillConfigScreen(
                    skills = remoteSkills.orEmpty(),
                    load = agentsState.skillsState?.listLoad() ?: ListLoad.Loading,
                    onRetry = agentsViewModel::retrySkills,
                    onSignIn = { navigator.navigate(DuaNavKey.Login) },
                    enabledIds = enabledSkills.toSet(),
                    onToggle = { id ->
                        val match = remoteSkills?.firstOrNull { it.id == id }
                        if (match != null) {
                            scope.launch { skillsRepository.setEnabled(match, !match.enabled) }
                        } else {
                            val next = if (id in enabledSkills) enabledSkills - id else enabledSkills + id
                            enabledSkillsState.value = next.joinToString(",")
                        }
                    },
                    onBack = navigator::popBack,
                )
            }
            else -> Unit
        }
    }
}
