package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.UiText
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** All tasks: initial load, error and retry, refresh, signed out, task actions and running tasks. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TasksViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    private fun task(
        id: String,
        state: DuaTaskState = DuaTaskState.Queued,
    ) = DuaTask(id = id, title = "Task $id", state = state, createdAtMs = 1L)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        TaskAttention.clear()
    }

    @After
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
        TaskAttention.clear()
    }

    private fun viewModel(): TasksViewModel =
        ViewModelProvider(store, TasksViewModel.factory())[TasksViewModel::class.java]

    @Test
    fun factoryBuildsATasksViewModel() {
        assertTrue(TasksViewModel.factory() is ViewModelProvider.Factory)
        assertEquals(TasksLoad.Loading, viewModel().uiState.value.remote)
    }

    @Test
    fun initialLoadShowsTheSavedTasksAndUpdatesTheDockDot() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.prepareInitial(signedOut = false, remoteEnabled = true)
            assertEquals(TasksLoad.Loading, vm.uiState.value.remote)
            var calls = 0
            vm.sync(signedOut = false) {
                calls += 1
                listOf(task("a"), task("b", DuaTaskState.Completed))
            }
            advanceUntilIdle()
            assertEquals(1, calls)
            assertEquals(listOf("a", "b"), (vm.uiState.value.shown as TasksLoad.Loaded).tasks.map { it.id })
            assertTrue(TaskAttention.loaded.value)
            assertTrue(TaskAttention.needsOwner.value)
        }

    @Test
    fun loadErrorKeepsTheSafeMessageAndRetryRecovers() =
        runTest(dispatcher) {
            val vm = viewModel()
            var fail: Exception? = ApiError(status = 500, retryable = true, userMessage = "Server is busy.")
            val load: suspend () -> List<DuaTask> = {
                fail?.let { throw it }
                listOf(task("a"))
            }
            vm.sync(signedOut = false, load = load)
            advanceUntilIdle()
            assertEquals(TasksLoad.Failed("Server is busy."), vm.uiState.value.remote)

            fail = IllegalStateException("raw internals")
            vm.retry()
            assertEquals(1, vm.uiState.value.reloadToken)
            vm.sync(signedOut = false, load = load)
            advanceUntilIdle()
            // No safe sentence: the route shows the generic "Couldn't load your tasks."
            assertEquals(TasksLoad.Failed(""), vm.uiState.value.remote)

            fail = null
            vm.retry()
            vm.sync(signedOut = false, load = load)
            advanceUntilIdle()
            assertEquals(listOf("a"), (vm.uiState.value.remote as TasksLoad.Loaded).tasks.map { it.id })
        }

    @Test
    fun signedOutShowsTheSignInPromptAndMakesNoCall() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.prepareInitial(signedOut = true, remoteEnabled = false)
            assertEquals(TasksLoad.SignedOut, vm.uiState.value.remote)
            var calls = 0
            vm.sync(signedOut = true) {
                calls += 1
                emptyList()
            }
            advanceUntilIdle()
            assertEquals(TasksLoad.SignedOut, vm.uiState.value.remote)
            assertEquals(0, calls)
            assertFalse(TaskAttention.loaded.value)
        }

    @Test
    fun quickAddPutsTheNewWaitingTaskFirstAndSaysSo() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.sync(signedOut = false) { listOf(task("a")) }
            advanceUntilIdle()
            vm.add("Write the notes") { prompt -> task("new").copy(title = prompt) }
            advanceUntilIdle()
            val shown = (vm.uiState.value.shown as TasksLoad.Loaded).tasks
            assertEquals(listOf("new", "a"), shown.map { it.id })
            assertEquals("Write the notes", shown.first().title)
            assertEquals(DuaTaskState.Queued, shown.first().state)
            assertFalse(vm.uiState.value.adding)
            assertEquals(TasksUiEvent.Created, vm.events.first())
            assertEquals(listOf("new", "a"), TaskAttention.tasks.value.map { it.id })
        }

    @Test
    fun signedOutQuickAddStaysInMemoryOnly() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.prepareInitial(signedOut = false, remoteEnabled = false)
            vm.sync(signedOut = false, load = null)
            vm.add("Local one", create = null)
            vm.add("Local two", create = null)
            advanceUntilIdle()
            val shown = (vm.uiState.value.shown as TasksLoad.Loaded).tasks
            assertEquals(listOf("Local two", "Local one"), shown.map { it.title })
            assertFalse(TaskAttention.loaded.value)
        }

    @Test
    fun anActionReplacesTheTaskAndClearsItsBusyFlag() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.sync(signedOut = false) { listOf(task("a"), task("b")) }
            advanceUntilIdle()
            val calls = mutableListOf<Pair<String, DuaTaskAction>>()
            vm.runAction(task("a"), DuaTaskAction.Start) { t, action ->
                calls += t.id to action
                t.copy(state = DuaTaskState.Running)
            }
            advanceUntilIdle()
            assertEquals(listOf("a" to DuaTaskAction.Start), calls)
            val shown = (vm.uiState.value.shown as TasksLoad.Loaded).tasks
            assertEquals(DuaTaskState.Running, shown.first { it.id == "a" }.state)
            assertEquals(DuaTaskState.Queued, shown.first { it.id == "b" }.state)
            assertTrue(
                vm.uiState.value.busyTaskIds
                    .isEmpty(),
            )
        }

    @Test
    fun aFailedActionSendsTheServerMessageAndKeepsTheList() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.sync(signedOut = false) { listOf(task("a")) }
            advanceUntilIdle()
            vm.runAction(task("a"), DuaTaskAction.Cancel) { _, _ ->
                throw ApiError(status = 409, retryable = false, userMessage = "Task already finished.")
            }
            advanceUntilIdle()
            assertEquals(TasksUiEvent.ActionFailed("Task already finished."), vm.events.first())
            assertEquals(listOf("a"), (vm.uiState.value.shown as TasksLoad.Loaded).tasks.map { it.id })
            assertTrue(
                vm.uiState.value.busyTaskIds
                    .isEmpty(),
            )

            vm.runAction(task("a"), DuaTaskAction.Retry) { _, _ -> throw IllegalStateException("raw") }
            advanceUntilIdle()
            assertEquals(TasksUiEvent.ActionFailed(null), vm.events.first())
            assertNull((vm.uiState.value.remote as? TasksLoad.Failed))
        }

    @Test
    fun addingAfterAFailedLoadReadsTheListAgainInsteadOfShowingOnlyTheNewTask() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.sync(signedOut = false) { throw ApiError(status = 500, retryable = true, userMessage = "Down.") }
            advanceUntilIdle()
            vm.add("Write the notes") { task("new") }
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.reloadToken)
            assertEquals(TasksLoad.Failed("Down."), vm.uiState.value.remote)
        }

    @Test
    fun refreshKeepsTheListOnScreenAndAFailedOneOnlySaysSo() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.sync(signedOut = false) { listOf(task("a")) }
            advanceUntilIdle()
            vm.refresh { listOf(task("a"), task("b")) }
            assertEquals(listOf("a"), (vm.uiState.value.remote as TasksLoad.Loaded).tasks.map { it.id })
            advanceUntilIdle()
            assertEquals(listOf("a", "b"), (vm.uiState.value.remote as TasksLoad.Loaded).tasks.map { it.id })

            vm.refresh { throw ApiError(status = 500, retryable = true, userMessage = "Down.") }
            advanceUntilIdle()
            assertEquals(TasksUiEvent.RefreshFailed("Down."), vm.events.first())
            assertEquals(listOf("a", "b"), (vm.uiState.value.remote as TasksLoad.Loaded).tasks.map { it.id })
            assertFalse(vm.uiState.value.refreshing)
        }

    @Test
    fun aStepThatEndsUpdatesItsTaskInTheList() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.sync(signedOut = false) { listOf(task("a", DuaTaskState.Running), task("b")) }
            advanceUntilIdle()
            vm.onTaskUpdate(task("a", DuaTaskState.Completed))
            vm.onTaskUpdate(task("gone", DuaTaskState.Completed))
            assertEquals(
                listOf(DuaTaskState.Completed, DuaTaskState.Queued),
                (vm.uiState.value.remote as TasksLoad.Loaded).tasks.map { it.state },
            )
        }

    @Test
    fun failedAddKeepsTokenUnchangedSetsErrorAndPreventsDuplicateSubmissions() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.sync(signedOut = false) { listOf(task("a")) }
            advanceUntilIdle()

            val gate = CompletableDeferred<DuaTask>()
            var calls = 0
            vm.add("Draft task") {
                calls += 1
                gate.await()
            }
            dispatcher.scheduler.runCurrent()
            assertTrue(vm.uiState.value.adding)
            assertEquals(0, vm.uiState.value.addSuccessToken)

            // Second submit while in flight is ignored.
            vm.add("Duplicate task") {
                calls += 1
                task("dup")
            }
            dispatcher.scheduler.runCurrent()
            assertEquals(1, calls)

            gate.completeExceptionally(ApiError(status = 503, retryable = true, userMessage = "Task service busy."))
            advanceUntilIdle()
            assertFalse(vm.uiState.value.adding)
            assertEquals(0, vm.uiState.value.addSuccessToken)
            assertEquals(UiText.DynamicString("Task service busy."), vm.uiState.value.addError)

            // Generic error falls back to strings.xml resource.
            vm.add("Draft task") { throw IllegalStateException("raw boom") }
            advanceUntilIdle()
            assertEquals(0, vm.uiState.value.addSuccessToken)
            assertEquals(UiText.StringResource(R.string.tasks_create_failed), vm.uiState.value.addError)

            // Succeeding bumps addSuccessToken and clears addError.
            vm.add("Draft task") { prompt -> task("new").copy(title = prompt) }
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.addSuccessToken)
            assertNull(vm.uiState.value.addError)
        }

    @Test
    fun loadErrorRecordsCategorizedFailureCauseAndClearsOnRecovery() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.sync(signedOut = false) { throw java.net.SocketTimeoutException("timed out") }
            advanceUntilIdle()
            assertEquals(
                FailureCategory.Timeout,
                vm.uiState.value.loadFailureCause
                    ?.category,
            )

            vm.sync(signedOut = false) { listOf(task("a")) }
            advanceUntilIdle()
            assertNull(vm.uiState.value.loadFailureCause)
        }

    @Test
    fun failedMutationExposesExplicitRetryOnlyForRetryableCauses() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.sync(signedOut = false) { listOf(task("a")) }
            advanceUntilIdle()

            // Non-retryable 409 does not offer Retry.
            vm.runAction(task("a"), DuaTaskAction.Cancel) { _, _ ->
                throw ApiError(status = 409, retryable = false, userMessage = "Task already finished.")
            }
            advanceUntilIdle()
            assertFalse(vm.canRetryLastMutation)

            // Retryable 503 records Server cause and only retries on explicit retryLastMutation().
            var attempts = 0
            vm.runAction(task("a"), DuaTaskAction.Start) { t, _ ->
                attempts += 1
                if (attempts == 1) {
                    throw ApiError(status = 503, retryable = true, userMessage = "Server busy.")
                }
                t.copy(state = DuaTaskState.Running)
            }
            advanceUntilIdle()
            assertEquals(1, attempts)
            assertEquals(FailureCategory.Server, vm.lastFailureCause?.category)
            assertTrue(vm.canRetryLastMutation)

            vm.retryLastMutation()
            advanceUntilIdle()
            assertEquals(2, attempts)
            assertFalse(vm.canRetryLastMutation)
            assertNull(vm.lastFailureCause)
            assertEquals(
                DuaTaskState.Running,
                (vm.uiState.value.shown as TasksLoad.Loaded).tasks.first().state,
            )
        }
}
