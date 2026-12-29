package ai.duagenai.design.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Stored avatar keys use the enum name. Four shapes were renamed onto the
 * same polygon. The other names stay, so an old Cloud or Flower does not
 * get a new outline.
 */
class AgentSilhouetteTest {
    @Test
    fun `picker order keeps the polygons that were not renamed`() {
        assertEquals(
            listOf(
                "Circle",
                "Teardrop",
                "Tile",
                "Starburst",
                "Cloud",
                "Pebble",
                "Badge",
                "Clover",
                "Pill",
                "Triangle",
                "Hexagon",
                "Star",
                "Flower",
                "Diamond",
                "Sunburst",
            ),
            AgentSilhouette.entries.map { it.name },
        )
    }

    @Test
    fun `a key stored before the rename still resolves`() {
        assertEquals(AgentSilhouette.Teardrop, AgentSilhouette.fromKey("Drop"))
        assertEquals(AgentSilhouette.Starburst, AgentSilhouette.fromKey("Sparkle"))
        assertEquals(AgentSilhouette.Badge, AgentSilhouette.fromKey("Scallop"))
        assertEquals(AgentSilhouette.Pill, AgentSilhouette.fromKey("Bean"))
        assertEquals(AgentSilhouette.Cloud, AgentSilhouette.fromKey("Cloud"))
        assertEquals(AgentSilhouette.Flower, AgentSilhouette.fromKey("Flower"))
        assertEquals(AgentSilhouette.Tile, AgentSilhouette.fromKey("Tile"))
        assertEquals(AgentSilhouette.Triangle, AgentSilhouette.fromKey("Triangle"))
        assertEquals(AgentSilhouette.DEFAULT, AgentSilhouette.fromKey(null))
    }
}
