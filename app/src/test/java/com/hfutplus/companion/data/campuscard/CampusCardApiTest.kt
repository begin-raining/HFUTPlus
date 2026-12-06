package com.hfutplus.companion.data.campuscard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CampusCardApiTest {
    @Test
    fun parsesBalanceInCents() {
        val body = """
            {
              "code": 200,
              "success": true,
              "data": {
                "retcode": "0",
                "card": [
                  {"db_balance": 12345, "unsettle_amount": 55, "acc_status": 0, "cardname": "正式卡"}
                ]
              }
            }
        """.trimIndent()

        val snapshot = CampusCardApi.parseQueryCard(body)

        assertEquals(124.00, snapshot.balance ?: 0.0, 0.001)
    }

    @Test
    fun rejectsBusinessError() {
        val body = """{"code": 500, "success": false, "msg": "服务暂不可用"}"""
        assertThrows(CampusCardApiException::class.java) {
            CampusCardApi.parseQueryCard(body)
        }
    }
}
