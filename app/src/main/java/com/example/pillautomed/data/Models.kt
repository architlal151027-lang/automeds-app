package com.example.pillautomed.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

enum class FoodInstruction {
    WITH_FOOD,
    BEFORE_FOOD,
    AFTER_FOOD,
    WITH_OR_WITHOUT_FOOD,
    EMPTY_STOMACH
}

data class Medicine(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val dosageAmount: Double,
    val dosageUnit: String,
    val frequencyType: FrequencyType,
    val intervalHours: Int?,
    val times: List<LocalTime>,
    val startDate: LocalDate,
    val durationDays: Int?,
    val foodInstruction: FoodInstruction,
    val notes: String?,
    /** Physical compartment/slot index (0-19) in the dispenser box for rotation. */
    val slotIndex: Int = 0
)

enum class DoseStatus {
    PENDING,
    TAKEN,
    MISSED
}

data class MedicineSchedule(
    val id: String = UUID.randomUUID().toString(),
    val medicineId: String,
    val medicineName: String,
    val scheduledDate: LocalDate,
    val scheduledTime: LocalTime,
    val dosageInfo: String,
    val foodInstruction: FoodInstruction,
    val status: DoseStatus = DoseStatus.PENDING,
    val actualTakenTime: LocalDateTime? = null
)

