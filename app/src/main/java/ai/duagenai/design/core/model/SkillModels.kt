package ai.duagenai.design.core.model

import ai.duagenai.design.core.data.CATALOG_PAGE_SIZE
import ai.duagenai.design.core.data.Identifiable
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.nextCatalogOffset

data class SkillItem(
    override val id: String,
    val agentId: String = OFFICIAL_AGENT_ID,
    val title: String,
    val summary: String = "",
    val body: String = "",
    val enabled: Boolean = true,
    val isStarter: Boolean = false,
    val createdAt: String? = null,
    val updatedAt: String? = null,
) : Identifiable {
    val name: String get() = title
    val description: String get() = summary
}

/** One shared catalog entry (Level-1 metadata from `GET /api/skills/catalog`). */
data class CatalogSkill(
    val slug: String,
    val title: String = slug,
    val description: String = "",
    val category: String = "",
    val version: String = "",
    val installed: Boolean = false,
    val tags: List<String> = emptyList(),
    val allowedTools: List<String> = emptyList(),
    val isOfficial: Boolean = false,
    val isPinned: Boolean = false,
    val pinnedVersion: String? = null,
    val updatedAt: String? = null,
) {
    val name: String get() = title
    val currentVersion: String get() = version
    val isInstalled: Boolean get() = installed
}

/** Lazy Level-2 detail for a catalog skill (`GET /api/skills/catalog/:slug`). */
data class CatalogSkillDetail(
    val skill: CatalogSkill,
    val bodyMarkdown: String = "",
    val version: String = skill.version,
    val resourcesManifest: List<String> = emptyList(),
    val contentSha256: String = "",
)

/** One page of `GET /api/skills/catalog`. */
data class CatalogPage(
    val skills: List<CatalogSkill>,
    val total: Int,
    val limit: Int = CATALOG_PAGE_SIZE,
    val offset: Int = 0,
    val categories: List<String> = emptyList(),
    val hasMore: Boolean = nextCatalogOffset(offset + skills.size, total, skills.size, limit) != null,
    val nextOffset: Int? = nextCatalogOffset(offset + skills.size, total, skills.size, limit),
)

/** Draft returned by `POST /api/skills/generate` (`{ skill: { title, summary, body } }`). */
data class GeneratedSkillDraft(
    val title: String,
    val summary: String = "",
    val body: String = "",
)

/** Plugins Hub filter (`GET /api/plugins?category=`). [query] is the value sent to the server. */
enum class PluginCategory(
    val query: String,
) {
    All("all"),
    Connected("connected"),
    Pack("pack"),
    Connector("connector"),
    Files("files"),
    ;

    companion object {
        fun fromQuery(value: String?): PluginCategory =
            entries.firstOrNull { it.query == value?.trim()?.lowercase() } ?: All
    }
}

/** What a Plugins Hub row is: a skill pack or a remote MCP connector. */
enum class PluginType {
    Pack,
    Connector,
    ;

    companion object {
        fun fromWire(value: String?): PluginType = if (value?.trim()?.lowercase() == "connector") Connector else Pack
    }
}

/** One skill inside a pack (`items[]` of a pack row). */
data class PluginSkillRef(
    val slug: String,
    val name: String = slug,
    val enabled: Boolean = false,
)

/** One unified Plugins Hub row (`GET /api/plugins`). */
data class PluginItem(
    val id: String,
    val type: PluginType,
    val slug: String = id,
    val title: String = slug,
    val description: String = "",
    val category: String = "",
    val iconName: String = "",
    val connected: Boolean = false,
    val skillCount: Int = 0,
    val skills: List<PluginSkillRef> = emptyList(),
    val transport: String? = null,
    val official: Boolean = false,
)

/** One page of `GET /api/plugins`. */
data class PluginPage(
    val items: List<PluginItem>,
    val total: Int,
    val limit: Int,
    val offset: Int = 0,
    val hasMore: Boolean = false,
    val nextOffset: Int? = null,
    val connectedCount: Int = 0,
)

/** Result of `POST /api/plugins/:id/toggle`. */
data class PluginToggleResult(
    val id: String,
    val type: PluginType,
    val enabled: Boolean,
    val plugin: PluginItem? = null,
)
