package ai.duagenai.design.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Friend circle invites: a friend joins with `inviteCode` on sign-up, and the
 * owner creates, lists, cancels and removes through `/api/invites` and
 * `/api/members` (backend `invites.mjs`).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FriendInvitesTest {

    private data class Call(val method: String, val url: String, val body: String?)

    private class FakeServer(private val answer: (Call) -> String) : HttpTransport {
        val calls = mutableListOf<Call>()
        override fun execute(method: String, url: String, body: String?, token: String?): String {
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

    private fun invites(server: FakeServer) =
        RemoteInvitesDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))

    @Test
    fun `sign up sends the invite code and reports that the email must be confirmed`() {
        val server = FakeServer { """{"configured":true,"confirmationRequired":true,"message":"Check your email."}""" }

        val result = runBlocking { account(server).emailSignup(" friend@example.com ", "friend-password", " DUA-7K3P-QX9M ") }

        assertEquals(SignupResult.ConfirmEmail("Check your email."), result)
        val call = server.calls.single()
        assertEquals("https://api.example/api/account/email-signup", call.url)
        val sent = JSONObject(call.body!!)
        assertEquals("friend@example.com", sent.getString("email"))
        assertEquals("DUA-7K3P-QX9M", sent.getString("inviteCode"))
        assertNull("no session is stored before the email is confirmed", TokenStore.token)
    }

    @Test
    fun `sign up that returns a session stores both tokens`() {
        val server = FakeServer { """{"session":{"accessToken":"access-1","refreshToken":"refresh-1"}}""" }

        val result = runBlocking { account(server).emailSignup("friend@example.com", "friend-password", "DUA-7K3P-QX9M") }

        assertEquals(SignupResult.SignedIn("access-1"), result)
        assertEquals("access-1", TokenStore.token)
    }

    @Test
    fun `sign in sends an invite code only when one is given`() {
        val server = FakeServer { """{"session":{"accessToken":"access-2","refreshToken":"refresh-2"}}""" }
        val source = account(server)

        runBlocking { source.emailLogin("friend@example.com", "friend-password") }
        runBlocking { source.emailLogin("friend@example.com", "friend-password", inviteCode = "DUA-7K3P-QX9M") }
        runBlocking { source.emailLogin("friend@example.com", "friend-password", inviteCode = "  ") }

        val sent = server.calls.map { JSONObject(it.body!!) }
        assertFalse(sent[0].has("inviteCode"))
        assertEquals("DUA-7K3P-QX9M", sent[1].getString("inviteCode"))
        assertFalse(sent[2].has("inviteCode"))
    }

    @Test
    fun `a wrong invite code shows the server's message`() {
        val server = FakeServer {
            throw HttpStatusException(403, """{"error":"This invite code is wrong, used or expired. Ask the owner for a new one."}""")
        }

        val error = runCatching {
            runBlocking { account(server).emailSignup("friend@example.com", "friend-password", "DUA-AAAA-BBBB") }
        }.exceptionOrNull()

        assertTrue("expected ApiError, got $error", error is ApiError)
        assertEquals("This invite code is wrong, used or expired. Ask the owner for a new one.", (error as ApiError).userMessage)
    }

    @Test
    fun `the owner loads, creates, cancels and removes`() {
        val server = FakeServer { call ->
            when {
                call.method == "GET" -> """{"limit":20,"invites":[{"id":"inv-1","createdAt":"2026-12-01T00:00:00Z","expiresAt":"2026-12-08T00:00:00Z","status":"active"}],"members":[{"userId":"user-1","email":"friend@example.com","joinedAt":"2026-12-01T00:00:00Z"}]}"""
                call.method == "POST" -> """{"code":"DUA-7K3P-QX9M","invite":{"id":"inv-2","createdAt":"2026-12-01T00:00:00Z","expiresAt":"2026-12-08T00:00:00Z","status":"active"}}"""
                else -> """{"ok":true}"""
            }
        }
        val source = invites(server)

        val circle = runBlocking { source.load() }
        val created = runBlocking { source.create() }
        runBlocking { source.revoke("inv-1") }
        runBlocking { source.removeMember("user-1") }

        assertEquals(20, circle.limit)
        assertEquals(listOf("friend@example.com"), circle.members.map { it.email })
        assertEquals(listOf("active"), circle.invites.map { it.status })
        assertEquals("DUA-7K3P-QX9M", created.code)
        assertEquals(
            listOf(
                "GET https://api.example/api/invites",
                "POST https://api.example/api/invites",
                "DELETE https://api.example/api/invites/inv-1",
                "DELETE https://api.example/api/members/user-1",
            ),
            server.calls.map { "${it.method} ${it.url}" },
        )
    }

    @Test
    fun `saving the name sends it for the signed-in account only`() {
        val server = FakeServer { call ->
            when (call.method) {
                "GET" -> """{"configured":true,"user":{"id":"user-1","email":"friend@example.com","displayName":""}}"""
                else -> """{"profileUpdated":true,"user":{"id":"user-1","displayName":"Ali Khan"}}"""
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
    fun `a body without the lists is not shown as an empty circle`() {
        assertNull(parseFriendCircle("""{"ok":true}"""))
        assertNull(parseFriendCircle("not json"))
    }

    @Test
    fun `parseAccountSession extracts profile fields and realtime config`() {
        val body = """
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
    fun `updateProfile sends extended fields and savePhoneNumber puts phone`() = runBlocking {
        val server = FakeServer { call ->
            when {
                call.url.endsWith("/api/account/session") -> """{"user":{"id":"u-1"}}"""
                call.url.endsWith("/api/account/profile") -> """{"user":{"id":"u-1","displayName":"Dua","location":"Delhi","gender":"Male","tags":["ai","mobile"]}}"""
                call.url.endsWith("/api/account/phone") -> """{"user":{"id":"u-1","phoneNumber":"+911234567890"}}"""
                else -> """{"ok":true}"""
            }
        }
        val account = RemoteAccountDataSource(JsonHttpClient(transport = server, tokenProvider = { "tok" }))

        val profile = account.updateProfile(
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

        val joinJson = JSONObject(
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

        val parsed = SupabaseRealtimeClient.parseRealtimeTableEvent(
            """{"topic":"realtime:public","event":"postgres_changes","payload":{"data":{"table":"dua_messages","type":"INSERT","record":{"conversation_id":"conv-1"}}}}""",
        )
        assertEquals("dua_messages", parsed?.table)
        assertEquals("INSERT", parsed?.eventType)
        assertEquals("conv-1", parsed?.conversationId)
        assertNull(SupabaseRealtimeClient.parseRealtimeTableEvent("""{"event":"phx_reply"}"""))
    }
}
