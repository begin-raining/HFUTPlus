package com.hfutplus.companion.feature.portal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.AppSettings
import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.data.countdown.CountdownSource
import com.hfutplus.companion.data.countdown.CountdownStore
import com.hfutplus.companion.data.import.ImportedCourse
import com.hfutplus.companion.data.import.ImportedSession
import com.hfutplus.companion.data.import.ImportedTimetable
import com.hfutplus.companion.data.portal.PortalAuthException
import com.hfutplus.companion.data.portal.PortalExamCandidate
import com.hfutplus.companion.data.portal.PortalExamDiff
import com.hfutplus.companion.data.portal.PortalNetworkException
import com.hfutplus.companion.data.portal.PortalParseException
import com.hfutplus.companion.data.portal.PortalRepository
import com.hfutplus.companion.data.portal.PortalSessionExpiredException
import com.hfutplus.companion.data.portal.PortalTimetableCandidate
import com.hfutplus.companion.data.portal.PortalTimetableDiff
import com.hfutplus.companion.data.portal.buildPortalExamImportPlan
import com.hfutplus.companion.data.portal.buildPortalTimetableDiff
import com.hfutplus.companion.data.repository.CourseRepository
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 同一个教务同步页支持两种只读目标；页面由路由决定，不混在一个确认按钮里。 */
enum class PortalSyncMode {
    TIMETABLE,
    EXAMS,
}

data class PortalImportSuccess(
    val semesterName: String,
    val courseCount: Int,
    val sessionCount: Int,
)

data class PortalExamImportSuccess(
    val addedCount: Int,
    val changedCount: Int,
    val removedCount: Int,
    val examCount: Int,
    val skippedRows: Int,
)

data class PortalSyncUiState(
    val captcha: ByteArray? = null,
    val captchaLoading: Boolean = false,
    val loggingIn: Boolean = false,
    val fetching: Boolean = false,
    val applying: Boolean = false,
    val candidate: PortalTimetableCandidate? = null,
    val diff: PortalTimetableDiff? = null,
    val examCandidate: PortalExamCandidate? = null,
    val examDiff: PortalExamDiff? = null,
    val error: String? = null,
    val importSuccess: PortalImportSuccess? = null,
    val examImportSuccess: PortalExamImportSuccess? = null,
) {
    val isBusy: Boolean get() = captchaLoading || loggingIn || fetching || applying
}

/**
 * 教务同步状态机：登录 → 自动读取 → 差异预览 → 用户确认后写入。
 *
 * 课表导入先展示差异，Room 在一个事务里替换；考试导入只替换来源为
 * 教务考试的倒数日，手动倒数日和其他数据不受影响。导入失败时都用内存
 * 快照尝试回滚。
 */
class PortalSyncViewModel(
    private val portalRepository: PortalRepository,
    private val courseRepository: CourseRepository,
    private val settingsRepository: SettingsRepository,
    private val countdownStore: CountdownStore,
    val mode: PortalSyncMode,
) : ViewModel() {
    val info = portalRepository.info

    private val _ui = MutableStateFlow(PortalSyncUiState())
    val ui: StateFlow<PortalSyncUiState> = _ui.asStateFlow()

    init {
        if (portalRepository.info.value.hasSession) {
            _ui.value = _ui.value.copy(fetching = true)
            viewModelScope.launch { fetchResource() }
        } else {
            loadCaptcha(reset = true)
        }
    }

    fun refreshCaptcha() {
        if (_ui.value.captchaLoading || _ui.value.loggingIn) return
        loadCaptcha(reset = false)
    }

    fun login(username: String, password: String, captcha: String) {
        val state = _ui.value
        if (state.loggingIn || state.fetching || state.applying) return
        val trimmedName = username.trim()
        val trimmedCaptcha = captcha.trim()
        if (trimmedName.isEmpty()) {
            _ui.value = state.copy(error = "请输入学号或统一身份认证账号")
            return
        }
        if (password.isEmpty()) {
            _ui.value = state.copy(error = "请输入统一身份认证密码")
            return
        }
        if (state.captcha == null) {
            _ui.value = state.copy(error = "验证码尚未加载，请重试")
            return
        }
        if (trimmedCaptcha.isEmpty()) {
            _ui.value = state.copy(error = "请输入图片验证码")
            return
        }
        _ui.value = state.copy(
            loggingIn = true,
            error = null,
            candidate = null,
            diff = null,
            examCandidate = null,
            examDiff = null,
            importSuccess = null,
            examImportSuccess = null,
        )
        viewModelScope.launch {
            try {
                portalRepository.login(trimmedName, password, trimmedCaptcha)
            } catch (error: Exception) {
                _ui.value = _ui.value.copy(
                    loggingIn = false,
                    error = messageFor(error),
                )
                // 验证码可能已失效：换一个全新的 CAS 会话再读取验证码。
                loadCaptcha(reset = true)
                return@launch
            }
            _ui.value = _ui.value.copy(
                loggingIn = false,
                captcha = null,
                fetching = true,
                error = null,
            )
            fetchResource()
        }
    }

    fun retryFetch() {
        val state = _ui.value
        if (state.fetching || state.loggingIn || state.applying) return
        if (!portalRepository.info.value.hasSession) {
            loadCaptcha(reset = true)
            return
        }
        viewModelScope.launch { fetchResource() }
    }

    fun applyImport() {
        val state = _ui.value
        val canApply = when (mode) {
            PortalSyncMode.TIMETABLE -> state.candidate != null && state.diff?.hasChanges == true
            PortalSyncMode.EXAMS -> state.examCandidate != null && state.examDiff?.hasChanges == true
        }
        if (!canApply || state.fetching || state.loggingIn || state.applying) return
        _ui.value = state.copy(applying = true, error = null)
        viewModelScope.launch {
            when (mode) {
                PortalSyncMode.TIMETABLE -> applyTimetableImport()
                PortalSyncMode.EXAMS -> applyExamImport()
            }
        }
    }

    fun logout() {
        portalRepository.logout()
        _ui.value = PortalSyncUiState()
        loadCaptcha(reset = true)
    }

    private suspend fun fetchResource() {
        _ui.value = _ui.value.copy(
            fetching = true,
            error = null,
            candidate = null,
            diff = null,
            examCandidate = null,
            examDiff = null,
            importSuccess = null,
            examImportSuccess = null,
        )
        try {
            when (mode) {
                PortalSyncMode.TIMETABLE -> {
                    val candidate = portalRepository.fetchTimetable()
                    val currentSessions = courseRepository.snapshot()
                    val settings = settingsRepository.settings.first()
                    val diff = buildPortalTimetableDiff(currentSessions, settings, candidate.timetable)
                    _ui.value = _ui.value.copy(
                        fetching = false,
                        candidate = candidate,
                        diff = diff,
                    )
                }
                PortalSyncMode.EXAMS -> {
                    val candidate = portalRepository.fetchExams()
                    val plan = buildPortalExamImportPlan(countdownStore.snapshot(), candidate)
                    _ui.value = _ui.value.copy(
                        fetching = false,
                        examCandidate = candidate,
                        examDiff = plan.diff,
                    )
                }
            }
        } catch (error: PortalSessionExpiredException) {
            _ui.value = _ui.value.copy(
                fetching = false,
                error = "教务登录已过期，请重新登录",
            )
            loadCaptcha(reset = true)
        } catch (error: Exception) {
            _ui.value = _ui.value.copy(
                fetching = false,
                error = messageFor(error),
            )
        }
    }

    private suspend fun applyTimetableImport() {
        val state = _ui.value
        val candidate = state.candidate ?: return
        val diff = state.diff ?: return
        if (!diff.hasChanges) {
            _ui.value = state.copy(applying = false)
            return
        }
        val previousSessions = courseRepository.snapshot()
        val previousSettings = settingsRepository.settings.first()
        val imported = candidate.timetable
        try {
            courseRepository.replaceAll(imported)
            settingsRepository.setSemester(
                name = imported.semesterName,
                start = imported.semesterStart,
                totalWeeks = imported.totalWeeks,
            )
            portalRepository.markSynced(imported.semesterName, imported.courses.size)
            _ui.value = _ui.value.copy(
                applying = false,
                candidate = null,
                diff = null,
                importSuccess = PortalImportSuccess(
                    semesterName = imported.semesterName,
                    courseCount = imported.courses.size,
                    sessionCount = candidate.sessionCount,
                ),
            )
        } catch (error: Exception) {
            val rolledBack = rollback(previousSessions, previousSettings)
            _ui.value = _ui.value.copy(
                applying = false,
                error = if (rolledBack) {
                    "导入失败，原课表已恢复：${messageFor(error)}"
                } else {
                    "导入失败，且回滚没有完全成功；请检查“课表”后再重试。"
                },
            )
        }
    }

    private suspend fun applyExamImport() {
        val state = _ui.value
        val candidate = state.examCandidate ?: return
        val previousItems = countdownStore.snapshot()
        val plan = buildPortalExamImportPlan(previousItems, candidate)
        if (!plan.diff.hasChanges) {
            _ui.value = state.copy(applying = false, examDiff = plan.diff)
            return
        }
        try {
            val manualItems = previousItems.filter { it.source != CountdownSource.PORTAL_EXAM }
            withContext(Dispatchers.IO) {
                countdownStore.replaceAll(manualItems + plan.targetExamItems)
            }
            portalRepository.markExamSynced(plan.diff.targetExamCount)
            _ui.value = _ui.value.copy(
                applying = false,
                examCandidate = null,
                examDiff = null,
                examImportSuccess = PortalExamImportSuccess(
                    addedCount = plan.diff.addedExams.size,
                    changedCount = plan.diff.changedExams.size,
                    removedCount = plan.diff.removedExams.size,
                    examCount = plan.diff.targetExamCount,
                    skippedRows = plan.diff.skippedRows,
                ),
            )
        } catch (error: Exception) {
            val rolledBack = withContext(Dispatchers.IO) {
                runCatching { countdownStore.replaceAll(previousItems) }.isSuccess
            }
            _ui.value = _ui.value.copy(
                applying = false,
                error = if (rolledBack) {
                    "考试安排导入失败，原倒数日已恢复：${messageFor(error)}"
                } else {
                    "导入失败，且回滚没有完全成功；请检查“倒数日”后再重试。"
                },
            )
        }
    }

    private fun loadCaptcha(reset: Boolean) {
        if (_ui.value.captchaLoading) return
        _ui.value = _ui.value.copy(captchaLoading = true, captcha = null)
        viewModelScope.launch {
            try {
                val captcha = if (reset) {
                    portalRepository.startLogin()
                } else {
                    portalRepository.refreshCaptcha()
                }
                _ui.value = _ui.value.copy(
                    captcha = captcha.image,
                    captchaLoading = false,
                )
            } catch (error: Exception) {
                _ui.value = _ui.value.copy(
                    captchaLoading = false,
                    error = messageFor(error),
                )
            }
        }
    }

    private suspend fun rollback(
        previousSessions: List<CourseSession>,
        previousSettings: AppSettings,
    ): Boolean {
        val restored = runCatching {
            courseRepository.replaceAll(snapshotTimetable(previousSessions, previousSettings))
        }.isSuccess
        val settingsRestored = runCatching {
            settingsRepository.setSemester(
                previousSettings.semesterName,
                previousSettings.semesterStart,
                previousSettings.totalWeeks,
            )
        }.isSuccess
        return restored && settingsRestored
    }

    private fun snapshotTimetable(
        sessions: List<CourseSession>,
        settings: AppSettings,
    ): ImportedTimetable = ImportedTimetable(
        semesterName = settings.semesterName,
        semesterStart = settings.semesterStart,
        totalWeeks = settings.totalWeeks,
        courses = sessions
            .groupBy { Triple(it.courseName, it.teacher, it.colorIndex) }
            .map { (key, list) ->
                ImportedCourse(
                    code = "",
                    name = key.first,
                    teacher = key.second,
                    colorIndex = key.third,
                    sessions = list.map {
                        ImportedSession(
                            dayOfWeek = it.dayOfWeek,
                            startPeriod = it.startPeriod,
                            endPeriod = it.endPeriod,
                            room = it.room,
                            weeks = it.weeks.raw,
                        )
                    },
                )
            },
    )

    private fun messageFor(error: Exception): String = when (error) {
        is PortalAuthException,
        is PortalNetworkException,
        is PortalParseException,
        is PortalSessionExpiredException,
        -> error.message ?: "教务同步失败，请稍后重试"
        is IllegalStateException -> error.message ?: "本地数据保存失败，请稍后重试"
        else -> "教务同步失败，请稍后重试"
    }

    companion object {
        fun factory(
            portalRepository: PortalRepository,
            courseRepository: CourseRepository,
            settingsRepository: SettingsRepository,
            countdownStore: CountdownStore,
            mode: PortalSyncMode,
        ) = viewModelFactory {
            initializer {
                PortalSyncViewModel(
                    portalRepository = portalRepository,
                    courseRepository = courseRepository,
                    settingsRepository = settingsRepository,
                    countdownStore = countdownStore,
                    mode = mode,
                )
            }
        }
    }
}
