package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.EmployeeEntity
import com.example.data.model.ScheduleColumnEntity
import com.example.data.model.ScheduleDayEntity
import com.example.data.model.ShiftEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    // Reactive Flows
    @Query("SELECT * FROM schedule_days ORDER BY orderIndex ASC, id ASC")
    fun observeDays(): Flow<List<ScheduleDayEntity>>

    @Query("SELECT * FROM schedule_columns ORDER BY orderIndex ASC, id ASC")
    fun observeColumns(): Flow<List<ScheduleColumnEntity>>

    @Query("SELECT * FROM employees ORDER BY name ASC")
    fun observeEmployees(): Flow<List<EmployeeEntity>>

    @Query("SELECT * FROM shifts ORDER BY dayId ASC, columnId ASC, rowIndex ASC, startMinutes ASC")
    fun observeShifts(): Flow<List<ShiftEntity>>

    // One-shot reads for transactions / seeding
    @Query("SELECT COUNT(*) FROM schedule_days")
    suspend fun getDayCount(): Int

    @Query("SELECT * FROM schedule_days ORDER BY orderIndex ASC, id ASC")
    suspend fun getDaysOnce(): List<ScheduleDayEntity>

    @Query("SELECT * FROM schedule_columns ORDER BY orderIndex ASC, id ASC")
    suspend fun getColumnsOnce(): List<ScheduleColumnEntity>

    @Query("SELECT * FROM employees ORDER BY name ASC")
    suspend fun getEmployeesOnce(): List<EmployeeEntity>

    @Query("SELECT * FROM employees WHERE name = :name LIMIT 1")
    suspend fun findEmployeeByName(name: String): EmployeeEntity?

    @Query("SELECT * FROM shifts WHERE dayId = :dayId")
    suspend fun getShiftsForDay(dayId: Long): List<ShiftEntity>

    @Query("SELECT * FROM shifts WHERE dayId = :dayId AND columnId = :columnId ORDER BY rowIndex ASC, startMinutes ASC")
    suspend fun getShiftsForCell(dayId: Long, columnId: Long): List<ShiftEntity>

    @Query("SELECT * FROM shifts")
    suspend fun getAllShiftsOnce(): List<ShiftEntity>

    @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM schedule_days")
    suspend fun getMaxDayOrder(): Int

    @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM schedule_columns")
    suspend fun getMaxColumnOrder(): Int

    // Mutations
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDay(day: ScheduleDayEntity): Long

    @Update
    suspend fun updateDay(day: ScheduleDayEntity)

    @Query("DELETE FROM schedule_days WHERE id = :dayId")
    suspend fun deleteDayById(dayId: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertColumn(column: ScheduleColumnEntity): Long

    @Update
    suspend fun updateColumn(column: ScheduleColumnEntity)

    @Query("DELETE FROM schedule_columns WHERE id = :columnId")
    suspend fun deleteColumnById(columnId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEmployee(employee: EmployeeEntity): Long

    @Update
    suspend fun updateEmployee(employee: EmployeeEntity)

    @Query("DELETE FROM employees WHERE id = :employeeId")
    suspend fun deleteEmployeeById(employeeId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShift(shift: ShiftEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShifts(shifts: List<ShiftEntity>)

    @Update
    suspend fun updateShift(shift: ShiftEntity)

    @Update
    suspend fun updateShifts(shifts: List<ShiftEntity>)

    @Query("DELETE FROM shifts WHERE id = :shiftId")
    suspend fun deleteShiftById(shiftId: Long)

    @Query("DELETE FROM shifts WHERE dayId = :dayId")
    suspend fun deleteShiftsByDay(dayId: Long)

    @Query("UPDATE shifts SET supervisorName = :newName WHERE supervisorName = :oldName")
    suspend fun updateShiftSupervisorReferences(oldName: String, newName: String)

    @Query("UPDATE employees SET supervisorName = :newName WHERE supervisorName = :oldName")
    suspend fun updateEmployeeSupervisorReferences(oldName: String, newName: String)

    @Query("DELETE FROM shifts")
    suspend fun clearShifts()

    @Query("DELETE FROM employees")
    suspend fun clearEmployees()

    @Query("DELETE FROM schedule_columns")
    suspend fun clearColumns()

    @Query("DELETE FROM schedule_days")
    suspend fun clearDays()
}
