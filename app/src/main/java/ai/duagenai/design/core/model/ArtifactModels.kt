package ai.duagenai.design.core.model

import ai.duagenai.design.core.data.RemoteFilesDataSource
import ai.duagenai.design.core.data.Identifiable

/**
 * One generated artifact.
 *
 * Deliberately flat and immutable: it is what the screen renders, nothing more.
 * [type] is a short human label ("Image", "Document", "Webpage", "Video") that
 * doubles as the card's type indicator, so no icon font is needed for it.
 */
data class ArtifactItem(
    override val id: String,
    val title: String,
    val type: String,
    val timestamp: String,
    val sizeBytes: Long,
    val url: String? = null,
    /**
     * Fixed kind from the backend (`website`, `document`, `image`, `code`,
     * `data`, `other`). Empty for a row from an older server; the filter then
     * falls back to [type].
     */
    val kind: String = "",
    /** The owner's bookmark, stored on the server (`PUT /api/artifacts/:id`). */
    val saved: Boolean = false,
    /** `manual` or `chat` (auto-saved from a chat reply). */
    val source: String = "manual",
    /** The chat that produced it, when [source] is `chat`. */
    val conversationId: String? = null,
    /** The agent that produced it, when known. */
    val agentId: String? = null,
    /** Its stored file in the private `dua-files` bucket (backend 202612110001), when it has one. */
    val filePath: String? = null,
    /** That file's type, set together with [filePath]. */
    val mimeType: String? = null,
    /** Up to 280 characters of plain text from the newest version, for the card. */
    val preview: String = "",
    /** A short-lived image link for the card, on the list response only. */
    val thumbnailUrl: String? = null,
    /** Space Phase 1 labels. Empty from an older server. */
    val tags: List<String> = emptyList(),
    /** When the owner last opened it (ISO 8601), or null. */
    val openedAt: String? = null,
    /** The server row's creation time (ISO 8601); empty from an older server. */
    val createdAt: String = "",
    /** Server description of an image (`altText`). Null when the server did not send one. */
    val altText: String? = null,
) : Identifiable

/**
 * The server-side half of the Space list query (Space Phase 1).
 *
 * @param q search text; only sent at 2 or more characters, like the backend.
 * @param type a fixed artifact kind (`website`, `document`, `image`, `code`, ...).
 * @param source `chat` (Agent) or `manual` (User).
 * @param bookmarked true for the Saved filter.
 */
data class ArtifactListQuery(
    val q: String = "",
    val type: String? = null,
    val source: String? = null,
    val bookmarked: Boolean? = null,
)

data class ArtifactVersionItem(
    override val id: String,
    val artifactId: String,
    val versionNum: Int,
    val content: String,
    val promptNote: String? = null,
    val createdAt: String = "",
) : Identifiable

/** Response from `POST /api/files/sign` for owner-only 50 MB private storage upload. */
data class SignedFileUpload(
    val path: String,
    val uploadUrl: String,
    val headers: Map<String, String>,
    val kind: String,
    val mimeType: String,
    val maxBytes: Long = RemoteFilesDataSource.MAX_UPLOAD_BYTES,
)
