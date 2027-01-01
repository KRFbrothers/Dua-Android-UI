package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.height
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The starter templates on top of the Space "+" sheet. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SpaceTemplatesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<String>()

    private fun show(templates: Boolean = true) =
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SpaceNewItemSheetContent(
                    onDismiss = { events += "dismiss" },
                    onUpload = {},
                    onNewMemoryPage = {},
                    onMake = { events += "make" },
                    onTemplate = if (templates) ({ events += it }) else null,
                )
            }
        }

    @Test
    fun aTemplateClosesTheSheetAndGivesItsPrompt() {
        show()
        compose.onNodeWithText("Start from a template").assertIsDisplayed()
        compose.onNodeWithTag("space_template_trip_itinerary").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(
                listOf("dismiss", "Help me make a trip itinerary with days, bookings and travel times."),
                events,
            )
        }
    }

    @Test
    fun theRowsUnderTheTemplatesStillWork() {
        show()
        compose.onNodeWithTag("space_new_upload").assertIsDisplayed()
        compose.onNodeWithTag("space_new_memory").assertIsDisplayed()
        compose.onNodeWithTag("space_new_make").performClick()
        compose.runOnIdle { assertEquals(listOf("dismiss", "make"), events) }
    }

    @Test
    fun everyCardIsAsTallAsTheOthers() {
        show()
        val heights =
            MakeTemplates.map {
                compose
                    .onNodeWithTag("space_template_${it.id}")
                    .getUnclippedBoundsInRoot()
                    .height.value
            }
        assertEquals(heights.toString(), 1, heights.map { it.toInt() }.distinct().size)
    }

    @Test
    fun withNoActionThereAreNoTemplates() {
        show(templates = false)
        compose.onNodeWithText("Start from a template").assertDoesNotExist()
        compose.onNodeWithTag("space_new_make").assertIsDisplayed()
    }
}
