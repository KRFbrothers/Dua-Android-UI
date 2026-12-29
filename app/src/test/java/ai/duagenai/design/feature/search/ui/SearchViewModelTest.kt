package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.ListLoad
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Search: the query, the server chat search after a pause in typing, its failures and retry, and signed out. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun chat(id: String) = ConversationItem(id = id, title = id)

    private fun viewModel(): SearchViewModel =
        ViewModelProvider(store, SearchViewModel.factory())[SearchViewModel::class.java]

    private fun SearchViewModel.remoteIds(): List<String> = uiState.value.remoteConversations.map { it.id }

    private suspend fun TestScope.searched(fetch: suspend (String) -> List<ConversationItem>): SearchViewModel {
        val vm = viewModel()
        vm.onQueryChange("plan", serverSearch = true, fetch = fetch)
        advanceUntilIdle()
        return vm
    }

    @Test
    fun factoryBuildsAViewModelThatStartsEmptyAndLoaded() {
        assertTrue(SearchViewModel.factory() is ViewModelProvider.Factory)
        val state = viewModel().uiState.value
        assertEquals("", state.query)
        assertEquals(emptyList<ConversationItem>(), state.remoteConversations)
        assertEquals(ListLoad.Loaded, state.remoteLoad)
    }

    @Test
    fun aQueryIsKeptAndTheServerSearchRunsAfterThePause() =
        runTest(dispatcher) {
            val asked = mutableListOf<String>()
            val vm = viewModel()
            vm.onQueryChange(" plan ", serverSearch = true) {
                asked += it
                listOf(chat("c1"))
            }
            assertEquals(" plan ", vm.uiState.value.query)
            assertEquals(ListLoad.Loading, vm.uiState.value.remoteLoad)
            advanceTimeBy(200)
            runCurrent()
            assertEquals(emptyList<String>(), asked)
            advanceUntilIdle()
            assertEquals(listOf("plan"), asked)
            assertEquals(listOf("c1"), vm.remoteIds())
            assertEquals(ListLoad.Loaded, vm.uiState.value.remoteLoad)
        }

    @Test
    fun aFailureIsReportedAndRetryRunsTheSameSearch() =
        runTest(dispatcher) {
            val asked = mutableListOf<String>()
            var fail = true
            val fetch: suspend (String) -> List<ConversationItem> = { q ->
                asked += q
                if (fail) throw ApiError(status = 503, retryable = true, userMessage = "down")
                listOf(chat("c1"))
            }
            val vm = searched(fetch)
            assertEquals(ListLoad.Failed("down", retryable = true), vm.uiState.value.remoteLoad)

            fail = false
            vm.retry(fetch)
            advanceUntilIdle()
            assertEquals(ListLoad.Loaded, vm.uiState.value.remoteLoad)
            assertEquals(listOf("c1"), vm.remoteIds())
            assertEquals(listOf("plan", "plan"), asked)
        }

    @Test
    fun aFailureWithoutASafeMessageIsStillAFailure() =
        runTest(dispatcher) {
            val vm = searched { throw IllegalStateException("offline") }
            assertEquals(ListLoad.Failed("", retryable = true), vm.uiState.value.remoteLoad)
        }

    @Test
    fun aNewerQueryReplacesTheOlderSearch() =
        runTest(dispatcher) {
            val never = CompletableDeferred<List<ConversationItem>>()
            val vm = viewModel()
            val fetch: suspend (String) -> List<ConversationItem> = { q ->
                if (q == "old") never.await() else listOf(chat("new"))
            }
            vm.onQueryChange("old", serverSearch = true, fetch = fetch)
            advanceUntilIdle()
            vm.onQueryChange("new", serverSearch = true, fetch = fetch)
            advanceUntilIdle()
            assertEquals("new", vm.uiState.value.query)
            assertEquals(ListLoad.Loaded, vm.uiState.value.remoteLoad)
            assertEquals(listOf("new"), vm.remoteIds())
        }

    /** A request on the network cannot be called back: it may fail after the newer one has answered. */
    @Test
    fun aDroppedSearchThatFailsLateDoesNotHideTheNewerOne() =
        runTest(dispatcher) {
            val old = CompletableDeferred<List<ConversationItem>>()
            val vm = viewModel()
            val fetch: suspend (String) -> List<ConversationItem> = { q ->
                if (q == "old") withContext(NonCancellable) { old.await() } else listOf(chat("new"))
            }
            vm.onQueryChange("old", serverSearch = true, fetch = fetch)
            advanceUntilIdle()
            vm.onQueryChange("new", serverSearch = true, fetch = fetch)
            advanceUntilIdle()
            old.completeExceptionally(ApiError(status = 503, retryable = true, userMessage = "Too late."))
            advanceUntilIdle()
            assertEquals(ListLoad.Loaded, vm.uiState.value.remoteLoad)
            assertEquals(listOf("new"), vm.remoteIds())
        }

    @Test
    fun aClearedFieldStopsTheSearch() =
        runTest(dispatcher) {
            var calls = 0
            val vm = viewModel()
            val fetch: suspend (String) -> List<ConversationItem> = {
                calls++
                emptyList()
            }
            vm.onQueryChange("plan", serverSearch = true, fetch = fetch)
            vm.onQueryChange("", serverSearch = true, fetch = fetch)
            advanceUntilIdle()
            assertEquals("", vm.uiState.value.query)
            assertEquals(ListLoad.Loaded, vm.uiState.value.remoteLoad)
            assertEquals(0, calls)
        }

    @Test
    fun signedOutKeepsTheQueryButNeverAsksTheServer() =
        runTest(dispatcher) {
            var calls = 0
            val vm = viewModel()
            vm.onQueryChange("plan", serverSearch = false) {
                calls++
                listOf(chat("c1"))
            }
            advanceUntilIdle()
            assertEquals("plan", vm.uiState.value.query)
            assertEquals(ListLoad.Loaded, vm.uiState.value.remoteLoad)
            assertEquals(emptyList<String>(), vm.remoteIds())
            assertEquals(0, calls)
        }

    @Test
    fun aLaterSearchUsesTheLatestServerCall() =
        runTest(dispatcher) {
            val vm = searched { listOf(chat("first")) }
            assertEquals(listOf("first"), vm.remoteIds())
            vm.onQueryChange("trip", serverSearch = true) { listOf(chat("second")) }
            advanceUntilIdle()
            assertEquals(listOf("second"), vm.remoteIds())
        }
}
