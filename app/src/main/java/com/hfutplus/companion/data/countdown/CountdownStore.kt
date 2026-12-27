package com.hfutplus.companion.data.countdown

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class CountdownItem(
    val id: String,
    val title: String,
    val date: String,
    val color: String = "#345DD5",
    val pinned: Boolean = false,
    val createdAt: String = "",
)

class CountdownStore(context: Context) {
    private val prefs = context.getSharedPreferences("countdowns", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<CountdownItem>> = _items.asStateFlow()

    fun add(title: String, date: LocalDate, color: String, pinned: Boolean) {
        val item = CountdownItem(
            id = "cd${System.currentTimeMillis()}",
            title = title.trim().take(30),
            date = date.toString(),
            color = color,
            pinned = pinned,
            createdAt = LocalDate.now().toString(),
        )
        if (item.title.isBlank()) return
        save(_items.value + item)
    }

    fun update(item: CountdownItem) {
        save(_items.value.map { if (it.id == item.id) item else it })
    }

    fun delete(id: String) {
        save(_items.value.filterNot { it.id == id })
    }

    private fun load(): List<CountdownItem> = runCatching {
        json.decodeFromString<List<CountdownItem>>(prefs.getString(KEY, "[]").orEmpty())
    }.getOrDefault(emptyList())

    private fun save(items: List<CountdownItem>) {
        _items.value = items
        prefs.edit().putString(KEY, json.encodeToString(items)).apply()
    }

    private companion object {
        const val KEY = "items"
    }
}
