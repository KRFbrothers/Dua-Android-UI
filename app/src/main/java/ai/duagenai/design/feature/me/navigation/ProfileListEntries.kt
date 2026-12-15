package ai.duagenai.design.feature.me.navigation

import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.me.ui.ProfileListScreen
import ai.duagenai.design.feature.me.ui.profileAgentRows
import ai.duagenai.design.feature.me.ui.profileArtifactRows
import ai.duagenai.design.feature.me.ui.profileChatRows
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.ProfileListKinds
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the profileList entries (moved unchanged from SettingsEntries.kt). */
internal fun EntryProviderScope<NavKey>.profileListEntries(
    navigator: DuaNavigator,
    agentsViewModel: AgentsViewModel,
) {
    entry<DuaNavKey.ProfileList> { key ->
        when (key.kind) {
            ProfileListKinds.CHATS -> ProfileListScreen(
                title = "Chats",
                rows = profileChatRows(),
                onBack = navigator::popBack,
                onOpenRow = { row -> navigator.openChat(row.id, row.title) },
            )
            ProfileListKinds.AGENTS -> {
                val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
                ProfileListScreen(
                    title = "Agents",
                    rows = profileAgentRows(agentsState.agents),
                    onBack = navigator::popBack,
                    onOpenRow = { row -> navigator.openChat(row.id, row.title) },
                )
            }
            else -> ProfileListScreen(
                title = "Artifacts",
                rows = profileArtifactRows(),
                onBack = navigator::popBack,
                onOpenRow = { _ -> },
            )
        }
    }
}
