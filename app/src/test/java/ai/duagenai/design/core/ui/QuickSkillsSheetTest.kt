package ai.duagenai.design.core.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.InMemorySkillsDataSource
import ai.duagenai.design.core.data.SKILLS_CATALOG_PAGE_SIZE
import ai.duagenai.design.core.data.SkillsDataSource
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.CatalogPage
import ai.duagenai.design.core.model.CatalogSkill
import ai.duagenai.design.core.model.CatalogSkillDetail
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.feature.chat.ui.QuickSkillsRoute
import ai.duagenai.design.feature.chat.ui.QuickSkillsViewModel
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/**
 * The composer's Quick Skills sheet against an in-memory catalog. The full Skill library screen was
 * deleted (owner, 19 Dec 2026, Dua-Duet audit group B), so the sheet has no Browse all link.
 */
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

    private fun viewModelOf(source: SkillsDataSource) = QuickSkillsViewModel().apply { bind(SkillsRepository(source)) }

    /** An in-memory catalog of two entries; installs land in the inner own-skills list. */
    private class FakeCatalogSource(
        private val inner: InMemorySkillsDataSource = InMemorySkillsDataSource(seed = emptyList()),
    ) : SkillsDataSource by inner {
        val catalog =
            listOf(
                CatalogSkill("pdf-summarizer", "PDF Summarizer", "Summarize long PDFs", "document", "1.2.0"),
                CatalogSkill("brainstorming", "Brainstorming", "Generate ideas before building", "creative", "0.1.0"),
            )

        override suspend fun fetchCatalog(
            query: String,
            category: String?,
            limit: Int,
            offset: Int,
        ): CatalogPage {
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
        val vm = viewModelOf(FakeCatalogSource())
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickSkillsRoute(viewModel = vm, onDismiss = {})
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

        override suspend fun fetchCatalog(
            query: String,
            category: String?,
            limit: Int,
            offset: Int,
        ): CatalogPage {
            if (failing && offset > 0) throw ApiError(status = 503, retryable = true, userMessage = "Page failed.")
            return CatalogPage(catalog.drop(offset).take(limit), total = catalog.size, limit = limit, offset = offset)
        }

        override suspend fun installSkill(slug: String): SkillItem {
            if (failing) throw ApiError(status = 503, retryable = true, userMessage = "Add failed.")
            return inner.add(SkillItem(id = slug, title = slug, summary = slug))
        }
    }

    private fun waitForText(text: String) =
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }

    @Test
    fun `a failed Add shows why, and the next Add clears it`() {
        val source = FlakyCatalogSource()
        val vm = viewModelOf(source)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickSkillsRoute(viewModel = vm, onDismiss = {})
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
    fun `a failed next page keeps the rows and Retry loads the rest`() {
        val source = FlakyCatalogSource()
        val vm = viewModelOf(source)
        vm.open()
        compose.waitUntil(timeoutMillis = 5_000) {
            vm.uiState.value.items
                .isNotEmpty()
        }
        vm.loadMore()
        compose.waitUntil(timeoutMillis = 5_000) { !vm.uiState.value.loadingMore }
        assertEquals(UiText.DynamicString("Page failed."), vm.uiState.value.moreError)
        assertEquals(SKILLS_CATALOG_PAGE_SIZE, vm.uiState.value.items.size)

        source.failing = false
        vm.loadMore()
        compose.waitUntil(timeoutMillis = 5_000) { !vm.uiState.value.loadingMore }
        assertNull(vm.uiState.value.moreError)
        assertEquals(30, vm.uiState.value.items.size)
    }

    /** The work belongs to the view model: closing the sheet does not cut an Add off. */
    @Test
    fun `an Add goes on after the sheet is closed`() {
        val gate = CompletableDeferred<Unit>()
        val source = FakeCatalogSource()
        val slow =
            object : SkillsDataSource by source {
                override suspend fun installSkill(slug: String): SkillItem {
                    gate.await()
                    return source.installSkill(slug)
                }
            }
        val vm = viewModelOf(slow)
        vm.open()
        compose.waitUntil(timeoutMillis = 5_000) { vm.uiState.value.installed != null }
        vm.toggle("brainstorming")
        assertEquals(setOf("brainstorming"), vm.uiState.value.busySlugs)

        vm.close()
        gate.complete(Unit)
        compose.waitUntil(timeoutMillis = 5_000) {
            vm.uiState.value.busySlugs
                .isEmpty()
        }
        assertTrue(vm.uiState.value.isAdded("brainstorming"))
    }

    /** A request on the network cannot be called back: it may fail after a newer one has answered. */
    @Test
    fun `a dropped request that fails late does not touch the newer list`() {
        val source = FlakyCatalogSource().apply { failing = false }
        var held: CompletableDeferred<Unit>? = null
        val slow =
            object : SkillsDataSource by source {
                override suspend fun fetchCatalog(
                    query: String,
                    category: String?,
                    limit: Int,
                    offset: Int,
                ): CatalogPage {
                    held?.let { withContext(NonCancellable) { it.await() } }
                    return source.fetchCatalog(query, category, limit, offset)
                }
            }
        val vm = viewModelOf(slow)
        val lateError = ApiError(status = 503, retryable = true, userMessage = "Too late.")

        // The first page is dropped for a newer first page.
        val firstPage = CompletableDeferred<Unit>().also { held = it }
        vm.open()
        compose.waitForIdle()
        held = null
        vm.reload()
        compose.waitUntil(timeoutMillis = 5_000) { vm.uiState.value.items.size == SKILLS_CATALOG_PAGE_SIZE }
        firstPage.completeExceptionally(lateError)
        ShadowLooper.idleMainLooper()
        assertNull(vm.uiState.value.error)
        assertEquals(SKILLS_CATALOG_PAGE_SIZE, vm.uiState.value.items.size)

        // The second page is dropped for a newer first page.
        val secondPage = CompletableDeferred<Unit>().also { held = it }
        vm.loadMore()
        compose.waitForIdle()
        held = null
        vm.reload()
        compose.waitUntil(timeoutMillis = 5_000) { !vm.uiState.value.loading }
        secondPage.completeExceptionally(lateError)
        ShadowLooper.idleMainLooper()
        assertNull(vm.uiState.value.moreError)
        assertEquals(SKILLS_CATALOG_PAGE_SIZE, vm.uiState.value.items.size)
    }

    /**
     * A turned phone draws the sheet again: that is the same opening. A new opening starts empty.
     * Typing in the sheet is not done here: a text field in a sheet's window never goes idle under Robolectric.
     */
    @Test
    fun `the search stays while the sheet is open and is gone the next time`() {
        val vm = viewModelOf(FakeCatalogSource())
        vm.open()
        compose.waitUntil(timeoutMillis = 5_000) { vm.uiState.value.total == 2 }
        vm.onQueryChange("brain")
        ShadowLooper.idleMainLooper(SKILL_SEARCH_DEBOUNCE_MS, TimeUnit.MILLISECONDS)
        assertEquals(1, vm.uiState.value.total)

        vm.open()
        assertEquals("brain", vm.uiState.value.query)
        assertEquals(1, vm.uiState.value.total)

        vm.close()
        vm.open()
        compose.waitUntil(timeoutMillis = 5_000) { vm.uiState.value.total == 2 }
        assertEquals("", vm.uiState.value.query)
    }

    @Test
    fun `next page appends without duplicates and respects hasMore`() {
        val source =
            object : SkillsDataSource by InMemorySkillsDataSource() {
                override suspend fun fetchCatalog(
                    query: String,
                    category: String?,
                    limit: Int,
                    offset: Int,
                ): CatalogPage =
                    if (offset == 0) {
                        CatalogPage(
                            skills =
                                listOf(
                                    CatalogSkill("alpha", "Alpha", "First", "development", "1.0.0"),
                                    CatalogSkill("beta", "Beta", "Second", "development", "1.0.0"),
                                ),
                            total = 3,
                            limit = limit,
                            offset = 0,
                            hasMore = true,
                            nextOffset = 2,
                        )
                    } else {
                        CatalogPage(
                            skills =
                                listOf(
                                    CatalogSkill("beta", "Beta", "Duplicate", "development", "1.0.0"),
                                    CatalogSkill("gamma", "Gamma", "Third", "development", "1.0.0"),
                                ),
                            total = 3,
                            limit = limit,
                            offset = 2,
                            hasMore = false,
                            nextOffset = null,
                        )
                    }
            }
        val vm = viewModelOf(source)
        vm.open()
        compose.waitUntil(timeoutMillis = 5_000) { vm.uiState.value.items.size == 2 }
        assertTrue(vm.uiState.value.hasMore)

        vm.loadMore()
        compose.waitUntil(timeoutMillis = 5_000) { !vm.uiState.value.loadingMore && !vm.uiState.value.hasMore }
        assertEquals(
            listOf("alpha", "beta", "gamma"),
            vm.uiState.value.items
                .map { it.slug },
        )
        assertFalse(vm.uiState.value.hasMore)
    }

    @Test
    fun `lazy detail fetch runs only when a skill is selected`() {
        val detailCalls = mutableListOf<String>()
        val base = FakeCatalogSource()
        val source =
            object : SkillsDataSource by base {
                override suspend fun fetchCatalogDetail(slug: String): CatalogSkillDetail {
                    detailCalls += slug
                    val skill =
                        base.catalog.first { it.slug == slug }.copy(
                            allowedTools = listOf("search_skills", "load_skill"),
                            isOfficial = true,
                        )
                    return CatalogSkillDetail(
                        skill = skill,
                        bodyMarkdown = "Detailed markdown instructions.",
                        version = skill.version,
                    )
                }
            }
        val vm = viewModelOf(source)
        vm.open()
        compose.waitUntil(timeoutMillis = 5_000) { vm.uiState.value.items.size == 2 }
        assertTrue(detailCalls.isEmpty())

        vm.selectSkill("pdf-summarizer")
        compose.waitUntil(timeoutMillis = 5_000) { vm.uiState.value.selectedSkillDetail != null }
        assertEquals(listOf("pdf-summarizer"), detailCalls)
        assertEquals(
            "Detailed markdown instructions.",
            vm.uiState.value.selectedSkillDetail
                ?.bodyMarkdown,
        )

        vm.dismissDetail()
        assertNull(vm.uiState.value.selectedSkillSlug)
        assertNull(vm.uiState.value.selectedSkillDetail)
    }
}
