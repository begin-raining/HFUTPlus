package com.hfutplus.companion.data.campuscard

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class CampusCredentials(
    val username: String,
    val password: String,
)

/**
 * 校园卡账号/会话只保存在本机：
 * - SharedPreferences 文件名 campus_card_secure，已从云备份/设备迁移排除；
 * - 字段用 Android Keystore 的 AES-GCM 密钥加密；
 * - 不写日志、不进 Room、不进 assets。
 */
class CampusCardSessionStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveCredentials(credentials: CampusCredentials) {
        prefs.edit()
            .putString(KEY_USERNAME, encrypt(credentials.username))
            .putString(KEY_PASSWORD, encrypt(credentials.password))
            .apply()
    }

    fun loadCredentials(): CampusCredentials? {
        val username = prefs.getString(KEY_USERNAME, null)?.let(::decrypt) ?: return null
        val password = prefs.getString(KEY_PASSWORD, null)?.let(::decrypt) ?: return null
        if (username.isBlank() || password.isBlank()) return null
        return CampusCredentials(username, password)
    }

    fun saveSession(session: CampusCardSession) {
        prefs.edit()
            .putString(KEY_TOKEN, encrypt(session.accessToken))
            .putString(KEY_REFRESH, encrypt(session.refreshToken))
            .putLong(KEY_EXPIRES_AT, session.expiresAtEpochMillis)
            .apply()
    }

    fun loadSession(): CampusCardSession? {
        val token = prefs.getString(KEY_TOKEN, null)?.let(::decrypt) ?: return null
        val refresh = prefs.getString(KEY_REFRESH, null)?.let(::decrypt).orEmpty()
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        if (token.isBlank()) return null
        return CampusCardSession(token, refresh, expiresAt)
    }

    fun hasCredentials(): Boolean = loadCredentials() != null

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val body = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$iv:$body"
    }

    private fun decrypt(value: String): String? {
        return runCatching {
            val parts = value.split(':', limit = 2)
            require(parts.size == 2)
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val body = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(body), StandardCharsets.UTF_8)
        }.getOrNull()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFS_NAME = "campus_card_secure"
        const val KEY_USERNAME = "username"
        const val KEY_PASSWORD = "password"
        const val KEY_TOKEN = "token"
        const val KEY_REFRESH = "refresh"
        const val KEY_EXPIRES_AT = "expires_at"
        const val KEY_ALIAS = "hfutplus_campus_card"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
