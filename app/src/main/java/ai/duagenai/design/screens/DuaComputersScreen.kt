package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaTopBarCircle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** One computer Dua can run work on. [checkedAt] is a ready-to-show time such as "4:17 pm". */
data class DuaComputer(
    val id: String,
    val name: String,
    val online: Boolean,
    val folderCount: Int,
    val checkedAt: String,
)

/**
 * Dua Warm ComputersScreen: Back circle and title, a "Your computers" group (one row per computer with a
 * status dot, or a one-line empty note), the "In the cloud" row and an "Add a computer" row.
 * Stateless: the caller supplies the computers and what each tap does.
 */
@Composable
fun DuaComputersScreen(
    computers: List<DuaComputer>,
    onBack: () -> Unit,
    onComputer: (DuaComputer) -> Unit,
    onCheckAgain: () -> Unit,
    onCloud: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(scheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                DuaTopBarCircle(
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
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp).testTag("computers_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle(R.string.computers_yours)
                if (computers.isEmpty()) {
                    Text(
                        stringResource(R.string.computers_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                } else {
                    DuaCard(Modifier.fillMaxWidth()) {
                        Column {
                            computers.forEach { computer ->
                                val folders = pluralStringResource(R.plurals.computers_folders, computer.folderCount, computer.folderCount)
                                val status = stringResource(if (computer.online) R.string.computers_on else R.string.computers_off, folders)
                                ComputerRow(
                                    icon = { Icon(Icons.Outlined.Computer, null, tint = scheme.onSurface) },
                                    title = computer.name,
                                    status = status,
                                    online = computer.online,
                                    onClick = { onComputer(computer) },
                                )
                            }
                        }
                    }
                    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.computers_checked, computers.first().checkedAt),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.computers_check_again),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.primary,
                            modifier = Modifier
                                .sizeIn(minHeight = 48.dp, minWidth = 48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onCheckAgain)
                                .padding(horizontal = 6.dp)
                                .wrapContentHeight(Alignment.CenterVertically),
                        )
                    }
                }
                SectionTitle(R.string.computers_cloud)
                DuaCard(Modifier.fillMaxWidth()) {
                    ComputerRow(
                        icon = { Icon(Icons.Outlined.Cloud, null, tint = scheme.onSurface) },
                        title = stringResource(R.string.computers_cloud_name),
                        status = stringResource(R.string.computers_cloud_status),
                        online = null,
                        onClick = onCloud,
                    )
                }
                DuaCard(Modifier.fillMaxWidth()) {
                    ComputerRow(
                        icon = { Icon(Icons.Filled.Add, null, tint = scheme.onSurface) },
                        title = stringResource(R.string.computers_add),
                        status = null,
                        online = null,
                        onClick = onAdd,
                        chevron = false,
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun SectionTitle(titleRes: Int) {
    Text(
        stringResource(titleRes),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

/** One list row: icon, title, an optional status line (with a dot when [online] is set) and a chevron. */
@Composable
private fun ComputerRow(
    icon: @Composable () -> Unit,
    title: String,
    status: String?,
    online: Boolean?,
    onClick: () -> Unit,
    chevron: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().sizeIn(minHeight = 64.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (status != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (online != null) {
                        Box(
                            Modifier
                                .size(8.dp)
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

/**
 * Local-only for now (no backend): no computer is linked yet, so the list is empty. Rows and Add show the
 * coming-soon message until linking exists.
 */
@Composable
fun DuaComputersRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val comingSoon = stringResource(R.string.composer_coming_soon)
    val showComingSoon: () -> Unit = {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(comingSoon)
        }
    }
    DuaComputersScreen(
        computers = emptyList(),
        onBack = onBack,
        onComputer = { showComingSoon() },
        onCheckAgain = showComingSoon,
        onCloud = showComingSoon,
        onAdd = showComingSoon,
        modifier = modifier,
        snackbar = snackbar,
    )
}
