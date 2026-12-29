package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.ArtifactsDataSource
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.InMemoryArtifactsDataSource
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactVersionItem
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        override suspend fun fetchVersions(artifactId: String): List<ArtifactVersionItem> =
            versions[artifactId].orEmpty()
    }

    private fun repository(): ArtifactsRepository {
        val seed =
            listOf(
                ArtifactItem(
                    id = "web",
                    title = "Bakery Landing",
                    type = "Website",
                    timestamp = "Just now",
                    sizeBytes = 48,
                    kind = "website",
                    source = "chat",
                ),
            )
        val versions =
            mapOf(
                "web" to
                    listOf(
                        ArtifactVersionItem(
                            id = "v2",
                            artifactId = "web",
                            versionNum = 2,
                            content = "<html><body>Version two</body></html>",
                            promptNote = "Add prices",
                        ),
                        ArtifactVersionItem(
                            id = "v1",
                            artifactId = "web",
                            versionNum = 1,
                            content = page,
                            promptNote = "Saved from chat",
                        ),
                    ),
            )
        return ArtifactsRepository(
            dataSource = VersionedSource(InMemoryArtifactsDataSource(seed = seed, loadDelayMs = 0), versions),
        )
    }

    private fun waitForText(
        text: String,
        substring: Boolean = false,
    ) {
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

    @Test
    fun `copy writes active version to clipboard and resets confirmation on version switch`() {
        val artifact =
            ArtifactItem(
                id = "doc-copy",
                title = "Release Notes",
                type = "Document",
                timestamp = "Just now",
                sizeBytes = 64,
                kind = "document",
            )
        val versions =
            listOf(
                ArtifactVersionItem(
                    id = "v2",
                    artifactId = "doc-copy",
                    versionNum = 2,
                    content = "Second version body",
                ),
                ArtifactVersionItem(id = "v1", artifactId = "doc-copy", versionNum = 1, content = "First version body"),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ArtifactRevisionSheet(
                    artifact = artifact,
                    onDismiss = {},
                    onFetchVersions = { versions },
                    onRevise = { null },
                )
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("artifact_content")).fetchSemanticsNodes().isNotEmpty()
        }

        val clipboard = compose.activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        compose.onNodeWithTag("artifact_copy").assertIsEnabled().performClick()
        compose.waitForIdle()

        assertEquals(
            "Second version body",
            clipboard.primaryClip
                ?.getItemAt(0)
                ?.text
                ?.toString(),
        )
        compose
            .onNodeWithTag("artifact_copied")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))

        compose.onNodeWithContentDescription("Show version 1").performClick()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodes(hasTestTag("artifact_copied")).fetchSemanticsNodes().size)

        compose.onNodeWithTag("artifact_copy").performClick()
        compose.waitForIdle()
        assertEquals(
            "First version body",
            clipboard.primaryClip
                ?.getItemAt(0)
                ?.text
                ?.toString(),
        )
    }

    @Test
    fun `copy disables on blank content and share passes full loaded content or null when blank`() {
        val fullBody = "Full deliverable content\n" + "Detail line. ".repeat(30)
        val sharedPayloads = mutableListOf<String?>()
        val artifact =
            ArtifactItem(
                id = "doc-share",
                title = "Brief",
                type = "Document",
                timestamp = "Just now",
                sizeBytes = 400,
                kind = "document",
            )
        val versions =
            listOf(
                ArtifactVersionItem(id = "v2", artifactId = "doc-share", versionNum = 2, content = fullBody),
                ArtifactVersionItem(id = "v1", artifactId = "doc-share", versionNum = 1, content = "   "),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ArtifactRevisionSheet(
                    artifact = artifact,
                    onDismiss = {},
                    onFetchVersions = { versions },
                    onRevise = { null },
                    onShare = { sharedPayloads += it },
                )
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("artifact_content")).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithTag("artifact_share").performClick()
        compose.waitForIdle()
        assertEquals(listOf<String?>(fullBody), sharedPayloads)

        compose.onNodeWithContentDescription("Show version 1").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("artifact_copy").assertIsNotEnabled()
        compose.onNodeWithTag("artifact_share").performClick()
        compose.waitForIdle()
        assertEquals(listOf<String?>(fullBody, null), sharedPayloads)
    }

    @Test
    fun `document artifact renders markdown headings and code blocks`() {
        val artifact =
            ArtifactItem(
                id = "doc-md",
                title = "Architecture",
                type = "Document",
                timestamp = "Just now",
                sizeBytes = 120,
                kind = "document",
            )
        val markdown = "# System Plan\n\n- Ship markdown reader\n\n```kotlin\nval answer = 42\n```"
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ArtifactRevisionSheet(
                    artifact = artifact,
                    onDismiss = {},
                    onFetchVersions = {
                        listOf(
                            ArtifactVersionItem(id = "v1", artifactId = "doc-md", versionNum = 1, content = markdown),
                        )
                    },
                    onRevise = { null },
                )
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("artifact_content")).fetchSemanticsNodes().isNotEmpty()
        }

        compose
            .onNodeWithText("System Plan")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithTag("chat_code").assertIsDisplayed()
        waitForText("val answer = 42", substring = true)
    }

    @Test
    fun `code artifact uses monospace font family`() {
        val artifact =
            ArtifactItem(
                id = "code-1",
                title = "Parser.kt",
                type = "Code",
                timestamp = "Just now",
                sizeBytes = 90,
                kind = "code",
            )
        val snippet = "fun parse(input: String): Int = input.length"
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                ArtifactRevisionSheet(
                    artifact = artifact,
                    onDismiss = {},
                    onFetchVersions = {
                        listOf(ArtifactVersionItem(id = "v1", artifactId = "code-1", versionNum = 1, content = snippet))
                    },
                    onRevise = { null },
                )
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("artifact_content")).fetchSemanticsNodes().isNotEmpty()
        }

        val textNode = compose.onNodeWithText(snippet).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        val action = textNode.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action
        assertTrue("Expected GetTextLayoutResult action on code text", action?.invoke(results) == true)
        assertEquals(
            TeamilyMonoStyle.fontFamily,
            results
                .first()
                .layoutInput.style.fontFamily,
        )
    }

    @Test
    fun `expand toggle increases reader height for long content and collapses back`() {
        val artifact =
            ArtifactItem(
                id = "doc-long",
                title = "Long Report",
                type = "Document",
                timestamp = "Just now",
                sizeBytes = 2048,
                kind = "document",
            )
        val longMarkdown =
            (1..35).joinToString("\n\n") { "Paragraph $it with enough detail to exceed the default preview height." }
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ArtifactRevisionSheet(
                    artifact = artifact,
                    onDismiss = {},
                    onFetchVersions = {
                        listOf(
                            ArtifactVersionItem(
                                id = "v1",
                                artifactId = "doc-long",
                                versionNum = 1,
                                content = longMarkdown,
                            ),
                        )
                    },
                    onRevise = { null },
                )
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("artifact_content")).fetchSemanticsNodes().isNotEmpty()
        }

        val collapsedHeight = compose.onNodeWithTag("artifact_content").getUnclippedBoundsInRoot().height
        assertTrue("Expected collapsed height <= 241.dp, was $collapsedHeight", collapsedHeight <= 241.dp)

        compose.onNodeWithTag("artifact_expand_toggle").assertIsDisplayed().performClick()
        compose.waitForIdle()

        val expandedHeight = compose.onNodeWithTag("artifact_content").getUnclippedBoundsInRoot().height
        assertTrue(
            "Expected expanded height ($expandedHeight) > collapsed height ($collapsedHeight)",
            expandedHeight > collapsedHeight + 40.dp,
        )
        compose.onNodeWithText("Collapse").assertIsDisplayed()

        compose.onNodeWithTag("artifact_expand_toggle").performClick()
        compose.waitForIdle()
        val recollapsedHeight = compose.onNodeWithTag("artifact_content").getUnclippedBoundsInRoot().height
        assertTrue("Expected re-collapsed height <= 241.dp, was $recollapsedHeight", recollapsedHeight <= 241.dp)
    }
}
