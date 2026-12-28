package ai.duagenai.design.core.auth

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.SettingsRepository
import ai.duagenai.design.core.data.SettingsStore
import ai.duagenai.design.feature.artifacts.ui.clearArtifactThumbnailCache
import ai.duagenai.design.feature.chat.ui.CAMERA_CAPTURE_DIR
import ai.duagenai.design.feature.chat.ui.ChatSessions
import ai.duagenai.design.feature.chat.ui.clearSentPhotos
import ai.duagenai.design.nav.clearAccountLocalUiState
import android.content.Context
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Shared coordinator that wipes all account-scoped local state on sign-out,
 * permanent account deletion, or account switch (`sessionKey` change).
 *
 * Device-level preferences (`theme_mode`, `onboarding_done`, OS notification
 * switches) are preserved. Every step is idempotent and exception-safe so a
 * partial I/O error never blocks token removal or DataStore cleanup;
 * [CancellationException] is always re-thrown.
 */
object SessionWiper {
    private const val VOICE_NOTE_PREFIX = "voice_note_"
    private const val VOICE_NOTE_SUFFIX = ".m4a"

    suspend fun clearLocalAccountData(
        context: Context,
        settingsStore: SettingsRepository? = null,
        transcriptStore: ChatTranscriptStore? = null,
        chatSessions: ChatSessions? = null,
        clearToken: Boolean = true,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    ) = withContext(ioDispatcher) {
        val appContext = context.applicationContext ?: context
        if (clearToken) {
            runSafe { TokenStore.clearEncryptedToken(appContext, ioDispatcher) }
        }
        val resolvedSettings = settingsStore
            ?: (appContext as? DuaGenAIApplication)?.containerOrNull?.settingsStore
            ?: SettingsStore(appContext)
        runSafe { resolvedSettings.clearAccountData() }
        runSafe { transcriptStore?.clearAll() }
        runSafe { chatSessions?.endAll() }
        runSafe { clearAccountLocalUiState(appContext) }
        runSafe { clearCacheMedia(appContext.cacheDir) }
        runSafe { clearArtifactThumbnailCache() }
    }

    internal fun clearCacheMedia(cacheDir: File) {
        runCatching { clearSentPhotos(cacheDir) }
        runCatching { File(cacheDir, CAMERA_CAPTURE_DIR).deleteRecursively() }
        runCatching {
            cacheDir.listFiles()?.forEach { file ->
                if (file.isFile &&
                    file.name.startsWith(VOICE_NOTE_PREFIX) &&
                    file.name.endsWith(VOICE_NOTE_SUFFIX)
                ) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    private suspend inline fun runSafe(crossinline block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Continue wiping remaining stores on partial I/O failure.
        }
    }
}
