package com.hfutplus.companion.data.assistant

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

/**
 * 大模型 API Key 只保存在本机 Keystore 加密的 SharedPreferences 中。
 * primary = 主用（DeepSeek），fallback = 备用（MiMo）；不写日志、不进 Room、不进 Git。
 */
class AssistantKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveKey(slot: String, key: String) {
        prefs.edit().putString(prefKey(slot), encrypt(key.trim())).apply()
    }

    fun loadKey(slot: String): String? {
        val stored = prefs.getString(prefKey(slot), null)
            ?: if (slot == SLOT_PRIMARY) prefs.getString(LEGACY_KEY, null) else null
        return stored?.let(::decrypt)?.takeIf { it.isNotBlank() }
    }

    fun hasKey(slot: String): Boolean = loadKey(slot) != null

    fun hasAnyKey(): Boolean = hasKey(SLOT_PRIMARY) || hasKey(SLOT_FALLBACK)

    fun clear(slot: String) {
        prefs.edit().remove(prefKey(slot)).apply()
        if (slot == SLOT_PRIMARY) prefs.edit().remove(LEGACY_KEY).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun prefKey(slot: String): String =
        if (slot == SLOT_FALLBACK) "api_key_fallback" else "api_key_primary"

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

    companion object {
        const val SLOT_PRIMARY = "primary"
        const val SLOT_FALLBACK = "fallback"

        private const val PREFS_NAME = "assistant_secure"
        private const val LEGACY_KEY = "api_key"
        private const val KEY_ALIAS = "hfutplus_assistant_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
