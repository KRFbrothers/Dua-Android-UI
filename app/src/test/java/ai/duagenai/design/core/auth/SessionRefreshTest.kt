package ai.duagenai.design.core.auth

import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.SessionRefresher
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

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
    private class ExpiringTransport(
        private val expired: String,
    ) : HttpTransport {
        val tokens = mutableListOf<String?>()

        override fun execute(
            method: String,
            url: String,
            body: String?,
            token: String?,
        ): String {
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
        val client =
            JsonHttpClient(
                transport = transport,
                tokenProvider = TokenStore.provider,
                sessionRefresher =
                    SessionRefresher { failed ->
                        refreshedFor += failed
                        "new"
                    },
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
        val client =
            JsonHttpClient(
                transport = transport,
                tokenProvider = TokenStore.provider,
                sessionRefresher = SessionRefresher { null },
            )

        val error =
            runCatching {
                runBlocking { client.requestOrThrow("GET", "https://api.example/api/conversations") }
            }.exceptionOrNull()

        assertTrue("expected ApiError, got $error", error is ApiError)
        assertEquals(401, (error as ApiError).status)
        assertEquals(1, transport.tokens.size)
    }

    @Test
    fun `refreshSession trades the refresh token and keeps the rotated one`() =
        runBlocking {
            TokenStore.token = "old"
            TokenStore.rememberRefreshToken("refresh-1")
            val calls = mutableListOf<Pair<String, String?>>()
            val transport =
                HttpTransport { _, url, body, _ ->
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
    fun `a request that failed with an already replaced token does not refresh again`() =
        runBlocking {
            TokenStore.token = "current"
            TokenStore.rememberRefreshToken("refresh-1")
            var calls = 0
            val transport =
                HttpTransport { _, _, _, _ ->
                    calls++
                    "{}"
                }

            assertEquals("current", TokenStore.refreshSession("stale", transport))
            assertEquals(0, calls)
        }

    @Test
    fun `a refused refresh token ends the session`() =
        runBlocking {
            TokenStore.token = "old"
            TokenStore.rememberRefreshToken("refresh-1")
            val transport =
                HttpTransport { _, _, _, _ ->
                    throw HttpStatusException(401, "{\"error\":\"Session expired. Sign in again.\"}")
                }

            assertNull(TokenStore.refreshSession("old", transport))
            assertNull(TokenStore.token)
        }

    @Test
    fun `a 403 refused refresh token ends the session`() =
        runBlocking {
            TokenStore.token = "old"
            TokenStore.rememberRefreshToken("refresh-1")
            val transport =
                HttpTransport { _, _, _, _ ->
                    throw HttpStatusException(403, "{\"error\":\"Forbidden.\"}")
                }

            assertNull(TokenStore.refreshSession("old", transport))
            assertNull(TokenStore.token)
        }

    @Test
    fun `a network IOException during refresh leaves the session intact`() =
        runBlocking {
            TokenStore.token = "old"
            TokenStore.rememberRefreshToken("refresh-1")
            val transport =
                HttpTransport { _, _, _, _ ->
                    throw IOException("offline")
                }

            assertNull(TokenStore.refreshSession("old", transport))
            assertEquals("old", TokenStore.token)
        }

    @Test
    fun `without a refresh token nothing is called`() =
        runBlocking {
            TokenStore.token = "pasted-token"
            var calls = 0
            val transport =
                HttpTransport { _, _, _, _ ->
                    calls++
                    "{}"
                }

            assertNull(TokenStore.refreshSession("pasted-token", transport))
            assertEquals("pasted-token", TokenStore.token)
            assertEquals(0, calls)
        }

    @Test
    fun `six concurrent 401 callers coalesce into one refresh and all retry with the new token`() =
        runBlocking {
            TokenStore.token = "expired"
            TokenStore.rememberRefreshToken("refresh-1")
            val refreshCalls = AtomicInteger(0)
            val refreshStarted = CountDownLatch(1)
            val allowFinish = CountDownLatch(1)
            val refreshTransport =
                HttpTransport { _, _, _, _ ->
                    refreshCalls.incrementAndGet()
                    refreshStarted.countDown()
                    allowFinish.await(5, TimeUnit.SECONDS)
                    "{\"session\":{\"accessToken\":\"fresh-token\",\"refreshToken\":\"refresh-2\"}}"
                }
            val apiTransport =
                HttpTransport { _, url, _, token ->
                    if (token == "expired") throw HttpStatusException(401, "{\"error\":\"expired\"}")
                    "{\"url\":\"$url\",\"token\":\"$token\"}"
                }
            val client =
                JsonHttpClient(
                    transport = apiTransport,
                    tokenProvider = TokenStore.provider,
                    sessionRefresher =
                        SessionRefresher { failed ->
                            TokenStore.refreshSession(failed, refreshTransport)
                        },
                )

            val executor = Executors.newFixedThreadPool(6)
            val dispatcher = executor.asCoroutineDispatcher()
            try {
                val jobs =
                    List(6) { index ->
                        async(dispatcher) {
                            client.requestOrThrow("GET", "https://api.example/api/item/$index")
                        }
                    }
                assertTrue("refresh should start", refreshStarted.await(5, TimeUnit.SECONDS))
                Thread.sleep(60)
                allowFinish.countDown()

                val results = jobs.awaitAll()
                assertEquals(1, refreshCalls.get())
                assertEquals("fresh-token", TokenStore.token)
                results.forEachIndexed { index, body ->
                    assertEquals("{\"url\":\"https://api.example/api/item/$index\",\"token\":\"fresh-token\"}", body)
                }
            } finally {
                allowFinish.countDown()
                dispatcher.close()
                executor.shutdownNow()
            }
        }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `cancelling the triggering and a waiting caller exits immediately while remaining callers still receive the refreshed token`() =
        runBlocking {
            TokenStore.token = "expired"
            TokenStore.rememberRefreshToken("refresh-1")
            val refreshCalls = AtomicInteger(0)
            val refreshStarted = CountDownLatch(1)
            val allowFinish = CountDownLatch(1)
            val refreshTransport =
                HttpTransport { _, _, _, _ ->
                    refreshCalls.incrementAndGet()
                    refreshStarted.countDown()
                    allowFinish.await(5, TimeUnit.SECONDS)
                    "{\"session\":{\"accessToken\":\"rotated-access\",\"refreshToken\":\"refresh-2\"}}"
                }

            val executor = Executors.newFixedThreadPool(4)
            val dispatcher = executor.asCoroutineDispatcher()
            try {
                val firstCaller = async(dispatcher) { TokenStore.refreshSession("expired", refreshTransport) }
                assertTrue("refresh should start", refreshStarted.await(5, TimeUnit.SECONDS))

                val waitingCancelledCaller =
                    async(dispatcher) { TokenStore.refreshSession("expired", refreshTransport) }
                val survivingCaller = async(dispatcher) { TokenStore.refreshSession("expired", refreshTransport) }
                Thread.sleep(50)

                val cancelStartNs = System.nanoTime()
                waitingCancelledCaller.cancel()
                firstCaller.cancel()
                val waitingErr = runCatching { waitingCancelledCaller.await() }.exceptionOrNull()
                val firstErr = runCatching { firstCaller.await() }.exceptionOrNull()
                val cancelElapsedMs = (System.nanoTime() - cancelStartNs) / 1_000_000.0

                assertTrue(
                    "waiting caller should throw CancellationException, got $waitingErr",
                    waitingErr is CancellationException,
                )
                assertTrue(
                    "first caller should throw CancellationException, got $firstErr",
                    firstErr is CancellationException,
                )
                assertTrue(
                    "cancellation should complete immediately, took ${cancelElapsedMs}ms",
                    cancelElapsedMs < 200.0,
                )

                allowFinish.countDown()
                assertEquals("rotated-access", survivingCaller.await())
                assertEquals("rotated-access", TokenStore.token)
                assertEquals(1, refreshCalls.get())
            } finally {
                allowFinish.countDown()
                dispatcher.close()
                executor.shutdownNow()
            }
        }

    @Test
    fun `waiting callers occupy zero blocked threads and cancel immediately during a slow refresh`() =
        runBlocking {
            TokenStore.token = "old"
            TokenStore.rememberRefreshToken("refresh-1")
            val refreshStarted = CountDownLatch(1)
            val slowDelayMs = 400L
            val refreshTransport =
                HttpTransport { _, _, _, _ ->
                    refreshStarted.countDown()
                    Thread.sleep(slowDelayMs)
                    "{\"session\":{\"accessToken\":\"new\",\"refreshToken\":\"refresh-2\"}}"
                }
            val workerThreads = CopyOnWriteArrayList<Thread>()
            val executor =
                Executors.newFixedThreadPool(6) { r ->
                    Thread(r, "refresh-bench-worker").also { workerThreads += it }
                }
            val dispatcher = executor.asCoroutineDispatcher()
            try {
                val jobs =
                    List(6) {
                        async(dispatcher) {
                            TokenStore.refreshSession("old", refreshTransport)
                        }
                    }
                assertTrue(refreshStarted.await(5, TimeUnit.SECONDS))
                Thread.sleep(80)

                val blockedCount = workerThreads.count { it.state == Thread.State.BLOCKED }
                val cancelStartNs = System.nanoTime()
                jobs[1].cancel()
                jobs[1].join()
                val cancelLatencyMs = (System.nanoTime() - cancelStartNs) / 1_000_000.0

                assertEquals("waiting callers must not block worker threads", 0, blockedCount)
                assertTrue(
                    "waiting caller cancellation should be immediate, took ${cancelLatencyMs}ms",
                    cancelLatencyMs < 100.0,
                )
                jobs.filterIndexed { i, _ -> i != 1 }.forEach {
                    assertEquals("new", it.await())
                }
            } finally {
                dispatcher.close()
                executor.shutdownNow()
            }
        }

    @Test
    fun `clearing the session during an in-flight refresh discards the stale response`() =
        runBlocking {
            TokenStore.token = "old"
            TokenStore.rememberRefreshToken("refresh-1")
            val refreshStarted = CountDownLatch(1)
            val allowFinish = CountDownLatch(1)
            val refreshTransport =
                HttpTransport { _, _, _, _ ->
                    refreshStarted.countDown()
                    allowFinish.await(5, TimeUnit.SECONDS)
                    "{\"session\":{\"accessToken\":\"stale-new\",\"refreshToken\":\"refresh-2\"}}"
                }

            val executor = Executors.newFixedThreadPool(2)
            val dispatcher = executor.asCoroutineDispatcher()
            try {
                val refreshJob =
                    async(dispatcher) {
                        TokenStore.refreshSession("old", refreshTransport)
                    }
                assertTrue("refresh should start", refreshStarted.await(5, TimeUnit.SECONDS))

                // User signs out while the refresh request is still in flight.
                TokenStore.clear()
                assertNull(TokenStore.token)

                allowFinish.countDown()
                assertNull("stale refresh must return null after sign-out", refreshJob.await())
                assertNull("stale refresh must not restore signed-out session", TokenStore.token)
            } finally {
                allowFinish.countDown()
                dispatcher.close()
                executor.shutdownNow()
            }
        }

    @Test
    fun `refreshSession keeps sessionKey identical for same-user JWT and opaque tokens`() =
        runBlocking {
            val jwt1 = fakeJwt(sub = "user-abc", jti = "1")
            val jwt2 = fakeJwt(sub = "user-abc", jti = "2")
            TokenStore.token = jwt1
            TokenStore.rememberRefreshToken("refresh-1")
            val initialKey = TokenStore.sessionKey.value
            assertEquals("sub:user-abc", initialKey)

            val transport =
                HttpTransport { _, _, _, _ ->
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

            val opaqueTransport =
                HttpTransport { _, _, _, _ ->
                    """{"session":{"accessToken":"opaque-new","refreshToken":"refresh-opaque-2"}}"""
                }
            assertEquals("opaque-new", TokenStore.refreshSession("opaque-old", opaqueTransport))
            assertEquals("opaque-new", TokenStore.session.value)
            assertEquals(opaqueKey, TokenStore.sessionKey.value)
        }

    @Test
    fun `sessionKey clears on sign-out or refused refresh and changes on account switch`() =
        runBlocking {
            val userA = fakeJwt(sub = "user-a", jti = "1")
            val userB = fakeJwt(sub = "user-b", jti = "1")

            TokenStore.token = userA
            assertEquals("sub:user-a", TokenStore.sessionKey.value)

            TokenStore.token = userB
            assertEquals("sub:user-b", TokenStore.sessionKey.value)

            TokenStore.rememberRefreshToken("refresh-b")
            val refused =
                HttpTransport { _, _, _, _ ->
                    throw HttpStatusException(401, """{"error":"expired"}""")
                }
            assertNull(TokenStore.refreshSession(userB, refused))
            assertNull(TokenStore.sessionKey.value)
            assertNull(TokenStore.token)
        }

    @Test
    fun `refused 401 refresh emits sessionExpired once`() =
        runBlocking {
            TokenStore.token = "old"
            TokenStore.rememberRefreshToken("refresh-1")
            val emissions = AtomicInteger(0)
            val collector =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    TokenStore.sessionExpired.collect { emissions.incrementAndGet() }
                }
            try {
                val transport =
                    HttpTransport { _, _, _, _ ->
                        throw HttpStatusException(401, """{"error":"Session expired"}""")
                    }
                assertNull(TokenStore.refreshSession("old", transport))
                yield()
                assertEquals(1, emissions.get())
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun `refused 403 refresh emits sessionExpired once`() =
        runBlocking {
            TokenStore.token = "old"
            TokenStore.rememberRefreshToken("refresh-1")
            val emissions = AtomicInteger(0)
            val collector =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    TokenStore.sessionExpired.collect { emissions.incrementAndGet() }
                }
            try {
                val transport =
                    HttpTransport { _, _, _, _ ->
                        throw HttpStatusException(403, """{"error":"Forbidden"}""")
                    }
                assertNull(TokenStore.refreshSession("old", transport))
                yield()
                assertEquals(1, emissions.get())
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun `IOException during refresh does not emit sessionExpired`() =
        runBlocking {
            TokenStore.token = "old"
            TokenStore.rememberRefreshToken("refresh-1")
            val emissions = AtomicInteger(0)
            val collector =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    TokenStore.sessionExpired.collect { emissions.incrementAndGet() }
                }
            try {
                val transport =
                    HttpTransport { _, _, _, _ ->
                        throw IOException("offline")
                    }
                assertNull(TokenStore.refreshSession("old", transport))
                yield()
                assertEquals(0, emissions.get())
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun `stale sessionGeneration on 401 refresh does not emit sessionExpired`() =
        runBlocking {
            TokenStore.token = "old"
            TokenStore.rememberRefreshToken("refresh-1")
            val refreshStarted = CountDownLatch(1)
            val allowFinish = CountDownLatch(1)
            val emissions = AtomicInteger(0)
            val collector =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    TokenStore.sessionExpired.collect { emissions.incrementAndGet() }
                }
            val executor = Executors.newFixedThreadPool(2)
            val dispatcher = executor.asCoroutineDispatcher()
            try {
                val transport =
                    HttpTransport { _, _, _, _ ->
                        refreshStarted.countDown()
                        allowFinish.await(5, TimeUnit.SECONDS)
                        throw HttpStatusException(401, """{"error":"expired"}""")
                    }
                val refreshJob =
                    async(dispatcher) {
                        TokenStore.refreshSession("old", transport)
                    }
                assertTrue("refresh should start", refreshStarted.await(5, TimeUnit.SECONDS))

                // Rotate session generation before the 401 completes.
                TokenStore.token = "fresh-login"
                allowFinish.countDown()

                assertNull(refreshJob.await())
                yield()
                assertEquals("fresh-login", TokenStore.token)
                assertEquals(0, emissions.get())
            } finally {
                allowFinish.countDown()
                collector.cancel()
                dispatcher.close()
                executor.shutdownNow()
            }
        }

    @Test
    fun `explicit sign-out via clear and clearEncryptedToken does not emit sessionExpired`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<android.content.Context>()
            val emissions = AtomicInteger(0)
            val collector =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    TokenStore.sessionExpired.collect { emissions.incrementAndGet() }
                }
            try {
                TokenStore.token = "active-1"
                TokenStore.clear()
                yield()
                assertEquals(0, emissions.get())

                TokenStore.saveEncryptedToken(context, "active-2")
                TokenStore.clearEncryptedToken(context)
                yield()
                assertEquals(0, emissions.get())
            } finally {
                collector.cancel()
            }
        }

    private fun fakeJwt(
        sub: String,
        jti: String,
    ): String {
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
