package ai.duagenai.design.core.auth

import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.InMemoryChatDraftPersistence
import ai.duagenai.design.core.data.SettingsStore
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.model.ThemeMode
import ai.duagenai.design.feature.chat.ui.ChatSessions
import ai.duagenai.design.nav.LOCAL_UI_STATE_FILE
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionWiperTest {
    private lateinit var context: Context
    private lateinit var settingsStore: SettingsStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        settingsStore = SettingsStore(context)
        TokenStore.clear()
    }

    @After
    fun tearDown() =
        runBlocking {
            TokenStore.clear()
            settingsStore.clearAccountData()
            settingsStore.setThemeMode(ThemeMode.System)
            settingsStore.clearOnboardingDone()
            settingsStore.setNotification(NotificationSetting.Push, true)
            clearArtifactThumbnailCache()
        }

    @Test
    fun clearAccountDataRemovesAllAccountScopedKeysAndAvatarsWhilePreservingDeviceSettings() =
        runBlocking {
            // Device-level settings that must survive sign-out.
            settingsStore.setThemeMode(ThemeMode.Dark)
            settingsStore.setOnboardingDone()
            settingsStore.setNotification(NotificationSetting.Push, false)

            // Account-scoped profile PII, flags, and avatar file.
            settingsStore.setProfileName("User A")
            settingsStore.setProfileAbout("Private bio")
            settingsStore.setProfileUsername("usera")
            settingsStore.setProfilePhone("+15551234567")
            settingsStore.setProfileLinks("https://example.com/a")
            settingsStore.setProfileLocation("Mumbai")
            settingsStore.setProfileGender("Female")
            settingsStore.setProfileTags("android, ai")
            settingsStore.setProfileLook("Orb.Sage")
            settingsStore.setGooglePhotoUrl("https://lh3.googleusercontent.com/user-a")
            settingsStore.setReplyLanguage("Hindi")
            settingsStore.setAutoAgent(false)
            settingsStore.setAgentMuted("agent-1", true)
            settingsStore.setAgentPinned("agent-2", true)
            settingsStore.setArtifactBookmarked("art-1", true)
            settingsStore.markArtifactsSeen(listOf("art-1", "art-2"))
            settingsStore.markNotificationIdsPosted(listOf("notif-1"))

            val profileDir = File(context.filesDir, SettingsStore.PHOTO_DIR).apply { mkdirs() }
            val avatarFile = File(profileDir, "avatar_1.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            assertTrue(avatarFile.exists())

            settingsStore.clearAccountData()

            // Device-level settings are preserved.
            assertEquals(ThemeMode.Dark, settingsStore.themeMode.first())
            assertTrue(settingsStore.onboardingDone.first())
            assertEquals(false, settingsStore.notifications.first()[NotificationSetting.Push])

            // All account-scoped settings and avatar files are removed.
            assertEquals("", settingsStore.profileName.first())
            assertEquals("", settingsStore.profileAbout.first())
            assertEquals("", settingsStore.profileUsername.first())
            assertEquals("", settingsStore.profilePhone.first())
            assertEquals("", settingsStore.profileLinks.first())
            assertEquals("", settingsStore.profileLocation.first())
            assertEquals("", settingsStore.profileGender.first())
            assertEquals("", settingsStore.profileTags.first())
            assertNull(settingsStore.profilePhotoPath.first())
            assertEquals(0L, settingsStore.profilePhotoVersion.first())
            assertNull(settingsStore.profileLook.first())
            assertNull(settingsStore.googlePhotoUrl.first())
            assertNull(settingsStore.replyLanguage.first())
            assertTrue(settingsStore.autoAgent.first())
            assertTrue(settingsStore.mutedAgents.first().isEmpty())
            assertTrue(settingsStore.pinnedAgents.first().isEmpty())
            assertTrue(settingsStore.bookmarkedArtifacts.first().isEmpty())
            assertTrue(settingsStore.seenArtifacts.first().isEmpty())
            assertTrue(settingsStore.postedNotificationIds.first().isEmpty())
            assertFalse(avatarFile.exists())
            assertTrue(profileDir.listFiles().isNullOrEmpty())
        }

    @Test
    fun chatTranscriptStoreClearAllEmptiesThreadsMetadataAndDrafts() =
        runBlocking {
            val draftPersistence = InMemoryChatDraftPersistence()
            val store = ChatTranscriptStore(draftPersistence = draftPersistence)
            store.awaitDraftsLoaded()

            store.ensure("chat-1", listOf(SavedMessage(SavedMessage.USER, "Secret message", "10:00")))
            store.rememberPlanTask("chat-1", "task-1")
            store.setFailed("chat-1", true)
            store.setDraftText("chat-1", "Unsent secret draft")
            store.flushDraftPersistenceForTest()

            assertEquals(1, store.threads.value.size)
            assertEquals(listOf("task-1"), store.planTaskIds("chat-1"))
            assertTrue("chat-1" in store.failedChats.value)
            assertEquals("Unsent secret draft", store.draftFor("chat-1").text)

            store.clearAll()
            store.flushDraftPersistenceForTest()

            assertTrue(store.threads.value.isEmpty())
            assertTrue(store.planTaskIds("chat-1").isEmpty())
            assertTrue(store.failedChats.value.isEmpty())
            assertTrue(store.drafts.value.isEmpty())
            assertTrue(draftPersistence.readAll().isEmpty())
        }

    @Test
    fun clearLocalAccountDataWipesAllAccountStateAndMediaWhilePreservingDevicePrefs() =
        runBlocking {
            // Populate token.
            TokenStore.token = "secret-token-user-a"
            assertTrue(TokenStore.isSignedIn)

            // Populate device-level and account-scoped SettingsStore state.
            settingsStore.setThemeMode(ThemeMode.Light)
            settingsStore.setOnboardingDone()
            settingsStore.setProfileName("User A")
            settingsStore.setGooglePhotoUrl("https://lh3.googleusercontent.com/user-a")
            val avatarFile =
                File(File(context.filesDir, SettingsStore.PHOTO_DIR).apply { mkdirs() }, "avatar_1.jpg")
                    .apply { writeBytes(byteArrayOf(9, 8, 7)) }

            // Populate ChatTranscriptStore and ChatSessions.
            val transcriptStore = ChatTranscriptStore(draftPersistence = InMemoryChatDraftPersistence())
            transcriptStore.awaitDraftsLoaded()
            transcriptStore.ensure("dua-1", listOf(SavedMessage(SavedMessage.USER, "Hello", "10:00")))
            transcriptStore.setDraftText("dua-1", "Draft text")
            val chatSessions = ChatSessions()

            // Populate dua_local_ui_state SharedPreferences.
            val localUiPrefs = context.getSharedPreferences(LOCAL_UI_STATE_FILE, Context.MODE_PRIVATE)
            localUiPrefs.edit(commit = true) {
                putString("main_channel", "chan-user-a")
                putString("enabled_skills", "skill-a,skill-b")
                putString("unrelated_device_pref", "keep-me")
            }

            // Populate cache media: sent_photos, camera, voice_note_*.m4a, and an unrelated cache file.
            val sentPhoto =
                File(File(context.cacheDir, SENT_PHOTO_DIR).apply { mkdirs() }, "sent_1.jpg")
                    .apply { writeBytes(byteArrayOf(1)) }
            val cameraPhoto =
                File(File(context.cacheDir, CAMERA_CAPTURE_DIR).apply { mkdirs() }, "test.jpg")
                    .apply { writeBytes(byteArrayOf(2)) }
            val voiceNote =
                File(context.cacheDir, "voice_note_test.m4a")
                    .apply { writeBytes(byteArrayOf(3)) }
            val unrelatedCache =
                File(context.cacheDir, "keep_other.tmp")
                    .apply { writeBytes(byteArrayOf(4)) }

            // Populate artifact thumbnail cache.
            putArtifactThumbnailForTest(
                "artifact-key-1",
                Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap(),
            )
            assertEquals(1, artifactThumbnailCacheSizeForTest())

            // Execute wipe (and run a second time to verify idempotency).
            SessionWiper.clearLocalAccountData(
                context = context,
                settingsStore = settingsStore,
                transcriptStore = transcriptStore,
                chatSessions = chatSessions,
            )
            SessionWiper.clearLocalAccountData(
                context = context,
                settingsStore = settingsStore,
                transcriptStore = transcriptStore,
                chatSessions = chatSessions,
            )

            // Token cleared.
            assertFalse(TokenStore.isSignedIn)
            assertNull(TokenStore.token)

            // SettingsStore account fields wiped; device settings preserved.
            assertEquals("", settingsStore.profileName.first())
            assertNull(settingsStore.googlePhotoUrl.first())
            assertEquals(ThemeMode.Light, settingsStore.themeMode.first())
            assertTrue(settingsStore.onboardingDone.first())
            assertFalse(avatarFile.exists())

            // Transcripts and drafts wiped.
            assertTrue(transcriptStore.threads.value.isEmpty())
            assertTrue(transcriptStore.drafts.value.isEmpty())

            // dua_local_ui_state account keys wiped; unrelated keys preserved.
            assertFalse(localUiPrefs.contains("main_channel"))
            assertFalse(localUiPrefs.contains("enabled_skills"))
            assertEquals("keep-me", localUiPrefs.getString("unrelated_device_pref", null))

            // Cache media files wiped; unrelated cache file preserved.
            assertFalse(sentPhoto.exists())
            assertFalse(cameraPhoto.exists())
            assertFalse(voiceNote.exists())
            assertTrue(unrelatedCache.exists())
            unrelatedCache.delete()

            // Artifact thumbnail cache evicted.
            assertEquals(0, artifactThumbnailCacheSizeForTest())
        }

    @Test
    fun clearLocalAccountDataPreservesTokenWhenClearTokenIsFalseForAccountSwitch() =
        runBlocking {
            TokenStore.token = "new-user-b-token"
            settingsStore.setProfileName("User A")
            val voiceNote = File(context.cacheDir, "voice_note_switch.m4a").apply { writeBytes(byteArrayOf(5)) }

            SessionWiper.clearLocalAccountData(
                context = context,
                settingsStore = settingsStore,
                clearToken = false,
            )

            assertEquals("new-user-b-token", TokenStore.token)
            assertEquals("", settingsStore.profileName.first())
            assertFalse(voiceNote.exists())
        }

    @Test
    fun clearLocalAccountDataWithoutStoreWipesTheContainerSettingsStore() =
        runBlocking {
            // SettingsScreen's sign-out and delete-account pass no store: the wiper must
            // resolve the AppContainer one (appSettingsStore) and clear its account data.
            val owned =
                (context.applicationContext as ai.duagenai.design.DuaGenAIApplication)
                    .container.settingsStore
            owned.setProfileName("User A")
            owned.setThemeMode(ThemeMode.Dark)

            SessionWiper.clearLocalAccountData(context = context)

            assertEquals("", owned.profileName.first())
            assertEquals(ThemeMode.Dark, owned.themeMode.first())
        }
}
