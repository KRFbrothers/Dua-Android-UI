package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Settings groups, the search over them and the delete dialog. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SettingsGroupsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @After
    fun clearToken() {
        TokenStore.token = null
    }

    private fun openSearch(query: String) {
        compose.onNodeWithTag("settings_header_search_button").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("settings_search_input").performTextInput(query)
        compose.waitForIdle()
    }

    @Test
    fun eachGroupIsACardAndSearchFiltersThem() {
        TokenStore.token = "session-token"
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { SettingsScreen(onReplayOnboarding = {}) }
        }
        compose.waitForIdle()
        val groups = listOf("general", "aiagentsetup", "app", "account").map { "settings_group_$it" }
        groups.forEach { compose.onNodeWithTag(it).assertExists() }

        openSearch("appear")
        compose.onNodeWithTag("settings_group_general").assertExists()
        compose.onNodeWithText("Appearance").assertExists()
        compose.onNodeWithTag("settings_profile_card").assertDoesNotExist()
        groups.drop(1).forEach { compose.onNodeWithTag(it).assertDoesNotExist() }
    }

    /** Android drops a string's outer spaces unless it is quoted, which glued the preview's words together. */
    @Test
    fun theAppearancePreviewKeepsTheSpacesAroundItsCode() {
        assertEquals(" ", compose.activity.getString(R.string.appearance_preview_reply_before).takeLast(1))
        assertEquals(" ", compose.activity.getString(R.string.appearance_preview_reply_after).take(1))
    }

    @Test
    fun chooseAgentsAutomaticallyIsASwitchThatStartsOn() {
        val asked = mutableListOf<Boolean>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { SettingsScreen(onToggleAutoAgent = { asked += it }) }
        }
        compose.waitForIdle()
        compose
            .onNodeWithText("Choose agents automatically")
            .performScrollTo()
            .assertIsOn()
            .performClick()
        compose.waitForIdle()
        assertEquals(listOf(false), asked)
    }

    @Test
    fun searchFindsTheAccountRowsAndSaysWhenNothingMatches() {
        TokenStore.token = "session-token"
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { SettingsScreen(displayName = "Asha Rao") }
        }
        compose.waitForIdle()
        openSearch("delete")
        compose.onNodeWithTag("settings_delete_account_row").assertExists()
        compose.onNodeWithTag("settings_sign_out_row").assertDoesNotExist()

        compose.onNodeWithTag("settings_search_clear").performClick()
        compose.onNodeWithTag("settings_search_input").performTextInput("wifi")
        compose.waitForIdle()
        compose.onNodeWithText("Nothing found").assertExists()

        // Back closes the search and brings every row back.
        compose.onNodeWithTag("settings_back_button").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("settings_search_input").assertDoesNotExist()
        compose.onNodeWithTag("settings_profile_card").assertExists()
        compose.onNodeWithTag("settings_sign_out_row").assertExists()
    }

    @Test
    fun aSignedInAccountWithNoNameIsAskedForOne() {
        TokenStore.token = "session-token"
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { SettingsScreen() }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Add your name").assertExists()
        compose.onNodeWithText("Not signed in").assertDoesNotExist()

        compose.runOnIdle { TokenStore.token = null }
        compose.waitForIdle()
        compose.onNodeWithText("Not signed in").assertExists()
        compose.onNodeWithTag("settings_delete_account_row").assertDoesNotExist()
    }

    @Test
    fun deletingAsksForTheWordsStaysOpenAndShowsWhyItFailed() {
        var deleting by mutableStateOf(false)
        var error by mutableStateOf<String?>(null)
        var deletes = 0
        var dismissals = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                // The dialog without its window: a text field in a dialog window never goes idle here.
                DeleteAccountDialogHost(
                    deleting = deleting,
                    error = error,
                    onClearError = { error = null },
                    onConfirm = {
                        deletes++
                        deleting = true
                    },
                    onDismiss = { dismissals++ },
                ) { title, text, confirmButton, dismissButton ->
                    Column {
                        title()
                        text()
                        confirmButton()
                        dismissButton()
                    }
                }
            }
        }
        compose.waitForIdle()
        val confirm = compose.onNodeWithTag("delete_account_confirm_button")
        confirm.assertIsNotEnabled()

        compose.onNodeWithTag("delete_account_confirm_field").performTextInput("DELETE MY ACCOUNT")
        compose.waitForIdle()
        confirm.assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(1, deletes)
        compose.onNodeWithText("Deleting…").assertExists()
        confirm.assertIsNotEnabled()

        compose.runOnIdle {
            deleting = false
            error = "Could not delete account."
        }
        compose.waitForIdle()
        compose.onNodeWithText("Could not delete account.").assertExists()
        confirm.assertIsEnabled()
        assertEquals(0, dismissals)
    }
}
