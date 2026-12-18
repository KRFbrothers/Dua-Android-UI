package ai.duagenai.design.core.ui

import ai.duagenai.design.feature.agents.ui.AgentsTab
import ai.duagenai.design.feature.agents.ui.visibleAgentsTabs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ai.duagenai.design.core.common.DuaFeatures

/**
 * The app hides demo screens by default, and [DuaFeatures.showAllForTests]
 * brings them back for tests.
 */
class DuaFeaturesTest {

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @Test
    fun everyPartIsHiddenByDefault() {
        assertFalse(DuaFeatures.code)
        assertFalse(DuaFeatures.soonRows)
        assertFalse(DuaFeatures.demoCreateTiles)
        assertFalse(DuaFeatures.agentMailApiSites)
        assertFalse(DuaFeatures.demoConnectors)
        assertFalse(DuaFeatures.channels)
        assertFalse(DuaFeatures.storage)
        assertFalse(DuaFeatures.noEffectSettings)
        assertFalse(DuaFeatures.socialProfile)
        assertFalse(DuaFeatures.profilePlanPill)
        assertFalse(DuaFeatures.runtimeSandbox)
        assertFalse(DuaFeatures.engineToolSwitches)
        assertFalse(DuaFeatures.skillConfigMcp)
        assertFalse(DuaFeatures.mcpToggle)
        assertFalse(DuaFeatures.mentionPickerEverywhere)
        assertFalse(DuaFeatures.briefRows)
        assertFalse(DuaFeatures.homeSuggests)
        assertFalse(DuaFeatures.agentConnectorsRow)
        assertFalse(DuaFeatures.createGroup)
        assertTrue(DuaFeatures.websiteTile)
        assertTrue(DuaFeatures.slidesTile)
    }

    @Test
    fun slidesTileIsOnByDefaultAndResetsBack() {
        assertTrue(DuaFeatures.slidesTile)
        assertFalse(DuaFeatures.demoCreateTiles)
        DuaFeatures.setSlidesTileForTests(false)
        assertFalse(DuaFeatures.slidesTile)
        assertTrue(DuaFeatures.websiteTile)
        DuaFeatures.showAllForTests()
        assertTrue(DuaFeatures.slidesTile)
        DuaFeatures.setSlidesTileForTests(false)
        DuaFeatures.resetForTests()
        assertTrue(DuaFeatures.slidesTile)
        assertFalse(DuaFeatures.demoCreateTiles)
    }

    @Test
    fun websiteTileStaysOnWhileDemoTilesStayHidden() {
        assertTrue(DuaFeatures.websiteTile)
        assertFalse(DuaFeatures.demoCreateTiles)
        DuaFeatures.setWebsiteTileForTests(false)
        assertFalse(DuaFeatures.websiteTile)
        DuaFeatures.showAllForTests()
        assertTrue(DuaFeatures.websiteTile)
        assertTrue(DuaFeatures.demoCreateTiles)
        DuaFeatures.resetForTests()
        assertTrue(DuaFeatures.websiteTile)
        assertFalse(DuaFeatures.demoCreateTiles)
    }

    @Test
    fun sidebarShowsTasksMakeAndComputersByDefault() {
        val rows = DrawerDestination.entries
            .filter { it != DrawerDestination.NewChat && it != DrawerDestination.Me }
            .filter(::isDrawerRowShown)
        assertEquals(listOf(DrawerDestination.Tasks, DrawerDestination.Make, DrawerDestination.Computer), rows)
    }

    @Test
    fun showAllForTestsBringsEveryPartBack() {
        DuaFeatures.showAllForTests()
        assertTrue(DrawerDestination.entries.all(::isDrawerRowShown))
        assertTrue(DuaFeatures.briefRows)
        assertTrue(DuaFeatures.homeSuggests)
        assertTrue(DuaFeatures.profilePlanPill)
        assertTrue(DuaFeatures.runtimeSandbox)
        assertTrue(DuaFeatures.engineToolSwitches)
        assertTrue(DuaFeatures.skillConfigMcp)
        assertTrue(DuaFeatures.mentionPickerEverywhere)
        DuaFeatures.resetForTests()
        assertFalse(DuaFeatures.briefRows)
        assertFalse(DuaFeatures.homeSuggests)
        assertFalse(DuaFeatures.profilePlanPill)
        assertFalse(DuaFeatures.runtimeSandbox)
        assertFalse(DuaFeatures.engineToolSwitches)
        assertFalse(DuaFeatures.skillConfigMcp)
        assertFalse(DuaFeatures.mentionPickerEverywhere)
        assertTrue(DuaFeatures.websiteTile)
        assertFalse(DuaFeatures.demoCreateTiles)
    }

    @Test
    fun `the fake connectors row and the New Group entry are hidden by default`() {
        assertFalse(DuaFeatures.agentConnectorsRow)
        assertFalse(DuaFeatures.createGroup)
        DuaFeatures.showAllForTests()
        assertTrue(DuaFeatures.agentConnectorsRow)
        assertTrue(DuaFeatures.createGroup)
        DuaFeatures.resetForTests()
        assertFalse(DuaFeatures.agentConnectorsRow)
        assertFalse(DuaFeatures.createGroup)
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
        assertTrue(DuaFeatures.agentsInlineSearch)
        assertTrue(DuaFeatures.agentsCatalogInline)
        assertFalse(DuaFeatures.agentKindBadge)

        DuaFeatures.setAgentsInlineSearchForTests(false)
        DuaFeatures.setAgentsCatalogInlineForTests(false)
        DuaFeatures.setAgentKindBadgeForTests(true)
        assertFalse(DuaFeatures.agentsInlineSearch)
        assertFalse(DuaFeatures.agentsCatalogInline)
        assertTrue(DuaFeatures.agentKindBadge)

        DuaFeatures.resetForTests()
        assertTrue(DuaFeatures.agentsInlineSearch)
        assertTrue(DuaFeatures.agentsCatalogInline)
        assertFalse(DuaFeatures.agentKindBadge)

        DuaFeatures.showAllForTests()
        assertTrue(DuaFeatures.agentTeamsTab)
        assertTrue(DuaFeatures.agentsInlineSearch)
        assertTrue(DuaFeatures.agentsCatalogInline)
        assertTrue(DuaFeatures.agentKindBadge)

        DuaFeatures.resetForTests()
        assertTrue(DuaFeatures.agentTeamsTab)
        assertFalse(DuaFeatures.agentKindBadge)
        assertTrue(DuaFeatures.websiteTile)
    }
}
