package ai.duagenai.design.feature.avatar.navigation

import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * The Avatar editor was removed: the profile one on 19 Dec 2026 (a profile picture comes from Camera
 * or Gallery) and the agent one on 20 Dec 2026 (an agent's avatar is made from its name), both owner
 * decisions from the Dua-Duet audit. The key and entry stay so a saved back stack still resolves; it
 * goes straight back.
 */
internal fun EntryProviderScope<NavKey>.avatarEntries(
    navigator: DuaNavigator,
) {
    entry<DuaNavKey.AvatarPicker> {
        LaunchedEffect(Unit) { navigator.popBack() }
    }
}
