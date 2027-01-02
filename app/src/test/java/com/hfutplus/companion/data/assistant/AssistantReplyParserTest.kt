package com.hfutplus.companion.data.assistant

import com.hfutplus.companion.core.model.AssistantAction
import com.hfutplus.companion.core.model.AssistantPage
import com.hfutplus.companion.core.model.TodoBucket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AssistantReplyParserTest {
    @Test
    fun parsesPageAction() {
        val reply = AssistantReplyParser.parse(
            """{"reply":"好的，打开课表","actions":[{"type":"open_page","page":"timetable"}]}""",
        )

        assertEquals("好的，打开课表", reply.content)
        assertEquals(listOf(AssistantAction.OpenPage(AssistantPage.TIMETABLE)), reply.actions)
    }

    @Test
    fun parsesTodoBucketAndCountdownActions() {
        val reply = AssistantReplyParser.parse(
            """
            {"reply":"好的",
             "actions":[
               {"type":"add_todo","title":"买水","bucket":"INBOX","due":"2027-01-05"},
               {"type":"add_todo","title":"交作业","bucket":"TODO","due":"2027-01-08","priority":"HIGH"},
               {"type":"add_countdown","title":"放假","date":"2027-01-20"},
               {"type":"due_todo","todo_id":7,"due":"2027-01-09"},
               {"type":"complete_todo","todo_id":8}
             ]}
            """.trimIndent(),
        )

        assertEquals(5, reply.actions.size)
        val inbox = reply.actions[0] as AssistantAction.AddTodo
        assertEquals(TodoBucket.INBOX, inbox.bucket)
        assertEquals("买水", inbox.title)
        val todo = reply.actions[1] as AssistantAction.AddTodo
        assertEquals(TodoBucket.TODO, todo.bucket)
        assertEquals(LocalDate.of(2027, 1, 8), todo.dueDate)
        assertEquals(AssistantAction.AddCountdown("放假", LocalDate.of(2027, 1, 20)), reply.actions[2])
        assertEquals(AssistantAction.SetTodoDue(7, null, LocalDate.of(2027, 1, 9)), reply.actions[3])
        assertEquals(AssistantAction.CompleteTodo(8, null), reply.actions[4])
    }

    @Test
    fun ignoresUnknownOrDangerousActionsAndKeepsReply() {
        val reply = AssistantReplyParser.parse(
            """
            {"reply":"我不能代你打开付款码",
             "actions":[
               {"type":"open_page","page":"payment-code"},
               {"type":"delete_todo","todo_id":1},
               {"type":"add_countdown","title":"缺日期"}
             ]}
            """.trimIndent(),
        )

        assertEquals("我不能代你打开付款码", reply.content)
        assertTrue(reply.actions.isEmpty())
        assertEquals("普通文字回复", AssistantReplyParser.parse("普通文字回复").content)
    }

    @Test
    fun toleratesMalformedActionsField() {
        val reply = AssistantReplyParser.parse("""{"reply":"还在","actions":"not-an-array"}""")

        assertEquals("还在", reply.content)
        assertTrue(reply.actions.isEmpty())
    }
}
