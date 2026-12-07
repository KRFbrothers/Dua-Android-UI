@file:OptIn(
    kotlin.ExperimentalStdlibApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ai.duagenai.design.screens

import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.AgentTriggerItem
import ai.duagenai.design.feature.agents.AgentsSort
import ai.duagenai.design.feature.agents.AgentsTab
import ai.duagenai.design.data.AgentsUiState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.material3.HorizontalDivider
import ai.duagenai.design.R
import androidx.compose.ui.res.stringResource
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaCard

@Composable
fun AgentsScreen(
    modifier: Modifier = Modifier,
    agents: List<AgentItem> = emptyList(),
    /**
     * Load state for the roster. Null treats [agents] as already loaded, so
     * existing previews and tests keep working. The nav host passes the real
     * [AgentsUiState].
     */
    agentsState: AgentsUiState? = null,
    /** Retry a failed agents load. The host re-runs `load()`. */
    onRetry: () -> Unit = {},
    /** Sign-in path for a non-retryable (401/403) agents failure. */
    onSignIn: () -> Unit = {},
    /** Pull-to-refresh: the list stays visible while this is true. */
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onCreateAgent: () -> Unit = {},
    /** The app's bottom dock. The nav host passes the shared [HomeBottomNav]. */
    bottomBar: @Composable () -> Unit = {},
    /** Opens the agent's thread on the shared `chat/{chatId}?title=` route. */
    onOpenChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /**
     * Hoisted sub-tab / search / sort. Null keeps the local `rememberSaveable`
     * copies, so previews and existing callers stay unchanged.
     */
    selectedTab: AgentsTab? = null,
    onSelectTab: ((AgentsTab) -> Unit)? = null,
    query: String? = null,
    onQueryChange: ((String) -> Unit)? = null,
    sort: AgentsSort? = null,
    onSortChange: ((AgentsSort) -> Unit)? = null,
    visibleAgents: List<AgentItem>? = null,
    /** Non-null shows the "Browse ready-made agents" row that opens the agent catalog. */
    onBrowseCatalog: (() -> Unit)? = null,
    /** Non-null shows one agent's schedules in place of the tab; the callbacks below drive it. */
    automations: AgentAutomationsUi? = null,
    /** Non-null makes each agent in the Automations tab open its schedules. */
    onOpenAutomations: ((AgentItem) -> Unit)? = null,
    onCloseAutomations: () -> Unit = {},
    onSaveTrigger: (AgentTriggerItem?, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    onToggleTrigger: (AgentTriggerItem) -> Unit = {},
    onRunTrigger: (AgentTriggerItem) -> Unit = {},
    onDeleteTrigger: (AgentTriggerItem) -> Unit = {},
    /**
     * Non-null renders the Agent Teams sub-tab (team templates with Create)
     * for the current search query and list padding. Null keeps the empty
     * state, so previews and older callers stay unchanged.
     */
    teamsPane: (@Composable (query: String, contentPadding: PaddingValues) -> Unit)? = null,
    /**
     * Non-null (with [onOpenAutomations]) shows the Automations sub-tab:
     * My Automations, and the Work / Life starter templates.
     */
    myAutomations: MyAutomationsUi? = null,
    onLoadMyAutomations: () -> Unit = {},
    onToggleListedTrigger: (AgentTriggerItem) -> Unit = {},
    /** A starter template's prompt: opens a new schedule with it. */
    onStartTemplate: (String) -> Unit = {},
) {
    if (automations != null) {
        AgentAutomationsScreen(
            state = automations,
            onBack = onCloseAutomations,
            onSave = onSaveTrigger,
            onToggle = onToggleTrigger,
            onRun = onRunTrigger,
            onDelete = onDeleteTrigger,
            modifier = modifier,
        )
        return
    }
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val effectiveAgentsState = agentsState ?: AgentsUiState.Loaded(agents)
    val agents = (effectiveAgentsState as? AgentsUiState.Loaded)?.agents.orEmpty()

    var localTab by rememberSaveable { mutableStateOf(AgentsTab.Agents) }
    var localQuery by rememberSaveable { mutableStateOf("") }
    var localSort by rememberSaveable { mutableStateOf(AgentsSort.Newest) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    val selectedTabState = selectedTab ?: localTab
    val selectTab: (AgentsTab) -> Unit = onSelectTab ?: { localTab = it }
    val queryState = query ?: localQuery
    val changeQuery: (String) -> Unit = onQueryChange ?: { localQuery = it }
    val sortState = sort ?: localSort
    val changeSort: (AgentsSort) -> Unit = onSortChange ?: { localSort = it }

    val computedVisible = remember(agents, queryState, sortState) {
        val needle = queryState.trim()
        val matched = if (needle.isEmpty()) {
            agents
        } else {
            agents.filter { agent ->
                agent.name.contains(needle, ignoreCase = true) ||
                    agent.description.contains(needle, ignoreCase = true)
            }
        }
        when (sortState) {
            AgentsSort.Newest -> matched
            AgentsSort.Name -> matched.sortedBy { it.name.lowercase() }
        }
    }
    val visible = visibleAgents ?: computedVisible
    val listPadding = PaddingValues(
        start = spacing.lg,
        end = spacing.lg,
        top = spacing.lg,
        bottom = spacing.s108,
    )

    Scaffold(
        modifier = modifier,
        containerColor = palette.listCanvas,
        bottomBar = bottomBar,
        // The header applies its own `statusBarsPadding()`, so the Scaffold must
        // not add the system-bar inset a second time. IME (and the nav bar when
        // no dock is passed) are applied to the content below, not here.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { inner ->
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val bottomPadding = with(density) {
            agentsContentBottomPx(
                imeBottomPx = WindowInsets.ime.getBottom(this),
                navigationBarBottomPx = WindowInsets.navigationBars.getBottom(this),
                scaffoldInnerBottomPx = inner.calculateBottomPadding().roundToPx(),
            ).toDp()
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = inner.calculateStartPadding(layoutDirection),
                    end = inner.calculateEndPadding(layoutDirection),
                    top = inner.calculateTopPadding(),
                    bottom = bottomPadding,
                ),
        ) {
            // The header band (Penpot Agents board): title and +, the three
            // sub-tabs and the search row on `listHeader`, then a 1dp line.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.listHeader)
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                    ListScreenHeader(
                        title = stringResource(R.string.agents_screen_title),
                        addCd = stringResource(R.string.agents_new_cd),
                        onAdd = onCreateAgent,
                    )
                    UnderlineTabs(
                        labels = listOf(
                            stringResource(R.string.agents_tab_agents),
                            stringResource(R.string.agents_tab_teams),
                            stringResource(R.string.agents_tab_automations),
                        ),
                        selectedIndex = AgentsTab.entries.indexOf(selectedTabState),
                        onSelect = { selectTab(AgentsTab.entries[it]) },
                    )
                    ListSearchRow(
                        query = queryState,
                        onQueryChange = changeQuery,
                        placeholder = stringResource(
                            if (selectedTabState == AgentsTab.Agents) R.string.agents_search_hint
                            else R.string.agents_search_hint_short,
                        ),
                        showFilter = selectedTabState == AgentsTab.Agents,
                        filterOpen = filterOpen,
                        onToggleFilter = { filterOpen = !filterOpen },
                    )
                    if (filterOpen && selectedTabState == AgentsTab.Agents) {
                        AgentsSortChips(
                            selected = sortState,
                            onSelect = {
                                changeSort(it)
                                filterOpen = false
                            },
                        )
                    }
                }
            }
            HorizontalDivider(thickness = sizes.strokeThin, color = palette.listDivider)

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("agents_pull_to_refresh"),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.widthIn(max = MaxContentWidth).fillMaxSize()) {
                    // Team templates do not depend on the agent roster, so the
                    // Agent Teams sub-tab shows them whatever the roster's state.
                    if (selectedTabState == AgentsTab.Teams && teamsPane != null) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            teamsPane(queryState, listPadding)
                        }
                    } else when (val load = effectiveAgentsState) {
                        is AgentsUiState.Loading -> if (selectedTabState == AgentsTab.Agents) {
                            ListLoadingState(
                                contentDescription = stringResource(R.string.agents_loading_cd),
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                testTag = "agents_loading",
                            )
                        } else {
                            AgentsSecondaryTab(selectedTabState, onCreateAgent)
                        }
                        is AgentsUiState.Error -> if (selectedTabState == AgentsTab.Agents) {
                            ListErrorState(
                                message = load.message,
                                onRetry = onRetry,
                                retryable = load.retryable,
                                onSignIn = onSignIn,
                                retryContentDescription = stringResource(R.string.agents_retry_cd),
                                signInContentDescription = stringResource(R.string.agents_sign_in_cd),
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                testTag = "agents_error",
                            )
                        } else {
                            AgentsSecondaryTab(selectedTabState, onCreateAgent)
                        }
                        is AgentsUiState.Loaded -> when (selectedTabState) {
                            AgentsTab.Agents -> {
                                if (onBrowseCatalog != null) {
                                    AgentCatalogEntryRow(onClick = onBrowseCatalog)
                                }
                                if (visible.isEmpty()) {
                                    AgentsEmptyState(
                                        modifier = Modifier.weight(1f),
                                        title = stringResource(
                                            if (agents.isEmpty()) R.string.public_profile_no_agents
                                            else R.string.agents_no_results_title,
                                        ),
                                        body = stringResource(
                                            if (agents.isEmpty()) R.string.agents_empty_body
                                            else R.string.agents_no_results_body,
                                        ),
                                        actionLabel = if (agents.isEmpty()) {
                                            stringResource(R.string.agents_empty_action)
                                        } else {
                                            null
                                        },
                                        onAction = onCreateAgent,
                                    )
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(spacing.s14),
                                        contentPadding = listPadding,
                                    ) {
                                        items(visible.size, key = { visible[it].id }) { idx ->
                                            val agent = visible[idx]
                                            AgentCard(
                                                agent = agent,
                                                onChat = { onOpenChat(agent.id, agent.name) },
                                            )
                                        }
                                    }
                                }
                            }

                            AgentsTab.Teams -> AgentsEmptyState(
                                modifier = Modifier.weight(1f),
                                title = stringResource(R.string.agents_teams_empty_title),
                                body = stringResource(R.string.agents_teams_empty_body),
                                actionLabel = stringResource(R.string.agents_teams_action),
                                onAction = onCreateAgent,
                            )

                            AgentsTab.Automations -> if (onOpenAutomations != null && myAutomations != null && agents.isNotEmpty()) {
                                AutomationsTabContent(
                                    agents = agents,
                                    state = myAutomations,
                                    query = queryState,
                                    contentPadding = listPadding,
                                    onLoad = onLoadMyAutomations,
                                    onOpenAgent = onOpenAutomations,
                                    onToggle = onToggleListedTrigger,
                                    onStartTemplate = onStartTemplate,
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                )
                            } else {
                                AgentsEmptyState(
                                    modifier = Modifier.weight(1f),
                                    title = stringResource(R.string.agents_automations_empty_title),
                                    body = stringResource(R.string.agents_automations_empty_body),
                                    actionLabel = stringResource(R.string.agents_automations_action),
                                    onAction = onCreateAgent,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The row on the Agents tab that opens the agent catalog. At least 48dp tall. */
@Composable
private fun AgentCatalogEntryRow(onClick: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val cd = stringResource(R.string.agent_catalog_browse_cd)
    Surface(
        shape = TeamilyShapes.md,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.xs)
            .heightIn(min = MinTouchTarget)
            .clip(TeamilyShapes.md)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = cd }
            .testTag("agents_browse_catalog"),
    ) {
        Column(Modifier.padding(horizontal = spacing.lg, vertical = spacing.md)) {
            Text(
                text = stringResource(R.string.agent_catalog_browse_title),
                style = DuaGenAITextStyles.rowTitle,
            )
            Text(
                text = stringResource(R.string.agent_catalog_browse_body),
                style = DuaGenAITextStyles.snippet,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/**
 * Bottom inset for the Agents search field and list.
 *
 * [AgentsScreen] zeroes [Scaffold] system-bar insets so the header can apply
 * `statusBarsPadding()` itself. The dock already consumes the navigation bar,
 * so stacking IME padding on top of the Scaffold inner bottom would leave a
 * gap above the keyboard. Taking the largest of the IME, the navigation bar
 * (for previews or a missing dock) and the Scaffold inner bottom lifts the
 * search field and the last list items above the keyboard without that gap.
 */
internal fun agentsContentBottomPx(
    imeBottomPx: Int,
    navigationBarBottomPx: Int,
    scaffoldInnerBottomPx: Int,
): Int = maxOf(imeBottomPx, navigationBarBottomPx, scaffoldInnerBottomPx)

/** The sort chips the filter button reveals. */
@Composable
private fun AgentsSortChips(
    selected: AgentsSort,
    onSelect: (AgentsSort) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.smd),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
    ) {
        AgentsSort.entries.forEach { option ->
            DuaChip(
                label = when (option) {
                    AgentsSort.Newest -> stringResource(R.string.agents_sort_newest)
                    AgentsSort.Name -> stringResource(R.string.agents_sort_name)
                },
                selected = option == selected,
                onClick = { onSelect(option) },
                role = Role.RadioButton,
            )
        }
    }
}

/**
 * One agent card (Penpot Agents board): `listCard` with a 1dp `listCardEdge`,
 * a 48dp pastel avatar, the name and a two-line description, and an outlined
 * "Chat" pill (40dp inside a 48dp target).
 */
@Composable
private fun AgentCard(
    agent: AgentItem,
    onChat: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val chatCd = stringResource(R.string.agents_chat_cd, agent.name)
    DuaCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.s14, end = spacing.smd, top = spacing.lg, bottom = spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DuaAvatar(
                seed = agent.id,
                avatar = agent.avatarOrDefault,
                size = sizes.avatarCard,
                modifier = Modifier.semantics { contentDescription = agent.name },
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = spacing.s12),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = agent.name,
                        style = DuaGenAITextStyles.cardTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    // Personal or Team, from the backend's `kind`; the official agent has neither.
                    if (!agent.isOfficial) {
                        AgentKindBadge(team = agent.isTeam, modifier = Modifier.padding(start = spacing.smd))
                    }
                }
                Text(
                    text = agent.description.ifBlank { stringResource(R.string.agents_mode_label, agent.mode) },
                    style = DuaGenAITextStyles.cardBody,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DuaButton(
                onClick = onChat,
                modifier = Modifier.semantics { contentDescription = chatCd },
                variant = DuaButtonVariant.Tonal,
            ) {
                Text(stringResource(R.string.agents_chat_action), maxLines = 1)
            }
        }
    }
}

/**
 * A centred empty state: a title, one supporting line and an optional quick
 * action. Used by the empty agent list and by the Teams / Automations tabs.
 */
@Composable
private fun AgentsEmptyState(
    title: String,
    body: String,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xxxl, vertical = spacing.huge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            style = DuaGenAITextStyles.cardTitle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.sm))
        Text(
            text = body,
            style = DuaGenAITextStyles.cardBody,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null) {
            Spacer(Modifier.height(spacing.lg))
            DuaButton(
                onClick = onAction,
                variant = DuaButtonVariant.Tonal,
            ) {
                Text(
                    text = actionLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.AgentsSecondaryTab(selectedTab: AgentsTab, onCreateAgent: () -> Unit) {
    when (selectedTab) {
        AgentsTab.Agents -> Unit
        AgentsTab.Teams -> AgentsEmptyState(
            modifier = Modifier.weight(1f),
            title = stringResource(R.string.agents_teams_empty_title),
            body = stringResource(R.string.agents_teams_empty_body),
            actionLabel = stringResource(R.string.agents_teams_action),
            onAction = onCreateAgent,
        )
        AgentsTab.Automations -> AgentsEmptyState(
            modifier = Modifier.weight(1f),
            title = stringResource(R.string.agents_automations_empty_title),
            body = stringResource(R.string.agents_automations_empty_body),
            actionLabel = stringResource(R.string.agents_automations_action),
            onAction = onCreateAgent,
        )
    }
}

@Preview(name = "Agents \u2014 light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsLight() = DuaGenAITheme(darkTheme = false) {
    AgentsScreen(agents = previewAgents)
}

@Preview(name = "Agents \u2014 dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsDark() = DuaGenAITheme(darkTheme = true) {
    AgentsScreen(agents = previewAgents)
}

/** Sample rows for the Agents previews only; never rendered in the app. */
private val previewAgents = listOf(
    AgentItem(
        id = "preview-content-creator",
        name = "Content Creator",
        description = "Writes posts, captions and long-form drafts in your voice.",
    ),
    AgentItem(
        id = "preview-image-prompt",
        name = "Image Prompt Engineer",
        description = "Turns a rough idea into a precise image prompt.",
    ),
    AgentItem(
        id = "preview-visual-storyteller",
        name = "Visual Storyteller",
        description = "Builds a shot list and a storyboard from a brief.",
    ),
    AgentItem(
        id = "preview-short-video",
        name = "Short-Video Editing",
        description = "Cuts a long clip into short vertical edits.",
    ),
    AgentItem(
        id = "preview-frontend",
        name = "Frontend Developer",
        description = "Scaffolds screens and components from a spec.",
    ),
)

@Preview(name = "Agents — loading — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsLoadingLight() = DuaGenAITheme(darkTheme = false) {
    AgentsScreen(agentsState = AgentsUiState.Loading)
}

@Preview(name = "Agents — loading — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsLoadingDark() = DuaGenAITheme(darkTheme = true) {
    AgentsScreen(agentsState = AgentsUiState.Loading)
}

@Preview(name = "Agents — error — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsErrorLight() = DuaGenAITheme(darkTheme = false) {
    AgentsScreen(agentsState = AgentsUiState.Error("Agents load nahi ho paye."))
}

@Preview(name = "Agents — error — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsErrorDark() = DuaGenAITheme(darkTheme = true) {
    AgentsScreen(agentsState = AgentsUiState.Error("Agents load nahi ho paye."))
}
