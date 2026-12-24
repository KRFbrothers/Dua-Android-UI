package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactVersionItem
import androidx.activity.ComponentActivity
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Verifies [BoundedStringSaver] Bundle-size guard and [ArtifactRevisionSheet] saveable state restoration. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ArtifactRevisionSheetSaveableTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun boundedStringSaverRoundTripsNormalStringsAndSkipsOversizedOnes() {
        val scope = object : SaverScope {
            override fun canBeSaved(value: Any): Boolean = true
        }
        val normal = "Updated draft content"
        val savedNormal = with(BoundedStringSaver) { scope.save(normal) }
        assertEquals(normal, savedNormal)
        assertEquals(normal, BoundedStringSaver.restore(requireNotNull(savedNormal)))

        val atLimit = "a".repeat(MAX_SAVEABLE_TEXT_CHARS)
        assertEquals(atLimit, with(BoundedStringSaver) { scope.save(atLimit) })

        val oversized = "a".repeat(MAX_SAVEABLE_TEXT_CHARS + 1)
        assertNull(with(BoundedStringSaver) { scope.save(oversized) })
    }

    @Test
    fun revisionSheetRetainsEditModeDraftAndInstructionAcrossStateRestoration() {
        val artifact = ArtifactItem(
            id = "art-1",
            title = "Design Spec",
            type = "Document",
            timestamp = "2026-12-23T00:00:00Z",
            sizeBytes = 128,
            kind = "document",
        )
        val versions = listOf(
            ArtifactVersionItem(
                id = "ver-2",
                artifactId = artifact.id,
                versionNum = 2,
                content = "Latest body",
            ),
            ArtifactVersionItem(
                id = "ver-1",
                artifactId = artifact.id,
                versionNum = 1,
                content = "Initial body",
            ),
        )
        val restorationTester = StateRestorationTester(compose)

        restorationTester.setContent {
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
            compose.onAllNodes(hasTestTag("artifact_edit_toggle")).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithTag("artifact_edit_toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("artifact_edit_field").performTextReplacement("Updated body")
        compose.onNodeWithTag("artifact_revise_field").performTextInput("Make it shorter")
        compose.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("artifact_edit_field")).fetchSemanticsNodes().isNotEmpty()
        }

        val editText = compose.onNodeWithTag("artifact_edit_field")
            .fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        val reviseText = compose.onNodeWithTag("artifact_revise_field")
            .fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        assertEquals("Updated body", editText)
        assertEquals("Make it shorter", reviseText)
    }
}
