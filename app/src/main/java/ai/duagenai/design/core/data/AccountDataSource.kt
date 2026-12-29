package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.model.AccountProfile
import ai.duagenai.design.core.model.AccountSessionSnapshot
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.NotificationItem
import ai.duagenai.design.core.model.RealtimeConfig
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.encodePathSegment
import ai.duagenai.design.core.network.optTrimmedString
import ai.duagenai.design.core.network.unwrapList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

fun parseAccountProfile(obj: JSONObject): AccountProfile {
    val rawTags = obj.optJSONArray("tags")
    val tags =
        if (rawTags != null) {
            (0 until rawTags.length()).mapNotNull { rawTags.optString(it).trim().takeIf { s -> s.isNotEmpty() } }
        } else {
            emptyList()
        }
    return AccountProfile(
        id = obj.optString("id", "").trim(),
        email = obj.optString("email", "").trim(),
        displayName = obj.optString("displayName", "").trim(),
        avatarUrl = obj.optString("avatarUrl", "").trim(),
        phoneNumber = obj.optString("phoneNumber", "").trim(),
        about = obj.optString("about", "").trim(),
        username = obj.optString("username", "").trim(),
        links = obj.optString("links", "").trim(),
        location = obj.optString("location", "").trim(),
        gender = obj.optString("gender", "").trim(),
        tags = tags,
    )
}

fun parseAccountSession(body: String): AccountSessionSnapshot =
    runCatching {
        val root = JSONObject(body.trim())
        val userObj = root.optJSONObject("user")
        val rtObj = root.optJSONObject("realtime")
        val tablesArr = rtObj?.optJSONArray("tables")
        val tables =
            if (tablesArr != null) {
                (0 until tablesArr.length()).mapNotNull {
                    tablesArr.optString(it).trim().takeIf { t -> t.isNotEmpty() }
                }
            } else {
                emptyList()
            }
        AccountSessionSnapshot(
            configured = root.optBoolean("configured", false),
            user = userObj?.let(::parseAccountProfile),
            aiAccess = root.optBoolean("ai_access", false),
            realtime =
                RealtimeConfig(
                    enabled = rtObj?.optBoolean("enabled", false) ?: false,
                    url = rtObj?.optString("url", "")?.trim().orEmpty(),
                    anonKey = rtObj?.optString("anonKey", "")?.trim().orEmpty(),
                    tables = tables,
                ),
        )
    }.getOrDefault(AccountSessionSnapshot())

/**
 * The account endpoints: email sign-in and sign-out.
 *
 * @param client the shared HTTP client. A test injects one with a fake
 *   transport; the default sends the session token [TokenStore] holds.
 */
class RemoteAccountDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
    private val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * Signs in with email and password and stores the session access token.
     *
     * @return the access token that was stored. Blank and whitespace-only tokens
     *   are refused: [TokenStore] would normalise them to null, which is not a
     *   successful sign-in.
     */
    suspend fun emailLogin(
        email: String,
        password: String,
    ): String =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .put("email", email.trim())
                    .put("password", password)
                    .toString()
            val body =
                client.requestOrThrow(
                    method = "POST",
                    url = ApiConfig.url("/api/account/email-login"),
                    body = payload,
                    label = "Sign in",
                )
            storeSession(body, "Sign in")
        }

    /**
     * Signs in with a Google ID token (`POST /api/account/google-token`) and
     * stores the session access token. [rawNonce] is the nonce whose SHA-256
     * went into the token request.
     */
    suspend fun googleSignIn(
        idToken: String,
        rawNonce: String,
    ): String =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .put("idToken", idToken)
                    .put("nonce", rawNonce)
                    .toString()
            val body =
                client.requestOrThrow(
                    method = "POST",
                    url = ApiConfig.url("/api/account/google-token"),
                    body = payload,
                    label = "Google sign in",
                )
            storeSession(body, "Google sign in")
        }

    /**
     * Saves [name] as this account's display name on the server
     * (`PUT /api/account/profile`), the name shown on this account's profile.
     *
     * The backend needs the signed-in account id (`expectedAccountId`) so a
     * name typed under one account is never written to another; it is read
     * from `GET /api/account/session` first.
     *
     * @return the name the server stored (spaces collapsed, trimmed).
     */
    suspend fun saveDisplayName(name: String): String =
        updateProfile(displayName = name).displayName.ifBlank { name.trim() }

    /** Reads full session snapshot including extended profile metadata and Realtime config. */
    suspend fun fetchSessionSnapshot(): AccountSessionSnapshot =
        withContext(ioDispatcher) {
            val body = client.requestOrThrow("GET", ApiConfig.url("/api/account/session"), label = "Session")
            parseAccountSession(body)
        }

    /** Updates one or more extended profile fields via `PUT /api/account/profile`. */
    suspend fun updateProfile(
        displayName: String? = null,
        about: String? = null,
        username: String? = null,
        links: String? = null,
        location: String? = null,
        gender: String? = null,
        tags: List<String>? = null,
        avatarUrl: String? = null,
    ): AccountProfile =
        withContext(ioDispatcher) {
            val session = client.requestOrThrow("GET", ApiConfig.url("/api/account/session"), label = "Profile")
            val accountId =
                runCatching { JSONObject(session).optJSONObject("user")?.optString("id") }
                    .getOrNull()
                    ?.trim()
                    .orEmpty()
            if (accountId.isEmpty()) {
                throw ApiError(
                    status = 401,
                    retryable = false,
                    userMessage = "Profile: sign-in required.",
                )
            }
            val payload =
                JSONObject()
                    .apply {
                        put("expectedAccountId", accountId)
                        if (displayName != null) put("displayName", displayName.trim())
                        if (about != null) put("about", about.trim())
                        if (username != null) put("username", username.trim())
                        if (links != null) put("links", links.trim())
                        if (location != null) put("location", location.trim())
                        if (gender != null) put("gender", gender.trim())
                        if (tags != null) put("tags", JSONArray(tags))
                        if (avatarUrl != null) put("avatarUrl", avatarUrl.trim())
                    }.toString()
            val body =
                client.requestOrThrow("PUT", ApiConfig.url("/api/account/profile"), body = payload, label = "Profile")
            val userObj = runCatching { JSONObject(body).optJSONObject("user") }.getOrNull()
            userObj?.let(::parseAccountProfile)
                ?: AccountProfile(id = accountId, displayName = displayName?.trim().orEmpty())
        }

    /** Saves phone number via `PUT /api/account/phone` (empty clears). */
    suspend fun savePhoneNumber(phone: String): String =
        withContext(ioDispatcher) {
            val session = client.requestOrThrow("GET", ApiConfig.url("/api/account/session"), label = "Phone")
            val accountId =
                runCatching { JSONObject(session).optJSONObject("user")?.optString("id") }
                    .getOrNull()
                    ?.trim()
                    .orEmpty()
            if (accountId.isEmpty()) {
                throw ApiError(
                    status = 401,
                    retryable = false,
                    userMessage = "Profile: sign-in required.",
                )
            }
            val payload =
                JSONObject()
                    .put("phoneNumber", phone.trim())
                    .put("expectedAccountId", accountId)
                    .toString()
            val body =
                client.requestOrThrow("PUT", ApiConfig.url("/api/account/phone"), body = payload, label = "Phone")
            runCatching { JSONObject(body).optJSONObject("user")?.optString("phoneNumber") }
                .getOrNull()
                ?.trim() ?: phone.trim()
        }

    /** Stores the access and refresh tokens of a `{ session: {...} }` body and returns the access token. */
    private fun storeSession(
        body: String,
        label: String,
    ): String {
        val accessToken =
            try {
                JSONObject(body)
                    .optJSONObject("session")
                    ?.optString("accessToken")
                    ?.trim()
                    .orEmpty()
            } catch (e: org.json.JSONException) {
                throw ApiError.forMalformedResponse(label)
            }
        if (accessToken.isEmpty()) {
            throw ApiError.forMalformedResponse(label)
        }
        // Keep the refresh token so an expired session is renewed instead of
        // signing the user out after an hour (TokenStore.refreshSession).
        val refreshToken =
            runCatching {
                JSONObject(body).optJSONObject("session")?.optString("refreshToken")
            }.getOrNull()
        TokenStore.token = accessToken
        TokenStore.rememberRefreshToken(refreshToken)
        return TokenStore.token ?: accessToken
    }

    /**
     * Signs out.
     *
     * The server call is best-effort: a network failure still clears the local
     * session, because leaving a token in memory after the user asked to sign
     * out would keep sending it. Cancellation is not a network failure and is
     * rethrown after the local session is cleared, so a leaving screen still
     * ends the session and structured concurrency still works.
     */
    suspend fun logout() {
        var cancelled: CancellationException? = null
        try {
            withContext(Dispatchers.IO) {
                client.requestOrThrow(
                    method = "POST",
                    url = ApiConfig.url("/api/account/logout"),
                    body = "{}",
                    label = "Sign out",
                )
            }
        } catch (e: CancellationException) {
            cancelled = e
        } catch (_: Exception) {
            // The local session is cleared below either way.
        } finally {
            TokenStore.token = null
        }
        val toRethrow = cancelled
        if (toRethrow != null) throw toRethrow
    }

    /** Requests a password reset link for [email]. */
    suspend fun resetPassword(email: String): Boolean =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        put("email", email.trim())
                    }.toString()
            val body =
                client.requestOrThrow(
                    method = "POST",
                    url = ApiConfig.url("/api/auth/reset-password"),
                    body = payload,
                    label = "Password reset",
                )
            runCatching { JSONObject(body).optBoolean("ok", true) }.getOrDefault(true)
        }

    /**
     * Permanently deletes the signed-in account (`DELETE /api/account/delete`).
     * Clears [TokenStore.token] on success.
     */
    suspend fun deleteAccount(): Boolean =
        withContext(Dispatchers.IO) {
            val session = client.requestOrThrow("GET", ApiConfig.url("/api/account/session"), label = "Delete account")
            val accountId =
                runCatching { JSONObject(session).optJSONObject("user")?.optString("id") }
                    .getOrNull()
                    ?.trim()
                    .orEmpty()
            if (accountId.isEmpty()) throw ApiError(status = 401, retryable = false, userMessage = "Sign-in required.")
            val payload =
                JSONObject()
                    .put("expectedAccountId", accountId)
                    .put("confirmation", "DELETE MY ACCOUNT")
                    .toString()
            val body =
                client.requestOrThrow(
                    method = "DELETE",
                    url = ApiConfig.url("/api/account/delete"),
                    body = payload,
                    label = "Delete account",
                )
            val deleted = runCatching { JSONObject(body).optBoolean("deleted", true) }.getOrDefault(true)
            if (deleted) TokenStore.token = null
            deleted
        }

    /** Fetches system notifications. */
    suspend fun fetchNotifications(): List<NotificationItem> =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    method = "GET",
                    url = ApiConfig.url("/api/notifications"),
                    label = "Notifications",
                )
            val array = unwrapList(body, key = "notifications", label = "Notifications")
            val out = ArrayList<NotificationItem>(array.length())
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val id = o.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                out +=
                    NotificationItem(
                        id = id,
                        title = o.optString("title", "Notification"),
                        body = o.optString("body", o.optString("message", "")),
                        status = o.optString("status", "unread"),
                        createdAt = o.optString("createdAt", o.optString("created_at", "")),
                        conversationId = o.optTrimmedString("conversationId"),
                        agentId = o.optTrimmedString("agentId"),
                    )
            }
            out
        }

    /** Fetches the owner's Dua AI tasks (`GET /api/tasks`, owner-only on the server). */
    suspend fun fetchDuaTasks(): List<DuaTask> =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    method = "GET",
                    url = ApiConfig.url("/api/tasks"),
                    label = "Tasks",
                )
            parseDuaTasks(body)
        }

    /** Marks a notification as read. */
    suspend fun markNotificationRead(id: String): Boolean =
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                method = "PUT",
                url = ApiConfig.url("/api/notifications/${encodePathSegment(id)}/read"),
                label = "Mark notification read",
            )
            true
        }
}
