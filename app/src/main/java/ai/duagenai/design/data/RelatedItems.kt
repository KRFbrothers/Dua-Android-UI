package ai.duagenai.design.data

import org.json.JSONArray
import org.json.JSONObject

/* ============================================================================
 *  Related items — the ONE place the artifact<->memory relationship lives
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  An artifact and a memory are related when they share a TAG. That is the only
 *  relationship the data actually supports: an artifact carries `tags`, a
 *  memory carries a `category` plus its own `tags`, and two items are related
 *  when those key sets intersect.
 *
 *  The rule is written ONCE, here, as a pure function over plain data. Both
 *  screens call it; neither re-implements it. That is what stops the two
 *  directions from drifting — "which memories belong to this artifact" and
 *  "which artifacts belong to this memory" are the same intersection, read from
 *  opposite ends, so they cannot disagree.
 *
 *  WHY IT IS PURE
 *  --------------
 *  No Compose, no Android, no repository. That is what lets
 *  [RelatedItemsTest] verify the mapping — both directions, the empty case, and
 *  the case-sensitivity rules — on a plain JVM in a second, the same way the
 *  repositories and the graph conversion are verified.
 *
 *  MATCHING RULES (deliberate, and tested)
 *  ---------------------------------------
 *    • case-insensitive: "Project" and "project" are the same tag
 *    • whitespace-trimmed: " Finance " is "Finance"
 *    • blank keys are ignored: an empty tag relates to nothing, rather than
 *      matching every other item that also has an empty tag
 *    • a memory's key set is its `category` PLUS its `tags`, so a memory that
 *      only has a category still relates to an artifact tagged with it
 * ==========================================================================*/

/**
 * Reads a string array from [o] under [key], tolerantly.
 *
 * Returns an empty list when the key is absent, null, or not an array — an item
 * with no tags is a real state, not an error. Non-string entries are skipped
 * rather than throwing, so one malformed tag cannot fail the whole list load.
 */
fun parseTags(o: JSONObject, key: String = "tags"): List<String> {
    val array: JSONArray = o.optJSONArray(key) ?: return emptyList()
    val out = ArrayList<String>(array.length())
    for (i in 0 until array.length()) {
        val raw = array.optString(i, "")
        if (raw.isNotBlank()) out += raw.trim()
    }
    return out
}

/**
 * The artifact<->memory relationship.
 *
 * Every function is a pure read over the two lists it is given; nothing is
 * cached and nothing is mutated, so a caller can pass the repository's current
 * list on every recomposition without a stale copy.
 */
object RelatedItems {

    /**
     * The keys [artifact] and [memory] share, normalised.
     *
     * This is the single definition of "related": both directions below are
     * built on it, so they can never disagree about whether a pair is related.
     */
    fun sharedKeys(artifact: ArtifactItem, memory: MemoryItem): List<String> {
        val artifactKeys = artifact.tags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        if (artifactKeys.isEmpty()) return emptyList()
        // A memory's keys are its category AND its own tags: a memory that only
        // carries a category still relates to an artifact tagged with it.
        val memoryKeys = (memory.tags + memory.category)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
        if (memoryKeys.isEmpty()) return emptyList()
        // Preserve the artifact's own tag order, so the result is deterministic
        // and a test can rely on it.
        return artifact.tags
            .map { it.trim() }
            .filter { it.lowercase() in memoryKeys }
            .distinctBy { it.lowercase() }
    }

    /** True when the two items share at least one key. */
    fun areRelated(artifact: ArtifactItem, memory: MemoryItem): Boolean =
        sharedKeys(artifact, memory).isNotEmpty()

    /**
     * The memories related to [artifact], in the order [memories] was given.
     *
     * Order is the caller's list order (the repository's), not a re-sort, so the
     * related list reads in the same order as the Memory screen itself.
     */
    fun memoriesFor(artifact: ArtifactItem, memories: List<MemoryItem>): List<MemoryItem> =
        memories.filter { areRelated(artifact, it) }

    /**
     * The artifacts related to [memory], in the order [artifacts] was given.
     *
     * The exact inverse of [memoriesFor]: for any pair, the artifact appears in
     * `artifactsFor(memory)` if and only if the memory appears in
     * `memoriesFor(artifact)`. [RelatedItemsTest] pins that symmetry.
     */
    fun artifactsFor(memory: MemoryItem, artifacts: List<ArtifactItem>): List<ArtifactItem> =
        artifacts.filter { areRelated(it, memory) }
}
