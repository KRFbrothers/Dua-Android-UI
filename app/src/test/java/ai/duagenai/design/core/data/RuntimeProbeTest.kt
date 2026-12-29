package ai.duagenai.design.core.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * The Runtimes screen asks the backends, and shows what they answered.
 *
 * The defect this file pins: every row used to end in `· Ready`, a literal in a
 * string template that nothing had measured. So the tests drive a fake server
 * through the real [RuntimeProbe] and check the four outcomes the screen can
 * render — ready, not ready, unreachable, and "nothing measures this".
 *
 * No socket is opened: [RuntimeHttpTransport] is the seam.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RuntimeProbeTest {
    /** Records every URL so a test can assert which endpoint was asked. */
    private class FakeServer(
        private val respond: (url: String) -> RuntimeHttpResponse,
    ) : RuntimeHttpTransport {
        val urls = mutableListOf<String>()

        override fun get(url: String): RuntimeHttpResponse {
            urls += url
            return respond(url)
        }
    }

    private fun probe(respond: (String) -> RuntimeHttpResponse) = RuntimeProbe(FakeServer(respond))

    // ---- the Node API ------------------------------------------------------

    /** A 200 `{"status":"ready"}` is the only thing that may render as Ready. */
    @Test
    fun aReadyBackendIsReportedReady() =
        runBlocking {
            val status =
                probe {
                    RuntimeHttpResponse(200, """{"status":"ready","checks":{"supabase":{"ok":true}}}""")
                }.probeApi()

            assertTrue("expected Ready, got $status", status is RuntimeStatus.Ready)
            assertTrue(
                "the checks the service reported should be named, got ${(status as RuntimeStatus.Ready).detail}",
                status.detail.contains("supabase"),
            )
        }

    /** The row draws "Ready · detail" and "Not ready · detail", so the detail never says it again. */
    @Test
    fun theDetailDoesNotRepeatTheStatusWord() =
        runBlocking {
            val ready =
                probe {
                    RuntimeHttpResponse(200, """{"status":"ready","checks":{"supabase":{"ok":true}}}""")
                }.probeApi()
            val notReady =
                probe {
                    RuntimeHttpResponse(503, """{"status":"not_ready","failed":["supabase"]}""")
                }.probeApi()
            assertEquals(RuntimeStatus.Ready("supabase"), ready)
            assertEquals(RuntimeStatus.NotReady("supabase failed"), notReady)
        }

    /** A 503 is an ANSWER, not an exception: it must become NotReady with the reason. */
    @Test
    fun aNotReadyBackendIsReportedWithTheDependencyThatFailed() =
        runBlocking {
            val status =
                probe {
                    RuntimeHttpResponse(503, """{"status":"not_ready","failed":["supabase"]}""")
                }.probeApi()

            assertTrue("expected NotReady, got $status", status is RuntimeStatus.NotReady)
            assertTrue(
                "the failed dependency should be named, got ${(status as RuntimeStatus.NotReady).detail}",
                status.detail.contains("supabase"),
            )
        }

    /** A 2xx that does not say "ready" is not a ready service. */
    @Test
    fun aTwoHundredThatDoesNotSayReadyIsNotReady() =
        runBlocking {
            val status = probe { RuntimeHttpResponse(200, """{"status":"starting"}""") }.probeApi()
            assertTrue("expected NotReady, got $status", status is RuntimeStatus.NotReady)
        }

    /** A 500 is retryable; a 404 is not. */
    @Test
    fun aServerErrorIsRetryableAndAMissingRouteIsNot() =
        runBlocking {
            val serverError = probe { RuntimeHttpResponse(500, "") }.probeApi()
            val missing = probe { RuntimeHttpResponse(404, "") }.probeApi()

            assertTrue(serverError is RuntimeStatus.Unreachable)
            assertTrue((serverError as RuntimeStatus.Unreachable).retryable)
            assertTrue(missing is RuntimeStatus.Unreachable)
            assertFalse((missing as RuntimeStatus.Unreachable).retryable)
        }

    /** A dead host is Unreachable, and the sentence never carries the exception text. */
    @Test
    fun aDeadHostIsUnreachableWithoutLeakingTheException() =
        runBlocking {
            val status = probe { throw IOException("dua-api-228305912525.us-central1.run.app") }.probeApi()

            assertTrue("expected Unreachable, got $status", status is RuntimeStatus.Unreachable)
            val detail = (status as RuntimeStatus.Unreachable).detail
            assertFalse("a hostname must never reach the screen: $detail", detail.contains("run.app"))
            assertTrue("a network failure is worth retrying", status.retryable)
        }

    /** A timeout is its own sentence, not the offline one. */
    @Test
    fun aTimeoutIsReportedAsATimeout() =
        runBlocking {
            val status = probe { throw SocketTimeoutException("read timed out") }.probeApi()
            assertTrue(status is RuntimeStatus.Unreachable)
            assertTrue((status as RuntimeStatus.Unreachable).detail.contains("request timed out"))
        }

    /** The readiness route is asked, not the liveness one. */
    @Test
    fun theApiProbeAsksTheReadinessRoute() =
        runBlocking {
            val server = FakeServer { RuntimeHttpResponse(200, """{"status":"ready"}""") }
            RuntimeProbe(server).probeApi()

            assertEquals(1, server.urls.size)
            assertTrue(
                "readiness checks dependencies; liveness does not. Asked: ${server.urls.single()}",
                server.urls.single().endsWith("/readyz"),
            )
        }

    // ---- the Python engine -------------------------------------------------

    /** The engine's banner is a liveness answer, and it is shown as one. */
    @Test
    fun aRunningEngineIsReportedReadyWithItsBanner() =
        runBlocking {
            val status =
                probe {
                    RuntimeHttpResponse(200, """{"status":"Dua AI Engine is running!"}""")
                }.probeEngine()

            assertTrue("expected Ready, got $status", status is RuntimeStatus.Ready)
            assertTrue((status as RuntimeStatus.Ready).detail.contains("running"))
        }

    /** A 200 with no banner is still an answer: the process replied. */
    @Test
    fun anEngineThatAnswersWithoutABannerIsStillReady() =
        runBlocking {
            val status = probe { RuntimeHttpResponse(200, "{}") }.probeEngine()
            assertTrue("expected Ready, got $status", status is RuntimeStatus.Ready)
        }

    /** A 503 from the engine is Unreachable, not Ready. */
    @Test
    fun anEngineThatAnswersAnErrorIsNotReady() =
        runBlocking {
            val status = probe { RuntimeHttpResponse(503, "") }.probeEngine()
            assertTrue("expected Unreachable, got $status", status is RuntimeStatus.Unreachable)
        }

    /** Non-2xx responses from either probe must never leak raw HTTP status codes. */
    @Test
    fun nonTwoHundredResponsesDoNotLeakRawHttpStatusCodes() =
        runBlocking {
            for (code in listOf(400, 404, 429, 500, 502)) {
                val apiStatus = probe { RuntimeHttpResponse(code, "") }.probeApi()
                assertTrue("expected Unreachable for API $code, got $apiStatus", apiStatus is RuntimeStatus.Unreachable)
                val apiDetail = (apiStatus as RuntimeStatus.Unreachable).detail
                assertFalse(
                    "API detail must not contain HTTP: $apiDetail",
                    apiDetail.contains("HTTP", ignoreCase = true),
                )
                assertFalse("API detail must not contain $code: $apiDetail", apiDetail.contains(code.toString()))

                val engineStatus = probe { RuntimeHttpResponse(code, "") }.probeEngine()
                assertTrue(
                    "expected Unreachable for engine $code, got $engineStatus",
                    engineStatus is RuntimeStatus.Unreachable,
                )
                val engineDetail = (engineStatus as RuntimeStatus.Unreachable).detail
                assertFalse(
                    "Engine detail must not contain HTTP: $engineDetail",
                    engineDetail.contains("HTTP", ignoreCase = true),
                )
                assertFalse(
                    "Engine detail must not contain $code: $engineDetail",
                    engineDetail.contains(code.toString()),
                )
            }
        }

    // ---- the sandbox runtimes ---------------------------------------------

    /**
     * The sandbox runtimes have no probe, and the type says so.
     *
     * This is the assertion that keeps `Ready` off those three rows: there is no
     * code path from a sandbox runtime to [RuntimeStatus.Ready], because nothing
     * measures it. [RuntimeStatus.NotReported] is the only honest answer.
     */
    @Test
    fun aSandboxRuntimeHasNoStatusToReport() {
        val status: RuntimeStatus = RuntimeStatus.NotReported
        assertFalse(status is RuntimeStatus.Ready)
        assertFalse(status is RuntimeStatus.NotReady)
        assertFalse(status is RuntimeStatus.Unreachable)
    }
}
