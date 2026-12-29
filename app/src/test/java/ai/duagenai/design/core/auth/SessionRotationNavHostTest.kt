package ai.duagenai.design.core.auth

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.di.AppContainer
import ai.duagenai.design.core.di.DefaultAppContainer
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.LiveSocket
import ai.duagenai.design.core.network.LiveSocketFactory
import ai.duagenai.design.core.network.LiveSocketListener
import ai.duagenai.design.core.network.SupabaseRealtimeClient
import ai.duagenai.design.nav.DuaGenAINavHost
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * End-to-end Robolectric verification that an hourly 401 JWT refresh while
 * [DuaGenAINavHost] is composed triggers only `/api/account/refresh` plus the
 * retried request (0 startup repository/task/profile reloads, 0 `/api/account/session`
 * re-fetches) and 0 WebSocket reconnects (only 1 in-place Phoenix `access_token` frame).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SessionRotationNavHostTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var server: HttpServer
    private lateinit var originalContainer: AppContainer
    private val requests = CopyOnWriteArrayList<String>()
    private val expireOldToken = AtomicBoolean(false)

    private val jwt1 = fakeJwt(sub = "owner-1", jti = "1")
    private val jwt2 = fakeJwt(sub = "owner-1", jti = "2")

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<DuaGenAIApplication>()
        originalContainer = app.container
        TokenStore.clear()
        requests.clear()
        expireOldToken.set(false)

        server =
            HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
                createContext("/") { exchange ->
                    val path = exchange.requestURI.path
                    val auth = exchange.requestHeaders.getFirst("Authorization")
                    requests += "${exchange.requestMethod} $path"
                    // Consume request body if any.
                    exchange.requestBody.use { it.readBytes() }

                    val (status, body) =
                        when {
                            path == "/api/account/refresh" -> {
                                200 to
                                    """{"session":{"accessToken":"$jwt2","refreshToken":"refresh-2"}}"""
                            }

                            expireOldToken.get() && auth == "Bearer $jwt1" -> {
                                401 to
                                    """{"error":"Token expired"}"""
                            }

                            path == "/api/account/session" -> {
                                200 to
                                    """
                                    {
                                      "configured": true,
                                      "aiAccess": true,
                                      "user": {"id": "owner-1", "email": "owner@example.com", "displayName": "Owner"},
                                      "realtime": {
                                        "enabled": true,
                                        "url": "https://proj.supabase.co",
                                        "anonKey": "anon-1",
                                        "tables": ["dua_messages", "dua_artifacts"]
                                      }
                                    }
                                    """.trimIndent()
                            }

                            path.startsWith("/api/conversations") -> {
                                200 to """{"conversations":[]}"""
                            }

                            path.startsWith("/api/agents") -> {
                                200 to """{"agents":[]}"""
                            }

                            path.startsWith("/api/skills") -> {
                                200 to """{"skills":[]}"""
                            }

                            path.startsWith("/api/artifacts") -> {
                                200 to """{"artifacts":[]}"""
                            }

                            path.startsWith("/api/memory") -> {
                                200 to """{"memories":[],"topics":[]}"""
                            }

                            path.startsWith("/api/tasks") -> {
                                200 to """{"tasks":[]}"""
                            }

                            path.startsWith("/api/chat-channels") -> {
                                200 to """{"channels":[]}"""
                            }

                            else -> {
                                200 to """{"ok":true}"""
                            }
                        }
                    val bytes = body.toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(status, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                }
                start()
            }
        ApiConfig.overrideBaseUrl = "http://127.0.0.1:${server.address.port}"
    }

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<DuaGenAIApplication>()
        runBlocking { app.container.syncRealtimeConnection(null) }
        app.container = originalContainer
        TokenStore.clear()
        ApiConfig.overrideBaseUrl = null
        server.stop(0)
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `401 token refresh while DuaGenAINavHost is composed triggers only refresh and retry with zero socket reconnects`() {
        val app = ApplicationProvider.getApplicationContext<DuaGenAIApplication>()
        val socketCreates = AtomicInteger(0)
        val sentFrames = CopyOnWriteArrayList<String>()
        val listeners = CopyOnWriteArrayList<LiveSocketListener>()
        val socketFactory =
            LiveSocketFactory { _, listener ->
                socketCreates.incrementAndGet()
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
        val testContainer =
            DefaultAppContainer(
                context = app,
                accountDataSourceOverride = null,
                realtimeClientOverride = realtimeClient,
            )
        app.container = testContainer

        TokenStore.token = jwt1
        TokenStore.rememberRefreshToken("refresh-1")

        composeRule.setContent {
            // Mirror MainActivity's Realtime sync collector alongside DuaGenAINavHost.
            LaunchedEffect(testContainer) {
                TokenStore.authState.collect { auth ->
                    testContainer.syncRealtimeConnection(auth.token)
                }
            }
            DuaGenAITheme(darkTheme = false) {
                DuaGenAINavHost()
            }
        }

        // Wait for initial startup loads and initial Realtime handshake to complete.
        composeRule.waitUntil(timeoutMillis = 5_000) {
            socketCreates.get() == 1 && requests.size >= 6
        }
        val liveSock =
            object : LiveSocket {
                override fun send(text: String): Boolean {
                    sentFrames += text
                    return true
                }

                override fun close(code: Int) {}
            }
        listeners[0].onOpen(liveSock)
        composeRule.waitForIdle()
        // Allow any in-flight startup IO calls to finish before measuring the rotation.
        Thread.sleep(250)
        composeRule.waitForIdle()

        val initialSockets = socketCreates.get()
        assertEquals(1, initialSockets)
        assertEquals(1, sentFrames.size)
        assertEquals("phx_join", JSONObject(sentFrames[0]).getString("event"))

        // Clear recorded requests and expire jwt1 to simulate the 1-hour JWT expiry.
        requests.clear()
        expireOldToken.set(true)

        val response =
            runBlocking {
                HttpClientProvider.client.requestOrThrow("GET", ApiConfig.url("/api/conversations"))
            }
        assertEquals("""{"conversations":[]}""", response)
        assertEquals(jwt2, TokenStore.token)

        // Let Compose and the authState collector process the token rotation.
        composeRule.waitUntil(timeoutMillis = 5_000) {
            sentFrames.size >= 2
        }
        Thread.sleep(250)
        composeRule.waitForIdle()

        // Only the failed request, the single /api/account/refresh, and the retried request ran.
        assertEquals(
            listOf(
                "GET /api/conversations",
                "POST /api/account/refresh",
                "GET /api/conversations",
            ),
            requests.toList(),
        )
        // Zero WebSocket reconnects; only a single Phoenix access_token frame was pushed in place.
        assertEquals(1, socketCreates.get())
        assertEquals(2, sentFrames.size)
        val tokenFrame = JSONObject(sentFrames[1])
        assertEquals("realtime:public", tokenFrame.getString("topic"))
        assertEquals("access_token", tokenFrame.getString("event"))
        assertEquals(jwt2, tokenFrame.getJSONObject("payload").getString("access_token"))
        assertTrue(
            "Expected zero /api/account/session calls on rotation",
            requests.none { it.contains("/api/account/session") },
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
