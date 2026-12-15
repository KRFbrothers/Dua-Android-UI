package ai.duagenai.design.core.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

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
            context.getSharedPreferences(EncryptedTokenStore.PREFS_FILE_NAME, Context.MODE_PRIVATE)
                .contains(EncryptedTokenStore.KEY_AUTH_TOKEN),
        )
    }

    @Test
    fun `a fresh install with no legacy file reads nothing`() {
        assertNull(EncryptedTokenStore.readToken(context))
        assertFalse(legacy().all.isNotEmpty())
    }
}
