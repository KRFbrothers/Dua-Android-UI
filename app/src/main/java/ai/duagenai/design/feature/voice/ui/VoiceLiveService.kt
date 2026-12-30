package ai.duagenai.design.feature.voice.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.notifications.DuaNotificationManager
import ai.duagenai.design.nav.MainActivity
import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Foreground service keeping an active Voice Live session alive under
 * Android 14–17 while-in-use (WIU) foreground service rules.
 *
 * Uses `microphone|mediaPlayback` types matching `AndroidManifest.xml` and
 * must be started directly from a foreground user action while `RECORD_AUDIO`
 * is granted.
 */
class VoiceLiveService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                onStopRequested?.invoke()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }

            ACTION_UPDATE_PAUSED -> {
                if (isRunning) {
                    val paused = intent.getBooleanExtra(EXTRA_PAUSED, false)
                    notifySafely(buildNotification(paused))
                }
                return START_NOT_STICKY
            }

            else -> {
                if (!hasRecordAudioPermission(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                ensureChannel(this)
                val notification = buildNotification(paused = false)
                val started =
                    runCatching {
                        ServiceCompat.startForeground(
                            this,
                            NOTIFICATION_ID,
                            notification,
                            foregroundServiceTypesForSdk(Build.VERSION.SDK_INT),
                        )
                    }.isSuccess
                if (!started) {
                    isRunning = false
                    stopSelf()
                    return START_NOT_STICKY
                }
                isRunning = true
                return START_NOT_STICKY
            }
        }
    }

    override fun onDestroy() {
        isRunning = false
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        super.onDestroy()
    }

    private fun stopForegroundAndSelf() {
        isRunning = false
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    private fun buildNotification(paused: Boolean): Notification {
        val openIntent =
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        val contentPendingIntent =
            PendingIntent.getActivity(
                this,
                NOTIFICATION_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val stopIntent = Intent(this, VoiceLiveService::class.java).setAction(ACTION_STOP)
        val stopPendingIntent =
            PendingIntent.getService(
                this,
                NOTIFICATION_ID + 1,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val bodyRes =
            if (paused) {
                R.string.voice_live_notif_paused_text
            } else {
                R.string.voice_live_notif_text
            }
        return NotificationCompat
            .Builder(this, CHANNEL_VOICE_LIVE)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(DuaNotificationManager.brandAccentColor(this))
            .setContentTitle(getString(R.string.voice_live_notif_title))
            .setContentText(getString(bodyRes))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(contentPendingIntent)
            .addAction(0, getString(R.string.voice_live_notif_stop), stopPendingIntent)
            .build()
    }

    private fun notifySafely(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(NOTIFICATION_ID, notification) }
    }

    companion object {
        const val CHANNEL_VOICE_LIVE = "dua_voice_live"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "ai.duagenai.design.action.VOICE_LIVE_START"
        const val ACTION_UPDATE_PAUSED = "ai.duagenai.design.action.VOICE_LIVE_UPDATE_PAUSED"
        const val ACTION_STOP = "ai.duagenai.design.action.VOICE_LIVE_STOP"
        const val EXTRA_PAUSED = "extra_paused"

        @Volatile var isRunning: Boolean = false

        @Volatile var onStopRequested: (() -> Unit)? = null

        /**
         * Matching `ServiceCompat.startForeground` flags for the manifest service type.
         * Callers pass `Build.VERSION.SDK_INT`; branches guard API 30 and 29.
         */
        @SuppressLint("InlinedApi")
        internal fun foregroundServiceTypesForSdk(sdkInt: Int): Int =
            when {
                sdkInt >= Build.VERSION_CODES.R -> {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                }

                sdkInt >= Build.VERSION_CODES.Q -> {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                }

                else -> {
                    0
                }
            }

        private fun hasRecordAudioPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED

        internal fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val channel =
                NotificationChannel(
                    CHANNEL_VOICE_LIVE,
                    context.getString(R.string.voice_live_notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = context.getString(R.string.voice_live_notif_channel_desc)
                    setShowBadge(false)
                }
            nm.createNotificationChannel(channel)
        }

        /** Starts the FGS only from a foreground user action when `RECORD_AUDIO` is granted. */
        fun start(context: Context): Boolean {
            if (!hasRecordAudioPermission(context)) return false
            val intent = Intent(context, VoiceLiveService::class.java).setAction(ACTION_START)
            return runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.isSuccess
        }

        /** Updates the ongoing notification text when audio is paused or resumed. */
        fun updatePaused(
            context: Context,
            paused: Boolean,
        ) {
            if (!isRunning) return
            val intent =
                Intent(context, VoiceLiveService::class.java)
                    .setAction(ACTION_UPDATE_PAUSED)
                    .putExtra(EXTRA_PAUSED, paused)
            runCatching { context.startService(intent) }
        }

        /** Stops the running FGS cleanly without calling `startForegroundService`. */
        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, VoiceLiveService::class.java))
            }
        }
    }
}
