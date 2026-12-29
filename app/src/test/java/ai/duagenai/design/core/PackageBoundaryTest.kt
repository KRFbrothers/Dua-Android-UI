package ai.duagenai.design.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Ratcheting package-boundary guard for the single Gradle module.
 *
 * Two rules, both read from the `import` lines of every `.kt` file under
 * `app/src/main/java/ai/duagenai/design/`:
 * - `core/` must not import `ai.duagenai.design.feature.*`.
 * - `feature/<A>/` must not import `ai.duagenai.design.feature.<B>.*` when `<A> != <B>`.
 *
 * The leaks that exist today are listed in [CORE_TO_FEATURE_BASELINE] and
 * [CROSS_FEATURE_BASELINE] as `<file> -> <import>` edges, with paths relative to
 * `ai/duagenai/design/`. The ratchet works both ways:
 * - a leak that is not in the baseline fails the test (no new coupling);
 * - a baseline entry that is no longer in the source also fails the test, so a PR
 *   that removes a leak must delete its baseline entry too, and the list can only shrink.
 *
 * `nav/` is the composition root and may import features, so it is not checked.
 * Only `import` lines count; fully qualified names in KDoc comments do not.
 */
class PackageBoundaryTest {
    @Test
    fun `core does not gain new imports of feature and its baseline only shrinks`() {
        assertRatchet(
            rule = "core -> feature",
            baselineName = "CORE_TO_FEATURE_BASELINE",
            actual = scanEdges().coreToFeature,
            baseline = CORE_TO_FEATURE_BASELINE,
        )
    }

    @Test
    fun `features do not gain new imports of other features and their baseline only shrinks`() {
        assertRatchet(
            rule = "feature -> other feature",
            baselineName = "CROSS_FEATURE_BASELINE",
            actual = scanEdges().crossFeature,
            baseline = CROSS_FEATURE_BASELINE,
        )
    }

    private fun assertRatchet(
        rule: String,
        baselineName: String,
        actual: Set<String>,
        baseline: Set<String>,
    ) {
        val added = (actual - baseline).sorted()
        val stale = (baseline - actual).sorted()
        val message =
            buildString {
                if (added.isNotEmpty()) {
                    appendLine("New $rule boundary leak(s) (${added.size}). Depend on core, or move the shared code:")
                    added.forEach { appendLine("  + $it") }
                }
                if (stale.isNotEmpty()) {
                    appendLine(
                        "Stale $baselineName entries (${stale.size}); these leaks are gone. Delete them from the baseline:",
                    )
                    stale.forEach { appendLine("  - $it") }
                }
            }
        assertTrue(message, added.isEmpty() && stale.isEmpty())
    }

    private class Edges(
        val coreToFeature: Set<String>,
        val crossFeature: Set<String>,
    )

    private fun scanEdges(): Edges {
        val root = designSourceDir()
        val coreToFeature = sortedSetOf<String>()
        val crossFeature = sortedSetOf<String>()
        root
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val relative = file.relativeTo(root).invariantSeparatorsPath
                val parts = relative.split('/')
                val owner = parts[0]
                if (owner != "core" && owner != "feature") return@forEach
                file.readLines().forEach { line ->
                    val match = FEATURE_IMPORT.find(line) ?: return@forEach
                    val imported = match.groupValues[1]
                    val targetFeature = match.groupValues[2]
                    val edge = "$relative -> $imported"
                    if (owner == "core") {
                        coreToFeature += edge
                    } else if (parts.size > 2 && parts[1] != targetFeature) {
                        crossFeature += edge
                    }
                }
            }
        return Edges(coreToFeature, crossFeature)
    }

    /** Finds `ai/duagenai/design` from the repo root or from `app/`, like `AppContainerTest`. */
    private fun designSourceDir(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".")
        repeat(5) {
            val here = dir ?: return@repeat
            listOf("app/src/main/java/ai/duagenai/design", "src/main/java/ai/duagenai/design")
                .map { File(here, it) }
                .firstOrNull { it.isDirectory }
                ?.let { return it }
            dir = here.parentFile
        }
        throw AssertionError("Design sources not found from ${System.getProperty("user.dir")}")
    }

    private companion object {
        /** An import of `ai.duagenai.design.feature.<feature>`; group 1 is the full name, group 2 the feature. */
        val FEATURE_IMPORT = Regex("""^\s*import\s+(ai\.duagenai\.design\.feature\.([A-Za-z_][A-Za-z0-9_]*)\S*)""")

        /** Known `core/` imports of a feature. Remove an entry when its import is removed; never add one. */
        val CORE_TO_FEATURE_BASELINE = emptySet<String>()

        /** Known `feature/<A>` imports of another `feature/<B>`. Remove an entry when its import is removed; never add one. */
        val CROSS_FEATURE_BASELINE = emptySet<String>()
    }
}
