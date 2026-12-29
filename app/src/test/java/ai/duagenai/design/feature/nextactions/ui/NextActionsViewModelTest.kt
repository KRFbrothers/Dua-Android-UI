package ai.duagenai.design.feature.nextactions.ui

import ai.duagenai.design.core.model.NextAction
import ai.duagenai.design.core.model.NextActionDue
import ai.duagenai.design.core.ui.ListLoad
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Next Actions: the actions and load read from the memory page, and which memory call Retry runs. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class NextActionsViewModelTest {
    private val store = ViewModelStore()

    @After
    fun tearDown() {
        store.clear()
    }

    private fun viewModel(): NextActionsViewModel =
        ViewModelProvider(store, NextActionsViewModel.factory())[NextActionsViewModel::class.java]

    private fun action(id: String) = NextAction(id, "Do $id", "Memory", NextActionDue.Today, byAgent = false)

    private class Retries {
        val calls = mutableListOf<String>()
        val reload: () -> Unit = { calls += "reload" }
        val clear: () -> Unit = { calls += "clear" }
        val more: () -> Unit = { calls += "more" }
    }

    private fun NextActionsViewModel.retryInto(retries: Retries) = retry(retries.reload, retries.clear, retries.more)

    @Test
    fun factoryBuildsAViewModelThatStartsEmptyAndLoaded() {
        assertTrue(NextActionsViewModel.factory() is ViewModelProvider.Factory)
        val state = viewModel().uiState.value
        assertEquals(emptyList<NextAction>(), state.actions)
        assertEquals(ListLoad.Loaded, state.load)
    }

    @Test
    fun theActionsAndLoadReadFromMemoryAreKept() {
        val vm = viewModel()
        vm.show(listOf(action("a"), action("b")), ListLoad.Loading, memoryLoaded = false, serverFiltered = false)
        assertEquals(
            listOf("a", "b"),
            vm.uiState.value.actions
                .map { it.id },
        )
        assertEquals(ListLoad.Loading, vm.uiState.value.load)
    }

    @Test
    fun aLaterMemoryReadingReplacesTheEarlierOne() {
        val vm = viewModel()
        vm.show(emptyList(), ListLoad.Loading, memoryLoaded = false, serverFiltered = false)
        vm.show(listOf(action("a")), ListLoad.Loaded, memoryLoaded = true, serverFiltered = false)
        assertEquals(
            listOf("a"),
            vm.uiState.value.actions
                .map { it.id },
        )
        assertEquals(ListLoad.Loaded, vm.uiState.value.load)
    }

    @Test
    fun signedOutKeepsTheSignInFailure() {
        val vm = viewModel()
        val signIn = ListLoad.Failed("Sign in", retryable = false)
        vm.show(emptyList(), signIn, memoryLoaded = true, serverFiltered = false)
        assertEquals(signIn, vm.uiState.value.load)
    }

    @Test
    fun retryReloadsTheMemoriesWhileTheyAreNotLoaded() {
        val vm = viewModel()
        val retries = Retries()
        vm.show(emptyList(), ListLoad.Failed("no network"), memoryLoaded = false, serverFiltered = true)
        vm.retryInto(retries)
        assertEquals(NextActionsRetry.ReloadMemories, vm.uiState.value.retry)
        assertEquals(listOf("reload"), retries.calls)
    }

    @Test
    fun retryClearsTheMemoryFilterWhenItHidesThePage() {
        val vm = viewModel()
        val retries = Retries()
        vm.show(emptyList(), ListLoad.Failed("partial"), memoryLoaded = true, serverFiltered = true)
        vm.retryInto(retries)
        assertEquals(NextActionsRetry.ClearMemoryFilter, vm.uiState.value.retry)
        assertEquals(listOf("clear"), retries.calls)
    }

    @Test
    fun retryLoadsMoreWhenMoreMemoryPagesAreLeft() {
        val vm = viewModel()
        val retries = Retries()
        vm.show(emptyList(), ListLoad.Failed("partial"), memoryLoaded = true, serverFiltered = false)
        vm.retryInto(retries)
        assertEquals(NextActionsRetry.LoadMoreMemories, vm.uiState.value.retry)
        assertEquals(listOf("more"), retries.calls)
    }

    @Test
    fun retryFollowsTheLatestMemoryReading() {
        val vm = viewModel()
        val retries = Retries()
        vm.show(emptyList(), ListLoad.Loading, memoryLoaded = false, serverFiltered = false)
        vm.show(emptyList(), ListLoad.Failed("partial"), memoryLoaded = true, serverFiltered = true)
        vm.retryInto(retries)
        assertEquals(listOf("clear"), retries.calls)
    }
}
