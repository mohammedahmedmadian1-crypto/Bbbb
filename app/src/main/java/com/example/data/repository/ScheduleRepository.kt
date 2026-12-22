package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.model.EmployeeEntity
import com.example.data.model.ScheduleColumnEntity
import com.example.data.model.ScheduleDayEntity
import com.example.data.model.ScheduleSnapshot
import com.example.data.model.ShiftEntity
import com.example.domain.ScheduleIntelligence
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class ScheduleRepository(private val database: AppDatabase) {
    private val dao = database.scheduleDao()

    val snapshotFlow: Flow<ScheduleSnapshot> = combine(
        dao.observeDays(),
        dao.observeColumns(),
        dao.observeEmployees(),
        dao.observeShifts()
    ) { days, columns, employees, shifts ->
        ScheduleIntelligence.analyze(
            days = days,
            columns = columns,
            employees = employees,
            rawShifts = shifts
        )
    }

    suspend fun ensureSeeded() {
        AppDatabase.seedInitialScheduleIfEmpty(database, forceRestore = false)
    }

    suspend fun restoreDefaultSchedule() {
        AppDatabase.seedInitialScheduleIfEmpty(database, forceRestore = true)
    }

    suspend fun saveShift(
        shiftId: Long?,
        dayId: Long,
        columnId: Long,
        employeeName: String,
        startMinutes: Int,
        endMinutes: Int,
        note: String,
        supervisorName: String,
        preferredRowIndex: Int?
    ): Result<Unit> = runCatching {
        val cleanName = employeeName.trim()
        require(cleanName.isNotEmpty()) { "يرجى إدخال اسم الموظف" }
        require(ScheduleIntelligence.normalizeMinutes(startMinutes) != ScheduleIntelligence.normalizeMinutes(endMinutes)) {
            "يرجى اختيار وقت بداية ونهاية مختلفين"
        }

        database.withTransaction {
            val existingEmp = dao.findEmployeeByName(cleanName)
            val empId = if (existingEmp != null) {
                if (supervisorName.isNotBlank() && existingEmp.supervisorName.isBlank()) {
                    dao.updateEmployee(
                        existingEmp.copy(
                            supervisorName = supervisorName.trim(),
                            defaultNote = existingEmp.defaultNote.ifBlank { note.trim() }
                        )
                    )
                }
                existingEmp.id
            } else {
                dao.insertEmployee(
                    EmployeeEntity(
                        name = cleanName,
                        defaultNote = note.trim(),
                        supervisorName = supervisorName.trim()
                    )
                )
            }

            if (shiftId != null && shiftId > 0) {
                dao.updateShift(
                    ShiftEntity(
                        id = shiftId,
                        dayId = dayId,
                        columnId = columnId,
                        employeeId = empId,
                        startMinutes = ScheduleIntelligence.normalizeMinutes(startMinutes),
                        endMinutes = ScheduleIntelligence.normalizeMinutes(endMinutes),
                        note = note.trim(),
                        supervisorName = supervisorName.trim(),
                        rowIndex = preferredRowIndex ?: 0
                    )
                )
            } else {
                val cellShifts = dao.getShiftsForCell(dayId, columnId)
                val usedRows = cellShifts.map { it.rowIndex }.toSet()
                val assignedRow = if (preferredRowIndex != null && preferredRowIndex !in usedRows) {
                    preferredRowIndex
                } else {
                    var candidate = 0
                    while (candidate in usedRows) candidate++
                    candidate
                }
                dao.insertShift(
                    ShiftEntity(
                        dayId = dayId,
                        columnId = columnId,
                        employeeId = empId,
                        startMinutes = ScheduleIntelligence.normalizeMinutes(startMinutes),
                        endMinutes = ScheduleIntelligence.normalizeMinutes(endMinutes),
                        note = note.trim(),
                        supervisorName = supervisorName.trim(),
                        rowIndex = assignedRow
                    )
                )
            }
        }
    }

    suspend fun deleteShift(shiftId: Long) {
        database.withTransaction {
            dao.deleteShiftById(shiftId)
        }
    }

    suspend fun addDay(name: String): Result<Long> = runCatching {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "يرجى إدخال اسم اليوم" }
        database.withTransaction {
            val nextOrder = dao.getMaxDayOrder() + 1
            dao.insertDay(ScheduleDayEntity(name = clean, orderIndex = nextOrder, minRows = 6))
        }
    }

    suspend fun renameDay(day: ScheduleDayEntity, newName: String): Result<Unit> = runCatching {
        val clean = newName.trim()
        require(clean.isNotEmpty()) { "اسم اليوم مطلوب" }
        database.withTransaction {
            dao.updateDay(day.copy(name = clean))
        }
    }

    suspend fun deleteDay(dayId: Long) {
        database.withTransaction {
            dao.deleteDayById(dayId)
        }
    }

    suspend fun copyDayShifts(sourceDayId: Long, targetDayId: Long, replaceTarget: Boolean): Result<Unit> = runCatching {
        require(sourceDayId != targetDayId) { "اختر يوماً مختلفاً للنسخ" }
        database.withTransaction {
            val sourceShifts = dao.getShiftsForDay(sourceDayId)
            if (replaceTarget) {
                dao.deleteShiftsByDay(targetDayId)
            }
            val copied = sourceShifts.map {
                it.copy(id = 0, dayId = targetDayId)
            }
            if (copied.isNotEmpty()) {
                dao.insertShifts(copied)
            }
        }
    }

    suspend fun addColumn(name: String): Result<Long> = runCatching {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "يرجى إدخال اسم القسم" }
        database.withTransaction {
            val nextOrder = dao.getMaxColumnOrder() + 1
            dao.insertColumn(ScheduleColumnEntity(name = clean, orderIndex = nextOrder))
        }
    }

    suspend fun renameColumn(column: ScheduleColumnEntity, newName: String): Result<Unit> = runCatching {
        val clean = newName.trim()
        require(clean.isNotEmpty()) { "اسم القسم مطلوب" }
        database.withTransaction {
            dao.updateColumn(column.copy(name = clean))
        }
    }

    suspend fun deleteColumn(columnId: Long) {
        database.withTransaction {
            dao.deleteColumnById(columnId)
        }
    }

    suspend fun addOrUpdateEmployee(
        existing: EmployeeEntity?,
        name: String,
        defaultNote: String,
        supervisorName: String
    ): Result<Unit> = runCatching {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "يرجى إدخال اسم الموظف" }
        database.withTransaction {
            if (existing == null) {
                val duplicate = dao.findEmployeeByName(cleanName)
                require(duplicate == null) { "الموظف موجود بالفعل في القائمة" }
                dao.insertEmployee(
                    EmployeeEntity(
                        name = cleanName,
                        defaultNote = defaultNote.trim(),
                        supervisorName = supervisorName.trim()
                    )
                )
            } else {
                val oldName = existing.name
                dao.updateEmployee(
                    existing.copy(
                        name = cleanName,
                        defaultNote = defaultNote.trim(),
                        supervisorName = supervisorName.trim()
                    )
                )
                if (oldName != cleanName) {
                    // Sync supervisor references across all screens atomically
                    dao.updateShiftSupervisorReferences(oldName, cleanName)
                    dao.updateEmployeeSupervisorReferences(oldName, cleanName)
                }
            }
        }
    }

    suspend fun deleteEmployee(employeeId: Long) {
        database.withTransaction {
            dao.deleteEmployeeById(employeeId)
        }
    }

    /**
     * Sorts every cell's shifts chronologically by start time and compacts row indices.
     */
    suspend fun smartSortAllByTime() {
        database.withTransaction {
            val allShifts = dao.getAllShiftsOnce()
            val grouped = allShifts.groupBy { it.dayId to it.columnId }
            val updates = mutableListOf<ShiftEntity>()
            grouped.values.forEach { list ->
                val sorted = list.sortedWith(
                    compareBy(
                        { it.startMinutes },
                        { ScheduleIntelligence.calculateDurationMinutes(it.startMinutes, it.endMinutes) }
                    )
                )
                sorted.forEachIndexed { index, shift ->
                    if (shift.rowIndex != index) {
                        updates.add(shift.copy(rowIndex = index))
                    }
                }
            }
            if (updates.isNotEmpty()) {
                dao.updateShifts(updates)
            }
        }
    }
}
