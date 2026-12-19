package ai.duagenai.design.core.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** `GET /api/chat-channels` (Dua-Backend `presentChannel`) parsing and the Sidebar's channel list. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ChatChannelsRepositoryTest {

    @Test
    fun parsesTheServerShapeAndSkipsRowsWithoutAnId() {
        val body = """
            {"channels":[
              {"id":"e1","title":"Everything","group":null,"icon":"everything","color":"clay","subtitle":"",
               "everything":true,"pinned":false,"lastMessagePreview":"","lastMessageAt":"x","createdAt":"x"},
              {"id":"m1","title":"Email","group":"Work","icon":"mail","color":"blue","subtitle":"Gmail only",
               "everything":false},
              {"title":"no id"},
              {"id":"t1","title":"Trip"}
            ]}
        """.trimIndent()
        assertEquals(
            listOf(
                ChatChannel(id = "e1", title = "Everything", icon = "everything", everything = true),
                ChatChannel(id = "m1", title = "Email", group = "Work", icon = "mail", color = "blue", subtitle = "Gmail only"),
                ChatChannel(id = "t1", title = "Trip"),
            ),
            parseChatChannels(body),
        )
    }

    @Test
    fun signedOutTheListStaysEmpty() = runBlocking {
        val repository = ChatChannelsRepository(dataSource = null)
        repository.load()
        assertTrue(repository.channels.value.isEmpty())
    }

    @Test
    fun aFailedLoadKeepsTheLastList() = runBlocking {
        val first = listOf(ChatChannel(id = "e1", title = "Everything", everything = true))
        var fail = false
        val repository = ChatChannelsRepository(
            dataSource = object : ChatChannelsDataSource {
                override suspend fun fetch(): List<ChatChannel> = if (fail) error("offline") else first
                override suspend fun create(channel: NewChatChannel): ChatChannel = error("not used")
            },
        )
        repository.load()
        fail = true
        repository.load()
        assertEquals(first, repository.channels.value)
    }

    @Test
    fun theCreateBodyIsTrimmedAndCutToTheServerLimits() {
        val body = newChannelPayload(
            NewChatChannel(title = "  Plans  " + "x".repeat(100), group = "   ", icon = "plan", color = "blue",
                subtitle = " " + "y".repeat(200)),
        )
        assertEquals(CHANNEL_TITLE_MAX, body.getString("title").length)
        assertTrue(body.getString("title").startsWith("Plans"))
        assertTrue(body.isNull("group"))
        assertEquals("plan", body.getString("icon"))
        assertEquals("blue", body.getString("color"))
        assertEquals(CHANNEL_SUBTITLE_MAX, body.getString("subtitle").length)
        assertEquals("Work", newChannelPayload(NewChatChannel(title = "A", group = " Work ")).getString("group"))
    }

    @Test
    fun createAddsTheChannelAndReloadsTheList() = runBlocking {
        val repository = ChatChannelsRepository(InMemoryChatChannelsDataSource())
        val made = repository.create(NewChatChannel(title = "Design", group = "Work", icon = "design"))
        assertEquals("Design", made?.title)
        assertEquals(listOf(made), repository.channels.value)
    }

    @Test
    fun aRefusedCreateReturnsNullAndSignedOutCreatesNothing() = runBlocking {
        val refusing = ChatChannelsRepository(
            dataSource = object : ChatChannelsDataSource {
                override suspend fun fetch(): List<ChatChannel> = emptyList()
                override suspend fun create(channel: NewChatChannel): ChatChannel = error("409")
            },
        )
        assertEquals(null, refusing.create(NewChatChannel(title = "One more")))
        assertEquals(null, ChatChannelsRepository(dataSource = null).create(NewChatChannel(title = "x")))
    }
}
