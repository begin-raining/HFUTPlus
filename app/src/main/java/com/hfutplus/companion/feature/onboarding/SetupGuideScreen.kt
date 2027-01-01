package com.hfutplus.companion.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.accentBannerBrush
import com.hfutplus.companion.core.util.TimeUtils
import com.hfutplus.companion.data.assistant.AssistantKeyStore
import com.hfutplus.companion.data.settings.SettingsRepository
import com.hfutplus.companion.feature.settings.SettingsFocus
import com.hfutplus.companion.feature.settings.appNotificationsAllowed
import com.hfutplus.companion.feature.settings.needsNotificationRuntimePermission
import com.hfutplus.companion.feature.settings.openAppNotificationSettings
import kotlinx.coroutines.launch

private data class SetupStepUi(
    val icon: ImageVector,
    val eyebrow: String,
    val title: String,
    val status: String,
    val statusDone: Boolean,
    val description: String,
    val bullets: List<String>,
    val actionLabel: String,
    val onAction: () -> Unit,
    val secondaryActionLabel: String? = null,
    val onSecondaryAction: (() -> Unit)? = null,
    val note: String? = null,
)

/**
 * 新手介绍之后的账号与常用设置指南。每一步都展示当前真实状态：
 * 学期、慧新易校连接、通知权限、可选的 AI Key。
 * 每步都可以跳过，也可以返回上一步；跳过后在“我的”里仍能重新打开。
 */
@Composable
fun SetupGuideScreen(
    container: AppContainer,
    isReplay: Boolean,
    onDone: () -> Unit,
    onOpenSettings: (SettingsFocus) -> Unit,
) {
    val context = LocalContext.current
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
        initialValue = SettingsRepository.defaultSettings(),
    )
    val campusCardState by container.campusCardRepository.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationsAllowed by remember { mutableStateOf(appNotificationsAllowed(context)) }
    var assistantKeyReady by remember {
        mutableStateOf(
            container.assistantKeyStore.hasKey(AssistantKeyStore.SLOT_PRIMARY) ||
                container.assistantKeyStore.hasKey(AssistantKeyStore.SLOT_FALLBACK),
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        notificationsAllowed = appNotificationsAllowed(context)
    }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            notificationsAllowed = appNotificationsAllowed(context)
            assistantKeyReady =
                container.assistantKeyStore.hasKey(AssistantKeyStore.SLOT_PRIMARY) ||
                    container.assistantKeyStore.hasKey(AssistantKeyStore.SLOT_FALLBACK)
        }
    }

    val runtimePermissionMissing = needsNotificationRuntimePermission(context)
    val steps = listOf(
        SetupStepUi(
            icon = Icons.Rounded.School,
            eyebrow = "第 1 步 · 学期",
            title = "核对学期和周次",
            status = settings.semesterName,
            statusDone = true,
            description = "课表的当前周、首页的课程日期都按学期设置计算。应用已预置校历，可以直接用；换学期或校历调整时再改。",
            bullets = listOf(
                "第 1 周开始：${TimeUtils.formatIso(settings.semesterStart)}",
                "总周数：${settings.totalWeeks} 周",
                "进入学期设置后，点卡片右上角“编辑”可修改学期名、起始日期和总周数。",
            ),
            actionLabel = "核对学期设置",
            onAction = { onOpenSettings(SettingsFocus.SEMESTER) },
        ),
        SetupStepUi(
            icon = Icons.Rounded.AccountBalanceWallet,
            eyebrow = "第 2 步 · 校园卡",
            title = "连接慧新易校",
            status = if (campusCardState.isConfigured) "已连接" else "未连接",
            statusDone = campusCardState.isConfigured,
            description = "连接后会读取校园卡余额、消费账单，并可在设置里打开付款码。不连接也能手动记录余额。",
            bullets = listOf(
                "使用你在慧新易校登录的学号和密码。",
                "账号密码用 Android Keystore 加密保存在本机。",
                "也可以只手动记录余额，稍后再连接。",
            ),
            actionLabel = if (campusCardState.isConfigured) "管理校园卡" else "去连接校园卡",
            onAction = { onOpenSettings(SettingsFocus.CAMPUS_CARD) },
        ),
        SetupStepUi(
            icon = Icons.Rounded.NotificationsNone,
            eyebrow = "第 3 步 · 通知",
            title = "允许系统通知",
            status = when {
                notificationsAllowed -> "已允许"
                runtimePermissionMissing -> "未允许"
                else -> "系统通知已关闭"
            },
            statusDone = notificationsAllowed,
            description = "允许通知后，校园卡/水电低余额和降雨提醒才能送达；每条提醒每天最多一次。通知可以随时在设置中关闭。",
            bullets = listOf(
                "校园卡、电费、水控低于阈值时提醒。",
                "今天可能下雨时提醒一次。",
                "学习通通知转待办需要另外授权“通知使用权”，可以在设置里开启。",
            ),
            actionLabel = when {
                notificationsAllowed -> "管理提醒"
                runtimePermissionMissing -> "允许通知"
                else -> "打开系统通知设置"
            },
            onAction = {
                when {
                    notificationsAllowed -> onOpenSettings(SettingsFocus.NOTIFICATIONS)
                    runtimePermissionMissing ->
                        permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    else -> openAppNotificationSettings(context)
                }
            },
            secondaryActionLabel = if (runtimePermissionMissing && !notificationsAllowed) {
                "打开系统通知设置"
            } else {
                null
            },
            onSecondaryAction = if (runtimePermissionMissing && !notificationsAllowed) {
                { openAppNotificationSettings(context) }
            } else {
                null
            },
            note = "通知权限是系统级设置；拒绝后仍可继续使用其他功能。",
        ),
        SetupStepUi(
            icon = Icons.Rounded.AutoAwesome,
            eyebrow = "第 4 步 · AI 管家（可选）",
            title = "配置 AI 管家",
            status = if (assistantKeyReady) "Key 已保存" else "未配置（可选）",
            statusDone = assistantKeyReady,
            description = "AI 管家可以带上课表、待办、余额和天气回答问题。没有 Key 也可以使用本地规则回答。",
            bullets = listOf(
                "AI Key 只保存在本机 Android Keystore，不写入数据库和日志。",
                "可以配置主用和备用两个兼容接口的 Key。",
                "发送给模型的范围可以在设置里逐项开关。",
            ),
            actionLabel = if (assistantKeyReady) "管理 AI 管家" else "去配置 AI 管家",
            onAction = { onOpenSettings(SettingsFocus.ASSISTANT) },
        ),
    )

    val pagerState = rememberPagerState(pageCount = { steps.size })
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage
    val currentStep = steps[currentPage]
    val lastPage = currentPage == steps.lastIndex

    BackHandler(enabled = currentPage > 0) {
        scope.launch { pagerState.animateScrollToPage(currentPage - 1) }
    }
    BackHandler(enabled = currentPage == 0, onBack = onDone)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "账号设置指南",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "第 ${currentPage + 1} / ${steps.size} 步 · 都可以跳过，之后在“我的”里修改",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onDone) {
                Text(if (isReplay) "关闭" else "稍后设置")
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { index ->
            SetupGuidePageContent(steps[index])
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(steps.size) { index ->
                    val active = index == currentPage
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(if (active) 22.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                            ),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (currentPage > 0) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(currentPage - 1)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                    ) {
                        Text("上一步")
                    }
                }
                Button(
                    onClick = {
                        if (lastPage) {
                            onDone()
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(currentPage + 1)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text(
                        when {
                            lastPage && currentStep.statusDone -> "完成"
                            lastPage -> "跳过并完成"
                            currentStep.statusDone -> "下一步"
                            else -> "跳过这一步"
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupGuidePageContent(step: SetupStepUi) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 14.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(accentBannerBrush()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = step.icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(40.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = step.eyebrow,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = step.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (step.statusDone) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step.statusDone) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = step.status,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (step.statusDone) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = step.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            step.bullets.forEach { bullet ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = bullet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        step.note?.let { note ->
            Spacer(Modifier.height(10.dp))
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = step.onAction,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text(step.actionLabel)
        }
        step.secondaryActionLabel?.let { label ->
            TextButton(onClick = step.onSecondaryAction ?: {}) {
                Text(label)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
