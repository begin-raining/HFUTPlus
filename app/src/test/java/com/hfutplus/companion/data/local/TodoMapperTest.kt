package com.hfutplus.companion.data.local

import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.core.model.TodoPriority
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TodoMapperTest {
    @Test
    fun todoBucketRoundTripsThroughEntity() {
        val item = TodoItem(
            id = 7,
            title = "随手记",
            notes = "稍后再看",
            dueDate = null,
            priority = TodoPriority.LOW,
            isDone = false,
            createdAtEpochDay = LocalDate.of(2026, 12, 31).toEpochDay(),
            bucket = TodoBucket.INBOX,
        )

        val entity = item.toEntity()

        assertEquals("INBOX", entity.bucket)
        assertEquals(TodoBucket.INBOX, entity.toDomain().bucket)
    }

    @Test
    fun legacyRowsDefaultToTodoBucket() {
        val entity = TodoEntity(
            id = 1,
            title = "旧待办",
        )

        assertEquals("TODO", entity.bucket)
        assertEquals(TodoBucket.TODO, entity.toDomain().bucket)
    }

    @Test
    fun unknownBucketFallsBackToTodoBucket() {
        val entity = TodoEntity(
            id = 2,
            title = "旧数据",
            bucket = "SOMETHING_ELSE",
        )

        assertEquals(TodoBucket.TODO, entity.toDomain().bucket)
    }
}
