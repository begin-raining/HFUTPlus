package com.hfutplus.companion.feature.countdown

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.parseHexColor
import com.hfutplus.companion.core.design.headerBrush
import com.hfutplus.companion.data.countdown.CountdownItem
import com.hfutplus.companion.data.countdown.CountdownSource
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val COUNTDOWN_COLORS = listOf(
    "#345DD5", "#FF9F0A", "#34C759", "#E8462D", "#7A5AF8", "#0E9DB8",
)

private data class Preset(val title: String, val offsetDays: Long, val color: String)

private val PRESETS = listOf(
    Preset("四六级考试", 45, "#345DD5"),
    Preset("期末复习", 30, "#FF9F0A"),
    Preset("放假", 60, "#34C759"),
    Preset("论文答辩", 21, "#7A5AF8"),
)

@Composable
fun CountdownScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenPortalExamSync: () -> Unit,
) {
    val items by container.countdownStore.items.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<CountdownItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var preset by remember { mutableStateOf<Preset?>(null) }
    val today = LocalDate.now()
    val decorated = items.map { it to daysUntil(it, today) }
    val upcoming = decorated.filter { it.second >= 0 }
        .sortedWith(compareByDescending<Pair<CountdownItem, Long>> { it.first.pinned }.thenBy { it.second })
    val passed = decorated.filter { it.second < 0 }.sortedByDescending { it.second }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .backgroundHeader()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("倒数日", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "考试、放假、四六级，重要节点别错过",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onOpenPortalExamSync) {
                Icon(Icons.Rounded.CloudSync, contentDescription = "从教务同步考试")
            }
            IconButton(onClick = {
                editing = null
                preset = null
                showEditor = true
            }) {
                Icon(Icons.Rounded.Add, contentDescription = "新建倒数日")
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (upcoming.isEmpty() && passed.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("还没有倒数日", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "点右上角 + 手动新建，或从教务系统同步本学期考试安排。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = onOpenPortalExamSync,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    Icons.Rounded.CloudSync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("从教务同步考试")
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PRESETS.take(2).forEach { p ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            editing = null
                                            preset = p
                                            showEditor = true
                                        },
                                        label = { Text(p.title) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(upcoming, key = { it.first.id }) { pair ->
                CountdownCard(
                    item = pair.first,
                    days = pair.second,
                    onEdit = {
                        editing = pair.first
                        preset = null
                        showEditor = true
                    },
                    onDelete = { container.countdownStore.delete(pair.first.id) },
                )
            }
            if (passed.isNotEmpty()) {
                item {
                    Text(
                        "已过去 · ${passed.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                items(passed, key = { "passed-${it.first.id}" }) { pair ->
                    CountdownCard(
                        item = pair.first,
                        days = pair.second,
                        onEdit = {
                            editing = pair.first
                            preset = null
                            showEditor = true
                        },
                        onDelete = { container.countdownStore.delete(pair.first.id) },
                    )
                }
            }
            item {
                Text(
                    "右上角云图标可从教务系统同步考试安排；同步只更新“教务考试”条目，不会改动手动倒数日。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 18.dp, bottom = 20.dp),
                )
            }
        }
    }

    if (showEditor) {
        CountdownEditorDialog(
            existing = editing,
            preset = preset,
            onDismiss = { showEditor = false },
            onSave = { title, date, color, pinned ->
                if (editing == null) {
                    container.countdownStore.add(title, date, color, pinned)
                } else {
                    container.countdownStore.update(
                        editing!!.copy(title = title, date = date.toString(), color = color, pinned = pinned),
                    )
                }
                showEditor = false
            },
        )
    }
}

@Composable
private fun Modifier.backgroundHeader(): Modifier = background(headerBrush())

@Composable
private fun CountdownCard(
    item: CountdownItem,
    days: Long,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = parseHexColor(item.color)
    val date = runCatching { LocalDate.parse(item.date) }.getOrNull()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Flag, contentDescription = null, tint = accent)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.source == CountdownSource.PORTAL_EXAM) {
                        Spacer(Modifier.width(4.dp))
                        Surface(
                            color = accent.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = "教务",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (item.pinned) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "置顶",
                            tint = accent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Text(
                    date?.let { "${it.year}年${it.monthValue}月${it.dayOfMonth}日" } ?: item.date,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.subtitle.isNotBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                if (days >= 0) {
                    Text(
                        "$days",
                        style = MaterialTheme.typography.headlineMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("天后", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(
                        "已过 ${-days} 天",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (item.source != CountdownSource.PORTAL_EXAM) {
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "删除",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CountdownEditorDialog(
    existing: CountdownItem?,
    preset: Preset?,
    onDismiss: () -> Unit,
    onSave: (String, LocalDate, String, Boolean) -> Unit,
) {
    val today = LocalDate.now()
    var title by remember(existing?.id, preset) {
        mutableStateOf(existing?.title ?: preset?.title.orEmpty())
    }
    var dateText by remember(existing?.id, preset) {
        mutableStateOf(
            existing?.date ?: today.plusDays(preset?.offsetDays ?: 14).toString(),
        )
    }
    var color by remember(existing?.id, preset) {
        mutableStateOf(existing?.color ?: preset?.color ?: COUNTDOWN_COLORS.first())
    }
    var pinned by remember(existing?.id) { mutableStateOf(existing?.pinned ?: false) }
    val parsed = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
    val syncedExam = existing?.source == CountdownSource.PORTAL_EXAM
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    syncedExam -> "编辑考试倒数日"
                    existing == null -> "新建倒数日"
                    else -> "编辑倒数日"
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (syncedExam) {
                    Text(
                        text = "这门考试由教务同步管理：名称和日期会随教务数据更新；这里可以调整颜色和置顶。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("名称（如：四六级、放假）") },
                    singleLine = true,
                    enabled = !syncedExam,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("日期 YYYY-MM-DD") },
                    singleLine = true,
                    enabled = !syncedExam,
                    isError = parsed == null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    COUNTDOWN_COLORS.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(parseHexColor(c), CircleShape)
                                .clickable { color = c },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (c == color) {
                                Text("✓", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
                TextButton(onClick = { pinned = !pinned }) {
                    Text(if (pinned) "已置顶" else "置顶优先")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val date = parsed ?: return@Button
                    if (title.isBlank()) return@Button
                    onSave(title.trim(), date, color, pinned)
                },
                enabled = parsed != null && title.isNotBlank(),
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

private fun daysUntil(item: CountdownItem, today: LocalDate): Long =
    runCatching {
        ChronoUnit.DAYS.between(today, LocalDate.parse(item.date))
    }.getOrDefault(0)
