package ai.duagenai.design.core.notifications

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.core.auth.EncryptedTokenStore
import ai.duagenai.design.core.auth.SessionPersistence
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.data.SettingsRepository
import ai.duagenai.design.core.di.DefaultAppContainer
import ai.duagenai.design.core.model.NotificationItem
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.model.ThemeMode
import ai.duagenai.design.core.model.defaultNotificationState
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import ai.duagenai.design.nav.DuaNavKey
import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DuaNotificationManagerTest {
    @Test
    fun aScheduleResultInAChannelOpensThatChat() {
        val conversation = "11111111-2222-3333-4444-555555555555"
        val channelRun =
            NotificationItem(
                id = "n1",
                title = "Dua AI finished",
                body = "3 important mails",
                conversationId = conversation,
                agentId = "dua-ai",
            )
        assertEquals("chat:dua-$conversation", notificationNavTarget(channelRun))
        // No conversation, another agent's conversation, or a bad id: the inbox, as before.
        assertEquals(
            DuaNotificationManager.NAV_TARGET_NOTIFICATIONS,
            notificationNavTarget(channelRun.copy(conversationId = null)),
        )
        assertEquals(
            DuaNotificationManager.NAV_TARGET_NOTIFICATIONS,
            notificationNavTarget(channelRun.copy(agentId = "a1")),
        )
        assertEquals(
            DuaNotificationManager.NAV_TARGET_NOTIFICATIONS,
            notificationNavTarget(channelRun.copy(conversationId = "../x")),
        )
    }

    private lateinit var app: Application
    private lateinit var nm: NotificationManager
    private lateinit var manager: DuaNotificationManager

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        manager = DuaNotificationManager(app)
    }

    @Test
    fun ensureChannels_registersAllThreeChannelsWithExpectedImportance() {
        DuaNotificationManager.ensureChannels(app)

        val replies = nm.getNotificationChannel(DuaNotificationManager.CHANNEL_CHAT_REPLIES)
        val live = nm.getNotificationChannel(DuaNotificationManager.CHANNEL_AGENT_LIVE)
        val general = nm.getNotificationChannel(DuaNotificationManager.CHANNEL_GENERAL)

        assertNotNull(replies)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, replies!!.importance)
        assertNotNull(live)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, live!!.importance)
        assertNotNull(general)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, general!!.importance)
    }

    @Test
    fun deniedPermission_suppressesNotificationsSafely() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val replyPosted =
            manager.postChatReply(
                notificationId = "r1",
                title = "Dua AI",
                body = "Hello",
                chatId = "dua-ai",
            )
        val livePosted =
            manager.postAgentLiveUpdate(
                runId = "run-1",
                agentName = "Dua AI",
                stageLabel = "Searching",
                progressPercent = 40,
                isComplete = false,
            )

        assertFalse(replyPosted)
        assertFalse(livePosted)
        assertEquals(0, shadowOf(nm).allNotifications.size)
    }

    @Test
    fun disabledSettings_suppressMatchingCategories() {
        val pushOff = defaultNotificationState + (NotificationSetting.Push to false)
        assertFalse(
            manager.postChatReply(
                notificationId = "r2",
                title = "Dua AI",
                body = "Blocked reply",
                notifications = pushOff,
            ),
        )
        assertFalse(
            manager.postGeneralNotification(
                notificationId = "g1",
                title = "System",
                body = "Blocked general",
                notifications = pushOff,
            ),
        )

        val taskUpdatesOff = defaultNotificationState + (NotificationSetting.TaskUpdates to false)
        assertFalse(
            manager.postAgentLiveUpdate(
                runId = "run-2",
                agentName = "Dua AI",
                stageLabel = "Step 1",
                progressPercent = 25,
                isComplete = false,
                notifications = taskUpdatesOff,
            ),
        )
        assertEquals(0, shadowOf(nm).allNotifications.size)
    }

    @Test
    fun mutedAgent_suppressesReplyAndLiveUpdateForMutedAgentOnly() {
        val muted = setOf("agent-muted")

        assertFalse(
            manager.postChatReply(
                notificationId = "r-muted",
                title = "Muted Agent",
                body = "Should not show",
                chatId = "agent-muted",
                agentId = "agent-muted",
                mutedAgentIds = muted,
            ),
        )
        assertFalse(
            manager.postAgentLiveUpdate(
                runId = "run-muted",
                agentName = "Muted Agent",
                stageLabel = "Working",
                progressPercent = 50,
                isComplete = false,
                agentId = "agent-muted",
                mutedAgentIds = muted,
            ),
        )
        assertEquals(0, shadowOf(nm).allNotifications.size)

        assertTrue(
            manager.postChatReply(
                notificationId = "r-active",
                title = "Active Agent",
                body = "Should show",
                chatId = "agent-active",
                agentId = "agent-active",
                mutedAgentIds = muted,
            ),
        )
        assertEquals(1, shadowOf(nm).allNotifications.size)
    }

    @Test
    fun liveUpdate_setsOngoingWhileActiveAndClearsWhenComplete() {
        assertTrue(
            manager.postAgentLiveUpdate(
                runId = "run-live",
                agentName = "Dua AI",
                stageLabel = "Analyzing workspace",
                progressPercent = 60,
                isComplete = false,
                chatId = "dua-ai",
            ),
        )
        val active = shadowOf(nm).allNotifications.single()
        assertTrue((active.flags and Notification.FLAG_ONGOING_EVENT) != 0)

        assertTrue(
            manager.postAgentLiveUpdate(
                runId = "run-live",
                agentName = "Dua AI",
                stageLabel = "Completed",
                progressPercent = 100,
                isComplete = true,
                chatId = "dua-ai",
            ),
        )
        val completed = shadowOf(nm).allNotifications.single()
        assertFalse((completed.flags and Notification.FLAG_ONGOING_EVENT) != 0)
    }

    @Test
    fun syncUnreadNotifications_deduplicatesByIdAndSkipsReadItems() =
        runBlocking {
            val settingsRepo = FakeNotificationSettingsRepository()
            val remoteItems =
                mutableListOf(
                    NotificationItem("n1", "Alert 1", "Body 1", status = "unread"),
                    NotificationItem("n2", "Alert 2", "Body 2", status = "read"),
                    NotificationItem("n3", "Alert 3", "Body 3", status = "unread"),
                )

            assertTrue(
                NotificationSyncWorker.syncUnreadNotifications(
                    settingsRepository = settingsRepo,
                    notificationManager = manager,
                    fetchNotifications = { remoteItems.toList() },
                ),
            )
            assertEquals(2, shadowOf(nm).allNotifications.size)
            assertEquals(setOf("n1", "n3"), settingsRepo.postedIds.value)

            // Second sync with the same list must not fire duplicates.
            assertTrue(
                NotificationSyncWorker.syncUnreadNotifications(
                    settingsRepository = settingsRepo,
                    notificationManager = manager,
                    fetchNotifications = { remoteItems.toList() },
                ),
            )
            assertEquals(2, shadowOf(nm).allNotifications.size)

            // New unread item posts once without re-posting n1/n3.
            remoteItems += NotificationItem("n4", "Alert 4", "Body 4", status = "unread")
            assertTrue(
                NotificationSyncWorker.syncUnreadNotifications(
                    settingsRepository = settingsRepo,
                    notificationManager = manager,
                    fetchNotifications = { remoteItems.toList() },
                ),
            )
            assertEquals(3, shadowOf(nm).allNotifications.size)
            assertEquals(setOf("n1", "n3", "n4"), settingsRepo.postedIds.value)
        }

    @Test
    fun deepLinkIntentParsing_mapsNotificationsAndChatTargets() {
        val notifIntent =
            DuaNotificationManager.buildDeepLinkIntent(
                app,
                DuaNotificationManager.NAV_TARGET_NOTIFICATIONS,
            )
        assertEquals(DuaNavKey.NotificationInbox, DuaNotificationManager.parseNotificationNavKey(notifIntent))

        val chatIntent =
            DuaNotificationManager.buildDeepLinkIntent(
                app,
                "chat:thread-42",
                "Design Spec",
            )
        assertEquals(
            DuaNavKey.Chat(chatId = "thread-42", title = "Design Spec"),
            DuaNotificationManager.parseNotificationNavKey(chatIntent),
        )

        val duaIntent = DuaNotificationManager.buildDeepLinkIntent(app, "chat:dua-ai")
        assertEquals(
            DuaNavKey.Chat(chatId = "dua-ai", title = DUA_AI_TITLE),
            DuaNotificationManager.parseNotificationNavKey(duaIntent),
        )

        val untitledIntent = DuaNotificationManager.buildDeepLinkIntent(app, "chat:custom-1")
        assertEquals(
            DuaNavKey.Chat(chatId = "custom-1", title = DUA_THREAD_TITLE),
            DuaNotificationManager.parseNotificationNavKey(untitledIntent),
        )

        assertNull(DuaNotificationManager.parseNotificationNavKey(null))
        assertNull(DuaNotificationManager.parseNavTarget(""))
        assertNull(DuaNotificationManager.parseNavTarget("chat:"))
        assertNull(DuaNotificationManager.parseNavTarget("unknown"))

        assertTrue(
            manager.postChatReply(
                notificationId = "r-link",
                title = "Dua AI",
                body = "Tap to open",
                chatId = "thread-99",
            ),
        )
        val posted = shadowOf(nm).allNotifications.last()
        val savedIntent = shadowOf(posted.contentIntent).savedIntent
        assertEquals(
            DuaNavKey.Chat(chatId = "thread-99", title = "Dua AI"),
            DuaNotificationManager.parseNotificationNavKey(savedIntent),
        )
    }

    @Test
    fun workerRunSync_hydratesSavedSessionBeforeQueryingServerWithoutMainActivity() =
        runBlocking {
            val duaApp = app as DuaGenAIApplication
            val previousContainer = duaApp.container
            val receivedTokens = mutableListOf<String?>()
            val notifId = "bg-hydrated-${System.nanoTime()}"
            val transport =
                HttpTransport { _, _, _, token ->
                    receivedTokens += token
                    """{"notifications":[{"id":"$notifId","title":"Background Alert",""" +
                        """"body":"Synced cold","status":"unread"}]}"""
                }
            val testContainer =
                DefaultAppContainer(
                    context = duaApp,
                    accountDataSourceOverride =
                        RemoteAccountDataSource(
                            client = JsonHttpClient(transport = transport, tokenProvider = TokenStore.provider),
                        ),
                    realtimeClientOverride = null,
                )
            val previousPersistence = SessionPersistence.swapForTests(null)

            try {
                // Simulate a cold-started WorkManager process where MainActivity never ran.
                TokenStore.resetPersistenceForTests()
                TokenStore.clear()
                EncryptedTokenStore.saveTokens(duaApp, "saved-bg-token", "saved-bg-refresh")
                assertFalse(TokenStore.isSignedIn)

                ApiConfig.overrideBaseUrl = "https://api.example"
                duaApp.container = testContainer

                val result = NotificationSyncWorker.runSync(duaApp)

                assertEquals(ListenableWorker.Result.success(), result)
                assertTrue(TokenStore.isSignedIn)
                assertEquals("saved-bg-token", TokenStore.token)
                assertEquals(listOf<String?>("saved-bg-token"), receivedTokens)
                assertEquals(1, shadowOf(nm).allNotifications.size)
            } finally {
                duaApp.container = previousContainer
                ApiConfig.overrideBaseUrl = null
                TokenStore.resetPersistenceForTests()
                TokenStore.clear()
                EncryptedTokenStore.clearToken(duaApp)
                SessionPersistence.swapForTests(previousPersistence)
            }
        }

    @Test
    fun workerRunSync_skipsServerQueryWhenNoSavedSessionExists() =
        runBlocking {
            val duaApp = app as DuaGenAIApplication
            val previousContainer = duaApp.container
            val receivedTokens = mutableListOf<String?>()
            val transport =
                HttpTransport { _, _, _, token ->
                    receivedTokens += token
                    """{"notifications":[]}"""
                }
            val testContainer =
                DefaultAppContainer(
                    context = duaApp,
                    accountDataSourceOverride =
                        RemoteAccountDataSource(
                            client = JsonHttpClient(transport = transport, tokenProvider = TokenStore.provider),
                        ),
                    realtimeClientOverride = null,
                )
            val previousPersistence = SessionPersistence.swapForTests(null)

            try {
                TokenStore.resetPersistenceForTests()
                TokenStore.clear()
                EncryptedTokenStore.clearToken(duaApp)
                ApiConfig.overrideBaseUrl = "https://api.example"
                duaApp.container = testContainer

                val result = NotificationSyncWorker.runSync(duaApp)

                assertEquals(ListenableWorker.Result.success(), result)
                assertFalse(TokenStore.isSignedIn)
                assertTrue(receivedTokens.isEmpty())
            } finally {
                duaApp.container = previousContainer
                ApiConfig.overrideBaseUrl = null
                TokenStore.resetPersistenceForTests()
                TokenStore.clear()
                EncryptedTokenStore.clearToken(duaApp)
                SessionPersistence.swapForTests(previousPersistence)
            }
        }
}

private class FakeNotificationSettingsRepository : SettingsRepository {
    override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.System)
    override val notifications: Flow<Map<NotificationSetting, Boolean>> = MutableStateFlow(defaultNotificationState)
    override val profilePhotoPath: Flow<String?> = MutableStateFlow(null)
    override val profilePhotoVersion: Flow<Long> = MutableStateFlow(0L)
    override val profileName: Flow<String> = MutableStateFlow("")
    override val profileAbout: Flow<String> = MutableStateFlow("")
    override val profileUsername: Flow<String> = MutableStateFlow("")
    override val profilePhone: Flow<String> = MutableStateFlow("")
    override val profileLinks: Flow<String> = MutableStateFlow("")
    override val mutedAgents: Flow<Set<String>> = MutableStateFlow(emptySet())
    override val pinnedAgents: Flow<Set<String>> = MutableStateFlow(emptySet())
    val postedIds = MutableStateFlow<Set<String>>(emptySet())
    override val postedNotificationIds: Flow<Set<String>> = postedIds

    override suspend fun setThemeMode(mode: ThemeMode) = Unit

    override suspend fun setNotification(
        setting: NotificationSetting,
        enabled: Boolean,
    ) = Unit

    override suspend fun setProfileName(value: String) = Unit

    override suspend fun setProfileAbout(value: String) = Unit

    override suspend fun setProfileUsername(value: String) = Unit

    override suspend fun setProfilePhone(value: String) = Unit

    override suspend fun setProfileLinks(value: String) = Unit

    override suspend fun saveProfilePhoto(bitmap: Bitmap): String = ""

    override suspend fun saveProfilePhotoFromUri(uri: Uri): String? = null

    override suspend fun clearProfilePhoto() = Unit

    override suspend fun setAgentMuted(
        agentId: String,
        on: Boolean,
    ) = Unit

    override suspend fun setAgentPinned(
        agentId: String,
        on: Boolean,
    ) = Unit

    override suspend fun forgetAgent(agentId: String) = Unit

    override suspend fun markNotificationIdsPosted(ids: Collection<String>) {
        postedIds.value = postedIds.value + ids
    }
}
