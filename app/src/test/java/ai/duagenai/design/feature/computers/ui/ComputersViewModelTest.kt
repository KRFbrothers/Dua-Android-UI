package ai.duagenai.design.feature.computers.ui

import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.feature.computers.data.ComputerItem
import ai.duagenai.design.feature.computers.data.ComputersDataSource
import ai.duagenai.design.feature.computers.data.ComputersRepository
import ai.duagenai.design.feature.computers.data.PairCode
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Computers: load, error and retry, signed out, Add (pair code) and Remove, with a fake source. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ComputersViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    private class FakeSource : ComputersDataSource {
        var computers =
            mutableListOf(
                ComputerItem("pc1", "Fareed PC", "windows", online = true, folders = listOf("Dua")),
            )
        var failList: Exception? = null
        var failPair: Exception? = null
        var held: CompletableDeferred<Unit>? = null
        var lists = 0
        val removed = mutableListOf<String>()

        override suspend fun list(): List<ComputerItem> {
            lists += 1
            held?.let { withContext(NonCancellable) { it.await() } }
            failList?.let { throw it }
            return computers.toList()
        }

        override suspend fun newPairCode(): PairCode {
            failPair?.let { throw it }
            return PairCode("DUA-ABCD-EFGH", "2026-12-18T10:10:00Z")
        }

        override suspend fun remove(id: String) {
            removed += id
            computers.removeAll { it.id == id }
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel(source: FakeSource): ComputersViewModel {
        val factory =
            viewModelFactory { initializer { ComputersViewModel(ComputersRepository(source), clock = { 42L }) } }
        return ViewModelProvider(store, factory)[ComputersViewModel::class.java]
    }

    @Test
    fun loadShowsTheComputers() =
        runTest(dispatcher) {
            val vm = viewModel(FakeSource())
            assertEquals(ComputersUiState.Loading, vm.uiState.value)
            vm.load()
            advanceUntilIdle()
            val state = vm.uiState.value as ComputersUiState.Success
            assertEquals(listOf("Fareed PC"), state.computers.map { it.name })
            assertEquals(42L, state.checkedAtMillis)
        }

    @Test
    fun loadErrorKeepsTheSafeMessageAndRetryRecovers() =
        runTest(dispatcher) {
            val source =
                FakeSource().apply {
                    failList = ApiError(status = 500, retryable = true, userMessage = "Server is busy.")
                }
            val vm = viewModel(source)
            vm.load()
            advanceUntilIdle()
            assertEquals(ComputersUiState.Error("Server is busy."), vm.uiState.value)

            source.failList = IllegalStateException("raw internals")
            vm.load()
            advanceUntilIdle()
            assertEquals(ComputersUiState.Error(null), vm.uiState.value)

            source.failList = null
            vm.load()
            advanceUntilIdle()
            assertTrue(vm.uiState.value is ComputersUiState.Success)
        }

    /** A request on the network cannot be called back: it may fail after the newer one has answered. */
    @Test
    fun aDroppedLoadThatFailsLateDoesNotHideTheNewerOne() =
        runTest(dispatcher) {
            val old = CompletableDeferred<Unit>()
            val source = FakeSource().apply { held = old }
            val vm = viewModel(source)
            vm.load()
            advanceUntilIdle()
            source.held = null
            vm.load()
            advanceUntilIdle()
            assertTrue(vm.uiState.value is ComputersUiState.Success)

            old.completeExceptionally(ApiError(status = 503, retryable = true, userMessage = "Too late."))
            advanceUntilIdle()
            assertTrue(vm.uiState.value is ComputersUiState.Success)
        }

    @Test
    fun signedOutMakesNoCall() =
        runTest(dispatcher) {
            val source = FakeSource()
            val vm = viewModel(source)
            vm.showSignedOut()
            advanceUntilIdle()
            assertEquals(ComputersUiState.SignedOut, vm.uiState.value)
            assertEquals(0, source.lists)
        }

    @Test
    fun addShowsThePairCodeAndDoneChecksTheListAgain() =
        runTest(dispatcher) {
            val source = FakeSource()
            val vm = viewModel(source)
            vm.load()
            advanceUntilIdle()
            vm.makePairCode()
            advanceUntilIdle()
            assertEquals("DUA-ABCD-EFGH", vm.pairCode.value?.code)
            assertEquals(false, (vm.uiState.value as ComputersUiState.Success).busy)

            vm.dismissPairCode()
            advanceUntilIdle()
            assertNull(vm.pairCode.value)
            assertEquals(2, source.lists)
        }

    @Test
    fun addFailureSendsTheServerMessage() =
        runTest(dispatcher) {
            val source =
                FakeSource().apply {
                    failPair =
                        ApiError(status = 409, retryable = false, userMessage = "You can link up to 10 computers.")
                }
            val vm = viewModel(source)
            vm.load()
            advanceUntilIdle()
            vm.makePairCode()
            advanceUntilIdle()
            assertNull(vm.pairCode.value)
            assertEquals(ComputersUiEvent.Failed("You can link up to 10 computers."), vm.events.first())
        }

    @Test
    fun removeDropsTheRowAndSaysSo() =
        runTest(dispatcher) {
            val source = FakeSource()
            val vm = viewModel(source)
            vm.load()
            advanceUntilIdle()
            val pc = (vm.uiState.value as ComputersUiState.Success).computers.single()
            vm.remove(pc)
            advanceUntilIdle()
            assertEquals(listOf("pc1"), source.removed)
            assertTrue((vm.uiState.value as ComputersUiState.Success).computers.isEmpty())
            assertEquals(ComputersUiEvent.Removed("Fareed PC"), vm.events.first())
        }
}
