package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.CAUGHT_UP_MIN_ROWS
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactPane
import ai.duagenai.design.core.model.PagingState
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.LiveSocketException
import ai.duagenai.design.core.network.TOKEN_LIMIT_CODE
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@Composable
internal fun SpaceShell(
    pane: ArtifactPane,
    onSelectPane: (ArtifactPane) -> Unit,
    onNew: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    searchHint: String,
    filterActive: Boolean,
    onOpenFilter: () -> Unit,
    filterCd: String,
    viewToggle: @Composable () -> Unit,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    /** Active filters, drawn as a count badge on the filter button; 0 draws none. */
    filterCount: Int = 0,
    /** Unread memories on the Memory cell; 0 keeps the plain label. */
    memoryUnreadCount: Int = 0,
    /** False where a filter does nothing, like the Memory graph. */
    showFilter: Boolean = true,
    subHeaderExtra: @Composable () -> Unit = {},
    /** The header's menu circle: opens the Sidebar. Null hides it. */
    onOpenDrawer: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The menu circle, the "Space" title and the green "+" on one row. Upload lives in
        // the "+" sheet ([SpaceNewItemSheet]). No collapsing title.
        Row(
            modifier =
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = spacing.lg, vertical = spacing.smd),
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onOpenDrawer != null) {
                DuaMenuCircle(onClick = onOpenDrawer, twoLines = true, modifier = Modifier.testTag("space_menu_button"))
            }
            Text(
                text = stringResource(R.string.space_screen_title),
                style = DuaGenAITextStyles.innerTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(start = spacing.xs)
                        .semantics { heading() }
                        .testTag("space_title"),
            )
            DuaIconButton(
                onClick = onNew,
                contentDescription = stringResource(R.string.space_new_cd),
                primary = true,
                modifier = Modifier.testTag("space_new_button"),
            ) {
                Icon(
                    imageVector = DuaIcons.Plus,
                    contentDescription = null,
                    modifier = Modifier.size(sizes.iconLg),
                )
            }
        }
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(palette.listHeader),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                        ArtifactPaneToggle(
                            selected = pane,
                            onSelect = onSelectPane,
                            memoryUnreadCount = memoryUnreadCount,
                            modifier = Modifier.padding(horizontal = spacing.lg),
                        )
                        ListSearchRow(
                            query = query,
                            onQueryChange = onQueryChange,
                            placeholder = searchHint,
                            showFilter = showFilter,
                            plainFilter = true,
                            filterOpen = filterActive,
                            onToggleFilter = onOpenFilter,
                            filterCd = filterCd,
                            filterCount = filterCount,
                            trailing = viewToggle,
                        )
                    }
                }
                subHeaderExtra()
                Box(
                    modifier =
                        Modifier
                            .widthIn(max = MaxContentWidth)
                            .fillMaxWidth()
                            .weight(1f),
                ) {
                    content()
                }
            }
        }
    }
}

/**
 * The Artifact | Memory segmented control.
 *
 * A 48dp CircleShape `segmentTrack` holding two equal cells; the active cell is
 * a 36dp `segmentOn` surface pill with a semibold label. Each cell is the
 * full 48dp tall so it is a legal touch target, and publishes `Role.RadioButton`
 * + `selected` so TalkBack announces the pair as a single-choice group.
 *
 * NOT `Role.Tab`: the app's bottom dock is the only tab list, and
 * `tabScreensShareTheDockAndNeverStack` counts `Role.Tab` nodes on screen to
 * prove the dock has exactly four. A second tab-role pair here would make that
 * count six and read as a second dock.
 */
@Composable
private fun ArtifactPaneToggle(
    selected: ArtifactPane,
    onSelect: (ArtifactPane) -> Unit,
    modifier: Modifier = Modifier,
    memoryUnreadCount: Int = 0,
) {
    val segments =
        ArtifactPane.entries.map { pane ->
            val label =
                stringResource(
                    if (pane ==
                        ArtifactPane.Artifact
                    ) {
                        R.string.artifacts_pane_artifact
                    } else {
                        R.string.artifacts_pane_memory
                    },
                )
            // The unread badge rides in the Memory label ("Memory · 3"), so the
            // frozen control keeps its shape; TalkBack hears "Memory, 3 unread".
            if (pane == ArtifactPane.Memory && memoryUnreadCount > 0) {
                DuaSegment(
                    label = stringResource(R.string.artifacts_pane_memory_unread, label, memoryUnreadCount),
                    contentDescription =
                        pluralStringResource(
                            R.plurals.artifacts_pane_memory_unread_cd,
                            memoryUnreadCount,
                            label,
                            memoryUnreadCount,
                        ),
                )
            } else {
                DuaSegment(label = label)
            }
        }
    DuaSegmentedControl(
        segments = segments,
        selectedIndex = ArtifactPane.entries.indexOf(selected),
        onSelect = { onSelect(ArtifactPane.entries[it]) },
        modifier = modifier.fillMaxWidth(),
        role = Role.RadioButton,
    )
}

/**
 * What the Space "+" sheet asked the other pane to do. Upload lives on the Artifact
 * pane and the new-page form on the Memory pane, so a pick made on the wrong pane
 * waits here until that pane is on screen and takes it.
 */
internal object SpaceNewItemRequest {
    enum class Kind { Upload, MemoryPage }

    var pending by mutableStateOf<Kind?>(null)

    /** True once, when [kind] was waiting. */
    fun take(kind: Kind): Boolean = (pending == kind).also { if (it) pending = null }
}

/** The Space "+" sheet: start from a template, ask Dua to make something, upload a file or write a memory page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpaceNewItemSheet(
    onDismiss: () -> Unit,
    onUpload: (() -> Unit)?,
    onNewMemoryPage: (() -> Unit)?,
    onMake: () -> Unit,
    onTemplate: ((String) -> Unit)?,
) {
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        SpaceNewItemSheetContent(onDismiss, onUpload, onNewMemoryPage, onMake, onTemplate)
    }
}

/** [SpaceNewItemSheet] without its window, so a test can drive it. A null action hides its part. */
@Composable
internal fun SpaceNewItemSheetContent(
    onDismiss: () -> Unit,
    onUpload: (() -> Unit)?,
    onNewMemoryPage: (() -> Unit)?,
    onMake: () -> Unit,
    /** Gets the chat prompt of the template that was picked. */
    onTemplate: ((String) -> Unit)?,
) {
    SpaceActionSheetContent(
        title = stringResource(R.string.space_new_title),
        onDismiss = onDismiss,
        modifier = Modifier.testTag("space_new_sheet"),
        top = {
            onTemplate?.let { pick ->
                SpaceTemplates { prompt ->
                    onDismiss()
                    pick(prompt)
                }
            }
        },
        actions =
            listOfNotNull(
                SpaceAction(
                    icon = DuaIcons.Sparkles,
                    label = stringResource(R.string.space_make_title),
                    body = stringResource(R.string.space_new_make_body),
                    tag = "space_new_make",
                    onClick = onMake,
                ),
                onUpload?.let {
                    SpaceAction(
                        icon = DuaIcons.CloudUpload,
                        label = stringResource(R.string.artifacts_upload_cd),
                        body = stringResource(R.string.space_new_upload_body),
                        tag = "space_new_upload",
                        onClick = it,
                    )
                },
                onNewMemoryPage?.let {
                    SpaceAction(
                        icon = DuaIcons.Pencil,
                        label = stringResource(R.string.space_new_memory_title),
                        body = stringResource(R.string.space_new_memory_body),
                        tag = "space_new_memory",
                        onClick = it,
                    )
                },
            ),
    )
}

/** The starter templates as cards that scroll sideways (owner decision 2 Jan 2027), with a line under them. */
@Composable
private fun SpaceTemplates(onPick: (String) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val cardWidth = if (isLargeText()) 208.dp else 156.dp
    Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
        Text(
            text = stringResource(R.string.space_templates_title),
            style = DuaGenAITextStyles.listSection,
            color = scheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            modifier =
                Modifier
                    .pastGutter(spacing.s20)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = spacing.s20)
                    // Every card as tall as the one with the most text.
                    .height(IntrinsicSize.Max)
                    .testTag("space_templates"),
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            MakeTemplates.forEach { template ->
                val prompt = stringResource(template.promptRes)
                Surface(
                    onClick = { onPick(prompt) },
                    modifier =
                        Modifier
                            .width(cardWidth)
                            .fillMaxHeight()
                            .semantics { role = Role.Button }
                            .testTag("space_template_${template.id}"),
                    shape = TeamilyShapes.card,
                    color = scheme.background,
                    border = BorderStroke(sizes.strokeThin, palette.border),
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.s14),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .padding(bottom = spacing.smd)
                                    .size(sizes.spaceTile)
                                    .clip(DuagenAIShapeTokens.iconTile)
                                    .background(palette.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                template.icon,
                                contentDescription = null,
                                tint = palette.accentText,
                                modifier = Modifier.size(sizes.iconBase),
                            )
                        }
                        Text(
                            text = stringResource(template.titleRes),
                            style = DuaGenAITextStyles.chatRowName,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(template.bodyRes),
                            style = DuaGenAITextStyles.snippet,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        DuaDivider(Modifier.padding(top = spacing.smd))
    }
}

/** Draws past its parent's side padding, so a row that scrolls sideways reaches both edges of the screen. */
internal fun Modifier.pastGutter(gutter: Dp): Modifier =
    layout { measurable, constraints ->
        val side = gutter.roundToPx()
        val width = constraints.maxWidth + side * 2
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-side, 0) }
    }

/** One row of a [SpaceActionSheet]. */
internal class SpaceAction(
    val icon: ImageVector,
    val label: String,
    val tag: String,
    /** A second, muted line under the label. */
    val body: String? = null,
    /** What TalkBack reads in place of the label, such as "Delete Launch plan". */
    val contentDescription: String? = null,
    /** Red, and set apart from the rows above it by a line. */
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/** The one sheet of actions in Space: "+", press and hold on a canvas, and a page's 3-dot menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpaceActionSheet(
    title: String,
    onDismiss: () -> Unit,
    actions: List<SpaceAction>,
) {
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        SpaceActionSheetContent(title = title, onDismiss = onDismiss, actions = actions)
    }
}

/** [SpaceActionSheet] without its window. A pick closes the sheet, then runs. */
@Composable
internal fun SpaceActionSheetContent(
    title: String,
    onDismiss: () -> Unit,
    actions: List<SpaceAction>,
    modifier: Modifier = Modifier,
    /** Drawn between the title and the rows. */
    top: @Composable () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = spacing.s20, end = spacing.s20, bottom = spacing.lg),
    ) {
        SpaceSheetTitle(title = title, onDismiss = onDismiss)
        top()
        actions.forEachIndexed { index, action ->
            if (action.destructive && actions.getOrNull(index - 1)?.destructive == false) {
                DuaDivider(Modifier.padding(vertical = spacing.smd))
            }
            val ink = if (action.destructive) scheme.error else scheme.onSurface
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.touchTarget)
                        .clickable(role = Role.Button) {
                            onDismiss()
                            action.onClick()
                        }.testTag(action.tag)
                        .then(
                            action.contentDescription?.let { cd ->
                                Modifier.semantics { contentDescription = cd }
                            } ?: Modifier,
                        ).padding(vertical = if (action.body == null) spacing.s12 else spacing.smd),
                horizontalArrangement = Arrangement.spacedBy(spacing.lg),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    action.icon,
                    contentDescription = null,
                    tint = if (action.destructive) scheme.error else scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = spacing.xxs).size(sizes.iconBase),
                )
                Column(Modifier.weight(1f)) {
                    Text(text = action.label, style = DuaGenAITextStyles.chatRowTitle, color = ink)
                    if (action.body != null) {
                        Text(
                            text = action.body,
                            style = DuaGenAITextStyles.snippet,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** A Space sheet's first row: what the sheet is for, and Close. */
@Composable
internal fun SpaceSheetTitle(
    title: String,
    onDismiss: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = DuaGenAITextStyles.innerTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        // A bare X: the glass circle is for bars that float over a page.
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.offset(x = LocalDuaGenAISpacing.current.s14),
        ) {
            Icon(
                DuaIcons.X,
                contentDescription = stringResource(R.string.space_new_close_cd),
                modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
            )
        }
    }
}

/**
 * The filter pill of the Space sheets and of My Artifacts: 36dp drawn inside a 48dp touch box,
 * accent-soft with an accent edge when picked, muted with a hairline otherwise. [role] is a
 * [Role.Checkbox] or a [Role.RadioButton].
 */
@Composable
internal fun SpaceFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.RadioButton,
    contentDescription: String = label,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val interaction =
        if (role == Role.Checkbox) {
            Modifier.toggleable(value = selected, role = role, onValueChange = { onClick() })
        } else {
            Modifier.selectable(selected = selected, role = role, onClick = onClick)
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .heightIn(min = sizes.touchTarget)
                .clip(CircleShape)
                .then(interaction)
                .semantics { this.contentDescription = contentDescription }
                .padding(vertical = spacing.sm),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .heightIn(min = sizes.segmentPill)
                    .clip(CircleShape)
                    .background(if (selected) palette.accentSoft else scheme.surfaceVariant)
                    .border(
                        width = sizes.strokeThin,
                        color = if (selected) palette.accentText else palette.border,
                        shape = CircleShape,
                    ).padding(horizontal = spacing.lg, vertical = spacing.xs),
        ) {
            Text(
                text = label,
                style = if (selected) DuaGenAITextStyles.pillLabel else DuaGenAITextStyles.supportingText,
                color = if (selected) palette.accentText else scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** The small heading over a group of pills in a Space filter sheet. */
@Composable
internal fun SpaceFilterLabel(text: String) {
    Text(
        text = text,
        style = DuaGenAITextStyles.snippet,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = LocalDuaGenAISpacing.current.smd).semantics { heading() },
    )
}

/** From this font scale a Space row gives its second line and its icon up for the words. */
private const val LARGE_TEXT_SCALE = 1.3f

@Composable
internal fun isLargeText(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE

/**
 * Space for a non-owner account: Artifacts and Memory are the Dua AI owner's
 * only (Dua-Backend answers 403, `ai_access` is false). A plain empty state in
 * M3 tokens with no button, because no tap can change it. Shared by the
 * Artifacts and Memory panes.
 */
@Composable
internal fun SpaceOwnerOnlyState(
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    DuaEmptyState(
        title = stringResource(R.string.space_owner_only_title),
        body = stringResource(R.string.space_owner_only_body),
        modifier = modifier,
        icon = icon,
    )
}

/**
 * The first-load skeleton of the Space lists (Canvases and Memory): six rows with the place of the
 * tile and of two lines, on `surfaceVariant`, so light and dark both follow the theme.
 */
@Composable
internal fun SpaceListSkeleton(modifier: Modifier = Modifier) {
    val spacing = LocalDuaGenAISpacing.current
    val loadingCd = stringResource(R.string.space_loading_cd)
    val fill = MaterialTheme.colorScheme.surfaceVariant
    Column(
        modifier =
            modifier
                .padding(horizontal = spacing.gutter, vertical = spacing.smd)
                .semantics {
                    contentDescription = loadingCd
                    liveRegion = LiveRegionMode.Polite
                }.testTag("space_list_skeleton"),
    ) {
        SkeletonLineWidths.forEach { (title, meta) ->
            Row(
                modifier = Modifier.padding(vertical = spacing.s14),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(LocalDuaGenAISizes.current.spaceTile)
                        .clip(DuagenAIShapeTokens.iconTile)
                        .background(fill),
                )
                Spacer(Modifier.width(spacing.s12))
                Column(Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth(title)
                            .height(14.dp)
                            .clip(TeamilyShapes.capsule)
                            .background(fill),
                    )
                    Spacer(Modifier.height(spacing.md))
                    Box(
                        Modifier
                            .fillMaxWidth(meta)
                            .height(10.dp)
                            .clip(TeamilyShapes.capsule)
                            .background(fill),
                    )
                }
            }
            DuaDivider()
        }
    }
}

/** How much of the row each skeleton row's title and second line take. */
private val SkeletonLineWidths =
    listOf(0.56f to 0.46f, 0.43f to 0.53f, 0.63f to 0.40f, 0.50f to 0.50f, 0.40f to 0.43f, 0.58f to 0.48f)

/**
 * The footer under a Space list's loaded rows (Space Phase 1).
 *
 *  - a failed next page: an inline retry row, every loaded row stays;
 *  - more to load: a Load more button. Composing the footer also starts the next
 *    page, because a lazy list only composes it once the user scrolled to the end;
 *  - the last page with at least [CAUGHT_UP_MIN_ROWS] rows: "You're all caught up".
 */
@Composable
internal fun SpacePagingFooter(
    paging: PagingState,
    loadedCount: Int,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    /** What the retry row says; the server's own message when null. */
    errorText: String? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val canLoadMore = paging.hasMore && paging.nextCursor != null
    val error = paging.loadMoreError
    LaunchedEffect(paging.nextCursor, canLoadMore, error) {
        if (canLoadMore && error == null && !paging.loadingMore) onLoadMore()
    }
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = spacing.smd),
        contentAlignment = Alignment.Center,
    ) {
        when {
            error != null -> {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag("space_paging_retry"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DuaStatusMessage(
                        text = errorText ?: error,
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        liveRegionMode = LiveRegionMode.Polite,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(spacing.smd))
                    DuaButton(onClick = onRetry, variant = DuaButtonVariant.Tonal) {
                        Text(text = stringResource(R.string.action_retry))
                    }
                }
            }

            paging.loadingMore -> {
                DuaLoadingIndicator(
                    contentDescription = stringResource(R.string.space_loading_more_cd),
                    color = teamilyPalette().accentText,
                    modifier = Modifier.size(24.dp),
                )
            }

            canLoadMore -> {
                DuaTextButton(
                    onClick = onLoadMore,
                    modifier =
                        Modifier
                            .minTouchTarget()
                            .testTag("space_load_more"),
                ) {
                    Text(text = stringResource(R.string.space_load_more), style = DuaGenAITextStyles.button)
                }
            }

            loadedCount >= CAUGHT_UP_MIN_ROWS -> {
                Text(
                    text = stringResource(R.string.space_caught_up),
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("space_caught_up"),
                )
            }
        }
    }
}

/**
 * Centres [content] in the content area AND keeps it scrollable.
 *
 * Pull-to-refresh is a nested-scroll gesture, so it only fires over a scrollable
 * child. The list is one; the empty / error / no-match states are not, so they
 * are wrapped here in a one-item LazyColumn whose item fills the viewport
 * (`fillParentMaxSize`). That gives the state its centred layout back while
 * still giving the gesture something to scroll.
 */
@Composable
internal fun ScrollableCentered(content: @Composable () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Box(
                modifier = Modifier.fillParentMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
    }
}

/**
 * Structured failure categories shared across Space, Tasks, Memory, Chat, and Live Voice so every
 * error surface explains why a request stopped and offers a valid next action.
 */
enum class FailureCategory {
    Offline,
    Timeout,
    Auth,
    Server,
    AudioFocus,
    SessionLimit,
    Unknown,
}

/** Recommended user-initiated recovery action for a [FailureCause]. */
enum class FailureRecoveryAction {
    Retry,
    SignIn,
    CheckConnection,
    Reconnect,
    WaitOrUpgrade,
    EndOtherAudio,
}

/**
 * Classified failure metadata with a localized English [messageRes], recommended [recoveryAction],
 * whether [retryable] is honest, and an optional safe server [detail].
 */
data class FailureCause(
    val category: FailureCategory,
    @StringRes val messageRes: Int,
    val recoveryAction: FailureRecoveryAction,
    val retryable: Boolean,
    val detail: String? = null,
)

/** Builds a [FailureCause] for [category] with default copy, recovery action, and retryability. */
fun failureCauseFor(
    category: FailureCategory,
    detail: String? = null,
    retryable: Boolean? = null,
): FailureCause =
    when (category) {
        FailureCategory.Offline -> {
            FailureCause(
                category = category,
                messageRes = R.string.failure_cause_offline,
                recoveryAction = FailureRecoveryAction.CheckConnection,
                retryable = retryable ?: true,
                detail = detail,
            )
        }

        FailureCategory.Timeout -> {
            FailureCause(
                category = category,
                messageRes = R.string.failure_cause_timeout,
                recoveryAction = FailureRecoveryAction.Retry,
                retryable = retryable ?: true,
                detail = detail,
            )
        }

        FailureCategory.Auth -> {
            FailureCause(
                category = category,
                messageRes = R.string.failure_cause_auth,
                recoveryAction = FailureRecoveryAction.SignIn,
                retryable = retryable ?: false,
                detail = detail,
            )
        }

        FailureCategory.Server -> {
            FailureCause(
                category = category,
                messageRes = R.string.failure_cause_server,
                recoveryAction = FailureRecoveryAction.Retry,
                retryable = retryable ?: true,
                detail = detail,
            )
        }

        FailureCategory.AudioFocus -> {
            FailureCause(
                category = category,
                messageRes = R.string.failure_cause_audio_focus,
                recoveryAction = FailureRecoveryAction.EndOtherAudio,
                retryable = retryable ?: true,
                detail = detail,
            )
        }

        FailureCategory.SessionLimit -> {
            FailureCause(
                category = category,
                messageRes = R.string.failure_cause_session_limit,
                recoveryAction = FailureRecoveryAction.WaitOrUpgrade,
                retryable = retryable ?: false,
                detail = detail,
            )
        }

        FailureCategory.Unknown -> {
            FailureCause(
                category = category,
                messageRes = R.string.failure_cause_unknown,
                recoveryAction = FailureRecoveryAction.Retry,
                retryable = retryable ?: true,
                detail = detail,
            )
        }
    }

/**
 * Classifies [error] into a [FailureCause] without leaking raw exception messages or HTTP status
 * numbers. Only curated [ApiError.userMessage] values are kept in [FailureCause.detail].
 */
fun classifyFailure(error: Throwable): FailureCause =
    when (error) {
        is ApiError -> {
            val safeDetail = error.userMessage.trim().takeIf { it.isNotEmpty() }
            val codeLower = error.code?.lowercase().orEmpty()
            when {
                error.code == TOKEN_LIMIT_CODE ||
                    codeLower.contains("limit") ||
                    codeLower.contains("quota") -> {
                    failureCauseFor(FailureCategory.SessionLimit, detail = safeDetail, retryable = false)
                }

                error.timedOut || error.status == 408 || error.status == 504 -> {
                    failureCauseFor(FailureCategory.Timeout, detail = safeDetail, retryable = error.retryable)
                }

                error.status == 401 || error.status == 403 -> {
                    failureCauseFor(FailureCategory.Auth, detail = safeDetail, retryable = false)
                }

                error.status != null && (error.status >= 500 || error.status == 429) -> {
                    failureCauseFor(FailureCategory.Server, detail = safeDetail, retryable = error.retryable)
                }

                error.status == null &&
                    safeDetail?.contains("unexpected response", ignoreCase = true) == true -> {
                    failureCauseFor(FailureCategory.Server, detail = safeDetail, retryable = error.retryable)
                }

                error.status == null -> {
                    failureCauseFor(FailureCategory.Offline, detail = safeDetail, retryable = error.retryable)
                }

                else -> {
                    classifyFailureMessage(safeDetail, retryable = error.retryable)
                }
            }
        }

        is HttpStatusException -> {
            when (error.code) {
                408, 504 -> failureCauseFor(FailureCategory.Timeout, retryable = true)
                401, 403 -> failureCauseFor(FailureCategory.Auth, retryable = false)
                429, in 500..599 -> failureCauseFor(FailureCategory.Server, retryable = true)
                else -> failureCauseFor(FailureCategory.Unknown, retryable = false)
            }
        }

        is SocketTimeoutException -> {
            failureCauseFor(FailureCategory.Timeout, retryable = true)
        }

        is UnknownHostException,
        is ConnectException,
        is NoRouteToHostException,
        is SocketException,
        is LiveSocketException,
        is IOException,
        -> {
            failureCauseFor(FailureCategory.Offline, retryable = true)
        }

        is SecurityException -> {
            failureCauseFor(FailureCategory.Auth, retryable = false)
        }

        else -> {
            val classified = classifyFailureMessage(error.message, retryable = true)
            classified.copy(detail = null)
        }
    }

/**
 * Classifies a safe user-facing error [message] (for example from a repository's error state or
 * [ai.duagenai.design.core.data.WriteResult.Failure]) into a [FailureCause].
 */
fun classifyFailureMessage(
    message: String?,
    retryable: Boolean = true,
): FailureCause {
    val clean = message?.trim()?.takeIf { it.isNotEmpty() }
    val lower = clean?.lowercase().orEmpty()
    val category =
        when {
            lower.contains("limit") ||
                lower.contains("quota") ||
                lower.contains("tomorrow") -> FailureCategory.SessionLimit

            lower.contains("took too long") ||
                lower.contains("timed out") ||
                lower.contains("timeout") -> FailureCategory.Timeout

            lower.contains("no connection") ||
                lower.contains("offline") ||
                lower.contains("internet") ||
                lower.contains("network") -> FailureCategory.Offline

            lower.contains("sign in") ||
                lower.contains("sign-in") ||
                lower.contains("unauthorized") ||
                lower.contains("connector") ||
                lower.contains("permission") ||
                lower.contains("auth") -> FailureCategory.Auth

            lower.contains("audio focus") ||
                lower.contains("microphone") ||
                lower.contains("another app") -> FailureCategory.AudioFocus

            lower.contains("server") ||
                lower.contains("unavailable") ||
                lower.contains("busy") ||
                lower.contains("too many requests") ||
                lower.contains("unexpected response") -> FailureCategory.Server

            !retryable -> FailureCategory.Auth

            else -> FailureCategory.Unknown
        }
    val effectiveRetryable =
        when (category) {
            FailureCategory.Auth, FailureCategory.SessionLimit -> false
            else -> retryable
        }
    return failureCauseFor(category = category, detail = clean, retryable = effectiveRetryable)
}

/** Returns the shared [DuaIcons] glyph for [category]. */
fun failureGlyph(category: FailureCategory): ImageVector =
    when (category) {
        FailureCategory.Offline -> DuaIcons.WifiOff
        FailureCategory.Timeout -> DuaIcons.Clock
        FailureCategory.Auth -> DuaIcons.Lock
        FailureCategory.Server -> DuaIcons.AlertCircle
        FailureCategory.AudioFocus -> DuaIcons.MicOff
        FailureCategory.SessionLimit -> DuaIcons.Clock
        FailureCategory.Unknown -> DuaIcons.AlertCircle
    }

/** Prefers a safe non-blank [rawMessage], falling back to the categorized [causeMessage]. */
fun formatFailureSnackbar(
    rawMessage: String?,
    causeMessage: String,
): String = rawMessage?.trim()?.takeIf { it.isNotEmpty() } ?: causeMessage

/**
 * The shared Space error state. Shows the categorized failure cause and error glyph when
 * [retryable] is true (the first load failed), Sign in or limit guidance otherwise, or
 * [SpaceOwnerOnlyState] when [ownerOnly] is true.
 */
@Composable
internal fun SpaceErrorState(
    title: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryable: Boolean = true,
    onSignIn: () -> Unit = {},
    ownerOnly: Boolean = false,
    cause: FailureCause? = null,
    errorMessage: String? = null,
    glyph: @Composable (Modifier) -> Unit,
) {
    val liveModifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when {
        ownerOnly -> {
            SpaceOwnerOnlyState(modifier = liveModifier.testTag("space_owner_only")) {
                glyph(Modifier.size(28.dp))
            }
        }

        retryable -> {
            val resolvedCause =
                cause ?: errorMessage?.takeIf { it.isNotBlank() }?.let {
                    classifyFailureMessage(it, retryable = true)
                }
            val bodyText =
                resolvedCause?.detail?.takeIf { it.isNotBlank() }
                    ?: resolvedCause?.let { stringResource(it.messageRes) }
                    ?: stringResource(R.string.space_load_failed_body)
            val iconVector = failureGlyph(resolvedCause?.category ?: FailureCategory.Unknown)
            DuaEmptyState(
                title = title,
                body = bodyText,
                modifier = liveModifier,
                icon = {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp),
                    )
                },
                actionLabel = stringResource(R.string.action_retry),
                onAction = onRetry,
            )
        }

        else -> {
            val resolvedCause =
                cause ?: errorMessage?.takeIf { it.isNotBlank() }?.let {
                    classifyFailureMessage(it, retryable = false)
                }
            val isAuthOrDefault = resolvedCause == null || resolvedCause.category == FailureCategory.Auth
            val iconVector = failureGlyph(resolvedCause?.category ?: FailureCategory.Auth)
            DuaEmptyState(
                title = if (isAuthOrDefault) stringResource(R.string.space_signed_out_title) else title,
                body =
                    if (isAuthOrDefault) {
                        stringResource(R.string.space_signed_out_body)
                    } else {
                        resolvedCause.detail?.takeIf { it.isNotBlank() } ?: stringResource(resolvedCause.messageRes)
                    },
                modifier = liveModifier,
                icon = {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp),
                    )
                },
                actionLabel =
                    stringResource(
                        if (isAuthOrDefault) R.string.action_sign_in else R.string.action_retry,
                    ),
                onAction = if (isAuthOrDefault) onSignIn else onRetry,
            )
        }
    }
}

/**
 * The swipe panel's delete glyph: a bin with a lid, drawn with [Canvas].
 *
 * The kit ships `material-icons-core` only. It takes a [tint], never a literal
 * colour.
 */
@Composable
internal fun SpaceDeleteGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bar = TeamilyStroke.icon.toPx()
        // Lid.
        drawLine(
            color = tint,
            start = Offset(w * 0.16f, h * 0.28f),
            end = Offset(w * 0.84f, h * 0.28f),
            strokeWidth = bar,
            cap = StrokeCap.Round,
        )
        // Handle.
        drawLine(
            color = tint,
            start = Offset(w * 0.40f, h * 0.28f),
            end = Offset(w * 0.40f, h * 0.16f),
            strokeWidth = bar,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.60f, h * 0.28f),
            end = Offset(w * 0.60f, h * 0.16f),
            strokeWidth = bar,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.40f, h * 0.16f),
            end = Offset(w * 0.60f, h * 0.16f),
            strokeWidth = bar,
            cap = StrokeCap.Round,
        )
        // Body.
        val p =
            Path().apply {
                moveTo(w * 0.24f, h * 0.28f)
                lineTo(w * 0.30f, h * 0.86f)
                lineTo(w * 0.70f, h * 0.86f)
                lineTo(w * 0.76f, h * 0.28f)
            }
        drawPath(path = p, color = tint, style = Stroke(width = bar, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Two ribs.
        drawLine(
            color = tint,
            start = Offset(w * 0.42f, h * 0.42f),
            end = Offset(w * 0.44f, h * 0.72f),
            strokeWidth = bar,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.58f, h * 0.42f),
            end = Offset(w * 0.56f, h * 0.72f),
            strokeWidth = bar,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Shared end-to-start swipe-to-delete wrapper for Space items (Memory cards,
 * Artifact rows, and Artifact grid cards).
 *
 * Never settles dismissed (`confirmValueChange` returns `false`), so the item
 * springs back while the confirmation dialog owns the decision. The error
 * background is only drawn during an active end-to-start swipe so no red edge
 * peeks around card corners at rest.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpaceSwipeToDeleteBox(
    onSwipeDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val dismissState =
        rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                if (value == SwipeToDismissBoxValue.EndToStart) onSwipeDelete()
                // Never settle dismissed: the confirmation dialog decides, and the
                // row must not leave a ghost behind.
                false
            },
        )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            // Only while the card moves, so no red edge shows round its corners at rest.
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clip(TeamilyShapes.card)
                            .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    SpaceDeleteGlyph(
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier =
                            Modifier
                                .padding(end = spacing.md)
                                .size(24.dp),
                    )
                }
            }
        },
        content = content,
    )
}
