package ai.duagenai.design.feature.artifacts.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Verifies [BoundedStringSaver] Bundle-size guard and saveable state restoration for the
 * revision sheet fields (`revisionSubjectId`, `shownVersionId`, `isEditing`, `previewMode`,
 * `instructionText`, `draftContent`).
 *
 * Note: text input inside a `ModalBottomSheet` dialog window never goes idle under Robolectric
 * (see `ArtifactsV2UiTest`), so state restoration is exercised via `StateRestorationTester`
 * directly with the same `rememberSaveable` contracts and [BoundedStringSaver].
 */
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
    fun saveableRevisionStateRestoresFieldsAndDropsOversizedDrafts() {
        val artifactId = "art-1"
        val restorationTester = StateRestorationTester(compose)

        var setSubjectId: (String?) -> Unit = {}
        var setShownVersionId: (String?) -> Unit = {}
        var setIsEditing: (Boolean) -> Unit = {}
        var setPreviewMode: (Int) -> Unit = {}
        var setInstructionText: (String) -> Unit = {}
        var setDraftContent: (String) -> Unit = {}

        var latestSubjectId: String? = null
        var latestShownVersionId: String? = null
        var latestIsEditing = false
        var latestPreviewMode = 0
        var latestInstructionText = ""
        var latestDraftContent = ""

        restorationTester.setContent {
            var revisionSubjectId by rememberSaveable { mutableStateOf<String?>(null) }
            var shownVersionId by rememberSaveable(artifactId) { mutableStateOf<String?>(null) }
            var isEditing by rememberSaveable(artifactId) { mutableStateOf(false) }
            var previewMode by rememberSaveable(artifactId) { mutableIntStateOf(0) }
            var instructionText by rememberSaveable(artifactId, stateSaver = BoundedStringSaver) { mutableStateOf("") }
            var draftContent by rememberSaveable(artifactId, stateSaver = BoundedStringSaver) { mutableStateOf("") }

            setSubjectId = { revisionSubjectId = it }
            setShownVersionId = { shownVersionId = it }
            setIsEditing = { isEditing = it }
            setPreviewMode = { previewMode = it }
            setInstructionText = { instructionText = it }
            setDraftContent = { draftContent = it }

            latestSubjectId = revisionSubjectId
            latestShownVersionId = shownVersionId
            latestIsEditing = isEditing
            latestPreviewMode = previewMode
            latestInstructionText = instructionText
            latestDraftContent = draftContent
        }

        compose.runOnIdle {
            setSubjectId(artifactId)
            setShownVersionId("ver-1")
            setIsEditing(true)
            setPreviewMode(2)
            setInstructionText("Make it shorter")
            setDraftContent("Updated body")
        }
        compose.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        assertEquals(artifactId, latestSubjectId)
        assertEquals("ver-1", latestShownVersionId)
        assertTrue(latestIsEditing)
        assertEquals(2, latestPreviewMode)
        assertEquals("Make it shorter", latestInstructionText)
        assertEquals("Updated body", latestDraftContent)

        // Oversized drafts are omitted from saved state to prevent TransactionTooLargeException.
        compose.runOnIdle {
            setDraftContent("x".repeat(MAX_SAVEABLE_TEXT_CHARS + 1))
        }
        compose.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        assertEquals("", latestDraftContent)
        assertEquals("Make it shorter", latestInstructionText)
    }
}
