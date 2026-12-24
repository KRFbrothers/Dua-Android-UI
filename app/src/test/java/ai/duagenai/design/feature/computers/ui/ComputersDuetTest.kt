package ai.duagenai.design.feature.computers.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.feature.computers.data.ComputerItem
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `ComputerScreen`: Close, Refresh, computer cards and "Missing something?". */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ComputersDuetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var closes = 0
    private var refreshes = 0

    private fun screen(state: ComputersUiState) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ComputersScreen(
                    uiState = state,
                    pairCode = null,
                    onBack = { closes++ },
                    onRetry = {},
                    onCheckAgain = { refreshes++ },
                    onAdd = {},
                    onDismissPairCode = {},
                    onRemove = {},
                    onSignIn = {},
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun closeAndRefreshSitInTheTopRow() {
        screen(ComputersUiState.Success(listOf(ComputerItem("pc1", "Desk PC", "windows", online = false, folders = emptyList())), checkedAtMillis = 0L))
        compose.onNodeWithTag("computers_card_pc1").assertExists()
        compose.onNodeWithText("Off · 0 folders").assertExists()
        compose.onNodeWithTag("computers_refresh_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("computers_close_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, refreshes)
        assertEquals(1, closes)
    }

    @Test
    fun refreshWaitsWhileSignedOut() {
        screen(ComputersUiState.SignedOut)
        compose.onNodeWithTag("computers_refresh_button").assertIsNotEnabled()
    }

    @Test
    fun missingSomethingExplainsHowToLinkAComputer() {
        screen(ComputersUiState.Success(emptyList(), checkedAtMillis = 0L))
        compose.onNodeWithText("Missing something?").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Missing a computer?").assertExists()
        compose.onNodeWithText("Got it").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Missing a computer?").assertDoesNotExist()
    }
}
