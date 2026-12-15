package ai.duagenai.design.nav

import ai.duagenai.design.core.ui.DuaFeatures
import ai.duagenai.design.screens.AGENT_CHAT_ID
import ai.duagenai.design.screens.DUA_AI_TITLE
import ai.duagenai.design.screens.HomeMode
import ai.duagenai.design.screens.HomeTab
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Title of a new Dua thread started from Dua home's composer. */
const val DUA_THREAD_TITLE = "Dua"

/** Generates a fresh, never-reused chat id for a new Dua thread. */
fun newDuaChatId(): String = "dua-${java.util.UUID.randomUUID()}"

/** Tab ids for [DuaNavKey.AgentWorkspace]. */
object WorkspaceTabs {
    const val HUB = "hub"
    const val OVERVIEW = "overview"
    const val ARTIFACTS = "artifacts"
    const val API = "api"
    const val LIVE_SITES = "live_sites"
    const val MAIL = "mail"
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
    const val STORAGE = "storage"
    const val NOTIFICATIONS = "notifications"
    const val CONNECTORS = "connectors"
    const val ADD_CONNECTOR = "add_connector"
    const val RUNTIMES = "runtimes"
    const val LANGUAGE = "language"
    const val CHANNELS = "channels"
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
    @Serializable data object Agents : DuaNavKey
    @Serializable data object Discover : DuaNavKey
    @Serializable data object Memory : DuaNavKey
    @Serializable data object Artifacts : DuaNavKey
    @Serializable data object Me : DuaNavKey

    // Core dynamic templates
    @Serializable
    data class Chat(
        val chatId: String,
        val title: String = DUA_THREAD_TITLE,
        val initialMessage: String? = null,
        val highlightText: String? = null,
    ) : DuaNavKey

    @Serializable
    data class AgentWorkspace(
        val agentId: String = AGENT_CHAT_ID,
        val name: String = DUA_AI_TITLE,
        val tab: String = WorkspaceTabs.OVERVIEW,
    ) : DuaNavKey

    @Serializable
    data class ProfileList(val kind: String) : DuaNavKey

    @Serializable
    data class SettingsSection(val section: String) : DuaNavKey

    @Serializable
    data class Create(val kind: String) : DuaNavKey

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
    @Serializable data object FriendGroups : DuaNavKey
    @Serializable data object Friends : DuaNavKey
    @Serializable data object AgentCatalog : DuaNavKey
    @Serializable data object CreateAgent : DuaNavKey

    @Serializable
    data class SkillLibrary(val readOnly: Boolean = false) : DuaNavKey

    @Serializable
    data class AgentProfile(
        val agentId: String = AGENT_CHAT_ID,
        val name: String = DUA_AI_TITLE,
    ) : DuaNavKey

    @Serializable
    data class AgentConnectApp(
        val agentId: String = AGENT_CHAT_ID,
        val name: String = DUA_AI_TITLE,
    ) : DuaNavKey

    @Serializable
    data class AgentSettings(
        val agentId: String = AGENT_CHAT_ID,
        val name: String = DUA_AI_TITLE,
    ) : DuaNavKey

    @Serializable
    data class AgentNewGroup(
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
 * The dock tab [key] belongs to, or null when [key] is not one of the
 * four tab destinations. [DuaNavKey.Home] is shared by the Dua and Chats tabs;
 * this returns Chats and [DuaNavigator.selectedTab] picks Dua from the mode.
 */
internal fun homeTabFor(key: NavKey?): HomeTab? = when (key) {
    DuaNavKey.Home -> HomeTab.Chats
    DuaNavKey.Agents -> HomeTab.Managed
    DuaNavKey.Discover -> HomeTab.Discover
    DuaNavKey.Artifacts -> HomeTab.Space
    else -> null
}

/**
 * Drives the Navigation 3 [backStack] for tab switching, pushing, replacing,
 * and safe popping.
 */
class DuaNavigator(val backStack: NavBackStack<NavKey>) {

    val currentKey: NavKey?
        get() = backStack.lastOrNull()

    /**
     * The dock tab to highlight: Home is Dua or Chats depending on [mode], the
     * other tab screens map directly, and any other screen (Me) selects none.
     */
    fun selectedTab(mode: HomeMode): HomeTab? =
        if (currentKey == DuaNavKey.Home && mode == HomeMode.Dua) HomeTab.Dua else homeTabFor(currentKey)

    fun navigate(key: DuaNavKey, singleTop: Boolean = false) {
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
        val target = when (tab) {
            HomeTab.Dua, HomeTab.Chats -> {
                popToHome()
                return
            }
            HomeTab.Managed -> DuaNavKey.Agents
            // Discover stays a tab in the enum. While the flag is off the dock
            // hides it, and any caller still lands on the agent catalog.
            HomeTab.Discover ->
                if (DuaFeatures.discoverTab) DuaNavKey.Discover else DuaNavKey.AgentCatalog
            HomeTab.Space -> DuaNavKey.Artifacts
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

    fun openNewDuaChat(title: String = DUA_THREAD_TITLE, initialMessage: String? = null) {
        openChat(chatId = newDuaChatId(), title = title, initialMessage = initialMessage)
    }
}
