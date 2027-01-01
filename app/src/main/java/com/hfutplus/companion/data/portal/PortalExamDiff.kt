package com.hfutplus.companion.data.portal

import com.hfutplus.companion.data.countdown.CountdownItem
import com.hfutplus.companion.data.countdown.CountdownSource
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private const val EXAM_COUNTDOWN_COLOR = "#FF9F0A"

/**
 * 考试同步的差异预览，只比较来源为教务考试的倒数日。
 * 手动倒数日的数量、标题、颜色都不进入这里，导入时也不会被替换。
 */
data class PortalExamDiff(
    val currentExamCount: Int,
    val targetExamCount: Int,
    val addedExams: List<String>,
    val changedExams: List<String>,
    val removedExams: List<String>,
    val skippedRows: Int = 0,
) {
    val hasChanges: Boolean
        get() = addedExams.isNotEmpty() || changedExams.isNotEmpty() || removedExams.isNotEmpty()
}

/**
 * targetExamItems 是应用后应存在的全部教务考试倒数日，已经兼容本地已有的
 * 颜色、置顶状态和 id；调用方只需把它和原手动条目合并后一次性替换。
 */
data class PortalExamImportPlan(
    val diff: PortalExamDiff,
    val targetExamItems: List<CountdownItem>,
)

private data class KeyedExam(
    val exam: PortalExam,
    val sourceKey: String,
)

private fun PortalExam.baseKey(): String =
    "${normalizeExamName(name)}|$date"

private fun normalizeExamName(value: String): String =
    value.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

private fun List<PortalExam>.sortedForSync(): List<PortalExam> = sortedWith(
    compareBy<PortalExam> { it.date }
        .thenBy { it.startTime }
        .thenBy { it.endTime }
        .thenBy { it.name },
)

/**
 * 同一门课同一天出现多场考试时，用起止时间区分；仍然重复时再按出现次序加序号。
 * 绝大多数情况下 sourceKey 只是“规范化课程名|日期”，改考场/时间仍能更新同一条。
 */
private fun keyedExams(exams: List<PortalExam>): List<KeyedExam> {
    val sorted = exams.sortedForSync()
    val baseGroups = sorted.groupBy { it.baseKey() }
    val used = mutableMapOf<String, Int>()
    return sorted.map { exam ->
        val base = exam.baseKey()
        val candidate = if (baseGroups[base].orEmpty().size > 1) {
            "$base|${exam.startTime}-${exam.endTime}"
        } else {
            base
        }
        val occurrence = (used[candidate] ?: 0) + 1
        used[candidate] = occurrence
        KeyedExam(
            exam = exam,
            sourceKey = if (occurrence > 1) "$candidate#$occurrence" else candidate,
        )
    }
}

fun buildPortalExamImportPlan(
    currentItems: List<CountdownItem>,
    candidate: PortalExamCandidate,
    today: LocalDate = LocalDate.now(),
): PortalExamImportPlan {
    val currentExams = currentItems.filter { it.source == CountdownSource.PORTAL_EXAM }
    val currentByKey = currentExams.filter { it.sourceKey.isNotBlank() }.associateBy { it.sourceKey }
    val keyed = keyedExams(candidate.exams)
    val targetKeys = keyed.map { it.sourceKey }.toSet()

    val addedLabels = mutableListOf<String>()
    val changedLabels = mutableListOf<String>()
    val targetItems = keyed.map { (exam, sourceKey) ->
        val existing = currentByKey[sourceKey]
        val target = CountdownItem(
            id = existing?.id ?: "exam-${UUID.nameUUIDFromBytes(sourceKey.toByteArray(Charsets.UTF_8))}",
            title = exam.countdownTitle,
            date = exam.date.toString(),
            color = existing?.color ?: EXAM_COUNTDOWN_COLOR,
            pinned = existing?.pinned ?: false,
            createdAt = existing?.createdAt?.takeIf { it.isNotBlank() } ?: today.toString(),
            source = CountdownSource.PORTAL_EXAM,
            sourceKey = sourceKey,
            subtitle = exam.countdownSubtitle,
        )
        val label = exam.countdownTitle
        if (existing == null) {
            addedLabels += label
        } else if (!sameManagedContent(existing, target)) {
            changedLabels += label
        }
        target
    }
    val removedLabels = currentExams
        .filter { it.sourceKey.isBlank() || it.sourceKey !in targetKeys }
        .sortedWith(compareBy<CountdownItem> { it.date }.thenBy { it.title })
        .map { it.title }

    return PortalExamImportPlan(
        diff = PortalExamDiff(
            currentExamCount = currentExams.size,
            targetExamCount = candidate.exams.size,
            addedExams = addedLabels,
            changedExams = changedLabels,
            removedExams = removedLabels,
            skippedRows = candidate.skippedRows,
        ),
        targetExamItems = targetItems,
    )
}

private fun sameManagedContent(existing: CountdownItem, target: CountdownItem): Boolean =
    existing.title.trim() == target.title.trim() &&
        existing.date.trim() == target.date.trim() &&
        existing.subtitle.trim() == target.subtitle.trim()
