package com.hfutplus.companion.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TimeUtilsDateParsingTest {
    private val date = LocalDate.of(2027, 1, 5)

    @Test
    fun parsesStrictIsoDate() {
        assertEquals(date, TimeUtils.parseIsoOrNull("2027-01-05"))
    }

    @Test
    fun parsesFullwidthDateTypedByChineseIme() {
        assertEquals(date, TimeUtils.parseIsoOrNull("2027－01－05"))
        assertEquals(date, TimeUtils.parseIsoOrNull("２０２７－０１－０５"))
    }

    @Test
    fun parsesDateWithSpacesAroundDashes() {
        assertEquals(date, TimeUtils.parseIsoOrNull(" 2027 – 01 – 05 "))
        assertEquals(date, TimeUtils.parseIsoOrNull("2027—01—05"))
    }

    @Test
    fun rejectsMalformedDate() {
        assertNull(TimeUtils.parseIsoOrNull("2027/01/05"))
        assertNull(TimeUtils.parseIsoOrNull("2027-13-05"))
        assertNull(TimeUtils.parseIsoOrNull(""))
    }
}
