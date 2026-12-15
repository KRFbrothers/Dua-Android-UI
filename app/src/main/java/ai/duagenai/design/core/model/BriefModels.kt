package ai.duagenai.design.core.model

/** Status of the owner's daily Morning brief returned by `GET /api/brief/latest`. */
enum class MorningBriefStatus {
    Ok,
    Empty,
    Failed,
    Unknown,
    ;

    companion object {
        fun fromWire(value: String?): MorningBriefStatus = when (value?.trim()?.lowercase()) {
            "ok" -> Ok
            "empty" -> Empty
            "failed" -> Failed
            else -> Unknown
        }
    }
}

/** Latest Morning brief payload returned by `GET /api/brief/latest`. */
data class LatestMorningBrief(
    val text: String,
    val status: MorningBriefStatus,
    val createdAt: String = "",
)
