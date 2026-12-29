package ai.duagenai.design.feature.make.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.ListLoad
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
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

/** Make keeps its templates while the artifacts load or fail, and never calls them empty too early. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class DuaMakeLoadTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var retries = 0

    private fun screen(
        load: ListLoad,
        filtered: Boolean = false,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaMakeScreen(
                    artifacts = emptyList(),
                    onBack = {},
                    onTemplate = {},
                    onArtifact = {},
                    onNewArtifact = {},
                    load = load,
                    filtered = filtered,
                    onRetry = { retries++ },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Weekly plan").assertExists()
    }

    @Test
    fun loadingIsNotEmpty() {
        screen(ListLoad.Loading)
        compose.onNodeWithTag("make_artifacts_loading").assertExists()
        compose.onNodeWithText("No canvases yet. Tap + to make one.").assertDoesNotExist()
    }

    @Test
    fun anErrorOffersRetry() {
        screen(ListLoad.Failed("no network"))
        compose.onNodeWithText("no network").assertExists()
        compose.onNodeWithText("No canvases yet. Tap + to make one.").assertDoesNotExist()
        compose.onNodeWithContentDescription("Retry loading canvases").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun loadedAndEmptySaysWhy() {
        screen(ListLoad.Loaded)
        compose.onNodeWithText("No canvases yet. Tap + to make one.").assertExists()
    }

    @Test
    fun aSpaceFilterIsNamed() {
        screen(ListLoad.Loaded, filtered = true)
        compose.onNodeWithText("No canvases match the search or filters set in Space.").assertExists()
    }
}
