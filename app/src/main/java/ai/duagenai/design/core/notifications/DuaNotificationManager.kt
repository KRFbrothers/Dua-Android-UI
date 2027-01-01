package ai.duagenai.design.core.notifications

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.model.defaultNotificationState
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.MainActivity
import ai.duagenai.design.nav.newDuaChatId
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Central Android OS notification & API 36+ Live Updates engine.
 *
 * Registers the three app channels safely on app start, enforces
 * `POST_NOTIFICATIONS`, [SettingsRepository.notifications], and
 * [SettingsRepository.mutedAgents] before posting, and attaches deep-link
 * [PendingIntent] extras handled by [MainActivity] and `DuaGenAINavHost`.
 */
class DuaNotificationManager(
    context: Context,
    private val demoDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    private val appContext: Context = context.applicationContext ?: context
    private val demoScope = CoroutineScope(SupervisorJob() + demoDispatcher)

    @Volatile
    private var cachedNotifications: Map<NotificationSetting, Boolean> = defaultNotificationState

    @Volatile
    private var cachedMutedAgents: Set<String> = emptySet()

    @Volatile
    private var demoJob: Job? = null

    fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    fun updatePreferences(
        notifications: Map<NotificationSetting, Boolean>,
        mutedAgentIds: Set<String>,
    ) {
        cachedNotifications = notifications
        cachedMutedAgents = mutedAgentIds
    }

    fun postChatReply(
        notificationId: String,
        title: String,
        body: String,
        chatId: String? = null,
        agentId: String? = null,
        notifications: Map<NotificationSetting, Boolean> = cachedNotifications,
        mutedAgentIds: Set<String> = cachedMutedAgents,
    ): Boolean {
        if (!hasNotificationPermission()) return false
        if (notifications[NotificationSetting.Push] != true) return false
        if (agentId != null && agentId in mutedAgentIds) return false

        val nm = systemNotificationManager() ?: return false
        ensureChannels(appContext)
        val navTarget = if (!chatId.isNullOrBlank()) "$NAV_TARGET_CHAT_PREFIX$chatId" else NAV_TARGET_NOTIFICATIONS
        val pendingIntent = createDeepLinkPendingIntent(navTarget, title)
        val notification =
            NotificationCompat
                .Builder(appContext, CHANNEL_CHAT_REPLIES)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setColor(brandAccentColor(appContext))
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
        nm.notify(stableIntId("reply:$notificationId"), notification)
        return true
    }

    fun postGeneralNotification(
        notificationId: String,
        title: String,
        body: String,
        navTarget: String = NAV_TARGET_NOTIFICATIONS,
        agentId: String? = null,
        isDigest: Boolean = false,
        notifications: Map<NotificationSetting, Boolean> = cachedNotifications,
        mutedAgentIds: Set<String> = cachedMutedAgents,
    ): Boolean {
        if (!hasNotificationPermission()) return false
        val setting = if (isDigest) NotificationSetting.WeeklySummary else NotificationSetting.Push
        if (notifications[setting] != true) return false
        if (agentId != null && agentId in mutedAgentIds) return false

        val nm = systemNotificationManager() ?: return false
        ensureChannels(appContext)
        val pendingIntent = createDeepLinkPendingIntent(navTarget, title)
        val notification =
            NotificationCompat
                .Builder(appContext, CHANNEL_GENERAL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setColor(brandAccentColor(appContext))
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
        nm.notify(stableIntId("general:$notificationId"), notification)
        return true
    }

    fun postAgentLiveUpdate(
        runId: String,
        agentName: String,
        stageLabel: String,
        progressPercent: Int,
        isComplete: Boolean,
        agentId: String? = null,
        chatId: String? = null,
        notifications: Map<NotificationSetting, Boolean> = cachedNotifications,
        mutedAgentIds: Set<String> = cachedMutedAgents,
    ): Boolean {
        if (!hasNotificationPermission()) return false
        if (notifications[NotificationSetting.TaskUpdates] != true) return false
        if (agentId != null && agentId in mutedAgentIds) return false

        val nm = systemNotificationManager() ?: return false
        ensureChannels(appContext)
        val clamped = progressPercent.coerceIn(0, 100)
        val navTarget = if (!chatId.isNullOrBlank()) "$NAV_TARGET_CHAT_PREFIX$chatId" else NAV_TARGET_NOTIFICATIONS
        val pendingIntent = createDeepLinkPendingIntent(navTarget, agentName)
        val notification =
            if (Build.VERSION.SDK_INT >= 36) {
                buildApi36LiveUpdateNotification(
                    agentName = agentName,
                    stageLabel = stageLabel,
                    progressPercent = clamped,
                    isComplete = isComplete,
                    pendingIntent = pendingIntent,
                )
            } else {
                NotificationCompat
                    .Builder(appContext, CHANNEL_AGENT_LIVE)
                    .setSmallIcon(R.drawable.ic_launcher_monochrome)
                    .setContentTitle(agentName)
                    .setContentText(stageLabel)
                    .setColor(brandAccentColor(appContext))
                    .setOngoing(!isComplete)
                    .setOnlyAlertOnce(!isComplete)
                    .setAutoCancel(isComplete)
                    .setContentIntent(pendingIntent)
                    .apply {
                        if (isComplete) {
                            setProgress(0, 0, false)
                        } else {
                            setProgress(100, clamped, false)
                        }
                    }.build()
            }
        nm.notify(stableIntId("live:$runId"), notification)
        return true
    }

    /**
     * Posts one sample reply notification and runs a 5-second Live Update
     * progress demo across [CHANNEL_AGENT_LIVE]. Returns true when at least
     * one notification was dispatched under current permissions & settings.
     */
    fun runTestNotificationDemo(
        notifications: Map<NotificationSetting, Boolean> = cachedNotifications,
        mutedAgentIds: Set<String> = cachedMutedAgents,
    ): Boolean {
        if (!hasNotificationPermission()) return false
        val replySent =
            postChatReply(
                notificationId = "test-reply",
                title = appContext.getString(R.string.notifications_test_reply_title),
                body = appContext.getString(R.string.notifications_test_reply_body),
                chatId = null,
                notifications = notifications,
                mutedAgentIds = mutedAgentIds,
            )
        val liveEnabled = notifications[NotificationSetting.TaskUpdates] == true
        if (!liveEnabled) return replySent

        val agentName = appContext.getString(R.string.notifications_test_live_agent)
        val stages =
            listOf(
                15 to appContext.getString(R.string.notifications_test_live_stage_1),
                45 to appContext.getString(R.string.notifications_test_live_stage_2),
                80 to appContext.getString(R.string.notifications_test_live_stage_3),
            )
        val doneStage = appContext.getString(R.string.notifications_test_live_stage_done)

        demoJob?.cancel()
        val firstPosted =
            postAgentLiveUpdate(
                runId = TEST_LIVE_RUN_ID,
                agentName = agentName,
                stageLabel = stages.first().second,
                progressPercent = stages.first().first,
                isComplete = false,
                notifications = notifications,
                mutedAgentIds = mutedAgentIds,
            )
        demoJob =
            demoScope.launch {
                delay(1650L)
                postAgentLiveUpdate(
                    runId = TEST_LIVE_RUN_ID,
                    agentName = agentName,
                    stageLabel = stages[1].second,
                    progressPercent = stages[1].first,
                    isComplete = false,
                    notifications = notifications,
                    mutedAgentIds = mutedAgentIds,
                )
                delay(1650L)
                postAgentLiveUpdate(
                    runId = TEST_LIVE_RUN_ID,
                    agentName = agentName,
                    stageLabel = stages[2].second,
                    progressPercent = stages[2].first,
                    isComplete = false,
                    notifications = notifications,
                    mutedAgentIds = mutedAgentIds,
                )
                delay(1700L)
                postAgentLiveUpdate(
                    runId = TEST_LIVE_RUN_ID,
                    agentName = agentName,
                    stageLabel = doneStage,
                    progressPercent = 100,
                    isComplete = true,
                    notifications = notifications,
                    mutedAgentIds = mutedAgentIds,
                )
            }
        return replySent || firstPosted
    }

    @RequiresApi(36)
    private fun buildApi36LiveUpdateNotification(
        agentName: String,
        stageLabel: String,
        progressPercent: Int,
        isComplete: Boolean,
        pendingIntent: PendingIntent,
    ): Notification {
        val accent = brandAccentColor(appContext)
        val style =
            Notification
                .ProgressStyle()
                .setStyledByProgress(true)
                .setProgress(progressPercent)
                .addProgressSegment(Notification.ProgressStyle.Segment(25).setColor(accent))
                .addProgressSegment(Notification.ProgressStyle.Segment(25).setColor(accent))
                .addProgressSegment(Notification.ProgressStyle.Segment(25).setColor(accent))
                .addProgressSegment(Notification.ProgressStyle.Segment(25).setColor(accent))
                .addProgressPoint(Notification.ProgressStyle.Point(25).setColor(accent))
                .addProgressPoint(Notification.ProgressStyle.Point(50).setColor(accent))
                .addProgressPoint(Notification.ProgressStyle.Point(75).setColor(accent))
                .addProgressPoint(Notification.ProgressStyle.Point(100).setColor(accent))
        val shortText =
            if (isComplete) {
                appContext.getString(R.string.notif_live_short_done)
            } else {
                "$progressPercent%"
            }
        val extras =
            Bundle().apply {
                putBoolean(NotificationCompat.EXTRA_REQUEST_PROMOTED_ONGOING, !isComplete)
            }
        return Notification
            .Builder(appContext, CHANNEL_AGENT_LIVE)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(agentName)
            .setContentText(stageLabel)
            .setShortCriticalText(shortText)
            .setColor(accent)
            .setOngoing(!isComplete)
            .setOnlyAlertOnce(!isComplete)
            .setAutoCancel(isComplete)
            .setStyle(style)
            .setContentIntent(pendingIntent)
            .addExtras(extras)
            .build()
    }

    private fun systemNotificationManager(): NotificationManager? =
        appContext.getSystemService(NotificationManager::class.java)

    private fun createDeepLinkPendingIntent(
        navTarget: String,
        title: String?,
    ): PendingIntent {
        val intent = buildDeepLinkIntent(appContext, navTarget, title)
        return PendingIntent.getActivity(
            appContext,
            stableIntId(navTarget),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_CHAT_REPLIES = "dua_chat_replies"
        const val CHANNEL_AGENT_LIVE = "dua_agent_live"
        const val CHANNEL_GENERAL = "dua_general"

        const val EXTRA_NAV_TARGET = "extra_nav_target"
        const val EXTRA_NAV_TITLE = "extra_nav_title"
        const val NAV_TARGET_NOTIFICATIONS = "notifications"
        const val NAV_TARGET_CHAT_PREFIX = "chat:"

        // The app icon's shortcuts (res/xml/shortcuts.xml).
        const val NAV_TARGET_NEW_CHAT = "new_chat"
        const val NAV_TARGET_VOICE = "voice"
        const val NAV_TARGET_TASKS = "tasks"

        private const val TEST_LIVE_RUN_ID = "test-live-demo"

        fun brandAccentColor(context: Context): Int = ContextCompat.getColor(context, R.color.dua_brand_accent)

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val replies =
                NotificationChannel(
                    CHANNEL_CHAT_REPLIES,
                    context.getString(R.string.notif_channel_replies_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = context.getString(R.string.notif_channel_replies_desc)
                    lightColor = brandAccentColor(context)
                    enableLights(true)
                }
            val live =
                NotificationChannel(
                    CHANNEL_AGENT_LIVE,
                    context.getString(R.string.notif_channel_live_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.notif_channel_live_desc)
                    setShowBadge(false)
                }
            val general =
                NotificationChannel(
                    CHANNEL_GENERAL,
                    context.getString(R.string.notif_channel_general_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.notif_channel_general_desc)
                }
            nm.createNotificationChannels(listOf(replies, live, general))
        }

        fun buildDeepLinkIntent(
            context: Context,
            navTarget: String,
            title: String? = null,
        ): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_NAV_TARGET, navTarget)
                if (!title.isNullOrBlank()) {
                    putExtra(EXTRA_NAV_TITLE, title)
                }
            }

        fun parseNotificationNavKey(intent: Intent?): DuaNavKey? =
            parseNavTarget(
                target = intent?.getStringExtra(EXTRA_NAV_TARGET),
                title = intent?.getStringExtra(EXTRA_NAV_TITLE),
            )

        fun parseNavTarget(
            target: String?,
            title: String? = null,
        ): DuaNavKey? {
            val cleaned = target?.trim().orEmpty()
            if (cleaned.isEmpty()) return null
            when (cleaned) {
                NAV_TARGET_NOTIFICATIONS -> return DuaNavKey.NotificationInbox
                NAV_TARGET_NEW_CHAT -> return DuaNavKey.Chat(chatId = newDuaChatId(), isNew = true)
                NAV_TARGET_VOICE -> return DuaNavKey.VoiceLive
                NAV_TARGET_TASKS -> return DuaNavKey.Tasks
            }
            if (cleaned.startsWith(NAV_TARGET_CHAT_PREFIX)) {
                val chatId = cleaned.removePrefix(NAV_TARGET_CHAT_PREFIX).trim()
                if (chatId.isEmpty()) return null
                val resolvedTitle =
                    title?.trim()?.takeIf { it.isNotEmpty() }
                        ?: if (isOfficialAgentId(chatId)) DUA_AI_TITLE else DUA_THREAD_TITLE
                return DuaNavKey.Chat(chatId = chatId, title = resolvedTitle)
            }
            return null
        }

        internal fun stableIntId(key: String): Int = (key.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
    }
}
