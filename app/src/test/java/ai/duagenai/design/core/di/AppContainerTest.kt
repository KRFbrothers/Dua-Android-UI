package ai.duagenai.design.core.di

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.ArtifactsDataSource
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.ArtifactsUiState
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.InMemoryArtifactsDataSource
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.data.SpaceSaveEvents
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.CursorPage
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.LiveSocket
import ai.duagenai.design.core.network.LiveSocketFactory
import ai.duagenai.design.core.network.LiveSocketListener
import ai.duagenai.design.core.network.SupabaseRealtimeClient
import ai.duagenai.design.feature.create.ui.CreateStudioViewModel
import android.content.Context
import android.content.ContextWrapper
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * The Phase 1 manual DI container ([DefaultAppContainer]) and the
 * [DuaGenAIApplication] that owns it.
 *
 * Pins: the manifest's Application boots under Robolectric with a ready
 * container, every getter is a stable app-scoped instance, the session-scoped
 * repositories are rebuilt only when the token changes (the contract
 * `DuaGenAINavHost` had with `remember(sessionToken)`), and the
 * ViewModel factory is usable.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AppContainerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    @After
    fun signOut() {
        TokenStore.clear()
        ApiConfig.overrideBaseUrl = null
    }

    @Test
    fun `manifest application boots with a default container`() {
        val app = context as DuaGenAIApplication
        assertTrue(app.container is DefaultAppContainer)
        assertSame(app.container, app.containerOrNull)
    }

    @Test
    fun `container initializes cleanly`() {
        val container = DefaultAppContainer(context)
        assertNotNull(container.settingsStore)
        assertNotNull(container.accountDataSource)
        assertNotNull(container.conversationsRepository)
        assertNotNull(container.agentsRepository)
        assertNotNull(container.skillsRepository)
        assertNotNull(container.memoryRepository)
        assertNotNull(container.artifactsRepository)
        assertNotNull(container.viewModelFactory)
    }

    @Test
    fun `every getter returns the same instance on repeated access`() {
        val container = DefaultAppContainer(context)
        assertSame(container.settingsStore, container.settingsStore)
        assertSame(container.accountDataSource, container.accountDataSource)
        assertSame(container.conversationsRepository, container.conversationsRepository)
        assertSame(container.agentsRepository, container.agentsRepository)
        assertSame(container.skillsRepository, container.skillsRepository)
        assertSame(container.memoryRepository, container.memoryRepository)
        assertSame(container.artifactsRepository, container.artifactsRepository)
        assertSame(container.viewModelFactory, container.viewModelFactory)
    }

    @Test
    fun `appSettingsStore returns the application container's SettingsStore`() {
        val app = context as DuaGenAIApplication
        val owned = app.container.settingsStore
        assertSame(owned, context.appSettingsStore())
        assertSame(owned, app.appSettingsStore())
        // An Activity-style wrapper still resolves to the same application store.
        assertSame(owned, ContextWrapper(app).appSettingsStore())
    }

    @Test
    fun `appSettingsStore builds a store only when there is no DuaGenAIApplication`() {
        val owned = (context as DuaGenAIApplication).container.settingsStore
        val previewContext =
            object : ContextWrapper(context) {
                override fun getApplicationContext(): Context = this
            }
        val fallback = previewContext.appSettingsStore()
        assertNotNull(fallback)
        assertNotSame(owned, fallback)
        // The real application keeps its one store afterwards.
        assertSame(owned, context.appSettingsStore())
    }

    @Test
    fun `production code builds SettingsStore only in DefaultAppContainer and the no-application fallback`() {
        val mainSources = mainSourceDir()
        assertTrue("app/src/main was not found from ${System.getProperty("user.dir")}", mainSources != null)
        val builders =
            mainSources!!
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .flatMap { file ->
                    file
                        .readLines()
                        .asSequence()
                        .filter { Regex("""\bSettingsStore\(""").containsMatchIn(it) }
                        .filterNot { line ->
                            val trimmed = line.trimStart()
                            trimmed.startsWith("*") || trimmed.startsWith("//") ||
                                trimmed.startsWith("class SettingsStore")
                        }.map { file.name }
                }.toList()
                .sorted()
        assertEquals(listOf("AppContainer.kt", "AppContainer.kt"), builders)
    }

    private fun mainSourceDir(): java.io.File? {
        var dir: java.io.File? = java.io.File(System.getProperty("user.dir"))
        repeat(5) {
            val here = dir ?: return null
            listOf("app/src/main/java/ai/duagenai/design", "src/main/java/ai/duagenai/design")
                .map { java.io.File(here, it) }
                .firstOrNull { it.isDirectory }
                ?.let { return it }
            dir = here.parentFile
        }
        return null
    }

    @Test
    fun `session repositories are stable per token and rebuilt when it changes`() {
        val container = DefaultAppContainer(context)
        val signedOut = container.conversationsRepository
        val signedOutAgents = container.agentsRepository

        TokenStore.token = "tok-a"
        val signedIn = container.conversationsRepository
        assertNotSame(signedOut, signedIn)
        assertNotSame(signedOutAgents, container.agentsRepository)
        assertSame(signedIn, container.conversationsRepository)

        // App-scoped dependencies do not follow the session.
        val settings = container.settingsStore
        TokenStore.token = null
        assertSame(settings, container.settingsStore)
        assertNotSame(signedIn, container.conversationsRepository)
    }

    @Test
    fun `view model factory creates the chat transcript store`() {
        val container = DefaultAppContainer(context)
        val vm: ViewModel = container.viewModelFactory.create(ChatTranscriptStore::class.java, CreationExtras.Empty)
        assertTrue(vm is ChatTranscriptStore)
    }

    @Test
    fun `view model factory creates the create studio view model`() {
        val container = DefaultAppContainer(context)
        val vm: ViewModel = container.viewModelFactory.create(CreateStudioViewModel::class.java, CreationExtras.Empty)
        assertTrue(vm is CreateStudioViewModel)
    }

    @Test
    fun `all 6 repositories survive refreshSession and rebuild on sign-out and account switch`() =
        runBlocking {
            ApiConfig.overrideBaseUrl = "https://api.example"
            val container = DefaultAppContainer(context)
            val jwtA1 = fakeJwt(sub = "user-a", jti = "1")
            val jwtA2 = fakeJwt(sub = "user-a", jti = "2")
            val jwtB1 = fakeJwt(sub = "user-b", jti = "1")

            TokenStore.token = jwtA1
            TokenStore.rememberRefreshToken("refresh-a1")

            val convA = container.conversationsRepository
            val agentsA = container.agentsRepository
            val skillsA = container.skillsRepository
            val memoryA = container.memoryRepository
            val artifactsA = container.artifactsRepository
            val channelsA = container.chatChannelsRepository

            // Simulated hourly JWT rotation for the same user must keep all 6 repositories intact.
            val refreshTransport =
                HttpTransport { _, _, _, _ ->
                    """{"session":{"accessToken":"$jwtA2","refreshToken":"refresh-a2"}}"""
                }
            assertEquals(jwtA2, TokenStore.refreshSession(jwtA1, refreshTransport))

            assertSame(convA, container.conversationsRepository)
            assertSame(agentsA, container.agentsRepository)
            assertSame(skillsA, container.skillsRepository)
            assertSame(memoryA, container.memoryRepository)
            assertSame(artifactsA, container.artifactsRepository)
            assertSame(channelsA, container.chatChannelsRepository)

            // Switching to a different account must rebuild all 6 repositories.
            TokenStore.token = jwtB1
            val convB = container.conversationsRepository
            val agentsB = container.agentsRepository
            val skillsB = container.skillsRepository
            val memoryB = container.memoryRepository
            val artifactsB = container.artifactsRepository
            val channelsB = container.chatChannelsRepository

            assertNotSame(convA, convB)
            assertNotSame(agentsA, agentsB)
            assertNotSame(skillsA, skillsB)
            assertNotSame(memoryA, memoryB)
            assertNotSame(artifactsA, artifactsB)
            assertNotSame(channelsA, channelsB)

            // Explicit sign-out must rebuild all 6 repositories again.
            TokenStore.clear()
            assertNotSame(convB, container.conversationsRepository)
            assertNotSame(agentsB, container.agentsRepository)
            assertNotSame(skillsB, container.skillsRepository)
            assertNotSame(memoryB, container.memoryRepository)
            assertNotSame(artifactsB, container.artifactsRepository)
            assertNotSame(channelsB, container.chatChannelsRepository)
        }

    @Test
    fun `syncRealtimeConnection pushes rotated token in place without re-fetching session or reconnecting`() =
        runBlocking {
            ApiConfig.overrideBaseUrl = "https://api.example"
            var sessionFetches = 0
            val accountTransport =
                HttpTransport { _, url, _, _ ->
                    if (url.endsWith("/api/account/session")) sessionFetches++
                    """
                    {
                      "configured": true,
                      "aiAccess": true,
                      "user": {"id": "user-a", "email": "a@example.com"},
                      "realtime": {
                        "enabled": true,
                        "url": "https://proj.supabase.co",
                        "anonKey": "anon-1",
                        "tables": ["dua_messages"]
                      }
                    }
                    """.trimIndent()
                }
            val accountDataSource =
                RemoteAccountDataSource(
                    JsonHttpClient(transport = accountTransport, tokenProvider = TokenStore.provider),
                )
            val sentFrames = mutableListOf<String>()
            var socketCount = 0
            val listeners = mutableListOf<LiveSocketListener>()
            val socketFactory =
                LiveSocketFactory { _, listener ->
                    socketCount++
                    listeners += listener
                    object : LiveSocket {
                        override fun send(text: String): Boolean {
                            sentFrames += text
                            return true
                        }

                        override fun close(code: Int) {}
                    }
                }
            val realtimeClient = SupabaseRealtimeClient(socketFactory = socketFactory)
            val container =
                DefaultAppContainer(
                    context = context,
                    accountDataSourceOverride = accountDataSource,
                    realtimeClientOverride = realtimeClient,
                )

            val jwtA1 = fakeJwt(sub = "user-a", jti = "1")
            val jwtA2 = fakeJwt(sub = "user-a", jti = "2")
            TokenStore.token = jwtA1
            TokenStore.rememberRefreshToken("refresh-1")

            container.syncRealtimeConnection(jwtA1)
            assertEquals(1, sessionFetches)
            assertEquals(1, socketCount)
            val fakeSock =
                object : LiveSocket {
                    override fun send(text: String): Boolean {
                        sentFrames += text
                        return true
                    }

                    override fun close(code: Int) {}
                }
            listeners[0].onOpen(fakeSock)
            assertEquals(1, sentFrames.size)

            // Rotate token via refreshSession and sync Realtime again.
            val refreshTransport =
                HttpTransport { _, _, _, _ ->
                    """{"session":{"accessToken":"$jwtA2","refreshToken":"refresh-2"}}"""
                }
            assertEquals(jwtA2, TokenStore.refreshSession(jwtA1, refreshTransport))
            container.syncRealtimeConnection(jwtA2)

            assertEquals(1, sessionFetches)
            assertEquals(1, socketCount)
            assertEquals(2, sentFrames.size)
            val updateJson = JSONObject(sentFrames[1])
            assertEquals("realtime:public", updateJson.getString("topic"))
            assertEquals("access_token", updateJson.getString("event"))
            assertEquals(jwtA2, updateJson.getJSONObject("payload").getString("access_token"))

            container.syncRealtimeConnection(null)
        }

    @Test
    fun `notifyForegroundResume refreshes artifacts once without emitting Loading over loaded state`() =
        runBlocking {
            val fetchCount = AtomicInteger(0)
            val resumeRefreshDone = CompletableDeferred<Unit>()
            val seed =
                listOf(
                    ArtifactItem(id = "a1", title = "Doc 1", type = "Document", timestamp = "Now", sizeBytes = 10L),
                )
            val inner = InMemoryArtifactsDataSource(seed = seed, loadDelayMs = 0L)
            val countingSource =
                object : ArtifactsDataSource by inner {
                    override suspend fun getArtifacts(
                        q: String?,
                        type: String?,
                        source: String?,
                        bookmarked: Boolean?,
                        cursor: String?,
                        limit: Int,
                    ): CursorPage<ArtifactItem> {
                        val n = fetchCount.incrementAndGet()
                        val page = inner.getArtifacts(q, type, source, bookmarked, cursor, limit)
                        if (n == 2) resumeRefreshDone.complete(Unit)
                        return page
                    }
                }
            val repo = ArtifactsRepository(dataSource = countingSource)
            repo.load()
            assertEquals(1, fetchCount.get())
            assertTrue(repo.state.value is ArtifactsUiState.Loaded)

            val container =
                DefaultAppContainer(
                    context = context,
                    accountDataSourceOverride = null,
                    realtimeClientOverride = null,
                    artifactsRepositoryOverride = repo,
                )
            TokenStore.token = fakeJwt(sub = "owner", jti = "resume-1")

            val observedStates = CopyOnWriteArrayList<ArtifactsUiState>()
            val collector =
                launch(Dispatchers.Unconfined) {
                    repo.state.collect { observedStates += it }
                }
            try {
                container.notifyForegroundResume()
                withTimeout(5_000) {
                    resumeRefreshDone.await()
                    repo.isRefreshing.first { !it }
                }
            } finally {
                collector.cancel()
            }

            assertEquals(2, fetchCount.get())
            assertEquals(2, repo.loadCount)
            assertFalse(
                "Foreground resume refresh must never emit Loading over a loaded list",
                observedStates.any { it is ArtifactsUiState.Loading },
            )
            assertTrue(repo.state.value is ArtifactsUiState.Loaded)
        }

    @Test
    fun `concurrent SpaceSaveEvents and realtime dua_artifacts INSERT coalesce into one active refresh`() =
        runBlocking {
            ApiConfig.overrideBaseUrl = "https://api.example"
            val fetchCount = AtomicInteger(0)
            val firstRefreshEntered = CompletableDeferred<Unit>()
            val releaseFirstRefresh = CompletableDeferred<Unit>()
            val seed =
                listOf(
                    ArtifactItem(id = "a1", title = "Doc 1", type = "Document", timestamp = "Now", sizeBytes = 10L),
                )
            val inner = InMemoryArtifactsDataSource(seed = seed, loadDelayMs = 0L)
            val gatedSource =
                object : ArtifactsDataSource by inner {
                    override suspend fun getArtifacts(
                        q: String?,
                        type: String?,
                        source: String?,
                        bookmarked: Boolean?,
                        cursor: String?,
                        limit: Int,
                    ): CursorPage<ArtifactItem> {
                        val call = fetchCount.incrementAndGet()
                        if (call == 2) {
                            firstRefreshEntered.complete(Unit)
                            releaseFirstRefresh.await()
                        }
                        return inner.getArtifacts(q, type, source, bookmarked, cursor, limit)
                    }
                }
            val repo = ArtifactsRepository(dataSource = gatedSource)
            repo.load()
            assertEquals(1, fetchCount.get())

            val accountTransport =
                HttpTransport { _, _, _, _ ->
                    """
                    {
                      "configured": true,
                      "ai_access": true,
                      "user": {"id": "owner", "email": "owner@example.com"},
                      "realtime": {
                        "enabled": true,
                        "url": "https://proj.supabase.co",
                        "anonKey": "anon-1",
                        "tables": ["dua_artifacts"]
                      }
                    }
                    """.trimIndent()
                }
            val accountDataSource =
                RemoteAccountDataSource(
                    JsonHttpClient(transport = accountTransport, tokenProvider = TokenStore.provider),
                )
            val listeners = mutableListOf<LiveSocketListener>()
            val sockets = mutableListOf<LiveSocket>()
            val socketFactory =
                LiveSocketFactory { _, listener ->
                    listeners += listener
                    object : LiveSocket {
                        override fun send(text: String): Boolean = true

                        override fun close(code: Int) {}
                    }.also { sockets += it }
                }
            val realtimeClient = SupabaseRealtimeClient(socketFactory = socketFactory)
            val container =
                DefaultAppContainer(
                    context = context,
                    accountDataSourceOverride = accountDataSource,
                    realtimeClientOverride = realtimeClient,
                    artifactsRepositoryOverride = repo,
                )
            val jwt = fakeJwt(sub = "owner", jti = "coalesce-1")
            TokenStore.token = jwt
            container.syncRealtimeConnection(jwt)
            assertEquals(true, container.aiAccess.value)
            listeners[0].onOpen(sockets[0])

            val observedStates = CopyOnWriteArrayList<ArtifactsUiState>()
            val stateCollector =
                launch(Dispatchers.Unconfined) {
                    repo.state.collect { observedStates += it }
                }
            val insertSeen = CompletableDeferred<Unit>()
            val eventCollector =
                launch(Dispatchers.Unconfined) {
                    container.realtimeEvents.collect { event ->
                        if (event.table == "dua_artifacts" && event.eventType == "INSERT") {
                            insertSeen.complete(Unit)
                        }
                    }
                }

            try {
                // 1. Realtime INSERT starts the first refresh and suspends in flight.
                val insertFrame =
                    """{"event":"postgres_changes","payload":{"data":""" +
                        """{"table":"dua_artifacts","type":"INSERT","record":{"id":"a2"}}}}"""
                listeners[0].onMessage(insertFrame)
                withTimeout(5_000) {
                    insertSeen.await()
                    firstRefreshEntered.await()
                }

                // 2. Space save arrives once while that refresh is still in flight and joins it.
                SpaceSaveEvents.emit(SpaceSavedEvent(SpaceSavedEvent.Target.Artifact, id = "a2"))
                delay(150)

                // 3. Release the single in-flight fetch and wait for refresh to settle.
                releaseFirstRefresh.complete(Unit)
                withTimeout(5_000) { repo.isRefreshing.first { !it } }
            } finally {
                stateCollector.cancel()
                eventCollector.cancel()
                container.syncRealtimeConnection(null)
            }

            // Initial preload (1) + one coalesced refresh (1) = 2 total fetches.
            assertEquals(2, fetchCount.get())
            assertEquals(2, repo.loadCount)
            assertFalse(
                "Coalesced realtime refresh must never emit Loading over a loaded list",
                observedStates.any { it is ArtifactsUiState.Loading },
            )
        }

    private fun fakeJwt(
        sub: String,
        jti: String,
    ): String {
        val enc = { s: String ->
            Base64.encodeToString(
                s.toByteArray(Charsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
            )
        }
        return "${enc("""{"alg":"HS256","typ":"JWT"}""")}.${enc("""{"sub":"$sub","jti":"$jti"}""")}.sig"
    }
}
