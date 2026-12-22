package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "schedule_days")
data class ScheduleDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val orderIndex: Int,
    val minRows: Int = 6
)

@Entity(tableName = "schedule_columns")
data class ScheduleColumnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val orderIndex: Int
)

@Entity(
    tableName = "employees",
    indices = [Index(value = ["name"], unique = true)]
)
data class EmployeeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val defaultNote: String = "",
    val supervisorName: String = "",
    val isActive: Boolean = true
)

@Entity(
    tableName = "shifts",
    foreignKeys = [
        ForeignKey(
            entity = ScheduleDayEntity::class,
            parentColumns = ["id"],
            childColumns = ["dayId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ScheduleColumnEntity::class,
            parentColumns = ["id"],
            childColumns = ["columnId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = EmployeeEntity::class,
            parentColumns = ["id"],
            childColumns = ["employeeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("dayId"),
        Index("columnId"),
        Index("employeeId")
    ]
)
data class ShiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayId: Long,
    val columnId: Long,
    val employeeId: Long,
    val startMinutes: Int, // 0..1439
    val endMinutes: Int,   // 0..1439 (if <= startMinutes, wraps past midnight)
    val note: String = "",
    val supervisorName: String = "",
    val rowIndex: Int = 0
)

// Domain models enriched by the Smart Schedule Engine

enum class ShiftAlertType {
    TIME_CONFLICT,       // Same employee overlapping shifts on same day
    SUPERVISOR_MISSING,  // Linked employee's supervisor isn't scheduled to cover
    LONG_SHIFT           // Shift exceeds 12 hours
}

data class ShiftAlert(
    val type: ShiftAlertType,
    val shiftId: Long,
    val dayId: Long,
    val dayName: String,
    val employeeName: String,
    val message: String,
    val relatedShiftIds: List<Long> = emptyList()
)

data class EnrichedShift(
    val id: Long,
    val dayId: Long,
    val dayName: String,
    val columnId: Long,
    val columnName: String,
    val employeeId: Long,
    val employeeName: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val note: String,
    val supervisorName: String,
    val rowIndex: Int,
    val durationMinutes: Int,
    val isOvernight: Boolean,
    val hasConflict: Boolean,
    val hasMissingSupervisor: Boolean,
    val isLongShift: Boolean,
    val alerts: List<ShiftAlert>
) {
    val durationHours: Double get() = durationMinutes / 60.0
    val displayTitle: String
        get() = if (note.isNotBlank()) "$employeeName / $note" else employeeName
}

data class EmployeeStat(
    val employee: EmployeeEntity,
    val shiftCount: Int,
    val totalMinutes: Int,
    val overnightCount: Int,
    val conflictCount: Int,
    val daysWorked: List<String>
) {
    val totalHours: Double get() = totalMinutes / 60.0
}

data class DayCoverageStat(
    val day: ScheduleDayEntity,
    val shiftCount: Int,
    val uniqueEmployees: Int,
    val totalMinutes: Int,
    val peakHour: Int?,
    val peakCount: Int,
    val conflictCount: Int
)

data class ScheduleSnapshot(
    val days: List<ScheduleDayEntity> = emptyList(),
    val columns: List<ScheduleColumnEntity> = emptyList(),
    val employees: List<EmployeeEntity> = emptyList(),
    val shifts: List<EnrichedShift> = emptyList(),
    val alerts: List<ShiftAlert> = emptyList(),
    val employeeStats: List<EmployeeStat> = emptyList(),
    val dayCoverage: List<DayCoverageStat> = emptyList(),
    val totalShiftCount: Int = 0,
    val totalMinutes: Int = 0,
    val conflictCount: Int = 0,
    val longShiftCount: Int = 0,
    val supervisorWarningCount: Int = 0
) {
    val totalHours: Double get() = totalMinutes / 60.0
}
