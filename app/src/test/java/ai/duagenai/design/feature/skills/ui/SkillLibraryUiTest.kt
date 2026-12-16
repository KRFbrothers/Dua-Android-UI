package ai.duagenai.design.feature.skills.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.model.CatalogPage
import ai.duagenai.design.core.model.CatalogSkill
import ai.duagenai.design.core.data.InMemorySkillsDataSource
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.data.SkillsDataSource
import ai.duagenai.design.core.data.SkillsRepository
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.ui.QuickSkillsSheet

/**
 * The Skill Library UI: Quick Skills sheet, the four tabs, the read-only agent's
 * view-only guard and the Details preview, against an in-memory catalog.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SkillLibraryUiTest {

    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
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
        val requests = mutableListOf<Pair<String, Int>>()

        override suspend fun fetchCatalog(query: String, category: String?, limit: Int, offset: Int): CatalogPage {
            requests += query to offset
            val rows = catalog.filter { query.isBlank() || it.slug.contains(query) }
            return CatalogPage(rows.drop(offset).take(limit), total = rows.size, limit = limit, offset = offset)
        }

        override suspend fun fetchCatalogSkill(slug: String): CatalogSkill =
            catalog.first { it.slug == slug }.copy(bodyMd = "# ${slug}\nRead the file and **summarize** it.")

        override suspend fun installSkill(slug: String): SkillItem {
            val entry = catalog.first { it.slug == slug }
            return inner.add(SkillItem(id = slug, title = entry.title, summary = entry.description))
        }
    }

    private fun repository() = SkillsRepository(FakeCatalogSource())

    private fun waitForTag(tag: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `read-only agent shows the view-only banner and disables every write`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SkillLibraryScreen(repository = repository(), onBack = {}, isReadOnly = true)
            }
        }
        compose.onNodeWithTag("skill_library_read_only_banner").assertIsDisplayed()
        compose.onNodeWithText("This agent is view-only. Its skills can't be changed here.").assertExists()

        waitForTag("skill_card_pdf-summarizer")
        compose.onNodeWithContentDescription("Add pdf-summarizer").assertIsNotEnabled()
        // Details stays readable.
        compose.onNodeWithContentDescription("Details for pdf-summarizer").assertIsEnabled()

        compose.onNodeWithTag("skill_tab_upload").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("skill_upload_pick").assertIsNotEnabled()

        compose.onNodeWithTag("skill_tab_create").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("skill_generate").assertIsNotEnabled()
    }

    @Test
    fun `own library has no banner and Add installs the skill`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SkillLibraryScreen(repository = repository(), onBack = {})
            }
        }
        waitForTag("skill_card_pdf-summarizer")
        assertTrue(compose.onAllNodes(hasTestTag("skill_library_read_only_banner")).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText("2 skills available · 0 installed").assertExists()

        compose.onNodeWithContentDescription("Add pdf-summarizer").assertIsEnabled().performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasContentDescription("Turn off pdf-summarizer")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Installed (1)").assertExists()
        compose.onNodeWithText("2 skills available · 1 installed").assertExists()
    }

    @Test
    fun `tab switching renders every tab without crashing`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                SkillLibraryScreen(repository = repository(), onBack = {})
            }
        }
        compose.onNodeWithText("Skill Library").assertExists()
        compose.onNodeWithText("Browse, upload, or create skills to enhance Dua AI.").assertExists()
        waitForTag("skill_browse_grid")

        compose.onNodeWithTag("skill_tab_upload").performClick()
        waitForTag("skill_upload_pick")
        compose.onNodeWithTag("skill_upload_pick").assertIsEnabled()

        compose.onNodeWithTag("skill_tab_create").performClick()
        waitForTag("skill_create_prompt")
        // Generate waits for a prompt.
        compose.onNodeWithTag("skill_generate").assertIsNotEnabled()

        compose.onNodeWithTag("skill_tab_installed").performClick()
        waitForTag("skill_installed_list")
        waitForText("No skills installed yet.")

        compose.onNodeWithTag("skill_tab_browse").performClick()
        waitForTag("skill_card_brainstorming")
    }

    @Test
    fun `category chips filter and Details lazy-loads the markdown body`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SkillLibraryScreen(repository = repository(), onBack = {})
            }
        }
        waitForTag("skill_card_pdf-summarizer")
        compose.onNodeWithTag("skill_category_productivity").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("skill_category_all").performClick()
        waitForTag("skill_card_pdf-summarizer")
        compose.onNodeWithContentDescription("Details for pdf-summarizer").performClick()
        waitForTag("skill_details_sheet")
        waitForTag("skill_details_body")
        compose.onNodeWithText("v1.2.0").assertExists()
        compose.onNode(hasText("summarize", substring = true) and hasTestTag("skill_details_body")).assertExists()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitForIdle()
    }

    @Test
    fun `quick skills sheet lists rows, counts and opens the full library`() {
        var browseAll = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickSkillsSheet(
                    repository = repository(),
                    onBrowseAll = { browseAll++ },
                    onDismiss = {},
                )
            }
        }
        waitForTag("quick_skill_row_pdf-summarizer")
        compose.onNodeWithText("Skills").assertExists()
        compose.onNodeWithText("0 selected · 2 total").assertExists()
        compose.onNodeWithText("Summarize long PDFs").assertExists()

        compose.onNodeWithContentDescription("Add brainstorming").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("1 selected · 2 total")).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithTag("quick_skills_browse_all").performClick()
        compose.waitForIdle()
        assertEquals(1, browseAll)
    }
}
