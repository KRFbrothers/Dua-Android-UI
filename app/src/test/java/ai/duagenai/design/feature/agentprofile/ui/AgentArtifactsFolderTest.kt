package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.feature.search.ui.matches
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The agent artifacts folder (Stitch "Space Folder Detail"): real rows, type chips, open, new. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AgentArtifactsFolderTest {
    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val doc = ArtifactItem("a1", "Release Notes.md", "document", "18m ago", 10, kind = "document")
    private val code = ArtifactItem("a2", "Auth Fix.diff", "code", "2d ago", 10, kind = "code")
    private val opened = mutableListOf<String>()
    private var news = 0

    private fun screen(
        artifacts: List<ArtifactItem>?,
        error: String? = null,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentArtifactsScreen(
                    agentName = "Dua AI",
                    artifacts = artifacts,
                    loadError = error,
                    onNew = { news++ },
                    onOpen = { opened += it.id },
                )
            }
        }
    }

    @Test
    fun listsTheAgentsArtifactsAndFiltersByType() {
        screen(listOf(doc, code))
        compose.onNodeWithText("2 canvases by Dua AI").assertIsDisplayed()
        compose.onNodeWithText("Release Notes.md").assertIsDisplayed()
        compose.onNodeWithText("Code").performClick()
        compose.onNodeWithText("Release Notes.md").assertDoesNotExist()
        compose.onNodeWithTag("agent_artifact_a2").performClick()
        assertEquals(listOf("a2"), opened)
    }

    @Test
    fun emptyAndErrorStatesAndNew() {
        screen(emptyList())
        compose.onNodeWithText("No canvases yet.").assertIsDisplayed()
        compose.onNodeWithTag("agent_artifacts_new").performClick()
        assertEquals(1, news)
    }

    @Test
    fun anErrorShowsRetry() {
        screen(null, error = "Could not load")
        compose.onNodeWithText("Could not load").assertIsDisplayed()
        compose.onNodeWithText("Try again").assertIsDisplayed()
    }

    @Test
    fun kindFallsBackToTypeWhenBlank() {
        val old = ArtifactItem("a3", "Old", "code", "", 0)
        assertTrue(AgentArtifactKind.Code.matches(old))
        assertFalse(AgentArtifactKind.Docs.matches(old))
        assertTrue(AgentArtifactKind.All.matches(old))
    }
}
