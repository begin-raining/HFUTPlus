package com.hfutplus.companion.feature.assistant

import com.hfutplus.companion.core.model.AssistantAction
import com.hfutplus.companion.core.model.AssistantContext
import com.hfutplus.companion.core.model.AssistantPage
import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.core.util.TimeUtils
import java.time.LocalDate
import java.util.Locale

/**
 * 没有模型 Key 或模型失败时的本地降级。只读，不修改数据。
 *
 * 明确的“打开/去某页”口令会在本地直接识别，无需模型；
 * 涉及资金、账号、自动执行等口令只给出人工操作提示。
 */
object LocalAssistant {
    data class LocalCommand(
        val reply: String,
        val page: AssistantPage? = null,
        val actions: List<AssistantAction> = emptyList(),
    )

    private val pageAliases = mapOf(
        "首页" to AssistantPage.HOME,
        "主页" to AssistantPage.HOME,
        "home" to AssistantPage.HOME,
        "课表" to AssistantPage.TIMETABLE,
        "课程表" to AssistantPage.TIMETABLE,
        "时间表" to AssistantPage.TIMETABLE,
        "timetable" to AssistantPage.TIMETABLE,
        "日程" to AssistantPage.AGENDA_CALENDAR,
        "日历" to AssistantPage.AGENDA_CALENDAR,
        "agenda" to AssistantPage.AGENDA_CALENDAR,
        "待办" to AssistantPage.AGENDA_TODO,
        "任务" to AssistantPage.AGENDA_TODO,
        "待办清单" to AssistantPage.AGENDA_TODO,
        "todo" to AssistantPage.AGENDA_TODO,
        "收集箱" to AssistantPage.AGENDA_INBOX,
        "随手记" to AssistantPage.AGENDA_INBOX,
        "inbox" to AssistantPage.AGENDA_INBOX,
        "跑步" to AssistantPage.YUN,
        "云运动" to AssistantPage.YUN,
        "运动" to AssistantPage.YUN,
        "run" to AssistantPage.YUN,
        "管家" to AssistantPage.ASSISTANT,
        "ai管家" to AssistantPage.ASSISTANT,
        "ai助手" to AssistantPage.ASSISTANT,
        "我的" to AssistantPage.SETTINGS,
        "设置" to AssistantPage.SETTINGS,
        "个人" to AssistantPage.SETTINGS,
        "个人中心" to AssistantPage.SETTINGS,
        "ai设置" to AssistantPage.SETTINGS,
        "ai管家设置" to AssistantPage.SETTINGS,
        "账单" to AssistantPage.BILLS,
        "消费" to AssistantPage.BILLS,
        "倒数日" to AssistantPage.COUNTDOWN,
        "倒计时" to AssistantPage.COUNTDOWN,
        "教务同步" to AssistantPage.PORTAL_SYNC,
        "教务" to AssistantPage.PORTAL_SYNC,
        "课表同步" to AssistantPage.PORTAL_SYNC,
        "考试同步" to AssistantPage.PORTAL_EXAM_SYNC,
        "考试安排" to AssistantPage.PORTAL_EXAM_SYNC,
        "教务考试" to AssistantPage.PORTAL_EXAM_SYNC,
        "成绩单" to AssistantPage.GRADES,
        "成绩" to AssistantPage.GRADES,
        "gpa" to AssistantPage.GRADES,
        "绩点" to AssistantPage.GRADES,
        "学习通" to AssistantPage.STUDY,
        "超星" to AssistantPage.STUDY,
        "教学平台" to AssistantPage.STUDY,
        "学习平台" to AssistantPage.STUDY,
        "作业" to AssistantPage.STUDY,
        "雨课堂" to AssistantPage.YUKETANG,
        "雨课堂助手" to AssistantPage.YUKETANG,
    )

    private val commandPrefixes = listOf(
        "请帮我打开", "请帮我进入", "帮我切换到", "帮我点开", "帮我打开", "帮我进入",
        "请打开", "请进入", "麻烦打开", "麻烦帮我打开", "带我去", "带我到",
        "切换到", "切到", "跳到", "转到", "回到", "返回到", "返回",
        "打开", "进入", "去", "我要", "我想去", "我要去", "我想看", "我要看", "我想", "看看", "看",
        "请帮我", "帮我", "麻烦", "请",
    ).sortedByDescending { it.length }

    private val leadFillers = listOf("一下", "一下儿", "看看", "看一下", "看", "下", "到")
        .sortedByDescending { it.length }
    private val tailFillers = listOf("一下吧", "看看", "一下", "页面", "界面", "页", "吧", "呗")
        .sortedByDescending { it.length }

    private val sentencePunctuation = "。！!？?，,.；;：:~～"

    private val todoCommandPrefixes = listOf(
        "加个待办" to TodoBucket.TODO,
        "添加待办" to TodoBucket.TODO,
        "新建待办" to TodoBucket.TODO,
        "记个待办" to TodoBucket.TODO,
        "记一下待办" to TodoBucket.TODO,
        "加个任务" to TodoBucket.TODO,
        "加个收集箱" to TodoBucket.INBOX,
        "添加到收集箱" to TodoBucket.INBOX,
        "记到收集箱" to TodoBucket.INBOX,
        "记个收集箱" to TodoBucket.INBOX,
        "记一下收集箱" to TodoBucket.INBOX,
    ).sortedByDescending { it.first.length }

    private val explicitDatePattern = Regex(
        """(?:截止|ddl|到期)\s*[:：]?\s*(\d{4}-\d{2}-\d{2})""",
        RegexOption.IGNORE_CASE,
    )

    private val unsafeStarts = listOf(
        "开始跑步", "自动跑步", "帮我跑", "帮我跑步", "代跑", "刷步数", "模拟跑步", "自动代跑",
        "自动签到", "帮我签到", "代签到", "代我签到",
        "改密码", "修改密码", "重置密码", "退出登录", "注销账号",
        "清空数据", "删除所有数据", "安装更新",
    )

    private val unsafeKeywords = listOf(
        "付款码", "支付码", "收款码", "充值", "缴费", "支付", "付款", "转账", "校园卡",
        "登录", "密码", "验证码",
        "自动签到", "代签到", "自动跑步", "开始跑步", "代跑", "刷步数", "模拟跑步", "自动代跑",
        "清空数据", "删除所有数据", "安装更新", "更新安装", "系统更新",
    )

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
            else -> "我可以离线回答：今天/明天课程、本周空档、待办、余额、电费/水控、天气；" +
                "也可以说“打开课表”“我要跑步”让我切页。配置模型后可以问更开放的问题、识别图片。"
        }
    }

    /**
     * 只识别明确的白名单页面命令和危险操作口令，不把普通查询误判成页面跳转。
     * 返回 null 时由云端模型或本地问答继续处理。
     */
    fun command(message: String): LocalCommand? {
        val raw = message.trim().trim { it.isWhitespace() || it in sentencePunctuation }.trim()
        if (raw.isEmpty()) return null

        parseTodoCommand(raw)?.let { return it }

        val unsafeStart = tailCandidates(raw).firstOrNull { it in unsafeStarts }
        if (unsafeStart != null) return LocalCommand(unsafeReply(unsafeStart))

        val prefix = commandPrefixes.firstOrNull { raw.startsWith(it) } ?: return null
        val afterPrefix = stripLeadFillers(raw.removePrefix(prefix).trim())
        if (afterPrefix.isEmpty()) return null

        for (candidate in tailCandidates(afterPrefix)) {
            val key = candidate
                .replace(" ", "")
                .replace("\u3000", "")
                .lowercase()
            if (key.isEmpty()) continue
            pageAliases[key]?.let { page ->
                return LocalCommand("好的，正在打开${page.label}。", page)
            }
            val unsafeKeyword = unsafeKeywords.firstOrNull { key.contains(it) }
            if (unsafeKeyword != null) {
                return LocalCommand(unsafeReply(unsafeKeyword))
            }
        }
        return null
    }

    /**
     * 离线只处理带明确相对日期/ISO 日期的简单添加待办口令，以及收集箱记录。
     * 复杂的日期表达继续交给云端模型，避免离线规则猜错日期。
     */
    private fun parseTodoCommand(raw: String): LocalCommand? {
        val (prefix, bucket) = todoCommandPrefixes.firstOrNull { raw.startsWith(it.first) }
            ?: return null
        var text = raw.removePrefix(prefix)
            .trimStart('：', ':', '，', ',', '、', ' ', '\u3000')
            .trim()
        if (text.isEmpty()) return null

        if (bucket == TodoBucket.INBOX) {
            return LocalCommand(
                reply = "我可以帮你记到收集箱，请确认。",
                actions = listOf(
                    AssistantAction.AddTodo(
                        title = text.trimEnd { it in sentencePunctuation || it.isWhitespace() },
                        bucket = TodoBucket.INBOX,
                    ),
                ),
            )
        }

        var dueDate: LocalDate? = null
        val relative = listOf(
            "今天" to 0L,
            "明天" to 1L,
            "后天" to 2L,
        ).firstOrNull { text.startsWith(it.first) }
        if (relative != null) {
            dueDate = LocalDate.now().plusDays(relative.second)
            text = text.removePrefix(relative.first)
                .trimStart('：', ':', '，', ',', '、', ' ', '\u3000')
                .trim()
        } else {
            val match = explicitDatePattern.find(text)
            if (match != null) {
                dueDate = TimeUtils.parseIsoOrNull(match.groupValues[1])
                text = text.removeRange(match.range)
                    .trim('，', ',', '；', ';', '：', ':', ' ', '\u3000')
            }
        }
        val date = dueDate ?: return null
        val title = text.trimEnd { it in sentencePunctuation || it.isWhitespace() }.trim()
        if (title.isEmpty()) return null
        return LocalCommand(
            reply = "我可以帮你添加这条待办，请确认。",
            actions = listOf(
                AssistantAction.AddTodo(
                    title = title,
                    dueDate = date,
                    bucket = TodoBucket.TODO,
                ),
            ),
        )
    }

    private fun stripLeadFillers(value: String): String {
        var text = value.trim()
        while (text.isNotEmpty()) {
            val filler = leadFillers.firstOrNull { text.startsWith(it) } ?: break
            text = text.removePrefix(filler).trim()
        }
        return text
    }

    private fun tailCandidates(value: String): List<String> {
        val candidates = mutableListOf(value)
        var current = value
        while (current.isNotEmpty()) {
            val suffix = tailFillers.firstOrNull {
                current.endsWith(it) && current.length > it.length
            } ?: break
            current = current.removeSuffix(suffix).trim()
            if (current.isEmpty() || current in candidates) break
            candidates += current
        }
        return candidates
    }

    private fun unsafeReply(target: String): String = when {
        listOf("付款码", "支付码", "收款码", "充值", "缴费", "支付", "付款", "转账", "校园卡")
            .any { target.contains(it) } ->
            "付款码、充值、缴费、支付和校园卡资金操作需要你手动打开并确认，AI 不能代为操作。"
        listOf("登录", "密码", "验证码").any { target.contains(it) } ->
            "账号登录、密码和验证码需要你手动处理，AI 不能代为操作。"
        listOf("跑", "签到").any { target.contains(it) } ->
            "自动跑步、代跑和自动签到不在 AI 的能力范围内，需要你亲自在页面或对应 App 里手动完成。"
        listOf("清空", "删除", "更新", "卸载").any { target.contains(it) } ->
            "清空数据、删除和安装更新需要你手动在相应页面确认，AI 不会代为操作。"
        else -> "这项操作需要你手动完成，AI 管家不会代为执行。"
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
            "也可以说“打开课表”“我要跑步”直接切换页面；配置模型后还能识别图片、提案添加待办/倒数日。" +
            "所有写入都会先请你确认；付款码、充值、登录、自动跑步/签到等不会代操作。"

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
