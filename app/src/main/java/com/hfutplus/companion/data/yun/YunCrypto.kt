package com.hfutplus.companion.data.yun

import org.bouncycastle.asn1.gm.GMNamedCurves
import org.bouncycastle.crypto.engines.SM2Engine
import org.bouncycastle.crypto.engines.SM4Engine
import org.bouncycastle.crypto.params.ECDomainParameters
import org.bouncycastle.crypto.params.ECPublicKeyParameters
import org.bouncycastle.crypto.params.KeyParameter
import org.bouncycastle.crypto.params.ParametersWithRandom
import org.bouncycastle.crypto.paddings.PKCS7Padding
import org.bouncycastle.crypto.paddings.PaddedBufferedBlockCipher
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.GZIPOutputStream

/**
 * 云运动客端的国密实现。
 *
 * 与 APK 的 yun/core/crypto.pyc 保持一致：
 * - 业务正文：SM4-ECB + PKCS#7 + Base64
 * - 随机 SM4 key：16 字节，Base64 字符串作为 SM2 明文
 * - SM2：C1C3C2，输出必须带 04 未压缩点前缀
 * - Header sign：md5("platform=...&utc=...&uuid=...&appsecret=...")
 */
object YunCrypto {
    const val DEFAULT_PUBLIC_KEY_B64 =
        "BDdKFsuBf51UObke1pEgfER17biBg/5r8slqE4s8oOa8lVesWgIUxsRc+AmZ72GcuJ56f7avnyJe3CJY4n00LU4="
    const val DEFAULT_MD5_KEY = "pie0hDSfMRINRXc7s1UIXfkE"
    const val DEFAULT_SCHOOL_HOST = "http://210.45.246.53:8088/m-api"
    const val LEGACY_HFUT_HOST = "http://210.45.246.53:8080"
    const val DEFAULT_LOGIN_URL = "appLoginHGD"
    const val DEFAULT_APP_EDITION = "3.6.6"

    /**
     * 官方学校列表现在给合工大的地址是 8088 端口 + /m-api。
     * 旧版本默认保存过 8080 端口地址；读到它时自动升级，用户自定义地址不动。
     * 保留为空值时返回 null，让读取方回落到当前默认地址。
     */
    fun migrateLegacyHost(savedHost: String?): String? {
        val saved = savedHost?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (saved.trimEnd('/') == LEGACY_HFUT_HOST) {
            DEFAULT_SCHOOL_HOST
        } else {
            savedHost
        }
    }

    private val random = SecureRandom()
    private val base64Encoder = Base64.getEncoder()
    private val base64Decoder = Base64.getDecoder()
    private val base64MimeDecoder = Base64.getMimeDecoder()

    fun md5Sign(
        utc: Long,
        uuid: String,
        platform: String = "android",
        md5Key: String = DEFAULT_MD5_KEY,
    ): String {
        val source = "platform=$platform&utc=$utc&uuid=$uuid&appsecret=$md5Key"
        val digest = MessageDigest.getInstance("MD5").digest(source.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun md5Hex(value: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun randomSm4KeyB64(): String {
        val key = ByteArray(16)
        random.nextBytes(key)
        return base64Encoder.encodeToString(key)
    }

    fun generateDeviceId(): String {
        val first = 1 + random.nextInt(9)
        val rest = buildString(15) {
            repeat(15) { append(random.nextInt(10)) }
        }
        return "$first$rest"
    }

    fun sm4EncryptToBase64(data: ByteArray, sm4KeyB64: String): String {
        val key = base64Decoder.decode(sm4KeyB64)
        val cipher = PaddedBufferedBlockCipher(SM4Engine(), PKCS7Padding())
        cipher.init(true, KeyParameter(key))
        val output = ByteArray(cipher.getOutputSize(data.size))
        var length = cipher.processBytes(data, 0, data.size, output, 0)
        length += cipher.doFinal(output, length)
        return base64Encoder.encodeToString(output.copyOf(length))
    }

    fun sm4DecryptFromBase64(dataB64: String, sm4KeyB64: String): ByteArray {
        val key = base64Decoder.decode(sm4KeyB64)
        val input = base64MimeDecoder.decode(dataB64)
        val cipher = PaddedBufferedBlockCipher(SM4Engine(), PKCS7Padding())
        cipher.init(false, KeyParameter(key))
        val output = ByteArray(cipher.getOutputSize(input.size))
        var length = cipher.processBytes(input, 0, input.size, output, 0)
        length += cipher.doFinal(output, length)
        return output.copyOf(length)
    }

    fun sm2Encrypt(plaintext: String, publicKeyB64: String = DEFAULT_PUBLIC_KEY_B64): String {
        val curve = requireNotNull(GMNamedCurves.getByName("sm2p256v1")) {
            "BouncyCastle 未提供 sm2p256v1"
        }
        val publicPoint = curve.curve.decodePoint(base64Decoder.decode(publicKeyB64))
        val domain = ECDomainParameters(curve.curve, curve.g, curve.n, curve.h)
        val publicKey = ECPublicKeyParameters(publicPoint, domain)
        val engine = SM2Engine(SM2Engine.Mode.C1C3C2)
        engine.init(true, ParametersWithRandom(publicKey, random))
        val message = plaintext.toByteArray(Charsets.UTF_8)
        val encrypted = engine.processBlock(message, 0, message.size)
        val withPrefix = if (encrypted.firstOrNull() == 0x04.toByte()) {
            encrypted
        } else {
            byteArrayOf(0x04) + encrypted
        }
        return base64Encoder.encodeToString(withPrefix)
    }

    fun gzip(data: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { it.write(data) }
        return output.toByteArray()
    }
}
