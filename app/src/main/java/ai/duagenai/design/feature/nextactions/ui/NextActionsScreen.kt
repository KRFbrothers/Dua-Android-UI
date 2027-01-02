package ai.duagenai.design.feature.nextactions.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.NextAction
import ai.duagenai.design.core.model.NextActionDue
import ai.duagenai.design.core.model.NextActionFilter
import ai.duagenai.design.core.model.matches
import ai.duagenai.design.core.model.sampleNextActions
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.core.ui.ListLoadStatus
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Next Actions: All / Due Today / Agent Tasks chips over
 * Today and Upcoming cards of checkbox rows. Checking and filtering are local
 * state; [onAdd] asks Dua for a new task. [isSample] shows the "Sample" pill.
 * Until [load] is Loaded the loading or error state shows, never "All caught up".
 */
@Composable
fun NextActionsScreen(
    actions: List<NextAction>,
    modifier: Modifier = Modifier,
    isSample: Boolean = false,
    load: ListLoad = ListLoad.Loaded,
    onRetry: () -> Unit = {},
    onSignIn: () -> Unit = {},
    onBack: () -> Unit = {},
    onAdd: () -> Unit = {},
    /** Saves a tick; the last argument is called when that ends, with the reason if it failed. */
    onDoneChange: (NextAction, Boolean, (String?) -> Unit) -> Unit = { _, _, _ -> },
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    var filter by rememberSaveable { mutableStateOf(NextActionFilter.All) }
    // A tick shows at once and is kept here until its save ends; then the row shows what is stored.
    val pending = remember { mutableStateMapOf<String, Boolean>() }
    val snackbar = remember { SnackbarHostState() }
    val coroutines = rememberCoroutineScope()
    val shown = actions.filter { it.matches(filter) }

    Box(modifier.fillMaxSize().background(scheme.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // A 48dp Back circle, the title beside it and the green "+".
            Row(
                Modifier.fillMaxWidth().padding(horizontal = space.lg, vertical = space.smd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaIconButton(
                    onClick = onBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.testTag("next_actions_back"),
                ) {
                    Icon(
                        DuaIcons.ArrowLeft,
                        contentDescription = null,
                        modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
                    )
                }
                Text(
                    stringResource(R.string.next_actions_title),
                    style = DuaGenAITextStyles.innerTitle,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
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
                    Icon(DuaIcons.Plus, contentDescription = null)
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
                            label =
                                stringResource(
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
                                    if (due ==
                                        NextActionDue.Today
                                    ) {
                                        R.string.next_actions_today
                                    } else {
                                        R.string.next_actions_upcoming
                                    },
                                ).uppercase(),
                                style = DuaGenAITextStyles.eyebrow,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = space.xs),
                            )
                            // One card per group, its actions split by hairlines.
                            Surface(
                                shape = TeamilyShapes.card,
                                color = teamilyPalette().cardFill,
                                border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, teamilyPalette().border),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column {
                                    rows.forEachIndexed { index, action ->
                                        if (index > 0) DuaDivider(Modifier.padding(start = ACTION_TEXT_INSET))
                                        ActionRow(
                                            action = action,
                                            checked = pending[action.id] ?: action.done,
                                            onCheckedChange = { checked ->
                                                pending[action.id] = checked
                                                onDoneChange(action, checked) { error ->
                                                    // A newer tap on this row is still being saved: leave it.
                                                    if (pending[action.id] == checked) pending.remove(action.id)
                                                    if (error !=
                                                        null
                                                    ) {
                                                        coroutines.launch { snackbar.showSnackbar(error) }
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                ListLoadStatus(
                    load = load,
                    loadingText = stringResource(R.string.next_actions_loading),
                    retryContentDescription = stringResource(R.string.next_actions_retry_cd),
                    onRetry = onRetry,
                    onSignIn = onSignIn,
                    tag = "next_actions",
                )
                if (shown.isEmpty() && load == ListLoad.Loaded) {
                    // Dua-Duet `MemoryDetailEmptyCard`: "All caught up".
                    Surface(
                        shape = TeamilyShapes.lg,
                        color = teamilyPalette().cardFill,
                        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, teamilyPalette().border),
                        modifier = Modifier.fillMaxWidth().testTag("next_actions_empty"),
                    ) {
                        Column(
                            Modifier.padding(horizontal = space.s20, vertical = space.xxl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(space.smd),
                        ) {
                            Icon(
                                DuaIcons.CheckCircle2,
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
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(space.lg))
    }
}

/** Where a row's text starts, so the hairline between rows lines up with it. */
private val ACTION_TEXT_INSET = 48.dp

@Composable
private fun ActionRow(
    action: NextAction,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    // A circle or tick, the title (struck through when done) and the grey line under it.
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = LocalDuaGenAISizes.current.touchTarget)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(horizontal = space.lg, vertical = space.s14)
            .testTag("next_action_${action.id}"),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(space.s12),
    ) {
        Icon(
            if (checked) DuaIcons.CheckCircle2 else DuaIcons.Circle,
            contentDescription = null,
            tint = if (checked) scheme.onSurfaceVariant else teamilyPalette().accentText,
            modifier = Modifier.padding(top = space.xxs).size(LocalDuaGenAISizes.current.iconBase),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(space.xs)) {
            Text(
                action.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (checked) scheme.onSurfaceVariant else scheme.onSurface,
                textDecoration = if (checked) TextDecoration.LineThrough else null,
            )
            Text(
                action.source,
                style = MaterialTheme.typography.bodySmall,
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
