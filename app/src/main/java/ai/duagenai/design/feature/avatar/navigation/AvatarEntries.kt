package ai.duagenai.design.feature.avatar.navigation

import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * The profile Avatar editor was removed (owner, 19 Dec 2026, Dua-Duet audit): a profile picture
 * comes from Camera or Gallery. [ai.duagenai.design.feature.avatar.ui.AvatarEditorScreen] stays for
 * agent avatars. The key and entry stay so a saved back stack still resolves; it goes straight back.
 */
internal fun EntryProviderScope<NavKey>.avatarEntries(
    navigator: DuaNavigator,
) {
    entry<DuaNavKey.AvatarPicker> {
        LaunchedEffect(Unit) { navigator.popBack() }
    }
}
