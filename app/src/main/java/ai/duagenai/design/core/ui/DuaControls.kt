package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import androidx.compose.ui.graphics.Color
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyMotion
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.frostedGlassBorder
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.model.AgentLook
import ai.duagenai.design.core.data.SettingsStore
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.semantics.selected

// ===========================================================================
//  Shared controls (the Aibo Paper-Minimalist design system):
//  search pill (`input-field-icon`), switch and switch row (`toggle-*`), and
//  the segmented control (`tabs-segmented`). Screens use these instead of
//  drawing their own copy. Colours come from MaterialTheme roles only, which
//  carry the semantic palette values in both themes.
// ===========================================================================

/**
 * The search pill of the Dua Warm design: `searchFill` (the muted surface at
 * 78%), the 1dp `border` hairline ([outlined] swaps in the surface and the strong
 * border, for the Agent chats top bar), an 18dp search glyph, body-md
 * text, and a clear button once there is a query. At least 48dp tall.
 */
@Composable
fun DuaSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null,
    clearTestTag: String? = null,
    /** Extra modifier for the text input itself, such as a focus requester. */
    inputModifier: Modifier = Modifier,
    outlined: Boolean = false,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val clearCd = stringResource(R.string.home_search_clear_cd)
    val textStyle = MaterialTheme.typography.bodyMedium
    val palette = teamilyPalette()
    Surface(
        modifier = modifier.heightIn(min = sizes.touchTarget),
        shape = TeamilyShapes.capsule,
        color = if (outlined) palette.bgGlass else palette.searchFill,
        border = BorderStroke(sizes.strokeThin, if (outlined) (palette.borderStrong ?: palette.border) else palette.border),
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
                modifier = Modifier.size(sizes.searchIcon),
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
                    .then(inputModifier)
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
                        DuaIcons.Close,
                        contentDescription = clearCd,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.searchIcon),
                    )
                }
            }
        }
    }
}

/**
 * Shared 48 x 28dp switch track with a 24dp thumb. On uses the theme's primary
 * color, off uses the strong `outline`; the thumb is `on-accent` in both.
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
        if (checked) scheme.primary else scheme.outline,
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
                .background(scheme.onPrimary),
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
 * The segmented control (`tabs-segmented`): a CircleShape neutral track
 * with the selected cell on a crisp `surface` pill. Text segments share the width; icon segments are 36dp
 * circles. The track draws 44dp tall inside a 48dp box, so every cell keeps a 48dp target.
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
    val palette = teamilyPalette()
    val track = palette.segmentTrack
    val iconOnly = segments.all { it.icon != null }
    Box(
        modifier = modifier.height(sizes.touchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .wrapContentHeight(Alignment.CenterVertically, unbounded = true)
                .height(sizes.segmentTrack)
                .clip(CircleShape)
                .background(track),
        )
        Row(
            modifier = Modifier
                .then(if (iconOnly) Modifier else Modifier.fillMaxWidth())
                .height(sizes.touchTarget)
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
                            .background(if (active) palette.segmentOn else track),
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
                                .clip(CircleShape)
                                .background(if (active) palette.segmentOn else track)
                                .padding(horizontal = spacing.smd),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = segment.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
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
    if (active) shadow(1.dp, CircleShape) else this

/** The shared primary, tonal, outline, and destructive button styles. */
enum class DuaButtonVariant { Primary, Tonal, Outline, Destructive }

/**
 * The shared text button styles, all pills with a semibold label.
 * [DuaButtonVariant.Primary] is the accent fill with `on-accent` text,
 * [DuaButtonVariant.Tonal] is a tonal action, [DuaButtonVariant.Outline] is a
 * surface button with ink text and the strong border, and [DuaButtonVariant.Destructive] uses the
 * `status-error` fill with `on-error` text for a destructive dialog action. Disabled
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
        DuaButtonVariant.Outline -> scheme.surface to scheme.onSurface
        DuaButtonVariant.Destructive -> scheme.error to scheme.onError
    }
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = TeamilyShapes.capsule,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = ink),
        border = if (variant == DuaButtonVariant.Outline) BorderStroke(sizes.strokeThin, scheme.outline) else null,
        contentPadding = PaddingValues(
            horizontal = if (variant == DuaButtonVariant.Primary) 24.dp else 20.dp,
            vertical = 10.dp,
        ),
    ) {
        ProvideTextStyle(DuaGenAITextStyles.pillLabel) { content() }
    }
}

/**
 * The shared text-only button. Its label is the accent text colour: Material's default, the accent
 * fill, is too dark to read on the dark theme's cards.
 */
@Composable
fun DuaTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = teamilyPalette().accentText,
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
        content = content,
    )
}

/**
 * The design's filter chip: a 40dp pill, white with the strong border at rest and
 * accent-soft with an accent edge when selected. An optional [icon] is drawn before
 * the label.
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
    val palette = teamilyPalette()
    val tappable = onClick != null
    Surface(
        modifier = modifier.then(interaction),
        shape = TeamilyShapes.capsule,
        color = if (selected) palette.accentSoft else palette.bgSurface,
        border = BorderStroke(
            sizes.strokeThin,
            when {
                selected -> scheme.primary
                tappable -> scheme.outline
                else -> scheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .then(if (tappable) Modifier.heightIn(min = sizes.chipHeight) else Modifier)
                .padding(horizontal = if (tappable) 14.dp else spacing.md, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(spacing.xs))
            }
            Text(
                text = label,
                style = if (tappable) DuaGenAITextStyles.filterChip else MaterialTheme.typography.bodySmall,
                color = when {
                    selected -> palette.accentText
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
    val parsedProfileLook = if (seed == null) AgentLook.parse(profileLook) else null
    when {
        bitmap != null -> Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape).then(described).then(modifier),
        )
        parsedProfileLook != null -> Box(
            modifier = Modifier.size(size).clip(CircleShape).then(described).then(modifier),
        ) { DuaBotAvatar(look = parsedProfileLook, size = size) }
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
 * The shared list card container: a
 * 22dp-rounded surface with a hairline edge ("My Profile"). It draws only the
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
    val border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, scheme.outlineVariant)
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
 * The shared text box: a surface fill, a strong outline that becomes a 2dp brand ring on
 * focus, a brand cursor, `radius-code` corners, and a 2dp error outline with its message in [supportingText].
 * Every screen uses this instead of a raw `OutlinedTextField`; the colours are not parameters.
 */
@Composable
fun DuaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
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
    shape: Shape = DuagenAIShapeTokens.field,
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        textStyle = textStyle,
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
            focusedContainerColor = scheme.surface,
            unfocusedContainerColor = scheme.surface,
            disabledContainerColor = scheme.surface,
            errorContainerColor = scheme.surface,
            focusedBorderColor = scheme.primary,
            unfocusedBorderColor = scheme.outline,
            errorBorderColor = scheme.error,
            cursorColor = scheme.primary,
        ),
    )
}

/**
 * The design's one round icon button, 48dp: the accent fill when [primary] ("Add"),
 * otherwise a glass circle. [muted] swaps the glass for the flat muted fill, for a
 * filter circle beside a search field. [selected] paints the brand-soft fill and
 * publishes `selected`. [content] draws the glyph in [LocalContentColor].
 */
@Composable
fun DuaIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
    muted: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val (fill, ink) = when {
        primary -> scheme.primary to scheme.onPrimary
        selected -> palette.accentSoft to palette.accentText
        muted -> scheme.surfaceVariant to scheme.onSurface
        // The glass is drawn by frostedGlass below.
        else -> Color.Transparent to scheme.onSurface
    }
    val useGlass = !primary && !selected && !muted
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .minTouchTarget()
            .size(sizes.controlButton)
            .then(if (useGlass) Modifier.frostedChromeShadow(CircleShape) else Modifier)
            .alpha(if (enabled) 1f else 0.38f)
            .then(if (useGlass) Modifier.frostedGlass(CircleShape) else Modifier)
            .semantics {
                this.contentDescription = contentDescription
                if (selected) this.selected = true
            },
        shape = CircleShape,
        color = fill,
        border = when {
            primary -> null
            selected -> BorderStroke(sizes.strokeThin, palette.accent.copy(alpha = 0.45f))
            muted -> BorderStroke(sizes.strokeThin, palette.border)
            else -> frostedGlassBorder(sizes.strokeThin)
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalContentColor provides ink) { content() }
        }
    }
}

/**
 * A circular avatar with an optional status mini-badge at its bottom-end.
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
 * Shared empty state for a screen with no content: a 72dp accent-soft circle with
 * the glyph, a title, body text and, when [actionLabel] is given, the accent call to
 * action with an optional outlined second one. The one empty state for every list
 * screen; never show it while the list is still loading.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DuaEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    actionTestTag: String? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: () -> Unit = {},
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
                    .size(LocalDuaGenAISizes.current.emptyIconCircle)
                    .clip(CircleShape)
                    .background(teamilyPalette().accentSoft),
                contentAlignment = Alignment.Center,
            ) { icon() }
            Spacer(Modifier.height(spacing.lg))
        }
        Text(
            text = title,
            style = DuaGenAITextStyles.innerTitle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.smd))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 270.dp),
        )
        if (actionLabel != null) {
            Spacer(Modifier.height(spacing.xxl))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.s12, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                DuaButton(
                    onClick = onAction,
                    modifier = if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier,
                ) {
                    Text(text = actionLabel, style = DuaGenAITextStyles.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (secondaryActionLabel != null) {
                    DuaButton(onClick = onSecondaryAction, variant = DuaButtonVariant.Outline) {
                        Text(text = secondaryActionLabel, style = DuaGenAITextStyles.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** The glyph slot of [DuaEmptyState] for a plain vector icon, tinted `accent-brand-text`. */
@Composable
fun DuaEmptyIcon(imageVector: ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = teamilyPalette().accentText,
        modifier = Modifier.size(28.dp),
    )
}

/**
 * Shared dialog: a 28dp surface panel for one question that needs an answer,
 * with a `titleLarge` [title] and `bodyMedium` supporting [text]. One dialog for the whole app, so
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
 * Shared modal bottom sheet with 28dp top corners and a tonal grabber. It has no border: one on
 * [modifier] stays at the top of the screen while the sheet slides down, a stray line over the page.
 * [containerColor] is only for the settings sheet, which sits on canvas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuaSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    dragHandle: (@Composable () -> Unit)? = {
        BottomSheetDefaults.DragHandle(color = teamilyPalette().border)
    },
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = TeamilyShapes.sheetTop,
        containerColor = containerColor,
        dragHandle = dragHandle,
        content = content,
    )
}

/**
 * Shared 1dp hairline rule for card edges, pills, list rows, sheet sections and chat rules. The one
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
 * otherwise the name's first letter on the mint tile.
 * Shared by the Dua home top bar and the Sidebar footer.
 */
@Composable
internal fun DuaMeAvatar(photoPath: String?, userName: String) {
    val initial = Monogram.initial(userName)
    if (photoPath == null && LocalProfileLook.current == null && initial != null) {
        val palette = teamilyPalette()
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(palette.tileMint),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = DuaGenAITextStyles.pillLabel,
                color = palette.tileInk,
            )
        }
        return
    }
    DuaAvatar(photoPath = photoPath, size = 32.dp, contentDescription = null)
}
