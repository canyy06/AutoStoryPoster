package io.github.autostoryposter.share

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.autostoryposter.MainActivity
import io.github.autostoryposter.R

object Notifications {
    const val CHANNEL_SHARE = "share"
    const val CHANNEL_ALERTS = "alerts"

    const val ID_FOREGROUND = 1
    private const val ID_READY = 2
    private const val ID_SUMMARY = 3
    private const val ID_MANUAL = 4

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SHARE, context.getString(R.string.channel_share), NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH)
        )
    }

    private fun title(context: Context, businessName: String): String =
        if (businessName.isBlank()) context.getString(R.string.app_name)
        else context.getString(R.string.notification_title_business, businessName)

    private fun openApp(context: Context, runScheduleId: Long? = null, requestCode: Int = 0): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (runScheduleId != null) {
                action = MainActivity.ACTION_RUN
                putExtra(MainActivity.EXTRA_RUN_SCHEDULE_ID, runScheduleId)
            }
        }
        return PendingIntent.getActivity(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Ongoing notification required by the foreground service while a run is in progress. */
    fun foreground(context: Context, text: String): Notification =
        NotificationCompat.Builder(context, CHANNEL_SHARE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openApp(context))
            .build()

    /** "Stories are ready, tap to share" — tapping runs the same flow in front of the user. */
    fun shareReady(context: Context, scheduleId: Long, businessName: String) = notify(
        context, ID_READY,
        NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title(context, businessName))
            .setContentText(context.getString(R.string.notification_ready))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.notification_ready)))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, scheduleId, requestCode = 1))
            .build()
    )

    fun cancelReady(context: Context) = NotificationManagerCompat.from(context).cancel(ID_READY)

    /** One summary per run: "WhatsApp ✅, Instagram ⚠️ …". */
    fun summary(context: Context, text: String, businessName: String) = notify(
        context, ID_SUMMARY,
        NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title(context, businessName))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
    )

    /** Shown when automation could not finish and the user should post by hand today. */
    fun manualNeeded(context: Context, text: String, businessName: String) = notify(
        context, ID_MANUAL,
        NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title(context, businessName))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
    )

    @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled()
    private fun notify(context: Context, id: Int, n: Notification) {
        val nm = NotificationManagerCompat.from(context)
        if (nm.areNotificationsEnabled()) nm.notify(id, n)
    }
}
