package ai.duagenai.design.core.data

import ai.duagenai.design.core.network.ApiError
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** `POST /api/imagine/image` and video job response parsing (API_CONTRACT.md, "Imagine and voice"). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ImagineClientTest {
    @Test
    fun firstImageUrlAndTypeAreRead() {
        val image =
            parseImagineImage(
                """{"images":[{"path":"p","mimeType":"image/jpeg","size":3,"url":"https://files.example/a.jpg","expiresIn":600}],"provider":"gemini"}""",
            )
        assertEquals("https://files.example/a.jpg", image.url)
        assertEquals("image/jpeg", image.mimeType)
    }

    @Test
    fun missingMimeTypeFallsBackToPng() {
        assertEquals("image/png", parseImagineImage("""{"images":[{"url":"https://files.example/a"}]}""").mimeType)
    }

    @Test
    fun emptyOrInsecureOrBrokenBodiesAreRejected() {
        listOf(
            """{"images":[]}""",
            """{"images":[{"url":"http://files.example/a"}]}""",
            "not json",
            """{"error":"Daily image limit reached."}""",
        ).forEach { body ->
            try {
                parseImagineImage(body)
                fail("expected ApiError for $body")
            } catch (_: ApiError) {
            }
        }
    }

    @Test
    fun videoJobAndStatusResponsesAreParsed() {
        val job = parseImagineVideoJob("""{"jobId":"job-123","status":"queued","pollAfterSeconds":5}""")
        assertEquals("job-123", job.jobId)
        assertEquals("queued", job.status)
        assertEquals(5, job.pollAfterSeconds)

        val pending = parseImagineVideoStatus("""{"status":"running","progress":40,"pollAfterSeconds":4}""")
        assertEquals("running", pending.status)
        assertEquals(40, pending.progress)
        assertNull(pending.videoUrl)

        val done =
            parseImagineVideoStatus(
                """{"status":"succeeded","progress":100,"video":{"url":"https://files.example/v.mp4","mimeType":"video/mp4"}}""",
            )
        assertEquals("succeeded", done.status)
        assertEquals("https://files.example/v.mp4", done.videoUrl)
        assertEquals("video/mp4", done.mimeType)
    }
}
