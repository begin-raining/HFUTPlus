package com.hfutplus.companion.feature.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings as AndroidSettings
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.BuildConfig
import com.hfutplus.companion.data.campuscard.AlipayCampusCard
import com.hfutplus.companion.data.campuscard.CampusCardSyncState
import com.hfutplus.companion.core.design.accentBannerBrush
import com.hfutplus.companion.core.design.palette
import com.hfutplus.companion.core.model.AppSettings
import com.hfutplus.companion.core.model.CampusUtilityState
import com.hfutplus.companion.core.model.ThemeAccent
import com.hfutplus.companion.core.model.ThemeMode
import com.hfutplus.companion.core.model.UtilityKind
import com.hfutplus.companion.core.model.UtilityReading
import com.hfutplus.companion.core.model.WeatherSnapshot
import com.hfutplus.companion.core.util.TimeUtils
import com.hfutplus.companion.data.update.UpdateCandidate
import com.hfutplus.companion.data.update.UpdateState
import com.hfutplus.companion.widget.WidgetUpdateScheduler
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpenBills: () -> Unit,
    onOpenRecharge: (Int) -> Unit,
    onOpenUtilityRecharge: (UtilityKind) -> Unit,
    onOpenCountdown: () -> Unit,
    onOpenPaymentCode: () -> Unit,
    onOpenPortalSync: () -> Unit,
    onOpenPortalExamSync: () -> Unit,
    onOpenGrades: () -> Unit,
    onOpenStudy: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenSetupGuide: () -> Unit,
) {
    val viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(
            container.settingsRepository,
            container.courseRepository,
            container.todoRepository,
            container.campusCardRepository,
            container.weatherRepository,
            container.assistantKeyStore,
            container.updateRepository,
        ),
    )
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val campusCardState by viewModel.campusCardState.collectAsStateWithLifecycle()
    val utilityState by viewModel.utilityState.collectAsStateWithLifecycle()
    val assistantPrimaryReady by viewModel.assistantPrimaryReady.collectAsStateWithLifecycle()
    val assistantFallbackReady by viewModel.assistantFallbackReady.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val weather by container.weatherRepository.state.collectAsStateWithLifecycle()
    val portalInfo by container.portalRepository.info.collectAsStateWithLifecycle()
    val bills by container.campusCardRepository.bills.collectAsStateWithLifecycle(emptyList())
    val countdowns by container.countdownStore.items.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val listState = rememberLazyListState()
    val focusRequest by container.settingsFocusRequestStore.request.collectAsStateWithLifecycle()
    var notificationAllowed by remember { mutableStateOf(appNotificationsAllowed(context)) }
    var studyListenerAllowed by remember {
        mutableStateOf(
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName),
        )
    }
    var yunAccountCount by remember { mutableStateOf(container.yunAccountStore.list().size) }
    var showSemesterDialog by remember { mutableStateOf(false) }
    var showBalanceDialog by remember { mutableStateOf(false) }
    var showCampusLoginDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showAlipayGuide by remember { mutableStateOf(false) }
    var showAssistantDialog by remember { mutableStateOf(false) }
    var showUtilitySettings by remember { mutableStateOf(false) }
    var editingUtility by remember { mutableStateOf<UtilityKind?>(null) }
    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    LaunchedEffect(Unit) {
        container.weatherRepository.refresh()
    }
    LaunchedEffect(settings.themeAccent, settings.themeMode) {
        WidgetUpdateScheduler.updateNow(context)
    }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.resumeAfterInstallPermission()
            notificationAllowed = appNotificationsAllowed(context)
            studyListenerAllowed = NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
            yunAccountCount = container.yunAccountStore.list().size
        }
    }
    LaunchedEffect(focusRequest) {
        val focus = focusRequest ?: return@LaunchedEffect
        listState.animateScrollToItem(focus.section.ordinal)
        container.settingsFocusRequestStore.consume(focus)
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) pendingNotificationAction?.invoke()
        pendingNotificationAction = null
        notificationAllowed = appNotificationsAllowed(context)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 14.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsSection.entries.forEach { section ->
            when (section) {
                SettingsSection.HEADER -> item {
                    Column {
                        Text(
                            text = "我的",
                            style = MaterialTheme.typography.displaySmall,
                        )
                        Text(
                            text = "本地优先 · 非官方客户端",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                SettingsSection.PROFILE -> item { ProfileCard(settings) }
                SettingsSection.SETUP_STATUS -> item {
                    SetupStatusCard(
                        settings = settings,
                        campusConnected = campusCardState.isConfigured,
                        portalHasSession = portalInfo.hasSession,
                        yunAccountCount = yunAccountCount,
                        assistantKeyReady = assistantPrimaryReady || assistantFallbackReady,
                        notificationsAllowed = notificationAllowed,
                        studyListenerAllowed = studyListenerAllowed,
                        onOpenSetupGuide = onOpenSetupGuide,
                        onOpenOnboarding = onOpenOnboarding,
                    )
                }
                SettingsSection.APPEARANCE -> item {
                    SettingsCard(title = "外观", icon = Icons.Rounded.Palette) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                )
                            }
                        }
                        Text(
                            text = "默认浅色，贴近 HFUT+ 小程序的观感；也可以跟随系统或固定深色。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "主题色",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = settings.themeAccent.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        ThemeAccentSwatches(
                            selected = settings.themeAccent,
                            onSelect = viewModel::setThemeAccent,
                        )
                        Text(
                            text = "主题色会同步主色、顶部渐变与背景；课程卡颜色不变。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                SettingsSection.SEMESTER -> item {
                    SettingsCard(
                        title = "学期设置",
                        icon = Icons.Rounded.School,
                        action = {
                            TextButton(onClick = { showSemesterDialog = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("编辑")
                            }
                        },
                    ) {
                        SettingRow("学期", settings.semesterName)
                        SettingRow("第 1 周开始", TimeUtils.formatIso(settings.semesterStart))
                        SettingRow("总周数", "${settings.totalWeeks} 周")
                        Text(
                            text = "第 1 周日期决定“当前周”和每日课程日期。换学期时先改这里。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                SettingsSection.PORTAL -> item {
                    SettingsCard(
                        title = "教务同步",
                        icon = Icons.Rounded.CloudSync,
                        action = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = onOpenPortalSync) { Text("课表") }
                                TextButton(onClick = onOpenPortalExamSync) { Text("考试") }
                            }
                        },
                    ) {
                        SettingRow(
                            "统一身份认证",
                            if (portalInfo.hasSession) "已登录" else "未登录",
                        )
                        SettingRow(
                            "上次课表导入",
                            portalInfo.lastSyncAtMillis?.let(::formatPortalTime) ?: "尚未导入",
                        )
                        SettingRow(
                            "上次考试导入",
                            portalInfo.lastExamSyncAtMillis?.let { at ->
                                formatPortalTime(at) +
                                    (portalInfo.lastExamCount?.let { " · $it 场" }.orEmpty())
                            } ?: "尚未导入",
                        )
                        portalInfo.lastSemesterName?.let { name ->
                            SettingRow("最近学期", name)
                        }
                        Text(
                            text = "读取本人教务系统课表和考试安排，先预览差异再写入。课表替换本地课表，考试只更新“教务考试”倒数日；成绩单为只读，不保存成绩；密码不保存。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        TextButton(onClick = onOpenGrades) {
                            Icon(
                                Icons.Rounded.School,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("查看成绩单")
                        }
                    }
                }
                SettingsSection.LEARNING -> item {
                    SettingsCard(
                        title = "教学平台",
                        icon = Icons.Rounded.MenuBook,
                        action = {
                            TextButton(onClick = onOpenStudy) { Text("打开") }
                        },
                    ) {
                        Text(
                            "学习通：只读读取作业、通知和教师课件；需要你在 App 内置页面登录，Cookie 加密保存。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "雨课堂：按课表展示今天课程，只记录你手动勾选的“已签到”；不会自动签到或提交。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                SettingsSection.CAMPUS_CARD -> item {
                    CampusCardSection(
                        settings = settings,
                        sync = campusCardState,
                        onManualEdit = { showBalanceDialog = true },
                        onConnect = { showCampusLoginDialog = true },
                        onRefresh = viewModel::refreshCampusCard,
                        onDisconnect = viewModel::disconnectCampusCard,
                        onToggleNotify = { enabled ->
                            val needsPermission = enabled &&
                                Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) != PackageManager.PERMISSION_GRANTED
                            if (needsPermission) {
                                pendingNotificationAction = { viewModel.setCampusNotifyEnabled(true) }
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setCampusNotifyEnabled(enabled)
                            }
                        },
                        onOpenRecharge = { showAlipayGuide = true },
                        onOpenPaymentCode = onOpenPaymentCode,
                    )
                }
                SettingsSection.UTILITY -> item {
                    UtilitySection(
                        state = utilityState,
                        onRefresh = viewModel::refreshUtilities,
                        onRecharge = onOpenUtilityRecharge,
                        onEditThreshold = { editingUtility = it },
                        onEditSettings = { showUtilitySettings = true },
                    )
                }
                SettingsSection.BILLS -> item {
                    BillsSection(
                        count = bills.size,
                        onOpen = onOpenBills,
                    )
                }
                SettingsSection.COUNTDOWN -> item {
                    CountdownSection(
                        countdowns = countdowns,
                        onOpen = onOpenCountdown,
                    )
                }
                SettingsSection.WEATHER -> item {
                    WeatherSection(
                        weather = weather,
                        enabled = settings.weatherNotifyEnabled,
                        onToggle = { enabled ->
                            val needsPermission = enabled &&
                                Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) != PackageManager.PERMISSION_GRANTED
                            if (needsPermission) {
                                pendingNotificationAction = { viewModel.setWeatherNotifyEnabled(true) }
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setWeatherNotifyEnabled(enabled)
                            }
                        },
                    )
                }
                SettingsSection.NOTIFICATIONS -> item {
                    NotificationSection(
                        notificationAllowed = notificationAllowed,
                        runtimePermissionMissing = needsNotificationRuntimePermission(context),
                        campusNotifyEnabled = settings.campusNotifyEnabled,
                        weatherNotifyEnabled = settings.weatherNotifyEnabled,
                        studyNotifyEnabled = settings.studyNotifyEnabled,
                        studyListenerAllowed = studyListenerAllowed,
                        onRequestPermission = {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        onOpenSystemSettings = { openAppNotificationSettings(context) },
                    )
                }
                SettingsSection.ASSISTANT -> item {
                    val keyReady = assistantPrimaryReady || assistantFallbackReady
                    SettingsCard(
                        title = "AI 管家",
                        icon = Icons.Rounded.AutoAwesome,
                        action = {
                            Surface(
                                color = if (keyReady && settings.assistantEnabled) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = when {
                                        keyReady && settings.assistantEnabled -> "已连接"
                                        keyReady -> "已配置/未启用"
                                        else -> "本地/未配置"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (keyReady && settings.assistantEnabled) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("把课表、待办和余额交给私人管家", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "主用：${settings.assistantModel} · " +
                                        if (assistantPrimaryReady) "Key 已保存" else "未配置 Key",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "备用：${settings.assistantFallbackModel} · " +
                                        when {
                                            !settings.assistantFallbackEnabled -> "已关闭"
                                            assistantFallbackReady -> "Key 已保存，失败自动切换"
                                            else -> "未配置 Key"
                                        },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = settings.assistantEnabled,
                                onCheckedChange = viewModel::setAssistantEnabled,
                            )
                        }
                        TextButton(onClick = { showAssistantDialog = true }) {
                            Text("配置模型与发送范围")
                        }
                    }
                }
                SettingsSection.STUDY_NOTIFY -> item {
                    val listenerEnabled = studyListenerAllowed
                    SettingsCard(title = "学习通通知", icon = Icons.Rounded.NotificationsNone) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("把学习通系统通知转成待办", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (listenerEnabled) "通知读取已授权" else "需要系统“通知使用权”",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (listenerEnabled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = settings.studyNotifyEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.setStudyNotifyEnabled(enabled)
                                    if (enabled) {
                                        context.startActivity(
                                            Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                },
                            )
                        }
                        TextButton(
                            onClick = {
                                context.startActivity(
                                    Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            },
                        ) { Text("打开通知读取设置") }
                        Text(
                            "只读取系统通知，不登录学习通、不读取收件箱接口；没有系统推送的消息不会同步。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                SettingsSection.PRIVACY -> item {
                    SettingsCard(title = "数据与隐私", icon = Icons.Rounded.Lock) {
                        InfoRow(
                            icon = Icons.Rounded.Storage,
                            title = "本地数据库",
                            subtitle = "课表和待办保存在设备的 Room 数据库中。",
                        )
                        InfoRow(
                            icon = Icons.Rounded.CloudOff,
                            title = "还没有云端同步",
                            subtitle = "备份、导出和跨设备同步将在接入真实数据后实现。",
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showClearDialog = true }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "清空本地课表与待办",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                SettingsSection.UPDATE -> item {
                    UpdateSection(
                        state = updateState,
                        onCheck = viewModel::checkForUpdates,
                        onDownload = viewModel::downloadUpdate,
                        onInstall = viewModel::installUpdate,
                        onOpenRelease = { url -> openReleaseUrl(context, url) },
                    )
                }
                SettingsSection.ABOUT -> item {
                    SettingsCard(title = "关于", icon = Icons.Rounded.Info) {
                        SettingRow("应用", "HFUT+ 助手（个人学习项目）")
                        SettingRow("数据", "首启导入 / 教务课表与考试")
                        Text(
                            text = "本项目不绕过学校登录、不内置他人账号、不重新分发原小程序资源。接入学校接口时使用你本人的会话。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }

    if (showSemesterDialog) {
        SemesterDialog(
            initial = settings,
            onDismiss = { showSemesterDialog = false },
            onConfirm = { name, start, weeks ->
                viewModel.updateSemester(name, start, weeks)
                showSemesterDialog = false
            },
        )
    }

    if (showBalanceDialog) {
        BalanceDialog(
            initial = settings,
            onDismiss = { showBalanceDialog = false },
            onConfirm = { balance, threshold ->
                viewModel.updateCampusCard(balance, threshold)
                showBalanceDialog = false
            },
        )
    }

    if (showCampusLoginDialog) {
        CampusLoginDialog(
            isConnecting = campusCardState.isSyncing,
            onDismiss = { showCampusLoginDialog = false },
            onConfirm = { username, password ->
                viewModel.connectCampusCard(username, password)
                showCampusLoginDialog = false
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("清空本地数据") },
            text = {
                Text("会删除所有课表和待办（包括首启导入的课表），此操作不可撤销。确定继续吗？")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllData()
                        showClearDialog = false
                        Toast.makeText(context, "已清空本地数据", Toast.LENGTH_SHORT).show()
                    },
                ) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("取消") }
            },
        )
    }

    if (showAlipayGuide) {
        AlipayRechargeDialog(
            onDismiss = { showAlipayGuide = false },
            onOpen = {
                if (AlipayCampusCard.open(context)) {
                    showAlipayGuide = false
                } else {
                    Toast.makeText(context, "未安装支付宝", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    if (showAssistantDialog) {
        AssistantConfigDialog(
            settings = settings,
            primaryKeyConfigured = assistantPrimaryReady,
            fallbackKeyConfigured = assistantFallbackReady,
            onDismiss = { showAssistantDialog = false },
            onSave = { primaryBase, primaryModel, primaryKey, fallbackBase, fallbackModel, fallbackKey,
                fallbackEnabled, courses, todos, balance, weather ->
                viewModel.saveAssistantConfig(
                    primaryBase,
                    primaryModel,
                    primaryKey,
                    fallbackBase,
                    fallbackModel,
                    fallbackKey,
                    fallbackEnabled,
                    courses,
                    todos,
                    balance,
                    weather,
                )
                showAssistantDialog = false
            },
            onClearKeys = {
                viewModel.clearAssistantKeys()
                showAssistantDialog = false
            },
        )
    }

    editingUtility?.let { kind ->
        val current = when (kind) {
            UtilityKind.ELECTRICITY -> utilityState.electricity?.threshold
                ?: settings.electricityThreshold
            UtilityKind.WATER -> utilityState.water?.threshold
                ?: settings.waterThreshold
            UtilityKind.WASHER -> utilityState.washer?.threshold
                ?: settings.washerThreshold
        }
        UtilityThresholdDialog(
            kind = kind,
            current = current,
            onDismiss = { editingUtility = null },
            onSave = { value ->
                viewModel.setUtilityThreshold(kind, value)
                editingUtility = null
            },
        )
    }

    if (showUtilitySettings) {
        UtilitySettingsDialog(
            settings = settings,
            onDismiss = { showUtilitySettings = false },
            onSave = { phone, campus, building, room, label ->
                viewModel.setUtilityPhone(phone)
                viewModel.setElectricityBinding(campus, building, room, label)
                showUtilitySettings = false
            },
        )
    }
}

@Composable
private fun AssistantConfigDialog(
    settings: AppSettings,
    primaryKeyConfigured: Boolean,
    fallbackKeyConfigured: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        String, String, String,
        String, String, String,
        Boolean, Boolean, Boolean, Boolean, Boolean,
    ) -> Unit,
    onClearKeys: () -> Unit,
) {
    var primaryBase by remember(settings.assistantBaseUrl) { mutableStateOf(settings.assistantBaseUrl) }
    var primaryModel by remember(settings.assistantModel) { mutableStateOf(settings.assistantModel) }
    var primaryKey by remember { mutableStateOf("") }
    var fallbackBase by remember(settings.assistantFallbackBaseUrl) {
        mutableStateOf(settings.assistantFallbackBaseUrl)
    }
    var fallbackModel by remember(settings.assistantFallbackModel) {
        mutableStateOf(settings.assistantFallbackModel)
    }
    var fallbackKey by remember { mutableStateOf("") }
    var fallbackEnabled by remember(settings.assistantFallbackEnabled) {
        mutableStateOf(settings.assistantFallbackEnabled)
    }
    var courses by remember(settings.assistantSendCourses) { mutableStateOf(settings.assistantSendCourses) }
    var todos by remember(settings.assistantSendTodos) { mutableStateOf(settings.assistantSendTodos) }
    var balance by remember(settings.assistantSendBalance) { mutableStateOf(settings.assistantSendBalance) }
    var weather by remember(settings.assistantSendWeather) { mutableStateOf(settings.assistantSendWeather) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AI 管家配置") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("主用模型", style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(
                    value = primaryBase,
                    onValueChange = { primaryBase = it },
                    label = { Text("主用 Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = primaryModel,
                    onValueChange = { primaryModel = it },
                    label = { Text("主用模型名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = primaryKey,
                    onValueChange = { primaryKey = it },
                    label = {
                        Text(if (primaryKeyConfigured) "主用 API Key（已保存，留空不修改）" else "主用 API Key")
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("备用模型", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "主用失败（Key/限流/断网）时自动切换",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = fallbackEnabled, onCheckedChange = { fallbackEnabled = it })
                }
                OutlinedTextField(
                    value = fallbackBase,
                    onValueChange = { fallbackBase = it },
                    label = { Text("备用 Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = fallbackModel,
                    onValueChange = { fallbackModel = it },
                    label = { Text("备用模型名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = fallbackKey,
                    onValueChange = { fallbackKey = it },
                    label = {
                        Text(
                            if (fallbackKeyConfigured) "备用 API Key（已保存，留空不修改）"
                            else "备用 API Key",
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Key 只保存在本机 Keystore；默认主用 DeepSeek、备用小米 MiMo。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "图片识别会把所选图片随消息发送给模型；需要选择支持 OpenAI 兼容 image_url 图片输入的模型。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("发送给模型的内容", style = MaterialTheme.typography.labelMedium)
                PrivacyRow("课表", courses) { courses = it }
                PrivacyRow("待办", todos) { todos = it }
                PrivacyRow("余额/水电", balance) { balance = it }
                PrivacyRow("天气", weather) { weather = it }
                if (primaryKeyConfigured || fallbackKeyConfigured) {
                    TextButton(onClick = onClearKeys) { Text("清除已保存的 Key") }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        primaryBase, primaryModel, primaryKey,
                        fallbackBase, fallbackModel, fallbackKey,
                        fallbackEnabled, courses, todos, balance, weather,
                    )
                },
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun PrivacyRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AlipayRechargeDialog(
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
) {
    val installed = AlipayCampusCard.isInstalled(LocalContext.current)
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("支付宝校园卡充值") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("合肥工业大学 · 翡翠湖校区", fontWeight = FontWeight.SemiBold)
                Text(AlipayCampusCard.GUIDE)
                Text(
                    "慧新易校不承载校园卡充值，充值由支付宝的校园派/校园一卡通完成。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = { clipboard.setText(AnnotatedString("校园一卡通")) },
                ) { Text("复制搜索词「校园一卡通」") }
            }
        },
        confirmButton = {
            Button(onClick = onOpen, enabled = installed) {
                Text(if (installed) "打开支付宝" else "未安装支付宝")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun UtilitySettingsDialog(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit,
) {
    var phone by remember(settings.utilityPhone) { mutableStateOf(settings.utilityPhone) }
    var campus by remember(settings.elecCampus) { mutableStateOf(settings.elecCampus) }
    var building by remember(settings.elecBuilding) { mutableStateOf(settings.elecBuilding) }
    var room by remember(settings.elecRoom) { mutableStateOf(settings.elecRoom) }
    var label by remember(settings.elecLabel) { mutableStateOf(settings.elecLabel) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("生活缴费绑定") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "手机号用于查询浴室/洗衣机余额；电费房间 ID 来自学校缴费系统。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter(Char::isDigit) },
                    label = { Text("浴室/洗衣机手机号") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                OutlinedTextField(
                    value = campus,
                    onValueChange = { campus = it },
                    label = { Text("电费校区 ID（默认 1sh）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = building,
                    onValueChange = { building = it },
                    label = { Text("电费楼栋 ID（默认 226）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("电费房间 ID（默认 8169）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("电费显示名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(phone, campus, building, room, label) }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun UtilityThresholdDialog(
    kind: UtilityKind,
    current: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit,
) {
    var text by remember(kind, current) {
        mutableStateOf(String.format(Locale.CHINA, "%.2f", current))
    }
    val value = text.toDoubleOrNull()
    val unit = if (kind == UtilityKind.ELECTRICITY) "度" else "元"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (kind) {
                    UtilityKind.ELECTRICITY -> "电费提醒阈值"
                    UtilityKind.WATER -> "浴室提醒阈值"
                    UtilityKind.WASHER -> "洗衣机提醒阈值"
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("余额低于该值时提醒，每天最多一次。")
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("阈值（$unit）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { value?.takeIf { it > 0 }?.let(onSave) },
                enabled = value != null && value > 0,
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun UpdateSection(
    state: UpdateState,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenRelease: (String) -> Unit,
) {
    val canCheck = state !is UpdateState.Checking &&
        state !is UpdateState.Downloading &&
        state !is UpdateState.Verifying &&
        state !is UpdateState.ReadyToInstall &&
        state !is UpdateState.NeedsInstallPermission
    SettingsCard(title = "版本与更新", icon = Icons.Rounded.SystemUpdate) {
        SettingRow("当前版本", "${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）")
        SettingRow("更新源", "GitHub · ${BuildConfig.UPDATE_REPO}")
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = onCheck, enabled = canCheck) {
                Text("检查更新")
            }
            TextButton(
                onClick = { onOpenRelease("https://github.com/${BuildConfig.UPDATE_REPO}/releases") },
            ) {
                Text("打开发布页")
            }
        }
        Spacer(Modifier.height(4.dp))
        when (state) {
            UpdateState.Idle -> UpdateHint("点击检查 GitHub Releases。确认安装时由系统覆盖升级，本地数据不会清除。")
            UpdateState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("正在检查 GitHub Releases…", style = MaterialTheme.typography.bodySmall)
            }
            is UpdateState.UpToDate -> Text(
                "已是最新版本 v${state.currentVersionName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is UpdateState.Available -> {
                UpdateCandidateSummary(state.candidate, onOpenRelease = onOpenRelease)
                Spacer(Modifier.height(6.dp))
                Button(onClick = onDownload) { Text("下载更新") }
                UpdateHint("下载后会校验 SHA-256、包名、版本号和签名；覆盖安装不会卸载旧版本。")
            }
            is UpdateState.Downloading -> {
                val total = state.totalBytes.coerceAtLeast(1L)
                val progress = (state.downloadedBytes.toFloat() / total).coerceIn(0f, 1f)
                Text(
                    "正在下载 v${state.candidate.release.versionName}",
                    style = MaterialTheme.typography.bodySmall,
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "${formatUpdateSize(state.downloadedBytes)} / ${formatUpdateSize(total)} · ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is UpdateState.Verifying -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("正在校验安装包 SHA-256、版本号和签名…", style = MaterialTheme.typography.bodySmall)
            }
            is UpdateState.ReadyToInstall -> {
                Text(
                    "v${state.candidate.release.versionName} 下载完成，校验通过",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Button(onClick = onInstall) { Text("安装更新") }
                UpdateHint("会拉起系统安装器。不要先卸载旧版本，课表、待办、主题和登录数据会保留。")
            }
            is UpdateState.NeedsInstallPermission -> {
                Text(
                    "需要允许“安装未知应用”",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                Button(onClick = onInstall) { Text("去允许安装") }
                UpdateHint("授权后返回本页会自动继续；如果系统没有继续，再点一次“去允许安装”。")
            }
            is UpdateState.Error -> {
                Text(
                    state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                val candidate = state.candidate
                if (candidate != null && candidate.apk.sha256.isNotBlank() && candidate.apk.sizeBytes > 0) {
                    Button(onClick = onDownload) { Text("重新下载") }
                }
                if (candidate != null) {
                    TextButton(onClick = { onOpenRelease(candidate.release.releaseUrl) }) {
                        Text("查看版本说明")
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateCandidateSummary(
    candidate: UpdateCandidate,
    onOpenRelease: (String) -> Unit,
) {
    val release = candidate.release
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "发现新版本 v${release.versionName}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        val meta = buildList {
            add(formatUpdateSize(candidate.apk.sizeBytes))
            release.publishedAt?.take(10)?.takeIf { it.isNotBlank() }?.let { add("发布于 $it") }
        }.joinToString(" · ")
        if (meta.isNotBlank()) {
            Text(
                meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val notes = updateNotesPreview(release.notes)
        if (notes.isNotBlank()) {
            Text(
                notes,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = { onOpenRelease(release.releaseUrl) }) {
            Text("查看完整更新说明")
        }
    }
}

@Composable
private fun UpdateHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

private fun updateNotesPreview(notes: String): String {
    val normalized = notes.trim()
    if (normalized.isBlank()) return ""
    val heading = Regex("(?m)^##\\s+Changes\\s*$").find(normalized)
    val section = if (heading != null) {
        val rest = normalized.substring(heading.range.last + 1)
        val nextHeading = Regex("(?m)^##\\s+").find(rest)
        if (nextHeading != null) rest.substring(0, nextHeading.range.first) else rest
    } else {
        normalized
    }
    return section.lines()
        .asSequence()
        .map { it.trimEnd() }
        .filterNot { it.trim().startsWith("```") }
        .joinToString("\n")
        .trim()
        .take(1200)
}

private fun formatUpdateSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.CHINA, "%.1f MB", bytes / 1048576.0)
    bytes >= 1024L -> String.format(Locale.CHINA, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun openReleaseUrl(context: Context, url: String) {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
    val host = uri.host?.lowercase(Locale.ROOT)
    if (uri.scheme != "https" || host != "github.com") {
        Toast.makeText(context, "只允许打开 GitHub 发布页", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.onFailure {
        Toast.makeText(context, "无法打开浏览器", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun ThemeAccentSwatches(
    selected: ThemeAccent,
    onSelect: (ThemeAccent) -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ThemeAccent.entries.forEach { accent ->
            val palette = accent.palette
            val isSelected = accent == selected
            Column(
                modifier = Modifier
                    .width(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(
                        selected = isSelected,
                        onClick = { onSelect(accent) },
                        role = Role.RadioButton,
                    )
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) {
                                if (dark) palette.night else palette.solid
                            } else {
                                Color.Transparent
                            },
                        )
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(palette.start, palette.end))),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = accent.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SetupStatusCard(
    settings: AppSettings,
    campusConnected: Boolean,
    portalHasSession: Boolean,
    yunAccountCount: Int,
    assistantKeyReady: Boolean,
    notificationsAllowed: Boolean,
    studyListenerAllowed: Boolean,
    onOpenSetupGuide: () -> Unit,
    onOpenOnboarding: () -> Unit,
) {
    SettingsCard(title = "设置状态", icon = Icons.Rounded.Checklist) {
        SettingRow("学期", settings.semesterName)
        SettingRow("校园卡", if (campusConnected) "已连接慧新易校" else "未连接")
        SettingRow("教务同步", if (portalHasSession) "已登录统一身份认证" else "未登录")
        SettingRow(
            "云运动",
            if (yunAccountCount > 0) "已保存 $yunAccountCount 个账号" else "未保存账号",
        )
        SettingRow("AI 管家", if (assistantKeyReady) "Key 已保存" else "未配置（可选）")
        SettingRow("通知权限", if (notificationsAllowed) "已允许" else "未允许")
        SettingRow(
            "学习通通知读取",
            if (studyListenerAllowed) "已授权" else "未授权",
        )
        Text(
            text = "云运动账号在“跑步”页管理；统一身份认证只加密保存登录会话、不保存密码；AI Key 只在本机 Keystore 加密保存。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onOpenSetupGuide,
                modifier = Modifier.weight(1f),
            ) { Text("设置指南") }
            OutlinedButton(
                onClick = onOpenOnboarding,
                modifier = Modifier.weight(1f),
            ) { Text("新手引导") }
        }
    }
}

@Composable
private fun NotificationSection(
    notificationAllowed: Boolean,
    runtimePermissionMissing: Boolean,
    campusNotifyEnabled: Boolean,
    weatherNotifyEnabled: Boolean,
    studyNotifyEnabled: Boolean,
    studyListenerAllowed: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit,
) {
    SettingsCard(title = "通知与提醒", icon = Icons.Rounded.NotificationsNone) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("系统通知权限", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = when {
                        notificationAllowed -> "已允许，提醒可以送达。"
                        runtimePermissionMissing -> "未允许；允许后才能收到提醒。"
                        else -> "系统通知已关闭，需要在系统设置里开启。"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (notificationAllowed) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                notificationAllowed -> OutlinedButton(onClick = onOpenSystemSettings) {
                    Text("系统通知设置")
                }
                runtimePermissionMissing -> Button(onClick = onRequestPermission) {
                    Text("允许通知")
                }
                else -> Button(onClick = onOpenSystemSettings) {
                    Text("打开系统设置")
                }
            }
        }
        if (runtimePermissionMissing && !notificationAllowed) {
            TextButton(onClick = onOpenSystemSettings) {
                Text("已被拒绝时，可到系统通知设置里手动开启")
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        SettingRow("低余额提醒（校园卡 / 水电）", if (campusNotifyEnabled) "已开启" else "已关闭")
        SettingRow("降雨提醒", if (weatherNotifyEnabled) "已开启" else "已关闭")
        SettingRow(
            "学习通通知转待办",
            when {
                !studyNotifyEnabled -> "已关闭"
                studyListenerAllowed -> "已开启"
                else -> "已开启，等待系统授权"
            },
        )
        Text(
            text = "开关分别在校园卡、天气与降雨提醒、学习通通知卡片里；这里汇总权限和状态。每条提醒每天最多一次。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun ProfileCard(settings: AppSettings) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(accentBannerBrush())
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(Color.White.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = "合肥工业大学",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
                Text(
                    text = settings.semesterName,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.86f),
                )
            }
        }
    }
}

@Composable
private fun CampusCardSection(
    settings: AppSettings,
    sync: CampusCardSyncState,
    onManualEdit: () -> Unit,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit,
    onToggleNotify: (Boolean) -> Unit,
    onOpenRecharge: () -> Unit,
    onOpenPaymentCode: () -> Unit,
) {
    val low = settings.campusCardBalance != null &&
        settings.campusCardBalance < settings.campusCardThreshold
    val statusText = when {
        low -> "余额偏低"
        sync.isConfigured -> "自动同步"
        settings.campusCardBalance != null -> "已记录"
        else -> "未连接"
    }
    SettingsCard(
        title = "校园卡",
        icon = Icons.Rounded.AccountBalanceWallet,
        action = {
            Surface(
                color = if (low) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (low) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        },
    ) {
        Text(
            text = when {
                sync.isSyncing -> "正在从慧新易校读取余额..."
                sync.isConfigured -> "已连接慧新易校；打开应用或定时任务会自动刷新。"
                else -> "连接慧新易校后自动读取余额，也可以手动记录。"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (settings.campusCardBalance != null) {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "¥ ",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = String.format(Locale.CHINA, "%.2f", settings.campusCardBalance),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "低于 ¥${String.format(Locale.CHINA, "%.2f", settings.campusCardThreshold)} 时提醒",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
        }
        sync.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = if (sync.isConfigured) onRefresh else onConnect,
                enabled = !sync.isSyncing,
            ) {
                Text(
                    when {
                        sync.isSyncing -> "同步中..."
                        sync.isConfigured -> "刷新余额"
                        else -> "连接慧新易校"
                    },
                )
            }
            OutlinedButton(onClick = onManualEdit) { Text("手动记录") }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (sync.isConfigured) {
                TextButton(onClick = onOpenPaymentCode) { Text("付款码") }
            }
            TextButton(onClick = onOpenRecharge) { Text("去充值") }
            if (sync.isConfigured) {
                TextButton(onClick = onDisconnect) { Text("断开连接") }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("低余额提醒", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "校园卡/电费/水控低于阈值时每天最多通知一次；需要系统通知权限。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = settings.campusNotifyEnabled,
                onCheckedChange = onToggleNotify,
            )
        }
        Text(
            text = "账号密码仅保存在本机 Keystore 加密存储；不会写入项目或日志。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UtilitySection(
    state: CampusUtilityState,
    onRefresh: () -> Unit,
    onRecharge: (UtilityKind) -> Unit,
    onEditThreshold: (UtilityKind) -> Unit,
    onEditSettings: () -> Unit,
) {
    SettingsCard(title = "生活缴费", icon = Icons.Rounded.Bolt) {
        UtilityRow(
            title = "电费 · 翡翠湖8号楼北楼照明",
            reading = state.electricity,
            emptyText = "暂未读取",
            onRecharge = { onRecharge(UtilityKind.ELECTRICITY) },
            onEditThreshold = { onEditThreshold(UtilityKind.ELECTRICITY) },
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
        UtilityRow(
            title = "浴室热水 · 凯路水控",
            reading = state.water,
            emptyText = "暂未读取",
            onRecharge = { onRecharge(UtilityKind.WATER) },
            onEditThreshold = { onEditThreshold(UtilityKind.WATER) },
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
        UtilityRow(
            title = "洗衣机 · 智慧笑联",
            reading = state.washer,
            emptyText = "暂未读取",
            onRecharge = { onRecharge(UtilityKind.WASHER) },
            onEditThreshold = { onEditThreshold(UtilityKind.WASHER) },
        )
        state.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onRefresh, enabled = !state.isSyncing) {
                Text(if (state.isSyncing) "同步中..." else "刷新余额")
            }
            TextButton(onClick = onEditSettings) { Text("手机号/电费房间") }
            Text(
                text = "点击铅笔修改阈值；默认电费 10 度、浴室/洗衣机 5 元。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UtilityRow(
    title: String,
    reading: UtilityReading?,
    emptyText: String,
    onRecharge: () -> Unit,
    onEditThreshold: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (reading == null) {
                Text(
                    emptyText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = if (reading.kind == UtilityKind.ELECTRICITY) {
                        String.format(Locale.CHINA, "%.2f %s", reading.balance, reading.unit)
                    } else {
                        String.format(Locale.CHINA, "¥%.2f", reading.balance)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (reading.isLow) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "低于 ${String.format(Locale.CHINA, "%.2f", reading.threshold)} ${reading.unit} 提醒",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onEditThreshold) {
            Icon(
                Icons.Rounded.Edit,
                contentDescription = "修改提醒阈值",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        TextButton(onClick = onRecharge) { Text("去充值") }
    }
}

@Composable
private fun BillsSection(count: Int, onOpen: () -> Unit) {
    SettingsCard(title = "账单缓存", icon = Icons.Rounded.ReceiptLong) {
        Text(
            text = if (count == 0) "还没有缓存账单，刷新校园卡后会自动拉取。"
            else "已缓存最近 $count 笔消费记录，离线也能查看。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onOpen) { Text("查看账单明细") }
    }
}

@Composable
private fun CountdownSection(
    countdowns: List<com.hfutplus.companion.data.countdown.CountdownItem>,
    onOpen: () -> Unit,
) {
    val today = java.time.LocalDate.now()
    val next = countdowns.mapNotNull { item ->
        val date = runCatching { java.time.LocalDate.parse(item.date) }.getOrNull() ?: return@mapNotNull null
        val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
        if (days < 0) null else Triple(item, date, days)
    }.minByOrNull { it.third }
    SettingsCard(title = "倒数日", icon = Icons.Rounded.Flag) {
        Text(
            text = next?.let { (item, date, days) ->
                "最近：${item.title} · ${date.monthValue}月${date.dayOfMonth}日 · $days 天后"
            } ?: if (countdowns.isEmpty()) "还没有倒数日，添加考试、放假、四六级等节点。"
            else "所有倒数日都已经过去。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onOpen) { Text("打开倒数日") }
    }
}

@Composable
private fun WeatherSection(
    weather: WeatherSnapshot?,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    SettingsCard(
        title = "天气与降雨提醒",
        icon = if (weather?.willRain == true) Icons.Rounded.Umbrella else Icons.Rounded.WbSunny,
    ) {
        Text(
            text = when {
                weather == null -> "正在获取合肥天气..."
                weather.willRain -> "${weather.description} ${String.format(Locale.CHINA, "%.0f", weather.temperatureC)}° · 降雨概率 ${weather.rainProbability}% · 记得带伞"
                else -> "${weather.description} ${String.format(Locale.CHINA, "%.0f", weather.temperatureC)}° · 降雨概率 ${weather.rainProbability}%"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("降雨提醒", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "今天可能下雨时通知一次。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 1.dp,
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
                    modifier = Modifier.weight(1f),
                )
                action?.invoke()
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun SettingRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, subtitle: String) {
    Row(
        modifier = Modifier.padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CampusLoginDialog(
    isConnecting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("连接慧新易校") },
        text = {
            Column {
                Text(
                    text = "使用你在慧新易校登录的学号和密码。账号密码只保存在本机 Keystore 加密存储，用于自动刷新余额。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.filter(Char::isDigit) },
                    label = { Text("学号") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(username, password) },
                enabled = !isConnecting && username.isNotBlank() && password.isNotBlank(),
            ) { Text(if (isConnecting) "连接中..." else "连接") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun SemesterDialog(
    initial: AppSettings,
    onDismiss: () -> Unit,
    onConfirm: (String, LocalDate, Int) -> Unit,
) {
    var name by remember { mutableStateOf(initial.semesterName) }
    var startText by remember { mutableStateOf(TimeUtils.formatIso(initial.semesterStart)) }
    var weeksText by remember { mutableStateOf(initial.totalWeeks.toString()) }
    val start = TimeUtils.parseIsoOrNull(startText)
    val weeks = weeksText.toIntOrNull()
    val valid = start != null && weeks != null && weeks in 1..30

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("学期设置") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("学期名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it },
                    label = { Text("第 1 周开始日期") },
                    placeholder = { Text("2026-09-07") },
                    singleLine = true,
                    isError = start == null,
                    supportingText = { Text("格式 YYYY-MM-DD，必须是周一") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = weeksText,
                    onValueChange = { weeksText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("总周数") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (start != null && weeks != null) onConfirm(name, start, weeks) },
                enabled = valid,
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun BalanceDialog(
    initial: AppSettings,
    onDismiss: () -> Unit,
    onConfirm: (Double?, Double) -> Unit,
) {
    var balanceText by remember {
        mutableStateOf(initial.campusCardBalance?.let { String.format(Locale.CHINA, "%.2f", it) } ?: "")
    }
    var thresholdText by remember {
        mutableStateOf(String.format(Locale.CHINA, "%.2f", initial.campusCardThreshold))
    }
    val balance = balanceText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val threshold = thresholdText.toDoubleOrNull()
    val valid = (balanceText.isBlank() || balance != null) && threshold != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("记录校园卡余额") },
        text = {
            Column {
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text("当前余额（元）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it },
                    label = { Text("提醒阈值（元）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "余额会自动刷新；低余额目前只在应用内标记，系统通知下一步接入。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (threshold != null) onConfirm(balance, threshold) },
                enabled = valid,
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

private fun formatPortalTime(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA))
