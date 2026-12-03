package ai.duagenai.design.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ai.duagenai.design.core.ui.UrlLauncher
import ai.duagenai.design.core.ui.UrlOpener

/**
 * Server-supplied URLs (`artifact.url`, `memory.url`): only https with a host
 * reaches the platform, and a URL no app can open returns false instead of
 * crashing. Plain JVM: [UrlOpener] uses `java.net.URI`, no Android classes.
 */
class UrlOpenerTest {

    @Test
    fun `non web schemes and malformed urls never reach the launcher`() {
        val opened = mutableListOf<String>()
        val opener = UrlOpener(UrlLauncher { opened += it })

        for (bad in listOf(
            "intent://scan/#Intent;scheme=zxing;end",
            "file:///data/data/ai.duagenai.design/files/x",
            "javascript:alert(1)",
            "content://contacts/people/1",
            "https://",
            "not a url",
            "http://example.com/page",
        )) {
            assertFalse("must not open $bad", opener.open(bad))
        }
        assertTrue("nothing may reach the launcher", opened.isEmpty())
    }

    @Test
    fun `an https url is trimmed and opened`() {
        val opened = mutableListOf<String>()
        val opener = UrlOpener(UrlLauncher { opened += it })

        assertTrue(opener.open("  https://example.com/page  "))
        assertTrue(opener.open("HTTPS://static.teamily.ai/sites/demo/brand-hero.png"))
        assertEquals(
            listOf("https://example.com/page", "HTTPS://static.teamily.ai/sites/demo/brand-hero.png"),
            opened,
        )
    }

    @Test
    fun `a url no app can open reports false instead of crashing`() {
        val failing = UrlOpener(UrlLauncher { throw IllegalArgumentException("Can't open $it.") })
        assertFalse(failing.open("https://static.teamily.ai/sites/demo/brand-hero.png"))
    }
}
