package ai.duagenai.design.core.di

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.feature.create.ui.CreateStudioViewModel
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.LiveSocket
import ai.duagenai.design.core.network.LiveSocketFactory
import ai.duagenai.design.core.network.LiveSocketListener
import ai.duagenai.design.core.network.SupabaseRealtimeClient
import android.content.Context
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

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
    fun `all 6 repositories survive refreshSession and rebuild on sign-out and account switch`() = runBlocking {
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
        val refreshTransport = HttpTransport { _, _, _, _ ->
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
            val accountTransport = HttpTransport { _, url, _, _ ->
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
            val accountDataSource = RemoteAccountDataSource(
                JsonHttpClient(transport = accountTransport, tokenProvider = TokenStore.provider)
            )
            val sentFrames = mutableListOf<String>()
            var socketCount = 0
            val listeners = mutableListOf<LiveSocketListener>()
            val socketFactory = LiveSocketFactory { _, listener ->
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
            val container = DefaultAppContainer(
                context = context,
                accountDataSourceOverride = accountDataSource,
                realtimeClientOverride = realtimeClient
            )

            val jwtA1 = fakeJwt(sub = "user-a", jti = "1")
            val jwtA2 = fakeJwt(sub = "user-a", jti = "2")
            TokenStore.token = jwtA1
            TokenStore.rememberRefreshToken("refresh-1")

            container.syncRealtimeConnection(jwtA1)
            assertEquals(1, sessionFetches)
            assertEquals(1, socketCount)
            val fakeSock = object : LiveSocket {
                override fun send(text: String): Boolean {
                    sentFrames += text
                    return true
                }

                override fun close(code: Int) {}
            }
            listeners[0].onOpen(fakeSock)
            assertEquals(1, sentFrames.size)

            // Rotate token via refreshSession and sync Realtime again.
            val refreshTransport = HttpTransport { _, _, _, _ ->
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

    private fun fakeJwt(sub: String, jti: String): String {
        val enc = { s: String ->
            Base64.encodeToString(
                s.toByteArray(Charsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
        }
        return "${enc("""{"alg":"HS256","typ":"JWT"}""")}.${enc("""{"sub":"$sub","jti":"$jti"}""")}.sig"
    }
}
