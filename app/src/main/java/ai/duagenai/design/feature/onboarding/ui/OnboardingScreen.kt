package ai.duagenai.design.feature.onboarding.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How many steps the first-run tour has. */
internal const val ONBOARDING_STEPS = 3

/**
 * the Onboarding screen: a three-step first-run tour (agents, Voice Live, Space
 * Memory). Step dots and Skip on top, one illustration card plus a title and a
 * line of copy in the middle, and Next / Get started (or Sign in + Explore first
 * when signed out) at the bottom. Skip, Explore first and Get started call
 * [onDone]; Sign in calls [onSignIn]; Back goes to the previous step.
 *
 * Shown once, by `MainActivity`, until [onDone] or [onSignIn] stores that it was seen.
 */
@Composable
fun OnboardingScreen(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    isSignedIn: Boolean = false,
    onSignIn: () -> Unit = onDone,
) {
    val spacing = LocalDuaGenAISpacing.current
    val reduceMotion = rememberReduceMotion()
    var step by rememberSaveable { mutableIntStateOf(0) }
    val last = step == ONBOARDING_STEPS - 1

    BackHandler(enabled = step > 0) { step -= 1 }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("onboarding"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxSize()
                    .padding(horizontal = spacing.lg, vertical = spacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepDots(
                    step = step,
                    reduceMotion = reduceMotion,
                    modifier = Modifier.weight(1f),
                )
                DuaTextButton(
                    onClick = onDone,
                    modifier = Modifier.minTouchTarget().testTag("onboarding_skip"),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_skip),
                        style = DuaGenAITextStyles.pillLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (
                            fadeIn(animationSpec = tween(220, delayMillis = 90)) +
                                scaleIn(initialScale = 0.92f, animationSpec = tween(220, delayMillis = 90))
                        ).togetherWith(fadeOut(animationSpec = tween(90)))
                    }
                },
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                label = "onboardingStep",
            ) { current ->
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                ) {
                    when (current) {
                        0 -> AgentsIllustration()
                        1 -> VoiceIllustration()
                        else -> MemoryIllustration()
                    }
                    StepCopy(step = current)
                }
            }

            if (last && !isSignedIn) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    DuaButton(
                        onClick = onSignIn,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .minTouchTarget()
                                .testTag("onboarding_sign_in"),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_sign_in),
                            style = DuaGenAITextStyles.pillLabel,
                        )
                        Spacer(Modifier.width(spacing.xs))
                        Icon(
                            DuaIcons.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DuaTextButton(
                        onClick = onDone,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .minTouchTarget()
                                .testTag("onboarding_explore_first"),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_explore_first),
                            style = DuaGenAITextStyles.pillLabel,
                        )
                    }
                }
            } else {
                DuaButton(
                    onClick = { if (last) onDone() else step += 1 },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .minTouchTarget()
                            .testTag("onboarding_next"),
                ) {
                    Text(
                        text = stringResource(if (last) R.string.onboarding_get_started else R.string.onboarding_next),
                        style = DuaGenAITextStyles.pillLabel,
                    )
                    Spacer(Modifier.width(spacing.xs))
                    Icon(
                        DuaIcons.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** Three dots; the current step is a 32dp primary capsule, the others 12dp. */
@Composable
private fun StepDots(
    step: Int,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = rememberReduceMotion(),
) {
    val progress = stringResource(R.string.onboarding_progress_cd, step + 1, ONBOARDING_STEPS)
    Row(
        modifier = modifier.semantics { contentDescription = progress },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(ONBOARDING_STEPS) { index ->
            val active = index == step
            val width by animateDpAsState(
                targetValue = if (active) 32.dp else 12.dp,
                animationSpec = if (reduceMotion) snap() else spring(visibilityThreshold = Dp.VisibilityThreshold),
                label = "onboardingDot",
            )
            Box(
                Modifier
                    .size(width = width, height = 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
            )
        }
    }
}

/** The centred title and one line of copy under each illustration. */
@Composable
private fun StepCopy(step: Int) {
    val (title, body) =
        when (step) {
            0 -> R.string.onboarding_agents_title to R.string.onboarding_agents_body
            1 -> R.string.onboarding_voice_title to R.string.onboarding_voice_body
            else -> R.string.onboarding_memory_title to R.string.onboarding_memory_body
        }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(title),
            style = DuaGenAITextStyles.heroHeading,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { heading() },
        )
        Text(
            text = stringResource(body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Step 1: Dua AI and the user's own agents, as two rows in one card. */
@Composable
private fun AgentsIllustration() {
    DuaCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AgentPreviewRow(
                icon = DuaIcons.Bot,
                title = stringResource(R.string.dua_ai_title),
                subtitle = stringResource(R.string.onboarding_agents_row_dua),
                container = MaterialTheme.colorScheme.primaryContainer,
                bubble = MaterialTheme.colorScheme.primary,
                bubbleInk = MaterialTheme.colorScheme.onPrimary,
                outlined = false,
            )
            AgentPreviewRow(
                icon = DuaIcons.Pencil,
                title = stringResource(R.string.onboarding_agents_row_own_title),
                subtitle = stringResource(R.string.onboarding_agents_row_own),
                container = MaterialTheme.colorScheme.surfaceVariant,
                bubble = MaterialTheme.colorScheme.secondaryContainer,
                bubbleInk = MaterialTheme.colorScheme.onSecondaryContainer,
                outlined = true,
            )
        }
    }
}

@Composable
private fun AgentPreviewRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    container: Color,
    bubble: Color,
    bubbleInk: Color,
    outlined: Boolean,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(DuagenAIShapeTokens.field)
                .background(container)
                .then(
                    if (outlined) {
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, DuagenAIShapeTokens.field)
                    } else {
                        Modifier
                    },
                ).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(44.dp)
                    .clip(DuagenAIShapeTokens.field)
                    .background(bubble),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = bubbleInk, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = DuaGenAITextStyles.cardTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = DuaGenAITextStyles.filterChip,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Step 2: the Voice Live orb with a live caption. */
@Composable
private fun VoiceIllustration() {
    DuaCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    DuaIcons.AudioLines,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(40.dp),
                )
            }
            Text(
                text = stringResource(R.string.onboarding_voice_caption_label),
                style = MaterialTheme.typography.labelMedium,
                color = teamilyPalette().accentText,
            )
            Text(
                text = stringResource(R.string.onboarding_voice_caption),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Step 3: a Space Memory card with its Synced pill. */
@Composable
private fun MemoryIllustration() {
    DuaCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.onboarding_memory_card_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.onboarding_memory_card_pill),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Text(
                text = stringResource(R.string.onboarding_memory_card_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(name = "Onboarding — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingLight() = DuaGenAITheme(darkTheme = false) { OnboardingScreen(onDone = {}) }

@Preview(name = "Onboarding — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingDark() = DuaGenAITheme(darkTheme = true) { OnboardingScreen(onDone = {}) }
