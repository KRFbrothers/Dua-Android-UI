package ai.duagenai.design.core.notifications

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.data.SettingsRepository
import ai.duagenai.design.core.di.appSettingsStore
import ai.duagenai.design.core.model.NotificationItem
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.network.ApiError
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager sync that fetches unread [NotificationItem]s and posts
 * unseen items through [DuaNotificationManager], deduplicated in DataStore.
 */
class NotificationSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = runSync(applicationContext)

    companion object {
        const val WORK_NAME = "dua_notification_sync"

        internal suspend fun runSync(appContext: Context): Result {
            // Hydrate saved credentials before checking sign-in status so sync works
            // when WorkManager cold-starts the process without MainActivity.
            TokenStore.hydrateFrom(appContext)
            if (!TokenStore.isSignedIn) return Result.success()
            val container = (appContext as? DuaGenAIApplication)?.containerOrNull
            val settingsStore = container?.settingsStore ?: appContext.appSettingsStore()
            val notificationManager =
                container?.notificationManager
                    ?: DuaNotificationManager(appContext)
            val accountDataSource = container?.accountDataSource ?: RemoteAccountDataSource()

            val ok =
                syncUnreadNotifications(
                    settingsRepository = settingsStore,
                    notificationManager = notificationManager,
                    fetchNotifications = accountDataSource::fetchNotifications,
                )
            return if (ok) Result.success() else Result.retry()
        }

        fun schedule(context: Context) {
            val constraints =
                Constraints
                    .Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            val request =
                PeriodicWorkRequestBuilder<NotificationSyncWorker>(
                    15,
                    TimeUnit.MINUTES,
                ).setConstraints(constraints)
                    .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        /**
         * Fetches unread items, filters against [SettingsRepository.postedNotificationIds],
         * posts unseen notifications when permitted, and records posted IDs so
         * the same alert never fires twice.
         */
        suspend fun syncUnreadNotifications(
            settingsRepository: SettingsRepository,
            notificationManager: DuaNotificationManager,
            fetchNotifications: suspend () -> List<NotificationItem>,
        ): Boolean {
            if (!notificationManager.hasNotificationPermission()) return true
            val notifications = settingsRepository.notifications.first()
            val mutedAgents = settingsRepository.mutedAgents.first()
            notificationManager.updatePreferences(notifications, mutedAgents)

            if (notifications[NotificationSetting.Push] != true) return true

            val items =
                try {
                    fetchNotifications()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiError) {
                    return !e.retryable
                } catch (_: Exception) {
                    return false
                }

            val postedIds = settingsRepository.postedNotificationIds.first()
            val unseenUnread =
                items.filter { item ->
                    item.status.equals("unread", ignoreCase = true) && item.id !in postedIds
                }
            if (unseenUnread.isEmpty()) return true

            val newlyPosted = mutableListOf<String>()
            for (item in unseenUnread) {
                val body = item.body.ifBlank { item.title }
                val posted =
                    notificationManager.postGeneralNotification(
                        notificationId = item.id,
                        title = item.title,
                        body = body,
                        navTarget = notificationNavTarget(item),
                        notifications = notifications,
                        mutedAgentIds = mutedAgents,
                    )
                if (posted) {
                    newlyPosted += item.id
                }
            }
            if (newlyPosted.isNotEmpty()) {
                settingsRepository.markNotificationIdsPosted(newlyPosted)
            }
            return true
        }
    }
}

/**
 * Where a tap on [item] goes: a Dua AI chat (a channel or a Dua thread, `dua-<conversation id>`) when the
 * notification names one, such as a channel's schedule result, else the Notifications inbox.
 */
internal fun notificationNavTarget(item: NotificationItem): String {
    val conversation = item.conversationId
    return if (conversation != null && item.agentId == OFFICIAL_AGENT_ID && CONVERSATION_UUID.matches(conversation)) {
        DuaNotificationManager.NAV_TARGET_CHAT_PREFIX + "dua-" + conversation
    } else {
        DuaNotificationManager.NAV_TARGET_NOTIFICATIONS
    }
}

private val CONVERSATION_UUID = Regex("[0-9A-Fa-f]{8}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{12}")
