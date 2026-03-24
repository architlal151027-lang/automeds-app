package com.example.pillautomed.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "medicines",
    indices = [
        Index(value = ["name"]),
        Index(value = ["startDateEpochDay"])
    ]
)
data class MedicineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val dosageAmount: Double,
    val dosageUnit: String,
    val frequencyType: String,
    val intervalHours: Int?,
    val timesCsv: String,
    val startDateEpochDay: Long,
    val durationDays: Int?,
    val foodInstruction: String,
    val notes: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(
    tableName = "schedules",
    indices = [
        Index(value = ["medicineId"]),
        Index(value = ["scheduledDateEpochDay"]),
        Index(value = ["status"])
    ]
)
data class ScheduleEntity(
    @PrimaryKey val id: String,
    val medicineId: String,
    val scheduledDateEpochDay: Long,
    val scheduledTimeMinutes: Int,
    val status: String,
    val actualTakenTimeEpochMs: Long?
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: String = "singleton",
    val notificationTone: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

