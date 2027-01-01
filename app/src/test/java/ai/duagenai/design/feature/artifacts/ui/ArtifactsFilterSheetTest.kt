package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Canvases filter sheet in the Duet look: pills pick a filter, Show closes. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ArtifactsFilterSheetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aTypePillPicksTheFilterAndShowCloses() {
        var done = 0
        compose.setContent {
            var filter by remember { mutableStateOf(ArtifactFilter.All) }
            DuaGenAITheme(darkTheme = false) {
                FilterSheetContent(
                    filter = filter,
                    onFilterChange = { filter = it },
                    onClear = {},
                    onDone = { done++ },
                    resultCount = 3,
                )
            }
        }
        compose.onNodeWithContentDescription("Filter: All").assertIsOn()
        compose.onNodeWithContentDescription("Filter: Images").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Filter: Images").assertIsOn()
        compose.onNodeWithText("Show 3").assertExists()
        compose.onNodeWithTag("artifacts_filter_done").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, done)
    }
}
