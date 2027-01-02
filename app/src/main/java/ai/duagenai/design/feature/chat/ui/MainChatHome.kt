package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TodayPanelColors
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.ui.CHANNEL_TILE_ALPHA
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.channelIconRes
import ai.duagenai.design.core.ui.channelTint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/* ============================================================================
 *  The day headings and the starters of an empty chat, and the main chat's own
 *  today's work (owner decision 29 Dec 2026, "Today first").
 * ==========================================================================*/

/** Which day a message belongs to, as the heading above it says it. */
@Immutable
internal sealed interface ChatDay {
    data object Today : ChatDay

    data object Yesterday : ChatDay

    /** A weekday within the last week, else the date. */
    data class Named(
        val label: String,
    ) : ChatDay
}

/** The day of [sentAtMs] as seen at [nowMs]. App text is English, so the names are too. */
internal fun chatDay(
    sentAtMs: Long,
    nowMs: Long,
    zone: TimeZone = TimeZone.getDefault(),
): ChatDay {
    val sent = Calendar.getInstance(zone, Locale.ENGLISH).apply { timeInMillis = sentAtMs }
    val day = Calendar.getInstance(zone, Locale.ENGLISH).apply { timeInMillis = nowMs }

    fun sameDay() =
        sent.get(Calendar.YEAR) == day.get(Calendar.YEAR) &&
            sent.get(Calendar.DAY_OF_YEAR) == day.get(Calendar.DAY_OF_YEAR)

    // A phone whose clock runs behind the server's still calls a new message today's.
    if (sentAtMs >= nowMs || sameDay()) return ChatDay.Today
    for (back in 1..DAYS_NAMED_BY_WEEKDAY) {
        day.add(Calendar.DAY_OF_YEAR, -1)
        if (sameDay()) {
            return if (back == 1) ChatDay.Yesterday else ChatDay.Named(formatDay("EEEE", sentAtMs, zone))
        }
    }
    val thisYear = Calendar.getInstance(zone, Locale.ENGLISH).apply { timeInMillis = nowMs }.get(Calendar.YEAR)
    val pattern = if (sent.get(Calendar.YEAR) == thisYear) "d MMMM" else "d MMMM yyyy"
    return ChatDay.Named(formatDay(pattern, sentAtMs, zone))
}

private const val DAYS_NAMED_BY_WEEKDAY = 6

private fun formatDay(
    pattern: String,
    atMs: Long,
    zone: TimeZone,
): String = SimpleDateFormat(pattern, Locale.ENGLISH).apply { timeZone = zone }.format(Date(atMs))

/**
 * The heading above each message that starts a new day, by the message's index. A message whose time is not known
 * stays in the day before it.
 */
internal fun chatDayStarts(
    messages: List<SavedMessage>,
    nowMs: Long,
    zone: TimeZone = TimeZone.getDefault(),
): Map<Int, ChatDay> {
    val starts = LinkedHashMap<Int, ChatDay>()
    var current: ChatDay? = null
    messages.forEachIndexed { index, message ->
        val day = message.sentAtMs?.let { chatDay(it, nowMs, zone) } ?: return@forEachIndexed
        if (day != current) {
            starts[index] = day
            current = day
        }
    }
    return starts
}

/** "Today", "Yesterday", a weekday or a date, above the first message of that day. */
@Composable
internal fun ChatDayHeading(
    day: ChatDay,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text =
            when (day) {
                ChatDay.Today -> stringResource(R.string.chat_day_today)
                ChatDay.Yesterday -> stringResource(R.string.chat_day_yesterday)
                is ChatDay.Named -> day.label
            },
        style = DuaGenAITextStyles.snippet.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            modifier
                .padding(horizontal = spacing.xs)
                .testTag("chat_day_heading")
                .semantics { heading() },
    )
}

/** Today's work under its heading: the green card, or one line with Retry when it could not load. */
@Composable
internal fun TodayWork(
    work: List<RuleSuggestion>,
    enabled: Boolean,
    onPick: (String) -> Unit,
    onOpenTasks: (() -> Unit)?,
    onRetryLoad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (work.isEmpty()) {
        TodayWorkFailed(onRetry = onRetryLoad, modifier = modifier)
        return
    }
    val spacing = LocalDuaGenAISpacing.current
    Surface(
        shape = DuagenAIShapeTokens.card,
        color = TodayPanelColors.fill,
        contentColor = TodayPanelColors.ink,
        modifier = modifier.fillMaxWidth().testTag("today_work"),
    ) {
        Column(Modifier.padding(start = spacing.lg, end = spacing.lg, top = spacing.smd, bottom = spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = pluralStringResource(R.plurals.today_work_title, work.size, work.size),
                    style = DuaGenAITextStyles.innerTitle,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (onOpenTasks != null) {
                    PanelAction(
                        label = stringResource(R.string.channel_hub_all_tasks),
                        description = stringResource(R.string.channel_hub_all_tasks),
                        tag = "today_work_all_tasks",
                        onClick = onOpenTasks,
                    )
                }
            }
            work.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = TodayPanelColors.line)
                TodayWorkRow(item = item, index = index, enabled = enabled, onPick = onPick)
            }
        }
    }
}

@Composable
private fun TodayWorkRow(
    item: RuleSuggestion,
    index: Int,
    enabled: Boolean,
    onPick: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val (status, action, prompt) =
        when (item.kind) {
            RuleSuggestionKind.RetryTask -> {
                Triple(R.string.today_work_not_finished, R.string.chat_retry, R.string.chat_rule_retry_prompt)
            }

            RuleSuggestionKind.StartTask -> {
                Triple(R.string.today_work_waiting, R.string.today_work_start, R.string.chat_rule_start_prompt)
            }

            RuleSuggestionKind.TodayAction -> {
                Triple(R.string.today_work_due, R.string.today_work_help, R.string.chat_rule_today_prompt)
            }
        }
    val message = stringResource(prompt, item.title)
    Row(
        modifier = Modifier.padding(vertical = spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = spacing.s12).semantics(mergeDescendants = true) {}) {
            Text(
                text = item.title,
                style = DuaGenAITextStyles.chatRowTitle.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(status),
                style = DuaGenAITextStyles.snippet,
                color = TodayPanelColors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PanelAction(
            label = stringResource(action),
            description = stringResource(R.string.today_work_action_cd, stringResource(action), item.title),
            tag = "today_work_action_$index",
            enabled = enabled,
            // What did not finish comes first, so its button is the filled one.
            pill = if (item.kind == RuleSuggestionKind.RetryTask) PanelPill.Filled else PanelPill.Outlined,
            onClick = { onPick(message) },
        )
    }
}

private enum class PanelPill { None, Filled, Outlined }

/** A button on the green card: 36dp drawn, 48dp to tap. */
@Composable
private fun PanelAction(
    label: String,
    description: String,
    tag: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    pill: PanelPill = PanelPill.None,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Box(
        modifier =
            Modifier
                .heightIn(min = sizes.touchTarget)
                .widthIn(min = 76.dp)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description }
                .testTag(tag)
                .alpha(if (enabled) 1f else PANEL_ACTION_DISABLED_ALPHA),
        contentAlignment = if (pill == PanelPill.None) Alignment.CenterEnd else Alignment.Center,
    ) {
        if (pill == PanelPill.None) {
            Text(text = label, style = DuaGenAITextStyles.pillLabel)
        } else {
            Surface(
                shape = CircleShape,
                color = if (pill == PanelPill.Filled) TodayPanelColors.ink else Color.Transparent,
                contentColor = if (pill == PanelPill.Filled) TodayPanelColors.fill else TodayPanelColors.ink,
                border =
                    if (pill == PanelPill.Outlined) {
                        BorderStroke(sizes.strokeThin, TodayPanelColors.outline)
                    } else {
                        null
                    },
            ) {
                Box(
                    modifier = Modifier.heightIn(min = 36.dp).widthIn(min = 76.dp).padding(horizontal = spacing.s12),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = label, style = DuaGenAITextStyles.pillLabel, maxLines = 1)
                }
            }
        }
    }
}

private const val PANEL_ACTION_DISABLED_ALPHA = 0.5f

@Composable
private fun TodayWorkFailed(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val retryCd = stringResource(R.string.today_work_retry_cd)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = LocalDuaGenAISpacing.current.xs)
                .testTag("today_work_failed"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuaStatusMessage(
            text = stringResource(R.string.today_work_failed),
            style = DuaGenAITextStyles.chatRowTitle,
            color = MaterialTheme.colorScheme.onBackground,
            liveRegionMode = LiveRegionMode.Polite,
            modifier = Modifier.weight(1f),
        )
        DuaTextButton(
            onClick = onRetry,
            modifier =
                Modifier
                    .heightIn(min = LocalDuaGenAISizes.current.touchTarget)
                    .semantics { contentDescription = retryCd },
        ) {
            Text(text = stringResource(R.string.chat_retry), style = DuaGenAITextStyles.pillLabel)
        }
    }
}

/**
 * An empty chat: first messages, one line each, that send on a tap. [suggestions] (rule-based,
 * `DuaFeatures.ruleSuggestions`) take the place of the four starters.
 */
@Composable
internal fun ChatStarters(
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    suggestions: List<RuleSuggestion> = emptyList(),
) {
    val spacing = LocalDuaGenAISpacing.current
    val ruled =
        suggestions.map { suggestion ->
            val (label, prompt) =
                when (suggestion.kind) {
                    RuleSuggestionKind.RetryTask -> R.string.chat_rule_retry_label to R.string.chat_rule_retry_prompt
                    RuleSuggestionKind.StartTask -> R.string.chat_rule_start_label to R.string.chat_rule_start_prompt
                    RuleSuggestionKind.TodayAction -> R.string.chat_rule_today_label to R.string.chat_rule_today_prompt
                }
            stringResource(label, suggestion.title) to stringResource(prompt, suggestion.title)
        }
    val starters =
        listOf(
            stringResource(R.string.main_chat_next_steps) to stringResource(R.string.chat_next_steps_prompt),
            stringResource(R.string.chat_starter_plan_day).let { it to it },
            stringResource(R.string.chat_starter_draft_reply).let { it to it },
            stringResource(R.string.chat_starter_brainstorm).let { it to it },
        )
    Column(modifier.fillMaxWidth().padding(horizontal = spacing.xs).testTag("chat_starters")) {
        Text(
            text = stringResource(R.string.main_chat_starters_title),
            style = DuaGenAITextStyles.innerTitle,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = spacing.smd).semantics { heading() },
        )
        ruled.ifEmpty { starters }.forEachIndexed { index, (label, prompt) ->
            if (index > 0) HorizontalDivider(color = teamilyPalette().border)
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.Button) { onPick(prompt) }
                        .testTag("chat_starter_$index"),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = label,
                    style = DuaGenAITextStyles.chatRowTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * A channel with no message yet (owner decision 2 Jan 2027): its icon, hello, its purpose when it has one,
 * and one button that asks Dua for tasks that fit. The prompt carries the name and the purpose, because the
 * engine is not told the purpose of the channel it answers in.
 */
@Composable
internal fun ChannelWelcome(
    channel: ChatChannel,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val title = channel.title.ifBlank { stringResource(R.string.drawer_channel_untitled) }
    val purpose = channel.subtitle.trim()
    val prompt =
        if (purpose.isEmpty()) {
            stringResource(R.string.channel_welcome_prompt, title)
        } else {
            stringResource(R.string.channel_welcome_prompt_purpose, title, purpose)
        }
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = spacing.xs).testTag("channel_welcome"),
        verticalArrangement = Arrangement.spacedBy(spacing.s20),
    ) {
        Surface(
            shape = CircleShape,
            color = channelTint(channel.color).copy(alpha = CHANNEL_TILE_ALPHA),
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(channelIconRes(channel.icon)),
                    contentDescription = null,
                    tint = channelTint(channel.color),
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
            Text(
                text = stringResource(R.string.channel_welcome_title, title),
                style = DuaGenAITextStyles.innerTitle,
                color = scheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.channel_welcome_body),
                style = DuaGenAITextStyles.chatReply,
                color = scheme.onBackground,
            )
        }
        if (purpose.isNotEmpty()) {
            Column(Modifier.testTag("channel_welcome_purpose")) {
                HorizontalDivider(color = teamilyPalette().border)
                Column(
                    modifier = Modifier.padding(vertical = spacing.s14),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.new_channel_purpose),
                        style = DuaGenAITextStyles.supportingText,
                        color = scheme.onSurfaceVariant,
                    )
                    Text(text = purpose, style = DuaGenAITextStyles.chatReply, color = scheme.onBackground)
                }
                HorizontalDivider(color = teamilyPalette().border)
            }
        }
        DuaButton(
            onClick = { onPick(prompt) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("channel_welcome_suggest"),
        ) {
            Text(stringResource(R.string.channel_welcome_suggest))
        }
    }
}
