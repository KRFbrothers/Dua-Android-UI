package ai.duagenai.design.data

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/** `POST /api/imagine/image` response parsing (API_CONTRACT.md, "Imagine and voice"). */
class ImagineClientTest {

    @Test
    fun firstImageUrlAndTypeAreRead() {
        val image = parseImagineImage(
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
}
