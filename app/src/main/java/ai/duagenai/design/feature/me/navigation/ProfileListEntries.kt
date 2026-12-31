package ai.duagenai.design.feature.me.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.model.profileAgentRows
import ai.duagenai.design.core.model.profileArtifactRows
import ai.duagenai.design.core.model.profileChatRows
import ai.duagenai.design.core.ui.SharedAgents
import ai.duagenai.design.core.ui.SharedArtifacts
import ai.duagenai.design.core.ui.SharedConversations
import ai.duagenai.design.feature.me.ui.ProfileListScreen
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.ProfileListKinds
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the profileList entries (moved unchanged from SettingsEntries.kt). */
internal fun EntryProviderScope<NavKey>.profileListEntries(
    navigator: DuaNavigator,
    agentsViewModel: SharedAgents,
    homeViewModel: SharedConversations,
    artifactsViewModel: SharedArtifacts,
) {
    entry<DuaNavKey.ProfileList> { key ->
        when (key.kind) {
            ProfileListKinds.CHATS -> {
                val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
                ProfileListScreen(
                    title = stringResource(R.string.search_scope_chats),
                    rows = profileChatRows(homeState.conversations),
                    onBack = navigator::popBack,
                    onOpenRow = { row -> navigator.openChat(row.id, row.title) },
                )
            }

            ProfileListKinds.AGENTS -> {
                val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
                val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
                ProfileListScreen(
                    title = stringResource(R.string.search_scope_agents),
                    rows =
                        profileAgentRows(
                            agents = agentsState.agents,
                            fallbackSubtitle = stringResource(R.string.profile_agent_fallback_subtitle),
                        ),
                    onBack = navigator::popBack,
                    onOpenRow = { row -> navigator.openAgentChat(row.id, row.title, homeState.conversations) },
                )
            }

            else -> {
                val artifactsState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
                ProfileListScreen(
                    title = stringResource(R.string.search_scope_artifacts),
                    rows = profileArtifactRows(artifactsState.artifacts),
                    onBack = navigator::popBack,
                    onOpenRow = { row ->
                        artifactsViewModel.requestOpenArtifact(row.id)
                        navigator.navigate(DuaNavKey.Artifacts)
                    },
                )
            }
        }
    }
}
