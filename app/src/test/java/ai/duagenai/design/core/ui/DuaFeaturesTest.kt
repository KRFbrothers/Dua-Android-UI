package ai.duagenai.design.core.ui

import ai.duagenai.design.feature.agents.visibleAgentsTabs
import ai.duagenai.design.feature.agents.AgentsTab
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.FRIEND_GROUP_AGENT_ID
import ai.duagenai.design.feature.home.HomeFilter
import ai.duagenai.design.feature.home.visibleHomeConversations
import ai.duagenai.design.feature.home.visibleHomeFilters
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The app hides the demo screens and the friend circle by default (owner
 * decision, 14 Dec 2026), and [DuaFeatures.showAllForTests] brings every one back.
 */
class DuaFeaturesTest {

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    private val chats = listOf(
        ConversationItem(id = "agent", title = "Research notes", agentId = "writer-agent"),
        ConversationItem(id = "group", title = "Family", agentId = FRIEND_GROUP_AGENT_ID),
        ConversationItem(id = "dm", title = "Sara", agentId = "", kind = "dm"),
    )

    @Test
    fun everyPartIsHiddenByDefault() {
        assertFalse(DuaFeatures.friends)
        assertFalse(DuaFeatures.code)
        assertFalse(DuaFeatures.computers)
        assertFalse(DuaFeatures.soonRows)
        assertFalse(DuaFeatures.meetings)
        assertFalse(DuaFeatures.demoCreateTiles)
        assertFalse(DuaFeatures.agentMailApiSites)
        assertFalse(DuaFeatures.demoConnectors)
        assertFalse(DuaFeatures.channels)
        assertFalse(DuaFeatures.storage)
        assertFalse(DuaFeatures.noEffectSettings)
        assertFalse(DuaFeatures.socialProfile)
        assertFalse(DuaFeatures.mcpToggle)
        assertFalse(DuaFeatures.briefRows)
        assertFalse(DuaFeatures.homeSuggests)
        assertFalse(DuaFeatures.discoverTab)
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
    fun sidebarShowsOnlyTasksAndMakeByDefault() {
        val rows = DrawerDestination.entries
            .filter { it != DrawerDestination.NewChat && it != DrawerDestination.Me }
            .filter(::isDrawerRowShown)
        assertEquals(listOf(DrawerDestination.Tasks, DrawerDestination.Make), rows)
    }

    @Test
    fun chatsHideGroupsFilterAndFriendRowsByDefault() {
        assertFalse(HomeFilter.Groups in visibleHomeFilters())
        assertEquals(listOf("agent"), visibleHomeConversations(chats, "", HomeFilter.All).map { it.id })
    }

    @Test
    fun showAllForTestsBringsEveryPartBack() {
        DuaFeatures.showAllForTests()
        assertTrue(DrawerDestination.entries.all(::isDrawerRowShown))
        assertTrue(HomeFilter.Groups in visibleHomeFilters())
        assertEquals(
            listOf("agent", "group", "dm"),
            visibleHomeConversations(chats, "", HomeFilter.All).map { it.id },
        )
        assertTrue(DuaFeatures.briefRows)
        assertTrue(DuaFeatures.homeSuggests)
        assertTrue(DuaFeatures.discoverTab)
        DuaFeatures.resetForTests()
        assertFalse(DuaFeatures.friends)
        assertFalse(DuaFeatures.briefRows)
        assertFalse(DuaFeatures.homeSuggests)
        assertFalse(DuaFeatures.discoverTab)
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
        assertFalse(DuaFeatures.friends)
        assertTrue(DuaFeatures.websiteTile)
    }
}
