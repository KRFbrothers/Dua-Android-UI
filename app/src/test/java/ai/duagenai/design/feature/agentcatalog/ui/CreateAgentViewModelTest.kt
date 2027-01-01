package ai.duagenai.design.feature.agentcatalog.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.UiText
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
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

/** Create Agent: prompt writing and agent submission states, errors, and guards. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class CreateAgentViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    @After
    fun tearDown() {
        store.clear()
    }

    private fun viewModel(): CreateAgentViewModel =
        ViewModelProvider(store, CreateAgentViewModel.factory())[CreateAgentViewModel::class.java]

    private fun TestScope.screen(): CoroutineScope = CoroutineScope(dispatcher)

    @Test
    fun factoryBuildsAViewModelThatStartsIdle() {
        assertTrue(CreateAgentViewModel.factory() is ViewModelProvider.Factory)
        val state = viewModel().uiState.value
        assertFalse(state.generating)
        assertFalse(state.generateFailed)
        assertEquals(0, state.generatedCount)
        assertNull(state.generatedPrompt)
        assertFalse(state.creating)
        assertNull(state.createError)
        assertFalse(state.created)
    }

    @Test
    fun generatingShowsWhileThePromptIsWritten() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.generate("plans trips", "Trip", screen()) { _, _ -> "Be a trip planner" }
            assertTrue(vm.uiState.value.generating)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.generating)
            assertEquals("Be a trip planner", vm.uiState.value.generatedPrompt)
            assertEquals(1, vm.uiState.value.generatedCount)
        }

    @Test
    fun theDescriptionAndNameArePassedToTheServer() =
        runTest(dispatcher) {
            val vm = viewModel()
            val asked = mutableListOf<String>()
            vm.generate("plans trips", "Trip", screen()) { description, name ->
                asked += "$description|$name"
                "ok"
            }
            advanceUntilIdle()
            assertEquals(listOf("plans trips|Trip"), asked)
        }

    @Test
    fun aFailureIsShownAndTheOldPromptStays() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.generate("a", "A", screen()) { _, _ -> "first" }
            advanceUntilIdle()
            vm.generate("b", "B", screen()) { _, _ -> throw IllegalStateException("offline") }
            advanceUntilIdle()
            assertTrue(vm.uiState.value.generateFailed)
            assertFalse(vm.uiState.value.generating)
            assertEquals("first", vm.uiState.value.generatedPrompt)
            assertEquals(1, vm.uiState.value.generatedCount)
        }

    @Test
    fun editingTheDescriptionClearsTheFailure() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.generate("a", "A", screen()) { _, _ -> throw IllegalStateException("offline") }
            advanceUntilIdle()
            vm.clearGenerateFailure()
            assertFalse(vm.uiState.value.generateFailed)
        }

    @Test
    fun aNewTryClearsTheEarlierFailure() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.generate("a", "A", screen()) { _, _ -> throw IllegalStateException("offline") }
            advanceUntilIdle()
            vm.generate("a", "A", screen()) { _, _ -> "second" }
            assertFalse(vm.uiState.value.generateFailed)
            advanceUntilIdle()
            assertEquals("second", vm.uiState.value.generatedPrompt)
        }

    @Test
    fun aSecondTapWhileWritingDoesNothing() =
        runTest(dispatcher) {
            val vm = viewModel()
            var calls = 0
            val generate: suspend (String, String) -> String = { _, _ ->
                calls++
                "ok"
            }
            vm.generate("a", "A", screen(), generate)
            vm.generate("a", "A", screen(), generate)
            advanceUntilIdle()
            assertEquals(1, calls)
        }

    @Test
    fun submitShowsCreatingUntilServerConfirmsSuccess() =
        runTest(dispatcher) {
            val vm = viewModel()
            val gate = CompletableDeferred<WriteResult>()
            vm.submit(screen()) { gate.await() }
            assertTrue(vm.uiState.value.creating)
            assertFalse(vm.uiState.value.created)
            assertNull(vm.uiState.value.createError)

            gate.complete(WriteResult.Success)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.creating)
            assertTrue(vm.uiState.value.created)
            assertNull(vm.uiState.value.createError)

            vm.consumeCreated()
            assertFalse(vm.uiState.value.created)
        }

    @Test
    fun aSecondSubmitWhileCreatingOrAfterSuccessDoesNothing() =
        runTest(dispatcher) {
            val vm = viewModel()
            var calls = 0
            val gate = CompletableDeferred<WriteResult>()
            val create: suspend () -> WriteResult = {
                calls++
                gate.await()
            }
            vm.submit(screen(), create)
            vm.submit(screen(), create)
            gate.complete(WriteResult.Success)
            advanceUntilIdle()
            vm.submit(screen(), create)
            advanceUntilIdle()
            assertEquals(1, calls)
        }

    @Test
    fun submitFailureKeepsScreenOpenAndShowsServerMessage() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.submit(screen()) { WriteResult.Failure("Agent limit reached.") }
            advanceUntilIdle()

            assertFalse(vm.uiState.value.creating)
            assertFalse(vm.uiState.value.created)
            assertEquals(UiText.DynamicString("Agent limit reached."), vm.uiState.value.createError)
        }

    @Test
    fun submitFailureWithBlankMessageOrUnexpectedExceptionUsesFallbackString() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.submit(screen()) { WriteResult.Failure("   ") }
            advanceUntilIdle()
            assertEquals(UiText.StringResource(R.string.create_agent_failed), vm.uiState.value.createError)

            vm.clearCreateError()
            assertNull(vm.uiState.value.createError)

            vm.submit(screen()) { throw IllegalStateException("socket closed") }
            advanceUntilIdle()
            assertEquals(UiText.StringResource(R.string.create_agent_failed), vm.uiState.value.createError)
            assertFalse(vm.uiState.value.created)
        }

    @Test
    fun submitApiErrorUsesCuratedUserMessageAndRetryClearsIt() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.submit(screen()) {
                throw ApiError(status = 400, retryable = false, userMessage = "Agent name is already taken.")
            }
            advanceUntilIdle()
            assertEquals(UiText.DynamicString("Agent name is already taken."), vm.uiState.value.createError)

            vm.submit(screen()) { WriteResult.Success }
            assertNull(vm.uiState.value.createError)
            assertTrue(vm.uiState.value.creating)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.created)
        }
}
