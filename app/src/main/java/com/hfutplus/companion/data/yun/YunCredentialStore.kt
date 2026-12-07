package com.hfutplus.companion.data.yun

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

data class YunCredentials(
    val token: String,
    val deviceId: String,
    val uuid: String,
    val username: String = "",
    val password: String = "",
)

/**
 * 云运动 token / 设备标识 / 学号密码只保存在本机，使用 Android Keystore
 * AES-GCM 加密。与 CampusCardSessionStore 同一套做法，不写日志、不进 Room。
 */
class YunCredentialStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveSession(token: String, deviceId: String, uuid: String) {
        prefs.edit()
            .putString(KEY_TOKEN, encrypt(token.trim()))
            .putString(KEY_DEVICE_ID, encrypt(deviceId.trim()))
            .putString(KEY_UUID, encrypt(uuid.trim()))
            .apply()
    }

    fun loadSession(): YunCredentials? {
        val token = prefs.getString(KEY_TOKEN, null)?.let(::decrypt).orEmpty()
        val deviceId = prefs.getString(KEY_DEVICE_ID, null)?.let(::decrypt).orEmpty()
        val uuid = prefs.getString(KEY_UUID, null)?.let(::decrypt).orEmpty()
        if (token.isBlank()) return null
        val login = loadLogin()
        return YunCredentials(
            token = token,
            deviceId = deviceId.ifBlank { uuid },
            uuid = uuid.ifBlank { deviceId },
            username = login?.first.orEmpty(),
            password = login?.second.orEmpty(),
        )
    }

    fun saveLogin(username: String, password: String) {
        prefs.edit()
            .putString(KEY_USERNAME, encrypt(username.trim()))
            .putString(KEY_PASSWORD, encrypt(password))
            .apply()
    }

    fun loadLogin(): Pair<String, String>? {
        val username = prefs.getString(KEY_USERNAME, null)?.let(::decrypt) ?: return null
        val password = prefs.getString(KEY_PASSWORD, null)?.let(::decrypt) ?: return null
        if (username.isBlank() || password.isBlank()) return null
        return username to password
    }

    fun hasToken(): Boolean = loadSession() != null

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

    private fun decrypt(value: String): String? = runCatching {
        val parts = value.split(':', limit = 2)
        require(parts.size == 2)
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val body = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(body), StandardCharsets.UTF_8)
    }.getOrNull()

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
        const val PREFS_NAME = "yun_secure"
        const val KEY_TOKEN = "token"
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_UUID = "uuid"
        const val KEY_USERNAME = "username"
        const val KEY_PASSWORD = "password"
        const val KEY_ALIAS = "hfutplus_yun"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
