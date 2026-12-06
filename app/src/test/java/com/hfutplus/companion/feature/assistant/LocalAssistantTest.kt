package com.hfutplus.companion.feature.assistant

import com.hfutplus.companion.core.model.AssistantContext
import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.core.model.TodoPriority
import com.hfutplus.companion.core.model.UtilityKind
import com.hfutplus.companion.core.model.UtilityReading
import com.hfutplus.companion.core.model.WeatherSnapshot
import com.hfutplus.companion.core.model.WeekPattern
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class LocalAssistantTest {
    private val context = AssistantContext(
        courses = listOf(
            CourseSession(
                id = 1,
                courseId = 1,
                courseName = "概率论与数理统计",
                teacher = "张老师",
                room = "翠三教204",
                dayOfWeek = 1,
                startPeriod = 3,
                endPeriod = 4,
                weeks = WeekPattern("1-20"),
                colorIndex = 0,
            ),
        ),
        todos = listOf(
            TodoItem(
                id = 1,
                title = "整理概率论错题",
                notes = "",
                dueDate = LocalDate.now().plusDays(1),
                priority = TodoPriority.HIGH,
                isDone = false,
                createdAtEpochDay = 0,
            ),
        ),
        campusCardBalance = 106.23,
        electricity = UtilityReading(
            kind = UtilityKind.ELECTRICITY,
            label = "翡翠湖8号楼北楼照明",
            balance = 59.99,
            threshold = 10.0,
            updatedAt = 0,
        ),
        water = UtilityReading(
            kind = UtilityKind.WATER,
            label = "水控 · 浴池",
            balance = 1.84,
            threshold = 5.0,
            updatedAt = 0,
        ),
        weather = WeatherSnapshot(
            temperatureC = 15.0,
            weatherCode = 55,
            description = "毛毛雨",
            highC = 15.0,
            lowC = 6.0,
            rainProbability = 100,
            willRain = true,
            updatedAtEpochMillis = 0,
        ),
        semesterName = "2026-2027学年第一学期",
        week = 14,
        now = Instant.now(),
    )

    @Test
    fun `todo answer lists pending item`() {
        val answer = LocalAssistant.answer("我还有哪些待办？", context)
        assertTrue(answer.contains("整理概率论错题"))
    }

    @Test
    fun `water answer marks low balance`() {
        val answer = LocalAssistant.answer("水控余额还有多少？", context)
        assertTrue(answer.contains("1.84"))
        assertTrue(answer.contains("低于阈值"))
    }

    @Test
    fun `weather answer reminds umbrella`() {
        val answer = LocalAssistant.answer("今天要带伞吗？", context)
        assertTrue(answer.contains("毛毛雨"))
        assertTrue(answer.contains("记得带伞"))
    }

    @Test
    fun `summary includes courses and todos`() {
        val summary = LocalAssistant.summary(context)
        assertTrue(summary.contains("本周 1 节课"))
        assertTrue(summary.contains("待办 1 项"))
    }

    @Test
    fun `preview includes sent sections`() {
        val preview = LocalAssistant.preview(context)
        assertTrue(preview.contains("本周课程"))
        assertTrue(preview.contains("校园卡余额"))
        assertTrue(preview.contains("降雨概率"))
    }
}
