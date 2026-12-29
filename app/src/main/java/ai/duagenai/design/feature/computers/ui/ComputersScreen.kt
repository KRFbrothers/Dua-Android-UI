package ai.duagenai.design.feature.computers.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaMenuCircle
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.feature.computers.data.ComputerItem
import ai.duagenai.design.feature.computers.data.PairCode
import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** The command the owner types on the computer, in the Dua helper's folder. */
internal fun pairCommand(code: String): String = "node dua-helper.mjs pair $code"

/**
 * Computers, drawn as Dua-Duet `ComputerScreen`: Close, the large title and Refresh on top;
 * then "Your computers", one muted 22dp card per linked computer (the computer icon with
 * an on/off dot, its name and folder count), "Checked at … · Check again", the "Add a
 * computer" card and "Missing something?", which explains how to link one. Add shows a
 * one-time pair code; tapping a computer asks before removing it. Duet's AI runs card and
 * "In the cloud" group are not here: the app has no list of runs or cloud machines.
 * Draws [uiState] only; loads nothing.
 */
@Composable
fun ComputersScreen(
    uiState: ComputersUiState,
    pairCode: PairCode?,
    onOpenDrawer: () -> Unit,
    onRetry: () -> Unit,
    onCheckAgain: () -> Unit,
    onAdd: () -> Unit,
    onDismissPairCode: () -> Unit,
    onRemove: (ComputerItem) -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    /** The shared dock; it floats over the list. */
    bottomBar: @Composable () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    var pendingRemoveId by rememberSaveable { mutableStateOf<String?>(null) }
    var showMissingHelp by rememberSaveable { mutableStateOf(false) }
    val glassSource = LocalGlassSource.current ?: rememberHazeState()
    // What the last row and the snackbar need to stay above the dock.
    val dockSpace = LocalDuaGenAISizes.current.dockHeight + space.xxl + space.lg
    Box(modifier.fillMaxSize().background(scheme.background).testTag("computers_screen")) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = space.lg, vertical = space.smd),
                horizontalArrangement = Arrangement.spacedBy(space.smd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaMenuCircle(
                    onClick = onOpenDrawer,
                    twoLines = true,
                    modifier = Modifier.testTag("computers_menu_button"),
                )
                Text(
                    text = stringResource(R.string.dua_bar_computers),
                    style = DuaGenAITextStyles.innerTitle,
                    color = scheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                DuaIconButton(
                    onClick = onCheckAgain,
                    contentDescription = stringResource(R.string.computers_refresh_cd),
                    enabled = uiState !is ComputersUiState.SignedOut && uiState !is ComputersUiState.Loading,
                    modifier = Modifier.testTag("computers_refresh_button"),
                ) {
                    Icon(DuaIcons.RefreshCw, contentDescription = null)
                }
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .hazeSource(glassSource)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = space.lg, end = space.lg, top = space.lg, bottom = dockSpace)
                    .testTag("computers_list"),
                verticalArrangement = Arrangement.spacedBy(space.s12),
            ) {
                when (uiState) {
                    ComputersUiState.SignedOut -> {
                        Note(stringResource(R.string.computers_signed_out))
                        LinkText(stringResource(R.string.sign_in_title), onSignIn)
                    }

                    ComputersUiState.Loading -> {
                        Box(
                            Modifier.fillMaxWidth().padding(space.lg).testTag("computers_loading"),
                            contentAlignment = Alignment.Center,
                        ) {
                            DuaLoadingIndicator(contentDescription = stringResource(R.string.computers_loading_cd))
                        }
                    }

                    is ComputersUiState.Error -> {
                        DuaStatusMessage(
                            text = uiState.message ?: stringResource(R.string.computers_load_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.error,
                            liveRegionMode = LiveRegionMode.Assertive,
                            modifier = Modifier.padding(horizontal = space.xs),
                        )
                        LinkText(stringResource(R.string.computers_retry), onRetry)
                    }

                    is ComputersUiState.Success -> {
                        ComputerList(
                            state = uiState,
                            onCheckAgain = onCheckAgain,
                            onAdd = onAdd,
                            onComputer = { pendingRemoveId = it.id },
                            onMissing = { showMissingHelp = true },
                        )
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter)) {
            CompositionLocalProvider(LocalGlassSource provides glassSource) { bottomBar() }
        }
        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = space.lg, end = space.lg, bottom = dockSpace),
        )
    }

    val pendingRemove = (uiState as? ComputersUiState.Success)?.computers?.firstOrNull { it.id == pendingRemoveId }
    pendingRemove?.let { computer ->
        DuaAlertDialog(
            onDismissRequest = { pendingRemoveId = null },
            title = { Text(stringResource(R.string.computers_remove_title, computer.name)) },
            text = { RemoveBody(computer) },
            confirmButton = {
                DuaButton(
                    variant = DuaButtonVariant.Destructive,
                    onClick = {
                        pendingRemoveId = null
                        onRemove(computer)
                    },
                ) { Text(stringResource(R.string.computers_remove)) }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { pendingRemoveId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showMissingHelp) {
        DuaAlertDialog(
            onDismissRequest = { showMissingHelp = false },
            title = { Text(stringResource(R.string.computers_missing_title)) },
            text = {
                Text(stringResource(R.string.computers_missing_body), style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = {
                DuaButton(onClick = { showMissingHelp = false }) { Text(stringResource(R.string.computers_missing_ok)) }
            },
        )
    }

    pairCode?.let { code ->
        val clipboard = LocalClipboard.current
        val pairLabel = stringResource(R.string.computers_pair_title)
        val command = pairCommand(code.code)
        DuaAlertDialog(
            onDismissRequest = onDismissPairCode,
            title = { Text(pairLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(space.s12)) {
                    Text(stringResource(R.string.computers_pair_step), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        command,
                        style = MaterialTheme.typography.bodyMedium.merge(TeamilyMonoStyle),
                        color = scheme.onSurface,
                        modifier = Modifier.testTag("computers_pair_command"),
                    )
                    Text(
                        stringResource(R.string.computers_pair_expires),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                DuaButton(onClick = onDismissPairCode) { Text(stringResource(R.string.computers_pair_done)) }
            },
            dismissButton = {
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = {
                        scope.launch {
                            clipboard.setClipEntry(ClipData.newPlainText(pairLabel, command).toClipEntry())
                        }
                    },
                ) { Text(stringResource(R.string.computers_pair_copy)) }
            },
        )
    }
}

@Composable
private fun ComputerList(
    state: ComputersUiState.Success,
    onCheckAgain: () -> Unit,
    onAdd: () -> Unit,
    onComputer: (ComputerItem) -> Unit,
    onMissing: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    if (state.computers.isEmpty()) {
        DuaEmptyState(
            title = stringResource(R.string.computers_empty),
            body = stringResource(R.string.computers_empty_body),
            actionLabel = stringResource(R.string.computers_add),
            onAction = { if (!state.busy) onAdd() },
            actionTestTag = "add_computer_button",
            icon = { DuaEmptyIcon(DuaIcons.Monitor) },
            modifier = Modifier.fillMaxWidth().padding(vertical = space.xxl),
        )
        LinkText(stringResource(R.string.computers_missing), onMissing)
        Note(stringResource(R.string.computers_privacy))
        return
    }
    Text(
        stringResource(R.string.computers_yours),
        style = MaterialTheme.typography.bodyMedium,
        color = scheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = space.xs).semantics { heading() },
    )
    state.computers.forEach { computer ->
        val folders = pluralStringResource(R.plurals.computers_folders, computer.folders.size, computer.folders.size)
        val status = stringResource(if (computer.online) R.string.computers_on else R.string.computers_off, folders)
        ComputerCard(
            title = computer.name,
            status = status,
            online = computer.online,
            enabled = !state.busy,
            onClick = { onComputer(computer) },
            modifier = Modifier.testTag("computers_card_${computer.id}"),
        )
    }
    val checkedAt =
        remember(state.checkedAtMillis) {
            DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(state.checkedAtMillis))
        }
    Row(Modifier.padding(horizontal = space.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.computers_checked, checkedAt),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
        LinkText(stringResource(R.string.computers_check_again), onCheckAgain)
    }
    ComputerCard(
        title = stringResource(R.string.computers_add),
        status = null,
        online = null,
        enabled = !state.busy,
        onClick = onAdd,
        icon = DuaIcons.Plus,
        chevron = false,
        modifier = Modifier.testTag("add_computer_button"),
    )
    LinkText(stringResource(R.string.computers_missing), onMissing)
    Note(stringResource(R.string.computers_privacy))
}

@Composable
private fun RemoveBody(computer: ComputerItem) {
    val space = LocalDuaGenAISpacing.current
    Column(verticalArrangement = Arrangement.spacedBy(space.smd)) {
        Text(stringResource(R.string.computers_remove_body), style = MaterialTheme.typography.bodyMedium)
        if (computer.folders.isNotEmpty()) {
            Text(
                stringResource(R.string.computers_shared_folders, computer.folders.joinToString(", ")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = LocalDuaGenAISpacing.current.xs),
    )
}

/** A text action with a 48dp touch target. */
@Composable
private fun LinkText(
    text: String,
    onClick: () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        // Dua-Duet draws its text actions in the info colour (tertiary).
        color = MaterialTheme.colorScheme.tertiary,
        modifier =
            Modifier
                .sizeIn(minHeight = sizes.touchTarget, minWidth = sizes.touchTarget)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = LocalDuaGenAISpacing.current.sm)
                .wrapContentHeight(Alignment.CenterVertically),
    )
}

/**
 * One Dua-Duet computer card: a muted 22dp card with the icon (and an on/off dot when
 * [online] is set), the name, an optional status line and a chevron.
 */
@Composable
private fun ComputerCard(
    title: String,
    status: String?,
    online: Boolean?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = DuaIcons.Monitor,
    chevron: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.extraLarge,
        color = scheme.surfaceVariant,
        modifier = modifier.fillMaxWidth().sizeIn(minHeight = sizes.touchTarget),
    ) {
        Row(
            Modifier.padding(horizontal = space.lg, vertical = space.s14),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space.s12),
        ) {
            Box(Modifier.size(sizes.iconXl), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(sizes.iconLg))
                if (online != null) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(space.smd)
                            .clip(CircleShape)
                            .background(if (online) scheme.primary else scheme.outline),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(space.xxs)) {
                Text(
                    title,
                    style = DuaGenAITextStyles.cardTitle,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (status != null) {
                    Text(
                        status,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (chevron) {
                Icon(DuaIcons.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant)
            }
        }
    }
}

@Preview
@Composable
private fun ComputersScreenPreview() {
    DuaGenAITheme(darkTheme = false) {
        ComputersScreen(
            uiState =
                ComputersUiState.Success(
                    computers =
                        listOf(
                            ComputerItem(
                                "1",
                                "Fareed's PC",
                                "windows",
                                online = true,
                                folders = listOf("Dua", "Photos"),
                            ),
                            ComputerItem("2", "Old laptop", "linux", online = false, folders = emptyList()),
                        ),
                    checkedAtMillis = 0L,
                ),
            pairCode = null,
            onOpenDrawer = {},
            onRetry = {},
            onCheckAgain = {},
            onAdd = {},
            onDismissPairCode = {},
            onRemove = {},
            onSignIn = {},
        )
    }
}
