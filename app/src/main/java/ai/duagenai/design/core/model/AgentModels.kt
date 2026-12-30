package ai.duagenai.design.core.model

import ai.duagenai.design.core.data.AGENT_KIND_PERSONAL
import ai.duagenai.design.core.data.AGENT_KIND_TEAM
import ai.duagenai.design.core.data.CATALOG_PAGE_SIZE
import ai.duagenai.design.core.data.Identifiable

/**
 * Execution runtime hint sent as `runtimeHint` on `POST /api/agent/chat`
 * (matching `RUNTIME_HINTS` in Dua-Backend `apps/api/src/runtimes/types.mjs`).
 * Non-[AUTO] runtimes fall back to ADK server-side when disabled or offline.
 */
enum class EngineRuntime(
    val apiValue: String,
) {
    AUTO("auto"),
    LANGGRAPH("langgraph"),
    MASTRA("mastra"),
    MAF("maf"),
    ;

    companion object {
        /** Parses a stored or wire runtime value, defaulting to [AUTO] when null or unknown. */
        fun fromApiValue(raw: String?): EngineRuntime {
            val normalized = raw?.trim()?.lowercase() ?: return AUTO
            return entries.firstOrNull { it.apiValue == normalized } ?: AUTO
        }
    }
}

/**
 * A character look for an agent avatar: the Dua Bot with a mood, a background tint, headwear, eyewear
 * and one handheld item. It travels as one backend string, `look:<mood>.<background>.<headwear>.<eyewear>.<item>`
 * (`dua_agents.avatar`), or an agent carries a small picture as a `data:image/...;base64,...` value instead.
 * A key this build does not know falls back to that group's default, so a newer look still draws.
 */
data class AgentLook(
    val mood: String = MOODS.first(),
    val background: String = BACKGROUNDS.first(),
    val headwear: String = HEADWEAR.first(),
    val eyewear: String = EYEWEAR.first(),
    val item: String = ITEMS.first(),
) {
    /** The value `POST` / `PUT /api/agents` stores for this look. */
    fun encode(): String = "$LOOK_PREFIX$mood.$background.$headwear.$eyewear.$item"

    companion object {
        const val LOOK_PREFIX = "look:"
        const val PICTURE_PREFIX = "data:image/"

        val MOODS = listOf("smile", "calm", "wow")
        val BACKGROUNDS = listOf("mint", "pink", "cyan", "cream", "lilac", "sky")
        val HEADWEAR = listOf("none", "beret", "headset", "crown")
        val EYEWEAR = listOf("none", "round", "shades")
        val ITEMS = listOf("none", "coffee", "chart", "laptop")

        /** The look in [raw], or null when [raw] is not a `look:` value (empty, a picture or anything else). */
        fun parse(raw: String?): AgentLook? {
            if (raw == null || !raw.startsWith(LOOK_PREFIX)) return null
            val parts = raw.removePrefix(LOOK_PREFIX).split('.')

            fun pick(
                index: Int,
                allowed: List<String>,
            ) = parts.getOrNull(index)?.takeIf { it in allowed } ?: allowed.first()
            return AgentLook(
                mood = pick(0, MOODS),
                background = pick(1, BACKGROUNDS),
                headwear = pick(2, HEADWEAR),
                eyewear = pick(3, EYEWEAR),
                item = pick(4, ITEMS),
            )
        }

        /** A stable look for an agent that never picked one, so the same agent always draws the same bot. */
        fun fromSeed(seed: String): AgentLook {
            val h = seed.hashCode()

            fun pick(
                shift: Int,
                allowed: List<String>,
            ) = allowed[Math.floorMod(h ushr shift, allowed.size)]
            return AgentLook(
                mood = pick(0, MOODS),
                background = pick(3, BACKGROUNDS),
                headwear = HEADWEAR.first(),
                eyewear = EYEWEAR.first(),
                item = ITEMS.first(),
            )
        }

        /** True for a small picture value (`data:image/...`). */
        fun isPicture(raw: String?): Boolean = raw != null && raw.startsWith(PICTURE_PREFIX)
    }
}

data class AgentItem(
    override val id: String,
    val name: String,
    val description: String = "",
    val mode: String = "auto",
    val systemPrompt: String = "",
    val model: String? = null,
    val pinned: Boolean = false,
    val isOfficial: Boolean = false,
    val icon: String? = null,
    val color: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    /** `"personal"` (private to its owner, the default) or `"team"` (the Dua AI owner's, shared read only). */
    val kind: String = AGENT_KIND_PERSONAL,
    /** False for a team agent seen by a non-owner: no edit, no delete. */
    val editable: Boolean = true,
    /**
     * The agent's own avatar from the backend: an `AgentLook` value (`look:...`), a small `data:image/` picture,
     * or null when none was chosen. An empty string sent on save clears it.
     */
    val avatar: String? = null,
) : Identifiable {
    val isTeam: Boolean get() = kind == AGENT_KIND_TEAM

    /** [avatar], or a stable Dua Bot look drawn from the id, so every agent has its own face. */
    val avatarOrDefault: String get() = avatar ?: AgentLook.fromSeed(id).encode()
}

data class AgentInstructionItem(
    override val id: String,
    val agentId: String,
    val instruction: String,
    val isActive: Boolean = true,
    val createdAt: String = "",
) : Identifiable

data class AgentTriggerItem(
    override val id: String,
    val agentId: String,
    val conversationId: String? = null,
    val triggerType: String = "schedule",
    val cronExpr: String? = null,
    val prompt: String = "",
    val enabled: Boolean = true,
    val lastRunAt: String? = null,
    val createdAt: String = "",
) : Identifiable

/** One shared catalog agent. [systemPrompt] is null in a list page and filled by the preview. */
data class AgentCatalogItem(
    val slug: String,
    val name: String = slug,
    val description: String = "",
    val category: String = "",
    val mode: String = "auto",
    val version: String = "",
    val installed: Boolean = false,
    val systemPrompt: String? = null,
)

/** One page of `GET /api/agents/catalog`. */
data class AgentCatalogPage(
    val agents: List<AgentCatalogItem>,
    val total: Int,
    val limit: Int = CATALOG_PAGE_SIZE,
    val offset: Int = 0,
    val categories: List<String> = emptyList(),
)

/** One agent of a team template. [available] is false when the catalog no longer has it. */
data class TeamTemplateAgent(
    val slug: String,
    val name: String = slug,
    val available: Boolean = true,
)

/** One row of `GET /api/teams/templates`. */
data class TeamTemplate(
    val slug: String,
    val name: String = slug,
    val description: String = "",
    val category: String = "",
    val tags: List<String> = emptyList(),
    val agents: List<TeamTemplateAgent> = emptyList(),
) {
    /** Create works only when every agent is still in the catalog. */
    val creatable: Boolean get() = agents.isNotEmpty() && agents.all { it.available }
}

/** The body of `POST /api/teams`. */
data class TeamCreateRequest(
    val templateSlug: String? = null,
    val title: String? = null,
    val agentSlugs: List<String>? = null,
)

/** What `POST /api/teams` made: the group conversation and its agents. */
data class CreatedTeam(
    val conversationId: String,
    val title: String,
    val agentSlugs: List<String>,
)
