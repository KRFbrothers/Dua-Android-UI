package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ChannelRule
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.common.cronSummaryText
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** What Channel info shows under "Saved rules". */
sealed interface ChannelRulesState {
    data object Loading : ChannelRulesState
    data object Failed : ChannelRulesState
    data class Loaded(val rules: List<ChannelRule>) : ChannelRulesState
}

private val InfoHeroSize = 76.dp
private val InfoHeroIconSize = 36.dp

/**
 * Channel info, opened from a channel chat's name pill: the channel, then the rules Dua saved for it, each with
 * Delete. There is no system-prompt box (owner decision, 19 Dec 2026): a rule is added by asking Dua in the chat.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelInfoSheet(
    channel: ChatChannel,
    rules: ChannelRulesState,
    deleteFailed: Boolean,
    onDeleteRule: (ChannelRule) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    schedules: List<AgentTriggerItem>? = null,
    onManageSchedules: (() -> Unit)? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        ChannelInfoContent(
            channel = channel,
            rules = rules,
            deleteFailed = deleteFailed,
            onDeleteRule = onDeleteRule,
            onRetry = onRetry,
            schedules = schedules,
            onManageSchedules = onManageSchedules,
        )
    }
}

/** The sheet's content, stateless so tests can drive it without the sheet window. */
@Composable
fun ChannelInfoContent(
    channel: ChatChannel,
    rules: ChannelRulesState,
    deleteFailed: Boolean,
    onDeleteRule: (ChannelRule) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    /** This channel's schedules (Dua AI triggers with its conversation); null while they load. */
    schedules: List<AgentTriggerItem>? = null,
    /** Opens the Schedule screen for this channel; null (signed out) hides the Schedules part. */
    onManageSchedules: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = spacing.s20, end = spacing.s20, bottom = spacing.xxl)
            .testTag("channel_info"),
        verticalArrangement = Arrangement.spacedBy(spacing.s14),
    ) {
        // Dua-Duet `ChannelHubScreen` hero: the channel's icon in a tinted circle, its name
        // large and centred, then its group and purpose.
        Column(
            modifier = Modifier.fillMaxWidth().testTag("channel_info_hero"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            val tint = channelTint(channel.color)
            Surface(
                shape = CircleShape,
                color = if (channel.everything) scheme.primary else tint.copy(alpha = 0.14f),
                contentColor = if (channel.everything) scheme.onPrimary else tint,
                border = if (channel.everything) null else BorderStroke(1.dp, palette.border),
                modifier = Modifier.size(InfoHeroSize),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        channelIcon(if (channel.everything) "everything" else channel.icon),
                        contentDescription = null,
                        modifier = Modifier.size(InfoHeroIconSize),
                    )
                }
            }
            Text(
                text = channel.title.ifBlank { stringResource(R.string.drawer_channel_untitled) },
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("channel_info_title"),
            )
            val meta = listOfNotNull(channel.group?.takeIf { it.isNotBlank() }, channel.subtitle.takeIf { it.isNotBlank() })
            if (meta.isNotEmpty()) {
                Text(
                    text = meta.joinToString(stringResource(R.string.meta_separator)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (channel.everything) {
                Text(
                    text = stringResource(R.string.channel_info_everything_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        ChannelInfoSectionTitle(
            title = stringResource(R.string.channel_info_rules),
            count = (rules as? ChannelRulesState.Loaded)?.rules?.size,
        )
        when (rules) {
            ChannelRulesState.Loading -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(sizes.iconXl).testTag("channel_info_loading"))
            }
            ChannelRulesState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.channel_info_rules_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.error,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRetry, modifier = Modifier.testTag("channel_info_retry")) {
                    Text(stringResource(R.string.channel_info_retry))
                }
            }
            is ChannelRulesState.Loaded -> if (rules.rules.isEmpty()) {
                Text(
                    text = stringResource(R.string.channel_info_rules_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.testTag("channel_info_rules_empty"),
                )
            } else {
                ChannelInfoCard {
                    rules.rules.forEachIndexed { index, rule ->
                        if (index > 0) HorizontalDivider(color = palette.border)
                        RuleRow(rule = rule, onDelete = { onDeleteRule(rule) })
                    }
                }
            }
        }
        if (deleteFailed) {
            Text(
                text = stringResource(R.string.channel_info_delete_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.error,
                modifier = Modifier.testTag("channel_info_delete_failed"),
            )
        }
        if (onManageSchedules != null) {
            ChannelInfoSectionTitle(
                title = stringResource(R.string.channel_info_schedules),
                count = schedules?.size,
            )
            when {
                schedules == null -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(sizes.iconXl).testTag("channel_info_schedules_loading"))
                }
                schedules.isEmpty() -> Text(
                    text = stringResource(R.string.channel_info_schedules_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.testTag("channel_info_schedules_empty"),
                )
                else -> ChannelInfoCard {
                    schedules.forEachIndexed { index, trigger ->
                        if (index > 0) HorizontalDivider(color = palette.border)
                        ScheduleRow(trigger)
                    }
                }
            }
            OutlinedButton(
                onClick = onManageSchedules,
                shape = CircleShape,
                border = BorderStroke(1.dp, palette.borderStrong ?: palette.border),
                modifier = Modifier.fillMaxWidth().heightIn(min = sizes.touchTarget).testTag("channel_info_manage_schedules"),
            ) {
                Text(
                    text = stringResource(R.string.channel_info_manage_schedules),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                )
            }
        }
    }
}

/** A Dua-Duet hub section title: "Saved rules · 2" once the count is known. */
@Composable
private fun ChannelInfoSectionTitle(title: String, count: Int?) {
    Text(
        text = if (count != null) title + stringResource(R.string.meta_separator) + count else title,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = LocalDuaGenAISpacing.current.sm).semantics { heading() },
    )
}

/** The hub's list card: white, 22dp, with a hairline, rows split by hairlines. */
@Composable
private fun ChannelInfoCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, teamilyPalette().border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(content = content)
    }
}

/** One schedule of the channel: what Dua does, when, and whether it is on. */
@Composable
private fun ScheduleRow(trigger: AgentTriggerItem) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().testTag("channel_schedule_${trigger.id}")) {
        Column(Modifier.padding(horizontal = spacing.lg, vertical = spacing.s12)) {
            Text(
                text = trigger.prompt.trim().ifEmpty { stringResource(R.string.schedule_untitled) },
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = cronSummaryText(trigger.cronExpr) + stringResource(R.string.meta_separator) +
                    stringResource(if (trigger.enabled) R.string.automation_status_active else R.string.automation_status_paused),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

/** One saved rule: its text in a hairline card, and Delete. */
@Composable
private fun RuleRow(rule: ChannelRule, onDelete: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().testTag("channel_rule_${rule.id}")) {
        Row(
            modifier = Modifier.padding(start = spacing.lg, top = spacing.xs, bottom = spacing.xs, end = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = rule.rule,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f).padding(vertical = spacing.smd),
            )
            IconButton(onClick = onDelete, modifier = Modifier.testTag("channel_rule_delete_${rule.id}")) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.channel_info_delete_rule_cd, rule.rule),
                    tint = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(name = "Channel info", showBackground = true, widthDp = 411)
@Composable
private fun ChannelInfoPreview() = DuaGenAITheme(darkTheme = false) {
    ChannelInfoContent(
        channel = ChatChannel(id = "m", title = "Email checker", group = "Work", icon = "mail", color = "blue",
            subtitle = "Important mails only"),
        rules = ChannelRulesState.Loaded(
            listOf(ChannelRule("1", "Only important mails, skip ads"), ChannelRule("2", "Update me every morning at 8")),
        ),
        deleteFailed = false,
        onDeleteRule = {},
        onRetry = {},
    )
}
