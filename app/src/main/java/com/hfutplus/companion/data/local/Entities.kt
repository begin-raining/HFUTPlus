package com.hfutplus.companion.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val teacher: String = "",
    val colorIndex: Int = 0,
)

@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("courseId")],
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val room: String = "",
    val weeks: String = "1-20",
)

@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey val orderId: String,
    val amountCents: Long,
    val isIncome: Boolean,
    val type: String,
    val merchant: String,
    val occurredAt: String,
    val icon: String,
    val cachedAtEpochMillis: Long,
)

@Entity(tableName = "todos")
data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val dueDateEpochDay: Long? = null,
    val priority: Int = 2,
    val isDone: Boolean = false,
    val createdAtEpochDay: Long = 0,
    @ColumnInfo(defaultValue = "TODO")
    val bucket: String = "TODO",
)
