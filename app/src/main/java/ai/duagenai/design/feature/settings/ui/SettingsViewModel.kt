package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.R
import ai.duagenai.design.core.auth.GoogleSignIn
import ai.duagenai.design.core.auth.SessionWiper
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.data.SettingsRepository
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.ThemeMode
import ai.duagenai.design.core.network.safeUserMessage
import ai.duagenai.design.core.ui.SharedSettings
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Settings, Profile, Appearance and Notifications business logic.
 *
 * [bind] attaches the current [SettingsRepository] and account source so a
 * test override or a Preview-built store is what this ViewModel talks to, not
 * a stale instance.
 */
class SettingsViewModel(
    initialSettings: SettingsRepository? = null,
    initialAccount: RemoteAccountDataSource? = null,
    initialClearSession: (suspend () -> Unit)? = null,
    initialIsSignedIn: (() -> Boolean)? = null,
    private val writeFailedMessage: String = DEFAULT_WRITE_FAILED_MESSAGE,
) : ViewModel(),
    SharedSettings {
    private val _uiState = MutableStateFlow(SettingsUiState())
    override val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _events = Channel<SettingsUiEvent>(Channel.BUFFERED)
    val events: Flow<SettingsUiEvent> = _events.receiveAsFlow()

    private var settings: SettingsRepository? = null
    private var account: RemoteAccountDataSource? = null
    private var clearSession: (suspend () -> Unit)? = null
    private var isSignedIn: () -> Boolean = { TokenStore.isSignedIn }
    private var collectJob: Job? = null
    private var sessionJob: Job? = null

    init {
        if (initialSettings != null || initialAccount != null ||
            initialClearSession != null || initialIsSignedIn != null
        ) {
            bind(
                settings = initialSettings,
                account = initialAccount,
                clearSession = initialClearSession,
                isSignedIn = initialIsSignedIn,
            )
        }
    }

    fun bind(
        settings: SettingsRepository? = this.settings,
        account: RemoteAccountDataSource? = this.account,
        clearSession: (suspend () -> Unit)? = this.clearSession,
        isSignedIn: (() -> Boolean)? = null,
    ) {
        if (isSignedIn != null) this.isSignedIn = isSignedIn
        if (clearSession != null) this.clearSession = clearSession
        if (account != null) this.account = account
        if (sessionJob == null) {
            sessionJob =
                viewModelScope.launch {
                    TokenStore.sessionKey.collect { key ->
                        _uiState.update { it.copy(signedIn = key != null) }
                        if (key != null) hydrateRemoteProfile()
                    }
                }
        }
        if (settings != null && settings !== this.settings) {
            this.settings = settings
            startCollecting(settings)
        }
    }

    private fun startCollecting(store: SettingsRepository) {
        collectJob?.cancel()
        collectJob =
            viewModelScope.launch {
                launch { store.themeMode.collect { v -> _uiState.update { it.copy(themeMode = v) } } }
                launch { store.readingMode.collect { v -> _uiState.update { it.copy(readingMode = v) } } }
                launch { store.notifications.collect { v -> _uiState.update { it.copy(notifications = v) } } }
                launch { store.profilePhotoPath.collect { v -> _uiState.update { it.copy(profilePhotoPath = v) } } }
                launch { store.profileLook.collect { v -> _uiState.update { it.copy(profileLook = v) } } }
                launch { store.replyLanguage.collect { v -> _uiState.update { it.copy(replyLanguage = v) } } }
                launch { store.autoAgent.collect { v -> _uiState.update { it.copy(autoAgent = v) } } }
                launch {
                    store.duplexBetaEnabled.collect { v -> _uiState.update { it.copy(duplexBetaEnabled = v) } }
                }
                launch {
                    store.profilePhotoVersion.collect { v -> _uiState.update { it.copy(profilePhotoVersion = v) } }
                }
                launch { store.profileName.collect { v -> _uiState.update { it.copy(profileName = v) } } }
                launch { store.profileAbout.collect { v -> _uiState.update { it.copy(profileAbout = v) } } }
                launch { store.profileUsername.collect { v -> _uiState.update { it.copy(profileUsername = v) } } }
                launch { store.profilePhone.collect { v -> _uiState.update { it.copy(profilePhone = v) } } }
                launch { store.profileLinks.collect { v -> _uiState.update { it.copy(profileLinks = v) } } }
                launch { store.profileLocation.collect { v -> _uiState.update { it.copy(profileLocation = v) } } }
                launch { store.profileGender.collect { v -> _uiState.update { it.copy(profileGender = v) } } }
                launch { store.profileTags.collect { v -> _uiState.update { it.copy(profileTags = v) } } }
                launch { store.mutedAgents.collect { v -> _uiState.update { it.copy(mutedAgents = v) } } }
                launch { store.pinnedAgents.collect { v -> _uiState.update { it.copy(pinnedAgents = v) } } }
                launch {
                    store.agentEngineRuntimes.collect { v ->
                        _uiState.update { it.copy(agentEngineRuntimes = v) }
                    }
                }
                launch { refreshGooglePhoto(store) }
            }
    }

    /**
     * Google sync: when the profile photo came from the Google account, fetch the picture again on
     * each app start while signed in, so a changed Google photo shows up here. Any failure keeps the
     * photo already saved. Choosing a photo or look in Profile stops the sync (the store forgets the URL).
     */
    private suspend fun refreshGooglePhoto(store: SettingsRepository) {
        try {
            val url = store.googlePhotoUrl.first() ?: return
            if (!isSignedIn()) return
            val bitmap = GoogleSignIn.downloadPhoto(url) ?: return
            store.saveProfilePhoto(bitmap)
            store.setGooglePhotoUrl(url)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // keep the saved photo
        }
    }

    fun setThemeMode(mode: ThemeMode) = launchWrite { it.setThemeMode(mode) }

    /** Appearance > Reading Mode: how dense chat text reads. */
    override fun setReadingMode(mode: ReadingMode) = launchWrite { it.setReadingMode(mode) }

    fun setNotification(
        setting: NotificationSetting,
        enabled: Boolean,
    ) = launchWrite { it.setNotification(setting, enabled) }

    fun setProfileName(
        value: String,
        nameSyncFailedMessage: String,
    ) {
        viewModelScope.launch {
            val store = settings ?: return@launch
            try {
                store.setProfileName(value)
                if (isSignedIn() && value.isNotBlank()) {
                    try {
                        (account ?: RemoteAccountDataSource()).saveDisplayName(value)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        _events.send(SettingsUiEvent.ShowMessage(nameSyncFailedMessage))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("SettingsViewModel", "Failed to save profile name", e)
                _events.send(SettingsUiEvent.ShowMessage(e.safeUserMessage(nameSyncFailedMessage)))
            }
        }
    }

    internal suspend fun hydrateRemoteProfile() {
        val store = settings ?: return
        try {
            val remote = (account ?: RemoteAccountDataSource()).fetchSessionSnapshot().user ?: return
            store.setProfileName(remote.displayName)
            store.setProfileAbout(remote.about)
            store.setProfileUsername(remote.username)
            store.setProfilePhone(remote.phoneNumber)
            store.setProfileLinks(remote.links)
            store.setProfileLocation(remote.location)
            store.setProfileGender(remote.gender)
            store.setProfileTags(remote.tags.joinToString(", "))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun setProfileAbout(
        value: String,
        syncFailedMessage: String = "",
    ) = launchProfileFieldSync(
        localWrite = { it.setProfileAbout(value) },
        remoteWrite = { it.updateProfile(about = value) },
        syncFailedMessage = syncFailedMessage,
    )

    fun setProfileUsername(
        value: String,
        syncFailedMessage: String = "",
    ) = launchProfileFieldSync(
        localWrite = { it.setProfileUsername(value) },
        remoteWrite = { it.updateProfile(username = value) },
        syncFailedMessage = syncFailedMessage,
    )

    fun setProfilePhone(
        value: String,
        syncFailedMessage: String = "",
    ) = launchProfileFieldSync(
        localWrite = { it.setProfilePhone(value) },
        remoteWrite = { it.savePhoneNumber(value) },
        syncFailedMessage = syncFailedMessage,
    )

    fun setProfileLinks(
        value: String,
        syncFailedMessage: String = "",
    ) = launchProfileFieldSync(
        localWrite = { it.setProfileLinks(value) },
        remoteWrite = { it.updateProfile(links = value) },
        syncFailedMessage = syncFailedMessage,
    )

    fun setProfileLocation(
        value: String,
        syncFailedMessage: String = "",
    ) = launchProfileFieldSync(
        localWrite = { it.setProfileLocation(value) },
        remoteWrite = { it.updateProfile(location = value) },
        syncFailedMessage = syncFailedMessage,
    )

    fun setProfileGender(
        value: String,
        syncFailedMessage: String = "",
    ) = launchProfileFieldSync(
        localWrite = { it.setProfileGender(value) },
        remoteWrite = { it.updateProfile(gender = value) },
        syncFailedMessage = syncFailedMessage,
    )

    fun setProfileTags(
        value: String,
        syncFailedMessage: String = "",
    ) = launchProfileFieldSync(
        localWrite = { it.setProfileTags(value) },
        remoteWrite = { source ->
            val tags =
                value
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(8)
            source.updateProfile(tags = tags)
        },
        syncFailedMessage = syncFailedMessage,
    )

    private fun launchProfileFieldSync(
        localWrite: suspend (SettingsRepository) -> Unit,
        remoteWrite: suspend (RemoteAccountDataSource) -> Unit,
        syncFailedMessage: String,
    ) {
        val store = settings ?: return
        viewModelScope.launch {
            try {
                localWrite(store)
                if (isSignedIn()) {
                    try {
                        remoteWrite(account ?: RemoteAccountDataSource())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.d("SettingsViewModel", "Failed to sync profile field", e)
                        val msg = e.safeUserMessage(syncFailedMessage)
                        if (msg.isNotEmpty()) _events.send(SettingsUiEvent.ShowMessage(msg))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("SettingsViewModel", "Failed to save profile field", e)
                _events.send(SettingsUiEvent.ShowMessage(e.safeUserMessage(writeFailedMessage)))
            }
        }
    }

    fun saveProfilePhoto(bitmap: Bitmap) = launchWrite { it.saveProfilePhoto(bitmap) }

    suspend fun saveProfilePhotoFromUri(uri: Uri): Boolean {
        val store = settings ?: return false
        return try {
            store.saveProfilePhotoFromUri(uri) != null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    fun clearProfilePhoto() = launchWrite { it.clearProfilePhoto() }

    override fun setReplyLanguage(language: String?) = launchWrite { it.setReplyLanguage(language) }

    fun setAutoAgent(on: Boolean) = launchWrite { it.setAutoAgent(on) }

    override fun setDuplexBetaEnabled(enabled: Boolean) = launchWrite { it.setDuplexBetaEnabled(enabled) }

    override fun setAgentMuted(
        agentId: String,
        on: Boolean,
    ) = launchWrite { it.setAgentMuted(agentId, on) }

    override fun setAgentPinned(
        agentId: String,
        on: Boolean,
    ) = launchWrite { it.setAgentPinned(agentId, on) }

    override fun setAgentEngineRuntime(
        agentId: String,
        runtime: EngineRuntime,
    ) = launchWrite { it.setAgentEngineRuntime(agentId, runtime) }

    override fun forgetAgent(agentId: String) = launchWrite { it.forgetAgent(agentId) }

    /**
     * Confirm-and-sign-out: the server is called first, the token is cleared
     * even if that call fails, then [SettingsUiEvent.SignedOut] is emitted so
     * the host can send the user Home. [CancellationException] is always re-thrown.
     */
    fun signOut() {
        viewModelScope.launch {
            try {
                try {
                    (account ?: RemoteAccountDataSource()).logout()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Token is still cleared — same contract as SettingsScreen.
                }
                clearSession?.invoke()
                _events.send(SettingsUiEvent.SignedOut)
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    /** Resets onboarding so MainActivity replays the first-run tour. */
    fun replayOnboarding() = launchWrite { it.clearOnboardingDone() }

    /**
     * Permanently deletes the signed-in account (`DELETE /api/account/delete`).
     * Clears session and emits [SettingsUiEvent.AccountDeleted] on success; a failure goes to
     * [SettingsUiState.deleteAccountError], for the dialog that is still open.
     */
    fun deleteAccount(failedMessage: String) {
        if (_uiState.value.deletingAccount) return
        _uiState.update { it.copy(deletingAccount = true, deleteAccountError = null) }
        viewModelScope.launch {
            try {
                (account ?: RemoteAccountDataSource()).deleteAccount()
                clearSession?.invoke()
                _events.send(SettingsUiEvent.AccountDeleted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("SettingsViewModel", "Failed to delete account", e)
                _uiState.update { it.copy(deleteAccountError = e.safeUserMessage(failedMessage)) }
            } finally {
                _uiState.update { it.copy(deletingAccount = false) }
            }
        }
    }

    fun clearDeleteAccountError() = _uiState.update { it.copy(deleteAccountError = null) }

    /**
     * Password reset. [onResult] receives the success or failure message so the
     * existing SignInDialog can show it in place. [CancellationException] is
     * always re-thrown (the previous dialog path swallowed it).
     */
    fun resetPassword(
        email: String,
        onResult: (String?) -> Unit,
        sentMessage: String,
        failedMessage: String,
    ) {
        viewModelScope.launch {
            try {
                (account ?: RemoteAccountDataSource()).resetPassword(email)
                onResult(sentMessage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("SettingsViewModel", "Failed to reset password", e)
                onResult(e.safeUserMessage(failedMessage))
            }
        }
    }

    private fun launchWrite(block: suspend (SettingsRepository) -> Unit) {
        val store = settings ?: return
        viewModelScope.launch {
            try {
                block(store)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("SettingsViewModel", "Failed to save setting", e)
                _events.send(SettingsUiEvent.ShowMessage(e.safeUserMessage(writeFailedMessage)))
            }
        }
    }

    companion object {
        internal const val DEFAULT_WRITE_FAILED_MESSAGE = "Could not save setting. Try again."

        val SETTINGS_KEY = object : CreationExtras.Key<SettingsRepository> {}
        val ACCOUNT_KEY = object : CreationExtras.Key<RemoteAccountDataSource> {}

        val Factory: ViewModelProvider.Factory =
            viewModelFactory {
                initializer { create(this) }
            }

        fun create(extras: CreationExtras): SettingsViewModel {
            val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
            val container = (app as? DuaGenAIApplication)?.containerOrNull
            val settings = extras[SETTINGS_KEY] ?: container?.settingsStore
            val account = extras[ACCOUNT_KEY] ?: container?.accountDataSource
            val ctx = app?.applicationContext
            return SettingsViewModel(
                initialSettings = settings,
                initialAccount = account,
                initialClearSession =
                    if (ctx != null) {
                        {
                            SessionWiper.clearLocalAccountData(
                                context = ctx,
                                settingsStore = settings,
                            )
                        }
                    } else {
                        null
                    },
                initialIsSignedIn = { TokenStore.isSignedIn },
                writeFailedMessage =
                    ctx?.getString(R.string.settings_save_failed)
                        ?: DEFAULT_WRITE_FAILED_MESSAGE,
            )
        }
    }
}
