package ai.duagenai.design.feature.computers.navigation

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.feature.computers.ui.ComputersRoute
import ai.duagenai.design.feature.computers.ui.ComputersViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * Registers the Computers screen (owner decision 18 Dec 2026: brought back, now wired to
 * the owner-only `/api/computers` routes and the Dua helper on the PC).
 */
internal fun EntryProviderScope<NavKey>.computersEntries(
    viewModel: ComputersViewModel,
    navigator: DuaNavigator,
    openSignIn: () -> Unit = { navigator.navigate(DuaNavKey.Login, singleTop = true) },
) {
    entry<DuaNavKey.Computers> {
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        ComputersRoute(
            viewModel = viewModel,
            signedIn = sessionToken != null,
            onBack = navigator::popBack,
            onSignIn = openSignIn,
        )
    }
}
