package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** The four destinations of the Dua AI floating bar: three in the capsule, [Computers] detached. */
enum class DuaBarDestination(@StringRes val labelRes: Int, val icon: ImageVector) {
    Chat(R.string.dua_bar_chat, Icons.AutoMirrored.Outlined.Chat),
    Tasks(R.string.dua_bar_tasks, Icons.Outlined.Checklist),
    Make(R.string.dua_bar_make, Icons.Outlined.EditNote),
    Computers(R.string.dua_bar_computers, Icons.Outlined.Computer),
}

/** Dua Warm `size-nav`, `nav-pill-inset` and `icon-nav`. */
private val NavHeight = 58.dp
private val NavPillInset = 5.dp
private val NavIconSize = 22.dp

/**
 * The Dua Warm 3 + 1 floating bar (BottomBar card): a `surface-card` capsule
 * with a hairline and a 4dp shadow holding Chat, Tasks and Make as icon-only
 * tabs, and a detached [DuaBarDestination.Computers] circle beside it. The
 * selected tab sits on `navTabFill` with a 55% outline.
 *
 * For Dua AI only, never for another agent; every other screen keeps the
 * five-tab dock. Labels are screen-reader names, there are no visible labels.
 */
@Composable
fun DuaFloatingBottomBar(
    selected: DuaBarDestination,
    onSelect: (DuaBarDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberDuaHaptics()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.weight(1f).height(NavHeight),
            shape = TeamilyShapes.capsule,
            color = palette.bgSurface,
            border = BorderStroke(sizes.strokeThin, palette.chromeEdge),
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier.padding(NavPillInset).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaBarDestination.entries.filter { it != DuaBarDestination.Computers }.forEach { dest ->
                    val active = dest == selected
                    val label = stringResource(dest.labelRes)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(TeamilyShapes.capsule)
                            .background(if (active) palette.navTabFill else Color.Transparent)
                            .then(
                                if (active) {
                                    Modifier.border(sizes.strokeThin, scheme.onSurface.copy(alpha = 0.55f), TeamilyShapes.capsule)
                                } else Modifier,
                            )
                            .clickable(role = Role.RadioButton) {
                                haptics.segmentTick()
                                onSelect(dest)
                            }
                            .semantics {
                                role = Role.RadioButton
                                this.selected = active
                                contentDescription = label
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(dest.icon, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(NavIconSize))
                    }
                }
            }
        }
        val computersLabel = stringResource(DuaBarDestination.Computers.labelRes)
        Surface(
            onClick = {
                haptics.segmentTick()
                onSelect(DuaBarDestination.Computers)
            },
            modifier = Modifier
                .size(NavHeight)
                .semantics { contentDescription = computersLabel },
            shape = CircleShape,
            color = palette.bgSurface,
            border = BorderStroke(sizes.strokeThin, palette.chromeEdge),
            shadowElevation = 4.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    DuaBarDestination.Computers.icon,
                    contentDescription = null,
                    tint = scheme.onSurface,
                    modifier = Modifier.size(NavIconSize),
                )
            }
        }
    }
}

@Preview(name = "Floating bar — light", showBackground = true, widthDp = 390)
@Composable
private fun DuaFloatingBottomBarLight() = DuaGenAITheme(darkTheme = false) {
    DuaFloatingBottomBar(selected = DuaBarDestination.Chat, onSelect = {})
}

@Preview(name = "Floating bar — dark", showBackground = true, widthDp = 390)
@Composable
private fun DuaFloatingBottomBarDark() = DuaGenAITheme(darkTheme = true) {
    DuaFloatingBottomBar(selected = DuaBarDestination.Tasks, onSelect = {})
}
