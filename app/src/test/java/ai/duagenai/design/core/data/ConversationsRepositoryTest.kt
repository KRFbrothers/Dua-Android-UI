package ai.duagenai.design.core.data

import ai.duagenai.design.core.model.ConversationItem
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.net.UnknownHostException

/**
 * Conversation create and pin: the server's id wins, a partial response never
 * blanks a row, a list that is not loaded is never overwritten, and a failure
 * never shows a raw exception message.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ConversationsRepositoryTest {
    /** Stores every row under the id the "server" picks, like a real backend. */
    private class ServerIdSource(
        seed: List<ConversationItem> = emptyList(),
    ) : ConversationsDataSource by InMemoryConversationsDataSource(seed) {
        override suspend fun add(item: ConversationItem): ConversationItem = item.copy(id = "server-id")
    }

    private class FailingPinSource(
        seed: List<ConversationItem>,
        private val error: Exception,
    ) : ConversationsDataSource by InMemoryConversationsDataSource(seed) {
        override suspend fun togglePin(
            id: String,
            pinned: Boolean,
        ): ConversationItem = throw error
    }

    /** A pin endpoint that answers `{"ok":true}`, parsed the way the remote source parses it. */
    private class BarePinSource(
        seed: List<ConversationItem>,
    ) : ConversationsDataSource by InMemoryConversationsDataSource(seed) {
        override suspend fun togglePin(
            id: String,
            pinned: Boolean,
        ): ConversationItem =
            parseSingleConversation("{\"ok\":true}") ?: ConversationItem(id = id, title = "Chat", pinned = pinned)
    }

    private class HangingSource : ConversationsDataSource by InMemoryConversationsDataSource() {
        override suspend fun fetch(): List<ConversationItem> {
            CompletableDeferred<Unit>().await()
            return emptyList()
        }

        override suspend fun fetch(query: String?): List<ConversationItem> = fetch()
    }

    private fun loadedItems(repo: ConversationsRepository): List<ConversationItem> =
        (repo.state.value as ConversationsUiState.Loaded).conversations

    @Test
    fun `parse returns null for a body with no conversation id`() {
        assertNull(parseSingleConversation("{\"ok\":true}"))
        assertNull(parseSingleConversation("{\"conversation\":{\"title\":\"x\"}}"))
        assertNull(parseSingleConversation("not json"))
    }

    @Test
    fun `parse keeps the client title when the server leaves it out`() {
        val sent = ConversationItem(id = "client", title = "Mera chat", agentId = "agent-7")
        val parsed = parseSingleConversation("{\"conversation\":{\"id\":\"srv-1\"}}", fallback = sent)!!
        assertEquals("srv-1", parsed.id)
        assertEquals("Mera chat", parsed.title)
        assertEquals("agent-7", parsed.agentId)
    }

    @Test
    fun `createConversation lists and returns the id the server stored`() =
        runBlocking {
            val repo = ConversationsRepository(ServerIdSource())
            repo.load()

            val created = repo.createConversation(title = "Naya", id = "client-uuid")

            assertEquals("server-id", created.id)
            assertEquals(listOf("server-id"), loadedItems(repo).map { it.id })
        }

    @Test
    fun `createConversation never replaces a list that is still loading`() =
        runBlocking {
            val repo = ConversationsRepository(HangingSource())
            assertTrue(repo.state.value is ConversationsUiState.Loading)

            repo.createConversation(title = "Naya")

            assertTrue(
                "Loading must stay Loading, got ${repo.state.value}",
                repo.state.value is ConversationsUiState.Loading,
            )
        }

    @Test
    fun `togglePin on a list that is not loaded fails and changes nothing`() =
        runBlocking {
            val repo = ConversationsRepository(HangingSource())

            val result = repo.togglePin("a", pinned = true)

            assertTrue(result is WriteResult.Failure)
            assertTrue(repo.state.value is ConversationsUiState.Loading)
        }

    @Test
    fun `togglePin with a bare ok response keeps the row title and id`() =
        runBlocking {
            val repo = ConversationsRepository(BarePinSource(listOf(ConversationItem(id = "a", title = "Plan"))))
            repo.load()

            val result = repo.togglePin("a", pinned = true)

            assertEquals(WriteResult.Success, result)
            val row = loadedItems(repo).single()
            assertEquals("a", row.id)
            assertEquals("Plan", row.title)
            assertTrue(row.pinned)
        }

    @Test
    fun `a failed pin never shows the raw exception message`() =
        runBlocking {
            val error = UnknownHostException("Unable to resolve host \"api.example.run.app\"")
            val repo =
                ConversationsRepository(FailingPinSource(listOf(ConversationItem(id = "a", title = "Plan")), error))
            repo.load()

            val result = repo.togglePin("a", pinned = true) as WriteResult.Failure

            assertFalse("host name leaked: ${result.message}", result.message.contains("api.example"))
            assertEquals(result.message, repo.lastWriteError.value)
            assertFalse(loadedItems(repo).single().pinned)
        }
}
