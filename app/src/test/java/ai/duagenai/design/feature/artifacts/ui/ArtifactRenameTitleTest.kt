package ai.duagenai.design.feature.artifacts.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The rule behind the rename dialog's Save button (`artifactRenameTitle` in ArtifactsScreen.kt). */
class ArtifactRenameTitleTest {

    @Test
    fun `a new name is trimmed and saved`() {
        assertEquals("Bread shop page", artifactRenameTitle("  Bread shop page ", "Bakery Landing"))
    }

    @Test
    fun `the unchanged name keeps save off`() {
        assertNull(artifactRenameTitle("Bakery Landing", "Bakery Landing"))
        assertNull(artifactRenameTitle("  Bakery Landing  ", "Bakery Landing"))
    }

    @Test
    fun `a blank name keeps save off`() {
        assertNull(artifactRenameTitle("", "Bakery Landing"))
        assertNull(artifactRenameTitle("   ", "Bakery Landing"))
    }

    @Test
    fun `200 characters is the limit`() {
        val max = "a".repeat(200)
        assertEquals(max, artifactRenameTitle(max, "Bakery Landing"))
        assertNull(artifactRenameTitle("a".repeat(201), "Bakery Landing"))
    }
}
