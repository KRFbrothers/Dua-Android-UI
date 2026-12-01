package ai.duagenai.design.screens

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.data.ArtifactItem
import ai.duagenai.design.data.ArtifactVersionItem
import ai.duagenai.design.data.ArtifactsDataSource
import ai.duagenai.design.data.ArtifactsRepository
import ai.duagenai.design.data.ArtifactsUiState
import ai.duagenai.design.data.InMemoryArtifactsDataSource
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalCursorBlinkEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Artifacts v2 on the Space tab: Rename from the context menu, and Open shows the content viewer. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ArtifactsV2UiTest {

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

    @Test
    fun `rename from the context menu saves the new name`() {
        val repo = repository()
        compose.setContent {
            // The rename dialog is its own window, and under Robolectric that window
            // holds focus, so the text cursor would blink forever and the test never
            // goes idle. A steady cursor changes nothing the test asserts.
            CompositionLocalProvider(LocalCursorBlinkEnabled provides false) {
                DuaGenAITheme(darkTheme = false) { ArtifactsScreen(repository = repo) }
            }
        }
        waitForText("Bakery Landing")
        compose.onNodeWithContentDescription("Bakery Landing, Website").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Rename Bakery Landing").performClick()
        compose.waitForIdle()

        // Unchanged name: Save stays off.
        compose.onNodeWithTag("artifact_rename_save").assertIsNotEnabled()
        compose.onNodeWithTag("artifact_rename_field").performTextReplacement("Bread shop page")
        compose.onNodeWithTag("artifact_rename_save").performClick()
        waitForText("Bread shop page")
        val stored = (repo.state.value as ArtifactsUiState.Loaded).artifacts.single()
        assertEquals("Bread shop page", stored.title)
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
