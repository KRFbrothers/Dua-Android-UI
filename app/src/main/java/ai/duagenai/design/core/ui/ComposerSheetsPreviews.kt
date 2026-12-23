package ai.duagenai.design.core.ui

import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import ai.duagenai.design.core.designsystem.DuaGenAITheme

@Preview(name = "QuickActionSheet - Light", showBackground = true)
@Preview(
    name = "QuickActionSheet - Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun QuickActionSheetPreview() {
    DuaGenAITheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            QuickActionSheetContent(
                onOpenSkills = {},
                onOpenMcp = {},
                onDismiss = {},
            )
        }
    }
}
