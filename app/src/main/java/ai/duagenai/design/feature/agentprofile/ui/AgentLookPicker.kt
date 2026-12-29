package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.model.AgentLook
import ai.duagenai.design.core.ui.DuaBotAvatar
import ai.duagenai.design.core.ui.DuaChip
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** One part of the Dua Bot: its values, how to read it from a look and how to change it. */
private enum class LookPart(
    @param:StringRes val label: Int,
    val keys: List<String>,
    val of: (AgentLook) -> String,
    val with: (AgentLook, String) -> AgentLook,
) {
    Color(
        R.string.look_tab_color,
        AgentLook.BACKGROUNDS,
        { it.background },
        { look, key -> look.copy(background = key) },
    ),
    Face(R.string.look_tab_face, AgentLook.MOODS, { it.mood }, { look, key -> look.copy(mood = key) }),
    Hat(R.string.look_tab_hat, AgentLook.HEADWEAR, { it.headwear }, { look, key -> look.copy(headwear = key) }),
    Glasses(R.string.look_tab_glasses, AgentLook.EYEWEAR, { it.eyewear }, { look, key -> look.copy(eyewear = key) }),
    Item(R.string.look_tab_item, AgentLook.ITEMS, { it.item }, { look, key -> look.copy(item = key) }),
}

/**
 * The avatar options on the Edit agent screen (owner decision 23 Dec 2026): one chip per part of the Dua Bot,
 * then a cell per value that shows the avatar it would give. [selected] is false while the agent's avatar is not
 * a Dua Bot (a picture or a shape), so no cell is marked before the first pick.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AgentLookPicker(
    look: AgentLook,
    selected: Boolean,
    onLookChange: (AgentLook) -> Unit,
    modifier: Modifier = Modifier,
) {
    var part by rememberSaveable { mutableStateOf(LookPart.Color) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LookPart.entries.forEach { entry ->
                DuaChip(
                    label = stringResource(entry.label),
                    selected = entry == part,
                    onClick = { part = entry },
                    role = Role.Tab,
                )
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            part.keys.forEach { key ->
                val result = part.with(look, key)
                LookCell(
                    look = result,
                    label = stringResource(lookValueLabel(key)),
                    selected = selected && part.of(look) == key,
                    onClick = { onLookChange(result) },
                    modifier = Modifier.testTag("agent_look_$key"),
                )
            }
        }
    }
}

@Composable
private fun LookCell(
    look: AgentLook,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier =
            modifier
                .width(88.dp)
                .clip(TeamilyShapes.card)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = TeamilyShapes.card,
        color = scheme.surface,
        border =
            BorderStroke(
                if (selected) 2.dp else LocalDuaGenAISizes.current.strokeThin,
                if (selected) scheme.primary else scheme.outlineVariant,
            ),
    ) {
        Column(
            Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DuaBotAvatar(look = look, size = 56.dp, modifier = Modifier.clip(CircleShape))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@StringRes
private fun lookValueLabel(key: String): Int =
    when (key) {
        "smile" -> R.string.look_face_smile
        "calm" -> R.string.look_face_calm
        "wow" -> R.string.look_face_wow
        "mint" -> R.string.look_color_mint
        "pink" -> R.string.look_color_pink
        "cyan" -> R.string.look_color_cyan
        "cream" -> R.string.look_color_cream
        "lilac" -> R.string.look_color_lilac
        "sky" -> R.string.look_color_sky
        "beret" -> R.string.look_hat_beret
        "headset" -> R.string.look_hat_headset
        "crown" -> R.string.look_hat_crown
        "round" -> R.string.look_glasses_round
        "shades" -> R.string.look_glasses_shades
        "coffee" -> R.string.look_item_coffee
        "chart" -> R.string.look_item_chart
        "laptop" -> R.string.look_item_laptop
        else -> R.string.look_none
    }

@Preview(name = "Edit agent - light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun EditAgentLightPreview() =
    DuaGenAITheme(darkTheme = false) {
        DuaAgentSettingsScreen(
            agentId = "research",
            agentName = "Research",
            description = "Finds sources.",
            avatar = null,
        )
    }

@Preview(name = "Edit agent - dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun EditAgentDarkPreview() =
    DuaGenAITheme(darkTheme = true) {
        DuaAgentSettingsScreen(
            agentId = "research",
            agentName = "Research",
            description = "Finds sources.",
            avatar = null,
        )
    }
