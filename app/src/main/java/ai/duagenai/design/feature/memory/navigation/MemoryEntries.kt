package ai.duagenai.design.feature.memory.navigation

import ai.duagenai.design.core.data.ArtifactsUiState
import ai.duagenai.design.core.ui.SharedArtifacts
import ai.duagenai.design.feature.memory.ui.MemoryRoute
import ai.duagenai.design.feature.memory.ui.MemoryViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the memory entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.memoryEntries(
    navigator: DuaNavigator,
    tabDock: @Composable () -> Unit,
    memoryViewModel: MemoryViewModel,
    artifactsViewModel: SharedArtifacts,
    openDrawer: () -> Unit = {},
    openSignIn: () -> Unit = { navigator.navigate(DuaNavKey.Login, singleTop = true) },
) {
    entry<DuaNavKey.Memory> {
        val artifactsState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        MemoryRoute(
            viewModel = memoryViewModel,
            onSignIn = openSignIn,
            bottomBar = tabDock,
            onSelectArtifact = navigator::openArtifacts,
            onNew = { navigator.openNewDuaChat() },
            onTemplate = { prompt -> navigator.openNewDuaChat(initialMessage = prompt) },
            onOpenDrawer = openDrawer,
            onOpenChat = { chatId, title -> navigator.openChat(chatId, title) },
            onOpenNextActions = { navigator.navigate(DuaNavKey.NextActions(), singleTop = true) },
            onOpenMyArtifacts = { navigator.navigate(DuaNavKey.MyArtifacts, singleTop = true) },
            hasArtifacts =
                artifactsState.artifacts.isNotEmpty() ||
                    artifactsState.loadState !is ArtifactsUiState.Loaded ||
                    artifactsState.activeFilterCount > 0 ||
                    artifactsState.searchQuery.isNotBlank(),
        )
    }
}
