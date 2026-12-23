@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryReorganizeResult
import ai.duagenai.design.feature.memory.ui.MemoryUiState as MemoryTabState
import ai.duagenai.design.R
import java.util.Locale
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant

/**
 * One memory, as a card.
 *
 * The layout is the kit's own row anatomy: a leading tinted tile (the category
 * indicator), a two-line text column, and the timestamp trailing. It reuses
 * `DuaGenAITheme.shapes.card`, `colors.brandSoft` / `onBrandSoft` and the shared
 * text styles, so it reads like the agent rows rather than like a new component.
 *
 * The card carries a LONG-PRESS (this fix) that opens the context menu, so it
 * uses `combinedClickable` rather than a plain `clickable` — the same choice the
 * Artifacts card makes. The row has no tap action of its own, so only the
 * long-press is wired.
 */
@OptIn(ExperimentalFoundationApi::class)
/**
 * The Memory overview: page and topic counts, the Reorganize button, and the Profile and Next
 * actions pages the reorganize pass writes from global memories. Tapping a page opens it in the
 * page editor like any other memory.
 */
@Composable
internal fun MemoryOverview(
    uiState: MemoryTabState,
    onReorganize: ((MemoryReorganizeResult) -> String) -> Unit,
    onOpenPage: (MemoryItem) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val done = stringResource(R.string.memory_reorganize_done)
    val doneNoAi = stringResource(R.string.memory_reorganize_done_no_ai)
    val reorganizeCd = stringResource(R.string.memory_reorganize_cd)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_overview"),
        shape = TeamilyShapes.card,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, teamilyPalette().borderGradient),
    ) {
        Column(Modifier.padding(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.memory_overview_title),
                        style = DuaGenAITextStyles.rowTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.memory_overview_counts, uiState.pageCount, uiState.topics.size),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = {
                        onReorganize { result ->
                            val fixed = result.topicsRenamed + result.topicsAssigned
                            String.format(java.util.Locale.getDefault(), if (result.aiSkipped) doneNoAi else done, result.merged, fixed)
                        }
                    },
                    enabled = !uiState.reorganizing,
                    modifier = Modifier
                        .minTouchTarget()
                        .testTag("memory_reorganize")
                        .semantics { contentDescription = reorganizeCd },
                ) {
                    if (uiState.reorganizing) {
                        CircularProgressIndicator(modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.memory_reorganize))
                    }
                }
            }
            val profile = uiState.profilePage
            val nextActions = uiState.nextActionsPage
            if (profile == null && nextActions == null) {
                Text(
                    text = stringResource(R.string.memory_overview_hint),
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            profile?.let { MemoryOverviewPage(stringResource(R.string.memory_profile_title), it, onOpenPage) }
            nextActions?.let { MemoryOverviewPage(stringResource(R.string.memory_next_actions_title), it, onOpenPage) }
            MemoryGraphView(uiState.memories, onOpenPage)
        }
    }
}

/**
 * The memory graph: pages as dots on a circle, a line between two pages that share a topic or a tag.
 * A tap on a dot opens that page; the list below stays the accessible way to every page. Shown only
 * with two or more pages. Colours come from the theme.
 */
@Composable
internal fun MemoryGraphView(memories: List<MemoryItem>, onOpenPage: (MemoryItem) -> Unit) {
    val graph = remember(memories) { memoryGraph(memories) }
    if (graph.nodes.size < 2) return
    val spacing = LocalDuaGenAISpacing.current
    val positions = remember(graph) { memoryGraphPositions(graph.nodes.size) }
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val dotColor = MaterialTheme.colorScheme.primary
    val cd = stringResource(R.string.memory_graph_cd, graph.nodes.size, graph.edges.size)
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = stringResource(R.string.memory_graph_title),
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .testTag("memory_graph")
                .semantics { contentDescription = cd }
                .pointerInput(graph) {
                    detectTapGestures { tap ->
                        // The nearest dot within a 24dp reach (48dp wide) opens its page.
                        val reach = 24.dp.toPx()
                        val hit = positions.indices.minByOrNull { i ->
                            val dx = positions[i].first * size.width - tap.x
                            val dy = positions[i].second * size.height - tap.y
                            dx * dx + dy * dy
                        }?.takeIf { i ->
                            val dx = positions[i].first * size.width - tap.x
                            val dy = positions[i].second * size.height - tap.y
                            dx * dx + dy * dy <= reach * reach
                        }
                        if (hit != null) onOpenPage(graph.nodes[hit])
                    }
                },
        ) {
            fun at(i: Int) = Offset(positions[i].first * size.width, positions[i].second * size.height)
            graph.edges.forEach { (a, b) -> drawLine(lineColor, at(a), at(b), strokeWidth = 1.dp.toPx()) }
            graph.nodes.indices.forEach { i -> drawCircle(dotColor, radius = 4.dp.toPx(), center = at(i)) }
        }
        Text(
            text = stringResource(R.string.memory_graph_hint),
            style = DuaGenAITextStyles.snippet,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One generated page in the overview: its heading and summary; a tap opens the page. */
@Composable
private fun MemoryOverviewPage(heading: String, page: MemoryItem, onOpenPage: (MemoryItem) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val openCd = stringResource(R.string.memory_overview_open_cd, heading)
    Surface(
        onClick = { onOpenPage(page) },
        modifier = Modifier
            .fillMaxWidth()
            .minTouchTarget()
            .testTag("memory_overview_page_${page.id}")
            .semantics { contentDescription = openCd },
        shape = DuaGenAITheme.shapes.pill,
        color = DuaGenAITheme.colors.brandSoft,
    ) {
        Column(Modifier.padding(horizontal = spacing.md, vertical = spacing.sm)) {
            Text(
                text = heading,
                style = DuaGenAITextStyles.rowTitle,
                color = DuaGenAITheme.colors.onBrandSoft,
            )
            if (page.summary.isNotBlank()) {
                Text(
                    text = page.summary,
                    style = DuaGenAITextStyles.snippet,
                    color = DuaGenAITheme.colors.onBrandSoft,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
