package com.hfutplus.companion.feature.portal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.Blue
import com.hfutplus.companion.core.design.EmptyState
import com.hfutplus.companion.core.design.Green
import com.hfutplus.companion.core.design.Orange
import com.hfutplus.companion.core.design.headerBrush
import com.hfutplus.companion.data.portal.PortalGradeCourse
import com.hfutplus.companion.data.portal.PortalGradeSemester
import com.hfutplus.companion.data.portal.PortalGradeStats
import java.util.Locale

/**
 * 教务成绩单：复用统一身份认证的只读会话，按学期读取成绩，本地筛选和排序。
 * 不保存成绩、不做绩点模拟、不修改教务系统。
 */
@Composable
fun GradesScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenPortalSync: () -> Unit,
) {
    val viewModel: GradesViewModel = viewModel(
        factory = GradesViewModel.factory(container.portalRepository),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf(GradeStatusFilter.ALL) }
    var sort by rememberSaveable { mutableStateOf(GradeSort.DEFAULT) }
    var detailCourse by remember { mutableStateOf<PortalGradeCourse?>(null) }

    // 切换学期时重置筛选，避免上学期“只看未出分”让新列表直接为空。
    LaunchedEffect(state.selectedSemester?.id) {
        query = ""
        status = GradeStatusFilter.ALL
        sort = GradeSort.DEFAULT
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        GradesHeader(
            loading = state.loading,
            onBack = onBack,
            onRefresh = viewModel::refresh,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                state.loading && state.semesters.isEmpty() -> {
                    CenteredLoading("正在读取成绩…")
                }

                state.error != null && state.semesters.isEmpty() -> {
                    GradeInitialError(
                        message = state.error.orEmpty(),
                        sessionExpired = state.sessionExpired,
                        onRetry = viewModel::refresh,
                        onOpenPortalSync = onOpenPortalSync,
                    )
                }

                state.semesters.isEmpty() && state.loaded -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            title = "暂无可查成绩",
                            message = "教务系统没有返回已出分的学期。可以稍后刷新，或先到教务同步确认登录状态。",
                            icon = Icons.Rounded.School,
                        )
                    }
                }

                else -> {
                    val selected = state.selectedSemester
                    val filtered = remember(state.sheet.courses, query, status, sort) {
                        filterAndSortGrades(
                            courses = state.sheet.courses,
                            query = query,
                            status = status,
                            sort = sort,
                        )
                    }
                    GradesListContent(
                        state = state,
                        filtered = filtered,
                        query = query,
                        status = status,
                        sort = sort,
                        onQueryChange = { query = it },
                        onStatusChange = { status = it },
                        onSortChange = { sort = it },
                        onSelectSemester = viewModel::selectSemester,
                        onRefresh = viewModel::refresh,
                        onOpenPortalSync = onOpenPortalSync,
                        onOpenCourse = { detailCourse = it },
                        selectedSemesterLabel = selected?.name.orEmpty(),
                    )
                }
            }
        }
    }

    detailCourse?.let { course ->
        GradeDetailDialog(course = course, onDismiss = { detailCourse = null })
    }
}

@Composable
private fun GradesHeader(
    loading: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBrush()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "成绩单",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "统一身份认证 → 教务系统 · 只读",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onRefresh,
                enabled = !loading,
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新成绩单")
                }
            }
        }
    }
}

@Composable
private fun CenteredLoading(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.size(14.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GradeInitialError(
    message: String,
    sessionExpired: Boolean,
    onRetry: () -> Unit,
    onOpenPortalSync: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(
            title = "成绩单读取失败",
            message = if (sessionExpired) {
                "$message\n登录后返回本页重新读取。"
            } else {
                message
            },
            icon = Icons.Rounded.WarningAmber,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (sessionExpired) {
                OutlinedButton(onClick = onOpenPortalSync) {
                    Text("去教务登录")
                }
            }
            Button(onClick = onRetry) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("重试")
            }
        }
    }
}

@Composable
private fun GradesListContent(
    state: GradesUiState,
    filtered: List<PortalGradeCourse>,
    query: String,
    status: GradeStatusFilter,
    sort: GradeSort,
    onQueryChange: (String) -> Unit,
    onStatusChange: (GradeStatusFilter) -> Unit,
    onSortChange: (GradeSort) -> Unit,
    onSelectSemester: (PortalGradeSemester) -> Unit,
    onRefresh: () -> Unit,
    onOpenPortalSync: () -> Unit,
    onOpenCourse: (PortalGradeCourse) -> Unit,
    selectedSemesterLabel: String,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "summary") {
            GradeSummaryCard(
                state = state,
                selectedSemesterLabel = selectedSemesterLabel,
                onSelectSemester = onSelectSemester,
            )
        }
        state.error?.let { message ->
            item(key = "error") {
                GradeInlineError(
                    message = message,
                    sessionExpired = state.sessionExpired,
                    onRetry = onRefresh,
                    onOpenPortalSync = onOpenPortalSync,
                )
            }
        }
        if (state.loading) {
            item(key = "loading") {
                GradeLoadingPanel()
            }
        } else if (state.error == null) {
            if (state.sheet.courses.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        title = "本学期暂无成绩",
                        message = "这个学期还没有已出分的课程，可以切换学期查看。",
                        icon = Icons.Rounded.School,
                    )
                }
            } else {
                item(key = "controls") {
                    GradeControls(
                        query = query,
                        status = status,
                        sort = sort,
                        pendingCount = state.sheet.stats.pendingCount,
                        onQueryChange = onQueryChange,
                        onStatusChange = onStatusChange,
                        onSortChange = onSortChange,
                    )
                }
                if (filtered.isEmpty()) {
                    item(key = "no-match") {
                        EmptyState(
                            title = "没有匹配的课程",
                            message = "换一个关键词或筛选条件试试。",
                            icon = Icons.Rounded.Search,
                        )
                    }
                } else {
                    itemsIndexed(
                        items = filtered,
                        key = { index, course ->
                            "${course.code}|${course.className}|${course.name}|$index"
                        },
                    ) { _, course ->
                        GradeCourseRow(course = course, onClick = { onOpenCourse(course) })
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeSummaryCard(
    state: GradesUiState,
    selectedSemesterLabel: String,
    onSelectSemester: (PortalGradeSemester) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box {
                OutlinedButton(
                    onClick = { menuExpanded = true },
                    enabled = state.semesters.size > 1 && !state.loading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = selectedSemesterLabel.ifBlank { "选择学期" },
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = "切换学期")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    state.semesters.forEach { semester ->
                        DropdownMenuItem(
                            text = { Text(semester.name) },
                            onClick = {
                                menuExpanded = false
                                onSelectSemester(semester)
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.size(14.dp))
            GradeStatsRow(state.sheet.stats)
            Spacer(Modifier.size(8.dp))
            Text(
                text = "已出分 ${state.sheet.stats.gradedCount} 门 · 未出分 ${state.sheet.stats.pendingCount} 门",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "加权均分只统计有绩点的数字成绩；绩点 0 也会计入平均绩点。成绩只在本次页面读取，不保存。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun GradeStatsRow(stats: PortalGradeStats) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GradeStatCell(
            value = stats.weightedAverage?.let { String.format(Locale.CHINA, "%.1f", it) } ?: "—",
            label = "加权均分",
            modifier = Modifier.weight(1f),
        )
        GradeStatCell(
            value = stats.gpa?.let { String.format(Locale.CHINA, "%.2f", it) } ?: "—",
            label = "平均绩点",
            modifier = Modifier.weight(1f),
        )
        GradeStatCell(
            value = formatCredit(stats.totalCredits),
            label = "总学分",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun GradeStatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GradeControls(
    query: String,
    status: GradeStatusFilter,
    sort: GradeSort,
    pendingCount: Int,
    onQueryChange: (String) -> Unit,
    onStatusChange: (GradeStatusFilter) -> Unit,
    onSortChange: (GradeSort) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("搜索课程名称或代码") },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null)
            },
            singleLine = true,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val filters = if (pendingCount > 0) GradeStatusFilter.entries else listOf(GradeStatusFilter.ALL)
            filters.forEach { filter ->
                FilterChip(
                    selected = status == filter,
                    onClick = {
                        onStatusChange(
                            if (pendingCount == 0) GradeStatusFilter.ALL else filter,
                        )
                    },
                    label = { Text(filter.label) },
                )
            }
            GradeSortMenu(sort = sort, onSortChange = onSortChange)
        }
    }
}

@Composable
private fun GradeSortMenu(
    sort: GradeSort,
    onSortChange: (GradeSort) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) {
            Text("排序：${sort.label}")
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            GradeSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        expanded = false
                        onSortChange(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun GradeCourseRow(
    course: PortalGradeCourse,
    onClick: () -> Unit,
) {
    val sub = buildList {
        add("学分 ${formatCredit(course.credit)}")
        when {
            course.isPending -> add("成绩未出")
            course.hasGradePoint -> add("绩点 ${formatPoint(course.gradePoint!!)}")
            else -> add("不计绩点")
        }
    }.joinToString(" · ")
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = course.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = course.grade ?: "—",
                style = MaterialTheme.typography.titleLarge,
                color = gradeColor(course),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun gradeColor(course: PortalGradeCourse): Color {
    if (course.isPending) return MaterialTheme.colorScheme.onSurfaceVariant
    val numeric = course.numericGrade ?: return Blue
    return when {
        numeric >= 80.0 -> Green
        numeric >= 60.0 -> Orange
        else -> MaterialTheme.colorScheme.error
    }
}

@Composable
private fun GradeInlineError(
    message: String,
    sessionExpired: Boolean,
    onRetry: () -> Unit,
    onOpenPortalSync: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                )
            }
            if (sessionExpired) {
                Text(
                    text = "登录后返回本页重新读取；成绩单不会修改教务数据。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (sessionExpired) {
                    TextButton(onClick = onOpenPortalSync) {
                        Text("去教务登录")
                    }
                }
                TextButton(onClick = onRetry) {
                    Text("重试")
                }
            }
        }
    }
}

@Composable
private fun GradeLoadingPanel() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.size(12.dp))
            Text(
                text = "正在读取成绩…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GradeDetailDialog(
    course: PortalGradeCourse,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(course.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GradeDetailLine("课程代码", course.code.ifBlank { "—" })
                GradeDetailLine("教学班", course.className.ifBlank { "—" })
                GradeDetailLine("学分", formatCredit(course.credit))
                GradeDetailLine(
                    "绩点",
                    if (course.isPending) "未出分" else course.gradePoint?.let(::formatPoint) ?: "—",
                )
                GradeDetailLine("总评成绩", course.grade ?: "未出分")
                if (course.detail.isNotBlank()) {
                    Text(
                        text = "成绩构成",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    Text(
                        text = course.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "成绩只来自教务系统，本次只读显示；不会回写或修改。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

@Composable
private fun GradeDetailLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun formatCredit(value: Double): String {
    return if (value == value.toLong().toDouble()) {
        String.format(Locale.CHINA, "%.0f", value)
    } else {
        String.format(Locale.CHINA, "%.1f", value)
    }
}

private fun formatPoint(value: Double): String {
    return String.format(Locale.CHINA, "%.1f", value)
}
