package com.hfutplus.companion.data.study

import com.hfutplus.companion.core.model.StudyCourse
import com.hfutplus.companion.core.model.StudyWorkStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ChaoxingParsersTest {
    private val course = StudyCourse(
        courseId = "267388254",
        classId = "155463739",
        name = "商业银行经营管理",
        teacher = "某老师",
    )

    private val workListHtml = """
        <html><body><dl class="worksList">
          <dt class="clearfix" data="/work/phone/task-work?taskrefId=57616708&amp;courseId=267388254&amp;classId=155463739&amp;enc_task=abc" status="1">
            <div class="fl workLeft"><h3>  第六章 商业银行的资产负债管理</h3><p>2026-10-27</p></div>
            <span class="fr workRight doWOrk"><b>做作业</b></span>
          </dt>
          <dt class="clearfix" data="/work/phone/task-work?taskrefId=2&amp;courseId=267388254&amp;classId=155463739" status="3">
            <div class="fl workLeft"><h3>第三章 作业</h3><p>2026-10-20</p></div>
          </dt>
          <dt class="clearfix" data="/work/phone/task-work?taskrefId=3&amp;courseId=267388254&amp;classId=155463739" status="4">
            <div class="fl workLeft"><h3>第二章 作业</h3><p>2026-10-13</p></div>
          </dt>
          <dt class="clearfix" data="/work/phone/task-work?taskrefId=4&amp;courseId=267388254&amp;classId=155463739" status="2">
            <div class="fl workLeft"><h3>第一章 作业</h3><p>长期有效</p></div>
          </dt>
        </dl></body></html>
    """.trimIndent()

    private val workDetailHtml = """
        <html><body><div class="wid750">
          <p>作业 第四章 信息不对称、金融共识机制...</p>
          <p>开始时间：10-29 10:06 截止时间：2027-01-01 00:00</p>
          <p>本次成绩 92 分 共包含15道题目。</p>
        </div></body></html>
    """.trimIndent()

    @Test
    fun parsesCourseListWithObjectAndJsonStringContent() {
        val payload = """
            {"result":1,"channelList":[
              {"cpi":"509","content":{"id":155463739,"teacherfactor":"某老师",
                "course":{"data":[{"id":267388254,"name":"商业银行经营管理"}]}}},
              {"cpi":"510","content":"{\"id\":155463740,\"teacherfactor\":\"李老师\",\"course\":{\"data\":[{\"id\":267388255,\"name\":\"金融市场学\"}]}}"}
            ]}
        """.trimIndent()

        val result = ChaoxingParsers.parseCourses(payload)

        assertTrue(result.success)
        assertEquals(2, result.courses.size)
        assertEquals("267388254", result.courses[0].courseId)
        assertEquals("155463739", result.courses[0].classId)
        assertEquals("某老师", result.courses[0].teacher)
        assertEquals("509", result.courses[0].cpi)
        assertEquals("金融市场学", result.courses[1].name)
        assertEquals("155463740", result.courses[1].classId)
    }

    @Test
    fun courseListWithoutSuccessResultIsNotTrusted() {
        val failed = ChaoxingParsers.parseCourses("<html>请登录</html>")
        val errorObject = ChaoxingParsers.parseCourses("""{"result":0,"msg":"没有登录"}""")

        assertFalse(failed.success)
        assertFalse(errorObject.success)
        assertTrue(errorObject.courses.isEmpty())
    }

    @Test
    fun parsesWorkListStatusAndRelativeUrls() {
        val works = ChaoxingParsers.parseWorkList(workListHtml, course)

        assertEquals(4, works.size)
        assertEquals("第六章 商业银行的资产负债管理", works[0].title)
        assertEquals(StudyWorkStatus.TODO, works[0].status)
        assertEquals(StudyWorkStatus.SUBMITTED, works[1].status)
        assertEquals(StudyWorkStatus.GRADED, works[2].status)
        assertEquals(StudyWorkStatus.EXPIRED, works[3].status)
        assertEquals("商业银行经营管理", works[0].courseName)
        assertTrue(works[0].url.startsWith("https://mooc1-api.chaoxing.com/work/phone/task-work"))
        assertEquals(
            LocalDateTime.of(2026, 10, 27, 0, 0)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            works[0].publishAtMillis,
        )
        assertNull(works[3].publishAtMillis)
    }

    @Test
    fun parsesWorkDetailDueTimeAndScore() {
        val detail = ChaoxingParsers.parseWorkDetail(workDetailHtml)

        assertEquals(
            LocalDateTime.of(2027, 1, 1, 0, 0)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            detail.dueAtMillis,
        )
        assertEquals("92", detail.score)
        assertTrue(detail.startAtMillis != null)
    }

    @Test
    fun parsesNoticesWithReadFlagAndPagingCursor() {
        val payload = """
            {"result":1,"data":{"notices":{"lastGetId":"1049","list":[
              {"id":1049,"title":"作业提醒","content":"<p>请在周五前提交</p>","sendTime":"2026-03-18 19:32:42","isread":"0"},
              {"id":1050,"title":"已读通知","content":"正文","sendTime":"2026-03-18 20:00:00","isread":1}
            ]}}}
        """.trimIndent()

        val page = ChaoxingParsers.parseNotices(payload)

        assertTrue(page.success)
        assertEquals(2, page.notices.size)
        assertEquals("1049", page.notices[0].id)
        assertEquals("请在周五前提交", page.notices[0].content)
        assertFalse(page.notices[0].isRead)
        assertEquals("2026-03-18 19:32:42", page.notices[0].sentAt)
        assertTrue(page.notices[1].isRead)
        assertEquals("1049", page.lastGetId)
    }

    @Test
    fun parsesCoursewareFoldersAndFiles() {
        val payload = """
            {"data":{"list":[
              {"id":"folder-1","title":"第一章","isFolder":true},
              {"id":"file-1","name":"第一章课件.pdf","type":"pdf","size":"1.2MB","creatorName":"老师","createTime":"2026-09-10"}
            ]}}
        """.trimIndent()

        val items = ChaoxingParsers.parseCourseware(payload, course)

        assertEquals(2, items.size)
        assertTrue(items[0].isFolder)
        assertEquals("第一章", items[0].name)
        assertFalse(items[1].isFolder)
        assertEquals("第一章课件.pdf", items[1].name)
        assertEquals("pdf", items[1].fileType)
        assertEquals("1.2MB", items[1].sizeLabel)
        assertEquals("老师", items[1].creator)
    }

    @Test
    fun detectsLoginAndAntiBotPages() {
        assertTrue(ChaoxingParsers.looksLikeLoginHtml("<title>用户登录</title>"))
        assertTrue(
            ChaoxingParsers.looksLikeLoginHtml(
                "<form action=\"https://passport2.chaoxing.com/login\"></form>",
            ),
        )
        assertFalse(ChaoxingParsers.looksLikeLoginHtml(workListHtml))
    }
}
