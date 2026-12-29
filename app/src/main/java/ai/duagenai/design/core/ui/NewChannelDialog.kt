package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.CHANNEL_GROUP_MAX
import ai.duagenai.design.core.data.CHANNEL_SUBTITLE_MAX
import ai.duagenai.design.core.data.CHANNEL_TITLE_MAX
import ai.duagenai.design.core.data.NewChatChannel
import ai.duagenai.design.core.designsystem.DuaAnimatedVisibility
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Dua-Duet `NewChannelDialog` sizes: the preview tile, a picker cell (48dp touch), its ring and its swatch. */
private val PreviewTileSize = 52.dp
private val PickerCellSize = 48.dp
private val PickerRingSize = 44.dp
private val SwatchSize = 34.dp
private val DialogMaxWidth = 420.dp

/**
 * New channel (Dua-Duet `NewChannelDialog`): the icon preview with Change icon, Name, the icon grid and colour
 * swatches, an optional Group, Purpose (the channel's subtitle), then Cancel and Create.
 *
 * @param saving true while the create call runs: Create is off and the fields stay as typed.
 * @param failed true after the server refused the last Create; one line says so.
 * @param onCreate fired by Create with the trimmed draft; the caller creates it and closes the dialog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewChannelDialog(
    onDismiss: () -> Unit,
    onCreate: (NewChatChannel) -> Unit,
    saving: Boolean = false,
    failed: Boolean = false,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    var name by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("") }
    var purpose by rememberSaveable { mutableStateOf("") }
    var iconKey by rememberSaveable { mutableStateOf(CHANNEL_ICON_KEYS.first()) }
    var colorKey by rememberSaveable { mutableStateOf(CHANNEL_COLOR_KEYS.first()) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    val reduceMotion = rememberReduceMotion()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = TeamilyShapes.dialog,
            color = scheme.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(horizontal = spacing.s20, vertical = spacing.xxl)
                    .widthIn(max = DialogMaxWidth)
                    .testTag("new_channel_dialog"),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(spacing.s20),
                verticalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                Text(
                    text = stringResource(R.string.new_channel_title),
                    style = DuaGenAITextStyles.innerTitle,
                    color = scheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )

                // Icon preview + Change icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val previewCd =
                        stringResource(
                            R.string.new_channel_preview_cd,
                            stringResource(channelIconLabel(iconKey)),
                            stringResource(channelColorLabel(colorKey)),
                        )
                    Box(
                        modifier =
                            Modifier
                                .size(PreviewTileSize)
                                .clip(DuagenAIShapeTokens.field)
                                .border(1.dp, palette.border, DuagenAIShapeTokens.field)
                                .clickable(role = Role.Button) { pickerOpen = !pickerOpen }
                                .semantics { contentDescription = previewCd }
                                .testTag("new_channel_icon_preview"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(channelIconRes(iconKey)),
                            contentDescription = null,
                            tint = channelTint(colorKey),
                            modifier = Modifier.size(sizes.iconXxl),
                        )
                    }
                    DuaAnimatedVisibility(visible = !pickerOpen, reduceMotion = reduceMotion) {
                        OutlinedButton(
                            onClick = { pickerOpen = true },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, palette.borderStrong),
                            modifier =
                                Modifier
                                    .padding(start = spacing.s14)
                                    .heightIn(min = sizes.touchTarget)
                                    .testTag("new_channel_change_icon_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.new_channel_change_icon),
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                LabeledField(
                    label = stringResource(R.string.new_channel_name),
                    value = name,
                    onValueChange = { name = it.take(CHANNEL_TITLE_MAX) },
                    hint = stringResource(R.string.new_channel_name_hint),
                    tag = "new_channel_name_input",
                    isRequired = true,
                    errorText = if (failed) stringResource(R.string.new_channel_failed) else null,
                    errorTestTag = "new_channel_error",
                )

                DuaAnimatedVisibility(visible = pickerOpen, reduceMotion = reduceMotion) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.s14),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xxs, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            CHANNEL_ICON_KEYS.forEach { key ->
                                val label =
                                    stringResource(R.string.new_channel_icon_cd, stringResource(channelIconLabel(key)))
                                PickerCell(
                                    selected = key == iconKey,
                                    shape = DuagenAIShapeTokens.iconTile,
                                    contentDescription = label,
                                    tag = "channel_icon_$key",
                                    onClick = { iconKey = key },
                                ) {
                                    Icon(
                                        painter = painterResource(channelIconRes(key)),
                                        contentDescription = null,
                                        tint = channelTint(colorKey),
                                        modifier = Modifier.size(sizes.iconLg),
                                    )
                                }
                            }
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.smd, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            CHANNEL_COLOR_KEYS.forEach { key ->
                                val label =
                                    stringResource(
                                        R.string.new_channel_color_cd,
                                        stringResource(channelColorLabel(key)),
                                    )
                                PickerCell(
                                    selected = key == colorKey,
                                    shape = CircleShape,
                                    contentDescription = label,
                                    tag = "channel_color_$key",
                                    onClick = { colorKey = key },
                                ) {
                                    Box(Modifier.size(SwatchSize).clip(CircleShape).background(channelTint(key)))
                                }
                            }
                        }
                    }
                }

                LabeledField(
                    label = stringResource(R.string.new_channel_group),
                    value = group,
                    onValueChange = { group = it.take(CHANNEL_GROUP_MAX) },
                    hint = stringResource(R.string.new_channel_group_hint),
                    tag = "new_channel_group_input",
                )
                LabeledField(
                    label = stringResource(R.string.new_channel_purpose),
                    value = purpose,
                    onValueChange = { purpose = it.take(CHANNEL_SUBTITLE_MAX) },
                    hint = stringResource(R.string.new_channel_purpose_hint),
                    tag = "new_channel_purpose_input",
                    singleLine = false,
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(spacing.smd, Alignment.End),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, palette.borderStrong),
                        modifier = Modifier.heightIn(min = sizes.touchTarget).testTag("new_channel_cancel_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.new_channel_cancel),
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Button(
                        onClick = {
                            onCreate(
                                NewChatChannel(
                                    title = name.trim(),
                                    group = group.trim().ifEmpty { null },
                                    icon = iconKey,
                                    color = colorKey,
                                    subtitle = purpose.trim(),
                                ),
                            )
                        },
                        enabled = name.isNotBlank() && !saving,
                        shape = CircleShape,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = scheme.primary,
                                contentColor = scheme.onPrimary,
                            ),
                        modifier = Modifier.heightIn(min = sizes.touchTarget).testTag("new_channel_create_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.new_channel_create),
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/** A labeled outlined field delegating to [DuaTextField] (Dua-Duet `NewChannelDialog` inputs). */
@Composable
private fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    tag: String,
    singleLine: Boolean = true,
    isRequired: Boolean = false,
    errorText: String? = null,
    errorTestTag: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    DuaTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(text = label) },
        placeholder = { Text(text = hint, color = scheme.onSurfaceVariant) },
        isRequired = isRequired,
        errorText = errorText,
        errorTestTag = errorTestTag,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        maxLines = if (singleLine) 1 else 4,
        shape = DuagenAIShapeTokens.field,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

/** One choice in the icon grid or the swatch row: a 48dp target with a ring when chosen. */
@Composable
private fun PickerCell(
    selected: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(PickerCellSize)
                .clip(shape)
                .clickable(role = Role.RadioButton, onClick = onClick)
                .semantics {
                    this.selected = selected
                    this.contentDescription = contentDescription
                }.testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(PickerRingSize)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) teamilyPalette().accentText else teamilyPalette().border,
                        shape = shape,
                    ),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Preview(name = "New channel", showBackground = true, widthDp = 411, heightDp = 860)
@Composable
private fun NewChannelDialogPreview() =
    DuaGenAITheme(darkTheme = false) {
        NewChannelDialog(onDismiss = {}, onCreate = {})
    }
