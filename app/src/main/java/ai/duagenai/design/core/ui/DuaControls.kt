package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import androidx.compose.ui.graphics.Color
import ai.duagenai.design.duaavatar.DuaMark
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyMotion
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.data.AgentLook
import ai.duagenai.design.data.SettingsStore
import ai.duagenai.design.duaavatar.DuaProfileAvatar
import ai.duagenai.design.duaavatar.agentShapeKey
import ai.duagenai.design.duaavatar.LocalProfileLook
import ai.duagenai.design.duaavatar.Monogram
import android.graphics.Bitmap
import androidx.compose.runtime.produceState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.border
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.graphics.Shape
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.semantics.selected

// ===========================================================================
//  Shared controls (the Dua Warm component library):
//  search pill (`input-field-icon`), switch and switch row (`toggle-*`), and
//  the segmented control (`tabs-segmented`). Screens use these instead of
//  drawing their own copy. Colours come from MaterialTheme roles only, which
//  carry the Dua Warm values in both themes.
// ===========================================================================

/**
 * The search pill: `secondaryContainer` fill, 1dp `outline` hairline,
 * 20dp search glyph, body-md text, and a clear button once there is a query.
 * At least 48dp tall.
 */
@Composable
fun DuaSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null,
    clearTestTag: String? = null,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val clearCd = stringResource(R.string.home_search_clear_cd)
    val textStyle = MaterialTheme.typography.bodyMedium
    Surface(
        modifier = modifier.heightIn(min = sizes.touchTarget),
        shape = TeamilyShapes.capsule,
        color = teamilyPalette().bgSurface,
        border = BorderStroke(sizes.strokeThin, teamilyPalette().chromeEdge),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = sizes.touchTarget)
                .padding(start = spacing.lg, end = if (query.isNotEmpty()) spacing.xs else spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconBase),
            )
            Spacer(Modifier.width(spacing.smd))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                textStyle = textStyle.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
                    .semantics { contentDescription = placeholder },
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = textStyle,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier
                        .minTouchTarget()
                        .then(if (clearTestTag != null) Modifier.testTag(clearTestTag) else Modifier),
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = clearCd,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
            }
        }
    }
}

/**
 * The Dua Warm switch: a 48 x 28dp pill track, 24dp thumb. On is `primary`
 * with a `surface` thumb; off is `outlineVariant` with a `surface` thumb.
 *
 * With [onCheckedChange] it is its own toggle (role Switch, [contentDescription]
 * as its label, 48dp target). With null it only draws, for a row that owns the
 * toggle, like [DuaSwitchRow].
 */
@Composable
fun DuaSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = rememberReduceMotion()
    val duration = if (reduceMotion) 0 else TeamilyMotion.durationStateChange
    val track by animateColorAsState(
        if (checked) scheme.primary else scheme.outlineVariant,
        animationSpec = tween(duration),
        label = "duaSwitchTrack",
    )
    val thumbX by animateDpAsState(
        if (checked) SwitchThumbTravel else 0.dp,
        animationSpec = tween(duration),
        label = "duaSwitchThumb",
    )
    // touchTarget48 keeps the drawn 48 x 28 footprint for the layout while the
    // toggle and its semantics sit on a 48 x 48 box, so a switch pinned by
    // padding or offsets does not move its neighbours.
    val toggle = if (onCheckedChange != null) {
        Modifier.touchTarget48(
            Modifier
                .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
                .then(
                    if (contentDescription != null) {
                        Modifier.semantics { this.contentDescription = contentDescription }
                    } else {
                        Modifier
                    },
                ),
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(toggle)
            .alpha(if (enabled) 1f else 0.38f)
            .size(SwitchTrackWidth, SwitchTrackHeight)
            .clip(CircleShape)
            .background(track)
            .padding(SwitchTrackInset),
    ) {
        Box(
            Modifier
                .offset { IntOffset(thumbX.roundToPx(), 0) }
                .size(SwitchThumbSize)
                .shadow(1.dp, CircleShape)
                .clip(CircleShape)
                .background(scheme.surface),
        )
    }
}

private val SwitchTrackWidth = 48.dp
private val SwitchTrackHeight = 28.dp
private val SwitchTrackInset = 2.dp
private val SwitchThumbSize = 24.dp
private val SwitchThumbTravel = SwitchTrackWidth - SwitchThumbSize - SwitchTrackInset * 2

/**
 * A settings row with a switch (`toggle-label` / `toggle-description`):
 * title, optional summary under it, [DuaSwitch] at the end. The whole row is
 * the toggle (role Switch, [title] as its label), at least 48dp tall.
 */
@Composable
fun DuaSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = LocalDuaGenAISpacing.current.lg,
        vertical = LocalDuaGenAISpacing.current.smd,
    ),
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = sizes.touchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .semantics { contentDescription = title }
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(spacing.s12))
        DuaSwitch(checked = checked, onCheckedChange = null)
    }
}

/** One cell of a [DuaSegmentedControl]: a text label, or an icon with [label] as its description. */
data class DuaSegment(
    val label: String,
    val icon: ImageVector? = null,
    /** What TalkBack reads, and what a test finds. Defaults to [label]. */
    val contentDescription: String = label,
    /** Optional test tag on the cell. */
    val testTag: String? = null,
)

/**
 * The segmented control (`tabs-segmented`): a 40dp pill track on
 * `secondaryContainer` with a 1dp `outline`, and the selected cell a raised
 * `surface` pill. Text segments share the width; icon segments are 32dp
 * circles. The control is 48dp tall so every cell keeps a 48dp target.
 *
 * Each cell is selectable with [role] and its segment's description, so a
 * screen reader hears "<description>, <role>, selected".
 */
@Composable
fun DuaSegmentedControl(
    segments: List<DuaSegment>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Tab,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    // Dua Warm `dw-seg`: a `surface-muted` track, the selected cell on `surface-card`.
    val palette = teamilyPalette()
    val track = palette.navTabFill
    val iconOnly = segments.all { it.icon != null }
    Box(
        modifier = modifier.height(sizes.touchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .then(if (iconOnly) Modifier else Modifier.fillMaxWidth())
                .height(sizes.pillButton)
                .clip(TeamilyShapes.capsule)
                .background(track)
                .padding(horizontal = spacing.xs)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            segments.forEachIndexed { index, segment ->
                val active = index == selectedIndex
                val cell = Modifier
                    .selectable(selected = active, role = role, onClick = { onSelect(index) })
                    .semantics { contentDescription = segment.contentDescription }
                    .then(if (segment.testTag != null) Modifier.testTag(segment.testTag) else Modifier)
                if (segment.icon != null) {
                    Box(
                        modifier = Modifier
                            .minTouchTarget()
                            .then(cell)
                            .size(sizes.segmentPill)
                            .activePill(active)
                            .clip(CircleShape)
                            .background(if (active) palette.bgSurface else track),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            segment.icon,
                            contentDescription = null,
                            tint = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(cell),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sizes.segmentPill)
                                .activePill(active)
                                .clip(TeamilyShapes.capsule)
                                .background(if (active) palette.bgSurface else track)
                                .padding(horizontal = spacing.smd),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = segment.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** `shadow-sm` under the selected cell only. */
private fun Modifier.activePill(active: Boolean): Modifier =
    if (active) shadow(1.dp, TeamilyShapes.capsule) else this

/** The three Dua Warm button styles ("Create", "Chat", "Invite" in the component library). */
enum class DuaButtonVariant { Primary, Tonal, Outline, Destructive }

/**
 * The one text button: a capsule in the Dua Warm component library's styles.
 * [DuaButtonVariant.Primary] is the filled green call to action,
 * [DuaButtonVariant.Tonal] the pale green chip-like action, and
 * [DuaButtonVariant.Outline] the white button with green text, and
 * [DuaButtonVariant.Destructive] the `status-error` fill with `on-error` text for
 * the action of a dialog that deletes something. Disabled
 * colours stay the Material defaults. The touch target is at least 48dp
 * because Material's [Button] enforces it.
 */
@Composable
fun DuaButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: DuaButtonVariant = DuaButtonVariant.Primary,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sizes = LocalDuaGenAISizes.current
    val (container, ink) = when (variant) {
        DuaButtonVariant.Primary -> scheme.primary to scheme.onPrimary
        DuaButtonVariant.Tonal -> scheme.primaryContainer to scheme.onPrimaryContainer
        DuaButtonVariant.Outline -> scheme.surface to scheme.primary
        DuaButtonVariant.Destructive -> scheme.error to scheme.onError
    }
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = TeamilyShapes.capsule,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = ink),
        border = if (variant == DuaButtonVariant.Primary || variant == DuaButtonVariant.Destructive) null else BorderStroke(sizes.strokeThin, scheme.outline),
        contentPadding = when (variant) {
            DuaButtonVariant.Primary -> PaddingValues(horizontal = 24.dp, vertical = 10.dp)
            DuaButtonVariant.Tonal -> PaddingValues(horizontal = 20.dp, vertical = 8.dp)
            DuaButtonVariant.Outline -> PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            DuaButtonVariant.Destructive -> PaddingValues(horizontal = 20.dp, vertical = 8.dp)
        },
        content = content,
    )
}

/**
 * The one chip, in the Dua Warm component library's two looks: a selected chip
 * is a pale green capsule ("My Automations"); an unselected chip or a plain
 * tag is a grey capsule with a 1dp outline ("engineering-ai"). An [icon] is
 * drawn 16dp in the brand green before the label ("Web Page").
 *
 * With [onClick] null it is a static tag. With [onClick] it is selectable with
 * [role] (a filter is a [Role.Checkbox], a tab row a [Role.Tab]), or a plain
 * button when [role] is [Role.Button]. A tappable chip keeps its drawn size and
 * gets the 48dp touch box from [minTouchTarget].
 */
@Composable
fun DuaChip(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    icon: ImageVector? = null,
    role: Role = Role.Checkbox,
) {
    val scheme = MaterialTheme.colorScheme
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val interaction = when {
        onClick == null -> Modifier
        role == Role.Button -> Modifier.minTouchTarget().clip(TeamilyShapes.capsule).clickable(role = role, onClick = onClick)
        else -> Modifier.minTouchTarget().clip(TeamilyShapes.capsule).selectable(selected = selected, role = role, onClick = onClick)
    }
    Surface(
        modifier = modifier.then(interaction),
        shape = TeamilyShapes.capsule,
        color = if (selected) scheme.primaryContainer else scheme.surfaceVariant,
        border = if (selected) null else BorderStroke(sizes.strokeThin, scheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (selected) 16.dp else 14.dp, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(spacing.xs))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    selected -> scheme.onPrimaryContainer
                    icon != null || onClick != null -> scheme.onSurface
                    else -> scheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The one avatar in the app, in two kinds. For an agent, pass its [seed]: its `look:` value (the Dua Bot) or a
 * small `data:image/` picture from [avatar] shows, and with neither the Dua Bot of that seed shows, so the same
 * agent always looks the same. For the user, leave [seed] out: the saved photo at [photoPath] shows, else the
 * silhouette chosen in Profile, else the default mark. [modifier] is applied last so a ring (`border`) draws over it.
 */
@Composable
fun DuaAvatar(
    size: Dp,
    modifier: Modifier = Modifier,
    seed: String? = null,
    avatar: String? = null,
    photoPath: String? = null,
    /** Bumped on every photo save/clear, so a replaced file always reloads. */
    photoVersion: Long = 0L,
    contentDescription: String? = null,
) {
    val look = remember(avatar) { AgentLook.parse(avatar) }
    val shapeKey = remember(avatar) { agentShapeKey(avatar) }
    val picture = remember(avatar) { if (AgentLook.isPicture(avatar)) decodeAvatarPicture(avatar) else null }
    // Decoded off the main thread and downsampled, keyed on path AND version so a new photo always reloads.
    val photo by produceState<Bitmap?>(initialValue = null, photoPath, photoVersion) {
        value = photoPath?.let { path -> withContext(Dispatchers.IO) { SettingsStore.decodeSampledFile(path) } }
    }
    val described = if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier
    val bitmap = photo
    val profileLook = LocalProfileLook.current
    when {
        bitmap != null -> Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape).then(described).then(modifier),
        )
        seed == null && AgentLook.parse(profileLook) != null -> Box(
            modifier = Modifier.size(size).clip(CircleShape).then(described).then(modifier),
        ) { DuaBotAvatar(look = AgentLook.parse(profileLook)!!, size = size) }
        seed == null && profileLook != null ->
            DuaProfileAvatar(look = profileLook, size = size, contentDescription = contentDescription, modifier = modifier)
        seed == null ->
            DuaMark(size = size, contentDescription = contentDescription, modifier = modifier)
        shapeKey != null ->
            DuaProfileAvatar(look = shapeKey, size = size, contentDescription = contentDescription, modifier = modifier)
        else -> Box(
            modifier = Modifier.size(size).clip(CircleShape).then(described).then(modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (picture != null) {
                Image(
                    bitmap = picture,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(size),
                )
            } else {
                DuaBotAvatar(look = look ?: AgentLook.fromSeed(seed), size = size)
            }
        }
    }
}

/** The picture inside a `data:image/...;base64,...` avatar value, or null when it cannot be read. */
private fun decodeAvatarPicture(value: String?): ImageBitmap? = runCatching {
    val bytes = Base64.decode(value.orEmpty().substringAfter("base64,"), Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()

/**
 * The one list card container from the Dua Warm component library: a
 * 20dp-rounded surface with a 1dp outline ("My Profile"). It draws only the
 * container; the row or column inside is the caller's. With [onClick] the
 * whole card is one button.
 */
@Composable
fun DuaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, scheme.outline)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = TeamilyShapes.card,
            color = scheme.surface,
            border = border,
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = TeamilyShapes.card,
            color = scheme.surface,
            border = border,
            content = content,
        )
    }
}

/**
 * The one text box (Dua Warm `TextField`): a `canvas-bg` fill, a hairline outline that becomes a 2dp brand ring on
 * focus, a brand cursor, `radius-code` corners, and a 2dp error outline with its message in [supportingText].
 * Every screen uses this instead of a raw `OutlinedTextField`; the colours are not parameters.
 */
@Composable
fun DuaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    /** Only for a pill composer or search; a form field keeps the default `radius-code`. */
    shape: Shape = TeamilyShapes.md,
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        supportingText = supportingText,
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        shape = shape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = scheme.background,
            unfocusedContainerColor = scheme.background,
            disabledContainerColor = scheme.background,
            errorContainerColor = scheme.background,
            focusedBorderColor = scheme.primary,
            unfocusedBorderColor = DuaGenAITheme.colors.hairline,
            errorBorderColor = scheme.error,
            cursorColor = scheme.primary,
        ),
    )
}

/**
 * The one round icon button from the Dua Warm component library: a 44dp circle,
 * green with a white glyph when [primary] ("Add"), otherwise the grey
 * secondary-container circle with a 1dp outline ("Filter"). [selected] paints
 * the pale green fill and publishes `selected` so the state is announced.
 * [content] draws the glyph in [LocalContentColor]. The circle stays 44dp and
 * the touch box is 48dp via [minTouchTarget].
 */
@Composable
fun DuaIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sizes = LocalDuaGenAISizes.current
    val (fill, ink) = when {
        primary -> scheme.primary to scheme.onPrimary
        selected -> scheme.primaryContainer to scheme.onPrimaryContainer
        else -> teamilyPalette().bgSurface to scheme.onSurface
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .minTouchTarget()
            .size(sizes.controlButton)
            .alpha(if (enabled) 1f else 0.38f)
            .semantics {
                this.contentDescription = contentDescription
                if (selected) this.selected = true
            },
        shape = CircleShape,
        color = fill,
        border = if (primary || selected) null else BorderStroke(sizes.strokeThin, teamilyPalette().chromeEdge),
    ) {
        Box(contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalContentColor provides ink) { content() }
        }
    }
}

/**
 * A circular avatar with an optional green mini-badge at its bottom-end.
 * The badge is ringed in [ring] (the surface behind it) so it reads as a badge.
 */
@Composable
fun DuaBadgedAvatar(
    ring: Color,
    miniBadge: Boolean,
    size: Dp,
    mini: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    // The default badge is resolved HERE, not in the parameter list: a default
    // argument cannot read a composition local, so `sizes` is not in scope
    // there. Null means "use the standard badge".
    val badge: @Composable () -> Unit = mini ?: { DuaMark(size = sizes.avatarBadge) }
    val badgeSize = if (size > sizes.controlButton) sizes.avatarBadgeLg else sizes.avatarBadgeSm
    Box(Modifier.size(size + spacing.xs)) {
        Box(Modifier.align(Alignment.TopStart).size(size).clip(CircleShape)) { content() }
        if (miniBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(ring)
                    .padding(spacing.xxxs),
                contentAlignment = Alignment.Center,
            ) {
                badge()
            }
        }
    }
}

/**
 * Dua Warm `EmptyState`: what a screen shows before there is anything in it. Centred and quiet: an
 * optional 56dp `surface-muted` tile holding an [icon], a `titleMedium` [title], a `bodyMedium`
 * `text-secondary` [body] and, when [actionLabel] is given, exactly one tonal button. The one empty
 * state for every list screen; never show it while the list is still loading.
 */
@Composable
fun DuaEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xxxl, vertical = spacing.huge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(TeamilyShapes.md)
                    .background(teamilyPalette().navTabFill),
                contentAlignment = Alignment.Center,
            ) { icon() }
            Spacer(Modifier.height(spacing.lg))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.xs))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null) {
            Spacer(Modifier.height(spacing.lg))
            DuaButton(onClick = onAction, variant = DuaButtonVariant.Tonal) {
                Text(text = actionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The glyph slot of [DuaEmptyState] for a plain vector icon, tinted `text-secondary`. */
@Composable
fun DuaEmptyIcon(imageVector: ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(28.dp),
    )
}

/**
 * Dua Warm `Dialog`: a 28dp `surface-card` panel for one question that needs an answer, with a
 * `titleLarge` [title] and `bodyMedium` `text-secondary` [text]. The one dialog for the whole app, so
 * every confirm, rename and sign-in box looks the same.
 */
@Composable
fun DuaAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        title = title?.let { t ->
            { ProvideTextStyle(MaterialTheme.typography.titleLarge) { t() } }
        },
        text = text?.let { body ->
            { ProvideTextStyle(MaterialTheme.typography.bodyMedium) { body() } }
        },
        shape = TeamilyShapes.dialog,
        containerColor = scheme.surface,
        tonalElevation = 0.dp,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurfaceVariant,
    )
}

/**
 * Dua Warm `Sheet`: a modal bottom sheet on `surface-card`, 28dp on the top corners, a hairline edge and
 * a `surface-muted` grabber. [containerColor] is only for the settings sheet, which sits on `canvas-bg`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuaSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    dragHandle: (@Composable () -> Unit)? = {
        BottomSheetDefaults.DragHandle(color = teamilyPalette().navTabFill)
    },
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, MaterialTheme.colorScheme.outline)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.border(border, TeamilyShapes.sheetTop),
        sheetState = sheetState,
        shape = TeamilyShapes.sheetTop,
        containerColor = containerColor,
        dragHandle = dragHandle,
        content = content,
    )
}

/**
 * Dua Warm `hairline-border` rule: 1dp in the same `hairline` colour as every card and pill edge. The one
 * divider for list rows, sheet sections and chat rules, so no screen picks its own colour or thickness.
 */
@Composable
fun DuaDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = LocalDuaGenAISizes.current.strokeThin,
        color = teamilyPalette().listCardEdge,
    )
}

/**
 * The user's own face at 32dp: the photo or chosen look when there is one,
 * otherwise the name's first letter in a pale-green circle (Dua Warm).
 * Shared by the Dua home top bar and the Sidebar footer.
 */
@Composable
internal fun DuaMeAvatar(photoPath: String?, userName: String) {
    val initial = Monogram.initial(userName)
    if (photoPath == null && LocalProfileLook.current == null && initial != null) {
        val palette = teamilyPalette()
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(palette.primarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = DuaGenAITextStyles.navLabel,
                fontWeight = FontWeight.Bold,
                color = palette.accentText,
            )
        }
        return
    }
    DuaAvatar(photoPath = photoPath, size = 32.dp, contentDescription = null)
}
