package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SkillItem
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

/** Settings > Skills shows no persona count and no "No skills yet" until the skills have loaded. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SkillConfigLoadTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var retries = 0

    private fun screen(
        load: ListLoad,
        skills: List<SkillItem> = emptyList(),
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SkillConfigScreen(
                    enabledIds = emptySet(),
                    onToggle = {},
                    onBack = {},
                    skills = skills,
                    load = load,
                    onRetry = { retries++ },
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun loadingShowsNoCountAndNoEmptyText() {
        screen(ListLoad.Loading)
        compose.onNodeWithTag("skills_loading").assertExists()
        compose.onNodeWithText("Personas").assertExists()
        compose.onNodeWithText("Personas (0)").assertDoesNotExist()
        compose.onNodeWithText("No skills yet").assertDoesNotExist()
    }

    @Test
    fun anErrorOffersRetry() {
        screen(ListLoad.Failed("no network"))
        compose.onNodeWithText("no network").assertExists()
        compose.onNodeWithText("No skills yet").assertDoesNotExist()
        compose.onNodeWithContentDescription("Retry loading skills").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun loadedShowsTheCount() {
        screen(ListLoad.Loaded, listOf(SkillItem(id = "s1", title = "Writer")))
        compose.onNodeWithText("Personas (1)").assertExists()
        compose.onNodeWithText("Writer").assertExists()
    }
}
