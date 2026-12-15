package ai.duagenai.design.core.ui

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
        assertTrue(DuaFeatures.websiteTile)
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
    fun showAllForTestsBringsEveryPartBack() {
        DuaFeatures.showAllForTests()
        assertTrue(DrawerDestination.entries.all(::isDrawerRowShown))
        assertTrue(DuaFeatures.briefRows)
        assertTrue(DuaFeatures.homeSuggests)
        DuaFeatures.resetForTests()
        assertFalse(DuaFeatures.briefRows)
        assertFalse(DuaFeatures.homeSuggests)
        assertTrue(DuaFeatures.websiteTile)
        assertFalse(DuaFeatures.demoCreateTiles)
    }
}
