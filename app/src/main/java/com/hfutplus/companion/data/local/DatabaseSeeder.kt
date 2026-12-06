package com.hfutplus.companion.data.local

import android.content.Context
import androidx.room.withTransaction
import com.hfutplus.companion.core.model.TodoPriority
import com.hfutplus.companion.data.import.ImportedTimetable
import com.hfutplus.companion.data.import.TimetableJsonImporter
import java.time.LocalDate

/**
 * 首启数据。
 *
 * 课表来自学校教务系统（2026-2027 学年第一学期，学生本人账号），
 * 以 assets/timetable_2026_1.json 保存，解析器在 data/import。
 * 这样下一阶段可以直接把同一个解析器接到“导入 JSON”UI 上。
 *
 * 待办来自用户提供的 HFUT+ 截图；课程/周次以教务系统为准。
 */
object DatabaseSeeder {
    private const val TIMETABLE_ASSET = "timetable_2026_1.json"

    suspend fun seedIfEmpty(database: AppDatabase, context: Context): ImportedTimetable? {
        if (database.courseDao().countCourses() > 0) return null

        val raw = context.assets.open(TIMETABLE_ASSET)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val imported = TimetableJsonImporter().parse(raw)

        database.withTransaction {
            val ids = database.courseDao().insertCourses(
                imported.courses.map { course ->
                    CourseEntity(
                        name = course.name,
                        teacher = course.teacher,
                        colorIndex = course.colorIndex,
                    )
                },
            )
            val sessions = imported.courses.flatMapIndexed { index, course ->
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
            }
            database.courseDao().insertSessions(sessions)

            if (database.todoDao().count() == 0) {
                val today = LocalDate.of(2026, 12, 6).toEpochDay()
                database.todoDao().insertAll(
                    listOf(
                        TodoEntity(
                            title = "离散数学作业",
                            dueDateEpochDay = LocalDate.of(2026, 12, 7).toEpochDay(),
                            priority = TodoPriority.HIGH.weight,
                            createdAtEpochDay = today,
                        ),
                        TodoEntity(
                            title = "Python 上机",
                            dueDateEpochDay = LocalDate.of(2026, 12, 10).toEpochDay(),
                            priority = TodoPriority.MEDIUM.weight,
                            createdAtEpochDay = today,
                        ),
                        TodoEntity(
                            title = "6 级考试",
                            dueDateEpochDay = LocalDate.of(2026, 12, 12).toEpochDay(),
                            priority = TodoPriority.HIGH.weight,
                            createdAtEpochDay = today,
                        ),
                        TodoEntity(
                            title = "Python 上机",
                            dueDateEpochDay = LocalDate.of(2026, 12, 14).toEpochDay(),
                            priority = TodoPriority.MEDIUM.weight,
                            createdAtEpochDay = today,
                        ),
                        TodoEntity(
                            title = "下 LPL",
                            priority = TodoPriority.LOW.weight,
                            createdAtEpochDay = today,
                        ),
                        TodoEntity(
                            title = "马原考试",
                            dueDateEpochDay = LocalDate.of(2026, 12, 20).toEpochDay(),
                            priority = TodoPriority.MEDIUM.weight,
                            isDone = true,
                            createdAtEpochDay = today,
                        ),
                    ),
                )
            }
        }
        return imported
    }
}
