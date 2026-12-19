package ai.duagenai.design.feature.home.navigation

import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.home.ui.HomeRoute
import ai.duagenai.design.feature.home.ui.HomeTab
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import androidx.compose.runtime.getValue
import ai.duagenai.design.core.data.TaskAttention
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the home entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.homeEntries(
    navigator: DuaNavigator,
    openDrawer: () -> Unit,
    openSignIn: () -> Unit,
    onSelectTab: (HomeTab) -> Unit,
    homeViewModel: HomeViewModel,
    agentsViewModel: AgentsViewModel,
    artifactsViewModel: ArtifactsViewModel,
    settingsViewModel: SettingsViewModel,
) {
    entry<DuaNavKey.Home> {
        val artifactsTabState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        val tasksAttention by TaskAttention.needsOwner.collectAsStateWithLifecycle()
        HomeRoute(
            viewModel = homeViewModel,
            onOpenDrawer = openDrawer,
            onOpenSettings = { navigator.navigate(DuaNavKey.Settings) },
            onSendDuaMessage = { text ->
                navigator.openNewDuaChat(title = DUA_THREAD_TITLE, initialMessage = text)
            },
            onOpenCreate = { kind -> navigator.navigate(DuaNavKey.Create(kind)) },
            onOpenVoiceLive = { navigator.navigate(DuaNavKey.VoiceLive) },
            onOpenMe = { navigator.navigate(DuaNavKey.Me) },
            onNewChat = { navigator.openNewDuaChat() },
            onSelectTab = onSelectTab,
            userPhotoPath = settingsState.profilePhotoPath,
            userName = settingsState.profileName,
            hasUnreadSpace = artifactsTabState.hasUnreadSpace,
            hasTasksAttention = tasksAttention,
            onOpenDuaAiChat = { navigator.openChat(AGENT_CHAT_ID, DUA_AI_TITLE) },
            onOpenListedChat = { chatId, title -> navigator.openChat(chatId, title) },
            onSignIn = openSignIn,
            onCreateAgent = { navigator.navigate(DuaNavKey.CreateAgent) },
            onNewGroup = { navigator.navigate(DuaNavKey.AgentNewGroup()) },
        )
    }
}
