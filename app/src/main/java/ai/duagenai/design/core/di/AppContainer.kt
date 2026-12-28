package ai.duagenai.design.core.di

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.ChatChannelsRepository
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.data.RemoteAgentsDataSource
import ai.duagenai.design.core.data.RemoteArtifactsDataSource
import ai.duagenai.design.core.data.RemoteChatChannelsDataSource
import ai.duagenai.design.core.data.RemoteConversationsDataSource
import ai.duagenai.design.core.data.RemoteMemoryDataSource
import ai.duagenai.design.core.data.RemoteSkillsDataSource
import ai.duagenai.design.core.data.SettingsStore
import ai.duagenai.design.core.data.SharedPreferencesChatDraftPersistence
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.SpaceSaveEvents
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.network.NetworkMonitor
import ai.duagenai.design.core.network.RealtimeTableEvent
import ai.duagenai.design.core.network.SupabaseRealtimeClient
import ai.duagenai.design.core.notifications.DuaNotificationManager
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.chat.ui.ChatViewModel
import ai.duagenai.design.feature.computers.ui.ComputersViewModel
import ai.duagenai.design.feature.create.ui.CreateStudioViewModel
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.memory.ui.MemoryViewModel
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.nav.AppShellViewModel
import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

/**
 * App-scoped dependencies, the manual dependency-injection container from
 * Google's "Manual dependency injection" guide. One instance lives on
 * [ai.duagenai.design.DuaGenAIApplication.container]; no Hilt, no Koin.
 *
 * SESSION-SCOPED REPOSITORIES. The repositories pick their data source from
 * [TokenStore]: the remote backend when a session exists, the empty in-memory
 * source otherwise. `DuaGenAINavHost` used to rebuild them with
 * `remember(sessionToken)`, which tore them down on every hourly JWT rotation.
 * The container now keys them on [TokenStore.sessionKey]: each getter returns
 * the same instance across same-session JWT refreshes, and a new set on
 * sign-in, sign-out, or account switch so cached rows never leak across users.
 */
interface AppContainer {
    /** Profile settings over the app's one `dua_settings` DataStore. */
    val settingsStore: SettingsStore
    val notificationManager: DuaNotificationManager
    val conversationsRepository: ConversationsRepository
    val agentsRepository: AgentsRepository
    val skillsRepository: SkillsRepository
    val memoryRepository: MemoryRepository
    val artifactsRepository: ArtifactsRepository

    /** The Sidebar's chat channels; signed out it stays empty. */
    val chatChannelsRepository: ChatChannelsRepository get() = SIGNED_OUT_CHANNELS

    /**
     * Account calls (sign-in, name sync). `data/` has no `AccountRepository`;
     * [RemoteAccountDataSource] is the canonical account type, so it is
     * exposed as-is rather than wrapped in a new class.
     */
    val accountDataSource: RemoteAccountDataSource

    /** Live Supabase Realtime row changes (artifacts, conversations, messages) while signed in. */
    val realtimeEvents: Flow<RealtimeTableEvent> get() = emptyFlow()

    /**
     * The session's `ai_access` (`GET /api/account/session`): true for the Dua
     * AI owner, false for a non-owner account, null while unknown
     * (signed out, or the session check has not answered). Space (Artifacts and
     * Memory) is owner-only, so false shows its owner-only state and stops the
     * Space reloads that would only answer 403.
     */
    val aiAccess: StateFlow<Boolean?> get() = UNKNOWN_AI_ACCESS

    /** Connects or disconnects Supabase Realtime for the current session token. */
    suspend fun syncRealtimeConnection(token: String?) {}

    /** Emits a foreground refresh signal so open screens catch events missed in background. */
    fun notifyForegroundResume() {}

    /** Observes device network connectivity via [android.net.ConnectivityManager]. */
    val networkMonitor: NetworkMonitor get() = ALWAYS_ONLINE_MONITOR

    /** Factory for feature ViewModels; Phase 2+ registers its ViewModels here. */
    val viewModelFactory: ViewModelProvider.Factory
}

/** [AppContainer.aiAccess] of a container that never checks the session (previews, test fakes). */
private val UNKNOWN_AI_ACCESS: StateFlow<Boolean?> = MutableStateFlow(null)
private val SIGNED_OUT_CHANNELS = ChatChannelsRepository(dataSource = null)
private val ALWAYS_ONLINE_MONITOR = NetworkMonitor(initialOnline = true)

/**
 * The production [AppContainer]. Everything is created lazily, on first use,
 * from [Context.getApplicationContext] so no Activity can leak through it.
 */
class DefaultAppContainer internal constructor(
    context: Context,
    accountDataSourceOverride: RemoteAccountDataSource?,
    realtimeClientOverride: SupabaseRealtimeClient?,
    networkMonitorOverride: NetworkMonitor? = null,
    private val artifactsRepositoryOverride: ArtifactsRepository? = null
) : AppContainer {

    constructor(context: Context) : this(
        context = context,
        accountDataSourceOverride = null,
        realtimeClientOverride = null,
        networkMonitorOverride = null,
        artifactsRepositoryOverride = null
    )

    private val appContext: Context = context.applicationContext ?: context

    override val networkMonitor: NetworkMonitor by lazy {
        networkMonitorOverride ?: if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            NetworkMonitor(initialOnline = true)
        } else {
            NetworkMonitor(appContext)
        }
    }

    override val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }

    override val notificationManager: DuaNotificationManager by lazy {
        DuaNotificationManager(appContext)
    }

    override val accountDataSource: RemoteAccountDataSource by lazy {
        accountDataSourceOverride ?: RemoteAccountDataSource()
    }

    private val realtimeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val realtimeClient by lazy { realtimeClientOverride ?: SupabaseRealtimeClient() }
    private val _realtimeEvents = MutableSharedFlow<RealtimeTableEvent>(extraBufferCapacity = 32)
    override val realtimeEvents: Flow<RealtimeTableEvent> = _realtimeEvents.asSharedFlow()

    private val _aiAccess = MutableStateFlow<Boolean?>(null)
    override val aiAccess: StateFlow<Boolean?> = _aiAccess.asStateFlow()

    @Volatile
    private var realtimeSessionKey: String? = null

    init {
        // Dua AI saved something to Space in a chat (`space_artifact_saved` /
        // `space_memory_saved`): refresh that list so Space shows it at once.
        // Memory is not a Realtime table, so this is its only live refresh.
        realtimeScope.launch {
            SpaceSaveEvents.events.collect { event ->
                if (_aiAccess.value == false) return@collect
                runCatching {
                    when (event.target) {
                        SpaceSavedEvent.Target.Artifact -> artifactsRepository.refresh()

                        SpaceSavedEvent.Target.Memory -> {
                            memoryRepository.refresh()
                            memoryRepository.loadTopics()
                        }
                    }
                }
            }
        }
    }

    override suspend fun syncRealtimeConnection(token: String?) {
        if (token.isNullOrBlank()) {
            realtimeSessionKey = null
            _aiAccess.value = null
            realtimeClient.disconnect()
            return
        }
        val key = TokenStore.sessionKey.value
        if (key != null && key == realtimeSessionKey && realtimeClient.updateAccessToken(token)) {
            return
        }
        try {
            val snapshot = accountDataSource.fetchSessionSnapshot()
            // Only a real signed-in answer decides; an unreadable one stays unknown.
            _aiAccess.value = if (snapshot.configured && snapshot.user != null) snapshot.aiAccess else null
            val rt = snapshot.realtime
            if (!rt.enabled || rt.url.isBlank() || rt.anonKey.isBlank() || rt.tables.isEmpty()) {
                realtimeSessionKey = null
                realtimeClient.disconnect()
                return
            }
            realtimeSessionKey = key
            realtimeClient.connect(rt.url, rt.anonKey, token, rt.tables) { event ->
                _realtimeEvents.tryEmit(event)
                when (event.table) {
                    // Space is owner-only: a non-owner also gets these row events, and
                    // every reload would only answer 403, so only the owner reloads.
                    "dua_artifacts", "dua_artifact_versions" -> if (snapshot.aiAccess) {
                        realtimeScope.launch { runCatching { artifactsRepository.refresh() } }
                    }

                    "dua_conversations" -> realtimeScope.launch {
                        runCatching { conversationsRepository.load() }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep polling fallback cleanly when Realtime handshake config is unreachable.
        }
    }

    override fun notifyForegroundResume() {
        if (TokenStore.token.isNullOrBlank()) return
        _realtimeEvents.tryEmit(RealtimeTableEvent(table = "dua_messages", eventType = "SYNC"))
        // A non-owner's Space answers 403, so the artifact catch-up is the owner's only.
        if (_aiAccess.value != false) {
            _realtimeEvents.tryEmit(RealtimeTableEvent(table = "dua_artifacts", eventType = "SYNC"))
            realtimeScope.launch { runCatching { artifactsRepository.refresh() } }
        }
        realtimeScope.launch { runCatching { conversationsRepository.load() } }
    }

    /** The repositories built for one session token (null = signed out). */
    private class SessionRepositories(signedIn: Boolean) {
        val conversations: ConversationsRepository by lazy {
            ConversationsRepository(dataSource = if (signedIn) RemoteConversationsDataSource() else null)
        }
        val agents: AgentsRepository by lazy {
            AgentsRepository(dataSource = if (signedIn) RemoteAgentsDataSource() else null)
        }
        val skills: SkillsRepository by lazy {
            SkillsRepository(dataSource = if (signedIn) RemoteSkillsDataSource() else null)
        }
        val memory: MemoryRepository by lazy {
            MemoryRepository(dataSource = if (signedIn) RemoteMemoryDataSource() else null)
        }
        val artifacts: ArtifactsRepository by lazy {
            ArtifactsRepository(dataSource = if (signedIn) RemoteArtifactsDataSource() else null)
        }
        val channels: ChatChannelsRepository by lazy {
            ChatChannelsRepository(dataSource = if (signedIn) RemoteChatChannelsDataSource() else null)
        }
    }

    private val sessionLock = Any()
    private var currentSessionKey: String? = null
    private var sessionRepositories: SessionRepositories? = null

    /** The repositories for the current [TokenStore.sessionKey], rebuilt when it changes. */
    private fun session(): SessionRepositories {
        val key = TokenStore.sessionKey.value
        synchronized(sessionLock) {
            val current = sessionRepositories
            if (current != null && key == currentSessionKey) return current
            return SessionRepositories(signedIn = key != null).also {
                currentSessionKey = key
                sessionRepositories = it
            }
        }
    }

    override val conversationsRepository: ConversationsRepository get() = session().conversations
    override val agentsRepository: AgentsRepository get() = session().agents
    override val skillsRepository: SkillsRepository get() = session().skills
    override val memoryRepository: MemoryRepository get() = session().memory
    override val artifactsRepository: ArtifactsRepository
        get() = artifactsRepositoryOverride ?: session().artifacts
    override val chatChannelsRepository: ChatChannelsRepository get() = session().channels

    override val viewModelFactory: ViewModelProvider.Factory by lazy {
        viewModelFactory {
            // One initializer per ViewModel. ChatTranscriptStore gets app-private
            // SharedPreferences draft persistence; ChatViewModel reads its thread
            // (and any test seam) from CreationExtras, see ChatViewModel.create.
            initializer {
                ChatTranscriptStore(
                    draftPersistence = SharedPreferencesChatDraftPersistence(appContext)
                )
            }
            initializer { ChatViewModel.create(this) }
            initializer { HomeViewModel.create(this) }
            initializer { AgentsViewModel.create(this) }
            initializer { MemoryViewModel.create(this) }
            initializer { ArtifactsViewModel.create(this) }
            initializer { SettingsViewModel.create(this) }
            initializer { ComputersViewModel.create(this) }
            initializer { CreateStudioViewModel.create(this) }
            initializer { AppShellViewModel.create() }
        }
    }
}

/**
 * The app's one [SettingsStore], owned by [AppContainer.settingsStore].
 *
 * Every caller that is not handed a store asks here instead of building
 * `SettingsStore(context)`, so the process keeps a single instance. A new
 * instance is built only when there is no [DuaGenAIApplication] container
 * (Compose `@Preview`, or a test that runs without it).
 */
fun Context.appSettingsStore(): SettingsStore {
    val appContext = applicationContext ?: this
    return (appContext as? DuaGenAIApplication)?.containerOrNull?.settingsStore
        ?: SettingsStore(appContext)
}
