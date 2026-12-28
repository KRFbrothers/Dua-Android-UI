package ai.duagenai.design.core

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ratcheting package-boundary guard for the single Gradle module.
 *
 * Two rules, both read from the `import` lines of every `.kt` file under
 * `app/src/main/java/ai/duagenai/design/`:
 * - `core/` must not import `ai.duagenai.design.feature.*`.
 * - `feature/<A>/` must not import `ai.duagenai.design.feature.<B>.*` when `<A> != <B>`.
 *
 * The leaks that exist today are listed in [CORE_TO_FEATURE_BASELINE] and
 * [CROSS_FEATURE_BASELINE] as `<file> -> <import>` edges, with paths relative to
 * `ai/duagenai/design/`. The ratchet works both ways:
 * - a leak that is not in the baseline fails the test (no new coupling);
 * - a baseline entry that is no longer in the source also fails the test, so a PR
 *   that removes a leak must delete its baseline entry too, and the list can only shrink.
 *
 * `nav/` is the composition root and may import features, so it is not checked.
 * Only `import` lines count; fully qualified names in KDoc comments do not.
 */
class PackageBoundaryTest {

    @Test
    fun `core does not gain new imports of feature and its baseline only shrinks`() {
        assertRatchet(
            rule = "core -> feature",
            baselineName = "CORE_TO_FEATURE_BASELINE",
            actual = scanEdges().coreToFeature,
            baseline = CORE_TO_FEATURE_BASELINE
        )
    }

    @Test
    fun `features do not gain new imports of other features and their baseline only shrinks`() {
        assertRatchet(
            rule = "feature -> other feature",
            baselineName = "CROSS_FEATURE_BASELINE",
            actual = scanEdges().crossFeature,
            baseline = CROSS_FEATURE_BASELINE
        )
    }

    private fun assertRatchet(rule: String, baselineName: String, actual: Set<String>, baseline: Set<String>) {
        val added = (actual - baseline).sorted()
        val stale = (baseline - actual).sorted()
        val message = buildString {
            if (added.isNotEmpty()) {
                appendLine("New $rule boundary leak(s) (${added.size}). Depend on core, or move the shared code:")
                added.forEach { appendLine("  + $it") }
            }
            if (stale.isNotEmpty()) {
                appendLine(
                    "Stale $baselineName entries (${stale.size}); these leaks are gone. Delete them from the baseline:"
                )
                stale.forEach { appendLine("  - $it") }
            }
        }
        assertTrue(message, added.isEmpty() && stale.isEmpty())
    }

    private class Edges(val coreToFeature: Set<String>, val crossFeature: Set<String>)

    private fun scanEdges(): Edges {
        val root = designSourceDir()
        val coreToFeature = sortedSetOf<String>()
        val crossFeature = sortedSetOf<String>()
        root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val relative = file.relativeTo(root).invariantSeparatorsPath
                val parts = relative.split('/')
                val owner = parts[0]
                if (owner != "core" && owner != "feature") return@forEach
                file.readLines().forEach { line ->
                    val match = FEATURE_IMPORT.find(line) ?: return@forEach
                    val imported = match.groupValues[1]
                    val targetFeature = match.groupValues[2]
                    val edge = "$relative -> $imported"
                    if (owner == "core") {
                        coreToFeature += edge
                    } else if (parts.size > 2 && parts[1] != targetFeature) {
                        crossFeature += edge
                    }
                }
            }
        return Edges(coreToFeature, crossFeature)
    }

    /** Finds `ai/duagenai/design` from the repo root or from `app/`, like `AppContainerTest`. */
    private fun designSourceDir(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".")
        repeat(5) {
            val here = dir ?: return@repeat
            listOf("app/src/main/java/ai/duagenai/design", "src/main/java/ai/duagenai/design")
                .map { File(here, it) }
                .firstOrNull { it.isDirectory }
                ?.let { return it }
            dir = here.parentFile
        }
        throw AssertionError("Design sources not found from ${System.getProperty("user.dir")}")
    }

    private companion object {
        /** An import of `ai.duagenai.design.feature.<feature>`; group 1 is the full name, group 2 the feature. */
        val FEATURE_IMPORT = Regex("""^\s*import\s+(ai\.duagenai\.design\.feature\.([A-Za-z_][A-Za-z0-9_]*)\S*)""")

        /** Known `core/` imports of a feature. Remove an entry when its import is removed; never add one. */
        val CORE_TO_FEATURE_BASELINE = setOf(
            "core/auth/SessionWiper.kt -> ai.duagenai.design.feature.artifacts.ui.clearArtifactThumbnailCache",
            "core/auth/SessionWiper.kt -> ai.duagenai.design.feature.chat.ui.CAMERA_CAPTURE_DIR",
            "core/auth/SessionWiper.kt -> ai.duagenai.design.feature.chat.ui.ChatSessions",
            "core/auth/SessionWiper.kt -> ai.duagenai.design.feature.chat.ui.clearSentPhotos",
            "core/di/AppContainer.kt -> ai.duagenai.design.feature.agents.ui.AgentsViewModel",
            "core/di/AppContainer.kt -> ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel",
            "core/di/AppContainer.kt -> ai.duagenai.design.feature.chat.ui.ChatViewModel",
            "core/di/AppContainer.kt -> ai.duagenai.design.feature.computers.ui.ComputersViewModel",
            "core/di/AppContainer.kt -> ai.duagenai.design.feature.create.ui.CreateStudioViewModel",
            "core/di/AppContainer.kt -> ai.duagenai.design.feature.home.ui.HomeViewModel",
            "core/di/AppContainer.kt -> ai.duagenai.design.feature.memory.ui.MemoryViewModel",
            "core/di/AppContainer.kt -> ai.duagenai.design.feature.settings.ui.SettingsViewModel",
            "core/ui/ComposerSheets.kt -> ai.duagenai.design.feature.chat.ui.ChatReplyLanguages"
        )

        /** Known `feature/<A>` imports of another `feature/<B>`. Remove an entry when its import is removed; never add one. */
        val CROSS_FEATURE_BASELINE = setOf(
            "feature/agentcatalog/navigation/AgentCatalogEntries.kt -> ai.duagenai.design.feature.agents.ui.AgentsViewModel",
            "feature/agentcatalog/navigation/AgentCatalogEntries.kt -> ai.duagenai.design.feature.me.ui.newMadeAgentId",
            "feature/agentcatalog/ui/AgentCatalogScreen.kt -> ai.duagenai.design.feature.agents.ui.AgentTeamsState",
            "feature/agentcatalog/ui/AgentCatalogScreen.kt -> ai.duagenai.design.feature.agents.ui.AgentsViewModel",
            "feature/agentprofile/navigation/AgentProfileEntries.kt -> ai.duagenai.design.feature.agents.ui.AgentsViewModel",
            "feature/agentprofile/navigation/AgentProfileEntries.kt -> ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel",
            "feature/agentprofile/navigation/AgentProfileEntries.kt -> ai.duagenai.design.feature.home.ui.HomeViewModel",
            "feature/agentprofile/navigation/AgentProfileEntries.kt -> ai.duagenai.design.feature.settings.ui.SettingsViewModel",
            "feature/agents/navigation/AgentsEntries.kt -> ai.duagenai.design.feature.agentcatalog.ui.AgentTeamsPane",
            "feature/artifacts/navigation/ArtifactsEntries.kt -> ai.duagenai.design.feature.memory.ui.MemoryViewModel",
            "feature/artifacts/ui/ArtifactRevisionSheet.kt -> ai.duagenai.design.feature.chat.ui.ChatMarkdown",
            "feature/artifacts/ui/ArtifactsScreen.kt -> ai.duagenai.design.feature.agentprofile.ui.matches",
            "feature/artifacts/ui/ArtifactsScreen.kt -> ai.duagenai.design.feature.search.ui.matches",
            "feature/chat/navigation/ChatEntries.kt -> ai.duagenai.design.feature.agentprofile.ui.isAgentChatId",
            "feature/chat/navigation/ChatEntries.kt -> ai.duagenai.design.feature.agentprofile.ui.isGroupChatId",
            "feature/chat/navigation/ChatEntries.kt -> ai.duagenai.design.feature.agents.ui.AgentsTab",
            "feature/chat/navigation/ChatEntries.kt -> ai.duagenai.design.feature.agents.ui.AgentsViewModel",
            "feature/chat/navigation/ChatEntries.kt -> ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel",
            "feature/chat/navigation/ChatEntries.kt -> ai.duagenai.design.feature.home.ui.HomeTab",
            "feature/chat/navigation/ChatEntries.kt -> ai.duagenai.design.feature.home.ui.HomeViewModel",
            "feature/chat/navigation/ChatEntries.kt -> ai.duagenai.design.feature.memory.ui.MemoryViewModel",
            "feature/chat/navigation/ChatEntries.kt -> ai.duagenai.design.feature.nextactions.ui.NextActionDue",
            "feature/chat/navigation/ChatEntries.kt -> ai.duagenai.design.feature.nextactions.ui.nextActionsFromMemoryBody",
            "feature/chat/navigation/ChatEntries.kt -> ai.duagenai.design.feature.settings.ui.SettingsViewModel",
            "feature/chat/ui/ChatAttachmentIo.kt -> ai.duagenai.design.feature.voice.ui.AudioNotePlayer",
            "feature/chat/ui/ChatAttachmentIo.kt -> ai.duagenai.design.feature.voice.ui.AudioNoteRecorder",
            "feature/create/navigation/CreateEntries.kt -> ai.duagenai.design.feature.home.ui.HomeTab",
            "feature/home/navigation/HomeEntries.kt -> ai.duagenai.design.feature.agents.ui.AgentsViewModel",
            "feature/home/navigation/HomeEntries.kt -> ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel",
            "feature/home/navigation/HomeEntries.kt -> ai.duagenai.design.feature.settings.ui.SettingsViewModel",
            "feature/make/navigation/MakeEntries.kt -> ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel",
            "feature/me/navigation/MeEntries.kt -> ai.duagenai.design.feature.settings.ui.SettingsViewModel",
            "feature/me/navigation/ProfileListEntries.kt -> ai.duagenai.design.feature.agents.ui.AgentsViewModel",
            "feature/me/navigation/ProfileListEntries.kt -> ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel",
            "feature/me/navigation/ProfileListEntries.kt -> ai.duagenai.design.feature.home.ui.HomeViewModel",
            "feature/memory/ui/MemoryScreen.kt -> ai.duagenai.design.feature.agentprofile.ui.matches",
            "feature/memory/ui/MemoryScreen.kt -> ai.duagenai.design.feature.nextactions.ui.nextActionsFromMemoryBody",
            "feature/memory/ui/MemoryScreen.kt -> ai.duagenai.design.feature.search.ui.matches",
            "feature/nextactions/navigation/NextActionsEntries.kt -> ai.duagenai.design.feature.memory.ui.MemoryViewModel",
            "feature/nextactions/ui/NextActionsUiState.kt -> ai.duagenai.design.feature.memory.ui.MemoryUiState",
            "feature/notifications/navigation/NotificationsEntries.kt -> ai.duagenai.design.feature.home.ui.HomeViewModel",
            "feature/schedule/navigation/ScheduleEntries.kt -> ai.duagenai.design.feature.agents.ui.AgentsViewModel",
            "feature/schedule/navigation/ScheduleEntries.kt -> ai.duagenai.design.feature.agents.ui.AutomationsNotice",
            "feature/search/navigation/SearchEntries.kt -> ai.duagenai.design.feature.agents.ui.AgentsViewModel",
            "feature/search/navigation/SearchEntries.kt -> ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel",
            "feature/search/navigation/SearchEntries.kt -> ai.duagenai.design.feature.home.ui.HomeViewModel",
            "feature/search/navigation/SearchEntries.kt -> ai.duagenai.design.feature.memory.ui.MemoryViewModel",
            "feature/search/navigation/SearchEntries.kt -> ai.duagenai.design.feature.tasks.ui.taskStateLabel",
            "feature/search/ui/SearchScreen.kt -> ai.duagenai.design.feature.tasks.ui.TaskStateGlyph",
            "feature/settings/navigation/SettingsScreenEntries.kt -> ai.duagenai.design.feature.agents.ui.AgentsViewModel",
            "feature/settings/navigation/SettingsScreenEntries.kt -> ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel",
            "feature/settings/navigation/SettingsScreenEntries.kt -> ai.duagenai.design.feature.home.ui.HomeViewModel",
            "feature/settings/navigation/SettingsScreenEntries.kt -> ai.duagenai.design.feature.me.ui.profileAgentRows",
            "feature/settings/navigation/SettingsScreenEntries.kt -> ai.duagenai.design.feature.me.ui.profileArtifactRows",
            "feature/settings/navigation/SettingsScreenEntries.kt -> ai.duagenai.design.feature.me.ui.profileChatRows",
            "feature/settings/navigation/SettingsSectionsEntries.kt -> ai.duagenai.design.feature.agents.ui.AgentsViewModel",
            "feature/settings/ui/SettingsScreen.kt -> ai.duagenai.design.feature.login.ui.LoginRoute",
            "feature/tasks/ui/TaskDetailSheet.kt -> ai.duagenai.design.feature.chat.ui.ChatMarkdown",
            "feature/voice/navigation/VoiceEntries.kt -> ai.duagenai.design.feature.settings.ui.SettingsViewModel"
        )
    }
}
