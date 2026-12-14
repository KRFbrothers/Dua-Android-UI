package ai.duagenai.design.duaavatar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Avatar monogram. A leading emoji must stay one grapheme, not half a surrogate pair. */
class MonogramTest {

    @Test
    fun `plain names give an uppercase first letter`() {
        assertEquals("A", Monogram.initial("ada"))
        assertEquals("A", Monogram.initial("Ada Lovelace"))
        assertEquals("R", Monogram.initial("  ravi  "))
    }

    @Test
    fun `a leading emoji stays whole`() {
        val emoji = "\uD83D\uDC69\uD83C\uDFFD\u200D\uD83D\uDCBB"
        val initial = Monogram.initial("$emoji Ada")
        assertEquals(emoji, initial)
        assertEquals(4, initial!!.codePointCount(0, initial.length))
    }

    @Test
    fun `a flag is one cluster`() {
        assertEquals("\uD83C\uDDEE\uD83C\uDDF3", Monogram.initial("\uD83C\uDDEE\uD83C\uDDF3 Ravi"))
    }

    @Test
    fun `a keycap sequence stays whole`() {
        assertEquals("1\uFE0F\u20E3", Monogram.initial("1\uFE0F\u20E3 First"))
    }

    @Test
    fun `a combining accent stays with its letter`() {
        assertEquals("E\u0301", Monogram.initial("e\u0301mile"))
    }

    @Test
    fun `a spacing vowel sign stays with its consonant`() {
        assertEquals("\u0915\u093E", Monogram.initial("\u0915\u093E\u092E"))
        assertEquals("\u0915\u0940", Monogram.initial("\u0915\u0940\u0930\u094D\u0924\u093F"))
        assertEquals("\u0915\u093F", Monogram.initial("\u0915\u093F"))
    }

    @Test
    fun `a caseless script is returned as-is`() {
        assertEquals("\u0905", Monogram.initial("\u0905\u0928\u0941"))
    }

    @Test
    fun `a zwj does not swallow the next letter or space`() {
        assertEquals("A\u200D", Monogram.initial("a\u200Db"))
        assertEquals("\uD83D\uDC69\u200D", Monogram.initial("\uD83D\uDC69\u200D Ada"))
    }

    @Test
    fun `leading punctuation stays, matching the old first character`() {
        assertEquals("@", Monogram.initial("@ada"))
    }

    @Test
    fun `blank names give null`() {
        assertNull(Monogram.initial(null))
        assertNull(Monogram.initial(""))
        assertNull(Monogram.initial("   "))
    }

    @Test
    fun `sharp s stays one character`() {
        assertEquals("\u00DF", Monogram.initial("\u00DFtra\u00DFe"))
    }
}
