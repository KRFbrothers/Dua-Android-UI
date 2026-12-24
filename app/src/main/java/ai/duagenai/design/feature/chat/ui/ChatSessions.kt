package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.data.serverConversationId
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/**
 * Owns every thread's [ChatViewModel], so a reply goes on after its chat is
 * left (owner decision 24 Dec 2026: only Stop ends the work). The nav host keeps
 * one for the activity. A chat that is left with nothing to do closes at once.
 *
 * It lives in memory only: when Android ends the app, the work here ends too.
 */
class ChatSessions : ViewModel() {

    private class Session : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
        var openScreens = 0
        var chat: ChatViewModel? = null

        /** The account changed: nothing of this chat may go on once its last screen closes. */
        var endWhenLeft = false
    }

    private val sessions = LinkedHashMap<String, Session>()

    /**
     * The id to open [chatId] under. A new thread runs as `dua-<uuid>` while the
     * chat list knows it as `<uuid>`: opening the row must show the running reply.
     */
    fun liveChatId(chatId: String): String {
        if (chatId in sessions) return chatId
        val conversationId = serverConversationId(chatId) ?: return chatId
        return sessions.entries.firstOrNull { (_, session) ->
            session.openScreens == 0 && session.chat?.activeServerConversationId() == conversationId
        }?.key ?: chatId
    }

    /** A chat screen opened. Returns the owner of its [ChatViewModel]. */
    internal fun open(chatId: String): ViewModelStoreOwner =
        sessions.getOrPut(chatId) { Session() }.also { it.openScreens++ }

    internal fun attach(chatId: String, chat: ChatViewModel) {
        sessions[chatId]?.chat = chat
    }

    /** A chat screen was removed from the back stack. Unfinished work keeps the session until it ends. */
    internal fun leave(chatId: String) {
        val session = sessions[chatId] ?: return
        session.openScreens--
        if (session.openScreens > 0) return
        val chat = session.chat
        if (chat == null || session.endWhenLeft) {
            close(chatId, session)
            return
        }
        viewModelScope.launch {
            chat.awaitWork()
            if (session.openScreens == 0) close(chatId, session)
        }
    }

    /** Sign-out or another account: ends the work of every chat that is not on screen. */
    fun endAll() {
        sessions.toList().forEach { (chatId, session) ->
            session.endWhenLeft = true
            if (session.openScreens == 0) close(chatId, session)
        }
    }

    private fun close(chatId: String, session: Session) {
        if (sessions[chatId] !== session) return
        sessions.remove(chatId)
        session.viewModelStore.clear()
    }

    override fun onCleared() {
        val open = sessions.values.toList()
        sessions.clear()
        open.forEach { it.viewModelStore.clear() }
    }
}

/** One chat screen's hold on its session. It lives as long as the screen's back stack entry, rotation included. */
internal class ChatSessionLease(private val sessions: ChatSessions, private val chatId: String) : ViewModel() {
    val owner: ViewModelStoreOwner = sessions.open(chatId)

    override fun onCleared() {
        sessions.leave(chatId)
    }
}
