package com.hfutplus.companion.core.model

/**
 * AI 管家可以建议/打开的白名单页面。支付码、充值/缴费、登录、密码、自动跑步、
 * 自动签到、更新安装、删除数据等危险或不适合 AI 代操作的入口不在其中。
 */
enum class AssistantPage(
    val key: String,
    val label: String,
) {
    HOME("home", "首页"),
    TIMETABLE("timetable", "课表"),
    AGENDA_CALENDAR("agenda", "日程"),
    AGENDA_TODO("todo", "待办"),
    AGENDA_INBOX("inbox", "收集箱"),
    YUN("run", "跑步"),
    ASSISTANT("assistant", "AI 管家"),
    SETTINGS("settings", "我的/设置"),
    BILLS("bills", "账单"),
    COUNTDOWN("countdown", "倒数日"),
    PORTAL_SYNC("portal_timetable_sync", "教务课表同步"),
    PORTAL_EXAM_SYNC("portal_exam_sync", "教务考试同步"),
    GRADES("grades", "成绩单"),
    STUDY("study", "教学平台"),
    YUKETANG("yuketang", "雨课堂"),
    ;

    companion object {
        fun fromKey(value: String): AssistantPage? {
            val normalized = value.trim().lowercase()
            return entries.firstOrNull {
                it.key.equals(normalized, ignoreCase = true) ||
                    it.name.equals(normalized, ignoreCase = true)
            }
        }
    }
}
