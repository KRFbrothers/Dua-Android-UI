package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.data.ChatTranscriptStore
import androidx.compose.ui.graphics.ImageBitmap
import java.util.ArrayList

/** The preview pictures of the staged photos among [chips], keyed by chip label. */
internal fun thumbnailsOf(
    attachments: Map<String, ChatAttachment>,
    chips: List<String>,
): Map<String, ImageBitmap> = chips.mapNotNull { chip -> attachments[chip]?.previewImage?.let { chip to it } }.toMap()

/**
 * The composer's staged file/media attachments and context chips, kept in step with the
 * thread's saved draft.
 *
 * Extracted from [ChatViewModel] without changing behavior.
 */
internal class ChatComposerDraft(
    private val chatId: String,
    private val transcriptStore: ChatTranscriptStore,
    private val saved: SavedValues,
    private val currentState: () -> ChatUiState,
    private val updateState: ((ChatUiState) -> ChatUiState) -> Unit,
) {
    /** Pending attachments keyed by their chip label in [ChatUiState.contextChips]. */
    private val pendingAttachments =
        LinkedHashMap<String, ChatAttachment>(
            transcriptStore.draftFor(chatId).pendingAttachments,
        )

    /** The staged attachments behind [chips], in chip order. */
    fun activeAttachments(chips: List<String>): List<ChatAttachment> = chips.mapNotNull { pendingAttachments[it] }

    fun clearPending() {
        pendingAttachments.clear()
    }

    /** Adds a Quick Actions context chip (Memory, Recall) once. */
    fun addContextChip(chip: String) {
        if (chip in currentState().contextChips) return
        setChips(currentState().contextChips + chip)
    }

    /** Adds or replaces a file/media attachment and its composer chip. Rejects oversized attachments. */
    fun addAttachment(attachment: ChatAttachment) {
        if (attachment.tooLarge) return
        val label = attachment.chipLabel.trim()
        if (label.isEmpty()) return
        pendingAttachments[label] = attachment
        val nextChips =
            if (label in currentState().contextChips) {
                currentState().contextChips
            } else {
                currentState().contextChips + label
            }
        setChips(nextChips)
    }

    fun removeContextChip(chip: String) {
        pendingAttachments.remove(chip)
        setChips(currentState().contextChips - chip)
    }

    /** The draft was cleared elsewhere: drop the staged attachments and the chips. */
    fun onDraftCleared() {
        pendingAttachments.clear()
        if (currentState().contextChips.isNotEmpty()) {
            saved[KEY_CHIPS] = ArrayList<String>()
            updateState { it.copy(contextChips = emptyList(), attachmentThumbnails = emptyMap()) }
        }
    }

    fun setChips(chips: List<String>) {
        saved[KEY_CHIPS] = ArrayList(chips)
        transcriptStore.setDraftAttachments(chatId, chips, pendingAttachments)
        updateState {
            it.copy(contextChips = chips, attachmentThumbnails = thumbnailsOf(pendingAttachments, chips))
        }
    }
}
