package ai.duagenai.design.feature.search.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.core.data.ArtifactsUiState
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.data.TaskOpenRequest
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.memory.ui.MemoryViewModel
import ai.duagenai.design.feature.tasks.ui.taskStateLabel
import ai.duagenai.design.feature.search.ui.SearchCommand
import ai.duagenai.design.feature.search.ui.SearchKind
import ai.duagenai.design.feature.search.ui.SearchResult
import ai.duagenai.design.feature.search.ui.SearchScope
import ai.duagenai.design.feature.search.ui.SearchScreen
import ai.duagenai.design.feature.search.ui.searchScopes
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Registers the search entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.searchEntries(
    navigator: DuaNavigator,
    scope: CoroutineScope,
    homeViewModel: HomeViewModel,
    agentsViewModel: AgentsViewModel,
    artifactsViewModel: ArtifactsViewModel,
    memoryViewModel: MemoryViewModel,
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
        val memoryMeta = stringResource(R.string.search_meta_memory)
        val threads = transcriptStore?.threads?.collectAsStateWithLifecycle()?.value.orEmpty()
        var remoteConversations by remember { mutableStateOf<List<ai.duagenai.design.core.model.ConversationItem>>(emptyList()) }
        var searchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
        val conversations = remember(homeState.conversations, remoteConversations) {
            val seen = homeState.conversations.mapTo(HashSet()) { it.id }
            homeState.conversations + remoteConversations.filter { it.id !in seen }
        }
        val remoteAgents = agentsState.agents
        val artifacts = (artifactsState.loadState as? ArtifactsUiState.Loaded)
            ?.artifacts.orEmpty()
        val memories = memoryState.memories
        val results = remember(conversations, remoteAgents, artifacts, threads, tasks, memories, chatMeta, agentMeta, spaceMeta, stateLabels) {
            val conversationTitles = conversations.associate { it.id to it.title }
            val messageHits = threads.entries.flatMap { (threadId, msgs) ->
                val title = conversationTitles[threadId] ?: chatMeta
                msgs.mapIndexedNotNull { idx, msg ->
                    val text = msg.text.trim()
                    if (text.isEmpty()) return@mapIndexedNotNull null
                    SearchResult(
                        id = "msg_${threadId}_$idx",
                        kind = SearchKind.Chat,
                        title = title,
                        meta = text.take(140),
                        scopes = setOf(SearchScope.Messages, SearchScope.Chats),
                        conversationId = threadId,
                        highlightText = text.take(80),
                    )
                }
            }
            conversations.map { SearchResult(it.id, SearchKind.Chat, it.title, it.lastMessagePreview.ifBlank { chatMeta }) } +
                messageHits +
                remoteAgents.map { SearchResult(it.id, SearchKind.Agent, it.name, it.description.ifBlank { agentMeta }) } +
                artifacts.map {
                    SearchResult(
                        id = it.id,
                        kind = SearchKind.Space,
                        title = it.title,
                        meta = spaceMeta.format(it.kind.ifBlank { it.type }),
                        scopes = it.searchScopes(),
                        badge = it.title.substringAfterLast('.', "").takeIf { ext -> ext.length in 1..4 }
                            ?.uppercase().orEmpty(),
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
        SearchScreen(
            results = results,
            onBack = navigator::popBack,
            onQueryChange = { q ->
                searchJob?.cancel()
                val trimmed = q.trim()
                if (trimmed.isNotEmpty() && TokenStore.token != null) {
                    searchJob = scope.launch {
                        kotlinx.coroutines.delay(250L)
                        remoteConversations = runCatching { conversationsRepository.filter(trimmed) }.getOrDefault(emptyList())
                    }
                }
            },
            onCommand = { command ->
                when (command) {
                    SearchCommand.NewChat -> navigator.openNewDuaChat()
                    SearchCommand.VoiceLive -> navigator.navigate(DuaNavKey.VoiceLive)
                    SearchCommand.CreateAgent -> navigator.navigate(DuaNavKey.CreateAgent)
                }
            },
            onOpen = { result ->
                when (result.kind) {
                    SearchKind.Chat -> navigator.openChat(
                        chatId = result.conversationId ?: result.id,
                        title = result.title,
                        highlightText = result.highlightText,
                    )
                    SearchKind.Agent -> navigator.openChat(result.id, result.title)
                    SearchKind.Space -> if (!urlOpener.open(artifacts.firstOrNull { it.id == result.id }?.url)) {
                        navigator.navigate(DuaNavKey.Artifacts, singleTop = true)
                    }
                    SearchKind.Task -> {
                        // Dua-Duet `onOpenTask`: the Tasks tab opens this task's detail sheet.
                        TaskOpenRequest.request(result.id)
                        navigator.navigate(DuaNavKey.Tasks, singleTop = true)
                    }
                    SearchKind.Memory -> navigator.navigate(DuaNavKey.Memory, singleTop = true)
                }
            },
        )
    }
}
