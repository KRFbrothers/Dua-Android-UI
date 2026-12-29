package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.data.RemoteFilesDataSource
import ai.duagenai.design.core.data.safeChatErrorMessage
import ai.duagenai.design.core.network.ApiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Owns `.m4a` voice note upload, server transcription, uploaded-audio metadata caching, and
 * resolving local or signed remote audio playback sources.
 *
 * Extracted from [ChatViewModel] without changing behavior or cancellation semantics.
 */
internal class ChatVoiceNotes(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val filesDataSource: RemoteFilesDataSource,
    private val strings: ChatStrings,
    private val sessionToken: () -> String?,
    private val isStreaming: () -> Boolean,
    private val isVoiceNoteUploading: () -> Boolean,
    private val isTranscribing: (String) -> Boolean,
    private val updateState: ((ChatUiState) -> ChatUiState) -> Unit,
    private val showSnackbar: (String) -> Unit,
    private val onLaunchVoiceReply: (turnText: String, skills: Set<String>, userAudioPath: String) -> Unit,
) {
    /** A voice note being uploaded; its turn is sent when it ends. */
    private var voiceNoteJob: Job? = null

    /** Maps local audio paths to uploaded `(bucketPath, mimeType, sizeBytes)` for transcription and playback. */
    private val uploadedAudioMeta = HashMap<String, Triple<String, String, Long>>()

    /** Active upload job so [ChatViewModel.awaitWork] can wait before closing a left thread. */
    val activeJob: Job? get() = voiceNoteJob

    /** Uploads a recorded `.m4a` voice note via `/api/files/sign` + `/api/files/transcribe` and sends the turn. */
    fun sendVoiceNote(
        localPath: String,
        fileName: String,
        bytes: ByteArray,
        skills: Set<String>,
        transcribeFailedMsg: String,
    ): Boolean {
        if (isStreaming() || isVoiceNoteUploading()) {
            val busyMsg = strings.voiceNoteBusy.ifEmpty { transcribeFailedMsg }
            if (busyMsg.isNotEmpty()) showSnackbar(busyMsg)
            return false
        }
        if (bytes.isEmpty()) {
            if (transcribeFailedMsg.isNotEmpty()) showSnackbar(transcribeFailedMsg)
            return false
        }
        if (sessionToken() == null) {
            onLaunchVoiceReply("[Voice note]", skills, localPath)
            return true
        }
        updateState { it.copy(voiceNoteUploading = true) }
        voiceNoteJob =
            scope.launch {
                var transcript = ""
                try {
                    val signed =
                        withContext(ioDispatcher) {
                            val s = filesDataSource.signUpload(fileName, "audio/mp4", bytes.size.toLong())
                            filesDataSource.uploadSignedBytes(s.uploadUrl, s.headers, bytes)
                            s
                        }
                    uploadedAudioMeta[localPath] = Triple(signed.path, signed.mimeType, bytes.size.toLong())
                    transcript =
                        runCatching {
                            withContext(ioDispatcher) {
                                filesDataSource
                                    .transcribeAudio(signed.path, fileName, signed.mimeType, bytes.size.toLong())
                            }
                        }.getOrDefault("")
                    if (transcript.isNotBlank()) {
                        updateState { it.copy(audioTranscripts = it.audioTranscripts + (localPath to transcript)) }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (transcribeFailedMsg.isNotEmpty()) showSnackbar(transcribeFailedMsg)
                } finally {
                    updateState { it.copy(voiceNoteUploading = false) }
                }
                val turnText = if (transcript.isNotBlank()) "[Voice note]\n$transcript" else "[Voice note]"
                onLaunchVoiceReply(turnText, skills, localPath)
            }
        return true
    }

    /** Calls `POST /api/files/transcribe` for a previously recorded voice note. */
    fun transcribeVoiceNote(
        audioPath: String,
        failedMessage: String,
    ) {
        if (isTranscribing(audioPath) || sessionToken() == null) return
        updateState { it.copy(transcribingAudioPaths = it.transcribingAudioPaths + audioPath) }
        scope.launch {
            try {
                val meta =
                    uploadedAudioMeta[audioPath] ?: run {
                        val file = File(audioPath)
                        val bytes =
                            withContext(ioDispatcher) { if (file.exists()) file.readBytes() else null }
                                ?: throw ApiError.forMalformedResponse("Audio transcription")
                        val signed =
                            withContext(ioDispatcher) {
                                val s =
                                    filesDataSource.signUpload(
                                        file.name.ifBlank { "voice_note.m4a" },
                                        "audio/mp4",
                                        bytes.size.toLong(),
                                    )
                                filesDataSource.uploadSignedBytes(s.uploadUrl, s.headers, bytes)
                                s
                            }
                        Triple(signed.path, signed.mimeType, bytes.size.toLong()).also {
                            uploadedAudioMeta[audioPath] = it
                        }
                    }
                val transcript =
                    withContext(ioDispatcher) {
                        filesDataSource.transcribeAudio(meta.first, "voice_note.m4a", meta.second, meta.third)
                    }
                if (transcript.isNotBlank()) {
                    updateState { it.copy(audioTranscripts = it.audioTranscripts + (audioPath to transcript)) }
                } else {
                    showSnackbar(failedMessage)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: failedMessage
                showSnackbar(msg)
            } finally {
                updateState { it.copy(transcribingAudioPaths = it.transcribingAudioPaths - audioPath) }
            }
        }
    }

    /** Resolves a local file path or a remote signed audio URL for MediaPlayer playback. */
    suspend fun resolvePlayableAudioSource(audioPath: String): String? {
        val localPath =
            withContext(ioDispatcher) {
                val local = File(audioPath)
                if (local.exists() && local.length() > 0L) local.absolutePath else null
            }
        if (localPath != null) return localPath
        val bucketPath = uploadedAudioMeta[audioPath]?.first ?: audioPath
        if (sessionToken() == null || !bucketPath.contains('/')) return null
        return runCatching { withContext(ioDispatcher) { filesDataSource.signedDownloadUrl(bucketPath) } }.getOrNull()
    }
}
