package com.siper.app.notify

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.siper.app.data.SiperRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object FirebaseBootstrap {
    private const val TAG = "SiperFirebase"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun initialize(context: Context, repository: SiperRepository): Boolean {
        if (FirebaseApp.getApps(context).isEmpty()) {
            val app = try {
                FirebaseApp.initializeApp(context)
            } catch (e: IllegalStateException) {
                Log.e(TAG, "Firebase configuration is unavailable")
                return false
            }
            if (app == null) {
                Log.e(TAG, "Firebase configuration is unavailable")
                return false
            }
        }

        refreshToken(repository)
        return true
    }

    // Called after login and when the app resumes; failed registration is retried.
    fun refreshToken(repository: SiperRepository) {
        if (!com.siper.app.BuildConfig.DEBUG || !repository.isLoggedIn) return
        val messaging = runCatching { FirebaseMessaging.getInstance() }.getOrNull() ?: return
        messaging.token
            .addOnSuccessListener { registerToken(repository, it) }
            .addOnFailureListener { Log.w(TAG, "FCM token retrieval failed") }
    }

    fun registerToken(repository: SiperRepository, token: String) {
        if (!com.siper.app.BuildConfig.DEBUG || !repository.isLoggedIn) return
        scope.launch {
            try {
                repository.registerDeviceIfEnabled(token)
                Log.d(TAG, "Device registration request completed")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Never log a token, phone number or HTTP response.
                Log.w(TAG, "Device registration failed: " + e.javaClass.simpleName)
            }
        }
    }
}
