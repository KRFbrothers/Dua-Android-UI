package ai.duagenai.design.core.common

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build

/**
 * Records AAC `.m4a` voice notes into cache for chat attachments and `/api/files/transcribe`.
 */
open class AudioNoteRecorder(
    private val cacheDir: java.io.File,
) {
    private var recorder: MediaRecorder? = null
    private var currentFile: java.io.File? = null

    @SuppressLint("MissingPermission")
    @Synchronized
    open fun start(context: Context): Boolean {
        if (recorder != null) return true
        val outFile = java.io.File(cacheDir, "voice_note_${java.util.UUID.randomUUID()}.m4a")
        val instance =
            try {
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
    open fun play(
        source: String,
        onCompleted: () -> Unit,
    ) {
        stop()
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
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
                val shouldNotify =
                    synchronized(this) {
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
                val shouldNotify =
                    synchronized(this) {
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
