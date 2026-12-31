package ai.duagenai.design.core.auth

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * The token store after the move off security-crypto (audit M1).
 *
 * Robolectric has no working AndroidKeyStore, so these tests run the
 * plain-text fallback; what they pin is the contract around it: save / read /
 * clear, and that a token left by a pre-update build in the legacy
 * `dua_encrypted_auth_prefs` file is migrated once and the legacy file is
 * emptied, so the update signs nobody out. The encrypted path needs a real
 * device keystore and is verified there.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TokenStoreUpgradeTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun legacy() =
        context.getSharedPreferences(EncryptedTokenStore.LEGACY_PREFS_FILE_NAME, Context.MODE_PRIVATE)

    @Before
    @After
    fun clean() {
        EncryptedTokenStore.allowPlaintextFallbackOverride = null
        TokenStore.clear()
        EncryptedTokenStore.clearToken(context)
        legacy().edit().clear().commit()
    }

    @Test
    fun `save read and clear round trip`() {
        EncryptedTokenStore.saveToken(context, "  tok-123\n")
        assertEquals("tok-123", EncryptedTokenStore.readToken(context))

        EncryptedTokenStore.clearToken(context)
        assertNull(EncryptedTokenStore.readToken(context))
    }

    @Test
    fun `a blank token removes the saved one`() {
        EncryptedTokenStore.saveToken(context, "tok-123")
        EncryptedTokenStore.saveToken(context, "   ")
        assertNull(EncryptedTokenStore.readToken(context))
    }

    @Test
    fun `a token from the pre-update store is migrated once and the legacy copy removed`() {
        legacy().edit().putString(EncryptedTokenStore.KEY_AUTH_TOKEN, "old-build-token").commit()

        assertEquals("old-build-token", EncryptedTokenStore.readToken(context))
        assertTrue("legacy store must be emptied", legacy().all.isEmpty())

        // Read again: served from the new store, not the (now empty) legacy one.
        assertEquals("old-build-token", EncryptedTokenStore.readToken(context))
        assertEquals(
            "the new store holds it",
            true,
            context
                .getSharedPreferences(EncryptedTokenStore.PREFS_FILE_NAME, Context.MODE_PRIVATE)
                .contains(EncryptedTokenStore.KEY_AUTH_TOKEN),
        )
    }

    @Test
    fun `a fresh install with no legacy file reads nothing`() {
        assertNull(EncryptedTokenStore.readToken(context))
        assertFalse(legacy().all.isNotEmpty())
    }

    @Test
    fun `saveTokens commits bearer and refresh tokens in a single SharedPreferences commit`() {
        val commits = AtomicInteger(0)
        val recordingContext =
            RecordingStorageContext(
                base = context,
                noBackupDir = context.noBackupFilesDir,
                onCommit = { commits.incrementAndGet() },
            )

        EncryptedTokenStore.saveTokens(recordingContext, "access-1", "refresh-1")

        assertEquals(1, commits.get())
        assertEquals("access-1", EncryptedTokenStore.readToken(context))
        assertEquals("refresh-1", EncryptedTokenStore.readRefreshToken(context))
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `saveEncryptedToken, clearEncryptedToken, and persistTo run storage work on IO dispatcher, not caller thread`() {
        val callerThread = Thread.currentThread()
        val ioExecutor =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "token-store-test-io")
            }
        val ioDispatcher = ioExecutor.asCoroutineDispatcher()
        val ioThreads = CopyOnWriteArrayList<String>()
        val callerThreadAccesses = CopyOnWriteArrayList<String>()
        val uniqueNoBackupDir =
            File(context.noBackupFilesDir, "persist_test_${System.nanoTime()}").apply {
                mkdirs()
            }
        val persistNoBackupLatch = CountDownLatch(1)
        val persistReadLatch = CountDownLatch(1)
        val measuringPersist = AtomicBoolean(false)

        fun recordAccess(op: String) {
            val current = Thread.currentThread()
            if (current === callerThread) {
                callerThreadAccesses += op
            } else {
                ioThreads += "${current.name}:$op"
            }
        }

        val recordingContext =
            RecordingStorageContext(
                base = context,
                noBackupDir = uniqueNoBackupDir,
                onNoBackupDir = {
                    recordAccess("noBackupFilesDir")
                    persistNoBackupLatch.countDown()
                },
                onGetPrefs = { name ->
                    recordAccess("getSharedPreferences($name)")
                    if (measuringPersist.get() && name == EncryptedTokenStore.PREFS_FILE_NAME) {
                        persistReadLatch.countDown()
                    }
                },
                onCommit = { recordAccess("commit") },
            )

        val previousPersistence = SessionPersistence.swapForTests(null)
        val previousDispatcher = TokenStore.ioDispatcher
        val persistScope = CoroutineScope(SupervisorJob() + ioDispatcher)
        try {
            TokenStore.ioDispatcher = ioDispatcher
            TokenStore.rememberRefreshToken("refresh-io-1")
            // Clear prefs so we verify saveEncryptedToken itself persists both tokens.
            EncryptedTokenStore.clearToken(context)

            runBlocking {
                val saved = TokenStore.saveEncryptedToken(recordingContext, "access-io-1", ioDispatcher)
                assertEquals("access-io-1", saved)
            }
            assertEquals("access-io-1", TokenStore.token)
            assertEquals("access-io-1", EncryptedTokenStore.readToken(context))
            assertEquals("refresh-io-1", EncryptedTokenStore.readRefreshToken(context))
            assertTrue(
                "saveEncryptedToken must not touch storage on caller thread, got $callerThreadAccesses",
                callerThreadAccesses.isEmpty(),
            )
            assertTrue(
                "saveEncryptedToken must commit on IO dispatcher, got $ioThreads",
                ioThreads.any { it.startsWith("token-store-test-io") && it.endsWith(":commit") },
            )

            ioThreads.clear()
            runBlocking {
                TokenStore.clearEncryptedToken(recordingContext, ioDispatcher)
            }
            assertNull(TokenStore.token)
            assertNull(EncryptedTokenStore.readToken(context))
            assertNull(EncryptedTokenStore.readRefreshToken(context))
            assertTrue(
                "clearEncryptedToken must not touch storage on caller thread, got $callerThreadAccesses",
                callerThreadAccesses.isEmpty(),
            )
            assertTrue(
                "clearEncryptedToken must commit on IO dispatcher, got $ioThreads",
                ioThreads.any { it.startsWith("token-store-test-io") && it.endsWith(":commit") },
            )

            ioThreads.clear()
            measuringPersist.set(true)
            TokenStore.persistTo(recordingContext, persistScope)
            assertTrue(
                "persistTo must not touch noBackupFilesDir or prefs synchronously on caller thread, got $callerThreadAccesses",
                callerThreadAccesses.isEmpty(),
            )
            assertTrue(
                "persistTo should resolve noBackupFilesDir on IO dispatcher",
                persistNoBackupLatch.await(5, TimeUnit.SECONDS),
            )
            assertTrue("persistTo should read prefs on IO dispatcher", persistReadLatch.await(5, TimeUnit.SECONDS))
            assertTrue(
                "persistTo must resolve noBackupFilesDir on IO dispatcher, got $ioThreads",
                ioThreads.any { it.startsWith("token-store-test-io") && it.endsWith(":noBackupFilesDir") },
            )
            assertTrue(
                "persistTo must read prefs on IO dispatcher, got $ioThreads",
                ioThreads.any {
                    it.startsWith("token-store-test-io") &&
                        it.endsWith(":getSharedPreferences(${EncryptedTokenStore.PREFS_FILE_NAME})")
                },
            )
            assertNotEquals(callerThread.name, "token-store-test-io")
        } finally {
            persistScope.cancel()
            TokenStore.ioDispatcher = previousDispatcher
            SessionPersistence.swapForTests(previousPersistence)
            ioExecutor.shutdownNow()
            ioExecutor.awaitTermination(5, TimeUnit.SECONDS)
            uniqueNoBackupDir.deleteRecursively()
        }
    }

    @Test
    fun `real devices do not persist plaintext tokens when keystore is unavailable`() {
        EncryptedTokenStore.allowPlaintextFallbackOverride = false
        EncryptedTokenStore.saveTokens(context, "tok-secret", "ref-secret")

        val rawPrefs = context.getSharedPreferences(EncryptedTokenStore.PREFS_FILE_NAME, Context.MODE_PRIVATE)
        assertNull(rawPrefs.getString(EncryptedTokenStore.KEY_AUTH_TOKEN, null))
        assertNull(rawPrefs.getString(EncryptedTokenStore.KEY_REFRESH_TOKEN, null))
        assertNull(EncryptedTokenStore.readToken(context))
        assertNull(EncryptedTokenStore.readRefreshToken(context))
    }

    @Test
    fun `real devices drop existing plaintext tokens when reading them`() {
        val rawPrefs = context.getSharedPreferences(EncryptedTokenStore.PREFS_FILE_NAME, Context.MODE_PRIVATE)
        rawPrefs
            .edit()
            .putString(EncryptedTokenStore.KEY_AUTH_TOKEN, "old-plain-token")
            .putString(EncryptedTokenStore.KEY_REFRESH_TOKEN, "old-plain-refresh")
            .commit()
        EncryptedTokenStore.allowPlaintextFallbackOverride = false

        assertNull(EncryptedTokenStore.readToken(context))
        assertNull(EncryptedTokenStore.readRefreshToken(context))
        assertFalse(rawPrefs.contains(EncryptedTokenStore.KEY_AUTH_TOKEN))
        assertFalse(rawPrefs.contains(EncryptedTokenStore.KEY_REFRESH_TOKEN))
    }

    @Test
    fun `real devices drop plaintext DataStore tokens and keep the signed in session in memory`() {
        val dir = File(context.noBackupFilesDir, "fail_closed_${System.nanoTime()}").apply { mkdirs() }
        val ctx = RecordingStorageContext(base = context, noBackupDir = dir)
        val previous = SessionPersistence.swapForTests(null)
        try {
            val persistence = SessionPersistence.get(ctx)

            fun storedFile(): String = persistence.file.readBytes().toString(Charsets.ISO_8859_1)
            runBlocking {
                // Seed an old plain-text DataStore copy, then remove the SharedPreferences copy.
                persistence.write("old-datastore-token")
                assertTrue(storedFile().contains("old-datastore-token"))
                EncryptedTokenStore.clearToken(ctx)

                EncryptedTokenStore.allowPlaintextFallbackOverride = false
                assertNull(persistence.read())
                assertFalse(storedFile().contains("old-datastore-token"))

                persistence.write("new-token")
                persistence.syncFallbackOnly("new-token")
                assertNull(persistence.read())
                assertFalse(storedFile().contains("new-token"))

                TokenStore.rememberRefreshToken("ref-secret")
                assertEquals("tok-secret", TokenStore.saveEncryptedToken(ctx, "tok-secret"))
                assertEquals("tok-secret", TokenStore.token)
                assertEquals("tok-secret", TokenStore.provider.token())
                assertNull(EncryptedTokenStore.readToken(ctx))
                assertNull(EncryptedTokenStore.readRefreshToken(ctx))
            }
        } finally {
            SessionPersistence.swapForTests(previous)
            dir.deleteRecursively()
        }
    }

    @Test
    fun `robolectric allows the plaintext fallback by default`() {
        assertTrue(
            android.os.Build.FINGERPRINT
                .equals("robolectric", ignoreCase = true),
        )
        EncryptedTokenStore.saveTokens(context, "tok-test", "ref-test")
        assertEquals("tok-test", EncryptedTokenStore.readToken(context))
        assertEquals("ref-test", EncryptedTokenStore.readRefreshToken(context))
    }

    private class RecordingStorageContext(
        base: Context,
        private val noBackupDir: File,
        private val onNoBackupDir: () -> Unit = {},
        private val onGetPrefs: (String) -> Unit = {},
        private val onCommit: () -> Unit = {},
    ) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this

        override fun getNoBackupFilesDir(): File {
            onNoBackupDir()
            return noBackupDir
        }

        override fun getSharedPreferences(
            name: String,
            mode: Int,
        ): SharedPreferences {
            onGetPrefs(name)
            return RecordingSharedPreferences(super.getSharedPreferences(name, mode), onCommit)
        }
    }

    private class RecordingSharedPreferences(
        private val delegate: SharedPreferences,
        private val onCommit: () -> Unit,
    ) : SharedPreferences by delegate {
        override fun edit(): SharedPreferences.Editor = RecordingEditor(delegate.edit(), onCommit)
    }

    private class RecordingEditor(
        private val delegate: SharedPreferences.Editor,
        private val onCommit: () -> Unit,
    ) : SharedPreferences.Editor by delegate {
        override fun putString(
            key: String?,
            value: String?,
        ): SharedPreferences.Editor {
            delegate.putString(key, value)
            return this
        }

        override fun remove(key: String?): SharedPreferences.Editor {
            delegate.remove(key)
            return this
        }

        override fun clear(): SharedPreferences.Editor {
            delegate.clear()
            return this
        }

        override fun commit(): Boolean {
            onCommit()
            return delegate.commit()
        }
    }
}
