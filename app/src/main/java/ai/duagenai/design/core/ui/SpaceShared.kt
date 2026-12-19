package ai.duagenai.design.core.ui

import androidx.compose.ui.semantics.heading
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.platform.testTag
import ai.duagenai.design.core.model.PagingState
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactPane
import ai.duagenai.design.core.common.CAUGHT_UP_MIN_ROWS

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
    onUploadClick: (() -> Unit)? = null,
    isUploading: Boolean = false,
    /** Active filters, drawn as a count badge on the filter button; 0 draws none. */
    filterCount: Int = 0,
    /** Unread memories on the Memory cell; 0 keeps the plain label. */
    memoryUnreadCount: Int = 0,
    subHeaderExtra: @Composable () -> Unit = {},
    /** The header's search circle: opens Global search. Null hides it. */
    onOpenSearch: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Dua-Duet `SpaceScreen` header (owner, 19 Dec 2026): the large "Space" title with the
        // search circle, upload, the bell and the Clay "+" on one row. No collapsing title.
        Row(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = spacing.lg, vertical = spacing.s14),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.space_screen_title),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
                    .testTag("space_title"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                if (onOpenSearch != null) {
                    DuaIconButton(
                        onClick = onOpenSearch,
                        contentDescription = stringResource(R.string.agents_search_cd),
                        modifier = Modifier.testTag("space_global_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
                if (onUploadClick != null) {
                    val uploadCd = stringResource(R.string.artifacts_upload_cd)
                    DuaIconButton(
                        onClick = onUploadClick,
                        contentDescription = uploadCd,
                        modifier = Modifier.testTag("space_upload_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
                if (onOpenNotifications != null) {
                    val bellCd = stringResource(R.string.space_notifications_cd)
                    DuaIconButton(onClick = onOpenNotifications, contentDescription = bellCd) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
                DuaIconButton(
                    onClick = onNew,
                    contentDescription = stringResource(R.string.space_new_cd),
                    primary = true,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(sizes.iconLg),
                    )
                }
            }
        }
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.listHeader),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                        if (isUploading) {
                            val uploadingCd = stringResource(R.string.artifacts_uploading)
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.lg, vertical = spacing.xxs)
                                    .semantics { contentDescription = uploadingCd },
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
                    DuaDivider()
                }
                subHeaderExtra()
                Box(
                    modifier = Modifier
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
 * a 32dp `segmentOn` surface pill with a bold label. Each cell is the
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
    val segments = ArtifactPane.entries.map { pane ->
        val label = stringResource(
            if (pane == ArtifactPane.Artifact) R.string.artifacts_pane_artifact else R.string.artifacts_pane_memory,
        )
        // The unread badge rides in the Memory label ("Memory · 3"), so the
        // frozen control keeps its shape; TalkBack hears "Memory, 3 unread".
        if (pane == ArtifactPane.Memory && memoryUnreadCount > 0) {
            DuaSegment(
                label = stringResource(R.string.artifacts_pane_memory_unread, label, memoryUnreadCount),
                contentDescription = pluralStringResource(R.plurals.artifacts_pane_memory_unread_cd, memoryUnreadCount, label, memoryUnreadCount),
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
 * Space for a non-owner account: Artifacts and Memory are the Dua AI owner's
 * only (Dua-Backend answers 403, `ai_access` is false). A plain empty state in
 * M3 tokens with no button, because no tap can change it. Shared by the
 * Artifacts and Memory panes.
 */
@Composable
internal fun SpaceOwnerOnlyState(modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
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
        modifier = modifier
            .padding(horizontal = spacing.gutter, vertical = spacing.s12)
            .semantics { contentDescription = loadingCd }
            .testTag("space_list_skeleton"),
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
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = spacing.smd),
        contentAlignment = Alignment.Center,
    ) {
        when {
            error != null -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("space_paging_retry"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = error,
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(spacing.smd))
                TextButton(onClick = onRetry, modifier = Modifier.minTouchTarget()) {
                    Text(text = stringResource(R.string.action_retry), style = DuaGenAITextStyles.button)
                }
            }

            paging.loadingMore -> CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )

            canLoadMore -> TextButton(
                onClick = onLoadMore,
                modifier = Modifier
                    .minTouchTarget()
                    .testTag("space_load_more"),
            ) {
                Text(text = stringResource(R.string.space_load_more), style = DuaGenAITextStyles.button)
            }

            loadedCount >= CAUGHT_UP_MIN_ROWS -> Text(
                text = stringResource(R.string.space_caught_up),
                style = DuaGenAITextStyles.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("space_caught_up"),
            )
        }
    }
}
