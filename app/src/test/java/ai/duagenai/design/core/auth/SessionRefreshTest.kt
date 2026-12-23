package ai.duagenai.design.core.auth

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.SessionRefresher
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.ApiConfig

/**
 * An expired access token is renewed instead of signing the user out.
 *
 * The backend's access token lives one hour (Supabase `jwt_expiry`). The app
 * used to keep only the access token, so every request failed with 401 an
 * hour after sign-in. Now [JsonHttpClient] asks a [SessionRefresher] once after
 * a 401 and resends, and [TokenStore.refreshSession] trades the saved refresh
 * token through `POST /api/account/refresh`.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SessionRefreshTest {

    @Before
    fun setUp() {
        ApiConfig.overrideBaseUrl = "https://api.example"
        TokenStore.clear()
    }

    @After
    fun tearDown() {
        TokenStore.clear()
        ApiConfig.overrideBaseUrl = null
    }

    /** Answers 401 to the expired token and 200 to any other. */
    private class ExpiringTransport(private val expired: String) : HttpTransport {
        val tokens = mutableListOf<String?>()
        override fun execute(method: String, url: String, body: String?, token: String?): String {
            tokens += token
            if (token == expired) throw HttpStatusException(401, "{\"error\":\"Sign in again.\"}")
            return "{\"ok\":true}"
        }
    }

    @Test
    fun `a 401 is refreshed once and the request is resent with the new token`() {
        TokenStore.token = "old"
        val transport = ExpiringTransport(expired = "old")
        val refreshedFor = mutableListOf<String?>()
        val client = JsonHttpClient(
            transport = transport,
            tokenProvider = TokenStore.provider,
            sessionRefresher = SessionRefresher { failed -> refreshedFor += failed; "new" },
        )

        val body = runBlocking { client.requestOrThrow("GET", "https://api.example/api/conversations") }

        assertEquals("{\"ok\":true}", body)
        assertEquals(listOf<String?>("old", "new"), transport.tokens)
        assertEquals(listOf<String?>("old"), refreshedFor)
    }

    @Test
    fun `without a new token the 401 is reported as before`() {
        TokenStore.token = "old"
        val transport = ExpiringTransport(expired = "old")
        val client = JsonHttpClient(
            transport = transport,
            tokenProvider = TokenStore.provider,
            sessionRefresher = SessionRefresher { null },
        )

        val error = runCatching {
            runBlocking { client.requestOrThrow("GET", "https://api.example/api/conversations") }
        }.exceptionOrNull()

        assertTrue("expected ApiError, got $error", error is ApiError)
        assertEquals(401, (error as ApiError).status)
        assertEquals(1, transport.tokens.size)
    }

    @Test
    fun `refreshSession trades the refresh token and keeps the rotated one`() {
        TokenStore.token = "old"
        TokenStore.rememberRefreshToken("refresh-1")
        val calls = mutableListOf<Pair<String, String?>>()
        val transport = HttpTransport { _, url, body, _ ->
            calls += url to body
            val sent = JSONObject(body!!).getString("refreshToken")
            val next = if (sent == "refresh-1") "refresh-2" else "refresh-3"
            "{\"session\":{\"accessToken\":\"access-for-$sent\",\"refreshToken\":\"$next\"}}"
        }

        assertEquals("access-for-refresh-1", TokenStore.refreshSession("old", transport))
        assertEquals("access-for-refresh-1", TokenStore.token)
        assertEquals("https://api.example/api/account/refresh", calls.single().first)

        // The next refresh must send the rotated token, not the first one.
        assertEquals("access-for-refresh-2", TokenStore.refreshSession("access-for-refresh-1", transport))
    }

    @Test
    fun `a request that failed with an already replaced token does not refresh again`() {
        TokenStore.token = "current"
        TokenStore.rememberRefreshToken("refresh-1")
        var calls = 0
        val transport = HttpTransport { _, _, _, _ -> calls++; "{}" }

        assertEquals("current", TokenStore.refreshSession("stale", transport))
        assertEquals(0, calls)
    }

    @Test
    fun `a refused refresh token ends the session`() {
        TokenStore.token = "old"
        TokenStore.rememberRefreshToken("refresh-1")
        val transport = HttpTransport { _, _, _, _ ->
            throw HttpStatusException(401, "{\"error\":\"Session expired. Sign in again.\"}")
        }

        assertNull(TokenStore.refreshSession("old", transport))
        assertNull(TokenStore.token)
    }

    @Test
    fun `without a refresh token nothing is called`() {
        TokenStore.token = "pasted-token"
        var calls = 0
        val transport = HttpTransport { _, _, _, _ -> calls++; "{}" }

        assertNull(TokenStore.refreshSession("pasted-token", transport))
        assertEquals("pasted-token", TokenStore.token)
        assertEquals(0, calls)
    }

    @Test
    fun `refreshSession keeps sessionKey identical for same-user JWT and opaque tokens`() {
        val jwt1 = fakeJwt(sub = "user-abc", jti = "1")
        val jwt2 = fakeJwt(sub = "user-abc", jti = "2")
        TokenStore.token = jwt1
        TokenStore.rememberRefreshToken("refresh-1")
        val initialKey = TokenStore.sessionKey.value
        assertEquals("sub:user-abc", initialKey)

        val transport = HttpTransport { _, _, _, _ ->
            """{"session":{"accessToken":"$jwt2","refreshToken":"refresh-2"}}"""
        }

        assertEquals(jwt2, TokenStore.refreshSession(jwt1, transport))
        assertEquals(jwt2, TokenStore.token)
        assertEquals(jwt2, TokenStore.session.value)
        assertEquals(initialKey, TokenStore.sessionKey.value)

        // Opaque (non-JWT) tokens also keep their sessionKey across refreshSession.
        TokenStore.clear()
        assertNull(TokenStore.sessionKey.value)
        TokenStore.token = "opaque-old"
        TokenStore.rememberRefreshToken("refresh-opaque-1")
        val opaqueKey = TokenStore.sessionKey.value
        assertTrue(opaqueKey != null && opaqueKey.startsWith("opaque:"))

        val opaqueTransport = HttpTransport { _, _, _, _ ->
            """{"session":{"accessToken":"opaque-new","refreshToken":"refresh-opaque-2"}}"""
        }
        assertEquals("opaque-new", TokenStore.refreshSession("opaque-old", opaqueTransport))
        assertEquals("opaque-new", TokenStore.session.value)
        assertEquals(opaqueKey, TokenStore.sessionKey.value)
    }

    @Test
    fun `sessionKey clears on sign-out or refused refresh and changes on account switch`() {
        val userA = fakeJwt(sub = "user-a", jti = "1")
        val userB = fakeJwt(sub = "user-b", jti = "1")

        TokenStore.token = userA
        assertEquals("sub:user-a", TokenStore.sessionKey.value)

        TokenStore.token = userB
        assertEquals("sub:user-b", TokenStore.sessionKey.value)

        TokenStore.rememberRefreshToken("refresh-b")
        val refused = HttpTransport { _, _, _, _ ->
            throw HttpStatusException(401, """{"error":"expired"}""")
        }
        assertNull(TokenStore.refreshSession(userB, refused))
        assertNull(TokenStore.sessionKey.value)
        assertNull(TokenStore.token)
    }

    private fun fakeJwt(sub: String, jti: String): String {
        val enc = { s: String ->
            android.util.Base64.encodeToString(
                s.toByteArray(Charsets.UTF_8),
                android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING,
            )
        }
        val header = enc("""{"alg":"HS256","typ":"JWT"}""")
        val payload = enc("""{"sub":"$sub","jti":"$jti"}""")
        return "$header.$payload.sig"
    }
}
