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
            },
        )
        repository.load()
        fail = true
        repository.load()
        assertEquals(first, repository.channels.value)
    }
}
