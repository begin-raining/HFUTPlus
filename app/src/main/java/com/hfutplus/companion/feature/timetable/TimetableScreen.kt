package com.hfutplus.companion.feature.timetable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.CourseColors
import com.hfutplus.companion.core.design.courseColors
import com.hfutplus.companion.core.design.headerBrush
import com.hfutplus.companion.core.design.parseHexColor
import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.core.model.ExamEvent
import com.hfutplus.companion.core.model.WeatherSnapshot
import com.hfutplus.companion.core.util.TimeUtils
import java.time.LocalDate

@Composable
fun TimetableScreen(
    container: AppContainer,
    onOpenSettings: () -> Unit,
    onOpenPortalSync: () -> Unit,
) {
    val viewModel: TimetableViewModel = viewModel(
        factory = TimetableViewModel.factory(
            container.courseRepository,
            container.settingsRepository,
            container.countdownStore,
        ),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val weather by container.weatherRepository.state.collectAsStateWithLifecycle()
    var selectedSession by remember { mutableStateOf<CourseSession?>(null) }
    var selectedExam by remember { mutableStateOf<ExamEvent?>(null) }
    LaunchedEffect(Unit) {
        container.weatherRepository.refresh()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TimetableHeader(
            state = state,
            onPrevious = { viewModel.shiftWeek(-1) },
            onNext = { viewModel.shiftWeek(1) },
            onThisWeek = viewModel::goToCurrentWeek,
            onOpenSettings = onOpenSettings,
            onOpenPortalSync = onOpenPortalSync,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onHorizontalDrag = { _, dragAmount -> total += dragAmount },
                        onDragEnd = {
                            if (total > 100f) viewModel.shiftWeek(-1)
                            else if (total < -100f) viewModel.shiftWeek(1)
                        },
                    )
                },
        ) {
            weather?.let { WeatherStrip(it) }
            WeekdayHeader(state)
            TimetableGrid(
                state = state,
                onSelect = { selectedSession = it },
                onSelectExam = { selectedExam = it },
                modifier = Modifier.weight(1f),
            )
        }
    }

    selectedSession?.let { session ->
        SessionDetailSheet(session = session, onDismiss = { selectedSession = null })
    }
    selectedExam?.let { exam ->
        ExamDetailSheet(exam = exam, onDismiss = { selectedExam = null })
    }
}

@Composable
private fun TimetableHeader(
    state: TimetableUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onThisWeek: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPortalSync: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBrush()),
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp, bottom = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "HFUT+",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "课表",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "第${state.week}周",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (state.isExamWeek) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.padding(bottom = 5.dp),
                            ) {
                                Text(
                                    text = "考试周",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        } else if (state.isCurrentWeek) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.padding(bottom = 5.dp),
                            ) {
                                Text(
                                    text = "本周",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = state.semesterName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onOpenPortalSync) {
                    Icon(
                        imageVector = Icons.Rounded.CloudSync,
                        contentDescription = "教务同步",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "设置",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious, enabled = state.week > 1) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一周")
                }
                Text(
                    text = if (state.isExamWeek) {
                        "第 ${state.week} 周 · 考试周"
                    } else {
                        "第 ${state.week} / ${state.totalWeeks} 周"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onNext, enabled = state.week < state.lastWeek) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "下一周")
                }
                Spacer(Modifier.weight(1f))
                if (!state.isCurrentWeek) {
                    TextButton(onClick = onThisWeek) {
                        Text("回到本周")
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherStrip(weather: WeatherSnapshot) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp),
        color = if (weather.willRain) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        },
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (weather.willRain) Icons.Rounded.Umbrella else Icons.Rounded.WbSunny,
                contentDescription = null,
                tint = if (weather.willRain) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${String.format(java.util.Locale.CHINA, "%.0f", weather.temperatureC)}° " +
                        "${weather.description} · 降雨概率 ${weather.rainProbability}%",
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = "最高 ${String.format(java.util.Locale.CHINA, "%.0f", weather.highC)}° · " +
                        "最低 ${String.format(java.util.Locale.CHINA, "%.0f", weather.lowC)}°" +
                        if (weather.willRain) " · 记得带伞" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WeekdayHeader(state: TimetableUiState) {
    val today = LocalDate.now()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(28.dp))
        state.days.forEach { day ->
            val isToday = day.date == today
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = TimeUtils.weekdayLabels[day.dayOfWeek - 1],
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isToday) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(
                            color = if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = TimeUtils.formatMonthDay(day.date),
                        fontSize = 9.sp,
                        maxLines = 1,
                        softWrap = false,
                        color = if (isToday) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onBackground,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimetableGrid(
    state: TimetableUiState,
    onSelect: (CourseSession) -> Unit,
    onSelectExam: (ExamEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val periodWidth = 38.dp
    val cellHeight = 54.dp

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val dayWidth = (maxWidth - periodWidth) / 7f
        val gridHeight = cellHeight * 12f
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridHeight),
            ) {
                val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val periodPx = periodWidth.toPx()
                    val dayPx = dayWidth.toPx()
                    for (period in 0..12) {
                        val y = cellHeight.toPx() * period
                        drawLine(
                            color = lineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f,
                        )
                    }
                    drawLine(
                        color = lineColor,
                        start = Offset(periodPx, 0f),
                        end = Offset(periodPx, size.height),
                        strokeWidth = 1f,
                    )
                    for (day in 1..7) {
                        val x = periodPx + dayPx * day
                        drawLine(
                            color = lineColor,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1f,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .width(periodWidth)
                        .height(gridHeight),
                ) {
                    for (period in 1..12) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(cellHeight),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = period.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                                CampusSchedule.forPeriod(period)?.let { time ->
                                    Text(
                                        text = time.start.toString(),
                                        fontSize = 6.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                    )
                                }
                            }
                        }
                    }
                }

                state.days.forEachIndexed { index, day ->
                    Box(
                        modifier = Modifier
                            .offset(x = periodWidth + dayWidth * index.toFloat())
                            .width(dayWidth)
                            .height(gridHeight),
                    ) {
                        day.sessions.forEach { session ->
                            val blockHeight = cellHeight *
                                (session.endPeriod - session.startPeriod + 1).toFloat() - 3.dp
                            CourseBlock(
                                session = session,
                                blockHeight = blockHeight,
                                modifier = Modifier
                                    .offset(y = cellHeight * (session.startPeriod - 1).toFloat() + 1.5.dp)
                                    .fillMaxWidth()
                                    .height(blockHeight)
                                    .padding(horizontal = 1.5.dp),
                                onClick = { onSelect(session) },
                            )
                        }
                        day.exams.forEach { exam ->
                            val periods = exam.gridPeriodRange()
                            val blockHeight = cellHeight *
                                (periods.last - periods.first + 1).toFloat() - 3.dp
                            ExamBlock(
                                exam = exam,
                                blockHeight = blockHeight,
                                modifier = Modifier
                                    .offset(y = cellHeight * (periods.first - 1).toFloat() + 1.5.dp)
                                    .fillMaxWidth()
                                    .height(blockHeight)
                                    .padding(horizontal = 1.5.dp),
                                onClick = { onSelectExam(exam) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun CourseBlock(
    session: CourseSession,
    blockHeight: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors: CourseColors = courseColors(session.colorIndex)
    val maxLines = when {
        blockHeight >= 100.dp -> 5
        blockHeight >= 70.dp -> 4
        blockHeight >= 50.dp -> 3
        else -> 2
    }
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = colors.container,
        contentColor = colors.content,
        shape = RoundedCornerShape(7.dp),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            Text(
                text = session.courseName,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            if (blockHeight >= 70.dp) {
                CampusSchedule.forPeriod(session.startPeriod)?.let { time ->
                    Text(
                        text = time.start.toString(),
                        fontSize = 7.sp,
                        lineHeight = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        color = colors.content.copy(alpha = 0.85f),
                    )
                }
            }
            if (blockHeight >= 70.dp && session.room.isNotBlank()) {
                Text(
                    text = session.room,
                    fontSize = 8.sp,
                    lineHeight = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = colors.content.copy(alpha = 0.78f),
                )
            }
        }
    }
}

@Composable
private fun ExamBlock(
    exam: ExamEvent,
    blockHeight: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = parseHexColor(exam.colorHex, MaterialTheme.colorScheme.tertiary)
    val compactVenue = exam.venue.substringAfterLast('·').trim().ifBlank { exam.venue }
    val maxLines = when {
        blockHeight >= 100.dp -> 3
        blockHeight >= 70.dp -> 2
        else -> 1
    }
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = accent.copy(alpha = 0.15f),
        contentColor = MaterialTheme.colorScheme.onBackground,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            Text(
                text = "考试",
                fontSize = 7.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f),
            )
            Text(
                text = exam.title,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            if (blockHeight >= 70.dp) {
                Text(
                    text = exam.startTime.toString(),
                    fontSize = 7.sp,
                    lineHeight = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                )
            }
            if (blockHeight >= 100.dp && compactVenue.isNotBlank()) {
                Text(
                    text = compactVenue,
                    fontSize = 7.sp,
                    lineHeight = 9.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.68f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionDetailSheet(
    session: CourseSession,
    onDismiss: () -> Unit,
) {
    val colors = courseColors(session.colorIndex)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(colors.accent, CircleShape),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = session.courseName,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(18.dp))
            DetailRow(
                Icons.Rounded.Schedule,
                "时间",
                buildString {
                    append(session.periodLabel)
                    CampusSchedule.timeLabel(session.startPeriod, session.endPeriod)?.let {
                        append(" · ").append(it)
                    }
                },
            )
            DetailRow(
                Icons.Rounded.LocationOn,
                "地点",
                session.room.ifBlank { "未填写" },
            )
            DetailRow(Icons.Rounded.DateRange, "周次", session.weeks.describe())
            if (session.teacher.isNotBlank()) {
                DetailRow(Icons.Rounded.DateRange, "教师", session.teacher)
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))
            Text(
                text = "数据来自本地数据库。当前版本先保证离线可用，接入学校接口后会自动更新。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text("关闭")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamDetailSheet(
    exam: ExamEvent,
    onDismiss: () -> Unit,
) {
    val accent = parseHexColor(exam.colorHex, MaterialTheme.colorScheme.tertiary)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(accent, CircleShape),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = exam.title,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(7.dp),
                ) {
                    Text(
                        text = "考试",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            DetailRow(
                Icons.Rounded.DateRange,
                "日期",
                "${TimeUtils.formatFullDate(exam.date)} · ${
                    TimeUtils.weekdayLabels[exam.date.dayOfWeek.value - 1]
                }",
            )
            DetailRow(Icons.Rounded.Schedule, "时间", exam.timeRange)
            DetailRow(
                Icons.Rounded.LocationOn,
                "地点",
                exam.venue.ifBlank { "未公布" },
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))
            Text(
                text = "来自教务考试同步，保存在倒数日中。重新同步会更新考试时间和地点；考试也会显示在课表和日程里。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text("关闭")
            }
        }
    }
}

@Composable
private fun DetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(48.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Start,
        )
    }
}
