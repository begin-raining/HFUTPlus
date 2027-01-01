package com.hfutplus.companion.data.repository

import androidx.room.withTransaction
import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.data.import.ImportedTimetable
import com.hfutplus.companion.data.local.AppDatabase
import com.hfutplus.companion.data.local.CourseEntity
import com.hfutplus.companion.data.local.SessionEntity
import com.hfutplus.companion.data.local.toDomain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class CourseRepository(private val database: AppDatabase) {
    private val courseDao = database.courseDao()

    val sessions: Flow<List<CourseSession>> = courseDao.observeCourses().map { courses ->
        courses.flatMap { it.toDomain() }.sortedWith(
            compareBy<CourseSession> { it.dayOfWeek }
                .thenBy { it.startPeriod }
                .thenBy { it.courseName },
        )
    }

    suspend fun snapshot(): List<CourseSession> = sessions.first()

    /**
     * 教务导入的写入口：整个课表在同一个 Room 事务里替换。中途异常会回滚，
     * 原有课程和待办不受影响。周末导入前由 UI 先展示差异并请用户确认。
     */
    suspend fun replaceAll(imported: ImportedTimetable) {
        database.withTransaction {
            courseDao.clearSessions()
            courseDao.clearCourses()
            val ids = courseDao.insertCourses(
                imported.courses.map { course ->
                    CourseEntity(
                        name = course.name,
                        teacher = course.teacher,
                        colorIndex = course.colorIndex,
                    )
                },
            )
            courseDao.insertSessions(
                imported.courses.flatMapIndexed { index, course ->
                    course.sessions.map { session ->
                        SessionEntity(
                            courseId = ids[index],
                            dayOfWeek = session.dayOfWeek,
                            startPeriod = session.startPeriod,
                            endPeriod = session.endPeriod,
                            room = session.room,
                            weeks = session.weeks,
                        )
                    }
                },
            )
        }
    }

    suspend fun clearAll() {
        courseDao.clearSessions()
        courseDao.clearCourses()
    }
}
