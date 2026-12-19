package ai.duagenai.design.core.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ai.duagenai.design.core.model.CatalogPage
import ai.duagenai.design.core.model.CatalogSkill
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

    /**
     * One page of the shared skill catalog (`GET /api/skills/catalog`).
     * The default is an empty catalog, so a source without one stays honest.
     */
    suspend fun fetchCatalog(
        query: String = "",
        category: String? = null,
        limit: Int = CATALOG_PAGE_SIZE,
        offset: Int = 0,
    ): CatalogPage = CatalogPage(skills = emptyList(), total = 0, limit = limit, offset = offset)

    /** Copies a catalog entry into the caller's own skills (`POST /api/skills/install`). */
    suspend fun installSkill(slug: String): SkillItem =
        throw ApiError(status = 503, retryable = true, userMessage = "Skill catalog abhi available nahi hai.")
}

/** The catalog page size the Quick Skills sheet asks for. The server caps `limit` at 50. */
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

    override suspend fun installSkill(slug: String): SkillItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("slug", slug).toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/skills/install"), payload, label = "Install skill")
        parseSingleSkill(body)?.takeIf { it.id.isNotBlank() } ?: SkillItem(id = slug, title = slug)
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

    /** One catalog page. Throws [ApiError] on failure; the Quick Skills sheet shows it with Retry. */
    suspend fun fetchCatalog(query: String, category: String?, offset: Int, limit: Int = CATALOG_PAGE_SIZE): CatalogPage =
        skillsSource.fetchCatalog(query, category, limit, offset)

    /**
     * Installs [slug] from the catalog and puts the returned row into the
     * Loaded list (replacing an older row with the same id), so the composer
     * sees it without a reload.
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
