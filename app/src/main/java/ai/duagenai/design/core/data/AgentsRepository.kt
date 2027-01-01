package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.DUA_AI_OLD_TITLE
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.nowLabel
import ai.duagenai.design.core.model.AgentCatalogItem
import ai.duagenai.design.core.model.AgentCatalogPage
import ai.duagenai.design.core.model.AgentInstructionItem
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.CreatedTeam
import ai.duagenai.design.core.model.TeamCreateRequest
import ai.duagenai.design.core.model.TeamTemplate
import ai.duagenai.design.core.model.TeamTemplateAgent
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.encodePathSegment
import ai.duagenai.design.core.network.optNonBlankOrEmpty
import ai.duagenai.design.core.network.optNonBlankString
import ai.duagenai.design.core.network.optStringList
import ai.duagenai.design.core.network.optTrimmedString
import ai.duagenai.design.core.network.unwrapList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

const val AGENT_KIND_PERSONAL = "personal"
const val AGENT_KIND_TEAM = "team"

/** The agent's `kind` from the backend; anything but `"team"` is personal. */
internal fun agentKindOf(obj: JSONObject): String =
    if (obj.optString("kind").trim().equals(AGENT_KIND_TEAM, ignoreCase = true)) {
        AGENT_KIND_TEAM
    } else {
        AGENT_KIND_PERSONAL
    }

/**
 * The agent's `editable` flag. A missing flag means editable, except on the
 * official agent: only the Dua AI owner may edit it, so it must say so.
 */
internal fun agentEditableOf(obj: JSONObject): Boolean =
    obj.optBoolean("editable", !obj.optBoolean("isOfficial", false))

/**
 * True when this account may create team agents: the official agent is
 * editable only for the Dua AI owner, the one account that creates them.
 */
fun canCreateTeamAgents(agents: List<AgentItem>): Boolean = agents.any { it.isOfficial && it.editable }

sealed interface AgentsUiState {
    object Loading : AgentsUiState

    data class Loaded(
        val agents: List<AgentItem>,
    ) : AgentsUiState

    data class Error(
        val message: String,
        val retryable: Boolean = true,
    ) : AgentsUiState
}

interface AgentsDataSource : RemoteDataSource<AgentItem> {
    suspend fun update(item: AgentItem): AgentItem

    suspend fun generatePrompt(
        description: String,
        name: String = "",
        mode: String = "auto",
    ): String

    suspend fun fetchInstructions(agentId: String): List<AgentInstructionItem>

    suspend fun addInstruction(
        agentId: String,
        instruction: String,
        isActive: Boolean = true,
    ): AgentInstructionItem

    suspend fun updateInstruction(
        agentId: String,
        instructionId: String,
        instruction: String,
        isActive: Boolean,
    ): AgentInstructionItem

    suspend fun deleteInstruction(
        agentId: String,
        instructionId: String,
    )

    suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem>

    suspend fun addTrigger(
        agentId: String,
        triggerType: String,
        cronExpr: String?,
        prompt: String,
        conversationId: String?,
        enabled: Boolean,
    ): AgentTriggerItem

    suspend fun updateTrigger(
        agentId: String,
        triggerId: String,
        triggerType: String,
        cronExpr: String?,
        prompt: String,
        conversationId: String?,
        enabled: Boolean,
    ): AgentTriggerItem

    suspend fun deleteTrigger(
        agentId: String,
        triggerId: String,
    )

    suspend fun runTrigger(
        agentId: String,
        triggerId: String,
    ): AgentTriggerItem

    /**
     * One page of the shared agent catalog (`GET /api/agents/catalog`). The list
     * never carries `systemPrompt`; [fetchCatalogAgent] loads it for the preview.
     * The default is an empty catalog, so a source without one stays honest.
     */
    suspend fun fetchCatalog(
        query: String = "",
        category: String? = null,
        limit: Int = CATALOG_PAGE_SIZE,
        offset: Int = 0,
    ): AgentCatalogPage = AgentCatalogPage(agents = emptyList(), total = 0, limit = limit, offset = offset)

    /** One catalog agent with its `systemPrompt` (`GET /api/agents/catalog/:slug`). */
    suspend fun fetchCatalogAgent(slug: String): AgentCatalogItem =
        throw ApiError(status = 404, retryable = false, userMessage = "Agent not found.")

    /** Copies a catalog agent into the caller's own agents (`POST /api/agents/install`). */
    suspend fun installAgent(slug: String): AgentItem =
        throw ApiError(status = 503, retryable = true, userMessage = "The agent catalog is not available right now.")

    /** Agent team templates (`GET /api/teams/templates`). The default is none, so a source without them stays honest. */
    suspend fun fetchTeamTemplates(): List<TeamTemplate> = emptyList()

    /**
     * Creates a team in one call (`POST /api/teams`): the agents are installed, the group is made,
     * and the agents are assigned. The group owner pays for its AI.
     */
    suspend fun createTeam(request: TeamCreateRequest): CreatedTeam =
        throw ApiError(status = 503, retryable = true, userMessage = "Agent teams are not available right now.")
}

/** Builds `/api/agents/catalog?q=&category=&limit=&offset=`, leaving out empty values. */
fun agentCatalogPath(
    query: String,
    category: String?,
    limit: Int,
    offset: Int,
): String = catalogPath(query, category, limit, offset).replaceFirst("/api/skills/catalog?", "/api/agents/catalog?")

private fun parseAgentCatalogItem(obj: JSONObject): AgentCatalogItem? {
    val slug = obj.optNonBlankString("slug") ?: return null
    return AgentCatalogItem(
        slug = slug,
        name = obj.optNonBlankString("name") ?: slug,
        description = obj.optNonBlankOrEmpty("description"),
        category = obj.optNonBlankOrEmpty("category"),
        mode = obj.optNonBlankString("mode") ?: "auto",
        version = obj.optNonBlankOrEmpty("version"),
        installed = obj.optBoolean("installed", false),
        systemPrompt = if (obj.has("systemPrompt")) obj.optNonBlankOrEmpty("systemPrompt") else null,
    )
}

/** Parses `{ agents, total, limit, offset, categories }`. Rows without a slug are dropped. */
fun parseAgentCatalogPage(body: String): AgentCatalogPage {
    val page =
        parseCatalogEnvelope(body, itemsKey = "agents", label = "Agent catalog", parseItem = ::parseAgentCatalogItem)
    return AgentCatalogPage(
        agents = page.items,
        total = page.total,
        limit = page.limit,
        offset = page.offset,
        categories = page.categories,
    )
}

/** Parses `{ "agent": catalogItem + systemPrompt }` from the preview endpoint. */
fun parseAgentCatalogDetail(body: String): AgentCatalogItem? =
    runCatching {
        val root = JSONObject(body.trim())
        parseAgentCatalogItem(root.optJSONObject("agent") ?: root)?.let {
            it.copy(systemPrompt = it.systemPrompt.orEmpty())
        }
    }.getOrNull()

const val TEAM_TITLE_MAX = 100

/** The JSON body of [request]; empty or null fields are left out, as the server expects. */
fun teamCreatePayload(request: TeamCreateRequest): String =
    JSONObject()
        .apply {
            request.templateSlug?.let { put("templateSlug", it) }
            request.title
                ?.trim()
                ?.replace(Regex("\\s+"), " ")
                ?.takeIf { it.isNotEmpty() }
                ?.let { put("title", it) }
            request.agentSlugs?.let { put("agentSlugs", JSONArray(it)) }
        }.toString()

/** Parses `{ templates: [...] }`. Rows without a slug or without agents are dropped. */
fun parseTeamTemplates(body: String): List<TeamTemplate> {
    val root =
        try {
            JSONObject(body.trim())
        } catch (e: Exception) {
            throw ApiError.forMalformedResponse("Team templates")
        }
    val arr = root.optJSONArray("templates") ?: throw ApiError.forMalformedResponse("Team templates")
    return (0 until arr.length()).mapNotNull { index ->
        val row = arr.optJSONObject(index) ?: return@mapNotNull null
        val slug = row.optNonBlankString("slug") ?: return@mapNotNull null
        val agentsArr = row.optJSONArray("agents")
        val agents =
            (0 until (agentsArr?.length() ?: 0)).mapNotNull { i ->
                val agent = agentsArr?.optJSONObject(i) ?: return@mapNotNull null
                val agentSlug = agent.optNonBlankString("slug") ?: return@mapNotNull null
                TeamTemplateAgent(
                    agentSlug,
                    agent.optNonBlankString("name") ?: agentSlug,
                    agent.optBoolean("available", true),
                )
            }
        if (agents.isEmpty()) return@mapNotNull null
        TeamTemplate(
            slug = slug,
            name = row.optNonBlankString("name") ?: slug,
            description = row.optNonBlankOrEmpty("description"),
            category = row.optNonBlankOrEmpty("category"),
            tags = row.optJSONArray("tags")?.optStringList().orEmpty(),
            agents = agents,
        )
    }
}

/** Parses `201 { conversation, agents, members }` from `POST /api/teams`, or null when it has no conversation id. */
fun parseCreatedTeam(body: String): CreatedTeam? =
    runCatching {
        val root = JSONObject(body.trim())
        val conversation = root.getJSONObject("conversation")
        val id = conversation.optTrimmedString("id") ?: return null
        val agents = root.optJSONArray("agents")
        CreatedTeam(
            conversationId = id,
            title = conversation.optNonBlankOrEmpty("title"),
            agentSlugs =
                (0 until (agents?.length() ?: 0)).mapNotNull {
                    agents?.optJSONObject(it)?.optNonBlankString("slug")
                },
        )
    }.getOrNull()

class InMemoryAgentsDataSource(
    seed: List<AgentItem> = emptyList(),
) : AgentsDataSource {
    private val items = seed.toMutableList()
    private val instructions = mutableMapOf<String, MutableList<AgentInstructionItem>>()
    private val triggers = mutableMapOf<String, MutableList<AgentTriggerItem>>()

    override suspend fun fetch(): List<AgentItem> = items.toList()

    override suspend fun add(item: AgentItem): AgentItem {
        items.removeAll { it.id == item.id }
        items.add(item)
        return item
    }

    override suspend fun update(item: AgentItem): AgentItem {
        val idx = items.indexOfFirst { it.id == item.id }
        if (idx >= 0) items[idx] = item else items.add(item)
        return item
    }

    override suspend fun delete(id: String) {
        if (isOfficialAgentId(id)) {
            throw IllegalStateException("Official agent cannot be deleted.")
        }
        items.removeAll { it.id == id }
    }

    override suspend fun generatePrompt(
        description: String,
        name: String,
        mode: String,
    ): String = "You are $name, a specialized assistant designed to $description."

    override suspend fun fetchInstructions(agentId: String): List<AgentInstructionItem> =
        instructions[agentId]?.toList().orEmpty()

    override suspend fun addInstruction(
        agentId: String,
        instruction: String,
        isActive: Boolean,
    ): AgentInstructionItem {
        val item =
            AgentInstructionItem(
                java.util.UUID
                    .randomUUID()
                    .toString(),
                agentId,
                instruction,
                isActive,
            )
        instructions.getOrPut(agentId) { mutableListOf() }.add(item)
        return item
    }

    override suspend fun updateInstruction(
        agentId: String,
        instructionId: String,
        instruction: String,
        isActive: Boolean,
    ): AgentInstructionItem {
        val list = instructions.getOrPut(agentId) { mutableListOf() }
        val idx = list.indexOfFirst { it.id == instructionId }
        val updated = AgentInstructionItem(instructionId, agentId, instruction, isActive)
        if (idx >= 0) list[idx] = updated else list.add(updated)
        return updated
    }

    override suspend fun deleteInstruction(
        agentId: String,
        instructionId: String,
    ) {
        instructions[agentId]?.removeAll { it.id == instructionId }
    }

    override suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem> = triggers[agentId]?.toList().orEmpty()

    override suspend fun addTrigger(
        agentId: String,
        triggerType: String,
        cronExpr: String?,
        prompt: String,
        conversationId: String?,
        enabled: Boolean,
    ): AgentTriggerItem {
        val item =
            AgentTriggerItem(
                java.util.UUID
                    .randomUUID()
                    .toString(),
                agentId,
                conversationId,
                triggerType,
                cronExpr,
                prompt,
                enabled,
            )
        triggers.getOrPut(agentId) { mutableListOf() }.add(item)
        return item
    }

    override suspend fun updateTrigger(
        agentId: String,
        triggerId: String,
        triggerType: String,
        cronExpr: String?,
        prompt: String,
        conversationId: String?,
        enabled: Boolean,
    ): AgentTriggerItem {
        val list = triggers.getOrPut(agentId) { mutableListOf() }
        val idx = list.indexOfFirst { it.id == triggerId }
        val updated = AgentTriggerItem(triggerId, agentId, conversationId, triggerType, cronExpr, prompt, enabled)
        if (idx >= 0) list[idx] = updated else list.add(updated)
        return updated
    }

    override suspend fun deleteTrigger(
        agentId: String,
        triggerId: String,
    ) {
        triggers[agentId]?.removeAll { it.id == triggerId }
    }

    override suspend fun runTrigger(
        agentId: String,
        triggerId: String,
    ): AgentTriggerItem {
        val list = triggers.getOrPut(agentId) { mutableListOf() }
        val item = list.firstOrNull { it.id == triggerId } ?: AgentTriggerItem(triggerId, agentId, prompt = "Run")
        val updated = item.copy(lastRunAt = nowLabel())
        val idx = list.indexOfFirst { it.id == triggerId }
        if (idx >= 0) list[idx] = updated
        return updated
    }
}

class RemoteAgentsDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) : AgentsDataSource {
    override suspend fun fetch(): List<AgentItem> =
        withContext(Dispatchers.IO) {
            val body = client.requestOrThrow("GET", ApiConfig.url("/api/agents"), label = "Agents request")
            parseAgents(body)
        }

    override suspend fun fetchCatalog(
        query: String,
        category: String?,
        limit: Int,
        offset: Int,
    ): AgentCatalogPage =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    "GET",
                    ApiConfig.url(agentCatalogPath(query, category, limit, offset)),
                    label = "Agent catalog",
                )
            parseAgentCatalogPage(body)
        }

    override suspend fun fetchCatalogAgent(slug: String): AgentCatalogItem =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    "GET",
                    ApiConfig.url("/api/agents/catalog/${encodePathSegment(slug)}"),
                    label = "Agent details",
                )
            parseAgentCatalogDetail(body) ?: throw ApiError.forMalformedResponse("Agent details")
        }

    override suspend fun installAgent(slug: String): AgentItem =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("slug", slug).toString()
            val body =
                client.requestOrThrow("POST", ApiConfig.url("/api/agents/install"), payload, label = "Install agent")
            parseSingleAgent(body)?.takeIf { it.id.isNotBlank() } ?: AgentItem(id = slug, name = slug)
        }

    override suspend fun fetchTeamTemplates(): List<TeamTemplate> =
        withContext(Dispatchers.IO) {
            val body = client.requestOrThrow("GET", ApiConfig.url("/api/teams/templates"), label = "Team templates")
            parseTeamTemplates(body)
        }

    override suspend fun createTeam(request: TeamCreateRequest): CreatedTeam =
        withContext(Dispatchers.IO) {
            val body =
                client
                    .requestOrThrow("POST", ApiConfig.url("/api/teams"), teamCreatePayload(request), label = "New team")
            parseCreatedTeam(body) ?: throw ApiError.forMalformedResponse("New team")
        }

    override suspend fun add(item: AgentItem): AgentItem =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        if (item.id.isNotBlank()) put("id", item.id)
                        put("name", item.name)
                        put("description", item.description)
                        put("mode", item.mode)
                        put("systemPrompt", item.systemPrompt)
                        put("pinned", item.pinned)
                        // Sent only for a team agent; personal is the backend default.
                        if (item.isTeam) put("kind", AGENT_KIND_TEAM)
                        item.avatar?.let { put("avatar", it) }
                    }.toString()
            val body = client.requestOrThrow("POST", ApiConfig.url("/api/agents"), payload, label = "Create agent")
            parseSingleAgent(body) ?: item
        }

    override suspend fun update(item: AgentItem): AgentItem =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        put("name", item.name)
                        put("description", item.description)
                        put("mode", item.mode)
                        put("systemPrompt", item.systemPrompt)
                        put("pinned", item.pinned)
                        // Null leaves the avatar alone; "" clears it.
                        item.avatar?.let { put("avatar", it) }
                    }.toString()
            val body =
                client
                    .requestOrThrow(
                        "PUT",
                        ApiConfig.url("/api/agents/${encodePathSegment(item.id)}"),
                        payload,
                        label = "Update agent",
                    )
            parseSingleAgent(body) ?: item
        }

    override suspend fun delete(id: String) =
        withContext(Dispatchers.IO) {
            client
                .requestOrThrow("DELETE", ApiConfig.url("/api/agents/${encodePathSegment(id)}"), label = "Delete agent")
            Unit
        }

    override suspend fun generatePrompt(
        description: String,
        name: String,
        mode: String,
    ): String =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .put("description", description)
                    .put("name", name)
                    .put("mode", mode)
                    .toString()
            val body =
                client
                    .requestOrThrow(
                        "POST",
                        ApiConfig.url("/api/agents/generate-prompt"),
                        payload,
                        label = "Generate agent prompt",
                    )
            JSONObject(body).optString("systemPrompt")
        }

    override suspend fun fetchInstructions(agentId: String): List<AgentInstructionItem> =
        withContext(Dispatchers.IO) {
            val body =
                client
                    .requestOrThrow(
                        "GET",
                        ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/instructions"),
                        label = "Agent instructions",
                    )
            parseInstructions(body)
        }

    override suspend fun addInstruction(
        agentId: String,
        instruction: String,
        isActive: Boolean,
    ): AgentInstructionItem =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("instruction", instruction).put("isActive", isActive).toString()
            val body =
                client
                    .requestOrThrow(
                        "POST",
                        ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/instructions"),
                        payload,
                        label = "Add instruction",
                    )
            parseSingleInstruction(body)
                ?: AgentInstructionItem(
                    java.util.UUID
                        .randomUUID()
                        .toString(),
                    agentId,
                    instruction,
                    isActive,
                )
        }

    override suspend fun updateInstruction(
        agentId: String,
        instructionId: String,
        instruction: String,
        isActive: Boolean,
    ): AgentInstructionItem =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("instruction", instruction).put("isActive", isActive).toString()
            val body =
                client
                    .requestOrThrow(
                        "PUT",
                        ApiConfig
                            .url(
                                "/api/agents/${encodePathSegment(agentId)}/instructions/${encodePathSegment(
                                    instructionId,
                                )}",
                            ),
                        payload,
                        label = "Update instruction",
                    )
            parseSingleInstruction(body) ?: AgentInstructionItem(instructionId, agentId, instruction, isActive)
        }

    override suspend fun deleteInstruction(
        agentId: String,
        instructionId: String,
    ) = withContext(Dispatchers.IO) {
        client
            .requestOrThrow(
                "DELETE",
                ApiConfig
                    .url("/api/agents/${encodePathSegment(agentId)}/instructions/${encodePathSegment(instructionId)}"),
                label = "Delete instruction",
            )
        Unit
    }

    override suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem> =
        withContext(Dispatchers.IO) {
            val body =
                client
                    .requestOrThrow(
                        "GET",
                        ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/triggers"),
                        label = "Agent triggers",
                    )
            parseTriggers(body)
        }

    override suspend fun addTrigger(
        agentId: String,
        triggerType: String,
        cronExpr: String?,
        prompt: String,
        conversationId: String?,
        enabled: Boolean,
    ): AgentTriggerItem =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        put("triggerType", triggerType)
                        cronExpr?.let { put("cronExpr", it) }
                        put("prompt", prompt)
                        conversationId?.let { put("conversationId", it) }
                        put("enabled", enabled)
                    }.toString()
            val body =
                client
                    .requestOrThrow(
                        "POST",
                        ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/triggers"),
                        payload,
                        label = "Add trigger",
                    )
            parseSingleTrigger(body)
                ?: AgentTriggerItem(
                    java.util.UUID
                        .randomUUID()
                        .toString(),
                    agentId,
                    conversationId,
                    triggerType,
                    cronExpr,
                    prompt,
                    enabled,
                )
        }

    override suspend fun updateTrigger(
        agentId: String,
        triggerId: String,
        triggerType: String,
        cronExpr: String?,
        prompt: String,
        conversationId: String?,
        enabled: Boolean,
    ): AgentTriggerItem =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        put("triggerType", triggerType)
                        cronExpr?.let { put("cronExpr", it) }
                        put("prompt", prompt)
                        conversationId?.let { put("conversationId", it) }
                        put("enabled", enabled)
                    }.toString()
            val body =
                client
                    .requestOrThrow(
                        "PUT",
                        ApiConfig
                            .url("/api/agents/${encodePathSegment(agentId)}/triggers/${encodePathSegment(triggerId)}"),
                        payload,
                        label = "Update trigger",
                    )
            parseSingleTrigger(body)
                ?: AgentTriggerItem(triggerId, agentId, conversationId, triggerType, cronExpr, prompt, enabled)
        }

    override suspend fun deleteTrigger(
        agentId: String,
        triggerId: String,
    ) = withContext(Dispatchers.IO) {
        client
            .requestOrThrow(
                "DELETE",
                ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/triggers/${encodePathSegment(triggerId)}"),
                label = "Delete trigger",
            )
        Unit
    }

    override suspend fun runTrigger(
        agentId: String,
        triggerId: String,
    ): AgentTriggerItem =
        withContext(Dispatchers.IO) {
            val body =
                client
                    .requestOrThrow(
                        "POST",
                        ApiConfig
                            .url(
                                "/api/agents/${encodePathSegment(agentId)}/triggers/${encodePathSegment(triggerId)}/run",
                            ),
                        "{}",
                        label = "Run trigger",
                    )
            parseSingleTrigger(body) ?: AgentTriggerItem(triggerId, agentId, prompt = "Run")
        }
}

fun parseAgents(body: String): List<AgentItem> {
    val arr = unwrapList(body, "agents", "Agents")
    val list = ArrayList<AgentItem>(arr.length())
    for (i in 0 until arr.length()) {
        list += agentFromJson(arr.optJSONObject(i) ?: continue)
    }
    return list
}

fun parseSingleAgent(body: String): AgentItem? =
    runCatching {
        val root = JSONObject(body)
        agentFromJson(root.optJSONObject("agent") ?: root)
    }.getOrNull()

/** The official agent's names on the server. The app shows [DUA_AI_TITLE] instead; a name the owner gave it stays. */
private val SERVER_OFFICIAL_AGENT_NAMES = setOf("Dua AI", DUA_AI_OLD_TITLE)

private fun agentFromJson(obj: JSONObject) =
    AgentItem(
        id = obj.optString("id"),
        name =
            obj.optString("name").let { name ->
                val official = isOfficialAgentId(obj.optString("id"))
                if (official && name in SERVER_OFFICIAL_AGENT_NAMES) DUA_AI_TITLE else name
            },
        description = obj.optString("description", ""),
        mode = obj.optString("mode", "auto"),
        systemPrompt = obj.optString("systemPrompt", ""),
        model = obj.optNonBlankString("model"),
        pinned = obj.optBoolean("pinned", false),
        isOfficial = obj.optBoolean("isOfficial", false),
        createdAt = obj.optString("createdAt", ""),
        updatedAt = obj.optString("updatedAt", ""),
        kind = agentKindOf(obj),
        editable = agentEditableOf(obj),
        avatar = obj.optNonBlankString("avatar"),
    )

fun parseInstructions(body: String): List<AgentInstructionItem> {
    val arr = unwrapList(body, "instructions", "Instructions")
    val list = ArrayList<AgentInstructionItem>(arr.length())
    for (i in 0 until arr.length()) {
        list += instructionFromJson(arr.optJSONObject(i) ?: continue)
    }
    return list
}

fun parseSingleInstruction(body: String): AgentInstructionItem? =
    runCatching {
        val root = JSONObject(body)
        instructionFromJson(root.optJSONObject("instruction") ?: root)
    }.getOrNull()

private fun instructionFromJson(obj: JSONObject) =
    AgentInstructionItem(
        id = obj.optString("id"),
        agentId = obj.optString("agentId"),
        instruction = obj.optString("instruction"),
        isActive = obj.optBoolean("isActive", true),
        createdAt = obj.optString("createdAt", ""),
    )

fun parseTriggers(body: String): List<AgentTriggerItem> {
    val arr = unwrapList(body, "triggers", "Triggers")
    val list = ArrayList<AgentTriggerItem>(arr.length())
    for (i in 0 until arr.length()) {
        list += triggerFromJson(arr.optJSONObject(i) ?: continue)
    }
    return list
}

fun parseSingleTrigger(body: String): AgentTriggerItem? =
    runCatching {
        val root = JSONObject(body)
        triggerFromJson(root.optJSONObject("trigger") ?: root)
    }.getOrNull()

private fun triggerFromJson(obj: JSONObject) =
    AgentTriggerItem(
        id = obj.optString("id"),
        agentId = obj.optString("agentId"),
        conversationId = obj.optNonBlankString("conversationId"),
        triggerType = obj.optString("triggerType", "schedule"),
        cronExpr = obj.optNonBlankString("cronExpr"),
        prompt = obj.optString("prompt"),
        enabled = obj.optBoolean("enabled", true),
        lastRunAt = obj.optNonBlankString("lastRunAt"),
        createdAt = obj.optString("createdAt", ""),
    )

class AgentsRepository(
    dataSource: AgentsDataSource? = null,
) : BaseRemoteRepository<AgentItem, AgentsUiState>(
        source = dataSource ?: (if (TokenStore.token != null) RemoteAgentsDataSource() else InMemoryAgentsDataSource()),
    ) {
    override fun loadingState(): AgentsUiState = AgentsUiState.Loading

    override fun loadedState(items: List<AgentItem>): AgentsUiState = AgentsUiState.Loaded(items)

    override fun errorState(
        message: String,
        retryable: Boolean,
    ): AgentsUiState = AgentsUiState.Error(message, retryable)

    override fun itemsOf(state: AgentsUiState): List<AgentItem>? = (state as? AgentsUiState.Loaded)?.agents

    override fun withId(
        item: AgentItem,
        id: String,
    ): AgentItem = item.copy(id = id)

    override val errorFallback: String = "Could not load agents."

    override val addFailureFallback: String = "Could not create the agent."

    val agentsSource: AgentsDataSource get() = source as AgentsDataSource

    suspend fun update(item: AgentItem): WriteResult =
        try {
            val updated = agentsSource.update(item)
            val current = (state.value as? AgentsUiState.Loaded)?.agents.orEmpty()
            val next = current.map { if (it.id == item.id) updated else it }
            mutableState.value = AgentsUiState.Loaded(next)
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            WriteResult.Failure(e.message ?: "Failed to update agent.")
        }

    suspend fun generatePrompt(
        description: String,
        name: String = "",
        mode: String = "auto",
    ): String = agentsSource.generatePrompt(description, name, mode)

    suspend fun fetchInstructions(agentId: String): List<AgentInstructionItem> = agentsSource.fetchInstructions(agentId)

    suspend fun addInstruction(
        agentId: String,
        instruction: String,
        isActive: Boolean = true,
    ): AgentInstructionItem = agentsSource.addInstruction(agentId, instruction, isActive)

    suspend fun updateInstruction(
        agentId: String,
        instructionId: String,
        instruction: String,
        isActive: Boolean,
    ): AgentInstructionItem = agentsSource.updateInstruction(agentId, instructionId, instruction, isActive)

    suspend fun deleteInstruction(
        agentId: String,
        instructionId: String,
    ) = agentsSource.deleteInstruction(agentId, instructionId)

    suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem> = agentsSource.fetchTriggers(agentId)

    suspend fun addTrigger(
        agentId: String,
        triggerType: String,
        cronExpr: String?,
        prompt: String,
        conversationId: String?,
        enabled: Boolean,
    ): AgentTriggerItem = agentsSource.addTrigger(agentId, triggerType, cronExpr, prompt, conversationId, enabled)

    suspend fun updateTrigger(
        agentId: String,
        triggerId: String,
        triggerType: String,
        cronExpr: String?,
        prompt: String,
        conversationId: String?,
        enabled: Boolean,
    ): AgentTriggerItem =
        agentsSource.updateTrigger(agentId, triggerId, triggerType, cronExpr, prompt, conversationId, enabled)

    suspend fun deleteTrigger(
        agentId: String,
        triggerId: String,
    ) = agentsSource.deleteTrigger(agentId, triggerId)

    suspend fun runTrigger(
        agentId: String,
        triggerId: String,
    ): AgentTriggerItem = agentsSource.runTrigger(agentId, triggerId)

    /** One agent catalog page. Throws [ApiError] on failure; the catalog screen shows it with Retry. */
    suspend fun fetchCatalog(
        query: String,
        category: String?,
        offset: Int,
        limit: Int = CATALOG_PAGE_SIZE,
    ): AgentCatalogPage = agentsSource.fetchCatalog(query, category, limit, offset)

    /** One catalog agent with its system prompt, for the preview sheet. */
    suspend fun fetchCatalogAgent(slug: String): AgentCatalogItem = agentsSource.fetchCatalogAgent(slug)

    /**
     * Installs [slug] from the catalog and puts the returned agent first in the
     * Loaded roster (replacing an older row with the same id), so the Agents
     * tab and the chat see it without a reload. Returns the installed agent,
     * or a [WriteResult.Failure] message.
     */
    suspend fun install(slug: String): Pair<AgentItem?, WriteResult> =
        try {
            val agent = agentsSource.installAgent(slug)
            val current = (state.value as? AgentsUiState.Loaded)?.agents
            if (current != null) {
                mutableState.value = AgentsUiState.Loaded(listOf(agent) + current.filterNot { it.id == agent.id })
            }
            agent to WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null to WriteResult.Failure((e as? ApiError)?.userMessage ?: "Could not add the agent.")
        }

    /** Team templates. Throws [ApiError] on failure; the Teams view shows it with Retry. */
    suspend fun fetchTeamTemplates(): List<TeamTemplate> = agentsSource.fetchTeamTemplates()

    /** Creates a team; returns it, or a [WriteResult.Failure] message. */
    suspend fun createTeam(request: TeamCreateRequest): Pair<CreatedTeam?, WriteResult> =
        try {
            agentsSource.createTeam(request) to WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null to WriteResult.Failure((e as? ApiError)?.userMessage ?: "Could not create the team.")
        }
}
