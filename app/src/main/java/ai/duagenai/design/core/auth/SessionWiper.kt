package ai.duagenai.design.core.auth

import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.SettingsRepository
import ai.duagenai.design.core.di.appSettingsStore
import ai.duagenai.design.nav.clearAccountLocalUiState
import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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
        chatSessions: ChatSessionEnder? = null,
        clearToken: Boolean = true,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) = withContext(ioDispatcher) {
        val appContext = context.applicationContext ?: context
        if (clearToken) {
            runSafe { TokenStore.clearEncryptedToken(appContext, ioDispatcher) }
        }
        val resolvedSettings =
            settingsStore
                ?: appContext.appSettingsStore()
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

/**
 * Ends the chat work that must not continue after sign-out or an account switch.
 * Implemented by the chat feature's `ChatSessions`, so `core/` does not import `feature/`.
 */
fun interface ChatSessionEnder {
    fun endAll()
}

/** Subdirectory under `context.cacheDir` exposed by `res/xml/file_paths.xml` for camera captures. */
internal const val CAMERA_CAPTURE_DIR = "camera"

/** Photos the owner attached, kept only on this phone: the server saves a message's text, not its photo. */
internal const val SENT_PHOTO_DIR = "sent_photos"

/** Removes every kept photo, for sign-out. */
internal fun clearSentPhotos(cacheDir: File) {
    File(cacheDir, SENT_PHOTO_DIR).deleteRecursively()
}

/** Decoded card images by artifact (file path or link), so scrolling back does not download again. */
internal val thumbnailCache = LruCache<String, ImageBitmap>(48)

/** Evicts all decoded artifact thumbnails from memory (called on sign-out or account switch). */
internal fun clearArtifactThumbnailCache() {
    thumbnailCache.evictAll()
}

internal fun putArtifactThumbnailForTest(
    key: String,
    bitmap: ImageBitmap,
) {
    thumbnailCache.put(key, bitmap)
}

internal fun artifactThumbnailCacheSizeForTest(): Int = thumbnailCache.size()
