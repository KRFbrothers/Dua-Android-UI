package ai.duagenai.design.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The engine's Checker starts its answer with "VERDICT: fail"; the owner sees only its reason. */
class TaskErrorTextTest {
    @Test
    fun `a bare verdict has no reason of its own`() {
        assertTrue(isCheckerFailure("VERDICT: fail"))
        assertEquals("", withoutCheckerVerdict("VERDICT: fail"))
    }

    @Test
    fun `the reason after the verdict stays`() {
        assertEquals("No sources.", withoutCheckerVerdict("VERDICT: fail\nNo sources."))
        assertEquals("No sources.", withoutCheckerVerdict("  verdict: FAIL. No sources."))
    }

    @Test
    fun `any other error is unchanged`() {
        assertFalse(isCheckerFailure("Mail server timed out"))
        assertEquals("Mail server timed out", withoutCheckerVerdict("Mail server timed out"))
    }
}
