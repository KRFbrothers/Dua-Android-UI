package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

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
    ListLoadingState(
        contentDescription = stringResource(R.string.agents_loading_cd),
        modifier = Modifier.fillMaxWidth(),
        testTag = "agent_catalog_loading",
    )
}

@Composable
internal fun AgentCatalogErrorRow(
    message: String,
    onRetry: () -> Unit,
) {
    ListErrorState(
        message = message,
        onRetry = onRetry,
        retryContentDescription = stringResource(R.string.agents_retry_cd),
        signInContentDescription = stringResource(R.string.action_sign_in),
        modifier = Modifier.fillMaxWidth(),
        testTag = "agent_catalog_error",
        retryLabel = stringResource(R.string.agent_catalog_retry),
    )
}
