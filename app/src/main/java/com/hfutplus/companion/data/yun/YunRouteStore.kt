package com.hfutplus.companion.data.yun

import android.content.Context
import org.json.JSONObject
import java.io.File

data class YunRouteItem(
    val id: String,
    val name: String,
    val detail: String,
    val builtin: Boolean,
)

/**
 * 路线库：内置 assets/yun/tasklist_1.json + filesDir/yun_routes 下的本地 JSON。
 * 抓取历史记录后写入 yun_routes，回退/卸载不会污染课表数据库。
 */
class YunRouteStore(private val context: Context) {
    private val routeDir: File = File(context.filesDir, "yun_routes").apply { mkdirs() }

    fun list(): List<YunRouteItem> {
        val builtin = YunRouteItem(
            id = BUILTIN_ID,
            name = "翡翠湖内置路线",
            detail = runCatching {
                val task = YunTaskLoader.load(context, BUILTIN_ASSET)
                "%.2f km · %d 点".format(task.recordMileage, task.points.size)
            }.getOrDefault("内置 tasklist_1"),
            builtin = true,
        )
        val local = routeDir.listFiles { file -> file.isFile && file.extension == "json" }
            .orEmpty()
            .sortedBy { it.name }
            .map { file ->
                val detail = runCatching {
                    val task = YunTaskLoader.loadFromText(file.readText(Charsets.UTF_8))
                    "%.2f km · %d 点".format(task.recordMileage, task.points.size)
                }.getOrDefault("本地路线")
                YunRouteItem(
                    id = "file:${file.name}",
                    name = file.nameWithoutExtension,
                    detail = detail,
                    builtin = false,
                )
            }
        return listOf(builtin) + local
    }

    fun load(routeId: String): YunRouteTask {
        return when {
            routeId == BUILTIN_ID -> YunTaskLoader.load(context, BUILTIN_ASSET)
            routeId.startsWith("file:") -> {
                val file = safeFile(routeId.removePrefix("file:"))
                YunTaskLoader.loadFromText(file.readText(Charsets.UTF_8))
            }
            else -> YunTaskLoader.load(context, BUILTIN_ASSET)
        }
    }

    fun saveDetail(detailText: String, nameHint: String = ""): YunRouteItem {
        // 先解析一次，避免把错误响应存成路线。
        YunTaskLoader.loadFromText(detailText)
        val file = nextFile(nameHint)
        file.writeText(detailText, Charsets.UTF_8)
        val task = YunTaskLoader.loadFromText(detailText)
        return YunRouteItem(
            id = "file:${file.name}",
            name = file.nameWithoutExtension,
            detail = "%.2f km · %d 点".format(task.recordMileage, task.points.size),
            builtin = false,
        )
    }

    fun delete(routeId: String): Boolean {
        if (!routeId.startsWith("file:")) return false
        return safeFile(routeId.removePrefix("file:")).delete()
    }

    fun reset() {
        routeDir.listFiles()?.forEach { it.delete() }
    }

    private fun nextFile(nameHint: String): File {
        val safeHint = nameHint.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40)
        var index = 1
        while (true) {
            val base = if (safeHint.isBlank()) "tasklist_$index" else "${safeHint}_$index"
            val file = File(routeDir, "$base.json")
            if (!file.exists()) return file
            index++
        }
    }

    private fun safeFile(name: String): File {
        require(!name.contains('/') && !name.contains('\\')) { "非法路线名" }
        return File(routeDir, name)
    }

    companion object {
        const val BUILTIN_ID = "asset:yun/tasklist_1.json"
        const val BUILTIN_ASSET = "yun/tasklist_1.json"
    }
}
