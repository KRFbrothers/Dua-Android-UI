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
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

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
    onOpenNotifications: (() -> Unit)? = null,
    isUploading: Boolean = false,
    /** Active filters, drawn as a count badge on the filter button; 0 draws none. */
    filterCount: Int = 0,
    /** Unread memories on the Memory cell; 0 keeps the plain label. */
    memoryUnreadCount: Int = 0,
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
        // The menu circle, the "Space" title, the bell and the green "+" on one row. Upload
        // lives in the "+" sheet ([SpaceNewItemSheet]). No collapsing title.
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
                style = DuaGenAITextStyles.screenTitle,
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
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.smd)) {
                if (onOpenNotifications != null) {
                    val bellCd = stringResource(R.string.space_notifications_cd)
                    DuaIconButton(onClick = onOpenNotifications, contentDescription = bellCd) {
                        Icon(
                            imageVector = DuaIcons.Bell,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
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
                        if (isUploading) {
                            val uploadingCd = stringResource(R.string.artifacts_uploading)
                            LinearProgressIndicator(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = spacing.lg, vertical = spacing.xxs)
                                        .semantics {
                                            contentDescription = uploadingCd
                                            liveRegion = LiveRegionMode.Polite
                                        },
                            )
                        }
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
                            showFilter = true,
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

/** The Space "+" sheet: upload a file, write a memory page, or ask Dua to make something. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpaceNewItemSheet(
    onDismiss: () -> Unit,
    onUpload: (() -> Unit)?,
    onNewMemoryPage: (() -> Unit)?,
    onMake: () -> Unit,
) {
    DuaSheet(onDismissRequest = onDismiss) {
        SpaceNewItemSheetContent(onDismiss, onUpload, onNewMemoryPage, onMake)
    }
}

/** [SpaceNewItemSheet] without its window, so a test can drive it. A null action hides its row. */
@Composable
internal fun SpaceNewItemSheetContent(
    onDismiss: () -> Unit,
    onUpload: (() -> Unit)?,
    onNewMemoryPage: (() -> Unit)?,
    onMake: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = spacing.s20, end = spacing.s20, bottom = spacing.lg)
                .testTag("space_new_sheet"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.space_new_cd),
                style = DuaGenAITextStyles.innerTitle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            DuaIconButton(onClick = onDismiss, contentDescription = stringResource(R.string.space_new_close_cd)) {
                Icon(DuaIcons.X, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
            }
        }
        val rows =
            buildList {
                if (onUpload != null) {
                    add(
                        SpaceNewRow(
                            DuaIcons.CloudUpload,
                            R.string.artifacts_upload_cd,
                            R.string.space_new_upload_body,
                            "space_new_upload",
                            onUpload,
                        ),
                    )
                }
                if (onNewMemoryPage != null) {
                    add(
                        SpaceNewRow(
                            DuaIcons.FileText,
                            R.string.space_new_memory_title,
                            R.string.space_new_memory_body,
                            "space_new_memory",
                            onNewMemoryPage,
                        ),
                    )
                }
                add(
                    SpaceNewRow(
                        DuaIcons.Sparkles,
                        R.string.space_make_title,
                        R.string.space_new_make_body,
                        "space_new_make",
                        onMake,
                    ),
                )
            }
        rows.forEachIndexed { index, row ->
            if (index > 0) DuaDivider()
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) {
                            onDismiss()
                            row.onClick()
                        }.testTag(row.tag)
                        .padding(horizontal = spacing.xs, vertical = spacing.s14),
                horizontalArrangement = Arrangement.spacedBy(spacing.s14),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(sizes.segmentTrack)
                            .clip(DuagenAIShapeTokens.field)
                            .background(teamilyPalette().accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        row.icon,
                        contentDescription = null,
                        tint = teamilyPalette().accentText,
                        modifier = Modifier.size(sizes.iconLg),
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    Text(
                        stringResource(row.title),
                        style = DuaGenAITextStyles.cardTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        stringResource(row.body),
                        style = DuaGenAITextStyles.filterChip,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private class SpaceNewRow(
    val icon: ImageVector,
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
    val tag: String,
    val onClick: () -> Unit,
)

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
 * The first-load skeleton of the Space lists (Artifact and Memory): three
 * placeholder rows on `surfaceVariant`, so light and dark both follow the theme.
 */
@Composable
internal fun SpaceListSkeleton(modifier: Modifier = Modifier) {
    val spacing = LocalDuaGenAISpacing.current
    val loadingCd = stringResource(R.string.space_loading_cd)
    val fill = MaterialTheme.colorScheme.surfaceVariant
    Column(
        modifier =
            modifier
                .padding(horizontal = spacing.gutter, vertical = spacing.s12)
                .semantics {
                    contentDescription = loadingCd
                    liveRegion = LiveRegionMode.Polite
                }.testTag("space_list_skeleton"),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        repeat(3) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(TeamilyShapes.md)
                        .background(fill),
                )
                Spacer(Modifier.width(spacing.s12))
                Column(Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.6f)
                            .height(16.dp)
                            .clip(TeamilyShapes.capsule)
                            .background(fill),
                    )
                    Spacer(Modifier.height(spacing.smd))
                    Box(
                        Modifier
                            .fillMaxWidth(0.4f)
                            .height(12.dp)
                            .clip(TeamilyShapes.capsule)
                            .background(fill),
                    )
                }
            }
        }
    }
}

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
                        text = error,
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        liveRegionMode = LiveRegionMode.Polite,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(spacing.smd))
                    DuaTextButton(onClick = onRetry, modifier = Modifier.minTouchTarget()) {
                        Text(text = stringResource(R.string.action_retry), style = DuaGenAITextStyles.button)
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
 * The shared Space error state: the feature glyph, the message, and the action
 * that can actually help (Retry when [retryable], Sign in otherwise), or
 * [SpaceOwnerOnlyState] when [ownerOnly] is true.
 */
@Composable
internal fun SpaceErrorState(
    message: String,
    onRetry: () -> Unit,
    @StringRes retryLabelRes: Int,
    @StringRes signInLabelRes: Int,
    modifier: Modifier = Modifier,
    retryable: Boolean = true,
    onSignIn: () -> Unit = {},
    ownerOnly: Boolean = false,
    glyph: @Composable (Modifier) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    if (ownerOnly) {
        SpaceOwnerOnlyState(modifier = modifier.testTag("space_owner_only")) {
            glyph(Modifier.size(28.dp))
        }
        return
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            glyph(Modifier.size(48.dp))
            Spacer(Modifier.height(spacing.lg))
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.lg))
            DuaButton(
                onClick = if (retryable) onRetry else onSignIn,
            ) {
                Text(
                    text = stringResource(if (retryable) retryLabelRes else signInLabelRes),
                    style = DuaGenAITextStyles.button,
                )
            }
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
