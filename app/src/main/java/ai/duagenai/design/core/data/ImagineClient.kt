package ai.duagenai.design.core.data

import ai.duagenai.design.core.model.ImagineImage
import ai.duagenai.design.core.model.ImagineVideoJob
import ai.duagenai.design.core.model.ImagineVideoStatus
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/* ============================================================================
 *  Imagine Studio: image generation through dua-api
 *
 *  CONTRACT OF RECORD: `API_CONTRACT.md` in KRFbrothers/Dua-Backend, section
 *  "Imagine and voice", `POST /api/imagine/image`. The server stores each image
 *  in the private files bucket, returns a short-lived signed `url`, and saves
 *  the image as an `image` artifact on its own, so the app never saves it twice.
 *  Imagine is owner-only today: a non-owner gets a 403 and sees that message.
 * ==========================================================================*/

/** What the Imagine Studio screen needs from the server. */
interface ImagineApi {
    suspend fun generateImage(
        prompt: String,
        aspectRatio: String = ASPECT_AUTO,
    ): ImagineImage

    /** Raw bytes of a signed image link, for the preview. */
    suspend fun download(url: String): ByteArray

    suspend fun generateVideo(
        prompt: String,
        duration: Int = 6,
        aspectRatio: String = "16:9",
        resolution: String = "480p",
    ): ImagineVideoJob = throw ApiError.forMalformedResponse(IMAGINE_LABEL)

    suspend fun pollVideoStatus(jobId: String): ImagineVideoStatus = throw ApiError.forMalformedResponse(IMAGINE_LABEL)

    companion object {
        const val ASPECT_AUTO = "auto"
        const val MAX_PROMPT_CHARS = 2000
    }
}

/** Parses `POST /api/imagine/video` response. */
fun parseImagineVideoJob(body: String): ImagineVideoJob {
    val root =
        try {
            JSONObject(body.trim())
        } catch (_: JSONException) {
            throw ApiError.forMalformedResponse(IMAGINE_LABEL)
        }
    root.optString("error", "").takeIf { it.isNotBlank() }?.let {
        throw ApiError.forMalformedResponse(IMAGINE_LABEL, it)
    }
    val jobId = root.optString("jobId", "").trim()
    if (jobId.isEmpty()) throw ApiError.forMalformedResponse(IMAGINE_LABEL)
    return ImagineVideoJob(
        jobId = jobId,
        status = root.optString("status", "pending").ifBlank { "pending" },
        pollAfterSeconds = root.optInt("pollAfterSeconds", 3).coerceIn(1, 30),
    )
}

/** Parses `POST /api/imagine/status` response. */
fun parseImagineVideoStatus(body: String): ImagineVideoStatus {
    val root =
        try {
            JSONObject(body.trim())
        } catch (_: JSONException) {
            throw ApiError.forMalformedResponse(IMAGINE_LABEL)
        }
    root.optString("error", "").takeIf { it.isNotBlank() }?.let {
        throw ApiError.forMalformedResponse(IMAGINE_LABEL, it)
    }
    val status = root.optString("status", "pending").ifBlank { "pending" }
    val videoUrl = root.optJSONObject("video")?.optString("url", "")?.takeIf { it.startsWith("https://") }
    val mimeType =
        root
            .optJSONObject("video")
            ?.optString("mimeType", "video/mp4")
            .orEmpty()
            .ifBlank { "video/mp4" }
    return ImagineVideoStatus(
        status = status,
        progress = root.optInt("progress", 0),
        pollAfterSeconds = root.optInt("pollAfterSeconds", 3).coerceIn(1, 30),
        videoUrl = videoUrl,
        mimeType = mimeType,
    )
}

/** Parses the `POST /api/imagine/image` body; the first image wins. */
fun parseImagineImage(body: String): ImagineImage {
    val root =
        try {
            JSONObject(body.trim())
        } catch (_: JSONException) {
            throw ApiError.forMalformedResponse(IMAGINE_LABEL)
        }
    root.optString("error", "").takeIf { it.isNotBlank() }?.let {
        throw ApiError.forMalformedResponse(IMAGINE_LABEL, it)
    }
    val first = root.optJSONArray("images")?.optJSONObject(0)
    val url = first?.optString("url", "").orEmpty()
    if (!url.startsWith("https://")) throw ApiError.forMalformedResponse(IMAGINE_LABEL)
    return ImagineImage(
        url = url,
        mimeType = first?.optString("mimeType", "image/png").orEmpty().ifBlank { "image/png" },
    )
}

private const val IMAGINE_LABEL = "Imagine"
private const val MAX_IMAGE_BYTES = 12 * 1024 * 1024

class RemoteImagineApi(
    private val http: JsonHttpClient = HttpClientProvider.client,
    private val urlOf: (String) -> String = ApiConfig::url,
) : ImagineApi {
    override suspend fun generateImage(
        prompt: String,
        aspectRatio: String,
    ): ImagineImage =
        withContext(Dispatchers.IO) {
            val body =
                JSONObject()
                    .put("prompt", prompt)
                    .put("n", 1)
                    .put("aspectRatio", aspectRatio)
                    .toString()
            // POST is never retried by the client's policy, so one tap is one billed image.
            parseImagineImage(http.requestOrThrow("POST", urlOf("/api/imagine/image"), body, label = IMAGINE_LABEL))
        }

    override suspend fun generateVideo(
        prompt: String,
        duration: Int,
        aspectRatio: String,
        resolution: String,
    ): ImagineVideoJob =
        withContext(Dispatchers.IO) {
            val body =
                JSONObject()
                    .put("prompt", prompt)
                    .put("duration", duration)
                    .put("aspectRatio", aspectRatio)
                    .put("resolution", resolution)
                    .toString()
            parseImagineVideoJob(http.requestOrThrow("POST", urlOf("/api/imagine/video"), body, label = IMAGINE_LABEL))
        }

    override suspend fun pollVideoStatus(jobId: String): ImagineVideoStatus =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("jobId", jobId).toString()
            parseImagineVideoStatus(
                http.requestOrThrow("POST", urlOf("/api/imagine/status"), body, label = IMAGINE_LABEL),
            )
        }

    override suspend fun download(url: String): ByteArray =
        withContext(Dispatchers.IO) {
            // The link is already signed: no bearer token goes to the storage host.
            val connection =
                (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                }
            try {
                if (connection.responseCode !in 200..299) throw ApiError.forNetworkFailure(IMAGINE_LABEL)
                connection.inputStream.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        if (out.size() > MAX_IMAGE_BYTES) throw ApiError.forMalformedResponse(IMAGINE_LABEL)
                    }
                    out.toByteArray()
                }
            } finally {
                connection.disconnect()
            }
        }
}
