package ai.duagenai.design.core.auth

import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.TokenProvider
import ai.duagenai.design.core.network.UrlConnectionTransport
import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Base64
import androidx.annotation.VisibleForTesting
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicLong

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
        val None: SessionBridge =
            object : SessionBridge {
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
 * When the AndroidKeyStore is unusable, a Robolectric JVM test stores the token
 * as plain app-private text. Real devices do not persist it, so the session
 * lasts only for the current process. [isEncrypted] reports false in both cases.
 * `allowBackup="false"` keeps either form out of backups.
 *
 * Uses `commit()`, not `apply()`: the token must be on disk before saveToken returns,
 * or a process kill right after sign-in loses it.
 */
@SuppressLint("ApplySharedPref")
object EncryptedTokenStore {
    /** The new store: ciphertext only, in app-private SharedPreferences. */
    const val PREFS_FILE_NAME = "dua_token_store"

    /** The pre-migration EncryptedSharedPreferences file. */
    const val LEGACY_PREFS_FILE_NAME = "dua_encrypted_auth_prefs"
    const val KEY_AUTH_TOKEN = "auth_bearer_token"

    /** The Supabase refresh token, stored and encrypted exactly like the access token. */
    const val KEY_REFRESH_TOKEN = "auth_refresh_token"

    private const val KEY_ALIAS = "dua_auth_token_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val CIPHERTEXT_PREFIX = "v1:"

    @Volatile
    private var keystoreUsable: Boolean? = null

    @VisibleForTesting
    @Volatile
    internal var allowPlaintextFallbackOverride: Boolean? = null

    /**
     * Plaintext persistence is allowed only under Robolectric JVM tests where
     * AndroidKeyStore is absent. Real devices fail closed (in-memory session only).
     */
    internal fun canUsePlaintextFallback(): Boolean =
        allowPlaintextFallbackOverride ?: Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    private fun persistSecret(
        editor: SharedPreferences.Editor,
        prefKey: String,
        secret: String?,
        key: javax.crypto.SecretKey?,
    ) {
        when {
            secret == null -> editor.remove(prefKey)
            key != null -> editor.putString(prefKey, encrypt(key, secret))
            canUsePlaintextFallback() -> editor.putString(prefKey, secret)
            else -> editor.remove(prefKey)
        }
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_FILE_NAME, Context.MODE_PRIVATE)

    /**
     * The AES key in the AndroidKeyStore, created on first use, or null when
     * the keystore cannot be used on this device / in this environment.
     */
    private fun secretKey(): javax.crypto.SecretKey? =
        try {
            val keyStore =
                java.security.KeyStore
                    .getInstance(ANDROID_KEYSTORE)
                    .apply { load(null) }
            (keyStore.getKey(KEY_ALIAS, null) as? javax.crypto.SecretKey) ?: run {
                val generator =
                    javax.crypto.KeyGenerator.getInstance(
                        android.security.keystore.KeyProperties.KEY_ALGORITHM_AES,
                        ANDROID_KEYSTORE,
                    )
                generator.init(
                    android.security.keystore.KeyGenParameterSpec
                        .Builder(
                            KEY_ALIAS,
                            android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                                android.security.keystore.KeyProperties.PURPOSE_DECRYPT,
                        ).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build(),
                )
                generator.generateKey()
            }
        } catch (_: Exception) {
            null
        }

    private fun encrypt(
        key: javax.crypto.SecretKey,
        plain: String,
    ): String {
        val cipher = javax.crypto.Cipher.getInstance(TRANSFORMATION)
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val sealed = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return CIPHERTEXT_PREFIX +
            android.util.Base64.encodeToString(iv + sealed, android.util.Base64.NO_WRAP)
    }

    private fun decrypt(
        key: javax.crypto.SecretKey,
        stored: String,
    ): String {
        val bytes = android.util.Base64.decode(stored.removePrefix(CIPHERTEXT_PREFIX), android.util.Base64.NO_WRAP)
        val cipher = javax.crypto.Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            javax.crypto.Cipher.DECRYPT_MODE,
            key,
            javax.crypto.spec.GCMParameterSpec(GCM_TAG_BITS, bytes, 0, GCM_IV_BYTES),
        )
        return String(cipher.doFinal(bytes, GCM_IV_BYTES, bytes.size - GCM_IV_BYTES), Charsets.UTF_8)
    }

    private fun resolveSecretKey(): javax.crypto.SecretKey? {
        if (keystoreUsable == false) return null
        val key = secretKey()
        if (keystoreUsable == null) keystoreUsable = key != null
        return key
    }

    /**
     * True when the token is really encrypted with an AndroidKeyStore key,
     * false when the keystore is unusable and the plain-text fallback is used.
     */
    fun isEncrypted(): Boolean = keystoreUsable ?: (secretKey() != null).also { keystoreUsable = it }

    /**
     * Encrypts and stores both bearer [token] and [refreshToken] in a single
     * [SharedPreferences.Editor.commit] call with at most one keystore lookup.
     * When [token] is null/blank, removes both tokens.
     */
    fun saveTokens(
        context: Context,
        token: String?,
        refreshToken: String?,
    ) {
        val normalizedToken = TokenStore.normalizeToken(token)
        val normalizedRefresh = if (normalizedToken == null) null else TokenStore.normalizeToken(refreshToken)
        val editor = prefs(context).edit()
        if (normalizedToken == null) {
            // Signed out: the refresh token must not outlive the session.
            editor.remove(KEY_AUTH_TOKEN).remove(KEY_REFRESH_TOKEN)
        } else {
            val key = resolveSecretKey()
            persistSecret(editor, KEY_AUTH_TOKEN, normalizedToken, key)
            persistSecret(editor, KEY_REFRESH_TOKEN, normalizedRefresh, key)
        }
        editor.commit()
        // Whatever was written, the legacy copy must not outlive it.
        deleteLegacyStore(context)
    }

    /** Encrypts and stores [token], or removes it when [token] is null/blank. */
    fun saveToken(
        context: Context,
        token: String?,
    ) {
        val normalized = TokenStore.normalizeToken(token)
        val editor = prefs(context).edit()
        if (normalized == null) {
            // Signed out: the refresh token must not outlive the session.
            editor.remove(KEY_AUTH_TOKEN).remove(KEY_REFRESH_TOKEN)
        } else {
            val key = resolveSecretKey()
            persistSecret(editor, KEY_AUTH_TOKEN, normalized, key)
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
        if (!stored.startsWith(CIPHERTEXT_PREFIX)) {
            if (canUsePlaintextFallback()) return TokenStore.normalizeToken(stored)
            prefs(context).edit().remove(KEY_AUTH_TOKEN).commit()
            return null
        }
        val key = secretKey()
        val plain = key?.let { runCatching { decrypt(it, stored) }.getOrNull() }
        if (plain == null) {
            prefs(context).edit().remove(KEY_AUTH_TOKEN).commit()
            return null
        }
        return TokenStore.normalizeToken(plain)
    }

    /** Encrypts and stores the refresh token, or removes it when null/blank. */
    fun saveRefreshToken(
        context: Context,
        token: String?,
    ) {
        val normalized = TokenStore.normalizeToken(token)
        val editor = prefs(context).edit()
        val key = if (normalized == null) null else resolveSecretKey()
        persistSecret(editor, KEY_REFRESH_TOKEN, normalized, key)
        editor.commit()
    }

    /** The saved refresh token, or null (none saved, or no longer decryptable). */
    fun readRefreshToken(context: Context): String? {
        val stored = prefs(context).getString(KEY_REFRESH_TOKEN, null) ?: return null
        if (!stored.startsWith(CIPHERTEXT_PREFIX)) {
            if (canUsePlaintextFallback()) return TokenStore.normalizeToken(stored)
            prefs(context).edit().remove(KEY_REFRESH_TOKEN).commit()
            return null
        }
        val plain = secretKey()?.let { runCatching { decrypt(it, stored) }.getOrNull() }
        if (plain == null) {
            prefs(context).edit().remove(KEY_REFRESH_TOKEN).commit()
            return null
        }
        return TokenStore.normalizeToken(plain)
    }

    /** Removes the stored bearer and refresh tokens, new and legacy. */
    fun clearToken(context: Context) {
        prefs(context)
            .edit()
            .remove(KEY_AUTH_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .commit()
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
        val viaEncrypted =
            try {
                val masterKey =
                    MasterKey
                        .Builder(appContext)
                        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                        .build()
                val legacy =
                    EncryptedSharedPreferences.create(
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
    /**
     * Atomic snapshot of the live credential ([token]) paired with its stable
     * session identity ([sessionKey]). Collectors that need both (such as
     * Realtime token sync in `MainActivity`) observe [authState] so they never
     * see a rotated token paired with a stale session key.
     */
    internal data class AuthState(
        val token: String?,
        val sessionKey: String?,
    )

    /**
     * Guards ONLY short in-memory state transitions ([sessionGeneration],
     * [inFlightRefresh], [refreshToken], [_session], [_sessionKey],
     * [_authState], [persistedByDirectApi]). Never held across network,
     * keystore, or disk I/O.
     */
    private val stateLock = Any()
    private val opaqueSessionCounter = AtomicLong(0L)

    private val _session = MutableStateFlow<String?>(null)
    private val _sessionKey = MutableStateFlow<String?>(null)
    private val _authState = MutableStateFlow(AuthState(token = null, sessionKey = null))
    private val _sessionExpired =
        MutableSharedFlow<Unit>(
            replay = 0,
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )

    /**
     * The latest Supabase refresh token. The access token expires (the
     * backend's Supabase `jwt_expiry` is one hour); [refreshSession] trades this
     * for a new pair through `POST /api/account/refresh`, so a signed-in user is
     * not thrown out after an hour. Supabase rotates it on every refresh.
     */
    @Volatile
    private var refreshToken: String? = null

    /** Application context, known once [persistTo] or a save ran; used to persist a refresh. */
    @Volatile
    private var appContext: Context? = null

    /**
     * Monotonic counter incremented on every external session change
     * ([token]/[setToken], [saveEncryptedToken], [clear], [clearEncryptedToken])
     * and on refresh commit/clear. A refresh that finishes after the generation
     * changed discards its stale result so sign-out or re-login is never overwritten.
     */
    private var sessionGeneration: Long = 0L

    private class InFlightRefresh(
        val generation: Long,
        val deferred: CompletableDeferred<String?>,
    )

    private var inFlightRefresh: InFlightRefresh? = null

    /**
     * Detached scope for single-flight refresh I/O so cancelling one caller
     * coroutine never aborts an in-progress refresh after token rotation.
     */
    private val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Sentinel marking that the current in-memory value was not persisted via a direct EncryptedTokenStore API. */
    private val UNSET_PERSISTED = Any()

    /**
     * Tracks the last value written directly by [saveEncryptedToken], [clearEncryptedToken],
     * or [refreshSession] so [persistTo] avoids a redundant [EncryptedTokenStore] disk commit
     * while external `TokenStore.token =` / [clear] writers still trigger persistence.
     */
    @Volatile
    private var persistedByDirectApi: Any? = UNSET_PERSISTED

    /** Dispatcher used for blocking keystore and disk persistence; overridable in tests. */
    @Volatile
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    /**
     * The current token as observable state.
     *
     * Emits on every sign-in, sign-out, account switch, and JWT rotation.
     * Prefer [sessionKey] for UI and repository scoping so hourly token
     * refreshes do not tear down in-memory caches.
     */
    val session: StateFlow<String?> = _session.asStateFlow()

    /**
     * Stable identity for the signed-in session, or null when signed out.
     *
     * Derived from the JWT `sub` claim when present, or a monotonically
     * increasing opaque session ID for non-JWT tokens. Stays unchanged across
     * same-session [refreshSession] rotations, becomes null on sign-out, and
     * changes on sign-in or account switch.
     */
    val sessionKey: StateFlow<String?> = _sessionKey.asStateFlow()

    /** Atomic pair of [session] and [sessionKey] for Realtime token sync. */
    internal val authState: StateFlow<AuthState> = _authState.asStateFlow()

    /**
     * One-shot signal emitted when [refreshSession] clears an active session after
     * the backend refuses the refresh token with HTTP 401 or 403. Network errors
     * ([java.io.IOException]), stale generations, and explicit sign-outs never emit.
     */
    val sessionExpired: SharedFlow<Unit> = _sessionExpired.asSharedFlow()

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
            val normalized = normalizeToken(value)
            synchronized(stateLock) {
                sessionGeneration++
                inFlightRefresh = null
                // Signing out (null) ends the refresh token too.
                if (normalized == null) refreshToken = null
                persistedByDirectApi = UNSET_PERSISTED
                updateSessionState(normalized, preserveOpaqueKey = false)
            }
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
     * Normalises [value], persists both access and refresh tokens durably via
     * [EncryptedTokenStore] on [ioDispatcher], and updates the live [session]
     * state so all future API requests carry `Authorization: Bearer <token>`.
     */
    suspend fun saveEncryptedToken(
        context: Context,
        value: String?,
        ioDispatcher: CoroutineDispatcher = this.ioDispatcher,
    ): String? {
        val appCtx = context.applicationContext
        appContext = appCtx
        val normalized = normalizeToken(value)
        val refreshToSave =
            synchronized(stateLock) {
                sessionGeneration++
                inFlightRefresh = null
                if (normalized == null) {
                    refreshToken = null
                    null
                } else {
                    refreshToken
                }
            }
        withContext(ioDispatcher) {
            EncryptedTokenStore.saveTokens(appCtx, normalized, refreshToSave)
        }
        synchronized(stateLock) {
            persistedByDirectApi = normalized
            updateSessionState(normalized, preserveOpaqueKey = false)
        }
        return normalized
    }

    /**
     * Keeps the refresh token a sign-in returned, and saves it encrypted when
     * the app context is known. Called by `RemoteAccountDataSource.emailLogin`.
     */
    fun rememberRefreshToken(value: String?) {
        val normalized = normalizeToken(value)
        synchronized(stateLock) {
            refreshToken = normalized
        }
        appContext?.let { EncryptedTokenStore.saveRefreshToken(it, normalized) }
    }

    /**
     * Trades the saved refresh token for a new session, and returns the new
     * access token, or null when there is none to use.
     *
     * Called by [JsonHttpClient] after a `401`, with the token that request
     * carried ([failedToken]). Concurrent callers coalesce onto one in-flight
     * refresh without blocking threads; cancelling a caller exits immediately
     * with [kotlinx.coroutines.CancellationException] while the detached
     * refresh finishes safely on [refreshScope]. A request that failed with an
     * already-replaced token returns the current one immediately.
     *
     * - success: the new access and refresh tokens are kept and saved (unless
     *   the session generation changed while I/O was in flight), and [session]
     *   updates, so every later request carries the new token;
     * - the backend refuses the refresh token (401/403): the session is over,
     *   it is cleared (if still on the same generation), and the app shows signed-out;
     * - network trouble: nothing changes, and the caller reports its own 401.
     *
     * Uses its own [HttpTransport], never [JsonHttpClient], so a refresh can
     * never trigger another refresh.
     */
    suspend fun refreshSession(
        failedToken: String?,
        transport: HttpTransport = UrlConnectionTransport(),
    ): String? {
        val entryToLaunch: InFlightRefresh?
        val expectedGeneration: Long
        val initialRefreshToken: String?
        val context: Context?
        val targetDeferred: CompletableDeferred<String?>

        synchronized(stateLock) {
            val current = _session.value
            if (current != null && current != failedToken) return current

            val existing = inFlightRefresh
            if (existing != null && existing.generation == sessionGeneration) {
                entryToLaunch = null
                expectedGeneration = existing.generation
                initialRefreshToken = null
                context = null
                targetDeferred = existing.deferred
            } else {
                val memRefresh = refreshToken
                val ctx = appContext
                if (memRefresh == null && ctx == null) return null

                val gen = sessionGeneration
                val deferred = CompletableDeferred<String?>()
                val entry = InFlightRefresh(gen, deferred)
                inFlightRefresh = entry
                entryToLaunch = entry
                expectedGeneration = gen
                initialRefreshToken = memRefresh
                context = ctx
                targetDeferred = deferred
            }
        }

        if (entryToLaunch != null) {
            refreshScope.launch {
                try {
                    val result =
                        executeRefresh(
                            expectedGeneration = expectedGeneration,
                            initialRefreshToken = initialRefreshToken,
                            context = context,
                            transport = transport,
                        )
                    synchronized(stateLock) {
                        if (inFlightRefresh === entryToLaunch) inFlightRefresh = null
                    }
                    entryToLaunch.deferred.complete(result)
                } catch (t: Throwable) {
                    synchronized(stateLock) {
                        if (inFlightRefresh === entryToLaunch) inFlightRefresh = null
                    }
                    entryToLaunch.deferred.completeExceptionally(t)
                }
            }
        }

        return targetDeferred.await()
    }

    private fun isGeneration(expected: Long): Boolean = synchronized(stateLock) { sessionGeneration == expected }

    private fun executeRefresh(
        expectedGeneration: Long,
        initialRefreshToken: String?,
        context: Context?,
        transport: HttpTransport,
    ): String? {
        val refresh =
            initialRefreshToken
                ?: context?.let { EncryptedTokenStore.readRefreshToken(it) }
                ?: return null
        val body =
            try {
                transport.execute(
                    "POST",
                    ApiConfig.url("/api/account/refresh"),
                    org.json
                        .JSONObject()
                        .put("refreshToken", refresh)
                        .toString(),
                    null,
                )
            } catch (e: HttpStatusException) {
                if (e.code == 401 || e.code == 403) {
                    val shouldClearDisk =
                        synchronized(stateLock) {
                            if (sessionGeneration == expectedGeneration) {
                                sessionGeneration++
                                refreshToken = null
                                persistedByDirectApi = null
                                updateSessionState(null, preserveOpaqueKey = false)
                                true
                            } else {
                                false
                            }
                        }
                    if (shouldClearDisk) {
                        context?.let { EncryptedTokenStore.clearToken(it) }
                        _sessionExpired.tryEmit(Unit)
                    }
                }
                return null
            } catch (e: java.io.IOException) {
                return null
            }
        val session =
            runCatching { org.json.JSONObject(body).optJSONObject("session") }.getOrNull()
                ?: return null
        val access =
            normalizeToken(session.optString("accessToken"))
                ?: return null
        val newRefresh = normalizeToken(session.optString("refreshToken")) ?: refresh
        val committedGeneration =
            synchronized(stateLock) {
                if (sessionGeneration != expectedGeneration) {
                    null
                } else {
                    sessionGeneration++
                    refreshToken = newRefresh
                    persistedByDirectApi = access
                    updateSessionState(access, preserveOpaqueKey = true)
                    sessionGeneration
                }
            } ?: return null
        context?.let { ctx ->
            if (isGeneration(committedGeneration)) {
                EncryptedTokenStore.saveTokens(ctx, access, newRefresh)
                if (!isGeneration(committedGeneration) && _session.value == null) {
                    EncryptedTokenStore.clearToken(ctx)
                }
            }
        }
        return access
    }

    /** Clears the token from both [EncryptedTokenStore] on [ioDispatcher] and in-memory state. */
    suspend fun clearEncryptedToken(
        context: Context,
        ioDispatcher: CoroutineDispatcher = this.ioDispatcher,
    ) {
        val appCtx = context.applicationContext
        appContext = appCtx
        synchronized(stateLock) {
            sessionGeneration++
            inFlightRefresh = null
            refreshToken = null
            persistedByDirectApi = null
            updateSessionState(null, preserveOpaqueKey = false)
        }
        withContext(ioDispatcher) {
            EncryptedTokenStore.clearToken(appCtx)
        }
    }

    /** Signs out: clears the token, so every request goes back to anonymous. */
    fun clear() {
        synchronized(stateLock) {
            sessionGeneration++
            inFlightRefresh = null
            refreshToken = null
            persistedByDirectApi = UNSET_PERSISTED
            updateSessionState(null, preserveOpaqueKey = false)
        }
    }

    private fun restoreSessionIfEmpty(saved: String): Boolean =
        synchronized(stateLock) {
            if (_session.value != null) return false
            sessionGeneration++
            inFlightRefresh = null
            persistedByDirectApi = saved
            updateSessionState(saved, preserveOpaqueKey = false)
            true
        }

    private fun updateSessionState(
        normalized: String?,
        preserveOpaqueKey: Boolean,
    ) {
        synchronized(stateLock) {
            val previousToken = _session.value
            val previousKey = _sessionKey.value
            val nextKey =
                when {
                    normalized == null -> {
                        null
                    }

                    else -> {
                        val sub = extractJwtSubject(normalized)
                        when {
                            sub != null -> "sub:$sub"
                            preserveOpaqueKey && previousKey != null -> previousKey
                            normalized == previousToken && previousKey != null -> previousKey
                            else -> "opaque:${opaqueSessionCounter.incrementAndGet()}"
                        }
                    }
                }
            // Write credential before sessionKey so sessionKey collectors immediately
            // send the new bearer token, then publish the atomic pair for Realtime sync.
            _session.value = normalized
            _sessionKey.value = nextKey
            _authState.value = AuthState(token = normalized, sessionKey = nextKey)
        }
    }

    internal fun extractJwtSubject(token: String): String? {
        val parts = token.split('.')
        if (parts.size != 3) return null
        return runCatching {
            val decoded = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val payload = org.json.JSONObject(String(decoded, Charsets.UTF_8))
            payload.optString("sub", "").trim().takeIf { it.isNotEmpty() }
        }.getOrNull()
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
    fun install(
        bridge: SessionBridge,
        scope: CoroutineScope,
    ) {
        scope.launch {
            bridge.token.collect { setToken(it) }
        }
    }

    /** The one persistence job for this process (null until [persistTo]). */
    private var persistJob: Job? = null

    /** Completes once the active [persistJob] finishes its initial disk restore. */
    private var initialHydration: CompletableDeferred<Unit>? = null

    @Synchronized
    private fun startPersistIfNeeded(
        context: Context,
        scope: CoroutineScope,
    ): CompletableDeferred<Unit> {
        val existingHydration = initialHydration
        if (persistJob?.isActive == true && existingHydration != null) return existingHydration
        val appCtx = context.applicationContext
        appContext = appCtx
        val hydration = CompletableDeferred<Unit>()
        initialHydration = hydration
        val job =
            scope.launch {
                val persistence = SessionPersistence.get(appCtx)
                val saved =
                    try {
                        val token = persistence.read()
                        if (token != null) {
                            if (refreshToken == null) refreshToken = EncryptedTokenStore.readRefreshToken(appCtx)
                            restoreSessionIfEmpty(token)
                        }
                        token
                    } finally {
                        hydration.complete(Unit)
                    }
                var lastSynced: Any? = saved
                _session.collectLatest { value ->
                    val normalized = normalizeToken(value)
                    if (normalized != _session.value) return@collectLatest
                    val direct = persistedByDirectApi
                    if (direct !== UNSET_PERSISTED && direct == normalized) {
                        if (lastSynced != normalized) {
                            if (!EncryptedTokenStore.isEncrypted()) {
                                persistence.syncFallbackOnly(normalized)
                            }
                            lastSynced = normalized
                        }
                        return@collectLatest
                    }
                    if (lastSynced == normalized && direct === UNSET_PERSISTED) {
                        // External writer set the same value already on disk, or cold start stayed signed out.
                        return@collectLatest
                    }
                    persistence.write(normalized)
                    lastSynced = normalized
                }
            }
        job.invokeOnCompletion { hydration.complete(Unit) }
        persistJob = job
        return hydration
    }

    /**
     * Restores the saved token, then writes every change back, for the life of
     * the process. Sign-in (a non-null token) is saved; Sign out (null) removes
     * it. Safe to call more than once — while a mirror is running, further
     * calls do nothing (a cancelled [scope] lets a later call start a new one).
     *
     * A token that arrived before the saved one finished loading wins: the
     * saved value only fills an empty session.
     */
    fun persistTo(
        context: Context,
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher),
    ) {
        startPersistIfNeeded(context, scope)
    }

    /**
     * Ensures [persistTo] has started for [context] and suspends until the
     * initial on-disk session restore finishes. Safe to call from background
     * entry points (such as WorkManager workers) that may start before
     * `MainActivity`.
     */
    suspend fun hydrateFrom(
        context: Context,
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher),
    ) {
        startPersistIfNeeded(context, scope).await()
    }

    @VisibleForTesting
    @Synchronized
    internal fun resetPersistenceForTests() {
        persistJob?.cancel()
        persistJob = null
        initialHydration = null
        appContext = null
    }

    /**
     * Trims a token, strips an optional leading `"Bearer "` prefix if the user
     * pasted a full header value, rejects embedded newlines, and turns blank
     * strings into null.
     */
    internal fun normalizeToken(value: String?): String? {
        val trimmed = value?.trim() ?: return null
        val stripped =
            if (trimmed.startsWith("Bearer ", ignoreCase = true)) {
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
 * only under Robolectric JVM tests, where encryption is unavailable.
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
    suspend fun read(): String? =
        ioMutex.withLock {
            val encrypted = EncryptedTokenStore.readToken(appContext)
            val storedFallback = TokenStore.normalizeToken(store.data.first()[tokenKey])
            val allowPlaintext = EncryptedTokenStore.canUsePlaintextFallback()
            val fallback =
                if (storedFallback != null && (allowPlaintext || EncryptedTokenStore.isEncrypted())) {
                    storedFallback
                } else {
                    null
                }
            val token = encrypted ?: fallback
            if (encrypted == null && fallback != null) {
                EncryptedTokenStore.saveToken(appContext, fallback)
            }
            if (storedFallback != null && (EncryptedTokenStore.isEncrypted() || !allowPlaintext)) {
                store.edit { prefs -> prefs.remove(tokenKey) }
            }
            token
        }

    /**
     * Saves [token] in [EncryptedSharedPreferences]; null removes it.
     *
     * The DataStore copy in `noBackupFilesDir` is plain text, so it is written
     * ONLY under Robolectric JVM tests, where encryption is unavailable. When
     * encryption works, or plaintext storage is not allowed, any old plain-text
     * copy is removed instead, because keeping it would make the encryption pointless.
     */
    suspend fun write(token: String?) =
        ioMutex.withLock {
            val normalized = TokenStore.normalizeToken(token)
            EncryptedTokenStore.saveToken(appContext, normalized)
            if (normalized == null ||
                EncryptedTokenStore.isEncrypted() ||
                !EncryptedTokenStore.canUsePlaintextFallback()
            ) {
                store.edit { prefs -> prefs.remove(tokenKey) }
            } else {
                store.edit { prefs -> prefs[tokenKey] = normalized }
            }
        }

    /**
     * Updates only the plain-text DataStore fallback when [EncryptedTokenStore]
     * was already committed by [TokenStore.saveEncryptedToken] or
     * [TokenStore.clearEncryptedToken], avoiding a duplicate keystore/prefs commit.
     */
    suspend fun syncFallbackOnly(token: String?) =
        ioMutex.withLock {
            val normalized = TokenStore.normalizeToken(token)
            if (normalized == null ||
                EncryptedTokenStore.isEncrypted() ||
                !EncryptedTokenStore.canUsePlaintextFallback()
            ) {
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

        @Synchronized
        internal fun swapForTests(replacement: SessionPersistence?): SessionPersistence? {
            val previous = instance
            instance = replacement
            return previous
        }
    }
}
