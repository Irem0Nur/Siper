package com.siper.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.siper.app.notify.Notifier
import com.siper.app.sms.SmsInbox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Single entry point the UI, the SMS receiver and the call screening service use. */
class SiperRepository(val store: LocalStore, private val context: Context? = null) {
    private val api = ApiClient(store, ::expire)
    private val _expiration = MutableStateFlow(0L)
    val expiration = _expiration.asStateFlow()

    @Synchronized private fun expire(session: String) {
        if (!isCurrentSession(store.token, session)) return
        try {
            logout()
        } finally {
            _expiration.value++
        }
    }

    private fun session() = store.token ?: throw ApiException(httpError(401), 401)

    @Synchronized private fun saveCall(owner: String, call: StoredCall) {
        if (!isCurrentSession(store.token, owner)) throw kotlinx.coroutines.CancellationException()
        _calls.value = store.addCall(call)
    }

    private val _messages = MutableStateFlow(store.messages())
    /** Scanned SMS, newest first. Updates while the app is open when a new SMS arrives. */
    val messages: StateFlow<List<StoredMessage>> = _messages.asStateFlow()

    private val _calls = MutableStateFlow(store.calls())
    /** Incoming calls checked by the call screening service, newest first. */
    val calls: StateFlow<List<StoredCall>> = _calls.asStateFlow()

    val isLoggedIn get() = store.token != null

    // ---------- US-01 ----------
    suspend fun requestCode(phone: String) = api.requestCode(phone)

    suspend fun verify(phone: String, code: String, name: String?): Subscriber {
        if (store.unavailable) throw StorageFailure()
        val (token, subscriber) = api.verify(phone, code, name)
        store.saveSubscriber(subscriber, token)
        return subscriber
    }

    suspend fun refreshSubscriber(): Subscriber = updateSubscriber { api.me() }

    private suspend fun updateSubscriber(request: suspend () -> Subscriber): Subscriber {
        val owner = session()
        val subscriber = request()
        synchronized(this) {
            if (!isCurrentSession(store.token, owner)) throw kotlinx.coroutines.CancellationException()
            store.saveSubscriber(subscriber, owner)
        }
        return subscriber
    }

    @Synchronized fun logout() {
        _messages.value = emptyList()
        _calls.value = emptyList()
        store.clearSession()
        context?.let { Notifier.clearSecurityPushes(it) }
    }

    private val deviceLock = Mutex()

    suspend fun registerDeviceIfEnabled(newFcmToken: String? = null) {
        if (!DEVICE_REGISTRATION_ENABLED) return
        deviceLock.withLock {
            val registration = synchronized(this) {
                val owner = store.token ?: return@withLock
                if (newFcmToken != null && newFcmToken.isNotBlank()) {
                    store.saveFcmToken(newFcmToken)
                }
                val fcmToken = store.fcmToken?.takeIf { it.isNotBlank() } ?: return@withLock
                owner to DeviceRegistration(store.deviceId, fcmToken)
            }
            api.registerDevice(registration.second, registration.first)
        }
    }

    suspend fun deleteDeviceIfEnabled() {
        if (!DEVICE_REGISTRATION_ENABLED) return
        deviceLock.withLock {
            val (owner, deviceId) = synchronized(this) {
                val owner = store.token ?: return@withLock
                owner to store.deviceId
            }
            api.deleteDevice(deviceId, owner)
        }
    }

    suspend fun logoutWithDeviceCleanup() {
        deviceLock.withLock {
            val owner = session()
            if (DEVICE_REGISTRATION_ENABLED) {
                val deviceId = synchronized(this) {
                    if (!isCurrentSession(store.token, owner)) throw kotlinx.coroutines.CancellationException()
                    store.deviceId
                }
                api.deleteDevice(deviceId, owner)
            }
            synchronized(this) {
                if (isCurrentSession(store.token, owner)) logout()
            }
        }
    }

    suspend fun notificationDetails(id: Long, owner: String = session()): NotificationDetails {
        val detail = api.notificationDetails(id, owner)
        if (!isCurrentSession(store.token, owner)) throw kotlinx.coroutines.CancellationException()
        if (detail.notificationId != id || detail.riskLevel != "HIGH") {
            throw ApiException("Bildirim doğrulanamadı.")
        }
        return detail
    }

    @Synchronized fun withCurrentSession(owner: String, action: () -> Unit) {
        if (isCurrentSession(store.token, owner)) action()
    }

    // ---------- US-02 ----------
    suspend fun contacts(): List<TrustedContact> = api.contacts()

    suspend fun addContact(name: String, phone: String, relationship: String): TrustedContact =
        api.addContact(name, phone, relationship)

    suspend fun deleteContact(id: Long) = api.deleteContact(id)

    suspend fun completeSetup(): Subscriber = updateSubscriber { api.completeSetup() }

    // ---------- US-05 + US-06 ----------
    /** Sends an SMS to the server for analysis and keeps the result on the phone. */
    suspend fun analyzeSms(
        sender: String,
        content: String,
        receivedAt: Long = System.currentTimeMillis(),
    ): StoredMessage {
        val id = nextId()
        val owner = session()
        val o = api.analyzeSms(sender, content)
        val message = StoredMessage(
            id = id,
            sender = sender,
            content = content,
            receivedAt = receivedAt,
            riskLevel = o.getString("riskLevel"),
            riskScore = (o.opt("riskScore") as? Number)?.toInt(),
            reasons = o.optJSONArray("reasons").strings(),
            links = o.optJSONArray("links").objects().map(LinkResult::fromJson),
            category = o.optString("category", "NORMAL"),
        )
        synchronized(this) {
            if (!isCurrentSession(store.token, owner)) throw kotlinx.coroutines.CancellationException()
            _messages.value = store.addMessage(message)
        }
        return message
    }

    /**
     * The same SMS can reach Siper twice: from the SMS receiver the moment it
     * arrives and from an inbox scan. The receiver and the inbox can disagree a
     * little on the time and on how the number is written, so a message counts
     * as already scanned when the sender and text match and the times are close.
     */
    private val smsLock = Mutex()

    private fun alreadyScanned(sender: String, content: String, receivedAt: Long): Boolean {
        val key = senderKey(sender)
        return _messages.value.any {
            it.content == content && senderKey(it.sender) == key &&
                kotlin.math.abs(it.receivedAt - receivedAt) < DUPLICATE_WINDOW_MS
        }
    }

    /** "+90 532 111 22 33", "05321112233" and "5321112233" give the same key. */
    private fun senderKey(sender: String): String {
        val digits = sender.filter(Char::isDigit)
        return if (digits.length >= 10 && digits.length == sender.count { it.isLetterOrDigit() }) {
            digits.takeLast(10)
        } else {
            sender.uppercase().filter(Char::isLetterOrDigit)
        }
    }

    /** Analyses an incoming SMS unless it was already scanned. Returns null for a duplicate. */
    suspend fun analyzeIncoming(sender: String, content: String, receivedAt: Long): StoredMessage? =
        smsLock.withLock {
            if (alreadyScanned(sender, content, receivedAt)) null
            else analyzeSms(sender, content, receivedAt)
        }

    /**
     * Scans the newest SMS already in the phone's inbox (READ_SMS must be granted).
     * Messages scanned before are skipped. Returns (scanned, risky) counts.
     */
    suspend fun scanInbox(context: Context, limit: Int = 30): Pair<Int, Int> {
        val inbox = withContext(Dispatchers.IO) { SmsInbox.readLatest(context, limit) }
        var scanned = 0
        var risky = 0
        // Oldest first, so the newest ends up at the top of the list.
        for (sms in inbox.reversed()) {
            val message = analyzeIncoming(sms.address, sms.body, sms.date) ?: continue
            scanned++
            if (message.isWarning) {
                risky++
                // A message that just arrived may have been caught here before the
                // SMS receiver saw it, so the warning notification is shown from here.
                if (System.currentTimeMillis() - sms.date < DUPLICATE_WINDOW_MS) {
                    Notifier.showSmsWarning(context, message)
                }
            }
        }
        return scanned to risky
    }

    /** Unique message ids even when several messages are stored in the same millisecond. */
    private val lastId = AtomicLong(0)

    private fun nextId(): Long {
        val now = System.currentTimeMillis()
        return lastId.updateAndGet { previous -> maxOf(previous + 1, now) }
    }

    // ---------- US-07 ----------
    suspend fun checkCaller(number: String): CallerResult = api.checkCaller(number)

    /**
     * Checks an incoming caller and keeps the result, so every screened call is
     * visible in the app, including calls that were safe or could not be checked.
     */
    suspend fun screenCall(number: String): StoredCall {
        val owner = session()
        val now = System.currentTimeMillis()
        val r = api.checkCaller(number)
        val call = StoredCall(nextId(), number, now, r.riskLevel, r.riskScore, r.reasons)
        saveCall(owner, call)
        return call
    }

    // ---------- US-04 ----------
    suspend fun trustedNumbers(): List<TrustedNumber> = api.trustedNumbers()

    suspend fun addTrustedNumber(phone: String, label: String): TrustedNumber = api.addTrustedNumber(phone, label)

    suspend fun deleteTrustedNumber(id: Long) = api.deleteTrustedNumber(id)

    // ---------- US-08 (+ US-10, US-11) ----------
    /**
     * Sends a call recording that the user picked or shared to the server, which
     * turns it into text and scores it. The result is kept in the call list.
     */
    suspend fun analyzeRecording(context: Context, uri: Uri, callerNumber: String): StoredCall {
        val owner = session()
        val (bytes, name, mime) = try {
            withContext(Dispatchers.IO) { readAudio(context, uri) }
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) { // no permission any more, file deleted, ...
            throw ApiException("Kayıt dosyası okunamadı; dosyayı yeniden seçin.")
        }
        val o = api.uploadRecording(bytes, name, mime, callerNumber)
        val call = StoredCall(
            id = nextId(),
            number = if (o.isNull("phoneNumber")) callerNumber else o.getString("phoneNumber"),
            receivedAt = System.currentTimeMillis(),
            riskLevel = o.getString("riskLevel"),
            riskScore = (o.opt("riskScore") as? Number)?.toInt(),
            reasons = o.optJSONArray("reasons").strings(),
            transcript = o.optString("transcript"),
            durationSeconds = o.optDouble("durationSeconds"),
            processingSeconds = o.optDouble("processingSeconds"),
            scenarios = o.optJSONArray("scenarios").objects().map { it.getString("scenarioName") },
        )
        saveCall(owner, call)
        return call
    }

    private fun readAudio(context: Context, uri: Uri): Triple<ByteArray, String, String> {
        val resolver = context.contentResolver
        var name = "kayit.m4a"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) name = c.getString(0)
        }
        val mime = resolver.getType(uri) ?: "audio/mp4"
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val buffer = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(chunk)
                if (n < 0) break
                buffer.write(chunk, 0, n)
                if (buffer.size() > MAX_RECORDING_BYTES) throw ApiException("Kayıt çok büyük; en fazla 25 MB gönderin.")
            }
            buffer.toByteArray()
        } ?: throw ApiException("Kayıt dosyası açılamadı.")
        return Triple(bytes, name, mime)
    }

    private companion object {
        const val DUPLICATE_WINDOW_MS = 10 * 60 * 1000L
        // Sprint 3: only the debug app can register until production auth is ready.
        val DEVICE_REGISTRATION_ENABLED = com.siper.app.BuildConfig.DEBUG
        const val MAX_RECORDING_BYTES = 25 * 1024 * 1024
    }
}

internal fun isCurrentSession(current: String?, owner: String): Boolean =
    owner.isNotBlank() && current == owner
