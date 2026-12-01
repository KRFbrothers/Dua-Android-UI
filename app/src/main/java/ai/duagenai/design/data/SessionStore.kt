package ai.duagenai.design.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/* ============================================================================
 *  The session — where the bearer token actually comes from
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  [TokenProvider] was a seam with nothing plugged into it. [TokenStore] held a
 *  plain `@Volatile var`, and NOTHING in `app/src/main` ever wrote to it: the
 *  only writers were tests. So `TokenStore.token` was always null, the nav host
 *  always chose the in-memory demo source, and [RemoteArtifactsDataSource] /
 *  [RemoteMemoryDataSource] were dead code at runtime. The app could not reach
 *  the live backend at all.
 *
 *  Two separate defects were hiding behind that one symptom:
 *
 *    1. NO WRITER. There was no sign-in path, so no token ever arrived.
 *    2. NO OBSERVER. `TokenStore.token` was a plain var, so even if something
 *       had written it, `remember(sessionToken)` in the nav host would not have
 *       recomposed — a plain var is not Compose state. Signing in would have
 *       left the app on the demo data until the next process start.
 *
 *  This file fixes both:
 *
 *    • [TokenStore.session] is a [StateFlow], so the nav host collects it with
 *      `collectAsStateWithLifecycle()` and a sign-in recomposes the graph.
 *    • [SessionBridge] is the seam a real auth provider plugs into. A host app
 *      that owns a Supabase (or any) session implements it once and calls
 *      [TokenStore.install]; the store mirrors the bridge's flow into its own.
 *
 *  ENCRYPTED PERSISTENCE (AndroidKeyStore AES-GCM + noBackupFilesDir)
 *  -----------------------------------------------------------------
 *  [EncryptedTokenStore] persists the user's bearer token on device, encrypted
 *  with an AES-256-GCM key held in the AndroidKeyStore. Tokens saved by older
 *  builds with EncryptedSharedPreferences are migrated on first read.
 *  [TokenStore.saveEncryptedToken] writes directly to [EncryptedTokenStore] and
 *  updates the in-memory [TokenStore.session] flow so all future API requests
 *  send `Authorization: Bearer <token>`.
 * ==========================================================================*/

/**
 * Where a real session comes from.
 *
 * A host app that owns an auth session (Supabase, Firebase, a custom backend)
 * implements this once and hands it to [TokenStore.install]. The store then
 * mirrors [token] into its own [TokenStore.session], so every screen and every
 * request sees the same value.
 *
 * [token] is a [StateFlow] rather than a plain getter on purpose: a session can
 * change while the app is running (sign-in, sign-out, a refreshed token), and
 * the UI has to react to that. A getter would only ever be read at the moment
 * something asked.
 */
interface SessionBridge {
    /** The current bearer token, or null when signed out. */
    val token: StateFlow<String?>

    companion object {
        /**
         * The default: no auth provider is installed.
         *
         * The app then runs anonymously, which is the honest state for a build
         * with no auth dependency — the live service answers 401 and the UI says
         * so, instead of pretending to be signed in.
         */
        val None: SessionBridge = object : SessionBridge {
            override val token: StateFlow<String?> =
                MutableStateFlow<String?>(null).asStateFlow()
        }
    }
}

/**
 * Encrypted on-device storage for the user's API authentication token.
 *
 * WHY NOT EncryptedSharedPreferences ANY MORE
 * -------------------------------------------
 * `androidx.security:security-crypto` is deprecated upstream and gets no
 * further releases. Its replacement is the platform itself: an AES-256-GCM key
 * that lives in the AndroidKeyStore (never exportable, never in app memory as
 * bytes) encrypts the token, and the ciphertext sits in ordinary app-private
 * [SharedPreferences] ([PREFS_FILE_NAME]). Stored form: `v1:` + Base64(IV ‖
 * ciphertext+tag).
 *
 * MIGRATION (one release)
 * -----------------------
 * Builds before this one kept the token in an [EncryptedSharedPreferences] file
 * ([LEGACY_PREFS_FILE_NAME]). The first [readToken] that finds no token in the
 * new store reads the legacy file ONCE (only if it holds anything), re-saves the
 * token in the new format, and deletes the legacy file, so nobody is signed
 * out by the update. security-crypto stays a dependency only for this read; a
 * later release removes it together with [readLegacyToken].
 *
 * FALLBACK
 * --------
 * When the AndroidKeyStore is unusable (a Robolectric JVM test, a broken OEM
 * keystore) the token is stored as plain app-private text and [isEncrypted]
 * reports false, exactly as the old fallback did. `allowBackup="false"` keeps
 * either form out of backups.
 */
// commit(), not apply(): the token must be on disk before saveToken returns,
// or a process kill right after sign-in loses it.
@SuppressLint("ApplySharedPref")
object EncryptedTokenStore {
    /** The new store: ciphertext only, in app-private SharedPreferences. */
    const val PREFS_FILE_NAME = "dua_token_store"
    /** The pre-migration EncryptedSharedPreferences file. */
    const val LEGACY_PREFS_FILE_NAME = "dua_encrypted_auth_prefs"
    const val KEY_AUTH_TOKEN = "auth_bearer_token"

    private const val KEY_ALIAS = "dua_auth_token_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val CIPHERTEXT_PREFIX = "v1:"

    @Volatile
    private var keystoreUsable: Boolean? = null

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_FILE_NAME, Context.MODE_PRIVATE)

    /**
     * The AES key in the AndroidKeyStore, created on first use, or null when
     * the keystore cannot be used on this device / in this environment.
     */
    private fun secretKey(): javax.crypto.SecretKey? = try {
        val keyStore = java.security.KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? javax.crypto.SecretKey) ?: run {
            val generator = javax.crypto.KeyGenerator.getInstance(
                android.security.keystore.KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE,
            )
            generator.init(
                android.security.keystore.KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                        android.security.keystore.KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generator.generateKey()
        }
    } catch (_: Exception) {
        null
    }

    private fun encrypt(key: javax.crypto.SecretKey, plain: String): String {
        val cipher = javax.crypto.Cipher.getInstance(TRANSFORMATION)
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val sealed = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return CIPHERTEXT_PREFIX +
            android.util.Base64.encodeToString(iv + sealed, android.util.Base64.NO_WRAP)
    }

    private fun decrypt(key: javax.crypto.SecretKey, stored: String): String {
        val bytes = android.util.Base64.decode(stored.removePrefix(CIPHERTEXT_PREFIX), android.util.Base64.NO_WRAP)
        val cipher = javax.crypto.Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            javax.crypto.Cipher.DECRYPT_MODE,
            key,
            javax.crypto.spec.GCMParameterSpec(GCM_TAG_BITS, bytes, 0, GCM_IV_BYTES),
        )
        return String(cipher.doFinal(bytes, GCM_IV_BYTES, bytes.size - GCM_IV_BYTES), Charsets.UTF_8)
    }

    /**
     * True when the token is really encrypted with an AndroidKeyStore key,
     * false when the keystore is unusable and the plain-text fallback is used.
     */
    fun isEncrypted(context: Context): Boolean =
        keystoreUsable ?: (secretKey() != null).also { keystoreUsable = it }

    /** Encrypts and stores [token], or removes it when [token] is null/blank. */
    fun saveToken(context: Context, token: String?) {
        val normalized = TokenStore.normalizeToken(token)
        val editor = prefs(context).edit()
        if (normalized == null) {
            editor.remove(KEY_AUTH_TOKEN)
        } else {
            val key = if (isEncrypted(context)) secretKey() else null
            editor.putString(KEY_AUTH_TOKEN, if (key != null) encrypt(key, normalized) else normalized)
        }
        editor.commit()
        // Whatever was written, the legacy copy must not outlive it.
        deleteLegacyStore(context)
    }

    /**
     * Reads and decrypts the saved bearer token, migrating a pre-update
     * EncryptedSharedPreferences token on first read. Null when none is
     * stored, or when the stored ciphertext can no longer be decrypted (the
     * keystore key was wiped): that copy is removed and the user signs in again.
     */
    fun readToken(context: Context): String? {
        val stored = prefs(context).getString(KEY_AUTH_TOKEN, null)
        if (stored == null) {
            val legacy = readLegacyToken(context) ?: return null
            saveToken(context, legacy)
            return legacy
        }
        if (!stored.startsWith(CIPHERTEXT_PREFIX)) return TokenStore.normalizeToken(stored)
        val key = secretKey()
        val plain = key?.let { runCatching { decrypt(it, stored) }.getOrNull() }
        if (plain == null) {
            prefs(context).edit().remove(KEY_AUTH_TOKEN).commit()
            return null
        }
        return TokenStore.normalizeToken(plain)
    }

    /** Removes the stored bearer token, new and legacy. */
    fun clearToken(context: Context) {
        prefs(context).edit().remove(KEY_AUTH_TOKEN).commit()
        deleteLegacyStore(context)
    }

    /**
     * The legacy file seen as plain prefs. EncryptedSharedPreferences encrypts
     * key names too, so "has any entry" is the reliable "it exists" test, and
     * reading it this way never creates the old MasterKey.
     */
    private fun legacyRaw(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(LEGACY_PREFS_FILE_NAME, Context.MODE_PRIVATE)

    /**
     * The token a pre-update build saved with EncryptedSharedPreferences, or
     * null. Opens it as EncryptedSharedPreferences only when it holds
     * anything, so a fresh install never creates the old MasterKey. Remove with the security-crypto dependency.
     */
    @Suppress("DEPRECATION")
    private fun readLegacyToken(context: Context): String? {
        if (legacyRaw(context).all.isEmpty()) return null
        val appContext = context.applicationContext
        val viaEncrypted = try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            val legacy = EncryptedSharedPreferences.create(
                appContext,
                LEGACY_PREFS_FILE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
            TokenStore.normalizeToken(legacy.getString(KEY_AUTH_TOKEN, null))
        } catch (_: Throwable) {
            null
        }
        // The old build fell back to plain prefs under the same file name when
        // its keystore probe failed, so a plain entry is a valid legacy token too.
        return viaEncrypted ?: TokenStore.normalizeToken(legacyRaw(context).getString(KEY_AUTH_TOKEN, null))
    }

    private fun deleteLegacyStore(context: Context) {
        val raw = legacyRaw(context)
        if (raw.all.isNotEmpty()) {
            raw.edit().clear().commit()
            context.applicationContext.deleteSharedPreferences(LEGACY_PREFS_FILE_NAME)
        }
    }
}

/**
 * The app-side holder for the current session token.
 *
 * [HttpClientProvider] reads [provider] on every request, so a sign-in only has
 * to write the token once and both features start sending it — no client
 * rebuild. The nav host collects [session], so the same write also flips the
 * repositories from the demo source to the remote one.
 *
 * Blank and whitespace-only values are normalised to null, so a half-filled
 * field can never produce an `Authorization: Bearer ` header.
 */
object TokenStore {

    private val _session = MutableStateFlow<String?>(null)

    /**
     * The current token as observable state.
     *
     * This is what the nav host collects. It is a [StateFlow] — not a plain var
     * — because Compose only recomposes on state it can observe, and the old
     * `@Volatile var` was invisible to it.
     */
    val session: StateFlow<String?> = _session.asStateFlow()

    /**
     * The same flow as [session].
     *
     * Account and chat screens collect this name. It is not a second store:
     * both properties are the one flow the setter writes, so a sign-in updates
     * every collector at once.
     */
    val state: StateFlow<String?> = session

    /**
     * The current bearer token, or null when signed out.
     *
     * Kept as a property so existing call sites and tests read the same value
     * they always did; the backing store is now [session].
     */
    var token: String?
        get() = _session.value
        // The Kotlin setter would otherwise be `setToken` on the JVM, which
        // is the same signature as [setToken] below. Call sites keep using
        // `TokenStore.token =`; only the bytecode name changes.
        @JvmName("assignToken")
        set(value) {
            _session.value = normalizeToken(value)
        }

    /** True when a token is present. */
    val isSignedIn: Boolean get() = _session.value != null

    /** The provider [HttpClientProvider] hands to the shared client. */
    val provider: TokenProvider = TokenProvider { _session.value }

    /**
     * Sets the session token, or clears it with null.
     *
     * The one write path. A sign-in screen, a debug entry field and a host app's
     * bridge all end up here, so there is exactly one place the token can enter
     * the app.
     */
    fun setToken(value: String?) {
        token = value
    }

    /**
     * Normalises [value], persists it securely into [EncryptedSharedPreferences]
     * via [EncryptedTokenStore], and updates the live [session] state so all
     * future API requests carry `Authorization: Bearer <token>`.
     */
    fun saveEncryptedToken(context: Context, value: String?): String? {
        val normalized = normalizeToken(value)
        EncryptedTokenStore.saveToken(context, normalized)
        _session.value = normalized
        return normalized
    }

    /** Reads the token directly from [EncryptedSharedPreferences]. */
    fun readEncryptedToken(context: Context): String? =
        EncryptedTokenStore.readToken(context)

    /** Clears the token from both [EncryptedSharedPreferences] and in-memory state. */
    fun clearEncryptedToken(context: Context) {
        EncryptedTokenStore.clearToken(context)
        _session.value = null
    }

    /** Signs out: clears the token, so every request goes back to anonymous. */
    fun clear() {
        _session.value = null
    }

    /**
     * Mirrors [bridge]'s token into this store for as long as [scope] lives.
     *
     * A host app calls this once, at startup, with its own session provider:
     *
     * ```kotlin
     * TokenStore.install(SupabaseSessionBridge(client), lifecycleScope)
     * ```
     *
     * From then on a sign-in, a sign-out or a refreshed token in the host app
     * reaches the UI and the HTTP client without any further wiring.
     */
    fun install(bridge: SessionBridge, scope: CoroutineScope) {
        scope.launch {
            bridge.token.collect { setToken(it) }
        }
    }

    /** The one persistence job for this process (null until [persistTo]). */
    private var persistJob: Job? = null

    /**
     * Restores the saved token, then writes every change back, for the life of
     * the process. Sign-in (a non-null token) is saved; Sign out (null) removes
     * it. Safe to call more than once — while a mirror is running, further
     * calls do nothing (a cancelled [scope] lets a later call start a new one).
     *
     * A token that arrived before the saved one finished loading wins: the
     * saved value only fills an empty session.
     */
    @Synchronized
    fun persistTo(
        context: Context,
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    ) {
        if (persistJob?.isActive == true) return
        val persistence = SessionPersistence.get(context)
        persistJob = scope.launch {
            val saved = persistence.read()
            if (_session.value == null && saved != null) setToken(saved)
            _session.collect { persistence.write(it) }
        }
    }

    /**
     * Trims a token, strips an optional leading `"Bearer "` prefix if the user
     * pasted a full header value, rejects embedded newlines, and turns blank
     * strings into null.
     */
    internal fun normalizeToken(value: String?): String? {
        val trimmed = value?.trim() ?: return null
        val stripped = if (trimmed.startsWith("Bearer ", ignoreCase = true)) {
            trimmed.substring(7).trim()
        } else {
            trimmed
        }
        if (stripped.isEmpty()) return null
        if (stripped.any { it == '\r' || it == '\n' }) return null
        return stripped
    }
}

/**
 * The on-disk copy of the session token: backed by [EncryptedSharedPreferences]
 * via [EncryptedTokenStore]. It is mirrored in plain text to `noBackupFilesDir`
 * only when encryption is unavailable on the device.
 *
 * The file is created in `noBackupFilesDir` (not the default `files/datastore`)
 * so it is excluded from Auto Backup and device transfer without any backup
 * rules XML. One instance per process — DataStore must never open the same
 * file twice — so it is reached through [get].
 */
internal class SessionPersistence private constructor(
    private val appContext: Context,
    /** Where the token lives: `noBackupFilesDir/dua_session.preferences_pb`. */
    val file: File,
) {
    private val store: DataStore<Preferences> =
        PreferenceDataStoreFactory.create(produceFile = { file })
    private val tokenKey = stringPreferencesKey("session_token")
    private val ioMutex = Mutex()

    /**
     * The saved token from [EncryptedSharedPreferences] (or the DataStore
     * fallback), or null.
     *
     * A token found only in the DataStore copy (written by an older build that
     * always mirrored it in plain text) is moved into the encrypted store, and
     * the plain-text copy is deleted once encryption is confirmed to work.
     */
    suspend fun read(): String? = ioMutex.withLock {
        val encrypted = EncryptedTokenStore.readToken(appContext)
        val fallback = TokenStore.normalizeToken(store.data.first()[tokenKey])
        val token = encrypted ?: fallback
        if (encrypted == null && fallback != null) {
            EncryptedTokenStore.saveToken(appContext, fallback)
        }
        if (fallback != null && EncryptedTokenStore.isEncrypted(appContext)) {
            store.edit { prefs -> prefs.remove(tokenKey) }
        }
        token
    }

    /**
     * Saves [token] in [EncryptedSharedPreferences]; null removes it.
     *
     * The DataStore copy in `noBackupFilesDir` is plain text, so it is written
     * ONLY when encryption is unavailable. When encryption works, any old
     * plain-text copy is removed instead — keeping it would make the
     * encryption pointless.
     */
    suspend fun write(token: String?) = ioMutex.withLock {
        val normalized = TokenStore.normalizeToken(token)
        EncryptedTokenStore.saveToken(appContext, normalized)
        if (normalized == null || EncryptedTokenStore.isEncrypted(appContext)) {
            store.edit { prefs -> prefs.remove(tokenKey) }
        } else {
            store.edit { prefs -> prefs[tokenKey] = normalized }
        }
    }

    companion object {
        /** File name inside `noBackupFilesDir`. */
        const val FILE_NAME = "dua_session.preferences_pb"

        @Volatile private var instance: SessionPersistence? = null

        fun get(context: Context): SessionPersistence =
            instance ?: synchronized(this) {
                val appCtx = context.applicationContext
                instance ?: SessionPersistence(
                    appContext = appCtx,
                    file = File(appCtx.noBackupFilesDir, FILE_NAME),
                ).also { instance = it }
            }
    }
}

