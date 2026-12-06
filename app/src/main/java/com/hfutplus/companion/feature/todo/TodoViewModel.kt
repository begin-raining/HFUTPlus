package com.hfutplus.companion.feature.todo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.core.model.TodoPriority
import com.hfutplus.companion.data.repository.TodoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class TodoFilter(val label: String) {
    ALL("全部"),
    OPEN("未完成"),
    DONE("已完成"),
}

data class TodoUiState(
    val todos: List<TodoItem> = emptyList(),
    val filter: TodoFilter = TodoFilter.ALL,
    val openCount: Int = 0,
    val doneCount: Int = 0,
    val isLoading: Boolean = true,
)

class TodoViewModel(
    private val todoRepository: TodoRepository,
) : ViewModel() {
    private val filter = MutableStateFlow(TodoFilter.ALL)

    val uiState = combine(todoRepository.todos, filter) { todos, activeFilter ->
        val visible = when (activeFilter) {
            TodoFilter.ALL -> todos
            TodoFilter.OPEN -> todos.filterNot { it.isDone }
            TodoFilter.DONE -> todos.filter { it.isDone }
        }
        TodoUiState(
            todos = visible,
            filter = activeFilter,
            openCount = todos.count { !it.isDone },
            doneCount = todos.count { it.isDone },
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodoUiState(),
    )

    fun setFilter(value: TodoFilter) {
        filter.value = value
    }

    fun add(title: String, notes: String, dueDate: LocalDate?, priority: TodoPriority) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            todoRepository.add(
                TodoItem(
                    id = 0,
                    title = cleanTitle,
                    notes = notes.trim(),
                    dueDate = dueDate,
                    priority = priority,
                    isDone = false,
                    createdAtEpochDay = LocalDate.now().toEpochDay(),
                ),
            )
        }
    }

    fun toggle(item: TodoItem) {
        viewModelScope.launch { todoRepository.setDone(item, !item.isDone) }
    }

    fun delete(item: TodoItem) {
        viewModelScope.launch { todoRepository.delete(item) }
    }

    companion object {
        fun factory(todoRepository: TodoRepository) = viewModelFactory {
            initializer { TodoViewModel(todoRepository) }
        }
    }
}
