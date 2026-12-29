package com.hfutplus.companion.feature.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hfutplus.companion.core.design.Dot
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** 月历固定为 6 行（42 天），周一开始，与日程页顶部周条一致。 */
fun monthGridDates(month: YearMonth): List<LocalDate> {
    val start = month.atDay(1)
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (0 until 42).map { start.plusDays(it.toLong()) }
}

/** 切换月份时尽量保留原来的“几号”；目标月没有该日时取月末。 */
fun shiftMonthKeepingDay(date: LocalDate, deltaMonths: Long): LocalDate {
    val target = YearMonth.from(date).plusMonths(deltaMonths)
    return target.atDay(date.dayOfMonth.coerceAtMost(target.lengthOfMonth()))
}

fun daysFromToday(today: LocalDate, target: LocalDate): Long =
    ChronoUnit.DAYS.between(today, target)

@Composable
fun MonthCalendarGrid(
    dates: List<LocalDate>,
    month: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    classDates: Set<LocalDate>,
    todoDates: Set<LocalDate>,
    countdownDates: Set<LocalDate>,
    onSelectDate: (LocalDate) -> Unit,
) {
    val weekLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            weekLabels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        dates.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                week.forEach { date ->
                    MonthDayCell(
                        date = date,
                        inMonth = YearMonth.from(date) == month,
                        selected = date == selectedDate,
                        isToday = date == today,
                        hasClass = date in classDates,
                        hasTodo = date in todoDates,
                        hasCountdown = date in countdownDates,
                        onClick = { onSelectDate(date) },
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
        }
        Spacer(Modifier.height(4.dp))
        MonthLegend()
    }
}

@Composable
private fun RowScope.MonthDayCell(
    date: LocalDate,
    inMonth: Boolean,
    selected: Boolean,
    isToday: Boolean,
    hasClass: Boolean,
    hasTodo: Boolean,
    hasCountdown: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val background = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        isToday -> MaterialTheme.colorScheme.primary
        else -> Color.Transparent
    }
    val contentColor = when {
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        isToday -> MaterialTheme.colorScheme.onPrimary
        inMonth -> MaterialTheme.colorScheme.onBackground
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    val dotColor = when {
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        isToday -> MaterialTheme.colorScheme.onPrimary
        inMonth -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
    }
    var cellModifier = Modifier
        .weight(1f)
        .height(46.dp)
        .clip(shape)
        .background(background)
        .then(
            if (selected) {
                Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
            } else {
                Modifier
            },
        )
        .clickable(onClick = onClick)
    Box(modifier = cellModifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                fontWeight = if (selected || isToday) FontWeight.Bold else FontWeight.Normal,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.height(5.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (selected || isToday) {
                    // 选中/今天用统一前景色，避免三类圆点叠在强调色上不清晰。
                    if (hasClass) Dot(color = dotColor, size = 4)
                    if (hasTodo) Dot(color = dotColor, size = 4)
                    if (hasCountdown) Dot(color = dotColor, size = 4)
                } else {
                    if (hasClass) Dot(color = dotColor, size = 4)
                    if (hasTodo) {
                        Dot(
                            color = if (inMonth) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
                            size = 4,
                        )
                    }
                    if (hasCountdown) {
                        Dot(
                            color = if (inMonth) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f),
                            size = 4,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthLegend() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendItem(MaterialTheme.colorScheme.primary, "课程")
        LegendItem(MaterialTheme.colorScheme.secondary, "待办")
        LegendItem(MaterialTheme.colorScheme.tertiary, "倒数日")
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(color = color, size = 6)
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
