package dev.gemdoctor.c

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import dev.gemdoctor.core.Alerts

class QuietService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val tick = Runnable { update() }
    private lateinit var prefs: QuietPrefs
    private lateinit var audio: AudioManager
    private lateinit var output: MediaOutput
    private lateinit var apps: ForegroundApps
    private lateinit var power: PowerManager
    private var state = QuietState()
    private var releasedUntil = 0L
    private var shownText: String? = null
    private var finished = false

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) releasedUntil = 0L
            update()
        }
    }

    private val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = updateAfterRouting()

        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = updateAfterRouting()
    }

    override fun onCreate() {
        super.onCreate()
        prefs = QuietPrefs(this)
        audio = getSystemService(AudioManager::class.java)
        output = MediaOutput(audio)
        apps = ForegroundApps(this)
        power = getSystemService(PowerManager::class.java)
        state = QuietState(prefs.saved)
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
        filter.addAction(Intent.ACTION_SCREEN_OFF)
        registerReceiver(screen, filter)
        audio.registerAudioDeviceCallback(devices, handler)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        finished = false
        val text = statusText()
        shownText = text
        startForeground(NOTIFICATION_ID, notification(text))
        if (intent?.action == ACTION_LISTEN) {
            releasedUntil = SystemClock.elapsedRealtime() + RELEASE_MS
        }
        update()
        return if (finished) START_NOT_STICKY else START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        unregisterReceiver(screen)
        audio.unregisterAudioDeviceCallback(devices)
        apply(currentInput().copy(enabled = false))
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateAfterRouting() {
        update()
        handler.postDelayed({ update() }, ROUTING_MS)
    }

    private fun update() {
        if (finished) return
        handler.removeCallbacks(tick)
        apply(currentInput())
        if (!prefs.enabled && state.saved == null) {
            finished = true
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        refreshNotification()
        if (power.isInteractive) handler.postDelayed(tick, POLL_MS)
    }

    private fun currentInput(): QuietInput {
        val enabled = prefs.enabled
        val screenOn = power.isInteractive
        return QuietInput(
            volume = output.volume,
            enabled = enabled,
            screenOn = screenOn,
            chatInFront = enabled && screenOn && apps.chatInFront(),
            headphones = output.headphones(),
            released = SystemClock.elapsedRealtime() < releasedUntil,
        )
    }

    private fun apply(input: QuietInput) {
        val step = quietStep(state, input)
        if (step.state.saved != null) prefs.saved = step.state.saved
        step.setVolume?.let { output.volume = it }
        if (step.state.saved == null) prefs.saved = null
        state = step.state
    }

    private fun statusText(): String = when {
        !prefs.enabled -> "O volume volta quando o fone for desconectado"
        !ForegroundApps.hasAccess(this) -> "Falta permitir o acesso ao uso"
        state.muting -> "WhatsApp aberto: mídia no mudo"
        else -> "Vigiando o WhatsApp"
    }

    private fun refreshNotification() {
        val text = statusText()
        if (text == shownText) return
        shownText = text
        getSystemService(android.app.NotificationManager::class.java)
            .notify(NOTIFICATION_ID, notification(text))
    }

    private fun notification(text: String): Notification {
        val listen = PendingIntent.getService(
            this,
            0,
            Intent(this, QuietService::class.java).setAction(ACTION_LISTEN),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, QuietActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Alerts.status(this, text)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
        if (prefs.enabled) {
            builder.addAction(Notification.Action.Builder(null, "Ouvir", listen).build())
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return builder.build()
    }

    companion object {
        private const val ACTION_LISTEN = "dev.gemdoctor.c.LISTEN"
        private const val NOTIFICATION_ID = 3001
        private const val POLL_MS = 500L
        private const val ROUTING_MS = 1_000L
        private const val RELEASE_MS = 20_000L

        fun sync(context: Context) {
            context.startForegroundService(Intent(context, QuietService::class.java))
        }
    }
}
