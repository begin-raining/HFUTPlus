package com.hfutplus.companion.feature.recharge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.headerBrush
import com.hfutplus.companion.core.model.UtilityKind
import com.hfutplus.companion.data.campuscard.CampusPaymentPendingException
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun UtilityRechargeScreen(
    container: AppContainer,
    kind: UtilityKind,
    onBack: () -> Unit,
    onOpenOfficial: (Int) -> Unit,
) {
    val state by container.campusCardRepository.utilityState.collectAsStateWithLifecycle()
    val reading = when (kind) {
        UtilityKind.ELECTRICITY -> state.electricity
        UtilityKind.WATER -> state.water
        UtilityKind.WASHER -> state.washer
    }
    var amount by remember { mutableStateOf("10") }
    var password by remember { mutableStateOf("") }
    var isPaying by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var successOrder by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(kind) {
        if (reading == null) container.campusCardRepository.refreshUtilities()
    }

    val feeitemId = when (kind) {
        UtilityKind.ELECTRICITY -> 408
        UtilityKind.WATER -> 448
        UtilityKind.WASHER -> 416
    }
    val title = when (kind) {
        UtilityKind.ELECTRICITY -> "电费充值"
        UtilityKind.WATER -> "浴室充值"
        UtilityKind.WASHER -> "洗衣机充值"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBrush())
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    "校园卡支付 · 不走支付宝",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            reading?.label ?: "正在读取账户…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            if (kind == UtilityKind.ELECTRICITY) "剩余电量" else "账户余额",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        reading?.let {
                            if (kind == UtilityKind.ELECTRICITY) {
                                String.format(Locale.CHINA, "%.2f 度", it.balance)
                            } else {
                                String.format(Locale.CHINA, "¥%.2f", it.balance)
                            }
                        } ?: "—",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("充值金额（元）") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it.filter(Char::isDigit).take(6) },
                label = { Text("校园卡支付密码") },
                supportingText = { Text("仅用于本次支付，不会保存") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "支付会从校园卡余额扣除。支付密码错误或结果不明时不要重复提交；结果不明会在下方显示订单号。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = {
                    val value = amount.toDoubleOrNull()
                    if (value == null || value <= 0) {
                        message = "请输入正确的充值金额"
                        return@Button
                    }
                    if (password.isBlank()) {
                        message = "请输入校园卡支付密码"
                        return@Button
                    }
                    isPaying = true
                    message = null
                    scope.launch {
                        val result = container.campusCardRepository.payUtility(kind, value, password)
                        isPaying = false
                        password = ""
                        result.onSuccess {
                            successOrder = it.orderId
                            message = "充值成功，订单号：${it.orderId}"
                        }.onFailure { error ->
                            message = when (error) {
                                is CampusPaymentPendingException -> {
                                    "支付结果待确认，订单号：${error.orderId}。请先到账单核对，不要重复提交。"
                                }
                                else -> error.message ?: "充值失败"
                            }
                        }
                    }
                },
                enabled = !isPaying,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isPaying) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.padding(start = 6.dp))
                    Text("支付中…")
                } else {
                    Text("确认充值")
                }
            }
            TextButton(onClick = { onOpenOfficial(feeitemId) }) {
                Text("改用学校官方充值页")
            }
            message?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (successOrder != null) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
