package ai.duagenai.design.core.network

import android.util.Base64
import android.util.Log
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ThreadLocalRandom
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/* ============================================================================
 *  A small RFC 6455 WebSocket client for the Gemini Live socket
 *
 *  WHY NOT A LIBRARY: AGENTS.md 6.10 forbids adding a dependency without the
 *  owner's approval, and the platform has no WebSocket client (HttpURLConnection
 *  cannot upgrade). This covers exactly what Live Voice needs over TLS: the
 *  upgrade handshake with `Sec-WebSocket-Accept` checked, masked client frames,
 *  text and binary messages (Gemini sends JSON in either), fragmentation,
 *  ping/pong and close. No extensions, no compression.
 *
 *  SECURITY: only `wss://`; the TLS hostname is verified with the platform
 *  verifier (SSLSocket does not do it by itself); no redirect is followed (a
 *  non-101 answer is a failure); and no exception message carries the URL,
 *  because the URL's query holds the ephemeral token.
 * ==========================================================================*/

/** An open socket. Both calls are safe from any thread and never block the caller on the network. */
interface LiveSocket {
    /** Queues one text message. False when the socket is already closed. */
    fun send(text: String): Boolean

    fun close(code: Int = 1000)
}

/** Socket events. Called on the socket's reader thread. */
interface LiveSocketListener {
    fun onOpen(socket: LiveSocket)

    fun onMessage(text: String)

    fun onClosed(code: Int)

    fun onFailure(error: Throwable)
}

fun interface LiveSocketFactory {
    fun connect(
        url: String,
        listener: LiveSocketListener,
    ): LiveSocket

    companion object {
        val Default: LiveSocketFactory = LiveSocketFactory { url, listener -> RfcLiveSocket.open(url, listener) }
    }
}

/** A failure that is safe to show and to log: it never contains the URL or the token. */
class LiveSocketException(
    message: String,
) : IOException(message)

/** Frame encoding and decoding, separate from the socket so it can be unit tested. */
object WebSocketFrames {
    const val OP_CONTINUATION = 0x0
    const val OP_TEXT = 0x1
    const val OP_BINARY = 0x2
    const val OP_CLOSE = 0x8
    const val OP_PING = 0x9
    const val OP_PONG = 0xA

    /** Gemini replies are small JSON; a camera-sized reply would still fit. */
    const val MAX_MESSAGE_BYTES = 16 * 1024 * 1024

    private const val ACCEPT_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"

    fun acceptFor(key: String): String {
        val sha1 = MessageDigest.getInstance("SHA-1").digest((key + ACCEPT_GUID).toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(sha1, Base64.NO_WRAP)
    }

    /** One final, masked client frame (RFC 6455 5.3: a client must mask). */
    fun encode(
        opcode: Int,
        payload: ByteArray,
        mask: ByteArray,
    ): ByteArray {
        require(mask.size == 4)
        val out = ByteArrayOutputStream(payload.size + 14)
        out.write(0x80 or opcode)
        when {
            payload.size < 126 -> {
                out.write(0x80 or payload.size)
            }

            payload.size <= 0xFFFF -> {
                out.write(0x80 or 126)
                out.write(payload.size ushr 8 and 0xFF)
                out.write(payload.size and 0xFF)
            }

            else -> {
                out.write(0x80 or 127)
                val len = payload.size.toLong()
                for (shift in 56 downTo 0 step 8) out.write((len ushr shift and 0xFF).toInt())
            }
        }
        out.write(mask)
        for (i in payload.indices) out.write(payload[i].toInt() xor mask[i and 3].toInt())
        return out.toByteArray()
    }

    class Frame(
        val fin: Boolean,
        val opcode: Int,
        val payload: ByteArray,
    )

    /** Reads one frame. Unmasks it if the peer masked it. */
    fun read(input: InputStream): Frame {
        val b0 = readByte(input)
        val b1 = readByte(input)
        val fin = b0 and 0x80 != 0
        if (b0 and 0x70 != 0) throw LiveSocketException("Live voice socket sent an unsupported frame.")
        val opcode = b0 and 0x0F
        val masked = b1 and 0x80 != 0
        var length = (b1 and 0x7F).toLong()
        if (length == 126L) {
            length = (readByte(input).toLong() shl 8) or readByte(input).toLong()
        } else if (length == 127L) {
            length = 0
            repeat(8) { length = (length shl 8) or readByte(input).toLong() }
        }
        if (length < 0 || length > MAX_MESSAGE_BYTES) throw LiveSocketException("Live voice message too large.")
        val mask = if (masked) ByteArray(4).also { readFully(input, it) } else null
        val payload = ByteArray(length.toInt())
        readFully(input, payload)
        if (mask !=
            null
        ) {
            for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i and 3].toInt()).toByte()
        }
        return Frame(fin, opcode, payload)
    }

    private fun readByte(input: InputStream): Int {
        val b = input.read()
        if (b < 0) throw EOFException()
        return b
    }

    private fun readFully(
        input: InputStream,
        buffer: ByteArray,
    ) {
        var off = 0
        while (off < buffer.size) {
            val n = input.read(buffer, off, buffer.size - off)
            if (n < 0) throw EOFException()
            off += n
        }
    }
}

/** The TLS socket behind [LiveSocketFactory.Default]. */
class RfcLiveSocket private constructor(
    private val url: String,
    private val listener: LiveSocketListener,
) : LiveSocket {
    private val random = SecureRandom()
    private val closed = AtomicBoolean(false)
    private val writeLock = Any()

    @Volatile private var plainSocket: Socket? = null

    @Volatile private var socket: SSLSocket? = null

    @Volatile private var output: OutputStream? = null

    // Writes go through one thread so a mic chunk, a camera frame and a close
    // never interleave bytes, and no caller (the main thread included) touches the network.
    private val writer =
        java.util.concurrent.Executors.newSingleThreadExecutor { r ->
            Thread(r, "live-voice-ws-write").apply { isDaemon = true }
        }

    override fun send(text: String): Boolean {
        if (closed.get()) return false
        val bytes = text.toByteArray(Charsets.UTF_8)
        return runCatching {
            writer.execute { writeFrame(WebSocketFrames.OP_TEXT, bytes) }
            true
        }.getOrDefault(false)
    }

    override fun close(code: Int) {
        if (!closed.compareAndSet(false, true)) return
        runCatching {
            writer.execute {
                runCatching {
                    val payload = byteArrayOf((code ushr 8 and 0xFF).toByte(), (code and 0xFF).toByte())
                    writeFrameUnchecked(WebSocketFrames.OP_CLOSE, payload)
                }
                closeQuietly()
            }
        }
        writer.shutdown()
    }

    private fun writeFrame(
        opcode: Int,
        payload: ByteArray,
    ) {
        if (closed.get()) return
        try {
            writeFrameUnchecked(opcode, payload)
        } catch (e: IOException) {
            fail(e)
        }
    }

    private fun writeFrameUnchecked(
        opcode: Int,
        payload: ByteArray,
    ) {
        val out = output ?: return
        val mask = ByteArray(4).also(random::nextBytes)
        synchronized(writeLock) {
            out.write(WebSocketFrames.encode(opcode, payload, mask))
            out.flush()
        }
    }

    private fun closeQuietly() {
        runCatching { socket?.close() }
        runCatching { plainSocket?.close() }
    }

    @Suppress("UNUSED_PARAMETER")
    private fun fail(error: Throwable) {
        if (closed.compareAndSet(false, true)) {
            closeQuietly()
            writer.shutdown()
            // Never pass the raw exception on: a platform message can quote the host or the request line.
            listener.onFailure(LiveSocketException("Live voice connection lost."))
        }
    }

    private fun run() {
        try {
            val uri = URI(url)
            if (uri.scheme != "wss" ||
                uri.host.isNullOrBlank()
            ) {
                throw LiveSocketException("Live voice needs a secure socket.")
            }
            val host = uri.host
            val port = if (uri.port > 0) uri.port else 443
            // Connect a plain socket with a timeout, then layer TLS over it with the
            // host name, which is what sets SNI.
            val plain = Socket()
            plainSocket = plain
            plain.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
            val tls =
                (SSLSocketFactory.getDefault() as SSLSocketFactory)
                    .createSocket(plain, host, port, true) as SSLSocket
            socket = tls
            tls.soTimeout = READ_TIMEOUT_MS
            tls.startHandshake()
            if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host, tls.session)) {
                throw LiveSocketException("Live voice server certificate did not match.")
            }
            val input = BufferedInputStream(tls.inputStream)
            val out = tls.outputStream
            val key = Base64.encodeToString(ByteArray(16).also(random::nextBytes), Base64.NO_WRAP)
            val path = (uri.rawPath?.ifEmpty { "/" } ?: "/") + (uri.rawQuery?.let { "?$it" } ?: "")
            val hostHeader = if (port == 443) host else "$host:$port"
            val request =
                "GET $path HTTP/1.1\r\n" +
                    "Host: $hostHeader\r\n" +
                    "Upgrade: websocket\r\n" +
                    "Connection: Upgrade\r\n" +
                    "Sec-WebSocket-Key: $key\r\n" +
                    "Sec-WebSocket-Version: 13\r\n\r\n"
            synchronized(writeLock) {
                out.write(request.toByteArray(Charsets.US_ASCII))
                out.flush()
            }
            val status = readLine(input)
            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLine(input)
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
            }
            val code = status.split(' ').getOrNull(1)?.toIntOrNull()
            if (code != 101) {
                Log.d("LiveWebSocket", "Live voice handshake refused with status ${code ?: "unknown"}")
                throw LiveSocketException("Could not connect to live voice. Try again.")
            }
            if (headers["sec-websocket-accept"] != WebSocketFrames.acceptFor(key)) {
                throw LiveSocketException("Live voice socket handshake failed.")
            }
            // A live call can sit silent; the socket must not time out between turns.
            tls.soTimeout = 0
            output = out
            if (closed.get()) return
            listener.onOpen(this)
            readLoop(input)
        } catch (e: LiveSocketException) {
            if (closed.compareAndSet(false, true)) {
                closeQuietly()
                writer.shutdown()
                listener.onFailure(e)
            }
        } catch (e: Exception) {
            fail(e)
        }
    }

    private fun readLoop(input: InputStream) {
        val message = ByteArrayOutputStream()
        var inMessage = false
        while (!closed.get()) {
            val frame = WebSocketFrames.read(input)
            when (frame.opcode) {
                WebSocketFrames.OP_TEXT, WebSocketFrames.OP_BINARY, WebSocketFrames.OP_CONTINUATION -> {
                    if (frame.opcode == WebSocketFrames.OP_CONTINUATION && !inMessage) {
                        throw LiveSocketException("Live voice socket sent a stray fragment.")
                    }
                    if (frame.opcode != WebSocketFrames.OP_CONTINUATION) {
                        message.reset()
                        inMessage = true
                    }
                    if (message.size() + frame.payload.size > WebSocketFrames.MAX_MESSAGE_BYTES) {
                        throw LiveSocketException("Live voice message too large.")
                    }
                    message.write(frame.payload)
                    if (frame.fin) {
                        inMessage = false
                        listener.onMessage(message.toString(Charsets.UTF_8.name()))
                        message.reset()
                    }
                }

                WebSocketFrames.OP_PING -> {
                    runCatching {
                        writer.execute { writeFrame(WebSocketFrames.OP_PONG, frame.payload) }
                    }
                }

                WebSocketFrames.OP_PONG -> {
                    Unit
                }

                WebSocketFrames.OP_CLOSE -> {
                    val code =
                        if (frame.payload.size >= 2) {
                            (frame.payload[0].toInt() and 0xFF shl 8) or (frame.payload[1].toInt() and 0xFF)
                        } else {
                            1005
                        }
                    if (closed.compareAndSet(false, true)) {
                        runCatching {
                            writer.execute {
                                runCatching {
                                    writeFrameUnchecked(
                                        WebSocketFrames.OP_CLOSE,
                                        frame.payload.copyOf(minOf(2, frame.payload.size)),
                                    )
                                }
                                closeQuietly()
                            }
                        }
                        writer.shutdown()
                        listener.onClosed(code)
                    }
                    return
                }

                else -> {
                    throw LiveSocketException("Live voice socket sent an unknown frame.")
                }
            }
        }
    }

    private fun readLine(input: InputStream): String {
        val line = StringBuilder()
        while (true) {
            val b = input.read()
            if (b < 0) throw EOFException()
            if (b == '\n'.code) break
            if (b != '\r'.code) line.append(b.toChar())
            if (line.length > 8192) throw LiveSocketException("Live voice socket handshake failed.")
        }
        return line.toString()
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 20_000

        /** Starts connecting on a background thread and returns at once. */
        fun open(
            url: String,
            listener: LiveSocketListener,
        ): LiveSocket {
            val socket = RfcLiveSocket(url, listener)
            Thread({ socket.run() }, "live-voice-ws-read").apply { isDaemon = true }.start()
            return socket
        }
    }
}

/** One Supabase Realtime postgres change event received over Phoenix channels. */
data class RealtimeTableEvent(
    val table: String,
    val eventType: String,
    val conversationId: String? = null,
)

/**
 * Lightweight Supabase Realtime client over [RfcLiveSocket] (Phoenix v1 WebSocket).
 * Zero external dependencies; subscribes to `dua_artifacts`, `dua_artifact_versions`,
 * `dua_messages`, and `dua_conversations` using the user's JWT so RLS isolates every event.
 */
fun interface RealtimeScheduler {
    fun schedule(
        delayMs: Long,
        task: Runnable,
    ): () -> Unit

    companion object {
        private val executor: ScheduledExecutorService by lazy {
            Executors.newSingleThreadScheduledExecutor { r ->
                Thread(r, "supabase-rt-reconnect").apply { isDaemon = true }
            }
        }

        val Default: RealtimeScheduler =
            RealtimeScheduler { delayMs, task ->
                val future = executor.schedule(task, delayMs, TimeUnit.MILLISECONDS)
                val cancel: () -> Unit = { future.cancel(false) }
                cancel
            }
    }
}

class SupabaseRealtimeClient(
    private val socketFactory: LiveSocketFactory = LiveSocketFactory.Default,
    private val scheduler: RealtimeScheduler = RealtimeScheduler.Default,
    private val delayProvider: (attempt: Int) -> Long = { attempt -> defaultReconnectDelayMs(attempt) },
) {
    private data class ActiveConfig(
        val url: String,
        val anonKey: String,
        val userToken: String,
        val tables: List<String>,
        val onEvent: (RealtimeTableEvent) -> Unit,
    )

    private val lock = Any()
    private var socket: LiveSocket? = null
    private var socketAlive: Boolean = false
    private var connectionGeneration: Long = 0L
    private var heartbeatThread: Thread? = null
    private var cancelReconnect: (() -> Unit)? = null
    private var stopped: Boolean = true
    private var lastConfigKey: String? = null
    private var activeConfig: ActiveConfig? = null
    private var reconnectAttempt: Int = 0
    private var refCounter: Int = 0

    private fun buildConfigKey(
        supabaseUrl: String,
        userToken: String,
        tables: List<String>,
    ): String = "$supabaseUrl|${userToken.hashCode()}|${tables.joinToString(",")}"

    fun connect(
        supabaseUrl: String,
        anonKey: String,
        userToken: String,
        tables: List<String>,
        onEvent: (RealtimeTableEvent) -> Unit,
    ) {
        if (!supabaseUrl.startsWith("https://") || anonKey.isBlank() || userToken.isBlank() || tables.isEmpty()) {
            disconnect()
            return
        }
        val key = buildConfigKey(supabaseUrl, userToken, tables)
        val cfg = ActiveConfig(supabaseUrl, anonKey, userToken, tables, onEvent)
        val gen: Long
        val oldSocket: LiveSocket?
        synchronized(lock) {
            if (!stopped && lastConfigKey == key && (socketAlive || cancelReconnect != null)) {
                return
            }
            oldSocket = teardownSocketLocked(clearConfig = false)
            stopped = false
            lastConfigKey = key
            activeConfig = cfg
            reconnectAttempt = 0
            gen = ++connectionGeneration
        }
        runCatching { oldSocket?.close(1000) }
        openConnection(gen, cfg)
    }

    /**
     * Updates the active Realtime session's JWT in place without tearing down
     * the WebSocket. Sends a Phoenix v1 `access_token` frame on `realtime:public`
     * when the socket is currently open, and updates `activeConfig` so any
     * subsequent handshake or reconnect uses [newToken].
     *
     * Returns true when an active Realtime session existed and was updated,
     * false when the client is stopped or has no active configuration.
     */
    fun updateAccessToken(newToken: String): Boolean {
        if (newToken.isBlank()) return false
        val activeSocket: LiveSocket?
        val frame: String?
        synchronized(lock) {
            val cfg = activeConfig ?: return false
            if (stopped) return false
            val updated = cfg.copy(userToken = newToken)
            activeConfig = updated
            lastConfigKey = buildConfigKey(updated.url, updated.userToken, updated.tables)
            if (socketAlive && socket != null) {
                activeSocket = socket
                frame = buildPhoenixAccessTokenMessage(newToken, ++refCounter)
            } else {
                activeSocket = null
                frame = null
            }
        }
        if (activeSocket != null && frame != null) {
            activeSocket.send(frame)
        }
        return true
    }

    private fun openConnection(
        gen: Long,
        cfg: ActiveConfig,
    ) {
        val wsUrl = buildRealtimeWebSocketUrl(cfg.url, cfg.anonKey) ?: return
        val created =
            socketFactory.connect(
                wsUrl,
                object : LiveSocketListener {
                    override fun onOpen(socket: LiveSocket) {
                        val hbSocket: LiveSocket
                        synchronized(lock) {
                            if (stopped || connectionGeneration != gen) {
                                // Superseded or stopped; close outside the lock below.
                                hbSocket = socket
                            } else {
                                this@SupabaseRealtimeClient.socket = socket
                                socketAlive = true
                                reconnectAttempt = 0
                                cancelReconnect = null
                                val token = activeConfig?.userToken ?: cfg.userToken
                                socket.send(buildPhoenixJoinMessage(token, cfg.tables, ++refCounter))
                                startHeartbeatLocked(socket) { synchronized(lock) { ++refCounter } }
                                return
                            }
                        }
                        runCatching { hbSocket.close(1000) }
                    }

                    override fun onMessage(text: String) {
                        val allow = synchronized(lock) { !stopped && connectionGeneration == gen && socketAlive }
                        if (allow) {
                            parseRealtimeTableEvent(text)?.let(cfg.onEvent)
                        }
                    }

                    override fun onClosed(code: Int) {
                        handleSocketDrop(gen)
                    }

                    override fun onFailure(error: Throwable) {
                        handleSocketDrop(gen)
                    }
                },
            )
        var closeCreated = false
        synchronized(lock) {
            if (stopped || connectionGeneration != gen) {
                closeCreated = true
            } else {
                socket = created
            }
        }
        if (closeCreated) {
            runCatching { created.close(1000) }
        }
    }

    private fun handleSocketDrop(gen: Long) {
        val cfg: ActiveConfig
        val retryGen: Long
        val delayMs: Long
        synchronized(lock) {
            if (stopped || connectionGeneration != gen) return
            cfg = activeConfig ?: return
            heartbeatThread?.interrupt()
            heartbeatThread = null
            socket = null
            socketAlive = false
            // Bump generation so duplicate/late callbacks from this dead socket are ignored.
            retryGen = ++connectionGeneration
            reconnectAttempt += 1
            delayMs = delayProvider(reconnectAttempt).coerceIn(MIN_RECONNECT_DELAY_MS, MAX_RECONNECT_DELAY_MS)
            cancelReconnect?.invoke()
            cancelReconnect =
                scheduler.schedule(delayMs) {
                    attemptReconnect(retryGen)
                }
        }
    }

    private fun attemptReconnect(expectedGen: Long) {
        val cfg: ActiveConfig
        val nextGen: Long
        synchronized(lock) {
            if (stopped || connectionGeneration != expectedGen) return
            cancelReconnect = null
            cfg = activeConfig ?: return
            nextGen = ++connectionGeneration
        }
        openConnection(nextGen, cfg)
    }

    private fun startHeartbeatLocked(
        activeSocket: LiveSocket,
        nextRef: () -> Int,
    ) {
        heartbeatThread?.interrupt()
        val hbGen = connectionGeneration
        val t =
            Thread({
                while (!Thread.currentThread().isInterrupted) {
                    val active = synchronized(lock) { !stopped && connectionGeneration == hbGen && socketAlive }
                    if (!active) return@Thread
                    try {
                        Thread.sleep(HEARTBEAT_MS)
                    } catch (_: InterruptedException) {
                        return@Thread
                    }
                    val stillAlive = synchronized(lock) { !stopped && connectionGeneration == hbGen && socketAlive }
                    if (!stillAlive) return@Thread
                    val payload = """{"topic":"phoenix","event":"heartbeat","payload":{},"ref":"${nextRef()}"}"""
                    if (!activeSocket.send(payload)) return@Thread
                }
            }, "supabase-rt-heartbeat").apply { isDaemon = true }
        heartbeatThread = t
        t.start()
    }

    fun disconnect() {
        val oldSocket =
            synchronized(lock) {
                stopped = true
                connectionGeneration += 1
                teardownSocketLocked(clearConfig = true)
            }
        runCatching { oldSocket?.close(1000) }
    }

    private fun teardownSocketLocked(clearConfig: Boolean): LiveSocket? {
        if (clearConfig) {
            lastConfigKey = null
            activeConfig = null
            reconnectAttempt = 0
        }
        cancelReconnect?.invoke()
        cancelReconnect = null
        heartbeatThread?.interrupt()
        heartbeatThread = null
        val old = socket
        socket = null
        socketAlive = false
        return old
    }

    companion object {
        private const val HEARTBEAT_MS = 25_000L
        internal const val MIN_RECONNECT_DELAY_MS = 1_000L
        internal const val MAX_RECONNECT_DELAY_MS = 30_000L

        internal fun defaultReconnectDelayMs(
            attempt: Int,
            randomUnit: Double = ThreadLocalRandom.current().nextDouble(),
        ): Long {
            val exp = (attempt - 1).coerceIn(0, 5)
            val base = minOf(MAX_RECONNECT_DELAY_MS, MIN_RECONNECT_DELAY_MS shl exp)
            val maxJitter = minOf(MAX_RECONNECT_DELAY_MS - base, base / 4)
            val jitter = if (maxJitter > 0L) (randomUnit.coerceIn(0.0, 0.9999) * maxJitter).toLong() else 0L
            return (base + jitter).coerceIn(MIN_RECONNECT_DELAY_MS, MAX_RECONNECT_DELAY_MS)
        }

        internal fun buildRealtimeWebSocketUrl(
            supabaseUrl: String,
            anonKey: String,
        ): String? {
            val trimmed = supabaseUrl.trim().trimEnd('/')
            if (!trimmed.startsWith("https://") || anonKey.isBlank()) return null
            val wssBase = "wss://" + trimmed.removePrefix("https://")
            val encodedKey = java.net.URLEncoder.encode(anonKey.trim(), "UTF-8")
            return "$wssBase/realtime/v1/websocket?apikey=$encodedKey&vsn=1.0.0"
        }

        internal fun buildPhoenixJoinMessage(
            userToken: String,
            tables: List<String>,
            ref: Int = 1,
        ): String {
            val changes = org.json.JSONArray()
            tables.forEach { tbl ->
                changes.put(
                    org.json
                        .JSONObject()
                        .put("event", "*")
                        .put("schema", "public")
                        .put("table", tbl),
                )
            }
            val config =
                org.json
                    .JSONObject()
                    .put("broadcast", org.json.JSONObject().put("self", false))
                    .put("presence", org.json.JSONObject().put("key", ""))
                    .put("postgres_changes", changes)
            val payload =
                org.json
                    .JSONObject()
                    .put("config", config)
                    .put("access_token", userToken)
            return org.json
                .JSONObject()
                .put("topic", "realtime:public")
                .put("event", "phx_join")
                .put("payload", payload)
                .put("ref", ref.toString())
                .toString()
        }

        internal fun buildPhoenixAccessTokenMessage(
            userToken: String,
            ref: Int,
        ): String {
            val payload =
                org.json
                    .JSONObject()
                    .put("access_token", userToken)
            return org.json
                .JSONObject()
                .put("topic", "realtime:public")
                .put("event", "access_token")
                .put("payload", payload)
                .put("ref", ref.toString())
                .toString()
        }

        internal fun parseRealtimeTableEvent(raw: String): RealtimeTableEvent? =
            runCatching {
                val root = org.json.JSONObject(raw)
                if (root.optString("event") != "postgres_changes") return@runCatching null
                val data = root.optJSONObject("payload")?.optJSONObject("data") ?: return@runCatching null
                val table = data.optString("table", "").trim()
                val type = data.optString("type", "").trim()
                if (table.isEmpty() || type.isEmpty()) return@runCatching null
                val record = data.optJSONObject("record") ?: data.optJSONObject("old_record")
                RealtimeTableEvent(
                    table = table,
                    eventType = type,
                    conversationId = record?.optNonBlankString("conversation_id"),
                )
            }.getOrNull()
    }
}
