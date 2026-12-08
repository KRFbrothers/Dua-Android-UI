package ai.duagenai.design.screens

import androidx.compose.ui.res.stringResource
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.ui.UrlLauncher
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.data.ArtifactsRepository
import ai.duagenai.design.data.ArtifactsUiState
import ai.duagenai.design.data.MemoryItem
import ai.duagenai.design.data.MemoryRepository
import ai.duagenai.design.data.MemoryUiState
import ai.duagenai.design.data.RelatedItems
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

/* ============================================================================
 *  The Space tab shell (Artifacts | Memory), from the v43 Space-tab kit.
 *
 *  ADAPTED TO THIS APP
 *  -------------------
 *  The kit's shell drew its own Artifacts | Memory segmented control and wrapped
 *  the kit's own Artifacts / Memory screens. This app's screens already draw that
 *  control in their Stitch header (ArtifactsScreen's Memory cell, MemoryRoute's
 *  Artifact cell) and already render their own loading / error / 401 "Sign in" /
 *  empty states. So here:
 *
 *    - the header cells switch the shell's tab instead of navigating, so there is
 *      no second segmented control and no second copy of either list;
 *    - the list screens keep their own states (a shell-level Retry gate would hide
 *      the 401 "Sign in" action);
 *    - what the kit adds on top is the Memory graph: a List | Graph toggle that
 *      shows the ForceAtlas2 engine (assets/graph-engine/) in a WebView, with a
 *      tap opening the memory and its related artifacts ([RelatedItems]).
 *
 *  The SAME repositories the ARTIFACTS and MEMORY routes use are passed in; the
 *  shell never builds its own.
 * ==========================================================================*/

/**
 * The Space tab shell.
 *
 * @param artifactsRepository the SAME repository the nav host hands to the Artifacts route.
 * @param memoryRepository the SAME repository the nav host hands to the Memory route.
 * @param initialTab which half is shown first. Defaults to Artifacts.
 * @param onOpenInNewTab forwarded to both screens and the graph's detail dialog.
 * @param onSignIn opens sign-in (Settings) from a screen's 401 state.
 * @param bottomBar the app's dock, drawn by each screen.
 * @param onNew the header `+`: starts a new Dua thread.
 */
@Composable
fun SpaceTabShell(
    artifactsRepository: ArtifactsRepository,
    memoryRepository: MemoryRepository,
    modifier: Modifier = Modifier,
    initialTab: SpaceTab = SpaceTab.Artifacts,
    onOpenInNewTab: ((String) -> Unit)? = null,
    onSignIn: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    onNew: () -> Unit = {},
) {
    var selected by rememberSaveable { mutableStateOf(initialTab) }
    var graphSelected by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(modifier = modifier.fillMaxSize().testTag("space_shell")) {
        when (selected) {
            SpaceTab.Artifacts -> ArtifactsScreen(
                repository = artifactsRepository,
                onOpenInNewTab = onOpenInNewTab,
                onSignIn = onSignIn,
                bottomBar = bottomBar,
                onNew = onNew,
                onOpenMemory = { selected = SpaceTab.Memory },
            )
            SpaceTab.Memory -> Column(Modifier.fillMaxSize()) {
                MemoryViewToggle(
                    graphSelected = graphSelected,
                    onSelect = { graphSelected = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = LocalDuaGenAISpacing.current.gutter,
                            vertical = LocalDuaGenAISpacing.current.xs,
                        ),
                )
                Box(Modifier.weight(1f)) {
                    if (graphSelected) {
                        SpaceMemoryGraph(
                            artifactsRepository = artifactsRepository,
                            memoryRepository = memoryRepository,
                            onRetry = { scope.launch { memoryRepository.load() } },
                            onOpenInNewTab = onOpenInNewTab,
                            onOpenArtifact = { selected = SpaceTab.Artifacts },
                            bottomBar = bottomBar,
                        )
                    } else {
                        MemoryScreen(
                            repository = memoryRepository,
                            onOpenInNewTab = onOpenInNewTab,
                            onSignIn = onSignIn,
                            bottomBar = bottomBar,
                            onSelectArtifact = { selected = SpaceTab.Artifacts },
                            onNew = onNew,
                        )
                    }
                }
            }
        }
    }
}

/** The Memory graph half: the engine view plus the tapped memory's detail + related artifacts. */
@Composable
private fun SpaceMemoryGraph(
    artifactsRepository: ArtifactsRepository,
    memoryRepository: MemoryRepository,
    onRetry: () -> Unit,
    onOpenInNewTab: ((String) -> Unit)?,
    onOpenArtifact: (String) -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    val artifactsState = artifactsRepository.state.collectAsStateWithLifecycle().value
    val memoryState = memoryRepository.state.collectAsStateWithLifecycle().value
    val allArtifacts = (artifactsState as? ArtifactsUiState.Loaded)?.artifacts.orEmpty()
    val memories = (memoryState as? MemoryUiState.Loaded)?.memories.orEmpty()
    val graph = remember(memories) { MemoryGraphData.from(memories) }
    val viewState: MemoryGraphViewState = when (memoryState) {
        is MemoryUiState.Error -> MemoryGraphViewState.Error(memoryState.message)
        is MemoryUiState.Loaded -> if (graph.isEmpty) MemoryGraphViewState.Empty else MemoryGraphViewState.Ready
        else -> MemoryGraphViewState.Loading
    }
    var openId by remember { mutableStateOf<String?>(null) }
    val urlOpener = rememberUrlOpener(onOpenInNewTab?.let { launcher -> UrlLauncher(launcher) })

    Scaffold(bottomBar = bottomBar, containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background) { padding ->
        MemoryGraphView(
            graph = graph,
            state = viewState,
            onRetry = onRetry,
            onNodeTap = { id -> openId = id },
            modifier = Modifier.padding(padding).testTag("space_memory_graph"),
        )
    }

    val open: MemoryItem? = openId?.let { id -> memories.firstOrNull { it.id == id } }
    if (open != null) {
        val related = RelatedItems.artifactsFor(open, allArtifacts)
        AlertDialog(
            onDismissRequest = { openId = null },
            title = { Text(open.title) },
            text = {
                Column {
                    if (open.summary.isNotBlank()) Text(open.summary)
                    RelatedSection(
                        title = stringResource(R.string.space_related_artifacts),
                        rows = artifactRows(related),
                        emptyText = stringResource(R.string.space_related_artifacts_empty),
                        onOpen = { id ->
                            openId = null
                            onOpenArtifact(id)
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { openId = null }) { Text(stringResource(R.string.close)) }
            },
            dismissButton = open.url?.takeIf { it.isNotBlank() }?.let { url ->
                { TextButton(onClick = { urlOpener.open(url) }) { Text(stringResource(R.string.space_memory_open_source)) } }
            },
            shape = DuaGenAITheme.shapes.card,
        )
    }
}
