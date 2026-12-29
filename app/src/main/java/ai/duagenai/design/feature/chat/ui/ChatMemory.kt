package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.data.MemoryPageRules
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.SpaceSaveEvents
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.model.MemoryItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Owns chat memory-card saving/dismissing, Space save chips, and composer memory attachment.
 *
 * Extracted from [ChatViewModel] without changing behavior or state transitions.
 */
internal class ChatMemory(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val saveMemory: suspend (fact: String) -> Unit,
    private val memoryRepository: MemoryRepository?,
    private val strings: ChatStrings,
    private val sessionToken: () -> String?,
    private val currentState: () -> ChatUiState,
    private val updateState: ((ChatUiState) -> ChatUiState) -> Unit,
    private val showSnackbar: (String) -> Unit,
) {
    /** "Save to Memory?" card: saves [fact] through `POST /api/memories`, then drops the card. */
    fun saveMemoryFact(fact: String) {
        val snapshot = currentState()
        if (fact !in snapshot.pendingMemoryFacts || fact in snapshot.savingMemoryFacts) return
        updateState { it.copy(savingMemoryFacts = it.savingMemoryFacts + fact) }
        scope.launch {
            val saved =
                try {
                    saveToMemory(fact)
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
            updateState { state ->
                state.copy(
                    pendingMemoryFacts = if (saved) state.pendingMemoryFacts - fact else state.pendingMemoryFacts,
                    savingMemoryFacts = state.savingMemoryFacts - fact,
                )
            }
            val message = if (saved) strings.memorySaved else strings.memorySaveFailed
            if (message.isNotEmpty()) showSnackbar(message)
        }
    }

    /** "Save to Memory" action from a reply's More sheet: saves [text] through `POST /api/memories`. */
    fun saveMessageToMemory(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (sessionToken() == null) {
            if (strings.signInRequired.isNotEmpty()) showSnackbar(strings.signInRequired)
            return
        }
        scope.launch {
            val saved =
                try {
                    saveToMemory(trimmed)
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
            val message = if (saved) strings.memorySaved else strings.memorySaveFailed
            if (message.isNotEmpty()) showSnackbar(message)
        }
    }

    /**
     * Dua AI already saved something to Space in this reply: show its "Saved to
     * Artifacts/Memory" chip once (by id). A "Save to Memory?" card for the same
     * fact is dropped, so one save never asks twice.
     */
    fun addSpaceSave(saved: SpaceSavedEvent) {
        // The newest canvas becomes the chat's context header.
        if (saved.target == SpaceSavedEvent.Target.Artifact) updateState { it.copy(contextCanvas = saved) }
        updateState { state ->
            if (state.spaceSaves.any { it.target == saved.target && it.id == saved.id }) {
                state
            } else {
                val title = saved.title.trim()
                state.copy(
                    spaceSaves = state.spaceSaves + saved,
                    pendingMemoryFacts =
                        if (saved.target == SpaceSavedEvent.Target.Memory && title.isNotEmpty()) {
                            state.pendingMemoryFacts.filterNot { it.trim().equals(title, ignoreCase = true) }
                        } else {
                            state.pendingMemoryFacts
                        },
                )
            }
        }
    }

    /** "Save to Memory?" card: Not now. Nothing is saved. */
    fun dismissMemoryFact(fact: String) {
        updateState { it.copy(pendingMemoryFacts = it.pendingMemoryFacts - fact) }
    }

    /** Ensures loaded memories are populated when the user opens Attach Memory. */
    fun loadAvailableMemories() {
        val repo = memoryRepository ?: return
        if (sessionToken() == null) return
        scope.launch {
            runCatching { repo.load(showLoading = false) }
        }
    }

    /** Attaches or updates [memory] in the pending composer memory list. */
    fun attachMemory(memory: MemoryItem) {
        updateState { state ->
            if (state.attachedMemories.any { it.id == memory.id } || state.attachedMemories.size >= 10) {
                state
            } else {
                state.copy(attachedMemories = state.attachedMemories + memory)
            }
        }
    }

    /** Removes an attached memory pill by id before sending. */
    fun detachMemory(memoryId: String) {
        updateState { state ->
            state.copy(attachedMemories = state.attachedMemories.filterNot { it.id == memoryId })
        }
    }

    /** Saves [text], then tells the shared Memory list to reload, so the new memory shows there at once. */
    private suspend fun saveToMemory(text: String) {
        withContext(ioDispatcher) { saveMemory(text) }
        SpaceSaveEvents.emit(SpaceSavedEvent(SpaceSavedEvent.Target.Memory, id = ""))
    }
}

/** Dua-Backend's limits: a memory's title and summary (`artifacts-memories.mjs`). */
private const val MEMORY_TITLE_MAX = 200
private const val MEMORY_SUMMARY_MAX = 2000

/**
 * The memory row a confirmed "Save to Memory?" fact becomes: the same shape as
 * Dua-Backend's auto-extracted memories (`mem_` id, category `fact`, global). Title
 * and summary are plain text, and the only parts Dua reads back in a chat. A longer or formatted
 * text, such as a whole reply, is also kept as it was written on the memory's page.
 */
internal fun memoryItemFromFact(fact: String): MemoryItem {
    val full = fact.trim()
    val plain = chatPreviewText(full).ifBlank { full }
    val title = plain.take(MEMORY_TITLE_MAX)
    return MemoryItem(
        id =
            "mem_" +
                UUID
                    .randomUUID()
                    .toString()
                    .replace("-", "")
                    .take(20),
        title = title,
        summary = plain.take(MEMORY_SUMMARY_MAX),
        timestamp = "Just now",
        category = "fact",
        body = if (full != title) full.take(MemoryPageRules.BODY_MAX) else "",
    )
}

internal fun formatAttachedMemories(memories: List<MemoryItem>): String? {
    if (memories.isEmpty()) return null
    return memories
        .joinToString("\n") { item ->
            val detail =
                item.summary
                    .ifBlank { item.body }
                    .trim()
                    .take(200)
            if (detail.isNotBlank() && !detail.equals(item.title, ignoreCase = true)) {
                "- [${item.category}] ${item.title}: $detail"
            } else {
                "- [${item.category}] ${item.title}"
            }
        }.take(2800)
        .takeIf { it.isNotBlank() }
}
