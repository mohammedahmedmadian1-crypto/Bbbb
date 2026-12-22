package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.EmployeeEntity
import com.example.data.model.EnrichedShift
import com.example.data.model.ScheduleColumnEntity
import com.example.data.model.ScheduleDayEntity
import com.example.data.model.ScheduleSnapshot
import com.example.data.repository.ScheduleRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ScheduleTab {
    TABLE,
    TIMELINE,
    INSIGHTS,
    MANAGE
}

sealed interface ScheduleUiState {
    data object Loading : ScheduleUiState
    data class Error(val message: String) : ScheduleUiState
    data class Ready(
        val snapshot: ScheduleSnapshot,
        val activeTab: ScheduleTab = ScheduleTab.TABLE,
        val searchQuery: String = "",
        val focusedEmployeeId: Long? = null,
        val selectedTimelineDayId: Long? = null,
        val showSmartBadges: Boolean = true,
        val compactGrid: Boolean = true,
        val isSearchVisible: Boolean = false
    ) : ScheduleUiState
}

data class ShiftEditorTarget(
    val existingShift: EnrichedShift? = null,
    val dayId: Long,
    val columnId: Long,
    val rowIndex: Int? = null
)

class ScheduleViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ScheduleRepository(AppDatabase.getInstance(application))

    private val _uiState = MutableStateFlow<ScheduleUiState>(ScheduleUiState.Loading)
    val uiState: StateFlow<ScheduleUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _editorTarget = MutableStateFlow<ShiftEditorTarget?>(null)
    val editorTarget: StateFlow<ShiftEditorTarget?> = _editorTarget.asStateFlow()

    private val _dayActionTarget = MutableStateFlow<ScheduleDayEntity?>(null)
    val dayActionTarget: StateFlow<ScheduleDayEntity?> = _dayActionTarget.asStateFlow()

    private val _columnActionTarget = MutableStateFlow<ScheduleColumnEntity?>(null)
    val columnActionTarget: StateFlow<ScheduleColumnEntity?> = _columnActionTarget.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                repository.ensureSeeded()
            } catch (e: Exception) {
                _uiState.value = ScheduleUiState.Error("تعذّر تحميل قاعدة البيانات المحلية.")
                return@launch
            }

            repository.snapshotFlow
                .catch {
                    _uiState.value = ScheduleUiState.Error("حدث خطأ أثناء قراءة الجدول.")
                }
                .collect { snapshot ->
                    _uiState.update { current ->
                        if (current is ScheduleUiState.Ready) {
                            val validDayId = current.selectedTimelineDayId
                                ?.takeIf { id -> snapshot.days.any { it.id == id } }
                                ?: snapshot.days.firstOrNull()?.id
                            val validEmpId = current.focusedEmployeeId
                                ?.takeIf { id -> snapshot.employees.any { it.id == id } }
                            current.copy(
                                snapshot = snapshot,
                                selectedTimelineDayId = validDayId,
                                focusedEmployeeId = validEmpId
                            )
                        } else {
                            ScheduleUiState.Ready(
                                snapshot = snapshot,
                                selectedTimelineDayId = snapshot.days.firstOrNull()?.id
                            )
                        }
                    }
                }
        }
    }

    private fun updateReady(transform: (ScheduleUiState.Ready) -> ScheduleUiState.Ready) {
        _uiState.update { current ->
            if (current is ScheduleUiState.Ready) transform(current) else current
        }
    }

    fun selectTab(tab: ScheduleTab) = updateReady { it.copy(activeTab = tab) }

    fun toggleSearch() = updateReady {
        val next = !it.isSearchVisible
        it.copy(
            isSearchVisible = next,
            searchQuery = if (!next) "" else it.searchQuery
        )
    }

    fun updateSearchQuery(query: String) = updateReady { it.copy(searchQuery = query) }

    fun focusEmployee(employeeId: Long?) = updateReady {
        val next = if (it.focusedEmployeeId == employeeId) null else employeeId
        it.copy(focusedEmployeeId = next)
    }

    fun jumpToEmployeeOnTable(employeeId: Long) = updateReady {
        it.copy(
            activeTab = ScheduleTab.TABLE,
            focusedEmployeeId = employeeId
        )
    }

    fun selectTimelineDay(dayId: Long) = updateReady { it.copy(selectedTimelineDayId = dayId) }

    fun toggleSmartBadges() = updateReady { it.copy(showSmartBadges = !it.showSmartBadges) }

    fun toggleCompactGrid() = updateReady { it.copy(compactGrid = !it.compactGrid) }

    fun openNewShift(dayId: Long, columnId: Long, rowIndex: Int? = null) {
        _editorTarget.value = ShiftEditorTarget(
            existingShift = null,
            dayId = dayId,
            columnId = columnId,
            rowIndex = rowIndex
        )
    }

    fun openEditShift(shift: EnrichedShift) {
        _editorTarget.value = ShiftEditorTarget(
            existingShift = shift,
            dayId = shift.dayId,
            columnId = shift.columnId,
            rowIndex = shift.rowIndex
        )
    }

    fun closeShiftEditor() {
        _editorTarget.value = null
    }

    fun openDayOptions(day: ScheduleDayEntity) {
        _dayActionTarget.value = day
    }

    fun closeDayOptions() {
        _dayActionTarget.value = null
    }

    fun openColumnOptions(column: ScheduleColumnEntity) {
        _columnActionTarget.value = column
    }

    fun closeColumnOptions() {
        _columnActionTarget.value = null
    }

    fun saveShift(
        shiftId: Long?,
        dayId: Long,
        columnId: Long,
        employeeName: String,
        startMinutes: Int,
        endMinutes: Int,
        note: String,
        supervisorName: String,
        rowIndex: Int?
    ) {
        viewModelScope.launch {
            repository.saveShift(
                shiftId = shiftId,
                dayId = dayId,
                columnId = columnId,
                employeeName = employeeName,
                startMinutes = startMinutes,
                endMinutes = endMinutes,
                note = note,
                supervisorName = supervisorName,
                preferredRowIndex = rowIndex
            ).onSuccess {
                _editorTarget.value = null
                _events.tryEmit("تم حفظ الوردية بنجاح")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "تعذّر حفظ الوردية")
            }
        }
    }

    fun deleteShift(shiftId: Long) {
        viewModelScope.launch {
            repository.deleteShift(shiftId)
            _editorTarget.value = null
            _events.tryEmit("تم حذف الوردية")
        }
    }

    fun duplicateShiftToDay(shift: EnrichedShift, targetDayId: Long) {
        viewModelScope.launch {
            repository.saveShift(
                shiftId = null,
                dayId = targetDayId,
                columnId = shift.columnId,
                employeeName = shift.employeeName,
                startMinutes = shift.startMinutes,
                endMinutes = shift.endMinutes,
                note = shift.note,
                supervisorName = shift.supervisorName,
                preferredRowIndex = null
            ).onSuccess {
                _editorTarget.value = null
                _events.tryEmit("تم نسخ الوردية بنجاح")
            }.onFailure {
                _events.tryEmit(it.message ?: "تعذّر نسخ الوردية")
            }
        }
    }

    fun addDay(name: String) {
        viewModelScope.launch {
            repository.addDay(name).onSuccess {
                _events.tryEmit("تمت إضافة اليوم: $name")
            }.onFailure {
                _events.tryEmit(it.message ?: "تعذّر إضافة اليوم")
            }
        }
    }

    fun renameDay(day: ScheduleDayEntity, newName: String) {
        viewModelScope.launch {
            repository.renameDay(day, newName).onSuccess {
                _dayActionTarget.value = null
                _events.tryEmit("تم تعديل اسم اليوم")
            }.onFailure {
                _events.tryEmit(it.message ?: "تعذّر تعديل اسم اليوم")
            }
        }
    }

    fun deleteDay(dayId: Long) {
        viewModelScope.launch {
            repository.deleteDay(dayId)
            _dayActionTarget.value = null
            _events.tryEmit("تم حذف اليوم من الجدول")
        }
    }

    fun copyDayShifts(sourceDayId: Long, targetDayId: Long, replaceTarget: Boolean) {
        viewModelScope.launch {
            repository.copyDayShifts(sourceDayId, targetDayId, replaceTarget).onSuccess {
                _dayActionTarget.value = null
                _events.tryEmit("تم نسخ ورديات اليوم بنجاح")
            }.onFailure {
                _events.tryEmit(it.message ?: "تعذّر نسخ اليوم")
            }
        }
    }

    fun addColumn(name: String) {
        viewModelScope.launch {
            repository.addColumn(name).onSuccess {
                _events.tryEmit("تمت إضافة القسم: $name")
            }.onFailure {
                _events.tryEmit(it.message ?: "تعذّر إضافة القسم")
            }
        }
    }

    fun renameColumn(column: ScheduleColumnEntity, newName: String) {
        viewModelScope.launch {
            repository.renameColumn(column, newName).onSuccess {
                _columnActionTarget.value = null
                _events.tryEmit("تم تحديث اسم القسم")
            }.onFailure {
                _events.tryEmit(it.message ?: "تعذّر تحديث اسم القسم")
            }
        }
    }

    fun deleteColumn(columnId: Long) {
        viewModelScope.launch {
            repository.deleteColumn(columnId)
            _columnActionTarget.value = null
            _events.tryEmit("تم حذف القسم")
        }
    }

    fun saveEmployee(
        existing: EmployeeEntity?,
        name: String,
        defaultNote: String,
        supervisorName: String
    ) {
        viewModelScope.launch {
            repository.addOrUpdateEmployee(existing, name, defaultNote, supervisorName)
                .onSuccess {
                    _events.tryEmit(
                        if (existing == null) "تمت إضافة الموظف" else "تم تحديث بيانات الموظف في جميع الشاشات"
                    )
                }.onFailure {
                    _events.tryEmit(it.message ?: "تعذّر حفظ بيانات الموظف")
                }
        }
    }

    fun deleteEmployee(employeeId: Long) {
        viewModelScope.launch {
            repository.deleteEmployee(employeeId)
            _events.tryEmit("تم حذف الموظف ووردياته")
        }
    }

    fun smartSortAllByTime() {
        viewModelScope.launch {
            repository.smartSortAllByTime()
            _events.tryEmit("تم ترتيب ورديات الجدول زمنياً")
        }
    }

    fun restoreDefaultSchedule() {
        viewModelScope.launch {
            repository.restoreDefaultSchedule()
            _events.tryEmit("تمت استعادة الجدول الأصلي بنجاح")
        }
    }

    fun notifyMessage(message: String) {
        _events.tryEmit(message)
    }
}
