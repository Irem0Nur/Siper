package com.siper.app.notify

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.siper.app.SiperApp
import com.siper.app.data.FcmSecurityPayload
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SiperFirebaseMessagingService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(message: RemoteMessage) {
        val payload = FcmSecurityPayload.fromData(message.data) ?: return
        val app = application as SiperApp
        if (!app.repository.isLoggedIn) return
        Notifier.showSecurityPush(
            context = app,
            notificationId = payload.notificationId ?: message.messageId,
        )
    }

    override fun onNewToken(token: String) {
        val app = application as SiperApp
        runCatching { app.repository.store.saveFcmToken(token) }
        scope.launch {
            app.repository.registerDeviceIfEnabled()
        }
    }
}
