package ai.duagenai.design.nav

import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope

/**
 * Registers chat, voice live, skills, agent creation/catalog, and all agent
 * profile / workspace / collaboration entries.
 *
 * Reactive flows and [MutableState] holders are read inside each `entry<...>`
 * composable so mutations recompose the destination without re-creating entries.
 */
internal fun EntryProviderScope<NavKey>.agentEntries(
    navigator: DuaNavigator,
    scope: CoroutineScope,
    agentTeamDefaultTitle: String,
    enabledSkillsState: MutableState<String>,
    mcpEnabledState: MutableState<String>,
    transcriptStore: ChatTranscriptStore,
    homeViewModel: HomeViewModel,
    agentsViewModel: AgentsViewModel,
    artifactsViewModel: ArtifactsViewModel,
    settingsViewModel: SettingsViewModel,
    agentsRepository: AgentsRepository,
    conversationsRepository: ConversationsRepository,
    skillsRepository: SkillsRepository,
) {
    // The Meeting notes screen was deleted. The key and entry stay so a saved back
    // stack that holds MeetingNotes still resolves; it just goes straight back.
    entry<DuaNavKey.MeetingNotes> {
        LaunchedEffect(Unit) { navigator.popBack() }
    }

    // The Computers screen was deleted. The key and entry stay so a saved back
    // stack that holds Computers still resolves; it just goes straight back.
    entry<DuaNavKey.Computers> {
        LaunchedEffect(Unit) { navigator.popBack() }
    }
}
