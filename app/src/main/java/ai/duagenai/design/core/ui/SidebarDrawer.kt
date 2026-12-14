package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.duaavatar.DuaMark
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartDisplay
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/* ============================================================================
 *  Dua Gen AI — Sidebar drawer (canvas `Sidebar`)
 *
 *    Dua mark · "Dua AI"
 *    Friend groups, Code, Tasks, Make, Computers,
 *    then Library / Images / Videos / Meetings with a "Soon" chip
 *    (14 Dec 2026: only Tasks and Make show; the rest are hidden for now,
 *    see DuaFeatures)
 *    footer: Me avatar · settings circle · new-chat circle
 *
 *  No chat history and no search here (owner decision, 10 Dec 2026): chats
 *  live on the Chats tab, and Global search opens from the tabs' search
 *  circles. Me is the avatar in the footer, not a row. The sheet is
 *  `surface-card` with rounded right corners; there is no close X (scrim,
 *  swipe and system Back close it).
 * ==========================================================================*/

/**
 * Every destination the drawer offers.
 *
 * [comingSoon] rows have no screen yet: each carries a "Soon" chip, a tap
 * shows the shared "Jaldi aa raha hai" snackbar, the drawer stays open, and
 * `onSelect` is NOT called.
 *
 * [NewChat] and [Me] are not rows: they are the footer's new-chat circle and
 * avatar, which fire the same `onSelect`.
 */
enum class DrawerDestination(@StringRes val labelRes: Int, val comingSoon: Boolean = false) {
    NewChat(R.string.drawer_dest_new_chat),
    Me(R.string.drawer_dest_me),
    FriendGroups(R.string.drawer_dest_friend_groups),
    Code(R.string.drawer_dest_code),
    Tasks(R.string.dua_bar_tasks),
    Make(R.string.dua_bar_make),
    Computer(R.string.drawer_dest_computer),
    Library(R.string.drawer_dest_library, comingSoon = true),
    Images(R.string.drawer_dest_images, comingSoon = true),
    Videos(R.string.drawer_dest_videos, comingSoon = true),
    Meetings(R.string.drawer_dest_meetings, comingSoon = true),
}

/**
 * The rows of the list, top to bottom (canvas order), minus the parts hidden
 * for now in [DuaFeatures] (owner decision, 14 Dec 2026).
 */
private fun drawerRows(): List<DrawerDestination> = DrawerDestination.entries.filter {
    it != DrawerDestination.NewChat && it != DrawerDestination.Me && isDrawerRowShown(it)
}

/** False for a row whose screen is hidden for now; see [DuaFeatures]. */
internal fun isDrawerRowShown(destination: DrawerDestination): Boolean = when (destination) {
    DrawerDestination.FriendGroups -> DuaFeatures.friends
    DrawerDestination.Code -> DuaFeatures.code
    DrawerDestination.Computer -> DuaFeatures.computers
    else -> !destination.comingSoon || DuaFeatures.soonRows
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
 * @param onSelect fired by the rows, the Me avatar and the new-chat circle.
 *   Coming-soon rows never reach it.
 * @param onOpenProfile fired by the footer settings circle (opens Settings).
 * @param userName the signed-in name; its first letter fills the Me avatar.
 * @param userPhotoPath the profile photo, shown in the Me avatar when set.
 */
@Composable
fun SidebarDrawer(
    signedIn: Boolean,
    onSelect: (DrawerDestination) -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
    userName: String = "",
    userPhotoPath: String? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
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
            .fillMaxWidth(),
        drawerContainerColor = palette.bgSurface,
        drawerShape = DrawerShape,
    ) {
        Box(Modifier.fillMaxHeight()) {
            Column(Modifier.fillMaxHeight().navigationBarsPadding()) {

                /* ---------- Dua mark + "Dua AI" ---------- */
                Row(
                    modifier = Modifier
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
                        modifier = Modifier.weight(1f).testTag("drawer_title"),
                    )
                }

                /* ---------- rows ---------- */
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = spacing.smd),
                ) {
                    items(drawerRows()) { destination ->
                        DrawerNavItem(
                            destination = destination,
                            onClick = {
                                if (destination.comingSoon) showComingSoon() else onSelect(destination)
                            },
                        )
                    }
                }

                /* ---------- footer: Me · settings · new chat ---------- */
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = spacing.lg, end = spacing.lg, top = spacing.s12, bottom = spacing.xxl),
                    horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Not plain "Me": the closed drawer stays composed, and the top bar
                    // avatar already owns the "Me" label.
                    val meCd = stringResource(R.string.drawer_me_cd)
                    Surface(
                        onClick = { onSelect(DrawerDestination.Me) },
                        shape = CircleShape,
                        color = palette.bgSurface,
                        modifier = Modifier
                            .size(sizes.touchTarget)
                            .testTag("drawer_me")
                            .semantics { contentDescription = meCd },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            DuaMeAvatar(photoPath = userPhotoPath, userName = userName)
                        }
                    }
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
                    Spacer(Modifier.weight(1f))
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

/** Canvas `aside`: square on the left edge, `sheet-radius` on the right. */
private val DrawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)

/** Keeps the coming-soon snackbar above the footer row. */
private val DrawerFooterClearance = 88.dp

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
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .sizeIn(minHeight = sizes.touchTarget)
            .padding(start = spacing.smd, end = spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = when (destination) {
            DrawerDestination.FriendGroups -> Icons.Outlined.Group
            DrawerDestination.Code -> Icons.Outlined.Code
            DrawerDestination.Tasks -> Icons.Outlined.Checklist
            DrawerDestination.Make -> Icons.Outlined.EditNote
            DrawerDestination.Computer -> Icons.Outlined.Computer
            DrawerDestination.Library -> Icons.Outlined.Book
            DrawerDestination.Images -> Icons.Outlined.Image
            DrawerDestination.Videos -> Icons.Outlined.SmartDisplay
            DrawerDestination.Meetings -> Icons.Outlined.GraphicEq
            // Not rows: the footer's avatar and new-chat circle.
            DrawerDestination.Me, DrawerDestination.NewChat -> Icons.Outlined.EditNote
        }
        val ink = if (destination.comingSoon) scheme.onSurfaceVariant else scheme.onSurface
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
        if (destination.comingSoon) {
            Surface(shape = CircleShape, color = teamilyPalette().navTabFill) {
                Text(
                    text = stringResource(R.string.drawer_soon_tag),
                    style = DuaGenAITextStyles.meta,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.smd, vertical = spacing.xxs),
                )
            }
        }
    }
}

@Preview(name = "Drawer — light", showBackground = true, widthDp = 304, heightDp = 844)
@Composable
private fun DrawerLight() = DuaGenAITheme(darkTheme = false) {
    SidebarDrawer(signedIn = true, onSelect = {}, onOpenProfile = {}, userName = "Dua")
}

@Preview(name = "Drawer — dark", showBackground = true, widthDp = 304, heightDp = 844)
@Composable
private fun DrawerDark() = DuaGenAITheme(darkTheme = true) {
    SidebarDrawer(signedIn = false, onSelect = {}, onOpenProfile = {})
}
