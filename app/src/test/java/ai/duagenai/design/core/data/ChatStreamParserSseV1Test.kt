package ai.duagenai.design.core.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Replies in Dua-Backend's Unified SSE v1 shape (`formatV1Event`), which the API sends when a turn names a runtime. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ChatStreamParserSseV1Test {
    private fun ChatStreamParser.event(
        type: String,
        payload: String,
    ) {
        accept("id: turn:1")
        accept("event: $type")
        accept("""data: {"v":1,"turnId":"turn","seq":1,"ts":1,"type":"$type","payload":$payload}""")
        accept("")
    }

    @Test
    fun `a v1 reply is shown as answer text`() {
        val shown = StringBuilder()
        val steps = mutableListOf<ChatProgressEvent>()
        var done = 0
        val parser =
            ChatStreamParser(
                onText = { _, _, delta -> shown.append(delta) },
                onAgentDone = { _, _ -> done++ },
                onProgress = { steps += it },
            )
        parser.accept(": stream")
        parser.event("meta", """{"conversationId":"","runtime":"adk","model":"Dua"}""")
        parser.event("status", """{"phase":"thinking","label":"Thinking"}""")
        parser.event("delta", """{"text":"Nama","isThought":false}""")
        parser.event("delta", """{"text":"ste","isThought":false}""")
        parser.event("done", """{"messageId":"m1","finishReason":"STOP"}""")

        assertEquals("Namaste", parser.finish())
        assertEquals("Namaste", shown.toString())
        assertEquals(listOf(ChatProgressEvent(step = "thinking", label = "Thinking", state = "active")), steps)
        assertEquals(1, done)
    }

    @Test
    fun `a v1 thought is not part of the answer`() {
        val thoughts = StringBuilder()
        val parser = ChatStreamParser(onThinking = { _, _, delta -> thoughts.append(delta) })
        parser.event("delta", """{"text":"hmm","isThought":true}""")

        assertEquals("hmm", thoughts.toString())
        val error = assertThrows(ChatReplyException::class.java) { parser.finish() }
        assertEquals(ChatReplyException.Reason.EMPTY_REPLY, error.reason)
    }

    @Test
    fun `a v1 error keeps the server's message and status`() {
        val parser = ChatStreamParser()
        parser.event("error", """{"code":"busy","message":"Dua is busy. Try again.","retryable":true,"status":503}""")

        assertEquals("Dua is busy. Try again.", parser.error?.userMessage)
        assertTrue(parser.error?.retryable == true)
    }

    @Test
    fun `a v1 approval becomes an approval card`() {
        val approvals = mutableListOf<PendingAgentApproval>()
        val parser = ChatStreamParser(onApproval = { approvals += it })
        parser.event(
            "approval_required",
            """{"approvalId":"a1","action":"send_email","summary":"Send it","expiresAt":"2027-01-01T00:00Z"}""",
        )

        assertEquals(listOf("a1"), approvals.map { it.id })
        assertEquals("send_email", approvals.single().tool)
        assertEquals("Send it", approvals.single().title)
        parser.finish()
    }
}
