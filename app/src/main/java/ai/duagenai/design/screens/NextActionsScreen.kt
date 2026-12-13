package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.ui.DuaCard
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp

/** When a next action is due. */
enum class NextActionDue { Today, Upcoming }

/** One next action: what to do, its source line, when it is due, and who does it. */
data class NextAction(
    val id: String,
    val title: String,
    val source: String,
    val due: NextActionDue,
    val byAgent: Boolean,
    val done: Boolean = false,
)

/** The filter chips above the list. */
enum class NextActionFilter { All, DueToday, AgentTasks }

/** True when [action] passes [filter]. */
internal fun NextAction.matches(filter: NextActionFilter): Boolean = when (filter) {
    NextActionFilter.All -> true
    NextActionFilter.DueToday -> due == NextActionDue.Today
    NextActionFilter.AgentTasks -> byAgent
}

/**
 * The sample actions the Next Actions screen shows while there is no actions
 * API. The screen labels them "Sample", so they never pass for the user's own.
 */
val sampleNextActions = listOf(
    NextAction("n1", "Review release edge-case tests", "PR Triage · Due 5:00 PM", NextActionDue.Today, byAgent = true),
    NextAction("n2", "Approve the roadmap milestone draft", "Dua · Due Today", NextActionDue.Today, byAgent = false),
    NextAction("n3", "Audit dark mode contrast tokens", "Design Review · Tomorrow", NextActionDue.Upcoming, byAgent = true),
    NextAction("n4", "Sync repo indexing rules", "Agents · Completed", NextActionDue.Upcoming, byAgent = true, done = true),
)

/** Parses markdown bullets from `mem_next_actions` into [NextAction] rows. */
internal fun nextActionsFromMemoryBody(body: String, sourceLabel: String = "Memory"): List<NextAction> {
    if (body.isBlank()) return emptyList()
    val lines = body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    var index = 0
    var sectionDue: NextActionDue? = null
    val out = mutableListOf<NextAction>()
    for (line in lines) {
        if (line.startsWith("#")) {
            val heading = line.trimStart('#').trim().lowercase()
            sectionDue = when {
                heading.contains("upcoming") || heading.contains("later") || heading.contains("tomorrow") ->
                    NextActionDue.Upcoming
                heading.contains("today") -> NextActionDue.Today
                else -> sectionDue
            }
            continue
        }
        val cleaned = when {
            line.startsWith("- ") || line.startsWith("* ") -> line.drop(2).trim()
            line.matches(Regex("^\\d+[.)]\\s+.*")) -> line.replaceFirst(Regex("^\\d+[.)]\\s+"), "").trim()
            else -> continue
        }
        val done = cleaned.startsWith("[x]", ignoreCase = true)
        val rawText = cleaned
            .removePrefix("[x]").removePrefix("[X]").removePrefix("[ ]")
            .trim()
        val agentSuffix = when {
            rawText.endsWith("(Dua AI)", ignoreCase = true) -> rawText.length - "(Dua AI)".length
            rawText.endsWith("(agent)", ignoreCase = true) -> rawText.length - "(agent)".length
            else -> -1
        }
        val byAgent = agentSuffix >= 0
        val title = if (byAgent) rawText.substring(0, agentSuffix).trim() else rawText
        if (title.isNotEmpty()) {
            out += NextAction(
                id = "mem_na_$index",
                title = title,
                source = sourceLabel,
                due = sectionDue ?: if (index < 3) NextActionDue.Today else NextActionDue.Upcoming,
                byAgent = byAgent,
                done = done,
            )
            index++
        }
    }
    return out
}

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
        Row(
            Modifier.fillMaxWidth().padding(horizontal = space.lg, vertical = space.smd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
            Text(
                stringResource(R.string.next_actions_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f).padding(horizontal = space.md),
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

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = space.lg, vertical = space.xs),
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
                        DuaCard(Modifier.fillMaxWidth()) {
                            Column {
                                rows.forEachIndexed { index, action ->
                                    if (index > 0) DuaDivider()
                                    ActionRow(
                                        action = action,
                                        checked = done[action.id] == true,
                                        onCheckedChange = { done[action.id] = it },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (shown.isEmpty()) {
                Text(
                    stringResource(R.string.next_actions_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = space.xs),
                )
            }
        }
    }
}

@Composable
private fun ActionRow(action: NextAction, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(horizontal = space.md, vertical = space.smd)
            .testTag("next_action_${action.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(Modifier.weight(1f).padding(start = space.md)) {
            Text(
                action.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (checked) scheme.onSurfaceVariant else scheme.onSurface,
                textDecoration = if (checked) TextDecoration.LineThrough else null,
            )
            Text(
                action.source,
                style = MaterialTheme.typography.labelMedium,
                color = if (action.due == NextActionDue.Today && !checked) scheme.primary else scheme.onSurfaceVariant,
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
