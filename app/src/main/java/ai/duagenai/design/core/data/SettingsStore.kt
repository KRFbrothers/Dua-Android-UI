package ai.duagenai.design.core.data

import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.ThemeMode
import ai.duagenai.design.core.model.defaultNotificationState
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.scale
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

/* ============================================================================
 *  Dua — Profile settings persistence
 *
 *  The Appearance and Notifications rows each need a
 *  value that survives a restart, so they live in DataStore (Preferences) —
 *  the SAME store and the SAME pattern `CubeStore` already uses. One file, a
 *  handful of keys, no migration, no new library.
 *
 *  Requires (app/build.gradle.kts):
 *      implementation("androidx.datastore:datastore-preferences:1.1.1")
 *
 *  Usage:
 *      val store = SettingsStore(context)
 *      val theme by store.themeMode.collectAsStateWithLifecycle(ThemeMode.System)
 *      // on select:
 *      scope.launch { store.setThemeMode(mode) }
 * ==========================================================================*/

private val Context.settingsDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "dua_settings")

/**
 * The settings surface the Settings ViewModel reads and writes.
 *
 * Every getter falls back to the product default when the key is missing or
 * corrupt, so the UI can always render a value — the same contract
 * `CubeStore.selected` has. [SettingsStore] is the production implementation;
 * tests use an in-memory fake so they do not need a DataStore or a Context.
 */
interface SettingsRepository {
    val themeMode: Flow<ThemeMode>
    val notifications: Flow<Map<NotificationSetting, Boolean>>
    val profilePhotoPath: Flow<String?>

    /** Chosen shape and colour avatar as `Silhouette.Swatch`; null when none. */
    val profileLook: Flow<String?> get() = flowOf(null)

    /** Dua AI's reply language (one of the engine's fixed list); null follows the language the user writes in. */
    val replyLanguage: Flow<String?> get() = flowOf(null)

    /** Whether Dua AI may hand a message to one of the owner's own agents. On until the owner turns it off. */
    val autoAgent: Flow<Boolean> get() = flowOf(true)

    /** Whether Voice Live requests Gemini Live Duplex 1 (English Beta). Strictly false by default. */
    val duplexBetaEnabled: Flow<Boolean> get() = flowOf(false)

    /** How dense chat text reads (Appearance > Reading Mode). Balanced until the owner picks another. */
    val readingMode: Flow<ReadingMode> get() = flowOf(ReadingMode.Default)

    /** The Google picture URL the profile photo follows; null when the photo is not synced from Google. */
    val googlePhotoUrl: Flow<String?> get() = flowOf(null)
    val profilePhotoVersion: Flow<Long>
    val profileName: Flow<String>
    val profileAbout: Flow<String>
    val profileUsername: Flow<String>
    val profilePhone: Flow<String>
    val profileLinks: Flow<String>
    val profileLocation: Flow<String> get() = flowOf("")
    val profileGender: Flow<String> get() = flowOf("")
    val profileTags: Flow<String> get() = flowOf("")
    val mutedAgents: Flow<Set<String>>
    val pinnedAgents: Flow<Set<String>>
    val agentEngineRuntimes: Flow<Map<String, EngineRuntime>>
        get() = flowOf(emptyMap())
    val postedNotificationIds: Flow<Set<String>>
        get() = emptyFlow()

    suspend fun setThemeMode(mode: ThemeMode)

    /** Saves the chat Reading Mode. */
    suspend fun setReadingMode(mode: ReadingMode) {}

    suspend fun setNotification(
        setting: NotificationSetting,
        enabled: Boolean,
    )

    suspend fun setProfileName(value: String)

    suspend fun setProfileAbout(value: String)

    suspend fun setProfileUsername(value: String)

    suspend fun setProfilePhone(value: String)

    suspend fun setProfileLinks(value: String)

    suspend fun setProfileLocation(value: String) {}

    suspend fun setProfileGender(value: String) {}

    suspend fun setProfileTags(value: String) {}

    suspend fun saveProfilePhoto(bitmap: Bitmap): String

    suspend fun saveProfilePhotoFromUri(uri: Uri): String?

    suspend fun clearProfilePhoto()

    /** Saves a shape and colour avatar (replaces any photo). */
    suspend fun setProfileLook(value: String) {}

    /** Marks the current profile photo as synced from [url]; null stops syncing. Set after the photo is saved. */
    suspend fun setGooglePhotoUrl(url: String?) {}

    /** Saves Dua AI's reply language; null goes back to following the user's language. */
    suspend fun setReplyLanguage(value: String?) {}

    /** Saves whether Dua AI may choose one of the owner's agents. */
    suspend fun setAutoAgent(on: Boolean) {}

    /** Saves whether Voice Live requests Gemini Live Duplex 1 (English Beta). */
    suspend fun setDuplexBetaEnabled(enabled: Boolean) {}

    suspend fun setAgentMuted(
        agentId: String,
        on: Boolean,
    )

    suspend fun setAgentPinned(
        agentId: String,
        on: Boolean,
    )

    suspend fun setAgentEngineRuntime(
        agentId: String,
        runtime: EngineRuntime,
    ) {}

    suspend fun forgetAgent(agentId: String)

    suspend fun markNotificationIdsPosted(ids: Collection<String>) {}

    suspend fun clearOnboardingDone() {}

    suspend fun clearAccountData() {}
}

class SettingsStore(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val isPhotoFile: (String) -> Boolean = { File(it).isFile },
) : SettingsRepository {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val readingModeKey = stringPreferencesKey("reading_mode")
    private val photoPathKey = stringPreferencesKey("profile_photo_path")
    private val nameKey = stringPreferencesKey("profile_name")
    private val aboutKey = stringPreferencesKey("profile_about")
    private val usernameKey = stringPreferencesKey("profile_username")
    private val phoneKey = stringPreferencesKey("profile_phone")
    private val linksKey = stringPreferencesKey("profile_links")
    private val locationKey = stringPreferencesKey("profile_location")
    private val genderKey = stringPreferencesKey("profile_gender")
    private val tagsKey = stringPreferencesKey("profile_tags")
    private val photoVersionKey = longPreferencesKey("profile_photo_version")
    private val lookKey = stringPreferencesKey("profile_look")
    private val replyLanguageKey = stringPreferencesKey("reply_language")
    private val autoAgentKey = booleanPreferencesKey("auto_agent")
    private val duplexBetaEnabledKey = booleanPreferencesKey("duplex_beta_enabled")
    private val googlePhotoUrlKey = stringPreferencesKey("google_photo_url")
    private val mutedAgentsKey = stringSetPreferencesKey("agent_muted_ids")
    private val pinnedAgentsKey = stringSetPreferencesKey("agent_pinned_ids")
    private val agentEngineRuntimesKey = stringSetPreferencesKey("agent_engine_runtimes")

    /**
     * Artifact ids the user bookmarked on the Artifacts tab.
     *
     * Persisted, not session state: the bookmark button on a row is a real
     * toggle, and a flag that reset on every launch would be a decoration. Same
     * `stringSetPreferencesKey` shape as the agent flags above, so one store
     * holds every per-item flag the app has.
     */
    private val bookmarkedArtifactsKey = stringSetPreferencesKey("artifact_bookmarked_ids")

    /** True once the first-run tour (OnboardingScreen) was finished or skipped. */
    private val onboardingDoneKey = booleanPreferencesKey("onboarding_done")

    /** Artifact ids the user has already seen on the Space tab (the unread source). */
    private val seenArtifactsKey = stringSetPreferencesKey("artifact_seen_ids")

    /** Remote notification ids already posted to the Android OS tray (deduplication). */
    private val postedNotificationIdsKey = stringSetPreferencesKey("posted_notification_ids")

    /** Whether the first-run tour has been seen. False on a fresh install. */
    val onboardingDone: Flow<Boolean> =
        context.settingsDataStore.data.map { prefs ->
            prefs[onboardingDoneKey] == true
        }

    /** Stores that the first-run tour was finished or skipped, so it never shows again. */
    suspend fun setOnboardingDone() {
        context.settingsDataStore.edit { it[onboardingDoneKey] = true }
    }

    /** Clears the onboarding completion flag so the user can replay OnboardingScreen. */
    override suspend fun clearOnboardingDone() {
        context.settingsDataStore.edit { it[onboardingDoneKey] = false }
    }

    /** The saved theme mode. Unknown / missing values fall back to System. */
    override val themeMode: Flow<ThemeMode> =
        context.settingsDataStore.data.map { prefs ->
            val raw = prefs[themeKey]
            ThemeMode.values().firstOrNull { it.name == raw } ?: ThemeMode.System
        }

    /** The saved Reading Mode. Unknown / missing values fall back to Balanced. */
    override val readingMode: Flow<ReadingMode> =
        context.settingsDataStore.data.map { prefs ->
            ReadingMode.fromStored(prefs[readingModeKey])
        }

    /** Persists the Reading Mode. */
    override suspend fun setReadingMode(mode: ReadingMode) {
        context.settingsDataStore.edit { prefs -> prefs[readingModeKey] = mode.name }
    }

    /**
     * The notification switches, as a map keyed by [NotificationSetting].
     *
     * A missing key falls back to [defaultNotificationState], so a fresh install
     * reads the same defaults the screen's own parameter defaults to.
     */
    override val notifications: Flow<Map<NotificationSetting, Boolean>> =
        context.settingsDataStore.data.map { prefs ->
            NotificationSetting.values().associateWith { setting ->
                prefs[booleanPreferencesKey("notif_${setting.id}")]
                    ?: (defaultNotificationState[setting] == true)
            }
        }

    /** Persists the theme mode. */
    override suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { prefs -> prefs[themeKey] = mode.name }
    }

    /** Persists one notification switch. */
    override suspend fun setNotification(
        setting: NotificationSetting,
        enabled: Boolean,
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[booleanPreferencesKey("notif_${setting.id}")] = enabled
        }
    }

    /**
     * Absolute path of the locally saved profile photo, or null when the user
     * has not chosen one (or has deleted it). The file itself lives under
     * [Context.getFilesDir].
     */
    override val profilePhotoPath: Flow<String?> =
        context.settingsDataStore.data
            .map { prefs -> prefs[photoPathKey]?.takeIf { it.isNotBlank() } }
            .distinctUntilChanged()
            .map { path -> path?.takeIf(isPhotoFile) }
            .flowOn(ioDispatcher)
            .distinctUntilChanged()

    override val profileLook: Flow<String?> =
        context.settingsDataStore.data.map { prefs ->
            prefs[lookKey]?.takeIf { it.isNotBlank() }
        }

    override val googlePhotoUrl: Flow<String?> =
        context.settingsDataStore.data.map { prefs ->
            prefs[googlePhotoUrlKey]?.takeIf { it.isNotBlank() }
        }

    override suspend fun setGooglePhotoUrl(url: String?) {
        context.settingsDataStore.edit { prefs ->
            if (url.isNullOrBlank()) prefs.remove(googlePhotoUrlKey) else prefs[googlePhotoUrlKey] = url
        }
    }

    override val replyLanguage: Flow<String?> =
        context.settingsDataStore.data.map { prefs ->
            prefs[replyLanguageKey]?.takeIf { it.isNotBlank() }
        }

    override suspend fun setReplyLanguage(value: String?) {
        context.settingsDataStore.edit { prefs ->
            if (value.isNullOrBlank()) prefs.remove(replyLanguageKey) else prefs[replyLanguageKey] = value
        }
    }

    override val autoAgent: Flow<Boolean> = context.settingsDataStore.data.map { prefs -> prefs[autoAgentKey] != false }

    override suspend fun setAutoAgent(on: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[autoAgentKey] = on }
    }

    override val duplexBetaEnabled: Flow<Boolean> =
        context.settingsDataStore.data.map { prefs -> prefs[duplexBetaEnabledKey] == true }

    override suspend fun setDuplexBetaEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[duplexBetaEnabledKey] = enabled }
    }

    /** User-entered profile name. Empty when it has never been set. */
    override val profileName: Flow<String> =
        context.settingsDataStore.data.map { prefs ->
            prefs[nameKey].orEmpty()
        }

    override val profileAbout: Flow<String> =
        context.settingsDataStore.data.map { prefs ->
            prefs[aboutKey].orEmpty()
        }

    override val profileUsername: Flow<String> =
        context.settingsDataStore.data.map { prefs ->
            prefs[usernameKey].orEmpty()
        }

    override val profilePhone: Flow<String> =
        context.settingsDataStore.data.map { prefs ->
            prefs[phoneKey].orEmpty()
        }

    override val profileLinks: Flow<String> =
        context.settingsDataStore.data.map { prefs ->
            prefs[linksKey].orEmpty()
        }

    override val profileLocation: Flow<String> =
        context.settingsDataStore.data.map { prefs ->
            prefs[locationKey].orEmpty()
        }

    override val profileGender: Flow<String> =
        context.settingsDataStore.data.map { prefs ->
            prefs[genderKey].orEmpty()
        }

    override val profileTags: Flow<String> =
        context.settingsDataStore.data.map { prefs ->
            prefs[tagsKey].orEmpty()
        }

    override suspend fun setProfileName(value: String) = setProfileField(nameKey, value)

    override suspend fun setProfileAbout(value: String) = setProfileField(aboutKey, value)

    override suspend fun setProfileUsername(value: String) = setProfileField(usernameKey, value)

    override suspend fun setProfilePhone(value: String) = setProfileField(phoneKey, value)

    override suspend fun setProfileLinks(value: String) = setProfileField(linksKey, value)

    override suspend fun setProfileLocation(value: String) = setProfileField(locationKey, value)

    override suspend fun setProfileGender(value: String) = setProfileField(genderKey, value)

    override suspend fun setProfileTags(value: String) = setProfileField(tagsKey, value)

    private suspend fun setProfileField(
        key: Preferences.Key<String>,
        value: String,
    ) {
        context.settingsDataStore.edit { prefs ->
            val trimmed = value.trim()
            if (trimmed.isEmpty()) prefs.remove(key) else prefs[key] = trimmed
        }
    }

    /**
     * Writes [bitmap] under app files and remembers the path. Each save gets a
     * NEW file name (the save time), so anything keyed on the path reloads,
     * and the previous photo file is deleted. The bitmap is scaled down to at
     * most [PHOTO_MAX_SIDE_PX] on its longest side first.
     */
    override suspend fun saveProfilePhoto(bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            val version = nextPhotoVersion()
            val dir = File(context.filesDir, PHOTO_DIR)
            dir.mkdirs()
            val file = File(dir, "avatar_$version.jpg")
            val scaled = scaleToMaxSide(bitmap, PHOTO_MAX_SIDE_PX)
            file.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            val path = file.absolutePath
            context.settingsDataStore.edit { prefs ->
                prefs[photoPathKey] = path
                prefs.remove(lookKey)
                prefs.remove(googlePhotoUrlKey)
                prefs[photoVersionKey] = version
            }
            deleteOldPhotos(keep = file)
            path
        }

    /**
     * Decodes [uri] (the Photo Picker result) on the IO dispatcher, downsampled
     * to about [PHOTO_MAX_SIDE_PX], and stores it the same way as
     * [saveProfilePhoto]. Returns null if the image cannot be read.
     */
    override suspend fun saveProfilePhotoFromUri(uri: Uri): String? =
        withContext(Dispatchers.IO) {
            val bitmap =
                runCatching {
                    decodeSampled(PHOTO_MAX_SIDE_PX) { context.contentResolver.openInputStream(uri) }
                }.getOrNull() ?: return@withContext null
            saveProfilePhoto(bitmap)
        }

    /** Deletes the saved photo file(s) and clears the stored path and version. */
    override suspend fun clearProfilePhoto() {
        withContext(Dispatchers.IO) {
            deleteOldPhotos(keep = null)
            context.settingsDataStore.edit { prefs ->
                prefs.remove(photoPathKey)
                prefs.remove(lookKey)
                prefs.remove(googlePhotoUrlKey)
                prefs[photoVersionKey] = nextPhotoVersion()
            }
        }
    }

    /** Saves a shape and colour avatar; it replaces any photo. */
    override suspend fun setProfileLook(value: String) {
        withContext(Dispatchers.IO) {
            deleteOldPhotos(keep = null)
            context.settingsDataStore.edit { prefs ->
                prefs.remove(photoPathKey)
                prefs.remove(googlePhotoUrlKey)
                prefs[lookKey] = value
                prefs[photoVersionKey] = nextPhotoVersion()
            }
        }
    }

    /**
     * Bumped on every photo save or clear (the save time in ms; 0 when the
     * photo was never touched). The avatar loader is keyed on it.
     */
    override val profilePhotoVersion: Flow<Long> =
        context.settingsDataStore.data.map { prefs ->
            prefs[photoVersionKey] ?: 0L
        }

    private fun deleteOldPhotos(keep: File?) {
        File(context.filesDir, PHOTO_DIR).listFiles()?.forEach { f ->
            if (f.isFile && f != keep) f.delete()
        }
    }

    /** Agent ids whose notifications are muted (agent profile "Mute"). */
    override val mutedAgents: Flow<Set<String>> =
        context.settingsDataStore.data.map { prefs ->
            prefs[mutedAgentsKey].orEmpty()
        }

    /** Agent ids pinned to top (agent profile "Pin"). */
    override val pinnedAgents: Flow<Set<String>> =
        context.settingsDataStore.data.map { prefs ->
            prefs[pinnedAgentsKey].orEmpty()
        }

    override suspend fun setAgentMuted(
        agentId: String,
        on: Boolean,
    ) = setInSet(mutedAgentsKey, agentId, on)

    override suspend fun setAgentPinned(
        agentId: String,
        on: Boolean,
    ) = setInSet(pinnedAgentsKey, agentId, on)

    /** Artifact ids the user bookmarked. Empty until they bookmark one. */
    val bookmarkedArtifacts: Flow<Set<String>> =
        context.settingsDataStore.data.map { prefs ->
            prefs[bookmarkedArtifactsKey].orEmpty()
        }

    /** Adds or removes one artifact's bookmark. */
    suspend fun setArtifactBookmarked(
        artifactId: String,
        on: Boolean,
    ) = setInSet(bookmarkedArtifactsKey, artifactId, on)

    /**
     * Artifact ids the user has already SEEN on the Space tab.
     *
     * This is the unread source the dock's Space dot was missing. The dot was
     * fully drawn — 13dp, ring, "Space, New updates" label, two palette tokens
     * — but `hasUnreadSpace` was never passed, so it could never appear. A flag
     * that is always false is not a feature, it is a decoration.
     *
     * Persisted, not session state: an artifact the user has not opened is
     * still unread after a restart, and one they have opened stays read.
     */
    val seenArtifacts: Flow<Set<String>> =
        context.settingsDataStore.data.map { prefs ->
            prefs[seenArtifactsKey].orEmpty()
        }

    /** Marks every one of [artifactIds] as seen (the Space tab was opened). */
    suspend fun markArtifactsSeen(artifactIds: Collection<String>) {
        if (artifactIds.isEmpty()) return
        context.settingsDataStore.edit { prefs ->
            prefs[seenArtifactsKey] = prefs[seenArtifactsKey].orEmpty() + artifactIds
        }
    }

    override val postedNotificationIds: Flow<Set<String>> =
        context.settingsDataStore.data.map { prefs ->
            prefs[postedNotificationIdsKey].orEmpty()
        }

    override suspend fun markNotificationIdsPosted(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.settingsDataStore.edit { prefs ->
            val updated = (prefs[postedNotificationIdsKey].orEmpty() + ids)
            prefs[postedNotificationIdsKey] =
                if (updated.size > MAX_POSTED_NOTIFICATION_IDS) {
                    updated.toList().takeLast(MAX_POSTED_NOTIFICATION_IDS).toSet()
                } else {
                    updated
                }
        }
    }

    override val agentEngineRuntimes: Flow<Map<String, EngineRuntime>> =
        context.settingsDataStore.data.map { prefs ->
            decodeAgentEngineRuntimes(prefs[agentEngineRuntimesKey].orEmpty())
        }

    override suspend fun setAgentEngineRuntime(
        agentId: String,
        runtime: EngineRuntime,
    ) {
        val cleanId = agentId.trim()
        if (cleanId.isEmpty() || '=' in cleanId || '\n' in cleanId) return
        context.settingsDataStore.edit { prefs ->
            val current = decodeAgentEngineRuntimes(prefs[agentEngineRuntimesKey].orEmpty()).toMutableMap()
            if (runtime == EngineRuntime.AUTO) {
                current.remove(cleanId)
            } else {
                current[cleanId] = runtime
            }
            prefs[agentEngineRuntimesKey] = encodeAgentEngineRuntimes(current)
        }
    }

    /** Drops every per-agent flag of [agentId] (the agent was deleted). */
    override suspend fun forgetAgent(agentId: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[mutedAgentsKey] = prefs[mutedAgentsKey].orEmpty() - agentId
            prefs[pinnedAgentsKey] = prefs[pinnedAgentsKey].orEmpty() - agentId
            val currentRuntimes = decodeAgentEngineRuntimes(prefs[agentEngineRuntimesKey].orEmpty())
            if (agentId in currentRuntimes) {
                prefs[agentEngineRuntimesKey] = encodeAgentEngineRuntimes(currentRuntimes - agentId)
            }
        }
    }

    /**
     * Deletes local profile avatar files and removes all account-scoped keys
     * from `dua_settings`, preserving device-level settings (`theme_mode`,
     * `onboarding_done`, and notification toggles).
     */
    override suspend fun clearAccountData() {
        withContext(Dispatchers.IO) {
            runCatching { File(context.filesDir, PHOTO_DIR).deleteRecursively() }
            context.settingsDataStore.edit { prefs ->
                prefs.remove(nameKey)
                prefs.remove(aboutKey)
                prefs.remove(usernameKey)
                prefs.remove(phoneKey)
                prefs.remove(linksKey)
                prefs.remove(locationKey)
                prefs.remove(genderKey)
                prefs.remove(tagsKey)
                prefs.remove(photoPathKey)
                prefs.remove(photoVersionKey)
                prefs.remove(lookKey)
                prefs.remove(googlePhotoUrlKey)
                prefs.remove(replyLanguageKey)
                prefs.remove(autoAgentKey)
                prefs.remove(duplexBetaEnabledKey)
                prefs.remove(mutedAgentsKey)
                prefs.remove(pinnedAgentsKey)
                prefs.remove(agentEngineRuntimesKey)
                prefs.remove(bookmarkedArtifactsKey)
                prefs.remove(seenArtifactsKey)
                prefs.remove(postedNotificationIdsKey)
            }
        }
    }

    private suspend fun setInSet(
        key: Preferences.Key<Set<String>>,
        id: String,
        on: Boolean,
    ) {
        context.settingsDataStore.edit { prefs ->
            val now = prefs[key].orEmpty()
            prefs[key] = if (on) now + id else now - id
        }
    }

    companion object {
        /** Parses `"<agentId>=<apiValue>"` entries, dropping blanks, [EngineRuntime.AUTO], and unknown values. */
        internal fun decodeAgentEngineRuntimes(entries: Set<String>): Map<String, EngineRuntime> =
            buildMap {
                entries.forEach { raw ->
                    val sep = raw.indexOf('=')
                    if (sep <= 0 || sep >= raw.lastIndex) return@forEach
                    val id = raw.substring(0, sep).trim()
                    val runtime = EngineRuntime.fromApiValue(raw.substring(sep + 1))
                    if (id.isNotEmpty() && runtime != EngineRuntime.AUTO) put(id, runtime)
                }
            }

        /** Encodes non-[EngineRuntime.AUTO] agent defaults as `"<agentId>=<apiValue>"` strings. */
        internal fun encodeAgentEngineRuntimes(runtimes: Map<String, EngineRuntime>): Set<String> =
            buildSet {
                runtimes.forEach { (id, runtime) ->
                    val clean = id.trim()
                    val validId = clean.isNotEmpty() && '=' !in clean && '\n' !in clean
                    if (validId && runtime != EngineRuntime.AUTO) add("$clean=${runtime.apiValue}")
                }
            }

        /** Folder under [Context.getFilesDir] holding the one profile photo. */
        const val PHOTO_DIR = "profile"

        /** Longest side, in px, a saved or displayed profile photo is decoded to. */
        const val PHOTO_MAX_SIDE_PX = 512

        /**
         * Decodes the stream [open] returns, downsampled with inSampleSize so
         * its longest side is about [maxSide] (never below it). Opens the
         * stream twice: once for bounds, once for pixels. Call off the main
         * thread. Null when the data is not an image.
         */
        fun decodeSampled(
            maxSide: Int,
            open: () -> InputStream?,
        ): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            // decodeStream returns null in bounds-only mode; only the stream matters.
            val stream = open() ?: return null
            stream.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts =
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxSide)
                }
            return open()?.use { BitmapFactory.decodeStream(it, null, opts) }
        }

        /** [decodeSampled] for a file path; null if the file is missing. */
        fun decodeSampledFile(
            path: String,
            maxSide: Int = PHOTO_MAX_SIDE_PX,
        ): Bitmap? {
            val file = File(path)
            if (!file.isFile) return null
            return runCatching { decodeSampled(maxSide) { file.inputStream() } }.getOrNull()
        }

        private var lastPhotoVersion = 0L

        /** The save time in ms, strictly increasing even for two saves in one ms. */
        @Synchronized
        private fun nextPhotoVersion(): Long {
            lastPhotoVersion = maxOf(System.currentTimeMillis(), lastPhotoVersion + 1)
            return lastPhotoVersion
        }

        /** Largest power-of-two sample size that keeps the longest side >= [maxSide]. */
        fun sampleSizeFor(
            width: Int,
            height: Int,
            maxSide: Int,
        ): Int {
            var sample = 1
            val longest = maxOf(width, height)
            while (longest / (sample * 2) >= maxSide) sample *= 2
            return sample
        }

        private fun scaleToMaxSide(
            bitmap: Bitmap,
            maxSide: Int,
        ): Bitmap {
            val longest = maxOf(bitmap.width, bitmap.height)
            if (longest <= maxSide) return bitmap
            val ratio = maxSide.toFloat() / longest
            return bitmap.scale(
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
            )
        }

        private const val MAX_POSTED_NOTIFICATION_IDS = 500
    }
}
