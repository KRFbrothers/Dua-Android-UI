/*
 * `Enum.entries` is still an experimental stdlib API in Kotlin 1.9.24, and this
 * file reads `DrawerDestination.entries` to build the drawer's nav list. Opting
 * in here is the narrow, honest fix: the API is stable in practice and the
 * alternative (`values()`) allocates a fresh array on every recomposition.
 *
 * A `@file:` annotation must precede the `package` declaration.
 */
@file:OptIn(kotlin.ExperimentalStdlibApi::class)

package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilyShapes
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.ui.graphics.RectangleShape
import ai.duagenai.design.screens.ChatRow
import ai.duagenai.design.screens.HomeMode
import ai.duagenai.design.screens.ListErrorState
import ai.duagenai.design.screens.ListLoadingState

/* ============================================================================
 *  Dua Gen AI — Sidebar drawer
 *
 *  Laid out like the Dua Warm "SidebarDrawer" canvas card:
 *
 *    mint logo · "Dua Gen AI"
 *    [ Dua | Work ] full-width segmented toggle
 *    Friend groups, then Library / Images / Computer / Videos ("Jaldi" chip)
 *    divider · HISTORY · plain chat titles · "See all"
 *    settings circle · Search pill · new-chat circle
 *
 *  Reused instead of re-implemented: [ChatRow] for history (the same list Home
 *  renders) and the shared [DuaIconButton] / [DuaTitlePill]. A `surface-card`
 *  sheet with a hairline edge; there is no close X (scrim, swipe and system
 *  Back close it).
 * ==========================================================================*/

/**
 * Every destination the drawer offers.
 *
 * `Library`, `Images` and `Videos` have no screen yet
 * ([comingSoon] = true): each row carries a "Jaldi" tag, a tap shows the
 * shared "Jaldi aa raha hai" snackbar, the drawer stays open, and `onSelect`
 * is NOT called.
 *
 * [NewChat] is not a row: it is the new-chat circle in the footer, which
 * fires the same `onSelect`.
 */
enum class DrawerDestination(@StringRes val labelRes: Int, val comingSoon: Boolean = false) {
    NewChat(R.string.drawer_dest_new_chat),
    Me(R.string.drawer_dest_me),
    Tasks(R.string.dua_bar_tasks),
    Make(R.string.dua_bar_make),
    Computer(R.string.drawer_dest_computer),
    FriendGroups(R.string.drawer_dest_friend_groups),
    Library(R.string.drawer_dest_library, comingSoon = true),
    Images(R.string.drawer_dest_images, comingSoon = true),
    Videos(R.string.drawer_dest_videos, comingSoon = true),
}

/** The drawer's width cap (approved design: 300dp, home strip visible beside it). */
val DRAWER_MAX_WIDTH = 300.dp

/**
 * The drawer sheet. Rendered inside
 * [androidx.compose.material3.ModalNavigationDrawer], which supplies the scrim
 * and the open/close animation.
 *
 * @param signedIn whether a session exists; read out on the settings circle
 *   ("Settings, Signed in" / "Settings, Not signed in").
 * @param mode the current Home mode, shown as the active toggle segment.
 * @param history the same [ChatRow] list Home renders, so the two cannot drift.
 * @param onSelect fired by the new-chat circle and the Friend groups row.
 *   Coming-soon rows never reach it.
 * @param onModeChange fired by a toggle segment with THAT segment's mode.
 * @param onOpenChat fired by a history row, with that row's own id and title.
 * @param onOpenProfile fired by the footer settings circle (opens Settings).
 */
@Composable
fun SidebarDrawer(
    signedIn: Boolean,
    mode: HomeMode,
    history: List<ChatRow>,
    onSelect: (DrawerDestination) -> Unit,
    onModeChange: (HomeMode) -> Unit,
    onOpenChat: (chatId: String, title: String) -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Load state for the history list. Null treats [history] as already loaded.
     * The nav host passes the real [ConversationsUiState] so a first load shows
     * a spinner and a failure shows Retry, instead of "No conversations yet".
     */
    historyState: ConversationsUiState? = null,
    /** Retry a failed conversations load. */
    onRetryHistory: () -> Unit = {},
    /** Sign-in path for a non-retryable (401/403) conversations failure. */
    onSignIn: () -> Unit = {},
    /** The footer's Search pill. Null keeps the coming-soon snackbar. */
    onOpenSearch: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val edgeColor = palette.chromeEdge
    // Coming-soon taps answer inside the drawer itself: a snackbar in the app
    // Scaffold would sit behind the drawer's scrim and never be seen.
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val comingSoonText = stringResource(R.string.composer_coming_soon)
    val showComingSoon: () -> Unit = {
        snackbarScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(comingSoonText)
        }
    }

    ModalDrawerSheet(
        // Capped first, then filling: on a phone the home screen stays
        // visible as a strip beside the sheet, and a narrow multi-window pane
        // still uses the whole window.
        modifier = modifier
            .widthIn(max = DRAWER_MAX_WIDTH)
            .fillMaxWidth()
            .drawBehind {
                val x = size.width - 0.5.dp.toPx()
                drawLine(edgeColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
            },
        drawerContainerColor = palette.bgSurface,
        drawerShape = RectangleShape,
    ) {
        Box(Modifier.fillMaxHeight()) {
            Column(Modifier.fillMaxHeight().navigationBarsPadding()) {

                /* ---------- logo + title ---------- */
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = spacing.lg, end = spacing.lg, top = spacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(DrawerLogoSize)
                            .clip(TeamilyShapes.xs)
                            .background(palette.logoMint),
                    )
                    Spacer(Modifier.width(spacing.smd))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                /* ---------- Dua | Work toggle ---------- */
                DrawerModeToggle(
                    mode = mode,
                    onModeChange = onModeChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.lg, vertical = spacing.xs),
                )

                val effectiveHistoryState = historyState
                    ?: ConversationsUiState.Loaded(emptyList())
                // Nav rows, divider and history scroll together, so a short
                // screen still reaches every row above the fixed footer.
                LazyColumn(modifier = Modifier.weight(1f)) {
                    /* ---------- nav rows ---------- */
                    item { Spacer(Modifier.height(spacing.xs)) }
                    items(DrawerDestination.entries.filter { it != DrawerDestination.NewChat }) { destination ->
                        DrawerNavItem(
                            destination = destination,
                            onClick = {
                                if (destination.comingSoon) showComingSoon() else onSelect(destination)
                            },
                        )
                    }
                    item {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.smd),
                            thickness = sizes.strokeThin,
                            color = palette.drawerDivider,
                        )
                    }

                    /* ---------- history ---------- */
                    item {
                        Text(
                            text = stringResource(R.string.drawer_history_label),
                            style = DuaGenAITextStyles.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = spacing.s20, vertical = spacing.xs),
                        )
                    }
                    when (effectiveHistoryState) {
                        is ConversationsUiState.Loading -> item {
                            ListLoadingState(
                                contentDescription = stringResource(R.string.conversations_loading_cd),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 96.dp),
                                testTag = "drawer_history_loading",
                            )
                        }
                        is ConversationsUiState.Error -> item {
                            ListErrorState(
                                message = effectiveHistoryState.message,
                                onRetry = onRetryHistory,
                                retryable = effectiveHistoryState.retryable,
                                onSignIn = onSignIn,
                                retryContentDescription = stringResource(R.string.conversations_retry_cd),
                                signInContentDescription = stringResource(R.string.conversations_sign_in_cd),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = spacing.md),
                                testTag = "drawer_history_error",
                            )
                        }
                        is ConversationsUiState.Loaded -> if (history.isEmpty()) {
                            // No sample conversations are shipped: the history
                            // says so instead of listing chats that are not there.
                            item {
                                Text(
                                    text = stringResource(R.string.agent_no_conversations),
                                    style = DuaGenAITextStyles.tabLabel,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = sizes.touchTarget)
                                        .padding(horizontal = spacing.s20, vertical = spacing.md),
                                )
                            }
                        } else {
                            items(history) { row ->
                                DrawerHistoryRow(row = row, onClick = { onOpenChat(row.chatId, row.name) })
                            }
                            // No full history screen yet: "See all" answers
                            // like the other unbuilt destinations.
                            item {
                                Text(
                                    text = stringResource(R.string.drawer_see_all),
                                    style = DuaGenAITextStyles.tabLabel.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(role = Role.Button, onClick = showComingSoon)
                                        .sizeIn(minHeight = sizes.touchTarget)
                                        .padding(horizontal = spacing.s20, vertical = spacing.md),
                                )
                            }
                        }
                    }
                }

                /* ---------- footer: settings · Search · new chat ---------- */
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.lg, vertical = spacing.smd),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // One TalkBack label, e.g. "Settings, Not signed in".
                    val settingsLabel = stringResource(
                        if (signedIn) R.string.drawer_settings_signed_in_cd else R.string.drawer_settings_signed_out_cd,
                    )
                    DuaIconButton(onClick = onOpenProfile, contentDescription = settingsLabel) {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconLg),
                        )
                    }
                    // Opens the Search screen; without a handler it answers
                    // with the coming-soon snackbar.
                    val searchCd = stringResource(R.string.drawer_search_cd)
                    DuaTitlePill(
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = searchCd },
                        onClick = onOpenSearch ?: showComingSoon,
                        fillWidth = true,
                    ) {
                        Text(
                            text = searchCd,
                            style = DuaGenAITextStyles.tabLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    val newChatCd = stringResource(R.string.drawer_new_chat_cd)
                    Surface(
                        onClick = { onSelect(DrawerDestination.NewChat) },
                        shape = CircleShape,
                        color = palette.actionBlack,
                        contentColor = palette.onAction,
                        modifier = Modifier
                            .size(sizes.touchTarget)
                            .semantics { contentDescription = newChatCd },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.EditNote,
                                contentDescription = null,
                                modifier = Modifier.size(sizes.iconLg),
                            )
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = DrawerFooterClearance),
            )
        }
    }
}

/** The mint brand square beside the drawer title. */
private val DrawerLogoSize = 30.dp

/** Keeps the coming-soon snackbar above the footer row. */
private val DrawerFooterClearance = 72.dp

/**
 * The Dua | Work segmented control under the drawer title: the shared
 * [DuaSegmentedControl], full width, two equal cells. TalkBack hears "Switch to Dua/Work mode, Tab,
 * selected/not selected"; a tap reports THAT cell's mode.
 */
@Composable
private fun DrawerModeToggle(
    mode: HomeMode,
    onModeChange: (HomeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    DuaModeToggle(
        mode = mode,
        onModeChange = onModeChange,
        label = { stringResource(if (it == HomeMode.Dua) R.string.drawer_switch_to_dua else R.string.drawer_switch_to_agent) },
        contentDescription = {
            stringResource(
                if (it == HomeMode.Dua) R.string.drawer_switch_to_dua_talkback else R.string.drawer_switch_to_agent_talkback,
            )
        },
        modifier = modifier,
    )
}

/** One nav row: outline icon, label, and a "Jaldi" tag on coming-soon rows. */
@Composable
private fun DrawerNavItem(
    destination: DrawerDestination,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val iconTint = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .sizeIn(minHeight = DrawerNavRowHeight)
            .padding(start = spacing.s20, end = spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = when (destination) {
            DrawerDestination.FriendGroups -> Icons.Outlined.Group
            DrawerDestination.Library -> Icons.Outlined.Book
            DrawerDestination.Images -> Icons.Outlined.Image
            DrawerDestination.Computer -> Icons.Outlined.Computer
            DrawerDestination.Me -> Icons.Outlined.Person
            DrawerDestination.Tasks -> Icons.Outlined.Checklist
            DrawerDestination.Make -> Icons.Outlined.EditNote
            DrawerDestination.Videos -> Icons.Outlined.SmartDisplay
            // Not listed as a row (it is the Chat pill).
            DrawerDestination.NewChat -> Icons.AutoMirrored.Outlined.Chat
        }
        Icon(icon, contentDescription = null, modifier = Modifier.size(sizes.iconXl), tint = iconTint)
        Spacer(Modifier.width(spacing.lg))
        Text(
            text = stringResource(destination.labelRes),
            style = DuaGenAITextStyles.cardTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (destination.comingSoon) {
            Surface(shape = CircleShape, color = teamilyPalette().navTabFill) {
                Text(
                    text = stringResource(R.string.drawer_soon_tag),
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.smd, vertical = spacing.xs),
                )
            }
        }
    }
}

/** Nav row height in the approved design (52dp between rows). */
private val DrawerNavRowHeight = 52.dp

/** A history entry: the plain chat title, no avatar. */
@Composable
private fun DrawerHistoryRow(row: ChatRow, onClick: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Text(
        text = row.name,
        style = DuaGenAITextStyles.tabLabel,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .sizeIn(minHeight = sizes.touchTarget)
            .padding(horizontal = spacing.s20, vertical = spacing.md),
    )
}

@Preview(name = "Drawer — light", showBackground = true, widthDp = 304, heightDp = 844)
@Composable
private fun DrawerLight() = DuaGenAITheme(darkTheme = false) {
    SidebarDrawerPreview(
        historyState = ConversationsUiState.Loaded(emptyList()),
        history = PreviewDrawerHistory,
    )
}

@Preview(name = "Drawer — dark", showBackground = true, widthDp = 304, heightDp = 844)
@Composable
private fun DrawerDark() = DuaGenAITheme(darkTheme = true) {
    SidebarDrawerPreview(
        historyState = ConversationsUiState.Loaded(emptyList()),
        history = PreviewDrawerHistory,
    )
}

@Preview(name = "Drawer — loading — light", showBackground = true, widthDp = 304, heightDp = 844)
@Composable
private fun DrawerHistoryLoadingLight() = DuaGenAITheme(darkTheme = false) {
    SidebarDrawerPreview(historyState = ConversationsUiState.Loading)
}

@Preview(name = "Drawer — loading — dark", showBackground = true, widthDp = 304, heightDp = 844)
@Composable
private fun DrawerHistoryLoadingDark() = DuaGenAITheme(darkTheme = true) {
    SidebarDrawerPreview(historyState = ConversationsUiState.Loading)
}

@Preview(name = "Drawer — error — light", showBackground = true, widthDp = 304, heightDp = 844)
@Composable
private fun DrawerHistoryErrorLight() = DuaGenAITheme(darkTheme = false) {
    SidebarDrawerPreview(
        historyState = ConversationsUiState.Error("Conversations load nahi ho paye."),
    )
}

@Preview(name = "Drawer — error — dark", showBackground = true, widthDp = 304, heightDp = 844)
@Composable
private fun DrawerHistoryErrorDark() = DuaGenAITheme(darkTheme = true) {
    SidebarDrawerPreview(
        historyState = ConversationsUiState.Error("Conversations load nahi ho paye."),
    )
}

private val PreviewDrawerHistory = listOf(
    ChatRow("preview_q3", "Q3 launch plan"),
    ChatRow("preview_brief", "Competitor brief notes"),
    ChatRow("preview_copy", "Website copy rewrite"),
)

@Composable
private fun SidebarDrawerPreview(
    historyState: ConversationsUiState,
    history: List<ChatRow> = emptyList(),
) {
    SidebarDrawer(
        signedIn = false,
        mode = HomeMode.Dua,
        history = history,
        historyState = historyState,
        onSelect = {},
        onModeChange = {},
        onOpenChat = { _, _ -> },
        onOpenProfile = {},
    )
}
