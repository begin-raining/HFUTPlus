package com.hfutplus.companion.data.portal

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * 学校 CAS 登录页当前的密码提交方式：AES-ECB + PKCS7，密钥是页面上的
 * LOGIN_FLAVORING Cookie。这里只做提交前的转换，不保存明文密码或密钥。
 */
object PortalPasswordCipher {
    fun encrypt(password: String, flavoringKey: String): String {
        val key = flavoringKey.toByteArray(Charsets.UTF_8)
        require(key.size == 16 || key.size == 24 || key.size == 32) {
            "学校登录加密参数异常"
        }
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        val encrypted = cipher.doFinal(password.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(encrypted)
    }
}
