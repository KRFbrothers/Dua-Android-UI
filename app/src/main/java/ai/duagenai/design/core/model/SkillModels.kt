package ai.duagenai.design.core.model

import ai.duagenai.design.core.data.CATALOG_PAGE_SIZE
import ai.duagenai.design.core.data.Identifiable
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID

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

/** One shared catalog entry. [bodyMd] is null in a list page and filled by Details. */
data class CatalogSkill(
    val slug: String,
    val title: String = slug,
    val description: String = "",
    val category: String = "",
    val version: String = "",
    val installed: Boolean = false,
    val bodyMd: String? = null,
)

/** One page of `GET /api/skills/catalog`. */
data class CatalogPage(
    val skills: List<CatalogSkill>,
    val total: Int,
    val limit: Int = CATALOG_PAGE_SIZE,
    val offset: Int = 0,
    val categories: List<String> = emptyList(),
)

/** What a `SKILL.md` upload holds: frontmatter `name` / `description` plus the Markdown body. */
data class ParsedSkillMarkdown(
    val name: String,
    val description: String,
    val body: String,
)
