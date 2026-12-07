package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.data.AgentLook
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The six groups of the "Customize" sheet, in tab order. */
private enum class LookTab { Presets, Mood, Background, Headwear, Eyewear, Item }

/** One tappable cell: the look it would give, under [key] (the label's source). */
private data class LookOption(val key: String, val result: AgentLook)

/**
 * "Customize <agent>": the Dua Bot builder as a bottom sheet. A big preview, Remix (a random look) and Clear
 * (take every piece off), then six tabs (Presets, Mood, Background, Headwear, Eyewear, Handheld items) of cells
 * that each show the look they would give. Nothing is kept until Save look; Cancel and a swipe down drop it.
 * [onSave] gets the finished look, which the caller stores as the agent's `avatar`.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AgentLookSheet(
    agentName: String,
    initial: AgentLook,
    onSave: (AgentLook) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var encoded by rememberSaveable { mutableStateOf(initial.encode()) }
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val draft = AgentLook.parse(encoded) ?: initial
    val tab = LookTab.entries[tabIndex.coerceIn(0, LookTab.entries.lastIndex)]
    fun pick(look: AgentLook) { encoded = look.encode() }

    val options: List<LookOption> = when (tab) {
        LookTab.Presets -> AgentLook.PRESETS.map { (key, look) -> LookOption(key, look) }
        LookTab.Mood -> AgentLook.MOODS.map { LookOption(it, draft.copy(mood = it)) }
        LookTab.Background -> AgentLook.BACKGROUNDS.map { LookOption(it, draft.copy(background = it)) }
        LookTab.Headwear -> AgentLook.HEADWEAR.map { LookOption(it, draft.copy(headwear = it)) }
        LookTab.Eyewear -> AgentLook.EYEWEAR.map { LookOption(it, draft.copy(eyewear = it)) }
        LookTab.Item -> AgentLook.ITEMS.map { LookOption(it, draft.copy(item = it)) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = scheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.look_title, agentName),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.look_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            DuaBotAvatar(look = draft, size = 112.dp, modifier = Modifier.clip(RoundedCornerShape(28.dp)))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                DuaButton(
                    onClick = {
                        pick(
                            AgentLook(
                                mood = AgentLook.MOODS.random(Random),
                                background = AgentLook.BACKGROUNDS.random(Random),
                                headwear = AgentLook.HEADWEAR.random(Random),
                                eyewear = AgentLook.EYEWEAR.random(Random),
                                item = AgentLook.ITEMS.random(Random),
                            ),
                        )
                    },
                    variant = DuaButtonVariant.Tonal,
                ) { Text(stringResource(R.string.look_remix)) }
                TextButton(onClick = { pick(AgentLook(background = draft.background)) }) {
                    Text(stringResource(R.string.look_clear))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LookTab.entries.forEachIndexed { index, t ->
                    DuaChip(
                        label = stringResource(lookTabLabel(t)),
                        selected = index == tabIndex,
                        onClick = { tabIndex = index },
                        role = Role.Tab,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (row in options.chunked(3)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (option in row) {
                            LookCell(
                                option = option,
                                selected = option.result == draft,
                                onClick = { pick(option.result) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.look_cancel)) }
                Spacer(Modifier.width(8.dp))
                DuaButton(onClick = { onSave(draft) }) { Text(stringResource(R.string.look_save)) }
            }
        }
    }
}

@Composable
private fun LookCell(option: LookOption, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val sizes = LocalDuaGenAISizes.current
    Surface(
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = TeamilyShapes.card,
        color = scheme.surface,
        border = BorderStroke(if (selected) 2.dp else sizes.strokeThin, if (selected) scheme.primary else scheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DuaBotAvatar(look = option.result, size = 64.dp, modifier = Modifier.clip(RoundedCornerShape(16.dp)))
            Text(
                text = stringResource(lookOptionLabel(option.key)),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

private fun lookTabLabel(tab: LookTab): Int = when (tab) {
    LookTab.Presets -> R.string.look_tab_presets
    LookTab.Mood -> R.string.look_tab_mood
    LookTab.Background -> R.string.look_tab_background
    LookTab.Headwear -> R.string.look_tab_headwear
    LookTab.Eyewear -> R.string.look_tab_eyewear
    LookTab.Item -> R.string.look_tab_item
}

private fun lookOptionLabel(key: String): Int = when (key) {
    "designer" -> R.string.look_preset_designer
    "developer" -> R.string.look_preset_developer
    "product" -> R.string.look_preset_product
    "leader" -> R.string.look_preset_leader
    "smile" -> R.string.look_mood_smile
    "calm" -> R.string.look_mood_calm
    "wow" -> R.string.look_mood_wow
    "mint" -> R.string.look_bg_mint
    "pink" -> R.string.look_bg_pink
    "cyan" -> R.string.look_bg_cyan
    "cream" -> R.string.look_bg_cream
    "lilac" -> R.string.look_bg_lilac
    "sky" -> R.string.look_bg_sky
    "beret" -> R.string.look_head_beret
    "headset" -> R.string.look_head_headset
    "crown" -> R.string.look_head_crown
    "round" -> R.string.look_eye_round
    "shades" -> R.string.look_eye_shades
    "coffee" -> R.string.look_item_coffee
    "chart" -> R.string.look_item_chart
    "laptop" -> R.string.look_item_laptop
    else -> R.string.look_none
}
