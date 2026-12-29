package ai.duagenai.design.feature.notifications.ui

import ai.duagenai.design.core.model.NotificationItem
import ai.duagenai.design.core.network.ApiError
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Notifications inbox: load, error and retry, the All / Unread filter, and mark read with its failures. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class NotificationsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val markScope = CoroutineScope(SupervisorJob() + dispatcher)

    private val items =
        listOf(
            NotificationItem("n1", "Weekly design review", "Run finished.", "unread", "2026-12-07T09:15:00Z"),
            NotificationItem(
                "n2",
                "Dua replied in Q3 Roadmap",
                "Drafted the timeline.",
                "read",
                "2026-12-07T08:00:00Z",
            ),
            NotificationItem("n3", "Repo sync complete", "Indexed 42 files.", "sent", "2026-12-05T10:00:00Z"),
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        store.clear()
        markScope.cancel()
        Dispatchers.resetMain()
    }

    private fun viewModel(): NotificationsViewModel =
        ViewModelProvider(store, NotificationsViewModel.factory())[NotificationsViewModel::class.java]

    private fun statuses(vm: NotificationsViewModel): Map<String, String> =
        vm.uiState.value.items
            .orEmpty()
            .associate { it.id to it.status }

    private suspend fun TestScope.loaded(): NotificationsViewModel {
        val vm = viewModel()
        vm.load { items }
        advanceUntilIdle()
        return vm
    }

    @Test
    fun factoryBuildsAViewModelThatStartsOnTheSpinner() {
        assertTrue(NotificationsViewModel.factory() is ViewModelProvider.Factory)
        val state = viewModel().uiState.value
        assertNull(state.items)
        assertNull(state.error)
        assertEquals(NotificationFilter.All, state.filter)
    }

    @Test
    fun loadShowsTheNotifications() =
        runTest(dispatcher) {
            val vm = loaded()
            assertEquals(items, vm.uiState.value.items)
            assertNull(vm.uiState.value.error)
        }

    @Test
    fun loadErrorKeepsTheSafeMessageAndRetryRecovers() =
        runTest(dispatcher) {
            val vm = viewModel()
            var fail: Exception? = ApiError(status = 500, retryable = true, userMessage = "Server is busy.")
            val load: suspend () -> List<NotificationItem> = {
                fail?.let { throw it }
                items
            }
            vm.load(load)
            advanceUntilIdle()
            assertEquals("Server is busy.", vm.uiState.value.error)
            assertNull(vm.uiState.value.items)

            fail = IllegalStateException("raw internals")
            vm.retry()
            assertEquals(1, vm.uiState.value.reloadToken)
            vm.load(load)
            advanceUntilIdle()
            // No safe sentence: the route shows the generic "Could not load notifications."
            assertEquals("", vm.uiState.value.error)

            fail = null
            vm.retry()
            vm.load(load)
            advanceUntilIdle()
            assertEquals(items, vm.uiState.value.items)
            assertNull(vm.uiState.value.error)
        }

    @Test
    fun filterChangesBetweenAllAndUnread() =
        runTest(dispatcher) {
            val vm = loaded()
            vm.setFilter(NotificationFilter.Unread)
            assertEquals(NotificationFilter.Unread, vm.uiState.value.filter)
            vm.setFilter(NotificationFilter.All)
            assertEquals(NotificationFilter.All, vm.uiState.value.filter)
            assertEquals(items, vm.uiState.value.items)
        }

    @Test
    fun tappingARowMarksItReadAtOnceAndCallsTheServer() =
        runTest(dispatcher) {
            val marked = mutableListOf<String>()
            val vm = loaded()
            vm.markReadLocally(setOf("n1"), markScope) {
                marked += it
                true
            }
            assertEquals("read", statuses(vm)["n1"])
            advanceUntilIdle()
            assertEquals(listOf("n1"), marked)
            assertEquals("read", statuses(vm)["n1"])
            assertEquals("sent", statuses(vm)["n3"])
        }

    @Test
    fun markReadReturningFalsePutsTheRowBackAndSendsTheGenericMessage() =
        runTest(dispatcher) {
            val vm = loaded()
            vm.markReadLocally(setOf("n3"), markScope) { false }
            assertEquals("read", statuses(vm)["n3"])
            advanceUntilIdle()
            assertEquals("sent", statuses(vm)["n3"])
            assertEquals(NotificationsUiEvent.MarkReadFailed(null), vm.events.first())
        }

    @Test
    fun markReadExceptionPutsTheRowBackAndSendsTheServerMessage() =
        runTest(dispatcher) {
            val vm = loaded()
            vm.markReadLocally(setOf("n1"), markScope) {
                throw ApiError(status = 403, retryable = false, userMessage = "Not allowed.")
            }
            advanceUntilIdle()
            assertEquals("unread", statuses(vm)["n1"])
            assertEquals(NotificationsUiEvent.MarkReadFailed("Not allowed."), vm.events.first())

            vm.markReadLocally(setOf("n1"), markScope) { throw IllegalStateException("offline") }
            advanceUntilIdle()
            assertEquals("unread", statuses(vm)["n1"])
            assertEquals(NotificationsUiEvent.MarkReadFailed(null), vm.events.first())
        }

    @Test
    fun markAllReadMarksOnlyUnreadRowsAndPutsBackOnlyFailedOnes() =
        runTest(dispatcher) {
            val marked = mutableListOf<String>()
            val vm = loaded()
            vm.markAllRead(markScope) { id ->
                marked += id
                id == "n1"
            }
            assertEquals(mapOf("n1" to "read", "n2" to "read", "n3" to "read"), statuses(vm))
            advanceUntilIdle()
            assertEquals(listOf("n1", "n3"), marked)
            assertEquals(mapOf("n1" to "read", "n2" to "read", "n3" to "sent"), statuses(vm))
            assertEquals(NotificationsUiEvent.MarkReadFailed(null), vm.events.first())
        }

    @Test
    fun markReadCancellationIsNotTreatedAsAFailure() =
        runTest(dispatcher) {
            val vm = loaded()
            vm.markReadLocally(setOf("n1"), markScope) { throw CancellationException("cancelled") }
            advanceUntilIdle()
            val events = mutableListOf<NotificationsUiEvent>()
            val collector = launch { vm.events.collect { events += it } }
            advanceUntilIdle()
            assertTrue(events.isEmpty())
            collector.cancel()
            // Not reverted either, as before: the cancelled call leaves the row as it was shown.
            assertEquals("read", statuses(vm)["n1"])
        }
}
