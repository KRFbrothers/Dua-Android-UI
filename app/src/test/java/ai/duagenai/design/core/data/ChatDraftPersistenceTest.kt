package ai.duagenai.design.core.data

import ai.duagenai.design.feature.chat.ui.ChatArgs
import ai.duagenai.design.feature.chat.ui.ChatRoute
import ai.duagenai.design.feature.chat.ui.ChatStrings
import ai.duagenai.design.feature.chat.ui.ChatViewModel
import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ChatDraftPersistenceTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var appContext: Context
    private val testPrefsName = "dua_chat_drafts_test"

    @Before
    fun setUp() {
        appContext = ApplicationProvider.getApplicationContext()
        appContext
            .getSharedPreferences(testPrefsName, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    private fun testStrings() =
        ChatStrings(
            timeout = "Timed out",
            emptyReply = "Empty reply",
            interrupted = "Interrupted",
            replyFailed = "Reply failed",
            defaultConversationTitle = "New chat",
        )

    private fun fakeChatDataSource(): ChatDataSource =
        object : ChatDataSource {
            override suspend fun sendMessage(
                chatId: String,
                text: String,
                skills: Set<String>,
                history: List<ai.duagenai.design.core.model.SavedMessage>,
            ): String = "ok"
        }

    @Test
    fun `persists text drafts to SharedPreferences and restores after simulated process death`() =
        runBlocking {
            val persistence = SharedPreferencesChatDraftPersistence(appContext, testPrefsName)
            val firstProcessStore =
                ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)
            firstProcessStore.setDraftText("thread-a", "Draft prompt for thread A")
            firstProcessStore.flushDraftPersistenceForTest()

            // Simulate process death by constructing a brand-new store reading the same SharedPreferences.
            val relaunchedStore =
                ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)
            relaunchedStore.awaitDraftsLoaded()

            assertEquals("Draft prompt for thread A", relaunchedStore.draftFor("thread-a").text)
            assertEquals("", relaunchedStore.draftFor("thread-b").text)
        }

    @Test
    fun `keeps drafts isolated across threads with zero cross-thread leakage`() =
        runBlocking {
            val persistence = SharedPreferencesChatDraftPersistence(appContext, testPrefsName)
            val store = ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)

            store.setDraftText("thread-a", "Prompt A")
            store.setDraftText("thread-b", "Prompt B")
            store.flushDraftPersistenceForTest()

            assertEquals("Prompt A", store.draftFor("thread-a").text)
            assertEquals("Prompt B", store.draftFor("thread-b").text)

            store.clearDraft("thread-a")
            store.flushDraftPersistenceForTest()

            assertEquals("", store.draftFor("thread-a").text)
            assertEquals("Prompt B", store.draftFor("thread-b").text)

            val restored = ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)
            restored.awaitDraftsLoaded()
            assertEquals("", restored.draftFor("thread-a").text)
            assertEquals("Prompt B", restored.draftFor("thread-b").text)
        }

    @Test
    fun `retains attachments and chips across ChatViewModel recreation without writing bytes to prefs`() =
        runBlocking {
            val persistence = SharedPreferencesChatDraftPersistence(appContext, testPrefsName)
            val store = ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)
            val photo =
                ChatFilePayload(
                    name = "photo.jpg",
                    mimeType = "image/jpeg",
                    base64 = "U0VDUkVUX0JJTkFSWV9QQVlMT0FE",
                    byteCount = 20,
                )
            val attachment =
                ChatAttachment(
                    chipLabel = "photo.jpg",
                    promptBlock = "[Attached photo: photo.jpg]",
                    file = photo,
                    previewImage = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).asImageBitmap(),
                )

            val vm1 =
                ChatViewModel(
                    args = ChatArgs(chatId = "thread-a", chatTitle = "Thread A"),
                    transcriptStore = store,
                    strings = testStrings(),
                    chatDataSource = fakeChatDataSource(),
                    ioDispatcher = Dispatchers.Unconfined,
                )
            vm1.addAttachment(attachment)
            vm1.addContextChip("Memory")
            store.setDraftText("thread-a", "Check this photo")
            store.flushDraftPersistenceForTest()

            // Verify raw binary payload is NOT persisted in SharedPreferences.
            val rawPrefs =
                appContext
                    .getSharedPreferences(testPrefsName, Context.MODE_PRIVATE)
                    .getString(SharedPreferencesChatDraftPersistence.KEY_DRAFTS_JSON, "")
                    .orEmpty()
            assertTrue(rawPrefs.contains("Check this photo"))
            assertFalse(rawPrefs.contains("U0VDUkVUX0JJTkFSWV9QQVlMT0FE"))
            assertFalse(rawPrefs.contains("photo.jpg"))

            // Recreate ChatViewModel (simulating Nav3 popBack + reopen) against the same Activity-scoped store.
            val vm2 =
                ChatViewModel(
                    args = ChatArgs(chatId = "thread-a", chatTitle = "Thread A"),
                    transcriptStore = store,
                    strings = testStrings(),
                    chatDataSource = fakeChatDataSource(),
                    ioDispatcher = Dispatchers.Unconfined,
                )
            assertEquals(listOf("photo.jpg", "Memory"), vm2.uiState.value.contextChips)
            assertEquals(attachment, store.draftFor("thread-a").pendingAttachments["photo.jpg"])
            assertEquals(mapOf("photo.jpg" to attachment.previewImage), vm2.uiState.value.attachmentThumbnails)

            // Thread B has its own empty attachment state.
            val vmB =
                ChatViewModel(
                    args = ChatArgs(chatId = "thread-b", chatTitle = "Thread B"),
                    transcriptStore = store,
                    strings = testStrings(),
                    chatDataSource = fakeChatDataSource(),
                    ioDispatcher = Dispatchers.Unconfined,
                )
            assertTrue(
                vmB.uiState.value.contextChips
                    .isEmpty(),
            )
        }

    @Test
    fun `send clears both in-memory draft cache and persisted SharedPreferences entry`() =
        runBlocking {
            val persistence = SharedPreferencesChatDraftPersistence(appContext, testPrefsName)
            val store = ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)
            val vm =
                ChatViewModel(
                    args = ChatArgs(chatId = "thread-a", chatTitle = "Thread A"),
                    transcriptStore = store,
                    strings = testStrings(),
                    chatDataSource = fakeChatDataSource(),
                    ioDispatcher = Dispatchers.Unconfined,
                )
            store.setDraftText("thread-a", "Hello world")
            store.setDraftText("thread-b", "Keep me")
            vm.addAttachment(ChatAttachment("notes.txt", "[Attached file: notes.txt]"))
            store.flushDraftPersistenceForTest()

            assertTrue(vm.send("Hello world", emptySet()))
            store.flushDraftPersistenceForTest()

            assertTrue(store.draftFor("thread-a").isEmpty)
            assertTrue(
                vm.uiState.value.contextChips
                    .isEmpty(),
            )
            assertEquals("Keep me", store.draftFor("thread-b").text)

            val restored = ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)
            restored.awaitDraftsLoaded()
            assertEquals("", restored.draftFor("thread-a").text)
            assertEquals("Keep me", restored.draftFor("thread-b").text)
        }

    @Test
    fun `clear and sign-out clearAllDrafts remove stale drafts from memory and disk`() =
        runBlocking {
            val persistence = SharedPreferencesChatDraftPersistence(appContext, testPrefsName)
            val store = ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)
            store.setDraftText("thread-a", "Draft A")
            store.setDraftText("thread-b", "Draft B")
            store.flushDraftPersistenceForTest()

            // Clearing thread A history also clears its draft.
            store.clear("thread-a")
            store.flushDraftPersistenceForTest()
            assertTrue(store.draftFor("thread-a").isEmpty)
            assertEquals("Draft B", store.draftFor("thread-b").text)

            // Signing out clears all remaining drafts in memory and SharedPreferences.
            store.clearAllDrafts()
            store.flushDraftPersistenceForTest()
            assertTrue(store.draftFor("thread-b").isEmpty)

            val restored = ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)
            restored.awaitDraftsLoaded()
            assertTrue(restored.drafts.value.isEmpty())
        }

    @Test
    fun `enforces blank trimming, 50-thread LRU cap eviction, and per-draft length cap`() =
        runBlocking {
            val persistence = SharedPreferencesChatDraftPersistence(appContext, testPrefsName)
            val store = ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)

            // Blank drafts are trimmed and not persisted.
            store.setDraftText("blank-thread", "   \n\t  ")
            assertTrue(store.draftFor("blank-thread").isEmpty)

            // Write 55 threads; oldest 5 should be evicted on persistence.
            for (i in 1..55) {
                store.setDraftText("thread-$i", "Draft $i")
            }
            // Oversized draft is capped on persistence.
            val oversized = "x".repeat(MAX_PERSISTED_DRAFT_LENGTH + 500)
            store.setDraftText("thread-55", oversized)
            store.flushDraftPersistenceForTest()

            val restored = ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)
            restored.awaitDraftsLoaded()

            assertEquals(MAX_PERSISTED_DRAFT_THREADS, restored.drafts.value.size)
            for (i in 1..5) {
                assertEquals("", restored.draftFor("thread-$i").text)
            }
            for (i in 6..54) {
                assertEquals("Draft $i", restored.draftFor("thread-$i").text)
            }
            assertEquals(MAX_PERSISTED_DRAFT_LENGTH, restored.draftFor("thread-55").text.length)
        }

    @Test
    fun `recovers cleanly to empty draft map when SharedPreferences holds corrupt or truncated JSON`() =
        runBlocking {
            val prefs = appContext.getSharedPreferences(testPrefsName, Context.MODE_PRIVATE)
            prefs
                .edit()
                .putString(
                    SharedPreferencesChatDraftPersistence.KEY_DRAFTS_JSON,
                    "{\"thread-a\":{\"text\":\"unterminated",
                ).commit()

            val persistence = SharedPreferencesChatDraftPersistence(appContext, testPrefsName)
            val store = ChatTranscriptStore(draftPersistence = persistence, ioDispatcher = Dispatchers.Unconfined)
            store.awaitDraftsLoaded()

            assertTrue(store.drafts.value.isEmpty())
            assertEquals("", store.draftFor("thread-a").text)

            // Subsequent writes still work normally after recovery.
            store.setDraftText("thread-a", "Fresh draft")
            store.flushDraftPersistenceForTest()
            assertEquals("Fresh draft", persistence.readAll()["thread-a"]?.text)
        }

    @Test
    fun `ChatRoute hydrates unsent draft when reopening a thread after navigation`() {
        val store = ChatTranscriptStore(ioDispatcher = Dispatchers.Unconfined)
        store.setDraftText("thread-a", "Unsent composer text")
        var activeChatId by mutableStateOf<String?>("thread-a")

        compose.setContent {
            val id = activeChatId
            if (id != null) {
                ChatRoute(
                    chatId = id,
                    chatTitle = "Chat $id",
                    transcriptStore = store,
                    chatDataSource = fakeChatDataSource(),
                )
            }
        }

        compose.waitForIdle()
        compose.onNodeWithText("Unsent composer text").assertIsDisplayed()

        // Simulate pressing back (disposing ChatRoute) and reopening thread-a.
        compose.runOnUiThread { activeChatId = null }
        compose.waitForIdle()
        compose.runOnUiThread { activeChatId = "thread-a" }
        compose.waitForIdle()

        compose.onNodeWithText("Unsent composer text").assertIsDisplayed()
    }
}
