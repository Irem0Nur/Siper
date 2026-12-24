package com.siper.app.data

import com.siper.app.BuildConfig

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ApiException(message: String, val code: Int = 0) : Exception(message)

/** Talks to the Siper backend (backend/siper/main.py) with plain HttpURLConnection. */
class ApiClient(private val store: LocalStore, private val onUnauthorized: (String) -> Unit) {

    suspend fun requestCode(phone: String): String? =
        verificationHint(call("POST", "/auth/request-code", JSONObject().put("phoneNumber", phone), auth = false))

    suspend fun verify(phone: String, code: String, name: String?): Pair<String, Subscriber> {
        val body = JSONObject().put("phoneNumber", phone).put("code", code)
        if (!name.isNullOrBlank()) body.put("name", name)
        val o = JSONObject(call("POST", "/auth/verify", body, auth = false))
        return o.getString("token") to Subscriber.fromJson(o.getJSONObject("subscriber"))
    }

    suspend fun me(): Subscriber = Subscriber.fromJson(JSONObject(call("GET", "/me")))

    suspend fun contacts(): List<TrustedContact> =
        JSONArray(call("GET", "/contacts")).objects().map(TrustedContact::fromJson)

    suspend fun addContact(name: String, phone: String, relationship: String): TrustedContact {
        val body = JSONObject().put("name", name).put("phoneNumber", phone).put("relationship", relationship)
        return TrustedContact.fromJson(JSONObject(call("POST", "/contacts", body)))
    }

    suspend fun deleteContact(contactId: Long) {
        call("DELETE", "/contacts/$contactId")
    }

    suspend fun completeSetup(): Subscriber = Subscriber.fromJson(JSONObject(call("POST", "/setup/complete")))

    suspend fun registerDevice(registration: DeviceRegistration, owner: String) {
        call("POST", "/devices", registration.toJson(), expectedSession = owner)
    }

    suspend fun deleteDevice(deviceId: String, owner: String) {
        call("DELETE", "/devices/$deviceId", expectedSession = owner)
    }

    suspend fun notificationDetails(id: Long, owner: String): NotificationDetails =
        NotificationDetails.fromJson(JSONObject(call(
            "GET", "/notifications/$id", connectTimeoutMs = 2500,
            readTimeoutMs = 3000, expectedSession = owner,
        )))

    /** Short timeouts: this runs inside the SMS receiver, which has about 10 seconds. */
    suspend fun analyzeSms(sender: String, content: String): JSONObject {
        val body = JSONObject().put("sender", sender.take(64)).put("content", content.take(5000))
        return JSONObject(call("POST", "/sms/analyze", body, connectTimeoutMs = 3000, readTimeoutMs = 5000))
    }

    suspend fun checkCaller(number: String): CallerResult {
        val query = URLEncoder.encode(number, "UTF-8")
        return CallerResult.fromJson(
            JSONObject(call("GET", "/callers/check?number=$query", connectTimeoutMs = 1500, readTimeoutMs = 1500))
        )
    }

    // ---------- US-04 ----------
    suspend fun trustedNumbers(): List<TrustedNumber> =
        JSONArray(call("GET", "/trusted-numbers")).objects().map(TrustedNumber::fromJson)

    suspend fun addTrustedNumber(phone: String, label: String): TrustedNumber {
        val body = JSONObject().put("phoneNumber", phone).put("label", label)
        return TrustedNumber.fromJson(JSONObject(call("POST", "/trusted-numbers", body)))
    }

    suspend fun deleteTrustedNumber(numberId: Long) {
        call("DELETE", "/trusted-numbers/$numberId")
    }

    // ---------- US-08 ----------
    /**
     * Uploads a call recording as multipart/form-data. Turning speech into text
     * takes a while on the server, so the read timeout is long.
     */
    suspend fun uploadRecording(audio: ByteArray, fileName: String, mimeType: String, callerNumber: String): JSONObject {
        val boundary = "SiperBoundary" + System.currentTimeMillis()
        val out = java.io.ByteArrayOutputStream()
        fun line(text: String) = out.write((text + "\r\n").toByteArray(Charsets.UTF_8))
        line("--$boundary")
        line("Content-Disposition: form-data; name=\"callerNumber\"")
        line("")
        line(callerNumber)
        line("--$boundary")
        line("Content-Disposition: form-data; name=\"file\"; filename=\"${fileName.replace("\"", "")}\"")
        line("Content-Type: $mimeType")
        line("")
        out.write(audio)
        line("")
        line("--$boundary--")
        val text = call(
            "POST", "/calls/recording",
            rawBody = out.toByteArray(), rawContentType = "multipart/form-data; boundary=$boundary",
            connectTimeoutMs = 5000, readTimeoutMs = 300_000,
        )
        return JSONObject(text)
    }

    private suspend fun call(
        method: String,
        path: String,
        body: JSONObject? = null,
        auth: Boolean = true,
        connectTimeoutMs: Int = 5000,
        readTimeoutMs: Int = 10000,
        rawBody: ByteArray? = null,
        rawContentType: String? = null,
        expectedSession: String? = null,
    ): String = withContext(Dispatchers.IO) {
        if (!BuildConfig.DEBUG && store.serverUrl.isBlank()) {
            throw ApiException("Sunucu bağlantısı henüz yapılandırılmadı.")
        }
        val session = if (auth) store.token ?: throw ApiException(httpError(401), 401) else null
        if (expectedSession != null && !isCurrentSession(session, expectedSession)) {
            throw kotlinx.coroutines.CancellationException()
        }
        val connection = try {
            URL(store.serverUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw ApiException(if (BuildConfig.DEBUG) "Sunucu adresi geçersiz: ${store.serverUrl}" else "Bağlantı kurulamadı.")
        }
        try {
            connection.instanceFollowRedirects = false
            connection.requestMethod = method
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.setRequestProperty("Accept", "application/json")
            session?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            } else if (rawBody != null) {
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(rawBody.size)
                connection.setRequestProperty("Content-Type", rawContentType ?: "application/octet-stream")
                connection.outputStream.use { it.write(rawBody) }
            }
            val code = connection.responseCode
            if (code == 401 && session != null) onUnauthorized(session)
            if (code !in 200..299) throw ApiException(httpError(code, path), code)
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: IOException) {
            throw ApiException(networkError(e))
        } finally {
            connection.disconnect()
        }
    }
}

internal fun networkError(error: IOException) = when (error) {
    is java.net.SocketTimeoutException -> "Sunucu zamanında yanıt vermedi. Lütfen tekrar deneyin."
    is javax.net.ssl.SSLException -> "Güvenli bağlantı kurulamadı."
    else -> "Sunucuya ulaşılamadı. Bağlantınızı kontrol edip tekrar deneyin."
}

internal fun httpError(code: Int, path: String = "") = when (code) {
    400 -> if (path == "/auth/verify") "Kod geçersiz veya süresi dolmuş." else "Girilen bilgileri kontrol edin."
    401 -> "Oturumunuz sona erdi. Lütfen yeniden giriş yapın."
    403 -> "Bu işlem için yetkiniz yok."
    404 -> "İstenen hizmet veya kayıt bulunamadı."
    409 -> "İşlem mevcut kayıtlarla çakışıyor. Bilgileri kontrol edin."
    413 -> "Kayıt çok büyük. En fazla 25 MB gönderin."
    415 -> "Bu dosya biçimi desteklenmiyor."
    422 -> "Girilen bilgiler geçersiz."
    429 -> "Çok fazla istek gönderildi. Bir süre sonra tekrar deneyin."
    408, 504 -> "Sunucu zamanında yanıt vermedi."
    in 500..599 -> "Hizmet şu anda kullanılamıyor. Lütfen daha sonra tekrar deneyin."
    else -> "İşlem tamamlanamadı. Lütfen tekrar deneyin."
}
