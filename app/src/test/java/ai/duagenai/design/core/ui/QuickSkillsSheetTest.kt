package ai.duagenai.design.core.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.InMemorySkillsDataSource
import ai.duagenai.design.core.data.SkillsDataSource
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.CatalogPage
import ai.duagenai.design.core.model.CatalogSkill
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.network.ApiError
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The composer's Quick Skills sheet against an in-memory catalog. The full Skill library screen was
 * deleted (owner, 19 Dec 2026, Dua-Duet audit group B), so the sheet has no Browse all link.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class QuickSkillsSheetTest {

    // The sheet may sit behind a hidden-for-now flag; show every hidden part here.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** An in-memory catalog of two entries; installs land in the inner own-skills list. */
    private class FakeCatalogSource(
        private val inner: InMemorySkillsDataSource = InMemorySkillsDataSource(seed = emptyList()),
    ) : SkillsDataSource by inner {
        val catalog = listOf(
            CatalogSkill("pdf-summarizer", "PDF Summarizer", "Summarize long PDFs", "document", "1.2.0"),
            CatalogSkill("brainstorming", "Brainstorming", "Generate ideas before building", "creative", "0.1.0"),
        )

        override suspend fun fetchCatalog(query: String, category: String?, limit: Int, offset: Int): CatalogPage {
            val rows = catalog.filter { query.isBlank() || it.slug.contains(query) }
            return CatalogPage(rows.drop(offset).take(limit), total = rows.size, limit = limit, offset = offset)
        }

        override suspend fun installSkill(slug: String): SkillItem {
            val entry = catalog.first { it.slug == slug }
            return inner.add(SkillItem(id = slug, title = entry.title, summary = entry.description))
        }
    }

    @Test
    fun `quick skills sheet lists rows, counts and adds a skill, with no library link`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickSkillsSheet(repository = SkillsRepository(FakeCatalogSource()), onDismiss = {})
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("quick_skill_row_pdf-summarizer")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Skills").assertExists()
        compose.onNodeWithText("0 selected · 2 total").assertExists()
        compose.onNodeWithText("Summarize long PDFs").assertExists()

        compose.onNodeWithContentDescription("Add brainstorming").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("1 selected · 2 total")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("quick_skills_browse_all").assertDoesNotExist()
    }

    /** Thirty entries, so there is a second page. [failing] makes Add and the second page fail. */
    private class FlakyCatalogSource(
        private val inner: InMemorySkillsDataSource = InMemorySkillsDataSource(seed = emptyList()),
    ) : SkillsDataSource by inner {
        var failing = true
        private val catalog = List(30) { CatalogSkill("skill-$it", "Skill $it", "About $it", "document", "1.0.0") }

        override suspend fun fetchCatalog(query: String, category: String?, limit: Int, offset: Int): CatalogPage {
            if (failing && offset > 0) throw ApiError(status = 503, retryable = true, userMessage = "Page failed.")
            return CatalogPage(catalog.drop(offset).take(limit), total = catalog.size, limit = limit, offset = offset)
        }

        override suspend fun installSkill(slug: String): SkillItem {
            if (failing) throw ApiError(status = 503, retryable = true, userMessage = "Add failed.")
            return inner.add(SkillItem(id = slug, title = slug, summary = slug))
        }
    }

    private fun waitForText(text: String) = compose.waitUntil(timeoutMillis = 5_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `a failed Add shows why, and the next Add clears it`() {
        val source = FlakyCatalogSource()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickSkillsSheet(repository = SkillsRepository(source), onDismiss = {})
            }
        }
        waitForText("skill-0")

        compose.onNodeWithContentDescription("Add skill-0").performClick()
        waitForText("Add failed.")
        compose.onNodeWithText("0 selected · 30 total").assertExists()

        source.failing = false
        compose.onNodeWithContentDescription("Add skill-0").performClick()
        waitForText("1 selected · 30 total")
        compose.onNodeWithTag("quick_skills_toggle_error").assertDoesNotExist()
    }

    @Test
    fun `a failed next page keeps the rows and Retry loads the rest`() = runTest {
        val source = FlakyCatalogSource()
        val state = SkillCatalogState(SkillsRepository(source), this, loadFailedText = "Load failed.")
        state.reload()
        advanceUntilIdle()
        state.loadMore()
        advanceUntilIdle()
        assertEquals("Page failed.", state.moreError)
        assertEquals(25, state.items.size)

        source.failing = false
        state.loadMore()
        advanceUntilIdle()
        assertNull(state.moreError)
        assertEquals(30, state.items.size)
    }
}
