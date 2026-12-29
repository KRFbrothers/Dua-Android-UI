package ai.duagenai.design.core.model

/** One generated image: a short-lived signed link plus its type. */
data class ImagineImage(
    val url: String,
    val mimeType: String,
)

/** Video generation job from `POST /api/imagine/video`. */
data class ImagineVideoJob(
    val jobId: String,
    val status: String,
    val pollAfterSeconds: Int = 3,
)

/** Status update from `POST /api/imagine/status`. */
data class ImagineVideoStatus(
    val status: String,
    val progress: Int = 0,
    val pollAfterSeconds: Int = 3,
    val videoUrl: String? = null,
    val mimeType: String = "video/mp4",
)
