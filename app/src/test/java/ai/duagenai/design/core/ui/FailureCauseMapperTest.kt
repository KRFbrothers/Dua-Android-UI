package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpStatusException
import ai.duagenai.design.core.network.LiveSocketException
import ai.duagenai.design.core.network.TOKEN_LIMIT_CODE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Verifies [classifyFailure], [classifyFailureMessage], [failureCauseFor], [failureGlyph], and
 * [formatFailureSnackbar] across all structured failure categories.
 */
class FailureCauseMapperTest {
    @Test
    fun classifiesOfflineExceptionsAndNetworkApiErrors() {
        val fromApi = classifyFailure(ApiError.forNetworkFailure("Space"))
        assertEquals(FailureCategory.Offline, fromApi.category)
        assertEquals(R.string.failure_cause_offline, fromApi.messageRes)
        assertEquals(FailureRecoveryAction.CheckConnection, fromApi.recoveryAction)
        assertTrue(fromApi.retryable)

        assertEquals(FailureCategory.Offline, classifyFailure(UnknownHostException("dua.internal")).category)
        assertEquals(FailureCategory.Offline, classifyFailure(IOException("reset by peer")).category)
        assertEquals(FailureCategory.Offline, classifyFailure(LiveSocketException("socket closed")).category)
        assertNull(classifyFailure(UnknownHostException("dua.internal")).detail)
    }

    @Test
    fun classifiesTimeoutsFromSocketTimeoutAndApiError() {
        val fromApi = classifyFailure(ApiError.forReadTimeout("Tasks"))
        assertEquals(FailureCategory.Timeout, fromApi.category)
        assertEquals(R.string.failure_cause_timeout, fromApi.messageRes)
        assertEquals(FailureRecoveryAction.Retry, fromApi.recoveryAction)
        assertTrue(fromApi.retryable)

        assertEquals(FailureCategory.Timeout, classifyFailure(SocketTimeoutException("read timed out")).category)
        assertEquals(FailureCategory.Timeout, classifyFailure(HttpStatusException(408)).category)
        assertEquals(FailureCategory.Timeout, classifyFailure(HttpStatusException(504)).category)
    }

    @Test
    fun classifiesAuthErrorsAsNonRetryableWithSignInAction() {
        val unauthorized = classifyFailure(ApiError.forStatus(401, "Memory"))
        assertEquals(FailureCategory.Auth, unauthorized.category)
        assertEquals(R.string.failure_cause_auth, unauthorized.messageRes)
        assertEquals(FailureRecoveryAction.SignIn, unauthorized.recoveryAction)
        assertFalse(unauthorized.retryable)

        val forbidden = classifyFailure(HttpStatusException(403))
        assertEquals(FailureCategory.Auth, forbidden.category)
        assertFalse(forbidden.retryable)

        val security = classifyFailure(SecurityException("token rejected"))
        assertEquals(FailureCategory.Auth, security.category)
        assertFalse(security.retryable)
    }

    @Test
    fun classifiesServerAndMalformedResponsesAsRetryable() {
        val unavailable = classifyFailure(ApiError.forStatus(503, "Memory"))
        assertEquals(FailureCategory.Server, unavailable.category)
        assertEquals(R.string.failure_cause_server, unavailable.messageRes)
        assertTrue(unavailable.retryable)

        val rateLimited = classifyFailure(ApiError.forStatus(429, "Tasks"))
        assertEquals(FailureCategory.Server, rateLimited.category)
        assertTrue(rateLimited.retryable)

        val malformed = classifyFailure(ApiError.forMalformedResponse("Memory"))
        assertEquals(FailureCategory.Server, malformed.category)
        assertTrue(malformed.retryable)

        assertEquals(FailureCategory.Server, classifyFailure(HttpStatusException(502)).category)
    }

    @Test
    fun classifiesSessionLimitAsNonRetryable() {
        val dailyLimit = classifyFailure(ApiError.forStatus(429, "Chat", serverCode = TOKEN_LIMIT_CODE))
        assertEquals(FailureCategory.SessionLimit, dailyLimit.category)
        assertEquals(R.string.failure_cause_session_limit, dailyLimit.messageRes)
        assertEquals(FailureRecoveryAction.WaitOrUpgrade, dailyLimit.recoveryAction)
        assertFalse(dailyLimit.retryable)
    }

    @Test
    fun classifiesAudioFocusAndGenericMessagesWithoutLeakingRawExceptions() {
        val audioFocus = failureCauseFor(FailureCategory.AudioFocus)
        assertEquals(R.string.failure_cause_audio_focus, audioFocus.messageRes)
        assertEquals(FailureRecoveryAction.EndOtherAudio, audioFocus.recoveryAction)
        assertTrue(audioFocus.retryable)

        val audioFromMessage = classifyFailureMessage("Another app is using your microphone.")
        assertEquals(FailureCategory.AudioFocus, audioFromMessage.category)

        val rawException = classifyFailure(IllegalStateException("internal sql stack trace"))
        assertEquals(FailureCategory.Unknown, rawException.category)
        assertNull(rawException.detail)
    }

    @Test
    fun mapsFailureCategoriesToSharedDuaIconsAndFormatsSnackbars() {
        assertEquals(DuaIcons.WifiOff, failureGlyph(FailureCategory.Offline))
        assertEquals(DuaIcons.Clock, failureGlyph(FailureCategory.Timeout))
        assertEquals(DuaIcons.Lock, failureGlyph(FailureCategory.Auth))
        assertEquals(DuaIcons.AlertCircle, failureGlyph(FailureCategory.Server))
        assertEquals(DuaIcons.MicOff, failureGlyph(FailureCategory.AudioFocus))
        assertEquals(DuaIcons.Clock, failureGlyph(FailureCategory.SessionLimit))
        assertEquals(DuaIcons.AlertCircle, failureGlyph(FailureCategory.Unknown))

        assertEquals("Server busy.", formatFailureSnackbar("Server busy.", "Fallback cause."))
        assertEquals("Fallback cause.", formatFailureSnackbar("   ", "Fallback cause."))
        assertEquals("Fallback cause.", formatFailureSnackbar(null, "Fallback cause."))
    }
}
