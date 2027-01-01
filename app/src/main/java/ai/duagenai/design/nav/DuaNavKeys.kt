package ai.duagenai.design.nav

import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.AGENT_CHAT_PREFIX
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.HomeTab
import ai.duagenai.design.feature.home.ui.HomeMode
import ai.duagenai.design.feature.home.ui.latestAgentChat
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Title of a new Dua thread started from Dua home's composer. */
const val DUA_THREAD_TITLE = "Dua"

/** Generates a fresh, never-reused chat id for a new Dua thread. */
fun newDuaChatId(): String = "dua-${java.util.UUID.randomUUID()}"

/** A fresh chat id for one more chat with one of the owner's agents. */
internal fun newAgentChatId(): String = "$AGENT_CHAT_PREFIX${java.util.UUID.randomUUID()}"

/** Tab ids for [DuaNavKey.AgentWorkspace]. */
object WorkspaceTabs {
    const val HUB = "hub"
    const val OVERVIEW = "overview"
    const val ARTIFACTS = "artifacts"
}

/** List kinds for [DuaNavKey.ProfileList]. */
object ProfileListKinds {
    const val CHATS = "chats"
    const val AGENTS = "agents"
    const val ARTIFACTS = "artifacts"
}

/** Sub-page sections for [DuaNavKey.SettingsSection]. */
object SettingsSections {
    const val APPEARANCE = "appearance"
    const val NOTIFICATIONS = "notifications"
    const val RUNTIMES = "runtimes"
    const val SKILLS = "skills"
}

/**
 * Type-safe Navigation 3 keys replacing the string routes in the previous
 * Nav2 graph. Every destination implements [NavKey] and is `@Serializable`
 * so `rememberNavBackStack` persists across configuration changes and process death.
 */
@Serializable
sealed interface DuaNavKey : NavKey {
    // Top-level tabs & root surfaces
    @Serializable data object Home : DuaNavKey

    @Serializable data object Hub : DuaNavKey

    @Serializable data object Agents : DuaNavKey

    /** Every chat with the owner's agents, from the History circle on Agents chats. */
    @Serializable data object ChatHistory : DuaNavKey

    /** The Agents list, where a tap starts a new chat with that agent. */
    @Serializable data object ChooseAgent : DuaNavKey

    @Serializable data object Memory : DuaNavKey

    @Serializable data object Artifacts : DuaNavKey

    /** Everything the agents made, opened from its card on the Memory tab. */
    @Serializable data object MyArtifacts : DuaNavKey

    @Serializable data object Me : DuaNavKey

    // Core dynamic templates
    @Serializable
    data class Chat(
        val chatId: String,
        val title: String = DUA_THREAD_TITLE,
        val initialMessage: String? = null,
        val highlightText: String? = null,
        /** Made by [DuaNavigator.openNewDuaChat]: nothing is saved yet, so nothing is awaited. */
        val isNew: Boolean = false,
        /** Made by [DuaNavigator.openAgentChat]: the owner's agent this new chat is with. */
        val agentId: String? = null,
    ) : DuaNavKey

    @Serializable
    data class AgentWorkspace(
        val agentId: String = AGENT_CHAT_ID,
        val name: String = DUA_AI_TITLE,
        val tab: String = WorkspaceTabs.OVERVIEW,
    ) : DuaNavKey

    @Serializable
    data class ProfileList(
        val kind: String,
    ) : DuaNavKey

    @Serializable
    data class SettingsSection(
        val section: String,
    ) : DuaNavKey

    @Serializable
    data class Create(
        val kind: String,
    ) : DuaNavKey

    // Focused destinations
    @Serializable data object Settings : DuaNavKey

    @Serializable data object Profile : DuaNavKey

    @Serializable data object AvatarPicker : DuaNavKey

    @Serializable data object VoiceLive : DuaNavKey

    @Serializable data object Search : DuaNavKey

    @Serializable data object Tasks : DuaNavKey

    @Serializable data object Make : DuaNavKey

    @Serializable data object Computers : DuaNavKey

    @Serializable data object Code : DuaNavKey

    @Serializable data object Schedule : DuaNavKey

    @Serializable data object Login : DuaNavKey

    @Serializable data object NotificationInbox : DuaNavKey

    @Serializable data object AgentCatalog : DuaNavKey

    @Serializable data object CreateAgent : DuaNavKey

    @Serializable
    data class SkillLibrary(
        val readOnly: Boolean = false,
    ) : DuaNavKey

    @Serializable
    data class AgentProfile(
        val agentId: String = AGENT_CHAT_ID,
        val name: String = DUA_AI_TITLE,
    ) : DuaNavKey

    @Serializable
    data class AgentSettings(
        val agentId: String = AGENT_CHAT_ID,
        val name: String = DUA_AI_TITLE,
    ) : DuaNavKey

    @Serializable
    data class MeetingNotes(
        val agentId: String = AGENT_CHAT_ID,
        val name: String = DUA_AI_TITLE,
    ) : DuaNavKey

    @Serializable
    data class NextActions(
        val agentId: String = AGENT_CHAT_ID,
        val name: String = DUA_AI_TITLE,
    ) : DuaNavKey
}

/**
 * The home tab [key] belongs to, or null when [key] is not one of the tab
 * destinations. Artifact and Memory are both Space destinations;
 * the Everything Hub and Tasks keep the dock with no tab lit;
 * Agents ([HomeTab.Managed]) opens from the Agents chats top bar.
 * [DuaNavKey.Home] is shared by Dua and Chats; [DuaNavigator.selectedTab]
 * picks Dua from the mode.
 */
internal fun homeTabFor(key: NavKey?): HomeTab? =
    when (key) {
        DuaNavKey.Home -> HomeTab.Chats
        DuaNavKey.Agents -> HomeTab.Managed
        DuaNavKey.Artifacts -> HomeTab.Space
        DuaNavKey.Memory -> HomeTab.Space
        DuaNavKey.Computers -> HomeTab.Computers
        else -> null
    }

/**
 * Drives the Navigation 3 [backStack] for tab switching, pushing, replacing,
 * and safe popping.
 */
class DuaNavigator(
    val backStack: NavBackStack<NavKey>,
) {
    val currentKey: NavKey?
        get() = backStack.lastOrNull()

    /**
     * The dock tab to highlight: Home is Dua or Chats depending on [mode], the
     * other tab screens map directly, and any other screen (Me) selects none.
     */
    fun selectedTab(mode: HomeMode): HomeTab? =
        if (currentKey == DuaNavKey.Home && mode == HomeMode.Dua) HomeTab.Dua else homeTabFor(currentKey)

    fun navigate(
        key: DuaNavKey,
        singleTop: Boolean = false,
    ) {
        if (singleTop && backStack.lastOrNull() == key) return
        backStack.add(key)
    }

    fun popBack() {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }

    fun popToHome() {
        while (backStack.size > 1 && backStack.last() != DuaNavKey.Home) {
            backStack.removeLastOrNull()
        }
    }

    fun resetToHome() {
        backStack.clear()
        backStack.add(DuaNavKey.Home)
    }

    fun replaceTop(key: DuaNavKey) {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
        backStack.add(key)
    }

    /**
     * Bottom-dock navigation: Dua and Chats pop back to Home (the caller sets the
     * mode that tells them apart); any other tab replaces whatever sits above
     * Home so tabs never stack and Back returns Home.
     */
    fun navigateToTab(tab: HomeTab) {
        val target =
            when (tab) {
                HomeTab.Dua, HomeTab.Chats -> {
                    popToHome()
                    return
                }

                HomeTab.Managed -> {
                    DuaNavKey.Agents
                }

                HomeTab.Space -> {
                    DuaNavKey.Artifacts
                }

                HomeTab.Computers -> {
                    DuaNavKey.Computers
                }
            }
        if (backStack.lastOrNull() == target) return
        popToHome()
        backStack.add(target)
    }

    fun openArtifacts() {
        val index = backStack.indexOfLast { it == DuaNavKey.Artifacts }
        if (index >= 0) {
            while (backStack.size - 1 > index) {
                backStack.removeLastOrNull()
            }
        } else {
            navigate(DuaNavKey.Artifacts, singleTop = true)
        }
    }

    fun openChat(
        chatId: String,
        title: String,
        initialMessage: String? = null,
        highlightText: String? = null,
    ) {
        navigate(
            DuaNavKey.Chat(
                chatId = chatId,
                title = title,
                initialMessage = initialMessage?.takeIf { it.isNotBlank() },
                highlightText = highlightText?.takeIf { it.isNotBlank() },
            ),
        )
    }

    /**
     * Opens the newest of [conversations] with one of the owner's agents, or a new chat when there is none yet or
     * [startNew] asks for one. The official agent has one thread of its own, so it opens as before.
     */
    internal fun openAgentChat(
        agentId: String,
        title: String,
        conversations: List<ConversationItem>,
        startNew: Boolean = false,
    ) {
        if (isOfficialAgentId(agentId)) {
            openChat(agentId, title)
            return
        }
        val newest = if (startNew) null else latestAgentChat(conversations, agentId)
        if (newest != null) {
            openChat(newest.id, title)
        } else {
            navigate(DuaNavKey.Chat(chatId = newAgentChatId(), title = title, isNew = true, agentId = agentId))
        }
    }

    fun openNewDuaChat(
        title: String = DUA_THREAD_TITLE,
        initialMessage: String? = null,
    ) {
        navigate(
            DuaNavKey.Chat(
                chatId = newDuaChatId(),
                title = title,
                initialMessage = initialMessage?.takeIf { it.isNotBlank() },
                isNew = true,
            ),
        )
    }
}
