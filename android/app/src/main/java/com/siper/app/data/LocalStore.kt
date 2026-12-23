package com.siper.app.data

import android.content.Context
import org.json.JSONArray
import java.util.UUID

/** Session and scanned messages, kept in SharedPreferences on the phone. */
class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("siper", Context.MODE_PRIVATE)

    var serverUrl: String
        get() = prefs.getString(KEY_SERVER, DEFAULT_SERVER) ?: DEFAULT_SERVER
        set(value) = prefs.edit().putString(KEY_SERVER, value.trim().trimEnd('/')).apply()

    var token: String?
        get() = prefs.getString(KEY_TOKEN, null)
        set(value) = prefs.edit().putString(KEY_TOKEN, value).apply()

    var subscriberName: String
        get() = prefs.getString(KEY_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_NAME, value).apply()

    var phoneNumber: String
        get() = prefs.getString(KEY_PHONE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_PHONE, value).apply()

    var setupComplete: Boolean
        get() = prefs.getBoolean(KEY_SETUP, false)
        set(value) = prefs.edit().putBoolean(KEY_SETUP, value).apply()

    var deviceId: String
        get() {
            val current = prefs.getString(KEY_DEVICE_ID, null)
            if (!current.isNullOrBlank()) return current
            val generated = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
            return generated
        }
        set(value) = prefs.edit().putString(KEY_DEVICE_ID, value).apply()

    var fcmToken: String?
        get() = prefs.getString(KEY_FCM_TOKEN, null)
        set(value) = prefs.edit().putString(KEY_FCM_TOKEN, value).apply()

    @Synchronized
    fun messages(): List<StoredMessage> {
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return emptyList()
        return runCatching { JSONArray(raw).objects().map(StoredMessage::fromJson) }.getOrDefault(emptyList())
    }

    /** Adds a message, keeps the list newest first and keeps the newest [MAX_MESSAGES]. */
    @Synchronized
    fun addMessage(message: StoredMessage): List<StoredMessage> {
        val updated = (listOf(message) + messages())
            .sortedByDescending { it.receivedAt }
            .take(MAX_MESSAGES)
        prefs.edit().putString(KEY_MESSAGES, JSONArray(updated.map { it.toJson() }).toString()).apply()
        return updated
    }

    @Synchronized
    fun calls(): List<StoredCall> {
        val raw = prefs.getString(KEY_CALLS, null) ?: return emptyList()
        return runCatching { JSONArray(raw).objects().map(StoredCall::fromJson) }.getOrDefault(emptyList())
    }

    /** Adds a checked call, newest first, keeping the newest [MAX_CALLS]. */
    @Synchronized
    fun addCall(call: StoredCall): List<StoredCall> {
        val updated = (listOf(call) + calls()).sortedByDescending { it.receivedAt }.take(MAX_CALLS)
        prefs.edit().putString(KEY_CALLS, JSONArray(updated.map { it.toJson() }).toString()).apply()
        return updated
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_TOKEN).remove(KEY_NAME).remove(KEY_PHONE).remove(KEY_SETUP).remove(KEY_MESSAGES).remove(KEY_CALLS)
            .apply()
    }

    companion object {
        /** The Android emulator reaches the computer's localhost at 10.0.2.2. */
        const val DEFAULT_SERVER = "http://10.0.2.2:8000"
        private const val MAX_MESSAGES = 100
        private const val KEY_SERVER = "server_url"
        private const val KEY_TOKEN = "token"
        private const val KEY_NAME = "name"
        private const val KEY_PHONE = "phone"
        private const val KEY_SETUP = "setup_complete"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_FCM_TOKEN = "fcm_token"
        private const val KEY_MESSAGES = "messages"
        private const val MAX_CALLS = 50
        private const val KEY_CALLS = "calls"
    }
}
