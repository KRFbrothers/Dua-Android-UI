package ai.duagenai.design.duaavatar

import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.R
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyLightPalette
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.TeamilyMotion
import ai.duagenai.design.core.designsystem.TeamilyPalette
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaBotAvatar
import ai.duagenai.design.core.ui.DuaBotLookEditor
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.data.AgentLook

/* ============================================================================
 *  Dua Profile — standalone Shape & Colour avatar picker.
 *
 *  Sole responsibility: pick or change a silhouette (15 shapes) and colour
 *  (9 swatches) with Remix / Clear controls and a morphing preview card.
 * ==========================================================================*/

/** The eye ink for the profile silhouette on a light body. */
private val AvatarInk = TeamilyLightPalette.tileInk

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

/**
 * The avatar picker: a big preview, then one card with the shapes, the
 * colours and a Reset button. Shared by the Avatar screen and Create Agent.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DuaAvatarPicker(
    silhouette: AgentSilhouette,
    swatch: AgentSwatch,
    onSilhouetteChange: (AgentSilhouette) -> Unit,
    onSwatchChange: (AgentSwatch) -> Unit,
    modifier: Modifier = Modifier,
    @StringRes previewDescriptionRes: Int = R.string.avatar_preview_cd,
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val swatchColor = swatch.color(palette)
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SilhouetteAvatar(
            silhouette = silhouette,
            fill = swatchColor,
            size = 148.dp,
            shape = RectangleShape,
            contentDescription = stringResource(previewDescriptionRes, silhouette.label, swatch.label),
            showEyes = true,
            animateMorph = true,
            modifier = Modifier.testTag("profile_avatar_preview"),
        )
        Spacer(Modifier.height(spacing.lg))
        DuaProfileCard {
            DuaShapeColorControls(
                silhouette = silhouette,
                swatch = swatch,
                onSilhouetteChange = onSilhouetteChange,
                onSwatchChange = onSwatchChange,
            )
        }
    }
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

/** A padded Stitch [DuaCard] section container. */
@Composable
fun DuaProfileCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    DuaCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            content = content,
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

/* ============================================================================
 *  Profile silhouettes
 *
 *  Fifteen rounded shapes, built once with graphics-shapes so any two can be
 *  morphed into each other. Every shape is laid out on a unit radius around
 *  (0, 0); drawing re-centres it from its bounds, so a wide pill and a round
 *  circle both sit in the middle of the avatar.
 * ==========================================================================*/

/** The saved shape and colour avatar (`Silhouette.Swatch`), or null for none. */
val LocalProfileLook = compositionLocalOf<String?> { null }

/** Stored form of a chosen avatar. */
fun profileLookKey(silhouette: AgentSilhouette, swatch: AgentSwatch): String =
    "${silhouette.name}.${swatch.name}"

/** Splits a stored avatar back into its shape and colour. */
fun parseProfileLook(look: String?): Pair<AgentSilhouette, AgentSwatch> {
    val parts = look.orEmpty().split('.')
    return AgentSilhouette.fromKey(parts.getOrNull(0)) to AgentSwatch.fromKey(parts.getOrNull(1))
}

/** The user's own avatar for [look]: the chosen shape filled with the chosen colour. */
@Composable
fun DuaProfileAvatar(
    look: String,
    size: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val (silhouette, swatch) = parseProfileLook(look)
    SilhouetteAvatar(
        silhouette = silhouette,
        fill = swatch.color(teamilyPalette()),
        size = size,
        shape = RectangleShape,
        contentDescription = contentDescription,
        showEyes = true,
        animateMorph = false,
        modifier = modifier,
    )
}

/**
 * The app's default mark: a round black dot with eyes (white in dark mode, the Dua Warm
 * action colour). Decorative unless [contentDescription] is set.
 */
@Composable
fun DuaMark(
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) = SilhouetteAvatar(
    silhouette = AgentSilhouette.Circle,
    fill = teamilyPalette().actionBlack,
    size = size,
    shape = RectangleShape,
    contentDescription = contentDescription,
    showEyes = true,
    animateMorph = false,
    modifier = modifier,
)

/** The 15 shapes the profile picker offers, in grid order. */
enum class AgentSilhouette(val label: String) {
    Circle("Circle"),
    Drop("Drop"),
    Tile("Tile"),
    Sparkle("Sparkle"),
    Cloud("Cloud"),
    Pebble("Pebble"),
    Scallop("Scallop"),
    Clover("Clover"),
    Bean("Bean"),
    Triangle("Triangle"),
    Hexagon("Hexagon"),
    Star("Star"),
    Flower("Flower"),
    Diamond("Diamond"),
    Sunburst("Sunburst");

    /** The graphics-shapes polygon. Built lazily, once per process. */
    internal val polygon: RoundedPolygon by lazy { buildSilhouette(this) }

    companion object {
        /** The default shape preselected by the profile picker. */
        val DEFAULT: AgentSilhouette = Circle

        /** Parses a stored key, falling back to [DEFAULT]. */
        fun fromKey(key: String?): AgentSilhouette =
            entries.firstOrNull { it.name == key } ?: DEFAULT
    }
}

/**
 * The profile colour swatches: the five frozen tile tokens plus the four
 * named avatar tokens. Colours are resolved from [TeamilyPalette], so no
 * screen ever holds a raw hex.
 */
enum class AgentSwatch(val label: String) {
    Mono("Mono"),
    Mint("Mint"),
    Cyan("Cyan"),
    Yellow("Yellow"),
    Violet("Violet"),
    Ink("Ink"),
    Brown("Brown"),
    Red("Red"),
    Blue("Blue"),
    Pink("Pink");

    /** This swatch's colour in [palette]. */
    fun color(palette: TeamilyPalette): Color = when (this) {
        Mono -> palette.actionBlack
        Mint -> palette.tileMint
        Cyan -> palette.tileCyan
        Yellow -> palette.tileYellow
        Violet -> palette.tileViolet
        Ink -> palette.tileInk
        Brown -> palette.tileBrown
        Red -> palette.tileRed
        Blue -> palette.tileBlue
        Pink -> palette.tilePink
    }

    companion object {
        /** The default colour preselected by the profile picker. */
        val DEFAULT: AgentSwatch = Mono

        /** Parses a stored key, falling back to [DEFAULT]. */
        fun fromKey(key: String?): AgentSwatch =
            entries.firstOrNull { it.name == key } ?: DEFAULT
    }
}

/** Vertices on a unit circle, starting at [startDeg], radius per vertex. */
private fun ring(count: Int, startDeg: Float, radius: (Int) -> Float): FloatArray {
    val out = FloatArray(count * 2)
    for (i in 0 until count) {
        val a = (startDeg + 360f * i / count) * (PI / 180.0)
        out[i * 2] = (radius(i) * cos(a)).toFloat()
        out[i * 2 + 1] = (radius(i) * sin(a)).toFloat()
    }
    return out
}

/** A regular polygon with soft corners, the first vertex at [startDeg]. */
private fun softPolygon(sides: Int, rounding: Float, startDeg: Float = -90f): RoundedPolygon =
    RoundedPolygon(
        vertices = ring(sides, startDeg) { 1f },
        rounding = CornerRounding(rounding, 0.6f),
    )

/** A star: [points] outer tips alternating with inner valleys at [inner]. */
private fun softStar(
    points: Int,
    inner: Float,
    tipRounding: Float,
    valleyRounding: Float,
    startDeg: Float = -90f,
): RoundedPolygon {
    val tip = CornerRounding(tipRounding, 0.6f)
    val valley = CornerRounding(valleyRounding, 0.6f)
    return RoundedPolygon(
        vertices = ring(points * 2, startDeg) { if (it % 2 == 0) 1f else inner },
        perVertexRounding = List(points * 2) { if (it % 2 == 0) tip else valley },
    )
}

private fun buildSilhouette(s: AgentSilhouette): RoundedPolygon = when (s) {
    AgentSilhouette.Circle -> RoundedPolygon.circle(numVertices = 8)
    AgentSilhouette.Drop -> RoundedPolygon(
        vertices = ring(3, -90f) { 1f },
        perVertexRounding = listOf(
            CornerRounding(0.2f, 0.6f),
            CornerRounding(0.85f, 0.6f),
            CornerRounding(0.85f, 0.6f),
        ),
    )
    AgentSilhouette.Tile -> softPolygon(sides = 4, rounding = 0.3f, startDeg = -35f)
    AgentSilhouette.Sparkle -> softStar(points = 4, inner = 0.5f, tipRounding = 0.25f, valleyRounding = 0.2f)
    AgentSilhouette.Cloud -> softStar(points = 3, inner = 0.68f, tipRounding = 0.6f, valleyRounding = 0.15f)
    AgentSilhouette.Pebble -> softPolygon(sides = 5, rounding = 0.5f)
    AgentSilhouette.Scallop -> softStar(points = 10, inner = 0.84f, tipRounding = 0.16f, valleyRounding = 0.06f)
    AgentSilhouette.Clover -> softStar(points = 4, inner = 0.52f, tipRounding = 0.5f, valleyRounding = 0.12f, startDeg = -45f)
    AgentSilhouette.Bean -> RoundedPolygon(
        vertices = floatArrayOf(1f, -0.7f, 1f, 0.7f, -1f, 0.7f, -1f, -0.7f),
        rounding = CornerRounding(0.65f, 0.6f),
    )
    AgentSilhouette.Triangle -> softPolygon(sides = 3, rounding = 0.3f, startDeg = 0f)
    AgentSilhouette.Hexagon -> softPolygon(sides = 6, rounding = 0.25f)
    AgentSilhouette.Star -> softStar(points = 5, inner = 0.55f, tipRounding = 0.15f, valleyRounding = 0.08f)
    AgentSilhouette.Flower -> softStar(points = 6, inner = 0.72f, tipRounding = 0.35f, valleyRounding = 0.1f)
    AgentSilhouette.Diamond -> softPolygon(sides = 4, rounding = 0.2f)
    AgentSilhouette.Sunburst -> softStar(points = 12, inner = 0.8f, tipRounding = 0.08f, valleyRounding = 0.04f)
}

/** Populates [out] with graphics-shapes cubics, scaled and offset. */
private fun List<Cubic>.writeToPath(out: Path, scale: Float, dx: Float, dy: Float): Path {
    out.rewind()
    if (isEmpty()) return out
    val first = first()
    out.moveTo(first.anchor0X * scale + dx, first.anchor0Y * scale + dy)
    for (c in this) {
        out.cubicTo(
            c.control0X * scale + dx, c.control0Y * scale + dy,
            c.control1X * scale + dx, c.control1Y * scale + dy,
            c.anchor1X * scale + dx, c.anchor1Y * scale + dy,
        )
    }
    out.close()
    return out
}

/** Blink: eyes open most of the cycle, closed for a brief beat. */
private const val BlinkCycleMs = 3600

/**
 * The profile avatar: a silhouette in [fill], optionally with blinking eyes,
 * morphing between shapes when [animateMorph] is on.
 */
@Composable
private fun SilhouetteAvatar(
    silhouette: AgentSilhouette,
    fill: Color,
    size: Dp,
    shape: Shape,
    contentDescription: String?,
    showEyes: Boolean,
    animateMorph: Boolean,
    modifier: Modifier = Modifier,
) {
    var from by remember { mutableStateOf(silhouette) }
    var to by remember { mutableStateOf(silhouette) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(silhouette, animateMorph) {
        if (silhouette == to) return@LaunchedEffect
        if (animateMorph) {
            from = to
            to = silhouette
            progress.snapTo(0f)
            progress.animateTo(
                1f,
                tween(TeamilyMotion.durationLarge, easing = TeamilyMotion.easeChange),
            )
        } else {
            from = silhouette
            to = silhouette
            progress.snapTo(1f)
        }
    }
    val drawnFrom = if (animateMorph) from else silhouette
    val drawnTo = if (animateMorph) to else silhouette
    val isStatic = drawnFrom == drawnTo
    val morph = remember(drawnFrom, drawnTo) {
        if (isStatic) null else Morph(drawnFrom.polygon, drawnTo.polygon)
    }
    val bounds = remember(drawnFrom, drawnTo, morph) {
        morph?.calculateBounds() ?: drawnTo.polygon.calculateBounds()
    }
    val cachedPath = remember { Path() }

    val color = if (animateMorph) {
        animateColorAsState(
            fill,
            tween(TeamilyMotion.durationLarge, easing = TeamilyMotion.easeChange),
            label = "agentFill",
        ).value
    } else {
        fill
    }

    val semanticsMod = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier.clearAndSetSemantics { }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .then(semanticsMod),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cubics = morph?.asCubics(progress.value) ?: drawnTo.polygon.cubics
            val w = bounds[2] - bounds[0]
            val h = bounds[3] - bounds[1]
            if (w <= 0f || h <= 0f) return@Canvas
            val box = this.size.minDimension * 0.84f
            val scale = box / maxOf(w, h)
            val dx = this.size.width / 2f - (bounds[0] + w / 2f) * scale
            val dy = this.size.height / 2f - (bounds[1] + h / 2f) * scale
            drawPath(cubics.writeToPath(cachedPath, scale, dx, dy), color = color)
        }

        if (showEyes) {
            val reduceMotion = rememberReduceMotion()
            val blink = if (!reduceMotion) {
                rememberInfiniteTransition(label = "agentBlink").animateFloat(
                    initialValue = 1f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        keyframes {
                            durationMillis = BlinkCycleMs
                            1f at BlinkCycleMs - 300
                            0.1f at BlinkCycleMs - 180
                            1f at BlinkCycleMs - 60
                        },
                    ),
                    label = "agentBlinkScale",
                ).value
            } else {
                1f
            }
            val eyeColor = if (color.luminance() > 0.45f) AvatarInk else TeamilyMarks.paper
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawEyes(eyeColor, blink)
            }
        }
    }
}

/**
 * Two capsule eyes, tilted and looking up and to the right, squashed by
 * [blink]. The pair leans 20 degrees and sits a little above and right of
 * the centre so the silhouette seems to glance away.
 */
private fun DrawScope.drawEyes(color: Color, blink: Float) {
    val d = this.size.minDimension
    val eyeW = d * 0.09f
    val eyeH = d * 0.21f * blink
    val gap = d * 0.1f
    val cx = this.size.width / 2f + d * 0.07f
    val cy = this.size.height / 2f - d * 0.07f
    val eyeSize = Size(eyeW, eyeH)
    val radius = CornerRadius(eyeW / 2f)
    rotate(degrees = -20f, pivot = Offset(cx, cy)) {
        drawRoundRect(
            color = color,
            topLeft = Offset(cx - gap - eyeW / 2f, cy - eyeH / 2f),
            size = eyeSize,
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(cx + gap - eyeW / 2f, cy - eyeH / 2f),
            size = eyeSize,
            cornerRadius = radius,
        )
    }
}

@Preview(name = "Dua Profile — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DuaProfileLight() = DuaGenAITheme(darkTheme = false) { AvatarEditorScreen() }

@Preview(name = "Dua Profile — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DuaProfileDark() = DuaGenAITheme(darkTheme = true) { AvatarEditorScreen() }

@Preview(showBackground = true)
@Composable
private fun SilhouetteAvatarPreview() = DuaGenAITheme {
    SilhouetteAvatar(
        silhouette = AgentSilhouette.DEFAULT,
        fill = AgentSwatch.DEFAULT.color(teamilyPalette()),
        size = 132.dp,
        shape = RectangleShape,
        contentDescription = stringResource(
            R.string.create_agent_preview_cd,
            AgentSilhouette.DEFAULT.label,
            AgentSwatch.DEFAULT.label,
        ),
        showEyes = true,
        animateMorph = false,
    )
}
