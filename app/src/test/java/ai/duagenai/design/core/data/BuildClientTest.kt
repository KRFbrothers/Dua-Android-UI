package ai.duagenai.design.core.data

import ai.duagenai.design.core.network.ApiError
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Build Studio wire format (API_CONTRACT.md "Chat, search, GitHub read"; `proposal` event in sse.mjs). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BuildClientTest {
    private val proposalLine =
        """data: {"type":"proposal","id":"p1","repository":"o/r","baseBranch":"main","branch":"dua/fix-a",""" +
            """"title":"Fix A","summary":"Why","files":[{"path":"a.txt","action":"update","content":"new",""" +
            """"baseSha":"abc","diff":"x","additions":2,"deletions":1},{"path":"b.txt","action":"delete",""" +
            """"baseSha":"def","diff":"y","additions":0,"deletions":3}]}"""

    @Test
    fun readerJoinsTextAndKeepsProposal() {
        val reader = BuildStreamReader()
        reader.feed("event: text")
        reader.feed("""data: {"type":"text","delta":"Hello "}""")
        reader.feed(": heartbeat")
        reader.feed(proposalLine)
        reader.feed("""data: {"type":"text","delta":"world"}""")
        reader.feed("""data: {"type":"done","truncated":false}""")
        val reply = reader.result()
        assertEquals("Hello world", reply.text)
        val proposal = reply.proposal
        assertNotNull(proposal)
        assertEquals("dua/fix-a", proposal!!.branch)
        assertEquals(2, proposal.files.size)
        assertEquals("new", proposal.files[0].content)
        assertNull(proposal.files[1].content)
    }

    @Test
    fun errorEventThrowsApiError() {
        try {
            BuildStreamReader().feed("""data: {"type":"error","message":"Build is owner-only.","status":403}""")
            fail("expected ApiError")
        } catch (e: ApiError) {
            assertTrue(e.userMessage.contains("owner-only"))
        }
    }

    @Test
    fun badProposalsAreIgnored() {
        val reader = BuildStreamReader()
        reader
            .feed("""data: {"type":"proposal","id":"p1","repository":"o/r","branch":"dua/x","title":"T","files":[]}""")
        reader
            .feed(
                """data: {"type":"proposal","id":"p1","repository":"o/r","branch":"dua/x","title":"T","files":[{"path":"a","action":"zap"}]}""",
            )
        assertNull(reader.result().proposal)
    }

    @Test
    fun pullRequestBodyHasOnlyAllowedKeys() {
        val proposal = parseBuildProposal(JSONObject(proposalLine.removePrefix("data: ")))!!
        val body = JSONObject(buildPullRequestBody(proposal, " Fix A "))
        assertEquals(
            setOf("repository", "proposalId", "title", "summary", "branch", "files"),
            body.keys().asSequence().toSet(),
        )
        assertEquals("Fix A", body.getString("title"))
        val files = body.getJSONArray("files")
        assertEquals(
            setOf("path", "action", "content", "baseSha"),
            files
                .getJSONObject(0)
                .keys()
                .asSequence()
                .toSet(),
        )
        assertEquals(
            setOf("path", "action", "baseSha"),
            files
                .getJSONObject(1)
                .keys()
                .asSequence()
                .toSet(),
        )
    }

    @Test
    fun pullRequestResponseIsParsedAndChecked() {
        val pr =
            parseBuildPullRequest("""{"ok":true,"url":"https://github.com/o/r/pull/7","number":7,"existing":true}""")
        assertEquals(7, pr.number)
        assertTrue(pr.existing)
        try {
            parseBuildPullRequest("""{"ok":false}""")
            fail("expected ApiError")
        } catch (_: ApiError) {
        }
    }

    @Test
    fun repositoryShapeIsChecked() {
        assertTrue(BuildApi.isValidRepository("KRFbrothers/Dua-Backend"))
        assertFalse(BuildApi.isValidRepository("no-slash"))
        assertFalse(BuildApi.isValidRepository("a/b/c"))
        assertFalse(BuildApi.isValidRepository("https://github.com/a/b"))
    }
}
