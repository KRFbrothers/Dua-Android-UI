package ai.duagenai.design.feature.code.navigation

import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * The Code screen was deleted (owner, 19 Dec 2026, Dua-Duet audit group A). The key and entry
 * stay so a saved back stack that holds Code still resolves; it just goes straight back.
 */
internal fun EntryProviderScope<NavKey>.codeEntries(
    navigator: DuaNavigator,
) {
    entry<DuaNavKey.Code> {
        LaunchedEffect(Unit) { navigator.popBack() }
    }
}
