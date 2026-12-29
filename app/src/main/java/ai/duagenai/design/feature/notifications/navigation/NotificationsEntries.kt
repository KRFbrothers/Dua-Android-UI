package ai.duagenai.design.feature.notifications.navigation

import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.data.serverConversationId
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.NotificationItem
import ai.duagenai.design.core.ui.SharedConversations
import ai.duagenai.design.feature.notifications.ui.NotificationsRoute
import ai.duagenai.design.feature.notifications.ui.NotificationsViewModel
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope

/** Registers the NotificationInbox entry (moved unchanged from `nav/SettingsEntries.kt`). */
internal fun EntryProviderScope<NavKey>.notificationsEntries(
    accountDataSource: RemoteAccountDataSource,
    navigator: DuaNavigator,
    homeViewModel: SharedConversations,
    /** The nav host's scope: a row's read call must finish after the tap leaves the inbox. */
    scope: CoroutineScope,
) {
    entry<DuaNavKey.NotificationInbox> {
        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
        val notificationsViewModel: NotificationsViewModel =
            viewModel(factory = NotificationsViewModel.factory())
        NotificationsRoute(
            viewModel = notificationsViewModel,
            load = accountDataSource::fetchNotifications,
            markRead = accountDataSource::markNotificationRead,
            onBack = navigator::popBack,
            openAction = { item ->
                notificationChat(item, homeState.conversations)?.let { chat -> { navigator.navigate(chat) } }
            },
            markScope = scope,
        )
    }
}

/**
 * The chat [item] belongs to, or null when it names none. A Dua AI conversation opens as its
 * `dua-<id>` thread, as in [ai.duagenai.design.core.notifications.notificationNavTarget]; another
 * agent's opens by its own id, as in the Agents chats list.
 */
internal fun notificationChat(
    item: NotificationItem,
    conversations: List<ConversationItem>,
): DuaNavKey.Chat? {
    val id = item.conversationId?.takeIf { serverConversationId(it) == it } ?: return null
    val title = conversations.firstOrNull { it.id == id }?.title.orEmpty()
    return if (isOfficialAgentId(item.agentId)) {
        DuaNavKey.Chat(chatId = "dua-$id", title = title.ifBlank { DUA_THREAD_TITLE })
    } else {
        // A blank title shows the chat screen's default one.
        DuaNavKey.Chat(chatId = id, title = title)
    }
}
