package ai.duagenai.design.core.model

import ai.duagenai.design.core.data.Identifiable

/**
 * One remembered fact.
 *
 * Deliberately flat and immutable: it is what the screen renders, nothing more.
 * [category] is a short human label ("Preference", "Project", …) that doubles as
 * the card's category indicator, so no icon font is needed for it.
 */
data class MemoryItem(
    override val id: String,
    val title: String,
    val summary: String,
    val timestamp: String,
    val category: String,
    /**
     * The memory's source URL, or null when it has none.
     *
     * The long-press "Open" action hands it to the shared [UrlOpener]; with no
     * URL it falls back to the detail dialog, so a tap is never a silent no-op.
     * Null is a real state (a memory that has no link), not a missing value.
     */
    val url: String? = null,
    val scope: String = "global",
    val sourceConversationId: String? = null,
    /** The memory page's markdown body (backend 202612080001). Empty until the owner writes one. */
    val body: String = "",
    /** Up to [MemoryPageRules.TAGS_MAX] short labels, see [parseMemoryTags]. */
    val tags: List<String> = emptyList(),
    /** The subject that groups memories ("Dua App"). Empty means no topic yet. */
    val topic: String = "",
    /** Server row times in epoch milliseconds; 0 when the server sent none (an older backend). */
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    /** Space Phase 1 importance, 0..100 (backend default 50). */
    val importance: Int = 50,
    /** When the owner opened it (ISO 8601), or null while unread. */
    val readAt: String? = null,
    /**
     * The server's `is_new`: true while unread. Null when the server sent no
     * read state (a backend from before Space Phase 1), so the time-based badge
     * still applies.
     */
    val isNew: Boolean? = null,
    /** Plain memory text from unified `/api/memories` (`text`). Empty on older backends. */
    val text: String = "",
    /** Where Dua learned this: `"chat"` or `"task"`, or null when unknown / older backend. */
    val sourceType: String? = null,
    /** Human label of the source chat or task. Empty when unknown / older backend. */
    val sourceLabel: String = "",
    /** ISO-8601 creation timestamp (`created_at`). Null on older backends without it. */
    val createdAt: String? = null,
    /** True when forgotten (`forgotten`). */
    val forgotten: Boolean = false,
) : Identifiable

/**
 * The server-side half of the Memory list query: search (2+ characters), the unread filter and
 * the topic chip (`?topic=`, exact; null = every topic).
 */
data class MemoryListQuery(
    val q: String = "",
    val unread: Boolean? = null,
    val topic: String? = null,
)

/** What one reorganize pass did (`POST /api/memories/reorganize`). */
data class MemoryReorganizeResult(
    val merged: Int = 0,
    val deleted: Int = 0,
    val topicsRenamed: Int = 0,
    val topicsAssigned: Int = 0,
    /** True when the server has no AI key, so the Profile and Next actions pages were not written. */
    val aiSkipped: Boolean = false,
)

/**
 * One earlier version of a memory page (backend 202612120001, `GET /api/memories/:id/versions`):
 * the page as it was before an edit replaced it.
 */
data class MemoryVersion(
    val id: Long,
    val title: String,
    val summary: String = "",
    val body: String = "",
    val tags: List<String> = emptyList(),
    val topic: String = "",
    /** When this version was saved, epoch milliseconds; 0 when unknown. */
    val editedAtMs: Long = 0L,
)
