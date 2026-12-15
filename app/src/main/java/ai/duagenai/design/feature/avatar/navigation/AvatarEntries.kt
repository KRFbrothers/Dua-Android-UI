package ai.duagenai.design.feature.avatar.navigation

import ai.duagenai.design.feature.avatar.ui.AvatarEditorScreen
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the Avatar editor entry (moved unchanged from `nav/SettingsEntries.kt`). */
internal fun EntryProviderScope<NavKey>.avatarEntries(
    navigator: DuaNavigator,
    settingsViewModel: SettingsViewModel,
) {
    entry<DuaNavKey.AvatarPicker> {
        val state by settingsViewModel.uiState.collectAsStateWithLifecycle()
        AvatarEditorScreen(
            initial = state.profileLook,
            onSave = { value ->
                settingsViewModel.saveProfileLook(value)
                navigator.popBack()
            },
            onCancel = navigator::popBack,
        )
    }
}
