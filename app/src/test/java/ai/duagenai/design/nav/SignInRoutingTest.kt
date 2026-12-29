package ai.duagenai.design.nav

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.TaskAttention
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Verifies sign-in CTAs across feature entries route directly to [DuaNavKey.Login] and pop back. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SignInRoutingTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun resetSession() {
        TokenStore.token = null
        TaskAttention.clear()
    }

    @After
    fun cleanUp() {
        TokenStore.token = null
        TaskAttention.clear()
    }

    @Test
    fun everythingHubSignInRoutesDirectlyToLogin() {
        val backStack = NavBackStack<NavKey>(DuaNavKey.Hub)
        compose.setContent { DuaGenAINavHost(backStack = backStack) }
        compose.waitForIdle()

        compose.onNodeWithTag("everything_hub_signed_out_card").assertExists()
        compose
            .onNodeWithTag("everything_hub_sign_in_button")
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertEquals(DuaNavKey.Login, backStack.last())
        compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        assertEquals(DuaNavKey.Hub, backStack.last())
    }

    @Test
    fun allTasksSignInRoutesDirectlyToLogin() {
        val backStack = NavBackStack<NavKey>(DuaNavKey.Tasks)
        compose.setContent { DuaGenAINavHost(backStack = backStack) }
        compose.waitForIdle()

        compose.onNodeWithTag("tasks_signed_out").assertExists()
        compose.onNodeWithTag("tasks_sign_in_button").performClick()
        compose.waitForIdle()

        assertEquals(DuaNavKey.Login, backStack.last())
        compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        assertEquals(DuaNavKey.Tasks, backStack.last())
    }

    @Test
    fun settingsSignInRowRoutesDirectlyToLogin() {
        val backStack = NavBackStack<NavKey>(DuaNavKey.Settings)
        compose.setContent { DuaGenAINavHost(backStack = backStack) }
        compose.waitForIdle()

        compose.onNodeWithTag("settings_sign_in_row").assertExists()
        compose.onNodeWithTag("settings_token_login_row").assertDoesNotExist()
        compose
            .onNodeWithTag("settings_sign_in_row")
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertEquals(DuaNavKey.Login, backStack.last())
    }

    @Test
    fun computersSignInRoutesDirectlyToLogin() {
        val backStack = NavBackStack<NavKey>(DuaNavKey.Computers)
        compose.setContent { DuaGenAINavHost(backStack = backStack) }
        compose.waitForIdle()

        compose.onNodeWithText("Sign in").performClick()
        compose.waitForIdle()

        assertEquals(DuaNavKey.Login, backStack.last())
    }
}
