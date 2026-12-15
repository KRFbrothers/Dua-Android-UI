@file:OptIn(
    kotlin.ExperimentalStdlibApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ai.duagenai.design.screens

import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.WorkflowExecutionItem
import ai.duagenai.design.feature.agents.AgentsSort
import ai.duagenai.design.feature.agents.AgentsTab
import ai.duagenai.design.feature.agents.visibleAgentsTabs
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.heading
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaCollapsingHeaderState
import ai.duagenai.design.core.ui.DuaCollapsingLargeTitle
import ai.duagenai.design.core.ui.DuaCollapsingTopBar
import ai.duagenai.design.core.ui.rememberDuaCollapsingHeaderState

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
    /** The top bar's search circle: opens Global search (canvas `Agents`). */
    onOpenSearch: () -> Unit = {},
    /** The app's bottom dock. The nav host passes the shared [HomeBottomNav]. */
    bottomBar: @Composable () -> Unit = {},
    /** Opens the agent's thread on the shared `chat/{chatId}?title=` route. */
    onOpenChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /**
     * Hoisted sub-tab / search / sort. Null keeps the local `rememberSaveable`
     * copies, so previews and existing callers stay unchanged. There is no
     * search field on this screen any more (search opens Global search), so
     * [query] is read only.
     */
    selectedTab: AgentsTab? = null,
    onSelectTab: ((AgentsTab) -> Unit)? = null,
    query: String? = null,
    sort: AgentsSort? = null,
    onSortChange: ((AgentsSort) -> Unit)? = null,
    visibleAgents: List<AgentItem>? = null,
    /** Non-null shows the "Browse ready-made agents" row that opens the agent catalog. */
    onBrowseCatalog: (() -> Unit)? = null,
    /** Non-null shows one agent's schedules in place of the tab. The list is read-only. */
    automations: AgentAutomationsUi? = null,
    /**
     * Non-null shows the Automations sub-tab. A row passes that agent's id;
     * "Schedule mein kholo" passes null so the Schedule screen shows every agent.
     */
    onOpenSchedule: ((agentId: String?) -> Unit)? = null,
    onCloseAutomations: () -> Unit = {},
    /**
     * Non-null renders the Agent Teams sub-tab (team templates with Create)
     * for the current search query and list padding. Null keeps the empty
     * state, so previews and older callers stay unchanged.
     */
    teamsPane: (@Composable (query: String, contentPadding: PaddingValues) -> Unit)? = null,
    /**
     * Non-null (with [onOpenSchedule]) shows the Automations sub-tab:
     * My Automations, and the Work / Life starter templates.
     */
    myAutomations: MyAutomationsUi? = null,
    onLoadMyAutomations: () -> Unit = {},
    /** A starter template's prompt: opens a new schedule with it. */
    onStartTemplate: (String) -> Unit = {},
    onLoadWorkflowRuns: () -> Unit = {},
    onCancelWorkflowRun: (WorkflowExecutionItem) -> Unit = {},
    onRetryWorkflowRun: (WorkflowExecutionItem) -> Unit = {},
) {
    if (automations != null) {
        val agentId = automations.agent.id
        AgentAutomationsScreen(
            state = automations,
            onBack = onCloseAutomations,
            onOpenSchedule = {
                onCloseAutomations()
                onOpenSchedule?.invoke(agentId)
            },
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
    var localSort by rememberSaveable { mutableStateOf(AgentsSort.Newest) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    val agentsTabs = visibleAgentsTabs()
    // A hidden tab (Agent Teams while its flag is off) shows Agents instead.
    val selectedTabState = (selectedTab ?: localTab).takeIf { it in agentsTabs } ?: AgentsTab.Agents
    val selectTab: (AgentsTab) -> Unit = onSelectTab ?: { localTab = it }
    val queryState = query.orEmpty()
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

    // Layered look (canvas `Agents`, approved 10 Dec 2026): the top bar sits on
    // the darker base layer, the tabs and the list in a rounded sheet.
    Scaffold(
        modifier = modifier,
        containerColor = palette.bgLayerBase,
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
            // Base layer: filter, search and the green + in one row; the
            // large "Agents" title sits below it at rest and collapses into
            // the top bar as the sheet scrolls up.
            val headerState = rememberDuaCollapsingHeaderState()
            LaunchedEffect(selectedTabState) { headerState.reset() }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                    AgentsTopBar(
                        headerState = headerState,
                        showFilter = selectedTabState == AgentsTab.Agents,
                        filterOpen = filterOpen,
                        onToggleFilter = { filterOpen = !filterOpen },
                        onOpenSearch = onOpenSearch,
                        onCreateAgent = onCreateAgent,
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

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("agents_pull_to_refresh"),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        DuaCollapsingLargeTitle(
                            title = stringResource(R.string.agents_screen_title),
                            state = headerState,
                            modifier = Modifier.widthIn(max = MaxContentWidth),
                        )
                    }

                    // The sheet: the three sub-tabs on its top edge, the list below.
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(palette.bgCanvas, TeamilyShapes.sheetTop)
                            .nestedScroll(headerState.nestedScrollConnection),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            Modifier
                                .widthIn(max = MaxContentWidth)
                                .fillMaxWidth()
                                .padding(top = spacing.s12),
                        ) {
                            FilterTabs(
                                labels = agentsTabs.map { tab ->
                                    stringResource(
                                        when (tab) {
                                            AgentsTab.Agents -> R.string.agents_tab_agents
                                            AgentsTab.Teams -> R.string.agents_tab_teams
                                            AgentsTab.Automations -> R.string.agents_tab_automations
                                        },
                                    )
                                },
                                selectedIndex = agentsTabs.indexOf(selectedTabState),
                                onSelect = { selectTab(agentsTabs[it]) },
                            )
                        }

                        Column(Modifier.widthIn(max = MaxContentWidth).weight(1f).fillMaxWidth()) {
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
                                        if (visible.isEmpty()) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxWidth()
                                                    .verticalScroll(rememberScrollState()),
                                            ) {
                                                if (onBrowseCatalog != null) {
                                                    AgentCatalogEntryRow(onClick = onBrowseCatalog)
                                                }
                                                DuaEmptyState(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = spacing.xxl),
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
                                                    icon = { DuaEmptyIcon(Icons.Rounded.Person) },
                                                )
                                            }
                                        } else {
                                            LazyColumn(
                                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(spacing.s14),
                                                contentPadding = listPadding,
                                            ) {
                                                if (onBrowseCatalog != null) {
                                                    item(key = "agents_browse_catalog") {
                                                        AgentCatalogEntryRow(onClick = onBrowseCatalog)
                                                    }
                                                }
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

                                    AgentsTab.Teams -> Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .verticalScroll(rememberScrollState()),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        DuaEmptyState(
                                            title = stringResource(R.string.agents_teams_empty_title),
                                            body = stringResource(R.string.agents_teams_empty_body),
                                            actionLabel = stringResource(R.string.agents_teams_action),
                                            onAction = onCreateAgent,
                                            icon = { DuaEmptyIcon(Icons.Rounded.Person) },
                                        )
                                    }

                                    AgentsTab.Automations -> if (onOpenSchedule != null && myAutomations != null) {
                                        AutomationsTabContent(
                                            agents = agents,
                                            state = myAutomations,
                                            query = queryState,
                                            contentPadding = listPadding,
                                            onLoad = onLoadMyAutomations,
                                            onOpenSchedule = onOpenSchedule,
                                            onStartTemplate = onStartTemplate,
                                            onLoadWorkflowRuns = onLoadWorkflowRuns,
                                            onCancelWorkflowRun = onCancelWorkflowRun,
                                            onRetryWorkflowRun = onRetryWorkflowRun,
                                            modifier = Modifier.weight(1f).fillMaxWidth(),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState()),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            DuaEmptyState(
                                                title = stringResource(R.string.agents_automations_empty_title),
                                                body = stringResource(R.string.agents_automations_empty_body),
                                                actionLabel = stringResource(R.string.agents_automations_action),
                                                onAction = onCreateAgent,
                                                icon = { DuaEmptyIcon(Icons.Rounded.Person) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The Agents top bar on the base layer (canvas `Agents`): the filter circle
 * (Agents sub-tab only; it reveals the sort chips), the search circle that
 * opens Global search, and the green "+" that creates an agent. The "Agents"
 * title sits below this bar at rest and moves into the bar on scroll.
 */
@Composable
private fun AgentsTopBar(
    headerState: DuaCollapsingHeaderState,
    showFilter: Boolean,
    filterOpen: Boolean,
    onToggleFilter: () -> Unit,
    onOpenSearch: () -> Unit,
    onCreateAgent: () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    DuaCollapsingTopBar(
        title = stringResource(R.string.agents_screen_title),
        state = headerState,
        leftActions = if (showFilter) {
            {
                DuaIconButton(
                    onClick = onToggleFilter,
                    contentDescription = stringResource(R.string.agents_filter_cd),
                    selected = filterOpen,
                ) {
                    FilterBarsGlyph()
                }
            }
        } else null,
    ) {
        DuaIconButton(
            onClick = onOpenSearch,
            contentDescription = stringResource(R.string.agents_search_cd),
            modifier = Modifier.testTag("agents_open_search"),
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
        }
        DuaIconButton(
            onClick = onCreateAgent,
            contentDescription = stringResource(R.string.agents_new_cd),
            primary = true,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(sizes.iconLg))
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
 * One agent card: `listCard` with a 1dp `listCardEdge`,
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

@Composable
private fun ColumnScope.AgentsSecondaryTab(selectedTab: AgentsTab, onCreateAgent: () -> Unit) {
    when (selectedTab) {
        AgentsTab.Agents -> Unit
        AgentsTab.Teams -> DuaEmptyState(
            modifier = Modifier.weight(1f),
            title = stringResource(R.string.agents_teams_empty_title),
            body = stringResource(R.string.agents_teams_empty_body),
            actionLabel = stringResource(R.string.agents_teams_action),
            onAction = onCreateAgent,
                                        icon = { DuaEmptyIcon(Icons.Rounded.Person) },
        )
        AgentsTab.Automations -> DuaEmptyState(
            modifier = Modifier.weight(1f),
            title = stringResource(R.string.agents_automations_empty_title),
            body = stringResource(R.string.agents_automations_empty_body),
            actionLabel = stringResource(R.string.agents_automations_action),
            onAction = onCreateAgent,
                                        icon = { DuaEmptyIcon(Icons.Rounded.Person) },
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
