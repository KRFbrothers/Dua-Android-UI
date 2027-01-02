package ai.duagenai.design.core.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.model.AgentsTab
import ai.duagenai.design.core.model.visibleAgentsTabs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The app hides demo screens by default, and [DuaFeatures.showAllForTests]
 * brings them back for tests.
 */
class DuaFeaturesTest {
    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @Test
    fun everyPartIsHiddenByDefault() {
        assertFalse(DuaFeatures.mentionPickerEverywhere)
        assertFalse(DuaFeatures.agentKindBadge)
        assertTrue(DuaFeatures.websiteTile)
        assertTrue(DuaFeatures.slidesTile)
    }

    @Test
    fun slidesTileIsOnByDefaultAndResetsBack() {
        assertTrue(DuaFeatures.slidesTile)
        DuaFeatures.setSlidesTileForTests(false)
        assertFalse(DuaFeatures.slidesTile)
        assertTrue(DuaFeatures.websiteTile)
        DuaFeatures.showAllForTests()
        assertTrue(DuaFeatures.slidesTile)
        DuaFeatures.setSlidesTileForTests(false)
        DuaFeatures.resetForTests()
        assertTrue(DuaFeatures.slidesTile)
    }

    @Test
    fun websiteTileIsOnByDefaultAndResetsBack() {
        assertTrue(DuaFeatures.websiteTile)
        DuaFeatures.setWebsiteTileForTests(false)
        assertFalse(DuaFeatures.websiteTile)
        DuaFeatures.showAllForTests()
        assertTrue(DuaFeatures.websiteTile)
        DuaFeatures.resetForTests()
        assertTrue(DuaFeatures.websiteTile)
    }

    /** The Code and "Soon" rows were deleted (Dua-Duet audit group A); Computers moved to the dock (28 Dec 2026);
     * Tasks left on 22 Dec 2026 and came back on 2 Jan 2027. Next Actions, Schedule and Notifications joined on
     * 30 Dec 2026. */
    @Test
    fun sidebarHasItsRowsInOrder() {
        assertEquals(
            listOf(
                DrawerDestination.NewChat,
                DrawerDestination.Me,
                DrawerDestination.Tasks,
                DrawerDestination.NextActions,
                DrawerDestination.Schedule,
                DrawerDestination.Notifications,
                DrawerDestination.Make,
            ),
            DrawerDestination.entries,
        )
    }

    @Test
    fun showAllForTestsBringsEveryPartBack() {
        DuaFeatures.showAllForTests()
        assertTrue(DuaFeatures.mentionPickerEverywhere)
        DuaFeatures.resetForTests()
        assertFalse(DuaFeatures.mentionPickerEverywhere)
        assertTrue(DuaFeatures.websiteTile)
    }

    @Test
    fun `the Agent Teams tab is shown by default, hides with its flag, and resetForTests brings it back`() {
        assertTrue(DuaFeatures.agentTeamsTab)
        assertEquals(listOf(AgentsTab.Agents, AgentsTab.Teams, AgentsTab.Automations), visibleAgentsTabs())
        DuaFeatures.setAgentTeamsTabForTests(false)
        assertFalse(DuaFeatures.agentTeamsTab)
        assertEquals(listOf(AgentsTab.Agents, AgentsTab.Automations), visibleAgentsTabs())
        DuaFeatures.showAllForTests()
        assertTrue(DuaFeatures.agentTeamsTab)
        assertEquals(listOf(AgentsTab.Agents, AgentsTab.Teams, AgentsTab.Automations), visibleAgentsTabs())
        DuaFeatures.setAgentTeamsTabForTests(false)
        DuaFeatures.resetForTests()
        assertTrue(DuaFeatures.agentTeamsTab)
        assertEquals(listOf(AgentsTab.Agents, AgentsTab.Teams, AgentsTab.Automations), visibleAgentsTabs())
    }

    @Test
    fun `the Teamily Agents layout flags have their defaults, can be flipped, and reset back`() {
        assertFalse(DuaFeatures.agentKindBadge)

        DuaFeatures.setAgentKindBadgeForTests(true)
        assertTrue(DuaFeatures.agentKindBadge)

        DuaFeatures.resetForTests()
        assertFalse(DuaFeatures.agentKindBadge)

        DuaFeatures.showAllForTests()
        assertTrue(DuaFeatures.agentTeamsTab)
        assertTrue(DuaFeatures.agentKindBadge)

        DuaFeatures.resetForTests()
        assertTrue(DuaFeatures.agentTeamsTab)
        assertFalse(DuaFeatures.agentKindBadge)
        assertTrue(DuaFeatures.websiteTile)
    }
}
