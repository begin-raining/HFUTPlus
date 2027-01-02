package com.hfutplus.companion.feature.assistant

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.model.AssistantAction
import com.hfutplus.companion.core.model.AssistantImage
import com.hfutplus.companion.core.model.AssistantPage
import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.core.design.headerBrush
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@Composable
fun AssistantScreen(
    container: AppContainer,
    onOpenAssistantSettings: () -> Unit,
    onOpenPage: (AssistantPage) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel: AssistantViewModel = viewModel(
        factory = AssistantViewModel.factory(
            container.assistantGateway,
            container.assistantContextBuilder,
            container.assistantKeyStore,
            container.settingsRepository,
            container.todoRepository,
            container.countdownStore,
        ),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var imageLoading by remember { mutableStateOf(false) }
    val currentOnOpenPage by rememberUpdatedState(onOpenPage)
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            imageLoading = true
            scope.launch {
                AssistantImageLoader.loadJpeg(context, uri)
                    .onSuccess { viewModel.attachImage(it) }
                    .onFailure {
                        Toast.makeText(
                            context,
                            "无法读取图片：${it.message ?: "未知错误"}",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                imageLoading = false
            }
        }
    }
    val quickPrompts = listOf(
        "今天有什么课？",
        "本周哪里有空？",
        "还有哪些待办？",
        "我要跑步",
        "加个待办：明天交概率论作业",
        "电费/水控够用吗？",
        "今天要带伞吗？",
    )

    LaunchedEffect(Unit) {
        viewModel.refreshModelStatus()
    }
    LaunchedEffect(viewModel) {
        viewModel.navigationEvents.collect { currentOnOpenPage(it) }
    }
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBrush())
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("AI 管家", style = MaterialTheme.typography.headlineMedium)
                    }
                    Text(
                        if (state.isModelReady) {
                            "云端已就绪 · 可识图/切页 · 写入确认"
                        } else {
                            "本地模式 · 可切页问答 · 识图需模型"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { showHelp = true }) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = "管家能做什么")
                }
                if (state.messages.isNotEmpty()) {
                    IconButton(onClick = viewModel::clearChat) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "清空对话")
                    }
                }
            }
        }

        if (!state.isModelReady) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (state.modelConfigured) "云端模型已关闭，当前用本地规则回答。"
                        else "未配置模型 Key，当前用本地规则回答。",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenAssistantSettings) { Text("去配置") }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp)
                .clickable { showPreview = true },
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (state.isModelReady) {
                        "将发送：${state.contextSummary}" +
                            if (state.pendingImage != null) " · 图片 1 张" else ""
                    } else {
                        "本地上下文：${state.contextSummary}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "查看",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.messages.isEmpty()) {
                item {
                    WelcomePanel(
                        prompts = quickPrompts,
                        onPrompt = { viewModel.send(it) },
                    )
                }
            }
            items(state.messages, key = { it.id }) { message ->
                MessageBubble(message)
            }
            if (state.isLoading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (state.messages.lastOrNull()?.image != null) "管家正在看图…"
                            else "管家正在思考…",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                if (imageLoading || state.pendingImage != null) {
                    PendingImageRow(
                        image = state.pendingImage,
                        isLoading = imageLoading,
                        modelReady = state.isModelReady,
                        onRemove = viewModel::clearPendingImage,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    IconButton(
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                ),
                            )
                        },
                        enabled = !state.isLoading && !imageLoading,
                        modifier = Modifier.size(42.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "添加图片",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                if (state.pendingImage != null) "补充提问，或直接发送识别…"
                                else "问课程、待办、余额、天气…",
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(18.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            val text = input
                            input = ""
                            viewModel.send(text)
                        },
                        enabled = (input.isNotBlank() || state.pendingImage != null) &&
                            !state.isLoading && !imageLoading,
                        modifier = Modifier
                            .size(46.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    ) {
                        Icon(
                            Icons.Rounded.Send,
                            contentDescription = "发送",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }

    if (showPreview) {
        AlertDialog(
            onDismissRequest = { showPreview = false },
            title = { Text(if (state.isModelReady) "将发送给模型的内容" else "本地读取的上下文") },
            text = {
                Column {
                    Text(
                        state.contextPreview.ifBlank { "暂无上下文" },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (state.pendingImage != null) {
                        Text(
                            "\n已选择 1 张图片；点发送时才会随消息发送。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPreview = false }) { Text("知道了") }
            },
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("AI 管家能做什么") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "• 直接命令：“打开课表”“去日程”“我要跑步”等由本地识别，无需模型；付款码、充值、登录、自动跑步/自动签到不会执行。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "• 图片识别：点输入框左侧图片按钮选择截图或照片；只在点发送后随消息发送。需要模型支持图片输入。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "• 写操作：可以用“加个待办：明天交作业”这类带明确日期的离线口令，或“加个收集箱：买水”；配置模型后可识别更自由的说法、修改截止、完成待办、添加倒数日。确认后才写入。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "• 页面动作：模型提出的打开页面建议也会先显示确认框。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "• 明确不做：付款码、充值/缴费/支付、账号登录/密码/验证码、自动跑步/代跑、自动签到、删除数据、安装更新。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "• 图片会压缩为最大边 1600px 的 JPEG，不保存到磁盘，也不申请相册权限。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) { Text("知道了") }
            },
        )
    }

    if (state.pendingActions.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = viewModel::dismissActions,
            title = { Text("确认执行这些操作？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.pendingActions.forEach { action ->
                        Text(describeAction(action), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "确认后才会打开页面或写入本地数据；取消则什么都不做。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(onClick = viewModel::confirmActions) { Text("确认执行") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissActions) { Text("取消") }
            },
        )
    }
}

private fun describeAction(action: AssistantAction): String = when (action) {
    is AssistantAction.AddTodo -> buildString {
        append(if (action.bucket == TodoBucket.INBOX) "添加到收集箱：" else "添加待办：")
        append(action.title)
        if (action.bucket == TodoBucket.TODO) {
            action.dueDate?.let { append("（截止 $it）") }
            append(" · 优先级 ${action.priority.label}")
        }
        if (action.notes.isNotBlank()) append("\n备注：${action.notes}")
    }
    is AssistantAction.SetTodoDue -> "修改待办截止：${action.title ?: action.todoId} → " +
        (action.dueDate?.toString() ?: "未指定日期")
    is AssistantAction.CompleteTodo -> "完成待办：${action.title ?: action.todoId}"
    is AssistantAction.AddCountdown -> "添加倒数日：${action.title}（${action.date}）"
    is AssistantAction.OpenPage -> "打开页面：${action.page.label}"
}

@Composable
private fun WelcomePanel(
    prompts: List<String>,
    onPrompt: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 1.dp,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("今天想先看什么？", style = MaterialTheme.typography.titleMedium)
                Text(
                    "我会读取你的课表、待办、余额和天气；点输入框左侧图片按钮可发截图或照片识别文字。" +
                        "也可以直接说“打开课表”“我要跑步”。没有配置模型也能本地问答、切页和添加带日期的待办。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        prompts.forEach { prompt ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clickable { onPrompt(prompt) },
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = "· $prompt",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(message: AssistantMessage) {
    val isUser = message.role == AssistantRole.USER
    val imageBitmap = rememberAssistantImageBitmap(message.image)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.88f),
            color = if (isUser) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp,
            ),
            shadowElevation = if (isUser) 0.dp else 1.dp,
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (imageBitmap != null) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "发送的图片",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Fit,
                    )
                    if (message.content.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                    }
                }
                if (message.content.isNotBlank()) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (!isUser) {
                    val label = message.provider.ifBlank {
                        if (message.isLocal) "本地规则回答" else ""
                    }
                    if (label.isNotBlank()) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingImageRow(
    image: AssistantImage?,
    isLoading: Boolean,
    modelReady: Boolean,
    onRemove: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text("正在准备图片…", style = MaterialTheme.typography.labelMedium)
        } else {
            val imageBitmap = rememberAssistantImageBitmap(image)
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "待发送的图片",
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "图片已附加",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (modelReady) {
                        "随下一条消息发送；模型需支持图片输入"
                    } else {
                        "当前未启用云端模型，图片无法识别"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (modelReady) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error,
                    maxLines = 2,
                )
            }
            TextButton(onClick = onRemove, enabled = !isLoading) { Text("移除") }
        }
    }
}

@Composable
private fun rememberAssistantImageBitmap(image: AssistantImage?): ImageBitmap? =
    remember(image) {
        image?.let {
            runCatching {
                BitmapFactory.decodeByteArray(it.bytes, 0, it.bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
