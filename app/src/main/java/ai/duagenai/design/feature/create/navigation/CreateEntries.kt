package ai.duagenai.design.feature.create.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.RemoteBuildApi
import ai.duagenai.design.core.data.RemoteImagineApi
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.feature.create.ui.CreateKindScreen
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.feature.home.ui.HomeTab
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the create entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.createEntries(
    navigator: DuaNavigator,
    artifactsRepository: ArtifactsRepository,
    openSignIn: () -> Unit = { navigator.navigate(DuaNavKey.Login, singleTop = true) },
) {
    entry<DuaNavKey.Create> { key ->
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val websiteFailed = stringResource(R.string.create_website_failed)
        val slidesFailed = stringResource(R.string.create_slides_failed)
        CreateKindScreen(
            kind = key.kind,
            onBack = navigator::popBack,
            signedIn = sessionToken != null,
            onBanao = { prompt ->
                when (key.kind) {
                    "website" -> artifactsRepository.createWebsite(prompt, websiteFailed)
                    "slides" -> artifactsRepository.createSlides(prompt, slidesFailed)
                    else -> artifactsRepository.createDocument(prompt)
                }
            },
            onOpenLibrary = { navigator.navigateToTab(HomeTab.Space) },
            onSignIn = openSignIn,
            imagine = remember(sessionToken) { if (sessionToken != null) RemoteImagineApi() else null },
            build = remember(sessionToken) { if (sessionToken != null) RemoteBuildApi() else null },
        )
    }
}
