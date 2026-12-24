package com.siper.app.data

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class StorageFailure : Exception("Güvenli depolama kullanılamıyor. Lütfen uygulamayı yeniden açın.")

internal fun storageKey(existingData: Boolean): SecretKey {
    val alias = "siper.local.v1"
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (store.getKey(alias, null) as? SecretKey)?.let { return it }
    // Never replace a lost key underneath existing ciphertext.
    if (existingData) throw StorageFailure()
    return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
        init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        generateKey()
    }
}

internal class FieldCipher(private val key: SecretKey) {
    fun seal(field: String, value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        check(cipher.iv.size == 12)
        cipher.updateAAD("siper.v1.$field".toByteArray())
        return Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(value.toByteArray()))
    }

    fun open(field: String, encoded: String): String {
        val bytes = Base64.getDecoder().decode(encoded)
        require(bytes.size >= 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, 12))
        cipher.updateAAD("siper.v1.$field".toByteArray())
        return cipher.doFinal(bytes, 12, bytes.size - 12).toString(Charsets.UTF_8)
    }
}

internal val sessionFields = setOf("token", "name", "phone", "setup_complete", "messages", "calls", "fcm_token", "device_id")

internal fun migrateFields(legacy: Map<String, *>, cipher: FieldCipher): Map<String, String> =
    sessionFields.filter { it in legacy }.associateWith { field ->
        val plain = legacy.getValue(field).toString()
        cipher.seal(field, plain).also { check(cipher.open(field, it) == plain) }
    }

internal class SecurePreferences(
    private val prefs: SharedPreferences,
    keyProvider: (Boolean) -> SecretKey = ::storageKey,
) {
    private val prefix = "encrypted.v1."
    private val cipher: FieldCipher
    private val cache = mutableMapOf<String, String>()

    init {
        val original = prefs.all
        cipher = FieldCipher(keyProvider(original.keys.any { it.startsWith(prefix) }))
        val migrated = migrateFields(original, cipher)
        for (field in sessionFields) {
            val encoded = original[prefix + field] as? String ?: migrated[field] ?: continue
            cache[field] = cipher.open(field, encoded)
        }
        if (migrated.isNotEmpty()) {
            // One atomic file replacement, only after every value passed authentication.
            val editor = prefs.edit()
            for ((field, encoded) in migrated) {
                if (prefix + field !in original) editor.putString(prefix + field, encoded)
                editor.remove(field)
            }
            check(editor.commit())
        }
    }

    @Synchronized operator fun get(field: String): String? = cache[field]

    @Synchronized fun update(values: Map<String, String?>) {
        try {
            val editor = prefs.edit()
            values.forEach { (field, value) ->
                require(field in sessionFields)
                if (value == null) editor.remove(prefix + field)
                else editor.putString(prefix + field, cipher.seal(field, value))
            }
            if (!editor.commit()) throw StorageFailure()
            values.forEach { (field, value) ->
                if (value == null) cache.remove(field) else cache[field] = value
            }
        } catch (_: Exception) {
            throw StorageFailure()
        }
    }

    @Synchronized fun clear() {
        cache.clear()
        val editor = prefs.edit()
        sessionFields.forEach { editor.remove(prefix + it).remove(it) }
        if (!editor.commit()) throw StorageFailure()
    }
}
