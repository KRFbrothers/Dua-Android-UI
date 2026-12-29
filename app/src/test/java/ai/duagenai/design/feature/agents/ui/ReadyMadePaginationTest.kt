package ai.duagenai.design.feature.agents.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.AgentsDataSource
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.CATALOG_PAGE_SIZE
import ai.duagenai.design.core.data.InMemoryAgentsDataSource
import ai.duagenai.design.core.model.AgentCatalogItem
import ai.duagenai.design.core.model.AgentCatalogPage
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.UiText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

@OptIn(ExperimentalCoroutinesApi::class)
class ReadyMadePaginationTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun catalogItems(
        count: Int,
        prefix: String = "agent",
    ): List<AgentCatalogItem> =
        List(count) { index ->
            AgentCatalogItem(
                slug = "$prefix-$index",
                name = "Agent $index",
                description = "Description $index",
            )
        }

    @Test
    fun `first render emits after one fetchCatalog round-trip on a multi-page catalog`() =
        runTest(dispatcher) {
            val all = catalogItems(60)
            val offsets = mutableListOf<Int>()
            val source =
                object : AgentsDataSource by InMemoryAgentsDataSource(emptyList()) {
                    override suspend fun fetchCatalog(
                        query: String,
                        category: String?,
                        limit: Int,
                        offset: Int,
                    ): AgentCatalogPage {
                        offsets += offset
                        return AgentCatalogPage(
                            agents = all.drop(offset).take(limit),
                            total = all.size,
                            limit = limit,
                            offset = offset,
                        )
                    }
                }
            val vm = AgentsViewModel(initialAgents = AgentsRepository(source))

            vm.showReadyMade(true)
            advanceUntilIdle()

            // 1 round-trip to first render instead of ceil(60 / 25) = 3.
            assertEquals(listOf(0), offsets)
            val state = vm.uiState.value.readyMade
            assertEquals(CATALOG_PAGE_SIZE, state.items?.size)
            assertEquals(CATALOG_PAGE_SIZE, state.nextOffset)
            assertTrue(state.canLoadMore)
            assertFalse(state.loadingMore)
            assertNull(state.error)
            assertNull(state.moreError)
        }

    @Test
    fun `loadMoreReadyMade appends deduplicated pages and advances offset by raw page size`() =
        runTest(dispatcher) {
            val page0 = catalogItems(CATALOG_PAGE_SIZE, prefix = "agent")
            // Include 2 duplicate slugs from page 0 plus 23 new items so raw size is 25 while deduped size is 48.
            val page1 =
                listOf(page0[0], page0[1]) +
                    List(CATALOG_PAGE_SIZE - 2) { i ->
                        AgentCatalogItem("agent-${CATALOG_PAGE_SIZE + i}", "Agent ${CATALOG_PAGE_SIZE + i}", "Desc")
                    }
            val page2 =
                List(10) { i ->
                    AgentCatalogItem("agent-${CATALOG_PAGE_SIZE * 2 + i}", "Agent ${CATALOG_PAGE_SIZE * 2 + i}", "Desc")
                }
            val offsets = mutableListOf<Int>()
            val source =
                object : AgentsDataSource by InMemoryAgentsDataSource(emptyList()) {
                    override suspend fun fetchCatalog(
                        query: String,
                        category: String?,
                        limit: Int,
                        offset: Int,
                    ): AgentCatalogPage {
                        offsets += offset
                        val rows =
                            when (offset) {
                                0 -> page0
                                CATALOG_PAGE_SIZE -> page1
                                CATALOG_PAGE_SIZE * 2 -> page2
                                else -> emptyList()
                            }
                        return AgentCatalogPage(rows, total = 60, limit = limit, offset = offset)
                    }
                }
            val vm = AgentsViewModel(initialAgents = AgentsRepository(source))

            vm.showReadyMade(true)
            advanceUntilIdle()
            assertEquals(listOf(0), offsets)

            vm.loadMoreReadyMade()
            advanceUntilIdle()
            assertEquals(listOf(0, 25), offsets)
            val afterPage1 = vm.uiState.value.readyMade
            assertEquals(48, afterPage1.items?.size)
            // nextOffset advances by offset + page.agents.size (25 + 25 = 50), not deduped length (48).
            assertEquals(50, afterPage1.nextOffset)
            assertTrue(afterPage1.canLoadMore)

            vm.loadMoreReadyMade()
            advanceUntilIdle()
            assertEquals(listOf(0, 25, 50), offsets)
            val afterPage2 = vm.uiState.value.readyMade
            assertEquals(58, afterPage2.items?.size)
            assertNull(afterPage2.nextOffset)
            assertFalse(afterPage2.canLoadMore)

            // Extra call after reaching the end is a no-op.
            vm.loadMoreReadyMade()
            advanceUntilIdle()
            assertEquals(listOf(0, 25, 50), offsets)
        }

    @Test
    fun `mid-pagination error preserves loaded items and recovers on retry`() =
        runTest(dispatcher) {
            val all = catalogItems(50)
            var page1Error: Exception? = ApiError(status = 503, retryable = true, userMessage = "Page 2 failed")
            val source =
                object : AgentsDataSource by InMemoryAgentsDataSource(emptyList()) {
                    override suspend fun fetchCatalog(
                        query: String,
                        category: String?,
                        limit: Int,
                        offset: Int,
                    ): AgentCatalogPage {
                        if (offset > 0 && page1Error != null) throw page1Error!!
                        return AgentCatalogPage(
                            all.drop(offset).take(limit),
                            total = all.size,
                            limit = limit,
                            offset = offset,
                        )
                    }
                }
            val vm = AgentsViewModel(initialAgents = AgentsRepository(source))

            vm.showReadyMade(true)
            advanceUntilIdle()
            assertEquals(
                25,
                vm.uiState.value.readyMade.items
                    ?.size,
            )

            vm.loadMoreReadyMade()
            advanceUntilIdle()
            val failed = vm.uiState.value.readyMade
            assertEquals(25, failed.items?.size)
            assertEquals(25, failed.nextOffset)
            assertNull(failed.error)
            assertFalse(failed.loadingMore)
            assertEquals(UiText.DynamicString("Page 2 failed"), failed.moreError)
            assertTrue(failed.canLoadMore)

            // Non-ApiError falls back to the localized string resource.
            page1Error = IllegalStateException("boom")
            vm.loadMoreReadyMade()
            advanceUntilIdle()
            assertEquals(
                UiText.StringResource(R.string.agents_ready_made_load_failed),
                vm.uiState.value.readyMade.moreError,
            )
            assertEquals(
                25,
                vm.uiState.value.readyMade.items
                    ?.size,
            )

            // Retry recovers and appends page 2.
            page1Error = null
            vm.loadMoreReadyMade()
            advanceUntilIdle()
            val recovered = vm.uiState.value.readyMade
            assertEquals(50, recovered.items?.size)
            assertNull(recovered.moreError)
            assertNull(recovered.nextOffset)
            assertFalse(recovered.loadingMore)
        }

    @Test
    fun `showReadyMade skips redundant refetch when already loaded while refresh reloads from offset 0`() =
        runTest(dispatcher) {
            val all = catalogItems(30)
            val offsets = mutableListOf<Int>()
            val source =
                object : AgentsDataSource by InMemoryAgentsDataSource(emptyList()) {
                    override suspend fun fetchCatalog(
                        query: String,
                        category: String?,
                        limit: Int,
                        offset: Int,
                    ): AgentCatalogPage {
                        offsets += offset
                        return AgentCatalogPage(
                            all.drop(offset).take(limit),
                            total = all.size,
                            limit = limit,
                            offset = offset,
                        )
                    }
                }
            val vm = AgentsViewModel(initialAgents = AgentsRepository(source))

            vm.showReadyMade(true)
            advanceUntilIdle()
            assertEquals(listOf(0), offsets)

            vm.showReadyMade(false)
            vm.showReadyMade(true)
            advanceUntilIdle()
            assertEquals(listOf(0), offsets)

            vm.refresh()
            advanceUntilIdle()
            assertEquals(listOf(0, 0), offsets)
        }

    @Test
    fun `refresh and bindAgents discard stale in-flight page responses`() =
        runTest(dispatcher) {
            val initial = catalogItems(50, prefix = "old")
            val refreshed = catalogItems(10, prefix = "fresh")
            var useRefreshed = false
            val page1Gate = CompletableDeferred<Unit>()

            val source1 =
                object : AgentsDataSource by InMemoryAgentsDataSource(emptyList()) {
                    override suspend fun fetchCatalog(
                        query: String,
                        category: String?,
                        limit: Int,
                        offset: Int,
                    ): AgentCatalogPage {
                        if (offset > 0) page1Gate.await()
                        val rows = if (useRefreshed) refreshed else initial
                        return AgentCatalogPage(
                            rows.drop(offset).take(limit),
                            total = rows.size,
                            limit = limit,
                            offset = offset,
                        )
                    }
                }
            val vm = AgentsViewModel(initialAgents = AgentsRepository(source1))

            vm.showReadyMade(true)
            advanceUntilIdle()
            assertEquals(
                25,
                vm.uiState.value.readyMade.items
                    ?.size,
            )

            // Start loading page 2, then trigger a refresh while page 2 is still in flight.
            vm.loadMoreReadyMade()
            useRefreshed = true
            vm.refresh()
            page1Gate.complete(Unit)
            advanceUntilIdle()

            val afterRefresh = vm.uiState.value.readyMade
            assertEquals(10, afterRefresh.items?.size)
            assertTrue(afterRefresh.items.orEmpty().all { it.slug.startsWith("fresh-") })
            assertNull(afterRefresh.nextOffset)
            assertNull(afterRefresh.moreError)

            // Rebinding to a new repository also discards any in-flight request from the old repository.
            val newGate = CompletableDeferred<Unit>()
            val slowSource =
                object : AgentsDataSource by InMemoryAgentsDataSource(emptyList()) {
                    override suspend fun fetchCatalog(
                        query: String,
                        category: String?,
                        limit: Int,
                        offset: Int,
                    ): AgentCatalogPage {
                        newGate.await()
                        return AgentCatalogPage(
                            catalogItems(5, prefix = "stale"),
                            total = 5,
                            limit = limit,
                            offset = offset,
                        )
                    }
                }
            val replacementSource =
                object : AgentsDataSource by InMemoryAgentsDataSource(emptyList()) {
                    override suspend fun fetchCatalog(
                        query: String,
                        category: String?,
                        limit: Int,
                        offset: Int,
                    ): AgentCatalogPage =
                        AgentCatalogPage(
                            catalogItems(3, prefix = "new-account"),
                            total = 3,
                            limit = limit,
                            offset = offset,
                        )
                }
            vm.bindAgents(AgentsRepository(slowSource))
            vm.bindAgents(AgentsRepository(replacementSource))
            newGate.complete(Unit)
            advanceUntilIdle()

            val afterBind = vm.uiState.value.readyMade
            assertEquals(3, afterBind.items?.size)
            assertTrue(afterBind.items.orEmpty().all { it.slug.startsWith("new-account-") })
        }
}
