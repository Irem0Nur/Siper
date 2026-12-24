package com.siper.app.notify

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.siper.app.SiperApp
import com.siper.app.data.FcmSecurityPayload
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class SiperFirebaseMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val payload = FcmSecurityPayload.fromData(message.data) ?: return
        val id = payload.notificationId?.toLongOrNull()?.takeIf { it > 0 } ?: return
        val app = application as SiperApp
        val repository = app.repository
        val owner = repository.store.token ?: return
        // This is a worker callback. Keep the verification request short and do
        // not show anything for an expired or unrelated account.
        try {
            runBlocking {
                repository.notificationDetails(id, owner)
                repository.withCurrentSession(owner) {
                    Notifier.showSecurityPush(app, id.toString())
                }
            }
        } catch (_: CancellationException) {
            // Account changed.
        } catch (e: Exception) {
            Log.w("SiperFirebase", "Security alert could not be verified")
        }
    }

    override fun onNewToken(token: String) {
        val app = application as SiperApp
        FirebaseBootstrap.registerToken(app.repository, token)
    }
}
