package com.siper.app.data

import android.content.Context
import com.siper.app.BuildConfig
import org.json.JSONArray
import java.util.UUID

/** Session and scanned messages, kept in SharedPreferences on the phone. */
class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("siper", Context.MODE_PRIVATE)

    private val secure = runCatching { SecurePreferences(prefs) }.getOrNull()
    val unavailable get() = secure == null
    private fun vault() = secure ?: throw StorageFailure()

    var serverUrl: String
        get() = if (BuildConfig.DEBUG) prefs.getString(KEY_SERVER, DEFAULT_SERVER) ?: DEFAULT_SERVER
                else DEFAULT_SERVER
        set(value) {
            if (BuildConfig.DEBUG) prefs.edit().putString(KEY_SERVER, value.trim().trimEnd('/')).apply()
        }

    val token get() = secure?.get(KEY_TOKEN)
    val subscriberName get() = secure?.get(KEY_NAME).orEmpty()
    val phoneNumber get() = secure?.get(KEY_PHONE).orEmpty()
    val setupComplete get() = secure?.get(KEY_SETUP).toBoolean()

    fun saveSubscriber(subscriber: Subscriber, session: String) {
        if (session.isBlank()) throw ApiException("Oturum açılamadı.")
        vault().update(mapOf(
            KEY_TOKEN to session, KEY_NAME to subscriber.name,
            KEY_PHONE to subscriber.phoneNumber, KEY_SETUP to subscriber.setupComplete.toString(),
        ))
    }

    val deviceId: String
        @Synchronized get() = vault()[KEY_DEVICE_ID] ?: UUID.randomUUID().toString().also {
            vault().update(mapOf(KEY_DEVICE_ID to it))
        }

    val fcmToken get() = secure?.get(KEY_FCM_TOKEN)
    @Synchronized fun saveFcmToken(value: String) {
        if (token != null) vault().update(mapOf(KEY_FCM_TOKEN to value))
    }

    @Synchronized
    fun messages(): List<StoredMessage> {
        val raw = secure?.get(KEY_MESSAGES) ?: return emptyList()
        return runCatching { JSONArray(raw).objects().map(StoredMessage::fromJson) }.getOrDefault(emptyList())
    }

    /** Adds a message, keeps the list newest first and keeps the newest [MAX_MESSAGES]. */
    @Synchronized
    fun addMessage(message: StoredMessage): List<StoredMessage> {
        val updated = (listOf(message) + messages())
            .sortedByDescending { it.receivedAt }
            .take(MAX_MESSAGES)
        vault().update(mapOf(KEY_MESSAGES to JSONArray(updated.map { it.toJson() }).toString()))
        return updated
    }

    @Synchronized
    fun calls(): List<StoredCall> {
        val raw = secure?.get(KEY_CALLS) ?: return emptyList()
        return runCatching { JSONArray(raw).objects().map(StoredCall::fromJson) }.getOrDefault(emptyList())
    }

    /** Adds a checked call, newest first, keeping the newest [MAX_CALLS]. */
    @Synchronized
    fun addCall(call: StoredCall): List<StoredCall> {
        val updated = (listOf(call) + calls()).sortedByDescending { it.receivedAt }.take(MAX_CALLS)
        vault().update(mapOf(KEY_CALLS to JSONArray(updated.map { it.toJson() }).toString()))
        return updated
    }

    @Synchronized fun clearSession() = vault().clear()

    companion object {
        const val DEFAULT_SERVER = BuildConfig.SERVER_URL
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
