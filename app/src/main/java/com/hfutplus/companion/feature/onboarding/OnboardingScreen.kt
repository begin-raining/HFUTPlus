package com.hfutplus.companion.feature.onboarding

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hfutplus.companion.core.design.accentBannerBrush
import kotlinx.coroutines.launch

private data class OnboardingPage(
    val icon: ImageVector,
    val eyebrow: String,
    val title: String,
    val description: String,
    val bullets: List<String>,
    val note: String? = null,
)

private val onboardingPages = listOf(
    OnboardingPage(
        icon = Icons.Rounded.School,
        eyebrow = "HFUT+ 助手",
        title = "欢迎使用 HFUTPlus",
        description = "把课表、日程、校园卡和常用校园服务放在一个入口。",
        bullets = listOf(
            "课表、日程、待办和收集箱",
            "校园卡余额、生活缴费与付款码",
            "天气、倒数日、AI 管家和桌面小组件",
        ),
        note = "非学校官方客户端。",
    ),
    OnboardingPage(
        icon = Icons.Rounded.Home,
        eyebrow = "首页",
        title = "打开先看今天",
        description = "首页按今天重新组织常用信息，第一眼就看到最重要的内容。",
        bullets = listOf(
            "当前周、天气和下一节课程",
            "校园卡余额与水电余额",
            "今日课程、待办和最近倒数日",
            "课表、账单、付款码等快捷入口",
        ),
        note = "底部导航：首页 / 课表 / 日程 / 跑步 / 管家 / 我的。",
    ),
    OnboardingPage(
        icon = Icons.Rounded.Checklist,
        eyebrow = "首次设置",
        title = "按自己的习惯配好",
        description = "不设置也能先用课表和待办；下面这些可以之后在“我的”里慢慢补：",
        bullets = listOf(
            "学期设置：核对第 1 周日期和总周数，预置校历可以先用。",
            "校园卡：连接慧新易校后自动读取余额。",
            "通知权限：低余额与降雨提醒可选。",
            "AI 管家：Key 可选，不配置也能本地回答。",
        ),
        note = "学习通通知读取不登录学习通，只接收系统推送；可在设置里单独开启。账号密码与 Key 只保存在本机 Keystore。",
    ),
    OnboardingPage(
        icon = Icons.Rounded.Lock,
        eyebrow = "隐私与边界",
        title = "本地优先，明明白白",
        description = "课表、待办、收集箱和设置都在本机；这些核心功能离线也能用。校园卡、天气和付款码需要联网。",
        bullets = listOf(
            "账号密码、AI Key 使用 Android Keystore 加密保存。",
            "不把密码、Token 或付款码写入日志。",
            "付款码只做在线动态展示，不缓存离线码。",
            "应用更新只读取公开 GitHub Releases，安装由系统确认。",
            "通知、通知读取、应用内更新安装等权限都可拒绝，不影响课表、待办和日程。",
        ),
        note = "通知、AI 和校园卡自动同步都可以在设置里关闭或断开。",
    ),
)

@Composable
fun OnboardingScreen(
    isReplay: Boolean,
    onDone: () -> Unit,
    onSkip: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { onboardingPages.size })
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage
    val lastPage = currentPage == onboardingPages.lastIndex
    BackHandler(enabled = currentPage > 0) {
        scope.launch { pagerState.animateScrollToPage(currentPage - 1) }
    }
    BackHandler(enabled = currentPage == 0, onBack = onSkip)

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
            Text(
                text = "HFUTPlus",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onSkip) {
                Text(if (isReplay) "关闭" else "跳过")
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { index ->
            OnboardingPageContent(
                page = onboardingPages[index],
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(onboardingPages.size) { index ->
                    val active = index == pagerState.currentPage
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
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    if (lastPage) {
                        onDone()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    when {
                        lastPage && isReplay -> "返回应用"
                        lastPage -> "开始设置"
                        else -> "下一步"
                    },
                )
            }
        }
    }
}

@Composable
private fun OnboardingPageContent(page: OnboardingPage) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(accentBannerBrush()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = page.icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(46.dp),
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = page.eyebrow,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = page.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = page.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            page.bullets.forEach { bullet ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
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
        page.note?.let { note ->
            Spacer(Modifier.height(14.dp))
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}
