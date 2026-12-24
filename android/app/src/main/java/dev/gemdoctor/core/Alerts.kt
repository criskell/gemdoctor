package dev.gemdoctor.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import dev.gemdoctor.R

object Alerts {
    private const val ALERT = "alert"
    private const val STATUS = "status"

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)

    private fun createChannels(context: Context) {
        manager(context).createNotificationChannel(
            NotificationChannel(ALERT, "Gemidão detectado", NotificationManager.IMPORTANCE_HIGH),
        )
        manager(context).createNotificationChannel(
            NotificationChannel(STATUS, "Proteção ligada", NotificationManager.IMPORTANCE_LOW),
        )
    }

    fun warn(context: Context, title: String, text: String) {
        createChannels(context)
        val notification = Notification.Builder(context, ALERT)
            .setSmallIcon(R.drawable.ic_muted)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        manager(context).notify(title.hashCode(), notification)
    }

    fun status(context: Context, text: String): Notification.Builder {
        createChannels(context)
        return Notification.Builder(context, STATUS)
            .setSmallIcon(R.drawable.ic_muted)
            .setContentTitle("GemDoctor")
            .setContentText(text)
            .setOngoing(true)
    }
}
