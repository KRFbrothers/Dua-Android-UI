package ai.duagenai.design.feature.make.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.core.ui.ListLoadStatus
import ai.duagenai.design.core.ui.MakeTemplate
import ai.duagenai.design.core.ui.MakeTemplates
import ai.duagenai.design.core.ui.pastGutter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Dua Warm MakeScreen: Back circle and title, one two-column grid that holds the Templates header, a
 * row of template cards, the Artifacts header and the artifact cards, and a + button for a new artifact.
 * Stateless: the caller supplies the artifacts and what each tap does. The templates stay while
 * [load] is loading or failed; [filtered] says a Space search or filter narrows [artifacts].
 */
@Composable
fun DuaMakeScreen(
    artifacts: List<ArtifactItem>,
    onBack: () -> Unit,
    onTemplate: (MakeTemplate) -> Unit,
    onArtifact: (ArtifactItem) -> Unit,
    onNewArtifact: () -> Unit,
    modifier: Modifier = Modifier,
    load: ListLoad = ListLoad.Loaded,
    filtered: Boolean = false,
    onRetry: () -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(scheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaIconButton(
                    onClick = onBack,
                    contentDescription = stringResource(R.string.back),
                ) {
                    Icon(
                        DuaIcons.ArrowLeft,
                        contentDescription = null,
                        tint = scheme.onSurface,
                        modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
                    )
                }
                Text(
                    stringResource(R.string.make_title),
                    style = DuaGenAITextStyles.innerTitle,
                    color = scheme.onBackground,
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                            .semantics { heading() },
                )
                DuaIconButton(
                    onClick = onNewArtifact,
                    contentDescription = stringResource(R.string.make_new_artifact_cd),
                    primary = true,
                    modifier = Modifier.testTag("make_new_artifact"),
                ) { Icon(DuaIcons.Plus, contentDescription = null) }
            }
            // The last row scrolls clear of the system bar.
            val barBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize().testTag("make_grid"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp + barBottom),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(R.string.make_templates),
                        style = DuaGenAITextStyles.innerTitle,
                        color = scheme.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(
                        modifier = Modifier.pastGutter(16.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(MakeTemplates, key = { it.id }) { template ->
                            TemplateCard(template, onClick = { onTemplate(template) })
                        }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(R.string.make_artifacts),
                        style = DuaGenAITextStyles.innerTitle,
                        color = scheme.onBackground,
                        modifier =
                            Modifier
                                .padding(top = 8.dp)
                                .semantics { heading() },
                    )
                }
                if (load != ListLoad.Loaded) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ListLoadStatus(
                            load = load,
                            loadingText = stringResource(R.string.make_artifacts_loading),
                            retryContentDescription = stringResource(R.string.make_artifacts_retry_cd),
                            onRetry = onRetry,
                            onSignIn = onSignIn,
                            tag = "make_artifacts",
                        )
                    }
                } else if (artifacts.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            stringResource(
                                if (filtered) R.string.make_artifacts_filtered else R.string.make_artifacts_empty,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(artifacts, key = { it.id }) { artifact ->
                        MakeArtifactCard(artifact, onClick = { onArtifact(artifact) })
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateCard(
    template: MakeTemplate,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val title = stringResource(template.titleRes)
    DuaCard(Modifier.width(220.dp), onClick = onClick) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Icon(
                    DuaIcons.Lightbulb,
                    contentDescription = null,
                    tint = teamilyPalette().accentText,
                    modifier = Modifier.size(24.dp),
                )
                Icon(
                    DuaIcons.Plus,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    title,
                    style = DuaGenAITextStyles.cardTitle,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(template.bodyRes),
                    style = DuaGenAITextStyles.filterChip,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MakeArtifactCard(
    artifact: ArtifactItem,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    DuaCard(Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp), onClick = onClick) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                artifact.title,
                style = DuaGenAITextStyles.pillLabel,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (artifact.preview.isNotBlank()) {
                Text(
                    artifact.preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
