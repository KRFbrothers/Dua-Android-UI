package ai.duagenai.design.feature

import ai.duagenai.design.data.InMemoryMemoryDataSource
import ai.duagenai.design.data.MemoryDataSource
import ai.duagenai.design.data.MemoryItem
import ai.duagenai.design.data.MemoryRepository
import ai.duagenai.design.data.ApiError
import ai.duagenai.design.feature.memory.MemoryBadge
import ai.duagenai.design.feature.memory.MemoryTopicCount
import ai.duagenai.design.feature.memory.MemoryUiEvent
import ai.duagenai.design.feature.memory.MemoryViewModel
import ai.duagenai.design.feature.memory.memoryBadge
import ai.duagenai.design.feature.memory.memoryTopics
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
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

/** Memory pages on the Memory tab: topic chips, the page editor's open / save / close, and the badges. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MemoryPagesViewModelTest {

    private val dispatcher: TestDispatcher = StandardTestDispatcher()
    private val viewModelStore = ViewModelStore()
    private var created = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        Dispatchers.resetMain()
    }

    private inline fun <reified T : ViewModel> remember(crossinline create: () -> T): T {
        val factory = viewModelFactory { initializer { create() } }
        return ViewModelProvider(viewModelStore, factory)["vm-${created++}", T::class.java]
    }

    private val seed = listOf(
        MemoryItem("a1", "Launch plan", "Q3", "", "Project", topic = "Dua App", tags = listOf("launch")),
        MemoryItem("a2", "Colours", "Green", "", "Preference", topic = "Dua App", body = "Primary #087C45"),
        MemoryItem("h1", "Sleep", "8 hours", "", "Preference", topic = "Health"),
        MemoryItem("n1", "Loose fact", "", "", "Note"),
    )

    @Test
    fun `topic chips count per topic and a topic filters the list`() = runTest(dispatcher) {
        val repo = MemoryRepository(seed = seed, loadDelayMs = 0)
        val vm = remember { MemoryViewModel(initialRepository = repo) }
        vm.retry()
        advanceUntilIdle()

        assertEquals(listOf(MemoryTopicCount("Dua App", 2), MemoryTopicCount("Health", 1)), vm.uiState.value.topics)
        vm.setTopic("Health")
        assertEquals(listOf("h1"), vm.uiState.value.visibleMemories.map { it.id })
        vm.setQuery("sleep")
        assertEquals(listOf("h1"), vm.uiState.value.visibleMemories.map { it.id })
        vm.setTopic(null)
        vm.setQuery("")
        assertEquals(4, vm.uiState.value.visibleMemories.size)
    }

    @Test
    fun `search also finds a memory by its page body or a tag`() = runTest(dispatcher) {
        val repo = MemoryRepository(seed = seed, loadDelayMs = 0)
        val vm = remember { MemoryViewModel(initialRepository = repo) }
        vm.retry()
        advanceUntilIdle()
        vm.setQuery("087c45")
        assertEquals(listOf("a2"), vm.uiState.value.visibleMemories.map { it.id })
        vm.setQuery("LAUNCH")
        assertEquals(listOf("a1"), vm.uiState.value.visibleMemories.map { it.id })
    }

    @Test
    fun `saving a page updates the row, closes the editor and confirms`() = runTest(dispatcher) {
        val repo = MemoryRepository(seed = seed, loadDelayMs = 0)
        val vm = remember { MemoryViewModel(initialRepository = repo) }
        vm.retry()
        advanceUntilIdle()

        vm.openPage("n1")
        assertEquals("n1", vm.uiState.value.openPageId)
        vm.savePage("n1", body = "Now a page", tags = listOf("misc"), topic = "Health", savedMessage = "Page saved")
        advanceUntilIdle()

        assertNull(vm.uiState.value.openPageId)
        assertFalse(vm.uiState.value.pageSaving)
        assertEquals(MemoryUiEvent.ShowSnackbar("Page saved"), vm.events.first())
        val row = vm.uiState.value.memories.first { it.id == "n1" }
        assertEquals("Now a page", row.body)
        assertEquals(listOf("misc"), row.tags)
        assertEquals(MemoryTopicCount("Health", 2), vm.uiState.value.topics.first { it.topic == "Health" })
    }

    @Test
    fun `a failed save keeps the editor open and says why`() = runTest(dispatcher) {
        val failing = object : MemoryDataSource by InMemoryMemoryDataSource(seed = seed, loadDelayMs = 0) {
            override suspend fun updatePage(id: String, body: String?, tags: List<String>?, topic: String?): MemoryItem =
                throw ApiError(status = 502, retryable = true, userMessage = "Server busy hai.")
        }
        val repo = MemoryRepository(dataSource = failing)
        val vm = remember { MemoryViewModel(initialRepository = repo) }
        vm.retry()
        advanceUntilIdle()

        vm.openPage("a1")
        vm.savePage("a1", body = "Draft", tags = emptyList(), topic = "Dua App", savedMessage = "Page saved")
        advanceUntilIdle()

        assertEquals("a1", vm.uiState.value.openPageId)
        assertFalse(vm.uiState.value.pageSaving)
        assertEquals(MemoryUiEvent.ShowSnackbar("Server busy hai.", longDuration = true), vm.events.first())
        assertEquals("", vm.uiState.value.memories.first { it.id == "a1" }.body)

        vm.closePage()
        assertNull(vm.uiState.value.openPageId)
    }

    @Test
    fun `a topic chip turns itself off when its last memory goes`() = runTest(dispatcher) {
        val repo = MemoryRepository(seed = seed, loadDelayMs = 0)
        val vm = remember { MemoryViewModel(initialRepository = repo) }
        vm.retry()
        advanceUntilIdle()
        vm.setTopic("Health")
        vm.delete(seed.first { it.id == "h1" }, deletedMessage = "Memory deleted", undoFailedMessage = "")
        advanceUntilIdle()
        assertNull(vm.uiState.value.topic)
        assertEquals(3, vm.uiState.value.visibleMemories.size)
    }

    @Test
    fun `badges mark new and recently updated memories for a day`() {
        val now = 10L * 24 * 60 * 60 * 1000
        val hour = 60L * 60 * 1000
        fun item(created: Long, updated: Long) = MemoryItem("m", "T", "", "", "Note", createdAtMs = created, updatedAtMs = updated)
        assertEquals(MemoryBadge.New, memoryBadge(item(now - hour, now - hour), now))
        assertEquals(MemoryBadge.Updated, memoryBadge(item(now - 5 * 24 * hour, now - hour), now))
        assertNull(memoryBadge(item(now - 5 * 24 * hour, now - 5 * 24 * hour), now))
        assertNull(memoryBadge(item(now - 5 * 24 * hour, now - 25 * hour), now))
        assertNull(memoryBadge(item(0, 0), now))
        // A save in the same minute as the create is still just New.
        assertEquals(MemoryBadge.New, memoryBadge(item(now - hour, now - hour + 1_000), now))
    }

    @Test
    fun `memoryTopics skips blank topics and orders by count then name`() {
        val topics = memoryTopics(
            listOf(
                MemoryItem("1", "", "", "", "", topic = "b"),
                MemoryItem("2", "", "", "", "", topic = "A"),
                MemoryItem("3", "", "", "", "", topic = "b"),
                MemoryItem("4", "", "", "", "", topic = " "),
            ),
        )
        assertEquals(listOf(MemoryTopicCount("b", 2), MemoryTopicCount("A", 1)), topics)
        assertTrue(memoryTopics(emptyList()).isEmpty())
    }
}
