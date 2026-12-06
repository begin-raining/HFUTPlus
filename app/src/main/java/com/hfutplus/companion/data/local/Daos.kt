package com.hfutplus.companion.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CourseWithSessions(
    @Embedded val course: CourseEntity,
    @Relation(parentColumn = "id", entityColumn = "courseId")
    val sessions: List<SessionEntity>,
)

@Dao
interface CourseDao {
    @Transaction
    @Query("SELECT * FROM courses ORDER BY name")
    fun observeCourses(): Flow<List<CourseWithSessions>>

    @Query("SELECT COUNT(*) FROM courses")
    suspend fun countCourses(): Int

    @Insert
    suspend fun insertCourse(course: CourseEntity): Long

    @Insert
    suspend fun insertCourses(courses: List<CourseEntity>): List<Long>

    @Insert
    suspend fun insertSessions(sessions: List<SessionEntity>)

    @Query("DELETE FROM courses")
    suspend fun clearCourses()

    @Query("DELETE FROM sessions")
    suspend fun clearSessions()
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills ORDER BY occurredAt DESC")
    fun observeAll(): Flow<List<BillEntity>>

    @Query("SELECT COUNT(*) FROM bills")
    suspend fun count(): Int

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun upsertAll(bills: List<BillEntity>)

    @Query("DELETE FROM bills")
    suspend fun clear()
}

@Dao
interface TodoDao {
    @Query(
        """
        SELECT * FROM todos
        ORDER BY isDone ASC,
                 CASE WHEN dueDateEpochDay IS NULL THEN 1 ELSE 0 END ASC,
                 dueDateEpochDay ASC,
                 priority DESC,
                 id DESC
        """,
    )
    fun observeAll(): Flow<List<TodoEntity>>

    @Query("SELECT COUNT(*) FROM todos")
    suspend fun count(): Int

    @Insert
    suspend fun insert(todo: TodoEntity): Long

    @Insert
    suspend fun insertAll(todos: List<TodoEntity>)

    @Update
    suspend fun update(todo: TodoEntity)

    @Delete
    suspend fun delete(todo: TodoEntity)

    @Query("DELETE FROM todos")
    suspend fun clear()
}
