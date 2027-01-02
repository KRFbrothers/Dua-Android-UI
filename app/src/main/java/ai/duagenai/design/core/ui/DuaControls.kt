package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyMotion
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

// ===========================================================================
//  Shared controls (the Aibo Paper-Minimalist design system):
//  search pill (`input-field-icon`), switch and switch row (`toggle-*`), and
//  the segmented control (`tabs-segmented`). Screens use these instead of
//  drawing their own copy. Colours come from MaterialTheme roles only, which
//  carry the semantic palette values in both themes.
// ===========================================================================

/**
 * The search pill of the Dua Warm design: `searchFill` (the muted surface at
 * 65%), the 1dp `border` hairline ([outlined] swaps in the surface and the strong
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
    val state = rememberTextFieldState(initialText = query)
    val currentQuery by rememberUpdatedState(query)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    var lastEmittedQuery by remember { mutableStateOf(query) }

    LaunchedEffect(query) {
        if (query != lastEmittedQuery && state.text.toString() != query) {
            state.setTextAndPlaceCursorAtEnd(query)
        }
        lastEmittedQuery = query
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .collect { newText ->
                lastEmittedQuery = newText
                if (newText != currentQuery) {
                    currentOnQueryChange(newText)
                }
            }
    }

    val hasText = state.text.isNotEmpty()
    Surface(
        modifier = modifier.heightIn(min = sizes.touchTarget),
        shape = TeamilyShapes.capsule,
        color = if (outlined) palette.bgGlass else palette.searchFill,
        border = BorderStroke(sizes.strokeThin, if (outlined) palette.borderStrong else palette.border),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.touchTarget)
                    .padding(start = spacing.lg, end = if (hasText) spacing.xs else spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                DuaIcons.Search,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.searchIcon),
            )
            Spacer(Modifier.width(spacing.smd))
            BasicTextField(
                state = state,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                textStyle = textStyle.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                modifier =
                    Modifier
                        .weight(1f)
                        .then(inputModifier)
                        .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
                        .semantics { contentDescription = placeholder },
                decorator = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (state.text.isEmpty()) {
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
            if (hasText) {
                IconButton(
                    onClick = {
                        state.clearText()
                        lastEmittedQuery = ""
                        currentOnQueryChange("")
                    },
                    modifier =
                        Modifier
                            .minTouchTarget()
                            .then(if (clearTestTag != null) Modifier.testTag(clearTestTag) else Modifier),
                ) {
                    Icon(
                        DuaIcons.X,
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
    val duration = if (reduceMotion) 0 else TeamilyMotion.DURATION_STATE_CHANGE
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
    val toggle =
        if (onCheckedChange != null) {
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
        modifier =
            modifier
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
    contentPadding: PaddingValues =
        PaddingValues(
            horizontal = LocalDuaGenAISpacing.current.lg,
            vertical = LocalDuaGenAISpacing.current.smd,
        ),
    /** For a title the owner wrote, which can be a whole page long. */
    titleMaxLines: Int = Int.MAX_VALUE,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = sizes.touchTarget)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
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
    /** Narrower side padding inside text cells, for four or more segments on a narrow phone. */
    compactLabelPadding: Boolean = false,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val track = palette.segmentTrack
    val iconOnly = segments.all { it.icon != null }
    Box(
        modifier = modifier.heightIn(min = sizes.touchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(vertical = 2.dp)
                .clip(CircleShape)
                .background(track),
        )
        Row(
            modifier =
                Modifier
                    .then(if (iconOnly) Modifier else Modifier.fillMaxWidth().height(IntrinsicSize.Min))
                    .heightIn(min = sizes.touchTarget)
                    .padding(horizontal = spacing.xs)
                    .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            segments.forEachIndexed { index, segment ->
                val active = index == selectedIndex
                val cell =
                    Modifier
                        .selectable(selected = active, role = role, onClick = { onSelect(index) })
                        .semantics { contentDescription = segment.contentDescription }
                        .then(if (segment.testTag != null) Modifier.testTag(segment.testTag) else Modifier)
                if (segment.icon != null) {
                    Box(
                        modifier =
                            Modifier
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
                        modifier =
                            Modifier
                                .weight(1f)
                                .heightIn(min = sizes.touchTarget)
                                .fillMaxHeight()
                                .then(cell)
                                .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = sizes.segmentPill)
                                    .fillMaxHeight()
                                    .activePill(active)
                                    .clip(CircleShape)
                                    .background(if (active) palette.segmentOn else track)
                                    .padding(
                                        horizontal = if (compactLabelPadding) spacing.xs else spacing.smd,
                                        vertical = spacing.xs,
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = segment.label,
                                style =
                                    MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                color = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** `shadow-sm` under the selected cell only. */
private fun Modifier.activePill(active: Boolean): Modifier = if (active) shadow(1.dp, CircleShape) else this

/** The shared primary, tonal, outline, and destructive button styles. */
enum class DuaButtonVariant { Primary, Tonal, Outline, Destructive }

/**
 * The shared text button styles, all pills with a semibold label.
 * [DuaButtonVariant.Primary] is the accent fill with `on-accent` text,
 * [DuaButtonVariant.Tonal] is a tonal action with the strong border, [DuaButtonVariant.Outline] is a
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
    val (container, ink) =
        when (variant) {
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
        border =
            if (variant == DuaButtonVariant.Outline || variant == DuaButtonVariant.Tonal) {
                BorderStroke(sizes.strokeThin, scheme.outline)
            } else {
                null
            },
        contentPadding =
            PaddingValues(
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
    val interaction =
        when {
            onClick == null -> {
                Modifier
            }

            role == Role.Button -> {
                Modifier
                    .minTouchTarget()
                    .clip(TeamilyShapes.capsule)
                    .clickable(role = role, onClick = onClick)
            }

            role == Role.Checkbox -> {
                Modifier
                    .minTouchTarget()
                    .clip(TeamilyShapes.capsule)
                    .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
            }

            else -> {
                Modifier
                    .minTouchTarget()
                    .clip(TeamilyShapes.capsule)
                    .selectable(selected = selected, role = role, onClick = onClick)
            }
        }
    val palette = teamilyPalette()
    val tappable = onClick != null
    Surface(
        modifier = modifier.then(interaction),
        shape = TeamilyShapes.capsule,
        color = if (selected) palette.accentSoft else palette.bgSurface,
        border =
            BorderStroke(
                sizes.strokeThin,
                when {
                    selected -> scheme.primary
                    tappable -> scheme.outline
                    else -> scheme.outlineVariant
                },
            ),
    ) {
        Row(
            modifier =
                Modifier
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
                color =
                    when {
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
    val cardFill = teamilyPalette().cardFill
    val border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, scheme.outlineVariant)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = TeamilyShapes.card,
            color = cardFill,
            border = border,
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = TeamilyShapes.card,
            color = cardFill,
            border = border,
            content = content,
        )
    }
}

@Composable
private fun duaTextFieldColors(): TextFieldColors {
    val scheme = MaterialTheme.colorScheme
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = scheme.surface,
        unfocusedContainerColor = scheme.surface,
        disabledContainerColor = scheme.surface,
        errorContainerColor = scheme.surface,
        focusedBorderColor = scheme.primary,
        unfocusedBorderColor = scheme.outline,
        errorBorderColor = scheme.error,
        cursorColor = scheme.primary,
    )
}

@Composable
private fun duaFieldLabel(
    label: @Composable () -> Unit,
    isRequired: Boolean,
): @Composable () -> Unit {
    val requiredIndicator = if (isRequired) stringResource(R.string.input_required_indicator) else null
    return if (requiredIndicator != null) {
        {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                label()
                Text(
                    text = requiredIndicator,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    } else {
        label
    }
}

private fun duaFieldSupportingText(
    resolvedError: String?,
    errorTestTag: String?,
    supportingText: (@Composable () -> Unit)?,
): (@Composable () -> Unit)? =
    when {
        resolvedError != null -> {
            {
                val errorModifier =
                    if (errorTestTag != null) {
                        Modifier
                            .semantics(mergeDescendants = true) {
                                liveRegion = LiveRegionMode.Assertive
                            }.testTag(errorTestTag)
                    } else {
                        Modifier.semantics {
                            liveRegion = LiveRegionMode.Assertive
                        }
                    }
                Text(text = resolvedError, modifier = errorModifier)
            }
        }

        else -> {
            supportingText
        }
    }

private fun Modifier.duaFieldSemantics(
    resolvedError: String?,
    requiredState: String?,
): Modifier =
    if (resolvedError != null || requiredState != null) {
        semantics {
            if (resolvedError != null) error(resolvedError)
            if (requiredState != null) stateDescription = requiredState
        }
    } else {
        this
    }

/**
 * The shared text box: a surface fill, a strong outline that becomes a 2dp brand ring on
 * focus, a brand cursor, `radius-code` corners, and a 2dp error outline with its message in
 * [supportingText] or [errorText]. Every screen uses this instead of a raw `OutlinedTextField`;
 * the colours are not parameters. A programmatic [label] is required so assistive technologies
 * announce the field purpose both when empty and when populated.
 */
@Composable
fun DuaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable () -> Unit,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    errorText: String? = null,
    errorTestTag: String? = null,
    isRequired: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    /** Only for a pill composer or search; a form field keeps the default `radius-code`. */
    shape: Shape = DuagenAIShapeTokens.field,
) {
    val resolvedError = errorText?.takeIf { it.isNotBlank() }
    val effectiveIsError = isError || resolvedError != null
    val requiredState = if (isRequired) stringResource(R.string.input_required_state) else null
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.duaFieldSemantics(resolvedError, requiredState),
        enabled = enabled,
        textStyle = textStyle,
        label = duaFieldLabel(label, isRequired),
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        supportingText = duaFieldSupportingText(resolvedError, errorTestTag, supportingText),
        isError = effectiveIsError,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        shape = shape,
        colors = duaTextFieldColors(),
    )
}

/**
 * State-based secure text box matching [DuaTextField] colours, shape, required indicator,
 * and error semantics for password and token inputs.
 */
@Composable
fun DuaSecureTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable () -> Unit,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    errorText: String? = null,
    errorTestTag: String? = null,
    isRequired: Boolean = false,
    inputTransformation: InputTransformation? = null,
    textObfuscationMode: TextObfuscationMode = TextObfuscationMode.Hidden,
    textObfuscationCharacter: Char = '\u2022',
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    shape: Shape = DuagenAIShapeTokens.field,
) {
    val resolvedError = errorText?.takeIf { it.isNotBlank() }
    val effectiveIsError = isError || resolvedError != null
    val requiredState = if (isRequired) stringResource(R.string.input_required_state) else null
    val effectiveLabel = duaFieldLabel(label, isRequired)
    val obfuscatedSemantics =
        if (textObfuscationMode != TextObfuscationMode.Visible) {
            val masked = textObfuscationCharacter.toString().repeat(state.text.length)
            Modifier.semantics {
                editableText = AnnotatedString(masked)
            }
        } else {
            Modifier
        }
    OutlinedSecureTextField(
        state = state,
        modifier =
            modifier
                .duaFieldSemantics(resolvedError, requiredState)
                .then(obfuscatedSemantics),
        enabled = enabled,
        textStyle = textStyle,
        label = { effectiveLabel() },
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        supportingText = duaFieldSupportingText(resolvedError, errorTestTag, supportingText),
        isError = effectiveIsError,
        inputTransformation = inputTransformation,
        textObfuscationMode = textObfuscationMode,
        textObfuscationCharacter = textObfuscationCharacter,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        shape = shape,
        colors = duaTextFieldColors(),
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
    val (fill, ink) =
        when {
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
        modifier =
            modifier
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
        border =
            when {
                primary -> null
                selected -> BorderStroke(sizes.strokeThin, palette.accentText)
                muted -> BorderStroke(sizes.strokeThin, palette.border)
                else -> null
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalContentColor provides ink) { content() }
        }
    }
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
