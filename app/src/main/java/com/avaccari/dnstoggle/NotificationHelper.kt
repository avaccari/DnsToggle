package com.avaccari.dnstoggle

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object NotificationHelper {

    private const val CHANNEL_ID = "dns_status"
    const val NOTIFICATION_ID = 1

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun update(context: Context) {
        val nm = NotificationManagerCompat.from(context)
        val active = DnsController.isCustomDnsActive(context)

        if (!active) {
            nm.cancel(NOTIFICATION_ID)
            return
        }

        if (!nm.areNotificationsEnabled()) return

        val specifier = DnsController.currentSpecifier(context)

        val contentIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, ToggleReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_dns_active)
            .setColor(0xFF4CAF50.toInt())
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.dns_status_label, specifier))
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(contentIntent)
            .addAction(0, context.getString(R.string.action_toggle), toggleIntent)
            .build()

        nm.notify(NOTIFICATION_ID, notification)
    }
}
