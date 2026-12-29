package ai.duagenai.design.feature.search.navigation

import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.ListLoad
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Test

/** The server chat search behind the Search field: failures are reported and a cancelled search changes nothing. */
@OptIn(ExperimentalCoroutinesApi::class)
class RemoteChatSearchTest {
    private fun chat(id: String) = ConversationItem(id = id, title = id)

    @Test
    fun aFailureIsReportedAndRetryRunsTheSameSearch() =
        runTest {
            val asked = mutableListOf<String>()
            var fail = true
            val search =
                RemoteChatSearch(this) { q ->
                    asked += q
                    if (fail) throw ApiError(status = 503, retryable = true, userMessage = "down")
                    listOf(chat("c1"))
                }
            search.search(" plan ")
            assertEquals(ListLoad.Loading, search.load)
            advanceUntilIdle()
            assertEquals(ListLoad.Failed("down", retryable = true), search.load)

            fail = false
            search.retry()
            advanceUntilIdle()
            assertEquals(ListLoad.Loaded, search.load)
            assertEquals(listOf("c1"), search.conversations.map { it.id })
            assertEquals(listOf("plan", "plan"), asked)
        }

    @Test
    fun aCancelledSearchDoesNotWipeTheNewerOne() =
        runTest {
            val never = CompletableDeferred<List<ConversationItem>>()
            val search = RemoteChatSearch(this) { q -> if (q == "old") never.await() else listOf(chat("new")) }
            search.search("old")
            advanceUntilIdle()
            search.search("new")
            advanceUntilIdle()
            assertEquals(ListLoad.Loaded, search.load)
            assertEquals(listOf("new"), search.conversations.map { it.id })
        }

    /** A request on the network cannot be called back: it may fail after the newer one has answered. */
    @Test
    fun aDroppedSearchThatFailsLateDoesNotHideTheNewerOne() =
        runTest {
            val old = CompletableDeferred<List<ConversationItem>>()
            val search =
                RemoteChatSearch(this) { q ->
                    if (q == "old") withContext(NonCancellable) { old.await() } else listOf(chat("new"))
                }
            search.search("old")
            advanceUntilIdle()
            search.search("new")
            advanceUntilIdle()
            old.completeExceptionally(ApiError(status = 503, retryable = true, userMessage = "Too late."))
            advanceUntilIdle()
            assertEquals(ListLoad.Loaded, search.load)
            assertEquals(listOf("new"), search.conversations.map { it.id })
        }

    @Test
    fun aClearedFieldStopsTheSearch() =
        runTest {
            var calls = 0
            val search =
                RemoteChatSearch(this) {
                    calls++
                    emptyList()
                }
            search.search("plan")
            search.search("")
            advanceUntilIdle()
            assertEquals(ListLoad.Loaded, search.load)
            assertEquals(0, calls)
        }

    @Test
    fun oneFailedListMakesTheWholeSearchPartial() {
        val failed = ListLoad.Failed("a", retryable = false)
        assertEquals(ListLoad.Loaded, searchLoad(listOf(ListLoad.Loaded, ListLoad.Loaded), "some"))
        assertEquals(ListLoad.Loading, searchLoad(listOf(ListLoad.Loaded, ListLoad.Loading), "some"))
        assertEquals(ListLoad.Failed("some", retryable = false), searchLoad(listOf(ListLoad.Loading, failed), "some"))
        assertEquals(ListLoad.Failed("some"), searchLoad(listOf(failed, ListLoad.Failed("b")), "some"))
    }
}
