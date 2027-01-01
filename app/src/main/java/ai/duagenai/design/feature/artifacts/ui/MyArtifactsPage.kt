package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ArtifactsUiState
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.ui.ScrollableCentered
import ai.duagenai.design.core.ui.SpaceFilterPill
import ai.duagenai.design.core.ui.SpaceListSkeleton
import ai.duagenai.design.core.ui.SpacePagingFooter
import ai.duagenai.design.core.ui.SpaceSwipeToDeleteBox
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import ai.duagenai.design.feature.artifacts.ui.ArtifactsUiState as ArtifactsTabState

/** The kinds My Artifacts can be kept to. */
private val MyArtifactsKinds =
    listOf(
        ArtifactFilter.All,
        ArtifactFilter.Webpage,
        ArtifactFilter.Document,
        ArtifactFilter.Image,
        ArtifactFilter.Slides,
    )

/**
 * My Artifacts (owner decision 1 Jan 2027): everything the agents made, as big cards under one row of
 * kinds. It opens from its card on the Memory tab and has no dock. The cards open, hold and swipe as
 * they do on the Canvases tab, because [ArtifactsScreen] gives both their actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MyArtifactsPage(
    uiState: ArtifactsTabState,
    snackbarHostState: SnackbarHostState,
    listState: LazyListState,
    onBack: () -> Unit,
    onFilterChange: (ArtifactFilter) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
    onLoadMore: () -> Unit,
    onRetryLoadMore: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    /** Each takes the canvas's id. */
    onOpen: (String) -> Unit,
    onLongPress: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val gutter = Modifier.padding(horizontal = spacing.gutter)
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = modifier.testTag("my_artifacts"),
        containerColor = teamilyPalette().listCanvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { DuaSubScreenTopBar(title = stringResource(R.string.my_artifacts_title), onBack = onBack) },
    ) { inner ->
        Column(
            modifier = Modifier.fillMaxSize().padding(inner),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier =
                    Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .then(gutter)
                        .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                MyArtifactsKinds.forEach { kind ->
                    val label = stringResource(kind.labelRes)
                    SpaceFilterPill(
                        label = label,
                        contentDescription = stringResource(R.string.artifacts_filter_chip_cd, label),
                        selected = kind == uiState.filter,
                        onClick = { onFilterChange(kind) },
                    )
                }
            }
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().weight(1f),
            ) {
                val state = uiState.loadState
                val visible = uiState.visibleArtifacts
                when {
                    state is ArtifactsUiState.Error -> {
                        ScrollableCentered {
                            ArtifactsError(
                                onRetry = onRetry,
                                retryable = state.retryable,
                                onSignIn = onSignIn,
                                ownerOnly = state.ownerOnly,
                                modifier = gutter,
                            )
                        }
                    }

                    // The server is still looking: an empty page now would be a guess.
                    state is ArtifactsUiState.Loading || (visible.isEmpty() && uiState.isRefreshing) -> {
                        SpaceListSkeleton(modifier = Modifier.fillMaxSize())
                    }

                    visible.isEmpty() -> {
                        ScrollableCentered {
                            val all = uiState.filter == ArtifactFilter.All
                            DuaEmptyState(
                                title = stringResource(R.string.my_artifacts_empty_title),
                                body =
                                    if (all) {
                                        stringResource(R.string.my_artifacts_empty_body)
                                    } else {
                                        stringResource(
                                            R.string.artifacts_no_match_type,
                                            stringResource(uiState.filter.labelRes),
                                        )
                                    },
                                modifier = gutter,
                                actionLabel = if (all) null else stringResource(R.string.my_artifacts_show_all),
                                onAction = { onFilterChange(ArtifactFilter.All) },
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = spacing.gutter,
                                    end = spacing.gutter,
                                    top = spacing.smd,
                                    bottom =
                                        spacing.xxl +
                                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                                ),
                            verticalArrangement = Arrangement.spacedBy(spacing.s12),
                        ) {
                            items(visible, key = { it.id }) { artifact ->
                                SpaceSwipeToDeleteBox(onSwipeDelete = { onDelete(artifact.id) }) {
                                    ArtifactCard(
                                        artifact = artifact,
                                        bookmarked = artifact.id in uiState.bookmarkedIds,
                                        onToggleBookmark = { onToggleBookmark(artifact.id) },
                                        onOpen = { onOpen(artifact.id) },
                                        onLongPress = { onLongPress(artifact.id) },
                                    )
                                }
                            }
                            item(key = "my_artifacts_paging_footer") {
                                SpacePagingFooter(
                                    paging = uiState.paging,
                                    loadedCount = uiState.artifacts.size,
                                    onLoadMore = onLoadMore,
                                    onRetry = onRetryLoadMore,
                                    errorText = stringResource(R.string.artifacts_load_more_failed),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
