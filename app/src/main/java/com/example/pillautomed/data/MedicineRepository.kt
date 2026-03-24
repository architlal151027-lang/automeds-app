package com.example.pillautomed.data

import androidx.compose.runtime.mutableStateListOf
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.UUID

object MedicineRepository {
    private val medicines = mutableStateListOf<Medicine>()
    private val schedules = mutableStateListOf<MedicineSchedule>()

    private const val MISSED_GRACE_MINUTES = 5L

    fun getMedicines(): List<Medicine> = medicines

    fun getSchedules(): List<MedicineSchedule> = schedules

    fun addMedicine(medicine: Medicine) {
        medicines.add(medicine)
        generateSchedulesForMedicine(medicine)
    }

    fun updateMedicine(updated: Medicine) {
        val index = medicines.indexOfFirst { it.id == updated.id }
        if (index == -1) return
        medicines[index] = updated
        schedules.removeAll { it.medicineId == updated.id && it.status != DoseStatus.TAKEN }
        generateSchedulesForMedicine(updated)
    }

    fun getMedicine(id: String): Medicine? = medicines.firstOrNull { it.id == id }

    fun deleteMedicine(id: String) {
        medicines.removeAll { it.id == id }
        schedules.removeAll { it.medicineId == id }
    }

    fun markDoseTaken(scheduleId: String) {
        val index = schedules.indexOfFirst { it.id == scheduleId }
        if (index != -1) {
            val existing = schedules[index]
            // Prevent marking doses that are in the future
            val scheduledAt = LocalDateTime.of(existing.scheduledDate, existing.scheduledTime)
            if (scheduledAt.isAfter(LocalDateTime.now())) return
            schedules[index] = existing.copy(
                status = DoseStatus.TAKEN,
                actualTakenTime = LocalDateTime.now()
            )
        }
    }

    fun refreshMissedDoses(now: LocalDateTime = LocalDateTime.now()) {
        val today = now.toLocalDate()
        val currentTime = now.toLocalTime()
        schedules.forEachIndexed { index, schedule ->
            if (schedule.status == DoseStatus.PENDING) {
                val scheduledAt = LocalDateTime.of(schedule.scheduledDate, schedule.scheduledTime)
                val graceEndsAt = scheduledAt.plusMinutes(MISSED_GRACE_MINUTES)
                val isPastGrace = now.isAfter(graceEndsAt)
                val isInPastDay = schedule.scheduledDate.isBefore(today)
                // If the dose is from a previous day, we can safely mark it missed.
                // If it is today, only mark missed after the grace window ends.
                if (isInPastDay || (schedule.scheduledDate == today && isPastGrace && schedule.scheduledTime.isBefore(currentTime))) {
                    schedules[index] = schedule.copy(status = DoseStatus.MISSED)
                }
            }
        }
    }

    fun getTodaySchedules(today: LocalDate = LocalDate.now()): List<MedicineSchedule> {
        return schedules.filter { it.scheduledDate == today }.sortedBy { it.scheduledTime }
    }

    fun getHistory(from: LocalDate, to: LocalDate): List<MedicineSchedule> {
        return schedules.filter { it.scheduledDate in from..to }
            .sortedWith(compareBy({ it.scheduledDate }, { it.scheduledTime }))
    }

    private fun generateSchedulesForMedicine(medicine: Medicine) {
        if (medicine.frequencyType == FrequencyType.AS_NEEDED) return
        val start = medicine.startDate
        val duration = medicine.durationDays
        val daysRange = if (duration != null) {
            0 until duration
        } else {
            0 until 30
        }
        val dosageInfo = "${medicine.dosageAmount} ${medicine.dosageUnit}"
        for (dayOffset in daysRange) {
            val date = start.plusDays(dayOffset.toLong())
            val timesForDay = computeTimesForDay(medicine).sorted()
            timesForDay.forEach { time ->
                schedules.add(
                    MedicineSchedule(
                        id = UUID.randomUUID().toString(),
                        medicineId = medicine.id,
                        medicineName = medicine.name,
                        scheduledDate = date,
                        scheduledTime = time,
                        dosageInfo = dosageInfo,
                        foodInstruction = medicine.foodInstruction
                    )
                )
            }
        }
    }

    private fun computeTimesForDay(medicine: Medicine): List<LocalTime> {
        return when (medicine.frequencyType) {
            FrequencyType.ONCE_DAILY -> {
                listOf(medicine.times.firstOrNull() ?: LocalTime.of(8, 0))
            }

            FrequencyType.TWICE_DAILY -> {
                val defaults = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0))
                if (medicine.times.size >= 2) medicine.times.take(2) else defaults
            }

            FrequencyType.THRICE_DAILY -> {
                val defaults = listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(20, 0))
                if (medicine.times.size >= 3) medicine.times.take(3) else defaults
            }

            FrequencyType.EVERY_X_HOURS -> {
                val interval = (medicine.intervalHours ?: 8).coerceIn(1, 24)
                val start = medicine.times.firstOrNull() ?: LocalTime.of(8, 0)
                val result = mutableListOf<LocalTime>()
                var t = start
                while (true) {
                    result.add(t)
                    val next = t.plusHours(interval.toLong())
                    if (next <= t || next == start || next.toSecondOfDay() >= 24 * 3600) break
                    t = next
                    if (t == start) break
                    if (result.size > 24) break
                }
                result.distinct()
            }

            FrequencyType.CUSTOM_TIMES -> {
                medicine.times.ifEmpty { listOf(LocalTime.of(8, 0)) }
            }

            FrequencyType.AS_NEEDED -> emptyList()
        }
    }

    fun getDashboardStats(today: LocalDate = LocalDate.now()): DashboardStats {
        val todaySchedules = getTodaySchedules(today)
        val total = todaySchedules.size
        val taken = todaySchedules.count { it.status == DoseStatus.TAKEN }
        val pending = todaySchedules.count { it.status == DoseStatus.PENDING }
        val completionRate = if (total > 0) (taken * 100) / total else 0
        return DashboardStats(
            activeMedicines = medicines.size,
            takenToday = taken,
            pendingToday = pending,
            completionRate = completionRate
        )
    }

    fun getNextDose(now: LocalDateTime = LocalDateTime.now()): MedicineSchedule? {
        refreshMissedDoses(now)
        return schedules
            .filter { it.status == DoseStatus.PENDING }
            .sortedWith(compareBy({ it.scheduledDate }, { it.scheduledTime }))
            .firstOrNull { schedule ->
                val scheduledAt = LocalDateTime.of(schedule.scheduledDate, schedule.scheduledTime)
                // Include the current/just-due dose while within the grace window, so the UI can ring.
                val graceEndsAt = scheduledAt.plusMinutes(MISSED_GRACE_MINUTES)
                !now.isAfter(graceEndsAt.truncatedTo(ChronoUnit.SECONDS))
            }
    }

    /** Returns the slot index for the first dose currently due (within 5-min window). BEFORE_FOOD first, then by time. */
    fun getDueSlotForRotation(now: LocalDateTime = LocalDateTime.now()): Int? {
        refreshMissedDoses(now)
        val dueSchedules = schedules
            .filter { it.status == DoseStatus.PENDING }
            .filter { schedule ->
                val scheduledAt = LocalDateTime.of(schedule.scheduledDate, schedule.scheduledTime)
                !now.isBefore(scheduledAt) && now.isBefore(scheduledAt.plusMinutes(MISSED_GRACE_MINUTES))
            }
            .sortedWith(
                compareBy<MedicineSchedule> { it.foodInstruction != FoodInstruction.BEFORE_FOOD }
                    .thenBy { it.scheduledTime }
            )
        val first = dueSchedules.firstOrNull() ?: return null
        val med = medicines.firstOrNull { it.id == first.medicineId } ?: return null
        return med.slotIndex
    }
}

data class DashboardStats(
    val activeMedicines: Int,
    val takenToday: Int,
    val pendingToday: Int,
    val completionRate: Int
)

