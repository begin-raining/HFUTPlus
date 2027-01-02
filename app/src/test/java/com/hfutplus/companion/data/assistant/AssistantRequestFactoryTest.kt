package com.hfutplus.companion.data.assistant

import com.hfutplus.companion.core.model.AssistantContext
import com.hfutplus.companion.core.model.AssistantImage
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AssistantRequestFactoryTest {
    private val context = AssistantContext(
        courses = emptyList(),
        todos = emptyList(),
        campusCardBalance = null,
        electricity = null,
        water = null,
        weather = null,
        semesterName = "2026-2027学年第一学期",
        week = 17,
        now = Instant.parse("2027-01-02T12:00:00Z"),
    )

    @Test
    fun sendsPlainTextWhenNoImageIsAttached() {
        val payload = AssistantRequestFactory.buildPayload("model-a", "今天有什么课？", context)
        val userMessage = payload["messages"]!!.jsonArray[1].jsonObject
        val content = userMessage["content"]!!

        assertTrue(content is JsonPrimitive)
        assertTrue(content.jsonPrimitive.content.contains("今天有什么课？"))
        assertEquals("model-a", payload["model"]!!.jsonPrimitive.content)
    }

    @Test
    fun sendsOpenAiCompatibleImageDataUrl() {
        val image = AssistantImage(byteArrayOf(1, 2, 3), "image/jpeg")
        val payload = AssistantRequestFactory.buildPayload("vision-model", "识别这张图", context, image)
        val userMessage = payload["messages"]!!.jsonArray[1].jsonObject
        val content = userMessage["content"] as JsonArray
        val textPart = content[0].jsonObject
        val imagePart = content[1].jsonObject
        val imageUrl = imagePart["image_url"]!!.jsonObject["url"]!!.jsonPrimitive.content

        assertEquals("text", textPart["type"]!!.jsonPrimitive.content)
        assertEquals("image_url", imagePart["type"]!!.jsonPrimitive.content)
        assertEquals("data:image/jpeg;base64,AQID", imageUrl)
        assertTrue(textPart["text"]!!.jsonPrimitive.content.contains("用户附加了一张图片"))
    }

    @Test
    fun promptListsAllowedPagesAndSafeActions() {
        val prompt = AssistantRequestFactory.buildUserPrompt("带我去跑步", context, hasImage = false)

        assertTrue(prompt.contains("\"timetable\"=课表"))
        assertTrue(prompt.contains("\"run\"=跑步"))
        assertTrue(prompt.contains("open_page"))
        assertTrue(prompt.contains("add_countdown"))
        assertTrue(prompt.contains("bucket"))
        assertTrue(prompt.contains("确认框"))
    }
}
