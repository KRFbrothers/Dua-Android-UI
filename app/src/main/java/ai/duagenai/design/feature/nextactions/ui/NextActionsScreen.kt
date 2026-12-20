package ai.duagenai.design.feature.nextactions.ui

import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilySerifFontFamily
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaIconButton
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview

/**
 * Next Actions: All / Due Today / Agent Tasks chips over
 * Today and Upcoming cards of checkbox rows. Checking and filtering are local
 * state; [onAdd] asks Dua for a new task. [isSample] shows the "Sample" pill.
 */
@Composable
fun NextActionsScreen(
    actions: List<NextAction>,
    modifier: Modifier = Modifier,
    isSample: Boolean = false,
    onBack: () -> Unit = {},
    onAdd: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    var filter by rememberSaveable { mutableStateOf(NextActionFilter.All) }
    val done = remember(actions) { actions.map { it.id to it.done }.toMutableStateMap() }
    val shown = actions.filter { it.matches(filter) }

    Column(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Dua-Duet `MemoryDetailHeader`: a 48dp Back circle, the title centred in the serif face.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = space.s12, vertical = space.smd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val backCd = stringResource(R.string.back)
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = scheme.background,
                modifier = Modifier
                    .size(LocalDuaGenAISizes.current.touchTarget)
                    .testTag("next_actions_back")
                    .semantics { contentDescription = backCd },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = scheme.onSurface)
                }
            }
            Text(
                stringResource(R.string.next_actions_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = TeamilySerifFontFamily,
                    fontWeight = FontWeight.Medium,
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = space.smd)
                    .semantics { heading() },
            )
            DuaIconButton(
                onClick = onAdd,
                contentDescription = stringResource(R.string.next_actions_add),
                primary = true,
                modifier = Modifier.testTag("next_actions_add"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
            }
        }
        DuaDivider()

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = space.lg, vertical = space.lg),
            verticalArrangement = Arrangement.spacedBy(space.lg),
        ) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(space.smd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NextActionFilter.entries.forEach { option ->
                    DuaChip(
                        label = stringResource(
                            when (option) {
                                NextActionFilter.All -> R.string.next_actions_filter_all
                                NextActionFilter.DueToday -> R.string.next_actions_filter_today
                                NextActionFilter.AgentTasks -> R.string.next_actions_filter_agent
                            },
                        ),
                        selected = filter == option,
                        onClick = { filter = option },
                        role = Role.RadioButton,
                    )
                }
                if (isSample) {
                    Box(
                        Modifier
                            .background(scheme.primaryContainer, CircleShape)
                            .padding(horizontal = space.smd, vertical = space.xxs),
                    ) {
                        Text(
                            stringResource(R.string.next_actions_sample),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onPrimaryContainer,
                        )
                    }
                }
            }

            NextActionDue.entries.forEach { due ->
                val rows = shown.filter { it.due == due }
                if (rows.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(space.smd)) {
                        Text(
                            stringResource(
                                if (due == NextActionDue.Today) R.string.next_actions_today else R.string.next_actions_upcoming,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = space.xs),
                        )
                        // Dua-Duet `NextActionsDetailScreen`: one muted card per action.
                        rows.forEach { action ->
                            ActionRow(
                                action = action,
                                checked = done[action.id] == true,
                                onCheckedChange = { done[action.id] = it },
                            )
                        }
                    }
                }
            }
            if (shown.isEmpty()) {
                // Dua-Duet `MemoryDetailEmptyCard`: "All caught up".
                Surface(
                    shape = TeamilyShapes.lg,
                    color = scheme.surfaceVariant,
                    border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, teamilyPalette().border),
                    modifier = Modifier.fillMaxWidth().testTag("next_actions_empty"),
                ) {
                    Column(
                        Modifier.padding(horizontal = space.s20, vertical = space.xxl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(space.smd),
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(LocalDuaGenAISizes.current.iconXl),
                        )
                        Text(
                            stringResource(R.string.next_actions_caught_up),
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            stringResource(R.string.next_actions_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(action: NextAction, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    val shape = MaterialTheme.shapes.large
    // Dua-Duet `NextActionsDetailScreen` row: a muted card, a circle or tick, the title
    // (struck through when done) and the grey line under it.
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = LocalDuaGenAISizes.current.touchTarget)
            .clip(shape)
            .background(scheme.surfaceVariant, shape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(space.s14)
            .testTag("next_action_${action.id}"),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(space.s12),
    ) {
        Icon(
            if (checked) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (checked) scheme.onSurfaceVariant else teamilyPalette().accentText,
            modifier = Modifier.padding(top = space.xxs).size(LocalDuaGenAISizes.current.iconBase),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(space.xs)) {
            Text(
                action.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (checked) scheme.onSurfaceVariant else scheme.onSurface,
                textDecoration = if (checked) TextDecoration.LineThrough else null,
            )
            Text(
                action.source,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NextActionsScreenPreview() {
    DuaGenAITheme(darkTheme = false) {
        NextActionsScreen(actions = sampleNextActions, isSample = true)
    }
}
