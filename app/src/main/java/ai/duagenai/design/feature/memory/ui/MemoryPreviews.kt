@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.sampleMemories
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

@Preview(name = "Memory — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryLight() =
    DuaGenAITheme(darkTheme = false) {
        MemoryScreen(repository = MemoryRepository(seed = sampleMemories, loadDelayMs = 0))
    }

@Preview(name = "Memory — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryDark() =
    DuaGenAITheme(darkTheme = true) {
        MemoryScreen(repository = MemoryRepository(seed = sampleMemories, loadDelayMs = 0))
    }

@Preview(name = "Memory — empty — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryEmpty() =
    DuaGenAITheme(darkTheme = false) {
        MemoryScreen(repository = MemoryRepository(seed = emptyList(), loadDelayMs = 0))
    }

@Preview(name = "Memory — empty — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryEmptyDark() =
    DuaGenAITheme(darkTheme = true) {
        MemoryScreen(repository = MemoryRepository(seed = emptyList(), loadDelayMs = 0))
    }

@Preview(name = "Memory — error — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryErrorPreview() =
    DuaGenAITheme(darkTheme = false) {
        MemoryScreen(repository = MemoryRepository(seed = sampleMemories, failOnLoad = true, loadDelayMs = 0))
    }

@Preview(name = "Memory — error — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryErrorDark() =
    DuaGenAITheme(darkTheme = true) {
        MemoryScreen(repository = MemoryRepository(seed = sampleMemories, failOnLoad = true, loadDelayMs = 0))
    }
