package ai.duagenai.design.feature.nextactions.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.nextActionBodyWithDone
import ai.duagenai.design.core.model.nextActionsFromMemoryBody
import ai.duagenai.design.feature.memory.ui.memoryPageSections
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A ticked next action is written to its own line of the memory page; a failed save unticks it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class NextActionsSaveTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val body = "## Today\n\n- Ship the app\n- [ ] Mail Sam (Dua AI)\n1. Rest"

    @Test
    fun aTickChangesOnlyItsOwnLine() {
        val actions = nextActionsFromMemoryBody(body)
        val once = nextActionBodyWithDone(body, actions[0], done = true)!!
        assertEquals("## Today\n\n- [x] Ship the app\n- [ ] Mail Sam (Dua AI)\n1. Rest", once)
        val twice = nextActionBodyWithDone(once, actions[1], done = true)!!
        assertEquals(listOf(true, true, false), nextActionsFromMemoryBody(twice).map { it.done })
        val undone = nextActionBodyWithDone(twice, actions[0], done = false)!!
        assertEquals(listOf(false, true, false), nextActionsFromMemoryBody(undone).map { it.done })
        assertEquals("1. [x] Rest", nextActionBodyWithDone(body, actions[2], done = true)!!.lines().last())
    }

    @Test
    fun aRewrittenPageIsNotTouched() {
        val old = nextActionsFromMemoryBody(body)[0]
        assertNull(nextActionBodyWithDone("- Something else", old, done = true))
        assertNull(nextActionBodyWithDone("", old, done = true))
    }

    @Test
    fun theMemoryPageShowsATickInsteadOfTheRawBox() {
        assertEquals("✓ Ship\n• Rest\n• Walk", memoryPageSections("- [x] Ship\n- [ ] Rest\n- Walk").single().text)
    }

    @Test
    fun aFailedSaveUnticksTheRowAndSaysWhy() {
        var finish: (String?) -> Unit = {}
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NextActionsScreen(
                    actions = nextActionsFromMemoryBody(body),
                    onDoneChange = { _, _, finished -> finish = finished },
                )
            }
        }
        compose.onNodeWithTag("next_action_mem_na_0").assertIsOff().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("next_action_mem_na_0").assertIsOn()
        compose.runOnIdle { finish("Server busy hai.") }
        compose.onNodeWithTag("next_action_mem_na_0").assertIsOff()
        compose.onNodeWithText("Server busy hai.").assertExists()
    }
}
