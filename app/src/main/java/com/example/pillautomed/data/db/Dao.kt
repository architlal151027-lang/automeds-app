package com.example.pillautomed.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update

@Dao
interface MedicineDao {
    @Query("SELECT * FROM medicines ORDER BY name ASC")
    suspend fun getAllMedicines(): List<MedicineEntity>

    @Query("SELECT * FROM medicines WHERE id = :id LIMIT 1")
    suspend fun getMedicine(id: String): MedicineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMedicine(entity: MedicineEntity)

    @Update
    suspend fun updateMedicine(entity: MedicineEntity)

    @Query("DELETE FROM medicines WHERE id = :id")
    suspend fun deleteMedicine(id: String)
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules WHERE scheduledDateEpochDay = :dateEpochDay ORDER BY scheduledTimeMinutes ASC")
    suspend fun getSchedulesForDate(dateEpochDay: Long): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE scheduledDateEpochDay BETWEEN :fromEpochDay AND :toEpochDay ORDER BY scheduledDateEpochDay DESC, scheduledTimeMinutes ASC")
    suspend fun getSchedulesForRange(fromEpochDay: Long, toEpochDay: Long): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE status = 'PENDING' ORDER BY scheduledDateEpochDay ASC, scheduledTimeMinutes ASC")
    suspend fun getAllPendingOrdered(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE id = :id LIMIT 1")
    suspend fun getSchedule(id: String): ScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ScheduleEntity>)

    @Query("DELETE FROM schedules WHERE medicineId = :medicineId")
    suspend fun deleteByMedicine(medicineId: String)

    @Query("DELETE FROM schedules WHERE scheduledDateEpochDay < :epochDay")
    suspend fun deleteBefore(epochDay: Long)

    @Query("UPDATE schedules SET status = :status, actualTakenTimeEpochMs = :actualTakenTimeEpochMs WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, actualTakenTimeEpochMs: Long?)

    @Query("UPDATE schedules SET status = 'MISSED' WHERE status = 'PENDING' AND (scheduledDateEpochDay < :todayEpochDay OR (scheduledDateEpochDay = :todayEpochDay AND scheduledTimeMinutes < :nowMinutes))")
    suspend fun markMissed(todayEpochDay: Long, nowMinutes: Int)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 'singleton' LIMIT 1")
    suspend fun getSettings(): SettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(entity: SettingsEntity)
}

data class ScheduleWithMedicine(
    val schedule: ScheduleEntity,
    val medicine: MedicineEntity
)

@Dao
interface ScheduleWithMedicineDao {
    @Transaction
    @Query(
        """
        SELECT s.id as id, s.medicineId as medicineId, s.scheduledDateEpochDay as scheduledDateEpochDay,
               s.scheduledTimeMinutes as scheduledTimeMinutes, s.status as status, s.actualTakenTimeEpochMs as actualTakenTimeEpochMs
        FROM schedules s
        WHERE s.scheduledDateEpochDay = :dateEpochDay
        ORDER BY s.scheduledTimeMinutes ASC
        """
    )
    suspend fun getSchedulesForDateRaw(dateEpochDay: Long): List<ScheduleEntity>
}

