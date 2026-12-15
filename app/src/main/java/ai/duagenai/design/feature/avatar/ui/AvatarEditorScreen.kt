package ai.duagenai.design.feature.avatar.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.AgentSilhouette
import ai.duagenai.design.core.ui.AgentSwatch
import ai.duagenai.design.core.ui.DuaBotAvatar
import ai.duagenai.design.core.ui.DuaBotLookEditor
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaProfileCard
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.core.ui.SilhouetteAvatar
import ai.duagenai.design.core.ui.parseProfileLook
import ai.duagenai.design.core.ui.profileLookKey
import ai.duagenai.design.core.model.AgentLook
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/* ============================================================================
 *  Dua Profile — standalone Shape & Colour avatar picker.
 *
 *  Sole responsibility: pick or change a silhouette (15 shapes) and colour
 *  (9 swatches) with Remix / Clear controls and a morphing preview card.
 * ==========================================================================*/

/** Shapes per row in the shape grid (15 shapes = 3 rows). */
private const val ProfileShapeColumns = 5

/** The two avatar kinds the app keeps, as tabs of the Avatar editor. */
enum class AvatarEditorTab { Shapes, Bot }

/**
 * The one Avatar editor: Back, the title and Done, a big preview, then (when [tabs] offers both) a Shapes | Dua Bot
 * switch over one card. Shapes = the silhouettes, colours and Reset; Dua Bot = Remix, Clear and the look pieces.
 * Done hands back ONE stored value, either a `look:` Dua Bot string or a shape/colour key ([profileLookKey]);
 * `DuaAvatar` draws both. [initial] picks the opening tab; with none, [botSeed] gives an agent its seeded bot.
 * Back discards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvatarEditorScreen(
    modifier: Modifier = Modifier,
    tabs: List<AvatarEditorTab> = AvatarEditorTab.entries,
    initial: String? = null,
    botSeed: String = "",
    onSave: (String) -> Unit = {},
    onCancel: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val initialBot = remember(initial) { AgentLook.parse(initial) }
    val (initialSilhouette, initialSwatch) = remember(initial) { parseProfileLook(initial) }
    var tab by rememberSaveable {
        mutableStateOf(if (initialBot != null && AvatarEditorTab.Bot in tabs) AvatarEditorTab.Bot else tabs.first())
    }
    var silhouette by rememberSaveable { mutableStateOf(initialSilhouette) }
    var swatch by rememberSaveable { mutableStateOf(initialSwatch) }
    var botEncoded by rememberSaveable { mutableStateOf((initialBot ?: AgentLook.fromSeed(botSeed)).encode()) }
    val bot = AgentLook.parse(botEncoded) ?: AgentLook()

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    DuaIconButton(
                        onClick = onCancel,
                        contentDescription = stringResource(R.string.back),
                        modifier = Modifier.padding(start = spacing.xs),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.profile_picture_avatar),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                actions = {
                    DuaButton(
                        onClick = {
                            onSave(if (tab == AvatarEditorTab.Bot) bot.encode() else profileLookKey(silhouette, swatch))
                        },
                        modifier = Modifier
                            .padding(end = spacing.gutter)
                            .sizeIn(minHeight = MinTouchTarget),
                    ) {
                        Text(stringResource(R.string.avatar_done), style = DuaGenAITextStyles.button)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (tab == AvatarEditorTab.Bot) {
                DuaBotAvatar(
                    look = bot,
                    size = 148.dp,
                    modifier = Modifier.clip(CircleShape).testTag("profile_avatar_preview"),
                )
            } else {
                SilhouetteAvatar(
                    silhouette = silhouette,
                    fill = swatch.color(palette),
                    size = 148.dp,
                    shape = RectangleShape,
                    contentDescription = stringResource(R.string.avatar_preview_cd, silhouette.label, swatch.label),
                    showEyes = true,
                    animateMorph = true,
                    modifier = Modifier.testTag("profile_avatar_preview"),
                )
            }
            Spacer(Modifier.height(spacing.lg))
            if (tabs.size > 1) {
                DuaSegmentedControl(
                    segments = tabs.map { DuaSegment(stringResource(avatarTabLabel(it))) },
                    selectedIndex = tabs.indexOf(tab).coerceAtLeast(0),
                    onSelect = { tab = tabs[it] },
                )
                Spacer(Modifier.height(spacing.lg))
            }
            DuaProfileCard {
                if (tab == AvatarEditorTab.Bot) {
                    DuaBotLookEditor(look = bot, onLookChange = { botEncoded = it.encode() })
                } else {
                    DuaShapeColorControls(
                        silhouette = silhouette,
                        swatch = swatch,
                        onSilhouetteChange = { silhouette = it },
                        onSwatchChange = { swatch = it },
                    )
                }
            }
        }
    }
}

@StringRes
private fun avatarTabLabel(tab: AvatarEditorTab): Int = when (tab) {
    AvatarEditorTab.Shapes -> R.string.avatar_tab_shapes
    AvatarEditorTab.Bot -> R.string.avatar_tab_bot
}

/** The shapes, colours and Reset of the Avatar card, as the rows of a [DuaProfileCard]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.DuaShapeColorControls(
    silhouette: AgentSilhouette,
    swatch: AgentSwatch,
    onSilhouetteChange: (AgentSilhouette) -> Unit,
    onSwatchChange: (AgentSwatch) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val swatchColor = swatch.color(palette)
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        maxItemsInEachRow = ProfileShapeColumns,
    ) {
        AgentSilhouette.entries.forEach { s ->
            ProfileShapeCell(
                silhouette = s,
                fill = swatchColor,
                selected = s == silhouette,
                onClick = { onSilhouetteChange(s) },
            )
        }
    }
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        AgentSwatch.entries.filter { it != AgentSwatch.Ink }.forEach { entry ->
            AgentSwatchDot(
                swatch = entry,
                color = entry.color(palette),
                selected = entry == swatch,
                onClick = { onSwatchChange(entry) },
            )
        }
    }
    DuaDivider()
    TextButton(
        onClick = {
            onSilhouetteChange(AgentSilhouette.DEFAULT)
            onSwatchChange(AgentSwatch.DEFAULT)
        },
        modifier = Modifier.sizeIn(minHeight = MinTouchTarget),
    ) {
        Text(
            text = stringResource(R.string.avatar_reset),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** One shape in the Avatar card: drawn in the chosen colour inside a 48dp target; the selected one gets a ring. */
@Composable
private fun ProfileShapeCell(
    silhouette: AgentSilhouette,
    fill: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shapeCd = stringResource(R.string.create_agent_shape_cd, silhouette.label)
    Box(
        modifier = Modifier
            .size(MinTouchTarget)
            .clip(CircleShape)
            .then(
                if (selected) Modifier.border(
                    width = 2.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = CircleShape,
                ) else Modifier,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = shapeCd },
        contentAlignment = Alignment.Center,
    ) {
        SilhouetteAvatar(
            silhouette = silhouette,
            fill = fill,
            size = 34.dp,
            shape = RectangleShape,
            contentDescription = null,
            showEyes = true,
            animateMorph = false,
        )
    }
}

/** One colour swatch: a 36dp dot inside a 48dp touch target. */
@Composable
private fun AgentSwatchDot(
    swatch: AgentSwatch,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colorCd = stringResource(R.string.create_agent_color_cd, swatch.label)
    Box(
        modifier = Modifier
            .size(MinTouchTarget)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = colorCd },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .then(
                    if (selected) Modifier.border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                    ) else Modifier,
                )
                .padding(4.dp)
                .clip(CircleShape)
                .background(color)
                // A hairline so the Ink dot still reads on the dark canvas.
                .border(1.dp, DuaGenAITheme.colors.hairline, CircleShape),
        )
    }
}

@Preview(name = "Dua Profile — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DuaProfileLight() = DuaGenAITheme(darkTheme = false) { AvatarEditorScreen() }

@Preview(name = "Dua Profile — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DuaProfileDark() = DuaGenAITheme(darkTheme = true) { AvatarEditorScreen() }
