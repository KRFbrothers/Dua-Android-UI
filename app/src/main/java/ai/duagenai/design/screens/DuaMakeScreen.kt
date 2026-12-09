package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaTopBarCircle
import ai.duagenai.design.data.ArtifactItem
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** One starter template on the Make screen: its title, one line about it, and the chat prompt it opens. */
data class MakeTemplate(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
    @StringRes val promptRes: Int,
)

val MakeTemplates = listOf(
    MakeTemplate("weekly_plan", R.string.make_template_weekly_title, R.string.make_template_weekly_body, R.string.make_template_weekly_prompt),
    MakeTemplate("meeting_brief", R.string.make_template_meeting_title, R.string.make_template_meeting_body, R.string.make_template_meeting_prompt),
    MakeTemplate("trip_itinerary", R.string.make_template_trip_title, R.string.make_template_trip_body, R.string.make_template_trip_prompt),
)

/**
 * Dua Warm MakeScreen: Back circle and title, one two-column grid that holds the Templates header, a
 * row of template cards, the Artifacts header and the artifact cards, and a + button for a new artifact.
 * Stateless: the caller supplies the artifacts and what each tap does.
 */
@Composable
fun DuaMakeScreen(
    artifacts: List<ArtifactItem>,
    onBack: () -> Unit,
    onTemplate: (MakeTemplate) -> Unit,
    onArtifact: (ArtifactItem) -> Unit,
    onNewArtifact: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(scheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                DuaTopBarCircle(
                    onClick = onBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.align(Alignment.CenterStart),
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = scheme.onSurface) }
                Text(
                    stringResource(R.string.make_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onBackground,
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize().testTag("make_grid"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(R.string.make_templates), style = MaterialTheme.typography.titleLarge, color = scheme.onBackground)
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(MakeTemplates, key = { it.id }) { template -> TemplateCard(template, onClick = { onTemplate(template) }) }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(R.string.make_artifacts),
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onBackground,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (artifacts.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(stringResource(R.string.make_artifacts_empty), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    }
                } else {
                    items(artifacts, key = { it.id }) { artifact -> MakeArtifactCard(artifact, onClick = { onArtifact(artifact) }) }
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(16.dp)
                .size(56.dp)
                .clip(CircleShape)
                .background(scheme.primary)
                .clickable(role = Role.Button, onClick = onNewArtifact)
                .testTag("make_new_artifact"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = stringResource(R.string.make_new_artifact_cd),
                tint = scheme.onPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun TemplateCard(template: MakeTemplate, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val title = stringResource(template.titleRes)
    DuaCard(Modifier.width(220.dp), onClick = onClick) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(24.dp))
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.make_template_use_cd, title), tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(template.bodyRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MakeArtifactCard(artifact: ArtifactItem, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    DuaCard(Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp), onClick = onClick) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(artifact.title, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (artifact.preview.isNotBlank()) {
                Text(artifact.preview, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
