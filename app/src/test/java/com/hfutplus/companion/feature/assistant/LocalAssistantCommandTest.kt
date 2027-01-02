package com.hfutplus.companion.feature.assistant

import com.hfutplus.companion.core.model.AssistantAction
import com.hfutplus.companion.core.model.AssistantPage
import com.hfutplus.companion.core.model.TodoBucket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LocalAssistantCommandTest {
    @Test
    fun opensAllowedPagesFromExplicitCommands() {
        assertEquals(AssistantPage.YUN, LocalAssistant.command("我要跑步")?.page)
        assertEquals(AssistantPage.TIMETABLE, LocalAssistant.command("请帮我打开课表")?.page)
        assertEquals(AssistantPage.TIMETABLE, LocalAssistant.command("我想看课程表")?.page)
        assertEquals(AssistantPage.HOME, LocalAssistant.command("打开首页")?.page)
        assertEquals(AssistantPage.AGENDA_CALENDAR, LocalAssistant.command("去日程")?.page)
        assertEquals(AssistantPage.AGENDA_TODO, LocalAssistant.command("去看看待办")?.page)
        assertEquals(AssistantPage.AGENDA_INBOX, LocalAssistant.command("打开收集箱")?.page)
        assertEquals(AssistantPage.SETTINGS, LocalAssistant.command("去我的")?.page)
        assertEquals(AssistantPage.PORTAL_EXAM_SYNC, LocalAssistant.command("打开考试同步")?.page)
        assertEquals(AssistantPage.GRADES, LocalAssistant.command("打开成绩单")?.page)
        assertEquals(AssistantPage.GRADES, LocalAssistant.command("看看成绩")?.page)
        assertEquals(AssistantPage.GRADES, LocalAssistant.command("打开GPA")?.page)
        assertEquals(AssistantPage.GRADES, LocalAssistant.command("看看绩点")?.page)
        assertEquals(AssistantPage.STUDY, LocalAssistant.command("打开学习通")?.page)
        assertEquals(AssistantPage.STUDY, LocalAssistant.command("打开教学平台")?.page)
        assertEquals(AssistantPage.YUKETANG, LocalAssistant.command("打开雨课堂")?.page)
    }

    @Test
    fun ordinaryQuestionsAreNotTreatedAsPageCommands() {
        assertNull(LocalAssistant.command("今天有什么课？"))
        assertNull(LocalAssistant.command("我还有哪些待办？"))
        assertNull(LocalAssistant.command("我想知道我的课表"))
        assertNull(LocalAssistant.command("打开不存在的功能"))
    }

    @Test
    fun proposesTodoFromOfflineCommandWithExplicitDate() {
        val command = LocalAssistant.command("加个待办：明天交概率论作业")!!
        assertEquals(
            listOf(
                AssistantAction.AddTodo(
                    title = "交概率论作业",
                    dueDate = LocalDate.now().plusDays(1),
                    bucket = TodoBucket.TODO,
                ),
            ),
            command.actions,
        )
        assertNull(command.page)

        val explicit = LocalAssistant.command("加个待办：截止 2027-01-05 交作业")!!
        assertEquals(
            listOf(
                AssistantAction.AddTodo(
                    title = "交作业",
                    dueDate = LocalDate.of(2027, 1, 5),
                    bucket = TodoBucket.TODO,
                ),
            ),
            explicit.actions,
        )
    }

    @Test
    fun proposesInboxRecordWithoutDateAndSkipsAmbiguousTodoDates() {
        val inbox = LocalAssistant.command("加个收集箱：买水")!!
        assertEquals(
            listOf(AssistantAction.AddTodo(title = "买水", bucket = TodoBucket.INBOX)),
            inbox.actions,
        )
        assertNull(LocalAssistant.command("加个待办：下周五交作业"))
        assertNull(LocalAssistant.command("加个待办：交作业"))
    }

    @Test
    fun refusesPaymentAccountAndAutomationCommands() {
        val payment = LocalAssistant.command("打开付款码")
        assertNull(payment?.page)
        assertTrue(payment?.reply?.contains("不能") == true)

        val topup = LocalAssistant.command("帮我充值")
        assertNull(topup?.page)
        assertTrue(topup?.reply?.contains("不能") == true)

        val running = LocalAssistant.command("开始跑步")
        assertNull(running?.page)
        assertTrue(running?.reply?.contains("手动") == true)

        val checkIn = LocalAssistant.command("我要自动签到")
        assertNull(checkIn?.page)
        assertTrue(checkIn?.reply?.contains("手动") == true)

        val password = LocalAssistant.command("帮我改密码")
        assertNull(password?.page)
        assertTrue(password?.reply?.contains("手动") == true)
    }
}
