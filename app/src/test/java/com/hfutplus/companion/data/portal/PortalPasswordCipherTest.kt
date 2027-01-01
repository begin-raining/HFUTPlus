package com.hfutplus.companion.data.portal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PortalPasswordCipherTest {
    @Test
    fun matchesBrowserAesEcbVector() {
        // 与浏览器 CryptoJS 使用同一把 16 字节 LOGIN_FLAVORING 时得到的值一致。
        assertEquals(
            "6srIbRkttW1l5q/5vGVEQQ==",
            PortalPasswordCipher.encrypt("Test123!", "portal-test-key!"),
        )
    }

    @Test
    fun rejectsInvalidKeyLength() {
        assertThrows(IllegalArgumentException::class.java) {
            PortalPasswordCipher.encrypt("Test123!", "too-short")
        }
    }
}
