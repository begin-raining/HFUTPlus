package com.hfutplus.companion.feature.bills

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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hfutplus.companion.core.design.EmptyState
import com.hfutplus.companion.core.design.headerBrush
import com.hfutplus.companion.core.model.CampusBill
import com.hfutplus.companion.core.util.TimeUtils
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillsScreen(
    container: com.hfutplus.companion.AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: BillsViewModel = viewModel(
        factory = BillsViewModel.factory(container.campusCardRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedBill by remember { mutableStateOf<CampusBill?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBrush())
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("账单", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "本地缓存 · ${state.bills.size} 笔",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新账单")
                }
            }
        }
        BillSummary(state)
        if (state.isRefreshing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        state.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            )
        }
        val groups = state.bills.groupBy { it.occurredAt.take(10) }
        if (state.bills.isEmpty()) {
            EmptyState(
                title = "还没有账单缓存",
                message = if (state.isRefreshing) "正在从慧新易校读取..." else "点击右上角刷新，或先完成一次校园卡同步。",
                icon = Icons.Rounded.ReceiptLong,
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp),
            ) {
                groups.forEach { (date, bills) ->
                    item(key = "date-$date") {
                        Text(
                            text = dateLabel(date),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                        )
                    }
                    items(bills, key = { it.orderId }) { bill ->
                        BillRow(bill, onClick = { selectedBill = bill })
                    }
                }
            }
        }
    }

    selectedBill?.let { bill ->
        ModalBottomSheet(
            onDismissRequest = { selectedBill = null },
            sheetState = rememberModalBottomSheetState(),
        ) {
            BillDetail(bill)
        }
    }
}

@Composable
private fun BillSummary(state: BillsUiState) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row {
                Column(modifier = Modifier.weight(1f)) {
                    Text("本月支出", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = String.format(Locale.CHINA, "¥%.2f", state.monthExpenseCents / 100.0),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("本月收入", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = String.format(Locale.CHINA, "¥%.2f", state.monthIncomeCents / 100.0),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            if (state.categoryExpenses.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.categoryExpenses.take(3).forEach { (category, amount) ->
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                String.format(Locale.CHINA, "¥%.2f", amount / 100.0),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BillRow(bill: CampusBill, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(
                    if (bill.isIncome) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.primaryContainer,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (bill.isIncome) "收" else "支",
                style = MaterialTheme.typography.labelMedium,
                color = if (bill.isIncome) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bill.merchant.ifBlank { bill.type.ifBlank { "消费" } },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${bill.type.ifBlank { "消费" }} · ${bill.occurredAt.takeLast(8).take(5)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = String.format(
                Locale.CHINA,
                "%s¥%.2f",
                if (bill.isIncome) "+" else "-",
                bill.amountYuan,
            ),
            style = MaterialTheme.typography.titleMedium,
            color = if (bill.isIncome) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun BillDetail(bill: CampusBill) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 8.dp),
    ) {
        Text("账单详情", style = MaterialTheme.typography.titleLarge)
        Text(
            text = String.format(
                Locale.CHINA,
                "%s¥%.2f",
                if (bill.isIncome) "+" else "-",
                bill.amountYuan,
            ),
            style = MaterialTheme.typography.displaySmall,
            color = if (bill.isIncome) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            if (bill.isIncome) "收入" else "支出",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))
        DetailRow("商户", bill.merchant.ifBlank { "—" })
        DetailRow("类型", bill.type.ifBlank { "—" })
        DetailRow("分类", categoryOf(bill))
        DetailRow("时间", bill.occurredAt)
        DetailRow("订单号", bill.orderId)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 5.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(62.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun dateLabel(raw: String): String {
    val date = runCatching { LocalDate.parse(raw) }.getOrNull() ?: return raw
    val weekday = TimeUtils.weekdayLabels[date.dayOfWeek.value - 1]
    return "${date.monthValue}月${date.dayOfMonth}日 · $weekday"
}
