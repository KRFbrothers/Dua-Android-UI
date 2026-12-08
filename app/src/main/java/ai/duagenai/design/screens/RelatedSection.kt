package ai.duagenai.design.screens

import androidx.compose.ui.res.stringResource
import ai.duagenai.design.R
import ai.duagenai.design.data.ArtifactItem
import ai.duagenai.design.data.MemoryItem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing

/* ============================================================================
 *  The related-items section — ONE renderer, used by BOTH screens
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  "Related memories" under an artifact and "Related artifacts" under a memory
 *  are the same surface with different nouns. Writing it twice would let the
 *  two drift (one gets an empty state, the other does not; one is tappable, the
 *  other is not). So the renderer is written once here and both screens call it.
 *
 *  The MAPPING is not here — that is [RelatedItems], a pure function. This file
 *  only draws what [RelatedItems] returned, so the relationship has exactly one
 *  definition and exactly one presentation.
 *
 *  THE EMPTY STATE IS EXPLICIT
 *  ---------------------------
 *  When nothing is related, the section still renders — with a line that says so
 *  — rather than vanishing. A section that silently disappears reads as a bug;
 *  a line that says "no related memories" reads as an answer.
 * ==========================================================================*/

/**
 * One related item, as the section needs it: an id, a title, and a subtitle.
 *
 * Deliberately not [ArtifactItem] or [MemoryItem]: the section is symmetric, and
 * a shared shape is what lets one renderer serve both directions.
 */
data class RelatedRow(
    val id: String,
    val title: String,
    val subtitle: String,
)

/**
 * The related-items section.
 *
 * @param title the section heading, e.g. "Related memories".
 * @param rows what [RelatedItems] returned, already mapped to [RelatedRow].
 * @param emptyText what to say when [rows] is empty. Never blank.
 * @param onOpen called with the tapped row's id — the caller opens that item's
 *   detail, the SAME detail the item's own screen opens.
 */
@Composable
fun RelatedSection(
    title: String,
    rows: List<RelatedRow>,
    emptyText: String,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(spacing.sm))
        Text(
            text = title,
            style = DuaGenAITextStyles.eyebrow,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { contentDescription = title },
        )
        Spacer(Modifier.height(spacing.xs))

        if (rows.isEmpty()) {
            // The explicit empty state. It is a real line of text, not a gap.
            Text(
                text = emptyText,
                style = DuaGenAITextStyles.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = emptyText },
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                rows.forEach { row ->
                    RelatedRowItem(row = row, onOpen = { onOpen(row.id) })
                }
            }
        }
    }
}

/** One tappable related row. */
@Composable
private fun RelatedRowItem(row: RelatedRow, onOpen: () -> Unit) {
    val relatedCd = stringResource(R.string.space_related_cd, row.title)
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(vertical = spacing.xs, horizontal = spacing.xxs)
            .semantics { contentDescription = relatedCd },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.title,
                style = DuaGenAITextStyles.rowTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.subtitle.isNotBlank()) {
                Text(
                    text = row.subtitle,
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(spacing.sm))
        Text(
            text = stringResource(R.string.space_related_open),
            style = DuaGenAITextStyles.button,
            color = DuaGenAITheme.colors.onBrandSoft,
        )
    }
}

/**
 * Maps memories to the section's rows.
 *
 * Kept next to the renderer so both screens map identically; the RELATIONSHIP
 * itself still comes from [RelatedItems].
 */
fun memoryRows(memories: List<MemoryItem>): List<RelatedRow> =
    memories.map { RelatedRow(id = it.id, title = it.title, subtitle = it.category) }

/** Maps artifacts to the section's rows. */
fun artifactRows(artifacts: List<ArtifactItem>): List<RelatedRow> =
    artifacts.map { RelatedRow(id = it.id, title = it.title, subtitle = it.type) }
