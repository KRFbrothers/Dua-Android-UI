package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.artifactTime
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------------------
// 09  Artifacts (empty)
// ---------------------------------------------------------------------------

/** The type chips on an agent's artifacts folder, each with the backend `kind` it keeps. */
enum class AgentArtifactKind(
    val kind: String?,
) {
    All(null),
    Docs("document"),
    Code("code"),
    Web("website"),
    Images("image"),
}

/** True when [artifact] belongs under [filter]; an empty `kind` falls back to the type name. */
internal fun AgentArtifactKind.matches(artifact: ArtifactItem): Boolean {
    val wanted = kind ?: return true
    val actual = artifact.kind.ifBlank { artifact.type }.lowercase()
    return actual == wanted
}

/**
 * An agent's artifacts folder: a summary card,
 * type chips and the agent's files in one outlined card. [artifacts] null means
 * still loading; [loadError] shows a retry. [onNew] starts a chat to make one.
 */
@Composable
fun DuaAgentArtifactsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    agentName: String = DUA_AI_TITLE,
    artifacts: List<ArtifactItem>? = emptyList(),
    loadError: String? = null,
    onRetry: () -> Unit = {},
    onNew: () -> Unit = {},
    onOpen: (ArtifactItem) -> Unit = {},
    showTopBar: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    var filter by rememberSaveable { mutableStateOf(AgentArtifactKind.All) }
    val all = artifacts.orEmpty()
    val shown = all.filter { filter.matches(it) }
    Column(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .then(if (showTopBar) Modifier.statusBarsPadding() else Modifier)
            .navigationBarsPadding(),
    ) {
        if (showTopBar) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = space.lg, vertical = space.smd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back)) {
                    Icon(
                        DuaIcons.ArrowLeft,
                        contentDescription = null,
                        modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
                    )
                }
                Text(
                    stringResource(R.string.agent_artifacts_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(horizontal = space.md)
                            .semantics { heading() },
                )
                DuaIconButton(
                    onClick = onNew,
                    contentDescription = stringResource(R.string.agent_artifacts_new),
                    primary = true,
                    modifier = Modifier.testTag("agent_artifacts_new"),
                ) {
                    Icon(DuaIcons.Plus, contentDescription = null)
                }
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = space.lg, vertical = space.xs),
            verticalArrangement = Arrangement.spacedBy(space.lg),
        ) {
            DuaCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(space.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(space.md),
                ) {
                    Box(
                        Modifier.size(48.dp).background(scheme.primary, TeamilyShapes.md),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(DuaIcons.Package, contentDescription = null, tint = scheme.onPrimary)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(space.xs)) {
                        Text(
                            stringResource(R.string.agent_artifacts_subtitle),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                        )
                        Text(
                            pluralStringResource(R.plurals.agent_artifacts_count, all.size, all.size, agentName),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(space.smd),
            ) {
                AgentArtifactKind.entries.forEach { option ->
                    DuaChip(
                        label =
                            stringResource(
                                when (option) {
                                    AgentArtifactKind.All -> R.string.agent_artifacts_filter_all
                                    AgentArtifactKind.Docs -> R.string.agent_artifacts_filter_docs
                                    AgentArtifactKind.Code -> R.string.agent_artifacts_filter_code
                                    AgentArtifactKind.Web -> R.string.agent_artifacts_filter_web
                                    AgentArtifactKind.Images -> R.string.agent_artifacts_filter_images
                                },
                            ),
                        selected = filter == option,
                        onClick = { filter = option },
                        role = Role.RadioButton,
                    )
                }
            }
            Text(
                stringResource(R.string.agent_artifacts_files),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = space.xs),
            )
            when {
                loadError != null -> {
                    Column(verticalArrangement = Arrangement.spacedBy(space.smd)) {
                        Text(loadError, style = MaterialTheme.typography.bodyMedium, color = scheme.error)
                        DuaButton(onClick = onRetry, variant = DuaButtonVariant.Outline) {
                            Text(stringResource(R.string.agent_artifacts_retry))
                        }
                    }
                }

                artifacts == null -> {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        DuaLoadingIndicator(
                            contentDescription = stringResource(R.string.agent_artifacts_loading_cd),
                        )
                    }
                }

                shown.isEmpty() -> {
                    Text(
                        stringResource(R.string.agent_artifacts_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = space.xs),
                    )
                }

                else -> {
                    DuaCard(Modifier.fillMaxWidth()) {
                        Column {
                            shown.forEachIndexed { index, artifact ->
                                if (index > 0) DuaDivider()
                                AgentArtifactRow(artifact, onClick = { onOpen(artifact) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentArtifactRow(
    artifact: ArtifactItem,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    val isDoc = AgentArtifactKind.Docs.matches(artifact)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = space.md, vertical = space.smd)
            .testTag("agent_artifact_${artifact.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space.md),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(if (isDoc) scheme.primaryContainer else scheme.surfaceVariant, TeamilyShapes.md),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                when {
                    isDoc -> DuaIcons.FileText
                    AgentArtifactKind.Code.matches(artifact) -> DuaIcons.Code2
                    AgentArtifactKind.Web.matches(artifact) -> DuaIcons.Globe
                    AgentArtifactKind.Images.matches(artifact) -> DuaIcons.Image
                    else -> DuaIcons.Package
                },
                contentDescription = null,
                tint = if (isDoc) teamilyPalette().accentText else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                artifact.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val time = artifactTime(artifact)
            if (time.isNotBlank()) {
                Text(
                    time,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            DuaIcons.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
        )
    }
}
