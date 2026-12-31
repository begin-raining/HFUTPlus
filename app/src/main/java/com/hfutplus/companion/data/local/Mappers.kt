package com.hfutplus.companion.data.local

import com.hfutplus.companion.core.model.CampusBill
import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.core.model.TodoPriority
import com.hfutplus.companion.core.model.WeekPattern
import java.time.LocalDate

fun CourseWithSessions.toDomain(): List<CourseSession> = sessions.map { session ->
    CourseSession(
        id = session.id,
        courseId = course.id,
        courseName = course.name,
        teacher = course.teacher,
        room = session.room,
        dayOfWeek = session.dayOfWeek,
        startPeriod = session.startPeriod,
        endPeriod = session.endPeriod,
        weeks = WeekPattern(session.weeks),
        colorIndex = course.colorIndex,
    )
}

fun TodoEntity.toDomain(): TodoItem = TodoItem(
    id = id,
    title = title,
    notes = notes,
    dueDate = dueDateEpochDay?.let(LocalDate::ofEpochDay),
    priority = TodoPriority.entries.firstOrNull { it.weight == priority } ?: TodoPriority.MEDIUM,
    isDone = isDone,
    createdAtEpochDay = createdAtEpochDay,
    bucket = TodoBucket.entries.firstOrNull { it.name == bucket } ?: TodoBucket.TODO,
)

fun BillEntity.toDomain(): CampusBill = CampusBill(
    orderId = orderId,
    amountCents = amountCents,
    isIncome = isIncome,
    type = type,
    merchant = merchant,
    occurredAt = occurredAt,
    icon = icon,
)

fun TodoItem.toEntity(): TodoEntity = TodoEntity(
    id = id,
    title = title,
    notes = notes,
    dueDateEpochDay = dueDate?.toEpochDay(),
    priority = priority.weight,
    isDone = isDone,
    createdAtEpochDay = createdAtEpochDay,
    bucket = bucket.name,
)
