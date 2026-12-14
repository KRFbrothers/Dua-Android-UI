package ai.duagenai.design.data

import ai.duagenai.design.screens.ChatRow
import ai.duagenai.design.screens.DuaTask
import ai.duagenai.design.screens.DuaTaskState
import ai.duagenai.design.screens.DUA_AI_TITLE
import ai.duagenai.design.core.ui.DuaAgentSkills
import ai.duagenai.design.screens.SavedMessage
import ai.duagenai.design.screens.nowLabel

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/* ============================================================================
 *  The shared repository engine — load / refresh / add / delete, once.
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  ArtifactsRepository and MemoryRepository used to each carry their own copy
 *  of the same orchestration: a MutableStateFlow for the UI state, a
 *  pull-to-refresh flag, a load count, a load() with Loading -> Loaded / Error,
 *  a refresh() that re-runs load() WITHOUT blanking the loaded list, and an
 *  add() / delete() that forward to the data source and only then update the
 *  list. Two copies of one rule drift — a fix in one place silently leaves the
 *  other behind.
 *
 *  So the engine lives here, once. [BaseRemoteRepository] is generic over the
 *  ITEM type and the UI state type, so both repositories inherit the exact
 *  same behaviour while keeping their own public state shapes
 *  ([ArtifactsUiState] / [MemoryUiState]) — the screens and the tests never
 *  change.
 *
 *  THE CONTRACT
 *  ------------
 *  A repository "owns" a UI state (Loading / Loaded / Error) and forwards
 *  every operation to a [RemoteDataSource]:
 *
 *    • load()    — Loading, then Loaded (or Error on failure)
 *    • refresh() — re-runs load() WITHOUT Loading, so the list stays visible
 *                  under the pull-to-refresh indicator
 *    • add()     — prepends an item THROUGH the source, then updates the list
 *    • delete()  — removes by id THROUGH the source, then updates the list
 *
 *  The concrete class implements the three state constructors and the data
 *  source — the only things that genuinely differ between Artifacts and Memory.
 *  Error handling, retry, the refresh flag and the load count are all shared.
 *
 *  No new library: kotlinx.coroutines Flow is already a dependency, and the
 *  HTTP mechanics stay in the shared [JsonHttpClient] (one instance, see
 *  [HttpClientProvider]).
 *
 *  WHAT WAS FIXED HERE (review blockers)
 *  -------------------------------------
 *   1. CANCELLATION WAS SWALLOWED. `catch (e: Exception)` also caught
 *      `CancellationException`, so a cancelled load was reported as an Error
 *      state and the coroutine's cancellation was silently absorbed. Every
 *      catch now rethrows it first.
 *   2. FAILED WRITES WERE SILENT. `add` / `delete` caught the exception and
 *      `return`ed, so the screen showed the item as deleted while the server
 *      still had it — the worst possible outcome, because the user believes the
 *      data is gone. They now return a [WriteResult] and publish the failure on
 *      [lastWriteError], so the screen can say "couldn't delete" and keep the
 *      row.
 * ==========================================================================*/

/**
 * The one thing every list item needs for [BaseRemoteRepository.delete].
 */
interface Identifiable {
    val id: String
}

/**
 * The generic data-source contract a repository talks to.
 *
 * Every method is `suspend` and may throw: the repository turns a thrown
 * exception into its Error state, so a data source only has to report failure,
 * not model it. A concrete source keeps its own feature interface (e.g.
 * [ArtifactsDataSource] extends this, adding nothing) so the UI code and the
 * tests keep referring to the feature name.
 */
interface RemoteDataSource<T : Identifiable> {
    /** Fetches the full list. Throws on network / parse failure. */
    suspend fun fetch(): List<T>

    /**
     * Persists a new item and returns what the SOURCE stored.
     *
     * Returning the stored item rather than Unit is deliberate: a real backend
     * assigns its own id and timestamp, and the list must show those, not the
     * client's guess. An in-memory source simply returns [item] unchanged.
     */
    suspend fun add(item: T): T

    /** Removes an item by id. Throws on failure. */
    suspend fun delete(id: String)
}

/**
 * The outcome of a write.
 *
 * A write is not a fire-and-forget: the caller has to know whether the server
 * accepted it, because the alternative is a screen that lies about what was
 * saved.
 */
sealed interface WriteResult {
    /** The source accepted the write and the list was updated. */
    data object Success : WriteResult

    /**
     * The source rejected the write. The list is UNCHANGED, and [message] is
     * safe to show.
     */
    data class Failure(val message: String) : WriteResult
}

/**
 * True for the server's 403: the caller is signed in but not allowed. On
 * `/api/artifacts*` and `/api/memories*` that means Space is the Dua AI
 * owner's only (Dua-Backend `isAiOwner`, the check behind `ai_access`), so
 * signing in again cannot help.
 */
internal val Exception.isOwnerOnlyDenial: Boolean
    get() = (this as? ApiError)?.status == 403

/**
 * The cursor state of a paged list (Space Phase 1).
 *
 * @param nextCursor where the next page starts, or null on the last page.
 * @param hasMore true while the server has more rows behind [nextCursor].
 * @param loadingMore true while a next page (or a quiet page-1 reload) is in flight.
 * @param loadMoreError the failure of the last next-page load, shown as an inline
 *   retry row under the rows that did load; null when there is none.
 */
data class PagingState(
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val loadingMore: Boolean = false,
    val loadMoreError: String? = null,
)

/**
 * The shared load / refresh / add / delete engine both repositories use.
 *
 * @param T the item type ([ArtifactItem] or [MemoryItem]).
 * @param S the UI state type ([ArtifactsUiState] or [MemoryUiState]) — a sealed
 *   Loading / Loaded / Error shape.
 * @param source where items actually come from. [RemoteArtifactsDataSource] and
 *   [RemoteMemoryDataSource] route through the shared [HttpClientProvider]
 *   client by default; the in-memory sources are the demo defaults.
 */
abstract class BaseRemoteRepository<T : Identifiable, S>(
    protected val source: RemoteDataSource<T>,
) {

    // ---- the three state constructors plus the list accessor: the ONLY
    // ---- things a concrete repository must supply.

    /** The state shown while the first load is in flight. */
    protected abstract fun loadingState(): S

    /** The state wrapping a finished list (may be empty — that is the empty state). */
    protected abstract fun loadedState(items: List<T>): S

    /** The state wrapping a failure message, shown with a Retry action. */
    protected abstract fun errorState(message: String, retryable: Boolean): S

    /** The Loaded list inside [state], or null when the state is Loading / Error. */
    protected abstract fun itemsOf(state: S): List<T>?

    /**
     * Returns a copy of [item] carrying [id].
     *
     * Used by the undo path: a restore must not re-POST the id the server just
     * deleted, because a backend that keeps a tombstone (or enforces unique ids)
     * rejects it and the undo silently fails. A fresh id makes the restore a
     * genuine new row.
     */
    protected abstract fun withId(item: T, id: String): T

    /** The message used when an exception carries none of its own. */
    protected abstract val errorFallback: String

    /**
     * The message shown when an ADD fails and the exception is not an [ApiError].
     *
     * A write failure is shown to the user, so it must be a sentence this app
     * wrote — never `e.toString()`, which leaks class names, URLs and stack
     * frames into a snackbar. A concrete repository overrides this with its own
     * wording; the default is the load fallback so a new repository still gets a
     * safe message without extra work.
     */
    protected open val addFailureFallback: String get() = errorFallback

    /** The message shown when a DELETE fails and the exception is not an [ApiError]. */
    protected open val deleteFailureFallback: String get() = errorFallback

    /**
     * Turns a write exception into a sentence that is safe to show.
     *
     * [ApiError] already carries a curated [ApiError.userMessage], so it is used
     * as-is. Anything else (an `IOException`, a parse failure, a bug) is replaced
     * by the feature's own fallback: the user gets "couldn't delete" instead of
     * `java.net.UnknownHostException: api.example.com`.
     */
    protected open fun writeFailureMessage(e: Exception, deleting: Boolean): String =
        when (e) {
            is ApiError -> e.userMessage
            else -> if (deleting) deleteFailureFallback else addFailureFallback
        }

    /**
     * Turns a LOAD exception into a sentence that is safe to show.
     *
     * WHY THIS EXISTS
     * ---------------
     * [load] used to do `errorState(e.message ?: errorFallback)`. That is the
     * exact thing this file's own contract forbids: `e.message` on a
     * `JSONException` is `"No value for type"`, on an `UnknownHostException` it
     * is `"Unable to resolve host \"dua-api…\": No address associated with
     * hostname"`, and on a `SocketTimeoutException` it is `"Read timed out"`.
     * None of those is a sentence for a user, and the hostname one leaks the
     * backend's address onto the screen.
     *
     * [ApiError] already carries a curated [ApiError.userMessage], so it is used
     * as-is. Anything else is replaced by the feature's own fallback.
     */
    protected open fun loadFailureMessage(e: Exception): String =
        when (e) {
            is ApiError -> e.userMessage
            else -> errorFallback
        }

    /**
     * Whether a load failure is worth retrying.
     *
     * [ApiError] already knows (a 5xx or a network failure is retryable, a 401 is
     * not). Anything else — a parse bug, an unexpected exception — is treated as
     * retryable, because the honest default for an unknown failure is "try
     * again", not "this will never work".
     */
    protected open fun isRetryable(e: Exception): Boolean =
        (e as? ApiError)?.retryable ?: true

    /**
     * The Error state for a failed load of page 1. The default is
     * [errorState] with [loadFailureMessage] and [isRetryable]; Memory and
     * Artifacts also mark a 403 as owner-only (see [isOwnerOnlyDenial]).
     */
    protected open fun errorStateFor(e: Exception): S =
        errorState(loadFailureMessage(e), isRetryable(e))

    // ---- shared state. `loadingState()` returns a bare object singleton in
    // ---- both concrete repositories, so calling it here — before the subclass
    // ---- has finished constructing — is safe. A subclass must never read its
    // ---- own fields from the state constructors.

    protected val _state = MutableStateFlow(loadingState())

    /** The current state. The screen collects this; it never reads the source. */
    val state: StateFlow<S> = _state.asStateFlow()

    /**
     * True while a pull-to-refresh is in flight.
     *
     * Deliberately SEPARATE from [state]: a refresh must not blank the list, so
     * it cannot go through the Loading state. The screen keeps drawing the
     * loaded list and shows the refresh indicator from this flag instead.
     */
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    /**
     * The last write failure, or null when the last write succeeded.
     *
     * The screen collects this to show a snackbar. It is separate from [state]
     * on purpose: a failed delete must NOT replace the list with an Error
     * screen — the list is still valid, only the write failed.
     */
    protected val _lastWriteError = MutableStateFlow<String?>(null)
    val lastWriteError: StateFlow<String?> = _lastWriteError.asStateFlow()

    /** Clears [lastWriteError] once the screen has shown it. */
    fun clearWriteError() {
        _lastWriteError.value = null
    }

    /**
     * How many times [load] has run.
     *
     * The pull-to-refresh tests read this: it is the observable proof that the
     * gesture reached the repository, rather than only spinning an indicator.
     */
    var loadCount: Int = 0
        private set

    // ---- cursor paging (Space Phase 1). A repository opts in by overriding
    // ---- [fetchPage]; the default keeps the one-shot `source.fetch()`.

    private val _paging = MutableStateFlow(PagingState())

    /** The list's cursor state: more rows, a load-more in flight, or its failure. */
    val paging: StateFlow<PagingState> = _paging.asStateFlow()

    /** Bumped by every page-1 load, so a next page that lands after a reload is dropped. */
    private var pageGeneration: Int = 0

    /** One page from [cursor] (null = page 1), or null when this repository does not page. */
    protected open suspend fun fetchPage(cursor: String?): CursorPage<T>? = null

    /** Called after a page landed; [first] is true for page 1. Memory reads `unread_count` here. */
    protected open fun onPageLoaded(page: CursorPage<T>, first: Boolean) {}

    /** Page 1 for [load] and [refresh]: [fetchPage] when the repository pages, else [RemoteDataSource.fetch]. */
    private suspend fun fetchFirstPage(): List<T> {
        val generation = ++pageGeneration
        val page = fetchPage(null)
        if (page == null) {
            val all = source.fetch()
            if (generation == pageGeneration) _paging.value = PagingState()
            return all
        }
        if (generation == pageGeneration) {
            _paging.value = PagingState(nextCursor = page.nextCursor, hasMore = page.hasMore)
            onPageLoaded(page, first = true)
        }
        return page.items
    }

    /**
     * Appends the next page to the loaded list.
     *
     * A no-op on the last page, while one is already loading, or with no loaded
     * list. A failure keeps every loaded row and is published on [paging] for
     * the inline retry row. A `400 INVALID_CURSOR` is recovered silently: the
     * cursor is dropped and page 1 is loaded again.
     */
    suspend fun loadNextPage(): WriteResult {
        val current = _paging.value
        val cursor = current.nextCursor
        if (!current.hasMore || cursor == null || current.loadingMore) return WriteResult.Success
        if (itemsOf(_state.value) == null) return WriteResult.Success
        val generation = pageGeneration
        _paging.value = current.copy(loadingMore = true, loadMoreError = null)
        return try {
            val page = fetchPage(cursor) ?: CursorPage(emptyList())
            if (generation != pageGeneration) return WriteResult.Success
            val items = itemsOf(_state.value).orEmpty()
            val seen = items.mapTo(HashSet()) { it.id }
            _state.value = loadedState(items + page.items.filter { seen.add(it.id) })
            _paging.value = PagingState(nextCursor = page.nextCursor, hasMore = page.hasMore)
            onPageLoaded(page, first = false)
            WriteResult.Success
        } catch (e: CancellationException) {
            _paging.value = _paging.value.copy(loadingMore = false)
            throw e
        } catch (e: Exception) {
            if (generation != pageGeneration) return WriteResult.Success
            if (e.isInvalidCursor) {
                reloadFirstPageQuietly()
            } else {
                val message = loadFailureMessage(e)
                _paging.value = current.copy(loadingMore = false, loadMoreError = message)
                WriteResult.Failure(message)
            }
        }
    }

    /** The inline retry row: the failed next page again, or page 1 when the cursor is gone. */
    suspend fun retryNextPage(): WriteResult =
        if (_paging.value.nextCursor == null) reloadFirstPageQuietly() else loadNextPage()

    /** Page 1 again without the Loading state; a failure keeps the list and shows the retry row. */
    private suspend fun reloadFirstPageQuietly(): WriteResult {
        _paging.value = PagingState(loadingMore = true)
        return try {
            _state.value = loadedState(fetchFirstPage())
            WriteResult.Success
        } catch (e: CancellationException) {
            _paging.value = PagingState()
            throw e
        } catch (e: Exception) {
            val message = loadFailureMessage(e)
            _paging.value = PagingState(loadMoreError = message)
            WriteResult.Failure(message)
        }
    }

    /**
     * Loads the items from the data source.
     *
     * Emits [loadingState] first (unless [showLoading] is false), then Loaded
     * (or Error). Safe to call again — that is what the Retry action does, and
     * what [refresh] calls with `showLoading = false` so the list stays on
     * screen while the indicator spins.
     */
    suspend fun load(showLoading: Boolean = true) {
        loadCount++
        if (showLoading) _state.value = loadingState()
        _state.value = try {
            loadedState(fetchFirstPage())
        } catch (e: CancellationException) {
            // A cancelled load is not a failure: rethrow so the caller's
            // structured concurrency keeps working, and leave the state alone.
            throw e
        } catch (e: Exception) {
            // NEVER `e.message`: see [loadFailureMessage]. A raw JSONException or
            // UnknownHostException message is not a sentence for a user, and the
            // hostname one leaks the backend's address onto the screen.
            errorStateFor(e)
        }
    }

    /**
     * Re-runs the fetch for a pull-to-refresh, WITHOUT ever blanking the list.
     *
     * WHY THIS IS NOT `load(showLoading = false)`
     * -------------------------------------------
     * It used to be exactly that, and it was wrong in the one case that matters.
     * `load()` ends in `errorState(...)` on failure, so a refresh that failed
     * REPLACED the loaded list with a full-screen Error — the list the user was
     * looking at vanished because a background re-fetch failed. The comment on
     * this method claimed the opposite ("the list stays visible"), which is how
     * the bug survived review.
     *
     * The correct behaviour: a refresh is an OPTIMISTIC re-fetch of data that is
     * already on screen. If it fails, the data on screen is still valid — it is
     * just not any newer. So the state is left untouched and the failure is
     * published on [lastWriteError], which the screen already shows as a
     * snackbar. Only a refresh with NO loaded list (i.e. the first load failed
     * and the user pulled to retry) falls back to the Error state, because there
     * is nothing to preserve.
     */
    suspend fun refresh() {
        _isRefreshing.value = true
        try {
            loadCount++
            val fresh = try {
                fetchFirstPage()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = loadFailureMessage(e)
                // Keep whatever is on screen. Only surface a full Error when
                // there is no list to keep.
                if (itemsOf(_state.value) == null) {
                    _state.value = errorStateFor(e)
                } else {
                    _lastWriteError.value = message
                }
                return
            }
            _state.value = loadedState(fresh)
            _lastWriteError.value = null
        } finally {
            _isRefreshing.value = false
        }
    }

    /**
     * A fresh id for a restored row.
     *
     * Deliberately NOT the deleted id: see [withId]. The suffix keeps the
     * original id readable in a log while making the value unique.
     */
    protected open fun freshIdFor(originalId: String): String =
        "${originalId}_restored_${System.currentTimeMillis()}"

    /**
     * Adds [item] to the top of the list, through the data source.
     *
     * This is what an undo snackbar calls, so a restored item really is re-added
     * to the source rather than only to the screen's copy. A no-op while loading
     * or in error, so a stray add cannot invent a list that was never loaded.
     *
     * A failed write leaves the list as it was AND reports the failure — the
     * honest result, and the one the screen can act on.
     */
    suspend fun add(item: T): WriteResult {
        val current = _state.value
        val items = itemsOf(current) ?: return WriteResult.Failure(errorFallback)
        return try {
            // The source returns what it actually stored. A real backend assigns
            // its own id / timestamp, so the list must show THAT row — keeping
            // the client's guess meant a later DELETE used an id the server had
            // never issued.
            val stored = source.add(item)
            _state.value = loadedState(listOf(stored) + items)
            _lastWriteError.value = null
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = writeFailureMessage(e, deleting = false)
            _lastWriteError.value = message
            WriteResult.Failure(message)
        }
    }

    /**
     * Restores a deleted [item] as a NEW row, for the undo snackbar.
     *
     * WHY NOT `add(item)`
     * -------------------
     * The undo used to call `add(item)` with the SAME id the server had just
     * deleted. A backend that keeps a tombstone, or that enforces a unique id,
     * rejects that POST — so the undo failed and the row stayed gone, which is
     * the one outcome the snackbar promised would not happen.
     *
     * A restore is a new row, so it gets a new id. The content is preserved; only
     * the identity changes, which is exactly what "put it back" means to a
     * server that has already forgotten the old one.
     */
    suspend fun restore(item: T): WriteResult = add(withId(item, freshIdFor(item.id)))

    /**
     * Removes the item with [id], through the data source.
     *
     * A no-op while loading or in error, and a no-op for an unknown id.
     *
     * The list is only updated AFTER the source accepted the delete. If the
     * source refuses, the row stays on screen and the failure is reported —
     * showing it as deleted while the server still has it would be a lie the
     * user cannot see.
     */
    suspend fun delete(id: String): WriteResult {
        val current = _state.value
        val items = itemsOf(current) ?: return WriteResult.Failure(errorFallback)
        return try {
            source.delete(id)
            _state.value = loadedState(items.filterNot { it.id == id })
            _lastWriteError.value = null
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = writeFailureMessage(e, deleting = true)
            _lastWriteError.value = message
            WriteResult.Failure(message)
        }
    }
}

/* ============================================================================
 *  Conversations & Chat Messages
 * ==========================================================================*/

/** Id of the single official pinned agent, Dua AI. No legacy alias is accepted. */
const val OFFICIAL_AGENT_ID = "dua-ai"

/** True when [id] is the official Dua AI agent. */
fun isOfficialAgentId(id: String?): Boolean = id == OFFICIAL_AGENT_ID

data class ConversationItem(
    override val id: String,
    val title: String,
    val agentId: String = OFFICIAL_AGENT_ID,
    val pinned: Boolean = false,
    val isGroup: Boolean = false,
    val lastMessagePreview: String = "",
    val lastMessageAt: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    /** Who created it; blank for rows the server did not describe (older backends). */
    val ownerId: String = "",
    /** False for a friend group someone else shared with this account. */
    val mine: Boolean = true,
    /** Backend conversation kind: `"chat"` (default) or `"dm"` (1:1 circle DM). */
    val kind: String = "chat",
    /** For a DM (`kind == "dm"`), the other user's id. */
    val peerId: String? = null,
) : Identifiable {
    fun toChatRow(): ChatRow = ChatRow(chatId = id, name = title)

    /** A friend group (Phase 2): made as one, or shared with this account by someone else. */
    val isFriendGroup: Boolean get() = kind != "dm" && (agentId == FRIEND_GROUP_AGENT_ID || !mine)

    /** A 1:1 direct message between two circle members (`kind == "dm"`). */
    val isDm: Boolean get() = kind == "dm"
}

/** The `agentId` a friend group is created with, so its owner can tell it from an AI chat. */
const val FRIEND_GROUP_AGENT_ID = "friend-group"

data class ConversationAgentItem(
    val conversationId: String,
    val agentId: String,
    val addedAt: String = "",
)

sealed interface ConversationsUiState {
    object Loading : ConversationsUiState
    data class Loaded(val conversations: List<ConversationItem>) : ConversationsUiState
    data class Error(val message: String, val retryable: Boolean = true) : ConversationsUiState
}

interface ConversationsDataSource : RemoteDataSource<ConversationItem> {
    suspend fun fetch(query: String? = null): List<ConversationItem>
    suspend fun togglePin(id: String, pinned: Boolean): ConversationItem
    suspend fun fetchMessages(id: String, limit: Int = 200, before: String? = null): List<SavedMessage>
    suspend fun fetchAgents(id: String): List<ConversationAgentItem>
    suspend fun addAgent(id: String, agentId: String): ConversationAgentItem
    suspend fun removeAgent(id: String, agentId: String)
    suspend fun submitMessageFeedback(messageId: String, kind: String) {}
    suspend fun fetchMessageFeedback(messageId: String): String? = null
    suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> = emptyList()
    suspend fun pinMessage(conversationId: String, messageId: String, pinned: Boolean): Boolean = false
    suspend fun deleteMessage(conversationId: String, messageId: String) {}
    suspend fun postConversationMessage(conversationId: String, content: String): SavedMessage? = null
    suspend fun rename(id: String, title: String): ConversationItem = ConversationItem(id = id, title = title)
    suspend fun clearMessages(conversationId: String) {}
}

class InMemoryConversationsDataSource(
    seed: List<ConversationItem> = emptyList(),
) : ConversationsDataSource {
    private val items = seed.toMutableList()
    private val messages = mutableMapOf<String, MutableList<SavedMessage>>()
    private val agents = mutableMapOf<String, MutableList<ConversationAgentItem>>()
    private val pinnedMessageIds = mutableMapOf<String, MutableSet<String>>()

    override suspend fun fetch(): List<ConversationItem> = items.toList()
    override suspend fun fetch(query: String?): List<ConversationItem> =
        if (query.isNullOrBlank()) items.toList() else items.filter { it.title.contains(query, ignoreCase = true) }

    override suspend fun add(item: ConversationItem): ConversationItem {
        items.removeAll { it.id == item.id }
        items.add(0, item)
        return item
    }

    override suspend fun delete(id: String) {
        items.removeAll { it.id == id }
        messages.remove(id)
        agents.remove(id)
    }

    override suspend fun togglePin(id: String, pinned: Boolean): ConversationItem {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) {
            val updated = items[index].copy(pinned = pinned)
            items[index] = updated
            return updated
        }
        val fallback = ConversationItem(id = id, title = "Chat", pinned = pinned)
        items.add(0, fallback)
        return fallback
    }

    override suspend fun fetchMessages(id: String, limit: Int, before: String?): List<SavedMessage> =
        messages[id]?.toList().orEmpty()

    override suspend fun fetchAgents(id: String): List<ConversationAgentItem> =
        agents[id]?.toList().orEmpty()

    override suspend fun addAgent(id: String, agentId: String): ConversationAgentItem {
        val agent = ConversationAgentItem(id, agentId, nowLabel())
        agents.getOrPut(id) { mutableListOf() }.add(agent)
        return agent
    }

    override suspend fun removeAgent(id: String, agentId: String) {
        agents[id]?.removeAll { it.agentId == agentId }
    }

    override suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> {
        val ids = pinnedMessageIds[conversationId].orEmpty()
        return messages[conversationId].orEmpty().filter { it.serverId in ids }.map { it.copy(pinned = true) }
    }

    override suspend fun pinMessage(conversationId: String, messageId: String, pinned: Boolean): Boolean {
        val set = pinnedMessageIds.getOrPut(conversationId) { mutableSetOf() }
        if (pinned) set += messageId else set -= messageId
        val list = messages[conversationId] ?: return true
        for (i in list.indices) {
            if (list[i].serverId == messageId) list[i] = list[i].copy(pinned = pinned)
        }
        return true
    }

    override suspend fun deleteMessage(conversationId: String, messageId: String) {
        pinnedMessageIds[conversationId]?.remove(messageId)
        messages[conversationId]?.removeAll { it.serverId == messageId }
    }

    override suspend fun postConversationMessage(conversationId: String, content: String): SavedMessage {
        val msg = SavedMessage(
            who = SavedMessage.USER,
            text = content.trim(),
            time = nowLabel(),
            serverId = java.util.UUID.randomUUID().toString(),
        )
        messages.getOrPut(conversationId) { mutableListOf() }.add(msg)
        return msg
    }

    override suspend fun rename(id: String, title: String): ConversationItem {
        val clean = title.trim()
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) {
            val updated = items[index].copy(title = clean)
            items[index] = updated
            return updated
        }
        val created = ConversationItem(id = id, title = clean)
        items.add(0, created)
        return created
    }

    override suspend fun clearMessages(conversationId: String) {
        messages.remove(conversationId)
        pinnedMessageIds.remove(conversationId)
    }
}

class RemoteConversationsDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) : ConversationsDataSource {
    override suspend fun fetch(): List<ConversationItem> = fetch(null)

    override suspend fun fetch(query: String?): List<ConversationItem> = withContext(Dispatchers.IO) {
        val path = if (!query.isNullOrBlank()) {
            "/api/conversations?q=${encodePathSegment(query)}&limit=100"
        } else {
            "/api/conversations?limit=100"
        }
        val body = client.requestOrThrow("GET", ApiConfig.url(path), label = "Conversations request")
        parseConversations(body)
    }

    override suspend fun add(item: ConversationItem): ConversationItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            // The backend accepts only a UUID id (conversations.mjs, conversationRow)
            // and answers anything else with 400 "Invalid id.". A local
            // `group_<uuid>` / `dua-<uuid>` thread is saved under its UUID.
            serverConversationId(item.id)?.let { put("id", it) }
            put("title", item.title)
            put("agentId", item.agentId)
        }.toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/conversations"), payload, label = "Create conversation")
        parseSingleConversation(body, fallback = item) ?: item
    }

    override suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        client.requestOrThrow("DELETE", ApiConfig.url("/api/conversations/${encodePathSegment(id)}"), label = "Delete conversation")
        Unit
    }

    override suspend fun togglePin(id: String, pinned: Boolean): ConversationItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("pinned", pinned).toString()
        val body = client.requestOrThrow("PUT", ApiConfig.url("/api/conversations/${encodePathSegment(id)}/pin"), payload, label = "Pin conversation")
        // A bare `{"ok":true}` carries no row; the repository merges only the
        // pinned flag into the row it already shows, so the title is unused.
        parseSingleConversation(body) ?: ConversationItem(id = id, title = "Chat", pinned = pinned)
    }

    override suspend fun fetchMessages(id: String, limit: Int, before: String?): List<SavedMessage> = withContext(Dispatchers.IO) {
        val query = buildString {
            append("?limit=").append(limit)
            if (!before.isNullOrBlank()) append("&before=").append(encodePathSegment(before))
        }
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/conversations/${encodePathSegment(id)}/messages$query"), label = "Conversation messages")
        parseMessages(body)
    }

    override suspend fun fetchAgents(id: String): List<ConversationAgentItem> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/conversations/${encodePathSegment(id)}/agents"), label = "Conversation agents")
        parseConversationAgents(body)
    }

    override suspend fun addAgent(id: String, agentId: String): ConversationAgentItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("agentId", agentId).toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/conversations/${encodePathSegment(id)}/agents"), payload, label = "Add conversation agent")
        parseSingleConversationAgent(body) ?: ConversationAgentItem(id, agentId)
    }

    override suspend fun removeAgent(id: String, agentId: String) = withContext(Dispatchers.IO) {
        client.requestOrThrow("DELETE", ApiConfig.url("/api/conversations/${encodePathSegment(id)}/agents/${encodePathSegment(agentId)}"), label = "Remove conversation agent")
        Unit
    }

    override suspend fun submitMessageFeedback(messageId: String, kind: String) = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("kind", kind).toString()
        client.requestOrThrow("POST", ApiConfig.url("/api/messages/${encodePathSegment(messageId)}/feedback"), payload, label = "Feedback")
        Unit
    }

    override suspend fun fetchMessageFeedback(messageId: String): String? = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/messages/${encodePathSegment(messageId)}/feedback"), label = "Feedback")
        runCatching {
            val rating = JSONObject(body).optString("rating", "")
            rating.takeIf { it == "up" || it == "down" }
        }.getOrNull()
    }

    override suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            "GET",
            ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/pins"),
            label = "Pinned messages",
        )
        parseMessages(body)
    }

    override suspend fun pinMessage(conversationId: String, messageId: String, pinned: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("pinned", pinned).toString()
            val body = client.requestOrThrow(
                "PUT",
                ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/messages/${encodePathSegment(messageId)}/pin"),
                body = payload,
                label = "Pin message",
            )
            runCatching { JSONObject(body).optJSONObject("message")?.optBoolean("pinned", pinned) ?: pinned }.getOrDefault(pinned)
        }

    override suspend fun deleteMessage(conversationId: String, messageId: String) = withContext(Dispatchers.IO) {
        client.requestOrThrow(
            "DELETE",
            ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/messages/${encodePathSegment(messageId)}"),
            label = "Delete message",
        )
        Unit
    }

    override suspend fun postConversationMessage(conversationId: String, content: String): SavedMessage? =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("content", content.trim()).toString()
            val body = client.requestOrThrow(
                "POST",
                ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/messages"),
                body = payload,
                label = "Forward message",
            )
            runCatching {
                val obj = JSONObject(body).optJSONObject("message") ?: return@runCatching null
                parseSingleMessageObject(obj)
            }.getOrNull()
        }

    override suspend fun rename(id: String, title: String): ConversationItem = withContext(Dispatchers.IO) {
        val clean = title.trim()
        val payload = JSONObject().put("title", clean).toString()
        val body = client.requestOrThrow(
            "PUT",
            ApiConfig.url("/api/conversations/${encodePathSegment(id)}"),
            body = payload,
            label = "Rename conversation",
        )
        parseSingleConversation(body) ?: ConversationItem(id = id, title = clean)
    }

    override suspend fun clearMessages(conversationId: String) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                "DELETE",
                ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/messages"),
                label = "Clear chat history",
            )
        }
    }
}

fun parseConversations(body: String): List<ConversationItem> {
    val arr = unwrapList(body, "conversations", "Conversations")
    val list = ArrayList<ConversationItem>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        list += ConversationItem(
            id = obj.optString("id"),
            title = obj.optString("title", "New chat"),
            agentId = obj.optString("agentId", OFFICIAL_AGENT_ID),
            pinned = obj.optBoolean("pinned", false),
            lastMessagePreview = obj.optString("lastMessagePreview", ""),
            lastMessageAt = obj.optString("lastMessageAt", ""),
            createdAt = obj.optString("createdAt", ""),
            ownerId = obj.optString("ownerId").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
            mine = obj.optBoolean("mine", true),
            kind = obj.optString("kind", "chat").ifBlank { "chat" },
            peerId = obj.optString("peerId").takeIf { it.isNotBlank() && it != "null" },
        )
    }
    return list
}

/**
 * One conversation from a create or pin response, or null when the body holds
 * no conversation (no `id`, e.g. a bare `{"ok":true}`).
 *
 * Returning null is what lets callers use their `?:` fallback. Building a row
 * with `id = ""` instead put a blank-id "New chat" row in the list, and a later
 * tap or DELETE then used the id "".
 *
 * @param fallback the row the client sent, used for any field the server left
 *   out, so a partial response keeps the user's title.
 */
fun parseSingleConversation(body: String, fallback: ConversationItem? = null): ConversationItem? = runCatching {
    val root = JSONObject(body)
    val obj = root.optJSONObject("conversation") ?: root
    val id = obj.optString("id").takeIf { it.isNotBlank() && it != "null" } ?: return@runCatching null
    fun text(key: String): String? = obj.optString(key).takeIf { obj.has(key) && it.isNotBlank() && it != "null" }
    ConversationItem(
        id = id,
        title = text("title") ?: fallback?.title ?: "New chat",
        agentId = text("agentId") ?: fallback?.agentId ?: OFFICIAL_AGENT_ID,
        pinned = if (obj.has("pinned")) obj.optBoolean("pinned", false) else fallback?.pinned ?: false,
        lastMessagePreview = text("lastMessagePreview") ?: fallback?.lastMessagePreview.orEmpty(),
        lastMessageAt = text("lastMessageAt") ?: fallback?.lastMessageAt.orEmpty(),
        createdAt = text("createdAt") ?: fallback?.createdAt.orEmpty(),
        ownerId = text("ownerId") ?: fallback?.ownerId.orEmpty(),
        mine = if (obj.has("mine")) obj.optBoolean("mine", true) else fallback?.mine ?: true,
        kind = text("kind") ?: fallback?.kind ?: "chat",
        peerId = text("peerId") ?: fallback?.peerId,
    )
}.getOrNull()

fun parseSingleMessageObject(obj: JSONObject): SavedMessage {
    val role = obj.optString("role", "user")
    val content = obj.optString("content", "")
    val createdAt = obj.optString("createdAt", "")
    val agentId = obj.optString("agentId").takeIf { it.isNotBlank() && it != "null" }
    val agentName = when {
        isOfficialAgentId(agentId) -> DUA_AI_TITLE
        else -> agentId
    }
    val msgId = obj.optString("id").takeIf { it.isNotBlank() && it != "null" }
    val who = if (role.equals("user", ignoreCase = true)) SavedMessage.USER else SavedMessage.AGENT
    return SavedMessage(
        who = who,
        text = content,
        time = formatIsoTime(createdAt),
        agentId = agentId,
        agentName = agentName,
        serverId = msgId,
        pinned = obj.optBoolean("pinned", false),
    )
}

fun parseMessages(body: String): List<SavedMessage> {
    val arr = unwrapList(body, "messages", "Messages")
    val list = ArrayList<SavedMessage>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        list += parseSingleMessageObject(obj)
    }
    return list
}

fun parseConversationAgents(body: String): List<ConversationAgentItem> {
    val arr = unwrapList(body, "agents", "Conversation agents")
    val list = ArrayList<ConversationAgentItem>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        list += ConversationAgentItem(
            conversationId = obj.optString("conversationId"),
            agentId = obj.optString("agentId"),
            addedAt = obj.optString("addedAt"),
        )
    }
    return list
}

fun parseSingleConversationAgent(body: String): ConversationAgentItem? = runCatching {
    val root = JSONObject(body)
    val obj = root.optJSONObject("agent") ?: root
    ConversationAgentItem(
        conversationId = obj.optString("conversationId"),
        agentId = obj.optString("agentId"),
        addedAt = obj.optString("addedAt"),
    )
}.getOrNull()

internal fun formatIsoTime(iso: String): String {
    if (iso.isBlank()) return nowLabel()
    return try {
        if (iso.contains("T") && iso.length >= 16) {
            iso.substringAfter("T").take(5)
        } else {
            iso
        }
    } catch (_: Exception) {
        nowLabel()
    }
}

class ConversationsRepository(
    dataSource: ConversationsDataSource? = null,
) : BaseRemoteRepository<ConversationItem, ConversationsUiState>(
    source = dataSource ?: (if (TokenStore.token != null) RemoteConversationsDataSource() else InMemoryConversationsDataSource()),
) {
    override fun loadingState(): ConversationsUiState = ConversationsUiState.Loading
    override fun loadedState(items: List<ConversationItem>): ConversationsUiState = ConversationsUiState.Loaded(items)
    override fun errorState(message: String, retryable: Boolean): ConversationsUiState = ConversationsUiState.Error(message, retryable)
    override fun itemsOf(state: ConversationsUiState): List<ConversationItem>? = (state as? ConversationsUiState.Loaded)?.conversations
    override fun withId(item: ConversationItem, id: String): ConversationItem = item.copy(id = id)
    override val errorFallback: String = "Conversations load nahi ho paye."

    val conversationsSource: ConversationsDataSource get() = source as ConversationsDataSource

    suspend fun filter(query: String?): List<ConversationItem> {
        return conversationsSource.fetch(query)
    }

    suspend fun createConversation(title: String, agentId: String = OFFICIAL_AGENT_ID, id: String? = null): ConversationItem {
        val conv = ConversationItem(
            id = id ?: java.util.UUID.randomUUID().toString(),
            title = title,
            agentId = agentId,
            createdAt = nowLabel(),
        )
        // Use the row the server stored: it may assign its own id, and a later
        // messages fetch or DELETE must use that id, not the client's UUID.
        val stored = conversationsSource.add(conv)
        // Only a loaded list is updated. While it is Loading or in Error,
        // writing Loaded([stored]) would hide the Retry screen and show a
        // one-row list; the next load or refresh picks the new row up.
        _state.update { current ->
            val items = itemsOf(current) ?: return@update current
            ConversationsUiState.Loaded(listOf(stored) + items.filter { it.id != stored.id })
        }
        return stored
    }

    suspend fun togglePin(id: String, pinned: Boolean): WriteResult {
        // Same rule as [add]: no write while the list is Loading or in Error.
        if (itemsOf(state.value) == null) return WriteResult.Failure(errorFallback)
        return try {
            val updated = conversationsSource.togglePin(id, pinned)
            // Merge only the pinned flag: the response may be a bare
            // `{"ok":true}`, and replacing the row would lose its title.
            _state.update { current ->
                val items = itemsOf(current) ?: return@update current
                ConversationsUiState.Loaded(items.map { if (it.id == id) it.copy(pinned = updated.pinned) else it })
            }
            _lastWriteError.value = null
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Never e.message: it can carry the backend host name or a parser
            // error. An ApiError has a curated sentence; anything else gets a
            // fixed pin-specific one.
            val message = if (e is ApiError) e.userMessage else PIN_FAILURE_FALLBACK
            _lastWriteError.value = message
            WriteResult.Failure(message)
        }
    }

    private companion object {
        const val PIN_FAILURE_FALLBACK = "Pin update nahi ho paya. Dobara try karein."
    }

    suspend fun fetchMessages(id: String): List<SavedMessage> = conversationsSource.fetchMessages(id)
    suspend fun fetchAgents(id: String): List<ConversationAgentItem> = conversationsSource.fetchAgents(id)
    suspend fun addAgent(id: String, agentId: String): ConversationAgentItem = conversationsSource.addAgent(id, agentId)
    suspend fun removeAgent(id: String, agentId: String) = conversationsSource.removeAgent(id, agentId)

    /** Renames a conversation (`PUT /api/conversations/:id`) and updates the cached list row. */
    suspend fun rename(id: String, title: String): ConversationItem {
        val updated = conversationsSource.rename(id, title)
        _state.update { current ->
            val items = itemsOf(current) ?: return@update current
            ConversationsUiState.Loaded(items.map { if (it.id == id) it.copy(title = updated.title) else it })
        }
        return updated
    }

    /** Clears all server messages for [conversationId] (`DELETE /api/conversations/:id/messages`). */
    suspend fun clearMessages(conversationId: String) {
        conversationsSource.clearMessages(conversationId)
    }
}

/* ============================================================================
 *  Agents, Instructions, & Triggers
 * ==========================================================================*/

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
    /** False for a team agent seen by a friend: no edit, no delete. */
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

const val AGENT_KIND_PERSONAL = "personal"
const val AGENT_KIND_TEAM = "team"

/** The agent's `kind` from the backend; anything but `"team"` is personal. */
internal fun agentKindOf(obj: JSONObject): String =
    if (obj.optString("kind").trim().equals(AGENT_KIND_TEAM, ignoreCase = true)) AGENT_KIND_TEAM else AGENT_KIND_PERSONAL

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

sealed interface AgentsUiState {
    object Loading : AgentsUiState
    data class Loaded(val agents: List<AgentItem>) : AgentsUiState
    data class Error(val message: String, val retryable: Boolean = true) : AgentsUiState
}

interface AgentsDataSource : RemoteDataSource<AgentItem> {
    suspend fun update(item: AgentItem): AgentItem
    suspend fun generatePrompt(description: String, name: String = "", mode: String = "auto"): String
    suspend fun fetchInstructions(agentId: String): List<AgentInstructionItem>
    suspend fun addInstruction(agentId: String, instruction: String, isActive: Boolean = true): AgentInstructionItem
    suspend fun updateInstruction(agentId: String, instructionId: String, instruction: String, isActive: Boolean): AgentInstructionItem
    suspend fun deleteInstruction(agentId: String, instructionId: String)
    suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem>
    suspend fun addTrigger(agentId: String, triggerType: String, cronExpr: String?, prompt: String, conversationId: String?, enabled: Boolean): AgentTriggerItem
    suspend fun updateTrigger(agentId: String, triggerId: String, triggerType: String, cronExpr: String?, prompt: String, conversationId: String?, enabled: Boolean): AgentTriggerItem
    suspend fun deleteTrigger(agentId: String, triggerId: String)
    suspend fun runTrigger(agentId: String, triggerId: String): AgentTriggerItem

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
        throw ApiError(status = 404, retryable = false, userMessage = "Agent nahi mila.")

    /** Copies a catalog agent into the caller's own agents (`POST /api/agents/install`). */
    suspend fun installAgent(slug: String): AgentItem =
        throw ApiError(status = 503, retryable = true, userMessage = "Agent catalog abhi available nahi hai.")

    /** Agent team templates (`GET /api/teams/templates`). The default is none, so a source without them stays honest. */
    suspend fun fetchTeamTemplates(): List<TeamTemplate> = emptyList()

    /**
     * Creates a team in one call (`POST /api/teams`): the agents are installed, the group is made,
     * the agents are assigned and the chosen friends are added. The group owner pays for its AI.
     */
    suspend fun createTeam(request: TeamCreateRequest): CreatedTeam =
        throw ApiError(status = 503, retryable = true, userMessage = "Agent teams abhi available nahi hain.")
}

/* ---------------------------------------------------------------- agent catalog */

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

/** Builds `/api/agents/catalog?q=&category=&limit=&offset=`, leaving out empty values. */
fun agentCatalogPath(query: String, category: String?, limit: Int, offset: Int): String =
    catalogPath(query, category, limit, offset).replaceFirst("/api/skills/catalog?", "/api/agents/catalog?")

private fun parseAgentCatalogItem(obj: JSONObject): AgentCatalogItem? {
    val slug = obj.optString("slug").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
    if (slug.isBlank()) return null
    fun text(key: String) = obj.optString(key).takeIf { it.isNotBlank() && it != "null" }.orEmpty()
    return AgentCatalogItem(
        slug = slug,
        name = text("name").ifBlank { slug },
        description = text("description"),
        category = text("category"),
        mode = text("mode").ifBlank { "auto" },
        version = text("version"),
        installed = obj.optBoolean("installed", false),
        systemPrompt = text("systemPrompt").takeIf { obj.has("systemPrompt") },
    )
}

/** Parses `{ agents, total, limit, offset, categories }`. Rows without a slug are dropped. */
fun parseAgentCatalogPage(body: String): AgentCatalogPage {
    val root = try {
        JSONObject(body.trim())
    } catch (e: Exception) {
        throw ApiError.forMalformedResponse("Agent catalog")
    }
    val arr = root.optJSONArray("agents")
    val agents = ArrayList<AgentCatalogItem>(arr?.length() ?: 0)
    if (arr != null) {
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(::parseAgentCatalogItem)?.let { agents += it }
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
    return AgentCatalogPage(
        agents = agents,
        total = root.optInt("total", agents.size).coerceAtLeast(agents.size),
        limit = root.optInt("limit", CATALOG_PAGE_SIZE),
        offset = root.optInt("offset", 0),
        categories = categories,
    )
}

/** Parses `{ "agent": catalogItem + systemPrompt }` from the preview endpoint. */
fun parseAgentCatalogDetail(body: String): AgentCatalogItem? = runCatching {
    val root = JSONObject(body.trim())
    parseAgentCatalogItem(root.optJSONObject("agent") ?: root)?.let { it.copy(systemPrompt = it.systemPrompt.orEmpty()) }
}.getOrNull()

/* ---------------------------------------------------------------- agent teams */

/** A team allows 1 to [TEAM_MAX_AGENTS] agents (a group dispatches at most three). */
const val TEAM_MAX_AGENTS = 3
/** People a team creator can add: 20 in a group, the creator included. */
const val TEAM_MAX_MEMBERS = 19
const val TEAM_TITLE_MAX = 100

/** One agent of a team template. [available] is false when the catalog no longer has it. */
data class TeamTemplateAgent(val slug: String, val name: String = slug, val available: Boolean = true)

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
    val memberIds: List<String> = emptyList(),
)

/** What `POST /api/teams` made: the group conversation, its agents and the people added. */
data class CreatedTeam(
    val conversationId: String,
    val title: String,
    val agentSlugs: List<String>,
    val memberIds: List<String>,
)

/** The JSON body of [request]; empty or null fields are left out, as the server expects. */
fun teamCreatePayload(request: TeamCreateRequest): String = JSONObject().apply {
    request.templateSlug?.let { put("templateSlug", it) }
    request.title?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() }?.let { put("title", it) }
    request.agentSlugs?.let { put("agentSlugs", JSONArray(it)) }
    if (request.memberIds.isNotEmpty()) put("memberIds", JSONArray(request.memberIds))
}.toString()

/** Parses `{ templates: [...] }`. Rows without a slug or without agents are dropped. */
fun parseTeamTemplates(body: String): List<TeamTemplate> {
    val root = try {
        JSONObject(body.trim())
    } catch (e: Exception) {
        throw ApiError.forMalformedResponse("Team templates")
    }
    val arr = root.optJSONArray("templates") ?: throw ApiError.forMalformedResponse("Team templates")
    fun JSONObject.text(key: String) = optString(key).takeIf { it.isNotBlank() && it != "null" }.orEmpty()
    return (0 until arr.length()).mapNotNull { index ->
        val row = arr.optJSONObject(index) ?: return@mapNotNull null
        val slug = row.text("slug").ifBlank { return@mapNotNull null }
        val tags = row.optJSONArray("tags")
        val agentsArr = row.optJSONArray("agents")
        val agents = (0 until (agentsArr?.length() ?: 0)).mapNotNull { i ->
            val agent = agentsArr?.optJSONObject(i) ?: return@mapNotNull null
            val agentSlug = agent.text("slug").ifBlank { return@mapNotNull null }
            TeamTemplateAgent(agentSlug, agent.text("name").ifBlank { agentSlug }, agent.optBoolean("available", true))
        }
        if (agents.isEmpty()) return@mapNotNull null
        TeamTemplate(
            slug = slug,
            name = row.text("name").ifBlank { slug },
            description = row.text("description"),
            category = row.text("category"),
            tags = (0 until (tags?.length() ?: 0)).mapNotNull { i -> tags?.optString(i)?.takeIf { it.isNotBlank() } },
            agents = agents,
        )
    }
}

/** Parses `201 { conversation, agents, members }` from `POST /api/teams`, or null when it has no conversation id. */
fun parseCreatedTeam(body: String): CreatedTeam? = runCatching {
    val root = JSONObject(body.trim())
    val conversation = root.getJSONObject("conversation")
    val id = conversation.optString("id").trim().takeIf { it.isNotEmpty() && it != "null" } ?: return null
    val agents = root.optJSONArray("agents")
    val members = root.optJSONArray("members")
    CreatedTeam(
        conversationId = id,
        title = conversation.optString("title").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
        agentSlugs = (0 until (agents?.length() ?: 0)).mapNotNull { agents?.optJSONObject(it)?.optString("slug")?.takeIf(String::isNotBlank) },
        memberIds = (0 until (members?.length() ?: 0)).mapNotNull { members?.optString(it)?.takeIf(String::isNotBlank) },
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
    override suspend fun generatePrompt(description: String, name: String, mode: String): String =
        "You are $name, a specialized assistant designed to $description."
    override suspend fun fetchInstructions(agentId: String): List<AgentInstructionItem> =
        instructions[agentId]?.toList().orEmpty()
    override suspend fun addInstruction(agentId: String, instruction: String, isActive: Boolean): AgentInstructionItem {
        val item = AgentInstructionItem(java.util.UUID.randomUUID().toString(), agentId, instruction, isActive)
        instructions.getOrPut(agentId) { mutableListOf() }.add(item)
        return item
    }
    override suspend fun updateInstruction(agentId: String, instructionId: String, instruction: String, isActive: Boolean): AgentInstructionItem {
        val list = instructions.getOrPut(agentId) { mutableListOf() }
        val idx = list.indexOfFirst { it.id == instructionId }
        val updated = AgentInstructionItem(instructionId, agentId, instruction, isActive)
        if (idx >= 0) list[idx] = updated else list.add(updated)
        return updated
    }
    override suspend fun deleteInstruction(agentId: String, instructionId: String) {
        instructions[agentId]?.removeAll { it.id == instructionId }
    }
    override suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem> =
        triggers[agentId]?.toList().orEmpty()
    override suspend fun addTrigger(agentId: String, triggerType: String, cronExpr: String?, prompt: String, conversationId: String?, enabled: Boolean): AgentTriggerItem {
        val item = AgentTriggerItem(java.util.UUID.randomUUID().toString(), agentId, conversationId, triggerType, cronExpr, prompt, enabled)
        triggers.getOrPut(agentId) { mutableListOf() }.add(item)
        return item
    }
    override suspend fun updateTrigger(agentId: String, triggerId: String, triggerType: String, cronExpr: String?, prompt: String, conversationId: String?, enabled: Boolean): AgentTriggerItem {
        val list = triggers.getOrPut(agentId) { mutableListOf() }
        val idx = list.indexOfFirst { it.id == triggerId }
        val updated = AgentTriggerItem(triggerId, agentId, conversationId, triggerType, cronExpr, prompt, enabled)
        if (idx >= 0) list[idx] = updated else list.add(updated)
        return updated
    }
    override suspend fun deleteTrigger(agentId: String, triggerId: String) {
        triggers[agentId]?.removeAll { it.id == triggerId }
    }
    override suspend fun runTrigger(agentId: String, triggerId: String): AgentTriggerItem {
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
    override suspend fun fetch(): List<AgentItem> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/agents"), label = "Agents request")
        parseAgents(body)
    }

    override suspend fun fetchCatalog(query: String, category: String?, limit: Int, offset: Int): AgentCatalogPage =
        withContext(Dispatchers.IO) {
            val body = client.requestOrThrow(
                "GET",
                ApiConfig.url(agentCatalogPath(query, category, limit, offset)),
                label = "Agent catalog",
            )
            parseAgentCatalogPage(body)
        }

    override suspend fun fetchCatalogAgent(slug: String): AgentCatalogItem = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            "GET",
            ApiConfig.url("/api/agents/catalog/${encodePathSegment(slug)}"),
            label = "Agent details",
        )
        parseAgentCatalogDetail(body) ?: throw ApiError.forMalformedResponse("Agent details")
    }

    override suspend fun installAgent(slug: String): AgentItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("slug", slug).toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/agents/install"), payload, label = "Install agent")
        parseSingleAgent(body)?.takeIf { it.id.isNotBlank() } ?: AgentItem(id = slug, name = slug)
    }

    override suspend fun fetchTeamTemplates(): List<TeamTemplate> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/teams/templates"), label = "Team templates")
        parseTeamTemplates(body)
    }

    override suspend fun createTeam(request: TeamCreateRequest): CreatedTeam = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/teams"), teamCreatePayload(request), label = "New team")
        parseCreatedTeam(body) ?: throw ApiError.forMalformedResponse("New team")
    }

    override suspend fun add(item: AgentItem): AgentItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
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

    override suspend fun update(item: AgentItem): AgentItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("name", item.name)
            put("description", item.description)
            put("mode", item.mode)
            put("systemPrompt", item.systemPrompt)
            put("pinned", item.pinned)
            // Null leaves the avatar alone; "" clears it.
            item.avatar?.let { put("avatar", it) }
        }.toString()
        val body = client.requestOrThrow("PUT", ApiConfig.url("/api/agents/${encodePathSegment(item.id)}"), payload, label = "Update agent")
        parseSingleAgent(body) ?: item
    }

    override suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        client.requestOrThrow("DELETE", ApiConfig.url("/api/agents/${encodePathSegment(id)}"), label = "Delete agent")
        Unit
    }

    override suspend fun generatePrompt(description: String, name: String, mode: String): String = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("description", description).put("name", name).put("mode", mode).toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/agents/generate-prompt"), payload, label = "Generate agent prompt")
        JSONObject(body).optString("systemPrompt")
    }

    override suspend fun fetchInstructions(agentId: String): List<AgentInstructionItem> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/instructions"), label = "Agent instructions")
        parseInstructions(body)
    }

    override suspend fun addInstruction(agentId: String, instruction: String, isActive: Boolean): AgentInstructionItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("instruction", instruction).put("isActive", isActive).toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/instructions"), payload, label = "Add instruction")
        parseSingleInstruction(body) ?: AgentInstructionItem(java.util.UUID.randomUUID().toString(), agentId, instruction, isActive)
    }

    override suspend fun updateInstruction(agentId: String, instructionId: String, instruction: String, isActive: Boolean): AgentInstructionItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("instruction", instruction).put("isActive", isActive).toString()
        val body = client.requestOrThrow("PUT", ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/instructions/${encodePathSegment(instructionId)}"), payload, label = "Update instruction")
        parseSingleInstruction(body) ?: AgentInstructionItem(instructionId, agentId, instruction, isActive)
    }

    override suspend fun deleteInstruction(agentId: String, instructionId: String) = withContext(Dispatchers.IO) {
        client.requestOrThrow("DELETE", ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/instructions/${encodePathSegment(instructionId)}"), label = "Delete instruction")
        Unit
    }

    override suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/triggers"), label = "Agent triggers")
        parseTriggers(body)
    }

    override suspend fun addTrigger(agentId: String, triggerType: String, cronExpr: String?, prompt: String, conversationId: String?, enabled: Boolean): AgentTriggerItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("triggerType", triggerType)
            cronExpr?.let { put("cronExpr", it) }
            put("prompt", prompt)
            conversationId?.let { put("conversationId", it) }
            put("enabled", enabled)
        }.toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/triggers"), payload, label = "Add trigger")
        parseSingleTrigger(body) ?: AgentTriggerItem(java.util.UUID.randomUUID().toString(), agentId, conversationId, triggerType, cronExpr, prompt, enabled)
    }

    override suspend fun updateTrigger(agentId: String, triggerId: String, triggerType: String, cronExpr: String?, prompt: String, conversationId: String?, enabled: Boolean): AgentTriggerItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("triggerType", triggerType)
            cronExpr?.let { put("cronExpr", it) }
            put("prompt", prompt)
            conversationId?.let { put("conversationId", it) }
            put("enabled", enabled)
        }.toString()
        val body = client.requestOrThrow("PUT", ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/triggers/${encodePathSegment(triggerId)}"), payload, label = "Update trigger")
        parseSingleTrigger(body) ?: AgentTriggerItem(triggerId, agentId, conversationId, triggerType, cronExpr, prompt, enabled)
    }

    override suspend fun deleteTrigger(agentId: String, triggerId: String) = withContext(Dispatchers.IO) {
        client.requestOrThrow("DELETE", ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/triggers/${encodePathSegment(triggerId)}"), label = "Delete trigger")
        Unit
    }

    override suspend fun runTrigger(agentId: String, triggerId: String): AgentTriggerItem = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/agents/${encodePathSegment(agentId)}/triggers/${encodePathSegment(triggerId)}/run"), "{}", label = "Run trigger")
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

fun parseSingleAgent(body: String): AgentItem? = runCatching {
    val root = JSONObject(body)
    agentFromJson(root.optJSONObject("agent") ?: root)
}.getOrNull()

private fun agentFromJson(obj: JSONObject) = AgentItem(
    id = obj.optString("id"),
    name = obj.optString("name"),
    description = obj.optString("description", ""),
    mode = obj.optString("mode", "auto"),
    systemPrompt = obj.optString("systemPrompt", ""),
    model = obj.optString("model").takeIf { it.isNotBlank() && it != "null" },
    pinned = obj.optBoolean("pinned", false),
    isOfficial = obj.optBoolean("isOfficial", false),
    createdAt = obj.optString("createdAt", ""),
    updatedAt = obj.optString("updatedAt", ""),
    kind = agentKindOf(obj),
    editable = agentEditableOf(obj),
    avatar = obj.optString("avatar").takeIf { it.isNotBlank() && it != "null" },
)

fun parseInstructions(body: String): List<AgentInstructionItem> {
    val arr = unwrapList(body, "instructions", "Instructions")
    val list = ArrayList<AgentInstructionItem>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        list += AgentInstructionItem(
            id = obj.optString("id"),
            agentId = obj.optString("agentId"),
            instruction = obj.optString("instruction"),
            isActive = obj.optBoolean("isActive", true),
            createdAt = obj.optString("createdAt", ""),
        )
    }
    return list
}

fun parseSingleInstruction(body: String): AgentInstructionItem? = runCatching {
    val root = JSONObject(body)
    val obj = root.optJSONObject("instruction") ?: root
    AgentInstructionItem(
        id = obj.optString("id"),
        agentId = obj.optString("agentId"),
        instruction = obj.optString("instruction"),
        isActive = obj.optBoolean("isActive", true),
        createdAt = obj.optString("createdAt", ""),
    )
}.getOrNull()

fun parseTriggers(body: String): List<AgentTriggerItem> {
    val arr = unwrapList(body, "triggers", "Triggers")
    val list = ArrayList<AgentTriggerItem>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        list += AgentTriggerItem(
            id = obj.optString("id"),
            agentId = obj.optString("agentId"),
            conversationId = obj.optString("conversationId").takeIf { it.isNotBlank() && it != "null" },
            triggerType = obj.optString("triggerType", "schedule"),
            cronExpr = obj.optString("cronExpr").takeIf { it.isNotBlank() && it != "null" },
            prompt = obj.optString("prompt"),
            enabled = obj.optBoolean("enabled", true),
            lastRunAt = obj.optString("lastRunAt").takeIf { it.isNotBlank() && it != "null" },
            createdAt = obj.optString("createdAt", ""),
        )
    }
    return list
}

fun parseSingleTrigger(body: String): AgentTriggerItem? = runCatching {
    val root = JSONObject(body)
    val obj = root.optJSONObject("trigger") ?: root
    AgentTriggerItem(
        id = obj.optString("id"),
        agentId = obj.optString("agentId"),
        conversationId = obj.optString("conversationId").takeIf { it.isNotBlank() && it != "null" },
        triggerType = obj.optString("triggerType", "schedule"),
        cronExpr = obj.optString("cronExpr").takeIf { it.isNotBlank() && it != "null" },
        prompt = obj.optString("prompt"),
        enabled = obj.optBoolean("enabled", true),
        lastRunAt = obj.optString("lastRunAt").takeIf { it.isNotBlank() && it != "null" },
        createdAt = obj.optString("createdAt", ""),
    )
}.getOrNull()

class AgentsRepository(
    dataSource: AgentsDataSource? = null,
) : BaseRemoteRepository<AgentItem, AgentsUiState>(
    source = dataSource ?: (if (TokenStore.token != null) RemoteAgentsDataSource() else InMemoryAgentsDataSource()),
) {
    override fun loadingState(): AgentsUiState = AgentsUiState.Loading
    override fun loadedState(items: List<AgentItem>): AgentsUiState = AgentsUiState.Loaded(items)
    override fun errorState(message: String, retryable: Boolean): AgentsUiState = AgentsUiState.Error(message, retryable)
    override fun itemsOf(state: AgentsUiState): List<AgentItem>? = (state as? AgentsUiState.Loaded)?.agents
    override fun withId(item: AgentItem, id: String): AgentItem = item.copy(id = id)
    override val errorFallback: String = "Agents load nahi ho paye."

    val agentsSource: AgentsDataSource get() = source as AgentsDataSource

    suspend fun update(item: AgentItem): WriteResult = try {
        val updated = agentsSource.update(item)
        val current = (state.value as? AgentsUiState.Loaded)?.agents.orEmpty()
        val next = current.map { if (it.id == item.id) updated else it }
        _state.value = AgentsUiState.Loaded(next)
        WriteResult.Success
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        WriteResult.Failure(e.message ?: "Failed to update agent.")
    }

    suspend fun generatePrompt(description: String, name: String = "", mode: String = "auto"): String =
        agentsSource.generatePrompt(description, name, mode)

    suspend fun fetchInstructions(agentId: String): List<AgentInstructionItem> = agentsSource.fetchInstructions(agentId)
    suspend fun addInstruction(agentId: String, instruction: String, isActive: Boolean = true): AgentInstructionItem =
        agentsSource.addInstruction(agentId, instruction, isActive)
    suspend fun updateInstruction(agentId: String, instructionId: String, instruction: String, isActive: Boolean): AgentInstructionItem =
        agentsSource.updateInstruction(agentId, instructionId, instruction, isActive)
    suspend fun deleteInstruction(agentId: String, instructionId: String) =
        agentsSource.deleteInstruction(agentId, instructionId)

    suspend fun fetchTriggers(agentId: String): List<AgentTriggerItem> = agentsSource.fetchTriggers(agentId)
    suspend fun addTrigger(agentId: String, triggerType: String, cronExpr: String?, prompt: String, conversationId: String?, enabled: Boolean): AgentTriggerItem =
        agentsSource.addTrigger(agentId, triggerType, cronExpr, prompt, conversationId, enabled)
    suspend fun updateTrigger(agentId: String, triggerId: String, triggerType: String, cronExpr: String?, prompt: String, conversationId: String?, enabled: Boolean): AgentTriggerItem =
        agentsSource.updateTrigger(agentId, triggerId, triggerType, cronExpr, prompt, conversationId, enabled)
    suspend fun deleteTrigger(agentId: String, triggerId: String) =
        agentsSource.deleteTrigger(agentId, triggerId)
    suspend fun runTrigger(agentId: String, triggerId: String): AgentTriggerItem =
        agentsSource.runTrigger(agentId, triggerId)

    /** One agent catalog page. Throws [ApiError] on failure; the catalog screen shows it with Retry. */
    suspend fun fetchCatalog(query: String, category: String?, offset: Int, limit: Int = CATALOG_PAGE_SIZE): AgentCatalogPage =
        agentsSource.fetchCatalog(query, category, limit, offset)

    /** One catalog agent with its system prompt, for the preview sheet. */
    suspend fun fetchCatalogAgent(slug: String): AgentCatalogItem = agentsSource.fetchCatalogAgent(slug)

    /**
     * Installs [slug] from the catalog and puts the returned agent into the
     * Loaded roster (replacing an older row with the same id), so the Agents
     * tab and the chat see it without a reload. Returns the installed agent,
     * or a [WriteResult.Failure] message.
     */
    suspend fun install(slug: String): Pair<AgentItem?, WriteResult> = try {
        val agent = agentsSource.installAgent(slug)
        val current = (state.value as? AgentsUiState.Loaded)?.agents
        if (current != null) {
            _state.value = AgentsUiState.Loaded(current.filterNot { it.id == agent.id } + agent)
        }
        agent to WriteResult.Success
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null to WriteResult.Failure((e as? ApiError)?.userMessage ?: "Agent add nahi ho paya.")
    }

    /** Team templates. Throws [ApiError] on failure; the Teams view shows it with Retry. */
    suspend fun fetchTeamTemplates(): List<TeamTemplate> = agentsSource.fetchTeamTemplates()

    /** Creates a team; returns it, or a [WriteResult.Failure] message. */
    suspend fun createTeam(request: TeamCreateRequest): Pair<CreatedTeam?, WriteResult> = try {
        agentsSource.createTeam(request) to WriteResult.Success
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null to WriteResult.Failure((e as? ApiError)?.userMessage ?: "Team nahi ban payi.")
    }
}

/* ============================================================================
 *  Skills
 * ==========================================================================*/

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

/* ---------------------------------------------------------------- catalog */

/** The catalog page size the Skill Library asks for. The server caps `limit` at 50. */
const val CATALOG_PAGE_SIZE = 25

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

/* ---------------------------------------------------------------- SKILL.md */

/** What a `SKILL.md` upload holds: frontmatter `name` / `description` plus the Markdown body. */
data class ParsedSkillMarkdown(
    val name: String,
    val description: String,
    val body: String,
)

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
    seed: List<SkillItem> = DuaAgentSkills.all.map {
        SkillItem(
            id = it.id,
            title = it.title,
            summary = it.summary,
            enabled = true,
            isStarter = true,
        )
    },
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
        val skill = items.firstOrNull { it.id == id }
        if (skill?.isStarter == true) throw IllegalStateException("Starter skills cannot be deleted.")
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

// ---------------------------------------------------------------------------
// Account sign-in, sign-out & notifications
// ---------------------------------------------------------------------------

data class NotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val status: String = "unread",
    val createdAt: String = "",
)

/**
 * Reads `GET /api/tasks` (`{ "tasks": [ task ] }`, newest 30 by update time) into Tasks screen rows.
 *
 * The row state comes from `lifecycleStatus` (`queued`, `running`, `completed`, `failed`, `stopped`,
 * `timed_out`), the six values `API_CONTRACT.md` lists under Dua AI tasks. A row without one falls
 * back to the legacy `status` (`waiting`, `running`, `completed`, `failed`, `cancelled`). A row with
 * no `id` is skipped. The title falls back to the prompt when the plan gave none.
 */
internal fun parseDuaTasks(body: String): List<DuaTask> {
    val arr = unwrapList(body, "tasks", "Tasks")
    val out = ArrayList<DuaTask>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        parseDuaTaskObject(o)?.let { out += it }
    }
    return out
}

internal fun parseSingleDuaTask(body: String): DuaTask? = runCatching {
    val root = JSONObject(body)
    val o = root.optJSONObject("task") ?: root
    parseDuaTaskObject(o)
}.getOrNull()

private fun parseDuaTaskObject(o: JSONObject): DuaTask? {
    val id = o.optString("id", "").takeIf { it.isNotBlank() && it != "null" } ?: return null
    val title = o.optString("title", "").takeIf { it.isNotBlank() && it != "null" }
        ?: o.optString("prompt", "").takeIf { it.isNotBlank() && it != "null" }
        ?: return null
    val lifecycle = o.optString("lifecycleStatus", "").takeIf { it.isNotBlank() && it != "null" }
    val statusStr = lifecycle ?: o.optString("status", "")
    val state = when (statusStr) {
        "queued", "waiting" -> DuaTaskState.Queued
        "running", "approval_needed" -> DuaTaskState.Running
        "completed" -> DuaTaskState.Completed
        "stopped", "cancelled" -> DuaTaskState.Stopped
        "timed_out" -> DuaTaskState.TimedOut
        else -> DuaTaskState.Failed
    }
    val artifactObj = o.optJSONObject("artifact")
    val artifactId = artifactObj?.optString("id", "")?.takeIf { it.isNotBlank() && it != "null" }
    val artifactUrl = artifactObj?.optString("url", "")?.takeIf { it.isNotBlank() && it != "null" }
    val stepsArr = o.optJSONArray("steps")
    val stepTitles = ArrayList<String>()
    val thoughts = if (stepsArr != null && stepsArr.length() > 0) {
        (0 until stepsArr.length()).mapNotNull { idx ->
            val stepObj = stepsArr.optJSONObject(idx) ?: return@mapNotNull null
            val stepTitle = stepObj.optString("title").ifBlank { stepObj.optString("agent") }
            if (stepTitle.isBlank()) return@mapNotNull null
            stepTitles += stepTitle
            val stepStatus = stepObj.optString("status")
            if (stepStatus.isNotBlank()) "$stepTitle ($stepStatus)" else stepTitle
        }.joinToString(" · ")
    } else ""
    return DuaTask(
        id = id,
        title = title,
        state = state,
        createdAtMs = o.optLong("createdAtMs", 0L),
        error = o.optString("error", "").takeIf { it.isNotBlank() && it != "null" },
        prompt = o.optString("prompt", title).ifBlank { title },
        artifactId = artifactId,
        artifactUrl = artifactUrl,
        thoughtsSummary = thoughts,
        steps = stepTitles,
    )
}

/**
 * The task calls the chat plan card and the Tasks screen share.
 * [create] plans a waiting task. [start] is a separate call.
 */
interface DuaTasksClient {
    suspend fun fetchAll(): List<DuaTask>
    suspend fun fetchOne(taskId: String): DuaTask
    suspend fun create(prompt: String, requestId: String = java.util.UUID.randomUUID().toString()): DuaTask
    suspend fun start(taskId: String): DuaTask
    suspend fun cancel(taskId: String): DuaTask
}

/**
 * Creates a waiting task and does not start it.
 * Chat quick-add and the Tasks screen quick-add both use this.
 */
internal suspend fun createTaskWithoutStarting(tasks: DuaTasksClient, prompt: String): DuaTask =
    tasks.create(prompt)

/**
 * Full lifecycle client for `/api/tasks*` (`GET`, `POST`, `start`, `continue`, `cancel`, `retry`).
 */
class RemoteTasksDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) : DuaTasksClient {
    override suspend fun fetchAll(): List<DuaTask> = withContext(Dispatchers.IO) {
        parseDuaTasks(client.requestOrThrow("GET", ApiConfig.url("/api/tasks"), label = "Tasks"))
    }

    override suspend fun fetchOne(taskId: String): DuaTask = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            "GET",
            ApiConfig.url("/api/tasks/${encodePathSegment(taskId)}"),
            label = "Task",
        )
        parseSingleDuaTask(body) ?: throw ApiError.forMalformedResponse("Task")
    }

    override suspend fun create(prompt: String, requestId: String = java.util.UUID.randomUUID().toString()): DuaTask = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("prompt", prompt.trim())
            .put("team", JSONObject.NULL)
            .put("requestId", requestId)
            .toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/tasks"), body = payload, label = "Create task")
        parseSingleDuaTask(body) ?: throw ApiError.forMalformedResponse("Create task")
    }

    override suspend fun start(taskId: String): DuaTask = action(taskId, "start", "Start task")
    suspend fun continueTask(taskId: String): DuaTask = action(taskId, "continue", "Continue task")
    override suspend fun cancel(taskId: String): DuaTask = action(taskId, "cancel", "Cancel task")
    suspend fun retry(taskId: String): DuaTask = action(taskId, "retry", "Retry task")

    private suspend fun action(taskId: String, suffix: String, label: String): DuaTask = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            "POST",
            ApiConfig.url("/api/tasks/${encodePathSegment(taskId)}/$suffix"),
            body = "{}",
            label = label,
        )
        parseSingleDuaTask(body) ?: throw ApiError.forMalformedResponse(label)
    }
}

/** Status of the owner's daily Morning brief returned by `GET /api/brief/latest`. */
enum class MorningBriefStatus {
    Ok,
    Empty,
    Failed,
    Unknown,
    ;

    companion object {
        fun fromWire(value: String?): MorningBriefStatus = when (value?.trim()?.lowercase()) {
            "ok" -> Ok
            "empty" -> Empty
            "failed" -> Failed
            else -> Unknown
        }
    }
}

/** Latest Morning brief payload returned by `GET /api/brief/latest`. */
data class LatestMorningBrief(
    val text: String,
    val status: MorningBriefStatus,
    val createdAt: String = "",
)

internal fun parseLatestMorningBrief(body: String): LatestMorningBrief? = runCatching {
    val trimmed = body.trim()
    if (trimmed.isEmpty() || trimmed == "{}") return@runCatching null
    val root = JSONObject(trimmed)
    val obj = root.optJSONObject("brief") ?: root
    val statusRaw = obj.optString("status", "")
    val text = obj.optString("text", "").trim()
    val createdAt = obj.optString("createdAt", obj.optString("created_at", "")).trim()
    val status = MorningBriefStatus.fromWire(statusRaw)
    if (status == MorningBriefStatus.Unknown && text.isEmpty() && createdAt.isEmpty()) return@runCatching null
    LatestMorningBrief(text = text, status = status, createdAt = createdAt)
}.getOrNull()

/**
 * Read-only client for `GET /api/brief/latest`. Returns `null` when no brief exists yet (`404` or empty object).
 */
class RemoteBriefDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) {
    suspend fun fetchLatest(): LatestMorningBrief? = withContext(Dispatchers.IO) {
        val body = try {
            client.requestOrThrow("GET", ApiConfig.url("/api/brief/latest"), label = "Morning brief")
        } catch (e: ApiError) {
            if (e.status == 404) return@withContext null
            throw e
        }
        parseLatestMorningBrief(body)
    }
}

/** One workflow execution from `GET /api/workflow-executions`. */
data class WorkflowExecutionItem(
    val id: String,
    val workflowId: String,
    val title: String,
    val status: String,
    val attempt: Int = 1,
    val cancelRequested: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = "",
    val finishedAt: String? = null,
    val error: String? = null,
)

internal fun parseWorkflowExecutionObject(obj: JSONObject): WorkflowExecutionItem? {
    val id = obj.optString("id", "").trim()
    if (id.isEmpty()) return null
    val rawTitle = obj.optString("title", "").trim()
    val wfId = obj.optString("workflowId", obj.optString("workflow_id", "")).trim()
    return WorkflowExecutionItem(
        id = id,
        workflowId = wfId,
        title = rawTitle.ifBlank { wfId.ifBlank { "Workflow run" } },
        status = obj.optString("status", "queued").trim().ifBlank { "queued" },
        attempt = obj.optInt("attempt", 1).coerceAtLeast(1),
        cancelRequested = obj.optBoolean("cancelRequested", obj.optBoolean("cancel_requested", false)),
        createdAt = obj.optString("createdAt", obj.optString("created_at", "")).trim(),
        updatedAt = obj.optString("updatedAt", obj.optString("updated_at", "")).trim(),
        finishedAt = obj.optString("finishedAt", obj.optString("finished_at", ""))
            .takeIf { it.isNotBlank() && it != "null" },
        error = obj.optString("error", "").takeIf { it.isNotBlank() && it != "null" },
    )
}

/** Parses `GET /api/workflow-executions` `{ "runs": [...] }`. */
fun parseWorkflowExecutions(body: String): List<WorkflowExecutionItem> {
    val arr = runCatching { JSONObject(body.trim()).optJSONArray("runs") }.getOrNull()
        ?: throw ApiError.forMalformedResponse("Workflows")
    val out = ArrayList<WorkflowExecutionItem>(arr.length())
    for (i in 0 until arr.length()) {
        arr.optJSONObject(i)?.let(::parseWorkflowExecutionObject)?.let { out += it }
    }
    return out
}

/** Parses `{ "run": { ... } }` from workflow execution control routes. */
fun parseSingleWorkflowExecution(body: String): WorkflowExecutionItem? = runCatching {
    val root = JSONObject(body.trim())
    parseWorkflowExecutionObject(root.optJSONObject("run") ?: root)
}.getOrNull()

/** Client for `/api/workflow-executions` list, cancel, and retry routes. */
class RemoteWorkflowsDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) {
    suspend fun fetchExecutions(workflowId: String? = null): List<WorkflowExecutionItem> =
        withContext(Dispatchers.IO) {
            val suffix = workflowId?.takeIf { it.isNotBlank() }?.let { "?workflowId=${encodePathSegment(it)}" }.orEmpty()
            val body = client.requestOrThrow("GET", ApiConfig.url("/api/workflow-executions$suffix"), label = "Workflows")
            parseWorkflowExecutions(body)
        }

    suspend fun cancel(runId: String, expectedAttempt: Int): WorkflowExecutionItem =
        control(runId, "cancel", expectedAttempt, "Cancel workflow")

    suspend fun retry(runId: String, expectedAttempt: Int): WorkflowExecutionItem =
        control(runId, "retry", expectedAttempt, "Retry workflow")

    private suspend fun control(
        runId: String,
        action: String,
        expectedAttempt: Int,
        label: String,
    ): WorkflowExecutionItem = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            "POST",
            ApiConfig.url("/api/workflow-executions/${encodePathSegment(runId)}/$action"),
            body = JSONObject().put("expectedAttempt", expectedAttempt.coerceAtLeast(1)).toString(),
            label = label,
        )
        parseSingleWorkflowExecution(body) ?: throw ApiError.forMalformedResponse(label)
    }
}

data class BackendConfig(
    val realtimeEnabled: Boolean = false,
    val passwordResetEnabled: Boolean = true,
)

data class AccountProfile(
    val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val phoneNumber: String = "",
    val about: String = "",
    val username: String = "",
    val links: String = "",
    val location: String = "",
    val gender: String = "",
    val tags: List<String> = emptyList(),
)

data class RealtimeConfig(
    val enabled: Boolean = false,
    val url: String = "",
    val anonKey: String = "",
    val tables: List<String> = emptyList(),
)

data class AccountSessionSnapshot(
    val configured: Boolean = false,
    val user: AccountProfile? = null,
    val aiAccess: Boolean = false,
    val realtime: RealtimeConfig = RealtimeConfig(),
)

fun parseAccountProfile(obj: JSONObject): AccountProfile {
    val rawTags = obj.optJSONArray("tags")
    val tags = if (rawTags != null) {
        (0 until rawTags.length()).mapNotNull { rawTags.optString(it).trim().takeIf { s -> s.isNotEmpty() } }
    } else emptyList()
    return AccountProfile(
        id = obj.optString("id", "").trim(),
        email = obj.optString("email", "").trim(),
        displayName = obj.optString("displayName", "").trim(),
        avatarUrl = obj.optString("avatarUrl", "").trim(),
        phoneNumber = obj.optString("phoneNumber", "").trim(),
        about = obj.optString("about", "").trim(),
        username = obj.optString("username", "").trim(),
        links = obj.optString("links", "").trim(),
        location = obj.optString("location", "").trim(),
        gender = obj.optString("gender", "").trim(),
        tags = tags,
    )
}

fun parseAccountSession(body: String): AccountSessionSnapshot = runCatching {
    val root = JSONObject(body.trim())
    val userObj = root.optJSONObject("user")
    val rtObj = root.optJSONObject("realtime")
    val tablesArr = rtObj?.optJSONArray("tables")
    val tables = if (tablesArr != null) {
        (0 until tablesArr.length()).mapNotNull { tablesArr.optString(it).trim().takeIf { t -> t.isNotEmpty() } }
    } else emptyList()
    AccountSessionSnapshot(
        configured = root.optBoolean("configured", false),
        user = userObj?.let(::parseAccountProfile),
        aiAccess = root.optBoolean("ai_access", false),
        realtime = RealtimeConfig(
            enabled = rtObj?.optBoolean("enabled", false) ?: false,
            url = rtObj?.optString("url", "")?.trim().orEmpty(),
            anonKey = rtObj?.optString("anonKey", "")?.trim().orEmpty(),
            tables = tables,
        ),
    )
}.getOrDefault(AccountSessionSnapshot())

/**
 * The account endpoints: email sign-in and sign-out.
 *
 * @param client the shared HTTP client. A test injects one with a fake
 *   transport; the default sends the session token [TokenStore] holds.
 */
class RemoteAccountDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
    private val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO,
) {

    /**
     * Signs in with email and password and stores the session access token.
     *
     * @param inviteCode a friend-circle invite code (`DUA-XXXX-XXXX`). Only a
     *   first sign-in of a not-yet-joined account needs one; it is sent only when
     *   not blank.
     * @return the access token that was stored. Blank and whitespace-only tokens
     *   are refused: [TokenStore] would normalise them to null, which is not a
     *   successful sign-in.
     */
    suspend fun emailLogin(email: String, password: String, inviteCode: String? = null): String = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("email", email.trim())
            .put("password", password)
            .apply { inviteCode?.trim()?.takeIf { it.isNotEmpty() }?.let { put("inviteCode", it) } }
            .toString()
        val body = client.requestOrThrow(
            method = "POST",
            url = ApiConfig.url("/api/account/email-login"),
            body = payload,
            label = "Sign in",
        )
        storeSession(body, "Sign in")
    }

    /**
     * Signs in with a Google ID token (`POST /api/account/google-token`) and
     * stores the session access token. [rawNonce] is the nonce whose SHA-256
     * went into the token request. [inviteCode] is only for a first sign-in of
     * a not-yet-joined account.
     */
    suspend fun googleSignIn(idToken: String, rawNonce: String, inviteCode: String? = null): String = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("idToken", idToken)
            .put("nonce", rawNonce)
            .apply { inviteCode?.trim()?.takeIf { it.isNotEmpty() }?.let { put("inviteCode", it) } }
            .toString()
        val body = client.requestOrThrow(
            method = "POST",
            url = ApiConfig.url("/api/account/google-token"),
            body = payload,
            label = "Google sign in",
        )
        storeSession(body, "Google sign in")
    }

    /**
     * Creates an account with a friend-circle invite code.
     *
     * The backend checks the code before it creates anything and makes the new
     * account a member. Supabase usually asks the friend to confirm the email
     * first, so the common answer is [SignupResult.ConfirmEmail]; the friend then
     * signs in with [emailLogin] and no code.
     */
    suspend fun emailSignup(email: String, password: String, inviteCode: String): SignupResult = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("email", email.trim())
            .put("password", password)
            .put("inviteCode", inviteCode.trim())
            .toString()
        val body = client.requestOrThrow(
            method = "POST",
            url = ApiConfig.url("/api/account/email-signup"),
            body = payload,
            label = "Join",
        )
        val json = try {
            JSONObject(body)
        } catch (e: org.json.JSONException) {
            throw ApiError.forMalformedResponse("Join")
        }
        if (json.optBoolean("confirmationRequired", false)) {
            SignupResult.ConfirmEmail(json.optString("message").trim())
        } else {
            SignupResult.SignedIn(storeSession(body, "Join"))
        }
    }

    /**
     * Saves [name] as this account's display name on the server
     * (`PUT /api/account/profile`), the name the friend circle sees.
     *
     * The backend needs the signed-in account id (`expectedAccountId`) so a
     * name typed under one account is never written to another; it is read
     * from `GET /api/account/session` first.
     *
     * @return the name the server stored (spaces collapsed, trimmed).
     */
    suspend fun saveDisplayName(name: String): String =
        updateProfile(displayName = name).displayName.ifBlank { name.trim() }

    /** Reads full session snapshot including extended profile metadata and Realtime config. */
    suspend fun fetchSessionSnapshot(): AccountSessionSnapshot = withContext(ioDispatcher) {
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/account/session"), label = "Session")
        parseAccountSession(body)
    }

    /** Updates one or more extended profile fields via `PUT /api/account/profile`. */
    suspend fun updateProfile(
        displayName: String? = null,
        about: String? = null,
        username: String? = null,
        links: String? = null,
        location: String? = null,
        gender: String? = null,
        tags: List<String>? = null,
        avatarUrl: String? = null,
    ): AccountProfile = withContext(ioDispatcher) {
        val session = client.requestOrThrow("GET", ApiConfig.url("/api/account/session"), label = "Profile")
        val accountId = runCatching { JSONObject(session).optJSONObject("user")?.optString("id") }
            .getOrNull()?.trim().orEmpty()
        if (accountId.isEmpty()) throw ApiError(status = 401, retryable = false, userMessage = "Profile: sign-in required.")
        val payload = JSONObject().apply {
            put("expectedAccountId", accountId)
            if (displayName != null) put("displayName", displayName.trim())
            if (about != null) put("about", about.trim())
            if (username != null) put("username", username.trim())
            if (links != null) put("links", links.trim())
            if (location != null) put("location", location.trim())
            if (gender != null) put("gender", gender.trim())
            if (tags != null) put("tags", JSONArray(tags))
            if (avatarUrl != null) put("avatarUrl", avatarUrl.trim())
        }.toString()
        val body = client.requestOrThrow("PUT", ApiConfig.url("/api/account/profile"), body = payload, label = "Profile")
        val userObj = runCatching { JSONObject(body).optJSONObject("user") }.getOrNull()
        userObj?.let(::parseAccountProfile) ?: AccountProfile(id = accountId, displayName = displayName?.trim().orEmpty())
    }

    /** Saves phone number via `PUT /api/account/phone` (empty clears). */
    suspend fun savePhoneNumber(phone: String): String = withContext(ioDispatcher) {
        val session = client.requestOrThrow("GET", ApiConfig.url("/api/account/session"), label = "Phone")
        val accountId = runCatching { JSONObject(session).optJSONObject("user")?.optString("id") }
            .getOrNull()?.trim().orEmpty()
        if (accountId.isEmpty()) throw ApiError(status = 401, retryable = false, userMessage = "Profile: sign-in required.")
        val payload = JSONObject()
            .put("phoneNumber", phone.trim())
            .put("expectedAccountId", accountId)
            .toString()
        val body = client.requestOrThrow("PUT", ApiConfig.url("/api/account/phone"), body = payload, label = "Phone")
        runCatching { JSONObject(body).optJSONObject("user")?.optString("phoneNumber") }
            .getOrNull()?.trim() ?: phone.trim()
    }

    /** Stores the access and refresh tokens of a `{ session: {...} }` body and returns the access token. */
    private fun storeSession(body: String, label: String): String {
        val accessToken = try {
            JSONObject(body)
                .optJSONObject("session")
                ?.optString("accessToken")
                ?.trim()
                .orEmpty()
        } catch (e: org.json.JSONException) {
            throw ApiError.forMalformedResponse(label)
        }
        if (accessToken.isEmpty()) {
            throw ApiError.forMalformedResponse(label)
        }
        // Keep the refresh token so an expired session is renewed instead of
        // signing the user out after an hour (TokenStore.refreshSession).
        val refreshToken = runCatching {
            JSONObject(body).optJSONObject("session")?.optString("refreshToken")
        }.getOrNull()
        TokenStore.token = accessToken
        TokenStore.rememberRefreshToken(refreshToken)
        return TokenStore.token ?: accessToken
    }

    /**
     * Signs out.
     *
     * The server call is best-effort: a network failure still clears the local
     * session, because leaving a token in memory after the user asked to sign
     * out would keep sending it. Cancellation is not a network failure and is
     * rethrown after the local session is cleared, so a leaving screen still
     * ends the session and structured concurrency still works.
     */
    suspend fun logout() {
        var cancelled: CancellationException? = null
        try {
            withContext(Dispatchers.IO) {
                client.requestOrThrow(
                    method = "POST",
                    url = ApiConfig.url("/api/account/logout"),
                    body = "{}",
                    label = "Sign out",
                )
            }
        } catch (e: CancellationException) {
            cancelled = e
        } catch (_: Exception) {
            // The local session is cleared below either way.
        } finally {
            TokenStore.token = null
        }
        val toRethrow = cancelled
        if (toRethrow != null) throw toRethrow
    }

    /** Requests a password reset link for [email]. */
    suspend fun resetPassword(email: String): Boolean = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("email", email.trim())
        }.toString()
        val body = client.requestOrThrow(
            method = "POST",
            url = ApiConfig.url("/api/auth/reset-password"),
            body = payload,
            label = "Password reset",
        )
        runCatching { JSONObject(body).optBoolean("ok", true) }.getOrDefault(true)
    }

    /**
     * Permanently deletes the signed-in account (`DELETE /api/account/delete`).
     * Clears [TokenStore.token] on success.
     */
    suspend fun deleteAccount(): Boolean = withContext(Dispatchers.IO) {
        val session = client.requestOrThrow("GET", ApiConfig.url("/api/account/session"), label = "Delete account")
        val accountId = runCatching { JSONObject(session).optJSONObject("user")?.optString("id") }
            .getOrNull()?.trim().orEmpty()
        if (accountId.isEmpty()) throw ApiError(status = 401, retryable = false, userMessage = "Sign-in required.")
        val payload = JSONObject()
            .put("expectedAccountId", accountId)
            .put("confirmation", "DELETE MY ACCOUNT")
            .toString()
        val body = client.requestOrThrow(
            method = "DELETE",
            url = ApiConfig.url("/api/account/delete"),
            body = payload,
            label = "Delete account",
        )
        val deleted = runCatching { JSONObject(body).optBoolean("deleted", true) }.getOrDefault(true)
        if (deleted) TokenStore.token = null
        deleted
    }

    /** Registers a device push token (FCM). */
    suspend fun registerDevice(
        token: String,
        platform: String = "android",
        deviceName: String = "Android Device",
    ): Boolean = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("token", token.trim())
            put("platform", platform)
            put("deviceName", deviceName)
        }.toString()
        val body = client.requestOrThrow(
            method = "POST",
            url = ApiConfig.url("/api/devices/register"),
            body = payload,
            label = "Register device",
        )
        body.isNotBlank()
    }

    /** Unregisters a device push token. */
    suspend fun unregisterDevice(token: String): Boolean = withContext(Dispatchers.IO) {
        client.requestOrThrow(
            method = "DELETE",
            url = ApiConfig.url("/api/devices/${encodePathSegment(token.trim())}"),
            label = "Unregister device",
        )
        true
    }

    /** Fetches system notifications. */
    suspend fun fetchNotifications(): List<NotificationItem> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            method = "GET",
            url = ApiConfig.url("/api/notifications"),
            label = "Notifications",
        )
        val array = unwrapList(body, key = "notifications", label = "Notifications")
        val out = ArrayList<NotificationItem>(array.length())
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val id = o.optString("id", "").takeIf { it.isNotBlank() } ?: continue
            out += NotificationItem(
                id = id,
                title = o.optString("title", "Notification"),
                body = o.optString("body", o.optString("message", "")),
                status = o.optString("status", "unread"),
                createdAt = o.optString("createdAt", o.optString("created_at", "")),
            )
        }
        out
    }

    /** Fetches the owner's Dua AI tasks (`GET /api/tasks`, owner-only on the server). */
    suspend fun fetchDuaTasks(): List<DuaTask> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            method = "GET",
            url = ApiConfig.url("/api/tasks"),
            label = "Tasks",
        )
        parseDuaTasks(body)
    }

    /** Marks a notification as read. */
    suspend fun markNotificationRead(id: String): Boolean = withContext(Dispatchers.IO) {
        client.requestOrThrow(
            method = "PUT",
            url = ApiConfig.url("/api/notifications/${encodePathSegment(id)}/read"),
            label = "Mark notification read",
        )
        true
    }

    /** Fetches backend configuration and feature flags. */
    suspend fun fetchConfig(): BackendConfig = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            method = "GET",
            url = ApiConfig.url("/api/config"),
            label = "Config",
        )
        val root = runCatching { JSONObject(body) }.getOrNull()
        val realtimeObj = root?.optJSONObject("realtime")
        val realtimeEnabled = realtimeObj?.optBoolean("enabled", false) ?: false
        BackendConfig(
            realtimeEnabled = realtimeEnabled,
            passwordResetEnabled = true,
        )
    }
}

/** What [RemoteAccountDataSource.emailSignup] ended with. */
sealed interface SignupResult {
    /** The server returned a session; the token is already stored. */
    data class SignedIn(val token: String) : SignupResult

    /** The account exists and joined the circle; the email must be confirmed before signing in. */
    data class ConfirmEmail(val message: String) : SignupResult
}

/** An invite code the owner created. `status` is `active`, `used`, `expired` or `revoked`. */
data class FriendInvite(val id: String, val createdAt: String, val expiresAt: String, val status: String)

/** A friend who joined with an invite code. */
data class FriendMember(val userId: String, val email: String, val joinedAt: String)

/** The owner's friend circle: members, invites and the member limit. */
data class FriendCircle(val limit: Int, val invites: List<FriendInvite>, val members: List<FriendMember>)

/** A new invite; [code] is shown once and is not stored anywhere on the server. */
data class CreatedInvite(val code: String, val invite: FriendInvite)

/**
 * The owner-only friend circle endpoints (`/api/invites`, `/api/members`).
 *
 * A friend's token gets `403` on every call; the screen shows that message.
 */
class RemoteInvitesDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) {
    /** `GET /api/invites`. */
    suspend fun load(): FriendCircle = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/invites"), label = "Friend circle")
        parseFriendCircle(body) ?: throw ApiError.forMalformedResponse("Friend circle")
    }

    /** `POST /api/invites`: a new one-time code, valid for 7 days. */
    suspend fun create(): CreatedInvite = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/invites"), body = "{}", label = "Invite")
        val json = runCatching { JSONObject(body) }.getOrNull()
        val code = json?.optString("code").orEmpty().trim()
        val invite = json?.optJSONObject("invite")?.let(::parseInvite)
        if (code.isEmpty() || invite == null) throw ApiError.forMalformedResponse("Invite")
        CreatedInvite(code, invite)
    }

    /** `DELETE /api/invites/:id`: cancels an unused invite. */
    suspend fun revoke(id: String) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow("DELETE", ApiConfig.url("/api/invites/" + encodePathSegment(id)), label = "Cancel invite")
        }
    }

    /** `DELETE /api/members/:userId`: removes a friend. Their own data is not deleted. */
    suspend fun removeMember(userId: String) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow("DELETE", ApiConfig.url("/api/members/" + encodePathSegment(userId)), label = "Remove friend")
        }
    }
}

private fun parseInvite(json: JSONObject): FriendInvite? {
    val id = json.optString("id").trim()
    if (id.isEmpty()) return null
    return FriendInvite(
        id = id,
        createdAt = json.optString("createdAt"),
        expiresAt = json.optString("expiresAt"),
        status = json.optString("status").ifBlank { "active" },
    )
}

/** Parses `GET /api/invites`; null when the body is not that shape. */
internal fun parseFriendCircle(body: String): FriendCircle? {
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
    val invites = json.optJSONArray("invites") ?: return null
    val members = json.optJSONArray("members") ?: return null
    return FriendCircle(
        limit = json.optInt("limit", 20),
        invites = (0 until invites.length()).mapNotNull { invites.optJSONObject(it)?.let(::parseInvite) },
        members = (0 until members.length()).mapNotNull { index ->
            val row = members.optJSONObject(index) ?: return@mapNotNull null
            val userId = row.optString("userId").trim()
            if (userId.isEmpty()) null else FriendMember(userId, row.optString("email"), row.optString("joinedAt"))
        },
    )
}

// ---------------------------------------------------------------------------
// Write feedback — delete + undo + failure flow
// ---------------------------------------------------------------------------

/**
 * Deletes [item] and reports the outcome, offering Undo only when it worked.
 *
 * Call this from the screen's coroutine scope; it suspends for as long as the
 * snackbar is on screen (that is how `showSnackbar` works), which is also what
 * makes the Undo decision possible.
 *
 * @param item the row the user confirmed deleting.
 * @param snackbarHostState the screen's host — the same one every other
 *   snackbar on that screen uses, so the surfaces stay consistent.
 * @param deletedMessage the success text, e.g. `"Artifact deleted"`.
 * @param undoFailedMessage shown when the delete worked but re-adding the item
 *   did not, e.g. `"Artifact restore nahi ho paya."`.
 */
suspend fun <T : Identifiable, S> BaseRemoteRepository<T, S>.deleteWithUndo(
    item: T,
    snackbarHostState: SnackbarHostState,
    deletedMessage: String,
    undoFailedMessage: String,
) {
    when (val result = delete(item.id)) {
        is WriteResult.Success -> {
            // The row is really gone, so Undo is a real offer.
            val snackbar = snackbarHostState.showSnackbar(
                message = deletedMessage,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short,
            )
            if (snackbar == SnackbarResult.ActionPerformed) {
                val restored = restore(item)
                if (restored is WriteResult.Failure) {
                    snackbarHostState.showSnackbar(
                        message = undoFailedMessage,
                        duration = SnackbarDuration.Long,
                    )
                }
            }
        }

        is WriteResult.Failure -> {
            // Nothing was deleted, so there is nothing to undo — say so plainly
            // and keep the row on screen. `result.message` is already the
            // repository's safe sentence (see BaseRemoteRepository).
            snackbarHostState.showSnackbar(
                message = result.message,
                duration = SnackbarDuration.Long,
            )
            // The message has been shown, so the published error is stale now.
            clearWriteError()
        }
    }
}

/** One message in a friend group. [senderId] is null on messages saved before groups existed. */
data class GroupMessage(
    val id: String,
    val senderId: String?,
    val role: String,
    val content: String,
    val createdAt: String,
)

/** Who is in a friend group: its owner plus the people they added. */
data class GroupMembers(val ownerId: String, val memberIds: List<String>)

/** An artifact shared into a group (`GET /api/conversations/:id/artifacts`). [mine] is true for the sharer. */
data class SharedArtifact(val artifact: ArtifactItem, val ownerId: String, val mine: Boolean, val sharedAt: String)

/** A shared artifact opened for reading: its row plus the newest version's text (null when it has none). */
data class SharedArtifactView(val artifact: ArtifactItem, val ownerId: String, val mine: Boolean, val content: String?, val versionNum: Int?)

/** One comment on an artifact. [mine] is true for the author. */
data class ArtifactComment(val id: String, val authorId: String, val body: String, val createdAt: String, val mine: Boolean)

/** The longest comment the backend stores (`COMMENT_MAX` in `artifact-shares.mjs`). */
const val ARTIFACT_COMMENT_MAX = 2000

/** A person in the friend circle, from `GET /api/profiles`. */
data class CircleProfile(val userId: String, val displayName: String, val avatarUrl: String, val role: String)

/**
 * Friend groups (backend Phase 2): create, read and post messages, and manage
 * members. Messages and members go through `/api/conversations/:id/...`; the
 * names come from `/api/profiles`.
 */
class RemoteGroupsDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) {
    /** `POST /api/conversations` with the friend-group marker. */
    suspend fun create(title: String): ConversationItem = withContext(Dispatchers.IO) {
        val sent = ConversationItem(id = "", title = title.trim(), agentId = FRIEND_GROUP_AGENT_ID)
        val payload = JSONObject().put("title", sent.title).put("agentId", FRIEND_GROUP_AGENT_ID).toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/conversations"), body = payload, label = "New group")
        parseSingleConversation(body, fallback = sent)?.takeIf { it.id.isNotBlank() }
            ?: throw ApiError.forMalformedResponse("New group")
    }

    /** `POST /api/conversations/dms`: creates or returns a 1:1 DM with [userId] from the circle. */
    suspend fun openOrCreateDm(userId: String): ConversationItem = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("userId", userId.trim()).toString()
        val body = client.requestOrThrow("POST", ApiConfig.url("/api/conversations/dms"), body = payload, label = "Direct message")
        parseSingleConversation(body)?.takeIf { it.id.isNotBlank() }
            ?: throw ApiError.forMalformedResponse("Direct message")
    }

    /** `GET /api/conversations/:id/messages`, oldest first. */
    suspend fun messages(conversationId: String): List<GroupMessage> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            "GET",
            ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/messages?limit=200"),
            label = "Group",
        )
        val list = runCatching { JSONObject(body).optJSONArray("messages") }.getOrNull()
            ?: throw ApiError.forMalformedResponse("Group")
        (0 until list.length()).mapNotNull { index -> list.optJSONObject(index)?.let(::parseGroupMessage) }
    }

    /** `POST /api/conversations/:id/messages`: a message from this account. */
    suspend fun send(conversationId: String, content: String): GroupMessage = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            "POST",
            ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/messages"),
            body = JSONObject().put("content", content.trim()).toString(),
            label = "Send",
        )
        runCatching { JSONObject(body).optJSONObject("message") }.getOrNull()?.let(::parseGroupMessage)
            ?: throw ApiError.forMalformedResponse("Send")
    }

    /** `GET /api/conversations/:id/members`. */
    suspend fun members(conversationId: String): GroupMembers = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            "GET",
            ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/members"),
            label = "Members",
        )
        val json = runCatching { JSONObject(body) }.getOrNull() ?: throw ApiError.forMalformedResponse("Members")
        val rows = json.optJSONArray("members") ?: throw ApiError.forMalformedResponse("Members")
        GroupMembers(
            ownerId = json.optString("ownerId"),
            memberIds = (0 until rows.length()).mapNotNull { rows.optJSONObject(it)?.optString("userId")?.takeIf(String::isNotBlank) },
        )
    }

    /** `POST /api/conversations/:id/members`: the group owner adds someone from the circle. */
    suspend fun addMember(conversationId: String, userId: String) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                "POST",
                ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/members"),
                body = JSONObject().put("userId", userId).toString(),
                label = "Add member",
            )
        }
    }

    /** `DELETE /api/conversations/:id/members/:userId`: the owner removes someone, or a member leaves. */
    suspend fun removeMember(conversationId: String, userId: String) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                "DELETE",
                ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/members/${encodePathSegment(userId)}"),
                label = "Remove member",
            )
        }
    }

    /** `PUT /api/conversations/:id`: renames the group title (owner-only). */
    suspend fun rename(conversationId: String, title: String): ConversationItem = withContext(Dispatchers.IO) {
        val clean = title.trim()
        val body = client.requestOrThrow(
            "PUT",
            ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}"),
            body = JSONObject().put("title", clean).toString(),
            label = "Rename group",
        )
        parseSingleConversation(body) ?: ConversationItem(id = conversationId, title = clean, agentId = FRIEND_GROUP_AGENT_ID)
    }

    /** `DELETE /api/conversations/:id`: owner disbands the group and its messages. */
    suspend fun disband(conversationId: String) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                "DELETE",
                ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}"),
                label = "Disband group",
            )
        }
    }

    /** `GET /api/profiles`: the owner and friends with their names. */
    suspend fun circle(): List<CircleProfile> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/profiles"), label = "Friend circle")
        val rows = runCatching { JSONObject(body).optJSONArray("profiles") }.getOrNull()
            ?: throw ApiError.forMalformedResponse("Friend circle")
        (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val userId = row.optString("userId").trim()
            if (userId.isEmpty()) null else CircleProfile(userId, row.optString("displayName"), row.optString("avatarUrl"), row.optString("role"))
        }
    }

    /** `POST /api/artifacts/:id/shares`: the owner shares their artifact into a group. */
    suspend fun shareArtifact(artifactId: String, conversationId: String) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                "POST",
                ApiConfig.url("/api/artifacts/${encodePathSegment(artifactId)}/shares"),
                body = JSONObject().put("conversationId", conversationId).toString(),
                label = "Share",
            )
        }
    }

    /** `GET /api/artifacts/:id/shares`: the groups the owner shared it into. */
    suspend fun artifactShares(artifactId: String): Set<String> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/artifacts/${encodePathSegment(artifactId)}/shares"), label = "Share")
        val rows = runCatching { JSONObject(body).optJSONArray("shares") }.getOrNull() ?: throw ApiError.forMalformedResponse("Share")
        (0 until rows.length()).mapNotNull { rows.optJSONObject(it)?.optString("conversationId")?.takeIf(String::isNotBlank) }.toSet()
    }

    /** `DELETE /api/artifacts/:id/shares/:conversationId`. */
    suspend fun unshareArtifact(artifactId: String, conversationId: String) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                "DELETE",
                ApiConfig.url("/api/artifacts/${encodePathSegment(artifactId)}/shares/${encodePathSegment(conversationId)}"),
                label = "Share",
            )
        }
    }

    /** `GET /api/conversations/:id/artifacts`: what the group can read, newest share first. */
    suspend fun groupArtifacts(conversationId: String): List<SharedArtifact> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            "GET",
            ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/artifacts"),
            label = "Shared artifacts",
        )
        val rows = runCatching { JSONObject(body).optJSONArray("artifacts") }.getOrNull()
            ?: throw ApiError.forMalformedResponse("Shared artifacts")
        (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val artifact = parseArtifactObject(row) ?: return@mapNotNull null
            val ownerId = row.optString("ownerId").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SharedArtifact(artifact, ownerId, row.optBoolean("mine", false), row.optString("sharedAt"))
        }
    }

    /** `GET /api/artifacts/:id/view?owner=`: a shared (or own) artifact with its newest content. */
    suspend fun viewArtifact(artifactId: String, ownerId: String?): SharedArtifactView = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", artifactUrl(artifactId, "view", ownerId), label = "Artifact")
        val json = runCatching { JSONObject(body) }.getOrNull() ?: throw ApiError.forMalformedResponse("Artifact")
        val row = json.optJSONObject("artifact") ?: throw ApiError.forMalformedResponse("Artifact")
        val artifact = parseArtifactObject(row) ?: throw ApiError.forMalformedResponse("Artifact")
        SharedArtifactView(
            artifact = artifact,
            ownerId = row.optString("ownerId").ifBlank { ownerId.orEmpty() },
            mine = row.optBoolean("mine", ownerId == null),
            content = if (json.isNull("content")) null else json.optString("content"),
            versionNum = json.optInt("versionNum", 0).takeIf { it > 0 },
        )
    }

    /** `GET /api/artifacts/:id/comments?owner=`, oldest first. A null [ownerId] means the caller's own artifact. */
    suspend fun artifactComments(artifactId: String, ownerId: String?): List<ArtifactComment> = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", artifactUrl(artifactId, "comments", ownerId), label = "Comments")
        val rows = runCatching { JSONObject(body).optJSONArray("comments") }.getOrNull()
            ?: throw ApiError.forMalformedResponse("Comments")
        (0 until rows.length()).mapNotNull { rows.optJSONObject(it)?.let(::parseArtifactComment) }
    }

    /** `POST /api/artifacts/:id/comments`: a comment from this account. */
    suspend fun addArtifactComment(artifactId: String, ownerId: String?, body: String): ArtifactComment = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("body", body.trim())
        ownerId?.let { payload.put("owner", it) }
        val response = client.requestOrThrow(
            "POST",
            ApiConfig.url("/api/artifacts/${encodePathSegment(artifactId)}/comments"),
            body = payload.toString(),
            label = "Comment",
        )
        runCatching { JSONObject(response).optJSONObject("comment") }.getOrNull()?.let(::parseArtifactComment)
            ?: throw ApiError.forMalformedResponse("Comment")
    }

    /** `DELETE /api/artifacts/:id/comments/:commentId?owner=`: the author, or the artifact's owner. */
    suspend fun deleteArtifactComment(artifactId: String, ownerId: String?, commentId: String) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow("DELETE", artifactUrl(artifactId, "comments/${encodePathSegment(commentId)}", ownerId), label = "Comment")
        }
    }

    private fun artifactUrl(artifactId: String, tail: String, ownerId: String?): String {
        val owner = ownerId?.let { "?owner=${encodePathSegment(it)}" }.orEmpty()
        return ApiConfig.url("/api/artifacts/${encodePathSegment(artifactId)}/$tail$owner")
    }

    /** The signed-in account id (`GET /api/account/session`), or null when signed out. */
    suspend fun accountId(): String? = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow("GET", ApiConfig.url("/api/account/session"), label = "Group")
        runCatching { JSONObject(body).optJSONObject("user")?.optString("id") }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
    }
}

private fun parseArtifactComment(json: JSONObject): ArtifactComment? {
    val id = json.optString("id").trim()
    if (id.isEmpty()) return null
    return ArtifactComment(
        id = id,
        authorId = json.optString("authorId"),
        body = json.optString("body"),
        createdAt = json.optString("createdAt"),
        mine = json.optBoolean("mine", false),
    )
}

private fun parseGroupMessage(json: JSONObject): GroupMessage? {
    val id = json.optString("id").trim()
    if (id.isEmpty()) return null
    return GroupMessage(
        id = id,
        senderId = json.optString("senderId").takeIf { it.isNotBlank() && it != "null" },
        role = json.optString("role", "user"),
        content = json.optString("content"),
        createdAt = json.optString("createdAt"),
    )
}
