package com.siper.app.data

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
class ApiClient(private val store: LocalStore) {

    suspend fun requestCode(phone: String): JSONObject =
        JSONObject(call("POST", "/auth/request-code", JSONObject().put("phoneNumber", phone), auth = false))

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

    suspend fun registerDevice(registration: DeviceRegistration) {
        call("POST", "/devices", registration.toJson())
    }

    suspend fun deleteDevice(deviceId: String) {
        call("DELETE", "/devices/$deviceId")
    }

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
    ): String = withContext(Dispatchers.IO) {
        val connection = try {
            URL(store.serverUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw ApiException("Sunucu adresi geçersiz: ${store.serverUrl}")
        }
        try {
            connection.requestMethod = method
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.setRequestProperty("Accept", "application/json")
            if (auth) store.token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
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
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw ApiException(errorMessage(text, code), code)
            text
        } catch (e: IOException) {
            throw ApiException("Sunucuya ulaşılamadı (${store.serverUrl}). Sunucunun açık ve adresin doğru olduğundan emin olun.")
        } finally {
            connection.disconnect()
        }
    }

    private fun errorMessage(text: String, code: Int): String {
        val detail = runCatching { JSONObject(text).opt("detail") }.getOrNull()
        return when {
            detail is String -> detail
            code == 422 -> "Girilen bilgiler geçersiz."
            code == 401 -> "Oturumunuz sona erdi; tekrar giriş yapın."
            code == 413 -> "Kayıt çok büyük; en fazla 25 MB gönderin."
            else -> "Sunucu hatası ($code)."
        }
    }
}
