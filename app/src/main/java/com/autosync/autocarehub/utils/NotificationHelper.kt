package com.autosync.autocarehub.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.autosync.autocarehub.MainActivity
import com.autosync.autocarehub.R

/**
 * Creates the notification channel and posts reminder notifications.
 * Used by both FcmService (push messages) and ReminderWorker (local fallback).
 */
object NotificationHelper {

    const val EXTRA_REMINDER_ID = "reminderId"

    /** Channels are required on Android 8.0+ (API 26). Safe to call many times. */
    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            context.getString(R.string.notification_channel_id),
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = context.getString(R.string.notification_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Android 13+ needs the POST_NOTIFICATIONS runtime permission. */
    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** True when the user allows notifications both in Android and in AutoCare Hub settings. */
    fun canNotify(context: Context): Boolean =
        PrefsManager(context).notificationsEnabled &&
            hasPermission(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Shows a notification; tapping it opens the reminder (or the app if no ID). */
    fun show(context: Context, title: String, body: String, reminderId: String?) {
        if (!canNotify(context)) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            reminderId?.let { putExtra(EXTRA_REMINDER_ID, it) }
        }
        val notificationId = reminderId?.hashCode() ?: System.currentTimeMillis().toInt()
        val pendingIntent = PendingIntent.getActivity(
            context, notificationId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, context.getString(R.string.notification_channel_id))
            .setSmallIcon(R.drawable.ic_bell)
            .setColor(ContextCompat.getColor(context, R.color.brand_teal))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the call - nothing to show.
        }
    }
}
