package ai.duagenai.design.feature.onboarding.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * The first-run welcome screen. Enter Workspace calls [onDone]; the secondary
 * Sign in action for signed-out users calls [onSignIn].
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
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.smd, Alignment.CenterVertically),
            ) {
                DuaWorkspaceMark()
                Spacer(Modifier.height(spacing.lg))
                Text(
                    text = stringResource(R.string.onboarding_welcome_title),
                    style = DuaGenAITextStyles.heroHeading,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.smd)
                            .semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.onboarding_welcome_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.smd),
                )
                Text(
                    text = stringResource(R.string.onboarding_welcome_resume),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.smd),
                )
            }

            DuaButton(
                onClick = onDone,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .minTouchTarget()
                        .testTag("onboarding_next"),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_enter_workspace),
                    style = DuaGenAITextStyles.pillLabel,
                )
            }
            if (!isSignedIn) {
                Spacer(Modifier.height(spacing.xs))
                DuaTextButton(
                    onClick = onSignIn,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .minTouchTarget()
                            .testTag("onboarding_sign_in"),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_sign_in),
                        style = DuaGenAITextStyles.pillLabel,
                    )
                }
            }
        }
    }
}

/** Short branded splash after the icon-only system splash, shown by MainActivity on a new launch. */
@Composable
internal fun SplashContent(modifier: Modifier = Modifier) {
    val spacing = LocalDuaGenAISpacing.current
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("splash"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.smd, Alignment.CenterVertically),
        ) {
            DuaWorkspaceMark()
            Spacer(Modifier.height(spacing.smd))
            Text(
                text = stringResource(R.string.splash_title),
                style = DuaGenAITextStyles.heroHeading,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().semantics { heading() },
            )
            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.bodyLarge,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Follows the app's own theme, which can differ from the system theme. */
@Composable
private fun DuaWorkspaceMark() {
    Image(
        painter =
            painterResource(
                if (DuaGenAITheme.isDark) {
                    R.drawable.dua_workspace_mark_dark
                } else {
                    R.drawable.dua_workspace_mark_light
                },
            ),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.width(102.dp).height(160.dp),
    )
}

@Preview(name = "Onboarding — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingLight() = DuaGenAITheme(darkTheme = false) { OnboardingScreen(onDone = {}) }

@Preview(name = "Onboarding — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingDark() = DuaGenAITheme(darkTheme = true) { OnboardingScreen(onDone = {}) }
