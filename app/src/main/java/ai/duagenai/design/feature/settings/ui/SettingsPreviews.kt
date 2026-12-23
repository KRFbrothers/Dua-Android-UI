package ai.duagenai.design.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import ai.duagenai.design.core.designsystem.DuaGenAITheme

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@Preview(name = "Settings \u2014 light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SettingsLight() = DuaGenAITheme(darkTheme = false) { SettingsScreen() }

@Preview(name = "Settings \u2014 dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SettingsDark() = DuaGenAITheme(darkTheme = true) { SettingsScreen() }

@Preview(name = "Profile — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ProfileLight() = DuaGenAITheme(darkTheme = false) { ProfileScreen() }

@Preview(name = "Profile — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ProfileDark() = DuaGenAITheme(darkTheme = true) { ProfileScreen() }

@Preview(name = "Appearance — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AppearanceLight() = DuaGenAITheme(darkTheme = false) { AppearanceScreen() }

@Preview(name = "Appearance — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AppearanceDark() = DuaGenAITheme(darkTheme = true) { AppearanceScreen() }

@Preview(name = "Notifications — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun NotificationsLight() = DuaGenAITheme(darkTheme = false) { NotificationsScreen() }

@Preview(name = "Notifications — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun NotificationsDark() = DuaGenAITheme(darkTheme = true) { NotificationsScreen() }
