package ai.duagenai.design.nav

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.InMemoryConversationsDataSource
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.HomeTab
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.feature.home.ui.homeDockTag
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * UI tests for session-expiry snackbar recovery and direct Login navigation from [DuaGenAINavHost].
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SessionExpiryRecoveryTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        ApiConfig.overrideBaseUrl = "https://api.example"
        TokenStore.clear()
    }

    @After
    fun tearDown() {
        TokenStore.clear()
        ApiConfig.overrideBaseUrl = null
    }

    private class AuthFailingConversationsDataSource :
        ConversationsDataSource by InMemoryConversationsDataSource() {
        override suspend fun fetch(): List<ConversationItem> =
            throw ApiError(status = 401, retryable = false, userMessage = "Conversations: sign-in required.")

        override suspend fun fetch(query: String?): List<ConversationItem> = fetch()
    }

    @Test
    fun sessionExpiredDisplaysSnackbarAndSignInNavigatesToLogin() {
        val backStack = NavBackStack<NavKey>(DuaNavKey.Home)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaGenAINavHost(backStack = backStack)
            }
        }
        compose.waitForIdle()

        TokenStore.token = "expired-access"
        TokenStore.rememberRefreshToken("expired-refresh")
        val refusedTransport =
            HttpTransport { _, _, _, _ ->
                throw HttpStatusException(401, """{"error":"Session expired"}""")
            }
        assertNull(runBlocking { TokenStore.refreshSession("expired-access", refusedTransport) })

        compose.waitUntil(timeoutMillis = 5_000) {
            compose
                .onAllNodes(
                    androidx.compose.ui.test
                        .hasText("Your session expired. Sign in again to continue."),
                ).fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithText("Your session expired. Sign in again to continue.").assertIsDisplayed()
        compose.onNodeWithTag("session_expired_sign_in").assertIsDisplayed().performClick()
        compose.waitForIdle()

        assertEquals(DuaNavKey.Login, backStack.lastOrNull())
        assertEquals(1, backStack.count { it == DuaNavKey.Login })
    }

    @Test
    fun openSignInPushesLoginWithSingleTopInsteadOfSettings() {
        val backStack = NavBackStack<NavKey>(DuaNavKey.Home)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaGenAINavHost(
                    backStack = backStack,
                    conversationsRepositoryOverride = ConversationsRepository(AuthFailingConversationsDataSource()),
                )
            }
        }
        compose.waitForIdle()

        // Switch to Agents chats tab so the auth error card with Sign in is visible.
        compose.onNodeWithTag(homeDockTag(HomeTab.Chats)).performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Sign in").assertIsDisplayed().performClick()
        compose.waitForIdle()

        assertEquals(DuaNavKey.Login, backStack.lastOrNull())
        assertEquals(0, backStack.count { it == DuaNavKey.Settings })

        // Verify singleTop prevents stacking a duplicate Login destination when already on Login.
        TokenStore.token = "expired-access"
        TokenStore.rememberRefreshToken("expired-refresh")
        val refusedTransport =
            HttpTransport { _, _, _, _ ->
                throw HttpStatusException(403, """{"error":"Forbidden"}""")
            }
        assertNull(runBlocking { TokenStore.refreshSession("expired-access", refusedTransport) })

        compose.waitUntil(timeoutMillis = 5_000) {
            compose
                .onAllNodes(
                    androidx.compose.ui.test
                        .hasTestTag("session_expired_sign_in"),
                ).fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithTag("session_expired_sign_in").performClick()
        compose.waitForIdle()

        assertEquals(DuaNavKey.Login, backStack.lastOrNull())
        assertEquals(1, backStack.count { it == DuaNavKey.Login })
    }
}
