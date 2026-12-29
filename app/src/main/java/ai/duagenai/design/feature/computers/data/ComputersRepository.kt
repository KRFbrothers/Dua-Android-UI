package ai.duagenai.design.feature.computers.data

import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.encodePathSegment
import ai.duagenai.design.core.network.unwrapList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * One computer the owner linked with the Dua helper (`GET /api/computers`).
 * [folders] are folder names only; Dua never sees what is inside them in this phase.
 */
data class ComputerItem(
    val id: String,
    val name: String,
    val platform: String,
    val online: Boolean,
    val folders: List<String>,
)

/** A one-time code the Dua helper on a computer uses to link it (`POST /api/computers/pair-code`). */
data class PairCode(
    val code: String,
    val expiresAt: String,
)

/** Where computers come from. An interface so tests can pass a fake. */
interface ComputersDataSource {
    suspend fun list(): List<ComputerItem>

    suspend fun newPairCode(): PairCode

    suspend fun remove(id: String)
}

/** Talks to the owner-only `/api/computers` routes in the backend contract. */
class RemoteComputersDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) : ComputersDataSource {
    override suspend fun list(): List<ComputerItem> =
        withContext(Dispatchers.IO) {
            val body = client.requestOrThrow(method = "GET", url = ApiConfig.url("/api/computers"), label = LABEL)
            parseComputers(unwrapList(body, key = "computers", label = LABEL))
        }

    override suspend fun newPairCode(): PairCode =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    method = "POST",
                    url = ApiConfig.url("/api/computers/pair-code"),
                    body = "{}",
                    label = LABEL,
                )
            parsePairCode(body) ?: throw ApiError.forMalformedResponse(LABEL)
        }

    override suspend fun remove(id: String) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                method = "DELETE",
                url = ApiConfig.url("/api/computers/${encodePathSegment(id)}"),
                label = LABEL,
            )
        }
    }

    private companion object {
        const val LABEL = "Computers"
    }
}

/** Reads the `computers` array; a row without an id is skipped. */
internal fun parseComputers(array: JSONArray): List<ComputerItem> =
    (0 until array.length()).mapNotNull { i ->
        val o = array.optJSONObject(i) ?: return@mapNotNull null
        val id = o.optString("id", "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val folders =
            o
                .optJSONArray("folders")
                ?.let { list ->
                    (0 until list.length()).mapNotNull { j -> list.optString(j, "").takeIf { it.isNotBlank() } }
                }.orEmpty()
        ComputerItem(
            id = id,
            name = o.optString("name", "").ifBlank { id },
            platform = o.optString("platform", ""),
            online = o.optBoolean("online", false),
            folders = folders,
        )
    }

/** Reads `{code, expiresAt}`, or null when the body has no code. */
internal fun parsePairCode(body: String): PairCode? =
    try {
        val o = JSONObject(body)
        val code = o.optString("code", "")
        if (code.isBlank()) null else PairCode(code = code, expiresAt = o.optString("expiresAt", ""))
    } catch (e: JSONException) {
        null
    }

/** The only thing [ai.duagenai.design.feature.computers.ui.ComputersViewModel] talks to. */
class ComputersRepository(
    private val source: ComputersDataSource = RemoteComputersDataSource(),
) {
    suspend fun load(): List<ComputerItem> = source.list()

    suspend fun newPairCode(): PairCode = source.newPairCode()

    suspend fun remove(id: String) = source.remove(id)
}
