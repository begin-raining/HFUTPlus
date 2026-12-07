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
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.headerBrush
import com.hfutplus.companion.data.yun.YunCrypto
import com.hfutplus.companion.data.yun.YunScheduleScheduler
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
    val hasToken by viewModel.hasToken.collectAsState()
    val running by viewModel.running.collectAsState()
    val message by viewModel.message.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val context = LocalContext.current

    var showTokenDialog by remember { mutableStateOf(false) }
    var showLoginDialog by remember { mutableStateOf(false) }
    var host by remember(settings.host) { mutableStateOf(settings.host) }
    var loginUrl by remember(settings.loginUrl) { mutableStateOf(settings.loginUrl) }
    var deviceName by remember(settings.deviceName) { mutableStateOf(settings.deviceName) }
    var sysEdition by remember(settings.sysEdition) { mutableStateOf(settings.sysEdition) }
    var scheduleEnabled by remember(settings.scheduleEnabled) { mutableStateOf(settings.scheduleEnabled) }
    var weekdays by remember(settings.weekdays) { mutableStateOf(settings.weekdays) }
    var hourText by remember(settings.hour) { mutableStateOf(settings.hour.toString()) }
    var minuteText by remember(settings.minute) { mutableStateOf(settings.minute.toString()) }
    var mode by remember(settings.mode) { mutableStateOf(settings.mode) }
    var targetMileage by remember(settings.targetMileage) { mutableStateOf(settings.targetMileage.toString()) }
    var pace by remember(settings.pace) { mutableStateOf(settings.pace.toString()) }

    fun currentSettings(): YunSettings {
        val hour = hourText.toIntOrNull()?.coerceIn(0, 23) ?: settings.hour
        val minute = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: settings.minute
        return settings.copy(
            host = host.trim(),
            loginUrl = loginUrl.trim(),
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
            subtitle = if (hasToken) "token 已配置 · ${settings.host}" else "先导入 token 或登录",
        )
        if (running) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                YunCard(title = "账号与连接", icon = Icons.Rounded.Key) {
                    InfoRow("服务器", host.ifBlank { "未配置" })
                    InfoRow("Token", if (hasToken) "已保存（Keystore 加密）" else "未配置")
                    InfoRow("上次执行", formatLastRun(settings.lastRunAt))
                    if (settings.lastResult.isNotBlank()) {
                        Text(
                            text = settings.lastResult,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = viewModel::runNow, enabled = hasToken && !running) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("立即跑一次")
                        }
                        OutlinedButton(onClick = viewModel::testConnection, enabled = hasToken && !running) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("测试")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showLoginDialog = true }) {
                            Icon(Icons.Rounded.Login, contentDescription = null)
                            Text("学号登录")
                        }
                        TextButton(onClick = { showTokenDialog = true }) {
                            Icon(Icons.Rounded.Key, contentDescription = null)
                            Text("导入 Token")
                        }
                        TextButton(onClick = viewModel::clearCredentials) {
                            Text("清除")
                        }
                    }
                }
            }

            item {
                YunCard(title = "每周自动跑", icon = Icons.Rounded.Alarm) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("启用定时任务", fontWeight = FontWeight.Medium)
                            Text(
                                "每周 ${weekdays.size} 次 · ${YunScheduleScheduler.describeNext(currentSettings())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = scheduleEnabled,
                            onCheckedChange = { scheduleEnabled = it },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("选择周几", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val labels = listOf("一", "二", "三", "四", "五", "六", "日")
                        labels.forEachIndexed { index, label ->
                            val day = index + 1
                            WeekdayChip(
                                label = label,
                                selected = day in weekdays,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    weekdays = if (day in weekdays) weekdays - day else weekdays + day
                                },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = hourText,
                            onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                            label = { Text("时") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        OutlinedTextField(
                            value = minuteText,
                            onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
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
                            onClick = { mode = "route" },
                            label = { Text("路线模式") },
                            leadingIcon = { Icon(Icons.Rounded.Route, contentDescription = null) },
                        )
                        FilterChip(
                            selected = mode == "quick",
                            onClick = { mode = "quick" },
                            label = { Text("快速模式") },
                            leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null) },
                        )
                    }
                    if (mode == "quick") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = targetMileage,
                                onValueChange = { targetMileage = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("目标公里") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            )
                            OutlinedTextField(
                                value = pace,
                                onValueChange = { pace = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("配速 min/km") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.saveSettings(currentSettings()) },
                        enabled = weekdays.isNotEmpty() || !scheduleEnabled,
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("保存并应用定时")
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val alarmManager = context.getSystemService(AlarmManager::class.java)
                        if (!alarmManager.canScheduleExactAlarms()) {
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                Uri.parse("package:${context.packageName}"),
                                            ),
                                        )
                                    }
                                },
                            ) { Text("允许精确闹钟（否则只能近似时间执行）") }
                        }
                    }
                }
            }

            item {
                YunCard(title = "连接参数", icon = Icons.Rounded.Route) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("学校服务器") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = loginUrl,
                            onValueChange = { loginUrl = it },
                            label = { Text("登录路径") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = deviceName,
                            onValueChange = { deviceName = it },
                            label = { Text("设备名") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = sysEdition,
                        onValueChange = { sysEdition = it },
                        label = { Text("Android 版本") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { viewModel.saveSettings(currentSettings()) }) {
                        Text("保存参数")
                    }
                }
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

            if (logs.isNotEmpty()) {
                item {
                    YunCard(title = "执行日志", icon = Icons.Rounded.CheckCircle) {
                        logs.takeLast(12).forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "提示：定时任务只保存在本机；需要保持通知权限、允许精确闹钟，并在系统电池设置中允许后台运行。路线模式使用内置的合工大翡翠湖示例路线。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showTokenDialog) {
        TokenDialog(
            onDismiss = { showTokenDialog = false },
            onConfirm = { token, deviceId, uuid ->
                viewModel.saveToken(token, deviceId, uuid)
                showTokenDialog = false
            },
        )
    }
    if (showLoginDialog) {
        LoginDialog(
            onDismiss = { showLoginDialog = false },
            onConfirm = { username, password ->
                viewModel.login(username, password)
                showLoginDialog = false
            },
        )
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
    onConfirm: (String, String, String) -> Unit,
) {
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
                onClick = { onConfirm(token, deviceId, uuid) },
                enabled = token.isNotBlank(),
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun LoginDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("学号密码登录") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "登录会使手机客户端当前会话失效；token 和密码只保存在本机 Keystore。",
                    style = MaterialTheme.typography.bodySmall,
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
                onClick = { onConfirm(username, password) },
                enabled = username.isNotBlank() && password.isNotBlank(),
            ) { Text("登录") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

private fun formatLastRun(epochMillis: Long): String {
    if (epochMillis <= 0) return "尚未执行"
    val formatter = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.CHINA)
        .withZone(ZoneId.systemDefault())
    return formatter.format(Instant.ofEpochMilli(epochMillis))
}
