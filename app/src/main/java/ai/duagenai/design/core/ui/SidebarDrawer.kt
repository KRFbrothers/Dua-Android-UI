package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaAnimatedVisibility
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyMotion
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DismissibleDrawerSheet
import androidx.compose.material3.DismissibleNavigationDrawer
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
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
 *    Dua mark · "Dua AI"
 *    channels (Dua-Duet `ChannelsDrawerSheet`): the Everything card, which opens the
 *      Everything Hub (owner decision 28 Dec 2026), then the
 *      other channels on a branch line, ungrouped first, then each group
 *    Make (Computers is in the dock, owner decision 28 Dec 2026; tasks
 *      moved to the Everything Hub, owner decision 22 Dec 2026)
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
 * @param channels the owner's chat channels (Everything first, server order);
 *   empty signed out, and then only the Everything card is drawn.
 * @param onOpenChannel opens a channel's chat.
 * @param onNewChannel the "New channel" row at the end of the channel tree.
 * @param onOpenEverything the Everything card, there signed out too: opens the Everything Hub.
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
    onOpenChannel: (ChatChannel) -> Unit = {},
    onNewChannel: () -> Unit = {},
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
                // ---------- Dua mark + "Dua AI" ----------
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = spacing.lg, end = spacing.lg, top = spacing.lg, bottom = spacing.smd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(sizes.touchTarget)
                            .clip(CircleShape)
                            .background(palette.primarySoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        DuaMark(size = 28.dp)
                    }
                    Spacer(Modifier.width(spacing.s12))
                    Text(
                        text = stringResource(R.string.dua_ai_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .weight(1f, fill = false)
                                .semantics { heading() }
                                .testTag("drawer_title"),
                    )
                    Spacer(Modifier.width(spacing.smd))
                    VerifiedCheck()
                }

                HorizontalDivider(
                    color = palette.border,
                    modifier = Modifier.padding(horizontal = spacing.lg),
                )

                // ---------- channels, then rows ----------
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = spacing.smd),
                ) {
                    item(key = "drawer_channels") {
                        ChannelsTree(
                            channels = channels,
                            onOpenChannel = onOpenChannel,
                            onNewChannel = onNewChannel,
                            onOpenEverything = onOpenEverything,
                        )
                    }
                    item(key = "drawer_channels_divider") {
                        HorizontalDivider(
                            color = palette.border,
                            modifier = Modifier.padding(horizontal = spacing.smd, vertical = spacing.smd),
                        )
                    }
                    items(drawerRows()) { destination ->
                        DrawerNavItem(
                            destination = destination,
                            onClick = { onSelect(destination) },
                        )
                    }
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

/** One row (canvas `dw-srow`): outline icon, label, and a "Soon" chip on coming-soon rows. */
@Composable
private fun DrawerNavItem(
    destination: DrawerDestination,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .sizeIn(minHeight = sizes.touchTarget)
                .padding(start = spacing.smd, end = spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon =
            when (destination) {
                DrawerDestination.Make -> DuaIcons.SquarePen

                // Not rows: the footer's avatar and new-chat circle.
                DrawerDestination.Me, DrawerDestination.NewChat -> DuaIcons.SquarePen
            }
        val ink = scheme.onSurface
        Icon(icon, contentDescription = null, modifier = Modifier.size(sizes.iconLg), tint = ink)
        Spacer(Modifier.width(spacing.s12))
        Text(
            text = stringResource(destination.labelRes),
            style = DuaGenAITextStyles.cardTitle,
            color = ink,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Channel tiles and the Everything card, as Dua-Duet `ChannelsDrawerSheet` draws them. */
private val DrawerChatPillHeight = 58.dp
private val EverythingTileSize = 34.dp
private val ChannelTileSize = 32.dp
private val ChannelTileIconSize = 18.dp
private val ChannelBranchWidth = 22.dp

/** How much of a channel's own colour fills its tile. */
private const val CHANNEL_TILE_ALPHA = 0.16f

/**
 * The channel tree: the Everything card (tap opens the Everything Hub, its arrow folds the other channels away), then
 * the other channels on a branch line, ungrouped first and then each group under its name.
 */
@Composable
private fun ChannelsTree(
    channels: List<ChatChannel>,
    onOpenChannel: (ChatChannel) -> Unit,
    onNewChannel: () -> Unit,
    onOpenEverything: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(true) }
    val reduceMotion = rememberReduceMotion()
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else TeamilyMotion.standardSpring(),
        label = "channels_chevron",
    )
    val everything = channels.firstOrNull { it.everything }
    val others = channels.filter { it !== everything }

    Column(Modifier.fillMaxWidth().padding(top = spacing.smd)) {
        val title = everything?.title.orEmpty().ifBlank { stringResource(R.string.drawer_everything_title) }
        val needsOwner = LocalTasksAttention.current
        val openCd = if (needsOwner) stringResource(R.string.needs_you_cd, title) else title
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = scheme.surfaceVariant,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clickable(role = Role.Button, onClick = onOpenEverything)
                            .testTag("drawer_channel_everything")
                            .semantics { contentDescription = openCd }
                            .padding(start = spacing.s14, end = spacing.smd, top = spacing.md, bottom = spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Surface(
                        shape = TeamilyChannelTileShape,
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                        modifier = Modifier.size(EverythingTileSize),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                DuaIcons.Layers,
                                contentDescription = null,
                                modifier = Modifier.size(ChannelTileIconSize),
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (needsOwner) DuaAttentionDot(Modifier.testTag("drawer_everything_dot"))
                        }
                        Text(
                            text =
                                if (expanded || channels.isEmpty()) {
                                    stringResource(R.string.drawer_everything_subtitle)
                                } else {
                                    pluralStringResource(R.plurals.drawer_channels_hidden, others.size, others.size)
                                },
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (channels.isNotEmpty()) {
                    val foldRes =
                        if (expanded) {
                            R.string.drawer_everything_expanded_cd
                        } else {
                            R.string.drawer_everything_collapsed_cd
                        }
                    val foldCd = stringResource(foldRes, title)
                    Box(
                        Modifier
                            .size(width = LocalDuaGenAISizes.current.strokeThin, height = EverythingTileSize)
                            .background(palette.border),
                    )
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier =
                            Modifier
                                .padding(end = spacing.xs)
                                .testTag("drawer_channels_fold")
                                .semantics { contentDescription = foldCd },
                    ) {
                        Icon(
                            DuaIcons.ChevronDown,
                            contentDescription = null,
                            tint = scheme.onSurface,
                            modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg).rotate(chevronRotation),
                        )
                    }
                }
            }
        }

        DuaAnimatedVisibility(visible = expanded && channels.isNotEmpty(), reduceMotion = reduceMotion) {
            Column(Modifier.fillMaxWidth().padding(top = spacing.smd)) {
                val ungrouped = others.filter { it.group.isNullOrBlank() }
                val groups = others.filter { !it.group.isNullOrBlank() }.groupBy { it.group.orEmpty() }
                ungrouped.forEach { channel ->
                    ChannelRow(channel, isLast = false, onOpen = { onOpenChannel(channel) })
                }
                groups.forEach { (group, members) ->
                    ChannelGroupLabel(group)
                    members.forEach { channel ->
                        ChannelRow(channel, isLast = false, onOpen = { onOpenChannel(channel) })
                    }
                }
                NewChannelRow(onClick = onNewChannel)
            }
        }
    }
}

private val TeamilyChannelTileShape = DuagenAIShapeTokens.iconTile

/** A group name on the branch line, above that group's channels. */
@Composable
private fun ChannelGroupLabel(group: String) {
    val spacing = LocalDuaGenAISpacing.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        ChannelBranchConnector(lineColor = teamilyPalette().border, tick = false, isLast = false)
        Text(
            text = group.uppercase(),
            style = DuaGenAITextStyles.sectionLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .padding(start = spacing.md, top = spacing.smd, bottom = spacing.xs)
                    .semantics { heading() }
                    .testTag("drawer_channel_group_$group"),
        )
    }
}

/** One channel on the branch line : the icon on a soft tile in the channel's colour, title, subtitle. */
@Composable
private fun ChannelRow(
    channel: ChatChannel,
    isLast: Boolean,
    onOpen: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val title = channel.title.ifBlank { stringResource(R.string.drawer_channel_untitled) }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        ChannelBranchConnector(lineColor = palette.border, tick = true, isLast = isLast)
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .testTag("drawer_channel_${channel.id}")
                    .sizeIn(minHeight = LocalDuaGenAISizes.current.touchTarget)
                    .clip(MaterialTheme.shapes.large)
                    .clickable(role = Role.Button, onClick = onOpen)
                    .padding(horizontal = spacing.md, vertical = spacing.smd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            Surface(
                shape = TeamilyChannelTileShape,
                color = channelTint(channel.color).copy(alpha = CHANNEL_TILE_ALPHA),
                modifier = Modifier.size(ChannelTileSize),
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
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (channel.subtitle.isNotBlank()) {
                    Text(
                        text = channel.subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Dua-Duet `drawer_new_channel_button`: the last branch, a "+" tile and "New channel". */
@Composable
private fun NewChannelRow(onClick: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        ChannelBranchConnector(lineColor = palette.border, tick = true, isLast = true)
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .testTag("drawer_new_channel_button")
                    .sizeIn(minHeight = LocalDuaGenAISizes.current.touchTarget)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = spacing.md, vertical = spacing.smd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            Surface(
                shape = TeamilyChannelTileShape,
                color = palette.accentSoft,
                contentColor = palette.accentText,
                modifier = Modifier.size(ChannelTileSize),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(DuaIcons.Plus, contentDescription = null, modifier = Modifier.size(ChannelTileIconSize))
                }
            }
            Text(
                text = stringResource(R.string.drawer_new_channel),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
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
    return when (key) {
        "clay" -> palette.accentText
        "ember" -> palette.tileBrown
        "blue" -> palette.tileBlue
        "green" -> palette.tileMint
        "violet" -> palette.tileViolet
        "pink" -> palette.tilePink
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/** Dua-Duet `ChannelBranchConnector`: the tree line beside a channel; the last one curves into its row. */
@Composable
private fun ChannelBranchConnector(
    lineColor: Color,
    tick: Boolean,
    isLast: Boolean,
) {
    Canvas(Modifier.width(ChannelBranchWidth).fillMaxHeight()) {
        val strokePx = 1.5.dp.toPx()
        val x = size.width * 0.45f
        val midY = size.height * 0.5f
        if (!isLast) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = strokePx, cap = StrokeCap.Round)
            if (tick) {
                drawLine(
                    lineColor,
                    Offset(x, midY),
                    Offset(size.width, midY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }
        } else {
            val corner = 6.dp.toPx()
            val path =
                Path().apply {
                    moveTo(x, 0f)
                    lineTo(x, (midY - corner).coerceAtLeast(0f))
                    quadraticTo(x, midY, x + corner, midY)
                    lineTo(size.width, midY)
                }
            drawPath(path, lineColor, style = Stroke(width = strokePx, cap = StrokeCap.Round))
        }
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
