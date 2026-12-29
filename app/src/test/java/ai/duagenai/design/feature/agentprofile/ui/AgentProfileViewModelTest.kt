package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.model.AgentInstructionItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.network.ApiError
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Agent Profile: loading instructions and triggers, retry, running a trigger, clearing history and deleting. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AgentProfileViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    private val messages =
        AgentProfileMessages(
            instructionsLoadFailed = "instructions failed",
            triggersLoadFailed = "triggers failed",
            triggerRunSuccess = "ran",
            triggerRunFailed = "run failed",
            historyCleared = "cleared",
            clearHistoryFailed = "clear failed",
            deleteAgentFailed = "delete failed",
        )

    @After
    fun tearDown() {
        store.clear()
    }

    private fun viewModel(): AgentProfileViewModel =
        ViewModelProvider(store, AgentProfileViewModel.factory())[AgentProfileViewModel::class.java]

    private fun instruction(id: String) = AgentInstructionItem(id = id, agentId = "a", instruction = id)

    private fun trigger(id: String) = AgentTriggerItem(id = id, agentId = "a")

    private fun TestScope.actions(): CoroutineScope = CoroutineScope(dispatcher)

    @Test
    fun factoryBuildsAViewModelThatStartsLoading() {
        assertTrue(AgentProfileViewModel.factory() is ViewModelProvider.Factory)
        val state = viewModel().uiState.value
        assertTrue(state.instructionsLoading)
        assertTrue(state.triggersLoading)
        assertEquals(emptyList<AgentInstructionItem>(), state.instructions)
        assertNull(state.notice)
    }

    @Test
    fun loadsKeepTheInstructionsAndTriggers() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.loadInstructions("a", messages.instructionsLoadFailed, actions()) { listOf(instruction("i1")) }
            vm.loadTriggers("a", messages.triggersLoadFailed, actions()) { listOf(trigger("t1")) }
            advanceUntilIdle()
            val state = vm.uiState.value
            assertEquals(listOf("i1"), state.instructions.map { it.id })
            assertEquals(listOf("t1"), state.triggers.map { it.id })
            assertFalse(state.instructionsLoading)
            assertFalse(state.triggersLoading)
            assertNull(state.instructionsError)
        }

    @Test
    fun aFailedLoadShowsTheServersSafeSentence() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.loadInstructions("a", messages.instructionsLoadFailed, actions()) {
                throw ApiError(status = 503, retryable = true, userMessage = "down")
            }
            vm.loadTriggers("a", messages.triggersLoadFailed, actions()) { throw IllegalStateException("offline") }
            advanceUntilIdle()
            assertEquals("down", vm.uiState.value.instructionsError)
            assertEquals("triggers failed", vm.uiState.value.triggersError)
            assertFalse(vm.uiState.value.instructionsLoading)
        }

    @Test
    fun aRetryAfterAFailureLoadsAgain() =
        runTest(dispatcher) {
            val vm = viewModel()
            var fail = true
            val fetch: suspend (String) -> List<AgentInstructionItem> = {
                if (fail) throw IllegalStateException("offline")
                listOf(instruction("i1"))
            }
            vm.loadInstructions("a", messages.instructionsLoadFailed, actions(), fetch)
            advanceUntilIdle()
            assertEquals("instructions failed", vm.uiState.value.instructionsError)
            fail = false
            vm.loadInstructions("a", messages.instructionsLoadFailed, actions(), fetch)
            assertNull(vm.uiState.value.instructionsError)
            advanceUntilIdle()
            assertEquals(
                listOf("i1"),
                vm.uiState.value.instructions
                    .map { it.id },
            )
        }

    @Test
    fun anotherAgentStartsFromEmptyLists() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.loadInstructions("a", messages.instructionsLoadFailed, actions()) { listOf(instruction("i1")) }
            advanceUntilIdle()
            vm.loadTriggers("b", messages.triggersLoadFailed, actions()) { listOf(trigger("t2")) }
            assertEquals("b", vm.uiState.value.agentId)
            assertEquals(emptyList<AgentInstructionItem>(), vm.uiState.value.instructions)
            advanceUntilIdle()
            assertEquals(
                listOf("t2"),
                vm.uiState.value.triggers
                    .map { it.id },
            )
        }

    @Test
    fun runningATriggerReloadsTheTriggersAndLeavesANotice() =
        runTest(dispatcher) {
            val vm = viewModel()
            val ran = mutableListOf<String>()
            vm.runTrigger("a", "t1", messages, actions(), { _, id -> ran += id }, { listOf(trigger("t1")) })
            assertEquals("t1", vm.uiState.value.runningTriggerId)
            advanceUntilIdle()
            assertEquals(listOf("t1"), ran)
            assertNull(vm.uiState.value.runningTriggerId)
            assertEquals(
                listOf("t1"),
                vm.uiState.value.triggers
                    .map { it.id },
            )
            assertEquals("ran", vm.uiState.value.notice)
            vm.consumeNotice()
            assertNull(vm.uiState.value.notice)
        }

    @Test
    fun aFailedRunLeavesTheFailureNotice() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm
                .runTrigger(
                    "a",
                    "t1",
                    messages,
                    actions(),
                    { _, _ -> throw IllegalStateException("no") },
                    { emptyList() },
                )
            advanceUntilIdle()
            assertEquals("run failed", vm.uiState.value.notice)
            assertNull(vm.uiState.value.runningTriggerId)
        }

    @Test
    fun clearingHistorySignedOutOnlyClearsLocally() =
        runTest(dispatcher) {
            val vm = viewModel()
            var local = 0
            var server = 0
            vm.clearHistory(false, messages, actions(), { local++ }, { server++ })
            advanceUntilIdle()
            assertEquals(1, local)
            assertEquals(0, server)
            assertEquals("cleared", vm.uiState.value.notice)
        }

    @Test
    fun aFailedClearShowsTheServersSafeSentence() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.clearHistory(true, messages, actions(), {}, {
                throw ApiError(status = 500, retryable = true, userMessage = "server said no")
            })
            assertTrue(vm.uiState.value.clearingHistory)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.clearingHistory)
            assertEquals("server said no", vm.uiState.value.notice)
        }

    @Test
    fun deleteReportsAFailureAndDoesNothingWhileHistoryIsCleared() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.deleteAgent(messages, actions()) { WriteResult.Failure("") }
            advanceUntilIdle()
            assertEquals("delete failed", vm.uiState.value.notice)
            assertFalse(vm.uiState.value.deletingAgent)

            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            vm.clearHistory(true, messages, actions(), {}, { gate.await() })
            var deleted = false
            vm.deleteAgent(messages, actions()) {
                deleted = true
                WriteResult.Success
            }
            advanceUntilIdle()
            assertFalse(deleted)
            gate.complete(Unit)
            advanceUntilIdle()
        }
}
