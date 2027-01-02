package com.hfutplus.companion.feature.study

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.EmptyState
import com.hfutplus.companion.core.design.headerBrush
import com.hfutplus.companion.core.model.StudyCourse
import com.hfutplus.companion.core.model.StudyCourseware
import com.hfutplus.companion.core.model.StudyNotice
import com.hfutplus.companion.core.model.StudyTab
import com.hfutplus.companion.core.model.StudyWork
import com.hfutplus.companion.core.model.StudyWorkStatus
import com.hfutplus.companion.core.util.TimeUtils
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun StudyScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: StudyViewModel = viewModel(
        factory = StudyViewModel.factory(
            container.studyRepository,
            container.courseRepository,
            container.settingsRepository,
            container.studyTabRequestStore,
            container.yuketangManualLogStore,
            container.studyCookieJar,
        ),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showLogin by rememberSaveable { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    val openYuketang: () -> Unit = {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.yuketang.cn/web")),
            )
        } catch (_: Exception) {
            Toast.makeText(context, "没有可打开雨课堂网页的应用", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(state.loggedIn) {
        if (state.loggedIn) showLogin = false
    }
    if (showLogin) {
        StudyLoginScreen(
            cookieJar = container.studyCookieJar,
            isLoggingIn = state.isLoggingIn,
            loginError = state.loginError,
            onCancel = {
                viewModel.clearLoginError()
                showLogin = false
            },
            onComplete = { cookies -> viewModel.completeLogin(cookies) },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
    ) {
        StudyHeader(
            state = state,
            onBack = onBack,
            onRefresh = viewModel::refresh,
            onLogout = { showLogoutConfirm = true },
        )
        StudyTabRow(selected = state.selectedTab, onSelect = viewModel::selectTab)
        val loading = when (state.selectedTab) {
            StudyTab.WORKS -> state.worksLoading || (state.coursesLoading && !state.coursesLoaded)
            StudyTab.NOTICES -> state.noticesLoading
            StudyTab.COURSEWARE -> state.coursesLoading || state.coursewareLoading
            StudyTab.YUKETANG -> false
        }
        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (state.error != null && state.selectedTab != StudyTab.YUKETANG) {
            StudyErrorBanner(message = state.error.orEmpty(), onRetry = viewModel::refresh)
        }
        if (state.selectedTab == StudyTab.WORKS && state.warnings.isNotEmpty()) {
            StudyWarningBanner(warnings = state.warnings)
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (state.selectedTab != StudyTab.YUKETANG && !state.loggedIn) {
                StudyLoginPrompt(
                    sessionExpired = state.sessionExpired,
                    isLoggingIn = state.isLoggingIn,
                    onLogin = {
                        viewModel.clearLoginError()
                        showLogin = true
                    },
                )
            } else {
                when (state.selectedTab) {
                    StudyTab.WORKS -> WorksTab(state)
                    StudyTab.NOTICES -> NoticesTab(state)
                    StudyTab.COURSEWARE -> CoursewareTab(state, viewModel)
                    StudyTab.YUKETANG -> YuketangTab(
                        state = state,
                        onToggleManualMark = viewModel::toggleManualMark,
                        onOpenYuketang = openYuketang,
                    )
                }
            }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("退出学习通？") },
            text = {
                Text("只会清除本机保存的学习通登录 Cookie 和页面中的学习通数据；课表、待办、雨课堂手动勾选不受影响。")
            },
            confirmButton = {
                Button(onClick = {
                    showLogoutConfirm = false
                    viewModel.logout()
                }) { Text("退出") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun StudyHeader(
    state: StudyUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBrush()),
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("教学平台", style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (state.loggedIn) "学习通只读 · 雨课堂手动助手" else "学习通只读 · 雨课堂无需登录",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.loggedIn) {
                if (state.selectedTab != StudyTab.YUKETANG) {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新当前页")
                    }
                }
                IconButton(onClick = onLogout) {
                    Icon(Icons.Rounded.Logout, contentDescription = "退出学习通")
                }
            }
        }
    }
}

@Composable
private fun StudyTabRow(
    selected: StudyTab,
    onSelect: (StudyTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StudyTab.entries.forEach { tab ->
            FilterChip(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                label = { Text(tab.label, maxLines = 1) },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
    }
}

@Composable
private fun StudyErrorBanner(
    message: String,
    onRetry: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = onRetry) { Text("重试") }
        }
    }
}

@Composable
private fun StudyWarningBanner(warnings: List<String>) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = warnings.take(3).joinToString("\n"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StudyLoginPrompt(
    sessionExpired: Boolean,
    isLoggingIn: Boolean,
    onLogin: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    if (sessionExpired) "学习通会话已过期" else "连接学习通",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "登录后只读读取本人账号的作业、通知和教师课件。App 不保存手机号或密码；Cookie 用 Android Keystore 加密保存，可随时退出。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "• 作业：课程作业列表、状态与截止时间\n" +
                        "• 通知：学习通收件箱\n" +
                        "• 课件：教师课件文件和文件夹",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onLogin,
                    enabled = !isLoggingIn,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isLoggingIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("正在校验登录…")
                    } else {
                        Text("登录学习通")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "雨课堂页签不需要学习通登录，也不会自动签到。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WorksTab(state: StudyUiState) {
    if (state.worksLoading && state.works.isEmpty()) {
        CenterLoading("正在读取作业清单…")
        return
    }
    if (state.works.isEmpty()) {
        EmptyState(
            title = "还没有作业",
            message = if (state.worksLoaded) {
                "学习通当前没有可见作业，或课程教师尚未发布作业。下拉/刷新可重新读取。"
            } else {
                "点右上角刷新读取学习通作业。"
            },
            icon = Icons.Rounded.School,
        )
        return
    }
    val todo = state.works.count { it.status == StudyWorkStatus.TODO }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "works-summary") {
            Text(
                "共 ${state.works.size} 项 · 未交 $todo 项" +
                    if (state.warnings.isNotEmpty()) " · 部分课程读取失败" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(state.works, key = { it.key }) { work ->
            WorkCard(work)
        }
    }
}

private enum class WorkUrgency { OVERDUE, SOON, NORMAL, NONE }

@Composable
private fun WorkCard(work: StudyWork) {
    val due = work.dueAtMillis
    val now = System.currentTimeMillis()
    val urgency = when {
        due == null -> WorkUrgency.NONE
        due < now && (work.status == StudyWorkStatus.TODO ||
            work.status == StudyWorkStatus.UNKNOWN) -> WorkUrgency.OVERDUE
        due >= now && due - now <= 24 * 60 * 60 * 1000L -> WorkUrgency.SOON
        else -> WorkUrgency.NORMAL
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = work.courseName.ifBlank { "学习通课程" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                WorkStatusBadge(work.status)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = work.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = workDueLabel(work, now),
                    style = MaterialTheme.typography.labelSmall,
                    color = when (urgency) {
                        WorkUrgency.OVERDUE -> MaterialTheme.colorScheme.error
                        WorkUrgency.SOON -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (work.score.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "得分 ${work.score}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}

@Composable
private fun WorkStatusBadge(status: StudyWorkStatus) {
    val (container, content) = when (status) {
        StudyWorkStatus.TODO -> MaterialTheme.colorScheme.primaryContainer to
            MaterialTheme.colorScheme.onPrimaryContainer
        StudyWorkStatus.EXPIRED -> MaterialTheme.colorScheme.errorContainer to
            MaterialTheme.colorScheme.onErrorContainer
        StudyWorkStatus.SUBMITTED -> MaterialTheme.colorScheme.surfaceVariant to
            MaterialTheme.colorScheme.onSurfaceVariant
        StudyWorkStatus.GRADED -> MaterialTheme.colorScheme.secondaryContainer to
            MaterialTheme.colorScheme.onSecondaryContainer
        StudyWorkStatus.UNKNOWN -> MaterialTheme.colorScheme.surfaceVariant to
            MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = container, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun NoticesTab(state: StudyUiState) {
    if (state.noticesLoading && state.notices.isEmpty()) {
        CenterLoading("正在读取学习通通知…")
        return
    }
    if (state.notices.isEmpty()) {
        EmptyState(
            title = "暂时没有学习通通知",
            message = if (state.noticesLoaded) "收件箱目前为空。" else "点右上角刷新读取。",
            icon = Icons.Rounded.WarningAmber,
        )
        return
    }
    val unread = state.notices.count { !it.isRead }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "notices-summary") {
            Text(
                "共 ${state.notices.size} 条 · 未读 $unread 条",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(state.notices, key = { it.id }) { notice ->
            NoticeCard(notice)
        }
    }
}

@Composable
private fun NoticeCard(notice: StudyNotice) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                if (!notice.isRead) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = notice.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (!notice.isRead) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "未读",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (notice.content.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = notice.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (notice.sentAt.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = notice.sentAt,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CoursewareTab(
    state: StudyUiState,
    viewModel: StudyViewModel,
) {
    val levels = state.coursewareLevels
    if (levels.isEmpty()) {
        if (state.coursewareLoading || (state.coursesLoading && state.courses.isEmpty())) {
            CenterLoading("正在读取课件列表…")
            return
        }
        if (state.courses.isEmpty()) {
            EmptyState(
                title = "还没有学习通课程",
                message = if (state.coursesLoaded) "学习通账号下没有可读取的课程。" else "点右上角刷新读取课程列表。",
                icon = Icons.Rounded.School,
            )
            return
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "courseware-course-hint") {
                Text(
                    "选择一门课程查看教师课件。课件目录只读展示，不在本页下载文件。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(state.courses, key = { it.courseId + "_" + it.classId }) { course ->
                CourseRow(course = course, onClick = { viewModel.openCourseware(course) })
            }
        }
        return
    }

    val current = levels.last()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "courseware-crumb") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = viewModel::backCourseware,
                    enabled = !state.coursewareLoading,
                ) {
                    Icon(
                        Icons.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (levels.size > 1) "上一级" else "课程列表")
                }
                Text(
                    text = levels.joinToString(" / ") { it.title },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (current.items.isEmpty()) {
            item(key = "courseware-empty") {
                EmptyState(
                    title = if (state.coursewareLoading) "正在读取…" else "这里没有课件",
                    message = "该课程或文件夹当前为空。",
                    icon = Icons.Rounded.Folder,
                )
            }
        } else {
            itemsIndexed(
                current.items,
                key = { index, item ->
                    "${item.dataId}|${item.name}|${item.isFolder}|$index"
                },
            ) { _, item ->
                if (item.isFolder) {
                    CoursewareFolderRow(item = item, enabled = !state.coursewareLoading) {
                        viewModel.openCoursewareFolder(item)
                    }
                } else {
                    CoursewareFileRow(item)
                }
            }
        }
    }
}

@Composable
private fun CourseRow(
    course: StudyCourse,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.School,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    course.name.ifBlank { "未命名课程" },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (course.teacher.isNotBlank()) {
                    Text(
                        course.teacher,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CoursewareFolderRow(
    item: StudyCourseware,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "文件夹",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CoursewareFileRow(item: StudyCourseware) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val meta = listOfNotNull(
                    item.fileType.takeIf { it.isNotBlank() },
                    item.sizeLabel.takeIf { it.isNotBlank() && it != "-" },
                    item.creator.takeIf { it.isNotBlank() },
                    item.createdAt.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun YuketangTab(
    state: StudyUiState,
    onToggleManualMark: (Long) -> Unit,
    onOpenYuketang: () -> Unit,
) {
    val now by produceState(initialValue = LocalTime.now()) {
        while (true) {
            delay(30_000)
            value = LocalTime.now()
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "ykt-info") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("雨课堂手动签到助手", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "这里只展示课表里的今天课程，并记录你自己勾选的“已手动签到”。" +
                            "本页不会登录雨课堂、不会自动签到或提交任何签到请求；" +
                            "请打开官方页面/App，由你本人完成签到。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onOpenYuketang) {
                        Icon(
                            Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("打开雨课堂网页")
                    }
                }
            }
        }
        item(key = "ykt-today-title") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "今天课程",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    formatToday(state.today) + " · 共 ${state.todayClasses.size} 节",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val classes = state.todayClasses
        if (classes.isEmpty()) {
            item(key = "ykt-empty") {
                EmptyState(
                    title = "今天没有课",
                    message = "没有需要关注的课程；临时调课、线上课或签到安排以老师通知为准。",
                    icon = Icons.Rounded.School,
                )
            }
        } else {
            items(classes, key = { it.sessionId }) { slot ->
                ManualClassCard(
                    slot = slot,
                    now = now,
                    onToggle = { onToggleManualMark(slot.sessionId) },
                )
            }
        }
        item(key = "ykt-footnote") {
            Text(
                "说明：勾选只保存在本机，用来提醒自己已经去官方页面手动完成；" +
                    "不代表雨课堂后台的出勤记录，也不可替代老师公布的签到结果。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
        }
    }
}

private enum class ClassPhase(val label: String) {
    ONGOING("正在上课"),
    UPCOMING("即将上课"),
    LATER("未开始"),
    ENDED("已结束"),
}

private fun classPhase(now: LocalTime, start: LocalTime, end: LocalTime): ClassPhase = when {
    !now.isBefore(end) -> ClassPhase.ENDED
    !now.isBefore(start) -> ClassPhase.ONGOING
    !now.isBefore(start.minusMinutes(30)) -> ClassPhase.UPCOMING
    else -> ClassPhase.LATER
}

@Composable
private fun ManualClassCard(
    slot: com.hfutplus.companion.core.model.StudyClassSlot,
    now: LocalTime,
    onToggle: () -> Unit,
) {
    val phase = classPhase(now, slot.start, slot.end)
    val highlighted = phase == ClassPhase.ONGOING || phase == ClassPhase.UPCOMING
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    slot.courseName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                ClassPhaseBadge(phase)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "${slot.start.format(TIME_FORMAT)}–${slot.end.format(TIME_FORMAT)}" +
                    " · 第${slot.startPeriod}-${slot.endPeriod}节",
                style = MaterialTheme.typography.bodySmall,
            )
            val details = listOfNotNull(
                slot.room.takeIf { it.isNotBlank() },
                slot.teacher.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (details.isNotBlank()) {
                Text(
                    details,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = slot.manualMarked, onCheckedChange = { onToggle() })
                Text(
                    if (slot.manualMarked) "已手动签到（仅本机记录）" else "我已手动签到（仅本机记录）",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (slot.manualMarked) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ClassPhaseBadge(phase: ClassPhase) {
    val colors = when (phase) {
        ClassPhase.ONGOING -> MaterialTheme.colorScheme.primaryContainer to
            MaterialTheme.colorScheme.onPrimaryContainer
        ClassPhase.UPCOMING -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f) to
            MaterialTheme.colorScheme.tertiary
        ClassPhase.ENDED -> MaterialTheme.colorScheme.surfaceVariant to
            MaterialTheme.colorScheme.onSurfaceVariant
        ClassPhase.LATER -> MaterialTheme.colorScheme.surfaceVariant to
            MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = colors.first, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = phase.label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.second,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CenterLoading(label: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(8.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val DATE_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.ROOT)

private fun formatToday(date: LocalDate): String =
    "${date.monthValue}月${date.dayOfMonth}日 " +
        TimeUtils.weekdayLabels.getOrElse(date.dayOfWeek.value - 1) { "" }

private fun workDueLabel(work: StudyWork, nowMillis: Long): String {
    val due = work.dueAtMillis ?: return if (work.status == StudyWorkStatus.TODO) {
        "截止时间暂未公布"
    } else {
        "未获取到截止时间"
    }
    val local = Instant.ofEpochMilli(due).atZone(ZoneId.systemDefault())
    return "截止 ${local.format(DATE_TIME_FORMAT)} · ${relativeLabel(due, nowMillis)}"
}

private fun relativeLabel(targetMillis: Long, nowMillis: Long): String {
    val minutes = Duration.ofMillis(targetMillis - nowMillis).toMinutes()
    if (minutes < 0) {
        val overdue = -minutes
        return when {
            overdue >= 24 * 60 -> "已过 ${overdue / (24 * 60)} 天"
            overdue >= 60 -> "已过 ${overdue / 60} 小时"
            else -> "已过 $overdue 分钟"
        }
    }
    return when {
        minutes >= 24 * 60 -> "还有 ${minutes / (24 * 60)} 天"
        minutes >= 60 -> "还有 ${minutes / 60} 小时"
        else -> "还有 $minutes 分钟"
    }
}
