package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.AgentsDataSource
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.InMemoryAgentsDataSource
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.model.AgentCatalogItem
import ai.duagenai.design.core.model.AgentCatalogPage
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.agents.ui.nextRunSummary
import ai.duagenai.design.feature.artifacts.ui.ArtifactFilter
import ai.duagenai.design.feature.artifacts.ui.ArtifactsUiEvent
import ai.duagenai.design.feature.memory.ui.MemoryCategory
import ai.duagenai.design.feature.memory.ui.MemoryUiEvent
import ai.duagenai.design.feature.memory.ui.MemoryViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UiTextAndLocalizationTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `UiText StringResource structural equality holds with format args`() {
        val a = UiText.StringResource(R.string.automations_next_run_daily, 8, 5)
        val b = UiText.StringResource(R.string.automations_next_run_daily, listOf(8, 5))
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertEquals(UiText.DynamicString("Server error"), UiText.DynamicString("Server error"))
    }

    @Test
    fun `nextRunSummary returns UiText StringResource without Android Context`() {
        assertEquals(UiText.StringResource(R.string.automations_next_run_hourly), nextRunSummary("0 * * * *"))
        assertEquals(
            UiText.StringResource(R.string.automations_next_run_interval, "15"),
            nextRunSummary("*/15 * * * *"),
        )
        assertEquals(UiText.StringResource(R.string.automations_next_run_daily, 9, 30), nextRunSummary("30 9 * * *"))
        assertEquals(null, nextRunSummary("invalid"))
    }

    @Test
    fun `AgentsViewModel preserves non-blank ApiError userMessage and uses StringResource fallback otherwise`() =
        runTest(dispatcher) {
            var nextError: Exception = ApiError(status = 500, retryable = true, userMessage = "Backend down")
            val source =
                object : AgentsDataSource by InMemoryAgentsDataSource(emptyList()) {
                    override suspend fun fetchCatalog(
                        query: String,
                        category: String?,
                        limit: Int,
                        offset: Int,
                    ): AgentCatalogPage = throw nextError

                    override suspend fun fetchCatalogAgent(slug: String): AgentCatalogItem = throw nextError
                }
            val repo = AgentsRepository(source)
            val vm = AgentsViewModel(initialAgents = repo)

            vm.loadReadyMade()
            advanceUntilIdle()
            assertEquals(UiText.DynamicString("Backend down"), vm.uiState.value.readyMade.error)

            nextError = ApiError(status = 500, retryable = true, userMessage = "   ")
            vm.loadReadyMade()
            advanceUntilIdle()
            assertEquals(
                UiText.StringResource(R.string.agents_ready_made_load_failed),
                vm.uiState.value.readyMade.error,
            )

            nextError = IllegalStateException("boom")
            vm.openReadyMadeDetail(AgentCatalogItem("slug", "Agent", "Desc"))
            advanceUntilIdle()
            assertEquals(
                UiText.StringResource(R.string.agents_ready_made_detail_load_failed),
                vm.uiState.value.readyMade.detail
                    ?.error,
            )
        }

    @Test
    fun `MemoryViewModel createPage sets createdAtMs and blank timestamp instead of hardcoded Just now`() =
        runTest(dispatcher) {
            val repo = MemoryRepository(seed = emptyList(), loadDelayMs = 0)
            val vm = MemoryViewModel(initialRepository = repo)
            vm.retry()
            advanceUntilIdle()

            vm.createPage(title = "New note", topic = "Work", body = "Details", failureMessage = "Failed")
            advanceUntilIdle()

            val created =
                vm.uiState.value.memories
                    .first()
            assertEquals("", created.timestamp)
            assertTrue(created.createdAtMs > 0L)
        }

    @Test
    fun `MemoryCategory and ArtifactFilter keep wire keys for matching and expose labelRes`() {
        val projectMemory = MemoryItem(id = "m1", title = "T", summary = "S", timestamp = "", category = "Project")
        assertTrue(MemoryCategory.Project.matches(projectMemory))
        assertFalse(MemoryCategory.Finance.matches(projectMemory))
        assertEquals(R.string.memory_category_project, MemoryCategory.Project.labelRes)

        val codeArtifact =
            ArtifactItem(id = "a1", title = "Code", type = "Code", timestamp = "", sizeBytes = 1, kind = "code")
        assertTrue(ArtifactFilter.Code.matches(codeArtifact))
        assertFalse(ArtifactFilter.Image.matches(codeArtifact))
        assertEquals(R.string.artifacts_filter_code, ArtifactFilter.Code.labelRes)
    }

    @Test
    fun `Deleted UI events default undoLabel to action_undo resource`() {
        assertEquals(UiText.StringResource(R.string.action_undo), MemoryUiEvent.Deleted("Gone").undoLabel)
        assertEquals(UiText.StringResource(R.string.action_undo), ArtifactsUiEvent.Deleted("Gone").undoLabel)
    }
}
