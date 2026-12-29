package ai.duagenai.design.feature.computers.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.HomeTab
import ai.duagenai.design.feature.computers.data.ComputerItem
import ai.duagenai.design.feature.home.ui.HomeBottomNav
import ai.duagenai.design.feature.home.ui.homeDockTag
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    private var menus = 0
    private var refreshes = 0

    private fun screen(state: ComputersUiState) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ComputersScreen(
                    uiState = state,
                    pairCode = null,
                    onOpenDrawer = { menus++ },
                    onRetry = {},
                    onCheckAgain = { refreshes++ },
                    onAdd = {},
                    onDismissPairCode = {},
                    onRemove = {},
                    onSignIn = {},
                    bottomBar = { HomeBottomNav(selected = HomeTab.Computers, onSelect = {}) },
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun menuAndRefreshSitInTheTopRow() {
        screen(
            ComputersUiState
                .Success(
                    listOf(ComputerItem("pc1", "Desk PC", "windows", online = false, folders = emptyList())),
                    checkedAtMillis = 0L,
                ),
        )
        compose.onNodeWithTag("computers_card_pc1").assertExists()
        compose.onNodeWithText("Off · 0 folders").assertExists()
        compose.onNodeWithTag("computers_refresh_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("computers_menu_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, refreshes)
        assertEquals(1, menus)
    }

    /** Computers is a dock tab: the dock is there with its circle lit, and the last row scrolls clear of it. */
    @Test
    fun theLastRowScrollsClearOfTheDock() {
        val computers = (1..12).map { ComputerItem("pc$it", "PC $it", "windows", online = true, folders = emptyList()) }
        screen(ComputersUiState.Success(computers, checkedAtMillis = 0L))
        val dock = compose.onNodeWithTag(homeDockTag(HomeTab.Computers)).assertIsSelected()
        compose.onNodeWithTag("computers_list").performTouchInput { repeat(6) { swipeUp() } }
        compose.waitForIdle()
        val lastRow = compose.onNodeWithText("Dua sees only the names", substring = true).getUnclippedBoundsInRoot()
        val dockTop = dock.getUnclippedBoundsInRoot().top
        assertTrue("last row ${lastRow.bottom}, dock $dockTop", lastRow.bottom <= dockTop)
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
