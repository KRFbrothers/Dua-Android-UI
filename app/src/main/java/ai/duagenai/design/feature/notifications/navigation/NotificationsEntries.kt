package ai.duagenai.design.feature.notifications.navigation

import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.feature.notifications.ui.NotificationsInboxScreen
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the NotificationInbox entry (moved unchanged from `nav/SettingsEntries.kt`). */
internal fun EntryProviderScope<NavKey>.notificationsEntries(
    accountDataSource: RemoteAccountDataSource,
    navigator: DuaNavigator,
) {
    entry<DuaNavKey.NotificationInbox> {
        NotificationsInboxScreen(
            load = accountDataSource::fetchNotifications,
            markRead = accountDataSource::markNotificationRead,
            onBack = navigator::popBack,
        )
    }
}
