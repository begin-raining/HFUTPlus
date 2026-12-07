package com.hfutplus.companion.data.yun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class YunTaskAssetTest {
    @Test
    fun bundledRouteParses() {
        val file = File("src/main/assets/yun/tasklist_1.json")
        assertTrue(file.exists())
        val task = YunTaskLoader.loadFromText(file.readText(Charsets.UTF_8))
        assertTrue(task.points.size > 1000)
        assertTrue(task.recordMileage > 3.0)
        assertEquals(10, task.points.chunked(10).first().size)
    }
}
