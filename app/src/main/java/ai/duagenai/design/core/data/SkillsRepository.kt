package ai.duagenai.design.core.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ai.duagenai.design.core.model.CatalogPage
import ai.duagenai.design.core.model.CatalogSkill
import ai.duagenai.design.core.model.ParsedSkillMarkdown
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.network.encodePathSegment
import ai.duagenai.design.core.network.unwrapList

sealed interface SkillsUiState {
    object Loading : SkillsUiState
    data class Loaded(val skills: List<SkillItem>) : SkillsUiState
    data class Error(val message: String, val retryable: Boolean = true) : SkillsUiState
}

interface SkillsDataSource : RemoteDataSource<SkillItem> {
    suspend fun fetch(agentId: String? = null): List<SkillItem>
    suspend fun update(item: SkillItem): SkillItem
    suspend fun generateSkill(description: String, title: String = ""): SkillItem

    /**
     * One page of the shared skill catalog (`GET /api/skills/catalog`). The list
     * never carries `bodyMd`; [fetchCatalogSkill] loads it for Details.
     * The default is an empty catalog, so a source without one stays honest.
     */
    suspend fun fetchCatalog(
        query: String = "",
        category: String? = null,
        limit: Int = CATALOG_PAGE_SIZE,
        offset: Int = 0,
    ): CatalogPage = CatalogPage(skills = emptyList(), total = 0, limit = limit, offset = offset)

    /** One catalog entry with its full `bodyMd` (`GET /api/skills/catalog/:slug`). */
    suspend fun fetchCatalogSkill(slug: String): CatalogSkill =
        throw ApiError(status = 404, retryable = false, userMessage = "Skill nahi mila.")

    /** Copies a catalog entry into the caller's own skills (`POST /api/skills/install`). */
    suspend fun installSkill(slug: String): SkillItem =
        throw ApiError(status = 503, retryable = true, userMessage = "Skill catalog abhi available nahi hai.")
}

/** The catalog page size the Skill Library asks for. The server caps `limit` at 50. */
const val CATALOG_PAGE_SIZE = 25

/**
 * The offset of the next page, or null when every row is already loaded.
 *
 * [loaded] is how many rows the list holds now. A short or empty page also ends
 * paging even if [total] says more exist, so a catalog that shrank between two
 * requests can never make the list ask forever.
 */
fun nextCatalogOffset(loaded: Int, total: Int, lastPageSize: Int = CATALOG_PAGE_SIZE, limit: Int = CATALOG_PAGE_SIZE): Int? =
    if (loaded >= total || lastPageSize < limit || lastPageSize == 0) null else loaded

/** Builds `/api/skills/catalog?q=&category=&limit=&offset=`, leaving out empty values. */
fun catalogPath(query: String, category: String?, limit: Int, offset: Int): String {
    val params = buildList {
        val q = query.trim()
        if (q.isNotEmpty()) add("q=" + encodePathSegment(q))
        val cat = category?.trim()?.lowercase().orEmpty()
        if (cat.isNotEmpty() && cat != "all") add("category=" + encodePathSegment(cat))
        add("limit=$limit")
        add("offset=${offset.coerceAtLeast(0)}")
    }
    return "/api/skills/catalog?" + params.joinToString("&")
}

private fun JSONObject.textOrEmpty(key: String): String =
    optString(key).takeIf { it.isNotBlank() && it != "null" }.orEmpty()

private fun parseCatalogItem(obj: JSONObject): CatalogSkill? {
    val slug = obj.textOrEmpty("slug").ifBlank { obj.textOrEmpty("id") }
    if (slug.isBlank()) return null
    return CatalogSkill(
        slug = slug,
        title = obj.textOrEmpty("title").ifBlank { slug },
        description = obj.textOrEmpty("description"),
        category = obj.textOrEmpty("category"),
        version = obj.textOrEmpty("version"),
        installed = obj.optBoolean("installed", false),
        bodyMd = obj.textOrEmpty("bodyMd").takeIf { obj.has("bodyMd") },
    )
}

/** Parses `{ skills, total, limit, offset, categories }`. Rows without a slug are dropped. */
fun parseCatalogPage(body: String): CatalogPage {
    val root = try {
        JSONObject(body.trim())
    } catch (e: Exception) {
        throw ApiError.forMalformedResponse("Skill catalog")
    }
    val arr = root.optJSONArray("skills")
    val skills = ArrayList<CatalogSkill>(arr?.length() ?: 0)
    if (arr != null) {
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(::parseCatalogItem)?.let { skills += it }
        }
    }
    val categoriesArr = root.optJSONArray("categories")
    val categories = buildList {
        if (categoriesArr != null) {
            for (i in 0 until categoriesArr.length()) {
                categoriesArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
    }
    return CatalogPage(
        skills = skills,
        total = root.optInt("total", skills.size).coerceAtLeast(skills.size),
        limit = root.optInt("limit", CATALOG_PAGE_SIZE),
        offset = root.optInt("offset", 0),
        categories = categories,
    )
}

/** Parses `{ "skill": catalogItem + bodyMd }` from the Details endpoint. */
fun parseCatalogDetail(body: String): CatalogSkill? = runCatching {
    val root = JSONObject(body.trim())
    parseCatalogItem(root.optJSONObject("skill") ?: root)?.let { it.copy(bodyMd = it.bodyMd.orEmpty()) }
}.getOrNull()

/**
 * Splits a `SKILL.md` file into YAML frontmatter and body.
 *
 * Only the two keys the backend stores are read (`name`, `description`), each a
 * single `key: value` line, with optional quotes. Anything else in the
 * frontmatter is ignored. A file without a closing `---` is treated as all
 * body, so a stray `---` never swallows the content. A missing name falls back
 * to the first `# Heading` of the body.
 */
fun parseSkillMarkdown(raw: String): ParsedSkillMarkdown {
    val text = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
    val lines = text.lines()
    var name = ""
    var description = ""
    var bodyStart = 0
    if (lines.firstOrNull()?.trim() == "---") {
        val close = lines.drop(1).indexOfFirst { it.trim() == "---" || it.trim() == "..." }
        if (close >= 0) {
            for (line in lines.subList(1, close + 1)) {
                val idx = line.indexOf(':')
                if (idx <= 0 || line.startsWith(" ") || line.startsWith("\t")) continue
                val key = line.substring(0, idx).trim().lowercase()
                val value = line.substring(idx + 1).trim().let { v ->
                    if (v.length >= 2 && ((v.startsWith('"') && v.endsWith('"')) || (v.startsWith('\'') && v.endsWith('\'')))) {
                        v.substring(1, v.length - 1)
                    } else v
                }
                when (key) {
                    "name" -> name = value
                    "description" -> description = value
                }
            }
            bodyStart = close + 2
        }
    }
    val body = lines.drop(bodyStart).joinToString("\n").trim()
    if (name.isBlank()) {
        name = body.lineSequence().firstOrNull { it.startsWith("# ") }?.removePrefix("# ")?.trim().orEmpty()
    }
    return ParsedSkillMarkdown(name = name.take(100), description = description.take(500), body = body)
}

/** A backend-valid skill id (`^[a-z0-9][a-z0-9-]{0,63}$`) from a display name, or "" when none fits. */
fun skillSlugOf(name: String): String =
    name.lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .take(64)
        .trimEnd('-')

class InMemorySkillsDataSource(
    seed: List<SkillItem> = emptyList(),
) : SkillsDataSource {
    private val items = seed.toMutableList()

    override suspend fun fetch(): List<SkillItem> = items.toList()
    override suspend fun fetch(agentId: String?): List<SkillItem> =
        if (agentId.isNullOrBlank()) items.toList() else items.filter { it.agentId == agentId }

    override suspend fun add(item: SkillItem): SkillItem {
        items.removeAll { it.id == item.id }
        items.add(item)
        return item
    }

    override suspend fun update(item: SkillItem): SkillItem {
        val idx = items.indexOfFirst { it.id == item.id }
        if (idx >= 0) items[idx] = item else items.add(item)
        return item
    }

    override suspend fun delete(id: String) {
        items.removeAll { it.id == id }
    }

    override suspend fun generateSkill(description: String, title: String): SkillItem =
        SkillItem(
            id = if (title.isNotBlank()) title.lowercase().replace(" ", "-") else "custom-skill",
            title = title.ifBlank { "Custom Skill" },
            summary = description.take(60),
            body = "Instructions for $description",
        )
}

class RemoteSkillsDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) : SkillsDataSource {
    override suspend fun fetch(): List<SkillItem> = fetch(null)

    override suspend fun fetch(agentId: String?): List<SkillItem> = withContext(Dispatchers.IO) {
        val path = if (!agentId.isNullOrBlank()) "/api/skills?agent_id=${encodePathSegment(agentId)}" else "/api/skills"
        val body = client.requestOrThrow("GET", ApiConfig.url(path), label = "Skills request")
        parseSkills(body)
    }

    override suspend fun add(item: SkillItem): SkillItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            if (item.id.isNotBlank()) put("id", item.id)
            put("agentId", item.agentId)
            put("title", item.title)
            put("summary", item.summary)
            put("body", item.body)
            put("enabled", item.enabled)
        }.toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/skills"), payload, label = "Create skill")
        parseSingleSkill(body) ?: item
    }

    override suspend fun update(item: SkillItem): SkillItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("title", item.title)
            put("summary", item.summary)
            put("body", item.body)
            put("enabled", item.enabled)
            put("agentId", item.agentId)
        }.toString()
        val body = client.requestOrThrow("PUT", ApiConfig.url("/api/skills/${encodePathSegment(item.id)}"), payload, label = "Update skill")
        parseSingleSkill(body) ?: item
    }

    override suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        client.requestOrThrow("DELETE", ApiConfig.url("/api/skills/${encodePathSegment(id)}"), label = "Delete skill")
        Unit
    }

    override suspend fun fetchCatalog(query: String, category: String?, limit: Int, offset: Int): CatalogPage =
        withContext(Dispatchers.IO) {
            val body = client.requestOrThrow(
                "GET",
                ApiConfig.url(catalogPath(query, category, limit, offset)),
                label = "Skill catalog",
            )
            parseCatalogPage(body)
        }

    override suspend fun fetchCatalogSkill(slug: String): CatalogSkill = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            "GET",
            ApiConfig.url("/api/skills/catalog/${encodePathSegment(slug)}"),
            label = "Skill details",
        )
        parseCatalogDetail(body) ?: throw ApiError.forMalformedResponse("Skill details")
    }

    override suspend fun installSkill(slug: String): SkillItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("slug", slug).toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/skills/install"), payload, label = "Install skill")
        parseSingleSkill(body)?.takeIf { it.id.isNotBlank() } ?: SkillItem(id = slug, title = slug)
    }

    override suspend fun generateSkill(description: String, title: String): SkillItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("description", description).put("title", title).toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/skills/generate"), payload, label = "Generate skill")
        parseSingleSkill(body) ?: SkillItem(id = "custom-skill", title = title.ifBlank { "Custom Skill" }, summary = description)
    }
}

fun parseSkills(body: String): List<SkillItem> {
    val arr = unwrapList(body, "skills", "Skills")
    val list = ArrayList<SkillItem>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        list += SkillItem(
            id = obj.optString("id"),
            agentId = obj.optString("agentId", OFFICIAL_AGENT_ID),
            title = obj.optString("title"),
            summary = obj.optString("summary", ""),
            body = obj.optString("body", ""),
            enabled = obj.optBoolean("enabled", true),
            isStarter = obj.optBoolean("isStarter", false),
            createdAt = obj.optString("createdAt").takeIf { it.isNotBlank() && it != "null" },
            updatedAt = obj.optString("updatedAt").takeIf { it.isNotBlank() && it != "null" },
        )
    }
    return list
}

fun parseSingleSkill(body: String): SkillItem? = runCatching {
    val root = JSONObject(body)
    val obj = root.optJSONObject("skill") ?: root
    SkillItem(
        id = obj.optString("id"),
        agentId = obj.optString("agentId", OFFICIAL_AGENT_ID),
        title = obj.optString("title"),
        summary = obj.optString("summary", ""),
        body = obj.optString("body", ""),
        enabled = obj.optBoolean("enabled", true),
        isStarter = obj.optBoolean("isStarter", false),
        createdAt = obj.optString("createdAt").takeIf { it.isNotBlank() && it != "null" },
        updatedAt = obj.optString("updatedAt").takeIf { it.isNotBlank() && it != "null" },
    )
}.getOrNull()

class SkillsRepository(
    dataSource: SkillsDataSource? = null,
) : BaseRemoteRepository<SkillItem, SkillsUiState>(
    source = dataSource ?: (if (TokenStore.token != null) RemoteSkillsDataSource() else InMemorySkillsDataSource()),
) {
    override fun loadingState(): SkillsUiState = SkillsUiState.Loading
    override fun loadedState(items: List<SkillItem>): SkillsUiState = SkillsUiState.Loaded(items)
    override fun errorState(message: String, retryable: Boolean): SkillsUiState = SkillsUiState.Error(message, retryable)
    override fun itemsOf(state: SkillsUiState): List<SkillItem>? = (state as? SkillsUiState.Loaded)?.skills
    override fun withId(item: SkillItem, id: String): SkillItem = item.copy(id = id)
    override val errorFallback: String = "Skills load nahi ho paye."

    val skillsSource: SkillsDataSource get() = source as SkillsDataSource

    suspend fun fetchForAgent(agentId: String): List<SkillItem> = skillsSource.fetch(agentId)

    suspend fun update(item: SkillItem): WriteResult = try {
        val updated = skillsSource.update(item)
        val current = (state.value as? SkillsUiState.Loaded)?.skills.orEmpty()
        val next = current.map { if (it.id == item.id) updated else it }
        _state.value = SkillsUiState.Loaded(next)
        WriteResult.Success
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        WriteResult.Failure(e.message ?: "Failed to update skill.")
    }

    suspend fun generateSkill(description: String, title: String = ""): SkillItem =
        skillsSource.generateSkill(description, title)

    /** One catalog page. Throws [ApiError] on failure; the Skill Library shows it with Retry. */
    suspend fun fetchCatalog(query: String, category: String?, offset: Int, limit: Int = CATALOG_PAGE_SIZE): CatalogPage =
        skillsSource.fetchCatalog(query, category, limit, offset)

    /** One catalog entry with its full Markdown body. */
    suspend fun fetchCatalogSkill(slug: String): CatalogSkill = skillsSource.fetchCatalogSkill(slug)

    /**
     * Installs [slug] from the catalog and puts the returned row into the
     * Loaded list (replacing an older row with the same id), so the Installed
     * tab and the composer see it without a reload.
     */
    suspend fun install(slug: String): WriteResult = try {
        val skill = skillsSource.installSkill(slug)
        upsertLoaded(skill)
        WriteResult.Success
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        WriteResult.Failure((e as? ApiError)?.userMessage ?: "Skill add nahi ho paya.")
    }

    /** `PUT /api/skills/:id` with only `enabled` changed (the `✓ Added` toggle). */
    suspend fun setEnabled(skill: SkillItem, enabled: Boolean): WriteResult = update(skill.copy(enabled = enabled))

    private fun upsertLoaded(skill: SkillItem) {
        val current = (state.value as? SkillsUiState.Loaded)?.skills
        if (current != null) {
            _state.value = SkillsUiState.Loaded(current.filterNot { it.id == skill.id } + skill)
        }
    }
}
