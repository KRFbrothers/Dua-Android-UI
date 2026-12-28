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
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.Image
import android.media.ImageReader
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.media.audiofx.AcousticEchoCanceler
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Size
import android.view.Display
import android.view.Surface
import java.io.ByteArrayOutputStream
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/* ============================================================================
 *  Device mic, speaker and camera for Live Voice
 *
 *  Platform APIs only (AudioRecord, AudioTrack, Camera2 + ImageReader): no new
 *  dependency (AGENTS.md 6.10). Camera frames live in memory only: YUV →
 *  JPEG → scaled and rotated Bitmap → JPEG quality 70, never a file.
 * ==========================================================================*/

/** 16-bit mono PCM from the mic in 100 ms chunks, with echo cancelling when the device has it. */
class AudioRecordMic : VoiceLiveMic {
    // One flag per start, so a quick stop-then-start never leaves the old thread running.
    private var running: AtomicBoolean? = null

    // The caller (VoiceLiveRoute) only starts a call once RECORD_AUDIO is granted.
    @SuppressLint("MissingPermission")
    @Synchronized
    override fun start(sampleRate: Int, onChunk: (ByteArray) -> Unit) {
        if (running?.get() == true) return
        val active = AtomicBoolean(true)
        running = active
        Thread({
            val chunkBytes = sampleRate / 10 * 2
            val minBuffer = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val record = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    max(minBuffer, chunkBytes * 4)
                )
            }.getOrNull()
            if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
                record?.release()
                active.set(false)
                return@Thread
            }
            val echo = if (AcousticEchoCanceler.isAvailable()) {
                runCatching { AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true } }.getOrNull()
            } else {
                null
            }
            try {
                record.startRecording()
                val buffer = ByteArray(chunkBytes)
                while (active.get()) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) onChunk(buffer.copyOf(read))
                }
            } finally {
                runCatching { record.stop() }
                record.release()
                echo?.release()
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
    private class Player(val track: AudioTrack) {
        val queue = LinkedBlockingQueue<ByteArray>()
        val running = AtomicBoolean(true)
    }

    @Volatile private var player: Player? = null

    @Volatile private var muted = false

    @Synchronized
    override fun start(sampleRate: Int) {
        if (player != null) return
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val created = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(max(minBuffer, sampleRate / 5 * 2))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return
        val next = Player(created)
        player = next
        created.setVolume(if (muted) 0f else 1f)
        created.play()
        Thread({
            try {
                while (next.running.get()) {
                    val chunk = runCatching { next.queue.take() }.getOrNull() ?: break
                    if (!next.running.get()) break
                    runCatching { next.track.write(chunk, 0, chunk.size) }
                }
            } finally {
                // Released on the writer thread, so a write never races a release.
                next.track.release()
            }
        }, "live-voice-speaker").apply { start() }
    }

    override fun play(pcm: ByteArray) {
        player?.takeIf { it.running.get() }?.queue?.offer(pcm)
    }

    @Synchronized
    override fun flush() {
        val current = player ?: return
        current.queue.clear()
        runCatching {
            current.track.pause()
            current.track.flush()
            current.track.play()
        }
    }

    override fun setMuted(muted: Boolean) {
        this.muted = muted
        player?.let { runCatching { it.track.setVolume(if (muted) 0f else 1f) } }
    }

    @Synchronized
    override fun stop() {
        val current = player ?: return
        player = null
        current.running.set(false)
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
class Camera2FrameSource(private val context: Context) : VoiceLiveCamera {
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null

    @Volatile private var lastFrameAt = 0L

    // The caller (VoiceLiveRoute) only turns the camera on once CAMERA is granted.
    @SuppressLint("MissingPermission")
    @Synchronized
    override fun start(facing: VoiceLiveCameraFacing, maxFrameDim: Int, onJpeg: (ByteArray) -> Unit) {
        stop()
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val wanted = if (facing == VoiceLiveCameraFacing.Front) {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }
        val cameraId = runCatching {
            manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == wanted
            } ?: manager.cameraIdList.firstOrNull()
        }.getOrNull() ?: return
        val characteristics = runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull() ?: return
        val sizes = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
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
                val surfaceRotation = displayManager
                    ?.getDisplay(Display.DEFAULT_DISPLAY)
                    ?.rotation
                    ?: Surface.ROTATION_0
                val displayDegrees = surfaceRotationToDegrees(surfaceRotation)
                val rotation = frameRotationDegrees(sensorOrientation, displayDegrees, facing)
                val jpeg = runCatching { encodeFrame(image, rotation, mirror, maxFrameDim) }.getOrNull()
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

                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close()
                    }
                },
                cameraHandler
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
                                val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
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
                cameraHandler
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
        fun chooseCaptureSize(sizes: List<Size>, maxFrameDim: Int): Size? {
            val fitting = sizes.filter { max(it.width, it.height) <= maxFrameDim }
            return fitting.maxByOrNull { it.width.toLong() * it.height }
                ?: sizes.minByOrNull { it.width.toLong() * it.height }
        }

        /** Scale factor that brings the long side down to [maxFrameDim], never up. */
        fun scaleFor(width: Int, height: Int, maxFrameDim: Int): Float {
            val longSide = max(width, height)
            return if (longSide <= maxFrameDim) 1f else maxFrameDim.toFloat() / longSide
        }

        /** Maps [Surface] rotation constants (counter-clockwise UI rotation) to degrees. */
        fun surfaceRotationToDegrees(surfaceRotation: Int): Int = when (surfaceRotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }

        /** Clockwise rotation needed to make a raw Camera2 sensor frame upright for the current display rotation. */
        fun frameRotationDegrees(
            sensorOrientation: Int,
            displayRotationDegrees: Int,
            facing: VoiceLiveCameraFacing
        ): Int {
            val raw = if (facing == VoiceLiveCameraFacing.Front) {
                sensorOrientation + displayRotationDegrees
            } else {
                sensorOrientation - displayRotationDegrees
            }
            return ((raw % 360) + 360) % 360
        }

        private fun encodeFrame(image: Image, rotation: Int, mirror: Boolean, maxFrameDim: Int): ByteArray? {
            val nv21 = yuv420ToNv21(image) ?: return null
            val raw = ByteArrayOutputStream()
            val yuv = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
            if (!yuv.compressToJpeg(Rect(0, 0, image.width, image.height), 90, raw)) return null
            val bytes = raw.toByteArray()
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val scale = scaleFor(bitmap.width, bitmap.height, maxFrameDim)
            val matrix = Matrix().apply {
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

/**
 * Records AAC `.m4a` voice notes into cache for chat attachments and `/api/files/transcribe`.
 */
open class AudioNoteRecorder(private val cacheDir: java.io.File) {
    private var recorder: MediaRecorder? = null
    private var currentFile: java.io.File? = null

    @SuppressLint("MissingPermission")
    @Synchronized
    open fun start(context: Context): Boolean {
        if (recorder != null) return true
        val outFile = java.io.File(cacheDir, "voice_note_${java.util.UUID.randomUUID()}.m4a")
        val instance = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
        } catch (_: Exception) {
            return false
        }
        return try {
            instance.setAudioSource(MediaRecorder.AudioSource.MIC)
            instance.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            instance.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            instance.setAudioSamplingRate(44_100)
            instance.setAudioEncodingBitRate(96_000)
            instance.setOutputFile(outFile.absolutePath)
            instance.prepare()
            instance.start()
            recorder = instance
            currentFile = outFile
            true
        } catch (_: Exception) {
            runCatching { instance.reset() }
            runCatching { instance.release() }
            runCatching { outFile.delete() }
            false
        }
    }

    @Synchronized
    open fun stop(): Pair<java.io.File, ByteArray>? {
        val active = recorder ?: return null
        val file = currentFile
        recorder = null
        currentFile = null
        return try {
            active.stop()
            active.release()
            if (file != null && file.exists()) {
                val bytes = file.readBytes()
                if (bytes.isNotEmpty()) file to bytes else null
            } else {
                null
            }
        } catch (_: Exception) {
            runCatching { active.release() }
            null
        }
    }

    @Synchronized
    open fun cancel() {
        val active = recorder
        val file = currentFile
        recorder = null
        currentFile = null
        if (active != null) {
            runCatching { active.stop() }
            runCatching { active.release() }
        }
        runCatching { file?.delete() }
    }
}

/** Plays recorded local voice notes or signed HTTPS audio URLs with MediaPlayer. */
open class AudioNotePlayer {
    private var player: MediaPlayer? = null

    @Synchronized
    open fun play(source: String, onCompleted: () -> Unit) {
        stop()
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(source)
            mp.setOnPreparedListener { prepared ->
                synchronized(this) {
                    if (player === prepared) {
                        runCatching { prepared.start() }
                    }
                }
            }
            mp.setOnCompletionListener { completed ->
                val shouldNotify = synchronized(this) {
                    if (player === completed) {
                        stop()
                        true
                    } else {
                        false
                    }
                }
                if (shouldNotify) onCompleted()
            }
            mp.setOnErrorListener { failed, _, _ ->
                val shouldNotify = synchronized(this) {
                    if (player === failed) {
                        stop()
                        true
                    } else {
                        false
                    }
                }
                if (shouldNotify) onCompleted()
                true
            }
            mp.prepareAsync()
        } catch (_: Exception) {
            stop()
            onCompleted()
        }
    }

    @Synchronized
    open fun stop() {
        val mp = player ?: return
        player = null
        runCatching {
            if (mp.isPlaying) mp.stop()
        }
        runCatching { mp.release() }
    }
}
