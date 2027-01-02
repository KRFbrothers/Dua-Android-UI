package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DismissibleDrawerSheet
import androidx.compose.material3.DismissibleNavigationDrawer
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/* ============================================================================
 *  Dua — Sidebar drawer (canvas `Sidebar`)
 *
 *    Dua's name in the glass pill of a chat's top bar
 *    one clean list (owner decision 30 Dec 2026): Everything, which opens the
 *      Everything Hub (owner decision 28 Dec 2026), then Tasks (owner decision
 *      2 Jan 2027), Next Actions, Schedule, Notifications and Make (Computers is
 *      in the dock, owner decision 28 Dec 2026)
 *    Channels, with "+" for a new one (Dua-Duet `ChannelsDrawerSheet`):
 *      ungrouped first, then each group under its name
 *    footer: Me avatar · green "Chat" pill (new chat) · settings circle
 *
 *  No chat history and no search here (owner decision, 10 Dec 2026): chats
 *  live on the Chats tab, and Global search opens from the tabs' search
 *  circles. Me is the avatar in the footer, not a row. The sheet
 *  lies on the canvas behind the screen ([SidebarHost]); there is no close X
 *  (the screen's visible strip, a swipe and system Back close it).
 * ==========================================================================*/

/**
 * Every destination the drawer offers. The hidden Code row and the "Soon"
 * rows (Library, Images, Videos, Meetings) were deleted (owner, 19 Dec 2026,
 * Dua-Duet audit group A). Computers moved to the dock (owner, 28 Dec 2026).
 *
 * [NewChat] and [Me] are not rows: they are the footer's new-chat circle and
 * avatar, which fire the same `onSelect`.
 */
enum class DrawerDestination(
    @StringRes val labelRes: Int,
) {
    NewChat(R.string.drawer_dest_new_chat),
    Me(R.string.drawer_dest_me),
    Tasks(R.string.tasks_title),
    NextActions(R.string.next_actions_title),
    Schedule(R.string.schedule_title),
    Notifications(R.string.notifications_title),
    Make(R.string.dua_bar_make),
}

/** The rows of the list, top to bottom (canvas order). */
private fun drawerRows(): List<DrawerDestination> =
    DrawerDestination.entries.filter {
        it != DrawerDestination.NewChat && it != DrawerDestination.Me
    }

/** The drawer's width cap (approved design: 300dp, home strip visible beside it). */
val DRAWER_MAX_WIDTH = 300.dp

/** How far the open sidebar shrinks the screen, as Dua-Duet does. */
private const val SIDEBAR_SCREEN_SCALE = 0.96f

/** The pushed screen's corner radius when the sidebar is fully open. */
private val SidebarScreenCorner = 28.dp

/** How far left the sheet starts, so it slides in slower than the screen moves. */
private val SidebarParallax = 48.dp

/**
 * The Sidebar behind the app (owner decision 23 Dec 2026, Dua-Duet): the screen follows the finger to the
 * side as a dimmed card with a hairline, and the sheet is uncovered under it. The strip of the screen that stays
 * in view, a swipe back and system Back close it.
 *
 * [DismissibleNavigationDrawer] moves the screen and owns the gesture. It draws the sheet over the screen, so the
 * sheet is clipped to the part the screen has uncovered.
 */
@Composable
fun SidebarHost(
    drawerState: DrawerState,
    gesturesEnabled: Boolean,
    drawerContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    val scrim = DrawerDefaults.scrimColor
    val hairline = MaterialTheme.colorScheme.outline
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var sheetWidth by remember { mutableIntStateOf(0) }
    val inputModeManager = LocalInputModeManager.current
    val drawerFocusRequester = remember { FocusRequester() }
    val contentFocusRequester = remember { FocusRequester() }
    var wasOpen by remember { mutableStateOf(drawerState.isOpen) }

    // 0 closed, 1 open. Read only while drawing, so a drag does not recompose the screen.
    fun openFraction(): Float {
        val offset = drawerState.currentOffset
        return if (sheetWidth == 0 || offset.isNaN()) 0f else (1f + offset / sheetWidth).coerceIn(0f, 1f)
    }

    // Derived boolean so dragging flips gating once at drag start/end without per-frame recomposition.
    val drawerHidden by remember(drawerState) {
        derivedStateOf {
            drawerState.isClosed &&
                drawerState.targetValue == DrawerValue.Closed &&
                !drawerState.isAnimationRunning &&
                openFraction() <= 0.001f
        }
    }

    LaunchedEffect(drawerState.isOpen) {
        if (drawerState.isOpen) {
            drawerFocusRequester.requestFocus()
        } else if (wasOpen && inputModeManager.inputMode == InputMode.Keyboard) {
            // For a hardware keyboard only. After a touch the one thing that takes focus is a text field,
            // and that opened the soft keyboard over the screen.
            contentFocusRequester.requestFocus()
        }
        wasOpen = drawerState.isOpen
    }

    DismissibleNavigationDrawer(
        modifier =
            modifier
                .fillMaxSize()
                .background(palette.bgCanvas)
                .onPreviewKeyEvent { event ->
                    if (drawerState.isOpen && event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                        scope.launch { drawerState.close() }
                        true
                    } else {
                        false
                    }
                },
        drawerState = drawerState,
        gesturesEnabled = gesturesEnabled,
        drawerContent = {
            Box(
                Modifier
                    .onSizeChanged { sheetWidth = it.width }
                    .clipToBounds()
                    .graphicsLayer {
                        val offset = drawerState.currentOffset
                        if (!offset.isNaN()) {
                            val shift = -offset - SidebarParallax.toPx() * (1f - openFraction())
                            translationX = if (rtl) -shift else shift
                        }
                    }.then(
                        if (drawerHidden) {
                            Modifier.clearAndSetSemantics { hideFromAccessibility() }
                        } else {
                            Modifier
                        },
                    ).focusRequester(drawerFocusRequester)
                    .focusProperties {
                        if (drawerHidden) {
                            canFocus = false
                            onEnter = { cancelFocusChange() }
                        }
                    }.focusGroup(),
            ) {
                drawerContent()
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val open = openFraction()
                        val scale = 1f - (1f - SIDEBAR_SCREEN_SCALE) * open
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f)
                        clip = open > 0f
                        shape = RoundedCornerShape(SidebarScreenCorner * open)
                    }.drawWithContent {
                        drawContent()
                        val open = openFraction()
                        if (open > 0f) {
                            drawRect(color = scrim, alpha = open)
                            // Half of the stroke falls outside the clip, so it is drawn twice as wide.
                            drawRoundRect(
                                color = hairline,
                                alpha = open,
                                cornerRadius = CornerRadius(SidebarScreenCorner.toPx() * open),
                                style = Stroke(sizes.strokeThin.toPx() * 2),
                            )
                        }
                    }.then(
                        if (drawerState.isOpen) {
                            Modifier.clearAndSetSemantics { hideFromAccessibility() }
                        } else {
                            Modifier
                        },
                    ).focusProperties {
                        if (drawerState.isOpen) {
                            canFocus = false
                            onEnter = { cancelFocusChange() }
                        }
                    }.focusGroup(),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .focusRequester(contentFocusRequester)
                        .focusRestorer()
                        .focusGroup(),
                ) {
                    content()
                }
            }
            if (drawerState.isOpen) {
                val closeCd = stringResource(R.string.drawer_close_cd)
                // Over the strip of the screen still in view: it takes the taps, and a drag on it still closes.
                Box(
                    Modifier
                        .layout { measurable, constraints ->
                            val width = (constraints.maxWidth - sheetWidth).coerceAtLeast(0)
                            val strip = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                            layout(strip.width, strip.height) { strip.place(0, 0) }
                        }.clickable(
                            interactionSource = null,
                            indication = null,
                            role = Role.Button,
                        ) { scope.launch { drawerState.close() } }
                        .semantics { contentDescription = closeCd },
                )
            }
        }
    }
    // Added only while open, so it comes before the screens' own Back.
    if (drawerState.isOpen) {
        BackHandler { scope.launch { drawerState.close() } }
    }
}

/**
 * The drawer sheet. Rendered inside [SidebarHost], which supplies the gesture and the open/close animation.
 *
 * @param signedIn whether a session exists; read out on the settings circle
 *   ("Settings, Signed in" / "Settings, Not signed in").
 * @param onSelect fired by the rows, the Me avatar and the new-chat circle.
 *   Coming-soon rows never reach it.
 * @param onOpenProfile fired by the footer settings circle (opens Settings).
 * @param userName the signed-in name; its first letter fills the Me avatar.
 * @param userPhotoPath the profile photo, shown in the Me avatar when set.
 * @param channels the owner's chat channels (Everything first, server order); empty signed out, and until they
 *   are read.
 * @param channelsLoadEnded whether the last read of [channels] is over: an empty list then could not be read.
 * @param onOpenChannel opens a channel's chat.
 * @param onNewChannel the "+" beside Channels.
 * @param onRetryChannels reads [channels] again after a failure.
 * @param onSignIn the signed-out Sidebar's button in place of the channels.
 * @param onOpenEverything the Everything row, there signed out too: opens the Everything Hub.
 */
@Composable
fun SidebarDrawer(
    signedIn: Boolean,
    onSelect: (DrawerDestination) -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
    userName: String = "",
    userPhotoPath: String? = null,
    channels: List<ChatChannel> = emptyList(),
    channelsLoadEnded: Boolean = false,
    onOpenChannel: (ChatChannel) -> Unit = {},
    onNewChannel: () -> Unit = {},
    onRetryChannels: () -> Unit = {},
    onSignIn: () -> Unit = {},
    onOpenEverything: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()

    DismissibleDrawerSheet(
        // Capped first, then filling: on a phone the home screen stays
        // visible as a strip beside the sheet, and a narrow multi-window pane
        // still uses the whole window.
        modifier =
            modifier
                .widthIn(max = DRAWER_MAX_WIDTH)
                .fillMaxWidth(),
        drawerContainerColor = palette.bgCanvas,
    ) {
        Box(Modifier.fillMaxHeight()) {
            Column(Modifier.fillMaxHeight().navigationBarsPadding()) {
                // ---------- Dua's name ----------
                ChatNamePill(
                    name = stringResource(R.string.dua_ai_title),
                    onClick = null,
                    onClickLabel = null,
                    modifier =
                        Modifier
                            .statusBarsPadding()
                            .padding(start = spacing.lg, end = spacing.lg, top = spacing.smd)
                            .testTag("drawer_title")
                            .semantics(mergeDescendants = true) {},
                    verified = true,
                    duaFace = true,
                )

                // ---------- the list: places first, then channels ----------
                LazyColumn(
                    modifier = Modifier.weight(1f).drawerListFade(palette.bgCanvas),
                    contentPadding =
                        PaddingValues(
                            start = spacing.s12,
                            end = spacing.s12,
                            top = DrawerListTopFade,
                            bottom = DrawerListBottomFade,
                        ),
                ) {
                    item(key = "drawer_everything") {
                        EverythingRow(
                            title = channels.firstOrNull { it.everything }?.title.orEmpty(),
                            onClick = onOpenEverything,
                        )
                    }
                    items(drawerRows()) { destination ->
                        DestinationRow(destination, onClick = { onSelect(destination) })
                    }
                    channelItems(
                        signedIn = signedIn,
                        channels = channels,
                        loadEnded = channelsLoadEnded,
                        onOpenChannel = onOpenChannel,
                        onNewChannel = onNewChannel,
                        onRetry = onRetryChannels,
                        onSignIn = onSignIn,
                    )
                }

                // ---------- footer: Me · new chat · settings ----------
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = spacing.lg, end = spacing.lg, top = spacing.s12, bottom = spacing.xxl),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Not plain "Me": the closed drawer stays composed, and the top bar
                    // avatar already owns the "Me" label.
                    val meCd = stringResource(R.string.drawer_me_cd)
                    Surface(
                        onClick = { onSelect(DrawerDestination.Me) },
                        shape = CircleShape,
                        color = palette.bgSurface,
                        border = BorderStroke(sizes.strokeThin, palette.border),
                        modifier =
                            Modifier
                                .size(sizes.touchTarget)
                                .testTag("drawer_me")
                                .semantics { contentDescription = meCd },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            DuaMeAvatar(photoPath = userPhotoPath, userName = userName)
                        }
                    }
                    // The green "Chat" pill in the middle starts a new chat.
                    val newChatCd = stringResource(R.string.drawer_new_chat_cd)
                    Surface(
                        onClick = { onSelect(DrawerDestination.NewChat) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier =
                            Modifier
                                .height(DrawerChatPillHeight)
                                .testTag("drawer_chat_pill")
                                .semantics(mergeDescendants = true) { contentDescription = newChatCd },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = spacing.lg),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                DuaIcons.SquarePen,
                                contentDescription = null,
                                modifier = Modifier.size(sizes.iconBase),
                            )
                            Spacer(Modifier.width(spacing.smd))
                            Text(
                                text = stringResource(R.string.drawer_chat_pill),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                            )
                        }
                    }
                    // One TalkBack label, e.g. "Settings, Not signed in".
                    val settingsLabel =
                        stringResource(
                            if (signedIn) {
                                R.string.drawer_settings_signed_in_cd
                            } else {
                                R.string.drawer_settings_signed_out_cd
                            },
                        )
                    DuaIconButton(onClick = onOpenProfile, contentDescription = settingsLabel) {
                        Icon(
                            DuaIcons.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconLg),
                        )
                    }
                }
            }
        }
    }
}

private val DrawerChatPillHeight = 58.dp

/** The column of every row's icon or tile, so all names start on one line. */
private val DrawerIconColumn = 32.dp
private val ChannelTileIconSize = 18.dp

/** How much of a channel's own colour fills its tile. */
internal const val CHANNEL_TILE_ALPHA = 0.16f

/** Rows fade out just below the name pill and above the footer; at rest the first and last row are clear of it. */
private val DrawerListTopFade = 16.dp
private val DrawerListBottomFade = 32.dp

private fun Modifier.drawerListFade(canvas: Color): Modifier =
    drawWithContent {
        drawContent()
        val top = DrawerListTopFade.toPx()
        val bottom = DrawerListBottomFade.toPx()
        val clear = canvas.copy(alpha = 0f)
        drawRect(
            brush = Brush.verticalGradient(listOf(canvas, clear), startY = 0f, endY = top),
            size = Size(size.width, top),
        )
        drawRect(
            brush = Brush.verticalGradient(listOf(clear, canvas), startY = size.height - bottom, endY = size.height),
            topLeft = Offset(0f, size.height - bottom),
            size = Size(size.width, bottom),
        )
    }

private fun DrawerDestination.icon(): ImageVector =
    when (this) {
        DrawerDestination.Tasks -> DuaIcons.CheckSquare

        DrawerDestination.NextActions -> DuaIcons.ListChecks

        DrawerDestination.Schedule -> DuaIcons.Clock

        DrawerDestination.Notifications -> DuaIcons.Bell

        DrawerDestination.Make -> DuaIcons.WandSparkles

        // Not rows: the footer's avatar and new-chat pill.
        DrawerDestination.Me, DrawerDestination.NewChat -> DuaIcons.SquarePen
    }

/** One row of the list: [leading] in the icon column, the title in up to two lines, and one line of [subtitle]. */
@Composable
private fun DrawerRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    titleEnd: (@Composable () -> Unit)? = null,
    leading: @Composable () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(DuagenAIShapeTokens.field)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = LocalDuaGenAISizes.current.touchTarget)
                .padding(spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Box(Modifier.size(DrawerIconColumn), contentAlignment = Alignment.Center) { leading() }
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = title,
                    style = DuaGenAITextStyles.chatRowTitle,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                titleEnd?.invoke()
            }
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = DuaGenAITextStyles.snippet,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DrawerRowIcon(icon: ImageVector) =
    Icon(
        icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
    )

/** One of [drawerRows]. Tasks has a dot while a task waits for the owner. */
@Composable
private fun DestinationRow(
    destination: DrawerDestination,
    onClick: () -> Unit,
) {
    val title = stringResource(destination.labelRes)
    val needsOwner = destination == DrawerDestination.Tasks && LocalTasksAttention.current
    val needsYouCd = stringResource(R.string.needs_you_cd, title)
    DrawerRow(
        title = title,
        onClick = onClick,
        modifier = if (needsOwner) Modifier.semantics { contentDescription = needsYouCd } else Modifier,
        titleEnd = { if (needsOwner) DuaAttentionDot(Modifier.testTag("drawer_tasks_dot")) },
    ) { DrawerRowIcon(destination.icon()) }
}

/** Everything: opens the Everything Hub. */
@Composable
private fun EverythingRow(
    title: String,
    onClick: () -> Unit,
) {
    val name = title.ifBlank { stringResource(R.string.drawer_everything_title) }
    DrawerRow(
        title = name,
        subtitle = stringResource(R.string.drawer_everything_subtitle),
        onClick = onClick,
        modifier = Modifier.testTag("drawer_channel_everything").semantics { contentDescription = name },
    ) { DrawerRowIcon(DuaIcons.Layers) }
}

/**
 * The Channels heading and what is under it: the channels, ungrouped first and then each group under its name, or why
 * there are none. The list the phone already has stays when a later read fails.
 */
private fun LazyListScope.channelItems(
    signedIn: Boolean,
    channels: List<ChatChannel>,
    loadEnded: Boolean,
    onOpenChannel: (ChatChannel) -> Unit,
    onNewChannel: () -> Unit,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
) {
    // The server always sends the Everything channel, so an empty list was not read.
    val read = channels.isNotEmpty()
    item(key = "drawer_channels_title") { ChannelsHeading(onNewChannel = onNewChannel.takeIf { read }) }
    when {
        !read && !signedIn -> {
            item(key = "drawer_channels_signed_out") {
                ChannelsNote(
                    text = stringResource(R.string.drawer_channels_signed_out),
                    action = stringResource(R.string.main_chat_sign_in),
                    onAction = onSignIn,
                    modifier = Modifier.testTag("drawer_channels_signed_out"),
                )
            }
        }

        !read && loadEnded -> {
            item(key = "drawer_channels_error") {
                ChannelsNote(
                    text = stringResource(R.string.drawer_channels_error),
                    action = stringResource(R.string.action_retry),
                    onAction = onRetry,
                    modifier = Modifier.testTag("drawer_channels_error"),
                    actionCd = stringResource(R.string.drawer_channels_retry_cd),
                    failed = true,
                )
            }
        }

        !read -> {
            item(key = "drawer_channels_loading") { ChannelsLoading() }
        }

        channels.all { it.everything } -> {
            item(key = "drawer_channels_empty") {
                ChannelsNote(
                    text = stringResource(R.string.drawer_channels_empty),
                    modifier = Modifier.testTag("drawer_channels_empty"),
                )
            }
        }

        else -> {
            val (ungrouped, grouped) = channels.filterNot { it.everything }.partition { it.group.isNullOrBlank() }
            items(ungrouped, key = { "drawer_channel_${it.id}" }) { ChannelRow(it, onOpenChannel) }
            grouped.groupBy { it.group.orEmpty() }.forEach { (group, members) ->
                item(key = "drawer_channel_group_$group") { ChannelGroupLabel(group) }
                items(members, key = { "drawer_channel_${it.id}" }) { ChannelRow(it, onOpenChannel) }
            }
        }
    }
}

/** "Channels" and the "+" that makes one, once the channels are read. */
@Composable
private fun ChannelsHeading(onNewChannel: (() -> Unit)?) {
    val spacing = LocalDuaGenAISpacing.current
    val touchTarget = LocalDuaGenAISizes.current.touchTarget
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = spacing.smd, start = spacing.smd).heightIn(min = touchTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.drawer_channels_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (onNewChannel != null) {
            val newChannelCd = stringResource(R.string.drawer_new_channel)
            IconButton(
                onClick = onNewChannel,
                modifier =
                    Modifier
                        .size(touchTarget)
                        .testTag("drawer_new_channel_button")
                        .semantics { contentDescription = newChannelCd },
            ) { DrawerRowIcon(DuaIcons.Plus) }
        }
    }
}

/** What stands in place of the channels, with a button when there is something to do about it. */
@Composable
private fun ChannelsNote(
    text: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
    actionCd: String? = action,
    failed: Boolean = false,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = spacing.smd, vertical = spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        DuaStatusMessage(
            text = text,
            style = DuaGenAITextStyles.chatReply,
            liveRegionMode = if (failed) LiveRegionMode.Assertive else LiveRegionMode.Polite,
        )
        if (action != null) {
            DuaButton(
                onClick = onAction,
                variant = DuaButtonVariant.Tonal,
                modifier =
                    Modifier
                        .heightIn(min = LocalDuaGenAISizes.current.touchTarget)
                        .semantics { contentDescription = actionCd.orEmpty() },
            ) { Text(text = action, style = DuaGenAITextStyles.pillLabel) }
        }
    }
}

/** Three placeholder channels while the first read is on its way. */
@Composable
private fun ChannelsLoading() {
    val spacing = LocalDuaGenAISpacing.current
    val fill = MaterialTheme.colorScheme.outlineVariant
    val loadingCd = stringResource(R.string.drawer_channels_loading)
    Column(
        Modifier.fillMaxWidth().testTag("drawer_channels_loading").semantics {
            contentDescription = loadingCd
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        listOf(112.dp to 148.dp, 84.dp to null, 96.dp to null).forEach { (title, subtitle) ->
            Row(
                modifier = Modifier.padding(spacing.smd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.s12),
            ) {
                Box(Modifier.size(DrawerIconColumn).background(fill, DuagenAIShapeTokens.iconTile))
                Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                    Box(Modifier.size(width = title, height = 12.dp).background(fill, CircleShape))
                    if (subtitle != null) {
                        Box(Modifier.size(width = subtitle, height = 10.dp).background(fill, CircleShape))
                    }
                }
            }
        }
    }
}

/** A group's name, above that group's channels. */
@Composable
private fun ChannelGroupLabel(group: String) {
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text = group,
        style = DuaGenAITextStyles.snippet.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .padding(start = spacing.smd, end = spacing.smd, top = spacing.smd, bottom = spacing.xs)
                .semantics { heading() }
                .testTag("drawer_channel_group_$group"),
    )
}

/** One channel: its icon on a soft tile in the channel's colour, title, subtitle. */
@Composable
private fun ChannelRow(
    channel: ChatChannel,
    onOpen: (ChatChannel) -> Unit,
) {
    DrawerRow(
        title = channel.title.ifBlank { stringResource(R.string.drawer_channel_untitled) },
        subtitle = channel.subtitle,
        onClick = { onOpen(channel) },
        modifier = Modifier.testTag("drawer_channel_${channel.id}"),
    ) {
        Surface(
            shape = DuagenAIShapeTokens.iconTile,
            color = channelTint(channel.color).copy(alpha = CHANNEL_TILE_ALPHA),
            modifier = Modifier.size(DrawerIconColumn),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(channelIconRes(channel.icon)),
                    contentDescription = null,
                    tint = channelTint(channel.color),
                    modifier = Modifier.size(ChannelTileIconSize),
                )
            }
        }
    }
}

/** The icon keys the New channel picker offers, in its order (each has a [channelIconRes] and a label). */
val CHANNEL_ICON_KEYS: List<String> =
    listOf(
        "chat",
        "mail",
        "code",
        "design",
        "plan",
        "task",
        "work",
        "travel",
        "money",
        "learn",
        "health",
        "home",
        "music",
        "bolt",
    )

/** Dua-Backend `CHANNEL_COLORS`, in the picker's order. */
val CHANNEL_COLOR_KEYS: List<String> = listOf("clay", "ember", "blue", "green", "violet", "pink", "gray")

/** The spoken name of an icon key in [CHANNEL_ICON_KEYS]. */
@StringRes
internal fun channelIconLabel(key: String): Int =
    when (key) {
        "mail" -> R.string.channel_icon_mail
        "code" -> R.string.channel_icon_code
        "design" -> R.string.channel_icon_design
        "plan" -> R.string.channel_icon_plan
        "task" -> R.string.channel_icon_task
        "work" -> R.string.channel_icon_work
        "travel" -> R.string.channel_icon_travel
        "money" -> R.string.channel_icon_money
        "learn" -> R.string.channel_icon_learn
        "health" -> R.string.channel_icon_health
        "home" -> R.string.channel_icon_home
        "music" -> R.string.channel_icon_music
        "bolt" -> R.string.channel_icon_bolt
        else -> R.string.channel_icon_chat
    }

/** The spoken name of a colour key in [CHANNEL_COLOR_KEYS]. */
@StringRes
internal fun channelColorLabel(key: String): Int =
    when (key) {
        "ember" -> R.string.channel_color_ember
        "blue" -> R.string.channel_color_blue
        "green" -> R.string.channel_color_green
        "violet" -> R.string.channel_color_violet
        "pink" -> R.string.channel_color_pink
        "gray" -> R.string.channel_color_gray
        else -> R.string.channel_color_clay
    }

/**
 * Dua Warm 5 vector drawable resource for a channel's `icon` key (`dua_chat_channels.icon`).
 * Backed by the Topic & Channel icons in [DuaIcons].
 */
@androidx.annotation.DrawableRes
internal fun channelIconRes(key: String): Int =
    when (key) {
        "everything" -> DuaIcons.topicAllChannels
        "chat" -> DuaIcons.topicMascot
        "mail", "email", "inbox" -> DuaIcons.topicEmail
        "code", "coding" -> DuaIcons.topicCodeWindow
        "design", "palette" -> DuaIcons.topicPalette
        "plan", "planning", "calendar", "schedule" -> DuaIcons.topicCalendar
        "task", "tasks" -> DuaIcons.topicChecklist
        "work" -> DuaIcons.topicBriefcase
        "travel", "trip" -> DuaIcons.topicPlane
        "money", "finance" -> DuaIcons.topicDollarSign
        "learn", "study", "book" -> DuaIcons.topicBook
        "health" -> DuaIcons.topicHeart
        "home" -> DuaIcons.topicHome
        "music" -> DuaIcons.topicMusic
        "bolt", "automation" -> DuaIcons.topicBolt
        else -> DuaIcons.topicFolder
    }

/** The token tint for a channel's `color` key (Dua-Backend `CHANNEL_COLORS`); an unknown key is muted ink. */
@Composable
internal fun channelTint(key: String): Color {
    val palette = teamilyPalette()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return when (key) {
        "clay" -> palette.accentText
        "ember" -> palette.tileBrown
        "blue" -> MaterialTheme.colorScheme.tertiary
        "green" -> if (isDark) palette.tileMint else palette.accentHover
        "violet" -> palette.violet
        "pink" -> palette.danger
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Preview(name = "Drawer — light", showBackground = true, widthDp = 304, heightDp = 844)
@Composable
private fun DrawerLight() =
    DuaGenAITheme(darkTheme = false) {
        SidebarDrawer(
            signedIn = true,
            onSelect = {},
            onOpenProfile = {},
            userName = "Dua",
            channels =
                listOf(
                    ChatChannel(id = "e", title = "Everything", icon = "everything", everything = true),
                    ChatChannel(
                        id = "m",
                        title = "Email checker",
                        icon = "mail",
                        color = "blue",
                        subtitle = "Important mails only",
                    ),
                    ChatChannel(id = "d", title = "Design", icon = "design", group = "Work"),
                    ChatChannel(id = "c", title = "Coding", icon = "code", color = "violet", group = "Work"),
                ),
        )
    }

@Preview(name = "Drawer — dark", showBackground = true, widthDp = 304, heightDp = 844)
@Composable
private fun DrawerDark() =
    DuaGenAITheme(darkTheme = true) {
        SidebarDrawer(signedIn = false, onSelect = {}, onOpenProfile = {})
    }
