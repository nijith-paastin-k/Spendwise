package com.example.spendwise.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.spendwise.MainActivity
import com.example.spendwise.R
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.core.navigation.SpendwiseLaunchExtras
import com.example.spendwise.domain.notifications.NotificationMessage

object SpendwiseSystemNotifier {
    const val CHANNEL_ID_EMI_REMINDERS = "spendwise_emi_reminders"
    const val CHANNEL_ID_BUDGET_ALERTS = "spendwise_budget_alerts"
    const val CHANNEL_ID_BILLS_DUE = "spendwise_bills_due"
    const val CHANNEL_ID_WEEKLY_DIGEST = "spendwise_weekly_digest"
    const val EXTRA_OPEN_NOTIFICATIONS = "com.example.spendwise.extra.OPEN_NOTIFICATIONS"

    private const val ACTION_OPEN_NOTIFICATION = "com.example.spendwise.action.OPEN_NOTIFICATION"
    private const val TAG = "SPENDWISE NOTIFIER"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_ID_EMI_REMINDERS,
                context.getString(R.string.notification_channel_emi_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_emi_desc)
            },
            NotificationChannel(
                CHANNEL_ID_BUDGET_ALERTS,
                context.getString(R.string.notification_channel_budget_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_budget_desc)
            },
            NotificationChannel(
                CHANNEL_ID_BILLS_DUE,
                context.getString(R.string.notification_channel_bills_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_bills_desc)
            },
            NotificationChannel(
                CHANNEL_ID_WEEKLY_DIGEST,
                context.getString(R.string.notification_channel_digest_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.notification_channel_digest_desc)
            },
        )
        manager.createNotificationChannels(channels)
    }

    fun channelIdFor(messageId: String): String = when {
        messageId.startsWith("budget_alert_") -> CHANNEL_ID_BUDGET_ALERTS
        messageId.startsWith("emi_") -> CHANNEL_ID_EMI_REMINDERS
        messageId.startsWith("bill_") -> CHANNEL_ID_BILLS_DUE
        messageId.startsWith("digest_") -> CHANNEL_ID_WEEKLY_DIGEST
        else -> CHANNEL_ID_EMI_REMINDERS
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    fun postNotification(context: Context, message: NotificationMessage) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val channelId = channelIdFor(message.id)
        val priority = when (channelId) {
            CHANNEL_ID_BUDGET_ALERTS -> NotificationCompat.PRIORITY_HIGH
            CHANNEL_ID_WEEKLY_DIGEST -> NotificationCompat.PRIORITY_LOW
            else -> NotificationCompat.PRIORITY_DEFAULT
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_NOTIFICATION
            data = "spendwise://notification/${Uri.encode(message.id)}".toUri()
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            when {
                message.id.startsWith("budget_alert_") ->
                    putExtra(SpendwiseLaunchExtras.EXTRA_OPEN_ANALYSIS, true)
                message.id.startsWith("emi_") ->
                    putExtra(SpendwiseLaunchExtras.EXTRA_OPEN_EMIS, true)
                else ->
                    putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            message.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(message.id.hashCode(), notification)
        } catch (securityException: SecurityException) {
            AppLog.e(TAG, "postNotification :: Notification permission denied", securityException)
        }
    }
}
