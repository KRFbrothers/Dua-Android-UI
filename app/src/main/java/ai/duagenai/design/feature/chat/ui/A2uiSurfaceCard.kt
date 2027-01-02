package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.data.A2uiSurfaceItem
import ai.duagenai.design.core.data.A2uiSurfaceModel
import ai.duagenai.design.core.data.A2uiSurfaceStore
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSwitch
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDuaHaptics
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.json.JSONObject

/** This chat's A2UI surfaces, under its reply. An action goes out as a structured message through [onQuickReply]. */
internal fun LazyListScope.a2uiSurfaceItems(
    chatId: String,
    onQuickReply: (String) -> Unit,
) {
    item(key = "a2ui_surfaces") {
        val all by A2uiSurfaceStore.all.collectAsStateWithLifecycle()
        val surfaces = all[chatId].orEmpty()
        if (surfaces.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(LocalDuaGenAISpacing.current.sm)) {
                surfaces.forEach { surface ->
                    A2uiSurfaceCard(
                        surface = surface,
                        onAction = { event -> onQuickReply(a2uiActionMessage(event)) },
                    )
                }
            }
        }
    }
}

/**
 * An A2UI v0.9 pilot action card: a matte card with toggle and checklist rows and action buttons.
 * Taps on rows change only this card's in-memory state. An action button reports [A2uiActionEvent]
 * with the rows' current state.
 */
@Composable
internal fun A2uiSurfaceCard(
    surface: A2uiSurfaceModel,
    onAction: (A2uiActionEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberDuaHaptics()
    val checked =
        remember(surface) {
            mutableStateMapOf<String, Boolean>().apply {
                surface.items.forEach { item ->
                    when (item) {
                        is A2uiSurfaceItem.Toggle -> put(item.id, item.checked)
                        is A2uiSurfaceItem.ChecklistItem -> put(item.id, item.checked)
                        is A2uiSurfaceItem.ActionButton -> Unit
                    }
                }
            }
        }
    Surface(
        shape = TeamilyShapes.card,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier =
            modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .testTag("a2ui_surface_" + surface.surfaceId),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = surface.title,
                style = DuaGenAITextStyles.rowTitle,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            surface.subtitle?.let { subtitle ->
                Text(text = subtitle, style = DuaGenAITextStyles.snippet, color = scheme.onSurfaceVariant)
            }
            surface.items.forEach { item ->
                when (item) {
                    is A2uiSurfaceItem.Toggle -> {
                        A2uiCheckRow(
                            label = item.label,
                            subtitle = item.subtitle,
                            checked = checked[item.id] == true,
                            role = Role.Switch,
                            onToggle = { checked[item.id] = !(checked[item.id] == true) },
                            tag = "a2ui_toggle_" + item.id,
                        )
                    }

                    is A2uiSurfaceItem.ChecklistItem -> {
                        A2uiCheckRow(
                            label = item.label,
                            subtitle = null,
                            checked = checked[item.id] == true,
                            role = Role.Checkbox,
                            onToggle = { checked[item.id] = !(checked[item.id] == true) },
                            tag = "a2ui_check_" + item.id,
                        )
                    }

                    is A2uiSurfaceItem.ActionButton -> {
                        DuaButton(
                            onClick = {
                                haptics.confirm()
                                onAction(
                                    A2uiActionEvent(
                                        surfaceId = surface.surfaceId,
                                        actionName = item.actionName,
                                        payload = item.payload,
                                        state = checked.toMap(),
                                    ),
                                )
                            },
                            modifier =
                                Modifier
                                    .minTouchTarget()
                                    .heightIn(min = 48.dp)
                                    .testTag("a2ui_action_" + item.id),
                        ) {
                            Text(text = item.label, style = DuaGenAITextStyles.button)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun A2uiCheckRow(
    label: String,
    subtitle: String?,
    checked: Boolean,
    role: Role,
    onToggle: () -> Unit,
    tag: String,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberDuaHaptics()
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(TeamilyShapes.md)
                .toggleable(
                    value = checked,
                    role = role,
                    onValueChange = { newChecked ->
                        haptics.toggle(newChecked)
                        onToggle()
                    },
                ).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        if (role == Role.Checkbox) {
            Icon(
                imageVector = if (checked) DuaIcons.CheckSquare else DuaIcons.Square,
                contentDescription = null,
                tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = DuaGenAITextStyles.chatBody, color = scheme.onSurface)
            if (subtitle != null) {
                Text(text = subtitle, style = DuaGenAITextStyles.snippet, color = scheme.onSurfaceVariant)
            }
        }
        if (role == Role.Switch) {
            // The whole row is the toggle; the switch only shows its state.
            DuaSwitch(checked = checked, onCheckedChange = null)
        }
    }
}

/** An action button tap: the surface, the action, its payload, and the rows' current checked state by id. */
internal data class A2uiActionEvent(
    val surfaceId: String,
    val actionName: String,
    val payload: String?,
    val state: Map<String, Boolean>,
)

/**
 * The action as one structured chat message, sent through the chat's normal send path.
 * The backend does not read it yet; it arrives as the user's message text.
 */
internal fun a2uiActionMessage(event: A2uiActionEvent): String {
    val state = JSONObject()
    event.state.toSortedMap().forEach { (id, value) -> state.put(id, value) }
    return JSONObject()
        .put("type", "a2ui_action")
        .put("surfaceId", event.surfaceId)
        .put("actionName", event.actionName)
        .put("payload", event.payload ?: JSONObject.NULL)
        .put("state", state)
        .toString()
}
