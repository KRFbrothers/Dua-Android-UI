package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.model.CatalogPage
import ai.duagenai.design.core.model.CatalogSkill
import ai.duagenai.design.core.model.CatalogSkillDetail
import ai.duagenai.design.core.model.GeneratedSkillDraft
import ai.duagenai.design.core.model.PluginCategory
import ai.duagenai.design.core.model.PluginItem
import ai.duagenai.design.core.model.PluginPage
import ai.duagenai.design.core.model.PluginSkillRef
import ai.duagenai.design.core.model.PluginToggleResult
import ai.duagenai.design.core.model.PluginType
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.encodePathSegment
import ai.duagenai.design.core.network.optNonBlankOrEmpty
import ai.duagenai.design.core.network.optNonBlankString
import ai.duagenai.design.core.network.optStringList
import ai.duagenai.design.core.network.unwrapList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface SkillImportResult {
    data class Success(
        val skill: SkillItem? = null,
    ) : SkillImportResult

    data object NotAvailable : SkillImportResult

    data class Failure(
        val message: String,
    ) : SkillImportResult
}

sealed interface SkillGenerateResult {
    data class Success(
        val draft: GeneratedSkillDraft,
    ) : SkillGenerateResult

    data class Failure(
        val message: String,
    ) : SkillGenerateResult
}

sealed interface SkillsUiState {
    object Loading : SkillsUiState

    data class Loaded(
        val skills: List<SkillItem>,
    ) : SkillsUiState

    data class Error(
        val message: String,
        val retryable: Boolean = true,
    ) : SkillsUiState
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

    /** Paginated catalog fetch with optional `installed=true` filter. */
    suspend fun fetchCatalog(
        query: String = "",
        category: String? = null,
        limit: Int = SKILLS_CATALOG_PAGE_SIZE,
        offset: Int = 0,
        installed: Boolean,
    ): CatalogPage = fetchCatalog(query = query, category = category, limit = limit, offset = offset)

    /** Lazy Level-2 detail fetch (`GET /api/skills/catalog/:slug`), called only on selection. */
    suspend fun fetchCatalogDetail(slug: String): CatalogSkillDetail =
        throw ApiError(status = 503, retryable = true, userMessage = "Skill details are not available right now.")

    /** Copies a catalog entry into the caller's own skills (`POST /api/skills/install`). */
    suspend fun installSkill(slug: String): SkillItem =
        throw ApiError(status = 503, retryable = true, userMessage = "The skill catalog is not available right now.")

    /** Generates a skill draft from a description (`POST /api/skills/generate`). */
    suspend fun generateSkill(
        description: String,
        title: String = "",
    ): GeneratedSkillDraft =
        throw ApiError(status = 503, retryable = true, userMessage = "Skill generation is not available right now.")

    /** Imports a skill from a GitHub repository URL (`POST /api/skills/import`). */
    suspend fun importSkillFromGitHub(url: String): SkillItem? =
        throw ApiError(status = 501, retryable = false, userMessage = "Skill import is not available yet.")

    /** Imports a skill from a `.zip` or `.skill` package (`POST /api/skills/import`). */
    suspend fun importSkillPackage(
        fileName: String,
        contentBase64: String,
        mimeType: String,
    ): SkillItem? = throw ApiError(status = 501, retryable = false, userMessage = "Skill import is not available yet.")

    /** One page of the Plugins Hub (`GET /api/plugins`). A source without it reports it as unavailable. */
    suspend fun listPlugins(
        category: PluginCategory = PluginCategory.All,
        query: String = "",
        limit: Int = PLUGINS_PAGE_SIZE,
        offset: Int = 0,
    ): PluginPage = throw ApiError(status = 503, retryable = true, userMessage = "Plugins Hub is not available yet.")

    /**
     * Turns a pack or connector on or off (`POST /api/plugins/:id/toggle`).
     * [enabled] null flips the current state.
     */
    suspend fun togglePlugin(
        id: String,
        enabled: Boolean? = null,
    ): PluginToggleResult =
        throw ApiError(status = 503, retryable = true, userMessage = "Plugins Hub is not available yet.")
}

/** Shared default catalog page size used by the agent catalog. The server caps `limit` at 50. */
const val CATALOG_PAGE_SIZE = 25

/** Default page size for the 3-level progressive skills catalog (`GET /api/skills/catalog`). */
const val SKILLS_CATALOG_PAGE_SIZE = 20

/**
 * The offset of the next page, or null when every row is already loaded.
 *
 * [loaded] is how many rows the list holds now. A short or empty page also ends
 * paging even if [total] says more exist, so a catalog that shrank between two
 * requests can never make the list ask forever.
 */
fun nextCatalogOffset(
    loaded: Int,
    total: Int,
    lastPageSize: Int = CATALOG_PAGE_SIZE,
    limit: Int = CATALOG_PAGE_SIZE,
): Int? = if (loaded >= total || lastPageSize < limit || lastPageSize == 0) null else loaded

/** Builds `/api/skills/catalog?q=&category=&limit=&offset=&installed=`, leaving out empty values. */
fun catalogPath(
    query: String,
    category: String?,
    limit: Int,
    offset: Int,
    installed: Boolean = false,
): String {
    val params =
        buildList {
            val q = query.trim()
            if (q.isNotEmpty()) add("q=" + encodePathSegment(q))
            val cat = category?.trim()?.lowercase().orEmpty()
            if (cat.isNotEmpty() && cat != "all") add("category=" + encodePathSegment(cat))
            add("limit=$limit")
            add("offset=${offset.coerceAtLeast(0)}")
            if (installed) add("installed=true")
        }
    return "/api/skills/catalog?" + params.joinToString("&")
}

internal data class ParsedCatalogEnvelope<T>(
    val items: List<T>,
    val total: Int,
    val limit: Int,
    val offset: Int,
    val categories: List<String>,
    val hasMore: Boolean,
    val nextOffset: Int?,
)

internal fun <T> parseCatalogEnvelope(
    body: String,
    itemsKey: String,
    label: String,
    defaultLimit: Int = CATALOG_PAGE_SIZE,
    fallbackItemsKey: String? = null,
    parseItem: (JSONObject) -> T?,
): ParsedCatalogEnvelope<T> {
    val root =
        try {
            JSONObject(body.trim())
        } catch (_: Exception) {
            throw ApiError.forMalformedResponse(label)
        }
    val arr = root.optJSONArray(itemsKey) ?: fallbackItemsKey?.let { root.optJSONArray(it) }
    val items = ArrayList<T>(arr?.length() ?: 0)
    if (arr != null) {
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(parseItem)?.let { items += it }
        }
    }
    val categories = root.optJSONArray("categories")?.optStringList().orEmpty()
    val limit = root.optInt("limit", defaultLimit)
    val offset = root.optInt("offset", 0)
    val total = root.optInt("total", items.size).coerceAtLeast(items.size)
    val hasMore: Boolean
    val nextOffset: Int?
    if (root.has("has_more")) {
        hasMore = root.optBoolean("has_more", false)
        nextOffset =
            if (hasMore) {
                if (!root.isNull("next_offset") && root.has("next_offset")) {
                    root.optInt("next_offset", offset + items.size)
                } else {
                    offset + items.size
                }
            } else {
                null
            }
    } else {
        nextOffset =
            nextCatalogOffset(
                loaded = offset + items.size,
                total = total,
                lastPageSize = items.size,
                limit = limit,
            )
        hasMore = nextOffset != null
    }
    return ParsedCatalogEnvelope(
        items = items,
        total = total,
        limit = limit,
        offset = offset,
        categories = categories,
        hasMore = hasMore,
        nextOffset = nextOffset,
    )
}

private fun parseCatalogItem(obj: JSONObject): CatalogSkill? {
    val slug = obj.optNonBlankString("slug") ?: obj.optNonBlankString("id") ?: return null
    val title = obj.optNonBlankString("name") ?: obj.optNonBlankString("title") ?: slug
    val version = obj.optNonBlankString("current_version") ?: obj.optNonBlankOrEmpty("version")
    val installed =
        if (obj.has("is_installed")) {
            obj.optBoolean("is_installed", false)
        } else {
            obj.optBoolean("installed", false)
        }
    return CatalogSkill(
        slug = slug,
        title = title,
        description = obj.optNonBlankOrEmpty("description"),
        category = obj.optNonBlankOrEmpty("category"),
        version = version,
        installed = installed,
        tags = obj.optJSONArray("tags")?.optStringList().orEmpty(),
        allowedTools = obj.optJSONArray("allowed_tools")?.optStringList().orEmpty(),
        isOfficial = obj.optBoolean("is_official", false),
        isPinned = obj.optBoolean("is_pinned", false),
        pinnedVersion = obj.optNonBlankString("pinned_version"),
        updatedAt = obj.optNonBlankString("updated_at"),
    )
}

/**
 * Parses `{ items, total, limit, offset, has_more, next_offset, categories }`
 * (and legacy `{ skills, ... }`). Rows without a slug are dropped.
 */
fun parseCatalogPage(body: String): CatalogPage {
    val page =
        parseCatalogEnvelope(
            body = body,
            itemsKey = "items",
            fallbackItemsKey = "skills",
            label = "Skill catalog",
            defaultLimit = SKILLS_CATALOG_PAGE_SIZE,
            parseItem = ::parseCatalogItem,
        )
    return CatalogPage(
        skills = page.items,
        total = page.total,
        limit = page.limit,
        offset = page.offset,
        categories = page.categories,
        hasMore = page.hasMore,
        nextOffset = page.nextOffset,
    )
}

/** Parses `GET /api/skills/catalog/:slug` (`{ skill: { ..., body_markdown } }`). */
fun parseCatalogSkillDetail(body: String): CatalogSkillDetail {
    val root =
        try {
            JSONObject(body.trim())
        } catch (_: Exception) {
            throw ApiError.forMalformedResponse("Skill detail")
        }
    val obj = root.optJSONObject("skill") ?: root
    val skill = parseCatalogItem(obj) ?: throw ApiError.forMalformedResponse("Skill detail")
    val version = obj.optNonBlankString("version") ?: skill.version
    val resources = obj.optJSONArray("resources_manifest")?.optStringList().orEmpty()
    return CatalogSkillDetail(
        skill = skill,
        bodyMarkdown = obj.optString("body_markdown", ""),
        version = version,
        resourcesManifest = resources,
        contentSha256 = obj.optNonBlankOrEmpty("content_sha256"),
    )
}

/** Default page size for the Plugins Hub (`GET /api/plugins`). The server caps `limit` at 50. */
const val PLUGINS_PAGE_SIZE = 20

/** Builds `/api/plugins?category=&q=&limit=&offset=`, leaving out an empty query and `all`. */
fun pluginsPath(
    category: PluginCategory,
    query: String,
    limit: Int,
    offset: Int,
): String {
    val params =
        buildList {
            if (category != PluginCategory.All) add("category=" + encodePathSegment(category.query))
            val q = query.trim()
            if (q.isNotEmpty()) add("q=" + encodePathSegment(q))
            add("limit=${limit.coerceIn(1, 50)}")
            add("offset=${offset.coerceAtLeast(0)}")
        }
    return "/api/plugins?" + params.joinToString("&")
}

private fun parsePluginSkillRef(obj: JSONObject): PluginSkillRef? {
    val slug = obj.optNonBlankString("slug") ?: return null
    return PluginSkillRef(
        slug = slug,
        name = obj.optNonBlankString("name") ?: slug,
        enabled = obj.optBoolean("enabled", false),
    )
}

internal fun parsePluginItem(obj: JSONObject): PluginItem? {
    val id = obj.optNonBlankString("id") ?: obj.optNonBlankString("slug") ?: return null
    val slug = obj.optNonBlankString("slug") ?: id
    val skills = ArrayList<PluginSkillRef>()
    obj.optJSONArray("items")?.let { arr ->
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(::parsePluginSkillRef)?.let { skills += it }
        }
    }
    val type = PluginType.fromWire(obj.optNonBlankString("type"))
    return PluginItem(
        id = id,
        type = type,
        slug = slug,
        title = obj.optNonBlankString("title") ?: slug,
        description = obj.optNonBlankOrEmpty("description"),
        category = obj.optNonBlankOrEmpty("category"),
        iconName = obj.optNonBlankOrEmpty("icon_name"),
        connected = obj.optBoolean("connected", false),
        skillCount = obj.optInt("skill_count", skills.size).coerceAtLeast(0),
        skills = skills,
        transport = obj.optNonBlankString("transport"),
        official = obj.optJSONObject("meta")?.optBoolean("official", false) ?: false,
    )
}

/**
 * Parses `{ items, total, limit, offset, has_more, next_offset, connected_count }` from `GET /api/plugins`.
 * Rows without an id or slug are dropped.
 */
fun parsePluginPage(body: String): PluginPage {
    val page =
        parseCatalogEnvelope(
            body = body,
            itemsKey = "items",
            label = "Plugins",
            defaultLimit = PLUGINS_PAGE_SIZE,
            parseItem = ::parsePluginItem,
        )
    val root = JSONObject(body.trim())
    return PluginPage(
        items = page.items,
        total = page.total,
        limit = page.limit,
        offset = page.offset,
        hasMore = page.hasMore,
        nextOffset = page.nextOffset,
        connectedCount = root.optInt("connected_count", page.items.count { it.connected }).coerceAtLeast(0),
    )
}

/** Parses `POST /api/plugins/:id/toggle` (`{ plugin, type, id, enabled, status }`). */
fun parsePluginToggleResult(body: String): PluginToggleResult {
    val root =
        try {
            JSONObject(body.trim())
        } catch (_: Exception) {
            throw ApiError.forMalformedResponse("Plugin toggle")
        }
    val plugin = root.optJSONObject("plugin")?.let(::parsePluginItem)
    val id = root.optNonBlankString("id") ?: plugin?.id ?: throw ApiError.forMalformedResponse("Plugin toggle")
    val enabled =
        if (root.has("enabled")) {
            root.optBoolean("enabled", false)
        } else {
            root.optString("status") == "connected"
        }
    return PluginToggleResult(
        id = id,
        type = PluginType.fromWire(root.optNonBlankString("type") ?: plugin?.type?.name),
        enabled = enabled,
        plugin = plugin,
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

    override suspend fun fetch(agentId: String?): List<SkillItem> =
        withContext(Dispatchers.IO) {
            val path =
                if (!agentId.isNullOrBlank()) {
                    "/api/skills?agent_id=${encodePathSegment(agentId)}"
                } else {
                    "/api/skills"
                }
            val body = client.requestOrThrow("GET", ApiConfig.url(path), label = "Skills request")
            parseSkills(body)
        }

    override suspend fun add(item: SkillItem): SkillItem =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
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

    override suspend fun update(item: SkillItem): SkillItem =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        put("title", item.title)
                        put("summary", item.summary)
                        put("body", item.body)
                        put("enabled", item.enabled)
                        put("agentId", item.agentId)
                    }.toString()
            val body =
                client.requestOrThrow(
                    "PUT",
                    ApiConfig.url("/api/skills/${encodePathSegment(item.id)}"),
                    payload,
                    label = "Update skill",
                )
            parseSingleSkill(body) ?: item
        }

    override suspend fun delete(id: String) =
        withContext(Dispatchers.IO) {
            client
                .requestOrThrow("DELETE", ApiConfig.url("/api/skills/${encodePathSegment(id)}"), label = "Delete skill")
            Unit
        }

    override suspend fun fetchCatalog(
        query: String,
        category: String?,
        limit: Int,
        offset: Int,
    ): CatalogPage = fetchCatalog(query = query, category = category, limit = limit, offset = offset, installed = false)

    override suspend fun fetchCatalog(
        query: String,
        category: String?,
        limit: Int,
        offset: Int,
        installed: Boolean,
    ): CatalogPage =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    "GET",
                    ApiConfig.url(catalogPath(query, category, limit, offset, installed)),
                    label = "Skill catalog",
                )
            parseCatalogPage(body)
        }

    override suspend fun fetchCatalogDetail(slug: String): CatalogSkillDetail =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    "GET",
                    ApiConfig.url("/api/skills/catalog/${encodePathSegment(slug)}"),
                    label = "Skill detail",
                )
            parseCatalogSkillDetail(body)
        }

    override suspend fun installSkill(slug: String): SkillItem =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("slug", slug).toString()
            val body =
                client.requestOrThrow("POST", ApiConfig.url("/api/skills/install"), payload, label = "Install skill")
            parseSingleSkill(body)?.takeIf { it.id.isNotBlank() } ?: SkillItem(id = slug, title = slug)
        }

    override suspend fun generateSkill(
        description: String,
        title: String,
    ): GeneratedSkillDraft =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        if (title.isNotBlank()) put("title", title.trim())
                        put("description", description.trim())
                    }.toString()
            val body =
                client.requestOrThrow(
                    "POST",
                    ApiConfig.url("/api/skills/generate"),
                    payload,
                    label = "Generate skill",
                )
            parseGeneratedSkillDraft(body)
        }

    override suspend fun importSkillFromGitHub(url: String): SkillItem? =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("github_url", url.trim()).toString()
            val body =
                client.requestOrThrow(
                    "POST",
                    ApiConfig.url("/api/skills/import"),
                    payload,
                    label = "Import skill",
                )
            parseSingleSkill(body)?.takeIf { it.id.isNotBlank() }
        }

    override suspend fun importSkillPackage(
        fileName: String,
        contentBase64: String,
        mimeType: String,
    ): SkillItem? =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        put("filename", fileName)
                        put("mime_type", mimeType)
                        put("content_base64", contentBase64)
                    }.toString()
            val body =
                client.requestOrThrow(
                    "POST",
                    ApiConfig.url("/api/skills/import"),
                    payload,
                    label = "Import skill",
                )
            parseSingleSkill(body)?.takeIf { it.id.isNotBlank() }
        }

    override suspend fun listPlugins(
        category: PluginCategory,
        query: String,
        limit: Int,
        offset: Int,
    ): PluginPage =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    "GET",
                    ApiConfig.url(pluginsPath(category, query, limit, offset)),
                    label = "Plugins",
                )
            parsePluginPage(body)
        }

    override suspend fun togglePlugin(
        id: String,
        enabled: Boolean?,
    ): PluginToggleResult =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().apply { if (enabled != null) put("enabled", enabled) }.toString()
            val body =
                client.requestOrThrow(
                    "POST",
                    ApiConfig.url("/api/plugins/${encodePathSegment(id)}/toggle"),
                    payload,
                    label = "Plugin toggle",
                )
            parsePluginToggleResult(body)
        }
}

/** Parses `POST /api/skills/generate` (`{ skill: { title, summary, body } }`). */
fun parseGeneratedSkillDraft(body: String): GeneratedSkillDraft {
    val root =
        try {
            JSONObject(body.trim())
        } catch (_: Exception) {
            throw ApiError.forMalformedResponse("Generated skill")
        }
    val obj = root.optJSONObject("skill") ?: root
    val title =
        obj.optNonBlankString("title") ?: obj.optNonBlankString("name")
            ?: throw ApiError.forMalformedResponse("Generated skill")
    return GeneratedSkillDraft(
        title = title,
        summary = obj.optNonBlankString("summary") ?: obj.optNonBlankOrEmpty("description"),
        body = obj.optNonBlankString("body") ?: obj.optNonBlankOrEmpty("body_markdown"),
    )
}

fun parseSkills(body: String): List<SkillItem> {
    val arr = unwrapList(body, "skills", "Skills")
    val list = ArrayList<SkillItem>(arr.length())
    for (i in 0 until arr.length()) {
        list += skillFromJson(arr.optJSONObject(i) ?: continue)
    }
    return list
}

fun parseSingleSkill(body: String): SkillItem? =
    runCatching {
        val root = JSONObject(body)
        skillFromJson(root.optJSONObject("skill") ?: root)
    }.getOrNull()

private fun skillFromJson(obj: JSONObject): SkillItem {
    val id = obj.optNonBlankString("id") ?: obj.optNonBlankOrEmpty("slug")
    val title = obj.optNonBlankString("title") ?: obj.optNonBlankString("name") ?: id
    val summary = obj.optNonBlankString("summary") ?: obj.optNonBlankOrEmpty("description")
    val enabled =
        when {
            obj.has("enabled") -> obj.optBoolean("enabled", true)
            obj.has("is_installed") -> obj.optBoolean("is_installed", true)
            else -> true
        }
    return SkillItem(
        id = id,
        agentId = obj.optString("agentId", OFFICIAL_AGENT_ID),
        title = title,
        summary = summary,
        body = obj.optString("body", ""),
        enabled = enabled,
        isStarter = obj.optBoolean("isStarter", false),
        createdAt = obj.optNonBlankString("createdAt"),
        updatedAt = obj.optNonBlankString("updatedAt") ?: obj.optNonBlankString("updated_at"),
    )
}

class SkillsRepository(
    dataSource: SkillsDataSource? = null,
) : BaseRemoteRepository<SkillItem, SkillsUiState>(
        source = dataSource ?: (if (TokenStore.token != null) RemoteSkillsDataSource() else InMemorySkillsDataSource()),
    ) {
    override fun loadingState(): SkillsUiState = SkillsUiState.Loading

    override fun loadedState(items: List<SkillItem>): SkillsUiState = SkillsUiState.Loaded(items)

    override fun errorState(
        message: String,
        retryable: Boolean,
    ): SkillsUiState = SkillsUiState.Error(message, retryable)

    override fun itemsOf(state: SkillsUiState): List<SkillItem>? = (state as? SkillsUiState.Loaded)?.skills

    override fun withId(
        item: SkillItem,
        id: String,
    ): SkillItem = item.copy(id = id)

    override val errorFallback: String = "Could not load skills."

    val skillsSource: SkillsDataSource get() = source as SkillsDataSource

    suspend fun update(item: SkillItem): WriteResult =
        try {
            val updated = skillsSource.update(item)
            val current = (state.value as? SkillsUiState.Loaded)?.skills.orEmpty()
            val next = current.map { if (it.id == item.id) updated else it }
            mutableState.value = SkillsUiState.Loaded(next)
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            WriteResult.Failure((e as? ApiError)?.userMessage ?: "Failed to update skill.")
        }

    /** One catalog page. Throws [ApiError] on failure; the Quick Skills sheet shows it with Retry. */
    suspend fun fetchCatalog(
        query: String,
        category: String?,
        offset: Int,
        limit: Int = SKILLS_CATALOG_PAGE_SIZE,
        installed: Boolean = false,
    ): CatalogPage =
        if (installed) {
            skillsSource.fetchCatalog(query, category, limit, offset, installed = true)
        } else {
            skillsSource.fetchCatalog(query, category, limit, offset)
        }

    /** Lazy Level-2 detail for one catalog skill. Throws [ApiError] on failure. */
    suspend fun fetchCatalogDetail(slug: String): CatalogSkillDetail = skillsSource.fetchCatalogDetail(slug)

    /**
     * Installs [slug] from the catalog and puts the returned row into the
     * Loaded list (replacing an older row with the same id), so the composer
     * sees it without a reload.
     */
    suspend fun install(slug: String): WriteResult =
        try {
            val skill = skillsSource.installSkill(slug)
            upsertLoaded(skill)
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            WriteResult.Failure((e as? ApiError)?.userMessage ?: "Could not add the skill.")
        }

    /** `PUT /api/skills/:id` with only `enabled` changed (the `✓ Added` toggle). */
    suspend fun setEnabled(
        skill: SkillItem,
        enabled: Boolean,
    ): WriteResult = update(skill.copy(enabled = enabled))

    /** Generates a skill draft via `POST /api/skills/generate`. */
    suspend fun generateSkill(
        description: String,
        title: String = "",
    ): SkillGenerateResult =
        try {
            SkillGenerateResult.Success(skillsSource.generateSkill(description = description, title = title))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SkillGenerateResult.Failure((e as? ApiError)?.userMessage ?: "Could not generate skill.")
        }

    /** Imports a skill from a GitHub repository URL via `POST /api/skills/import`. */
    suspend fun importFromGitHub(url: String): SkillImportResult =
        try {
            val skill = skillsSource.importSkillFromGitHub(url)
            skill?.let(::upsertLoaded)
            SkillImportResult.Success(skill)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            if (e.status == 404 || e.status == 501) {
                SkillImportResult.NotAvailable
            } else {
                SkillImportResult.Failure(e.userMessage)
            }
        } catch (_: Exception) {
            SkillImportResult.Failure("Could not import skill.")
        }

    /** Imports a skill package (`.zip` / `.skill`) via `POST /api/skills/import`. */
    suspend fun importPackage(
        fileName: String,
        contentBase64: String,
        mimeType: String,
    ): SkillImportResult =
        try {
            val skill = skillsSource.importSkillPackage(fileName, contentBase64, mimeType)
            skill?.let(::upsertLoaded)
            SkillImportResult.Success(skill)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            if (e.status == 404 || e.status == 501) {
                SkillImportResult.NotAvailable
            } else {
                SkillImportResult.Failure(e.userMessage)
            }
        } catch (_: Exception) {
            SkillImportResult.Failure("Could not import skill.")
        }

    private fun upsertLoaded(skill: SkillItem) {
        val current = (state.value as? SkillsUiState.Loaded)?.skills
        if (current != null) {
            mutableState.value = SkillsUiState.Loaded(current.filterNot { it.id == skill.id } + skill)
        }
    }

    /** One Plugins Hub page (`GET /api/plugins`). Throws [ApiError] on failure. */
    suspend fun listPlugins(
        category: PluginCategory = PluginCategory.All,
        query: String = "",
        limit: Int = PLUGINS_PAGE_SIZE,
        offset: Int = 0,
    ): PluginPage = skillsSource.listPlugins(category = category, query = query, limit = limit, offset = offset)

    /** Turns a pack or connector on or off (`POST /api/plugins/:id/toggle`). Throws [ApiError] on failure. */
    suspend fun togglePlugin(
        id: String,
        enabled: Boolean? = null,
    ): PluginToggleResult = skillsSource.togglePlugin(id = id, enabled = enabled)
}
