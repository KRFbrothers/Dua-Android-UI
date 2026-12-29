package ai.duagenai.design.feature.computers.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.feature.computers.data.ComputerItem
import ai.duagenai.design.feature.computers.data.PairCode
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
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

/** Computers screen: each state, the pair code dialog and the Remove confirm. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ComputersScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val pc = ComputerItem("pc1", "Fareed PC", "windows", online = true, folders = listOf("Dua", "Photos"))
    private val removed = mutableListOf<ComputerItem>()
    private var adds = 0
    private var retries = 0
    private var signIns = 0
    private var dismissed = 0

    private fun screen(
        state: ComputersUiState,
        pairCode: PairCode? = null,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ComputersScreen(
                    uiState = state,
                    pairCode = pairCode,
                    onOpenDrawer = {},
                    onRetry = { retries += 1 },
                    onCheckAgain = { retries += 1 },
                    onAdd = { adds += 1 },
                    onDismissPairCode = { dismissed += 1 },
                    onRemove = { removed += it },
                    onSignIn = { signIns += 1 },
                )
            }
        }
    }

    @Test
    fun signedOutAsksToSignIn() {
        screen(ComputersUiState.SignedOut)
        compose.onNodeWithText("Sign in to see your computers.").assertIsDisplayed()
        compose.onNodeWithText("Sign in").performClick()
        assertEquals(1, signIns)
    }

    @Test
    fun loadingShowsTheSpinner() {
        screen(ComputersUiState.Loading)
        compose.onNodeWithTag("computers_loading").assertIsDisplayed()
    }

    @Test
    fun errorShowsTheMessageAndRetry() {
        screen(ComputersUiState.Error(null))
        compose.onNodeWithText("Couldn't load your computers.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun emptyListShowsTheNoteAndAdd() {
        screen(ComputersUiState.Success(emptyList(), checkedAtMillis = 0L))
        compose.onNodeWithText("No computers linked").assertIsDisplayed()
        compose.onNodeWithText("Add a computer").performScrollTo().performClick()
        assertEquals(1, adds)
    }

    @Test
    fun aComputerShowsItsStatusAndRemoveAsksFirst() {
        screen(ComputersUiState.Success(listOf(pc), checkedAtMillis = 0L))
        compose.onNodeWithText("On · 2 folders").assertIsDisplayed()
        compose.onNodeWithText("Fareed PC").performClick()
        compose.onNodeWithText("Remove Fareed PC?").assertIsDisplayed()
        compose.onNodeWithText("Shared folders: Dua, Photos").assertIsDisplayed()
        compose.onNodeWithText("Remove").performClick()
        assertEquals(listOf(pc), removed)
    }

    @Test
    fun thePairCodeDialogShowsTheCommand() {
        screen(ComputersUiState.Success(emptyList(), checkedAtMillis = 0L), PairCode("DUA-ABCD-EFGH", ""))
        compose.onNodeWithText("node dua-helper.mjs pair DUA-ABCD-EFGH").assertIsDisplayed()
        compose.onNodeWithText("This code works once, for 10 minutes.").assertIsDisplayed()
        compose.onNodeWithText("Done").performClick()
        assertEquals(1, dismissed)
    }
}
