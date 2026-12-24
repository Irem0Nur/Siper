package com.siper.app.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.siper.app.R
import com.siper.app.data.StoredCall
import com.siper.app.data.PhoneNumbers
import com.siper.app.data.StoredMessage
import com.siper.app.ui.MainActivity

/** Red warning notifications for risky SMS (US-05/06) and calls (US-07). */
object Notifier {
    private const val SMS_CHANNEL = "sms_alerts"
    private const val CALL_CHANNEL = "call_alerts"
    const val SECURITY_CHANNEL = "siper_security_alerts"
    const val EXTRA_MESSAGE_ID = "message_id"
    const val EXTRA_NOTIFICATION_ID = "notification_id"
    private const val WARNING_COLOR = 0xFFB3261E.toInt()

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(SMS_CHANNEL, "Şüpheli SMS uyarıları", NotificationManager.IMPORTANCE_HIGH)
        )
        manager.createNotificationChannel(
            NotificationChannel(CALL_CHANNEL, "Şüpheli arama uyarıları", NotificationManager.IMPORTANCE_HIGH)
        )
        manager.createNotificationChannel(
            NotificationChannel(
                SECURITY_CHANNEL,
                "Siper Güvenlik Uyarıları",
                NotificationManager.IMPORTANCE_HIGH,
            )
        )
    }

    fun clearSecurityPushes(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.activeNotifications
            .filter { it.notification.channelId == SECURITY_CHANNEL }
            .forEach { manager.cancel(it.tag, it.id) }
    }

    fun showSecurityPush(context: Context, notificationId: String?) {
        val key = notificationId?.takeIf { it.isNotBlank() }
            ?: "security-${System.currentTimeMillis()}"
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_NOTIFICATION_ID, key)
        val pending = PendingIntent.getActivity(
            context,
            key.hashCode(),
            open,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(context, SECURITY_CHANNEL)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("Siper Güvenlik Uyarısı")
            .setContentText("Güvenlik uyarınız var. Ayrıntıları Siper üzerinden inceleyebilirsiniz.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Güvenlik uyarınız var. Ayrıntıları Siper üzerinden inceleyebilirsiniz.")
            )
            .setContentIntent(pending)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
        notify(context, key.hashCode(), builder)
    }

    fun showSmsWarning(context: Context, message: StoredMessage) {
        val title = if (message.riskLevel == "HIGH") "⚠ Dolandırıcılık SMS'i!" else "⚠ Şüpheli SMS"
        val dangerousLink = message.links.firstOrNull { it.isDangerous }
        val text = buildString {
            append("Gönderen: ${message.sender}. ")
            if (dangerousLink != null) append("Bağlantıyı açmayın: ${dangerousLink.host}. ")
            append(message.reasons.firstOrNull().orEmpty())
        }
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_MESSAGE_ID, message.id)
        val pending = PendingIntent.getActivity(
            context, message.id.toInt(), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        notify(
            context,
            message.id.toInt(),
            NotificationCompat.Builder(context, SMS_CHANNEL)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pending),
        )
    }

    fun showCallWarning(context: Context, call: StoredCall) {
        val number = PhoneNumbers.pretty(call.number).ifBlank { "Gizli numara" }
        val text = "$number — " + call.reasons.joinToString(" ") +
            " Polis veya savcılık telefonda asla para istemez."
        notify(
            context,
            call.number.ifBlank { "hidden" }.hashCode(),
            NotificationCompat.Builder(context, CALL_CHANNEL)
                .setContentTitle(if (call.riskLevel == "HIGH") "⚠ Dolandırıcı olabilir!" else "⚠ Dikkatli olun")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setTimeoutAfter(60_000),
        )
    }

    private fun notify(context: Context, id: Int, builder: NotificationCompat.Builder) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        builder.setSmallIcon(R.drawable.ic_shield)
            .setColor(WARNING_COLOR)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        try {
            manager.notify(id, builder.build())
        } catch (e: SecurityException) {
            // Notification permission was revoked; nothing else to do.
        }
    }
}
