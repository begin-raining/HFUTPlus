package com.hfutplus.companion

import com.hfutplus.companion.core.model.WeekPattern
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekPatternTest {
    @Test
    fun rangeIncludesBoundaries() {
        val pattern = WeekPattern("1-16")
        assertTrue(pattern.isActive(1))
        assertTrue(pattern.isActive(16))
        assertFalse(pattern.isActive(17))
    }

    @Test
    fun oddWeeksWork() {
        val pattern = WeekPattern("1-16单")
        assertTrue(pattern.isActive(1))
        assertFalse(pattern.isActive(2))
        assertTrue(pattern.isActive(15))
    }

    @Test
    fun evenWeeksWork() {
        val pattern = WeekPattern("1-16双")
        assertFalse(pattern.isActive(1))
        assertTrue(pattern.isActive(2))
        assertTrue(pattern.isActive(16))
    }

    @Test
    fun commaSeparatedSegmentsWork() {
        val pattern = WeekPattern("1,3,5-9")
        assertTrue(pattern.isActive(1))
        assertFalse(pattern.isActive(2))
        assertTrue(pattern.isActive(7))
        assertFalse(pattern.isActive(10))
    }

    @Test
    fun blankMeansAllWeeks() {
        assertTrue(WeekPattern("").isActive(3))
    }
}
