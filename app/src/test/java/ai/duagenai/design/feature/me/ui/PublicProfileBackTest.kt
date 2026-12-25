package ai.duagenai.design.feature.me.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Assert.assertEquals
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Me opens on top of another screen, so it has its own Back button. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class PublicProfileBackTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun backLeavesMe() {
        var backs = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { PublicProfileScreen(onOpenSettings = {}, onBack = { backs++ }) }
        }
        compose.onNodeWithTag("me_back").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, backs)
    }

    /** Owner decision 25 Dec 2026: Me says what the app can do and no longer lists the agents. */
    @Test
    fun meSaysWhatTheAppCanDo() {
        compose.setContent {
            DuaGenAITheme(darkTheme = true) { PublicProfileScreen(onOpenSettings = {}, displayName = "Test User") }
        }
        listOf(
            "What you can do",
            "Ask anything",
            "Talk by voice",
            "Make pages, docs and slides",
            "Keep memories",
            "Schedule work",
            "Create your own agents"
        ).forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        compose.onNodeWithText("Agents").assertDoesNotExist()
    }
}
