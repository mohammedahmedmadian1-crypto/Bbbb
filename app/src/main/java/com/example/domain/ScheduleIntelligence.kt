package com.example.domain

import com.example.data.model.DayCoverageStat
import com.example.data.model.EmployeeEntity
import com.example.data.model.EmployeeStat
import com.example.data.model.EnrichedShift
import com.example.data.model.ScheduleColumnEntity
import com.example.data.model.ScheduleDayEntity
import com.example.data.model.ScheduleSnapshot
import com.example.data.model.ShiftAlert
import com.example.data.model.ShiftAlertType
import com.example.data.model.ShiftEntity
import java.util.Locale

object ScheduleIntelligence {

    const val LONG_SHIFT_THRESHOLD_MINUTES = 12 * 60 // Over 12 hours triggers smart alert

    /**
     * Returns duration in minutes between start and end, correctly handling overnight rollover.
     * Example: 12:00 PM (720) -> 2:00 AM (120) = 840 minutes (14 hours).
     */
    fun calculateDurationMinutes(startMinutes: Int, endMinutes: Int): Int {
        val s = normalizeMinutes(startMinutes)
        val e = normalizeMinutes(endMinutes)
        return if (e > s) e - s else (1440 - s) + e
    }

    fun isOvernightShift(startMinutes: Int, endMinutes: Int): Boolean {
        val s = normalizeMinutes(startMinutes)
        val e = normalizeMinutes(endMinutes)
        return e <= s && e > 0
    }

    fun normalizeMinutes(minutes: Int): Int = ((minutes % 1440) + 1440) % 1440

    /**
     * Returns the absolute [start, end) range in minutes relative to day start (0..2880).
     */
    fun toExpandedRange(startMinutes: Int, endMinutes: Int): Pair<Int, Int> {
        val s = normalizeMinutes(startMinutes)
        val duration = calculateDurationMinutes(s, endMinutes)
        return s to (s + duration)
    }

    fun rangesOverlap(a: Pair<Int, Int>, b: Pair<Int, Int>): Boolean {
        return a.first < b.second && b.first < a.second
    }

    /**
     * Checks if shift [inner] is covered (overlaps meaningfully) by [supervisor].
     */
    fun supervisorCoversShift(supervisor: Pair<Int, Int>, inner: Pair<Int, Int>): Boolean {
        val overlapStart = maxOf(supervisor.first, inner.first)
        val overlapEnd = minOf(supervisor.second, inner.second)
        return (overlapEnd - overlapStart) >= (inner.second - inner.first) * 0.75
    }

    /**
     * Formats time cleanly in compact style matching the spreadsheet (e.g., "12pm", "2am", "4:30pm").
     */
    fun formatCompactTime(minutes: Int): String {
        val m = normalizeMinutes(minutes)
        val h24 = m / 60
        val min = m % 60
        val suffix = if (h24 < 12) "am" else "pm"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return if (min == 0) "$h12$suffix" else String.format(Locale.US, "%d:%02d%s", h12, min, suffix)
    }

    fun formatArabicTime(minutes: Int): String {
        val m = normalizeMinutes(minutes)
        val h24 = m / 60
        val min = m % 60
        val suffix = if (h24 < 12) "ص" else "م"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return if (min == 0) "$h12 $suffix" else String.format(Locale.US, "%d:%02d %s", h12, min, suffix)
    }

    fun formatRangeCompact(startMinutes: Int, endMinutes: Int): String {
        return "${formatCompactTime(startMinutes)} - ${formatCompactTime(endMinutes)}"
    }

    fun formatHoursArabic(minutes: Int): String {
        val hours = minutes / 60
        val rem = minutes % 60
        return when {
            rem == 0 -> "$hours س"
            else -> String.format(Locale.US, "%.1f س", minutes / 60.0)
        }
    }

    /**
     * Checks how many employees are working during hour index [hourOffset] (0..27, supporting overnight 00:00..04:00).
     */
    fun countActiveAtHour(shifts: List<EnrichedShift>, hourOffset: Int): Int {
        val slotStart = hourOffset * 60
        val slotEnd = slotStart + 60
        return shifts.count { shift ->
            val range = toExpandedRange(shift.startMinutes, shift.endMinutes)
            rangesOverlap(range, slotStart to slotEnd)
        }
    }

    /**
     * Builds the full analyzed [ScheduleSnapshot] including conflict detection,
     * supervisor dependency validation, overtime flags, employee hour totals, and daily coverage.
     */
    fun analyze(
        days: List<ScheduleDayEntity>,
        columns: List<ScheduleColumnEntity>,
        employees: List<EmployeeEntity>,
        rawShifts: List<ShiftEntity>
    ): ScheduleSnapshot {
        val dayMap = days.associateBy { it.id }
        val colMap = columns.associateBy { it.id }
        val empMap = employees.associateBy { it.id }

        val alerts = mutableListOf<ShiftAlert>()
        val conflictsByShiftId = mutableMapOf<Long, MutableList<ShiftAlert>>()
        val missingSupByShiftId = mutableMapOf<Long, ShiftAlert>()
        val longShiftByShiftId = mutableMapOf<Long, ShiftAlert>()

        // Group shifts by day to detect intra-day conflicts & supervisor coverage
        val shiftsByDay = rawShifts.groupBy { it.dayId }

        shiftsByDay.forEach { (dayId, dayShifts) ->
            val dayName = dayMap[dayId]?.name ?: return@forEach

            // 1. Detect same-employee overlapping shifts on the same day
            val byEmployee = dayShifts.groupBy { it.employeeId }
            byEmployee.forEach { (empId, empShifts) ->
                if (empShifts.size > 1) {
                    val empName = empMap[empId]?.name ?: "موظف"
                    for (i in empShifts.indices) {
                        for (j in i + 1 until empShifts.size) {
                            val a = empShifts[i]
                            val b = empShifts[j]
                            val rA = toExpandedRange(a.startMinutes, a.endMinutes)
                            val rB = toExpandedRange(b.startMinutes, b.endMinutes)
                            if (rangesOverlap(rA, rB)) {
                                val colA = colMap[a.columnId]?.name ?: ""
                                val colB = colMap[b.columnId]?.name ?: ""
                                val msg = if (a.columnId == b.columnId) {
                                    "تعارض زمني للموظف $empName يوم $dayName (${formatRangeCompact(a.startMinutes, a.endMinutes)} مع ${formatRangeCompact(b.startMinutes, b.endMinutes)})"
                                } else {
                                    "تعارض بين $colA و $colB للموظف $empName يوم $dayName"
                                }
                                val alertA = ShiftAlert(
                                    type = ShiftAlertType.TIME_CONFLICT,
                                    shiftId = a.id,
                                    dayId = dayId,
                                    dayName = dayName,
                                    employeeName = empName,
                                    message = msg,
                                    relatedShiftIds = listOf(a.id, b.id)
                                )
                                alerts.add(alertA)
                                conflictsByShiftId.getOrPut(a.id) { mutableListOf() }.add(alertA)
                                conflictsByShiftId.getOrPut(b.id) { mutableListOf() }.add(alertA)
                            }
                        }
                    }
                }
            }

            // 2. Detect missing / uncovered supervisor for dependent employees
            dayShifts.forEach { shift ->
                val emp = empMap[shift.employeeId] ?: return@forEach
                val supName = shift.supervisorName.ifBlank { emp.supervisorName }.trim()
                if (supName.isNotBlank()) {
                    val supShift = dayShifts.find {
                        val name = empMap[it.employeeId]?.name?.trim() ?: ""
                        name.equals(supName, ignoreCase = true)
                    }
                    val shiftRange = toExpandedRange(shift.startMinutes, shift.endMinutes)
                    val isCovered = supShift != null && supervisorCoversShift(
                        toExpandedRange(supShift.startMinutes, supShift.endMinutes),
                        shiftRange
                    )
                    if (!isCovered) {
                        val reason = if (supShift == null) {
                            "${emp.name} (تابع لـ $supName) مجدول يوم $dayName دون وجود $supName"
                        } else {
                            "وردية ${emp.name} يوم $dayName تمتد خارج أوقات المشرف $supName"
                        }
                        val alert = ShiftAlert(
                            type = ShiftAlertType.SUPERVISOR_MISSING,
                            shiftId = shift.id,
                            dayId = dayId,
                            dayName = dayName,
                            employeeName = emp.name,
                            message = reason
                        )
                        alerts.add(alert)
                        missingSupByShiftId[shift.id] = alert
                    }
                }
            }
        }

        // 3. Build Enriched Shifts & check long shifts (> 12h)
        val enrichedShifts = rawShifts.mapNotNull { shift ->
            val day = dayMap[shift.dayId] ?: return@mapNotNull null
            val col = colMap[shift.columnId] ?: return@mapNotNull null
            val emp = empMap[shift.employeeId] ?: return@mapNotNull null
            val duration = calculateDurationMinutes(shift.startMinutes, shift.endMinutes)
            val isLong = duration > LONG_SHIFT_THRESHOLD_MINUTES
            val shiftAlerts = mutableListOf<ShiftAlert>()

            conflictsByShiftId[shift.id]?.let { shiftAlerts.addAll(it) }
            missingSupByShiftId[shift.id]?.let { shiftAlerts.add(it) }

            if (isLong) {
                val longAlert = ShiftAlert(
                    type = ShiftAlertType.LONG_SHIFT,
                    shiftId = shift.id,
                    dayId = day.id,
                    dayName = day.name,
                    employeeName = emp.name,
                    message = "وردية طويلة (${formatHoursArabic(duration)}) للموظف ${emp.name} يوم ${day.name}"
                )
                alerts.add(longAlert)
                longShiftByShiftId[shift.id] = longAlert
                shiftAlerts.add(longAlert)
            }

            EnrichedShift(
                id = shift.id,
                dayId = day.id,
                dayName = day.name,
                columnId = col.id,
                columnName = col.name,
                employeeId = emp.id,
                employeeName = emp.name,
                startMinutes = shift.startMinutes,
                endMinutes = shift.endMinutes,
                note = shift.note,
                supervisorName = shift.supervisorName.ifBlank { emp.supervisorName },
                rowIndex = shift.rowIndex,
                durationMinutes = duration,
                isOvernight = isOvernightShift(shift.startMinutes, shift.endMinutes),
                hasConflict = conflictsByShiftId.containsKey(shift.id),
                hasMissingSupervisor = missingSupByShiftId.containsKey(shift.id),
                isLongShift = isLong,
                alerts = shiftAlerts
            )
        }

        // 4. Employee Stats
        val empShiftsMap = enrichedShifts.groupBy { it.employeeId }
        val employeeStats = employees.map { emp ->
            val list = empShiftsMap[emp.id].orEmpty()
            val daysWorked = days
                .filter { day -> list.any { it.dayId == day.id } }
                .map { it.name }
            EmployeeStat(
                employee = emp,
                shiftCount = list.size,
                totalMinutes = list.sumOf { it.durationMinutes },
                overnightCount = list.count { it.isOvernight },
                conflictCount = list.count { it.hasConflict },
                daysWorked = daysWorked
            )
        }.sortedByDescending { it.totalMinutes }

        // 5. Day Coverage Stats
        val dayCoverage = days.map { day ->
            val list = enrichedShifts.filter { it.dayId == day.id }
            var peakHour: Int? = null
            var peakCount = 0
            for (h in 6..27) {
                val count = countActiveAtHour(list, h)
                if (count > peakCount) {
                    peakCount = count
                    peakHour = h % 24
                }
            }
            DayCoverageStat(
                day = day,
                shiftCount = list.size,
                uniqueEmployees = list.map { it.employeeId }.distinct().size,
                totalMinutes = list.sumOf { it.durationMinutes },
                peakHour = if (peakCount > 0) peakHour else null,
                peakCount = peakCount,
                conflictCount = list.count { it.hasConflict }
            )
        }

        return ScheduleSnapshot(
            days = days,
            columns = columns,
            employees = employees,
            shifts = enrichedShifts,
            alerts = alerts.sortedWith(
                compareBy(
                    {
                        when (it.type) {
                            ShiftAlertType.TIME_CONFLICT -> 0
                            ShiftAlertType.SUPERVISOR_MISSING -> 1
                            ShiftAlertType.LONG_SHIFT -> 2
                        }
                    },
                    { it.dayId }
                )
            ),
            employeeStats = employeeStats,
            dayCoverage = dayCoverage,
            totalShiftCount = enrichedShifts.size,
            totalMinutes = enrichedShifts.sumOf { it.durationMinutes },
            conflictCount = alerts.count { it.type == ShiftAlertType.TIME_CONFLICT },
            longShiftCount = alerts.count { it.type == ShiftAlertType.LONG_SHIFT },
            supervisorWarningCount = alerts.count { it.type == ShiftAlertType.SUPERVISOR_MISSING }
        )
    }
}
