package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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

/** The Connectors page in each load state, and Back from Built-in tools. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ConnectorsPageTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val isHeading = SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit)
    private var retries = 0
    private var signIns = 0
    private var closes = 0

    private fun text(id: Int) = compose.activity.getString(id)

    private fun show(
        load: ConnectorsLoadState,
        connectors: List<String> = emptyList(),
        canSignIn: Boolean = true,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ConnectorsDialog(
                    connectors = connectors,
                    load = load,
                    onRetry = { retries++ },
                    onSignIn = if (canSignIn) ({ signIns++ }) else null,
                    onClose = { closes++ },
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun aFailedLoadSaysSoAndRetries() {
        show(ConnectorsLoadState.Failed)
        compose.onNodeWithText(text(R.string.connectors_failed_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.connectors_app_gmail)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.action_retry)).assertIsDisplayed().performClick()
        assertEquals(1, retries)
    }

    @Test
    fun signedOutOffersSignIn() {
        show(ConnectorsLoadState.SignedOut)
        compose.onNodeWithText(text(R.string.connectors_signed_out_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_sign_in)).assertIsDisplayed().performClick()
        assertEquals(1, signIns)
    }

    @Test
    fun signedOutWithNowhereToSignInHasNoButton() {
        show(ConnectorsLoadState.SignedOut, canSignIn = false)
        compose.onNodeWithText(text(R.string.connectors_signed_out_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.action_sign_in)).assertDoesNotExist()
    }

    @Test
    fun loadingNeverSaysThatNothingIsConnected() {
        show(ConnectorsLoadState.Loading)
        compose.onNodeWithTag("connectors_skeleton").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.connectors_app_gmail)).assertDoesNotExist()
    }

    @Test
    fun loadedShowsRealAppCatalog() {
        show(ConnectorsLoadState.Loaded)
        compose.onNodeWithText(text(R.string.connectors_app_web_search)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.connectors_app_github)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.connectors_app_google)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.connectors_app_gmail)).assertIsDisplayed()
    }

    @Test
    fun mcpServersShowByNameAndAreNotButtons() {
        show(ConnectorsLoadState.Loaded, connectors = listOf("Notion", "Linear"))
        listOf("Notion", "Linear").forEach {
            compose
                .onNodeWithText(it)
                .performScrollTo()
                .assertIsDisplayed()
                .assert(hasClickAction().not())
        }
    }

    @Test
    fun backGoesFromBuiltInToolsToConnectorsThenCloses() {
        show(ConnectorsLoadState.Loaded)
        compose.onNodeWithText(text(R.string.quick_actions_connectors)).assert(isHeading)
        compose.onNodeWithText(text(R.string.connectors_built_in_title)).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.connectors_built_in_title)).assert(isHeading)

        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.waitForIdle()
        assertEquals(0, closes)
        compose.onNodeWithText(text(R.string.quick_actions_connectors)).assert(isHeading)

        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.waitForIdle()
        assertEquals(1, closes)
    }
}
