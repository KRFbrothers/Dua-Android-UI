package ai.duagenai.design.feature.voice.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.Image
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Size
import android.view.Display
import android.view.Surface
import androidx.annotation.RequiresApi
import java.io.ByteArrayOutputStream
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/* ============================================================================
 *  Device mic, speaker, camera, audio focus and routing for Live Voice
 *
 *  Platform APIs only (AudioRecord, AudioTrack, AcousticEchoCanceler,
 *  NoiseSuppressor, AudioManager.setCommunicationDevice, AudioFocusRequest,
 *  Camera2 + ImageReader): no new dependency (AGENTS.md 6.10) and no C++/NDK
 *  code so the APK stays 16 KB page-size safe. Camera frames live in memory
 *  only: YUV → JPEG → scaled and rotated Bitmap → JPEG quality 70, never a file.
 * ==========================================================================*/

/** Audio focus state for an active Live Voice call. */
enum class VoiceAudioFocusState {
    Idle,
    Active,
    TransientPaused,
    Lost,
    Failed,
}

/**
 * Pure-Kotlin state transitions for Android `AudioFocusRequest` results and
 * `OnAudioFocusChangeListener` callbacks (`setWillPauseWhenDucked(true)` and
 * `setAcceptsDelayedFocusGain(true)`).
 */
object VoiceAudioFocusStateMachine {
    fun onRequestResult(result: Int): VoiceAudioFocusState =
        when (result) {
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> VoiceAudioFocusState.Active
            AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> VoiceAudioFocusState.TransientPaused
            else -> VoiceAudioFocusState.Failed
        }

    fun onFocusChange(
        current: VoiceAudioFocusState,
        focusChange: Int,
    ): VoiceAudioFocusState =
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                VoiceAudioFocusState.Active
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            -> {
                VoiceAudioFocusState.TransientPaused
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                VoiceAudioFocusState.Lost
            }

            else -> {
                current
            }
        }
}

/** Lightweight representation of a routable communication audio device. */
data class VoiceAudioDevice(
    val id: Int,
    val type: Int,
    val name: String = "",
)

/**
 * Picks the best available communication device using modern `AudioDeviceInfo`
 * types without relying on deprecated SCO or speakerphone APIs.
 *
 * Priority: wired headset/headphones → USB headset/device → Bluetooth LE/SCO
 * headset → hearing aid / BLE speaker → built-in speaker → built-in earpiece.
 */
internal fun selectPreferredCommunicationDevice(devices: List<VoiceAudioDevice>): VoiceAudioDevice? {
    if (devices.isEmpty()) return null
    val priority =
        listOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            TYPE_USB_HEADSET_COMPAT,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            TYPE_BLE_HEADSET_COMPAT,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            TYPE_HEARING_AID_COMPAT,
            TYPE_BLE_SPEAKER_COMPAT,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
        )
    for (wanted in priority) {
        devices.firstOrNull { it.type == wanted }?.let { return it }
    }
    return devices.firstOrNull()
}

private const val TYPE_USB_HEADSET_COMPAT = 22
private const val TYPE_HEARING_AID_COMPAT = 23
private const val TYPE_BLE_HEADSET_COMPAT = 26
private const val TYPE_BLE_SPEAKER_COMPAT = 27

/** Callbacks emitted by [VoiceLiveAudioSession] for focus and routing updates. */
interface VoiceLiveAudioSessionListener {
    fun onFocusStateChanged(state: VoiceAudioFocusState)

    fun onCommunicationDeviceChanged(device: VoiceAudioDevice?) = Unit
}

/** Manages audio mode, `AudioFocusRequest`, and API 31+ communication device routing. */
interface VoiceLiveAudioSession {
    fun acquire(listener: VoiceLiveAudioSessionListener): Boolean

    fun release()

    companion object {
        val NoOp: VoiceLiveAudioSession =
            object : VoiceLiveAudioSession {
                override fun acquire(listener: VoiceLiveAudioSessionListener): Boolean = true

                override fun release() = Unit
            }
    }
}

/**
 * Platform [VoiceLiveAudioSession] using API 26+ `AudioFocusRequest` and
 * API 31+ `AudioManager.setCommunicationDevice` / `OnCommunicationDeviceChangedListener`.
 * Always calls `clearCommunicationDevice()` and restores `AudioManager.MODE_NORMAL`
 * on [release].
 */
class PlatformVoiceLiveAudioSession(
    context: Context,
) : VoiceLiveAudioSession {
    private val appContext: Context = context.applicationContext ?: context
    private val audioManager: AudioManager? =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    @Volatile private var focusState: VoiceAudioFocusState = VoiceAudioFocusState.Idle
    private var activeListener: VoiceLiveAudioSessionListener? = null
    private var focusRequest: AudioFocusRequest? = null
    private var commDeviceListener: Any? = null

    @Synchronized
    override fun acquire(listener: VoiceLiveAudioSessionListener): Boolean {
        release()
        val manager = audioManager ?: return true
        activeListener = listener
        runCatching { manager.mode = AudioManager.MODE_IN_COMMUNICATION }

        val initialState =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                requestFocusApi26(manager, listener)
            } else {
                VoiceAudioFocusState.Active
            }
        focusState = initialState
        if (initialState == VoiceAudioFocusState.Failed) {
            release()
            return false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setupCommunicationDeviceApi31(manager, listener)
        }

        listener.onFocusStateChanged(initialState)
        return true
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun requestFocusApi26(
        manager: AudioManager,
        listener: VoiceLiveAudioSessionListener,
    ): VoiceAudioFocusState {
        val attributes =
            AudioAttributes
                .Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        val request =
            AudioFocusRequest
                .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(attributes)
                .setWillPauseWhenDucked(true)
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener { focusChange ->
                    val next = VoiceAudioFocusStateMachine.onFocusChange(focusState, focusChange)
                    focusState = next
                    listener.onFocusStateChanged(next)
                }.build()
        focusRequest = request
        val result =
            runCatching { manager.requestAudioFocus(request) }
                .getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        return VoiceAudioFocusStateMachine.onRequestResult(result)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun setupCommunicationDeviceApi31(
        manager: AudioManager,
        listener: VoiceLiveAudioSessionListener,
    ) {
        val changeListener =
            AudioManager.OnCommunicationDeviceChangedListener { device ->
                val mapped =
                    device?.let {
                        VoiceAudioDevice(
                            id = it.id,
                            type = it.type,
                            name = it.productName?.toString().orEmpty(),
                        )
                    }
                listener.onCommunicationDeviceChanged(mapped)
            }
        commDeviceListener = changeListener
        runCatching {
            manager.addOnCommunicationDeviceChangedListener(appContext.mainExecutor, changeListener)
        }
        val available = runCatching { manager.availableCommunicationDevices }.getOrDefault(emptyList())
        val mapped =
            available.map {
                VoiceAudioDevice(
                    id = it.id,
                    type = it.type,
                    name = it.productName?.toString().orEmpty(),
                )
            }
        val preferred = selectPreferredCommunicationDevice(mapped)
        val target = preferred?.let { pick -> available.firstOrNull { it.id == pick.id } }
        if (target != null) {
            runCatching { manager.setCommunicationDevice(target) }
        }
    }

    @Synchronized
    override fun release() {
        val manager = audioManager
        if (manager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val listener = commDeviceListener as? AudioManager.OnCommunicationDeviceChangedListener
            if (listener != null) {
                runCatching { manager.removeOnCommunicationDeviceChangedListener(listener) }
            }
            runCatching { manager.clearCommunicationDevice() }
        }
        commDeviceListener = null
        if (manager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { req -> runCatching { manager.abandonAudioFocusRequest(req) } }
        }
        focusRequest = null
        if (manager != null) {
            runCatching { manager.mode = AudioManager.MODE_NORMAL }
        }
        focusState = VoiceAudioFocusState.Idle
        activeListener = null
    }
}

/** 16-bit mono PCM from the mic in 100 ms chunks, with pure-Kotlin AEC and NS when available. */
class AudioRecordMic : VoiceLiveMic {
    // One flag per start, so a quick stop-then-start never leaves the old thread running.
    private var running: AtomicBoolean? = null

    // The caller (VoiceLiveRoute) only starts a call once RECORD_AUDIO is granted.
    @SuppressLint("MissingPermission")
    @Synchronized
    override fun start(
        sampleRate: Int,
        onChunk: (ByteArray) -> Unit,
    ) {
        if (running?.get() == true) return
        val active = AtomicBoolean(true)
        running = active
        Thread({
            val chunkBytes = sampleRate / 10 * 2
            val minBuffer =
                AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            val record =
                runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        max(minBuffer, chunkBytes * 4),
                    )
                }.getOrNull()
            if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
                record?.release()
                active.set(false)
                return@Thread
            }
            val echo =
                if (AcousticEchoCanceler.isAvailable()) {
                    runCatching { AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true } }
                        .getOrNull()
                } else {
                    null
                }
            val noise =
                if (NoiseSuppressor.isAvailable()) {
                    runCatching { NoiseSuppressor.create(record.audioSessionId)?.apply { enabled = true } }
                        .getOrNull()
                } else {
                    null
                }
            try {
                record.startRecording()
                val buffer = ByteArray(chunkBytes)
                while (active.get()) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        onChunk(buffer.copyOf(read))
                    } else if (read < 0) {
                        break
                    }
                }
            } finally {
                runCatching { record.stop() }
                runCatching { echo?.release() }
                runCatching { noise?.release() }
                record.release()
            }
        }, "live-voice-mic").apply { start() }
    }

    @Synchronized
    override fun stop() {
        running?.set(false)
        running = null
    }
}

/** Streams 16-bit mono PCM to an AudioTrack from its own thread, so the socket thread never blocks on audio. */
class AudioTrackSpeaker : VoiceLiveSpeaker {
    /** One AudioTrack, its queue and its writer thread. A new one per start, so a stop-then-start never shares state. */
    private class Player(
        val track: AudioTrack,
    ) {
        val queue = LinkedBlockingQueue<ByteArray>()
        val running = AtomicBoolean(true)

        @Volatile var paused = false
    }

    @Volatile private var player: Player? = null

    @Volatile private var muted = false

    @Volatile private var paused = false

    @Synchronized
    override fun start(sampleRate: Int) {
        if (player != null) return
        val minBuffer =
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        val created =
            runCatching {
                AudioTrack
                    .Builder()
                    .setAudioAttributes(
                        AudioAttributes
                            .Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    ).setAudioFormat(
                        AudioFormat
                            .Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    ).setBufferSizeInBytes(max(minBuffer, sampleRate / 5 * 2))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return
        val next = Player(created).also { it.paused = paused }
        player = next
        created.setVolume(if (muted) 0f else 1f)
        if (!paused) created.play()
        Thread({
            try {
                while (next.running.get()) {
                    val chunk = runCatching { next.queue.take() }.getOrNull() ?: break
                    if (!next.running.get() || chunk.isEmpty() || next.paused) continue
                    if (next.track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        runCatching { next.track.play() }
                    }
                    runCatching { next.track.write(chunk, 0, chunk.size) }
                }
            } finally {
                // Released on the writer thread, so a write never races a release.
                next.track.release()
            }
        }, "live-voice-speaker").apply { start() }
    }

    override fun play(pcm: ByteArray) {
        val current = player?.takeIf { it.running.get() && !it.paused } ?: return
        current.queue.offer(pcm)
    }

    @Synchronized
    override fun flush() {
        val current = player ?: return
        current.queue.clear()
        runCatching {
            current.track.pause()
            current.track.flush()
        }
    }

    @Synchronized
    override fun pause() {
        paused = true
        val current = player ?: return
        current.paused = true
        current.queue.clear()
        runCatching {
            current.track.pause()
            current.track.flush()
        }
    }

    @Synchronized
    override fun resume() {
        paused = false
        val current = player ?: return
        current.paused = false
        runCatching { current.track.play() }
    }

    override fun setMuted(muted: Boolean) {
        this.muted = muted
        player?.let { runCatching { it.track.setVolume(if (muted) 0f else 1f) } }
    }

    @Synchronized
    override fun stop() {
        paused = false
        val current = player ?: return
        player = null
        current.running.set(false)
        current.paused = false
        current.queue.clear()
        current.queue.offer(ByteArray(0))
        runCatching { current.track.pause() }
        runCatching { current.track.flush() }
    }
}

/**
 * Camera2 + ImageReader at a small YUV size. Each frame that the 1 fps gate
 * lets through is turned into an upright JPEG no larger than `maxFrameDim` on
 * its long side, at quality [JPEG_QUALITY].
 */
class Camera2FrameSource(
    private val context: Context,
) : VoiceLiveCamera {
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null

    @Volatile private var lastFrameAt = 0L

    // The caller (VoiceLiveRoute) only turns the camera on once CAMERA is granted.
    @SuppressLint("MissingPermission")
    @Synchronized
    override fun start(
        facing: VoiceLiveCameraFacing,
        maxFrameDim: Int,
        onJpeg: (ByteArray) -> Unit,
    ) {
        stop()
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val wanted =
            if (facing == VoiceLiveCameraFacing.Front) {
                CameraCharacteristics.LENS_FACING_FRONT
            } else {
                CameraCharacteristics.LENS_FACING_BACK
            }
        val cameraId =
            runCatching {
                manager.cameraIdList.firstOrNull {
                    manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == wanted
                } ?: manager.cameraIdList.firstOrNull()
            }.getOrNull() ?: return
        val characteristics = runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull() ?: return
        val sizes =
            characteristics
                .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getOutputSizes(ImageFormat.YUV_420_888)
                ?.toList()
                .orEmpty()
        val size = chooseCaptureSize(sizes, maxFrameDim) ?: return
        val sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val mirror = facing == VoiceLiveCameraFacing.Front

        val handlerThread = HandlerThread("live-voice-camera").apply { start() }
        val cameraHandler = Handler(handlerThread.looper)
        thread = handlerThread
        handler = cameraHandler
        lastFrameAt = 0L

        val imageReader = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, 2)
        reader = imageReader
        imageReader.setOnImageAvailableListener({ r ->
            val image = runCatching { r.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            try {
                val now = SystemClock.elapsedRealtime()
                if (lastFrameAt != 0L && now - lastFrameAt < FRAME_INTERVAL_MS) return@setOnImageAvailableListener
                lastFrameAt = now
                val surfaceRotation =
                    displayManager
                        ?.getDisplay(Display.DEFAULT_DISPLAY)
                        ?.rotation
                        ?: Surface.ROTATION_0
                val displayDegrees = surfaceRotationToDegrees(surfaceRotation)
                val rotation = frameRotationDegrees(sensorOrientation, displayDegrees, facing)
                val jpeg =
                    runCatching { encodeFrame(image, rotation, mirror, maxFrameDim) }.getOrNull()
                        ?: return@setOnImageAvailableListener
                onJpeg(jpeg)
            } finally {
                runCatching { image.close() }
            }
        }, cameraHandler)

        runCatching {
            manager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        synchronized(this@Camera2FrameSource) {
                            if (reader !== imageReader) {
                                camera.close()
                                return
                            }
                            device = camera
                            startSession(camera, imageReader, cameraHandler)
                        }
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                    }

                    override fun onError(
                        camera: CameraDevice,
                        error: Int,
                    ) {
                        camera.close()
                    }
                },
                cameraHandler,
            )
        }
    }

    @Suppress("DEPRECATION") // The List<Surface> overload is the one available back to API 24.
    private fun startSession(camera: CameraDevice, imageReader: ImageReader, cameraHandler: Handler) {
        runCatching {
            camera.createCaptureSession(
                listOf(imageReader.surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(captureSession: CameraCaptureSession) {
                        synchronized(this@Camera2FrameSource) {
                            if (device !== camera) {
                                captureSession.close()
                                return
                            }
                            session = captureSession
                            runCatching {
                                val request =
                                    camera
                                        .createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                                        .apply {
                                            addTarget(imageReader.surface)
                                        }.build()
                                captureSession.setRepeatingRequest(request, null, cameraHandler)
                            }
                        }
                    }

                    override fun onConfigureFailed(captureSession: CameraCaptureSession) {
                        captureSession.close()
                    }
                },
                cameraHandler,
            )
        }
    }

    @Synchronized
    override fun stop() {
        runCatching { session?.close() }
        session = null
        runCatching { device?.close() }
        device = null
        runCatching { reader?.close() }
        reader = null
        thread?.quitSafely()
        thread = null
        handler = null
    }

    companion object {
        const val JPEG_QUALITY = 70
        private const val FRAME_INTERVAL_MS = 1_000L

        /** The largest size that fits [maxFrameDim]; otherwise the smallest, which is then scaled down. */
        fun chooseCaptureSize(
            sizes: List<Size>,
            maxFrameDim: Int,
        ): Size? {
            val fitting = sizes.filter { max(it.width, it.height) <= maxFrameDim }
            return fitting.maxByOrNull { it.width.toLong() * it.height }
                ?: sizes.minByOrNull { it.width.toLong() * it.height }
        }

        /** Scale factor that brings the long side down to [maxFrameDim], never up. */
        fun scaleFor(
            width: Int,
            height: Int,
            maxFrameDim: Int,
        ): Float {
            val longSide = max(width, height)
            return if (longSide <= maxFrameDim) 1f else maxFrameDim.toFloat() / longSide
        }

        /** Maps [Surface] rotation constants (counter-clockwise UI rotation) to degrees. */
        fun surfaceRotationToDegrees(surfaceRotation: Int): Int =
            when (surfaceRotation) {
                Surface.ROTATION_90 -> 90
                Surface.ROTATION_180 -> 180
                Surface.ROTATION_270 -> 270
                else -> 0
            }

        /** Clockwise rotation needed to make a raw Camera2 sensor frame upright for the current display rotation. */
        fun frameRotationDegrees(
            sensorOrientation: Int,
            displayRotationDegrees: Int,
            facing: VoiceLiveCameraFacing,
        ): Int {
            val raw =
                if (facing == VoiceLiveCameraFacing.Front) {
                    sensorOrientation + displayRotationDegrees
                } else {
                    sensorOrientation - displayRotationDegrees
                }
            return ((raw % 360) + 360) % 360
        }

        private fun encodeFrame(
            image: Image,
            rotation: Int,
            mirror: Boolean,
            maxFrameDim: Int,
        ): ByteArray? {
            val nv21 = yuv420ToNv21(image) ?: return null
            val raw = ByteArrayOutputStream()
            val yuv = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
            if (!yuv.compressToJpeg(Rect(0, 0, image.width, image.height), 90, raw)) return null
            val bytes = raw.toByteArray()
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val scale = scaleFor(bitmap.width, bitmap.height, maxFrameDim)
            val matrix =
                Matrix().apply {
                    // Rotate upright first, then scale (and mirror horizontally along the upright X axis).
                    postRotate(rotation.toFloat())
                    postScale(if (mirror) -scale else scale, scale)
                }
            val upright = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (upright !== bitmap) bitmap.recycle()
            val out = ByteArrayOutputStream()
            upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            upright.recycle()
            return out.toByteArray()
        }

        /** YUV_420_888 planes (any row and pixel stride) into one NV21 buffer. */
        private fun yuv420ToNv21(image: Image): ByteArray? {
            if (image.format != ImageFormat.YUV_420_888 || image.planes.size < 3) return null
            val width = image.width
            val height = image.height
            val out = ByteArray(width * height * 3 / 2)
            val y = image.planes[0]
            var pos = 0
            val yBuf = y.buffer
            for (row in 0 until height) {
                val start = row * y.rowStride
                for (col in 0 until width) out[pos++] = yBuf.get(start + col * y.pixelStride)
            }
            val u = image.planes[1]
            val v = image.planes[2]
            val uBuf = u.buffer
            val vBuf = v.buffer
            for (row in 0 until height / 2) {
                for (col in 0 until width / 2) {
                    out[pos++] = vBuf.get(row * v.rowStride + col * v.pixelStride)
                    out[pos++] = uBuf.get(row * u.rowStride + col * u.pixelStride)
                }
            }
            return out
        }
    }
}
