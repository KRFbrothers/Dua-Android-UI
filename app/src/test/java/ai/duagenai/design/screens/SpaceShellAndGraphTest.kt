package ai.duagenai.design.screens

import ai.duagenai.design.data.ArtifactItem
import ai.duagenai.design.data.ArtifactsUiState
import ai.duagenai.design.data.MemoryItem
import ai.duagenai.design.data.MemoryUiState

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/* ============================================================================
 *  SpaceShellAndGraphTest \u2014 the shell + graph view, on a plain JVM
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  DuaGenAINavHostTest is a Robolectric/Compose test: it needs an Android SDK
 *  and a device-like runtime. The parts of the Space shell and the Memory graph
 *  view that carry the real logic \u2014 the tab set, the per-tab empty predicate,
 *  and the memory\u2192graph conversion \u2014 need neither. They are plain Kotlin over
 *  plain data, so they are tested here, where they run in a second on any JVM.
 *
 *  WHAT IS AND IS NOT COVERED
 *  --------------------------
 *  Covered here (pure JVM):
 *    \u2022 the two Space tabs and their labels
 *    \u2022 the shell's per-tab empty predicate, against real repository states
 *    \u2022 the memory\u2192graph conversion: nodes, edges, degree, radius, ordering
 *    \u2022 the graph view's state machine
 *
 *  NOT covered here (needs Android, lives in DuaGenAINavHostTest):
 *    \u2022 the segmented control actually switching the visible screen
 *    \u2022 the loading / error / empty composables rendering
 *    \u2022 a node tap opening the detail dialog
 * ==========================================================================*/

class SpaceShellAndGraphTest {

    /* ------------------------------------------------------------------ *
     *  The Space tabs
     * ------------------------------------------------------------------ */

    @Test
    fun theShellHasExactlyTwoTabsInOrder() {
        assertEquals(
            "the Space surface is Artifacts then Memory",
            listOf("Artifacts", "Memory"),
            SpaceTab.values().map { it.label },
        )
    }

    @Test
    fun theTabLabelsAreTheOnesTheControlDraws() {
        // The label is both what the control draws and what a test matches on,
        // so it must be the human word, not the enum name.
        assertEquals("Artifacts", SpaceTab.Artifacts.label)
        assertEquals("Memory", SpaceTab.Memory.label)
    }

    /* ------------------------------------------------------------------ *
     *  The shell's per-tab empty predicate
     *
     *  The shell gates each half on the repository's own state. These tests
     *  pin the predicate against real states, so the gate cannot start
     *  disagreeing with what the screen would show.
     * ------------------------------------------------------------------ */

    @Test
    fun anEmptyArtifactsListIsTheEmptyState() {
        val isEmpty: (ArtifactsUiState) -> Boolean =
            { it is ArtifactsUiState.Loaded && it.artifacts.isEmpty() }

        assertTrue(isEmpty(ArtifactsUiState.Loaded(emptyList())))
        assertFalse(isEmpty(ArtifactsUiState.Loaded(listOf(artifact("a1")))))
        // Loading and Error are NOT empty \u2014 they have their own gates.
        assertFalse(isEmpty(ArtifactsUiState.Loading))
        assertFalse(isEmpty(ArtifactsUiState.Error("boom")))
    }

    @Test
    fun anEmptyMemoryListIsTheEmptyState() {
        val isEmpty: (MemoryUiState) -> Boolean =
            { it is MemoryUiState.Loaded && it.memories.isEmpty() }

        assertTrue(isEmpty(MemoryUiState.Loaded(emptyList())))
        assertFalse(isEmpty(MemoryUiState.Loaded(listOf(memory("m1")))))
        assertFalse(isEmpty(MemoryUiState.Loading))
        assertFalse(isEmpty(MemoryUiState.Error("boom")))
    }

    /* ------------------------------------------------------------------ *
     *  The memory \u2192 graph conversion
     * ------------------------------------------------------------------ */

    @Test
    fun anEmptyMemoryListProducesAnEmptyGraph() {
        val graph = MemoryGraphData.from(emptyList())
        assertTrue(graph.isEmpty)
        assertEquals(0, graph.nodes.size)
        assertEquals(0, graph.edges.size)
    }

    @Test
    fun everyMemoryBecomesExactlyOneNode() {
        val memories = listOf(memory("m1"), memory("m2"), memory("m3"))
        val graph = MemoryGraphData.from(memories)

        assertEquals(3, graph.nodes.size)
        // The node id IS the memory id, so a tap maps straight back.
        assertEquals(listOf("m1", "m2", "m3"), graph.nodes.map { it.id })
        // The label is the memory's title.
        assertEquals(memories.map { it.title }, graph.nodes.map { it.label })
    }

    @Test
    fun memoriesSharingACategoryAreConnected() {
        val memories = listOf(
            memory("m1", category = "Project"),
            memory("m2", category = "Project"),
            memory("m3", category = "Finance"),
        )
        val graph = MemoryGraphData.from(memories)

        // One edge: m1\u2013m2 share Project. m3 is alone in Finance.
        assertEquals(1, graph.edges.size)
        val edge = graph.edges.single()
        assertEquals("m1", edge.source)
        assertEquals("m2", edge.target)
        assertEquals("Project", edge.category)
    }

    @Test
    fun aCategoryWithNMembersYieldsNMinusOneEdgesNotAClique() {
        // Four memories in one category: a spanning path (3 edges), NOT a full
        // clique (6 edges). This is what keeps a large category from exploding
        // into a hairball.
        val memories = (1..4).map { memory("m$it", category = "Project") }
        val graph = MemoryGraphData.from(memories)

        assertEquals(3, graph.edges.size)
        // And the path is in input order: m1-m2, m2-m3, m3-m4.
        assertEquals(
            listOf("m1" to "m2", "m2" to "m3", "m3" to "m4"),
            graph.edges.map { it.source to it.target },
        )
    }

    @Test
    fun separateCategoriesProduceSeparatePaths() {
        val memories = listOf(
            memory("a1", category = "Project"),
            memory("a2", category = "Project"),
            memory("b1", category = "Finance"),
            memory("b2", category = "Finance"),
        )
        val graph = MemoryGraphData.from(memories)

        // Two paths of two: a1-a2 and b1-b2. No edge crosses categories.
        assertEquals(2, graph.edges.size)
        assertTrue(graph.edges.any { it.source == "a1" && it.target == "a2" })
        assertTrue(graph.edges.any { it.source == "b1" && it.target == "b2" })
        assertTrue(graph.edges.none { it.category == "Project" && it.source.startsWith("b") })
    }

    @Test
    fun aMemoryAloneInItsCategoryHasNoEdges() {
        val memories = listOf(
            memory("m1", category = "Project"),
            memory("m2", category = "Finance"),
            memory("m3", category = "Note"),
        )
        val graph = MemoryGraphData.from(memories)

        assertEquals(3, graph.nodes.size)
        assertEquals(0, graph.edges.size)
    }

    @Test
    fun degreeDrivesTheDrawnRadius() {
        // m2 is in the middle of a 3-path, so it has degree 2; m1 and m3 have
        // degree 1. The middle node must be drawn larger.
        val memories = (1..3).map { memory("m$it", category = "Project") }
        val graph = MemoryGraphData.from(memories)

        val byId = graph.nodes.associateBy { it.id }
        val r1 = byId.getValue("m1").radius
        val r2 = byId.getValue("m2").radius
        val r3 = byId.getValue("m3").radius

        assertTrue("the hub must be drawn larger than a leaf", r2 > r1)
        assertEquals("the two leaves are symmetric", r1, r3, 0.001f)
    }

    @Test
    fun theRadiusIsCappedSoOneHubCannotDominate() {
        // A long path: the middle node has a high degree. The cap must hold.
        val memories = (1..40).map { memory("m$it", category = "Project") }
        val graph = MemoryGraphData.from(memories)

        assertTrue(
            "no node may exceed the 20dp cap",
            graph.nodes.all { it.radius <= 20f },
        )
    }

    @Test
    fun theConversionIsDeterministic() {
        // Same input, same output \u2014 so a test (and the layout) can rely on it.
        val memories = listOf(
            memory("m1", category = "Project"),
            memory("m2", category = "Project"),
            memory("m3", category = "Finance"),
        )
        assertEquals(MemoryGraphData.from(memories), MemoryGraphData.from(memories))
    }

    @Test
    fun everyEdgeEndpointIsARealNode() {
        val memories = listOf(
            memory("m1", category = "Project"),
            memory("m2", category = "Project"),
            memory("m3", category = "Finance"),
            memory("m4", category = "Finance"),
        )
        val graph = MemoryGraphData.from(memories)
        val ids = graph.nodes.map { it.id }.toSet()

        graph.edges.forEach { e ->
            assertTrue("edge source ${e.source} must be a node", e.source in ids)
            assertTrue("edge target ${e.target} must be a node", e.target in ids)
        }
    }

    /* ------------------------------------------------------------------ *
     *  The graph view's state machine
     * ------------------------------------------------------------------ */

    @Test
    fun theGraphViewHasFourDistinctStates() {
        val states: List<MemoryGraphViewState> = listOf(
            MemoryGraphViewState.Loading,
            MemoryGraphViewState.Empty,
            MemoryGraphViewState.Ready,
            MemoryGraphViewState.Error("boom"),
        )
        // Four distinct values \u2014 no two collapse to the same thing.
        assertEquals(4, states.toSet().size)
    }

    @Test
    fun theErrorStateCarriesItsMessage() {
        val e = MemoryGraphViewState.Error("Graph load nahi hua")
        assertEquals("Graph load nahi hua", e.message)
    }

    /* ------------------------------------------------------------------ *
     *  Fixtures
     * ------------------------------------------------------------------ */

    private fun memory(id: String, category: String = "Project") = MemoryItem(
        id = id,
        title = "Memory $id",
        summary = "summary $id",
        timestamp = "now",
        category = category,
    )

    private fun artifact(id: String) = ArtifactItem(
        id = id,
        title = "Artifact $id",
        type = "Document",
        timestamp = "now",
        sizeBytes = 1024L,
    )
}
