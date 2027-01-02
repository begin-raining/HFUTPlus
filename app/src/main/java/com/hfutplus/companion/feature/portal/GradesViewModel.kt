package com.hfutplus.companion.feature.portal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.data.portal.PortalGradeSemester
import com.hfutplus.companion.data.portal.PortalGradeSheet
import com.hfutplus.companion.data.portal.PortalRepository
import com.hfutplus.companion.data.portal.PortalSessionExpiredException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GradesUiState(
    val loading: Boolean = true,
    val semesters: List<PortalGradeSemester> = emptyList(),
    val selectedSemester: PortalGradeSemester? = null,
    val sheet: PortalGradeSheet = PortalGradeSheet(emptyList()),
    val dataId: String = "",
    val error: String? = null,
    val sessionExpired: Boolean = false,
    val loaded: Boolean = false,
)

/**
 * 成绩单只读状态机：读取学期 → 读取成绩表 → 本地筛选/排序。
 * 成绩不写入 Room / DataStore，离开页面即丢弃；会话过期时提示重新登录。
 */
class GradesViewModel(
    private val repository: PortalRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(GradesUiState())
    val state: StateFlow<GradesUiState> = _state.asStateFlow()
    private var loadJob: Job? = null
    private var generation = 0

    init {
        refresh()
    }

    /** 重新读取学期和首屏成绩；首屏为空白时按 HFUTBox 的做法回退一个学期。 */
    fun refresh() {
        val token = ++generation
        loadJob?.cancel()
        _state.value = GradesUiState(loading = true)
        loadJob = viewModelScope.launch {
            try {
                val list = repository.fetchGradeSemesters()
                if (token != generation) return@launch
                if (list.semesters.isEmpty()) {
                    _state.value = GradesUiState(
                        loading = false,
                        dataId = list.dataId,
                        loaded = true,
                    )
                    return@launch
                }
                var index = 0
                var selected = list.semesters[index]
                _state.update {
                    it.copy(
                        semesters = list.semesters,
                        selectedSemester = selected,
                        dataId = list.dataId,
                    )
                }
                var sheet = repository.fetchGradeSheet(list.dataId, selected.id)
                if (token != generation) return@launch
                // 最新学期可能还没出分（或全是待评教），自动回退到更早的一个学期。
                if (sheet.stats.gradedCount == 0 && list.semesters.size > 1) {
                    index = 1
                    selected = list.semesters[index]
                    _state.update {
                        it.copy(
                            selectedSemester = selected,
                            sheet = PortalGradeSheet(emptyList()),
                        )
                    }
                    sheet = repository.fetchGradeSheet(list.dataId, selected.id)
                    if (token != generation) return@launch
                }
                _state.value = GradesUiState(
                    loading = false,
                    semesters = list.semesters,
                    selectedSemester = selected,
                    sheet = sheet,
                    dataId = list.dataId,
                    loaded = true,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (token != generation) return@launch
                publishError(error)
            }
        }
    }

    fun selectSemester(semester: PortalGradeSemester) {
        val state = _state.value
        if (state.selectedSemester == semester && (state.loading || state.sheet.courses.isNotEmpty())) return
        val token = ++generation
        loadJob?.cancel()
        _state.update {
            it.copy(
                loading = true,
                selectedSemester = semester,
                sheet = PortalGradeSheet(emptyList()),
                error = null,
                sessionExpired = false,
            )
        }
        loadJob = viewModelScope.launch {
            try {
                val sheet = repository.fetchGradeSheet(state.dataId, semester.id)
                if (token != generation) return@launch
                _state.update {
                    it.copy(
                        loading = false,
                        sheet = sheet,
                        loaded = true,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (token != generation) return@launch
                publishError(error)
            }
        }
    }

    private fun publishError(error: Throwable) {
        _state.update {
            it.copy(
                loading = false,
                loaded = true,
                error = error.message?.takeIf { message -> message.isNotBlank() }
                    ?: "成绩单读取失败，请稍后重试",
                sessionExpired = error is PortalSessionExpiredException,
            )
        }
    }

    companion object {
        fun factory(repository: PortalRepository) = viewModelFactory {
            initializer { GradesViewModel(repository) }
        }
    }
}
