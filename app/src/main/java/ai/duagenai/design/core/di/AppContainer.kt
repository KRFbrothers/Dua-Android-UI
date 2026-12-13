package ai.duagenai.design.core.di

import ai.duagenai.design.core.notifications.DuaNotificationManager
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ArtifactsRepository
import ai.duagenai.design.data.ChatTranscriptStore
import ai.duagenai.design.data.ConversationsRepository
import ai.duagenai.design.data.MemoryRepository
import ai.duagenai.design.data.RealtimeTableEvent
import ai.duagenai.design.data.RemoteAccountDataSource
import ai.duagenai.design.data.RemoteAgentsDataSource
import ai.duagenai.design.data.RemoteArtifactsDataSource
import ai.duagenai.design.data.RemoteConversationsDataSource
import ai.duagenai.design.data.RemoteMemoryDataSource
import ai.duagenai.design.data.RemoteSkillsDataSource
import ai.duagenai.design.data.SettingsStore
import ai.duagenai.design.data.SkillsRepository
import ai.duagenai.design.data.SupabaseRealtimeClient
import ai.duagenai.design.data.TokenStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import ai.duagenai.design.feature.artifacts.ArtifactsViewModel
import ai.duagenai.design.feature.agents.AgentsViewModel
import ai.duagenai.design.feature.chat.ChatViewModel
import ai.duagenai.design.feature.home.HomeViewModel
import ai.duagenai.design.feature.memory.MemoryViewModel
import ai.duagenai.design.feature.settings.SettingsViewModel
import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/**
 * App-scoped dependencies, the manual dependency-injection container from
 * Google's "Manual dependency injection" guide. One instance lives on
 * [ai.duagenai.design.DuaGenAIApplication.container]; no Hilt, no Koin.
 *
 * SESSION-SCOPED REPOSITORIES. The repositories pick their data source from
 * [TokenStore]: the remote backend when a session token exists, the empty
 * in-memory source otherwise. `DuaGenAINavHost` used to rebuild them with
 * `remember(sessionToken)`, so a sign-in, a sign-out or a refreshed token gave
 * the user fresh repositories and never another session's cached rows. The
 * container keeps that contract: each getter returns the same instance while
 * the token is unchanged, and a new set after the token changes.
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

    /**
     * Account calls (sign-in, name sync). `data/` has no `AccountRepository`;
     * [RemoteAccountDataSource] is the canonical account type, so it is
     * exposed as-is rather than wrapped in a new class.
     */
    val accountDataSource: RemoteAccountDataSource

    /** Live Supabase Realtime row changes (artifacts, conversations, messages) while signed in. */
    val realtimeEvents: Flow<RealtimeTableEvent> get() = emptyFlow()

    /** Connects or disconnects Supabase Realtime for the current session token. */
    suspend fun syncRealtimeConnection(token: String?) {}

    /** Emits a foreground refresh signal so open screens catch events missed in background. */
    fun notifyForegroundResume() {}

    /** Factory for feature ViewModels; Phase 2+ registers its ViewModels here. */
    val viewModelFactory: ViewModelProvider.Factory
}

/**
 * The production [AppContainer]. Everything is created lazily, on first use,
 * from [Context.getApplicationContext] so no Activity can leak through it.
 */
class DefaultAppContainer(context: Context) : AppContainer {

    private val appContext: Context = context.applicationContext ?: context

    override val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }

    override val notificationManager: DuaNotificationManager by lazy {
        DuaNotificationManager(appContext, settingsStore)
    }

    override val accountDataSource: RemoteAccountDataSource by lazy { RemoteAccountDataSource() }

    private val realtimeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val realtimeClient by lazy { SupabaseRealtimeClient() }
    private val _realtimeEvents = MutableSharedFlow<RealtimeTableEvent>(extraBufferCapacity = 32)
    override val realtimeEvents: Flow<RealtimeTableEvent> = _realtimeEvents.asSharedFlow()

    override suspend fun syncRealtimeConnection(token: String?) {
        if (token.isNullOrBlank()) {
            realtimeClient.disconnect()
            return
        }
        try {
            val snapshot = accountDataSource.fetchSessionSnapshot()
            val rt = snapshot.realtime
            if (!rt.enabled || rt.url.isBlank() || rt.anonKey.isBlank() || rt.tables.isEmpty()) {
                realtimeClient.disconnect()
                return
            }
            realtimeClient.connect(rt.url, rt.anonKey, token, rt.tables) { event ->
                _realtimeEvents.tryEmit(event)
                when (event.table) {
                    "dua_artifacts", "dua_artifact_versions" -> realtimeScope.launch {
                        runCatching { artifactsRepository.load() }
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
        _realtimeEvents.tryEmit(RealtimeTableEvent(table = "dua_artifacts", eventType = "SYNC"))
        realtimeScope.launch { runCatching { artifactsRepository.load() } }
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
    }

    private val sessionLock = Any()
    private var sessionToken: String? = null
    private var sessionRepositories: SessionRepositories? = null

    /** The repositories for the current [TokenStore.token], rebuilt when it changes. */
    private fun session(): SessionRepositories {
        val token = TokenStore.token
        synchronized(sessionLock) {
            val current = sessionRepositories
            if (current != null && token == sessionToken) return current
            return SessionRepositories(signedIn = token != null).also {
                sessionToken = token
                sessionRepositories = it
            }
        }
    }

    override val conversationsRepository: ConversationsRepository get() = session().conversations
    override val agentsRepository: AgentsRepository get() = session().agents
    override val skillsRepository: SkillsRepository get() = session().skills
    override val memoryRepository: MemoryRepository get() = session().memory
    override val artifactsRepository: ArtifactsRepository get() = session().artifacts

    override val viewModelFactory: ViewModelProvider.Factory by lazy {
        viewModelFactory {
            // One initializer per ViewModel. ChatTranscriptStore takes no
            // dependencies; ChatViewModel reads its thread (and any test seam)
            // from CreationExtras, see ChatViewModel.create.
            initializer { ChatTranscriptStore() }
            initializer { ChatViewModel.create(this) }
            initializer { HomeViewModel.create(this) }
            initializer { AgentsViewModel.create(this) }
            initializer { MemoryViewModel.create(this) }
            initializer { ArtifactsViewModel.create(this) }
            initializer { SettingsViewModel.create(this) }
        }
    }
}
