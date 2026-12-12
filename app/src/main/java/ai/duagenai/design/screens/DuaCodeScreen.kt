package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIconButton
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** One demo row on the Code screen. Titles live in `strings.xml`. */
data class DuaCodeSession(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val metaRes: Int,
)

/** The three sessions on the canvas Code screen. They are demo copy, not a real session list. */
val DuaCodeDemoSessions = listOf(
    DuaCodeSession("login", R.string.code_session_login_title, R.string.code_session_login_meta),
    DuaCodeSession("dark", R.string.code_session_dark_title, R.string.code_session_dark_meta),
    DuaCodeSession("tasks", R.string.code_session_tasks_title, R.string.code_session_tasks_meta),
)

/**
 * Canvas Code screen: Back and the title on the base layer, then a rounded sheet with
 * Recent sessions, a primary New session button, and the demo notice.
 * Stateless: the caller supplies the rows and what a tap does.
 */
@Composable
fun DuaCodeScreen(
    onBack: () -> Unit,
    onSession: (DuaCodeSession) -> Unit,
    onNewSession: () -> Unit,
    modifier: Modifier = Modifier,
    sessions: List<DuaCodeSession> = DuaCodeDemoSessions,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(palette.bgLayerBase)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                DuaIconButton(
                    onClick = onBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = scheme.onSurface)
                }
                Text(
                    stringResource(R.string.drawer_dest_code),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onBackground,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(palette.bgCanvas, TeamilyShapes.sheetTop)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = spacing.lg, vertical = spacing.s12)
                        .testTag("code_list"),
                    verticalArrangement = Arrangement.spacedBy(spacing.s12),
                ) {
                    Text(
                        stringResource(R.string.code_recent),
                        style = DuaGenAITextStyles.eyebrow,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )
                    DuaCard(Modifier.fillMaxWidth()) {
                        Column {
                            sessions.forEachIndexed { index, session ->
                                if (index > 0) DuaDivider()
                                CodeSessionRow(session, onClick = { onSession(session) })
                            }
                        }
                    }
                    DuaButton(
                        onClick = onNewSession,
                        modifier = Modifier.fillMaxWidth().testTag("code_new_session"),
                    ) {
                        Text(stringResource(R.string.code_new_session))
                    }
                    Text(
                        stringResource(R.string.code_demo_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(spacing.lg))
    }
}

@Composable
private fun CodeSessionRow(session: DuaCodeSession, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val spacing = LocalDuaGenAISpacing.current
    Row(
        Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = spacing.lg, vertical = spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(session.titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(session.metaRes),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
        )
    }
}

/**
 * Demo only. The canvas says what Code can do is not recorded, so a row and New session
 * show that notice instead of starting a session.
 */
@Composable
fun DuaCodeRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notice = stringResource(R.string.code_demo_notice)
    val showNotice: () -> Unit = {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(notice)
        }
    }
    DuaCodeScreen(
        onBack = onBack,
        onSession = { showNotice() },
        onNewSession = showNotice,
        modifier = modifier,
        snackbar = snackbar,
    )
}

@Preview(showBackground = true)
@Composable
private fun DuaCodeScreenPreview() {
    DuaGenAITheme(darkTheme = false) {
        DuaCodeScreen(onBack = {}, onSession = {}, onNewSession = {})
    }
}
