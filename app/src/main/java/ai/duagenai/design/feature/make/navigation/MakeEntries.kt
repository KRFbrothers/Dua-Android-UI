package ai.duagenai.design.feature.make.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.core.data.ArtifactsUiState
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.make.ui.DuaMakeScreen
import ai.duagenai.design.feature.make.ui.MakeTemplates
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the Make entry (moved unchanged from `nav/MainTabEntries.kt`). */
internal fun EntryProviderScope<NavKey>.makeEntries(
    navigator: DuaNavigator,
    artifactsViewModel: ArtifactsViewModel,
) {
    entry<DuaNavKey.Make> {
        val artifactsState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        val artifacts = (artifactsState.loadState as? ArtifactsUiState.Loaded)?.artifacts.orEmpty()
        val urlOpener = rememberUrlOpener()
        val newArtifactPrompt = stringResource(R.string.agent_artifacts_new_prompt)
        val templatePrompts = MakeTemplates.associate { it.id to stringResource(it.promptRes) }
        DuaMakeScreen(
            artifacts = artifacts,
            onBack = navigator::popBack,
            onTemplate = { template -> navigator.openNewDuaChat(initialMessage = templatePrompts[template.id]) },
            onArtifact = { artifact ->
                val chatId = artifact.conversationId
                if (!urlOpener.open(artifact.url) && chatId != null) {
                    navigator.openChat(chatId, artifact.title)
                }
            },
            onNewArtifact = { navigator.openNewDuaChat(initialMessage = newArtifactPrompt) },
        )
    }
}
