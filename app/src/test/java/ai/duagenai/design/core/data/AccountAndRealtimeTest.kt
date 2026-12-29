package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.LiveSocket
import ai.duagenai.design.core.network.LiveSocketFactory
import ai.duagenai.design.core.network.LiveSocketListener
import ai.duagenai.design.core.network.RealtimeScheduler
import ai.duagenai.design.core.network.RealtimeTableEvent
import ai.duagenai.design.core.network.SupabaseRealtimeClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Account profile and realtime socket tests, kept from an older test
 * class that was removed with the friends feature. They cover code that stays in
 * the app: [RemoteAccountDataSource] (saveDisplayName, updateProfile,
 * savePhoneNumber), [parseAccountSession] and [SupabaseRealtimeClient].
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AccountAndRealtimeTest {
    private data class Call(
        val method: String,
        val url: String,
        val body: String?,
    )

    private class FakeServer(
        private val answer: (Call) -> String,
    ) : HttpTransport {
        val calls = mutableListOf<Call>()

        override fun execute(
            method: String,
            url: String,
            body: String?,
            token: String?,
        ): String {
            val call = Call(method, url, body)
            calls += call
            return answer(call)
        }
    }

    @Before
    fun setUp() {
        ApiConfig.overrideBaseUrl = "https://api.example"
        TokenStore.clear()
    }

    @After
    fun tearDown() {
        TokenStore.clear()
        ApiConfig.overrideBaseUrl = null
    }

    private fun account(server: FakeServer) =
        RemoteAccountDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))

    @Test
    fun `saving the name sends it for the signed-in account only`() {
        val server =
            FakeServer { call ->
                when (call.method) {
                    "GET" -> {
                        """{"configured":true,"user":{"id":"user-1","email":"friend@example.com","displayName":""}}"""
                    }

                    else -> {
                        """{"profileUpdated":true,"user":{"id":"user-1","displayName":"Ali Khan"}}"""
                    }
                }
            }

        val saved = runBlocking { account(server).saveDisplayName("  Ali Khan ") }

        assertEquals("Ali Khan", saved)
        assertEquals(
            listOf("GET https://api.example/api/account/session", "PUT https://api.example/api/account/profile"),
            server.calls.map { "${it.method} ${it.url}" },
        )
        val sent = JSONObject(server.calls.last().body!!)
        assertEquals("Ali Khan", sent.getString("displayName"))
        assertEquals("user-1", sent.getString("expectedAccountId"))
    }

    @Test
    fun `saving the name while signed out never sends a PUT`() {
        val server = FakeServer { """{"configured":true,"user":null}""" }

        val error = runCatching { runBlocking { account(server).saveDisplayName("Ali") } }.exceptionOrNull()

        assertTrue("expected ApiError, got $error", error is ApiError)
        assertEquals(listOf("GET"), server.calls.map { it.method })
    }

    @Test
    fun `parseAccountSession extracts profile fields and realtime config`() {
        val body =
            """
            {
              "user": {
                "id": "u-1",
                "email": "dua@example.com",
                "displayName": "Dua User",
                "about": "Builder",
                "username": "duauser",
                "phoneNumber": "+919876543210",
                "links": "https://duagenai.ai",
                "location": "Bengaluru",
                "gender": "Non-binary",
                "tags": ["kotlin", "compose"]
              },
              "realtime": {
                "enabled": true,
                "url": "https://proj.supabase.co",
                "anonKey": "anon-123",
                "tables": ["dua_artifacts", "dua_messages"]
              }
            }
            """.trimIndent()
        val snap = parseAccountSession(body)
        assertEquals("Dua User", snap.user?.displayName)
        assertEquals("Bengaluru", snap.user?.location)
        assertEquals("Non-binary", snap.user?.gender)
        assertEquals(listOf("kotlin", "compose"), snap.user?.tags)
        assertTrue(snap.realtime?.enabled == true)
        assertEquals("https://proj.supabase.co", snap.realtime?.url)
        assertEquals(listOf("dua_artifacts", "dua_messages"), snap.realtime?.tables)
    }

    @Test
    fun `updateProfile sends extended fields and savePhoneNumber puts phone`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    when {
                        call.url.endsWith("/api/account/session") -> {
                            """{"user":{"id":"u-1"}}"""
                        }

                        call.url.endsWith("/api/account/profile") -> {
                            """{"user":{"id":"u-1","displayName":"Dua","location":"Delhi",""" +
                                """"gender":"Male","tags":["ai","mobile"]}}"""
                        }

                        call.url.endsWith("/api/account/phone") -> {
                            """{"user":{"id":"u-1","phoneNumber":"+911234567890"}}"""
                        }

                        else -> {
                            """{"ok":true}"""
                        }
                    }
                }
            val account = RemoteAccountDataSource(JsonHttpClient(transport = server, tokenProvider = { "tok" }))

            val profile =
                account.updateProfile(
                    location = "Delhi",
                    gender = "Male",
                    tags = listOf("ai", "mobile"),
                )
            assertEquals("Delhi", profile.location)
            assertEquals("Male", profile.gender)
            assertEquals(listOf("ai", "mobile"), profile.tags)
            assertTrue(server.calls.any { it.method == "PUT" && it.url.endsWith("/api/account/profile") })

            val phone = account.savePhoneNumber("+911234567890")
            assertEquals("+911234567890", phone)
            assertTrue(server.calls.any { it.method == "PUT" && it.url.endsWith("/api/account/phone") })
        }

    @Test
    fun `SupabaseRealtimeClient builds websocket url, join frame, and parses events`() {
        assertEquals(
            "wss://proj.supabase.co/realtime/v1/websocket?apikey=anon-1&vsn=1.0.0",
            SupabaseRealtimeClient.buildRealtimeWebSocketUrl("https://proj.supabase.co/", "anon-1"),
        )
        assertNull(SupabaseRealtimeClient.buildRealtimeWebSocketUrl("http://localhost:54321", "anon-1"))

        val joinJson =
            JSONObject(
                SupabaseRealtimeClient.buildPhoenixJoinMessage(
                    userToken = "jwt-tok",
                    tables = listOf("dua_messages", "dua_artifacts"),
                    ref = 1,
                ),
            )
        assertEquals("realtime:public", joinJson.getString("topic"))
        assertEquals("phx_join", joinJson.getString("event"))
        val changes = joinJson.getJSONObject("payload").getJSONObject("config").getJSONArray("postgres_changes")
        assertEquals(2, changes.length())

        val parsed =
            SupabaseRealtimeClient.parseRealtimeTableEvent(
                """{"topic":"realtime:public","event":"postgres_changes","payload":{"data":{"table":"dua_messages","type":"INSERT","record":{"conversation_id":"conv-1"}}}}""",
            )
        assertEquals("dua_messages", parsed?.table)
        assertEquals("INSERT", parsed?.eventType)
        assertEquals("conv-1", parsed?.conversationId)
        assertNull(SupabaseRealtimeClient.parseRealtimeTableEvent("""{"event":"phx_reply"}"""))
    }

    @Test
    fun `SupabaseRealtimeClient reconnects after onClosed or onFailure with backoff and ignores superseded sockets`() {
        val sockets = mutableListOf<Pair<LiveSocketListener, MutableList<String>>>()
        val closedCounts = mutableListOf<Int>()
        val factory =
            LiveSocketFactory { _, listener ->
                val sent = mutableListOf<String>()
                val idx = sockets.size
                closedCounts += 0
                sockets += listener to sent
                object : LiveSocket {
                    override fun send(text: String): Boolean {
                        sent += text
                        return true
                    }

                    override fun close(code: Int) {
                        closedCounts[idx] = closedCounts[idx] + 1
                    }
                }
            }
        val scheduled = mutableListOf<Pair<Long, Runnable>>()
        val cancelledFlags = mutableListOf<Boolean>()
        val scheduler =
            RealtimeScheduler { delayMs, task ->
                val idx = scheduled.size
                scheduled += delayMs to task
                cancelledFlags += false
                { cancelledFlags[idx] = true }
            }
        val delays = mutableListOf<Int>()
        val client =
            SupabaseRealtimeClient(
                socketFactory = factory,
                scheduler = scheduler,
                delayProvider = { attempt ->
                    delays += attempt
                    SupabaseRealtimeClient.defaultReconnectDelayMs(attempt, randomUnit = 0.5)
                },
            )
        val received = mutableListOf<RealtimeTableEvent>()
        client.connect("https://proj.supabase.co", "anon-1", "jwt-1", listOf("dua_messages")) {
            received += it
        }
        assertEquals(1, sockets.size)
        val sock0 =
            object : LiveSocket {
                override fun send(text: String) = sockets[0].second.add(text)

                override fun close(code: Int) {}
            }
        sockets[0].first.onOpen(sock0)
        assertEquals(1, sockets[0].second.size)

        // Drop socket 0 -> schedules attempt 1
        sockets[0].first.onClosed(1006)
        assertEquals(listOf(1), delays)
        assertEquals(1, scheduled.size)
        assertTrue(scheduled[0].first in 1_000L..1_250L)

        // While socket 0 is dead, calling connect() again is NOT blocked by stale state if not scheduled or if disconnected,
        // and firing the scheduled reconnect opens socket 1.
        scheduled[0].second.run()
        assertEquals(2, sockets.size)

        // Late onFailure from superseded socket 0 is ignored (does not drop socket 1 or schedule another retry)
        sockets[0].first.onFailure(RuntimeException("late error"))
        sockets[0]
            .first
            .onMessage(
                """{"event":"postgres_changes","payload":{"data":{"table":"dua_messages","type":"INSERT","record":{"conversation_id":"c-old"}}}}""",
            )
        assertEquals(1, scheduled.size)
        assertTrue(received.isEmpty())

        // Socket 1 fails before opening -> schedules attempt 1 (wait: reconnectAttempt was still 1 -> becomes 2 -> 2s..2.5s!)
        sockets[1].first.onFailure(RuntimeException("network drop"))
        assertEquals(2, scheduled.size)
        assertTrue(scheduled[1].first in 2_000L..2_500L)

        // Run retry 2 -> socket 2 opens cleanly and resets attempt counter
        scheduled[1].second.run()
        assertEquals(3, sockets.size)
        val sock2 =
            object : LiveSocket {
                override fun send(text: String) = sockets[2].second.add(text)

                override fun close(code: Int) {}
            }
        sockets[2].first.onOpen(sock2)
        sockets[2]
            .first
            .onMessage(
                """{"event":"postgres_changes","payload":{"data":{"table":"dua_messages","type":"INSERT","record":{"conversation_id":"c-live"}}}}""",
            )
        assertEquals(listOf("c-live"), received.mapNotNull { it.conversationId })

        client.disconnect()
    }

    @Test
    fun `SupabaseRealtimeClient does not reconnect after explicit disconnect`() {
        val listeners = mutableListOf<LiveSocketListener>()
        var closes = 0
        val factory =
            LiveSocketFactory { _, listener ->
                listeners += listener
                object : LiveSocket {
                    override fun send(text: String) = true

                    override fun close(code: Int) {
                        closes++
                    }
                }
            }
        val scheduled = mutableListOf<Runnable>()
        var cancelled = 0
        val scheduler =
            RealtimeScheduler { _, task ->
                scheduled += task
                { cancelled++ }
            }
        val client = SupabaseRealtimeClient(socketFactory = factory, scheduler = scheduler)

        client.connect("https://proj.supabase.co", "anon-1", "jwt-1", listOf("dua_messages")) {}
        assertEquals(1, listeners.size)

        // Drop schedules a retry, then explicit disconnect cancels it and refuses further retries/callbacks
        listeners[0].onClosed(1006)
        assertEquals(1, scheduled.size)

        client.disconnect()
        assertEquals(1, cancelled)

        // Running the already-queued runnable is a no-op
        scheduled[0].run()
        assertEquals(1, listeners.size)

        // Late onFailure/onClosed after disconnect schedules nothing
        listeners[0].onFailure(RuntimeException("after disconnect"))
        assertEquals(1, scheduled.size)
        assertTrue(closes >= 0)
    }

    @Test
    fun `defaultReconnectDelayMs grows exponentially with jitter within 1s to 30s`() {
        assertEquals(1_000L, SupabaseRealtimeClient.defaultReconnectDelayMs(1, randomUnit = 0.0))
        assertTrue(SupabaseRealtimeClient.defaultReconnectDelayMs(1, randomUnit = 0.99) in 1_000L..1_250L)
        assertTrue(SupabaseRealtimeClient.defaultReconnectDelayMs(2, randomUnit = 0.5) in 2_000L..2_500L)
        assertTrue(SupabaseRealtimeClient.defaultReconnectDelayMs(4, randomUnit = 0.5) in 8_000L..10_000L)
        assertEquals(30_000L, SupabaseRealtimeClient.defaultReconnectDelayMs(6, randomUnit = 0.5))
        assertEquals(30_000L, SupabaseRealtimeClient.defaultReconnectDelayMs(10, randomUnit = 0.99))
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `SupabaseRealtimeClient updateAccessToken sends Phoenix access_token frame without reconnecting and uses updated token on reconnect`() {
        val sockets = mutableListOf<Pair<LiveSocketListener, MutableList<String>>>()
        val factory =
            LiveSocketFactory { _, listener ->
                val sent = mutableListOf<String>()
                sockets += listener to sent
                object : LiveSocket {
                    override fun send(text: String): Boolean {
                        sent += text
                        return true
                    }

                    override fun close(code: Int) {}
                }
            }
        val scheduled = mutableListOf<Runnable>()
        val scheduler =
            RealtimeScheduler { _, task ->
                scheduled += task
                {}
            }
        val client = SupabaseRealtimeClient(socketFactory = factory, scheduler = scheduler)

        client.connect("https://proj.supabase.co", "anon-1", "jwt-old", listOf("dua_messages")) {}
        assertEquals(1, sockets.size)
        val sock0 =
            object : LiveSocket {
                override fun send(text: String) = sockets[0].second.add(text)

                override fun close(code: Int) {}
            }
        sockets[0].first.onOpen(sock0)
        assertEquals(1, sockets[0].second.size)
        assertEquals("jwt-old", JSONObject(sockets[0].second[0]).getJSONObject("payload").getString("access_token"))

        // Update token in place: sends one Phoenix access_token frame on the existing socket, zero new sockets.
        assertTrue(client.updateAccessToken("jwt-new"))
        assertEquals(1, sockets.size)
        assertEquals(2, sockets[0].second.size)
        val accessFrame = JSONObject(sockets[0].second[1])
        assertEquals("realtime:public", accessFrame.getString("topic"))
        assertEquals("access_token", accessFrame.getString("event"))
        assertEquals("jwt-new", accessFrame.getJSONObject("payload").getString("access_token"))

        // If the socket later drops and reconnects, the new phx_join must use the updated token.
        sockets[0].first.onClosed(1006)
        assertEquals(1, scheduled.size)
        scheduled[0].run()
        assertEquals(2, sockets.size)
        val sock1 =
            object : LiveSocket {
                override fun send(text: String) = sockets[1].second.add(text)

                override fun close(code: Int) {}
            }
        sockets[1].first.onOpen(sock1)
        assertEquals(1, sockets[1].second.size)
        val rejoinFrame = JSONObject(sockets[1].second[0])
        assertEquals("phx_join", rejoinFrame.getString("event"))
        assertEquals("jwt-new", rejoinFrame.getJSONObject("payload").getString("access_token"))

        client.disconnect()
    }
}
