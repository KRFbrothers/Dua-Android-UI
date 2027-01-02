package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.data.A2uiSurfaceItem
import ai.duagenai.design.core.data.A2uiSurfaceModel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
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
                    card =
                        PlanCardUi(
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
                    card =
                        PlanCardUi(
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
        compose.onNodeWithText("No plan was made").assertIsDisplayed()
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
                    card =
                        PlanCardUi(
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
        compose.onNodeWithText("Running").assertIsDisplayed()
        compose.onNodeWithText("Cancelled").assertIsDisplayed()
        compose.onNodeWithTag("plan_card_start").assertDoesNotExist()
    }

    @Test
    fun runningPlanCardShowsStopButtonWithTouchTargetAndInvokesOnCancel() {
        var cancels = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                PlanCard(
                    card = PlanCardUi("a", "t1", "Trip", listOf("One"), PlanCardPhase.Running),
                    onStart = {},
                    onCancel = { cancels += 1 },
                )
            }
        }
        compose
            .onNodeWithTag("plan_card_stop")
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithText("Stop").assertIsDisplayed()
        assertEquals(1, cancels)
    }

    @Test
    fun busyReadyPlanCardDisablesActionsAndShowsLoadingIndicator() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                PlanCard(
                    card =
                        PlanCardUi(
                            key = "k",
                            taskId = "t1",
                            title = "Trip",
                            steps = listOf("One"),
                            phase = PlanCardPhase.Ready,
                            busy = true,
                        ),
                    onStart = {},
                    onCancel = {},
                )
            }
        }
        compose.onNodeWithTag("plan_card_start").assertIsNotEnabled()
        compose.onNodeWithTag("plan_card_cancel").assertIsNotEnabled()
        compose.onNodeWithTag("plan_card_busy").assertExists()
    }

    @Test
    fun busyRunningPlanCardDisablesStopAndShowsLoadingIndicator() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                PlanCard(
                    card =
                        PlanCardUi(
                            key = "k",
                            taskId = "t1",
                            title = "Trip",
                            steps = listOf("One"),
                            phase = PlanCardPhase.Running,
                            busy = true,
                        ),
                    onStart = {},
                    onCancel = {},
                )
            }
        }
        compose.onNodeWithTag("plan_card_stop").assertIsNotEnabled()
        compose.onNodeWithTag("plan_card_busy").assertExists()
    }

    @Test
    fun a2uiRowsToggleLocallyAndActionSendsTheUpdatedState() {
        val surface =
            A2uiSurfaceModel(
                surfaceId = "s1",
                title = "Trip",
                subtitle = "Pick and confirm",
                items =
                    listOf(
                        A2uiSurfaceItem.Toggle("t1", "Notify me", "Every morning", false),
                        A2uiSurfaceItem.ChecklistItem("c1", "Book train", false),
                        A2uiSurfaceItem.ActionButton("b1", "Confirm", "confirm_trip", null),
                    ),
            )
        val actions = mutableListOf<A2uiActionEvent>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                A2uiSurfaceCard(surface = surface, onAction = { actions += it })
            }
        }
        compose.onNodeWithText("Trip").assertIsDisplayed()
        compose
            .onNodeWithTag("a2ui_toggle_t1")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Switch))
        compose
            .onNodeWithTag("a2ui_check_c1")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Checkbox))
        compose.onNodeWithTag("a2ui_toggle_t1").assertIsOff()
        compose.onNodeWithTag("a2ui_toggle_t1").performClick()
        compose.onNodeWithTag("a2ui_toggle_t1").assertIsOn()
        compose.onNodeWithTag("a2ui_toggle_t1").performClick()
        compose.onNodeWithTag("a2ui_toggle_t1").assertIsOff()
        compose.onNodeWithTag("a2ui_toggle_t1").performClick()
        compose.onNodeWithTag("a2ui_check_c1").performClick()
        compose.onNodeWithTag("a2ui_toggle_t1").assertIsOn()
        compose.onNodeWithTag("a2ui_check_c1").assertIsOn()

        compose.onNodeWithTag("a2ui_action_b1").performClick()
        assertEquals(1, actions.size)
        assertEquals("s1", actions[0].surfaceId)
        assertEquals("confirm_trip", actions[0].actionName)
        assertEquals(mapOf("t1" to true, "c1" to true), actions[0].state)
        assertEquals(
            """{"type":"a2ui_action","surfaceId":"s1","actionName":"confirm_trip","payload":null,"state":{"c1":true,"t1":true}}""",
            a2uiActionMessage(actions[0]),
        )
    }
}
