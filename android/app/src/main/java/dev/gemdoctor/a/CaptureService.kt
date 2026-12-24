package dev.gemdoctor.a

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import dev.gemdoctor.R
import dev.gemdoctor.core.Alerts

class CaptureService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val volume = VolumeMemory()
    private val restoreLater = Runnable { restore() }
    private var projection: MediaProjection? = null
    private var listener: PlaybackListener? = null
    private var ignoreUntil = 0L
    private var muted = false

    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() = stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> if (listener == null) start(intent)
            ACTION_RESTORE -> {
                ignoreUntil = SystemClock.elapsedRealtime() + MANUAL_PAUSE_MILLIS
                restore()
                if (listener == null) stopSelf()
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        listener?.stop()
        listener = null
        restore()
        projection?.unregisterCallback(projectionCallback)
        projection?.stop()
        projection = null
        running = false
        onChange?.invoke()
        super.onDestroy()
    }

    private fun start(intent: Intent) {
        runCatching {
            startForeground(STATUS_ID, status(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            val consent = checkNotNull(intent.getParcelableExtra<Intent>(EXTRA_DATA))
            val code = intent.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED)
            val granted = checkNotNull(
                getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, consent),
            )
            projection = granted
            granted.registerCallback(projectionCallback, main)
            listener = PlaybackListener(
                granted,
                onDetected = { main.post { silence() } },
                onFailure = { main.post { fail() } },
            ).also { it.start() }
            running = true
            onChange?.invoke()
        }.onFailure { fail() }
    }

    private fun fail() {
        Toast.makeText(this, "Não foi possível ouvir o áudio do aparelho.", Toast.LENGTH_LONG).show()
        stopSelf()
    }

    private fun silence() {
        if (listener == null || SystemClock.elapsedRealtime() < ignoreUntil) return
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        volume.remember(current)
        if (current > 0) audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
        if (!muted) warn()
        muted = true
        main.removeCallbacks(restoreLater)
        main.postDelayed(restoreLater, RESTORE_MILLIS)
    }

    private fun restore() {
        main.removeCallbacks(restoreLater)
        muted = false
        volume.take(audio.getStreamVolume(AudioManager.STREAM_MUSIC))?.let {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0)
        }
        notifications.cancel(WARNING_ID)
    }

    private fun warn() {
        if (volume.saved == null) {
            Alerts.warn(this, "Gemidão detectado", "Não toque esse áudio de novo perto de ninguém.")
            return
        }
        notifications.createNotificationChannel(
            NotificationChannel(WARNING_CHANNEL, "Volume cortado", NotificationManager.IMPORTANCE_HIGH),
        )
        val notification = Notification.Builder(this, WARNING_CHANNEL)
            .setSmallIcon(R.drawable.ic_muted)
            .setContentTitle("Gemidão detectado")
            .setContentText("Zerei o volume de mídia. Ele volta em alguns segundos.")
            .addAction(action("Restaurar volume", ACTION_RESTORE))
            .build()
        notifications.notify(WARNING_ID, notification)
    }

    private fun status(): Notification =
        Alerts.status(this, "Ouvindo o que toca no celular")
            .addAction(action("Desligar", ACTION_STOP))
            .build()

    private fun action(label: String, name: String): Notification.Action {
        val pending = PendingIntent.getService(
            this,
            0,
            Intent(this, CaptureService::class.java).setAction(name),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(null, label, pending).build()
    }

    companion object {
        private const val ACTION_START = "dev.gemdoctor.a.START"
        private const val ACTION_STOP = "dev.gemdoctor.a.STOP"
        private const val ACTION_RESTORE = "dev.gemdoctor.a.RESTORE"
        private const val EXTRA_CODE = "code"
        private const val EXTRA_DATA = "data"
        private const val WARNING_CHANNEL = "capture_warning"
        private const val STATUS_ID = 101
        private const val WARNING_ID = 102
        private const val RESTORE_MILLIS = 4_000L
        private const val MANUAL_PAUSE_MILLIS = 10_000L

        var running = false
            private set

        var onChange: (() -> Unit)? = null

        fun start(context: Context, code: Int, data: Intent) {
            context.startForegroundService(
                Intent(context, CaptureService::class.java)
                    .setAction(ACTION_START)
                    .putExtra(EXTRA_CODE, code)
                    .putExtra(EXTRA_DATA, data),
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CaptureService::class.java))
        }
    }
}
