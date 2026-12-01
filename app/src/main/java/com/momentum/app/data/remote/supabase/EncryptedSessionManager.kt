package com.momentum.app.data.remote.supabase

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.user.UserSession
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Session storage backed by an AES/GCM key held in the Android Keystore. Access and refresh
 * tokens are never written as plain text.
 */
class EncryptedSessionManager(
    context: Context,
    private val json: Json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    },
) : SessionManager {

    private val preferences: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override suspend fun saveSession(session: UserSession) = withContext(Dispatchers.IO) {
        runCatching {
            val plaintext = json.encodeToString(UserSession.serializer(), session)
            val encrypted = encrypt(plaintext)
            preferences.edit().putString(KEY_SESSION, encrypted).commit()
        }.onFailure {
            // Never keep a corrupted or unreadable session around.
            preferences.edit().remove(KEY_SESSION).apply()
            throw it
        }
        Unit
    }

    override suspend fun loadSession(): UserSession = withContext(Dispatchers.IO) {
        val encrypted = preferences.getString(KEY_SESSION, null) ?: throw NoSessionFoundException()
        val plaintext = runCatching { decrypt(encrypted) }.getOrElse {
            preferences.edit().remove(KEY_SESSION).apply()
            throw NoSessionFoundException()
        }
        runCatching { json.decodeFromString(UserSession.serializer(), plaintext) }.getOrElse {
            preferences.edit().remove(KEY_SESSION).apply()
            throw NoSessionFoundException()
        }
    }

    override suspend fun deleteSession() = withContext(Dispatchers.IO) {
        preferences.edit().remove(KEY_SESSION).commit()
        Unit
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val payload = byteArrayOf(iv.size.toByte()) + iv + ciphertext
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val payload = Base64.decode(encoded, Base64.NO_WRAP)
        require(payload.size > 1) { "Malformed session payload" }
        val ivLength = payload[0].toInt()
        require(ivLength in 12..16 && payload.size > ivLength + 1) { "Malformed session IV" }
        val iv = payload.copyOfRange(1, 1 + ivLength)
        val ciphertext = payload.copyOfRange(1 + ivLength, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance("AES", ANDROID_KEYSTORE)
        generator.init(
            android.security.keystore.KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                    android.security.keystore.KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFERENCES_NAME = "momentum_auth"
        const val KEY_SESSION = "encrypted_supabase_session"
        const val KEY_ALIAS = "momentum.auth.session.v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
