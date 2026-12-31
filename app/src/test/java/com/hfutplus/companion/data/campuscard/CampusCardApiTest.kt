package com.hfutplus.companion.data.campuscard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun parsesPaymentCodeBatchFromNestedData() {
        val body = """
            {
              "code": 200,
              "success": true,
              "data": {
                "retcode": "0",
                "barcode": ["12345678901234567890", "09876543210987654321"],
                "expires": 172800
              }
            }
        """.trimIndent()

        val batch = CampusCardApi.parsePaymentCodeBatch(body, fetchedAtMillis = 1_000L)

        assertEquals(
            listOf("12345678901234567890", "09876543210987654321"),
            batch.codes,
        )
        assertEquals(172_800L, batch.expiresSeconds)
        assertEquals(1_000L, batch.fetchedAtMillis)
    }

    @Test
    fun parsesPaymentCodeBatchFromFlatData() {
        val body = """
            {
              "retcode": 0,
              "barcode": ["11111111111111111111"],
              "expires": "3600"
            }
        """.trimIndent()

        val batch = CampusCardApi.parsePaymentCodeBatch(body, fetchedAtMillis = 1L)

        assertEquals(listOf("11111111111111111111"), batch.codes)
        assertEquals(3_600L, batch.expiresSeconds)
    }

    @Test
    fun rejectsEmptyPaymentCodeBatch() {
        val body = """{"data":{"retcode":"0","barcode":[]}}"""
        assertThrows(CampusCardApiException::class.java) {
            CampusCardApi.parsePaymentCodeBatch(body, fetchedAtMillis = 1L)
        }
    }

    @Test
    fun paymentCodeExceptionFromServerIsPreserved() {
        val body = """{"data":{"retcode":"40001","errmsg":"账号状态异常"}}"""
        val error = assertThrows(CampusCardApiException::class.java) {
            CampusCardApi.parsePaymentCodeBatch(body, fetchedAtMillis = 1L)
        }
        assertEquals("账号状态异常", error.message)
    }

    @Test
    fun paymentCodeBatchToStringDoesNotExposeCodes() {
        val batch = CampusPaymentCodeBatch(
            codes = listOf("12345678901234567890"),
            expiresSeconds = 60L,
            fetchedAtMillis = 1L,
        )
        val text = batch.toString()
        assertFalse(text.contains("12345678901234567890"))
        assertFalse(text.contains("1234567890"))
    }
}
