package com.hfutplus.companion.data.countdown

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CountdownItemSerializationTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun legacyManualCountdownStillDecodesAsManual() {
        val legacy = """[
            {"id":"cd1","title":"放假","date":"2027-01-20","color":"#34C759","pinned":true,"createdAt":"2026-12-01"}
        ]"""

        val items = json.decodeFromString<List<CountdownItem>>(legacy)

        val item = items.single()
        assertEquals(CountdownSource.MANUAL, item.source)
        assertEquals("", item.sourceKey)
        assertEquals("", item.subtitle)
        assertEquals("放假", item.title)
        assertTrue(item.pinned)
    }

    @Test
    fun importedExamFieldsRoundTrip() {
        val exam = CountdownItem(
            id = "exam-1",
            title = "离散数学",
            date = "2027-01-12",
            color = "#FF9F0A",
            pinned = true,
            createdAt = "2027-01-01",
            source = CountdownSource.PORTAL_EXAM,
            sourceKey = "离散数学|2027-01-12",
            subtitle = "考试 · 14:00–16:00 · 翡翠湖校区 · 二教101",
        )
        val encoded = json.encodeToString(listOf(exam))
        val decoded = json.decodeFromString<List<CountdownItem>>(encoded).single()
        assertEquals(exam, decoded)
    }
}
