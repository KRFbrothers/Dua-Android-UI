package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaSwitchRow
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** One demo row on the Schedule screen. Copy lives in `strings.xml`. */
data class DuaScheduleItem(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val whenRes: Int,
    val enabled: Boolean,
)

/** The three schedules on the canvas Schedule screen. They are demo copy, not saved alarms. */
val DuaScheduleDemoItems = listOf(
    DuaScheduleItem("weekly", R.string.schedule_weekly_title, R.string.schedule_weekly_when, enabled = true),
    DuaScheduleItem("morning", R.string.schedule_morning_title, R.string.schedule_morning_when, enabled = true),
    DuaScheduleItem("backup", R.string.schedule_backup_title, R.string.schedule_backup_when, enabled = false),
)

/**
 * Canvas Schedule screen: Back and the title on the base layer, then a rounded sheet with
 * Upcoming, a switch on each row, a primary New schedule button, and the demo notice.
 * A switch moves on this screen only. The caller decides what that tap means.
 */
@Composable
fun DuaScheduleScreen(
    onBack: () -> Unit,
    onToggle: (DuaScheduleItem) -> Unit,
    onNewSchedule: () -> Unit,
    modifier: Modifier = Modifier,
    items: List<DuaScheduleItem> = DuaScheduleDemoItems,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(palette.bgLayerBase)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                DuaIconButton(
                    onClick = onBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = scheme.onSurface)
                }
                Text(
                    stringResource(R.string.schedule_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onBackground,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(palette.bgCanvas, TeamilyShapes.sheetTop)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = spacing.lg, vertical = spacing.s12)
                        .testTag("schedule_list"),
                    verticalArrangement = Arrangement.spacedBy(spacing.s12),
                ) {
                    Text(
                        stringResource(R.string.schedule_upcoming),
                        style = DuaGenAITextStyles.eyebrow,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )
                    DuaCard(Modifier.fillMaxWidth()) {
                        Column {
                            items.forEachIndexed { index, item ->
                                if (index > 0) DuaDivider()
                                ScheduleSwitchRow(item, onToggle = { onToggle(item) })
                            }
                        }
                    }
                    DuaButton(
                        onClick = onNewSchedule,
                        modifier = Modifier.fillMaxWidth().testTag("schedule_new"),
                    ) {
                        Text(stringResource(R.string.schedule_new))
                    }
                    Text(
                        stringResource(R.string.schedule_demo_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(spacing.lg))
    }
}

@Composable
private fun ScheduleSwitchRow(item: DuaScheduleItem, onToggle: () -> Unit) {
    var enabled by rememberSaveable(item.id) { mutableStateOf(item.enabled) }
    DuaSwitchRow(
        title = stringResource(item.titleRes),
        summary = stringResource(item.whenRes),
        checked = enabled,
        onCheckedChange = {
            enabled = it
            onToggle()
        },
    )
}

/**
 * Demo only. The canvas says what Dua AI can schedule is not recorded, so a switch
 * and New schedule show that notice instead of saving a schedule.
 */
@Composable
fun DuaScheduleRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notice = stringResource(R.string.schedule_demo_notice)
    val showNotice: () -> Unit = {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(notice)
        }
    }
    DuaScheduleScreen(
        onBack = onBack,
        onToggle = { showNotice() },
        onNewSchedule = showNotice,
        modifier = modifier,
        snackbar = snackbar,
    )
}

@Preview(showBackground = true)
@Composable
private fun DuaScheduleScreenPreview() {
    DuaGenAITheme(darkTheme = false) {
        DuaScheduleScreen(onBack = {}, onToggle = {}, onNewSchedule = {})
    }
}
