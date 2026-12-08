package ai.duagenai.design.screens

import ai.duagenai.design.data.MemoryItem

/* ============================================================================
 *  Space \u2014 the pure models
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  The Space shell and the Memory graph view each carry a small amount of real
 *  logic that has nothing to do with Compose: the tab set, the memory\u2192graph
 *  conversion, and the graph view's state machine. Keeping that logic in the
 *  same file as the composables would drag a Compose dependency into any test
 *  that wants to check it \u2014 and Compose needs an Android runtime.
 *
 *  So the pure parts live here, with NO Compose import, and the composables
 *  import them. That is what lets [SpaceShellAndGraphTest] verify the tab set,
 *  the conversion and the state machine on a plain JVM, in a second, the same
 *  way the repositories are verified.
 *
 *  This mirrors the existing split: [MemoryItem] / [MemoryUiState] already live
 *  in the pure `MemoryRepository.kt`, not in the screen.
 * ==========================================================================*/

/**
 * The two halves of the Space surface.
 *
 * [label] is what the segmented control draws AND what a test matches on, so
 * the two can never drift.
 */
enum class SpaceTab(val label: String) {
    Artifacts("Artifacts"),
    Memory("Memory"),
}

/**
 * One node of the memory graph.
 *
 * [id] is the memory's own id, so a tap can be mapped straight back to the
 * [MemoryItem] it came from \u2014 no parallel id space to keep in sync.
 */
data class MemoryGraphNode(
    val id: String,
    val label: String,
    val category: String,
    /** Drawn radius. Higher-degree nodes are drawn larger, as the engine expects. */
    val radius: Float,
)

/** One edge: two memory ids that share a category. */
data class MemoryGraphEdge(
    val source: String,
    val target: String,
    /** The category the two share \u2014 kept so the edge is explainable, not anonymous. */
    val category: String,
)

/** The whole graph, ready to hand to the engine. */
data class MemoryGraphData(
    val nodes: List<MemoryGraphNode>,
    val edges: List<MemoryGraphEdge>,
) {
    val isEmpty: Boolean get() = nodes.isEmpty()

    companion object {
        /**
         * Builds the graph from [memories].
         *
         * Nodes: one per memory, labelled with its title, sized by degree.
         * Edges: one per pair of memories sharing a category.
         *
         * The pair loop is O(n\u00b2) in the worst case, which is fine for the sizes
         * this screen shows (tens of memories). It is written to be obviously
         * correct rather than clever: group by category, then connect every
         * member of a group to the next one, which yields a spanning path per
         * category instead of a full clique \u2014 n-1 edges per group rather than
         * n\u00b7(n-1)/2, so a large category does not explode into a hairball.
         */
        fun from(memories: List<MemoryItem>): MemoryGraphData {
            if (memories.isEmpty()) return MemoryGraphData(emptyList(), emptyList())

            // Group ids by category, preserving the input order so the layout is
            // deterministic across runs (a test can rely on it).
            val byCategory = LinkedHashMap<String, MutableList<String>>()
            memories.forEach { m ->
                byCategory.getOrPut(m.category) { mutableListOf() }.add(m.id)
            }

            // A spanning path per category: connect each member to the next.
            val edges = ArrayList<MemoryGraphEdge>()
            byCategory.forEach { (category, ids) ->
                for (i in 0 until ids.size - 1) {
                    edges += MemoryGraphEdge(source = ids[i], target = ids[i + 1], category = category)
                }
            }

            // Degree drives the drawn radius, so hubs read as hubs.
            val degree = HashMap<String, Int>()
            edges.forEach { e ->
                degree[e.source] = (degree[e.source] ?: 0) + 1
                degree[e.target] = (degree[e.target] ?: 0) + 1
            }

            val nodes = memories.map { m ->
                val d = degree[m.id] ?: 0
                MemoryGraphNode(
                    id = m.id,
                    label = m.title,
                    category = m.category,
                    // 8dp base, +2 per connection, capped so one hub cannot
                    // dominate the canvas.
                    radius = (8f + d * 2f).coerceAtMost(20f),
                )
            }

            return MemoryGraphData(nodes = nodes, edges = edges)
        }
    }
}

/** The graph view's own state machine \u2014 separate from the list's. */
sealed interface MemoryGraphViewState {
    /** The engine is booting or the layout is still running. */
    object Loading : MemoryGraphViewState

    /** There is nothing to draw. */
    object Empty : MemoryGraphViewState

    /** The engine failed. [message] is shown with Retry. */
    data class Error(val message: String) : MemoryGraphViewState

    /** The graph is ready to draw. */
    object Ready : MemoryGraphViewState
}
