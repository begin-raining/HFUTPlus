package com.hfutplus.companion.data.repository

import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.data.local.CourseDao
import com.hfutplus.companion.data.local.toDomain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CourseRepository(private val courseDao: CourseDao) {
    val sessions: Flow<List<CourseSession>> = courseDao.observeCourses().map { courses ->
        courses.flatMap { it.toDomain() }.sortedWith(
            compareBy<CourseSession> { it.dayOfWeek }
                .thenBy { it.startPeriod }
                .thenBy { it.courseName },
        )
    }

    suspend fun clearAll() {
        courseDao.clearSessions()
        courseDao.clearCourses()
    }
}
