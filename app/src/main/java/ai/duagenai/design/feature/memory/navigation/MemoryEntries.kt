package ai.duagenai.design.feature.memory.navigation

import ai.duagenai.design.feature.memory.ui.MemoryRoute
import ai.duagenai.design.feature.memory.ui.MemoryViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the memory entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.memoryEntries(
    navigator: DuaNavigator,
    tabDock: @Composable () -> Unit,
    memoryViewModel: MemoryViewModel,
    openDrawer: () -> Unit = {},
) {
    entry<DuaNavKey.Memory> {
        MemoryRoute(
            viewModel = memoryViewModel,
            onSignIn = { navigator.navigate(DuaNavKey.Settings) },
            bottomBar = tabDock,
            onSelectArtifact = navigator::openArtifacts,
            onNew = { navigator.openNewDuaChat() },
            onOpenDrawer = openDrawer,
            onOpenNotifications = { navigator.navigate(DuaNavKey.NotificationInbox) },
            onOpenChat = { chatId, title -> navigator.openChat(chatId, title) },
        )
    }
}
