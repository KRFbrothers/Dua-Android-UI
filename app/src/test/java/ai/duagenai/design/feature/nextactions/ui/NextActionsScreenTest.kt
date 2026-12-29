package ai.duagenai.design.feature.nextactions.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.NextActionDue
import ai.duagenai.design.core.model.NextActionFilter
import ai.duagenai.design.core.model.matches
import ai.duagenai.design.core.model.nextActionsFromMemoryBody
import ai.duagenai.design.core.model.sampleNextActions
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Next Actions: sections, filters, checking off, and the add button. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class NextActionsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var adds = 0

    private fun screen() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NextActionsScreen(actions = sampleNextActions, isSample = true, onAdd = { adds++ })
            }
        }
    }

    @Test
    fun showsBothSectionsAndTheSampleLabel() {
        screen()
        compose.onNodeWithText("TODAY").assertIsDisplayed()
        compose.onNodeWithText("UPCOMING").assertIsDisplayed()
        compose.onNodeWithText("Sample").assertIsDisplayed()
        compose.onNodeWithTag("next_action_n4").assertIsOn()
    }

    @Test
    fun dueTodayHidesUpcomingAndCheckingTogglesARow() {
        screen()
        compose.onNodeWithText("Due Today").performClick()
        compose.onNodeWithText("UPCOMING").assertDoesNotExist()
        compose.onNodeWithTag("next_action_n1").assertIsOff().performClick()
        compose.onNodeWithTag("next_action_n1").assertIsOn()
    }

    @Test
    fun addAsksDua() {
        screen()
        compose.onNodeWithTag("next_actions_add").performClick()
        assertEquals(1, adds)
    }

    @Test
    fun filtersMatchTheirRule() {
        val agent = sampleNextActions.first { it.byAgent && it.due == NextActionDue.Upcoming }
        val human = sampleNextActions.first { !it.byAgent }
        assertTrue(agent.matches(NextActionFilter.AgentTasks))
        assertFalse(agent.matches(NextActionFilter.DueToday))
        assertFalse(human.matches(NextActionFilter.AgentTasks))
        assertTrue(human.matches(NextActionFilter.All))
    }

    @Test
    fun parsesMarkdownMemoryBodyIntoLiveActions() {
        val md =
            """
            # Next Actions
            ## Today
            - [ ] Review PR diff (Dua AI)
            - [x] Sync repo changes

            ## Upcoming
            - [ ] Test video generation (Dua Gen AI)
            """.trimIndent()
        val parsed = nextActionsFromMemoryBody(md)
        assertEquals(3, parsed.size)
        assertEquals("Review PR diff", parsed[0].title)
        assertTrue(parsed[0].byAgent)
        assertEquals(NextActionDue.Today, parsed[0].due)
        assertFalse(parsed[0].done)

        assertEquals("Sync repo changes", parsed[1].title)
        assertTrue(parsed[1].done)

        assertEquals("Test video generation", parsed[2].title)
        assertTrue(parsed[2].byAgent)
        assertEquals(NextActionDue.Upcoming, parsed[2].due)
        assertTrue(nextActionsFromMemoryBody("").isEmpty())
    }
}
