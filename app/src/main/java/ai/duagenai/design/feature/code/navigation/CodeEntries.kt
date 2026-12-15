package ai.duagenai.design.feature.code.navigation

import ai.duagenai.design.feature.code.ui.DuaCodeRoute
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * Registers the Code entry (moved unchanged from `nav/MainTabEntries.kt`).
 * The screen stays hidden behind `DuaFeatures.code`; the key and entry stay so a saved back stack still opens.
 */
internal fun EntryProviderScope<NavKey>.codeEntries(
    navigator: DuaNavigator,
) {
    entry<DuaNavKey.Code> {
        DuaCodeRoute(onBack = navigator::popBack)
    }
}
