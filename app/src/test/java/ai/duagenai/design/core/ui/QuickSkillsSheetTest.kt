package ai.duagenai.design.core.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.InMemorySkillsDataSource
import ai.duagenai.design.core.data.SkillsDataSource
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.CatalogPage
import ai.duagenai.design.core.model.CatalogSkill
import ai.duagenai.design.core.model.SkillItem
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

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
}
