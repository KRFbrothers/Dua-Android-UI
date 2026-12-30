package ai.duagenai.design.core.data

import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.ThemeMode
import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsStoreTest {
    private lateinit var context: Context

    @Before
    fun setUp() =
        runBlocking {
            context = ApplicationProvider.getApplicationContext()
            resetStore(SettingsStore(context))
        }

    @After
    fun tearDown() =
        runBlocking {
            resetStore(SettingsStore(context))
        }

    private suspend fun resetStore(store: SettingsStore) {
        store.clearAccountData()
        store.setThemeMode(ThemeMode.System)
        store.clearOnboardingDone()
        store.setNotification(NotificationSetting.Push, true)
    }

    private fun sampleBitmap(): Bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)

    @Test
    fun unrelatedPreferenceEditsDoNotTriggerProfilePhotoFileCheck() =
        runBlocking {
            val fileCheckCount = AtomicInteger(0)
            val store =
                SettingsStore(
                    context = context,
                    isPhotoFile = { path ->
                        fileCheckCount.incrementAndGet()
                        File(path).isFile
                    },
                )

            val savedPath = store.saveProfilePhoto(sampleBitmap())
            val emissions = Channel<String?>(Channel.UNLIMITED)
            val collector =
                launch {
                    store.profilePhotoPath.collect { emissions.send(it) }
                }

            try {
                assertEquals(savedPath, withTimeout(5_000) { emissions.receive() })
                val checksAfterInitial = fileCheckCount.get()
                assertEquals(1, checksAfterInitial)

                store.setThemeMode(ThemeMode.Dark)
                store.setProfileName("Dua User")
                store.setProfileAbout("Testing unrelated writes")
                store.setNotification(NotificationSetting.Push, false)
                store.setAgentMuted("agent-1", true)
                store.setAgentPinned("agent-2", true)
                store.setArtifactBookmarked("artifact-1", true)
                store.markArtifactsSeen(listOf("artifact-1"))
                store.markNotificationIdsPosted(listOf("notif-1"))
                store.setAutoAgent(false)

                // Confirm the final unrelated write has propagated through DataStore.
                assertFalse(store.autoAgent.first())

                assertEquals(checksAfterInitial, fileCheckCount.get())
                assertTrue(emissions.tryReceive().isFailure)
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun profilePhotoFileCheckRunsOnIoDispatcher() =
        runBlocking {
            val ioThreadName = "settings-store-test-io"
            val collectorThreadName = Thread.currentThread().name
            val executor =
                Executors.newSingleThreadExecutor { runnable ->
                    Thread(runnable, ioThreadName)
                }
            val ioDispatcher = executor.asCoroutineDispatcher()
            val recordedThreads = CopyOnWriteArrayList<String>()

            try {
                val store =
                    SettingsStore(
                        context = context,
                        ioDispatcher = ioDispatcher,
                        isPhotoFile = { path ->
                            recordedThreads.add(Thread.currentThread().name)
                            File(path).isFile
                        },
                    )

                val savedPath = store.saveProfilePhoto(sampleBitmap())
                val emittedPath = withTimeout(5_000) { store.profilePhotoPath.first() }

                assertEquals(savedPath, emittedPath)
                assertTrue("Expected at least one file check", recordedThreads.isNotEmpty())
                assertTrue(
                    "Expected all file checks on $ioThreadName, got $recordedThreads",
                    recordedThreads.all { it.startsWith(ioThreadName) },
                )
                assertFalse(
                    "Expected zero file checks on collector thread $collectorThreadName, got $recordedThreads",
                    recordedThreads.any { it.startsWith(collectorThreadName) },
                )
            } finally {
                ioDispatcher.close()
                executor.shutdownNow()
            }
        }

    @Test
    fun saveReplaceClearAndSetProfileLookEmitExpectedPaths() =
        runBlocking {
            val store = SettingsStore(context)
            val emissions = Channel<String?>(Channel.UNLIMITED)
            val collector =
                launch {
                    store.profilePhotoPath.collect { emissions.send(it) }
                }

            try {
                assertNull(withTimeout(5_000) { emissions.receive() })

                val firstPath = store.saveProfilePhoto(sampleBitmap())
                assertEquals(firstPath, withTimeout(5_000) { emissions.receive() })

                val secondPath = store.saveProfilePhoto(sampleBitmap())
                assertNotEquals(firstPath, secondPath)
                assertEquals(secondPath, withTimeout(5_000) { emissions.receive() })
                assertFalse(File(firstPath).exists())

                store.clearProfilePhoto()
                assertNull(withTimeout(5_000) { emissions.receive() })
                assertFalse(File(secondPath).exists())

                val thirdPath = store.saveProfilePhoto(sampleBitmap())
                assertEquals(thirdPath, withTimeout(5_000) { emissions.receive() })

                store.setProfileLook("Orb.Sage")
                assertNull(withTimeout(5_000) { emissions.receive() })
                assertFalse(File(thirdPath).exists())
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun missingPhotoFileEmitsNullAndDeduplicatesConsecutiveNulls() =
        runBlocking {
            val fileExists = AtomicBoolean(false)
            val checkedPaths = Channel<String>(Channel.UNLIMITED)
            val store =
                SettingsStore(
                    context = context,
                    isPhotoFile = { path ->
                        checkedPaths.trySend(path)
                        fileExists.get() && File(path).isFile
                    },
                )

            val emissions = Channel<String?>(Channel.UNLIMITED)
            val collector =
                launch {
                    store.profilePhotoPath.collect { emissions.send(it) }
                }

            try {
                // Initial null emission should not touch disk.
                assertNull(withTimeout(5_000) { emissions.receive() })
                assertTrue(checkedPaths.tryReceive().isFailure)

                // Two consecutive missing-file paths should be checked, but must not re-emit null.
                val missingPath1 = store.saveProfilePhoto(sampleBitmap())
                assertEquals(missingPath1, withTimeout(5_000) { checkedPaths.receive() })

                val missingPath2 = store.saveProfilePhoto(sampleBitmap())
                assertEquals(missingPath2, withTimeout(5_000) { checkedPaths.receive() })

                // Once a valid file is saved, it is the very next emission after the initial null.
                fileExists.set(true)
                val validPath = store.saveProfilePhoto(sampleBitmap())
                assertEquals(validPath, withTimeout(5_000) { checkedPaths.receive() })
                assertEquals(validPath, withTimeout(5_000) { emissions.receive() })
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun readingModeDefaultsToBalancedAndSurvivesARestart() =
        runBlocking {
            val store = SettingsStore(context)
            assertEquals(ReadingMode.Balanced, store.readingMode.first())

            store.setReadingMode(ReadingMode.Calm)
            assertEquals(ReadingMode.Calm, store.readingMode.first())

            // A new store on the same device reads the saved choice back.
            assertEquals(ReadingMode.Calm, SettingsStore(context).readingMode.first())

            store.setReadingMode(ReadingMode.Compact)
            assertEquals(ReadingMode.Compact, SettingsStore(context).readingMode.first())

            store.setReadingMode(ReadingMode.Balanced)
            assertEquals(ReadingMode.Balanced, store.readingMode.first())
        }

    @Test
    fun unknownStoredReadingModeFallsBackToBalanced() {
        assertEquals(ReadingMode.Balanced, ReadingMode.fromStored(null))
        assertEquals(ReadingMode.Balanced, ReadingMode.fromStored("Huge"))
        assertEquals(ReadingMode.Calm, ReadingMode.fromStored("Calm"))
    }

    @Test
    fun duplexBetaEnabledDefaultsToFalseAndResetsOnClearAccountData() =
        runBlocking {
            val store = SettingsStore(context)
            assertFalse(store.duplexBetaEnabled.first())

            store.setDuplexBetaEnabled(true)
            assertTrue(store.duplexBetaEnabled.first())
            assertTrue(SettingsStore(context).duplexBetaEnabled.first())

            store.clearAccountData()
            assertFalse(store.duplexBetaEnabled.first())
        }
}
