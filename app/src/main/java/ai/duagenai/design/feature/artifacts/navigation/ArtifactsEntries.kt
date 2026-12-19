package ai.duagenai.design.feature.artifacts.navigation

import ai.duagenai.design.feature.artifacts.ui.ArtifactsRoute
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.memory.ui.MemoryViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the artifacts entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.artifactsEntries(
    navigator: DuaNavigator,
    tabDock: @Composable () -> Unit,
    memoryViewModel: MemoryViewModel,
    artifactsViewModel: ArtifactsViewModel,
) {
    entry<DuaNavKey.Artifacts> {
        val memoryState by memoryViewModel.uiState.collectAsStateWithLifecycle()
        ArtifactsRoute(
            viewModel = artifactsViewModel,
            onSignIn = { navigator.navigate(DuaNavKey.Settings) },
            bottomBar = tabDock,
            onNew = { navigator.openNewDuaChat() },
            onOpenNotifications = { navigator.navigate(DuaNavKey.NotificationInbox) },
            onOpenSearch = { navigator.navigate(DuaNavKey.Search, singleTop = true) },
            onOpenMemory = { navigator.navigate(DuaNavKey.Memory) },
            onOpenChat = { chatId, title -> navigator.openChat(chatId, title) },
            memoryUnreadCount = memoryState.unreadCount,
        )
    }
}
