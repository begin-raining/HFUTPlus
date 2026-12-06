package com.hfutplus.companion.data.repository

import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.data.local.TodoDao
import com.hfutplus.companion.data.local.toDomain
import com.hfutplus.companion.data.local.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TodoRepository(private val todoDao: TodoDao) {
    val todos: Flow<List<TodoItem>> = todoDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun add(item: TodoItem): Long = todoDao.insert(item.copy(id = 0).toEntity())

    suspend fun update(item: TodoItem) = todoDao.update(item.toEntity())

    suspend fun setDone(item: TodoItem, done: Boolean) = todoDao.update(
        item.copy(isDone = done).toEntity(),
    )

    suspend fun delete(item: TodoItem) = todoDao.delete(item.toEntity())

    suspend fun clearAll() = todoDao.clear()
}
