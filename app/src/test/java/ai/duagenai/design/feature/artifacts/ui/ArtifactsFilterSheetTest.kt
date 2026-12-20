package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Canvases filter sheet in the Duet look: pills pick a filter, Done closes. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ArtifactsFilterSheetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aTypePillPicksTheFilterAndDoneCloses() {
        var done = 0
        compose.setContent {
            var filter by remember { mutableStateOf(ArtifactFilter.All) }
            DuaGenAITheme(darkTheme = false) {
                FilterSheetContent(
                    filter = filter,
                    onFilterChange = { filter = it },
                    onClear = {},
                    onDone = { done++ },
                )
            }
        }
        compose.onNodeWithContentDescription("Filter: All").assertIsSelected()
        compose.onNodeWithContentDescription("Filter: Image").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Filter: Image").assertIsSelected()
        compose.onNodeWithTag("artifacts_filter_done").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, done)
    }
}
