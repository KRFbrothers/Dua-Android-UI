package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaFeatures
import ai.duagenai.design.data.ApiConfig
import ai.duagenai.design.data.HttpTransport
import ai.duagenai.design.data.JsonHttpClient
import ai.duagenai.design.data.RemoteInvitesDataSource
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The owner's friend circle dialog. The join-with-invite mode of the sign-in
 * dialog is covered by FriendInvitesTest at the data layer: its text fields keep
 * Robolectric from going idle (see DuaGenAINavHostTest.profileScreenHasIdentityRowsAndNoSignIn).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FriendCircleUiTest {

    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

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

    @Test
    fun `the owner sees members and gets a new code to share`() {
        val server = HttpTransport { method, _, _, _ ->
            if (method == "POST") {
                """{"code":"DUA-7K3P-QX9M","invite":{"id":"inv-2","createdAt":"2026-12-01T00:00:00Z","expiresAt":"2026-12-08T00:00:00Z","status":"active"}}"""
            } else {
                """{"limit":20,"invites":[],"members":[{"userId":"user-1","email":"friend@example.com","joinedAt":"2026-12-01T00:00:00Z"}]}"""
            }
        }
        val invites = RemoteInvitesDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                FriendCircleDialog(invitesDataSource = invites, onDismiss = {})
            }
        }

        compose.waitUntil(5_000) { compose.onAllNodesWithTextExists("friend@example.com") }
        compose.onNodeWithText("Members 1 of 20").assertExists()
        compose.onNodeWithTag("friend_circle_create").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextExists("DUA-7K3P-QX9M") }
        compose.onNodeWithText("Share").assertExists()
    }

    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithTextExists(text: String): Boolean =
        onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().isNotEmpty()
}
