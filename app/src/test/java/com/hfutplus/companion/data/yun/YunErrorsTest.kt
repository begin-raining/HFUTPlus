package com.hfutplus.companion.data.yun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YunErrorsTest {
    @Test
    fun networkFailureDoesNotClaimCampusNetworkIsRequired() {
        val message = friendlyYunError("java.net.ConnectException: Failed to connect to example")

        assertTrue(message.contains("连接服务器失败"))
        assertTrue(message.contains("学校与连通性"))
        assertFalse(message.contains("校园网"))
        assertFalse(message.contains("学校 VPN"))
    }

    @Test
    fun businessMessageIsKeptReadable() {
        assertEquals(
            "该账号不存在，请联系管理员",
            friendlyYunError("该账号不存在，请联系管理员"),
        )
    }
}
