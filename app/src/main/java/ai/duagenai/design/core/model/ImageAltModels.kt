package ai.duagenai.design.core.model

enum class AltSource {
    SERVER,
    PROMPT,
    TITLE,
    NONE,
}

data class ImageAlt(
    val source: AltSource,
    val detail: String,
)
