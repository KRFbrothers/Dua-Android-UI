package ai.duagenai.design.data

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.screens.SharedArtifactPane
import ai.duagenai.design.screens.SharedArtifactsPane
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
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

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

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
              {"id":"c1","title":"Mine AI","agentId":"dua-ai","ownerId":"u1","mine":true},
              {"id":"c2","title":"Weekend","agentId":"friend-group","ownerId":"u1","mine":true},
              {"id":"c3","title":"Shared","agentId":"dua-ai","ownerId":"u2","mine":false},
              {"id":"c4","title":"Old backend","agentId":"dua-ai"}]}""",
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

    // Step 6: artifact sharing and comments.

    @Test
    fun `share, list shares and unshare hit the artifact share routes`() {
        val server = FakeServer { call ->
            when (call.method) {
                "GET" -> """{"shares":[{"conversationId":"g1","sharedAt":"t"},{"conversationId":"","sharedAt":"t"}]}"""
                else -> "{}"
            }
        }
        val groups = source(server)

        runBlocking { groups.shareArtifact("art 1", "g1") }
        val shares = runBlocking { groups.artifactShares("art 1") }
        runBlocking { groups.unshareArtifact("art 1", "g1") }

        assertEquals(setOf("g1"), shares)
        assertEquals("""{"conversationId":"g1"}""", server.calls[0].body)
        assertEquals(
            listOf(
                "POST https://api.example/api/artifacts/art%201/shares",
                "GET https://api.example/api/artifacts/art%201/shares",
                "DELETE https://api.example/api/artifacts/art%201/shares/g1",
            ),
            server.calls.map { "${it.method} ${it.url}" },
        )
    }

    @Test
    fun `a group's shared artifacts keep the sharer and skip rows without one`() {
        val server = FakeServer {
            """{"artifacts":[
              {"id":"a1","title":"Plan","type":"Document","kind":"document","ownerId":"u2","mine":false,"sharedAt":"t2"},
              {"id":"a2","title":"No owner","type":"Document"},
              {"title":"No id","ownerId":"u2"}]}"""
        }

        val list = runBlocking { source(server).groupArtifacts("g1") }

        assertEquals(1, list.size)
        assertEquals("a1", list[0].artifact.id)
        assertEquals("document", list[0].artifact.kind)
        assertEquals("u2", list[0].ownerId)
        assertFalse(list[0].mine)
        assertEquals("GET https://api.example/api/conversations/g1/artifacts", server.calls.single().let { "${it.method} ${it.url}" })
    }

    @Test
    fun `view and comments pass the owner, and an own artifact sends none`() {
        val server = FakeServer { call ->
            when {
                call.url.contains("/view") -> """{"artifact":{"id":"a1","title":"Plan","type":"Document","ownerId":"u2","mine":false},"content":"Hello","versionNum":2}"""
                call.method == "GET" -> """{"comments":[{"id":"c1","authorId":"u1","body":"Nice","createdAt":"t","mine":true}]}"""
                call.method == "POST" -> """{"comment":{"id":"c2","authorId":"u1","body":"Thanks","createdAt":"t","mine":true}}"""
                else -> "{}"
            }
        }
        val groups = source(server)

        val view = runBlocking { groups.viewArtifact("a1", "u2") }
        val comments = runBlocking { groups.artifactComments("a1", "u2") }
        val added = runBlocking { groups.addArtifactComment("a1", "u2", "  Thanks ") }
        val own = runBlocking { groups.addArtifactComment("a1", null, "Mine") }
        runBlocking { groups.deleteArtifactComment("a1", "u2", "c1") }

        assertEquals("Hello", view.content)
        assertEquals(2, view.versionNum)
        assertEquals("u2", view.ownerId)
        assertFalse(view.mine)
        assertEquals(listOf("Nice"), comments.map { it.body })
        assertEquals("c2", added.id)
        assertEquals("c2", own.id)
        assertEquals("Thanks", JSONObject(server.calls[2].body!!).getString("body"))
        assertEquals("u2", JSONObject(server.calls[2].body!!).getString("owner"))
        assertFalse("an own artifact sends no owner", JSONObject(server.calls[3].body!!).has("owner"))
        assertEquals(
            listOf(
                "GET https://api.example/api/artifacts/a1/view?owner=u2",
                "GET https://api.example/api/artifacts/a1/comments?owner=u2",
                "POST https://api.example/api/artifacts/a1/comments",
                "POST https://api.example/api/artifacts/a1/comments",
                "DELETE https://api.example/api/artifacts/a1/comments/c1?owner=u2",
            ),
            server.calls.map { "${it.method} ${it.url}" },
        )
    }

    @Test
    fun `a shared artifact body without the artifact is an error`() {
        val server = FakeServer { """{"content":"x"}""" }
        val error = runCatching { runBlocking { source(server).viewArtifact("a1", "u2") } }.exceptionOrNull()
        assertTrue("expected ApiError, got $error", error is ApiError)
    }

    @Test
    fun `the shared list pane shows each shared artifact and opens it`() {
        val server = FakeServer {
            """{"artifacts":[{"id":"a1","title":"Trip plan","type":"Document","ownerId":"u2","mine":false,"sharedAt":"t"}]}"""
        }
        var opened: SharedArtifact? = null
        compose.setContent {
            DuaGenAITheme {
                SharedArtifactsPane(conversationId = "g1", dataSource = source(server), nameOf = { "Ali" }, onOpen = { opened = it })
            }
        }

        compose.waitUntil(5_000) { compose.onAllNodesWithTag("friend_group_shared_a1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Trip plan").assertExists()
        compose.onNodeWithTag("friend_group_shared_a1").performClick()

        assertEquals("a1", opened?.artifact?.id)
        assertEquals("u2", opened?.ownerId)
    }

    @Test
    fun `an opened shared artifact shows its content and a posted comment`() {
        val server = FakeServer { call ->
            when {
                call.url.contains("/view") -> """{"artifact":{"id":"a1","title":"Trip plan","type":"Document","ownerId":"u2","mine":false},"content":"Day 1: Lahore","versionNum":1}"""
                call.method == "GET" -> """{"comments":[]}"""
                else -> """{"comment":{"id":"c9","authorId":"u1","body":"Looks good","createdAt":"t","mine":true}}"""
            }
        }
        val shared = SharedArtifact(
            artifact = ArtifactItem(id = "a1", title = "Trip plan", type = "Document", timestamp = "", sizeBytes = 0L),
            ownerId = "u2",
            mine = false,
            sharedAt = "t",
        )
        compose.setContent {
            DuaGenAITheme {
                SharedArtifactPane(shared = shared, dataSource = source(server), nameOf = { "Ali" })
            }
        }

        compose.waitUntil(5_000) { compose.onAllNodesWithText("Day 1: Lahore").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("artifact_comment_composer").performTextInput("Looks good")
        compose.onNodeWithTag("artifact_comment_send").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("artifact_comment_c9").fetchSemanticsNodes().isNotEmpty() }

        val posted = server.calls.last { it.method == "POST" }
        assertEquals("https://api.example/api/artifacts/a1/comments", posted.url)
        assertEquals("u2", JSONObject(posted.body!!).getString("owner"))
        // Not the artifact's owner and not the author of anything else: only the own comment is deletable.
        compose.onNodeWithTag("artifact_comment_delete_c9").assertExists()
    }

    @Test
    fun `group rename, disband, and conversation clearMessages hit the expected endpoints`() = runBlocking {
        val server = FakeServer { call ->
            when {
                call.method == "PUT" -> """{"conversation":{"id":"g1","title":"New Squad","agentId":"friend-group","ownerId":"u1","mine":true}}"""
                call.method == "DELETE" -> """{"ok":true}"""
                else -> """{}"""
            }
        }
        val groups = source(server)
        val renamed = groups.rename("g1", "  New Squad  ")
        val renameCall = server.calls.last()
        assertEquals("PUT", renameCall.method)
        assertEquals("https://api.example/api/conversations/g1", renameCall.url)
        assertEquals("New Squad", JSONObject(renameCall.body!!).getString("title"))
        assertEquals("New Squad", renamed.title)

        val conversations = RemoteConversationsDataSource(client = JsonHttpClient(transport = server))
        conversations.clearMessages("g1")
        val clearCall = server.calls.last()
        assertEquals("DELETE", clearCall.method)
        assertEquals("https://api.example/api/conversations/g1/messages", clearCall.url)

        groups.disband("g1")
        val disbandCall = server.calls.last()
        assertEquals("DELETE", disbandCall.method)
        assertEquals("https://api.example/api/conversations/g1", disbandCall.url)
    }
}
