package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.demoArtifacts
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

@Preview(name = "Artifacts — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsLight() =
    DuaGenAITheme(darkTheme = false) {
        ArtifactsScreen(repository = ArtifactsRepository(seed = demoArtifacts, loadDelayMs = 0))
    }

@Preview(name = "Artifacts — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsDark() =
    DuaGenAITheme(darkTheme = true) {
        ArtifactsScreen(repository = ArtifactsRepository(seed = demoArtifacts, loadDelayMs = 0))
    }

@Preview(name = "Artifacts — empty", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsEmpty() =
    DuaGenAITheme(darkTheme = false) {
        ArtifactsScreen(repository = ArtifactsRepository(loadDelayMs = 0))
    }

@Preview(name = "Artifacts — empty dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsEmptyDark() =
    DuaGenAITheme(darkTheme = true) {
        ArtifactsScreen(repository = ArtifactsRepository(loadDelayMs = 0))
    }

@Preview(name = "Artifacts — error", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsErrorPreview() =
    DuaGenAITheme(darkTheme = false) {
        ArtifactsScreen(repository = ArtifactsRepository(failOnLoad = true, loadDelayMs = 0))
    }

@Preview(name = "Artifacts — error dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsErrorDark() =
    DuaGenAITheme(darkTheme = true) {
        ArtifactsScreen(repository = ArtifactsRepository(failOnLoad = true, loadDelayMs = 0))
    }
