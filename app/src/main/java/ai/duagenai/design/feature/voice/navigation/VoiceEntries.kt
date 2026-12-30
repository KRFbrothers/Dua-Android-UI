package ai.duagenai.design.feature.voice.navigation

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.ui.SharedSettings
import ai.duagenai.design.feature.voice.ui.VoiceLiveRoute
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the voice entries (moved unchanged from AgentEntries.kt). */
internal fun EntryProviderScope<NavKey>.voiceEntries(
    navigator: DuaNavigator,
    settingsViewModel: SharedSettings,
    transcriptStore: ChatTranscriptStore,
) {
    entry<DuaNavKey.VoiceLive> {
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        VoiceLiveRoute(
            onBack = navigator::popBack,
            signedIn = sessionToken != null,
            userName = settingsState.profileName,
            duplexBetaEnabled = settingsState.duplexBetaEnabled,
            onDuplexBetaChange = settingsViewModel::setDuplexBetaEnabled,
            onSignIn = { navigator.navigate(DuaNavKey.Login) },
            transcriptStore = transcriptStore,
            onOpenChat = { chatId ->
                navigator.replaceTop(
                    DuaNavKey.Chat(
                        chatId = chatId,
                        title = DUA_THREAD_TITLE,
                        isNew = true,
                    ),
                )
            },
        )
    }
}
