package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.data.InMemoryMemoryDataSource
import ai.duagenai.design.core.data.MemoryDataSource
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.NEXT_ACTIONS_MEMORY_ID
import ai.duagenai.design.core.data.PROFILE_MEMORY_ID
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryReorganizeResult
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.CursorPage
import ai.duagenai.design.core.ui.FailureCategory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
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

    private val seed =
        listOf(
            MemoryItem("a1", "Launch plan", "Q3", "", "Project", topic = "Dua App", tags = listOf("launch")),
            MemoryItem("a2", "Colours", "Green", "", "Preference", topic = "Dua App", body = "Primary #087C45"),
            MemoryItem("h1", "Sleep", "8 hours", "", "Preference", topic = "Health"),
            MemoryItem("n1", "Loose fact", "", "", "Note"),
        )

    @Test
    fun `topic chips count per topic and a topic filters the list`() =
        runTest(dispatcher) {
            val repo = MemoryRepository(seed = seed, loadDelayMs = 0)
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            assertEquals(listOf(MemoryTopicCount("Dua App", 2), MemoryTopicCount("Health", 1)), vm.uiState.value.topics)
            vm.setTopic("Health")
            assertEquals(
                listOf("h1"),
                vm.uiState.value.visibleMemories
                    .map { it.id },
            )
            vm.setQuery("sleep")
            assertEquals(
                listOf("h1"),
                vm.uiState.value.visibleMemories
                    .map { it.id },
            )
            vm.setTopic(null)
            vm.setQuery("")
            assertEquals(4, vm.uiState.value.visibleMemories.size)
        }

    @Test
    fun `search also finds a memory by its page body or a tag`() =
        runTest(dispatcher) {
            val repo = MemoryRepository(seed = seed, loadDelayMs = 0)
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()
            vm.setQuery("087c45")
            assertEquals(
                listOf("a2"),
                vm.uiState.value.visibleMemories
                    .map { it.id },
            )
            vm.setQuery("LAUNCH")
            assertEquals(
                listOf("a1"),
                vm.uiState.value.visibleMemories
                    .map { it.id },
            )
        }

    @Test
    fun `saving a page updates the row, closes the editor and confirms`() =
        runTest(dispatcher) {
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
            val row =
                vm.uiState.value.memories
                    .first { it.id == "n1" }
            assertEquals("Now a page", row.body)
            assertEquals(listOf("misc"), row.tags)
            assertEquals(
                MemoryTopicCount("Health", 2),
                vm.uiState.value.topics
                    .first { it.topic == "Health" },
            )
        }

    @Test
    fun `a failed save keeps the editor open and says why`() =
        runTest(dispatcher) {
            val failing =
                object : MemoryDataSource by InMemoryMemoryDataSource(seed = seed, loadDelayMs = 0) {
                    override suspend fun updatePage(
                        id: String,
                        body: String?,
                        tags: List<String>?,
                        topic: String?,
                    ): MemoryItem = throw ApiError(status = 502, retryable = true, userMessage = "Server busy hai.")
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
            assertEquals(
                "",
                vm.uiState.value.memories
                    .first { it.id == "a1" }
                    .body,
            )

            vm.closePage()
            assertNull(vm.uiState.value.openPageId)
        }

    @Test
    fun `two quick body edits both stay, and one that no longer fits says so`() =
        runTest(dispatcher) {
            val repo = MemoryRepository(seed = seed, loadDelayMs = 0)
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            val results = mutableListOf<String?>()
            vm.editPageBody("n1", "changed", { it.body + "a" }) { error -> results += error }
            vm.editPageBody("n1", "changed", { it.body + "b" }) { error -> results += error }
            vm.editPageBody("n1", "changed", { null }) { error -> results += error }
            advanceUntilIdle()

            assertEquals(listOf(null, null, "changed"), results)
            val before = seed.first { it.id == "n1" }.body
            assertEquals(
                before + "ab",
                vm.uiState.value.memories
                    .first { it.id == "n1" }
                    .body,
            )
        }

    @Test
    fun `a topic chip turns itself off when its last memory goes`() =
        runTest(dispatcher) {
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

        fun item(
            created: Long,
            updated: Long,
        ) = MemoryItem("m", "T", "", "", "Note", createdAtMs = created, updatedAtMs = updated)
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
        val topics =
            memoryTopics(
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

    @Test
    fun `reorganize reloads, shows the generated pages in the overview, not the list`() =
        runTest(dispatcher) {
            val inner = InMemoryMemoryDataSource(seed = seed, loadDelayMs = 0)
            var runs = 0
            val source =
                object : MemoryDataSource by inner {
                    override suspend fun reorganize(): MemoryReorganizeResult {
                        runs++
                        inner
                            .add(
                                MemoryItem(
                                    PROFILE_MEMORY_ID,
                                    "My profile",
                                    "Builds Dua.",
                                    "",
                                    "profile",
                                    body = "## Projects\n\n- Dua",
                                ),
                            )
                        inner
                            .add(
                                MemoryItem(
                                    NEXT_ACTIONS_MEMORY_ID,
                                    "Next actions",
                                    "2 suggestions",
                                    "",
                                    "next_actions",
                                    body = "- Ship",
                                ),
                            )
                        return MemoryReorganizeResult(merged = 1, topicsRenamed = 2)
                    }
                }
            val repo = MemoryRepository(dataSource = source)
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()
            assertNull(vm.uiState.value.profilePage)

            val messages = mutableListOf<String>()
            vm.reorganize { "merged ${it.merged}, fixed ${it.topicsRenamed}" }
            // A second tap while the first runs does nothing.
            vm.reorganize { "again" }
            assertTrue(vm.uiState.value.reorganizing)
            advanceUntilIdle()
            messages += (vm.events.first() as MemoryUiEvent.ShowSnackbar).message

            assertEquals(1, runs)
            assertFalse(vm.uiState.value.reorganizing)
            assertEquals(listOf("merged 1, fixed 2"), messages)
            assertEquals(
                "Builds Dua.",
                vm.uiState.value.profilePage
                    ?.summary,
            )
            assertEquals(
                "- Ship",
                vm.uiState.value.nextActionsPage
                    ?.body,
            )
            // The list keeps showing only the owner's memories.
            assertEquals(4, vm.uiState.value.visibleMemories.size)
            assertTrue(
                vm.uiState.value.visibleMemories
                    .none { it.id == PROFILE_MEMORY_ID || it.id == NEXT_ACTIONS_MEMORY_ID },
            )
        }

    @Test
    fun `a failed reorganize shows the reason and turns the spinner off`() =
        runTest(dispatcher) {
            val repo = MemoryRepository(seed = seed, loadDelayMs = 0)
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()
            vm.reorganize { "done" }
            advanceUntilIdle()
            val event = vm.events.first() as MemoryUiEvent.ShowSnackbar
            assertEquals("Memory reorganize is not available here.", event.message)
            assertTrue(event.longDuration)
            assertFalse(vm.uiState.value.reorganizing)
        }

    @Test
    fun `the graph links pages that share a topic or a tag and leaves out the generated pages`() {
        fun page(
            id: String,
            topic: String = "",
            tags: List<String> = emptyList(),
            at: Long = 1,
        ) = MemoryItem(id, id, "", "", "Note", topic = topic, tags = tags, updatedAtMs = at)
        val graph =
            memoryGraph(
                listOf(
                    page("a", topic = "Dua App", at = 5),
                    page("b", topic = "dua app", at = 4),
                    page("c", tags = listOf("Android"), at = 3),
                    page("d", tags = listOf("android", "ui"), at = 2),
                    page("e", topic = "Health", at = 1),
                    MemoryItem(PROFILE_MEMORY_ID, "Profile", "", "", "profile", topic = "Dua App", updatedAtMs = 9),
                ),
            )
        val ids = graph.nodes.map { it.id }
        assertFalse(PROFILE_MEMORY_ID in ids)
        assertEquals(setOf("a", "b", "c", "d", "e"), ids.toSet())
        val links = graph.edges.map { (x, y) -> setOf(ids[x], ids[y]) }.toSet()
        assertEquals(setOf(setOf("a", "b"), setOf("c", "d")), links)
    }

    @Test
    fun `the graph keeps only the newest pages and places every dot inside the box`() {
        val many = (1..60).map { MemoryItem("m$it", "m$it", "", "", "Note", topic = "T", updatedAtMs = it.toLong()) }
        val graph = memoryGraph(many)
        assertEquals(40, graph.nodes.size)
        assertTrue(graph.nodes.none { it.id == "m1" })
        val spots = memoryGraphSpots(graph.nodes)
        assertEquals(40, spots.size)
        assertEquals(40, spots.distinct().size)
        assertTrue(spots.all { it.x in 0f..1f && it.y > 0f })
        // Two dots in one column are far enough apart for a 48dp button each.
        spots.groupBy { it.x }.values.forEach { column ->
            column.map { it.y }.sorted().zipWithNext { a, b -> assertTrue(b - a >= 48f) }
        }
        assertTrue(memoryGraphSpots(emptyList()).isEmpty())
    }

    @Test
    fun `groups follow the topics, count what the server knows and keep the rest last`() {
        fun memory(
            id: String,
            topic: String,
        ) = MemoryItem(id, id, "", "", "Note", topic = topic)
        val rows = listOf(memory("a", ""), memory("b", "Home"), memory("c", "Work"), memory("d", "Work"))
        val topics = listOf(MemoryTopicCount("Work", 9), MemoryTopicCount("Home", 1))

        val groups = memoryGroups(rows, topics, unfiltered = true, hasMore = true)
        assertEquals(listOf("Work", "Home", ""), groups.map { it.topic })
        // Nobody knows how many memories have no topic while the server has more pages.
        assertEquals(listOf(9, 1, null), groups.map { it.count })
        assertEquals(listOf("c", "d"), groups.first().memories.map { it.id })

        // A filter hides rows, so the server's totals no longer fit the list.
        val filtered = memoryGroups(rows, topics, unfiltered = false, hasMore = false)
        assertEquals(listOf(2, 1, 1), filtered.map { it.count })
        // One header over everything would say nothing.
        assertTrue(memoryGroups(listOf(memory("a", "")), emptyList(), unfiltered = true, hasMore = false).isEmpty())
    }

    // ------------------------------------------------------------ Space Phase 1

    private val unreadSeed =
        listOf(
            MemoryItem("u1", "Unread one", "s", "", "Note", isNew = true),
            MemoryItem("u2", "Unread two", "s", "", "Note", isNew = true),
            MemoryItem("r1", "Read", "s", "", "Note", isNew = false),
        )

    @Test
    fun `opening a memory clears NEW and the unread count, and mark all read zeroes it`() =
        runTest(dispatcher) {
            val repo = MemoryRepository(seed = unreadSeed, loadDelayMs = 0)
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.unreadCount)
            assertEquals(
                MemoryBadge.Unread,
                memoryBadge(
                    vm.uiState.value.memories
                        .first { it.id == "u1" },
                    0L,
                ),
            )

            vm.openPage("u1")
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.unreadCount)
            val opened =
                vm.uiState.value.memories
                    .first { it.id == "u1" }
            assertEquals(false, opened.isNew)
            assertNull(memoryBadge(opened, 0L))

            vm.markAllRead()
            advanceUntilIdle()
            assertEquals(0, vm.uiState.value.unreadCount)
            assertTrue(
                vm.uiState.value.memories
                    .none { it.isNew == true },
            )
        }

    /** A server that fails read-all (503). */
    private class FailingReadAllSource(
        private val inner: InMemoryMemoryDataSource,
    ) : MemoryDataSource by inner {
        override suspend fun markAllMemoriesRead(): Int =
            throw ApiError(status = 503, retryable = true, userMessage = "Server busy.")
    }

    @Test
    fun `a failed mark all read rolls back and shows a snackbar`() =
        runTest(dispatcher) {
            val repo =
                MemoryRepository(
                    dataSource = FailingReadAllSource(InMemoryMemoryDataSource(seed = unreadSeed, loadDelayMs = 0)),
                )
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            vm.markAllRead("Read mark nahi hua.")
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.unreadCount)
            assertEquals(
                listOf(true, true, false),
                vm.uiState.value.memories
                    .map { it.isNew },
            )
            assertEquals(MemoryUiEvent.ShowSnackbar("Read mark nahi hua."), vm.events.first())
        }

    @Test
    fun `tag filter and Recent updates sort filter and order visible memories`() =
        runTest(dispatcher) {
            val datedSeed =
                listOf(
                    MemoryItem("m1", "Old kotlin note", "s", "", "Note", tags = listOf("kotlin"), updatedAtMs = 100L),
                    MemoryItem(
                        "m2",
                        "Newer android note",
                        "s",
                        "",
                        "Note",
                        tags = listOf("Android", "ui"),
                        updatedAtMs = 300L,
                    ),
                    MemoryItem("m3", "Mid android note", "s", "", "Note", tags = listOf("android"), updatedAtMs = 200L),
                )
            val repo = MemoryRepository(seed = datedSeed, loadDelayMs = 0)
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            assertEquals(listOf("Android", "kotlin", "ui"), vm.uiState.value.availableTags)

            vm.setSortByUpdates(true)
            assertEquals(
                listOf("m2", "m3", "m1"),
                vm.uiState.value.visibleMemories
                    .map { it.id },
            )

            vm.setTag("android")
            assertEquals(
                listOf("m2", "m3"),
                vm.uiState.value.visibleMemories
                    .map { it.id },
            )

            vm.setTag(null)
            vm.setSortByUpdates(false)
            assertEquals(3, vm.uiState.value.visibleMemories.size)
        }

    @Test
    fun `openPage sets openPageId for a saved memory id`() =
        runTest(dispatcher) {
            val repo = MemoryRepository(seed = seed, loadDelayMs = 0)
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            assertNull(vm.uiState.value.openPageId)
            vm.openPage("a1")
            assertEquals("a1", vm.uiState.value.openPageId)
        }

    @Test
    fun `createPage tracks in-flight state, preserves failure message, and bumps token only on success`() =
        runTest(dispatcher) {
            var attempt = 0
            val gate = CompletableDeferred<MemoryItem>()
            val inner = InMemoryMemoryDataSource(seed = seed, loadDelayMs = 0)
            val source =
                object : MemoryDataSource by inner {
                    override suspend fun add(item: MemoryItem): MemoryItem {
                        attempt += 1
                        return when (attempt) {
                            1 -> {
                                throw ApiError(status = 500, retryable = true, userMessage = "Storage offline.")
                            }

                            2 -> {
                                throw ApiError(status = 500, retryable = true, userMessage = "")
                            }

                            3 -> {
                                throw IllegalStateException("raw internals")
                            }

                            else -> {
                                gate.await()
                                inner.add(item)
                            }
                        }
                    }
                }
            val repo = MemoryRepository(dataSource = source)
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            // First failure uses server message and does not bump token.
            vm
                .createPage(
                    title = "Trip",
                    topic = "Personal",
                    body = "Pack bags",
                    failureMessage = "Could not save memory page.",
                )
            advanceUntilIdle()
            assertFalse(vm.uiState.value.creatingPage)
            assertEquals(0, vm.uiState.value.createPageSuccessToken)
            assertEquals("Storage offline.", vm.uiState.value.createPageError)

            // Blank ApiError userMessage falls back to failureMessage.
            vm
                .createPage(
                    title = "Trip",
                    topic = "Personal",
                    body = "Pack bags",
                    failureMessage = "Could not save memory page.",
                )
            advanceUntilIdle()
            assertEquals(0, vm.uiState.value.createPageSuccessToken)
            assertEquals("Could not save memory page.", vm.uiState.value.createPageError)

            // Raw non-ApiError uses repository fallback rather than leaking raw internals.
            vm
                .createPage(
                    title = "Trip",
                    topic = "Personal",
                    body = "Pack bags",
                    failureMessage = "Could not save memory page.",
                )
            advanceUntilIdle()
            assertEquals(0, vm.uiState.value.createPageSuccessToken)
            assertEquals("Could not save the memory.", vm.uiState.value.createPageError)

            // Fourth attempt is in flight: prevents duplicate submissions until confirmed.
            vm
                .createPage(
                    title = "Trip",
                    topic = "Personal",
                    body = "Pack bags",
                    failureMessage = "Could not save memory page.",
                )
            dispatcher.scheduler.runCurrent()
            assertTrue(vm.uiState.value.creatingPage)
            assertNull(vm.uiState.value.createPageError)
            vm.createPage(title = "Duplicate", topic = "", body = "", failureMessage = "Could not save memory page.")
            dispatcher.scheduler.runCurrent()
            assertEquals(4, attempt)

            gate.complete(MemoryItem("m_ok", "Trip", "Pack bags", "", "Note"))
            advanceUntilIdle()
            assertFalse(vm.uiState.value.creatingPage)
            assertEquals(1, vm.uiState.value.createPageSuccessToken)
            assertNull(vm.uiState.value.createPageError)
        }

    @Test
    fun `hasMemoryPageUnsavedChanges detects body, topic, valid tags, and invalid tag edits`() {
        val item =
            MemoryItem("a1", "Launch plan", "Q3", "", "Project", body = "Initial", topic = "Work", tags = listOf("v1"))
        assertFalse(hasMemoryPageUnsavedChanges(item, "Initial", "v1", "Work"))
        assertFalse(hasMemoryPageUnsavedChanges(item, "Initial", "v1", "  Work  "))
        assertTrue(hasMemoryPageUnsavedChanges(item, "Edited", "v1", "Work"))
        assertTrue(hasMemoryPageUnsavedChanges(item, "Initial", "v1", "Personal"))
        assertTrue(hasMemoryPageUnsavedChanges(item, "Initial", "v1, v2", "Work"))
        assertTrue(hasMemoryPageUnsavedChanges(item, "Initial", "bad,{tag}", "Work"))
    }

    @Test
    fun `load failure exposes categorized loadFailureCause`() =
        runTest(dispatcher) {
            val failing =
                object : MemoryDataSource by InMemoryMemoryDataSource(seed = seed, loadDelayMs = 0) {
                    override suspend fun fetch(): List<MemoryItem> = throw ApiError.forReadTimeout("Memory")

                    override suspend fun getMemories(
                        q: String?,
                        unread: Boolean?,
                        cursor: String?,
                        limit: Int,
                        topic: String?,
                    ): CursorPage<MemoryItem> = throw ApiError.forReadTimeout("Memory")
                }
            val repo = MemoryRepository(dataSource = failing)
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            assertEquals(FailureCategory.Timeout, vm.loadFailureCause?.category)
        }

    @Test
    fun `failed page save preserves open draft and retries only on explicit retryLastMutation`() =
        runTest(dispatcher) {
            val inner = InMemoryMemoryDataSource(seed = seed, loadDelayMs = 0)
            var attempts = 0
            val source =
                object : MemoryDataSource by inner {
                    override suspend fun updatePage(
                        id: String,
                        body: String?,
                        tags: List<String>?,
                        topic: String?,
                    ): MemoryItem {
                        attempts += 1
                        if (attempts == 1) {
                            throw ApiError(status = 503, retryable = true, userMessage = "Server unavailable.")
                        }
                        return inner.updatePage(id, body, tags, topic)
                    }
                }
            val repo = MemoryRepository(dataSource = source)
            val vm = remember { MemoryViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            vm.openPage("a1")
            vm.savePage("a1", body = "Preserved draft", tags = emptyList(), topic = "Dua App", savedMessage = "Saved")
            advanceUntilIdle()

            assertEquals(1, attempts)
            assertEquals("a1", vm.uiState.value.openPageId)
            assertEquals(FailureCategory.Server, vm.lastFailureCause?.category)
            assertTrue(vm.canRetryLastMutation)
            assertTrue(vm.consumeMutationFailureSnackbar())

            vm.retryLastMutation()
            advanceUntilIdle()

            assertEquals(2, attempts)
            assertNull(vm.uiState.value.openPageId)
            assertFalse(vm.canRetryLastMutation)
            assertNull(vm.lastFailureCause)
            assertEquals(
                "Preserved draft",
                vm.uiState.value.memories
                    .first { it.id == "a1" }
                    .body,
            )
        }
}
