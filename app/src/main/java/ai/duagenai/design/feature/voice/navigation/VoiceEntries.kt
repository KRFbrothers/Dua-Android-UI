package ai.duagenai.design.feature.voice.navigation

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.feature.voice.ui.VoiceLiveRoute
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the voice entries (moved unchanged from AgentEntries.kt). */
internal fun EntryProviderScope<NavKey>.voiceEntries(
    navigator: DuaNavigator,
    settingsViewModel: SettingsViewModel,
) {
    entry<DuaNavKey.VoiceLive> {
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        VoiceLiveRoute(
            onBack = navigator::popBack,
            signedIn = sessionToken != null,
            userName = settingsState.profileName,
            onSignIn = { navigator.navigate(DuaNavKey.Login) },
        )
    }
}
