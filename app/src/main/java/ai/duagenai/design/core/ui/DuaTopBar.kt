package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import ai.duagenai.design.R
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Dua Warm top-bar pieces shared by the chat header and the Agent home bar:
 * a 44dp `surface-card` circle with a hairline (green when [filled]) inside a
 * 48dp tap target, and the name pill.
 */
@Composable
fun DuaTopBarCircle(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = if (filled) scheme.primary else palette.bgSurface,
            border = if (filled) null else BorderStroke(1.dp, palette.chromeEdge),
        ) {
            Box(contentAlignment = Alignment.Center) {
                CompositionLocalProvider(
                    LocalContentColor provides if (filled) scheme.onPrimary else scheme.onSurface,
                ) { content() }
            }
        }
    }
}

/**
 * The name pill: 44dp tall inside a 48dp tap target (tappable only when [onClick] is set).
 * [fillWidth] stretches it to its parent, for the sidebar's Search pill.
 */
@Composable
fun DuaTitlePill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    fillWidth: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = teamilyPalette()
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                } else Modifier,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            modifier = Modifier.height(44.dp).then(if (fillWidth) Modifier.fillMaxWidth() else Modifier),
            shape = CircleShape,
            color = palette.bgSurface,
            border = BorderStroke(1.dp, palette.chromeEdge),
        ) {
            Row(
                modifier = Modifier.padding(start = if (fillWidth) 16.dp else 10.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/**
 * Dua Warm sub-screen top bar (canvas `SettingsSubScreen`): a Back circle on the
 * left, the title centred, an optional [action] on the right. One bar for every
 * screen pushed from Settings, replacing the Material `TopAppBar`.
 */
@Composable
fun DuaSubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backTestTag: String? = null,
    action: (@Composable BoxScope.() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        DuaTopBarCircle(
            onClick = onBack,
            contentDescription = stringResource(R.string.back),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .then(if (backTestTag != null) Modifier.testTag(backTestTag) else Modifier),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(24.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 240.dp),
        )
        action?.invoke(this)
    }
}
