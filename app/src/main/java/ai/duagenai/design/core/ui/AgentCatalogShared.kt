package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.unit.dp

/** Catalog categories, in the order the chip row shows them. "all" sends no filter. */
val AGENT_CATALOG_CATEGORIES: List<String> =
    listOf(
        "all",
        "productivity",
        "engineering",
        "design",
        "content",
        "marketing",
        "sales",
        "finance",
        "research",
        "education",
        "support",
        "life",
    )

@Composable
internal fun AgentCatalogLoadingRow() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("agent_catalog_loading"),
        contentAlignment = Alignment.Center,
    ) {
        DuaLoadingIndicator(
            contentDescription = stringResource(R.string.agents_loading_cd),
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
internal fun AgentCatalogErrorRow(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("agent_catalog_error"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DuaStatusMessage(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            liveRegionMode = LiveRegionMode.Assertive,
        )
        DuaTextButton(onClick = onRetry, modifier = Modifier.heightIn(min = MinTouchTarget)) {
            Text(stringResource(R.string.agent_catalog_retry))
        }
    }
}
