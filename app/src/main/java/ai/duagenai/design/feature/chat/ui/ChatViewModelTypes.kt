package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.model.SavedMessage
import androidx.lifecycle.SavedStateHandle

/** Saved-state key of the composer's context chips. */
internal const val KEY_CHIPS = "chat_context_chips"

/**
 * Which thread a [ChatViewModel] serves. Fixed for the ViewModel's life except
 * the fields [ChatViewModel.updateArgs] refreshes.
 *
 * @param seed the messages a thread starts with; previews only. Ignored when
 *   [initialMessage] is set (a new thread starts empty).
 * @param isNewThread the app just made this thread, so an empty one is really
 *   empty: its history check shows no loading or error.
 * @param agentId the owner's agent an `agent_<uuid>` chat is with.
 */
data class ChatArgs(
    val chatId: String,
    val chatTitle: String,
    val isGroup: Boolean = false,
    val isDuaAiConversation: Boolean = false,
    val conversationId: String? = null,
    val initialMessage: String? = null,
    val seed: List<SavedMessage> = emptyList(),
    val isNewThread: Boolean = false,
    val agentId: String? = null,
)

/**
 * The user-facing sentences the ViewModel needs, resolved from `strings.xml`
 * by the route (a ViewModel holds no `Context`). Nothing here is a literal.
 */
data class ChatStrings(
    val timeout: String,
    val emptyReply: String,
    val interrupted: String,
    val replyFailed: String,
    val defaultConversationTitle: String,
    val actionFailed: String = "",
    /** The Memory and Recall chip labels, as the composer shows them (`quick_actions_memory` / `_recall`). */
    val memoryChip: String = "",
    val recallChip: String = "",
    /** Snackbars after a "Save to Memory?" card's Save. */
    val memorySaved: String = "",
    val memorySaveFailed: String = "",
    val liveUpdateComplete: String = "",
    val liveUpdateStopped: String = "",
    val liveUpdateFailed: String = "",
    val feedbackSaved: String = "",
    val feedbackFailed: String = "",
    val taskCreated: String = "",
    val taskFailed: String = "",
    /** Create task was refused before a request: another plan is being made, or the text is too long. */
    val taskPlanBusy: String = "",
    val taskTooLong: String = "",
    val voiceNoteBusy: String = "",
    /** Shown when a message is sent while signed out (no fake agent reply). */
    val signInRequired: String = "",
    val teamStepDone: String = "",
    val teamStepFailed: String = "",
    val teamStepSkipped: String = "",
)

/**
 * Bridge between [ChatViewModel] and Android OS Live Updates so ViewModels stay
 * decoupled from `Context` and `NotificationManager`.
 */
interface AgentLiveUpdateHandler {
    fun isAppInBackground(): Boolean

    fun postLiveUpdate(
        runId: String,
        agentName: String,
        stageLabel: String,
        progressPercent: Int,
        isComplete: Boolean,
        agentId: String?,
        chatId: String?,
    )
}

/** [SavedStateHandle] when there is one, else an in-memory map. */
internal class SavedValues(
    private val handle: SavedStateHandle?,
) {
    private val local = HashMap<String, Any?>()

    @Suppress("UNCHECKED_CAST")
    operator fun <T> get(key: String): T? = if (handle != null) handle[key] else local[key] as T?

    operator fun <T> set(
        key: String,
        value: T?,
    ) {
        if (handle != null) handle[key] = value else local[key] = value
    }
}
