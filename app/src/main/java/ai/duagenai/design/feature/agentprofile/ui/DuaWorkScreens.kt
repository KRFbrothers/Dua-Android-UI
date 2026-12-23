package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import ai.duagenai.design.core.designsystem.TeamilyShapes
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import ai.duagenai.design.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.TeamilyPalette
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.touchTarget48
import ai.duagenai.design.core.ui.DuaSwitch
import ai.duagenai.design.core.common.GROUP_CHAT_PREFIX
import ai.duagenai.design.core.common.MADE_AGENT_PREFIX
import ai.duagenai.design.core.ui.AgentIcon
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.ui.DuaIcons

/* ============================================================================
 *  Dua AI — profile & workspace (approved SVG set 01 … 13)
 *
 *  Thirteen frames, nine destinations:
 *      01 / 02 / 04 / 05  DuaAgentProfileScreen    one scrolling list; Skills and
 *                                                   Connectors expand in place
 *      03                 DuaAgentProfileScreen    ⋯ opens the more-sheet
 *                                                   (Share · Clear Chat History)
 *      06                 DuaAgentConnectAppScreen
 *      07                 DuaAgentWorkspaceScreen  Manage: Overview · Live Sites ·
 *                                                   Mail · Artifacts · Agent API
 *      08 … 12            Overview / Artifacts / Agent API / Live Sites / Mail
 *      13                 DuaAgentNewGroupScreen
 *
 *  Every size, offset and colour is the approved SVG's value (390-wide frame,
 *  content y measured from below the status bar). Shared colours come from
 *  TeamilyPalette; the ones the palette has no slot for (icon-well accents,
 *  switch track / thumb, scrim, sheet handle) are listed once in [AgentColors].
 *  Overview's agent id / public URL have no source yet, so they read
 *  "Agent ID: Not set" / "Public URL: Not set" instead of raw placeholders.
 * ==========================================================================*/

// ---------------------------------------------------------------------------
// Colours
// ---------------------------------------------------------------------------

/** The SVG set's colour roles. Built from [TeamilyPalette] wherever it has the value. */
data class AgentColors(
    val ink: Color, val ink2: Color, val dim: Color, val border: Color, val chrome: Color,
    val recessed: Color, val topbar: Color, val body: Color, val hairline: Color,
    val plusFill: Color, val plusIcon: Color, val primaryInk: Color, val dangerInk: Color,
    val wellInk: Color, val scrim: Color, val sheet: Color,
    val button: Color, val buttonInk: Color, val emptyIconBg: Color, val handle: Color,
)

fun agentColors(p: TeamilyPalette, dark: Boolean): AgentColors = AgentColors(
    ink = p.textPrimary, ink2 = p.textSecondary,
    dim = if (dark) TeamilyMarks.dimDark else p.textSecondary,
    border = p.border, chrome = p.chromeFill, recessed = p.surfaceRecessed,
    topbar = p.topbarBg, body = p.bgElevated,
    hairline = if (dark) TeamilyMarks.hairlineDark else p.border,
    plusFill = p.plusFill, plusIcon = p.plusIcon, primaryInk = p.primaryInk, dangerInk = p.dangerInk,
    wellInk = if (dark) p.primaryInk else p.accent,
    scrim = if (dark) TeamilyMarks.scrimDark else TeamilyMarks.scrimLight,
    sheet = p.topbarBg, button = p.accent, buttonInk = TeamilyMarks.paper,
    emptyIconBg = p.chromeFill,
    handle = if (dark) p.navSelected else p.borderStrong,
)

/** Follows the active theme the same way [teamilyPalette] does (dark palette = light ink). */
@Composable
internal fun rememberAgentColors(): AgentColors {
    val p = teamilyPalette()
    return remember(p) { agentColors(p, dark = p.textPrimary.luminance() > 0.5f) }
}

// ---------------------------------------------------------------------------
// Icons — the SVG set's 24-unit stroke glyphs (1.75 stroke, round caps / joins)
// ---------------------------------------------------------------------------

// ---------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------

// ---------------------------------------------------------------------------
// Per-agent identity — every agent reuses these screens with its id + name
// ---------------------------------------------------------------------------

/**
 * Built-in agent threads. Groups, people and Dua threads are NOT agents, so
 * they keep the plain chat header. The legacy curated chat ids stay mapped
 * even though nothing lists them any more: a thread opened by one (an old
 * link, a test) keeps the agent header it always had.
 */
internal val BUILT_IN_AGENT_IDS: Set<String> = setOf(
    AGENT_CHAT_ID,
    OFFICIAL_AGENT_ID,
    "chat_webpage_developer",
    "chat_slides_assistant",
    "chat_market_research",
    "chat_accounting_assistant",
)

/** True for an agent's thread (built-in or user-made). */
fun isAgentChatId(chatId: String): Boolean =
    chatId.startsWith(MADE_AGENT_PREFIX) || chatId in BUILT_IN_AGENT_IDS

/** Whether [chatId] is a group the user created (New Group), not an agent. */
fun isGroupChatId(chatId: String): Boolean = chatId.startsWith(GROUP_CHAT_PREFIX)

/** Only agents the user made can be deleted; built-in agents cannot. */
fun isUserMadeAgent(agentId: String): Boolean = agentId.startsWith(MADE_AGENT_PREFIX)

/** The Activity behind [this] context, unwrapping ContextWrappers; null if none. */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Layout-neutral 48dp tap target (review fix): [visual] is drawn exactly as
 * before, the click + its semantics sit on a ≥48dp box centred on it
 * ([touchTarget48]), and the pressed ripple stays clipped to [visual].
 */
@Composable
internal fun Modifier.tap48(
    onClick: () -> Unit,
    visual: Modifier,
    label: String? = null,
    shiftUp: Dp = 0.dp,
    enabled: Boolean = true,
): Modifier {
    val src = remember { MutableInteractionSource() }
    return touchTarget48(
        Modifier
            .clickable(enabled = enabled, interactionSource = src, indication = null, onClick = onClick)
            .then(
                if (label != null) {
                    Modifier.semantics {
                        contentDescription = label
                        role = Role.Button
                        if (!enabled) disabled()
                    }
                } else if (!enabled) {
                    Modifier.semantics { disabled() }
                } else {
                    Modifier
                },
            ),
        shiftUp,
    ).then(visual).indication(src, LocalIndication.current)
}

@Composable
internal fun Hairline(c: AgentColors) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
}

/** 56dp app bar. [center] centres icon + title; [close] swaps back for ×. */
@Composable
internal fun AgentAppBar(
    title: String,
    c: AgentColors,
    onBack: () -> Unit,
    center: Boolean = false,
    icon: String? = null,
    close: Boolean = false,
    titleColor: Color = c.ink,
    trailing: (@Composable BoxScope.() -> Unit)? = null,
) {
    val backCd = stringResource(R.string.back)
    val closeCd = stringResource(R.string.close)
    Box(Modifier.fillMaxWidth().height(56.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 4.dp).size(48.dp).clip(CircleShape).clickable(onClick = onBack)
                .semantics { contentDescription = if (close) closeCd else backCd; role = Role.Button },
            contentAlignment = Alignment.Center,
        ) {
            if (close) {
                AgentIcon("close", 24.dp, titleColor)
            } else {
                Icon(
                    imageVector = DuaIcons.Back,
                    contentDescription = null,
                    tint = titleColor,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        if (center) {
            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (icon != null) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(c.emptyIconBg), contentAlignment = Alignment.Center) {
                        AgentIcon(icon, 18.dp, c.wellInk)
                    }
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    color = titleColor,
                    modifier = Modifier.semantics { heading() },
                )
            }
        } else {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = titleColor,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 56.dp)
                    .semantics { heading() },
            )
        }
        trailing?.invoke(this)
    }
}

/**
 * Top region on the top-bar colour: status-bar inset, app bar, optional
 * subtitle and hairline.
 */
@Composable
internal fun AgentTop(
    c: AgentColors,
    subtitle: String? = null,
    hairline: Boolean = true,
    below: (@Composable () -> Unit)? = null,
    bar: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(c.topbar).statusBarsPadding()) {
        if (subtitle != null) {
            Box {
                bar()
                Text(subtitle, style = DuaGenAITextStyles.snippet, color = c.ink2, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 56.dp))
            }
            Spacer(Modifier.height(10.dp))
        } else {
            bar()
        }
        if (hairline) Hairline(c)
        below?.invoke()
    }
}

internal fun launchAgentShare(
    context: Context,
    shareTitle: String,
    shareText: String,
    shareFailedMsg: String,
    onError: (String) -> Unit,
) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    val chooser = Intent.createChooser(send, shareTitle)
    // Only a non-Activity context needs a new task.
    if (context.findActivity() == null) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(chooser) }.isFailure) {
        onError(shareFailedMsg)
    }
}

// ---------------------------------------------------------------------------
// 01 – 05  Profile
// ---------------------------------------------------------------------------

internal enum class Trail { None, ChevRight, ChevDown, ChevUp, Toggle }

/**
 * A Dua Warm settings row: a 48dp `surface-muted` tile with the icon in the brand
 * ink, the label (+ optional secondary line and link), and a chevron or switch.
 * The whole row is one 48dp+ tap target when [onClick] is set; a row with a
 * switch keeps the switch as its own control.
 */
@Composable
internal fun ProfileRow(
    c: AgentColors,
    icon: String,
    title: String,
    subtitle: String? = null,
    link: String? = null,
    trail: Trail = Trail.None,
    checked: Boolean = false,
    onToggle: (Boolean) -> Unit = {},
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(48.dp).clip(TeamilyShapes.md).background(c.recessed), contentAlignment = Alignment.Center) {
            AgentIcon(icon, 24.dp, c.primaryInk)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = DuaGenAITextStyles.cardTitle, color = c.ink)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.ink2)
            if (link != null) Text(link, style = DuaGenAITextStyles.button, color = c.primaryInk, modifier = Modifier.padding(top = 4.dp))
        }
        when (trail) {
            Trail.ChevRight, Trail.ChevDown, Trail.ChevUp -> AgentIcon(
                when (trail) {
                    Trail.ChevRight -> "chev_right"
                    Trail.ChevUp -> "chev_up"
                    else -> "chev_down"
                },
                20.dp, c.ink2,
            )
            Trail.Toggle -> DuaSwitch(checked, onToggle, contentDescription = title)
            Trail.None -> Unit
        }
    }
}

// ---------------------------------------------------------------------------
// Shared list row (07, 08)
// ---------------------------------------------------------------------------

@Composable
internal fun ConversationRow(
    c: AgentColors,
    title: String,
    subtitle: String,
    time: String,
    onClick: () -> Unit,
    avatar: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        avatar()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(text = time, style = DuaGenAITextStyles.meta, color = c.ink2)
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = c.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
