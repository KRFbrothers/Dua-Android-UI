package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.duaFieldColors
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** What a search result is: a chat, an agent or a Space artifact. */
enum class SearchKind { Chat, Agent, Space }

/** The scope chips above the results. */
enum class SearchScope { All, Chats, Agents, Space }

/** One row the Search screen can show. [meta] is the grey line under the title. */
data class SearchResult(
    val id: String,
    val kind: SearchKind,
    val title: String,
    val meta: String = "",
)

/** True when this result is in [scope] and its title or meta contains [query]. */
internal fun SearchResult.matches(query: String, scope: SearchScope): Boolean {
    val inScope = when (scope) {
        SearchScope.All -> true
        SearchScope.Chats -> kind == SearchKind.Chat
        SearchScope.Agents -> kind == SearchKind.Agent
        SearchScope.Space -> kind == SearchKind.Space
    }
    val q = query.trim()
    return inScope && (q.isEmpty() || title.contains(q, ignoreCase = true) || meta.contains(q, ignoreCase = true))
}

/** The quick commands card's rows. */
enum class SearchCommand { NewChat, VoiceLive, CreateAgent }

/**
 * Search (Stitch "Search"): a search field, All / Chats / Agents / Space chips,
 * a Quick Commands card and the matching results. Filtering is local over
 * [results], which the caller builds from chats, agents and Space artifacts.
 */
@Composable
fun SearchScreen(
    results: List<SearchResult>,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onCommand: (SearchCommand) -> Unit = {},
    onOpen: (SearchResult) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    var query by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableStateOf(SearchScope.All) }
    val shown = results.filter { it.matches(query, scope) }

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
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                shape = CircleShape,
                colors = duaFieldColors(),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = space.md)
                    .testTag("search_field"),
            )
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
            ) {
                SearchScope.entries.forEach { option ->
                    DuaChip(
                        label = stringResource(
                            when (option) {
                                SearchScope.All -> R.string.search_scope_all
                                SearchScope.Chats -> R.string.search_scope_chats
                                SearchScope.Agents -> R.string.search_scope_agents
                                SearchScope.Space -> R.string.search_scope_space
                            },
                        ),
                        selected = scope == option,
                        onClick = { scope = option },
                        role = Role.RadioButton,
                    )
                }
            }

            if (query.isBlank()) {
                SearchSection(stringResource(R.string.search_quick_commands)) {
                    SearchCommand.entries.forEachIndexed { index, command ->
                        if (index > 0) HorizontalDivider(color = scheme.outline)
                        val (icon, label, shortcut) = when (command) {
                            SearchCommand.NewChat -> Triple(Icons.Outlined.ChatBubbleOutline, R.string.search_cmd_new_chat, "/chat")
                            SearchCommand.VoiceLive -> Triple(Icons.Outlined.Mic, R.string.search_cmd_voice, "/voice")
                            SearchCommand.CreateAgent -> Triple(Icons.Outlined.PersonAdd, R.string.search_cmd_agent, "/agent")
                        }
                        SearchRow(
                            icon = icon,
                            title = stringResource(label),
                            accent = true,
                            trailing = shortcut,
                            onClick = { onCommand(command) },
                            modifier = Modifier.testTag("search_cmd_${command.name}"),
                        )
                    }
                }
            }

            SearchSection(
                stringResource(if (query.isBlank()) R.string.search_recent else R.string.search_results),
            ) {
                if (shown.isEmpty()) {
                    Text(
                        stringResource(R.string.search_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(space.lg).testTag("search_empty"),
                    )
                }
                shown.forEachIndexed { index, result ->
                    if (index > 0) HorizontalDivider(color = scheme.outline)
                    SearchRow(
                        icon = when (result.kind) {
                            SearchKind.Chat -> Icons.Outlined.ChatBubbleOutline
                            SearchKind.Agent -> Icons.Outlined.SmartToy
                            SearchKind.Space -> Icons.Outlined.Folder
                        },
                        title = result.title,
                        meta = result.meta,
                        onClick = { onOpen(result) },
                        modifier = Modifier.testTag("search_result_${result.kind.name}_${result.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSection(title: String, content: @Composable () -> Unit) {
    val space = LocalDuaGenAISpacing.current
    Column(verticalArrangement = Arrangement.spacedBy(space.smd)) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = space.xs),
        )
        DuaCard(Modifier.fillMaxWidth()) {
            Column { content() }
        }
    }
}

@Composable
private fun SearchRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    meta: String = "",
    accent: Boolean = false,
    trailing: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = space.md, vertical = space.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(if (accent) scheme.primaryContainer else scheme.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (accent) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = space.md)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Text(
                    meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = scheme.onSurfaceVariant,
            )
        } else {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchScreenPreview() {
    DuaGenAITheme(darkTheme = false) {
        SearchScreen(
            results = listOf(
                SearchResult("c1", SearchKind.Chat, "Roadmap planning", "Chat"),
                SearchResult("a1", SearchKind.Agent, "Dua AI", "Agent"),
                SearchResult("s1", SearchKind.Space, "Launch brief", "Space · document"),
            ),
        )
    }
}
