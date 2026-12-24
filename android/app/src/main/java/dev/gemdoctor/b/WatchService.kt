package dev.gemdoctor.b

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import dev.gemdoctor.R
import dev.gemdoctor.core.Alerts
import dev.gemdoctor.core.AudioDecoder
import dev.gemdoctor.core.Detector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WatchService : Service() {
    private var session: Session? = null
    private lateinit var settings: WatchSettings

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        settings = WatchSettings(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, statusNotification())
        if (intent?.action == ACTION_STOP) settings.enabled = false
        val folder = settings.folder
        if (!settings.enabled || folder == null || !settings.hasAccess()) {
            stopSelf()
            return START_NOT_STICKY
        }
        session?.close()
        session = Session(folder)
        isRunning = true
        onStateChange?.invoke()
        return START_STICKY
    }

    override fun onDestroy() {
        session?.close()
        session = null
        isRunning = false
        onStateChange?.invoke()
        super.onDestroy()
    }

    private inner class Session(folder: Uri) {
        private val thread = HandlerThread("folder-watch").apply { start() }
        private val handler = Handler(thread.looper)
        private val arrivals = Arrivals(settings.since, settings.done)
        private val scanner = FolderScanner(contentResolver, folder, handler) { schedule(CHANGE_DELAY_MS) }
        private val tick = Runnable { runTick() }
        private var lastFullScan: Long? = null

        @Volatile
        private var closed = false

        init {
            schedule(0)
        }

        fun close() {
            closed = true
            handler.removeCallbacksAndMessages(null)
            handler.post { scanner.close() }
            thread.quitSafely()
        }

        private fun schedule(delay: Long) {
            if (closed) return
            handler.removeCallbacks(tick)
            handler.postDelayed(tick, delay)
        }

        private fun runTick() {
            if (closed) return
            val now = SystemClock.elapsedRealtime()
            val full = lastFullScan.let { it == null || now - it >= FULL_SCAN_MS }
            try {
                scanner.scan(full) { arrivals.offer(it, now) }
            } catch (error: SecurityException) {
                loseAccess()
                return
            } catch (error: Exception) {
                schedule(IDLE_SCREEN_OFF_MS)
                return
            }
            if (full) lastFullScan = now
            analyseDue()
            schedule(nextDelay())
        }

        private fun analyseDue() {
            for (file in arrivals.due(SystemClock.elapsedRealtime())) {
                if (closed) return
                val latest = scanner.stat(file)
                val now = SystemClock.elapsedRealtime()
                when {
                    latest == null -> arrivals.forget(file.id)
                    latest.size != file.size || latest.modified != file.modified -> arrivals.offer(latest, now)
                    latest.size == 0L -> arrivals.fail(latest, now)
                    else -> analyse(latest)
                }
            }
        }

        private fun analyse(file: MediaFile) {
            val pcm = AudioDecoder.decode(this@WatchService, scanner.uri(file.id))
            val match = pcm?.let { runCatching { Detector.isGemidao(it) }.getOrNull() }
            if (closed) return
            if (match == null) {
                arrivals.fail(file, SystemClock.elapsedRealtime())
                return
            }
            arrivals.complete(file)
            settings.done = arrivals.done
            if (match) warn(file)
        }

        private fun nextDelay(): Long = when {
            arrivals.isWaiting -> Arrivals.SETTLE_MS
            getSystemService(PowerManager::class.java).isInteractive -> IDLE_SCREEN_ON_MS
            else -> IDLE_SCREEN_OFF_MS
        }
    }

    private fun warn(file: MediaFile) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(file.modified))
        Alerts.warn(this, "Gemidão no WhatsApp ($time)", "Não toque em ${file.name} (${file.folder})")
    }

    private fun loseAccess() {
        settings.enabled = false
        Alerts.warn(this, "Proteção desligada", "O acesso à pasta do WhatsApp foi perdido. Escolha a pasta de novo.")
        stopSelf()
    }

    private fun statusNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, FolderActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, WatchService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val action = Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_muted), "Desligar", stop)
        return Alerts.status(this, "Vigiando os arquivos recebidos no WhatsApp")
            .setContentIntent(open)
            .addAction(action.build())
            .build()
    }

    companion object {
        private const val ACTION_STOP = "dev.gemdoctor.b.STOP"
        private const val NOTIFICATION_ID = 2001
        private const val CHANGE_DELAY_MS = 150L
        private const val IDLE_SCREEN_ON_MS = 3_000L
        private const val IDLE_SCREEN_OFF_MS = 15_000L
        private const val FULL_SCAN_MS = 60_000L

        var isRunning = false
            private set

        var onStateChange: (() -> Unit)? = null

        fun start(context: Context) {
            WatchSettings(context).beginSession()
            context.startForegroundService(Intent(context, WatchService::class.java))
        }

        fun stop(context: Context) {
            WatchSettings(context).enabled = false
            context.stopService(Intent(context, WatchService::class.java))
        }
    }
}
