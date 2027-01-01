package ai.duagenai.design.feature.agentprofile.ui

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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Edit agent: saving the name, description and look, and a save that fails. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AgentSettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    @After
    fun tearDown() {
        store.clear()
    }

    private fun viewModel(): AgentSettingsViewModel =
        ViewModelProvider(store, AgentSettingsViewModel.factory())[AgentSettingsViewModel::class.java]

    private fun TestScope.screen(): CoroutineScope = CoroutineScope(dispatcher)

    @Test
    fun factoryBuildsAViewModelThatIsNotSaving() {
        assertTrue(AgentSettingsViewModel.factory() is ViewModelProvider.Factory)
        assertFalse(viewModel().uiState.value.saving)
    }

    @Test
    fun aStoredSaveReportsSuccess() =
        runTest(dispatcher) {
            val vm = viewModel()
            val results = mutableListOf<Boolean>()
            vm.save("Trip", "Plans", "Be concise.", null, screen(), { _, _, _, _ -> true }, { results += it })
            assertTrue(vm.uiState.value.saving)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.saving)
            assertEquals(listOf(true), results)
        }

    @Test
    fun aSaveTheServerDidNotStoreReportsFailure() =
        runTest(dispatcher) {
            val vm = viewModel()
            val results = mutableListOf<Boolean>()
            vm.save("Trip", "Plans", "Be concise.", null, screen(), { _, _, _, _ -> false }, { results += it })
            advanceUntilIdle()
            assertEquals(listOf(false), results)
            assertFalse(vm.uiState.value.saving)
        }

    @Test
    fun aSaveThatThrowsReportsFailure() =
        runTest(dispatcher) {
            val vm = viewModel()
            val results = mutableListOf<Boolean>()
            vm.save(
                "Trip",
                "Plans",
                "Be concise.",
                null,
                screen(),
                { _, _, _, _ -> throw IllegalStateException("offline") },
                { results += it },
            )
            advanceUntilIdle()
            assertEquals(listOf(false), results)
            assertFalse(vm.uiState.value.saving)
        }

    @Test
    fun theEditedValuesReachTheSaveCall() =
        runTest(dispatcher) {
            val vm = viewModel()
            val saved = mutableListOf<String>()
            vm.save("Trip", "Plans", "Always cite sources.", "look:circle", screen(), { name, desc, prompt, avatar ->
                saved += "$name|$desc|$prompt|$avatar"
                true
            }, {})
            advanceUntilIdle()
            assertEquals(listOf("Trip|Plans|Always cite sources.|look:circle"), saved)
        }

    @Test
    fun aSecondSaveWhileOneRunsDoesNothing() =
        runTest(dispatcher) {
            val vm = viewModel()
            var calls = 0
            val save: suspend (String, String, String, String?) -> Boolean = { _, _, _, _ ->
                calls++
                true
            }
            vm.save("A", "", "", null, screen(), save, {})
            vm.save("B", "", "", null, screen(), save, {})
            advanceUntilIdle()
            assertEquals(1, calls)
        }
}
