package ai.duagenai.design.screens

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.feature.chat.PlanCardPhase
import ai.duagenai.design.feature.chat.PlanCardUi
import ai.duagenai.design.feature.chat.visiblePlanSteps
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The chat plan card: steps, the empty plan, and the 12-step cap. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class PlanCardTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun cardShowsTheNumberedSteps() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                PlanCard(
                    card = PlanCardUi(
                        key = "k",
                        taskId = "t",
                        title = "Trip",
                        steps = listOf("Look up trains", "Write the note"),
                        phase = PlanCardPhase.Ready,
                    ),
                    onStart = {},
                    onCancel = {},
                )
            }
        }
        compose.onNodeWithText("Trip").assertIsDisplayed()
        compose.onNodeWithText("1. Look up trains").assertIsDisplayed()
        compose.onNodeWithText("2. Write the note").assertIsDisplayed()
        compose.onNodeWithTag("plan_card_start").assertIsEnabled()
        compose.onNodeWithTag("plan_card_cancel").assertIsEnabled()
    }

    @Test
    fun cardWithNoStepsKeepsStart() {
        var starts = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                PlanCard(
                    card = PlanCardUi(
                        key = "k",
                        taskId = "t",
                        title = "Trip",
                        steps = emptyList(),
                        phase = PlanCardPhase.Ready,
                    ),
                    onStart = { starts += 1 },
                    onCancel = {},
                )
            }
        }
        compose.onNodeWithText("Trip").assertIsDisplayed()
        compose.onNodeWithText("Plan nahi bana").assertIsDisplayed()
        compose.onNodeWithTag("plan_card_start").assertIsEnabled().performClick()
        assertEquals(1, starts)
    }

    @Test
    fun cardShowsAtMostTwelveSteps() {
        val steps = (1..13).map { "Step $it" }
        assertEquals(12, visiblePlanSteps(steps).size)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                PlanCard(
                    card = PlanCardUi(
                        key = "k",
                        taskId = "t",
                        title = "Long",
                        steps = steps,
                        phase = PlanCardPhase.Ready,
                    ),
                    onStart = {},
                    onCancel = {},
                )
            }
        }
        compose.onNodeWithText("12. Step 12").assertExists()
        compose.onNodeWithText("13. Step 13").assertDoesNotExist()
    }

    @Test
    fun runningAndCancelledShowTheirLinesWithoutStart() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                Column {
                    PlanCard(
                        card = PlanCardUi("a", "t1", "Trip", listOf("One"), PlanCardPhase.Running),
                        onStart = {},
                        onCancel = {},
                    )
                    PlanCard(
                        card = PlanCardUi("b", "t2", "Other", emptyList(), PlanCardPhase.Cancelled),
                        onStart = {},
                        onCancel = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Chal raha hai").assertIsDisplayed()
        compose.onNodeWithText("Cancel kiya").assertIsDisplayed()
        compose.onNodeWithTag("plan_card_start").assertDoesNotExist()
    }
}
