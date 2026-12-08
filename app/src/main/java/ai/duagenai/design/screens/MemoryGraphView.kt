package ai.duagenai.design.screens

import androidx.compose.ui.res.stringResource
import ai.duagenai.design.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing

/* ============================================================================
 *  Memory \u2014 the graph view
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  The Memory screen has always been a list. The layout engine that can draw the
 *  same memories as a force-directed graph already exists in this project
 *  (`graph-engine/`), and this file is the bridge: it turns the loaded
 *  [MemoryItem]s into the engine's node/edge shape and hands them to the engine.
 *
 *  IT DOES NOT RE-IMPLEMENT THE ENGINE
 *  -----------------------------------
 *  There is no physics here, no FA2, no worker. The engine is a JS module
 *  (`graph-main.js` + `force-worker.js` + `fa2-thread.js`) that the WebView host
 *  loads; this file only:
 *    1. converts memories -> nodes and their shared categories -> edges
 *       ([MemoryGraphData], a pure function, unit-testable with no Android)
 *    2. renders the list\u2194graph toggle
 *    3. renders the graph's own loading / empty / error states
 *    4. reports a tapped node back to the caller, which opens the SAME detail
 *       dialog the list already opens
 *
 *  THE CONVERSION IS THE TESTABLE PART
 *  -----------------------------------
 *  [MemoryGraphData.from] is deliberately a plain function over plain data: no
 *  Compose, no Android, no engine. That is what lets the graph's data contract
 *  be verified in a pure-JVM test, the same way the repositories are. The
 *  Compose layer above it is thin on purpose.
 *
 *  EDGES COME FROM SHARED CATEGORIES
 *  ---------------------------------
 *  A memory has no explicit links, so the graph derives them: two memories that
 *  share a category are connected. That is a real, explainable relationship
 *  ("these two are both Preferences"), not a decorative one, and it is what
 *  makes the graph a view OF the memories rather than a picture beside them.
 * ==========================================================================*/

/* [MemoryGraphNode] / [MemoryGraphEdge] / [MemoryGraphData] live in
 * `SpaceModels.kt`, with no Compose import, so the memory-to-graph conversion
 * can be verified on a plain JVM. Same package, so no import is needed. */

/**
 * The list<->graph toggle.
 *
 * A two-cell segmented control, the same shape the Space shell uses, so the two
 * surfaces read alike. [Role.RadioButton] rather than `Role.Tab`, for the same
 * reason: the bottom nav is the only thing that publishes `Role.Tab`.
 */
@Composable
fun MemoryViewToggle(
    graphSelected: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DuaGenAITheme.colors
    Row(
        modifier = modifier
            .clip(DuaGenAITheme.shapes.pill)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            false to stringResource(R.string.space_memory_view_list),
            true to stringResource(R.string.space_memory_view_graph),
        ).forEach { (isGraph, label) ->
            val toggleCd = stringResource(R.string.space_memory_view_cd, label)
            val selected = isGraph == graphSelected
            Surface(
                modifier = Modifier
                    .height(48.dp)
                    .clip(DuaGenAITheme.shapes.pill)
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(isGraph) },
                    )
                    .semantics { contentDescription = toggleCd },
                shape = DuaGenAITheme.shapes.pill,
                color = if (selected) colors.brandSoft else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (selected) colors.onBrandSoft else MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(text = label, style = DuaGenAITextStyles.button)
                }
            }
        }
    }
}

/**
 * The graph view's body.
 *
 * It renders exactly one of the graph's own states:
 *   \u2022 Loading -> a centred spinner (the engine is booting / the layout is running)
 *   \u2022 Empty   -> the honest empty state (no memories, so no graph)
 *   \u2022 Error   -> the message plus Retry
 *   \u2022 Ready   -> the host surface the engine draws into
 *
 * [graph] is the already-converted data; the caller owns the conversion so this
 * composable stays a pure renderer. [onNodeTap] receives the tapped memory's id,
 * which the caller maps back to a [MemoryItem] and opens in the SAME detail
 * dialog the list uses.
 *
 * The engine host is a [Box] the WebView/Canvas attaches to. In this design kit
 * there is no live engine binding (that is the WebView host's job), so the
 * Ready branch draws the node/edge summary the engine would receive \u2014 which is
 * also what makes the state observable in a test without a browser.
 */
@Composable
fun MemoryGraphView(
    graph: MemoryGraphData,
    state: MemoryGraphViewState,
    onRetry: () -> Unit,
    onNodeTap: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    // The engine's own failure, separate from the data's. A data Error is the
    // caller's; this one is the WebView's (a missing asset, a script throw).
    // Retry clears it and re-mounts the engine.
    var engineError by remember(graph) { mutableStateOf<String?>(null) }
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            // The engine failed: show the SAME error surface the data error uses,
            // with Retry, rather than a blank canvas.
            engineError != null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = spacing.gutter),
            ) {
                Text(
                    text = engineError!!,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(spacing.lg))
                Button(
                    onClick = {
                        engineError = null
                        onRetry()
                    },
                    shape = DuaGenAITheme.shapes.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text(stringResource(R.string.action_retry), style = DuaGenAITextStyles.button)
                }
            }

            else -> when (state) {
            MemoryGraphViewState.Loading -> CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
            )

            is MemoryGraphViewState.Error -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = spacing.gutter),
            ) {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(spacing.lg))
                Button(
                    onClick = onRetry,
                    shape = DuaGenAITheme.shapes.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text(stringResource(R.string.action_retry), style = DuaGenAITextStyles.button)
                }
            }

            MemoryGraphViewState.Empty -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = spacing.gutter),
            ) {
                Text(
                    text = stringResource(R.string.space_memory_graph_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(spacing.sm))
                Text(
                    text = stringResource(R.string.space_memory_graph_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            MemoryGraphViewState.Ready -> MemoryGraphWebView(
                graph = graph,
                onNodeTap = onNodeTap,
                onEngineError = { engineError = it },
                onEngineReady = { engineError = null },
                modifier = Modifier.fillMaxSize(),
            )
        }
        }
    }
}

/* [MemoryGraphViewState] lives in `SpaceModels.kt` — pure, no Compose, so the
 * state machine is verifiable on a plain JVM. */