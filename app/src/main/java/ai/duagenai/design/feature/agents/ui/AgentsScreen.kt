@file:OptIn(
    kotlin.ExperimentalStdlibApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ai.duagenai.design.feature.agents.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.AgentsUiState
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.AgentsTab
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.WorkflowExecutionItem
import ai.duagenai.design.core.model.visibleAgentsTabs
import ai.duagenai.design.core.ui.AgentAvatar
import ai.duagenai.design.core.ui.AgentKindBadge
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.EngineRuntimeBadge
import ai.duagenai.design.core.ui.ListErrorState
import ai.duagenai.design.core.ui.ListLoadingState
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.core.ui.VerifiedCheck
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
fun AgentsScreen(
    modifier: Modifier = Modifier,
    agents: List<AgentItem> = emptyList(),
    agentEngineRuntimes: Map<String, EngineRuntime> = emptyMap(),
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
    /** The top bar's Back circle: returns to the screen Agents was opened from. */
    onBack: () -> Unit = {},
    /** Opens the agent's thread on the shared `chat/{chatId}?title=` route. */
    onOpenChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /** A card's Manage circle: opens that agent's workspace (edit, delete, artifacts). */
    onManageAgent: (agentId: String, name: String) -> Unit = { _, _ -> },
    /**
     * Hoisted sub-tab / search / sort. Null keeps the local `rememberSaveable`
     * copies, so previews and existing callers stay unchanged. The "Search agents"
     * field under the tabs edits [query] through [onQueryChange]; the top bar's
     * search circle opens Global search.
     */
    selectedTab: AgentsTab? = null,
    onSelectTab: ((AgentsTab) -> Unit)? = null,
    query: String? = null,
    onQueryChange: ((String) -> Unit)? = null,
    sort: AgentsSort? = null,
    onSortChange: ((AgentsSort) -> Unit)? = null,
    visibleAgents: List<AgentItem>? = null,
    /** Non-null shows the "My agents" and "Ready-made" pills on the Agents sub-tab. */
    readyMade: ReadyMadeAgentsState? = null,
    readyMadeActions: ReadyMadeActions = ReadyMadeActions(),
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
    var localQuery by rememberSaveable { mutableStateOf("") }
    val queryState = query ?: localQuery
    val changeQuery: (String) -> Unit = onQueryChange ?: { localQuery = it }
    val sortState = sort ?: localSort
    val changeSort: (AgentsSort) -> Unit = onSortChange ?: { localSort = it }

    val computedVisible =
        remember(agents, queryState, sortState) {
            val needle = queryState.trim()
            val matched =
                if (needle.isEmpty()) {
                    agents
                } else {
                    agents.filter { agent ->
                        agent.name.contains(needle, ignoreCase = true) ||
                            agent.description.contains(needle, ignoreCase = true)
                    }
                }
            when (sortState) {
                // This local copy has no chat times; the ViewModel sorts by them.
                AgentsSort.Recent, AgentsSort.Newest -> matched

                AgentsSort.Name -> matched.sortedBy { it.name.lowercase() }
            }
        }
    val visible = visibleAgents ?: computedVisible
    val showReadyMade = selectedTabState == AgentsTab.Agents && readyMade?.showing == true
    val listPadding =
        PaddingValues(
            start = spacing.lg,
            end = spacing.lg,
            top = spacing.xs,
            bottom = spacing.xxl,
        )

    // No dock here: Agents opens on top of Agents chats, so it has a Back circle (owner, 23 Dec 2026).
    // Dua-Duet `AgentsScreen` header (owner, 19 Dec 2026): the tab's title with the search
    // circle and the Clay "+" on one row, the underline tabs and a hairline, then the
    // "Search agents" field with the filter circle. Flat canvas, no layered sheet.
    Scaffold(
        modifier = modifier,
        containerColor = palette.bgCanvas,
        // The header applies its own `statusBarsPadding()`, so the Scaffold must
        // not add the system-bar inset a second time. IME and the nav bar are
        // applied to the content below, not here.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { inner ->
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val bottomPadding =
            with(density) {
                agentsContentBottomPx(
                    imeBottomPx = WindowInsets.ime.getBottom(this),
                    navigationBarBottomPx = WindowInsets.navigationBars.getBottom(this),
                    scaffoldInnerBottomPx = inner.calculateBottomPadding().roundToPx(),
                ).toDp()
            }
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = inner.calculateStartPadding(layoutDirection),
                        end = inner.calculateEndPadding(layoutDirection),
                        top = inner.calculateTopPadding(),
                        bottom = bottomPadding,
                    ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .statusBarsPadding(),
            ) {
                AgentsTopBar(
                    title = stringResource(agentsTabLabelRes(selectedTabState)),
                    onBack = onBack,
                    onOpenSearch = onOpenSearch,
                    onCreateAgent = onCreateAgent,
                )
                AgentsUnderlineTabs(
                    tabs = agentsTabs,
                    selected = selectedTabState,
                    onSelect = selectTab,
                )
                HorizontalDivider(color = palette.border)
                AgentsInlineSearchRow(
                    query = queryState,
                    onQueryChange = changeQuery,
                    showFilter = selectedTabState == AgentsTab.Agents && !showReadyMade,
                    filterOpen = filterOpen,
                    onToggleFilter = { filterOpen = !filterOpen },
                )
                if (readyMade != null && selectedTabState == AgentsTab.Agents) {
                    AgentsListPills(readyMade = showReadyMade, onShow = readyMadeActions.onShow)
                }
                if (filterOpen && selectedTabState == AgentsTab.Agents && !showReadyMade) {
                    Box(Modifier.padding(bottom = spacing.smd)) {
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
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("agents_pull_to_refresh"),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = MaxContentWidth).weight(1f).fillMaxWidth()) {
                        // Team templates do not depend on the agent roster, so the
                        // Agent Teams sub-tab shows them whatever the roster's state.
                        if (selectedTabState == AgentsTab.Teams && teamsPane != null) {
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                teamsPane(queryState, listPadding)
                            }
                        } else if (showReadyMade && readyMade != null) {
                            ReadyMadeAgentsPane(
                                state = readyMade,
                                myAgents = agents,
                                query = queryState,
                                contentPadding = listPadding,
                                actions = readyMadeActions,
                                onSignIn = onSignIn,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            when (val load = effectiveAgentsState) {
                                is AgentsUiState.Loading -> {
                                    if (selectedTabState == AgentsTab.Agents) {
                                        ListLoadingState(
                                            contentDescription = stringResource(R.string.agents_loading_cd),
                                            modifier = Modifier.weight(1f).fillMaxWidth(),
                                            testTag = "agents_loading",
                                        )
                                    } else {
                                        AgentsSecondaryTab(selectedTabState, onCreateAgent)
                                    }
                                }

                                is AgentsUiState.Error -> {
                                    if (selectedTabState == AgentsTab.Agents) {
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
                                }

                                is AgentsUiState.Loaded -> {
                                    when (selectedTabState) {
                                        AgentsTab.Agents -> {
                                            if (visible.isEmpty()) {
                                                Column(
                                                    modifier =
                                                        Modifier
                                                            .weight(1f)
                                                            .fillMaxWidth()
                                                            .verticalScroll(rememberScrollState()),
                                                ) {
                                                    AgentsEmptyState(
                                                        noAgents = agents.isEmpty(),
                                                        onCreateAgent = onCreateAgent,
                                                    )
                                                }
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
                                                            runtime =
                                                                agentEngineRuntimes[agent.id] ?: EngineRuntime.AUTO,
                                                            onChat = { onOpenChat(agent.id, agent.name) },
                                                            onManage = { onManageAgent(agent.id, agent.name) },
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        AgentsTab.Teams -> {
                                            Box(
                                                modifier =
                                                    Modifier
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
                                                    icon = { DuaEmptyIcon(DuaIcons.User) },
                                                )
                                            }
                                        }

                                        AgentsTab.Automations -> {
                                            if (onOpenSchedule != null && myAutomations != null) {
                                                AutomationsTabContent(
                                                    agents = agents,
                                                    state = myAutomations,
                                                    query = queryState,
                                                    contentPadding = listPadding,
                                                    onLoad = onLoadMyAutomations,
                                                    onOpenSchedule = onOpenSchedule,
                                                    onStartTemplate = onStartTemplate,
                                                    onSignIn = onSignIn,
                                                    onLoadWorkflowRuns = onLoadWorkflowRuns,
                                                    onCancelWorkflowRun = onCancelWorkflowRun,
                                                    onRetryWorkflowRun = onRetryWorkflowRun,
                                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                                )
                                            } else {
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .weight(1f)
                                                            .fillMaxWidth()
                                                            .verticalScroll(rememberScrollState()),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    DuaEmptyState(
                                                        title = stringResource(R.string.agents_automations_empty_title),
                                                        body = stringResource(R.string.agents_automations_empty_body),
                                                        actionLabel =
                                                            stringResource(R.string.agents_automations_action),
                                                        onAction = onCreateAgent,
                                                        icon = { DuaEmptyIcon(DuaIcons.User) },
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
    }
}

/** The large title for [tab]: Agents, Agent Teams or Automations (Dua-Duet `AgentsScreen`). */
private fun agentsTabLabelRes(tab: AgentsTab): Int =
    when (tab) {
        AgentsTab.Agents -> R.string.agents_tab_agents
        AgentsTab.Teams -> R.string.agents_tab_teams
        AgentsTab.Automations -> R.string.agents_tab_automations
    }

/**
 * The Agents top bar (Dua-Duet `AgentsScreen`): Back, the selected tab's title, the search
 * circle that opens Global search, and the green "+" that creates an agent.
 */
@Composable
private fun AgentsTopBar(
    title: String,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    onCreateAgent: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuaIconButton(
            onClick = onBack,
            contentDescription = stringResource(R.string.back),
            modifier = Modifier.testTag("agents_back"),
        ) {
            Icon(DuaIcons.ArrowLeft, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
        }
        Text(
            text = title,
            style = DuaGenAITextStyles.innerTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = spacing.s12)
                    .semantics { heading() }
                    .testTag("agents_title"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.smd)) {
            DuaIconButton(
                onClick = onOpenSearch,
                contentDescription = stringResource(R.string.agents_search_cd),
                modifier = Modifier.testTag("agents_open_search"),
            ) {
                Icon(DuaIcons.Search, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
            }
            DuaIconButton(
                onClick = onCreateAgent,
                contentDescription = stringResource(R.string.agents_new_cd),
                primary = true,
            ) {
                Icon(DuaIcons.Plus, contentDescription = null, modifier = Modifier.size(sizes.iconLg))
            }
        }
    }
}

/**
 * The Dua-Duet underline tabs: each label is a 48dp tab, the selected one in ink with a short
 * green underline, the others muted.
 */
@Composable
private fun AgentsUnderlineTabs(
    tabs: List<AgentsTab>,
    selected: AgentsTab,
    onSelect: (AgentsTab) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                // The row scrolls sideways on a narrow screen, so a label is never cut.
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.lg, vertical = spacing.xs)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(spacing.xxl),
    ) {
        tabs.forEach { tab ->
            val active = tab == selected
            val label = stringResource(agentsTabLabelRes(tab))
            Column(
                modifier =
                    Modifier
                        .heightIn(min = MinTouchTarget)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tab) })
                        .semantics { contentDescription = label }
                        .padding(vertical = spacing.smd)
                        .testTag("agents_tab_${tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = label,
                    style =
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                    color = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.height(spacing.sm))
                Box(
                    Modifier
                        .height(AgentsTabUnderlineHeight)
                        .width(if (active) AgentsTabUnderlineWidth else 0.dp)
                        .background(scheme.primary, CircleShape),
                )
            }
        }
    }
}

/** Dua-Duet tab underline: 2.5dp tall, 44dp wide under the selected tab. */
private val AgentsTabUnderlineHeight = 2.5.dp
private val AgentsTabUnderlineWidth = 44.dp

/**
 * The search row under the tabs (Dua-Duet `AgentsScreen`): the shared "Search agents" field
 * that filters Agents, Agent Teams and Automations, and on the Agents tab the filter circle
 * that reveals the sort chips.
 */
@Composable
private fun AgentsInlineSearchRow(
    query: String,
    onQueryChange: (String) -> Unit,
    showFilter: Boolean,
    filterOpen: Boolean,
    onToggleFilter: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        DuaSearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = stringResource(R.string.agents_inline_search_hint),
            inputTestTag = "agents_inline_search",
            modifier = Modifier.weight(1f),
        )
        if (showFilter) {
            DuaIconButton(
                onClick = onToggleFilter,
                contentDescription = stringResource(R.string.agents_filter_cd),
                selected = filterOpen,
                muted = true,
                modifier = Modifier.testTag("agents_inline_filter"),
            ) {
                Icon(DuaIcons.SlidersHorizontal, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
            }
        }
    }
}

/** The Agents sub-tab's empty note: no agents yet (with Create), or no match for the search. */
@Composable
private fun AgentsEmptyState(
    noAgents: Boolean,
    onCreateAgent: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    DuaEmptyState(
        modifier = Modifier.fillMaxWidth().padding(vertical = spacing.xxl),
        title =
            stringResource(
                if (noAgents) {
                    R.string.public_profile_no_agents
                } else {
                    R.string.agents_no_results_title
                },
            ),
        body =
            stringResource(
                if (noAgents) {
                    R.string.agents_empty_body
                } else {
                    R.string.agents_no_results_body
                },
            ),
        actionLabel =
            if (noAgents) {
                stringResource(R.string.agents_empty_action)
            } else {
                null
            },
        onAction = onCreateAgent,
        icon = { DuaEmptyIcon(DuaIcons.User) },
    )
}

/**
 * Bottom inset for the Agents search field and list.
 *
 * [AgentsScreen] zeroes [Scaffold] system-bar insets so the header can apply
 * `statusBarsPadding()` itself. The IME inset already covers the navigation
 * bar, so adding the two up would leave a gap above the keyboard. Taking the
 * largest of the IME, the navigation bar and the Scaffold inner bottom lifts the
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
        modifier =
            Modifier
                .fillMaxWidth()
                // Three chips do not fit a narrow screen, so the row scrolls sideways.
                .horizontalScroll(rememberScrollState())
                .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.smd),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
    ) {
        AgentsSort.entries.forEach { option ->
            DuaChip(
                label =
                    when (option) {
                        AgentsSort.Recent -> stringResource(R.string.agents_sort_recent)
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
 * One agent on the Agents tab: a muted 22dp card with a hairline, the avatar, the name and
 * two lines of description, then a Settings pill that opens the agent's workspace and a Chat
 * pill that opens its thread, at the card's end. Both are 48dp tall.
 */
@Composable
private fun AgentCard(
    agent: AgentItem,
    onChat: () -> Unit,
    onManage: () -> Unit,
    modifier: Modifier = Modifier,
    runtime: EngineRuntime = EngineRuntime.AUTO,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val hairline = BorderStroke(sizes.strokeThin, teamilyPalette().border)
    val chatCd = stringResource(R.string.agents_chat_cd, agent.name)
    val manageCd = stringResource(R.string.agents_manage_cd, agent.name)
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = scheme.surfaceVariant,
        border = hairline,
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("agent_card_${agent.id}"),
    ) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.s14),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.s14),
            ) {
                AgentAvatar(agent.id, agent.avatar, size = MinTouchTarget, contentDescription = agent.name)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = agent.name,
                            style = DuaGenAITextStyles.cardTitle,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isOfficialAgentId(agent.id)) {
                            Spacer(Modifier.width(spacing.smd))
                            VerifiedCheck()
                        }
                        // Personal or Team, from the backend's `kind`; the official agent has neither.
                        // Hidden behind DuaFeatures.agentKindBadge so a long name is not cut.
                        if (DuaFeatures.agentKindBadge && !agent.isOfficial) {
                            AgentKindBadge(team = agent.isTeam, modifier = Modifier.padding(start = spacing.smd))
                        }
                        if (runtime != EngineRuntime.AUTO) {
                            EngineRuntimeBadge(runtime = runtime, modifier = Modifier.padding(start = spacing.smd))
                        }
                    }
                    Text(
                        text = agent.description.ifBlank { stringResource(R.string.agents_mode_label, agent.mode) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd, Alignment.End),
            ) {
                Surface(
                    onClick = onManage,
                    shape = CircleShape,
                    color = scheme.surface,
                    border = hairline,
                    modifier =
                        Modifier
                            .height(MinTouchTarget)
                            .semantics { contentDescription = manageCd }
                            .testTag("agent_manage_${agent.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = spacing.lg),
                        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = DuaIcons.Settings,
                            contentDescription = null,
                            tint = scheme.onSurface,
                            modifier = Modifier.size(sizes.searchIcon),
                        )
                        Text(
                            text = stringResource(R.string.agents_settings_action),
                            style = DuaGenAITextStyles.pillLabel,
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
                Surface(
                    onClick = onChat,
                    shape = CircleShape,
                    color = scheme.surface,
                    border = hairline,
                    modifier =
                        Modifier
                            .height(MinTouchTarget)
                            .semantics { contentDescription = chatCd }
                            .testTag("agent_chat_${agent.id}"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = spacing.s20),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.agents_chat_action),
                            style = DuaGenAITextStyles.pillLabel,
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.AgentsSecondaryTab(
    selectedTab: AgentsTab,
    onCreateAgent: () -> Unit,
) {
    when (selectedTab) {
        AgentsTab.Agents -> {
            Unit
        }

        AgentsTab.Teams -> {
            DuaEmptyState(
                modifier = Modifier.weight(1f),
                title = stringResource(R.string.agents_teams_empty_title),
                body = stringResource(R.string.agents_teams_empty_body),
                actionLabel = stringResource(R.string.agents_teams_action),
                onAction = onCreateAgent,
                icon = { DuaEmptyIcon(DuaIcons.User) },
            )
        }

        AgentsTab.Automations -> {
            DuaEmptyState(
                modifier = Modifier.weight(1f),
                title = stringResource(R.string.agents_automations_empty_title),
                body = stringResource(R.string.agents_automations_empty_body),
                actionLabel = stringResource(R.string.agents_automations_action),
                onAction = onCreateAgent,
                icon = { DuaEmptyIcon(DuaIcons.User) },
            )
        }
    }
}

@Preview(name = "Agents \u2014 light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsLight() =
    DuaGenAITheme(darkTheme = false) {
        AgentsScreen(agents = previewAgents)
    }

@Preview(name = "Agents \u2014 dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsDark() =
    DuaGenAITheme(darkTheme = true) {
        AgentsScreen(agents = previewAgents)
    }

/** Sample rows for the Agents previews only; never rendered in the app. */
private val previewAgents =
    listOf(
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
private fun AgentsLoadingLight() =
    DuaGenAITheme(darkTheme = false) {
        AgentsScreen(agentsState = AgentsUiState.Loading)
    }

@Preview(name = "Agents — loading — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsLoadingDark() =
    DuaGenAITheme(darkTheme = true) {
        AgentsScreen(agentsState = AgentsUiState.Loading)
    }

@Preview(name = "Agents — error — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsErrorLight() =
    DuaGenAITheme(darkTheme = false) {
        AgentsScreen(agentsState = AgentsUiState.Error("Could not load agents."))
    }

@Preview(name = "Agents — error — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsErrorDark() =
    DuaGenAITheme(darkTheme = true) {
        AgentsScreen(agentsState = AgentsUiState.Error("Could not load agents."))
    }
