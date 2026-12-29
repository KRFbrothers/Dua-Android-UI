package ai.duagenai.design.feature.settings.navigation

import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.settings.ui.AppearanceRoute
import ai.duagenai.design.feature.settings.ui.NotificationsRoute
import ai.duagenai.design.feature.settings.ui.RuntimesScreen
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.feature.settings.ui.SkillLibraryRoute
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.SettingsSections
import androidx.compose.runtime.MutableState
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

@Suppress("UNUSED_PARAMETER")
internal fun EntryProviderScope<NavKey>.settingsSectionsEntries(
    navigator: DuaNavigator,
    agentsViewModel: AgentsViewModel,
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
                SkillLibraryRoute(
                    skillsRepository = skillsRepository,
                    onBack = navigator::popBack,
                    onHandoffToChat = { prompt -> navigator.openNewDuaChat(initialMessage = prompt) },
                )
            }

            else -> {
                Unit
            }
        }
    }
}
