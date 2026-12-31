package ai.duagenai.design.feature.search.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.data.ArtifactsUiState
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.data.TaskOpenRequest
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.core.ui.SharedAgents
import ai.duagenai.design.core.ui.SharedArtifacts
import ai.duagenai.design.core.ui.SharedConversations
import ai.duagenai.design.core.ui.SharedMemory
import ai.duagenai.design.core.ui.listLoad
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.core.ui.taskStateLabel
import ai.duagenai.design.feature.search.ui.SearchCommand
import ai.duagenai.design.feature.search.ui.SearchKind
import ai.duagenai.design.feature.search.ui.SearchResult
import ai.duagenai.design.feature.search.ui.SearchRoute
import ai.duagenai.design.feature.search.ui.SearchScope
import ai.duagenai.design.feature.search.ui.SearchViewModel
import ai.duagenai.design.feature.search.ui.searchScopes
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * The server's chat search behind the Search field: waits for a pause in typing, then keeps the
 * chats that match. A failure is reported in [load] and an older search never overwrites a newer one.
 */
internal class RemoteChatSearch(
    private val scope: CoroutineScope,
    private val fetch: suspend (String) -> List<ConversationItem>,
) {
    var conversations by mutableStateOf<List<ConversationItem>>(emptyList())
        private set
    var load by mutableStateOf<ListLoad>(ListLoad.Loaded)
        private set
    private var job: Job? = null
    private var query = ""

    /** Told after every change to [conversations] or [load], so a ViewModel can copy them into its state. */
    var onChange: (() -> Unit)? = null

    fun search(text: String) {
        job?.cancel()
        query = text.trim()
        if (query.isEmpty()) {
            load = ListLoad.Loaded
            onChange?.invoke()
            return
        }
        load = ListLoad.Loading
        onChange?.invoke()
        job =
            scope.launch {
                delay(SEARCH_DEBOUNCE_MS)
                try {
                    conversations = fetch(query)
                    load = ListLoad.Loaded
                    onChange?.invoke()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A dropped request that fails later throws its own error here, not a cancellation.
                    ensureActive()
                    val error = e as? ApiError
                    load = ListLoad.Failed(error?.userMessage.orEmpty(), error?.retryable ?: true)
                    onChange?.invoke()
                }
            }
    }

    /** The last search again, after a failure. */
    fun retry() = search(query)
}

private const val SEARCH_DEBOUNCE_MS = 250L

/** One state for every list Search reads: a failed one first, then one still loading. */
internal fun searchLoad(
    sources: List<ListLoad>,
    failedText: String,
): ListLoad {
    val failed = sources.filterIsInstance<ListLoad.Failed>()
    return when {
        failed.isNotEmpty() -> ListLoad.Failed(failedText, retryable = failed.any { it.retryable })
        ListLoad.Loading in sources -> ListLoad.Loading
        else -> ListLoad.Loaded
    }
}

/** Enough of a message for its row, with room for a chart block, which the row shows as its title. */
private const val MESSAGE_CLEAN_LIMIT = 1_000
private const val MESSAGE_ROW_LIMIT = 140
private const val MESSAGE_FIND_LIMIT = 80

/** What ends a stretch of plain text in a message: a line break or a formatting mark. */
private val MESSAGE_MARKS = Regex("[*`#>|\\[\\]\\n\\r]+")

/**
 * The text that finds a message starting with [text] in its chat, and that the chat's search box shows:
 * the longest stretch at its start without marks, exactly as it stands in the message.
 */
internal fun textToFind(text: String): String {
    val start = text.substringBefore("```").ifBlank { text }.take(MESSAGE_ROW_LIMIT)
    val stretch =
        start
            .split(MESSAGE_MARKS)
            .map { it.trim() }
            .maxByOrNull { it.length }
            .orEmpty()
    return stretch.ifEmpty { text }.take(MESSAGE_FIND_LIMIT)
}

/**
 * The chats, then the messages in [threads]. Their grey line is plain text, as in the chat list, and
 * is [chatMeta] when nothing is left to show. The opened chat looks for [textToFind].
 */
internal fun chatResults(
    conversations: List<ConversationItem>,
    threads: Map<String, List<SavedMessage>>,
    chatMeta: String,
): List<SearchResult> {
    val titles = conversations.associate { it.id to shownChatTitle(it) }
    val chats =
        conversations.map {
            val line = chatPreviewText(it.lastMessagePreview).ifBlank { chatMeta }
            SearchResult(it.id, SearchKind.Chat, shownChatTitle(it), line)
        }
    val messages =
        threads.entries.flatMap { (threadId, saved) ->
            val title = titles[threadId] ?: chatMeta
            saved.mapIndexedNotNull { index, message ->
                val text = message.text.trim()
                if (text.isEmpty()) return@mapIndexedNotNull null
                SearchResult(
                    id = "msg_${threadId}_$index",
                    kind = SearchKind.Chat,
                    title = title,
                    meta = chatPreviewText(text.take(MESSAGE_CLEAN_LIMIT)).take(MESSAGE_ROW_LIMIT).ifBlank { chatMeta },
                    scopes = setOf(SearchScope.Messages, SearchScope.Chats),
                    conversationId = threadId,
                    highlightText = textToFind(text),
                )
            }
        }
    return chats + messages
}

/** Registers the search entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.searchEntries(
    navigator: DuaNavigator,
    scope: CoroutineScope,
    homeViewModel: SharedConversations,
    agentsViewModel: SharedAgents,
    artifactsViewModel: SharedArtifacts,
    memoryViewModel: SharedMemory,
    conversationsRepository: ConversationsRepository,
    transcriptStore: ChatTranscriptStore?,
) {
    entry<DuaNavKey.Search> {
        val chatMeta = stringResource(R.string.search_meta_chat)
        val agentMeta = stringResource(R.string.search_meta_agent)
        val spaceMeta = stringResource(R.string.search_meta_space)
        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val artifactsState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        val memoryState by memoryViewModel.uiState.collectAsStateWithLifecycle()
        // Dua-Duet `GlobalSearchSheet` also searches the owner's tasks and memories.
        val tasks by TaskAttention.tasks.collectAsStateWithLifecycle()
        val stateLabels = DuaTaskState.entries.associateWith { taskStateLabel(it) }
        val taskMeta = stringResource(R.string.search_meta_task)
        val markReadFailed = stringResource(R.string.memory_mark_read_failed)
        val memoryMeta = stringResource(R.string.search_meta_memory)
        val threads =
            transcriptStore
                ?.threads
                ?.collectAsStateWithLifecycle()
                ?.value
                .orEmpty()
        val searchViewModel: SearchViewModel = viewModel(factory = SearchViewModel.factory())
        val searchState by searchViewModel.uiState.collectAsStateWithLifecycle()
        val remoteConversations = searchState.remoteConversations
        val conversations =
            remember(homeState.conversations, remoteConversations) {
                val seen = homeState.conversations.mapTo(HashSet()) { it.id }
                homeState.conversations + remoteConversations.filter { it.id !in seen }
            }
        val remoteAgents = agentsState.agents
        val artifacts =
            (artifactsState.loadState as? ArtifactsUiState.Loaded)
                ?.artifacts
                .orEmpty()
        val memories = memoryState.memories
        val results =
            remember(
                conversations,
                remoteAgents,
                artifacts,
                threads,
                tasks,
                memories,
                chatMeta,
                agentMeta,
                spaceMeta,
                stateLabels,
            ) {
                chatResults(conversations, threads, chatMeta) +
                    remoteAgents.map {
                        SearchResult(
                            id = it.id,
                            kind = SearchKind.Agent,
                            title = it.name,
                            meta = it.description.ifBlank { agentMeta },
                            avatar = it.avatar,
                        )
                    } +
                    artifacts.map {
                        SearchResult(
                            id = it.id,
                            kind = SearchKind.Space,
                            title = it.title,
                            meta = spaceMeta.format(it.kind.ifBlank { it.type }),
                            scopes = it.searchScopes(),
                            badge =
                                it.title
                                    .substringAfterLast('.', "")
                                    .takeIf { ext -> ext.length in 1..4 }
                                    ?.uppercase()
                                    .orEmpty(),
                        )
                    } +
                    // Newest task first, as Duet sorts them.
                    tasks.sortedByDescending { it.createdAtMs }.map { task ->
                        val label = stateLabels.getValue(task.state)
                        val note = task.error?.takeIf { it.isNotBlank() } ?: task.thoughtsSummary
                        SearchResult(
                            id = task.id,
                            kind = SearchKind.Task,
                            title = task.title,
                            meta = if (note.isBlank()) label else taskMeta.format(label, note),
                            taskState = task.state,
                        )
                    } +
                    memories.map { memory ->
                        SearchResult(
                            id = memory.id,
                            kind = SearchKind.Memory,
                            title = memory.title,
                            meta = memory.summary.ifBlank { memoryMeta.format(memory.category) },
                        )
                    }
            }
        val urlOpener = rememberUrlOpener()
        SearchRoute(
            viewModel = searchViewModel,
            results = results,
            fetch = conversationsRepository::filter,
            onBack = navigator::popBack,
            load =
                searchLoad(
                    listOf(
                        homeState.conversationsState.listLoad(),
                        agentsState.loadState.listLoad(),
                        artifactsState.loadState.listLoad(),
                        memoryState.loadState.listLoad(),
                        searchState.remoteLoad,
                    ),
                    failedText = stringResource(R.string.search_load_failed),
                ),
            onRetry = {
                if (homeState.conversationsState.listLoad() is ListLoad.Failed) homeViewModel.retry()
                if (agentsState.loadState.listLoad() is ListLoad.Failed) agentsViewModel.retry()
                if (artifactsState.loadState.listLoad() is ListLoad.Failed) artifactsViewModel.retry()
                if (memoryState.loadState.listLoad() is ListLoad.Failed) memoryViewModel.retry()
                if (searchState.remoteLoad is ListLoad.Failed) {
                    searchViewModel.retry(conversationsRepository::filter)
                }
            },
            onSignIn = { navigator.navigate(DuaNavKey.Login) },
            onCommand = { command ->
                when (command) {
                    SearchCommand.NewChat -> navigator.openNewDuaChat()
                    SearchCommand.VoiceLive -> navigator.navigate(DuaNavKey.VoiceLive)
                    SearchCommand.CreateAgent -> navigator.navigate(DuaNavKey.CreateAgent)
                }
            },
            onOpen = { result ->
                when (result.kind) {
                    SearchKind.Chat -> {
                        navigator.openChat(
                            chatId = result.conversationId ?: result.id,
                            title = result.title,
                            highlightText = result.highlightText,
                        )
                    }

                    SearchKind.Agent -> {
                        navigator.openAgentChat(result.id, result.title, homeState.conversations)
                    }

                    SearchKind.Space -> {
                        if (!urlOpener.open(artifacts.firstOrNull { it.id == result.id }?.url)) {
                            // Space opens this artifact's viewer.
                            artifactsViewModel.requestOpenArtifact(result.id)
                            navigator.navigate(DuaNavKey.Artifacts, singleTop = true)
                        }
                    }

                    SearchKind.Task -> {
                        // Dua-Duet `onOpenTask`: All tasks opens this task's detail sheet.
                        TaskOpenRequest.request(result.id)
                        navigator.navigate(DuaNavKey.Tasks, singleTop = true)
                    }

                    SearchKind.Memory -> {
                        memoryViewModel.openPage(result.id, markReadFailed)
                        navigator.navigate(DuaNavKey.Memory, singleTop = true)
                    }
                }
            },
        )
    }
}
