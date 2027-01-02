package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** How far the graph spreads: a zoom moves the dots apart, so a dot and its name keep their size. */
private const val GRAPH_ZOOM_MIN = 0.6f
private const val GRAPH_ZOOM_MAX = 2.6f
private const val GRAPH_ZOOM_STEP = 1.25f

/** One dot with its name: the whole box opens the page, and the dot's centre sits this far down it. */
private val GraphNodeHeight = 68.dp
private val GraphDotCentre = 20.dp
private val GraphDot = 10.dp

/**
 * The Memory graph: every page is a dot with its name, in the colour of its topic, and a line joins
 * two pages that share a topic or a tag. It scrolls both ways; the buttons, or two fingers, zoom it.
 * A tap on a dot opens its page.
 */
@Composable
internal fun MemoryGraphView(
    memories: List<MemoryItem>,
    onOpenPage: (MemoryItem) -> Unit,
    /** The room the floating dock takes at the bottom. */
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    /** Goes on the scrolling part, which the dock blurs. */
    contentModifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val graph = remember(memories) { memoryGraph(memories) }
    val spots = remember(graph) { memoryGraphSpots(graph.nodes) }
    val connections =
        remember(graph) {
            IntArray(graph.nodes.size).also { counts ->
                graph.edges.forEach { (a, b) ->
                    counts[a]++
                    counts[b]++
                }
            }
        }
    val (legend, colors) = graphTopicColors(graph.nodes)
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }

    fun zoomTo(value: Float) {
        zoom = value.coerceIn(GRAPH_ZOOM_MIN, GRAPH_ZOOM_MAX)
    }
    val pinch = rememberTransformableState { zoomChange, _, _ -> zoomTo(zoom * zoomChange) }
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    val scope = rememberCoroutineScope()
    val cd = stringResource(R.string.memory_graph_cd, graph.nodes.size, graph.edges.size)
    val lineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    Column(modifier = modifier.fillMaxSize().padding(horizontal = spacing.gutter)) {
        Text(
            text =
                stringResource(
                    if (graph.edges.isEmpty()) R.string.memory_graph_no_links else R.string.memory_graph_hint,
                ),
            style = DuaGenAITextStyles.snippet,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = spacing.smd),
        )
        if (legend.isNotEmpty()) {
            MemoryGraphLegend(
                topics = legend,
                modifier = Modifier.padding(bottom = spacing.smd),
            )
        }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("memory_graph")
                    .semantics { contentDescription = cd },
        ) {
            BoxWithConstraints(modifier = contentModifier.fillMaxSize()) {
                val room = maxWidth
                val width = room * zoom
                // A graph narrower than the screen stays in the middle of it.
                val inset = ((room - width) / 2).coerceAtLeast(0.dp)
                val nameWidth = width / 3 - spacing.sm
                val height = (spots.maxOfOrNull { it.y } ?: 0f).dp * zoom + GraphNodeHeight + bottomPadding
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .transformable(pinch)
                            .verticalScroll(vertical)
                            .horizontalScroll(horizontal),
                ) {
                    Box(modifier = Modifier.width(width).height(height)) {
                        Canvas(modifier = Modifier.width(width).height(height)) {
                            fun at(i: Int) = Offset((inset + width * spots[i].x).toPx(), (spots[i].y.dp * zoom).toPx())
                            graph.edges.forEach { (a, b) ->
                                drawLine(lineColor, at(a), at(b), strokeWidth = 1.dp.toPx())
                            }
                        }
                        graph.nodes.forEachIndexed { i, node ->
                            MemoryGraphNode(
                                node = node,
                                color = colors[i],
                                connections = connections[i],
                                onOpen = { onOpenPage(node) },
                                modifier =
                                    Modifier
                                        .offset {
                                            IntOffset(
                                                x = (inset + width * spots[i].x - nameWidth / 2).roundToPx(),
                                                y = (spots[i].y.dp * zoom - GraphDotCentre).roundToPx(),
                                            )
                                        }.width(nameWidth),
                            )
                        }
                    }
                }
            }
            MemoryGraphZoom(
                onZoomIn = { zoomTo(zoom * GRAPH_ZOOM_STEP) },
                onZoomOut = { zoomTo(zoom / GRAPH_ZOOM_STEP) },
                onReset = {
                    zoomTo(1f)
                    scope.launch {
                        vertical.scrollTo(0)
                        horizontal.scrollTo(0)
                    }
                },
                canZoomIn = zoom < GRAPH_ZOOM_MAX,
                canZoomOut = zoom > GRAPH_ZOOM_MIN,
                modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = bottomPadding + spacing.smd),
            )
        }
    }
}

/** One colour a topic, in order, and the outline grey for a page that has none. */
@Composable
private fun graphTopicColors(nodes: List<MemoryItem>): Pair<List<Pair<String, Color>>, List<Color>> {
    val palette = teamilyPalette()
    val none = MaterialTheme.colorScheme.outline
    val topicColors =
        listOf(palette.accentText, palette.memoryTileProfile, palette.memoryTileActions, palette.tileViolet)
    return remember(nodes, topicColors, none) {
        val topics = LinkedHashMap<String, String>()
        nodes.forEach { node ->
            val trimmed = node.topic.trim()
            if (trimmed.isNotBlank()) {
                topics.putIfAbsent(trimmed.lowercase(), trimmed)
            }
        }
        val keys = topics.keys.toList()
        val legend =
            keys.mapIndexed { index, key ->
                topics.getValue(key) to topicColors[index % topicColors.size]
            }
        val nodeColors =
            nodes.map { node ->
                val key = node.topic.trim().lowercase()
                if (key.isBlank()) none else topicColors[keys.indexOf(key) % topicColors.size]
            }
        legend to nodeColors
    }
}

@Composable
private fun MemoryGraphLegend(
    topics: List<Pair<String, Color>>,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val legendCd = stringResource(R.string.memory_graph_legend_cd)
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .semantics { contentDescription = legendCd }
                .testTag("memory_graph_legend"),
    ) {
        topics.forEach { (topic, color) ->
            Surface(
                shape = TeamilyShapes.capsule,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(sizes.strokeThin, teamilyPalette().border),
                modifier = Modifier.semantics(mergeDescendants = true) {},
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    modifier = Modifier.padding(horizontal = spacing.smd, vertical = spacing.xs),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(spacing.smd)
                                .clip(CircleShape)
                                .background(color),
                    )
                    Text(
                        text = topic,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoryGraphNode(
    node: MemoryItem,
    color: Color,
    connections: Int,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val canvas = teamilyPalette().memoryCanvas
    val ring = MaterialTheme.colorScheme.onSurface
    val title = node.title.ifBlank { node.text }
    val topic = node.topic.trim()
    val cd =
        if (topic.isNotBlank()) {
            pluralStringResource(R.plurals.memory_graph_node_topic_cd, connections, title, topic, connections)
        } else {
            pluralStringResource(R.plurals.memory_graph_node_cd, connections, title, connections)
        }
    var focused by remember(node.id) { mutableStateOf(false) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            modifier
                .heightIn(min = GraphNodeHeight)
                .onFocusChanged { focused = it.isFocused }
                .clickable(role = Role.Button, onClick = onOpen)
                .semantics { contentDescription = cd }
                .testTag("memory_graph_node_${node.id}"),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(top = GraphDotCentre - GraphDot).size(GraphDot * 2),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(GraphDot + spacing.sm)
                        .clip(CircleShape)
                        .background(canvas)
                        .then(if (focused) Modifier.border(spacing.xxs, ring, CircleShape) else Modifier)
                        .padding(spacing.s3)
                        .clip(CircleShape)
                        .background(color),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(canvas)
                    .padding(horizontal = spacing.xs),
        )
        if (topic.isNotBlank()) {
            Text(
                text = topic,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(canvas)
                        .padding(horizontal = spacing.xs),
            )
        }
    }
}

/** Zoom in, zoom out and back to the start, in one capsule over the graph. */
@Composable
private fun MemoryGraphZoom(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onReset: () -> Unit,
    canZoomIn: Boolean,
    canZoomOut: Boolean,
    modifier: Modifier = Modifier,
) {
    val sizes = LocalDuaGenAISizes.current
    Surface(
        shape = DuagenAIShapeTokens.card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(sizes.strokeThin, teamilyPalette().border),
        modifier = modifier,
    ) {
        Column {
            MemoryGraphButton(
                DuaIcons.Plus,
                stringResource(R.string.memory_graph_zoom_in),
                "memory_graph_zoom_in",
                canZoomIn,
                onZoomIn,
            )
            MemoryGraphButton(
                DuaIcons.Minus,
                stringResource(R.string.memory_graph_zoom_out),
                "memory_graph_zoom_out",
                canZoomOut,
                onZoomOut,
            )
            MemoryGraphButton(
                DuaIcons.RotateCcw,
                stringResource(R.string.memory_graph_reset),
                "memory_graph_reset",
                true,
                onReset,
            )
        }
    }
}

@Composable
private fun MemoryGraphButton(
    icon: ImageVector,
    label: String,
    tag: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.minTouchTarget().testTag(tag)) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase))
    }
}
