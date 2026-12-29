package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.InMemorySkillsDataSource
import ai.duagenai.design.core.data.SKILLS_CATALOG_PAGE_SIZE
import ai.duagenai.design.core.data.SkillsDataSource
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.CatalogPage
import ai.duagenai.design.core.model.CatalogSkill
import ai.duagenai.design.core.model.CatalogSkillDetail
import ai.duagenai.design.core.model.GeneratedSkillDraft
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.SKILL_SEARCH_DEBOUNCE_MS
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SkillLibraryScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private class FakeSkillLibrarySource(
        private val inner: InMemorySkillsDataSource = InMemorySkillsDataSource(seed = emptyList()),
        var failInstall: Boolean = false,
        var importStatus: Int = 404,
        var failGenerate: Boolean = false,
    ) : SkillsDataSource by inner {
        val catalog =
            mutableListOf(
                CatalogSkill(
                    slug = "skill-creator",
                    title = "Skill Creator",
                    description = "Guided authoring for new skills",
                    category = "development",
                    version = "1.0.0",
                    installed = false,
                    allowedTools = listOf("search_skills", "load_skill"),
                ),
                CatalogSkill(
                    slug = "pdf-summarizer",
                    title = "PDF Summarizer",
                    description = "Summarize long PDFs cleanly",
                    category = "productivity",
                    version = "1.2.0",
                    installed = true,
                ),
            )
        val queries = mutableListOf<String>()
        val categories = mutableListOf<String?>()
        val installedFlags = mutableListOf<Boolean>()
        val detailSlugs = mutableListOf<String>()
        val generatedDescriptions = mutableListOf<String>()
        val importedUrls = mutableListOf<String>()

        override suspend fun fetchCatalog(
            query: String,
            category: String?,
            limit: Int,
            offset: Int,
        ): CatalogPage = fetchCatalog(query, category, limit, offset, installed = false)

        override suspend fun fetchCatalog(
            query: String,
            category: String?,
            limit: Int,
            offset: Int,
            installed: Boolean,
        ): CatalogPage {
            queries += query
            categories += category
            installedFlags += installed
            val filtered =
                catalog.filter { item ->
                    val matchesQuery =
                        query.isBlank() ||
                            item.slug.contains(query, ignoreCase = true) ||
                            item.description.contains(query, ignoreCase = true)
                    val matchesCategory =
                        category.isNullOrBlank() ||
                            category == "all" ||
                            item.category.equals(category, ignoreCase = true)
                    val matchesInstalled = !installed || item.installed
                    matchesQuery && matchesCategory && matchesInstalled
                }
            val slice = filtered.drop(offset).take(limit)
            val next = if (offset + slice.size < filtered.size) offset + slice.size else null
            return CatalogPage(
                skills = slice,
                total = filtered.size,
                limit = limit,
                offset = offset,
                hasMore = next != null,
                nextOffset = next,
            )
        }

        override suspend fun fetchCatalogDetail(slug: String): CatalogSkillDetail {
            detailSlugs += slug
            val item = catalog.first { it.slug == slug }
            return CatalogSkillDetail(
                skill = item,
                bodyMarkdown = "# ${item.title}\nDetailed instructions for ${item.slug}.",
                version = item.version,
            )
        }

        override suspend fun installSkill(slug: String): SkillItem {
            if (failInstall) {
                throw ApiError(status = 500, retryable = true, userMessage = "Install failed")
            }
            val item = catalog.first { it.slug == slug }
            return inner.add(SkillItem(id = slug, title = item.title, summary = item.description))
        }

        override suspend fun generateSkill(
            description: String,
            title: String,
        ): GeneratedSkillDraft {
            generatedDescriptions += description
            if (failGenerate) {
                throw ApiError(status = 503, retryable = true, userMessage = "Generate unavailable")
            }
            return GeneratedSkillDraft(
                title = "Weekly Roster Builder",
                summary = "Builds weekly team shift schedules",
                body = "# Weekly Roster Builder\nCollect availability and constraints.",
            )
        }

        override suspend fun importSkillFromGitHub(url: String): SkillItem? {
            importedUrls += url
            if (importStatus == 404 || importStatus == 501) {
                throw ApiError(status = importStatus, retryable = false, userMessage = "Not implemented")
            }
            return inner.add(SkillItem(id = "imported-skill", title = "Imported Skill"))
        }
    }

    private fun launchLibrary(
        source: FakeSkillLibrarySource,
        onHandoffToChat: (String) -> Unit = {},
    ): SkillLibraryViewModel {
        val vm = SkillLibraryViewModel()
        val repo = SkillsRepository(source)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SkillLibraryRoute(
                    skillsRepository = repo,
                    onBack = {},
                    onHandoffToChat = onHandoffToChat,
                    viewModel = vm,
                )
            }
        }
        compose.waitForIdle()
        return vm
    }

    @Test
    fun `switches between Browse, Upload, and Create tabs`() {
        launchLibrary(FakeSkillLibrarySource())
        compose.onNodeWithTag("skill_library_tab_browse").assertIsSelected()
        compose.onNodeWithText("skill-creator").assertIsDisplayed()

        compose.onNodeWithTag("skill_library_tab_upload").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("skill_library_tab_upload").assertIsSelected()
        compose.onNodeWithText("Tap to upload skill package").assertIsDisplayed()

        compose.onNodeWithTag("skill_library_tab_create").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("skill_library_tab_create").assertIsSelected()
        compose.onNodeWithText("OR START FROM A TEMPLATE").assertIsDisplayed()
    }

    @Test
    fun `category chips, Installed filter, and debounced search query catalog`() {
        val source = FakeSkillLibrarySource()
        launchLibrary(source)

        compose.onNodeWithText("Development").performClick()
        compose.waitForIdle()
        assertEquals("development", source.categories.last())

        compose.onNodeWithText("Installed").performClick()
        compose.waitForIdle()
        assertTrue(source.installedFlags.last())

        compose.onNodeWithTag("skill_library_search").performTextInput("creator")
        compose.waitForIdle()
        ShadowLooper.idleMainLooper(SKILL_SEARCH_DEBOUNCE_MS + 50L, TimeUnit.MILLISECONDS)
        compose.waitUntil(timeoutMillis = 5_000) { source.queries.lastOrNull() == "creator" }
        assertEquals("creator", source.queries.last())
    }

    @Test
    fun `pagination appends next page without duplicates`() {
        val source = FakeSkillLibrarySource()
        source.catalog.clear()
        for (i in 1..25) {
            source.catalog +=
                CatalogSkill(
                    slug = "skill-$i",
                    title = "Skill $i",
                    description = "Description $i",
                    category = "productivity",
                    version = "1.0.0",
                )
        }
        val vm = launchLibrary(source)
        assertEquals(SKILLS_CATALOG_PAGE_SIZE, vm.uiState.value.browse.items.size)
        assertTrue(vm.uiState.value.browse.hasMore)

        vm.loadMore()
        compose.waitForIdle()
        val slugs =
            vm.uiState.value.browse.items
                .map { it.slug }
        assertEquals(25, slugs.size)
        assertEquals(slugs.distinct().size, slugs.size)
        assertFalse(vm.uiState.value.browse.hasMore)
    }

    @Test
    fun `add pill toggles optimistically and rolls back on failure`() {
        val source = FakeSkillLibrarySource(failInstall = true)
        val vm = launchLibrary(source)
        assertFalse(
            vm.uiState.value.browse
                .isAdded("skill-creator"),
        )

        compose.onNodeWithContentDescription("Add skill-creator").performClick()
        compose.waitForIdle()
        assertFalse(
            vm.uiState.value.browse
                .isAdded("skill-creator"),
        )
        compose.onNodeWithText("Install failed").assertIsDisplayed()
    }

    @Test
    fun `tapping a card lazily fetches detail sheet`() {
        val source = FakeSkillLibrarySource()
        val vm = launchLibrary(source)
        assertTrue(source.detailSlugs.isEmpty())

        compose.onNodeWithContentDescription("View details for skill-creator").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { vm.uiState.value.browse.selectedSkillDetail != null }
        assertEquals(listOf("skill-creator"), source.detailSlugs)
        assertTrue(
            vm.uiState.value.browse.selectedSkillDetail
                ?.bodyMarkdown
                .orEmpty()
                .contains("Detailed instructions for skill-creator"),
        )
        assertEquals("skill-creator", vm.uiState.value.browse.selectedSkillSlug)
        vm.dismissDetail()
        assertEquals(null, vm.uiState.value.browse.selectedSkillSlug)
    }

    @Test
    fun `upload tab shows friendly message on 404 or 501 import`() {
        val source = FakeSkillLibrarySource(importStatus = 404)
        launchLibrary(source)

        compose.onNodeWithTag("skill_library_tab_upload").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("skill_library_github_input").performTextInput("https://github.com/owner/repo")
        compose.onNodeWithTag("skill_library_import_button").performClick()
        compose.waitForIdle()

        assertEquals(listOf("https://github.com/owner/repo"), source.importedUrls)
        compose.onNodeWithText("Skill import is not available on this server yet.").assertIsDisplayed()
    }

    @Test
    fun `create template prefills description and send triggers generate`() {
        val source = FakeSkillLibrarySource()
        launchLibrary(source)

        compose.onNodeWithTag("skill_library_tab_create").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("skill_library_template_roster").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("skill_library_create_send").performClick()
        compose.waitForIdle()
        assertEquals(1, source.generatedDescriptions.size)
        assertTrue(source.generatedDescriptions.first().contains("Weekly Roster Builder"))
        compose.onNodeWithTag("skill_library_generated_draft").assertIsDisplayed()
    }

    @Test
    fun `create falls back to Dua chat when generate fails`() {
        val source = FakeSkillLibrarySource(failGenerate = true)
        val handoffs = mutableListOf<String>()
        launchLibrary(source, onHandoffToChat = { handoffs += it })

        compose.onNodeWithTag("skill_library_tab_create").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("skill_library_template_email").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("skill_library_create_send").performClick()
        compose.waitForIdle()

        assertEquals(1, handoffs.size)
        assertTrue(handoffs.first().startsWith("Mujhe ek nayi skill banani hai, skill-creator use karo:"))
    }

    @Test
    fun `skill library strings contain zero legacy Teamily or friend agent copy`() {
        val resources = compose.activity.resources
        val stringIds =
            listOf(
                R.string.skill_library_title,
                R.string.skill_library_subtitle,
                R.string.skill_library_tab_browse,
                R.string.skill_library_tab_upload,
                R.string.skill_library_tab_create,
                R.string.skill_library_upload_title,
                R.string.skill_library_upload_subtitle,
                R.string.skill_library_or_github,
                R.string.skill_library_import_not_available,
                R.string.skill_library_create_placeholder,
                R.string.skill_library_or_template,
                R.string.skill_library_template_roster_title,
                R.string.skill_library_template_email_title,
                R.string.skill_library_template_code_title,
                R.string.skill_library_template_content_title,
                R.string.skill_library_template_study_title,
            )
        for (id in stringIds) {
            val value = resources.getString(id)
            assertFalse("Legacy copy in $value", value.contains("Teamily", ignoreCase = true))
            assertFalse("Legacy copy in $value", value.contains("friend's agent", ignoreCase = true))
        }
    }
}
