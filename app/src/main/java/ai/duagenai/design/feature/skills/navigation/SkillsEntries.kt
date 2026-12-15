package ai.duagenai.design.feature.skills.navigation

import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.feature.skills.ui.SkillLibraryScreen
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the skills entries (moved unchanged from AgentEntries.kt). */
internal fun EntryProviderScope<NavKey>.skillsEntries(
    navigator: DuaNavigator,
    skillsRepository: SkillsRepository,
) {
    entry<DuaNavKey.SkillLibrary> { key ->
        SkillLibraryScreen(
            repository = skillsRepository,
            isReadOnly = key.readOnly,
            onBack = navigator::popBack,
        )
    }
}
