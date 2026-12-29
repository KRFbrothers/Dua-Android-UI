package ai.duagenai.design.feature.schedule.ui

import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.network.ApiError
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Schedule: signed out, the route's own load, error and retry, the shared list, and the on/off switch. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ScheduleViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    private val brief =
        AgentTriggerItem(
            id = "t1",
            agentId = "dua-ai",
            cronExpr = "0 11 * * *",
            prompt = "Morning brief",
            enabled = true,
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel(): ScheduleViewModel =
        ViewModelProvider(store, ScheduleViewModel.factory())[ScheduleViewModel::class.java]

    private fun triggers(state: ScheduleLoad): List<String> = (state as ScheduleLoad.Loaded).triggers.map { it.id }

    @Test
    fun factoryBuildsAScheduleViewModelThatStartsSignedOut() {
        assertTrue(ScheduleViewModel.factory() is ViewModelProvider.Factory)
        assertEquals(ScheduleLoad.Demo, viewModel().uiState.value.load)
    }

    @Test
    fun signedOutStaysOnTheDemoAndMakesNoCall() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.prepareInitial(loadEnabled = false)
            var calls = 0
            vm.load(loadEnabled = false, sharedMode = false) {
                calls += 1
                emptyList()
            }
            advanceUntilIdle()
            assertEquals(0, calls)
            assertEquals(ScheduleLoad.Demo, vm.uiState.value.load)
        }

    @Test
    fun ownLoadShowsTheSavedSchedules() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.prepareInitial(loadEnabled = true)
            assertEquals(ScheduleLoad.Loading, vm.uiState.value.load)
            vm.load(loadEnabled = true, sharedMode = false) { listOf(brief, brief.copy(id = "t2")) }
            advanceUntilIdle()
            assertEquals(listOf("t1", "t2"), triggers(vm.uiState.value.load))
        }

    @Test
    fun loadErrorKeepsTheSafeMessageAndRetryRecovers() =
        runTest(dispatcher) {
            val vm = viewModel()
            var fail: Exception? = ApiError(status = 500, retryable = true, userMessage = "Server is busy.")
            val load: suspend () -> List<AgentTriggerItem> = {
                fail?.let { throw it }
                listOf(brief)
            }
            vm.load(loadEnabled = true, sharedMode = false, load = load)
            advanceUntilIdle()
            assertEquals(ScheduleLoad.Failed("Server is busy."), vm.uiState.value.load)

            fail = IllegalStateException("raw internals")
            vm.retry()
            assertEquals(1, vm.uiState.value.reloadToken)
            vm.load(loadEnabled = true, sharedMode = false, load = load)
            advanceUntilIdle()
            // No safe sentence: the route shows the generic "Schedules could not load."
            assertEquals(ScheduleLoad.Failed(""), vm.uiState.value.load)

            fail = null
            vm.retry()
            vm.load(loadEnabled = true, sharedMode = false, load = load)
            advanceUntilIdle()
            assertEquals(listOf("t1"), triggers(vm.uiState.value.load))
        }

    @Test
    fun sharedListWinsAndTheOwnLoadIsNotCalled() =
        runTest(dispatcher) {
            val vm = viewModel()
            var calls = 0
            vm.load(loadEnabled = true, sharedMode = true) {
                calls += 1
                emptyList()
            }
            advanceUntilIdle()
            assertEquals(0, calls)
            val state = vm.uiState.value
            assertEquals(
                listOf("t1"),
                triggers(state.shown(listOf(brief), sharedLoading = false, sharedError = null)),
            )
            assertEquals(
                ScheduleLoad.Loading,
                state.shown(null, sharedLoading = true, sharedError = null),
            )
            assertEquals(
                ScheduleLoad.Failed("Nope"),
                state.shown(null, sharedLoading = false, sharedError = "Nope"),
            )
            assertEquals(
                ScheduleLoad.Demo,
                state.shown(null, sharedLoading = false, sharedError = null),
            )
            assertEquals(
                ScheduleLoad.Loaded(emptyList()),
                state.shown(emptyList(), sharedLoading = false, sharedError = null),
            )
        }

    @Test
    fun switchShowsTheNewValueAtOnceAndKeepsTheServerAnswer() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.load(loadEnabled = true, sharedMode = false) { listOf(brief, brief.copy(id = "t2")) }
            advanceUntilIdle()
            val calls = mutableListOf<Pair<String, Boolean>>()
            vm.setEnabled(brief, false) { t, on ->
                calls += t.id to on
                t.copy(enabled = on)
            }
            assertEquals(false, (vm.uiState.value.load as ScheduleLoad.Loaded).triggers.first().enabled)
            advanceUntilIdle()
            assertEquals(listOf("t1" to false), calls)
            val rows = (vm.uiState.value.load as ScheduleLoad.Loaded).triggers
            assertEquals(false, rows.first { it.id == "t1" }.enabled)
            assertEquals(true, rows.first { it.id == "t2" }.enabled)
        }

    @Test
    fun failedSwitchPutsTheRowBackAndSendsTheServerMessage() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.load(loadEnabled = true, sharedMode = false) { listOf(brief) }
            advanceUntilIdle()
            vm.setEnabled(brief, false) { _, _ ->
                throw ApiError(
                    status = 403,
                    retryable = false,
                    userMessage = "Only the Dua AI owner can use agent triggers.",
                )
            }
            advanceUntilIdle()
            assertEquals(
                ScheduleUiEvent.ToggleFailed("Only the Dua AI owner can use agent triggers."),
                vm.events.first(),
            )
            assertEquals(true, (vm.uiState.value.load as ScheduleLoad.Loaded).triggers.first().enabled)

            vm.setEnabled(brief, false) { _, _ -> throw IllegalStateException("raw") }
            advanceUntilIdle()
            // No safe sentence: the route shows the generic "Could not change this schedule. Try again."
            assertEquals(ScheduleUiEvent.ToggleFailed(null), vm.events.first())
            assertEquals(true, (vm.uiState.value.load as ScheduleLoad.Loaded).triggers.first().enabled)
        }

    @Test
    fun newScheduleWhileSignedOutSendsTheNotice() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.showDemoNotice()
            assertEquals(ScheduleUiEvent.DemoNotice, vm.events.first())
        }
}
