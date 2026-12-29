package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.auth.ChatSessionEnder
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.hasDefaultChatTitle
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.data.serverConversationId
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.SavedMessage
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What a floating chat is doing. The order is the order of the cards: what waits for the owner comes first. */
enum class FloatingChatStatus {
    NeedsYou,
    Failed,
    Working,
    Ready,
    ;

    /** There is work that Stop can end. */
    val isRunning: Boolean get() = this == NeedsYou || this == Working
}

/** One chat that was left before its work was done, for its floating card. [text] is its last message. */
@Immutable
data class FloatingChat(
    val chatId: String,
    val conversationId: String?,
    val title: String,
    val status: FloatingChatStatus,
    val text: String,
    /** The owner's last message. */
    val question: String = "",
    /** The step the chat shows while no word of the answer is there; empty before the first step, else null. */
    val progress: String? = null,
) {
    /** What the card calls the chat: many are all saved as "Dua", so those go by their question. */
    val name: String
        get() = if (hasDefaultChatTitle(title)) question.ifBlank { shownChatTitle(title) } else title
}

/** Indexes non-blank conversation titles by conversation id for O(1) floating chat lookup. */
internal fun List<ConversationItem>.conversationTitleIndex(): Map<String, String> {
    if (isEmpty()) return emptyMap()
    val titles = HashMap<String, String>(size)
    for (conversation in this) {
        if (conversation.title.isNotBlank() && conversation.id !in titles) {
            titles[conversation.id] = conversation.title
        }
    }
    return titles
}

/** A saved chat carries the name the chat list gives it: every new one starts as "Dua Gen AI". */
internal fun List<FloatingChat>.withConversationTitles(titlesById: Map<String, String>): List<FloatingChat> {
    if (isEmpty() || titlesById.isEmpty()) return this
    return map { chat ->
        val name = serverConversationId(chat.chatId)?.let(titlesById::get)
        if (name.isNullOrBlank()) chat else chat.copy(title = name)
    }
}

/** A saved chat carries the name the chat list gives it: every new one starts as "Dua Gen AI". */
internal fun List<FloatingChat>.withConversationTitles(conversations: List<ConversationItem>): List<FloatingChat> =
    withConversationTitles(conversations.conversationTitleIndex())

/**
 * Owns every thread's [ChatViewModel], so a reply goes on after its chat is
 * left (owner decision 24 Dec 2026: only Stop ends the work). The nav host keeps
 * one for the activity. A chat that is left with nothing to do closes at once.
 *
 * It lives in memory only: when Android ends the app, the work here ends too.
 */
class ChatSessions :
    ViewModel(),
    ChatSessionEnder {
    private class Session : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
        var openScreens = 0
        var chat: ChatViewModel? = null

        /** Keep this session warm in memory when left idle (used for the primary Everything chat). */
        var retainWhenIdle = false

        /** The account changed: nothing of this chat may go on once its last screen closes. */
        var endWhenLeft = false
    }

    private val sessions = LinkedHashMap<String, Session>()

    /** A chat that was left: the live one while it works, then [result], what its card says until it is opened. */
    private data class LeftChat(
        val chatId: String,
        val chat: ChatViewModel?,
        /** An answer was on its way, so its end is news. */
        val awaitsAnswer: Boolean,
        val result: FloatingChat? = null,
    )

    private val leftChats = MutableStateFlow<List<LeftChat>>(emptyList())

    /** The floating cards, the most urgent first. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val floatingChats: StateFlow<List<FloatingChat>> =
        leftChats
            .flatMapLatest { left ->
                if (left.isEmpty()) {
                    flowOf(emptyList<FloatingChat>())
                } else {
                    combine(left.map { floatingChat(it) }) { chats -> chats.filterNotNull().sortedBy { it.status } }
                }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun floatingChat(left: LeftChat): Flow<FloatingChat?> {
        val chat = left.chat ?: return flowOf(left.result)
        return chat.uiState.map { floatingChat(left, chat, it) }.distinctUntilChanged()
    }

    private fun floatingChat(
        left: LeftChat,
        chat: ChatViewModel,
        state: ChatUiState,
    ): FloatingChat? {
        val status =
            when {
                state.isStreaming || state.voiceNoteUploading -> FloatingChatStatus.Working
                state.pendingApprovals.any { it.resolutionStatus == null } -> FloatingChatStatus.NeedsYou
                !left.awaitsAnswer -> return null
                state.showError -> FloatingChatStatus.Failed
                else -> FloatingChatStatus.Ready
            }
        val lastMessage =
            state.streamingMessage?.takeIf { it.text.isNotBlank() }
                ?: state.messages.lastOrNull { it.text.isNotBlank() }
        val answerStarted = lastMessage != null && lastMessage.who != SavedMessage.USER
        return FloatingChat(
            chatId = left.chatId,
            conversationId = chat.activeServerConversationId(),
            title = state.chatTitle,
            status = status,
            text = lastMessage?.text.orEmpty(),
            question =
                state.messages
                    .lastOrNull { it.who == SavedMessage.USER && it.text.isNotBlank() }
                    ?.let { chatPreviewText(it.text) }
                    .orEmpty(),
            progress = if (state.isStreaming && !answerStarted) state.progressStatus.orEmpty() else null,
        )
    }

    private fun removeCard(chatId: String) = leftChats.update { left -> left.filterNot { it.chatId == chatId } }

    /**
     * The id to open [chatId] under. A new thread runs as `dua-<uuid>` while the
     * chat list knows it as `<uuid>`: opening the row must show the running reply.
     */
    fun liveChatId(chatId: String): String {
        if (chatId in sessions) return chatId
        val conversationId = serverConversationId(chatId) ?: return chatId
        return sessions.entries
            .firstOrNull { (_, session) ->
                session.openScreens == 0 && session.chat?.activeServerConversationId() == conversationId
            }?.key ?: chatId
    }

    /** A chat screen opened. Returns the owner of its [ChatViewModel]. */
    internal fun open(
        chatId: String,
        retainWhenIdle: Boolean = false,
    ): ViewModelStoreOwner {
        val conversationId = serverConversationId(chatId)
        leftChats.update { left ->
            left.filterNot {
                it.chatId == chatId || (conversationId != null && it.result?.conversationId == conversationId)
            }
        }
        return sessions.getOrPut(chatId) { Session() }.also {
            it.openScreens++
            if (retainWhenIdle) it.retainWhenIdle = true
        }
    }

    internal fun attach(
        chatId: String,
        chat: ChatViewModel,
    ) {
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
        val state = chat.uiState.value
        val left = LeftChat(chatId, chat, awaitsAnswer = state.isStreaming || state.voiceNoteUploading)
        leftChats.update { listOf(left) + it }
        viewModelScope.launch {
            chat.awaitWork()
            if (session.openScreens > 0 || sessions[chatId] !== session) return@launch
            leftChats.update { all ->
                all.mapNotNull {
                    if (it.chat !== chat) return@mapNotNull it
                    floatingChat(it, chat, chat.uiState.value)?.let { result -> it.copy(chat = null, result = result) }
                }
            }
            if (!session.retainWhenIdle || session.endWhenLeft) {
                close(chatId, session)
            }
        }
    }

    /** Stop on the card: ends the chat's work. What it wrote so far stays in the chat. */
    fun stop(chatId: String) {
        removeCard(chatId)
        val session = sessions[chatId] ?: return
        session.chat?.onStop()
        if (session.openScreens == 0 && (!session.retainWhenIdle || session.endWhenLeft)) {
            close(chatId, session)
        }
    }

    /** X on a finished chat's card. The chat itself stays. */
    fun dismiss(chatId: String) {
        leftChats.update { left ->
            // A live one is still closing down: it only loses its card.
            left
                .filterNot { it.chatId == chatId && it.chat == null }
                .map { if (it.chatId == chatId) it.copy(awaitsAnswer = false) else it }
        }
    }

    /** The chat was cleared or deleted: its card and any retained idle session go, under either of its ids. */
    fun forget(chatId: String) {
        val conversationId = serverConversationId(chatId)
        floatingChats.value
            .filter { it.chatId == chatId || (conversationId != null && it.conversationId == conversationId) }
            .forEach { stop(it.chatId) }
        sessions.toList().forEach { (id, session) ->
            val matches =
                id == chatId ||
                    (
                        conversationId != null &&
                            (
                                serverConversationId(id) == conversationId ||
                                    session.chat?.activeServerConversationId() == conversationId
                            )
                    )
            if (matches) {
                removeCard(id)
                session.chat?.onStop()
                session.retainWhenIdle = false
                session.endWhenLeft = true
                if (session.openScreens == 0) close(id, session)
            }
        }
    }

    /** Sign-out or another account: ends the work of every chat that is not on screen. */
    override fun endAll() {
        leftChats.value = emptyList()
        sessions.toList().forEach { (chatId, session) ->
            session.retainWhenIdle = false
            session.endWhenLeft = true
            if (session.openScreens == 0) close(chatId, session)
        }
    }

    private fun close(
        chatId: String,
        session: Session,
    ) {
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
internal class ChatSessionLease(
    private val sessions: ChatSessions,
    private val chatId: String,
    retainWhenIdle: Boolean = false,
) : ViewModel() {
    val owner: ViewModelStoreOwner = sessions.open(chatId, retainWhenIdle)

    override fun onCleared() {
        sessions.leave(chatId)
    }
}
