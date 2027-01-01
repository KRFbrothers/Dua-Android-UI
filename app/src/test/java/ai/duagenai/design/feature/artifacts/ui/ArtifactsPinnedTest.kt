package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.core.data.ArtifactsDataSource
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.InMemoryArtifactsDataSource
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactListQuery
import ai.duagenai.design.core.network.CursorPage
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.data.ArtifactsUiState as ArtifactsLoadState

/** The Pinned row over the canvases of Space. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ArtifactsPinnedTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun canvas(
        id: String,
        saved: Boolean = false,
    ) = ArtifactItem(id = id, title = "Canvas $id", type = "Document", timestamp = "", sizeBytes = 1, saved = saved)

    private fun ids(repository: ArtifactsRepository) =
        (repository.state.value as ArtifactsLoadState.Loaded).artifacts.map { it.id }

    /** A server with more canvases than one page: [pinned] is not on page 1. */
    private class PagedSource(
        private val pageOne: List<ArtifactItem>,
        private val pinned: List<ArtifactItem>,
        private val pinnedFails: Boolean = false,
    ) : ArtifactsDataSource by InMemoryArtifactsDataSource(loadDelayMs = 0) {
        var pinnedCalls = 0

        override val supportsServerQuery: Boolean = true

        override suspend fun getArtifacts(
            q: String?,
            type: String?,
            source: String?,
            bookmarked: Boolean?,
            cursor: String?,
            limit: Int,
        ): CursorPage<ArtifactItem> {
            if (bookmarked != true) return CursorPage(pageOne, nextCursor = "c2", hasMore = true)
            pinnedCalls++
            check(!pinnedFails) { "offline" }
            return CursorPage(pinned)
        }
    }

    @Test
    fun onlyThePlainListIsSplit() {
        val list = listOf(canvas("a"), canvas("b", saved = true), canvas("c"))
        val (pinned, rest) = splitPinned(list, bookmarkedIds = setOf("c"), plainList = true)
        assertEquals(listOf("b", "c"), pinned.map { it.id })
        assertEquals(listOf("a"), rest.map { it.id })
        assertEquals(emptyList<ArtifactItem>() to list, splitPinned(list, setOf("c"), plainList = false))
    }

    @Test
    fun aPinnedCanvasOfALaterPageIsAddedOnce() =
        runBlocking {
            val source =
                PagedSource(listOf(canvas("a"), canvas("b", saved = true)), listOf("b", "z").map { canvas(it, true) })
            val repository = ArtifactsRepository(dataSource = source)
            repository.load()
            repository.loadPinned()
            repository.loadPinned()
            assertEquals(listOf("a", "b", "z"), ids(repository))
            assertEquals(1, source.pinnedCalls)
        }

    @Test
    fun aFailedPinnedLoadKeepsTheList() =
        runBlocking {
            val repository =
                ArtifactsRepository(dataSource = PagedSource(listOf(canvas("a")), emptyList(), pinnedFails = true))
            repository.load()
            repository.loadPinned()
            assertEquals(listOf("a"), ids(repository))
        }

    @Test
    fun aFilteredListDoesNotAskForThePinned() =
        runBlocking {
            val source = PagedSource(listOf(canvas("a")), listOf(canvas("z", saved = true)))
            val repository = ArtifactsRepository(dataSource = source)
            repository.setListQuery(ArtifactListQuery(type = "document"))
            repository.load()
            repository.loadPinned()
            assertEquals(listOf("a"), ids(repository))
            assertEquals(0, source.pinnedCalls)
        }

    @Test
    fun pinningMovesACanvasToTheTopAndUnpinningPutsItBack() {
        val repository = ArtifactsRepository(seed = listOf(canvas("a"), canvas("b"), canvas("c")), loadDelayMs = 0)
        compose.setContent { DuaGenAITheme(darkTheme = false) { ArtifactsScreen(repository = repository) } }
        waitFor { compose.onAllNodes(hasContentDescription("Pin Canvas b")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("artifacts_pinned").assertDoesNotExist()

        compose.onNodeWithContentDescription("Pin Canvas b").performClick()
        waitFor { compose.onAllNodes(hasTestTag("artifact_pinned_tile")).fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText("Pinned").assertIsDisplayed()
        compose.onNodeWithText("All canvases").assertIsDisplayed()
        compose.onNodeWithContentDescription("Pin Canvas b").assertDoesNotExist()

        compose.onNodeWithContentDescription("Unpin Canvas b").performClick()
        waitFor { compose.onAllNodes(hasTestTag("artifact_pinned_tile")).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("All canvases").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pin Canvas b").assertIsDisplayed()
    }

    private fun waitFor(condition: () -> Boolean) = compose.waitUntil(timeoutMillis = 5_000) { condition() }
}
