package com.hfutplus.companion.feature.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.EmptyState
import com.hfutplus.companion.core.design.PriorityPill
import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.core.model.TodoPriority
import com.hfutplus.companion.core.util.TimeUtils
import java.time.LocalDate

/**
 * “日程”页里的待办 / 收集箱子页面。它不再有独立的顶部栏，直接嵌入日程页的
 * 分段切换区域，因此“待办”和“收集箱”是同一个 Tab 下的两个真实分区。
 */
@Composable
fun TodoSection(
    container: AppContainer,
    bucket: TodoBucket,
    modifier: Modifier = Modifier,
) {
    val viewModel: TodoViewModel = viewModel(
        key = "todo-section-${bucket.name}",
        factory = TodoViewModel.factory(container.todoRepository, bucket),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var draft by rememberSaveable { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTodo by remember { mutableStateOf<TodoItem?>(null) }
    var pendingDelete by remember { mutableStateOf<TodoItem?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (bucket == TodoBucket.INBOX) {
                QuickCaptureBar(
                    value = draft,
                    onValueChange = { draft = it },
                    onSubmit = {
                        val text = draft.trim()
                        if (text.isNotEmpty()) {
                            viewModel.add(
                                title = text,
                                notes = "",
                                dueDate = null,
                                priority = TodoPriority.LOW,
                            )
                            draft = ""
                        }
                    },
                )
            }
            TodoSummaryRow(state)
            TodoFilterRow(
                selected = state.filter,
                onSelect = viewModel::setFilter,
            )
            if (state.todos.isEmpty()) {
                EmptyState(
                    title = emptyTitleFor(state.filter, bucket),
                    message = emptyMessageFor(state.filter, bucket),
                    icon = if (bucket == TodoBucket.INBOX) Icons.Rounded.Inbox else Icons.Rounded.EventNote,
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 4.dp,
                        bottom = if (bucket == TodoBucket.TODO) 94.dp else 24.dp,
                    ),
                ) {
                    items(state.todos, key = { it.id }) { todo ->
                        TodoRow(
                            todo = todo,
                            bucket = bucket,
                            onToggle = { viewModel.toggle(todo) },
                            onEdit = { editingTodo = todo },
                            onDelete = { pendingDelete = todo },
                        )
                    }
                }
            }
        }
        if (bucket == TodoBucket.TODO) {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "添加待办")
            }
        }
    }

    if (showAddDialog) {
        TodoEditorDialog(
            initial = null,
            defaultBucket = bucket,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, notes, due, priority, targetBucket ->
                viewModel.add(title, notes, due, priority, targetBucket)
                showAddDialog = false
            },
        )
    }

    editingTodo?.let { todo ->
        TodoEditorDialog(
            initial = todo,
            defaultBucket = bucket,
            onDismiss = { editingTodo = null },
            onConfirm = { title, notes, due, priority, targetBucket ->
                viewModel.update(todo, title, notes, due, priority, targetBucket)
                editingTodo = null
            },
        )
    }

    pendingDelete?.let { todo ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除${todo.bucket.label}") },
            text = { Text("确定删除“${todo.title}”吗？此操作不可撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(todo)
                        pendingDelete = null
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun QuickCaptureBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("记点想法，点 + 收进来…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            )
            IconButton(
                onClick = onSubmit,
                enabled = value.isNotBlank(),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "收进收集箱")
            }
        }
    }
}

@Composable
private fun TodoSummaryRow(state: TodoUiState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = buildString {
                append("${state.openCount} 项未完成")
                if (state.doneCount > 0) append(" · ${state.doneCount} 项已完成")
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TodoFilterRow(
    selected: TodoFilter,
    onSelect: (TodoFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TodoFilter.entries.forEach { filter ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = { Text(filter.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
    }
}

@Composable
private fun TodoRow(
    todo: TodoItem,
    bucket: TodoBucket,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val overdue = !todo.isDone && todo.dueDate != null && todo.dueDate < LocalDate.now()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Checkbox(
            checked = todo.isDone,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = MaterialTheme.colorScheme.secondary,
            ),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onEdit)
                .padding(top = 3.dp, bottom = 3.dp),
        ) {
            Text(
                text = todo.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (todo.isDone) FontWeight.Normal else FontWeight.Medium,
                textDecoration = if (todo.isDone) TextDecoration.LineThrough else null,
                color = if (todo.isDone) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (bucket == TodoBucket.TODO) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PriorityPill(todo.priority)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = todo.dueLabel(overdue),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (overdue) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            } else if (todo.priority != TodoPriority.LOW) {
                PriorityPill(todo.priority)
            }
            if (todo.notes.isNotBlank()) {
                Text(
                    text = todo.notes,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "删除",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

private fun TodoItem.dueLabel(overdue: Boolean): String {
    val date = dueDate ?: return "无日期"
    return if (overdue) {
        "逾期 ${TimeUtils.formatMonthDay(date)}"
    } else {
        TimeUtils.formatMonthDay(date)
    }
}

private fun emptyTitleFor(filter: TodoFilter, bucket: TodoBucket): String = when {
    filter == TodoFilter.DONE && bucket == TodoBucket.TODO -> "还没有已完成待办"
    filter == TodoFilter.DONE && bucket == TodoBucket.INBOX -> "还没有已处理的记录"
    filter == TodoFilter.OPEN && bucket == TodoBucket.TODO -> "没有未完成的待办"
    filter == TodoFilter.OPEN && bucket == TodoBucket.INBOX -> "收集箱空了"
    bucket == TodoBucket.TODO -> "还没有待办"
    else -> "收集箱是空的"
}

private fun emptyMessageFor(filter: TodoFilter, bucket: TodoBucket): String = when {
    filter == TodoFilter.DONE && bucket == TodoBucket.TODO -> "完成一项后会出现在这里。"
    filter == TodoFilter.DONE && bucket == TodoBucket.INBOX -> "勾选后的想法会出现在这里。"
    filter == TodoFilter.OPEN && bucket == TodoBucket.TODO -> "点右下角的 + 添加一个新安排。"
    filter == TodoFilter.OPEN && bucket == TodoBucket.INBOX -> "在上面的输入框里记下一条想法吧。"
    bucket == TodoBucket.TODO -> "点右下角的 +，记录作业、考试和生活安排。"
    else -> "把不着急、还不知道什么时候做的事先丢在这里。"
}

@Composable
private fun TodoEditorDialog(
    initial: TodoItem?,
    defaultBucket: TodoBucket,
    onDismiss: () -> Unit,
    onConfirm: (String, String, LocalDate?, TodoPriority, TodoBucket) -> Unit,
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var dateText by remember {
        mutableStateOf(initial?.dueDate?.let(TimeUtils::formatIso).orEmpty())
    }
    var priority by remember { mutableStateOf(initial?.priority ?: TodoPriority.MEDIUM) }
    var bucket by remember { mutableStateOf(initial?.bucket ?: defaultBucket) }
    val parsedDate = dateText.trim().takeIf { it.isNotEmpty() }?.let(TimeUtils::parseIsoOrNull)
    val dateError = bucket == TodoBucket.TODO &&
        dateText.trim().isNotEmpty() &&
        parsedDate == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "添加到${bucket.label}" else "编辑${bucket.label}",
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("事项") },
                    placeholder = { Text("例如：离散数学作业") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("备注（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "放到",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TodoBucket.entries.forEach { item ->
                        FilterChip(
                            selected = bucket == item,
                            onClick = { bucket = item },
                            label = { Text(item.label) },
                        )
                    }
                }
                if (bucket == TodoBucket.TODO) {
                    Spacer(Modifier.height(2.dp))
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("截止日期（可选）") },
                        placeholder = { Text(TimeUtils.formatIso(LocalDate.now())) },
                        singleLine = true,
                        isError = dateError,
                        supportingText = {
                            if (dateError) Text("格式应为 YYYY-MM-DD")
                            else Text("格式 YYYY-MM-DD；留空表示没有截止日期")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(
                        text = "收集箱不安排时间；之后需要时再改回“待办”。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "优先级",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TodoPriority.entries.forEach { item ->
                        FilterChip(
                            selected = priority == item,
                            onClick = { priority = item },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        title,
                        notes,
                        if (bucket == TodoBucket.TODO) parsedDate else null,
                        priority,
                        bucket,
                    )
                },
                enabled = title.isNotBlank() && !dateError,
            ) {
                Text(if (initial == null) "添加" else "保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
