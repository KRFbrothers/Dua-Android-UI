package com.teamily.dua.data.repository

import com.teamily.dua.data.remote.ChatStreamRequest
import com.teamily.dua.data.remote.ConversationListResponseDto
import com.teamily.dua.data.remote.ConversationSummaryDto
import com.teamily.dua.data.remote.DuaStreamEvent
import com.teamily.dua.data.remote.MessageListResponseDto
import com.teamily.dua.data.remote.MessageRecordDto
import com.teamily.dua.data.remote.SseChunkPayload
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.plugins.sse.SSEClientException
import io.ktor.client.plugins.sse.sse
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.IOException

interface DuaChatRepository {
    fun streamChat(request: ChatStreamRequest): Flow<DuaStreamEvent>
    suspend fun getConversations(limit: Int = 30, offset: Int = 0): Result<List<ConversationSummaryDto>>
    suspend fun getConversationMessages(conversationId: String, limit: Int = 100): Result<List<MessageRecordDto>>
    suspend fun deleteConversation(conversationId: String): Result<Unit>
}

class KtorDuaChatRepository(
    private val baseUrl: String,
    private val appCheckTokenProvider: suspend () -> String? = { null },
    private val authTokenProvider: suspend () -> String? = { null },
    private val json: Json = defaultJson,
    private val client: HttpClient = createDuaHttpClient(json)
) : DuaChatRepository {

    override fun streamChat(request: ChatStreamRequest): Flow<DuaStreamEvent> = flow {
        val appCheckToken = appCheckTokenProvider()
        val authToken = authTokenProvider()

        client.sse(
            urlString = "${baseUrl.trimEnd('/')}/chat/stream",
            request = {
                method = HttpMethod.Post
                contentType(ContentType.Application.Json)
                header(HttpHeaders.Accept, "text/event-stream")
                appCheckToken?.let { header("X-Firebase-AppCheck", it) }
                authToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                setBody(request)
            }
        ) {
            incoming.collect { event ->
                val rawData = event.data?.trim().orEmpty()
                if (rawData.isEmpty()) return@collect

                if (rawData == "[DONE]" || event.event == "done") {
                    val donePayload = runCatching {
                        json.decodeFromString<SseChunkPayload>(rawData)
                    }.getOrNull()
                    emit(DuaStreamEvent.Completed(conversationId = donePayload?.conversationId))
                    return@collect
                }

                val payload = runCatching {
                    json.decodeFromString<SseChunkPayload>(rawData)
                }.getOrElse {
                    SseChunkPayload(text = rawData)
                }

                when (event.event) {
                    "thought" -> if (payload.text.isNotEmpty()) {
                        emit(DuaStreamEvent.Thought(payload.text))
                    }
                    "answer" -> if (payload.text.isNotEmpty()) {
                        emit(DuaStreamEvent.Answer(payload.text))
                    }
                    "error" -> {
                        emit(
                            DuaStreamEvent.Error(
                                message = payload.message ?: "Server stream error",
                                isRateLimited = payload.code == 429,
                                isRetryable = payload.code != 401 && payload.code != 403
                            )
                        )
                    }
                    else -> if (payload.text.isNotEmpty()) {
                        emit(DuaStreamEvent.Answer(payload.text))
                    }
                }
            }
        }
    }.catch { throwable ->
        if (throwable is CancellationException) throw throwable

        val mappedError = when (throwable) {
            is SSEClientException -> {
                val status = throwable.response?.status
                when (status) {
                    HttpStatusCode.TooManyRequests -> DuaStreamEvent.Error(
                        message = "Rate limit hit hui hai. Thodi der baad try karein.",
                        isRateLimited = true,
                        isRetryable = true
                    )
                    HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden -> DuaStreamEvent.Error(
                        message = "App verification fail hui. App restart karke try karein.",
                        isRetryable = false
                    )
                    else -> DuaStreamEvent.Error(
                        message = "Server error (${status?.value ?: "Unknown"}). Dobara koshish karein.",
                        isRetryable = true
                    )
                }
            }
            is IOException -> DuaStreamEvent.Error(
                message = "Internet connection drop ho gaya. Network check karein.",
                isRetryable = true
            )
            else -> DuaStreamEvent.Error(
                message = throwable.localizedMessage ?: "Unexpected streaming error",
                isRetryable = true
            )
        }
        emit(mappedError)
    }.flowOn(Dispatchers.IO)

    override suspend fun getConversations(
        limit: Int,
        offset: Int
    ): Result<List<ConversationSummaryDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val appCheckToken = appCheckTokenProvider()
            val authToken = authTokenProvider()

            val response: ConversationListResponseDto = client.get("${baseUrl.trimEnd('/')}/conversations") {
                parameter("limit", limit)
                parameter("offset", offset)
                appCheckToken?.let { header("X-Firebase-AppCheck", it) }
                authToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
            }.body()

            response.conversations
        }
    }

    override suspend fun getConversationMessages(
        conversationId: String,
        limit: Int
    ): Result<List<MessageRecordDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val appCheckToken = appCheckTokenProvider()
            val authToken = authTokenProvider()

            val response: MessageListResponseDto = client.get(
                "${baseUrl.trimEnd('/')}/conversations/$conversationId/messages"
            ) {
                parameter("limit", limit)
                appCheckToken?.let { header("X-Firebase-AppCheck", it) }
                authToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
            }.body()

            response.messages
        }
    }

    override suspend fun deleteConversation(
        conversationId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val appCheckToken = appCheckTokenProvider()
            val authToken = authTokenProvider()

            client.delete("${baseUrl.trimEnd('/')}/conversations/$conversationId") {
                appCheckToken?.let { header("X-Firebase-AppCheck", it) }
                authToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
            }
            Unit
        }
    }

    companion object {
        val defaultJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun createDuaHttpClient(json: Json = defaultJson): HttpClient = HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(json)
            }
            install(SSE) {
                showCommentEvents()
                showRetryEvents()
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
        }
    }
}
