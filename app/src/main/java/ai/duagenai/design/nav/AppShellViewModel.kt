package ai.duagenai.design.nav

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.data.ChatChannelsRepository
import ai.duagenai.design.core.data.NewChatChannel
import ai.duagenai.design.core.data.RemoteTasksDataSource
import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.notifications.DuaNotificationManager
import ai.duagenai.design.feature.home.ui.MainChatLoad
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state owned by [AppShellViewModel] for app-wide shell coordination.
 */
data class AppShellUiState(
    val sessionExpiredVisible: Boolean = false,
    val newChannelOpen: Boolean = false,
    val newChannelSaving: Boolean = false,
    val newChannelFailed: Boolean = false,
)

/**
 * One-time shell events consumed by [DuaGenAINavHost].
 */
sealed interface AppShellEvent {
    data object ShowSessionExpired : AppShellEvent

    data object DismissSessionExpired : AppShellEvent

    data class OpenChannel(
        val channel: ChatChannel,
    ) : AppShellEvent
}

/**
 * Owns app-wide shell and session orchestration previously inlined in [DuaGenAINavHost]:
 * - Sign-out and account-switch local wipe coordination
 * - Session-expired snackbar state and events
 * - Tasks attention dot refresh on session changes
 * - Everything channel / main chat target and New Channel dialog state
 * - Offline-to-online foreground resume trigger
 * - Notification preference synchronization
 */
class AppShellViewModel(
    sessionExpiredEvents: Flow<Unit> = TokenStore.sessionExpired,
    val tasksAttention: StateFlow<Boolean> = TaskAttention.needsOwner,
    private val fetchTasks: suspend () -> List<DuaTask> = { RemoteTasksDataSource().fetchAll() },
    private val updateTaskAttention: (List<DuaTask>) -> Unit = TaskAttention::update,
    private val clearTaskAttention: () -> Unit = TaskAttention::clear,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AppShellUiState())
    val uiState: StateFlow<AppShellUiState> = _uiState.asStateFlow()

    private val _events = Channel<AppShellEvent>(Channel.BUFFERED)
    val events: Flow<AppShellEvent> = _events.receiveAsFlow()

    private var hasSeenSession = false
    private var previousSessionKey: String? = null
    private var wasOffline = false

    init {
        viewModelScope.launch {
            sessionExpiredEvents.collect {
                _uiState.update { it.copy(sessionExpiredVisible = true) }
                _events.send(AppShellEvent.ShowSessionExpired)
            }
        }
    }

    /**
     * Unified account wipe used by explicit sign-out / account deletion and by
     * session-key transitions (sign-out or account switch).
     */
    suspend fun clearAccountSession(
        clearToken: Boolean = true,
        clearLocalUiState: () -> Unit,
        wipeLocalAccountData: suspend (clearToken: Boolean) -> Unit,
    ) {
        clearLocalUiState()
        wipeLocalAccountData(clearToken)
    }

    /**
     * Handles changes to [TokenStore.sessionKey]:
     * - Wipes local account data when transitioning away from a signed-in session.
     * - Dismisses any visible session-expired snackbar once signed in.
     * - Refreshes or clears the dock's Everything Hub tasks attention dot.
     */
    suspend fun onSessionChanged(
        sessionKey: String?,
        clearLocalUiState: () -> Unit,
        wipeLocalAccountData: suspend (clearToken: Boolean) -> Unit,
    ) {
        val previous = previousSessionKey
        if (hasSeenSession && previous != null && sessionKey != previous) {
            clearAccountSession(
                clearToken = sessionKey == null,
                clearLocalUiState = clearLocalUiState,
                wipeLocalAccountData = wipeLocalAccountData,
            )
        }
        hasSeenSession = true
        previousSessionKey = sessionKey

        if (sessionKey != null) {
            _uiState.update { it.copy(sessionExpiredVisible = false) }
            _events.send(AppShellEvent.DismissSessionExpired)
        }

        refreshTaskAttention(sessionKey)
    }

    /**
     * Refreshes [TaskAttention] when signed in, or clears it when signed out.
     * Non-cancellation failures are ignored so the dock falls back safely to no dot.
     */
    suspend fun refreshTaskAttention(sessionKey: String?) {
        if (sessionKey == null) {
            clearTaskAttention()
            return
        }
        try {
            updateTaskAttention(fetchTasks())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // No dot is the safe answer when the list cannot be read.
        }
    }

    fun onSessionExpiredDismissed() {
        _uiState.update { it.copy(sessionExpiredVisible = false) }
    }

    /**
     * Triggers foreground resume catch-up when connectivity returns after an offline
     * period while signed in.
     */
    fun onConnectivityChanged(
        isOnline: Boolean,
        sessionKey: String?,
        onForegroundResume: () -> Unit,
    ) {
        if (!isOnline) {
            wasOffline = true
        } else if (wasOffline) {
            wasOffline = false
            if (sessionKey != null) {
                onForegroundResume()
            }
        }
    }

    /**
     * Pushes notification toggles and muted agent IDs into [DuaNotificationManager].
     */
    fun syncNotificationPreferences(
        notificationManager: DuaNotificationManager?,
        notifications: Map<NotificationSetting, Boolean>,
        mutedAgentIds: Set<String>,
    ) {
        notificationManager?.updatePreferences(
            notifications = notifications,
            mutedAgentIds = mutedAgentIds,
        )
    }

    /**
     * Resolves the Everything channel chat key for the main Dua screen, falling back
     * to the persisted [savedMainChannelId] while signed in before channels finish loading.
     */
    fun resolveMainChatKey(
        channels: List<ChatChannel>,
        savedMainChannelId: String,
        sessionKey: String?,
        defaultTitle: String,
    ): DuaNavKey.Chat? {
        val everythingChannel = channels.firstOrNull { it.everything }
        val mainChannelId =
            everythingChannel?.id
                ?: savedMainChannelId.takeIf { it.isNotEmpty() && sessionKey != null && channels.isEmpty() }
        return mainChannelId?.let { id ->
            DuaNavKey.Chat(
                chatId = "dua-$id",
                title = everythingChannel?.title.orEmpty().ifBlank { defaultTitle },
            )
        }
    }

    fun resolveMainChatLoad(
        sessionKey: String?,
        channelsLoadEnded: Boolean,
    ): MainChatLoad =
        when {
            sessionKey == null -> MainChatLoad.SignedOut
            channelsLoadEnded -> MainChatLoad.Failed
            else -> MainChatLoad.Loading
        }

    fun openNewChannelDialog() {
        _uiState.update { it.copy(newChannelOpen = true, newChannelFailed = false) }
    }

    fun dismissNewChannelDialog() {
        _uiState.update { state ->
            if (state.newChannelSaving) state else state.copy(newChannelOpen = false)
        }
    }

    fun createChannel(
        repository: ChatChannelsRepository,
        draft: NewChatChannel,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(newChannelSaving = true, newChannelFailed = false) }
            val made = repository.create(draft)
            if (made == null) {
                _uiState.update { it.copy(newChannelSaving = false, newChannelFailed = true) }
            } else {
                _uiState.update { it.copy(newChannelSaving = false, newChannelOpen = false) }
                _events.send(AppShellEvent.OpenChannel(made))
            }
        }
    }

    companion object {
        fun create(): AppShellViewModel = AppShellViewModel()

        val Factory: ViewModelProvider.Factory =
            viewModelFactory {
                initializer { create() }
            }
    }
}
