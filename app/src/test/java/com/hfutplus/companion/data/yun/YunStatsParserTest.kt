package com.hfutplus.companion.data.yun

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YunStatsParserTest {
    @Test
    fun parsesTopLevelMovementCountsAndMileage() {
        val data = JSONObject(
            """
            {
              "qualifiedCount": 3,
              "distance": 6.05,
              "totalMileage": "60.0",
              "raTargetNum": 30,
              "cralist": [{"id": 619}]
            }
            """.trimIndent(),
        )

        val stats = parseYunHomeStats(data)

        assertEquals(3, stats.validCount)
        assertEquals(30, stats.targetCount)
        assertEquals(60.0, stats.totalMileageKm)
        assertEquals(6.05, stats.todayMileageKm)
    }

    @Test
    fun fallsBackToTaskCountsWhenTopLevelValuesAreMissing() {
        val data = JSONObject(
            """
            {
              "cralist": [
                {"qualifiedCount": "4", "raTargetNum": "40", "dayKm": 2.5}
              ]
            }
            """.trimIndent(),
        )

        val stats = parseYunHomeStats(data)

        assertEquals(4, stats.validCount)
        assertEquals(40, stats.targetCount)
        assertEquals(2.5, stats.todayMileageKm)
        assertNull(stats.totalMileageKm)
    }

    @Test
    fun missingCountsStayNullInsteadOfLookingLikeZero() {
        val stats = parseYunHomeStats(JSONObject("{}"))

        assertNull(stats.validCount)
        assertNull(stats.targetCount)
        assertNull(stats.totalMileageKm)
        assertNull(stats.todayMileageKm)
    }

    @Test
    fun parsesTermRunCountAndDistance() {
        val summary = parseYunTermSummary(
            JSONObject("""{"sumNumber":"12","sumKm":"42.5"}"""),
        )

        assertEquals(12, summary.runCount)
        assertEquals(42.5, summary.totalMileageKm)
    }

    @Test
    fun termSummaryMissingCountIsNull() {
        val summary = parseYunTermSummary(JSONObject("""{"rank":[]}"""))

        assertNull(summary.runCount)
        assertNull(summary.totalMileageKm)
    }
}
