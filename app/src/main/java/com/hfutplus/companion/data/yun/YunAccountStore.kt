package com.hfutplus.companion.data.yun

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class YunAccount(
    val id: String,
    val label: String,
    val token: String,
    val deviceId: String,
    val uuid: String,
    val username: String = "",
    val password: String = "",
    val status: String = "unknown",
    val statusText: String = "",
    val updatedAt: Long = 0L,
    val enabled: Boolean = true,
) {
    val hasToken: Boolean get() = token.isNotBlank()
}

/**
 * 多账号存储。整个账号列表作为一个 JSON 字符串，用 Android Keystore
 * AES-GCM 加密后放进 SharedPreferences；不写日志、不进 Room。
 */
class YunAccountStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun list(): List<YunAccount> {
        val raw = prefs.getString(KEY_ACCOUNTS, null) ?: return emptyList()
        val json = runCatching { decrypt(raw) }.getOrNull() ?: return emptyList()
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val account = fromJson(obj) ?: continue
                add(account)
            }
        }
    }

    @Synchronized
    fun save(accounts: List<YunAccount>) {
        val array = JSONArray()
        accounts.forEach { array.put(toJson(it)) }
        prefs.edit().putString(KEY_ACCOUNTS, encrypt(array.toString())).apply()
    }

    @Synchronized
    fun upsert(account: YunAccount): YunAccount {
        val current = list().toMutableList()
        val index = current.indexOfFirst { it.id == account.id }
        val normalized = if (account.id.isBlank() || account.id == "new") {
            account.copy(id = UUID.randomUUID().toString())
        } else {
            account
        }
        val finalIndex = if (index >= 0) index else current.indexOfFirst { it.label == normalized.label }
        if (finalIndex >= 0) {
            current[finalIndex] = normalized.copy(id = current[finalIndex].id)
        } else {
            current.add(normalized)
        }
        save(current)
        return if (finalIndex >= 0) current[finalIndex] else current.last()
    }

    @Synchronized
    fun remove(id: String) {
        save(list().filterNot { it.id == id })
    }

    @Synchronized
    fun updateStatus(id: String, status: String, text: String) {
        save(
            list().map {
                if (it.id == id) {
                    it.copy(status = status, statusText = text, updatedAt = System.currentTimeMillis())
                } else {
                    it
                }
            },
        )
    }

    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun toJson(a: YunAccount): JSONObject = JSONObject()
        .put("id", a.id)
        .put("label", a.label)
        .put("token", a.token)
        .put("deviceId", a.deviceId)
        .put("uuid", a.uuid)
        .put("username", a.username)
        .put("password", a.password)
        .put("status", a.status)
        .put("statusText", a.statusText)
        .put("updatedAt", a.updatedAt)
        .put("enabled", a.enabled)

    private fun fromJson(obj: JSONObject): YunAccount? {
        val id = obj.optString("id")
        if (id.isBlank()) return null
        return YunAccount(
            id = id,
            label = obj.optString("label", obj.optString("username", id)),
            token = obj.optString("token"),
            deviceId = obj.optString("deviceId"),
            uuid = obj.optString("uuid"),
            username = obj.optString("username"),
            password = obj.optString("password"),
            status = obj.optString("status", "unknown"),
            statusText = obj.optString("statusText"),
            updatedAt = obj.optLong("updatedAt", 0L),
            enabled = obj.optBoolean("enabled", true),
        )
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val body = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$iv:$body"
    }

    private fun decrypt(value: String): String {
        val parts = value.split(':', limit = 2)
        require(parts.size == 2)
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val body = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(body), StandardCharsets.UTF_8)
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
        const val PREFS_NAME = "yun_accounts_secure"
        const val KEY_ACCOUNTS = "accounts_json"
        const val KEY_ALIAS = "hfutplus_yun_accounts"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
