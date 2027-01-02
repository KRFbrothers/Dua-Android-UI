package ai.duagenai.design.feature.agents.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.AgentCatalogItem
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.ui.AgentAvatar
import ai.duagenai.design.core.ui.AgentCatalogErrorRow
import ai.duagenai.design.core.ui.AgentCatalogLoadingRow
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.ListErrorState
import ai.duagenai.design.core.ui.ListLoadingState
import ai.duagenai.design.core.ui.MinTouchTarget
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview

/** What a tap in the Ready-made list does. Built once by [AgentsRoute]. */
class ReadyMadeActions(
    val onShow: (Boolean) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onOpenDetail: (AgentCatalogItem) -> Unit = {},
    val onCloseDetail: () -> Unit = {},
    val onAdd: (AgentCatalogItem) -> Unit = {},
    /** Opens the chat of an agent that is already in My agents. */
    val onChat: (agentId: String, name: String) -> Unit = { _, _ -> },
)

/** The "My agents" and "Ready-made" pills at the top of the Agents sub-tab. */
@Composable
internal fun AgentsListPills(
    readyMade: Boolean,
    onShow: (Boolean) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.smd)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
    ) {
        DuaChip(
            label = stringResource(R.string.agents_mine_pill),
            selected = !readyMade,
            onClick = { onShow(false) },
            role = Role.Tab,
            modifier = Modifier.testTag("agents_pill_mine"),
        )
        DuaChip(
            label = stringResource(R.string.agents_ready_made_pill),
            selected = readyMade,
            onClick = { onShow(true) },
            role = Role.Tab,
            modifier = Modifier.testTag("agents_pill_ready_made"),
        )
    }
}

/**
 * The Ready-made list: the server's catalog agents in one short list with no categories
 * (owner decision 23 Dec 2026). A card opens the details; Add copies the agent into
 * My agents. An agent that is already there only offers Chat, because adding it again
 * would overwrite the owner's edits on the server.
 */
@Composable
internal fun ReadyMadeAgentsPane(
    state: ReadyMadeAgentsState,
    myAgents: List<AgentItem>,
    query: String,
    contentPadding: PaddingValues,
    actions: ReadyMadeActions,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val visible = visibleReadyMade(state.items.orEmpty(), query)
    val listState = rememberLazyListState()
    val visibleCount by rememberUpdatedState(visible.size)
    val nearEnd by remember {
        derivedStateOf {
            val last =
                listState.layoutInfo.visibleItemsInfo
                    .lastOrNull()
                    ?.index ?: return@derivedStateOf false
            visibleCount > 0 && last >= visibleCount - 3
        }
    }
    LaunchedEffect(nearEnd, visible.size, state.canLoadMore, state.moreError) {
        if (nearEnd && state.canLoadMore && state.moreError == null && visible.isNotEmpty()) {
            actions.onLoadMore()
        }
    }
    LaunchedEffect(query, visible.size, state.items?.size, state.canLoadMore, state.moreError) {
        if (query.isNotBlank() && visible.size < 3 && state.canLoadMore && state.moreError == null) {
            actions.onLoadMore()
        }
    }
    when {
        state.error != null -> {
            ListErrorState(
                message = state.error.asString(),
                onRetry = actions.onRetry,
                retryable = state.retryable,
                onSignIn = onSignIn,
                retryContentDescription = stringResource(R.string.agents_ready_made_retry_cd),
                signInContentDescription = stringResource(R.string.agents_sign_in_cd),
                modifier = modifier.fillMaxSize(),
                testTag = "ready_made_error",
            )
        }

        state.items == null -> {
            ListLoadingState(
                contentDescription = stringResource(R.string.agents_ready_made_loading_cd),
                modifier = modifier.fillMaxSize(),
                testTag = "ready_made_loading",
            )
        }

        visible.isEmpty() &&
            (state.loadingMore || (query.isNotBlank() && state.canLoadMore && state.moreError == null)) -> {
            ListLoadingState(
                contentDescription = stringResource(R.string.agents_ready_made_loading_cd),
                modifier = modifier.fillMaxSize(),
                testTag = "ready_made_loading",
            )
        }

        visible.isEmpty() && state.moreError != null -> {
            Column(
                modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
            ) {
                AgentCatalogErrorRow(state.moreError.asString(), onRetry = actions.onLoadMore)
            }
        }

        visible.isEmpty() -> {
            Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                val none = state.items.isNullOrEmpty()
                DuaEmptyState(
                    modifier = Modifier.padding(vertical = spacing.xxl).testTag("ready_made_empty"),
                    title =
                        stringResource(
                            if (none) R.string.agents_ready_made_empty_title else R.string.agents_no_results_title,
                        ),
                    body =
                        stringResource(
                            if (none) R.string.agents_ready_made_empty_body else R.string.agents_no_results_body,
                        ),
                    icon = { DuaEmptyIcon(DuaIcons.User) },
                )
            }
        }

        else -> {
            LazyColumn(
                state = listState,
                modifier = modifier.fillMaxSize().testTag("ready_made_list"),
                verticalArrangement = Arrangement.spacedBy(spacing.s14),
                contentPadding = contentPadding,
            ) {
                items(visible, key = { it.slug }) { item ->
                    ReadyMadeCard(
                        item = item,
                        added = isInMyAgents(item, myAgents),
                        busy = item.slug in state.busySlugs,
                        addError = state.addErrors[item.slug],
                        actions = actions,
                    )
                }
                if (state.loadingMore) {
                    item(key = "ready_made_loading_more") { AgentCatalogLoadingRow() }
                }
                state.moreError?.let { error ->
                    item(key = "ready_made_more_error") {
                        AgentCatalogErrorRow(error.asString(), onRetry = actions.onLoadMore)
                    }
                }
            }
        }
    }

    val detail = state.detail
    if (detail != null) {
        ReadyMadeDetailSheet(
            detail = detail,
            added = isInMyAgents(detail.item, myAgents),
            busy = detail.item.slug in state.busySlugs,
            addError = state.addErrors[detail.item.slug],
            actions = actions,
        )
    }
}

@Composable
private fun ReadyMadeCard(
    item: AgentCatalogItem,
    added: Boolean,
    busy: Boolean,
    addError: String?,
    actions: ReadyMadeActions,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = { actions.onOpenDetail(item) },
        shape = MaterialTheme.shapes.extraLarge,
        color = teamilyPalette().cardFill,
        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, teamilyPalette().border),
        modifier = Modifier.fillMaxWidth().testTag("ready_made_card_${item.slug}"),
    ) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.s14),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.s14)) {
                AgentAvatar(item.slug, null, size = MinTouchTarget, contentDescription = null)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = item.name,
                        style = DuaGenAITextStyles.cardTitle,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.description.ifBlank { stringResource(R.string.agents_mode_label, item.mode) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (addError != null) AddErrorText(addError)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AddOrChatButton(item, added, busy, actions, testTag = "ready_made_action_${item.slug}")
            }
        }
    }
}

/** Add, Adding, or Chat once the agent is in My agents. */
@Composable
private fun AddOrChatButton(
    item: AgentCatalogItem,
    added: Boolean,
    busy: Boolean,
    actions: ReadyMadeActions,
    testTag: String,
) {
    val cd = stringResource(if (added) R.string.agents_chat_cd else R.string.agents_ready_made_add_cd, item.name)
    DuaButton(
        onClick = { if (added) actions.onChat(item.slug, item.name) else actions.onAdd(item) },
        variant = if (added) DuaButtonVariant.Outline else DuaButtonVariant.Primary,
        enabled = !busy,
        modifier = Modifier.semantics { contentDescription = cd }.testTag(testTag),
    ) {
        Text(
            stringResource(
                when {
                    busy -> R.string.agents_ready_made_adding
                    added -> R.string.agents_chat_action
                    else -> R.string.agents_ready_made_add
                },
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun AddErrorText(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

/** Everything about one ready-made agent before it is added, its instructions included. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadyMadeDetailSheet(
    detail: ReadyMadeDetail,
    added: Boolean,
    busy: Boolean,
    addError: String?,
    actions: ReadyMadeActions,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val item = detail.item
    DuaSheet(
        onDismissRequest = actions.onCloseDetail,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        modifier = Modifier.testTag("ready_made_detail"),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.s14),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.s14),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AgentAvatar(item.slug, null, size = MinTouchTarget, contentDescription = null)
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
            }
            // Only the text scrolls, so Close and Add stay in reach under long instructions.
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                if (item.description.isNotBlank()) {
                    Text(item.description, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                }
                Text(
                    text = stringResource(R.string.agents_ready_made_prompt_heading),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                when {
                    detail.error != null -> {
                        AgentCatalogErrorRow(detail.error.asString(), onRetry = { actions.onOpenDetail(item) })
                    }

                    detail.instructions == null -> {
                        AgentCatalogLoadingRow()
                    }

                    else -> {
                        Text(
                            text = detail.instructions.ifBlank { stringResource(R.string.agents_ready_made_no_prompt) },
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (addError != null) AddErrorText(addError)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd, Alignment.End),
            ) {
                DuaButton(
                    onClick = actions.onCloseDetail,
                    variant = DuaButtonVariant.Outline,
                    modifier = Modifier.testTag("ready_made_detail_close"),
                ) {
                    Text(stringResource(R.string.close), maxLines = 1)
                }
                AddOrChatButton(item, added, busy, actions, testTag = "ready_made_detail_action")
            }
        }
    }
}

private val previewReadyMade =
    ReadyMadeAgentsState(
        showing = true,
        items =
            listOf(
                AgentCatalogItem(
                    "preview-reviewer",
                    "Code Reviewer",
                    "Reviews a diff for bugs and risky changes.",
                    installed = true,
                ),
                AgentCatalogItem(
                    "study-tutor",
                    "Study Tutor",
                    "Explains a topic step by step and checks what you learned.",
                ),
            ),
    )

@Preview(name = "Ready-made agents, light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ReadyMadeAgentsLight() =
    DuaGenAITheme(darkTheme = false) {
        AgentsScreen(readyMade = previewReadyMade)
    }

@Preview(name = "Ready-made agents, dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ReadyMadeAgentsDark() =
    DuaGenAITheme(darkTheme = true) {
        AgentsScreen(readyMade = previewReadyMade)
    }
