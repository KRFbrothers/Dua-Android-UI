package ai.duagenai.design.core.data

import ai.duagenai.design.core.model.PagingState
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.CursorPage
import ai.duagenai.design.core.network.isInvalidCursor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
    data class Failure(
        val message: String,
    ) : WriteResult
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
    protected abstract fun errorState(
        message: String,
        retryable: Boolean,
    ): S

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
    protected abstract fun withId(
        item: T,
        id: String,
    ): T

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
    protected open fun writeFailureMessage(
        e: Exception,
        deleting: Boolean,
    ): String =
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
    protected open fun isRetryable(e: Exception): Boolean = (e as? ApiError)?.retryable ?: true

    /**
     * The Error state for a failed load of page 1. The default is
     * [errorState] with [loadFailureMessage] and [isRetryable]; Memory and
     * Artifacts also mark a 403 as owner-only (see [isOwnerOnlyDenial]).
     */
    protected open fun errorStateFor(e: Exception): S = errorState(loadFailureMessage(e), isRetryable(e))

    // ---- shared state. `loadingState()` returns a bare object singleton in
    // ---- both concrete repositories, so calling it here — before the subclass
    // ---- has finished constructing — is safe. A subclass must never read its
    // ---- own fields from the state constructors.

    protected val mutableState = MutableStateFlow(loadingState())

    /** The current state. The screen collects this; it never reads the source. */
    val state: StateFlow<S> = mutableState.asStateFlow()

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
    protected val mutableLastWriteError = MutableStateFlow<String?>(null)
    val lastWriteError: StateFlow<String?> = mutableLastWriteError.asStateFlow()

    /** Clears [lastWriteError] once the screen has shown it. */
    fun clearWriteError() {
        mutableLastWriteError.value = null
    }

    /**
     * How many times [load] has run.
     *
     * The pull-to-refresh tests read this: it is the observable proof that the
     * gesture reached the repository, rather than only spinning an indicator.
     */
    @Volatile
    var loadCount: Int = 0
        private set

    // ---- cursor paging (Space Phase 1). A repository opts in by overriding
    // ---- [fetchPage]; the default keeps the one-shot `source.fetch()`.

    private val _paging = MutableStateFlow(PagingState())

    /** The list's cursor state: more rows, a load-more in flight, or its failure. */
    val paging: StateFlow<PagingState> = _paging.asStateFlow()

    /** Bumped by every page-1 load and query change, so stale pages are dropped. */
    @Volatile
    private var pageGeneration: Int = 0

    private sealed interface FirstPageOutcome<out T> {
        data class Success<T>(
            val items: List<T>,
            val queryVersion: Long,
        ) : FirstPageOutcome<T>

        data class Failure(
            val error: Exception,
            val queryVersion: Long,
        ) : FirstPageOutcome<Nothing>

        data object Cancelled : FirstPageOutcome<Nothing>
    }

    private class InFlightFirstPage<T>(
        val queryVersion: Long,
        val deferred: CompletableDeferred<FirstPageOutcome<T>> = CompletableDeferred(),
    )

    private val firstPageLock = Any()
    private var activeFirstPage: InFlightFirstPage<T>? = null
    private var queryVersion: Long = 0L
    private var lastCompletedVersion: Long = -1L
    private var lastCompletedOutcome: FirstPageOutcome<T>? = null
    private var activeRefreshCallers: Int = 0

    /**
     * Marks any in-flight page-1 fetch as stale after a subclass changes its
     * server-side list query. The active request will not overwrite state with
     * stale rows, and at most one trailing fetch runs for the latest query.
     */
    protected fun invalidateFirstPageQuery() {
        synchronized(firstPageLock) {
            queryVersion++
            pageGeneration++
            lastCompletedVersion = -1L
            lastCompletedOutcome = null
        }
    }

    /** One page from [cursor] (null = page 1), or null when this repository does not page. */
    protected open suspend fun fetchPage(cursor: String?): CursorPage<T>? = null

    /** Called after a page landed; [first] is true for page 1. Memory reads `unread_count` here. */
    protected open fun onPageLoaded(
        page: CursorPage<T>,
        first: Boolean,
    ) {}

    /** Page 1 for [load] and [refresh]: [fetchPage] when the repository pages, else [RemoteDataSource.fetch]. */
    private suspend fun fetchFirstPage(): List<T> {
        val generation = synchronized(firstPageLock) { ++pageGeneration }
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
     * Single-flight page-1 fetch coordinator shared by [load] and [refresh].
     *
     * Concurrent callers with the same [queryVersion] join the active request
     * instead of firing duplicate HTTP calls. If [invalidateFirstPageQuery]
     * advances [queryVersion] while a fetch is in flight, its stale result is
     * discarded and callers coalesce into one trailing fetch for the latest
     * query.
     */
    private suspend fun awaitFirstPage(): FirstPageOutcome<T> {
        var retriedAfterStale = false
        var preassignedLeader: InFlightFirstPage<T>? = null
        while (true) {
            var leader: InFlightFirstPage<T>? = preassignedLeader
            preassignedLeader = null
            var existing: InFlightFirstPage<T>? = null
            var cachedOutcome: FirstPageOutcome<T>? = null
            if (leader == null) {
                synchronized(firstPageLock) {
                    val targetVersion = queryVersion
                    val inFlight = activeFirstPage
                    if (inFlight != null) {
                        existing = inFlight
                    } else if (
                        retriedAfterStale &&
                        lastCompletedVersion == targetVersion &&
                        lastCompletedOutcome != null
                    ) {
                        cachedOutcome = lastCompletedOutcome
                    } else {
                        leader =
                            InFlightFirstPage<T>(targetVersion).also {
                                activeFirstPage = it
                            }
                    }
                }
            }

            if (cachedOutcome != null) {
                return cachedOutcome!!
            }

            if (existing != null) {
                val outcome = existing!!.deferred.await()
                if (outcome is FirstPageOutcome.Cancelled) {
                    // Leader was cancelled while this caller is still active;
                    // loop to join a replacement fetch or become the new leader.
                    continue
                }
                val latestVersion = synchronized(firstPageLock) { queryVersion }
                val outcomeVersion =
                    when (outcome) {
                        is FirstPageOutcome.Success -> outcome.queryVersion
                        is FirstPageOutcome.Failure -> outcome.queryVersion
                        FirstPageOutcome.Cancelled -> -1L
                    }
                if (outcomeVersion == latestVersion) {
                    return outcome
                }
                retriedAfterStale = true
                continue
            }

            val current = leader!!
            val outcome: FirstPageOutcome<T> =
                try {
                    synchronized(firstPageLock) { loadCount++ }
                    val items = fetchFirstPage()
                    FirstPageOutcome.Success(items, current.queryVersion)
                } catch (e: CancellationException) {
                    synchronized(firstPageLock) {
                        if (activeFirstPage === current) activeFirstPage = null
                    }
                    current.deferred.complete(FirstPageOutcome.Cancelled)
                    throw e
                } catch (e: Exception) {
                    FirstPageOutcome.Failure(e, current.queryVersion)
                } catch (t: Throwable) {
                    synchronized(firstPageLock) {
                        if (activeFirstPage === current) activeFirstPage = null
                    }
                    current.deferred.completeExceptionally(t)
                    throw t
                }

            var nextLeader: InFlightFirstPage<T>? = null
            val isFresh =
                synchronized(firstPageLock) {
                    if (queryVersion == current.queryVersion) {
                        if (activeFirstPage === current) activeFirstPage = null
                        lastCompletedVersion = current.queryVersion
                        lastCompletedOutcome = outcome
                        true
                    } else {
                        // Atomically hand off to a single trailing fetch before waking waiters.
                        if (activeFirstPage === current) {
                            nextLeader =
                                InFlightFirstPage<T>(queryVersion).also {
                                    activeFirstPage = it
                                }
                        }
                        false
                    }
                }
            current.deferred.complete(outcome)

            if (isFresh) {
                return outcome
            }
            preassignedLeader = nextLeader
            retriedAfterStale = true
            // Query changed while this fetch was in flight; drop the stale
            // result and run/join a single trailing fetch for latestVersion.
        }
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
        if (itemsOf(mutableState.value) == null) return WriteResult.Success
        val generation = pageGeneration
        _paging.value = current.copy(loadingMore = true, loadMoreError = null)
        return try {
            val page = fetchPage(cursor) ?: CursorPage(emptyList())
            if (generation != pageGeneration) return WriteResult.Success
            val items = itemsOf(mutableState.value).orEmpty()
            val seen = items.mapTo(HashSet()) { it.id }
            mutableState.value = loadedState(items + page.items.filter { seen.add(it.id) })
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
            mutableState.value = loadedState(fetchFirstPage())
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
        if (showLoading) mutableState.value = loadingState()
        when (val outcome = awaitFirstPage()) {
            is FirstPageOutcome.Success -> {
                mutableState.value = loadedState(outcome.items)
            }

            is FirstPageOutcome.Failure -> {
                // NEVER `e.message`: see [loadFailureMessage]. A raw JSONException or
                // UnknownHostException message is not a sentence for a user, and the
                // hostname one leaks the backend's address onto the screen.
                mutableState.value = errorStateFor(outcome.error)
            }

            FirstPageOutcome.Cancelled -> {
                Unit
            }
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
        synchronized(firstPageLock) {
            activeRefreshCallers++
            _isRefreshing.value = true
        }
        try {
            when (val outcome = awaitFirstPage()) {
                is FirstPageOutcome.Success -> {
                    mutableState.value = loadedState(outcome.items)
                    mutableLastWriteError.value = null
                }

                is FirstPageOutcome.Failure -> {
                    val message = loadFailureMessage(outcome.error)
                    // Keep whatever is on screen. Only surface a full Error when
                    // there is no list to keep.
                    if (itemsOf(mutableState.value) == null) {
                        mutableState.value = errorStateFor(outcome.error)
                    } else {
                        mutableLastWriteError.value = message
                    }
                }

                FirstPageOutcome.Cancelled -> {
                    Unit
                }
            }
        } finally {
            synchronized(firstPageLock) {
                activeRefreshCallers = (activeRefreshCallers - 1).coerceAtLeast(0)
                if (activeRefreshCallers == 0) _isRefreshing.value = false
            }
        }
    }

    /**
     * A fresh id for a restored row.
     *
     * Deliberately NOT the deleted id: see [withId]. The suffix keeps the
     * original id readable in a log while making the value unique.
     */
    protected open fun freshIdFor(originalId: String): String = "${originalId}_restored_${System.currentTimeMillis()}"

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
        val current = mutableState.value
        val items = itemsOf(current) ?: return WriteResult.Failure(errorFallback)
        return try {
            // The source returns what it actually stored. A real backend assigns
            // its own id / timestamp, so the list must show THAT row — keeping
            // the client's guess meant a later DELETE used an id the server had
            // never issued.
            val stored = source.add(item)
            mutableState.value = loadedState(listOf(stored) + items)
            mutableLastWriteError.value = null
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = writeFailureMessage(e, deleting = false)
            mutableLastWriteError.value = message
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
        val current = mutableState.value
        val items = itemsOf(current) ?: return WriteResult.Failure(errorFallback)
        return try {
            source.delete(id)
            mutableState.value = loadedState(items.filterNot { it.id == id })
            mutableLastWriteError.value = null
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = writeFailureMessage(e, deleting = true)
            mutableLastWriteError.value = message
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

/* ============================================================================
 *  Agents, Instructions, & Triggers
 * ==========================================================================*/

// ---------------------------------------------------------------- agent catalog

// ---------------------------------------------------------------- agent teams

/* ============================================================================
 *  Skills
 * ==========================================================================*/

// ---------------------------------------------------------------- catalog

// ---------------------------------------------------------------- SKILL.md

// ---------------------------------------------------------------------------
// Account sign-in, sign-out & notifications
// ---------------------------------------------------------------------------

// ---------------------------------------------------------------------------
// Write feedback — delete + undo + failure flow
// ---------------------------------------------------------------------------
