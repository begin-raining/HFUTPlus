package com.hfutplus.companion.data.countdown

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** 手动添加的倒数日与教务同步导入的考试分开管理，重新同步不会覆盖手动条目。 */
@Serializable
enum class CountdownSource {
    MANUAL,
    PORTAL_EXAM,
}

@Serializable
data class CountdownItem(
    val id: String,
    val title: String,
    val date: String,
    val color: String = "#345DD5",
    val pinned: Boolean = false,
    val createdAt: String = "",
    val source: CountdownSource = CountdownSource.MANUAL,
    val sourceKey: String = "",
    /** 考试时间与考场等附加说明；手动倒数日为空。 */
    val subtitle: String = "",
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

    /** 当前内存快照；与 replaceAll 搭配用于导入失败回滚。 */
    @Synchronized
    fun snapshot(): List<CountdownItem> = _items.value

    /**
     * 一次性替换全部倒数日。导入考试安排时用同步提交，失败时抛异常且不更新内存，
     * 让调用方可以用旧快照回滚。手动编辑仍走 add/update/delete。
     */
    @Synchronized
    fun replaceAll(items: List<CountdownItem>) {
        val encoded = json.encodeToString(items)
        if (!prefs.edit().putString(KEY, encoded).commit()) {
            throw IllegalStateException("倒数日保存失败")
        }
        _items.value = items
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
