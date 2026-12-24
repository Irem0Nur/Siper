package com.siper.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.siper.app.SiperApp
import com.siper.app.notify.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * US-05: Android calls this for every incoming SMS. The text is sent to the
 * Siper server; if it is risky, a red warning notification is shown.
 * Siper never blocks or deletes the SMS: it only warns.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (parts.isNullOrEmpty()) return
        val sender = parts[0].displayOriginatingAddress ?: parts[0].originatingAddress ?: "Bilinmeyen"
        // Long SMS arrive in several parts; join them back together.
        val body = parts.joinToString("") { it.displayMessageBody.orEmpty() }
        if (body.isBlank()) return

        val app = context.applicationContext as SiperApp
        if (!app.repository.isLoggedIn) return

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val message = app.repository.analyzeIncoming(sender, body, System.currentTimeMillis())
                if (message != null && message.isWarning) Notifier.showSmsWarning(app, message)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // Leave failed messages eligible for the next inbox scan.
            } finally {
                pending.finish()
            }
        }
    }
}
