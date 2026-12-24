package ai.duagenai.design.nav

import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * Registers legacy agent navigation entries kept for saved back-stack compatibility.
 */
internal fun EntryProviderScope<NavKey>.agentEntries(
    navigator: DuaNavigator,
) {
    // The Meeting notes screen was deleted. The key and entry stay so a saved back
    // stack that holds MeetingNotes still resolves; it just goes straight back.
    entry<DuaNavKey.MeetingNotes> {
        LaunchedEffect(Unit) { navigator.popBack() }
    }
}
