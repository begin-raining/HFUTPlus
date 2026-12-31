package com.hfutplus.companion.data.yun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class YunCryptoTest {
    @Test
    fun sm4MatchesPythonGmsslOutput() {
        val key = "JXhWGZjmhhXN+nt8nLpNxA=="
        val encrypted = YunCrypto.sm4EncryptToBase64(
            "hello-云运动".toByteArray(Charsets.UTF_8),
            key,
        )
        assertEquals("Rl0c4KM4Zxc7C1UtIXyJLQ==", encrypted)
        assertEquals(
            "hello-云运动",
            String(YunCrypto.sm4DecryptFromBase64(encrypted, key), Charsets.UTF_8),
        )
    }

    @Test
    fun signMatchesKnownValue() {
        assertEquals(
            "45feb3252e502d1b40c4ccfbe11a5321",
            YunCrypto.md5Sign(
                1780914924,
                "F75C6E72-7F81-4B67-A857-892C20AC57B4",
                "android",
                "pie0hDSfMRINRXc7s1UIXfkE",
            ),
        )
    }

    @Test
    fun legacyHfutHostMigratesToCurrentOfficialHost() {
        assertEquals(
            "http://210.45.246.53:8088/m-api",
            YunCrypto.migrateLegacyHost("http://210.45.246.53:8080/"),
        )
        assertEquals(
            "http://210.45.246.53:8088/m-api",
            YunCrypto.migrateLegacyHost(" http://210.45.246.53:8080 "),
        )
        assertEquals(
            "https://custom.example/m-api",
            YunCrypto.migrateLegacyHost("https://custom.example/m-api"),
        )
        assertEquals(null, YunCrypto.migrateLegacyHost(null))
        assertEquals(null, YunCrypto.migrateLegacyHost("   "))
    }

    @Test
    fun customHostIsPreserved() {
        assertEquals(
            "http://210.45.246.53:9000/custom",
            YunCrypto.migrateLegacyHost("http://210.45.246.53:9000/custom"),
        )
    }

    @Test
    fun sm2OutputIsUncompressedBase64() {
        val encoded = YunCrypto.sm2Encrypt("JXhWGZjmhhXN+nt8nLpNxA==")
        val raw = Base64.getDecoder().decode(encoded)
        assertEquals(0x04, raw.first().toInt())
        assertTrue(raw.size > 64)
    }
}
