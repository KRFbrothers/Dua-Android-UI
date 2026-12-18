package ai.duagenai.design.feature.computers.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.feature.computers.data.ComputerItem
import ai.duagenai.design.feature.computers.data.PairCode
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import java.text.DateFormat
import java.util.Date

/** The command the owner types on the computer, in the Dua helper's folder. */
internal fun pairCommand(code: String): String = "node dua-helper.mjs pair $code"

/**
 * Dua Warm Computers screen: Back circle and title, a "Your computers" group (one row per
 * linked computer with an on/off dot and its folder count) and an "Add a computer" row.
 * Add shows a one-time pair code; tapping a computer asks before removing it.
 * Draws [uiState] only; loads nothing.
 */
@Composable
fun ComputersScreen(
    uiState: ComputersUiState,
    pairCode: PairCode?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onCheckAgain: () -> Unit,
    onAdd: () -> Unit,
    onDismissPairCode: () -> Unit,
    onRemove: (ComputerItem) -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    var pendingRemoveId by rememberSaveable { mutableStateOf<String?>(null) }
    Box(modifier.fillMaxSize().background(scheme.background).testTag("computers_screen")) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = space.lg, vertical = space.smd), contentAlignment = Alignment.Center) {
                DuaIconButton(
                    onClick = onBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.align(Alignment.CenterStart),
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = scheme.onSurface) }
                Text(
                    stringResource(R.string.dua_bar_computers),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onBackground,
                )
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = space.lg, vertical = space.smd)
                    .testTag("computers_list"),
                verticalArrangement = Arrangement.spacedBy(space.s12),
            ) {
                when (uiState) {
                    ComputersUiState.SignedOut -> {
                        Note(stringResource(R.string.computers_signed_out))
                        LinkText(stringResource(R.string.sign_in_title), onSignIn)
                    }
                    ComputersUiState.Loading -> Box(
                        Modifier.fillMaxWidth().padding(space.lg).testTag("computers_loading"),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                    is ComputersUiState.Error -> {
                        Text(
                            uiState.message ?: stringResource(R.string.computers_load_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.error,
                            modifier = Modifier.padding(horizontal = space.xs),
                        )
                        LinkText(stringResource(R.string.computers_retry), onRetry)
                    }
                    is ComputersUiState.Success -> ComputerList(
                        state = uiState,
                        onCheckAgain = onCheckAgain,
                        onAdd = onAdd,
                        onComputer = { pendingRemoveId = it.id },
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(space.lg))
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

    pairCode?.let { code ->
        val clipboard = LocalClipboardManager.current
        val command = pairCommand(code.code)
        DuaAlertDialog(
            onDismissRequest = onDismissPairCode,
            title = { Text(stringResource(R.string.computers_pair_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(space.s12)) {
                    Text(stringResource(R.string.computers_pair_step), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        command,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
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
                    onClick = { clipboard.setText(AnnotatedString(command)) },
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
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    Text(
        stringResource(R.string.computers_yours),
        style = MaterialTheme.typography.titleMedium,
        color = scheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = space.xs, vertical = space.xs),
    )
    if (state.computers.isEmpty()) {
        Note(stringResource(R.string.computers_empty))
    } else {
        DuaCard(Modifier.fillMaxWidth()) {
            Column {
                state.computers.forEach { computer ->
                    val folders = pluralStringResource(R.plurals.computers_folders, computer.folders.size, computer.folders.size)
                    val status = stringResource(if (computer.online) R.string.computers_on else R.string.computers_off, folders)
                    ComputerRow(
                        icon = { Icon(Icons.Outlined.Computer, null, tint = scheme.onSurface) },
                        title = computer.name,
                        status = status,
                        online = computer.online,
                        enabled = !state.busy,
                        onClick = { onComputer(computer) },
                    )
                }
            }
        }
    }
    val checkedAt = remember(state.checkedAtMillis) {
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
    DuaCard(Modifier.fillMaxWidth()) {
        ComputerRow(
            icon = { Icon(Icons.Filled.Add, null, tint = scheme.onSurface) },
            title = stringResource(R.string.computers_add),
            status = null,
            online = null,
            enabled = !state.busy,
            onClick = onAdd,
            chevron = false,
        )
    }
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
private fun LinkText(text: String, onClick: () -> Unit) {
    val sizes = LocalDuaGenAISizes.current
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .sizeIn(minHeight = sizes.touchTarget, minWidth = sizes.touchTarget)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = LocalDuaGenAISpacing.current.sm)
            .wrapContentHeight(Alignment.CenterVertically),
    )
}

/** One list row: icon, title, an optional status line (with a dot when [online] is set) and a chevron. */
@Composable
private fun ComputerRow(
    icon: @Composable () -> Unit,
    title: String,
    status: String?,
    online: Boolean?,
    enabled: Boolean,
    onClick: () -> Unit,
    chevron: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Row(
        Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = sizes.touchTarget)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = space.lg, vertical = space.s12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space.s14),
    ) {
        Box(Modifier.size(sizes.iconXl), contentAlignment = Alignment.Center) { icon() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(space.xxs)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (status != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(space.sm)) {
                    if (online != null) {
                        Box(
                            Modifier
                                .size(space.smd)
                                .clip(CircleShape)
                                .background(if (online) scheme.primary else scheme.outline),
                        )
                    }
                    Text(status, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (chevron) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant)
        }
    }
}

@Preview
@Composable
private fun ComputersScreenPreview() {
    DuaGenAITheme(darkTheme = false) {
        ComputersScreen(
            uiState = ComputersUiState.Success(
                computers = listOf(
                    ComputerItem("1", "Fareed's PC", "windows", online = true, folders = listOf("Dua", "Photos")),
                    ComputerItem("2", "Old laptop", "linux", online = false, folders = emptyList()),
                ),
                checkedAtMillis = 0L,
            ),
            pairCode = null,
            onBack = {},
            onRetry = {},
            onCheckAgain = {},
            onAdd = {},
            onDismissPairCode = {},
            onRemove = {},
            onSignIn = {},
        )
    }
}
