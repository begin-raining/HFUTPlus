package com.hfutplus.companion.data.study

import com.hfutplus.companion.core.model.StudyCourse
import com.hfutplus.companion.core.model.StudyCourseware
import com.hfutplus.companion.core.model.StudyNotice
import com.hfutplus.companion.core.model.StudyWork
import com.hfutplus.companion.core.model.StudyWorkStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Collections

data class StudyFetchResult<T>(
    val items: T,
    val warnings: List<String> = emptyList(),
)

class StudyRepository(
    private val sessionStore: StudySessionStore,
) {
    fun hasSession(): Boolean = sessionStore.hasSession()

    fun lastLoginAt(): Long? = sessionStore.lastLoginAt()

    suspend fun validateAndSave(cookies: List<StudyCookie>): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val client = ChaoxingClient(cookies)
                val result = client.fetchCourseList()
                if (!result.success) {
                    throw StudySessionExpiredException("学习通会话无效")
                }
                sessionStore.saveCookies(cookies)
            }
        }

    suspend fun fetchCourses(): Result<List<StudyCourse>> =
        withContext(Dispatchers.IO) {
            runCatching { ChaoxingClient(sessionStore.loadCookies()).fetchCourses() }
        }

    suspend fun fetchWorks(
        courses: List<StudyCourse>,
    ): Result<StudyFetchResult<List<StudyWork>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val client = ChaoxingClient(sessionStore.loadCookies())
                val semaphore = Semaphore(4)
                val warnings = Collections.synchronizedList(mutableListOf<String>())
                val rawWorks = coroutineScope {
                    courses.map { course ->
                        async {
                            semaphore.withPermit {
                                runCatching { client.fetchWorks(course) }
                                    .onFailure { error ->
                                        if (error is StudySessionExpiredException) throw error
                                        warnings += "作业列表读取失败：${course.name}（${error.readable()}）"
                                    }
                                    .getOrDefault(emptyList())
                            }
                        }
                    }.awaitAll().flatten()
                }
                val pendingDetails = rawWorks
                    .filter { it.status == StudyWorkStatus.TODO && it.url.isNotBlank() }
                    .take(MAX_DETAIL_REQUESTS)
                val details = coroutineScope {
                    pendingDetails.map { work ->
                        async {
                            semaphore.withPermit {
                                runCatching { client.fetchWorkDetail(work) }.getOrNull()
                            }
                        }
                    }.awaitAll()
                }
                val detailsByKey = pendingDetails.zip(details)
                    .mapNotNull { (work, detail) -> detail?.let { work.key to it } }
                    .toMap()
                val works = rawWorks.map { work ->
                    val detail = detailsByKey[work.key]
                    if (detail == null) {
                        work
                    } else {
                        work.copy(
                            dueAtMillis = detail.dueAtMillis ?: work.dueAtMillis,
                            score = detail.score.ifBlank { work.score },
                        )
                    }
                }.sortedWith(
                    compareBy<StudyWork> {
                        when (it.status) {
                            StudyWorkStatus.TODO -> 0
                            StudyWorkStatus.SUBMITTED -> 1
                            StudyWorkStatus.GRADED -> 2
                            StudyWorkStatus.EXPIRED -> 3
                            StudyWorkStatus.UNKNOWN -> 4
                        }
                    }.thenBy { it.dueAtMillis ?: Long.MAX_VALUE }
                        .thenByDescending { it.publishAtMillis ?: 0L },
                )
                StudyFetchResult(works, warnings.toList())
            }
        }

    suspend fun fetchNotices(): Result<List<StudyNotice>> =
        withContext(Dispatchers.IO) {
            runCatching { ChaoxingClient(sessionStore.loadCookies()).fetchNotices() }
        }

    suspend fun fetchCourseware(
        course: StudyCourse,
        parentFolderId: String = "0",
    ): Result<List<StudyCourseware>> =
        withContext(Dispatchers.IO) {
            runCatching {
                ChaoxingClient(sessionStore.loadCookies())
                    .fetchCourseware(course, parentFolderId)
            }
        }

    fun logout() {
        sessionStore.clearSession()
    }

    private fun Throwable.readable(): String =
        message?.takeIf { it.isNotBlank() } ?: javaClass.simpleName

    private companion object {
        const val MAX_DETAIL_REQUESTS = 80
    }
}
