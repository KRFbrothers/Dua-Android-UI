package ai.duagenai.design.core.data

import ai.duagenai.design.core.model.AltSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageAltTextTest {
    @Test
    fun `a server description wins over the prompt and the title`() {
        val alt =
            ImageAltText.resolve(
                serverAlt = "A red bicycle leaning on a wall",
                prompt = "a bike",
                title = "Bike",
            )
        assertEquals(AltSource.SERVER, alt.source)
        assertEquals("A red bicycle leaning on a wall", alt.detail)
    }

    @Test
    fun `with no description the prompt is used`() {
        val alt = ImageAltText.resolve(null, "a warm sunset over water", "Sunset")
        assertEquals(AltSource.PROMPT, alt.source)
        assertEquals("a warm sunset over water", alt.detail)
    }

    @Test
    fun `with neither, the title is used`() {
        val alt = ImageAltText.resolve(null, null, "Sunset")
        assertEquals(AltSource.TITLE, alt.source)
        assertEquals("Sunset", alt.detail)
    }

    @Test
    fun `with nothing the source is NONE`() {
        val alt = ImageAltText.resolve(null, null, null)
        assertEquals(AltSource.NONE, alt.source)
        assertEquals("", alt.detail)
    }

    @Test
    fun `blank and the literal null are skipped`() {
        val alt = ImageAltText.resolve("   ", "null", "Real title")
        assertEquals(AltSource.TITLE, alt.source)
        assertEquals("Real title", alt.detail)
        assertNull(ImageAltText.clean("NULL"))
        assertNull(ImageAltText.clean(" null "))
    }

    @Test
    fun `whitespace and control characters become one line`() {
        assertEquals("a b", ImageAltText.clean("a\n\t b"))
        assertEquals("a b", ImageAltText.clean("  a   b  "))
        assertNull(ImageAltText.clean("   \n\t  "))
        assertNull(ImageAltText.clean(null))
    }

    @Test
    fun `long text is capped on a word boundary`() {
        val long = (1..80).joinToString(" ") { "word$it" }
        val out = ImageAltText.clean(long)!!
        assertTrue(out.length <= ImageAltText.MAX_CHARS + 1)
        assertTrue(out.endsWith("\u2026"))
        val lastToken = out.removeSuffix("\u2026").substringAfterLast(' ')
        assertTrue(Regex("word\\d+").matches(lastToken))
    }

    @Test
    fun `a cut never splits a surrogate pair`() {
        val text = "a".repeat(199) + "\uD83D\uDC69" + " tail"
        val out = ImageAltText.clean(text)!!
        out.forEachIndexed { i, c ->
            if (Character.isHighSurrogate(c)) {
                assertTrue(i + 1 < out.length && Character.isLowSurrogate(out[i + 1]))
            }
            if (Character.isLowSurrogate(c)) {
                assertTrue(i > 0 && Character.isHighSurrogate(out[i - 1]))
            }
        }
    }

    @Test
    fun `an emoji prompt survives intact`() {
        val alt = ImageAltText.resolve(null, "\uD83D\uDC69\uD83C\uDFFD\u200D\uD83D\uDCBB coding", null)
        assertEquals("\uD83D\uDC69\uD83C\uDFFD\u200D\uD83D\uDCBB coding", alt.detail)
    }
}
