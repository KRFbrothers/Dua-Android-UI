package ai.duagenai.design.feature.agentcatalog.ui

import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.R
import androidx.activity.compose.BackHandler
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.core.ui.DuaSwitchRow
import ai.duagenai.design.core.ui.DuaProfileCard
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.data.TEAM_TITLE_MAX
import ai.duagenai.design.core.model.TeamCreateRequest
import ai.duagenai.design.core.model.TeamTemplate
import ai.duagenai.design.core.data.WriteResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Group
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Surface
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.ui.res.pluralStringResource
import ai.duagenai.design.core.designsystem.TeamilyShapes
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.ui.AGENT_CATALOG_CATEGORIES
import ai.duagenai.design.core.ui.AgentCatalogErrorRow
import ai.duagenai.design.core.ui.AgentCatalogLoadingRow
import ai.duagenai.design.core.common.CreateAgentNameMaxChars

/* ============================================================================
 *  Agent Teams templates and Create Agent. The ready-made agent catalog
 *  screen was removed (owner, 19 Dec 2026, Dua-Duet audit); Create Agent and
 *  the Agent Teams sub-tab stay. All calls go through [AgentsRepository].
 * ==========================================================================*/

/**
 * What Create on the team pane sends, or null while Create must stay off: a name of 1 to
 * [TEAM_TITLE_MAX] characters (spaces collapsed) and a template whose agents are all still in the
 * catalog. The template's agents are sent as chosen by the template.
 */
internal fun teamCreateRequest(template: TeamTemplate, title: String): TeamCreateRequest? {
    val name = title.trim().replace(Regex("\\s+"), " ")
    if (name.isEmpty() || name.length > TEAM_TITLE_MAX) return null
    if (!template.creatable) return null
    return TeamCreateRequest(templateSlug = template.slug, title = name)
}

/** The label of a catalog category key, used by the team template cards. */
private fun agentCategoryLabelRes(category: String): Int = when (category) {
    "productivity" -> R.string.agent_category_productivity
    "engineering" -> R.string.agent_category_engineering
    "design" -> R.string.agent_category_design
    "content" -> R.string.agent_category_content
    "marketing" -> R.string.agent_category_marketing
    "sales" -> R.string.agent_category_sales
    "finance" -> R.string.agent_category_finance
    "research" -> R.string.agent_category_research
    "education" -> R.string.agent_category_education
    "support" -> R.string.agent_category_support
    "life" -> R.string.agent_category_life
    else -> R.string.agent_category_all
}

/**
 * A team template's category as the card shows it (before small capitals): the catalog's own
 * label for a known category ("engineering" is "Engineering"), otherwise the category as sent.
 */
@Composable
private fun teamCategoryLabel(category: String): String {
    val key = category.trim().lowercase()
    return if (key in AGENT_CATALOG_CATEGORIES && key != AGENT_CATALOG_CATEGORIES.first()) {
        stringResource(agentCategoryLabelRes(key))
    } else {
        category.trim()
    }
}

/** How many agent avatars a team card stacks before the "+N" circle. */
private const val TEAM_STACK_MAX = 4

/** True when [template] matches the search [query] by name, description, category or tag. */
internal fun teamTemplateMatches(template: TeamTemplate, query: String): Boolean {
    val needle = query.trim()
    if (needle.isEmpty()) return true
    return template.name.contains(needle, ignoreCase = true) ||
        template.description.contains(needle, ignoreCase = true) ||
        template.category.contains(needle, ignoreCase = true) ||
        template.tags.any { it.contains(needle, ignoreCase = true) }
}

/**
 * The Teams view: ready-made team templates as "Agent Teams" cards,
 * each with a Create pill. Shared by the Agents tab's Agent Teams sub-tab and
 * the catalog's Teams view. [query] filters the loaded templates.
 */
@Composable
internal fun TeamTemplatesList(
    repository: AgentsRepository,
    onCreate: (TeamTemplate) -> Unit,
    modifier: Modifier = Modifier,
    query: String = "",
    contentPadding: PaddingValues? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val loadFailed = stringResource(R.string.team_templates_load_failed)
    var templates by remember { mutableStateOf<List<TeamTemplate>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(repository, attempt) {
        error = null
        try {
            templates = repository.fetchTeamTemplates()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = (e as? ApiError)?.userMessage ?: loadFailed
        }
    }
    // Dua-Duet `DepartmentFilterStrip`: "All teams" and one pill per category.
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val categories = templates.orEmpty().map { it.category }.filter { it.isNotBlank() }.distinct()
    val shown = templates
        ?.filter { teamTemplateMatches(it, query) }
        ?.filter { category == null || it.category == category }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("team_templates_list"),
        contentPadding = contentPadding
            ?: PaddingValues(start = spacing.gutter, end = spacing.gutter, top = spacing.sm, bottom = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.s14),
    ) {
        if (error == null && categories.isNotEmpty()) {
            item(key = "team_category_strip") {
                TeamCategoryStrip(
                    categories = categories,
                    selected = category,
                    onSelect = { category = it },
                )
            }
        }
        when {
            error != null -> item { AgentCatalogErrorRow(error.orEmpty(), onRetry = { attempt++ }) }
            shown == null -> item { AgentCatalogLoadingRow() }
            shown.isEmpty() -> item {
                Text(
                    text = stringResource(R.string.team_templates_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(spacing.lg),
                )
            }
        }
        items(shown.orEmpty(), key = { it.slug }) { template ->
            TeamTemplateCard(template = template, onCreate = { onCreate(template) })
        }
    }
}

/**
 * Dua-Duet `DepartmentFilterStrip`: "All teams" then one capsule per template category, the
 * picked one in the Clay soft fill with a Clay ring. [selected] null means all.
 */
@Composable
private fun TeamCategoryStrip(categories: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("team_category_strip"),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
    ) {
        (listOf<String?>(null) + categories).forEach { option ->
            val picked = option == selected
            Surface(
                onClick = { onSelect(option) },
                shape = CircleShape,
                color = if (picked) palette.accentSoft else scheme.surface,
                border = BorderStroke(sizes.strokeThin, if (picked) scheme.primary else palette.border),
                modifier = Modifier
                    .heightIn(min = sizes.touchTarget)
                    .testTag("team_dept_chip_${option ?: "all"}")
                    .semantics {
                        role = Role.RadioButton
                        this.selected = picked
                    },
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = sizes.touchTarget)
                        .padding(horizontal = spacing.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (option == null) stringResource(R.string.team_category_all) else teamCategoryLabel(option).uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (picked) palette.accentText else scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * One team template card, as Dua-Duet `MultiAgentTeamCard`: a muted 22dp card with the
 * category in Clay small capitals over the name, a Create pill, two lines of description,
 * the avatar stack with an "N agents" pill that shows the team's agents in order, and the
 * template's tags as outlined pills.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamTemplateCard(template: TeamTemplate, onCreate: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val createCd = stringResource(R.string.team_create_cd, template.name)
    var rosterOpen by rememberSaveable(template.slug) { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = scheme.surfaceVariant,
        border = BorderStroke(sizes.strokeThin, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("team_template_card_${template.slug}"),
    ) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    if (template.category.isNotBlank()) {
                        Text(
                            text = teamCategoryLabel(template.category).uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accentText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("team_template_category_${template.slug}"),
                        )
                    }
                    Text(
                        text = template.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Duet's Create pill: outlined, a chat glyph and the label.
                Surface(
                    onClick = onCreate,
                    enabled = template.creatable,
                    shape = CircleShape,
                    color = scheme.surface,
                    border = BorderStroke(sizes.strokeThin, palette.border),
                    modifier = Modifier
                        .heightIn(min = sizes.touchTarget)
                        .testTag("team_create_${template.slug}")
                        .semantics { contentDescription = createCd },
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = sizes.touchTarget)
                            .padding(horizontal = spacing.lg),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        val ink = if (template.creatable) scheme.onSurface else scheme.onSurfaceVariant
                        Icon(Icons.Outlined.Forum, contentDescription = null, tint = ink, modifier = Modifier.size(sizes.iconBase))
                        Text(
                            stringResource(R.string.team_create),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ink,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (template.description.isNotBlank()) {
                Text(
                    text = template.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = if (rosterOpen) 5 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (template.agents.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { TeamAgentStack(template) }
                    val rosterCd = stringResource(if (rosterOpen) R.string.team_roster_hide_cd else R.string.team_roster_show_cd)
                    Surface(
                        onClick = { rosterOpen = !rosterOpen },
                        shape = CircleShape,
                        color = scheme.surface,
                        border = BorderStroke(sizes.strokeThin, palette.border),
                        modifier = Modifier
                            .heightIn(min = sizes.touchTarget)
                            .testTag("team_roster_toggle_${template.slug}")
                            .semantics { contentDescription = rosterCd },
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = sizes.touchTarget)
                                .padding(horizontal = spacing.s12),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Icon(Icons.Outlined.Group, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(sizes.iconBase))
                            Text(
                                pluralStringResource(R.plurals.team_roster_count, template.agents.size, template.agents.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                            )
                            Icon(
                                if (rosterOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(sizes.iconBase),
                            )
                        }
                    }
                }
            }
            if (template.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    template.tags.forEach { tag ->
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier
                                .border(sizes.strokeThin, palette.border, CircleShape)
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                        )
                    }
                }
            }
            // Duet's roster: the team's agents in order, numbered.
            if (rosterOpen) {
                Column(
                    modifier = Modifier.testTag("team_roster_${template.slug}"),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    DuaDivider()
                    Text(
                        stringResource(R.string.team_roster_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        template.agents.forEachIndexed { index, agent ->
                            Surface(
                                shape = TeamilyShapes.md,
                                color = scheme.surface,
                                border = BorderStroke(sizes.strokeThin, palette.border),
                            ) {
                                Text(
                                    text = stringResource(R.string.team_roster_item, index + 1, agent.name),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurface,
                                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                                )
                            }
                        }
                    }
                }
            }
            if (!template.creatable) {
                Text(
                    text = stringResource(R.string.team_agent_missing),
                    style = DuaGenAITextStyles.cardBody,
                    color = scheme.error,
                )
            }
        }
    }
}

/**
 * Overlapping agent avatars (at most [TEAM_STACK_MAX], then "+N"). Read by TalkBack
 * as one line naming the agents.
 */
@Composable
private fun TeamAgentStack(template: TeamTemplate) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val agents = template.agents
    val shown = agents.take(TEAM_STACK_MAX)
    val more = agents.size - shown.size
    val stackCd = stringResource(R.string.team_agents_cd, agents.size, agents.joinToString { it.name })
    Row(
        modifier = Modifier
            .semantics(mergeDescendants = true) { contentDescription = stackCd },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Each circle starts one avatar minus `smd` after the previous one, so
        // they overlap by 8dp; a 1dp `listCard` ring separates them.
        val step = sizes.iconXl - spacing.smd
        Box {
            shown.forEachIndexed { idx, agent ->
                Box(Modifier.padding(start = step * idx)) {
                    DuaAvatar(
                        seed = agent.slug,
                        size = sizes.iconXl,
                        modifier = Modifier.border(sizes.strokeThin, palette.listCard, CircleShape),
                    )
                }
            }
            if (more > 0) {
                Box(
                    modifier = Modifier
                        .padding(start = step * shown.size)
                        .size(sizes.iconXl)
                        .clip(CircleShape)
                        .background(palette.stackMore)
                        .border(sizes.strokeThin, palette.listCard, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.team_agents_more, more),
                        style = DuaGenAITextStyles.meta.copy(fontWeight = FontWeight.Bold),
                        color = palette.stackMoreInk,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * The Agents tab's Agent Teams sub-tab: [TeamTemplatesList] filtered by
 * [query], and Create opens [TeamCreatePane] full screen. A team made there
 * opens its chat through [onOpenChat].
 */
@Composable
fun AgentTeamsPane(
    repository: AgentsRepository,
    query: String,
    onOpenChat: (chatId: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues? = null,
) {
    var createFor by remember { mutableStateOf<TeamTemplate?>(null) }
    TeamTemplatesList(
        repository = repository,
        onCreate = { createFor = it },
        modifier = modifier,
        query = query,
        contentPadding = contentPadding,
    )
    createFor?.let { template ->
        Dialog(
            onDismissRequest = { createFor = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            TeamCreatePane(
                template = template,
                repository = repository,
                onBack = { createFor = null },
                onCreated = { id, title ->
                    createFor = null
                    onOpenChat(id, title)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Creating a team from a template: its name (prefilled) and its agents. It replaces the catalog
 * in the same window (not a dialog); Back closes it. The creator pays for the team's AI replies,
 * so there is no payment choice here.
 */
@Composable
internal fun TeamCreatePane(
    template: TeamTemplate,
    repository: AgentsRepository,
    onBack: () -> Unit,
    onCreated: (chatId: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val failed = stringResource(R.string.team_create_failed)
    var title by rememberSaveable(template.slug) { mutableStateOf(template.name) }
    var creating by remember { mutableStateOf(false) }
    val request = teamCreateRequest(template, title)

    BackHandler(onBack = onBack)

    Scaffold(
        modifier = modifier.testTag("team_create_pane"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.sm, end = spacing.gutter),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.team_create_back_cd),
                    )
                }
                Text(
                    text = stringResource(R.string.team_create_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                DuaButton(
                    onClick = {
                        val send = request ?: return@DuaButton
                        creating = true
                        scope.launch {
                            val (team, result) = repository.createTeam(send)
                            creating = false
                            if (team != null) {
                                onCreated(team.conversationId, team.title.ifBlank { send.title.orEmpty() })
                            } else {
                                snackbar.showSnackbar((result as? WriteResult.Failure)?.message ?: failed)
                            }
                        }
                    },
                    enabled = request != null && !creating,
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("team_create_submit"),
                ) {
                    if (creating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.team_create), maxLines = 1)
                    }
                }
            }
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = spacing.gutter, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            DuaTextField(
                value = title,
                onValueChange = { title = it.take(TEAM_TITLE_MAX) },
                singleLine = true,
                label = { Text(stringResource(R.string.team_create_name_label)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("team_create_name"),
            )
            Text(
                text = stringResource(R.string.team_create_agents_heading),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            template.agents.forEach { agent ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DuaAvatar(seed = agent.name, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(agent.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Text(
                text = stringResource(R.string.team_create_billing_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Create Agent. The avatar is made from the name (the Avatar editor was deleted, owner 20 Dec 2026,
 * Dua-Duet audit group B), so no avatar is sent and the server keeps its default.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAgentScreen(
    modifier: Modifier = Modifier,
    onCreate: (name: String, avatar: String?, description: String, prompt: String) -> Unit =
        { _, _, _, _ -> },
    onCancel: () -> Unit = {},
    /** Non-null shows "describe it in one line" and writes the agent's prompt with [name] and the description. */
    onGeneratePrompt: (suspend (description: String, name: String) -> String)? = null,
    /**
     * Non-null shows the "Team agent" switch (only the Dua AI owner may make
     * one). With the switch on, Create calls this instead of [onCreate].
     */
    onCreateTeam: ((name: String, avatar: String?, description: String, prompt: String) -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var prompt by rememberSaveable { mutableStateOf("") }
    var team by rememberSaveable { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }
    var generateFailed by remember { mutableStateOf(false) }
    val generateScope = rememberCoroutineScope()
    val canCreate = name.trim().isNotEmpty()

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.create_agent_title),
                onBack = onCancel,
                backContentDescription = stringResource(R.string.close),
                backIcon = Icons.Outlined.Close,
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                DuaDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter, vertical = spacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.sizeIn(minHeight = MinTouchTarget),
                    ) {
                        Text(
                            text = stringResource(R.string.look_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DuaButton(
                        onClick = {
                            val create = onCreateTeam?.takeIf { team } ?: onCreate
                            create(name.trim(), null, description.trim(), prompt.trim())
                        },
                        enabled = canCreate,
                        modifier = Modifier
                            .widthIn(min = 140.dp, max = 240.dp)
                            .sizeIn(minHeight = MinTouchTarget),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(spacing.xs))
                        Text(stringResource(R.string.create_agent_action), style = DuaGenAITextStyles.button)
                    }
                }
            }
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DuaAvatar(
                size = 96.dp,
                seed = name.trim().ifEmpty { "new-agent" },
                avatar = null,
                contentDescription = stringResource(R.string.create_agent_avatar_cd),
                modifier = Modifier
                    .clip(CircleShape)
                    .testTag("create_agent_avatar"),
            )
            Spacer(Modifier.height(spacing.md))

            DuaProfileCard {
                Text(
                    text = stringResource(R.string.create_agent_name_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                DuaTextField(
                    value = name,
                    onValueChange = { name = it.replace('\n', ' ').take(CreateAgentNameMaxChars) },
                    modifier = Modifier.fillMaxWidth().testTag("create_agent_name"),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.create_agent_name_hint)) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                )

                if (onGeneratePrompt != null) {
                    Spacer(Modifier.height(spacing.md))
                    DuaTextField(
                        value = description,
                        onValueChange = {
                            description = it.take(500)
                            if (generateFailed) generateFailed = false
                        },
                        modifier = Modifier.fillMaxWidth().testTag("create_agent_describe"),
                        minLines = 2,
                        placeholder = { Text(stringResource(R.string.create_agent_describe_label)) },
                    )
                    Spacer(Modifier.height(spacing.xs))
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = {
                            generating = true
                            generateFailed = false
                            generateScope.launch {
                                try {
                                    prompt = onGeneratePrompt(description.trim(), name.trim())
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    generateFailed = true
                                } finally {
                                    generating = false
                                }
                            }
                        },
                        enabled = description.isNotBlank() && !generating,
                        modifier = Modifier.sizeIn(minHeight = MinTouchTarget).testTag("create_agent_generate"),
                    ) {
                        Text(
                            stringResource(if (generating) R.string.create_agent_generating else R.string.create_agent_generate),
                            style = DuaGenAITextStyles.button,
                        )
                    }
                    if (generateFailed) {
                        Text(
                            text = stringResource(R.string.create_agent_generate_failed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("create_agent_generate_failed"),
                        )
                    }
                    if (prompt.isNotEmpty()) {
                        Spacer(Modifier.height(spacing.xs))
                        DuaTextField(
                            value = prompt,
                            onValueChange = { prompt = it.take(8000) },
                            modifier = Modifier.fillMaxWidth().testTag("create_agent_prompt"),
                            minLines = 4,
                            label = { Text(stringResource(R.string.create_agent_prompt_label)) },
                        )
                    }
                }
            }

            if (onCreateTeam != null) {
                Spacer(Modifier.height(spacing.md))
                DuaProfileCard {
                    DuaSwitchRow(
                        title = stringResource(R.string.create_agent_team_title),
                        summary = stringResource(R.string.create_agent_team_summary),
                        checked = team,
                        onCheckedChange = { team = it },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.testTag("create_agent_team"),
                    )
                }
            }
        }
    }
}

@Preview(name = "Create Agent — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CreateAgentLight() = DuaGenAITheme(darkTheme = false) { CreateAgentScreen() }

@Preview(name = "Create Agent — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CreateAgentDark() = DuaGenAITheme(darkTheme = true) { CreateAgentScreen() }
