package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.BuildConfig
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Settings top row, profile card and Sign in row. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SettingsDuetHeaderTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var backs = 0
    private var profiles = 0
    private var logins = 0

    @After
    fun clearToken() {
        TokenStore.token = null
    }

    private fun screen() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SettingsScreen(
                    displayName = "Asha Rao",
                    onBack = { backs++ },
                    onOpenProfile = { profiles++ },
                    onOpenLogin = { logins++ },
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun theTopRowHasBackTheTitleAndSearch() {
        screen()
        compose.onNodeWithText("Settings").assertExists()
        compose.onNodeWithTag("settings_back_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, backs)

        compose.onNodeWithTag("settings_header_search_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun theProfileCardOpensProfileAndTheAppVersionIsShown() {
        screen()
        compose.onNodeWithText("Dua · Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})").assertExists()
        compose.onNodeWithTag("settings_profile_card").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, profiles)
    }

    @Test
    fun signedOutShowsOneSignInRowOpeningLoginAndNoTokenLoginRowEverShows() {
        TokenStore.token = null
        screen()
        compose.onNodeWithTag("settings_sign_in_row").assertExists()
        compose.onNodeWithTag("settings_token_login_row").assertDoesNotExist()
        compose.onNodeWithTag("settings_sign_in_row").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, logins)

        compose.runOnIdle { TokenStore.token = "session-token" }
        compose.waitForIdle()
        compose.onNodeWithTag("settings_sign_in_row").assertDoesNotExist()
        compose.onNodeWithTag("settings_sign_out_row").assertExists()
        compose.onNodeWithTag("settings_token_login_row").assertDoesNotExist()
        compose.onNodeWithText("Token Login").assertDoesNotExist()
    }
}
