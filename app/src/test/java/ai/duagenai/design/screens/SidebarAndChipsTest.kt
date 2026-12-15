package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaFeatures
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertTextEquals
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.ui.DrawerDestination
import ai.duagenai.design.core.ui.DuaCollapsingHeaderState
import ai.duagenai.design.core.ui.DuaCollapsingLargeTitle
import ai.duagenai.design.core.ui.DuaCollapsingTopBar
import ai.duagenai.design.core.ui.SidebarDrawer
import ai.duagenai.design.core.ui.rememberDuaCollapsingHeaderState
import ai.duagenai.design.core.ui.touchTarget48
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.test.onAllNodesWithText
import org.junit.Assert.assertFalse
import ai.duagenai.design.core.common.circle

/**
 * Screen files that had no test of their own (audit M7): the drawer rows
 * and footer, the quick-action chips, and the two 48dp touch-target helpers
 * (AGENTS.md 6.13).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SidebarAndChipsTest {

    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun drawer(onSelect: (DrawerDestination) -> Unit = {}) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SidebarDrawer(
                    signedIn = true,
                    onSelect = onSelect,
                    onOpenProfile = {},
                    userName = "Asha",
                )
            }
        }
    }

    @Test
    fun `drawer lists the canvas rows and no history or search`() {
        drawer()
        compose.onNodeWithTag("drawer_title").assertTextEquals("Dua AI")
        listOf(
            "Code", "Tasks", "Make",
            "Library", "Images", "Videos", "Meetings",
        ).forEach { label ->
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(label))
            compose.onNodeWithText(label).assertExists()
        }
        compose.onNodeWithText("Friend groups").assertDoesNotExist()
        compose.onNodeWithText("HISTORY").assertDoesNotExist()
        compose.onNodeWithText("No conversations yet").assertDoesNotExist()
        compose.onNodeWithContentDescription("Search").assertDoesNotExist()
        compose.onNodeWithText("Me").assertDoesNotExist()
    }

    @Test
    fun `the footer avatar opens Me and the circle starts a new chat`() {
        val picked = mutableListOf<DrawerDestination>()
        drawer(onSelect = { picked += it })
        compose.onNodeWithText("A").assertExists()
        compose.onNodeWithContentDescription("Open Me").performClick()
        compose.onNodeWithContentDescription("Start a new chat").performClick()
        compose.waitForIdle()
        assertEquals(listOf(DrawerDestination.Me, DrawerDestination.NewChat), picked)
    }

    @Test
    fun `Code selects and a Soon row shows the snackbar without selecting`() {
        val picked = mutableListOf<DrawerDestination>()
        drawer(onSelect = { picked += it })
        compose.onNodeWithText("Code").performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Library"))
        compose.onNodeWithText("Library").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Jaldi aa raha hai", substring = true).assertExists()
        assertEquals(listOf(DrawerDestination.Code), picked)
    }

    @Test
    fun `touchTarget48 gives a 48dp tap box without changing the drawn size`() {
        compose.setContent {
            Box(Modifier.testTag("parent")) {
                Box(
                    Modifier
                        .touchTarget48(Modifier.testTag("tap").clickable {})
                        .size(20.dp),
                )
            }
        }
        // The parent still lays out the 20dp control...
        compose.onNodeWithTag("parent").assertWidthIsEqualTo(20.dp).assertHeightIsEqualTo(20.dp)
        // ...while the tappable node is at least 48 x 48.
        compose.onNodeWithTag("tap").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `collapsing header hides top-bar title at rest and promotes it on scroll`() {
        lateinit var state: DuaCollapsingHeaderState
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                state = rememberDuaCollapsingHeaderState()
                Column {
                    DuaCollapsingTopBar(title = "Agents", state = state) {
                        Text("Actions")
                    }
                    DuaCollapsingLargeTitle(title = "Agents", state = state)
                }
            }
        }
        compose.waitForIdle()

        assertFalse(state.showCollapsedTitle)
        assertEquals(1, compose.onAllNodesWithText("Agents").fetchSemanticsNodes().size)

        compose.runOnUiThread {
            state.nestedScrollConnection.onPreScroll(
                available = Offset(0f, -state.maxCollapsePx),
                source = NestedScrollSource.UserInput,
            )
        }
        compose.waitForIdle()

        assertTrue(state.showCollapsedTitle)
        assertEquals(1, compose.onAllNodesWithText("Agents").fetchSemanticsNodes().size)

        compose.runOnUiThread {
            state.nestedScrollConnection.onPostScroll(
                consumed = Offset.Zero,
                available = Offset(0f, state.maxCollapsePx),
                source = NestedScrollSource.UserInput,
            )
        }
        compose.waitForIdle()

        assertFalse(state.showCollapsedTitle)
        assertEquals(1, compose.onAllNodesWithText("Agents").fetchSemanticsNodes().size)
    }
}
