package dev.gemdoctor.c

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

class ForegroundApps(private val context: Context) {
    private val usage = context.getSystemService(UsageStatsManager::class.java)
    private val tracker = ForegroundTracker(setOf("com.whatsapp", "com.whatsapp.w4b"))
    private var readUntil = 0L

    fun chatInFront(): Boolean {
        if (!hasAccess(context)) {
            tracker.clear()
            readUntil = 0L
            return false
        }
        val now = System.currentTimeMillis()
        val from = if (readUntil in 1..now) readUntil - OVERLAP_MS else now - LOOKBACK_MS
        val events = usage.queryEvents(from, now)
        val event = UsageEvents.Event()
        while (events != null && events.getNextEvent(event)) {
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED ->
                    tracker.resume(event.packageName, event.className.orEmpty())
                UsageEvents.Event.ACTIVITY_PAUSED ->
                    tracker.pause(event.packageName, event.className.orEmpty())
                UsageEvents.Event.DEVICE_SHUTDOWN, UsageEvents.Event.DEVICE_STARTUP -> tracker.clear()
            }
        }
        readUntil = now
        return tracker.watchedInFront
    }

    companion object {
        private const val OVERLAP_MS = 10_000L
        private const val LOOKBACK_MS = 12 * 60 * 60 * 1000L

        fun hasAccess(context: Context): Boolean {
            val mode = context.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
            return mode == AppOpsManager.MODE_ALLOWED
        }
    }
}
