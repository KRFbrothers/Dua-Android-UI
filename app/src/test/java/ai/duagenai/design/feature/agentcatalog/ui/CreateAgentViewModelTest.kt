package ai.duagenai.design.feature.agentcatalog.ui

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

/** Create Agent: writing the prompt, its failure, and clearing that failure. */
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
}
