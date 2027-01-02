package com.hfutplus.companion.feature.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.StudyClassSlot
import com.hfutplus.companion.core.model.StudyCourse
import com.hfutplus.companion.core.model.StudyCourseware
import com.hfutplus.companion.core.model.StudyNotice
import com.hfutplus.companion.core.model.StudyTab
import com.hfutplus.companion.core.model.StudyWork
import com.hfutplus.companion.data.repository.CourseRepository
import com.hfutplus.companion.data.settings.SettingsRepository
import com.hfutplus.companion.data.study.ChaoxingCookieJar
import com.hfutplus.companion.data.study.StudyCookie
import com.hfutplus.companion.data.study.StudyRepository
import com.hfutplus.companion.data.study.StudySessionExpiredException
import com.hfutplus.companion.data.study.YuketangManualLogStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class CoursewareLevel(
    val title: String,
    val course: StudyCourse,
    val parentFolderId: String,
    val items: List<StudyCourseware>,
)

data class StudyUiState(
    val loggedIn: Boolean = false,
    val isLoggingIn: Boolean = false,
    val loginError: String? = null,
    val sessionExpired: Boolean = false,
    val selectedTab: StudyTab = StudyTab.WORKS,
    val courses: List<StudyCourse> = emptyList(),
    val works: List<StudyWork> = emptyList(),
    val notices: List<StudyNotice> = emptyList(),
    val coursewareLevels: List<CoursewareLevel> = emptyList(),
    val coursesLoaded: Boolean = false,
    val worksLoaded: Boolean = false,
    val noticesLoaded: Boolean = false,
    val coursesLoading: Boolean = false,
    val worksLoading: Boolean = false,
    val noticesLoading: Boolean = false,
    val coursewareLoading: Boolean = false,
    val warnings: List<String> = emptyList(),
    val error: String? = null,
    val lastUpdatedAtMillis: Long? = null,
    val today: LocalDate = LocalDate.now(),
    val todayClasses: List<StudyClassSlot> = emptyList(),
)

/**
 * 教学平台状态。学习通数据只在当前页面内存中保存，不落地；会话失效会清掉
 * 加密 Cookie 并引导重新登录。雨课堂页签只读取本地课表 + 手动勾选记录，不联网。
 */
class StudyViewModel(
    private val repository: StudyRepository,
    private val courseRepository: CourseRepository,
    private val settingsRepository: SettingsRepository,
    private val tabRequestStore: StudyTabRequestStore,
    private val manualLogStore: YuketangManualLogStore,
    private val cookieJar: ChaoxingCookieJar,
) : ViewModel() {
    private val _state = MutableStateFlow(StudyUiState(loggedIn = repository.hasSession()))
    val state: StateFlow<StudyUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            tabRequestStore.request.collect { tab ->
                if (tab != null) {
                    tabRequestStore.consume()
                    selectTab(tab)
                }
            }
        }
        viewModelScope.launch {
            combine(
                courseRepository.sessions,
                settingsRepository.settings,
                manualLogStore.marks,
            ) { sessions, settings, marks ->
                val today = LocalDate.now()
                val classes = buildStudyClassSlots(
                    sessions = sessions,
                    semesterStart = settings.semesterStart,
                    totalWeeks = settings.totalWeeks,
                    today = today,
                    marks = marks,
                )
                today to classes
            }.collect { (today, classes) ->
                _state.update { it.copy(today = today, todayClasses = classes) }
            }
        }
        if (_state.value.loggedIn) {
            loadCourses(force = false)
        }
    }

    fun selectTab(tab: StudyTab) {
        _state.update { it.copy(selectedTab = tab, error = null) }
        loadTabIfNeeded(tab)
    }

    fun refresh() {
        val state = _state.value
        if (!state.loggedIn) return
        when (state.selectedTab) {
            StudyTab.WORKS -> {
                if (state.coursesLoading || state.worksLoading) return
                _state.update { it.copy(error = null) }
                loadTabIfNeeded(StudyTab.WORKS, force = true)
            }
            StudyTab.NOTICES -> {
                if (state.noticesLoading) return
                _state.update { it.copy(error = null) }
                loadTabIfNeeded(StudyTab.NOTICES, force = true)
            }
            StudyTab.COURSEWARE -> {
                if (state.coursesLoading || state.coursewareLoading) return
                _state.update {
                    it.copy(
                        error = null,
                        coursesLoaded = false,
                        coursewareLevels = emptyList(),
                    )
                }
                loadCourses(force = false)
            }
            StudyTab.YUKETANG -> Unit
        }
    }

    fun completeLogin(cookies: List<StudyCookie>) {
        if (_state.value.isLoggingIn) return
        _state.update { it.copy(isLoggingIn = true, loginError = null) }
        viewModelScope.launch {
            repository.validateAndSave(cookies)
                .onSuccess {
                    _state.update {
                        it.copy(
                            loggedIn = true,
                            sessionExpired = false,
                            isLoggingIn = false,
                            loginError = null,
                            coursesLoaded = false,
                            worksLoaded = false,
                            noticesLoaded = false,
                            courses = emptyList(),
                            works = emptyList(),
                            notices = emptyList(),
                            coursewareLevels = emptyList(),
                            warnings = emptyList(),
                            error = null,
                        )
                    }
                    // Cookie 已进入 Keystore 加密存储；清掉 WebView 自己的明文 Cookie 库。
                    cookieJar.clear()
                    loadCourses(force = false)
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoggingIn = false,
                            loginError = error.message ?: "学习通登录校验失败",
                        )
                    }
                }
        }
    }

    fun clearLoginError() {
        _state.update { it.copy(loginError = null) }
    }

    fun logout() {
        repository.logout()
        cookieJar.clear()
        _state.update { loggedOutState(it, sessionExpired = false, loginError = null) }
    }

    fun openCourseware(course: StudyCourse) {
        if (_state.value.coursewareLoading) return
        _state.update { it.copy(coursewareLoading = true, error = null) }
        viewModelScope.launch {
            repository.fetchCourseware(course, "0")
                .onSuccess { items ->
                    _state.update {
                        it.copy(
                            coursewareLevels = listOf(
                                CoursewareLevel(
                                    title = course.name,
                                    course = course,
                                    parentFolderId = "0",
                                    items = items,
                                ),
                            ),
                            coursewareLoading = false,
                            lastUpdatedAtMillis = System.currentTimeMillis(),
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(coursewareLoading = false) }
                    handleFailure(error)
                }
        }
    }

    fun openCoursewareFolder(folder: StudyCourseware) {
        if (_state.value.coursewareLoading || !folder.isFolder) return
        val level = _state.value.coursewareLevels.lastOrNull() ?: return
        _state.update { it.copy(coursewareLoading = true, error = null) }
        viewModelScope.launch {
            repository.fetchCourseware(level.course, folder.dataId)
                .onSuccess { items ->
                    _state.update {
                        it.copy(
                            coursewareLevels = it.coursewareLevels + CoursewareLevel(
                                title = folder.name,
                                course = level.course,
                                parentFolderId = folder.dataId,
                                items = items,
                            ),
                            coursewareLoading = false,
                            lastUpdatedAtMillis = System.currentTimeMillis(),
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(coursewareLoading = false) }
                    handleFailure(error)
                }
        }
    }

    fun backCourseware() {
        if (_state.value.coursewareLoading) return
        _state.update {
            it.copy(coursewareLevels = it.coursewareLevels.dropLast(1))
        }
    }

    fun toggleManualMark(sessionId: Long) {
        manualLogStore.toggle(sessionId, LocalDate.now())
    }

    private fun loadTabIfNeeded(tab: StudyTab, force: Boolean = false) {
        val state = _state.value
        if (!state.loggedIn) return
        if (tab == StudyTab.YUKETANG) return
        if (tab == StudyTab.NOTICES) {
            if (force || !state.noticesLoaded) loadNotices()
            return
        }
        if (!state.coursesLoaded) {
            if (!state.coursesLoading) loadCourses(force = false)
            return
        }
        when (tab) {
            StudyTab.WORKS -> if (force || !state.worksLoaded) loadWorks()
            StudyTab.COURSEWARE -> Unit
            StudyTab.NOTICES, StudyTab.YUKETANG -> Unit
        }
    }

    private fun loadCourses(force: Boolean) {
        val state = _state.value
        if (state.coursesLoading) return
        if (state.coursesLoaded && !force) return
        _state.update { it.copy(coursesLoading = true, error = null) }
        viewModelScope.launch {
            repository.fetchCourses()
                .onSuccess { courses ->
                    _state.update {
                        it.copy(
                            courses = courses,
                            coursesLoaded = true,
                            coursesLoading = false,
                            lastUpdatedAtMillis = System.currentTimeMillis(),
                        )
                    }
                    loadTabIfNeeded(_state.value.selectedTab)
                }
                .onFailure { error ->
                    _state.update { it.copy(coursesLoading = false) }
                    handleFailure(error)
                }
        }
    }

    private fun loadWorks() {
        val state = _state.value
        if (state.worksLoading) return
        _state.update { it.copy(worksLoading = true, error = null) }
        viewModelScope.launch {
            repository.fetchWorks(state.courses)
                .onSuccess { result ->
                    _state.update {
                        it.copy(
                            works = result.items,
                            warnings = result.warnings,
                            worksLoaded = true,
                            worksLoading = false,
                            lastUpdatedAtMillis = System.currentTimeMillis(),
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(worksLoading = false) }
                    handleFailure(error)
                }
        }
    }

    private fun loadNotices() {
        val state = _state.value
        if (state.noticesLoading) return
        _state.update { it.copy(noticesLoading = true, error = null) }
        viewModelScope.launch {
            repository.fetchNotices()
                .onSuccess { notices ->
                    _state.update {
                        it.copy(
                            notices = notices,
                            noticesLoaded = true,
                            noticesLoading = false,
                            lastUpdatedAtMillis = System.currentTimeMillis(),
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(noticesLoading = false) }
                    handleFailure(error)
                }
        }
    }

    private fun handleFailure(error: Throwable) {
        if (error is StudySessionExpiredException) {
            repository.logout()
            cookieJar.clear()
            _state.update {
                loggedOutState(it, sessionExpired = true, loginError = null)
            }
        } else {
            _state.update {
                it.copy(
                    coursesLoading = false,
                    worksLoading = false,
                    noticesLoading = false,
                    coursewareLoading = false,
                    error = error.message?.takeIf { message -> message.isNotBlank() } ?: "读取失败",
                )
            }
        }
    }

    private fun loggedOutState(
        current: StudyUiState,
        sessionExpired: Boolean,
        loginError: String?,
    ): StudyUiState = current.copy(
        loggedIn = false,
        isLoggingIn = false,
        loginError = loginError,
        sessionExpired = sessionExpired,
        courses = emptyList(),
        works = emptyList(),
        notices = emptyList(),
        coursewareLevels = emptyList(),
        coursesLoaded = false,
        worksLoaded = false,
        noticesLoaded = false,
        coursesLoading = false,
        worksLoading = false,
        noticesLoading = false,
        coursewareLoading = false,
        warnings = emptyList(),
        error = null,
        lastUpdatedAtMillis = null,
    )

    companion object {
        fun factory(
            repository: StudyRepository,
            courseRepository: CourseRepository,
            settingsRepository: SettingsRepository,
            tabRequestStore: StudyTabRequestStore,
            manualLogStore: YuketangManualLogStore,
            cookieJar: ChaoxingCookieJar,
        ) = viewModelFactory {
            initializer {
                StudyViewModel(
                    repository,
                    courseRepository,
                    settingsRepository,
                    tabRequestStore,
                    manualLogStore,
                    cookieJar,
                )
            }
        }
    }
}
