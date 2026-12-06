package com.hfutplus.companion.feature.assistant

import com.hfutplus.companion.core.model.AssistantContext
import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.core.util.TimeUtils
import java.time.LocalDate
import java.util.Locale

/**
 * 没有模型 Key 或模型失败时的本地降级。只读，不修改数据。
 */
object LocalAssistant {
    fun answer(message: String, context: AssistantContext): String {
        val text = message.trim()
        if (text.isBlank()) return "你可以问我今天有什么课、待办、余额、电费/水控或天气。"

        return when {
            text.containsAny("待办", "任务", "作业", "ddl", "截止") -> todos(context)
            text.containsAny("余额", "饭卡", "校园卡", "卡里") -> balance(context)
            text.containsAny("电费", "电量", "还剩多少电") -> electricity(context)
            text.containsAny("水控", "水费", "洗澡", "热水") -> water(context)
            text.containsAny("天气", "下雨", "带伞") -> weather(context)
            text.containsAny("课", "上课", "空", "自习", "安排") -> schedule(text, context)
            text.containsAny("你好", "你是谁", "能做什么", "帮助") -> intro()
            else -> "我可以离线回答：今天/明天课程、本周空档、待办、余额、电费/水控、天气。" +
                "配置模型后可以问更开放的问题。"
        }
    }

    fun summary(context: AssistantContext): String {
        val parts = mutableListOf<String>()
        if (context.courses.isNotEmpty()) parts += "本周 ${context.courses.size} 节课"
        if (context.todos.isNotEmpty()) parts += "待办 ${context.todos.size} 项"
        if (context.campusCardBalance != null || context.electricity != null || context.water != null) {
            parts += "余额/水电"
        }
        if (context.weather != null) parts += "天气"
        return if (parts.isEmpty()) "暂无上下文" else parts.joinToString(" · ")
    }

    fun preview(context: AssistantContext): String = buildString {
        appendLine("现在：${context.semesterName} 第 ${context.week} 周")
        appendLine("今天：${LocalDate.now()} ${weekday(LocalDate.now().dayOfWeek.value)}")
        if (context.courses.isNotEmpty()) {
            appendLine()
            appendLine("本周课程（${context.courses.size} 节）：")
            context.courses.take(20).forEach { appendLine(formatSession(it)) }
        }
        if (context.todos.isNotEmpty()) {
            appendLine()
            appendLine("未完成待办（${context.todos.size} 项）：")
            context.todos.take(10).forEach {
                appendLine("- [${it.priority.label}] ${it.title}" + (it.dueDate?.let { d -> " · $d" } ?: ""))
            }
        }
        context.campusCardBalance?.let {
            appendLine()
            appendLine("校园卡余额：¥${String.format(Locale.CHINA, "%.2f", it)}")
        }
        context.electricity?.let {
            appendLine("电费：${it.balance} 度（阈值 ${it.threshold} 度）")
        }
        context.water?.let {
            appendLine("水控：¥${String.format(Locale.CHINA, "%.2f", it.balance)}（阈值 ¥${it.threshold}）")
        }
        context.weather?.let {
            appendLine("天气：${it.description} ${it.temperatureC}°C，降雨概率 ${it.rainProbability}%")
        }
    }

    private fun todos(context: AssistantContext): String {
        if (context.todos.isEmpty()) return "目前没有未完成待办。"
        return buildString {
            appendLine("还有 ${context.todos.size} 项未完成：")
            context.todos.take(8).forEach {
                appendLine("· [${it.priority.label}] ${it.title}" + (it.dueDate?.let { d -> "（$d）" } ?: ""))
            }
        }.trim()
    }

    private fun balance(context: AssistantContext): String {
        val card = context.campusCardBalance
        val electric = context.electricity
        val water = context.water
        if (card == null && electric == null && water == null) return "还没有读取到余额，请先在“我的”里刷新。"
        return buildString {
            card?.let { appendLine("校园卡：¥${String.format(Locale.CHINA, "%.2f", it)}") }
            electric?.let { appendLine("电费：${it.balance} 度（阈值 ${it.threshold} 度）") }
            water?.let {
                appendLine(
                    "水控：¥${String.format(Locale.CHINA, "%.2f", it.balance)}（阈值 ¥${it.threshold}）",
                )
            }
            if (water != null && water.isLow) appendLine("水控余额已低于阈值，建议充值。")
            if (electric != null && electric.isLow) appendLine("电费已低于阈值，建议充值。")
        }.trim()
    }

    private fun electricity(context: AssistantContext): String {
        val reading = context.electricity ?: return "还没有读取到电费，请先在“我的”里刷新。"
        return "电费剩余 ${reading.balance} 度，提醒阈值 ${reading.threshold} 度。" +
            if (reading.isLow) "已经低于阈值，建议充值。" else "暂时够用。"
    }

    private fun water(context: AssistantContext): String {
        val reading = context.water ?: return "还没有读取到水控余额，请先在“我的”里刷新。"
        return "水控余额 ¥${String.format(Locale.CHINA, "%.2f", reading.balance)}，" +
            "提醒阈值 ¥${reading.threshold}。" +
            if (reading.isLow) "已经低于阈值，建议充值。" else "暂时够用。"
    }

    private fun weather(context: AssistantContext): String {
        val weather = context.weather ?: return "还没有天气数据，请稍后再试。"
        return "${weather.description}，${String.format(Locale.CHINA, "%.0f", weather.temperatureC)}°C，" +
            "降雨概率 ${weather.rainProbability}%。" +
            if (weather.willRain) "记得带伞。" else "今天大概率不用带伞。"
    }

    private fun schedule(text: String, context: AssistantContext): String {
        if (context.courses.isEmpty()) return "本周没有读取到课程。"
        val today = LocalDate.now()
        val targetDay = when {
            text.contains("明天") -> today.plusDays(1).dayOfWeek.value
            Regex("周([一二三四五六日天])").find(text) != null -> {
                val label = Regex("周([一二三四五六日天])").find(text)!!.groupValues[1]
                listOf("一", "二", "三", "四", "五", "六", "日").indexOf(label.replace("天", "日")) + 1
            }
            else -> today.dayOfWeek.value
        }
        if (text.containsAny("空", "自习", "没课", "空闲")) {
            return freeSlots(context, targetDay)
        }
        val daySessions = context.courses.filter { it.dayOfWeek == targetDay }
        if (daySessions.isEmpty()) return "${weekday(targetDay)}没有课。"
        return buildString {
            appendLine("${weekday(targetDay)}有 ${daySessions.size} 节课：")
            daySessions.forEach { appendLine("· ${formatSession(it)}") }
        }.trim()
    }

    private fun freeSlots(context: AssistantContext, day: Int): String {
        val occupied = context.courses.filter { it.dayOfWeek == day }
            .flatMap { it.startPeriod..it.endPeriod }
            .toSet()
        val free = (1..10).filterNot { it in occupied }
        if (free.isEmpty()) return "${weekday(day)}白天没有空档。"
        return "${weekday(day)}的空档：第 ${free.joinToString("、")} 节。" +
            if (occupied.isEmpty()) "今天没课。" else ""
    }

    private fun intro(): String =
        "我是 HFUT+ 管家。可以帮你查今天/明天课程、本周空档、待办、校园卡/电费/水控和天气。" +
            "所有回答只做建议，不会直接修改数据。"

    private fun formatSession(session: CourseSession): String {
        val start = CampusSchedule.forPeriod(session.startPeriod)?.start
        val end = CampusSchedule.forPeriod(session.endPeriod)?.end
        val time = if (start != null && end != null) " $start-$end" else ""
        return "周${weekday(session.dayOfWeek).removePrefix("周")} " +
            "第${session.startPeriod}-${session.endPeriod}节$time ${session.courseName} · ${session.room}"
    }

    private fun weekday(day: Int): String = TimeUtils.weekdayLabels.getOrElse(day - 1) { "周$day" }

    private fun String.containsAny(vararg values: String): Boolean = values.any { contains(it, ignoreCase = true) }
}
