package ai.duagenai.design.core.network

import ai.duagenai.design.core.data.parseAgentCatalogPage
import ai.duagenai.design.core.data.parseCatalogPage
import ai.duagenai.design.core.data.parseInstructions
import ai.duagenai.design.core.data.parseSingleInstruction
import ai.duagenai.design.core.data.parseSingleSkill
import ai.duagenai.design.core.data.parseSingleTrigger
import ai.duagenai.design.core.data.parseSkills
import ai.duagenai.design.core.data.parseTriggers
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class JsonHelpersTest {
    @Test
    fun `optNonBlankString handles missing, json null, literal null, blank, and untrimmed text`() {
        val obj =
            JSONObject(
                """{"nullVal":null,"literalNull":"null","empty":"","spaces":"   ","padded":"  hi  ","ok":"value"}""",
            )
        assertNull(obj.optNonBlankString("missing"))
        assertNull(obj.optNonBlankString("nullVal"))
        assertNull(obj.optNonBlankString("literalNull"))
        assertNull(obj.optNonBlankString("empty"))
        assertNull(obj.optNonBlankString("spaces"))
        assertEquals("  hi  ", obj.optNonBlankString("padded"))
        assertEquals("value", obj.optNonBlankString("ok"))
    }

    @Test
    fun `optNonBlankOrEmpty falls back to empty string for null or blank`() {
        val obj =
            JSONObject(
                """{"nullVal":null,"literalNull":"null","spaces":"   ","padded":"  hi  ","ok":"value"}""",
            )
        assertEquals("", obj.optNonBlankOrEmpty("missing"))
        assertEquals("", obj.optNonBlankOrEmpty("nullVal"))
        assertEquals("", obj.optNonBlankOrEmpty("literalNull"))
        assertEquals("", obj.optNonBlankOrEmpty("spaces"))
        assertEquals("  hi  ", obj.optNonBlankOrEmpty("padded"))
        assertEquals("value", obj.optNonBlankOrEmpty("ok"))
    }

    @Test
    fun `optTrimmedString trims whitespace and rejects json null, literal null, and padded null`() {
        val obj =
            JSONObject(
                """{"nullVal":null,"literalNull":"null","paddedNull":"  null  ","spaces":" \t\n ","padded":"  hi  ","ok":"value"}""",
            )
        assertNull(obj.optTrimmedString("missing"))
        assertNull(obj.optTrimmedString("nullVal"))
        assertNull(obj.optTrimmedString("literalNull"))
        assertNull(obj.optTrimmedString("paddedNull"))
        assertNull(obj.optTrimmedString("spaces"))
        assertEquals("hi", obj.optTrimmedString("padded"))
        assertEquals("value", obj.optTrimmedString("ok"))
    }

    @Test
    fun `optStringList filters null and blank entries and respects trim flag`() {
        val arr = JSONArray("""["one", null, "null", "", "   ", "  two  ", "  null  "]""")
        assertEquals(listOf("one", "  two  ", "  null  "), arr.optStringList(trim = false))
        assertEquals(listOf("one", "two"), arr.optStringList(trim = true))
        assertEquals(emptyList<String>(), JSONArray("[]").optStringList())
    }

    @Test
    fun `list and single parsers produce identical SkillItem, InstructionItem, and TriggerItem`() {
        val skillJson =
            """{"id":"s1","agentId":"dua-ai","title":"T","summary":"S","body":"B",""" +
                """"enabled":false,"isStarter":true,"createdAt":"2026-01-01","updatedAt":null}"""
        val singleSkill = parseSingleSkill("""{"skill":$skillJson}""")
        val listSkill = parseSkills("""{"skills":[$skillJson]}""").single()
        assertEquals(listSkill, singleSkill)
        assertEquals("2026-01-01", listSkill.createdAt)
        assertNull(listSkill.updatedAt)

        val instrJson =
            """{"id":"i1","agentId":"a1","instruction":"Be concise",""" +
                """"isActive":false,"createdAt":"2026-01-02"}"""
        val singleInstr = parseSingleInstruction("""{"instruction":$instrJson}""")
        val listInstr = parseInstructions("""{"instructions":[$instrJson]}""").single()
        assertEquals(listInstr, singleInstr)

        val triggerJson =
            """{"id":"t1","agentId":"a1","conversationId":null,"triggerType":"cron",""" +
                """"cronExpr":"0 9 * * *","prompt":"Daily","enabled":true,""" +
                """"lastRunAt":"null","createdAt":"2026-01-03"}"""
        val singleTrigger = parseSingleTrigger("""{"trigger":$triggerJson}""")
        val listTrigger = parseTriggers("""{"triggers":[$triggerJson]}""").single()
        assertEquals(listTrigger, singleTrigger)
        assertNull(listTrigger.conversationId)
        assertNull(listTrigger.lastRunAt)
        assertEquals("0 9 * * *", listTrigger.cronExpr)
    }

    @Test(expected = ApiError::class)
    fun `parseCatalogPage throws ApiError on malformed json`() {
        parseCatalogPage("not-json")
    }

    @Test(expected = ApiError::class)
    fun `parseAgentCatalogPage throws ApiError on malformed json`() {
        parseAgentCatalogPage("not-json")
    }
}
