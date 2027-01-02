package com.hfutplus.companion.feature.home

/**
 * 首页服务卡片的目标。真正的导航由 HFUTPlusApp 统一处理；
 * 这样首页只描述“去哪儿”，不用知道 NavController 或各种 RequestStore 的细节。
 */
enum class HomeDestination {
    TIMETABLE,
    AGENDA_CALENDAR,
    AGENDA_TODO,
    AGENDA_INBOX,
    ASSISTANT,
    CAMPUS_CARD_SETTINGS,
    UTILITY_SETTINGS,
    BILLS,
    COUNTDOWN,
    PAYMENT_CODE,
    STUDY_WORKS,
    STUDY_NOTICES,
    STUDY_COURSEWARE,
    STUDY_YUKETANG,
    GRADES,
    PORTAL_SYNC,
    PORTAL_EXAM_SYNC,
}
