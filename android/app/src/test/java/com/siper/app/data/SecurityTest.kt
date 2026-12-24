package com.siper.app.data

import android.content.SharedPreferences
import com.siper.app.BuildConfig
import java.io.IOException
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException
import javax.crypto.KeyGenerator
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SecurityTest {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test fun verificationCodeIsDebugOnly() {
        val response = """{"devCode":"012345"}"""
        assertEquals(if (BuildConfig.DEBUG) "012345" else null, verificationHint(response))
        assertNull(verificationHint("""{"devCode":"bad"}"""))
        assertNull(verificationHint("{}"))
        if (!BuildConfig.DEBUG) assertNull(verificationHint("not even JSON"))
    }

    @Test fun lateResponsesCannotExpireANewerSession() {
        assertTrue(isCurrentSession("first", "first"))
        assertFalse(isCurrentSession("second", "first"))
        assertFalse(isCurrentSession(null, "first"))
        assertFalse(isCurrentSession("", ""))
    }

    @Test fun errorsAreLocalAndActionable() {
        assertTrue(httpError(401).contains("Oturum"))
        assertTrue(httpError(400, "/auth/verify").contains("Kod"))
        assertTrue(httpError(413).contains("25 MB"))
        assertTrue(httpError(429).contains("tekrar"))
        assertFalse(httpError(404).contains("Not Found"))
        assertFalse(httpError(503, "private").contains("private"))
    }

    @Test fun networkFailuresDoNotRevealAddresses() {
        assertFalse(networkError(IOException("private")).contains("private"))
        assertTrue(networkError(SocketTimeoutException()).contains("zamanında"))
    }

    @Test fun missingScoreIsDistinctFromZero() {
        val payload = JSONObject("""{"id":1,"number":"","receivedAt":1,"riskLevel":"UNKNOWN"}""")
        assertNull(StoredCall.fromJson(payload).riskScore)
        assertNull(StoredCall.fromJson(StoredCall.fromJson(payload).toJson()).riskScore)
        assertEquals(0, StoredCall.fromJson(payload.put("riskLevel","LOW").put("riskScore",0)).riskScore)
        assertEquals(96, StoredCall.fromJson(payload.put("riskLevel","HIGH").put("riskScore",96)).riskScore)
    }

    @Test fun encryptionUsesFreshNoncesAndAuthenticatesFieldNames() {
        val cipher = FieldCipher(key)
        val sealed = cipher.seal("phone", "sample")
        assertNotEquals(sealed, cipher.seal("phone", "sample"))
        assertEquals("sample", cipher.open("phone", sealed))
        assertThrows(java.security.GeneralSecurityException::class.java) { cipher.open("name", sealed) }
    }

    @Test fun migrationSurvivesReopenAndLogoutRemovesAllSensitiveFields() {
        val legacy = mutableMapOf<String, Any>("token" to "sample", "name" to "QA",
            "phone" to "test", "setup_complete" to true, "messages" to "[]", "calls" to "[]",
            "fcm_token" to "push", "device_id" to "device", "server_url" to "local")
        val prefs = memoryPrefs(legacy)
        val first = SecurePreferences(prefs) { key }
        assertEquals("true", first["setup_complete"])
        assertEquals("sample", first["token"])
        assertEquals(8, legacy.keys.count { it.startsWith("encrypted.v1.") })
        assertFalse(legacy.containsValue("sample"))
        first.update(mapOf("name" to "QA2"))
        val reopened = SecurePreferences(prefs) { existing -> assertTrue(existing); key }
        assertEquals("QA2", reopened["name"])
        reopened.clear()
        assertNull(reopened["token"])
        assertEquals(mapOf("server_url" to "local"), legacy)
    }

    @Test fun missingKeyDoesNotReplaceCiphertextWithPlaintext() {
        val values = mutableMapOf<String, Any>("token" to "sample")
        val prefs = memoryPrefs(values)
        SecurePreferences(prefs) { key }
        val snapshot = values.toMap()
        assertThrows(StorageFailure::class.java) { SecurePreferences(prefs) { throw StorageFailure() } }
        assertEquals(snapshot, values)
        assertFalse(values.containsValue("sample"))
    }

    // Implements only the atomic editor operations used by SecurePreferences.
    private fun memoryPrefs(values: MutableMap<String, Any>): SharedPreferences {
        val type = SharedPreferences::class.java
        val editor = SharedPreferences.Editor::class.java
        return Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
            when (method.name) {
                "getAll" -> values.toMap()
                "edit" -> {
                    val pending = values.toMutableMap()
                    Proxy.newProxyInstance(editor.classLoader, arrayOf(editor)) { self, op, args ->
                        when (op.name) {
                            "putString" -> { pending[args[0] as String] = args[1]; self }
                            "remove" -> { pending.remove(args[0] as String); self }
                            "commit" -> { values.clear(); values.putAll(pending); true }
                            else -> error(op.name)
                        }
                    }
                }
                else -> error(method.name)
            }
        } as SharedPreferences
    }
}
