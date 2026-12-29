package ai.duagenai.design.core.auth

import ai.duagenai.design.BuildConfig
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.coroutines.cancellation.CancellationException

/** A Google ID token plus the raw nonce the backend needs to verify it. */
class GoogleIdTokenResult(
    val idToken: String,
    val rawNonce: String,
    /** The account's Google profile picture, if it has one. */
    val photoUrl: String? = null,
)

/** Why Google sign-in stopped. [Cancelled] is the user closing the sheet, not an error. */
sealed class GoogleSignInException(
    message: String,
) : Exception(message) {
    class Cancelled : GoogleSignInException("Google sign-in cancelled")

    /** The phone has no Google account to offer. */
    class NoAccount : GoogleSignInException("No Google account on this device")

    class NotConfigured : GoogleSignInException("Google sign-in is not configured for this build")

    class Failed(
        cause: Throwable? = null,
    ) : GoogleSignInException("Google sign-in failed") {
        init {
            if (cause != null) initCause(cause)
        }
    }
}

/**
 * Native Google sign-in through Credential Manager.
 *
 * It asks Google for an ID token for [webClientId] and returns it with the
 * raw nonce. Google receives only the SHA-256 of the nonce, the backend
 * (`POST /api/account/google-token`) receives the raw one, and Supabase
 * checks that the two match. The token is never logged or stored here.
 */
object GoogleSignIn {
    /** The build's Web client ID; blank means Google sign-in is off. */
    val webClientId: String get() = BuildConfig.GOOGLE_WEB_CLIENT_ID

    val isConfigured: Boolean get() = webClientId.isNotBlank()

    /** A URL-safe nonce of 43 characters, inside the backend's 16 to 128 limit. */
    internal fun newRawNonce(): String {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    internal fun sha256Hex(value: String): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /**
     * Downloads the Google profile picture at [url] (256 px). Only https links
     * to googleusercontent.com are fetched. Returns null on any failure, so a
     * missing picture never blocks sign-in.
     */
    suspend fun downloadPhoto(url: String): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val sized = url.replace(Regex("=s\\d+(-c)?$"), "=s256-c")
                val uri = java.net.URI(sized)
                val host = uri.host.orEmpty()
                if (uri.scheme != "https" ||
                    !(host == "googleusercontent.com" || host.endsWith(".googleusercontent.com"))
                ) {
                    return@runCatching null
                }
                val connection =
                    (java.net.URL(sized).openConnection() as java.net.HttpURLConnection).apply {
                        connectTimeout = 8_000
                        readTimeout = 8_000
                        instanceFollowRedirects = false
                    }
                try {
                    if (connection.responseCode != 200) {
                        null
                    } else {
                        connection.inputStream.use { BitmapFactory.decodeStream(it) }
                    }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }

    /**
     * Shows Google's account sheet. [context] must be an Activity context so
     * the sheet can open. Throws [GoogleSignInException].
     */
    suspend fun requestIdToken(context: Context): GoogleIdTokenResult {
        if (!isConfigured) throw GoogleSignInException.NotConfigured()
        val rawNonce = newRawNonce()
        val option =
            GetGoogleIdOption
                .Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setNonce(sha256Hex(rawNonce))
                .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        try {
            val credential = CredentialManager.create(context).getCredential(context, request).credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                return GoogleIdTokenResult(google.idToken, rawNonce, google.profilePictureUri?.toString())
            }
            throw GoogleSignInException.Failed()
        } catch (e: GetCredentialCancellationException) {
            throw GoogleSignInException.Cancelled()
        } catch (e: NoCredentialException) {
            throw GoogleSignInException.NoAccount()
        } catch (e: GetCredentialException) {
            throw GoogleSignInException.Failed(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GoogleSignInException) {
            throw e
        } catch (e: Exception) {
            throw GoogleSignInException.Failed(e)
        }
    }
}
