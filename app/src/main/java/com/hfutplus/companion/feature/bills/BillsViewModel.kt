package com.hfutplus.companion.feature.bills

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.CampusBill
import com.hfutplus.companion.data.campuscard.CampusCardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class BillsUiState(
    val bills: List<CampusBill> = emptyList(),
    val isRefreshing: Boolean = false,
    val error: String? = null,
) {
    val monthExpenseCents: Long
        get() {
            val prefix = LocalDate.now().toString().substring(0, 7)
            return bills.filter { !it.isIncome && it.occurredAt.startsWith(prefix) }
                .sumOf { it.amountCents }
        }

    val monthIncomeCents: Long
        get() {
            val prefix = LocalDate.now().toString().substring(0, 7)
            return bills.filter { it.isIncome && it.occurredAt.startsWith(prefix) }
                .sumOf { it.amountCents }
        }

    val categoryExpenses: List<Pair<String, Long>>
        get() {
            val prefix = LocalDate.now().toString().substring(0, 7)
            return bills.filter { !it.isIncome && it.occurredAt.startsWith(prefix) }
                .groupBy(::categoryOf)
                .mapValues { (_, rows) -> rows.sumOf { it.amountCents } }
                .toList()
                .sortedByDescending { it.second }
        }
}

fun categoryOf(bill: CampusBill): String {
    val text = "${bill.merchant} ${bill.type}"
    return when {
        listOf("食堂", "点心", "主食", "餐厅", "美食", "面馆", "饭").any(text::contains) -> "餐饮"
        listOf("超市", "便利店", "购物", "商场").any(text::contains) -> "购物"
        listOf("开水炉", "水控", "电费", "洗衣", "浴").any(text::contains) -> "生活缴费"
        listOf("教育", "书店", "打印", "文具").any(text::contains) -> "学习"
        else -> "其他"
    }
}

class BillsViewModel(
    private val repository: CampusCardRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(BillsUiState())
    val uiState: StateFlow<BillsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.bills.collect { bills ->
                _uiState.value = _uiState.value.copy(bills = bills)
            }
        }
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshing = true, error = null)
            val result = repository.refreshBills()
            _uiState.value = _uiState.value.copy(
                isRefreshing = false,
                error = result.exceptionOrNull()?.message,
            )
        }
    }

    companion object {
        fun factory(repository: CampusCardRepository) = viewModelFactory {
            initializer { BillsViewModel(repository) }
        }
    }
}
