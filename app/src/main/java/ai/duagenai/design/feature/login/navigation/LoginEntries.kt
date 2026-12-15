package ai.duagenai.design.feature.login.navigation

import ai.duagenai.design.feature.login.ui.LoginScreen
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the login entries (moved unchanged from SettingsEntries.kt). */
internal fun EntryProviderScope<NavKey>.loginEntries(
    navigator: DuaNavigator,
) {
    entry<DuaNavKey.Login> {
        LoginScreen(
            onBack = navigator::popBack,
            onAuthenticated = navigator::popBack,
        )
    }
}
