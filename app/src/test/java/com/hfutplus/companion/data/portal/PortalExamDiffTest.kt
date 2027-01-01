package com.hfutplus.companion.data.portal

import com.hfutplus.companion.data.countdown.CountdownItem
import com.hfutplus.companion.data.countdown.CountdownSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PortalExamDiffTest {
    private val today = LocalDate.of(2027, 1, 1)

    private val data = PortalExam(
        name = "数据结构",
        date = LocalDate.of(2027, 1, 10),
        startTime = LocalTime.of(10, 20),
        endTime = LocalTime.of(12, 20),
        room = "二教201",
        building = "二教",
        campus = "翡翠湖校区",
    )
    private val osOld = PortalExam(
        name = "操作系统",
        date = LocalDate.of(2027, 1, 12),
        startTime = LocalTime.of(14, 0),
        endTime = LocalTime.of(16, 0),
        room = "二教101",
        building = "二教",
        campus = "翡翠湖校区",
    )
    private val osNew = osOld.copy(room = "三教302", building = "三教")
    private val compiler = PortalExam(
        name = "编译原理",
        date = LocalDate.of(2027, 1, 16),
        startTime = LocalTime.of(9, 0),
        endTime = LocalTime.of(11, 0),
        room = "四教401",
        building = "四教",
        campus = "翡翠湖校区",
    )
    private val network = PortalExam(
        name = "计算机网络",
        date = LocalDate.of(2027, 1, 14),
        startTime = LocalTime.of(14, 0),
        endTime = LocalTime.of(16, 0),
        room = "五教501",
        building = "五教",
        campus = "翡翠湖校区",
    )

    private fun examItem(
        exam: PortalExam,
        id: String,
        color: String = "#FF9F0A",
        pinned: Boolean = false,
        createdAt: String = "2026-12-01",
    ) = CountdownItem(
        id = id,
        title = exam.countdownTitle,
        date = exam.date.toString(),
        color = color,
        pinned = pinned,
        createdAt = createdAt,
        source = CountdownSource.PORTAL_EXAM,
        sourceKey = "${exam.name.lowercase()}|${exam.date}",
        subtitle = exam.countdownSubtitle,
    )

    private val manual = CountdownItem(
        id = "manual-1",
        title = "放假",
        date = "2027-01-20",
        color = "#34C759",
        createdAt = "2026-11-20",
    )

    @Test
    fun reportsOnlyExamChangesAndKeepsManualCountdowns() {
        val candidate = PortalExamCandidate(listOf(data, osNew, network), skippedRows = 1)
        val current = listOf(
            manual,
            examItem(data, id = "legacy-data", color = "#7A5AF8", pinned = true),
            examItem(osOld, id = "legacy-os", color = "#34C759"),
            examItem(compiler, id = "legacy-compiler"),
        )

        val plan = buildPortalExamImportPlan(current, candidate, today)

        assertEquals(3, plan.diff.currentExamCount)
        assertEquals(3, plan.diff.targetExamCount)
        assertEquals(1, plan.diff.skippedRows)
        assertEquals(listOf("计算机网络"), plan.diff.addedExams)
        assertEquals(listOf("操作系统"), plan.diff.changedExams)
        assertEquals(listOf("编译原理"), plan.diff.removedExams)
        assertTrue(plan.diff.hasChanges)

        assertEquals(
            listOf("2027-01-10", "2027-01-12", "2027-01-14"),
            plan.targetExamItems.map { it.date },
        )
        assertEquals(
            listOf(data.countdownSubtitle, osNew.countdownSubtitle, network.countdownSubtitle),
            plan.targetExamItems.map { it.subtitle },
        )
        assertEquals(listOf("数据结构", "操作系统", "计算机网络"), plan.targetExamItems.map { it.title })
        assertFalse(plan.targetExamItems.any { it.title == "放假" })

        val kept = plan.targetExamItems.first { it.title == data.countdownTitle }
        assertEquals("legacy-data", kept.id)
        assertEquals("#7A5AF8", kept.color)
        assertTrue(kept.pinned)
        assertEquals("2026-12-01", kept.createdAt)
        assertEquals(CountdownSource.PORTAL_EXAM, kept.source)
        assertEquals(data.countdownSubtitle, kept.subtitle)

        val newItem = plan.targetExamItems.first { it.title == network.countdownTitle }
        assertTrue(newItem.id.startsWith("exam-"))
        assertEquals(network.countdownSubtitle, newItem.subtitle)
        assertEquals(today.toString(), newItem.createdAt)
        assertEquals(CountdownSource.PORTAL_EXAM, newItem.source)
    }

    @Test
    fun sameTargetAfterApplyProducesNoChangesAndIsStable() {
        val candidate = PortalExamCandidate(listOf(data, osNew, network))
        val current = listOf(
            manual,
            examItem(data, id = "legacy-data", color = "#7A5AF8", pinned = true),
            examItem(osOld, id = "legacy-os"),
            examItem(compiler, id = "legacy-compiler"),
        )
        val first = buildPortalExamImportPlan(current, candidate, today)
        val applied = listOf(manual) + first.targetExamItems

        val second = buildPortalExamImportPlan(applied, candidate, today)

        assertFalse(second.diff.hasChanges)
        assertEquals(second.diff.currentExamCount, second.diff.targetExamCount)
        assertEquals(first.targetExamItems.map { it.id }, second.targetExamItems.map { it.id })
        assertEquals(first.targetExamItems.map { it.subtitle }, second.targetExamItems.map { it.subtitle })
        assertEquals("#7A5AF8", second.targetExamItems.first { it.title == data.countdownTitle }.color)
        assertTrue(second.targetExamItems.first { it.title == data.countdownTitle }.pinned)
    }

    @Test
    fun duplicateCourseOnSameDayGetsDistinctSourceKeys() {
        val morning = data.copy(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(10, 0))
        val afternoon = data.copy(
            startTime = LocalTime.of(14, 0),
            endTime = LocalTime.of(16, 0),
            room = "三教101",
            building = "三教",
        )
        val candidate = PortalExamCandidate(listOf(afternoon, morning))

        val plan = buildPortalExamImportPlan(emptyList(), candidate, today)

        assertEquals(2, plan.targetExamItems.size)
        assertEquals(2, plan.targetExamItems.map { it.sourceKey }.toSet().size)
        assertTrue(plan.targetExamItems.all { it.sourceKey.contains("数据结构|2027-01-10|") })
        assertEquals(2, plan.diff.addedExams.size)
    }
}
