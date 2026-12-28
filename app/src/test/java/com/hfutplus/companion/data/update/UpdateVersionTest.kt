package com.hfutplus.companion.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionTest {
    @Test
    fun comparesSemanticVersionSegments() {
        assertEquals(1, UpdateVersion.compare("v0.13.0", "0.12.0"))
        assertEquals(-1, UpdateVersion.compare("0.12.0", "v0.13.0"))
        assertEquals(0, UpdateVersion.compare("0.13", "0.13.0"))
        assertEquals(1, UpdateVersion.compare("1.0.1", "1.0.0"))
        assertEquals(-1, UpdateVersion.compare("0.10.9", "0.11.0"))
        assertEquals(0, UpdateVersion.compare("v0.13.0", "0.13.0"))
    }

    @Test
    fun releaseIsNewerThanPrerelease() {
        assertTrue(UpdateVersion.isNewer("0.13.0", "0.13.0-beta"))
        assertFalse(UpdateVersion.isNewer("0.13.0-beta", "0.13.0"))
        assertFalse(UpdateVersion.isNewer("0.13.0", "0.13.0"))
    }
}
