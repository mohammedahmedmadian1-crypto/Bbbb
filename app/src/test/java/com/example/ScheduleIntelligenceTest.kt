package com.example

import com.example.data.model.EmployeeEntity
import com.example.data.model.ScheduleColumnEntity
import com.example.data.model.ScheduleDayEntity
import com.example.data.model.ShiftAlertType
import com.example.data.model.ShiftEntity
import com.example.domain.ScheduleIntelligence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleIntelligenceTest {

    @Test
    fun calculatesOvernightShiftDurationCorrectly() {
        // سالم: 12pm (720) -> 2am (120) = 14 hours
        assertEquals(14 * 60, ScheduleIntelligence.calculateDurationMinutes(12 * 60, 2 * 60))
        assertTrue(ScheduleIntelligence.isOvernightShift(12 * 60, 2 * 60))

        // طارق: 2pm (840) -> 3am (180) = 13 hours
        assertEquals(13 * 60, ScheduleIntelligence.calculateDurationMinutes(14 * 60, 3 * 60))

        // مجدي: 8am (480) -> 8pm (1200) = 12 hours (not overnight)
        assertEquals(12 * 60, ScheduleIntelligence.calculateDurationMinutes(8 * 60, 20 * 60))
        assertFalse(ScheduleIntelligence.isOvernightShift(8 * 60, 20 * 60))

        // محمود الروسي: 10am (600) -> 12am (0) = 14 hours
        assertEquals(14 * 60, ScheduleIntelligence.calculateDurationMinutes(10 * 60, 0))
    }

    @Test
    fun detectsOverlappingEmployeeShiftsOnSameDay() {
        val day = ScheduleDayEntity(id = 1, name = "الجمعة", orderIndex = 0)
        val col1 = ScheduleColumnEntity(id = 1, name = "القسم الأول", orderIndex = 0)
        val col2 = ScheduleColumnEntity(id = 2, name = "القسم الثاني", orderIndex = 1)
        val emp = EmployeeEntity(id = 1, name = "سالم")

        val shifts = listOf(
            ShiftEntity(id = 1, dayId = 1, columnId = 1, employeeId = 1, startMinutes = 12 * 60, endMinutes = 2 * 60),
            ShiftEntity(id = 2, dayId = 1, columnId = 2, employeeId = 1, startMinutes = 22 * 60, endMinutes = 4 * 60)
        )

        val snapshot = ScheduleIntelligence.analyze(listOf(day), listOf(col1, col2), listOf(emp), shifts)
        assertEquals(1, snapshot.conflictCount)
        assertTrue(snapshot.shifts.all { it.hasConflict })
        assertTrue(snapshot.alerts.any { it.type == ShiftAlertType.TIME_CONFLICT })
    }

    @Test
    fun detectsMissingSupervisorDependency() {
        val day = ScheduleDayEntity(id = 1, name = "السبت", orderIndex = 0)
        val col = ScheduleColumnEntity(id = 1, name = "القسم الأول", orderIndex = 0)
        val tarek = EmployeeEntity(id = 1, name = "طارق")
        val abdullah = EmployeeEntity(id = 2, name = "عبدالله", defaultNote = "تبع طارق", supervisorName = "طارق")

        // Covered when طارق (2pm-3am) covers عبدالله (5pm-1am)
        val coveredShifts = listOf(
            ShiftEntity(id = 1, dayId = 1, columnId = 1, employeeId = 1, startMinutes = 14 * 60, endMinutes = 3 * 60),
            ShiftEntity(id = 2, dayId = 1, columnId = 1, employeeId = 2, startMinutes = 17 * 60, endMinutes = 1 * 60, note = "تبع طارق", supervisorName = "طارق")
        )
        val okSnapshot = ScheduleIntelligence.analyze(listOf(day), listOf(col), listOf(tarek, abdullah), coveredShifts)
        assertEquals(0, okSnapshot.supervisorWarningCount)

        // Missing supervisor when only عبدالله is scheduled
        val missingSnapshot = ScheduleIntelligence.analyze(listOf(day), listOf(col), listOf(tarek, abdullah), listOf(coveredShifts[1]))
        assertEquals(1, missingSnapshot.supervisorWarningCount)
        assertTrue(missingSnapshot.shifts.first().hasMissingSupervisor)
    }
}
