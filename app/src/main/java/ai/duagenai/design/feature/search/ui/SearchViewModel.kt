package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.feature.search.navigation.RemoteChatSearch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the Search route owns, produced only by [SearchViewModel]. */
data class SearchUiState(
    /** The text the field last reported, as typed. */
    val query: String = "",
    /** The chats the server's search found for [query]. */
    val remoteConversations: List<ConversationItem> = emptyList(),
    /** The server search's own load: Loading while it waits or runs, Failed when it failed. */
    val remoteLoad: ListLoad = ListLoad.Loaded
)

/**
 * Owns the Search screen's server chat search: the query, the 250 ms pause before the request, the
 * chats it found and its load, with retry. The field's text and the picked scope pill stay in
 * [SearchScreen], which keeps them across a rotation or process death with `rememberSaveable`.
 * The route passes the server call in, so this class never builds a repository itself.
 */
class SearchViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var fetch: suspend (String) -> List<ConversationItem> = { emptyList() }
    private val chatSearch = RemoteChatSearch(viewModelScope) { fetch(it) }

    init {
        viewModelScope.launch {
            snapshotFlow { chatSearch.conversations to chatSearch.load }.collect { (conversations, load) ->
                _uiState.update { it.copy(remoteConversations = conversations, remoteLoad = load) }
            }
        }
    }

    /**
     * The field changed to [text]. [serverSearch] is false when signed out, where there is no server to
     * search, so the server search is cleared instead. [fetch] is the latest server call.
     */
    fun onQueryChange(text: String, serverSearch: Boolean, fetch: suspend (String) -> List<ConversationItem>) {
        this.fetch = fetch
        _uiState.update { it.copy(query = text) }
        chatSearch.search(if (serverSearch) text else "")
    }

    /** The last server search again, after a failure. */
    fun retry(fetch: suspend (String) -> List<ConversationItem>) {
        this.fetch = fetch
        chatSearch.retry()
    }

    companion object {
        /** Built inside the feature, so `core/di/AppContainer.kt` gains no import of `feature/search`. */
        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { SearchViewModel() }
        }
    }
}

/**
 * Collects [SearchViewModel] and feeds [SearchScreen]. The caller builds [results] and [load] from the
 * ViewModel's [SearchUiState] and the other lists Search reads, and handles retry and opening a result.
 * [fetch] is the server's chat search (`conversationsRepository::filter`).
 */
@Composable
fun SearchRoute(
    viewModel: SearchViewModel,
    results: List<SearchResult>,
    fetch: suspend (String) -> List<ConversationItem>,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onCommand: (SearchCommand) -> Unit = {},
    onOpen: (SearchResult) -> Unit = {},
    load: ListLoad = ListLoad.Loaded,
    onRetry: () -> Unit = {},
    onSignIn: () -> Unit = {}
) {
    // Collected so the route follows the ViewModel; results and load already carry its output.
    viewModel.uiState.collectAsStateWithLifecycle()
    val currentFetch by rememberUpdatedState(fetch)
    SearchScreen(
        results = results,
        modifier = modifier,
        onBack = onBack,
        onCommand = onCommand,
        onOpen = onOpen,
        onQueryChange = { text -> viewModel.onQueryChange(text, TokenStore.token != null) { currentFetch(it) } },
        load = load,
        onRetry = onRetry,
        onSignIn = onSignIn
    )
}
