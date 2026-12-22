package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import com.example.data.model.EmployeeEntity
import com.example.data.model.ScheduleColumnEntity
import com.example.data.model.ScheduleDayEntity
import com.example.data.model.ShiftEntity

@Database(
    entities = [
        ScheduleDayEntity::class,
        ScheduleColumnEntity::class,
        EmployeeEntity::class,
        ShiftEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "smart_schedule.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        /**
         * Seeds the database with the exact schedule transcribed from the user's attached image
         * only when the database is empty (or when explicitly restored by the user).
         */
        suspend fun seedInitialScheduleIfEmpty(db: AppDatabase, forceRestore: Boolean = false) {
            val dao = db.scheduleDao()
            db.withTransaction {
                if (!forceRestore && dao.getDayCount() > 0) return@withTransaction

                if (forceRestore) {
                    dao.clearShifts()
                    dao.clearEmployees()
                    dao.clearColumns()
                    dao.clearDays()
                }

                // 3 Days from the attached image
                val friId = dao.insertDay(ScheduleDayEntity(name = "الجمعة", orderIndex = 0, minRows = 6))
                val satId = dao.insertDay(ScheduleDayEntity(name = "السبت", orderIndex = 1, minRows = 7))
                val sunId = dao.insertDay(ScheduleDayEntity(name = "الأحد", orderIndex = 2, minRows = 6))

                // 3 Columns (RTL order matching image: right -> middle -> left)
                val col1Id = dao.insertColumn(ScheduleColumnEntity(name = "القسم الأول", orderIndex = 0))
                val col2Id = dao.insertColumn(ScheduleColumnEntity(name = "القسم الثاني", orderIndex = 1))
                val col3Id = dao.insertColumn(ScheduleColumnEntity(name = "القسم الثالث", orderIndex = 2))

                // Exact 9 employees from the attached image (no invented names)
                val salemId = dao.insertEmployee(EmployeeEntity(name = "سالم"))
                val tarekId = dao.insertEmployee(EmployeeEntity(name = "طارق"))
                val abdullahId = dao.insertEmployee(
                    EmployeeEntity(
                        name = "عبدالله",
                        defaultNote = "تبع طارق",
                        supervisorName = "طارق"
                    )
                )
                val amrId = dao.insertEmployee(EmployeeEntity(name = "عمرو جمال"))
                val youssefId = dao.insertEmployee(EmployeeEntity(name = "يوسف"))
                val magdyId = dao.insertEmployee(EmployeeEntity(name = "مجدي"))
                val mahmoudId = dao.insertEmployee(EmployeeEntity(name = "محمود الروسي"))
                val mostafaId = dao.insertEmployee(EmployeeEntity(name = "مصطفى"))
                val mohamedMagdyId = dao.insertEmployee(EmployeeEntity(name = "محمد مجدي"))

                fun m(hour24: Int, minute: Int = 0): Int = hour24 * 60 + minute

                val initialShifts = listOf(
                    // ===== الجمعة (Friday) =====
                    // القسم الأول
                    ShiftEntity(dayId = friId, columnId = col1Id, employeeId = salemId, startMinutes = m(12), endMinutes = m(2), rowIndex = 0),
                    ShiftEntity(dayId = friId, columnId = col1Id, employeeId = tarekId, startMinutes = m(14), endMinutes = m(3), rowIndex = 1),
                    ShiftEntity(dayId = friId, columnId = col1Id, employeeId = abdullahId, startMinutes = m(17), endMinutes = m(1), note = "تبع طارق", supervisorName = "طارق", rowIndex = 2),
                    ShiftEntity(dayId = friId, columnId = col1Id, employeeId = amrId, startMinutes = m(12), endMinutes = m(2), rowIndex = 3),
                    // القسم الثاني
                    ShiftEntity(dayId = friId, columnId = col2Id, employeeId = magdyId, startMinutes = m(8), endMinutes = m(20), rowIndex = 0),
                    ShiftEntity(dayId = friId, columnId = col2Id, employeeId = mahmoudId, startMinutes = m(10), endMinutes = m(0), rowIndex = 1),
                    // القسم الثالث
                    ShiftEntity(dayId = friId, columnId = col3Id, employeeId = mohamedMagdyId, startMinutes = m(13), endMinutes = m(23), rowIndex = 0),

                    // ===== السبت (Saturday) =====
                    // القسم الأول
                    ShiftEntity(dayId = satId, columnId = col1Id, employeeId = salemId, startMinutes = m(12), endMinutes = m(2), rowIndex = 0),
                    ShiftEntity(dayId = satId, columnId = col1Id, employeeId = tarekId, startMinutes = m(14), endMinutes = m(3), rowIndex = 1),
                    ShiftEntity(dayId = satId, columnId = col1Id, employeeId = abdullahId, startMinutes = m(17), endMinutes = m(1), note = "تبع طارق", supervisorName = "طارق", rowIndex = 2),
                    ShiftEntity(dayId = satId, columnId = col1Id, employeeId = amrId, startMinutes = m(12), endMinutes = m(2), rowIndex = 3),
                    ShiftEntity(dayId = satId, columnId = col1Id, employeeId = youssefId, startMinutes = m(17), endMinutes = m(1), rowIndex = 4),
                    // القسم الثاني
                    ShiftEntity(dayId = satId, columnId = col2Id, employeeId = mostafaId, startMinutes = m(8), endMinutes = m(16), rowIndex = 0),
                    ShiftEntity(dayId = satId, columnId = col2Id, employeeId = magdyId, startMinutes = m(8), endMinutes = m(20), rowIndex = 1),
                    ShiftEntity(dayId = satId, columnId = col2Id, employeeId = mahmoudId, startMinutes = m(10), endMinutes = m(0), rowIndex = 2),
                    // القسم الثالث
                    ShiftEntity(dayId = satId, columnId = col3Id, employeeId = mohamedMagdyId, startMinutes = m(11), endMinutes = m(23), rowIndex = 0),

                    // ===== الأحد (Sunday) =====
                    // القسم الأول
                    ShiftEntity(dayId = sunId, columnId = col1Id, employeeId = salemId, startMinutes = m(12), endMinutes = m(2), rowIndex = 0),
                    ShiftEntity(dayId = sunId, columnId = col1Id, employeeId = tarekId, startMinutes = m(14), endMinutes = m(3), rowIndex = 1),
                    ShiftEntity(dayId = sunId, columnId = col1Id, employeeId = abdullahId, startMinutes = m(17), endMinutes = m(1), note = "تبع طارق", supervisorName = "طارق", rowIndex = 2),
                    ShiftEntity(dayId = sunId, columnId = col1Id, employeeId = amrId, startMinutes = m(12), endMinutes = m(2), rowIndex = 3),
                    // القسم الثاني
                    ShiftEntity(dayId = sunId, columnId = col2Id, employeeId = mostafaId, startMinutes = m(8), endMinutes = m(16), rowIndex = 0),
                    ShiftEntity(dayId = sunId, columnId = col2Id, employeeId = mahmoudId, startMinutes = m(10), endMinutes = m(0), rowIndex = 1),
                    // القسم الثالث
                    ShiftEntity(dayId = sunId, columnId = col3Id, employeeId = mohamedMagdyId, startMinutes = m(11), endMinutes = m(23), rowIndex = 0)
                )

                dao.insertShifts(initialShifts)
            }
        }
    }
}
