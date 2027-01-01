package com.hfutplus.companion.feature.portal

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.headerBrush
import com.hfutplus.companion.data.portal.PortalSessionInfo
import com.hfutplus.companion.data.portal.PortalTimetableCandidate
import com.hfutplus.companion.data.portal.PortalTimetableDiff
import com.hfutplus.companion.widget.WidgetUpdateScheduler
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 教务同步页：统一身份认证登录 → 读取教务课表 → 差异预览 → 用户确认导入。
 * 验证码由用户输入；密码不保存，会话 Cookie 用 Keystore 加密保存。
 */
@Composable
fun PortalSyncScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenTimetable: () -> Unit,
) {
    val viewModel: PortalSyncViewModel = viewModel(
        factory = PortalSyncViewModel.factory(
            container.portalRepository,
            container.courseRepository,
            container.settingsRepository,
        ),
    )
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val info by viewModel.info.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(ui.importSuccess) {
        if (ui.importSuccess != null) WidgetUpdateScheduler.updateNow(context)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PortalHeader(onBack = onBack)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .imePadding()
                .navigationBarsPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 14.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!info.hasSession) {
                item {
                    LoginCard(
                        info = info,
                        ui = ui,
                        onRefreshCaptcha = viewModel::refreshCaptcha,
                        onLogin = viewModel::login,
                    )
                }
                item {
                    PortalInfoCard(
                        title = "为什么需要登录",
                        icon = Icons.Rounded.Key,
                        lines = listOf(
                            "这里使用你本人的学校统一身份认证，只读取教务系统课表。",
                            "密码只在本次登录时提交，不保存；登录 Cookie 用 Android Keystore 加密保存在本机。",
                            "应用不会代你选课、退课、查成绩或修改教务数据；同步前会先给你看差异。",
                            "连续输错密码或验证码会触发学校的短时冻结，请确认验证码后再提交。",
                        ),
                    )
                }
            } else {
                item {
                    SessionCard(
                        info = info,
                        ui = ui,
                        onSync = viewModel::retryFetch,
                        onLogout = viewModel::logout,
                    )
                }
                ui.error?.let { message ->
                    item { ErrorBanner(message) }
                }
                if (ui.importSuccess != null) {
                    item {
                        ImportSuccessCard(
                            success = ui.importSuccess!!,
                            onOpenTimetable = onOpenTimetable,
                        )
                    }
                }
                if (ui.fetching && ui.candidate == null) {
                    item { LoadingCard("正在读取教务课表…") }
                }
                if (ui.candidate != null && ui.diff != null) {
                    item {
                        CandidateCard(
                            candidate = ui.candidate!!,
                            diff = ui.diff!!,
                            applying = ui.applying,
                            onApply = viewModel::applyImport,
                            onRetry = viewModel::retryFetch,
                        )
                    }
                }
                if (ui.candidate == null && !ui.fetching && ui.importSuccess == null) {
                    item {
                        PortalInfoCard(
                            title = "可以做什么",
                            icon = Icons.Rounded.Info,
                            lines = listOf(
                                "读取当前学期的课程、教学周、节次和教室，替换本地课表。",
                                "同步会更新“我的 → 学期设置”中的学期名、第 1 周开始日期和总周数。",
                                "待办、校园卡、云运动和其他设置不会被改动。",
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalHeader(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBrush()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "教务同步",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "统一身份认证 → 教务系统 · 仅读取本人课表",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LoginCard(
    info: PortalSessionInfo,
    ui: PortalSyncUiState,
    onRefreshCaptcha: () -> Unit,
    onLogin: (String, String, String) -> Unit,
) {
    var username by rememberSaveable { mutableStateOf(info.username) }
    var password by remember { mutableStateOf("") }
    var captcha by remember { mutableStateOf("") }
    LaunchedEffect(info.username) {
        if (username.isBlank()) username = info.username
    }
    LaunchedEffect(ui.captcha) {
        captcha = ""
    }

    PortalCard(
        title = "登录统一身份认证",
        icon = Icons.Rounded.Key,
    ) {
        Text(
            text = "使用学号和统一身份认证密码。密码不会保存在设备上；应用只保留加密的登录会话。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("学号 / 统一身份认证账号") },
            singleLine = true,
            enabled = !ui.loggingIn && !ui.fetching,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("密码（不保存）") },
            singleLine = true,
            enabled = !ui.loggingIn && !ui.fetching,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        Spacer(Modifier.height(10.dp))
        CaptchaRow(
            captcha = ui.captcha,
            loading = ui.captchaLoading || ui.loggingIn,
            enabled = !ui.isBusy,
            onRefresh = onRefreshCaptcha,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = captcha,
            onValueChange = { value ->
                // 验证码只有字母和数字；密码键盘类型可避开中文输入法的候选词处理，
                // 否则 8 这类数字可能被输入法吞掉，登录时会变成另一个验证码。
                captcha = value.filter { it.isLetterOrDigit() }.take(8)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("图片验证码") },
            singleLine = true,
            enabled = !ui.loggingIn && !ui.fetching && ui.captcha != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        ui.error?.let { message ->
            Spacer(Modifier.height(10.dp))
            ErrorBanner(message)
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { onLogin(username, password, captcha) },
            enabled = !ui.isBusy &&
                username.isNotBlank() &&
                password.isNotEmpty() &&
                captcha.isNotBlank() &&
                ui.captcha != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (ui.loggingIn || ui.fetching) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(Modifier.width(8.dp))
                Text(if (ui.loggingIn) "正在登录…" else "正在读取课表…")
            } else {
                Text("登录并读取课表")
            }
        }
        if (ui.captcha == null && !ui.captchaLoading) {
            TextButton(onClick = onRefreshCaptcha, enabled = !ui.isBusy) {
                Text("获取验证码")
            }
        }
        Text(
            text = "如果验证码看不清，可以点验证码或“换一张”。验证码由学校登录页生成，应用不会上传到其他服务。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun CaptchaRow(
    captcha: ByteArray?,
    loading: Boolean,
    enabled: Boolean,
    onRefresh: () -> Unit,
) {
    val bitmap = remember(captcha) {
        captcha?.let { bytes ->
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier
                .width(142.dp)
                .height(52.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = enabled, onClick = onRefresh),
            color = Color.White,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    loading -> CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                    )
                    bitmap != null -> Image(
                        bitmap = bitmap,
                        contentDescription = "图片验证码，点击换一张",
                        modifier = Modifier.fillMaxSize().padding(4.dp),
                        contentScale = ContentScale.Fit,
                    )
                    else -> Text(
                        text = "点击获取验证码",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF555555),
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        TextButton(onClick = onRefresh, enabled = enabled) {
            Text("换一张")
        }
    }
}

@Composable
private fun SessionCard(
    info: PortalSessionInfo,
    ui: PortalSyncUiState,
    onSync: () -> Unit,
    onLogout: () -> Unit,
) {
    PortalCard(
        title = "教务账号",
        icon = Icons.Rounded.CloudDone,
    ) {
        PortalKeyValue("统一身份认证", info.username.ifBlank { "已登录" })
        PortalKeyValue("登录会话", "已保存（仅加密 Cookie）")
        PortalKeyValue(
            "上次导入",
            info.lastSyncAtMillis?.let { formatTime(it) } ?: "尚未导入",
        )
        info.lastSemesterName?.let { semester ->
            PortalKeyValue("最近学期", semester)
        }
        info.lastCourseCount?.let { count ->
            PortalKeyValue("最近课程", "$count 门")
        }
        Text(
            text = "应用只保存登录会话，不保存统一身份认证密码。会话失效后会要求重新输入密码和验证码。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onLogout,
                enabled = !ui.isBusy,
                modifier = Modifier.weight(1f),
            ) {
                Text("退出登录")
            }
            Button(
                onClick = onSync,
                enabled = !ui.isBusy,
                modifier = Modifier.weight(1f),
            ) {
                if (ui.fetching || ui.applying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(
                        Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(if (ui.fetching) "读取中…" else "同步课表")
            }
        }
    }
}

@Composable
private fun LoadingCard(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CandidateCard(
    candidate: PortalTimetableCandidate,
    diff: PortalTimetableDiff,
    applying: Boolean,
    onApply: () -> Unit,
    onRetry: () -> Unit,
) {
    val target = candidate.timetable
    PortalCard(
        title = "读取结果",
        icon = Icons.Rounded.School,
    ) {
        PortalKeyValue("学期", target.semesterName)
        PortalKeyValue("第 1 周开始", target.semesterStart.toString())
        PortalKeyValue("总周数", "${target.totalWeeks} 周")
        if (candidate.currentWeek > 0) {
            PortalKeyValue("教务当前周", "第 ${candidate.currentWeek} 周")
        }
        PortalKeyValue("课程 / 时间段", "${target.courses.size} 门 / ${candidate.sessionCount} 个")
        Text(
            text = "当前本地：${diff.currentCourseCount} 门 / ${diff.currentSessionCount} 个时间段；" +
                "导入后：${diff.targetCourseCount} 门 / ${diff.targetSessionCount} 个时间段。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )

        val hasSemesterChanges = diff.hasSemesterChanges
        Spacer(Modifier.height(10.dp))
        if (hasSemesterChanges) {
            Text(
                text = "学期设置会更新：" +
                    "${diff.currentSemesterName}（${diff.currentStartDate}，${diff.currentTotalWeeks} 周） → " +
                    "${diff.targetSemesterName}（${diff.targetStartDate}，${diff.targetTotalWeeks} 周）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
        }
        if (diff.hasCourseChanges) {
            DiffGroup("新增课程", diff.addedCourses, MaterialTheme.colorScheme.primary)
            DiffGroup("移除课程", diff.removedCourses, MaterialTheme.colorScheme.error)
            DiffGroup("有变化的课程", diff.changedCourses, MaterialTheme.colorScheme.tertiary)
        } else if (!hasSemesterChanges) {
            Text(
                text = "读取结果与本机课表一致，无需导入。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "确认后会替换本地全部课程安排，并更新学期设置。待办、校园卡、云运动和其他设置不会改动。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onRetry,
                enabled = !applying,
                modifier = Modifier.weight(1f),
            ) { Text("重新读取") }
            Button(
                onClick = onApply,
                enabled = diff.hasChanges && !applying,
                modifier = Modifier.weight(1f),
            ) {
                if (applying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(if (applying) "导入中…" else if (diff.hasChanges) "确认导入" else "无需导入")
            }
        }
    }
}

@Composable
private fun ImportSuccessCard(
    success: PortalImportSuccess,
    onOpenTimetable: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "课表已导入",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${success.semesterName} · ${success.courseCount} 门课程 / ${success.sessionCount} 个时间段。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = "首页的今日课程、课表页和桌面小组件会使用新数据。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = onOpenTimetable) {
                Text("回课表查看")
            }
        }
    }
}

@Composable
private fun DiffGroup(
    title: String,
    names: List<String>,
    color: Color,
) {
    if (names.isEmpty()) return
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.width(92.dp),
        )
        Text(
            text = names.take(24).joinToString("、") + if (names.size > 24) " 等 ${names.size} 门" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PortalInfoCard(
    title: String,
    icon: ImageVector,
    lines: List<String>,
) {
    PortalCard(title = title, icon = icon) {
        lines.forEach { line ->
            Text(
                text = "· $line",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun PortalCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun PortalKeyValue(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(92.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

private fun formatTime(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA))
