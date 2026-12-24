package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactVersionItem
import ai.duagenai.design.core.data.ArtifactsDataSource
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.InMemoryArtifactsDataSource
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Artifacts v2 on the Space tab: Rename from the context menu, and Open shows the content viewer. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ArtifactsV2UiTest {

    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val page = "<html><body><h1>Fresh bread</h1></body></html>"

    private class VersionedSource(
        private val inner: InMemoryArtifactsDataSource,
        private val versions: Map<String, List<ArtifactVersionItem>>,
    ) : ArtifactsDataSource by inner {
        override suspend fun fetchVersions(artifactId: String): List<ArtifactVersionItem> = versions[artifactId].orEmpty()
    }

    private fun repository(): ArtifactsRepository {
        val seed = listOf(
            ArtifactItem(id = "web", title = "Bakery Landing", type = "Website", timestamp = "Just now", sizeBytes = 48, kind = "website", source = "chat"),
        )
        val versions = mapOf(
            "web" to listOf(
                ArtifactVersionItem(id = "v2", artifactId = "web", versionNum = 2, content = "<html><body>Version two</body></html>", promptNote = "Add prices"),
                ArtifactVersionItem(id = "v1", artifactId = "web", versionNum = 1, content = page, promptNote = "Saved from chat"),
            ),
        )
        return ArtifactsRepository(dataSource = VersionedSource(InMemoryArtifactsDataSource(seed = seed, loadDelayMs = 0), versions))
    }

    private fun waitForText(text: String, substring: Boolean = false) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * The context menu offers Rename for the row. The dialog itself is not driven
     * here: under Robolectric a text field inside a dialog window never goes idle
     * (AppNotIdleException, then OutOfMemoryError on CI), and no other test in
     * this repo types into a dialog either. The rule Save follows is covered by
     * `ArtifactRenameTitleTest`, and the save itself by `ArtifactsV2ViewModelTest`
     * and `ArtifactsV2Test`.
     */
    @Test
    fun `the context menu offers rename`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { ArtifactsScreen(repository = repository()) }
        }
        waitForText("Bakery Landing")
        compose.onNodeWithContentDescription("Bakery Landing, Website").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Rename Bakery Landing").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun `open shows the newest version's content and a version row switches it`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = true) { ArtifactsScreen(repository = repository()) }
        }
        waitForText("Bakery Landing")
        compose.onNodeWithContentDescription("Bakery Landing, Website").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Open Bakery Landing").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("artifact_content")).fetchSemanticsNodes().isNotEmpty()
        }
        waitForText("Version two", substring = true)

        compose.onNodeWithContentDescription("Show version 1").performClick()
        waitForText("Fresh bread", substring = true)
    }
}
