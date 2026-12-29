package ai.duagenai.design.feature.settings.navigation

import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.core.ui.SharedAgents
import ai.duagenai.design.core.ui.listLoad
import ai.duagenai.design.feature.settings.ui.AppearanceRoute
import ai.duagenai.design.feature.settings.ui.NotificationsRoute
import ai.duagenai.design.feature.settings.ui.RuntimesScreen
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.feature.settings.ui.SkillConfigScreen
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
    agentsViewModel: SharedAgents,
    settingsViewModel: SettingsViewModel,
    skillsRepository: SkillsRepository,
    enabledSkillsState: MutableState<String>,
) {
    entry<DuaNavKey.SettingsSection> { key ->
        when (key.section) {
            SettingsSections.APPEARANCE -> {
                AppearanceRoute(
                    viewModel = settingsViewModel,
                    onBack = navigator::popBack,
                )
            }

            SettingsSections.NOTIFICATIONS -> {
                NotificationsRoute(
                    viewModel = settingsViewModel,
                    onBack = navigator::popBack,
                )
            }

            SettingsSections.RUNTIMES -> {
                RuntimesScreen(onBack = navigator::popBack)
            }

            SettingsSections.SKILLS -> {
                val scope = rememberCoroutineScope()
                val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
                val remoteSkills = agentsState.skills
                val enabledSkills =
                    remoteSkills?.filter { it.enabled }?.map { it.id }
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

            else -> {
                Unit
            }
        }
    }
}
