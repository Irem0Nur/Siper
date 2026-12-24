package com.siper.app.notify

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.siper.app.data.LocalStore

object FirebaseBootstrap {
    private const val TAG = "SiperFirebase"

    fun initialize(context: Context, store: LocalStore): Boolean {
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

        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { runCatching { store.saveFcmToken(it) } }
            .addOnFailureListener { Log.e(TAG, "FCM token retrieval failed") }
        return true
    }
}
