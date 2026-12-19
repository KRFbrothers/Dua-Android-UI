package ai.duagenai.design.feature.skills.navigation

import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * The Skill library screen was deleted (owner, 19 Dec 2026, Dua-Duet audit group B). The key and entry
 * stay so a saved back stack that holds it still resolves; it just goes straight back. Skills stay in
 * the composer's Quick Skills sheet and Settings > Skills.
 */
internal fun EntryProviderScope<NavKey>.skillsEntries(
    navigator: DuaNavigator,
) {
    entry<DuaNavKey.SkillLibrary> {
        LaunchedEffect(Unit) { navigator.popBack() }
    }
}
