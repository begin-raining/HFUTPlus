package com.hfutplus.companion.feature.yun

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.headerBrush
import com.hfutplus.companion.data.yun.YunAccount
import com.hfutplus.companion.data.yun.YunCrypto
import com.hfutplus.companion.data.yun.YunRouteItem
import com.hfutplus.companion.data.yun.YunScheduleScheduler
import com.hfutplus.companion.data.yun.YunSchool
import com.hfutplus.companion.data.yun.YunSchoolCatalog
import com.hfutplus.companion.data.yun.YunSettings
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun YunRunScreen(container: AppContainer) {
    val viewModel: YunRunViewModel = viewModel(
        factory = YunRunViewModel.factory(container.yunRepository),
    )
    val settings by viewModel.settings.collectAsState()
    val accounts by viewModel.accounts.collectAsState()
    val routes by viewModel.routes.collectAsState()
    val running by viewModel.running.collectAsState()
    val verifyingAll by viewModel.verifyingAll.collectAsState()
    val message by viewModel.message.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val context = LocalContext.current
    val activeAccount = accounts.firstOrNull { it.id == settings.activeAccountId }
        ?: accounts.firstOrNull()

    var showTokenDialog by remember { mutableStateOf(false) }
    var showLoginDialog by remember { mutableStateOf(false) }
    var showSchoolDialog by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var scheduleEnabled by remember(settings.scheduleEnabled) { mutableStateOf(settings.scheduleEnabled) }
    var weekdays by remember(settings.weekdays) { mutableStateOf(settings.weekdays) }
    var hourText by remember(settings.hour) { mutableStateOf(settings.hour.toString()) }
    var minuteText by remember(settings.minute) { mutableStateOf(settings.minute.toString()) }
    var mode by remember(settings.mode) { mutableStateOf(settings.mode) }
    var targetMileage by remember(settings.targetMileage) { mutableStateOf(settings.targetMileage.toString()) }
    var pace by remember(settings.pace) { mutableStateOf(settings.pace.toString()) }
    var host by remember(settings.host) { mutableStateOf(settings.host) }
    var deviceName by remember(settings.deviceName) { mutableStateOf(settings.deviceName) }
    var sysEdition by remember(settings.sysEdition) { mutableStateOf(settings.sysEdition) }
    var appEdition by remember(settings.appEdition) { mutableStateOf(settings.appEdition) }
    var loginUrl by remember(settings.loginUrl) { mutableStateOf(settings.loginUrl) }

    fun currentSettings(): YunSettings {
        val hour = hourText.toIntOrNull()?.coerceIn(0, 23) ?: settings.hour
        val minute = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: settings.minute
        return settings.copy(
            schoolName = settings.schoolName,
            schoolId = settings.schoolId,
            host = host.trim(),
            loginUrl = loginUrl.trim(),
            appEdition = appEdition.trim(),
            deviceName = deviceName.trim(),
            sysEdition = sysEdition.trim(),
            scheduleEnabled = scheduleEnabled,
            weekdays = weekdays,
            hour = hour,
            minute = minute,
            mode = mode,
            targetMileage = targetMileage.toDoubleOrNull() ?: settings.targetMileage,
            pace = pace.toDoubleOrNull() ?: settings.pace,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        BoxHeader(
            title = "云运动",
            subtitle = buildString {
                append("${accounts.size} 个账号")
                append(" · ${settings.schoolName}")
                activeAccount?.let { append(" · 当前 ${it.label}") }
            },
        )
        if (running) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AccountCard(
                    accounts = accounts,
                    activeId = activeAccount?.id,
                    running = running,
                    verifyingAll = verifyingAll,
                    onSelect = { viewModel.selectAccount(settings, it) },
                    onVerify = viewModel::verify,
                    onVerifyAll = viewModel::verifyAll,
                    onDelete = viewModel::deleteAccount,
                    onAddToken = { showTokenDialog = true },
                    onLogin = { showLoginDialog = true },
                    onRunActive = viewModel::runActive,
                    onRunAll = viewModel::runAll,
                )
            }

            item {
                ConnectionCard(
                    settings = settings,
                    onChooseSchool = { showSchoolDialog = true },
                    onTest = viewModel::testConnectivity,
                    onAdvanced = { showAdvanced = !showAdvanced },
                )
                if (showAdvanced) {
                    Spacer(Modifier.height(8.dp))
                    AdvancedCard(
                        host = host,
                        deviceName = deviceName,
                        sysEdition = sysEdition,
                        appEdition = appEdition,
                        loginUrl = loginUrl,
                        onHost = { host = it },
                        onDeviceName = { deviceName = it },
                        onSysEdition = { sysEdition = it },
                        onAppEdition = { appEdition = it },
                        onLoginUrl = { loginUrl = it },
                        onSave = { viewModel.saveSettings(currentSettings()) },
                    )
                }
            }

            item {
                ScheduleCard(
                    settings = settings,
                    scheduleEnabled = scheduleEnabled,
                    weekdays = weekdays,
                    hourText = hourText,
                    minuteText = minuteText,
                    mode = mode,
                    targetMileage = targetMileage,
                    pace = pace,
                    onScheduleEnabled = { scheduleEnabled = it },
                    onWeekday = { day ->
                        weekdays = if (day in weekdays) weekdays - day else weekdays + day
                    },
                    onHour = { hourText = it.filter(Char::isDigit).take(2) },
                    onMinute = { minuteText = it.filter(Char::isDigit).take(2) },
                    onMode = { mode = it },
                    onMileage = { targetMileage = it.filter { c -> c.isDigit() || c == '.' } },
                    onPace = { pace = it.filter { c -> c.isDigit() || c == '.' } },
                    onSave = { viewModel.saveSettings(currentSettings()) },
                    onExactAlarm = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        }
                    },
                )
            }

            item {
                RouteLibraryCard(
                    routes = routes,
                    selectedId = settings.routeId,
                    onSelect = { viewModel.selectRoute(settings, it) },
                    onDelete = viewModel::deleteRoute,
                    onCapture = viewModel::captureLatestRoute,
                    onRefresh = viewModel::refreshRoutes,
                )
            }

            if (message.isNotBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            text = message,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            item {
                LogCard(logs = logs, onClear = viewModel::clearLogs)
            }

            item {
                Text(
                    text = "提示：多账号会按列表顺序执行；定时任务执行所有已启用账号。登录会使官方 App 当前会话失效。抓取路线使用本人账号的历史记录。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showTokenDialog) {
        TokenDialog(
            onDismiss = { showTokenDialog = false },
            onConfirm = { label, token, deviceId, uuid ->
                viewModel.saveToken(label, token, deviceId, uuid)
                showTokenDialog = false
            },
        )
    }
    if (showLoginDialog) {
        LoginDialog(
            onDismiss = { showLoginDialog = false },
            onConfirm = { label, username, password ->
                viewModel.login(label, username, password)
                showLoginDialog = false
            },
        )
    }
    if (showSchoolDialog) {
        SchoolDialog(
            onDismiss = { showSchoolDialog = false },
            onSelect = {
                viewModel.selectSchool(settings, it)
                showSchoolDialog = false
            },
        )
    }
}

@Composable
private fun AccountCard(
    accounts: List<YunAccount>,
    activeId: String?,
    running: Boolean,
    verifyingAll: Boolean,
    onSelect: (YunAccount) -> Unit,
    onVerify: (YunAccount) -> Unit,
    onVerifyAll: () -> Unit,
    onDelete: (YunAccount) -> Unit,
    onAddToken: () -> Unit,
    onLogin: () -> Unit,
    onRunActive: () -> Unit,
    onRunAll: () -> Unit,
) {
    YunCard(title = "账号与 Token", icon = Icons.Rounded.Key) {
        if (accounts.isEmpty()) {
            Text(
                "还没有账号。可以导入手机抓包得到的 token，或用学号密码登录。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            accounts.forEach { account ->
                AccountRow(
                    account = account,
                    active = account.id == activeId,
                    onSelect = { onSelect(account) },
                    onVerify = { onVerify(account) },
                    onDelete = { onDelete(account) },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRunActive, enabled = activeId != null && !running) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("跑当前账号")
            }
            OutlinedButton(onClick = onRunAll, enabled = accounts.any { it.hasToken } && !running) {
                Icon(Icons.Rounded.DirectionsRun, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("全部账号")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onLogin) {
                Icon(Icons.Rounded.Login, contentDescription = null)
                Text("学号登录")
            }
            TextButton(onClick = onAddToken) {
                Icon(Icons.Rounded.Key, contentDescription = null)
                Text("导入 Token")
            }
        }
        OutlinedButton(
            onClick = onVerifyAll,
            enabled = accounts.isNotEmpty() && !verifyingAll,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text(if (verifyingAll) "正在验证全部 Token…" else "验证全部 Token")
        }
    }
}

@Composable
private fun AccountRow(
    account: YunAccount,
    active: Boolean,
    onSelect: () -> Unit,
    onVerify: () -> Unit,
    onDelete: () -> Unit,
) {
    val statusColor = when (account.status) {
        "ok" -> Color(0xFF2E7D32)
        "no_activity" -> Color(0xFFB26A00)
        "invalid", "error" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when (account.status) {
        "ok" -> "有效"
        "no_activity" -> "无活动"
        "invalid" -> "无效"
        "error" -> "异常"
        else -> "未验证"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onSelect)
            .background(
                if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else Color.Transparent,
            )
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = active, onClick = onSelect)
        Column(modifier = Modifier.weight(1f)) {
            Text(account.label, fontWeight = FontWeight.Medium)
            Text(
                if (account.statusText.isBlank()) statusLabel else account.statusText,
                style = MaterialTheme.typography.bodySmall,
                color = statusColor,
            )
        }
        Text(
            statusLabel,
            style = MaterialTheme.typography.labelSmall,
            color = statusColor,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        TextButton(onClick = onVerify) { Text("验证") }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除账号")
        }
    }
}

@Composable
private fun ConnectionCard(
    settings: YunSettings,
    onChooseSchool: () -> Unit,
    onTest: () -> Unit,
    onAdvanced: () -> Unit,
) {
    YunCard(title = "学校与连通性", icon = Icons.Rounded.School) {
        InfoRow("学校", settings.schoolName)
        InfoRow("服务器", settings.host)
        InfoRow("schoolId", settings.schoolId)
        if (settings.host.contains("210.45.246.53")) {
            Text(
                "合工大服务器通常需要校园网或学校 VPN；当前手机使用流量时无法直连。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onChooseSchool, modifier = Modifier.weight(1f)) {
                Text("选择学校")
            }
            OutlinedButton(onClick = onTest, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("连通检测")
            }
        }
        TextButton(onClick = onAdvanced) { Text("高级参数") }
    }
}

@Composable
private fun AdvancedCard(
    host: String,
    deviceName: String,
    sysEdition: String,
    appEdition: String,
    loginUrl: String,
    onHost: (String) -> Unit,
    onDeviceName: (String) -> Unit,
    onSysEdition: (String) -> Unit,
    onAppEdition: (String) -> Unit,
    onLoginUrl: (String) -> Unit,
    onSave: () -> Unit,
) {
    YunCard(title = "高级参数", icon = Icons.Rounded.Settings) {
        OutlinedTextField(
            value = host,
            onValueChange = onHost,
            label = { Text("自定义服务器（含 /m-api）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = deviceName,
                onValueChange = onDeviceName,
                label = { Text("设备名") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = sysEdition,
                onValueChange = onSysEdition,
                label = { Text("Android 版本") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = appEdition,
                onValueChange = onAppEdition,
                label = { Text("appEdition") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = loginUrl,
                onValueChange = onLoginUrl,
                label = { Text("登录路径") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onSave) { Text("保存参数") }
    }
}

@Composable
private fun ScheduleCard(
    settings: YunSettings,
    scheduleEnabled: Boolean,
    weekdays: Set<Int>,
    hourText: String,
    minuteText: String,
    mode: String,
    targetMileage: String,
    pace: String,
    onScheduleEnabled: (Boolean) -> Unit,
    onWeekday: (Int) -> Unit,
    onHour: (String) -> Unit,
    onMinute: (String) -> Unit,
    onMode: (String) -> Unit,
    onMileage: (String) -> Unit,
    onPace: (String) -> Unit,
    onSave: () -> Unit,
    onExactAlarm: () -> Unit,
) {
    YunCard(title = "每周自动跑", icon = Icons.Rounded.Alarm) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("启用定时任务", fontWeight = FontWeight.Medium)
                Text(
                    "每周 ${weekdays.size} 次 · ${YunScheduleScheduler.describeNext(settings)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = scheduleEnabled, onCheckedChange = onScheduleEnabled)
        }
        Spacer(Modifier.height(10.dp))
        Text("选择周几", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEachIndexed { index, label ->
                val day = index + 1
                WeekdayChip(
                    label = label,
                    selected = day in weekdays,
                    modifier = Modifier.weight(1f),
                    onClick = { onWeekday(day) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = hourText,
                onValueChange = onHour,
                label = { Text("时") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            OutlinedTextField(
                value = minuteText,
                onValueChange = onMinute,
                label = { Text("分") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == "route",
                onClick = { onMode("route") },
                label = { Text("路线模式") },
                leadingIcon = { Icon(Icons.Rounded.Route, contentDescription = null) },
            )
            FilterChip(
                selected = mode == "quick",
                onClick = { onMode("quick") },
                label = { Text("快速模式") },
                leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null) },
            )
        }
        if (mode == "quick") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = targetMileage,
                    onValueChange = onMileage,
                    label = { Text("目标公里") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    value = pace,
                    onValueChange = onPace,
                    label = { Text("配速 min/km") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(onClick = onSave, enabled = weekdays.isNotEmpty() || !scheduleEnabled) {
            Icon(Icons.Rounded.Schedule, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text("保存并应用定时")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = LocalContext.current.getSystemService(AlarmManager::class.java)
            if (!alarmManager.canScheduleExactAlarms()) {
                TextButton(onClick = onExactAlarm) {
                    Text("允许精确闹钟（否则只能近似时间执行）")
                }
            }
        }
    }
}

@Composable
private fun RouteLibraryCard(
    routes: List<YunRouteItem>,
    selectedId: String,
    onSelect: (YunRouteItem) -> Unit,
    onDelete: (YunRouteItem) -> Unit,
    onCapture: () -> Unit,
    onRefresh: () -> Unit,
) {
    YunCard(title = "路线库", icon = Icons.Rounded.Route) {
        if (routes.isEmpty()) {
            Text("暂无路线", style = MaterialTheme.typography.bodySmall)
        } else {
            routes.forEach { route ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(route) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = route.id == selectedId, onClick = { onSelect(route) })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(route.name, fontWeight = FontWeight.Medium)
                        Text(
                            route.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!route.builtin) {
                        IconButton(onClick = { onDelete(route) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除路线")
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onCapture) {
                Icon(Icons.Rounded.History, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("抓取最新历史路线")
            }
            TextButton(onClick = onRefresh) { Text("刷新") }
        }
    }
}

@Composable
private fun LogCard(logs: List<String>, onClear: () -> Unit) {
    YunCard(title = "运行日志", icon = Icons.Rounded.CheckCircle) {
        if (logs.isEmpty()) {
            Text("暂无日志", style = MaterialTheme.typography.bodySmall)
        } else {
            logs.takeLast(16).forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
        TextButton(onClick = onClear) { Text("清空日志") }
    }
}

@Composable
private fun BoxHeader(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBrush())
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 12.dp, bottom = 12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.displaySmall)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun YunCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WeekdayChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun TokenDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String) -> Unit,
) {
    var label by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var deviceId by remember { mutableStateOf(YunCrypto.generateDeviceId()) }
    var uuid by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导入云运动 Token") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("账号备注（学号/姓名）") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("token") },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                            )
                        }
                    },
                )
                OutlinedTextField(
                    value = deviceId,
                    onValueChange = { deviceId = it },
                    label = { Text("deviceId") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = uuid,
                    onValueChange = { uuid = it },
                    label = { Text("uuid（留空=deviceId）") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(label, token, deviceId, uuid) },
                enabled = token.isNotBlank(),
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun LoginDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit,
) {
    var label by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("学号密码登录") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "登录会使官方 App 当前会话失效；token 和密码只保存在本机 Keystore。",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("账号备注（可选）") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("学号") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(label, username, password) },
                enabled = username.isNotBlank() && password.isNotBlank(),
            ) { Text("登录") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun SchoolDialog(
    onDismiss: () -> Unit,
    onSelect: (YunSchool) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择学校") },
        text = {
            LazyColumn(modifier = Modifier.height(420.dp)) {
                items(YunSchoolCatalog.all.size) { index ->
                    val school = YunSchoolCatalog.all[index]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(school) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(school.name, fontWeight = FontWeight.Medium)
                            Text(
                                "${school.host} · id=${school.schoolId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

private fun formatLastRun(epochMillis: Long): String {
    if (epochMillis <= 0) return "尚未执行"
    val formatter = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.CHINA)
        .withZone(ZoneId.systemDefault())
    return formatter.format(Instant.ofEpochMilli(epochMillis))
}
