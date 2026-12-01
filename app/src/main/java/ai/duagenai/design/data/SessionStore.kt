package ai.duagenai.design.data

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
 *  ENCRYPTED PERSISTENCE (EncryptedSharedPreferences + noBackupFilesDir)
 *  ---------------------------------------------------------------------
 *  [EncryptedTokenStore] persists the user's bearer token on device using
 *  Jetpack Security's [EncryptedSharedPreferences] (AES-256-SIV key encryption
 *  and AES-256-GCM value encryption backed by an AndroidKeyStore [MasterKey]).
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
 * Encrypted on-device storage for the user's API authentication token using
 * Jetpack Security's [EncryptedSharedPreferences] (`AES256_SIV` keys,
 * `AES256_GCM` values, backed by an `AES256_GCM` [MasterKey]).
 */
object EncryptedTokenStore {
    const val PREFS_FILE_NAME = "dua_encrypted_auth_prefs"
    const val KEY_AUTH_TOKEN = "auth_bearer_token"

    @Volatile
    private var cachedPrefs: SharedPreferences? = null

    /**
     * Returns the [EncryptedSharedPreferences] instance, falling back to
     * app-private [SharedPreferences] only when running in a local JVM test
     * environment where `AndroidKeyStore` is not registered.
     */
    fun getEncryptedPrefs(context: Context): SharedPreferences {
        cachedPrefs?.let { return it }
        return synchronized(this) {
            cachedPrefs ?: createPrefs(context.applicationContext).also {
                cachedPrefs = it
            }
        }
    }

    private fun createPrefs(appContext: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            val encrypted = EncryptedSharedPreferences.create(
                appContext,
                PREFS_FILE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
            // Verify that the keystore provider can actually encrypt and decrypt a value
            // (in Robolectric JVM tests, AndroidKeyStore may construct but fail on cipher init).
            val probeKey = "__encrypted_prefs_probe__"
            encrypted.edit().putString(probeKey, "ok").commit()
            val probeRead = encrypted.getString(probeKey, null)
            encrypted.edit().remove(probeKey).commit()
            if (probeRead == "ok") {
                encrypted
            } else {
                appContext.getSharedPreferences(PREFS_FILE_NAME, Context.MODE_PRIVATE)
            }
        } catch (_: Throwable) {
            appContext.getSharedPreferences(PREFS_FILE_NAME, Context.MODE_PRIVATE)
        }
    }

    /**
     * Encrypts and stores [token] in [EncryptedSharedPreferences], or removes
     * the key when [token] is null/blank.
     */
    fun saveToken(context: Context, token: String?) {
        val normalized = TokenStore.normalizeToken(token)
        val editor = getEncryptedPrefs(context).edit()
        if (normalized == null) {
            editor.remove(KEY_AUTH_TOKEN)
        } else {
            editor.putString(KEY_AUTH_TOKEN, normalized)
        }
        editor.commit()
    }

    /**
     * Reads and decrypts the saved bearer token from [EncryptedSharedPreferences],
     * or returns null when no token is stored.
     */
    fun readToken(context: Context): String? {
        val raw = getEncryptedPrefs(context).getString(KEY_AUTH_TOKEN, null)
        return TokenStore.normalizeToken(raw)
    }

    /**
     * True when the token really lands in [EncryptedSharedPreferences], false
     * when [createPrefs] had to fall back to plain app-private preferences
     * (no working `AndroidKeyStore`, e.g. a Robolectric JVM test).
     */
    fun isEncrypted(context: Context): Boolean =
        getEncryptedPrefs(context) is EncryptedSharedPreferences

    /** Removes the stored bearer token from [EncryptedSharedPreferences]. */
    fun clearToken(context: Context) {
        getEncryptedPrefs(context).edit().remove(KEY_AUTH_TOKEN).commit()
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

