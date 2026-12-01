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
 * Friend groups (backend Phase 2): a group is marked with [FRIEND_GROUP_AGENT_ID]
 * or shared by someone else (`mine: false`), and [RemoteGroupsDataSource] reads
 * and posts messages and manages members under `/api/conversations/:id`.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FriendGroupsTest {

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
    }

    @After
    fun tearDown() {
        ApiConfig.overrideBaseUrl = null
    }

    private fun source(server: FakeServer) = RemoteGroupsDataSource(JsonHttpClient(transport = server))

    @Test
    fun `a shared or marked conversation is a friend group, an AI chat is not`() {
        val list = parseConversations(
            """{"conversations":[
              {"id":"c1","title":"Mine AI","agentId":"dua-agent","ownerId":"u1","mine":true},
              {"id":"c2","title":"Weekend","agentId":"friend-group","ownerId":"u1","mine":true},
              {"id":"c3","title":"Shared","agentId":"dua-agent","ownerId":"u2","mine":false},
              {"id":"c4","title":"Old backend","agentId":"dua-agent"}]}""",
        )
        assertEquals(listOf(false, true, true, false), list.map { it.isFriendGroup })
        assertEquals("u2", list[2].ownerId)
        assertTrue("an older backend without the field means mine", list[3].mine)
    }

    @Test
    fun `create marks the conversation as a friend group`() {
        val server = FakeServer { """{"conversation":{"id":"g1","title":"Weekend","agentId":"friend-group","ownerId":"u1","mine":true}}""" }

        val group = runBlocking { source(server).create("  Weekend ") }

        assertEquals("g1", group.id)
        assertTrue(group.isFriendGroup)
        val sent = JSONObject(server.calls.single().body!!)
        assertEquals("Weekend", sent.getString("title"))
        assertEquals(FRIEND_GROUP_AGENT_ID, sent.getString("agentId"))
    }

    @Test
    fun `messages keep the sender, and send posts only the content`() {
        val server = FakeServer { call ->
            when (call.method) {
                "GET" -> """{"messages":[
                  {"id":"m1","role":"user","content":"Hi","senderId":null,"createdAt":"t1"},
                  {"id":"m2","role":"user","content":"Me!","senderId":"u2","createdAt":"t2"}],"hasMore":false}"""
                else -> """{"message":{"id":"m3","role":"user","content":"Hello","senderId":"u1","createdAt":"t3"}}"""
            }
        }
        val groups = source(server)

        val messages = runBlocking { groups.messages("g1") }
        val sent = runBlocking { groups.send("g1", "  Hello ") }

        assertNull("a message from before groups has no sender", messages[0].senderId)
        assertEquals("u2", messages[1].senderId)
        assertEquals("u1", sent.senderId)
        assertEquals("""{"content":"Hello"}""", server.calls.last().body)
        assertEquals(
            listOf("GET https://api.example/api/conversations/g1/messages?limit=200", "POST https://api.example/api/conversations/g1/messages"),
            server.calls.map { "${it.method} ${it.url}" },
        )
    }

    @Test
    fun `members, add, remove and the circle use their routes`() {
        val server = FakeServer { call ->
            when {
                call.url.endsWith("/api/profiles") -> """{"profiles":[{"userId":"u1","displayName":"Fareed","avatarUrl":"","role":"owner"},{"userId":"u2","displayName":"Ali","avatarUrl":"","role":"friend"}]}"""
                call.url.endsWith("/api/account/session") -> """{"configured":true,"user":{"id":"u1"}}"""
                call.method == "GET" -> """{"ownerId":"u1","members":[{"userId":"u2","addedAt":"t"}]}"""
                else -> "{}"
            }
        }
        val groups = source(server)

        val members = runBlocking { groups.members("g1") }
        runBlocking { groups.addMember("g1", "u3") }
        runBlocking { groups.removeMember("g1", "u2") }
        val circle = runBlocking { groups.circle() }
        val me = runBlocking { groups.accountId() }

        assertEquals(GroupMembers("u1", listOf("u2")), members)
        assertEquals(listOf("Fareed", "Ali"), circle.map { it.displayName })
        assertEquals("u1", me)
        assertEquals("""{"userId":"u3"}""", server.calls[1].body)
        assertEquals(
            listOf(
                "GET https://api.example/api/conversations/g1/members",
                "POST https://api.example/api/conversations/g1/members",
                "DELETE https://api.example/api/conversations/g1/members/u2",
                "GET https://api.example/api/profiles",
                "GET https://api.example/api/account/session",
            ),
            server.calls.map { "${it.method} ${it.url}" },
        )
    }

    @Test
    fun `a body without the list is an error, not an empty group`() {
        val server = FakeServer { """{"ok":true}""" }
        val error = runCatching { runBlocking { source(server).messages("g1") } }.exceptionOrNull()
        assertTrue("expected ApiError, got $error", error is ApiError)
        assertFalse(error?.message.isNullOrBlank())
    }
}
