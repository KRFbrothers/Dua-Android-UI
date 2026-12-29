package ai.duagenai.design.feature.create.navigation

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.R
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.model.HomeTab
import ai.duagenai.design.feature.create.ui.CreateKindScreen
import ai.duagenai.design.feature.create.ui.CreateStudioUiEvent
import ai.duagenai.design.feature.create.ui.CreateStudioViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the create entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.createEntries(
    navigator: DuaNavigator,
    artifactsRepository: ArtifactsRepository,
    openSignIn: () -> Unit = { navigator.navigate(DuaNavKey.Login, singleTop = true) },
) {
    entry<DuaNavKey.Create> { key ->
        val context = LocalContext.current
        val factory =
            remember(context) {
                (context.applicationContext as? DuaGenAIApplication)?.containerOrNull?.viewModelFactory
                    ?: CreateStudioViewModel.Factory
            }
        val viewModel: CreateStudioViewModel = viewModel(factory = factory)
        LaunchedEffect(artifactsRepository) {
            viewModel.bind(artifactsRepository)
        }
        LaunchedEffect(viewModel, navigator) {
            viewModel.events.collect { event ->
                when (event) {
                    CreateStudioUiEvent.OpenLibrary -> navigator.navigateToTab(HomeTab.Space)
                }
            }
        }
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val websiteFailed = stringResource(R.string.create_website_failed)
        val slidesFailed = stringResource(R.string.create_slides_failed)
        CreateKindScreen(
            kind = key.kind,
            uiState = uiState,
            onBack = navigator::popBack,
            signedIn = sessionToken != null,
            onCreateArtifact = { prompt ->
                viewModel.createArtifact(
                    kind = key.kind,
                    prompt = prompt,
                    websiteFailed = websiteFailed,
                    slidesFailed = slidesFailed,
                )
            },
            onBuildAsk = viewModel::askBuild,
            onBuildCreatePr = viewModel::createBuildPullRequest,
            onGenerateImage = viewModel::generateImage,
            onGenerateVideo = viewModel::generateVideo,
            onOpenLibrary = { navigator.navigateToTab(HomeTab.Space) },
            onSignIn = openSignIn,
        )
    }
}
